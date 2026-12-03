package com.cfc.system.office.service;

import com.cfc.system.account.entity.User;
import com.cfc.system.office.api.OfficeException;
import com.cfc.system.office.service.OfficeDocumentGuard.Loaded;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Software-only "quét trực tiếp": the clerk opens a session on an already-created, editable document,
 * a QR code lets a phone upload photos into this session, and {@link #confirm} promotes the chosen
 * ones into real {@link OfficeAttachment} rows via {@link OfficeAttachmentService}. No TWAIN/WIA
 * scanner driver is integrated — see TECH_DEBT.md. Modeled on HrOcrCaptureService but trimmed: no OCR
 * extraction, state lives only in {@code ofc_capture_sessions}/{@code ofc_capture_images} via JDBC.
 */
@Service
@RequiredArgsConstructor
public class OfficeCaptureService {

    private static final long MAX_IMAGE_BYTES = 10L * 1024 * 1024;
    private static final int MAX_PENDING_IMAGES = 20;

    private final OfficeDocumentGuard guard;
    private final OfficeAttachmentService attachments;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final SimpMessagingTemplate messaging;

    @Value("${app.office.capture.ttl-minutes:${OFFICE_CAPTURE_TTL_MINUTES:30}}")
    private long ttlMinutesConfigured = 30;

    public record ImageInfo(String id, String contentType) {
    }

    public record Snapshot(String id, String documentId, String status, long revision, String expiresAt,
                           List<ImageInfo> images) {
    }

    private record Session(String id, String documentId, String ownerUserId, String status, long revision,
                           LocalDateTime expiresAt) {
    }

    public record ImageFile(String contentType, byte[] bytes) {
    }

    public Snapshot open(User user, String documentId) {
        Loaded loaded = guard.view(user, documentId);
        OfficeDocumentGuard.require(guard.canEdit(loaded.document(), loaded.viewer()));
        String ownerId = loaded.viewer().userId();
        return tx.execute(ignored -> {
            long ttl = Math.max(5, Math.min(120, ttlMinutesConfigured));
            List<String> existing = jdbc.query(
                    "select id from ofc_capture_sessions where document_id=? and owner_user_id=? and status='OPEN' and expires_at>? order by created_at desc limit 1",
                    (rs, n) -> rs.getString(1), documentId, ownerId, now());
            String id = existing.isEmpty() ? UUID.randomUUID().toString() : existing.get(0);
            if (existing.isEmpty()) {
                jdbc.update("insert into ofc_capture_sessions(id,document_id,owner_user_id,status,revision,created_at,expires_at) "
                                + "values(?,?,?,'OPEN',0,?,?)",
                        id, documentId, ownerId, now(), now().plusMinutes(ttl));
            }
            return snapshot(session(id));
        });
    }

    public Snapshot get(User user, String sessionId) {
        requireUuid(sessionId);
        return tx.execute(ignored -> snapshot(requireOwned(user, sessionId)));
    }

    public Snapshot upload(User user, String sessionId, String clientId, MultipartFile file) throws IOException {
        requireUuid(sessionId);
        requireUuid(clientId);
        if (file == null || file.isEmpty() || file.getSize() > MAX_IMAGE_BYTES) {
            throw OfficeException.badRequest("Mỗi ảnh tối đa 10 MB.");
        }
        byte[] bytes = file.getBytes();
        String contentType = validateImage(bytes);
        String sha256 = sha256(bytes);
        requireEditableOwned(user, sessionId);
        return tx.execute(ignored -> {
            Session fresh = session(sessionId);
            List<String> duplicate = jdbc.query(
                    "select sha256 from ofc_capture_images where session_id=? and client_id=?",
                    (rs, n) -> rs.getString(1), sessionId, clientId);
            if (!duplicate.isEmpty()) {
                if (!duplicate.get(0).equals(sha256)) {
                    throw OfficeException.conflict("Lượt tải này đã dùng cho ảnh khác.");
                }
                return snapshot(fresh);
            }
            Integer count = jdbc.queryForObject("select count(*) from ofc_capture_images where session_id=?",
                    Integer.class, sessionId);
            if (count != null && count >= MAX_PENDING_IMAGES) {
                throw OfficeException.badRequest("Phiên chụp tối đa " + MAX_PENDING_IMAGES + " ảnh chờ xác nhận.");
            }
            jdbc.update("insert into ofc_capture_images(id,session_id,client_id,content_type,sha256,content,created_at) "
                            + "values(?,?,?,?,?,?,?)",
                    UUID.randomUUID().toString(), sessionId, clientId, contentType, sha256, bytes, now());
            bumpRevision(sessionId);
            Session changed = session(sessionId);
            notify(changed);
            return snapshot(changed);
        });
    }

    public Snapshot remove(User user, String sessionId, String imageId) {
        requireUuid(sessionId);
        Session session = requireEditableOwned(user, sessionId);
        return tx.execute(ignored -> {
            jdbc.update("delete from ofc_capture_images where session_id=? and id=?", sessionId, imageId);
            bumpRevision(sessionId);
            Session changed = session(sessionId);
            notify(changed);
            return snapshot(changed);
        });
    }

    public ImageFile image(User user, String sessionId, String imageId) {
        requireUuid(sessionId);
        tx.executeWithoutResult(ignored -> requireOwned(user, sessionId));
        return tx.execute(ignored -> jdbc.query(
                        "select content_type,content from ofc_capture_images where session_id=? and id=?",
                        (rs, n) -> new ImageFile(rs.getString(1), rs.getBytes(2)), sessionId, imageId)
                .stream().findFirst()
                .orElseThrow(() -> OfficeException.notFound("Không tìm thấy ảnh.")));
    }

    /** Promotes the chosen pending photos into real attachments, then drops them from the capture session. */
    public Snapshot confirm(User user, String sessionId, List<String> imageIds) throws IOException {
        requireUuid(sessionId);
        Session session = requireEditableOwned(user, sessionId);
        if (imageIds.isEmpty()) {
            return get(user, sessionId);
        }
        List<CapturedImage> rows = tx.execute(ignored -> jdbc.query(
                "select id,content_type,content from ofc_capture_images where session_id=? and id in ("
                        + imageIds.stream().map(id -> "?").reduce((a, b) -> a + "," + b).orElse("''") + ")",
                buildArgs(sessionId, imageIds),
                (rs, n) -> new CapturedImage(rs.getString(1), rs.getString(2), rs.getBytes(3))));
        if (rows.isEmpty()) {
            throw OfficeException.badRequest("Không có ảnh hợp lệ để xác nhận.");
        }
        List<MultipartFile> files = rows.stream()
                .map(row -> (MultipartFile) new CapturedMultipartFile(row)).toList();
        attachments.upload(user, session.documentId(), files);
        tx.executeWithoutResult(ignored -> {
            jdbc.update("delete from ofc_capture_images where session_id=? and id in ("
                    + imageIds.stream().map(id -> "?").reduce((a, b) -> a + "," + b).orElse("''") + ")",
                    buildArgs(sessionId, imageIds));
            bumpRevision(sessionId);
            notify(session(sessionId));
        });
        return get(user, sessionId);
    }

    public Snapshot close(User user, String sessionId) {
        Session session = requireEditableOwned(user, sessionId);
        return tx.execute(ignored -> {
            jdbc.update("update ofc_capture_sessions set status='CLOSED', revision=revision+1 where id=?", sessionId);
            Session changed = session(sessionId);
            notify(changed);
            return snapshot(changed);
        });
    }

    @Scheduled(fixedDelay = 60_000)
    public void cleanup() {
        tx.executeWithoutResult(ignored -> jdbc.update("delete from ofc_capture_sessions where expires_at<=?", now()));
    }

    private Session requireEditableOwned(User user, String sessionId) {
        Session session = tx.execute(ignored -> session(sessionId));
        if (session == null) {
            throw OfficeException.notFound("Không tìm thấy phiên chụp.");
        }
        Loaded loaded = guard.view(user, session.documentId());
        if (!loaded.viewer().userId().equals(session.ownerUserId())) {
            throw OfficeException.forbidden("Phiên chụp thuộc về người dùng khác.");
        }
        OfficeDocumentGuard.require(guard.canEdit(loaded.document(), loaded.viewer()));
        if (!session.expiresAt().isAfter(now())) {
            throw OfficeException.notFound("Phiên chụp đã hết hạn. Hãy tạo mã QR mới.");
        }
        return session;
    }

    /** Ownership + not-expired only, no edit requirement: used by the read-only endpoints. */
    private Session requireOwned(User user, String sessionId) {
        Session session = session(sessionId);
        if (session == null) {
            throw OfficeException.notFound("Không tìm thấy phiên chụp.");
        }
        if (!guard.view(user, session.documentId()).viewer().userId().equals(session.ownerUserId())) {
            throw OfficeException.forbidden("Phiên chụp thuộc về người dùng khác.");
        }
        if (!session.expiresAt().isAfter(now())) {
            throw OfficeException.notFound("Phiên chụp đã hết hạn. Hãy tạo mã QR mới.");
        }
        return session;
    }

    private Session session(String sessionId) {
        return jdbc.query("select id,document_id,owner_user_id,status,revision,expires_at from ofc_capture_sessions where id=?",
                (rs, n) -> new Session(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getLong(5), rs.getTimestamp(6).toLocalDateTime()), sessionId)
                .stream().findFirst().orElse(null);
    }

    private void bumpRevision(String sessionId) {
        jdbc.update("update ofc_capture_sessions set revision=revision+1 where id=?", sessionId);
    }

    private Snapshot snapshot(Session session) {
        List<ImageInfo> images = jdbc.query(
                "select id,content_type from ofc_capture_images where session_id=? order by created_at,id",
                (rs, n) -> new ImageInfo(rs.getString(1), rs.getString(2)), session.id());
        return new Snapshot(session.id(), session.documentId(), session.status(), session.revision(),
                session.expiresAt().atOffset(ZoneOffset.UTC).toString(), images);
    }

    private void notify(Session session) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    messaging.convertAndSendToUser(session.ownerUserId(), "/queue/office-capture",
                            java.util.Map.of("sessionId", session.id()));
                } catch (RuntimeException ignored) {
                    // Snapshot polling on the next open/get recovers from a missed push.
                }
            }
        });
    }

    private static LocalDateTime now() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    private static void requireUuid(String value) {
        if (value == null || !value.matches("[0-9a-fA-F-]{36}")) {
            throw OfficeException.badRequest("Mã phiên/lượt chụp không hợp lệ.");
        }
    }

    private static String validateImage(byte[] bytes) throws IOException {
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<javax.imageio.ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw OfficeException.badRequest("Chỉ nhận ảnh JPEG hoặc PNG.");
            }
            javax.imageio.ImageReader reader = readers.next();
            try {
                reader.setInput(input);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!Set.of("jpeg", "png").contains(format)) {
                    throw OfficeException.badRequest("Chỉ nhận ảnh JPEG hoặc PNG.");
                }
                return "jpeg".equals(format) ? "image/jpeg" : "image/png";
            } finally {
                reader.dispose();
            }
        }
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static Object[] buildArgs(String sessionId, List<String> imageIds) {
        Object[] args = new Object[imageIds.size() + 1];
        args[0] = sessionId;
        for (int i = 0; i < imageIds.size(); i++) {
            args[i + 1] = imageIds.get(i);
        }
        return args;
    }

    private record CapturedImage(String id, String contentType, byte[] bytes) {
    }

    /** Hands a captured photo to {@link OfficeAttachmentService#upload} as if it were a normal upload. */
    private record CapturedMultipartFile(CapturedImage image) implements MultipartFile {
        @Override
        public String getName() {
            return "file";
        }

        @Override
        public String getOriginalFilename() {
            return "scan-" + image.id() + ("image/png".equals(image.contentType()) ? ".png" : ".jpg");
        }

        @Override
        public String getContentType() {
            return image.contentType();
        }

        @Override
        public boolean isEmpty() {
            return image.bytes().length == 0;
        }

        @Override
        public long getSize() {
            return image.bytes().length;
        }

        @Override
        public byte[] getBytes() {
            return image.bytes();
        }

        @Override
        public InputStream getInputStream() {
            return new ByteArrayInputStream(image.bytes());
        }

        @Override
        public void transferTo(File dest) throws IOException {
            java.nio.file.Files.write(dest.toPath(), image.bytes());
        }
    }
}

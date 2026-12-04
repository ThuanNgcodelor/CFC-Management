package com.cfc.system.office.service;

import com.cfc.system.office.api.OfficeException;
import com.cfc.system.office.api.OfficeViewDtos.OfficePublicAttachment;
import com.cfc.system.office.api.OfficeViewDtos.OfficePublicDocumentView;
import com.cfc.system.office.entity.OfficeAttachment;
import com.cfc.system.office.entity.OfficeDocument;
import com.cfc.system.office.repository.OfficeAttachmentRepository;
import com.cfc.system.office.repository.OfficeCatalogRepository;
import com.cfc.system.office.repository.OfficeDocumentRepository;
import com.cfc.system.platform.files.PlatformFile;
import com.cfc.system.platform.files.PlatformFileRepository;
import com.cfc.system.platform.officeview.OfficeViewLinkTokens;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Backs the no-login "Mở văn bản" email link: verifies the token, then re-checks visibility at view time. */
@Service
@RequiredArgsConstructor
public class OfficeViewLinkService {

    private final OfficeViewLinkTokens tokens;
    private final OfficeDocumentRepository documents;
    private final OfficeAttachmentRepository attachments;
    private final OfficeCatalogRepository catalogs;
    private final PlatformFileRepository files;
    private final OfficeAttachmentService attachmentService;

    @Transactional(readOnly = true)
    public OfficePublicDocumentView view(String token) {
        OfficeDocument document = resolve(token);
        var rows = attachments.findByDocumentIdOrderByCreatedAtAsc(document.getId());
        Map<String, PlatformFile> metadata = files.findAllById(rows.stream().map(OfficeAttachment::getFileId).toList())
                .stream().collect(Collectors.toMap(PlatformFile::getId, Function.identity()));
        var attachmentViews = rows.stream().map(row -> {
            PlatformFile file = metadata.get(row.getFileId());
            return new OfficePublicAttachment(row.getId(), file.getFileName(), file.getContentType(), file.getSizeBytes());
        }).toList();
        String typeName = document.getTypeId() == null ? null
                : catalogs.findById(document.getTypeId()).map(row -> row.getName()).orElse(null);
        return new OfficePublicDocumentView(document.getTitle(), typeName, document.getDocumentNumber(),
                document.getSenderUnit(), document.getSenderDepartment(), document.getSenderDate(),
                document.getContent(), document.getNote(), document.getIssueDate(), document.getEffectiveDate(),
                document.getExpiryDate(), attachmentViews);
    }

    public OfficeAttachmentService.Download downloadAttachment(String token, String attachmentId) throws IOException {
        OfficeDocument document = resolve(token);
        return attachmentService.openPublic(document.getId(), attachmentId);
    }

    /** 404-shaped rejection on any failure (expired/tampered token, or a document gone confidential/deleted since). */
    private OfficeDocument resolve(String token) {
        OfficeViewLinkTokens.Claims claims;
        try {
            claims = tokens.verify(token);
        } catch (Exception e) {
            throw OfficeException.notFound("Liên kết không hợp lệ hoặc đã hết hạn.");
        }
        return documents.findById(claims.documentId())
                .filter(row -> !row.isConfidential() && row.getDeletedAt() == null)
                .orElseThrow(() -> OfficeException.notFound("Liên kết không hợp lệ hoặc đã hết hạn."));
    }
}

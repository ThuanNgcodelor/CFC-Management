package com.booking.system.office.service;

import com.booking.system.account.entity.User;
import com.booking.system.notification.enums.NotificationType;
import com.booking.system.office.api.OfficeConfigDtos.DelegationRequest;
import com.booking.system.office.api.OfficeConfigDtos.DelegationResponse;
import com.booking.system.office.api.OfficeConfigDtos.Person;
import com.booking.system.office.api.OfficeDocumentDtos.PageResult;
import com.booking.system.office.api.OfficeException;
import com.booking.system.office.entity.OfficeDelegation;
import com.booking.system.office.entity.OfficeTypes.EntityType;
import com.booking.system.office.repository.OfficeDelegationRepository;
import com.booking.system.office.service.OfficeAccess.Viewer;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** An approver hands decisions over for a date range. Delegations never chain. */
@Service
@RequiredArgsConstructor
public class OfficeDelegationService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final OfficeAccess access;
    private final OfficeDirectory directory;
    private final OfficeHistory history;
    private final OfficeNotifier notifier;
    private final OfficeDelegationRepository delegations;

    @Transactional(readOnly = true)
    public PageResult<DelegationResponse> list(User user, int page, int size) {
        Viewer viewer = access.viewer(user);
        Pageable pageable = PageRequest.of(page, size);
        Page<OfficeDelegation> rows = viewer.admin() ? delegations.findAllByOrderByCreatedAtDesc(pageable)
                : delegations.findByDelegatorUserIdOrDelegateUserIdOrderByCreatedAtDesc(
                        viewer.userId(), viewer.userId(), pageable);
        List<String> ids = new ArrayList<>();
        rows.forEach(row -> ids.addAll(List.of(row.getDelegatorUserId(), row.getDelegateUserId())));
        Map<String, Person> people = directory.byIds(ids);
        return new PageResult<>(rows.getContent().stream().map(row -> response(row, people, viewer)).toList(),
                page, size, rows.getTotalElements());
    }

    @Transactional
    public DelegationResponse create(User user, DelegationRequest request) {
        Viewer viewer = access.viewer(user);
        String requested = OfficeConfigService.blankToNull(request.delegatorUserId());
        String delegatorId = requested == null ? viewer.userId() : requested;
        if (!delegatorId.equals(viewer.userId())) {
            viewer.requireAdmin();
        }
        if (delegatorId.equals(request.delegateUserId())) {
            throw OfficeException.badRequest("Không thể ủy quyền cho chính người ủy quyền.");
        }
        if (request.endDate().isBefore(request.startDate()) || request.endDate().isBefore(viewer.today())) {
            throw OfficeException.badRequest("Khoảng ngày ủy quyền không hợp lệ.");
        }
        directory.requireOfficeUsers(List.of(delegatorId, request.delegateUserId()));
        if (!delegations.findActiveOverlapping(delegatorId, request.startDate(), request.endDate()).isEmpty()) {
            throw OfficeException.conflict("Đã có ủy quyền khác trong khoảng ngày này. Hãy thu hồi trước khi tạo mới.");
        }
        OfficeDelegation row = new OfficeDelegation();
        row.setDelegatorUserId(delegatorId);
        row.setDelegateUserId(request.delegateUserId());
        row.setStartDate(request.startDate());
        row.setEndDate(request.endDate());
        row.setReason(OfficeConfigService.blankToNull(request.reason()));
        row.setCreatedBy(viewer.userId());
        row.setCreatedAt(LocalDateTime.now());
        row = delegations.save(row);
        String eventId = history.record(EntityType.DELEGATION, row.getId(), "CREATED", viewer.userId(), delegatorId,
                row.getReason());
        Map<String, Person> people = directory.byIds(List.of(delegatorId, request.delegateUserId()));
        notifier.send(List.of(request.delegateUserId()), viewer.userId(), NotificationType.OFFICE_DELEGATED,
                "Bạn được ủy quyền duyệt văn bản",
                people.get(delegatorId).fullName() + " ủy quyền cho bạn từ " + DATE.format(row.getStartDate())
                        + " đến " + DATE.format(row.getEndDate()), "/office/delegations", eventId, true);
        return response(row, people, viewer);
    }

    @Transactional
    public void revoke(User user, String id) {
        Viewer viewer = access.viewer(user);
        OfficeDelegation row = delegations.findById(id)
                .orElseThrow(() -> OfficeException.notFound("Không tìm thấy ủy quyền."));
        if (!row.getDelegatorUserId().equals(viewer.userId())) {
            viewer.requireAdmin();
        }
        if (row.getRevokedAt() != null) {
            throw OfficeException.conflict("Ủy quyền đã được thu hồi.");
        }
        row.setRevokedAt(LocalDateTime.now());
        history.record(EntityType.DELEGATION, id, "REVOKED", viewer.userId(), row.getDelegatorUserId(), null);
    }

    private static DelegationResponse response(OfficeDelegation row, Map<String, Person> people, Viewer viewer) {
        boolean canRevoke = row.getRevokedAt() == null && !row.getEndDate().isBefore(viewer.today())
                && (viewer.admin() || row.getDelegatorUserId().equals(viewer.userId()));
        return DelegationResponse.from(row, people.get(row.getDelegatorUserId()), people.get(row.getDelegateUserId()),
                canRevoke);
    }
}

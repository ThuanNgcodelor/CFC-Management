package com.cfc.system.hr.api;

import com.cfc.system.account.entity.User;
import com.cfc.system.hr.api.dto.HrAuditEventResponse;
import com.cfc.system.hr.api.dto.HrImportBatchResponse;
import com.cfc.system.hr.api.dto.HrLeaveEntitlementResponse;
import com.cfc.system.hr.api.dto.HrMovementImpactPreviewResponse;
import com.cfc.system.hr.api.dto.HrMovementResponse;
import com.cfc.system.hr.api.dto.HrMovementDtos;
import com.cfc.system.hr.entity.HrEmployeeMovement;
import com.cfc.system.hr.service.HrMovementSearchQuery;
import com.cfc.system.hr.api.dto.HrPageResponse;
import com.cfc.system.hr.api.dto.HrRosterReconciliationResponse;
import com.cfc.system.hr.enums.HrMovementStatus;
import com.cfc.system.hr.api.dto.HrRosterItemResponse;
import com.cfc.system.hr.api.dto.HrRosterResponse;
import com.cfc.system.hr.repository.HrAuditEventRepository;
import com.cfc.system.hr.repository.HrEmployeeMovementRepository;
import com.cfc.system.hr.repository.HrExcelImportBatchRepository;
import com.cfc.system.hr.service.HrLeaveEntitlementService;
import com.cfc.system.hr.service.HrRosterProjectionService;
import com.cfc.system.account.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class HrActivityQueryService {

    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 50;

    private final HrEmployeeMovementRepository movementRepository;
    private final HrAuditEventRepository auditRepository;
    private final HrExcelImportBatchRepository importBatchRepository;
    private final UserRepository userRepository;
    private final HrRosterProjectionService rosterProjectionService;
    private final HrLeaveEntitlementService leaveEntitlementService;

    public HrActivityQueryService(
            HrEmployeeMovementRepository movementRepository,
            HrAuditEventRepository auditRepository,
            HrExcelImportBatchRepository importBatchRepository,
            UserRepository userRepository,
            HrRosterProjectionService rosterProjectionService,
            HrLeaveEntitlementService leaveEntitlementService
    ) {
        this.movementRepository = movementRepository;
        this.auditRepository = auditRepository;
        this.importBatchRepository = importBatchRepository;
        this.userRepository = userRepository;
        this.rosterProjectionService = rosterProjectionService;
        this.leaveEntitlementService = leaveEntitlementService;
    }

    public HrPageResponse<HrMovementResponse> movements(int page, int size) {
        Pageable pageable = pageRequest(page, size,
                Sort.by(Sort.Order.desc("effectiveDate"), Sort.Order.desc("createdAt")));
        Page<HrEmployeeMovement> movements = movementRepository.findActivityPage(pageable);
        return movementPage(movements);
    }

    public HrPageResponse<HrMovementResponse> movements(int page, int size, HrMovementDtos.SearchRequest request, String sort) {
        HrMovementSearchQuery.validate(request);
        return movementPage(movementRepository.searchActivity(
                HrMovementSearchQuery.keyword(request.keyword()), request.type(), request.status(), request.workforceGroup(),
                HrMovementSearchQuery.text(request.departmentId()), request.from(), request.to(),
                HrMovementSearchQuery.recordType(request.recordType()), HrMovementSearchQuery.pageable(page, size, sort)));
    }

    public HrPageResponse<HrMovementResponse> employeeMovements(String employeeId, int page, int size) {
        return movementPage(movementRepository.findByEmployee_IdOrderByEffectiveDateDesc(employeeId,
                pageRequest(page, size, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")))));
    }

    private HrPageResponse<HrMovementResponse> movementPage(Page<HrEmployeeMovement> movements) {
        Map<String, String> actorNames = resolveUserActorNames(movements);
        Set<String> movementIds = movements.stream()
                .map(HrEmployeeMovement::getId)
                .collect(Collectors.toSet());
        Set<String> correctionTargetIds = movementIds.isEmpty()
                ? Set.of()
                : movementRepository.findCorrectionTargetIds(movementIds, HrMovementStatus.CONFIRMED);
        Set<String> supersededIds = correctionTargetIds == null ? Set.of() : correctionTargetIds;
        return HrPageResponse.from(movements, movement -> HrMovementResponse.from(
                movement,
                actor -> displayActor(actor, actorNames),
                supersededIds.contains(movement.getId())
        ));
    }

    public HrMovementImpactPreviewResponse movementImpactPreview(String movementId) {
        var movement = movementRepository.findByIdForProjection(movementId)
                .orElseThrow(() -> HrApiException.notFound(
                        "HR_MOVEMENT_NOT_FOUND", "Không tìm thấy biến động nhân sự."));
        if (movement.getStatus() != HrMovementStatus.DRAFT) {
            throw HrApiException.conflict("MOVEMENT_PREVIEW_NOT_DRAFT",
                    "Chỉ biến động nháp mới cần xem trước ảnh hưởng trước khi xác nhận.");
        }
        return rosterProjectionService.previewMovement(movement);
    }

    public HrPageResponse<HrRosterResponse> rosters(int page, int size) {
        return rosterProjectionService.rosters(page, size);
    }

    public HrRosterResponse roster(String rosterId) {
        return rosterProjectionService.roster(rosterId);
    }

    public HrPageResponse<HrRosterItemResponse> rosterItems(String rosterId, int page, int size) {
        return rosterProjectionService.rosterItems(rosterId, page, size);
    }

    public HrRosterReconciliationResponse rosterReconciliation() {
        return rosterProjectionService.reconciliation();
    }

    public HrLeaveEntitlementResponse leaveEntitlement(String employeeId, int year) {
        return leaveEntitlementService.entitlement(employeeId, year);
    }

    public HrPageResponse<HrAuditEventResponse> auditEvents(int page, int size) {
        Pageable pageable = pageRequest(page, size,
                Sort.by(Sort.Order.desc("occurredAt"), Sort.Order.desc("id")));
        return HrPageResponse.from(auditRepository.findAll(pageable), HrAuditEventResponse::from);
    }

    public HrPageResponse<HrImportBatchResponse> imports(int page, int size) {
        Pageable pageable = pageRequest(page, size, Sort.by(Sort.Order.desc("createdAt")));
        return HrPageResponse.from(importBatchRepository.findAll(pageable), HrImportBatchResponse::from);
    }

    static PageRequest pageRequest(int page, int size, Sort sort) {
        int safePage = Math.max(0, page);
        int safeSize = size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        return PageRequest.of(safePage, safeSize, sort);
    }

    private Map<String, String> resolveUserActorNames(Page<HrEmployeeMovement> movements) {
        Set<String> userIds = new HashSet<>();
        movements.forEach(movement -> {
            collectUserActorId(movement.getConfirmedByActor(), userIds);
            collectUserActorId(movement.getCancelledByActor(), userIds);
            collectUserActorId(movement.getCreatedByActor(), userIds);
        });
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return userRepository.findAllById(userIds).stream()
                .collect(java.util.stream.Collectors.toMap(
                        User::getId,
                        HrActivityQueryService::userDisplayName
                ));
    }

    private static void collectUserActorId(String actor, Set<String> userIds) {
        if (actor != null && actor.startsWith("USER:")) {
            userIds.add(actor.substring("USER:".length()));
        }
    }

    private static String displayActor(String actor, Map<String, String> actorNames) {
        if (actor == null || actor.isBlank()) {
            return actor;
        }
        if (actor.startsWith("USER:")) {
            String userId = actor.substring("USER:".length());
            return actorNames.getOrDefault(userId, "Người quản lý");
        }
        if (actor.startsWith("SYSTEM:")) {
            return "Hệ thống";
        }
        return actor;
    }

    private static String userDisplayName(User user) {
        if (user.getFullName() != null && !user.getFullName().isBlank()) {
            return user.getFullName();
        }
        if (user.getEmail() != null && !user.getEmail().isBlank()) {
            return user.getEmail();
        }
        return "Người quản lý";
    }
}

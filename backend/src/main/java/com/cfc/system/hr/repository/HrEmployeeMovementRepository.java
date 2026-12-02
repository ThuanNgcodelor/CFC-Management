package com.cfc.system.hr.repository;

import com.cfc.system.hr.entity.HrEmployeeMovement;
import com.cfc.system.hr.enums.HrMovementSourceKind;
import com.cfc.system.hr.enums.HrMovementStatus;
import com.cfc.system.hr.enums.HrMovementType;
import com.cfc.system.hr.enums.HrWorkforceGroup;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface HrEmployeeMovementRepository extends HrRepository<HrEmployeeMovement, String> {
    @EntityGraph(attributePaths = {
            "employee",
            "employee.employment",
            "employee.employment.department",
            "employee.employment.position",
            "employee.employment.workingCondition",
            "employee.identity",
            "employee.insurance",
            "employee.contact",
            "fromDepartment",
            "toDepartment",
            "fromPosition",
            "toPosition",
            "fromWorkingCondition",
            "toWorkingCondition",
            "correctionOfMovement"
    })
    @Query("select movement from HrEmployeeMovement movement")
    Page<HrEmployeeMovement> findActivityPage(Pageable pageable);

    @EntityGraph(attributePaths = {"employee", "employee.employment", "employee.identity", "employee.insurance", "employee.contact",
            "fromDepartment", "toDepartment", "fromPosition", "toPosition",
            "fromWorkingCondition", "toWorkingCondition", "correctionOfMovement"})
    @Query("""
            select movement from HrEmployeeMovement movement
            join movement.employee employee
            left join employee.employment employment
            where (:keyword is null or lower(employee.employeeCode) like :keyword escape '!'
                or lower(employee.fullName) like :keyword escape '!'
                or lower(movement.decisionNumber) like :keyword escape '!')
              and (:type is null or movement.movementType = :type)
              and (:status is null or movement.status = :status)
              and (:workforceGroup is null or employee.workforceGroup = :workforceGroup)
              and (:departmentId is null or movement.fromDepartment.id = :departmentId
                or movement.toDepartment.id = :departmentId
                or (movement.fromDepartment is null and movement.toDepartment is null and employment.department.id = :departmentId))
              and (:from is null or movement.effectiveDate >= :from)
              and (:to is null or movement.effectiveDate <= :to)
              and (:recordType = 'ALL'
                or (:recordType = 'ORIGINAL' and movement.correctionOfMovement is null)
                or (:recordType = 'ADJUSTMENT' and movement.correctionOfMovement is not null)
                or (:recordType = 'SUPERSEDED' and exists (
                    select replacement.id from HrEmployeeMovement replacement
                    where replacement.correctionOfMovement = movement
                      and replacement.status = com.cfc.system.hr.enums.HrMovementStatus.CONFIRMED)))
            """)
    Page<HrEmployeeMovement> searchActivity(
            @Param("keyword") String keyword,
            @Param("type") HrMovementType type,
            @Param("status") HrMovementStatus status,
            @Param("workforceGroup") HrWorkforceGroup workforceGroup,
            @Param("departmentId") String departmentId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to,
            @Param("recordType") String recordType,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"employee", "employee.employment", "employee.employment.department",
            "employee.employment.position", "employee.employment.workingCondition", "employee.identity",
            "employee.insurance", "employee.contact", "fromDepartment", "toDepartment", "fromPosition", "toPosition",
            "fromWorkingCondition", "toWorkingCondition", "correctionOfMovement"})
    Page<HrEmployeeMovement> findByEmployee_IdOrderByEffectiveDateDesc(String employeeId, Pageable pageable);

    List<HrEmployeeMovement> findAllByImportBatch_Id(String batchId);

    @Query("""
            select count(movement) from HrEmployeeMovement movement
            where movement.employee.id in :employeeIds
              and (movement.importBatch is null or movement.importBatch.id <> :batchId)
            """)
    long countDownstreamMovements(Collection<String> employeeIds, String batchId);

    Optional<HrEmployeeMovement> findByIdempotencyKey(String idempotencyKey);

    boolean existsByEmployee_IdAndStatus(String employeeId, HrMovementStatus status);

    boolean existsByStatus(HrMovementStatus status);

    long countByEmployee_Id(String employeeId);

    long countByEmployee_IdAndStatusAndMovementType(
            String employeeId, HrMovementStatus status, HrMovementType movementType);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select movement from HrEmployeeMovement movement where movement.employee.id = :employeeId and movement.status = :status and movement.movementType = :movementType")
    List<HrEmployeeMovement> findByEmployeeAndStatusAndTypeForUpdate(
            @Param("employeeId") String employeeId,
            @Param("status") HrMovementStatus status,
            @Param("movementType") HrMovementType movementType
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {
            "employee", "employee.employment", "employee.employment.department",
            "employee.employment.position", "employee.employment.workingCondition",
            "employee.identity", "employee.insurance", "employee.contact",
            "fromDepartment", "toDepartment", "fromPosition", "toPosition",
            "fromWorkingCondition", "toWorkingCondition", "correctionOfMovement"
    })
    @Query("select movement from HrEmployeeMovement movement where movement.id = :id")
    Optional<HrEmployeeMovement> findByIdForUpdate(@Param("id") String id);

    @EntityGraph(attributePaths = {
            "employee", "employee.employment", "employee.employment.department",
            "employee.employment.position", "employee.employment.workingCondition",
            "fromDepartment", "toDepartment", "fromPosition", "toPosition",
            "fromWorkingCondition", "toWorkingCondition", "correctionOfMovement"
    })
    @Query("select movement from HrEmployeeMovement movement where movement.id = :id")
    Optional<HrEmployeeMovement> findByIdForProjection(@Param("id") String id);

    @EntityGraph(attributePaths = {
            "employee", "employee.employment", "employee.employment.department",
            "employee.employment.position", "employee.employment.workingCondition",
            "fromDepartment", "toDepartment", "fromPosition", "toPosition",
            "fromWorkingCondition", "toWorkingCondition"
    })
    @Query("""
            select movement from HrEmployeeMovement movement
            where movement.status = :status
              and movement.movementType in :types
              and movement.effectiveDate <= :periodEnd
            order by movement.effectiveDate asc, movement.createdAt asc, movement.id asc
            """)
    List<HrEmployeeMovement> findConfirmedForSnapshot(
            @Param("status") HrMovementStatus status,
            @Param("types") Collection<HrMovementType> types,
            @Param("periodEnd") LocalDate periodEnd
    );

    @EntityGraph(attributePaths = {
            "employee", "employee.employment", "employee.employment.department",
            "employee.employment.position", "employee.employment.workingCondition",
            "fromDepartment", "toDepartment", "fromPosition", "toPosition",
            "fromWorkingCondition", "toWorkingCondition", "correctionOfMovement"
    })
    @Query("""
            select movement from HrEmployeeMovement movement
            where movement.status = :status
              and movement.movementType in :types
            order by movement.effectiveDate asc, movement.createdAt asc, movement.id asc
            """)
    List<HrEmployeeMovement> findConfirmedForProjection(
            @Param("status") HrMovementStatus status,
            @Param("types") Collection<HrMovementType> types
    );

    boolean existsByCorrectionOfMovement_IdAndStatus(String correctionOfMovementId, HrMovementStatus status);

    @Query("""
            select movement.correctionOfMovement.id from HrEmployeeMovement movement
            where movement.status = :status
              and movement.correctionOfMovement.id in :movementIds
            """)
    Set<String> findCorrectionTargetIds(
            @Param("movementIds") Collection<String> movementIds,
            @Param("status") HrMovementStatus status
    );

    @Query("""
            select (count(movement) > 0) from HrEmployeeMovement movement
            where movement.employee.id = :employeeId
              and movement.status = :status
              and movement.sourceKind = :sourceKind
              and movement.id <> :excludedMovementId
              and movement.effectiveDate >= :effectiveDate
            """)
    boolean existsConfirmedManualMovementAtOrAfter(
            @Param("employeeId") String employeeId,
            @Param("status") HrMovementStatus status,
            @Param("sourceKind") HrMovementSourceKind sourceKind,
            @Param("excludedMovementId") String excludedMovementId,
            @Param("effectiveDate") LocalDate effectiveDate
    );

    @EntityGraph(attributePaths = {
            "employee",
            "fromDepartment",
            "toDepartment",
            "fromPosition",
            "toPosition",
            "fromWorkingCondition",
            "toWorkingCondition"
    })
    @Query("""
            select movement from HrEmployeeMovement movement
            where movement.status = :status
              and movement.movementType in :types
              and movement.effectiveDate between :from and :to
            order by movement.effectiveDate asc, movement.createdAt asc, movement.id asc
            """)
    List<HrEmployeeMovement> findConfirmedForExport(
            @Param("status") HrMovementStatus status,
            @Param("types") Collection<HrMovementType> types,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to
    );
}

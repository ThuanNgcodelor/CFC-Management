package com.cfc.system.hr.repository;

import com.cfc.system.hr.entity.HrProductionAttendanceShift;
import com.cfc.system.hr.enums.HrAttendanceImportStatus;
import com.cfc.system.hr.enums.HrAttendancePolicyGroup;
import com.cfc.system.hr.enums.HrAttendanceResolutionType;
import com.cfc.system.hr.enums.HrProductionAttendanceShiftStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.time.LocalDate;

public interface HrProductionAttendanceShiftRepository extends HrRepository<HrProductionAttendanceShift, String> {
    Page<HrProductionAttendanceShift> findByImportIdAndActiveTrueOrderByEmployeeCodeAscWorkDateAsc(String importId, Pageable pageable);
    Page<HrProductionAttendanceShift> findByImportIdAndActiveTrueAndStatusOrderByEmployeeCodeAscWorkDateAsc(String importId, HrProductionAttendanceShiftStatus status, Pageable pageable);
    List<HrProductionAttendanceShift> findByImportIdAndActiveTrueOrderByEmployeeCodeAscWorkDateAsc(String importId);
    List<HrProductionAttendanceShift> findByImportIdAndActiveTrueAndEmployeeCodeOrderByWorkDateAsc(
            String importId, String employeeCode);

    @Query("""
            select shift from HrProductionAttendanceShift shift
            where shift.active = true and shift.employeeCode = :employeeCode
              and shift.workDate between :from and :through
              and shift.importId in (
                  select batch.id from HrProductionAttendanceImport batch
                  where batch.attendanceMonth between :fromMonth and :throughMonth and batch.status = :status
              )
            order by shift.workDate, shift.createdAt
            """)
    List<HrProductionAttendanceShift> findConfirmedEmployeeShiftsInRange(
            @Param("employeeCode") String employeeCode,
            @Param("from") LocalDate from, @Param("through") LocalDate through,
            @Param("fromMonth") String fromMonth, @Param("throughMonth") String throughMonth,
            @Param("status") HrAttendanceImportStatus status);

    @Query(value = """
            select distinct shift.employeeCode from HrProductionAttendanceShift shift
            where shift.importId = :importId and shift.active = true
              and (:keyword is null or lower(shift.employeeCode) like lower(concat('%', :keyword, '%'))
                   or lower(shift.employeeName) like lower(concat('%', :keyword, '%')))
            """, countQuery = """
            select count(distinct shift.employeeCode) from HrProductionAttendanceShift shift
            where shift.importId = :importId and shift.active = true
              and (:keyword is null or lower(shift.employeeCode) like lower(concat('%', :keyword, '%'))
                   or lower(shift.employeeName) like lower(concat('%', :keyword, '%')))
            """)
    Page<String> findDistinctEmployeeCodes(@Param("importId") String importId,
                                           @Param("keyword") String keyword,
                                           Pageable pageable);

    @Query("""
            select shift from HrProductionAttendanceShift shift
            where shift.importId = :importId and shift.active = true and shift.employeeCode in :employeeCodes
            order by shift.employeeCode, shift.workDate
            """)
    List<HrProductionAttendanceShift> findActiveByImportIdAndEmployeeCodeIn(
            @Param("importId") String importId, @Param("employeeCodes") List<String> employeeCodes);
    List<HrProductionAttendanceShift> findAllByIdIn(List<String> ids);
    long countByImportIdAndActiveTrueAndStatus(String importId, HrProductionAttendanceShiftStatus status);

    @Query("""
            select shift from HrProductionAttendanceShift shift
            where shift.active = true and shift.importId in (
                select batch.id from HrProductionAttendanceImport batch
                where batch.attendanceMonth = :month and batch.status = :importStatus
            )
            order by shift.employeeCode, shift.workDate, shift.createdAt
            """)
    List<HrProductionAttendanceShift> findActiveByAttendanceMonthAndImportStatus(
            @Param("month") String month,
            @Param("importStatus") HrAttendanceImportStatus importStatus);

    @Query("""
            select distinct shift.importId from HrProductionAttendanceShift shift
            where shift.active = true and shift.importId in :importIds
              and shift.policyGroup = :policyGroup
            """)
    List<String> findActiveImportIdsByPolicyGroup(
            @Param("importIds") List<String> importIds,
            @Param("policyGroup") HrAttendancePolicyGroup policyGroup);

    @Query("""
            select distinct shift.employeeCode from HrProductionAttendanceShift shift
            where shift.active = true and shift.importId in :importIds
              and shift.policyGroup = :policyGroup
            """)
    List<String> findActiveEmployeeCodesByImportIdsAndPolicyGroup(
            @Param("importIds") List<String> importIds,
            @Param("policyGroup") HrAttendancePolicyGroup policyGroup);

    @Query("""
            select shift from HrProductionAttendanceShift shift
            where shift.importId = :importId and shift.active = true
              and (:status is null or shift.status = :status)
              and (:policyGroup is null or shift.policyGroup = :policyGroup)
              and (:incidentOnly = false or shift.incidentId is not null)
              and (:employeeCode is null or shift.employeeCode = :employeeCode)
            order by shift.employeeCode, shift.workDate
            """)
    Page<HrProductionAttendanceShift> searchActive(
            @Param("importId") String importId,
            @Param("status") HrProductionAttendanceShiftStatus status,
            @Param("policyGroup") HrAttendancePolicyGroup policyGroup,
            @Param("incidentOnly") boolean incidentOnly,
            @Param("employeeCode") String employeeCode,
            Pageable pageable);

    @Query("""
            select shift from HrProductionAttendanceShift shift
            where shift.active = true and shift.importId <> :importId
              and shift.checkInPunchId is not null and shift.checkOutPunchId is not null
              and (shift.checkInPunchId in :punchIds or shift.checkOutPunchId in :punchIds)
            """)
    List<HrProductionAttendanceShift> findOtherActiveCompleteShiftsUsingPunches(
            @Param("importId") String importId, @Param("punchIds") List<String> punchIds);

    @Query("""
            select shift from HrProductionAttendanceShift shift
            where shift.importId = :importId and shift.active = true and shift.id <> :shiftId
              and (shift.resolutionType = :manualResolution
                   or (shift.checkInPunchId is not null and shift.checkOutPunchId is not null))
              and (shift.checkInPunchId in :punchIds or shift.checkOutPunchId in :punchIds)
            """)
    List<HrProductionAttendanceShift> findOtherActiveShiftsUsingPunches(
            @Param("importId") String importId,
            @Param("shiftId") String shiftId,
            @Param("manualResolution") HrAttendanceResolutionType manualResolution,
            @Param("punchIds") List<String> punchIds);

    @Modifying(flushAutomatically = true)
    @Query("""
            update HrProductionAttendanceShift shift set shift.active = false
            where shift.importId = :importId and shift.active = true
              and shift.resolutionType <> :manualResolution
            """)
    void deactivateDerivedByImportId(@Param("importId") String importId,
                                     @Param("manualResolution") HrAttendanceResolutionType manualResolution);

    @Modifying(flushAutomatically = true)
    @Query("""
            update HrProductionAttendanceShift shift set shift.active = false
            where shift.importId = :importId and shift.employeeCode = :employeeCode and shift.active = true
              and shift.resolutionType <> :manualResolution
            """)
    void deactivateDerivedByImportIdAndEmployeeCode(
            @Param("importId") String importId,
            @Param("employeeCode") String employeeCode,
            @Param("manualResolution") HrAttendanceResolutionType manualResolution);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from HrProductionAttendanceShift shift where shift.importId = :importId")
    void deleteByImportId(@Param("importId") String importId);
}

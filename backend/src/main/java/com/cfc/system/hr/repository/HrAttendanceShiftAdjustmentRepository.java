package com.cfc.system.hr.repository;

import com.cfc.system.hr.entity.HrAttendanceShiftAdjustment;

import java.util.List;

public interface HrAttendanceShiftAdjustmentRepository extends HrRepository<HrAttendanceShiftAdjustment, String> {
    List<HrAttendanceShiftAdjustment> findByShiftIdOrderByCreatedAtDesc(String shiftId);
    List<HrAttendanceShiftAdjustment> findByShiftIdInOrderByCreatedAtDesc(List<String> shiftIds);
}

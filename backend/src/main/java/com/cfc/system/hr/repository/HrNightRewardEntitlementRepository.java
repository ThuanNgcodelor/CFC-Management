package com.cfc.system.hr.repository;

import com.cfc.system.hr.entity.HrNightRewardEntitlement;
import com.cfc.system.hr.enums.HrNightRewardEntitlementStatus;
import com.cfc.system.hr.enums.HrNightRewardTrack;

import java.util.Collection;
import java.util.List;

public interface HrNightRewardEntitlementRepository extends HrRepository<HrNightRewardEntitlement, String> {
    List<HrNightRewardEntitlement> findByProgramIdAndEmployeeIdAndStatus(String programId, String employeeId,
                                                                          HrNightRewardEntitlementStatus status);
    List<HrNightRewardEntitlement> findByProgramIdAndEmployeeIdInAndStatus(String programId,
                                                                            Collection<String> employeeIds,
                                                                            HrNightRewardEntitlementStatus status);
    boolean existsByProgramIdAndEmployeeIdAndTrackCodeAndQualifiedMonthsAtMaturityAndStatus(
            String programId, String employeeId, HrNightRewardTrack trackCode, int qualifiedMonthsAtMaturity,
            HrNightRewardEntitlementStatus status);
}

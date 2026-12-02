package com.cfc.system.hr.repository;

import com.cfc.system.hr.entity.HrNightRewardLedgerEntry;
import com.cfc.system.hr.enums.HrNightRewardLedgerEntryType;
import com.cfc.system.hr.enums.HrNightRewardTrack;

import java.util.List;

public interface HrNightRewardLedgerEntryRepository extends HrRepository<HrNightRewardLedgerEntry, String> {
    List<HrNightRewardLedgerEntry> findByQualificationIdAndTrackCodeAndEntryType(
            String qualificationId, HrNightRewardTrack trackCode, HrNightRewardLedgerEntryType entryType);
    List<HrNightRewardLedgerEntry> findByProgramIdAndEmployeeIdAndTrackCodeOrderByCreatedAtAsc(
            String programId, String employeeId, HrNightRewardTrack trackCode);
    List<HrNightRewardLedgerEntry> findByQualificationId(String qualificationId);
}

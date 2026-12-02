package com.cfc.system.hr.repository;

import com.cfc.system.hr.entity.HrPayrollTestRecipient;

import java.util.Optional;

public interface HrPayrollTestRecipientRepository extends HrRepository<HrPayrollTestRecipient, String> {
    Optional<HrPayrollTestRecipient> findByUserId(String userId);
    Optional<HrPayrollTestRecipient> findByLinkTokenHashAndStatus(String linkTokenHash, String status);
}

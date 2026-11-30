package com.booking.system.office.repository;

import com.booking.system.office.entity.OfficeApprovalPolicy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface OfficeApprovalPolicyRepository extends JpaRepository<OfficeApprovalPolicy, String> {
    List<OfficeApprovalPolicy> findByScopeKeyIn(Collection<String> scopeKeys);
}

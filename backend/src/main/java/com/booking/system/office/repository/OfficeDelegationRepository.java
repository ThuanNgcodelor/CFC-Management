package com.booking.system.office.repository;

import com.booking.system.office.entity.OfficeDelegation;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.time.LocalDate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface OfficeDelegationRepository extends JpaRepository<OfficeDelegation, String> {
    @Query("""
            select g from OfficeDelegation g where g.delegatorUserId = :delegator and g.revokedAt is null
              and g.startDate <= :end and g.endDate >= :start
            """)
    List<OfficeDelegation> findActiveOverlapping(String delegator, LocalDate start, LocalDate end);

    Page<OfficeDelegation> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<OfficeDelegation> findByDelegatorUserIdOrDelegateUserIdOrderByCreatedAtDesc(
            String delegator, String delegate, Pageable pageable);
}

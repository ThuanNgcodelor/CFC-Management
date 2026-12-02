package com.cfc.system.health.repository;

import com.cfc.system.health.entity.HealthAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HealthAuditRepository extends JpaRepository<HealthAuditEvent, String> { }

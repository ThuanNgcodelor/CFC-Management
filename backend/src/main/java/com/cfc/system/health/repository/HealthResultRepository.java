package com.cfc.system.health.repository;
import com.cfc.system.health.entity.HealthResult;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;
public interface HealthResultRepository extends JpaRepository<HealthResult,String> {
    List<HealthResult> findByVisitIdIn(Collection<String> visitIds);
}

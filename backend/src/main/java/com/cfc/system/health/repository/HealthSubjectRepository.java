package com.cfc.system.health.repository;
import com.cfc.system.health.entity.HealthSubject;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;
public interface HealthSubjectRepository extends JpaRepository<HealthSubject,String> {
    List<HealthSubject> findByEmployeeIdIn(Collection<String> employeeIds);
}

package com.cfc.system.hr.repository;

import com.cfc.system.hr.entity.HrEmployeeContact;

import java.util.Collection;
import java.util.List;

public interface HrEmployeeContactRepository extends HrRepository<HrEmployeeContact, String> {
    List<HrEmployeeContact> findAllByEmployeeIdIn(Collection<String> employeeIds);
}

package com.booking.system.hr.repository;

import com.booking.system.hr.entity.HrEmployeeContact;

import java.util.Collection;
import java.util.List;

public interface HrEmployeeContactRepository extends HrRepository<HrEmployeeContact, String> {
    List<HrEmployeeContact> findAllByEmployeeIdIn(Collection<String> employeeIds);
}

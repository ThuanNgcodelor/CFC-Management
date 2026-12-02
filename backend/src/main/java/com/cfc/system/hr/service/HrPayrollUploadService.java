package com.cfc.system.hr.service;

import com.cfc.system.hr.api.dto.HrPayrollDtos;
import com.cfc.system.hr.enums.HrPayrollType;
import com.cfc.system.hr.importer.HrImportActor;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Parsing and workbook I/O must complete before the persistence transaction opens. */
@Service
@RequiredArgsConstructor
public class HrPayrollUploadService {
    private final HrPayrollWorkbookParser standard;
    private final HrLeadershipPayrollParser leadership;
    private final HrPayrollService persistence;
    public HrPayrollDtos.ImportResponse upload(String name, byte[] bytes, HrPayrollType type, HrImportActor actor) {
        var parsed = type == HrPayrollType.LEADERSHIP ? leadership.parse(bytes) : standard.parse(bytes);
        return persistence.persist(name, parsed, type, actor);
    }
}

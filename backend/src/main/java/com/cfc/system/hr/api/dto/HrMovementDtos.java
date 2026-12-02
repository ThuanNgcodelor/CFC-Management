package com.cfc.system.hr.api.dto;

import com.cfc.system.hr.enums.HrMovementStatus;
import com.cfc.system.hr.enums.HrMovementType;
import com.cfc.system.hr.enums.HrWorkforceGroup;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

public final class HrMovementDtos {
    private HrMovementDtos() { }

    public record SearchRequest(
            String keyword,
            HrMovementType type,
            HrMovementStatus status,
            HrWorkforceGroup workforceGroup,
            String departmentId,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            String recordType
    ) { }
}

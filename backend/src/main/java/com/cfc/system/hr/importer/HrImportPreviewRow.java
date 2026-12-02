package com.cfc.system.hr.importer;

import com.cfc.system.hr.enums.HrImportRowStatus;

import java.util.List;

public record HrImportPreviewRow(
        int sourceRowNumber,
        HrImportRowStatus status,
        HrBaselineRowData data,
        List<HrImportIssue> issues
) {
    public HrImportPreviewRow {
        issues = List.copyOf(issues);
    }
}

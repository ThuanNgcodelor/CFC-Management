package com.cfc.system.office.api;

import com.cfc.system.office.service.OfficeImportService.ImportResult;
import com.cfc.system.office.service.OfficeImportService.PreviewRow;

import java.util.List;

public final class OfficeImportDtos {
    private OfficeImportDtos() {
    }

    public record PreviewResponse(List<PreviewRow> rows, long validCount, long errorCount) {
    }

    public record ConfirmResponse(String batchId, int importedRows) {
        public static ConfirmResponse from(ImportResult result) {
            return new ConfirmResponse(result.batchId(), result.importedRows());
        }
    }
}

package com.cfc.system.office.api;

import java.time.LocalDate;
import java.util.List;

public class OfficeViewDtos {
    private OfficeViewDtos() {
    }

    public record OfficePublicAttachment(String id, String fileName, String contentType, long sizeBytes) {
    }

    public record OfficePublicDocumentView(
            String title, String typeName, String documentNumber, String senderUnit, String senderDepartment,
            LocalDate senderDate, String content, String note, LocalDate issueDate, LocalDate effectiveDate,
            LocalDate expiryDate, List<OfficePublicAttachment> attachments) {
    }
}

package com.cfc.system.platform.officeview;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public record OfficeViewLinkSettings(
        @Value("${app.office.view-link.secret:}") String secret,
        @Value("${app.office.view-link.expiry-days:30}") int expiryDays) {
    public void requireConfigured() {
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("OFFICE_VIEW_LINK_SECRET chưa được cấu hình (cần tối thiểu 32 byte).");
        }
    }
}

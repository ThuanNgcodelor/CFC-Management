package com.cfc.system.office.api;

import com.cfc.system.account.entity.User;
import com.cfc.system.dto.ApiResponse;
import com.cfc.system.office.api.OfficeDocumentDtos.PageResult;
import com.cfc.system.office.api.OfficeTaskReportDtos.TaskReportRow;
import com.cfc.system.office.service.OfficeTaskReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lives under /api/v1/office/** so the existing APP_OFFICE SecurityConfig rule already protects it. */
@RestController
@RequestMapping("/api/v1/office/tasks")
@RequiredArgsConstructor
public class OfficeTaskReportController {

    private final OfficeTaskReportService report;

    @GetMapping("/report")
    public ApiResponse<PageResult<TaskReportRow>> report(
            @AuthenticationPrincipal User user, @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month, @RequestParam(required = false) String departmentId,
            @RequestParam(required = false) String assigneeUserId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(report.report(user, year, month, departmentId, assigneeUserId,
                OfficePaging.page(page), OfficePaging.size(size)), "Thành công");
    }
}

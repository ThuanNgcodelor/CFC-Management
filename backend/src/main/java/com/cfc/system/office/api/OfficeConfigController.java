package com.cfc.system.office.api;

import com.cfc.system.account.entity.User;
import com.cfc.system.dto.ApiResponse;
import com.cfc.system.office.api.OfficeConfigDtos.*;
import com.cfc.system.office.api.OfficeDocumentDtos.PageResult;
import com.cfc.system.office.service.OfficeConfigService;
import com.cfc.system.office.service.OfficeDelegationService;
import com.cfc.system.office.service.OfficeDirectory;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/office")
@RequiredArgsConstructor
public class OfficeConfigController {

    private final OfficeConfigService config;
    private final OfficeDelegationService delegations;
    private final OfficeDirectory directory;

    @GetMapping("/config")
    public ApiResponse<ConfigResponse> config(@AuthenticationPrincipal User user) {
        return ok(config.config(user));
    }

    @GetMapping("/users")
    public ApiResponse<List<Person>> users(@RequestParam(defaultValue = "") String q) {
        return ok(directory.search(q));
    }

    @GetMapping("/default-approver")
    public ApiResponse<DefaultApproverResponse> defaultApprover(@RequestParam String storageId,
                                                                @RequestParam String typeId) {
        return ok(config.defaultApproverPerson(storageId, typeId));
    }

    @PostMapping("/storages")
    public ApiResponse<StorageResponse> createStorage(@AuthenticationPrincipal User user,
                                                      @Valid @RequestBody StorageRequest request) {
        return ok(config.saveStorage(user, null, request));
    }

    @PutMapping("/storages/{id}")
    public ApiResponse<StorageResponse> updateStorage(@AuthenticationPrincipal User user, @PathVariable String id,
                                                      @Valid @RequestBody StorageRequest request) {
        return ok(config.saveStorage(user, id, request));
    }

    @GetMapping("/storages/{id}/members")
    public ApiResponse<List<MemberResponse>> members(@AuthenticationPrincipal User user, @PathVariable String id) {
        return ok(config.members(user, id));
    }

    @PutMapping("/storages/{id}/members")
    public ApiResponse<List<MemberResponse>> replaceMembers(@AuthenticationPrincipal User user, @PathVariable String id,
                                                            @Valid @RequestBody MembersRequest request) {
        return ok(config.replaceMembers(user, id, request));
    }

    @PostMapping("/catalogs")
    public ApiResponse<CatalogResponse> createCatalog(@AuthenticationPrincipal User user,
                                                      @Valid @RequestBody CatalogRequest request) {
        return ok(config.saveCatalog(user, null, request));
    }

    @PutMapping("/catalogs/{id}")
    public ApiResponse<CatalogResponse> updateCatalog(@AuthenticationPrincipal User user, @PathVariable String id,
                                                      @Valid @RequestBody CatalogRequest request) {
        return ok(config.saveCatalog(user, id, request));
    }

    @GetMapping("/catalogs/{id}/members")
    public ApiResponse<List<CatalogMemberResponse>> catalogMembers(@AuthenticationPrincipal User user,
                                                                    @PathVariable String id) {
        return ok(config.catalogMembers(user, id));
    }

    @PutMapping("/catalogs/{id}/members")
    public ApiResponse<List<CatalogMemberResponse>> replaceCatalogMembers(@AuthenticationPrincipal User user,
                                                                          @PathVariable String id,
                                                                          @Valid @RequestBody CatalogMembersRequest request) {
        return ok(config.replaceCatalogMembers(user, id, request));
    }

    @PostMapping("/books")
    public ApiResponse<BookResponse> createBook(@AuthenticationPrincipal User user,
                                                @Valid @RequestBody BookRequest request) {
        return ok(config.saveBook(user, null, request));
    }

    @PutMapping("/books/{id}")
    public ApiResponse<BookResponse> updateBook(@AuthenticationPrincipal User user, @PathVariable String id,
                                                @Valid @RequestBody BookRequest request) {
        return ok(config.saveBook(user, id, request));
    }

    @GetMapping("/approval-policies")
    public ApiResponse<List<PolicyResponse>> policies(@AuthenticationPrincipal User user) {
        return ok(config.policies(user));
    }

    @PutMapping("/approval-policies")
    public ApiResponse<List<PolicyResponse>> savePolicy(@AuthenticationPrincipal User user,
                                                        @Valid @RequestBody PolicyRequest request) {
        return ok(config.savePolicy(user, request));
    }

    @GetMapping("/delegations")
    public ApiResponse<PageResult<DelegationResponse>> delegations(@AuthenticationPrincipal User user,
                                                                   @RequestParam(defaultValue = "0") int page,
                                                                   @RequestParam(defaultValue = "20") int size) {
        return ok(delegations.list(user, OfficePaging.page(page), OfficePaging.size(size)));
    }

    @PostMapping("/delegations")
    public ApiResponse<DelegationResponse> delegate(@AuthenticationPrincipal User user,
                                                    @Valid @RequestBody DelegationRequest request) {
        return ok(delegations.create(user, request));
    }

    @PostMapping("/delegations/{id}/revoke")
    public ApiResponse<Void> revoke(@AuthenticationPrincipal User user, @PathVariable String id) {
        delegations.revoke(user, id);
        return ok(null);
    }

    private static <T> ApiResponse<T> ok(T data) {
        return ApiResponse.success(data, "Thành công");
    }
}

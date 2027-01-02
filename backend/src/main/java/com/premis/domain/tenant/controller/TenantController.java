package com.premis.domain.tenant.controller;

/*
 * 1222_김주형_임차인 API 생성 (API-27~31)
 * 0102_김주형_임차인 상세에서 역할별로 연락처·계좌를 가리도록 역할 전달
 */

import com.premis.domain.building.dto.ActiveResponse;
import com.premis.domain.building.dto.ActiveUpdateRequest;
import com.premis.domain.building.dto.IdResponse;
import com.premis.domain.tenant.dto.TenantCreateResponse;
import com.premis.domain.tenant.dto.TenantDetailResponse;
import com.premis.domain.tenant.dto.TenantResponse;
import com.premis.domain.tenant.dto.TenantSaveRequest;
import com.premis.domain.tenant.service.TenantService;
import com.premis.global.common.ApiResponse;
import com.premis.global.common.PageResponse;
import com.premis.global.security.Role;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// 접근 권한은 ApiPermissions에서 관리한다 (조회: 경영진·PM·회계, 등록·수정·사용 중지: PM)
@RestController
public class TenantController {

    private final TenantService tenantService;

    public TenantController(TenantService tenantService) {
        this.tenantService = tenantService;
    }

    @GetMapping("/api/tenants")
    public ApiResponse<PageResponse<TenantResponse>> getTenants(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.ok(tenantService.getTenants(keyword, isActive, page, size));
    }

    @GetMapping("/api/tenants/{tenantId}")
    public ApiResponse<TenantDetailResponse> getTenant(@PathVariable Long tenantId,
                                                       Authentication authentication) {
        return ApiResponse.ok(tenantService.getTenant(tenantId, roleOf(authentication)));
    }

    @PostMapping("/api/tenants")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<TenantCreateResponse> createTenant(@Valid @RequestBody TenantSaveRequest request) {
        return ApiResponse.ok(tenantService.createTenant(request));
    }

    @PutMapping("/api/tenants/{tenantId}")
    public ApiResponse<IdResponse> updateTenant(@PathVariable Long tenantId,
                                                @Valid @RequestBody TenantSaveRequest request) {
        return ApiResponse.ok(tenantService.updateTenant(tenantId, request));
    }

    @PatchMapping("/api/tenants/{tenantId}/active")
    public ApiResponse<ActiveResponse> changeTenantActive(@PathVariable Long tenantId,
                                                         @Valid @RequestBody ActiveUpdateRequest request) {
        return ApiResponse.ok(tenantService.changeTenantActive(tenantId, request.isActive()));
    }

    // 로그인한 사람의 업무 역할은 하나다. 찾지 못하면 null이고, 이때는 모두 가린다
    private Role roleOf(Authentication authentication) {
        for (Role role : Role.values()) {
            if (authentication.getAuthorities().contains(role.authority())) {
                return role;
            }
        }
        return null;
    }
}

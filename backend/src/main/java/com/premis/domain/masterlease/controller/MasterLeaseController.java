package com.premis.domain.masterlease.controller;

/*
 * 1224_김주형_마스터리스 API 생성 (API-95~97)
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.masterlease.dto.MasterLeaseCreateRequest;
import com.premis.domain.masterlease.dto.MasterLeaseCreateResponse;
import com.premis.domain.masterlease.dto.MasterLeaseDetailResponse;
import com.premis.domain.masterlease.dto.MasterLeaseResponse;
import com.premis.domain.masterlease.service.MasterLeaseService;
import com.premis.global.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 접근 권한은 ApiPermissions에서 관리한다 (조회: 경영진·PM·회계, 등록: PM)
@RestController
public class MasterLeaseController {

    private final MasterLeaseService masterLeaseService;

    public MasterLeaseController(MasterLeaseService masterLeaseService) {
        this.masterLeaseService = masterLeaseService;
    }

    @PostMapping("/api/buildings/{buildingId}/master-leases")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MasterLeaseCreateResponse> createMasterLease(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long buildingId,
            @Valid @RequestBody MasterLeaseCreateRequest request) {
        return ApiResponse.ok(masterLeaseService.createMasterLease(jwt, buildingId, request));
    }

    @GetMapping("/api/buildings/{buildingId}/master-leases")
    public ApiResponse<List<MasterLeaseResponse>> getMasterLeases(
            @PathVariable Long buildingId,
            @RequestParam(required = false) ApprovalStatus approvalStatus) {
        return ApiResponse.ok(masterLeaseService.getMasterLeases(buildingId, approvalStatus));
    }

    @GetMapping("/api/master-leases/{masterLeaseId}")
    public ApiResponse<MasterLeaseDetailResponse> getMasterLease(@PathVariable Long masterLeaseId) {
        return ApiResponse.ok(masterLeaseService.getMasterLease(masterLeaseId));
    }
}

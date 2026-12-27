package com.premis.domain.masterlease.controller;

/*
 * 1224_김주형_마스터리스 API 생성 (API-95~97)
 * 1227_김주형_계약서 첨부, 다운로드 API 추가 (API-98, 99)
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.contract.dto.ContractFile;
import com.premis.domain.masterlease.dto.MasterLeaseCreateRequest;
import com.premis.domain.masterlease.dto.MasterLeaseCreateResponse;
import com.premis.domain.masterlease.dto.MasterLeaseDetailResponse;
import com.premis.domain.masterlease.dto.MasterLeaseFileResponse;
import com.premis.domain.masterlease.dto.MasterLeaseResponse;
import com.premis.domain.masterlease.service.MasterLeaseFileService;
import com.premis.domain.masterlease.service.MasterLeaseService;
import com.premis.global.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

// 접근 권한은 ApiPermissions에서 관리한다 (조회·다운로드: 경영진·PM·회계, 등록·첨부: PM)
@RestController
public class MasterLeaseController {

    private final MasterLeaseService masterLeaseService;
    private final MasterLeaseFileService masterLeaseFileService;

    public MasterLeaseController(MasterLeaseService masterLeaseService,
                                 MasterLeaseFileService masterLeaseFileService) {
        this.masterLeaseService = masterLeaseService;
        this.masterLeaseFileService = masterLeaseFileService;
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

    @PostMapping("/api/master-leases/{masterLeaseId}/file")
    public ApiResponse<MasterLeaseFileResponse> attachFile(@PathVariable Long masterLeaseId,
                                                           @RequestParam MultipartFile file) throws IOException {
        return ApiResponse.ok(masterLeaseFileService.attachFile(masterLeaseId, file.getBytes()));
    }

    @GetMapping("/api/master-leases/{masterLeaseId}/file")
    public ResponseEntity<Resource> downloadFile(@PathVariable Long masterLeaseId) {
        ContractFile file = masterLeaseFileService.getFile(masterLeaseId);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.fileName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(file.mediaType())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(file.resource());
    }
}

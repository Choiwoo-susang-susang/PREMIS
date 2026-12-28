package com.premis.domain.contract.controller;

/*
 * 1223_김주형_관리비 항목 목록 API 생성 (API-32)
 * 1223_김주형_계약 등록 API 추가 (API-33)
 * 1224_김주형_계약서 첨부, 다운로드 API 추가 (API-85, 86)
 * 1227_김주형_계약 목록 API 추가 (API-34)
 * 1228_김주형_계약 상세 API 추가 (API-35)
 */

import com.premis.domain.contract.dto.ContractCreateRequest;
import com.premis.domain.contract.dto.ContractCreateResponse;
import com.premis.domain.contract.dto.ContractDetailResponse;
import com.premis.domain.contract.dto.ContractFile;
import com.premis.domain.contract.dto.ContractFileResponse;
import com.premis.domain.contract.dto.ContractResponse;
import com.premis.domain.contract.dto.ContractSearchCondition;
import com.premis.domain.contract.dto.MgmtFeeItemResponse;
import com.premis.domain.contract.service.ContractFileService;
import com.premis.domain.contract.service.ContractQueryService;
import com.premis.domain.contract.service.ContractService;
import com.premis.global.common.ApiResponse;
import com.premis.global.common.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
public class ContractController {

    private final ContractService contractService;
    private final ContractFileService contractFileService;
    private final ContractQueryService contractQueryService;

    public ContractController(ContractService contractService, ContractFileService contractFileService,
                              ContractQueryService contractQueryService) {
        this.contractService = contractService;
        this.contractFileService = contractFileService;
        this.contractQueryService = contractQueryService;
    }

    @GetMapping("/api/mgmt-fee-items")
    public ApiResponse<List<MgmtFeeItemResponse>> getMgmtFeeItems(
            @RequestParam(required = false) Boolean isActive) {
        return ApiResponse.ok(contractService.getMgmtFeeItems(isActive));
    }

    @GetMapping("/api/contracts")
    public ApiResponse<PageResponse<ContractResponse>> getContracts(
            ContractSearchCondition condition,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.ok(contractQueryService.getContracts(condition, page, size));
    }

    @GetMapping("/api/contracts/{contractId}")
    public ApiResponse<ContractDetailResponse> getContract(@PathVariable Long contractId) {
        return ApiResponse.ok(contractQueryService.getContract(contractId));
    }

    @PostMapping("/api/contracts")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ContractCreateResponse> createContract(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ContractCreateRequest request) {
        return ApiResponse.ok(contractService.createContract(jwt, request));
    }

    @PostMapping("/api/contracts/{contractId}/file")
    public ApiResponse<ContractFileResponse> attachFile(@PathVariable Long contractId,
                                                        @RequestParam MultipartFile file) throws IOException {
        return ApiResponse.ok(contractFileService.attachFile(contractId, file.getBytes()));
    }

    @GetMapping("/api/contracts/{contractId}/file")
    public ResponseEntity<Resource> downloadFile(@PathVariable Long contractId) {
        ContractFile file = contractFileService.getFile(contractId);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.fileName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(file.mediaType())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(file.resource());
    }
}

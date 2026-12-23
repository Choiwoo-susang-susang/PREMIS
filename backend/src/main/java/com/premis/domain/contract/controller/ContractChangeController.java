package com.premis.domain.contract.controller;


/*
 * 1223_백종민_계약 갱신·변경·정정 결재 올리기 API 추가
 */

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.premis.domain.contract.dto.ContractChangeSubmitRequest;
import com.premis.domain.contract.dto.ContractChangeSubmitResponse;
import com.premis.domain.contract.service.ContractChangeService;
import com.premis.global.common.ApiResponse;

import jakarta.validation.Valid;


// 접근 권한은 ApiPremissions에서 관리한다 / PM역할
@RestController
public class ContractChangeController {

    private final ContractChangeService contractChangeService;

    public ContractChangeController(ContractChangeService contractChangeService){
        this.contractChangeService = contractChangeService;
    }

    @PostMapping("/api/contracts/{contractId}/change-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ContractChangeSubmitResponse> submit(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long contractId,
            @Valid @RequestBody ContractChangeSubmitRequest request) {
        return ApiResponse.ok(contractChangeService.submit(jwt, contractId, request));
    }

}

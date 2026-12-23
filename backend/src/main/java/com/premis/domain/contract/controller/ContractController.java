package com.premis.domain.contract.controller;

/*
 * 1223_김주형_관리비 항목 목록 API 생성 (API-32)
 */

import com.premis.domain.contract.dto.MgmtFeeItemResponse;
import com.premis.domain.contract.service.ContractService;
import com.premis.global.common.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 접근 권한은 ApiPermissions에서 관리한다 (조회 : 경영진.PM.회계)
@RestController
public class ContractController {

    private final ContractService contractService;

    public ContractController(ContractService contractService) {
        this.contractService = contractService;
    }

    @GetMapping("/api/mgmt-fee-items")
    public ApiResponse<List<MgmtFeeItemResponse>> getMgmtFeeItems(
            @RequestParam(required = false) Boolean isActive) {
        return ApiResponse.ok(contractService.getMgmtFeeItems(isActive));
    }
}

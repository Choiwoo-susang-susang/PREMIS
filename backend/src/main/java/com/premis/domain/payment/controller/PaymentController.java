package com.premis.domain.payment.controller;

/*
 * 1230_백종민_입금 목록과 입금에 연결할 청구를 조회하는 API 추가
 */

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.premis.domain.billing.dto.UnpaidInvoiceResponse;
import com.premis.domain.payment.dto.BankDepositResponse;
import com.premis.domain.payment.dto.BankDepositSearchCondition;
import com.premis.domain.payment.dto.PaymentCandidateCondition;
import com.premis.domain.payment.service.PaymentService;
import com.premis.global.common.ApiResponse;
import com.premis.global.common.PageResponse;

// 접근 권한은 ApiPermissions에서 관리한다 (조회: 경영진·PM·회계)
@RestController
@RequestMapping("/api")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/bank-deposits")
    public ApiResponse<PageResponse<BankDepositResponse>> deposits(
            BankDepositSearchCondition condition,
            @RequestParam(defaultValue = "0") int page) {
        return ApiResponse.ok(paymentService.getDeposits(condition, page));
    }

    @GetMapping("/bank-deposits/{depositId}/candidates")
    public ApiResponse<List<UnpaidInvoiceResponse>> candidates(
            @PathVariable Long depositId,
            PaymentCandidateCondition condition) {
        return ApiResponse.ok(paymentService.getCandidates(depositId, condition));
    }
}
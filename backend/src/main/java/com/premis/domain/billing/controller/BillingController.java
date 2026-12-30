package com.premis.domain.billing.controller;

/*
 * 1230_김주형_청구 목록, 상세 API 생성 (API-37, 38)
 */

import com.premis.domain.billing.dto.InvoiceDetailResponse;
import com.premis.domain.billing.dto.InvoiceListResponse;
import com.premis.domain.billing.entity.InvoiceStatus;
import com.premis.domain.billing.service.InvoiceQueryService;
import com.premis.global.common.ApiResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;

// 접근 권한은 ApiPermissions에서 관리한다 (경영진·PM·회계)
@RestController
public class BillingController {

    private final InvoiceQueryService invoiceQueryService;

    public BillingController(InvoiceQueryService invoiceQueryService) {
        this.invoiceQueryService = invoiceQueryService;
    }

    @GetMapping("/api/invoices")
    public ApiResponse<InvoiceListResponse> getInvoices(
            @RequestParam YearMonth month,
            @RequestParam(required = false) Long buildingId,
            @RequestParam(required = false) InvoiceStatus status,
            @RequestParam(required = false) Long tenantId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.ok(invoiceQueryService.getInvoices(month, buildingId, status, tenantId, page, size));
    }

    @GetMapping("/api/invoices/{invoiceId}")
    public ApiResponse<InvoiceDetailResponse> getInvoice(@PathVariable Long invoiceId) {
        return ApiResponse.ok(invoiceQueryService.getInvoice(invoiceId));
    }
}

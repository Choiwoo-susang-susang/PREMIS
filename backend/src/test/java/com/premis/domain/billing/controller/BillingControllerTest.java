package com.premis.domain.billing.controller;

/*
 * 1230_김주형_청구 목록, 상세 API 응답과 권한 테스트 생성
 */

import com.premis.domain.billing.dto.InvoiceListResponse;
import com.premis.domain.billing.entity.InvoiceStatus;
import com.premis.domain.billing.service.InvoiceQueryService;
import com.premis.global.config.CorsConfig;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import com.premis.global.security.Role;
import com.premis.global.security.SecurityConfig;
import com.premis.global.security.SecurityErrorHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BillingController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, CorsConfig.class})
class BillingControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private JwtDecoder jwtDecoder;
    @MockitoBean
    private InvoiceQueryService invoiceQueryService;

    @Test
    @DisplayName("조건을 그대로 넘기고 목록과 합계를 돌려준다")
    void returnsInvoices() throws Exception {
        given(invoiceQueryService.getInvoices(YearMonth.of(2027, 4), 1L, InvoiceStatus.UNPAID, 2L, 0, 20))
                .willReturn(new InvoiceListResponse(List.of(), 0, 20, 0, 0,
                        BigDecimal.TEN, BigDecimal.ONE, BigDecimal.valueOf(9)));

        mockMvc.perform(get("/api/invoices?month=2027-04&buildingId=1&status=UNPAID&tenantId=2")
                        .with(jwt().authorities(Role.ACCOUNTANT.authority())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unpaidAmount").value(9));
    }

    @Test
    @DisplayName("청구 월이 없거나 없는 상태면 400이다")
    void rejectsBadInput() throws Exception {
        for (String url : List.of("/api/invoices", "/api/invoices?month=2027-04&status=UNKNOWN")) {
            mockMvc.perform(get(url).with(jwt().authorities(Role.ACCOUNTANT.authority())))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(invoiceQueryService);
    }

    @Test
    @DisplayName("없는 청구면 404다")
    void returnsNotFound() throws Exception {
        given(invoiceQueryService.getInvoice(9L)).willThrow(new BusinessException(ErrorCode.INVOICE_NOT_FOUND));

        mockMvc.perform(get("/api/invoices/9").with(jwt().authorities(Role.PM.authority())))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("시스템 관리자는 청구를 볼 수 없다")
    void rejectsAdmin() throws Exception {
        for (String url : List.of("/api/invoices?month=2027-04", "/api/invoices/1")) {
            mockMvc.perform(get(url).with(jwt().authorities(Role.ADMIN.authority())))
                    .andExpect(status().isForbidden());
        }
    }
}

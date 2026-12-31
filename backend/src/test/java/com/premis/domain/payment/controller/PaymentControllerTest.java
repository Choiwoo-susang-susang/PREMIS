package com.premis.domain.payment.controller;

/*
 * 1230_백종민_입금 목록과 후보 조회 API의 응답 코드와 조건 전달을 확인하는 테스트 추가
 */

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.premis.domain.billing.dto.UnpaidInvoiceResponse;
import com.premis.domain.billing.entity.InvoiceStatus;
import com.premis.domain.payment.dto.BankDepositResponse;
import com.premis.domain.payment.dto.BankDepositSearchCondition;
import com.premis.domain.payment.dto.PaymentCandidateCondition;
import com.premis.domain.payment.dto.UnmatchedReason;
import com.premis.domain.payment.entity.DepositMatchStatus;
import com.premis.domain.payment.service.PaymentService;
import com.premis.global.common.PageResponse;
import com.premis.global.config.CorsConfig;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import com.premis.global.security.SecurityConfig;
import com.premis.global.security.SecurityErrorHandler;

@WebMvcTest(PaymentController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, CorsConfig.class})
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    // 테스트에서는 Keycloak에 접속하지 않도록 토큰 해석기를 가짜로 둔다
    @MockitoBean
    private JwtDecoder jwtDecoder;

    // 주소 → 서비스 전달만 확인하므로 서비스는 가짜로 둔다
    @MockitoBean
    private PaymentService paymentService;

    // 토큰이 없으면 401, 시스템 관리자는 업무 화면이 아니므로 403
    @Test
    void deposits_isBlocked_whenNoTokenOrAdmin() throws Exception {
        mockMvc.perform(get("/api/bank-deposits")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/bank-deposits").with(role("ADMIN"))).andExpect(status().isForbidden());
        verifyNoInteractions(paymentService);
    }

    // 회계가 열면 200과 입금 목록이 나온다
    @Test
    void deposits_returns200WithPage_whenAccountantRole() throws Exception {
        BankDepositResponse row = new BankDepositResponse(1L, LocalDate.of(2026, 12, 2), null, "홍길동",
                new BigDecimal("500000"), DepositMatchStatus.UNMATCHED, null, null, null, null,
                UnmatchedReason.NO_VIRTUAL_ACCOUNT, new BigDecimal("500000"), null);
        given(paymentService.getDeposits(any(), eq(0))).willReturn(new PageResponse<>(List.of(row), 0, 20, 1, 1));

        mockMvc.perform(get("/api/bank-deposits").with(role("ACCOUNTANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].depositId").value(1))
                .andExpect(jsonPath("$.data.content[0].depositDate").value("2026-12-02"))
                .andExpect(jsonPath("$.data.content[0].unmatchedReason").value("NO_VIRTUAL_ACCOUNT"))
                .andExpect(jsonPath("$.data.content[0].balance").value(500000))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    // 주소에 적은 조건을 그대로 서비스에 넘긴다
    @Test
    void deposits_passesConditions_whenQueryGiven() throws Exception {
        mockMvc.perform(get("/api/bank-deposits")
                        .param("matchStatus", "UNMATCHED")
                        .param("virtualAccountNo", "900100000001")
                        .param("from", "2026-12-01")
                        .param("to", "2026-12-31")
                        .param("uploadId", "7")
                        .param("page", "1")
                        .with(role("PM")))
                .andExpect(status().isOk());

        verify(paymentService).getDeposits(new BankDepositSearchCondition(DepositMatchStatus.UNMATCHED,
                "900100000001", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), 7L), 1);
    }

    // 없는 매칭 상태나 날짜가 아닌 값이면 400이고 서비스를 부르지 않는다
    @Test
    void deposits_returns400_whenValueUnknown() throws Exception {
        mockMvc.perform(get("/api/bank-deposits").param("matchStatus", "WAITING").with(role("PM")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("입력값을 확인해 주세요."));
        mockMvc.perform(get("/api/bank-deposits").param("from", "12월").with(role("PM")))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(paymentService);
    }

    // 후보를 열면 조건을 넘기고 청구월과 남은 금액이 나온다
    @Test
    void candidates_returns200WithUnpaid_whenConditionGiven() throws Exception {
        PaymentCandidateCondition condition = new PaymentCandidateCondition(null, 2L, "501", "다라");
        given(paymentService.getCandidates(1L, condition)).willReturn(List.of(new UnpaidInvoiceResponse(
                3L, 2L, "서초빌딩", "501", "다라상사", "900100000002", LocalDate.of(2026, 10, 1),
                LocalDate.of(2026, 10, 31), new BigDecimal("1100000"), new BigDecimal("100000"),
                InvoiceStatus.PARTIAL)));

        mockMvc.perform(get("/api/bank-deposits/1/candidates")
                        .param("buildingId", "2").param("unitNo", "501").param("companyName", "다라")
                        .with(role("ACCOUNTANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].invoiceId").value(3))
                .andExpect(jsonPath("$.data[0].billingMonth").value("2026-10"))
                .andExpect(jsonPath("$.data[0].unpaidAmount").value(1000000));
    }

    // 없는 입금이면 404와 안내 문구
    @Test
    void candidates_returns404_whenDepositMissing() throws Exception {
        given(paymentService.getCandidates(eq(999L), any()))
                .willThrow(new BusinessException(ErrorCode.DEPOSIT_NOT_FOUND));

        mockMvc.perform(get("/api/bank-deposits/999/candidates").with(role("EXECUTIVE")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("해당 입금을 찾을 수 없습니다."));
    }

    private RequestPostProcessor role(String role) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}

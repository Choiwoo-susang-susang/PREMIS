package com.premis.domain.approval.controller;

/*
 * 1221_백종민_결재함 목록·수신자 후보 주소의 응답 코드와 조건 전달 확인
 */

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.premis.domain.approval.dto.ApprovalResponse;
import com.premis.domain.approval.dto.ApproverResponse;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.approval.service.ApprovalService;
import com.premis.global.common.PageResponse;
import com.premis.global.config.CorsConfig;
import com.premis.global.security.SecurityConfig;
import com.premis.global.security.SecurityErrorHandler;

@WebMvcTest(ApprovalController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, CorsConfig.class})
class ApprovalControllerTest {

    @Autowired
    private MockMvc mockMvc;

    // 테스트에서는 Keycloak에 접속하지 않도록 토큰 해석기를 가짜로 둔다
    @MockitoBean
    private JwtDecoder jwtDecoder;

    // 주소 → 서비스 전달만 확인하므로 서비스는 가짜로 둔다
    @MockitoBean
    private ApprovalService approvalService;

    // 토큰 없이 결재함을 열면 401
    @Test
    void approvals_returns401_whenNoToken() throws Exception {
        mockMvc.perform(get("/api/approvals"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }

    // PM 토큰이면 200과 페이지 응답
    @Test
    void approvals_returns200WithPage_whenPmRole() throws Exception {
        ApprovalResponse row = new ApprovalResponse(100L, ApprovalType.CONTRACT_CHANGE, ApprovalStatus.PENDING,
                10L, null, null, 2L, "피엠", 7L, "경영진", null, null);
        given(approvalService.getApprovals(any(Jwt.class), any(), any(), any(), eq(0)))
                .willReturn(new PageResponse<>(List.of(row), 0, 20, 1, 1));

        mockMvc.perform(get("/api/approvals").with(role("PM")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].approvalId").value(100))
                .andExpect(jsonPath("$.data.content[0].assigneeName").value("경영진"))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    // 주소의 조건(상태·종류·보기·쪽)을 그대로 서비스에 넘긴다
    @Test
    void approvals_passesConditions_whenQueryGiven() throws Exception {
        given(approvalService.getApprovals(any(Jwt.class), any(), any(), any(), eq(1)))
                .willReturn(new PageResponse<>(List.of(), 1, 20, 0, 0));

        mockMvc.perform(get("/api/approvals")
                        .param("status", "REJECTED")
                        .param("type", "CONTRACT_CHANGE")
                        .param("box", "sent")
                        .param("page", "1")
                        .with(role("PM")))
                .andExpect(status().isOk());

        verify(approvalService).getApprovals(any(Jwt.class), eq(ApprovalStatus.REJECTED),
                eq(ApprovalType.CONTRACT_CHANGE), eq("sent"), eq(1));
    }

    // 없는 상태 값이면 400
    @Test
    void approvals_returns400_whenStatusUnknown() throws Exception {
        mockMvc.perform(get("/api/approvals").param("status", "WAITING").with(role("PM")))
                .andExpect(status().isBadRequest());
    }

    // 경영진·PM·회계 모두 수신자 후보를 받는다 (회계는 월마감 확정 때 고름)
    @Test
    void approvers_returns200_whenAccountantRole() throws Exception {
        given(approvalService.getApprovers()).willReturn(List.of(new ApproverResponse(1L, "김경영")));

        mockMvc.perform(get("/api/approvers").with(role("ACCOUNTANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].userId").value(1))
                .andExpect(jsonPath("$.data[0].name").value("김경영"));
    }

    // 시스템 관리자는 업무 화면이 아니므로 403
    @Test
    void approvers_returns403_whenAdminRole() throws Exception {
        mockMvc.perform(get("/api/approvers").with(role("ADMIN")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor role(String role) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
package com.premis.domain.approval.controller;

/*
 * 1221_백종민_결재함 목록·수신자 후보 주소의 응답 코드와 조건 전달 확인
 * 1222_백종민_결재 상세·승인·반려·기각 주소의 응답 코드 확인 추가
 * 1223_백종민_결재함 목록에 올린 종류와 대상 이름이 나오는지 확인하는 테스트 추가
 * 1224_백종민_결재 다시 올리기 API의 응답 코드 테스트 추가
 */

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.premis.domain.approval.dto.ApprovalDecisionRequest;
import com.premis.domain.approval.dto.ApprovalDetailResponse;
import com.premis.domain.approval.dto.ApprovalResponse;
import com.premis.domain.approval.dto.ApprovalResubmitResponse;
import com.premis.domain.approval.dto.ApproverResponse;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.approval.service.ApprovalResubmitService;
import com.premis.domain.approval.service.ApprovalService;
import com.premis.global.common.PageResponse;
import com.premis.global.config.CorsConfig;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import com.premis.global.security.SecurityConfig;
import com.premis.global.security.SecurityErrorHandler;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;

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

    @MockitoBean
    private ApprovalResubmitService approvalResubmitService;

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
        ApprovalResponse row = new ApprovalResponse(100L, ApprovalType.CONTRACT_CHANGE, "RENEWAL",
                "강남빌딩 302호 · 가나상사", ApprovalStatus.PENDING,
                10L, null, null, 2L, "피엠", 7L, "경영진", null, null);
        given(approvalService.getApprovals(any(Jwt.class), any(), any(), any(), eq(0)))
                .willReturn(new PageResponse<>(List.of(row), 0, 20, 1, 1));

        mockMvc.perform(get("/api/approvals").with(role("PM")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].approvalId").value(100))
                .andExpect(jsonPath("$.data.content[0].changeType").value("RENEWAL"))
                .andExpect(jsonPath("$.data.content[0].targetName").value("강남빌딩 302호 · 가나상사"))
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

    // 회계도 결재 상세를 볼 수 있다
    @Test
    void approval_returns200_whenAccountantRole() throws Exception {
        given(approvalService.getApproval(100L)).willReturn(detail(ApprovalStatus.PENDING));

        mockMvc.perform(get("/api/approvals/100").with(role("ACCOUNTANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.approvalId").value(100))
                .andExpect(jsonPath("$.data.events").isArray());
    }

    // 없는 결재면 404와 안내 문구
    @Test
    void approval_returns404_whenMissing() throws Exception {
        given(approvalService.getApproval(999L)).willThrow(new BusinessException(ErrorCode.APPROVAL_NOT_FOUND));

        mockMvc.perform(get("/api/approvals/999").with(role("PM")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("해당 결재를 찾을 수 없습니다."));
    }

    // 승인은 본문 없이도 된다 (의견은 선택)
    @Test
    void approve_returns200_whenNoBody() throws Exception {
        given(approvalService.approve(any(Jwt.class), eq(100L), isNull())).willReturn(detail(ApprovalStatus.APPROVED));

        mockMvc.perform(post("/api/approvals/100/approve").with(role("EXECUTIVE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));
    }

    // 반려 사유가 공백뿐이면 400이고 서비스를 부르지 않는다
    @Test
    void reject_returns400_whenReasonBlank() throws Exception {
        mockMvc.perform(post("/api/approvals/100/reject").with(role("EXECUTIVE"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.reason").value("사유를 입력해 주세요."));
        verifyNoInteractions(approvalService);
    }

    // 경영진이 사유를 적어 기각하면 200
    @Test
    void dismiss_returns200_whenReasonGiven() throws Exception {
        given(approvalService.dismiss(any(Jwt.class), eq(100L), eq("계약 안 함")))
                .willReturn(detail(ApprovalStatus.DISMISSED));

        mockMvc.perform(post("/api/approvals/100/dismiss").with(role("EXECUTIVE"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"계약 안 함\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DISMISSED"));
    }

    // 이미 처리된 결재면 409와 안내 문구
    @Test
    void approve_returns409_whenAlreadyDecided() throws Exception {
        given(approvalService.approve(any(Jwt.class), eq(100L), isNull()))
                .willThrow(new BusinessException(ErrorCode.APPROVAL_ALREADY_DECIDED));

        mockMvc.perform(post("/api/approvals/100/approve").with(role("EXECUTIVE")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이미 처리된 결재입니다."));
    }

    // PM은 승인 주소 자체를 부를 수 없다
    @Test
    void approve_returns403_whenPmRole() throws Exception {
        mockMvc.perform(post("/api/approvals/100/approve").with(role("PM")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(approvalService);
    }

    // PM이 고쳐서 다시 올리면 201과 새 결재 번호
    @Test
    void resubmit_returns201_whenPmRole() throws Exception {
        given(approvalResubmitService.resubmit(any(Jwt.class), eq(100L), any()))
                .willReturn(new ApprovalResubmitResponse(101L));

        resubmit("PM", "{\"newRent\":1100000}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.approvalId").value(101));
    }

    // 경영진은 다시 올릴 수 없고, 본문이 없으면 400
    @Test
    void resubmit_isBlocked_whenExecutiveOrNoBody() throws Exception {
        resubmit("EXECUTIVE", "{}").andExpect(status().isForbidden());
        resubmit("PM", "").andExpect(status().isBadRequest());
        verifyNoInteractions(approvalResubmitService);
    }

    // 고친 내용에 틀린 값이 있으면 400과 함께 항목마다 안내 문구가 나온다
    @Test
    void resubmit_returns400WithFields_whenValueMissing() throws Exception {
        given(approvalResubmitService.resubmit(any(Jwt.class), eq(100L), any())).willThrow(reasonMissing());

        resubmit("PM", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("입력값을 확인해 주세요."))
                .andExpect(jsonPath("$.data.reason").value("사유를 입력해 주세요."));
    }

    // 이미 다시 올린 결재면 409와 안내 문구
    @Test
    void resubmit_returns409_whenAlreadyResubmitted() throws Exception {
        given(approvalResubmitService.resubmit(any(Jwt.class), eq(100L), any()))
                .willThrow(new BusinessException(ErrorCode.APPROVAL_ALREADY_RESUBMITTED));

        resubmit("PM", "{}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이미 다시 올린 결재입니다."));
    }

    private ResultActions resubmit(String role, String body) throws Exception {
        return mockMvc.perform(post("/api/approvals/100/resubmit").with(role(role))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    // 사유를 비운 반려 요청으로 실제 검사 오류를 만든다
    private ConstraintViolationException reasonMissing() {
        return new ConstraintViolationException(Validation.buildDefaultValidatorFactory().getValidator()
                .validate(new ApprovalDecisionRequest(" ")));
    }

    private ApprovalDetailResponse detail(ApprovalStatus status) {
        return new ApprovalDetailResponse(100L, ApprovalType.CONTRACT_CHANGE, "RENEWAL", "강남빌딩 302호 · 가나상사",
                status, 10L, null, null, 2L, "피엠", 7L, "경영진", null, null, null, null, null, null, List.of());
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor role(String role) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
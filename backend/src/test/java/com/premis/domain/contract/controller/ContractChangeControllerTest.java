package com.premis.domain.contract.controller;

/*
 * 1223_백종민_계약 결재 올리기 API의 응답 코드 테스트 추가
 */

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

import com.premis.domain.contract.dto.ContractChangeSubmitResponse;
import com.premis.domain.contract.service.ContractChangeService;
import com.premis.global.config.CorsConfig;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import com.premis.global.security.SecurityConfig;
import com.premis.global.security.SecurityErrorHandler;

@WebMvcTest(ContractChangeController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, CorsConfig.class})
class ContractChangeControllerTest {

    private static final String RENEWAL = """
            {"changeType":"RENEWAL","newStart":"2027-01-01","newEnd":"2027-12-31","newRent":1200000,
             "mgmtItems":[{"itemId":1,"amount":200000}],"assigneeId":7}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private ContractChangeService contractChangeService;

    // PM이 올리면 201과 결재 번호
    @Test
    void submit_returns201_whenPmRole() throws Exception {
        given(contractChangeService.submit(any(Jwt.class), eq(10L), any()))
                .willReturn(new ContractChangeSubmitResponse(100L));

        submit("PM", RENEWAL)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.approvalId").value(100));
    }

    // 경영진은 상신할 수 없다
    @Test
    void submit_returns403_whenExecutiveRole() throws Exception {
        submit("EXECUTIVE", RENEWAL).andExpect(status().isForbidden());
        verifyNoInteractions(contractChangeService);
    }

    // 빠진 항목마다 안내 문구가 나온다
    @Test
    void submit_returns400_whenRequiredMissing() throws Exception {
        submit("PM", "{\"mgmtItems\":[{\"itemId\":1,\"amount\":-1}]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.changeType").value("상신 종류를 선택해 주세요."))
                .andExpect(jsonPath("$.data.newStart").value("시작일을 입력해 주세요."))
                .andExpect(jsonPath("$.data.newRent").value("임대료를 입력해 주세요."))
                .andExpect(jsonPath("$.data.assigneeId").value("수신자를 선택해 주세요."))
                .andExpect(jsonPath("$.data['mgmtItems[0].amount']").value("관리비 금액은 0원 이상이어야 합니다."));
        verifyNoInteractions(contractChangeService);
    }

    // 없는 상신 종류를 보내면 400
    @Test
    void submit_returns400_whenTypeUnknown() throws Exception {
        submit("PM", RENEWAL.replace("RENEWAL", "EXTEND")).andExpect(status().isBadRequest());
        verifyNoInteractions(contractChangeService);
    }

    // 이미 결재 중이면 409와 안내 문구
    @Test
    void submit_returns409_whenApprovalInProgress() throws Exception {
        given(contractChangeService.submit(any(Jwt.class), eq(10L), any()))
                .willThrow(new BusinessException(ErrorCode.APPROVAL_IN_PROGRESS));

        submit("PM", RENEWAL)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이미 결재 중입니다. 처리된 뒤 다시 상신해 주세요."));
    }

    private ResultActions submit(String role, String body) throws Exception {
        return mockMvc.perform(post("/api/contracts/10/change-requests")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role)))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}

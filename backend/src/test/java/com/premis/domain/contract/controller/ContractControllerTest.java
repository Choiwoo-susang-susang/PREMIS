package com.premis.domain.contract.controller;

/*
 * 1223_김주형_관리비 항목 목록 API 응답과 권한 테스트 생성
 */

import com.premis.domain.contract.dto.MgmtFeeItemResponse;
import com.premis.domain.contract.service.ContractService;
import com.premis.global.config.CorsConfig;
import com.premis.global.security.SecurityConfig;
import com.premis.global.security.SecurityErrorHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ContractController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, CorsConfig.class})
class ContractControllerTest {

    @Autowired
    private MockMvc mockMvc;
    // 테스트에서는 Keycloak에 접속하지 않도록 토큰 해석기를 가짜로 둔다
    @MockitoBean
    private JwtDecoder jwtDecoder;
    @MockitoBean
    private ContractService contractService;

    @Test
    @DisplayName("사용 중인 관리비 항목을 과세 여부와 함께 돌려준다")
    void returnsActiveMgmtFeeItems() throws Exception {
        when(contractService.getMgmtFeeItems(true)).thenReturn(List.of(
                new MgmtFeeItemResponse(1L, "CLEANING", "청소비", true),
                new MgmtFeeItemResponse(2L, "ELECTRICITY", "전기료", false)));

        mockMvc.perform(get("/api/mgmt-fee-items").param("isActive", "true").with(role("PM")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].name").value("청소비"))
                .andExpect(jsonPath("$.data[0].isTaxable").value(true))
                .andExpect(jsonPath("$.data[1].isTaxable").value(false));
    }

    @Test
    @DisplayName("isActive를 보내지 않으면 조건 없이 조회한다")
    void passesNullWithoutCondition() throws Exception {
        mockMvc.perform(get("/api/mgmt-fee-items").with(role("ACCOUNTANT")))
                .andExpect(status().isOk());
        verify(contractService).getMgmtFeeItems(null);
    }

    @Test
    @DisplayName("로그인하지 않으면 401을 받는다")
    void rejectsAnonymous() throws Exception {
        mockMvc.perform(get("/api/mgmt-fee-items"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(contractService);
    }

    private RequestPostProcessor role(String role) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}

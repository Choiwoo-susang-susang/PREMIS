package com.premis.domain.tenant.controller;

/*
 * 1222_김주형_임차인 API 입력 검사와 응답 형식 테스트 생성
 * 0102_김주형_연락처·계좌 입력 검사와 역할 전달 테스트 추가
 */

import com.premis.domain.building.dto.ActiveResponse;
import com.premis.domain.tenant.dto.TenantCreateResponse;
import com.premis.domain.tenant.dto.TenantResponse;
import com.premis.domain.tenant.service.TenantService;
import com.premis.global.common.PageResponse;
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
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TenantController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, CorsConfig.class})
class TenantControllerTest {

    @Autowired
    private MockMvc mockMvc;
    // 테스트에서는 Keycloak에 접속하지 않도록 토큰 해석기를 가짜로 둔다
    @MockitoBean
    private JwtDecoder jwtDecoder;
    @MockitoBean
    private TenantService tenantService;

    @Test
    @DisplayName("임차인 목록은 조건이 없으면 첫 페이지 20건을 돌려준다")
    void returnsTenants() throws Exception {
        when(tenantService.getTenants(null, null, 0, 20)).thenReturn(new PageResponse<>(
                List.of(new TenantResponse(1L, "T00001", "푸른소프트", "***-****-1234", true)), 0, 20, 1, 1));

        mockMvc.perform(get("/api/tenants").with(role("EXECUTIVE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].tenantCode").value("T00001"))
                .andExpect(jsonPath("$.data.content[0].isActive").value(true))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    @DisplayName("임차인을 등록하면 201과 자동으로 부여된 코드를 돌려준다")
    void createsTenant() throws Exception {
        when(tenantService.createTenant(any())).thenReturn(new TenantCreateResponse(86L, "T00086"));

        mockMvc.perform(post("/api/tenants").with(role("PM")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"companyName\":\"푸른소프트\",\"bizNo\":\"\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(86))
                .andExpect(jsonPath("$.data.tenantCode").value("T00086"));
    }

    @Test
    @DisplayName("상호가 없거나 사업자번호 형식이 틀리면 400과 틀린 항목을 돌려준다")
    void rejectsInvalidInput() throws Exception {
        mockMvc.perform(post("/api/tenants").with(role("PM")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"companyName\":\" \",\"bizNo\":\"8353065090\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.companyName").exists())
                .andExpect(jsonPath("$.data.bizNo").value("사업자번호는 000-00-00000 형식으로 입력해 주세요."));
        verifyNoInteractions(tenantService);
    }

    @Test
    @DisplayName("계약이 있는 임차인을 사용 중지하면 409를 돌려준다")
    void returnsConflict() throws Exception {
        when(tenantService.changeTenantActive(1L, false))
                .thenThrow(new BusinessException(ErrorCode.TENANT_HAS_CONTRACT));
        when(tenantService.changeTenantActive(2L, false)).thenReturn(new ActiveResponse(2L, false));

        mockMvc.perform(patch("/api/tenants/1/active").with(role("PM")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\":false}"))
                .andExpect(status().isConflict());
        mockMvc.perform(patch("/api/tenants/2/active").with(role("PM")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isActive\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isActive").value(false));
    }

    @Test
    @DisplayName("없는 임차인을 조회하면 404를 돌려준다")
    void returnsNotFound() throws Exception {
        when(tenantService.getTenant(99L, Role.PM)).thenThrow(new BusinessException(ErrorCode.TENANT_NOT_FOUND));

        mockMvc.perform(get("/api/tenants/99").with(role("PM")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("해당 임차인을 찾을 수 없습니다."));
    }

    @Test
    @DisplayName("회계 담당이 임차인을 등록하면 403을 받는다")
    void rejectsAccountant() throws Exception {
        mockMvc.perform(post("/api/tenants").with(role("ACCOUNTANT")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"companyName\":\"푸른소프트\"}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(tenantService);
    }

    @Test
    @DisplayName("임차인 상세는 로그인한 사람의 역할로 조회한다")
    void passesRole() throws Exception {
        for (Role role : new Role[]{Role.EXECUTIVE, Role.PM, Role.ACCOUNTANT}) {
            mockMvc.perform(get("/api/tenants/1").with(role(role.name()))).andExpect(status().isOk());
            verify(tenantService).getTenant(1L, role);
        }
    }

    @Test
    @DisplayName("연락처 형식이 틀리거나 가려진 값을 그대로 보내면 400을 돌려준다")
    void rejectsMaskedContact() throws Exception {
        for (String account : new String[]{"우리은행 ****-***-**3456", "확인 불가"}) {
            mockMvc.perform(post("/api/tenants").with(role("PM")).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"companyName\":\"푸른소프트\",\"phone\":\"***-****-1234\",\"account\":\""
                                    + account + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.data.phone").exists())
                    .andExpect(jsonPath("$.data.account").exists());
        }
        verifyNoInteractions(tenantService);
    }

    private RequestPostProcessor role(String role) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}

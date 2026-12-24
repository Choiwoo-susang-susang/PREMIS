package com.premis.domain.masterlease.controller;

/*
 * 1224_김주형_마스터리스 API 응답, 입력 검사, 권한 테스트 생성
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.masterlease.dto.MasterLeaseCreateResponse;
import com.premis.domain.masterlease.service.MasterLeaseService;
import com.premis.global.config.CorsConfig;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MasterLeaseController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, CorsConfig.class})
class MasterLeaseControllerTest {

    private static final String LEASE = """
            {"startDate": "2027-01-01", "endDate": "2029-12-31",
             "monthlyPayment": 70000000, "deposit": 0, "assigneeId": 7}
            """;

    @Autowired
    private MockMvc mockMvc;
    // 테스트에서는 Keycloak에 접속하지 않도록 토큰 해석기를 가짜로 둔다
    @MockitoBean
    private JwtDecoder jwtDecoder;
    @MockitoBean
    private MasterLeaseService masterLeaseService;

    @Test
    @DisplayName("마스터리스를 등록하면 201과 마스터리스 번호, 결재 번호를 돌려준다")
    void createsMasterLease() throws Exception {
        when(masterLeaseService.createMasterLease(any(), eq(1L), any()))
                .thenReturn(new MasterLeaseCreateResponse(10L, 20L));

        mockMvc.perform(post("/api/buildings/1/master-leases").with(role("PM"))
                        .contentType(MediaType.APPLICATION_JSON).content(LEASE))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.masterLeaseId").value(10))
                .andExpect(jsonPath("$.data.approvalId").value(20));
    }

    @Test
    @DisplayName("월 지급액이 0원이거나 필수값이 없으면 400을 받는다")
    void rejectsInvalidInput() throws Exception {
        mockMvc.perform(post("/api/buildings/1/master-leases").with(role("PM"))
                        .contentType(MediaType.APPLICATION_JSON).content(LEASE.replace("70000000", "0")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.monthlyPayment").value("월 지급액은 0원보다 커야 합니다."));
        mockMvc.perform(post("/api/buildings/1/master-leases").with(role("PM"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.assigneeId").value("수신자를 선택해 주세요."));
        verifyNoInteractions(masterLeaseService);
    }

    @Test
    @DisplayName("등록은 PM만 할 수 있다")
    void allowsOnlyPmToCreate() throws Exception {
        for (String role : List.of("EXECUTIVE", "ACCOUNTANT", "ADMIN")) {
            mockMvc.perform(post("/api/buildings/1/master-leases").with(role(role))
                            .contentType(MediaType.APPLICATION_JSON).content(LEASE))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(masterLeaseService);
    }

    @Test
    @DisplayName("목록은 승인 상태 조건을 넘겨 조회하고, 상세는 회계도 볼 수 있다")
    void allowsReading() throws Exception {
        mockMvc.perform(get("/api/buildings/1/master-leases").param("approvalStatus", "APPROVED")
                        .with(role("EXECUTIVE")))
                .andExpect(status().isOk());
        verify(masterLeaseService).getMasterLeases(1L, ApprovalStatus.APPROVED);
        mockMvc.perform(get("/api/master-leases/10").with(role("ACCOUNTANT")))
                .andExpect(status().isOk());
        verify(masterLeaseService).getMasterLease(10L);
    }

    private RequestPostProcessor role(String role) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}

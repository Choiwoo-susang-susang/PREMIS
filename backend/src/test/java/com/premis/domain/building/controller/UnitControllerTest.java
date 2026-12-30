package com.premis.domain.building.controller;

/*
 * 1217_김주형_호실 API 입력 검사와 응답 형식 테스트 생성
 * 1222_김주형_목표 임대료 음수 검사, 없는 호실 상세, 기준월 테스트 추가
 * 1230_김암_공실 호실 목록 API 테스트 추가
 */

import com.premis.domain.building.dto.IdResponse;
import com.premis.domain.building.dto.VacantUnitListResponse;
import com.premis.domain.building.dto.VacantUnitResponse;
import com.premis.domain.building.dto.VacantUnitSort;
import com.premis.domain.building.service.UnitService;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UnitController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, CorsConfig.class})
class UnitControllerTest {

    @Autowired
    private MockMvc mockMvc;
    // 테스트에서는 Keycloak에 접속하지 않도록 토큰 해석기를 가짜로 둔다
    @MockitoBean
    private JwtDecoder jwtDecoder;
    @MockitoBean
    private UnitService unitService;

    @Test
    @DisplayName("호실을 등록하면 201과 번호를 돌려준다")
    void createsUnit() throws Exception {
        when(unitService.createUnit(eq(1L), any())).thenReturn(new IdResponse(10L));

        mockMvc.perform(post("/api/buildings/1/units").with(role("PM")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"unitNo\":\"B101\",\"floor\":-1,\"area\":66.5}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(10));
    }

    @Test
    @DisplayName("층이나 면적이 없으면 400과 틀린 항목을 돌려준다")
    void rejectsInvalidInput() throws Exception {
        mockMvc.perform(post("/api/buildings/1/units").with(role("PM")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"unitNo\":\"101\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data.floor").exists())
                .andExpect(jsonPath("$.data.area").exists());
        verifyNoInteractions(unitService);
    }

    @Test
    @DisplayName("목표 임대료가 음수이면 400을 돌려준다")
    void rejectsNegativeTargetRent() throws Exception {
        mockMvc.perform(post("/api/buildings/1/units").with(role("PM")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"unitNo\":\"101\",\"floor\":1,\"area\":66,\"targetRent\":-1000}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.targetRent").value("목표 임대료는 0원 이상이어야 합니다."));
        verifyNoInteractions(unitService);
    }

    @Test
    @DisplayName("호실 번호가 중복이면 409를 돌려준다")
    void returnsConflict() throws Exception {
        when(unitService.createUnit(eq(1L), any())).thenThrow(new BusinessException(ErrorCode.DUPLICATE_UNIT_NO));

        mockMvc.perform(post("/api/buildings/1/units").with(role("PM")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"unitNo\":\"101\",\"floor\":1,\"area\":66}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("같은 건물에 이미 있는 호실 번호입니다."));
    }

    @Test
    @DisplayName("없는 호실의 상세를 조회하면 404를 돌려준다")
    void returnsNotFound() throws Exception {
        when(unitService.getUnit(99L, null)).thenThrow(new BusinessException(ErrorCode.UNIT_NOT_FOUND));

        mockMvc.perform(get("/api/units/99").with(role("PM")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("해당 호실을 찾을 수 없습니다."));
    }

    @Test
    @DisplayName("기준월은 2026-11 형식으로 받고 형식이 틀리면 400을 돌려준다")
    void acceptsBaseMonth() throws Exception {
        mockMvc.perform(get("/api/units/10").param("baseMonth", "2026-11").with(role("PM")))
                .andExpect(status().isOk());
        verify(unitService).getUnit(10L, YearMonth.of(2026, 11));

        mockMvc.perform(get("/api/units/10").param("baseMonth", "2026-13").with(role("PM")))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("회계 담당은 호실을 조회할 수 있지만 등록하면 403을 받는다")
    void allowsOnlyPmToCreate() throws Exception {
        mockMvc.perform(get("/api/buildings/1/units").with(role("ACCOUNTANT")))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/buildings/1/units").with(role("ACCOUNTANT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"unitNo\":\"101\",\"floor\":1,\"area\":66}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("접근 권한이 없습니다."));
        verify(unitService, never()).createUnit(any(), any());
    }

    @Test
    @DisplayName("로그인하지 않으면 401, 시스템 관리자는 403을 받는다")
    void rejectsOthers() throws Exception {
        mockMvc.perform(get("/api/buildings/1/units")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/buildings/1/units").with(role("ADMIN"))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("공실 목록은 조건을 보내지 않으면 기회 손실 순으로 첫 페이지 20개를 돌려준다")
    void getsVacantUnitsWithDefaults() throws Exception {
        VacantUnitResponse row = new VacantUnitResponse(10L, 1L, "가람타워", "강남구", "101", 1,
                new BigDecimal("66.00"), LocalDate.of(2026, 12, 1), 29L,
                new BigDecimal("2000000"), new BigDecimal("2000000"), true);
        when(unitService.getVacantUnits(null, null, VacantUnitSort.LOSS, 0, 20))
                .thenReturn(new VacantUnitListResponse(List.of(row), 0, 20, 1, 1, new BigDecimal("2000000"), 0));

        mockMvc.perform(get("/api/units/vacant").with(role("ACCOUNTANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].buildingName").value("가람타워"))
                .andExpect(jsonPath("$.data.content[0].vacantSince").value("2026-12-01"))
                .andExpect(jsonPath("$.data.content[0].pendingApproval").value(true))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.totalMonthlyVacancyLoss").value(2000000))
                .andExpect(jsonPath("$.data.targetMissingCount").value(0));
    }

    @Test
    @DisplayName("공실 목록의 구, 건물, 정렬, 페이지 조건을 그대로 넘긴다")
    void passesVacantUnitConditions() throws Exception {
        mockMvc.perform(get("/api/units/vacant").param("district", "강남구").param("buildingId", "1")
                        .param("sort", "DAYS").param("page", "2").param("size", "10").with(role("PM")))
                .andExpect(status().isOk());

        verify(unitService).getVacantUnits("강남구", 1L, VacantUnitSort.DAYS, 2, 10);
    }

    @Test
    @DisplayName("공실 목록의 정렬이나 페이지 값이 틀리면 400을 돌려준다")
    void rejectsInvalidVacantUnitConditions() throws Exception {
        mockMvc.perform(get("/api/units/vacant").param("sort", "RENT").with(role("PM")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/units/vacant").param("page", "-1").with(role("PM")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/units/vacant").param("size", "101").with(role("PM")))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(unitService);
    }

    @Test
    @DisplayName("공실 목록은 로그인하지 않으면 401, 시스템 관리자는 403을 받는다")
    void rejectsOthersFromVacantUnits() throws Exception {
        mockMvc.perform(get("/api/units/vacant")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/units/vacant").with(role("ADMIN"))).andExpect(status().isForbidden());
    }

    private RequestPostProcessor role(String role) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}

package com.premis.domain.noi.controller;

import com.premis.domain.noi.dto.NoiResponse;
import com.premis.domain.noi.service.NoiService;
import com.premis.global.config.CorsConfig;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import com.premis.global.security.Role;
import com.premis.global.security.SecurityConfig;
import com.premis.global.security.SecurityErrorHandler;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(NoiController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, CorsConfig.class})
public class NoiControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NoiService noiService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    // 인증 정보가 없으면 서비스 호출 전에 요청을 거부한다.
    @Test
    void rejectsUnauthenticatedKpiRequest() throws Exception {
        mockMvc.perform(get("/api/noi")
                        .param("fromMonth", "2026-01")
                        .param("toMonth", "2026-02"))
                .andExpect(status().isUnauthorized());
        Mockito.verifyNoInteractions(noiService);
    }

    // ADMIN 단독 권한으로는 업무 지표를 조회할 수 없다.
    @Test
    void rejectsAdminWithoutBusinessRole() throws Exception {
        mockMvc.perform(get("/api/noi").with(jwt().authorities(Role.ADMIN.authority()))
                        .param("fromMonth", "2026-01")
                        .param("toMonth", "2026-02"))
                .andExpect(status().isForbidden());
        Mockito.verifyNoInteractions(noiService);
    }

    // 건물 ID를 지정하면 해당 건물의 월별 KPI를 반환한다.
    @Test
    void returnKpisForSpecificBuilding() throws Exception{
        // given
        var buildingId = 1L;
        var fromMonth = YearMonth.of(2026, 1);
        var toMonth = YearMonth.of(2026, 2);
        var januaryResponse = new NoiResponse(
                buildingId,
                fromMonth.atDay(1),
                BigDecimal.valueOf(10_000_000), // 임대료
                BigDecimal.valueOf(1_000_000),  // 관리비
                BigDecimal.ZERO,                // 기타 수입
                BigDecimal.valueOf(3_000_000),  // 운영비
                BigDecimal.valueOf(8_000_000),  // NOI
                BigDecimal.valueOf(5_000_000),  // 임대인 지급액
                BigDecimal.valueOf(3_000_000),  // 전대차 이익
                BigDecimal.valueOf(20),         // 공실률 (%)
                null,                           // 전월 자료 없음
                false,
                true,
                BigDecimal.valueOf(13_000_000), BigDecimal.valueOf(2_000_000), BigDecimal.valueOf(65), 0, true
        );
        var februaryResponse = new NoiResponse(
                buildingId,
                toMonth.atDay(1),
                BigDecimal.valueOf(11_000_000),
                BigDecimal.valueOf(1_000_000),
                BigDecimal.ZERO,
                BigDecimal.valueOf(3_000_000),
                BigDecimal.valueOf(9_000_000),
                BigDecimal.valueOf(5_000_000),
                BigDecimal.valueOf(4_000_000),
                BigDecimal.valueOf(10),
                BigDecimal.valueOf(1_000_000), // 2월 NOI - 1월 NOI
                true,
                true,
                BigDecimal.valueOf(13_000_000), BigDecimal.valueOf(1_000_000), BigDecimal.valueOf(65), 0, true
        );
        Mockito.when(
                noiService.getKpis(buildingId, fromMonth, toMonth)
        ).thenReturn(List.of(januaryResponse, februaryResponse));

        // when & then
        mockMvc.perform(get("/api/noi").with(jwt().authorities(Role.PM.authority()))
                        .param("buildingId", String.valueOf(buildingId))
                        .param("fromMonth", fromMonth.toString())
                        .param("toMonth", toMonth.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].buildingId").value(buildingId))
                .andExpect(jsonPath("$[0].leasePayment").value(5_000_000))
                .andExpect(jsonPath("$[0].vacancyRate").value(20));
    }

    // 건물 ID를 생략하면 전체 건물의 KPI를 반환한다.
    @Test
    void returnsKpisForAllBuildings() throws Exception {
        // given
        var fromMonth = YearMonth.of(2026, 1);
        var toMonth = YearMonth.of(2026, 2);
        var firstResponse = new NoiResponse(
                1L, fromMonth.atDay(1),
                BigDecimal.valueOf(10_000_000), BigDecimal.valueOf(1_000_000),
                BigDecimal.ZERO, BigDecimal.valueOf(3_000_000),
                BigDecimal.valueOf(8_000_000), BigDecimal.valueOf(5_000_000),
                BigDecimal.valueOf(3_000_000),
                BigDecimal.valueOf(20), // 공실률 (%)
                null, false, true,
                BigDecimal.valueOf(13_000_000), BigDecimal.valueOf(2_000_000), BigDecimal.valueOf(65), 0, true
        );
        var secondResponse = new NoiResponse(
                2L, toMonth.atDay(1),
                BigDecimal.valueOf(12_000_000), BigDecimal.valueOf(2_000_000),
                BigDecimal.ZERO, BigDecimal.valueOf(4_000_000),
                BigDecimal.valueOf(10_000_000), BigDecimal.valueOf(6_000_000),
                BigDecimal.valueOf(4_000_000),
                BigDecimal.valueOf(5), // 공실률 (%)
                null, false, true,
                BigDecimal.valueOf(15_000_000), BigDecimal.valueOf(1_000_000), null, 1, true
        );
        Mockito.when(
                noiService.getKpis(null, fromMonth, toMonth)
        ).thenReturn(List.of(firstResponse, secondResponse));

        // when & then
        mockMvc.perform(
                get("/api/noi").with(jwt().authorities(Role.PM.authority()))
                        .param("fromMonth", fromMonth.toString())
                        .param("toMonth", toMonth.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].buildingId").value(1L))
                .andExpect(jsonPath("$[0].vacancyRate").value(20))
                .andExpect(jsonPath("$[1].buildingId").value(2L))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].vacancyRate").value(5));
    }

    // 조회 결과가 없으면 오류가 아니라 빈 배열을 반환한다.
    @Test
    void returnsEmptyArrayWhenNoKpisFound() throws Exception {
        // given
        var fromMonth = YearMonth.of(2026, 1);
        var toMonth = YearMonth.of(2026, 2);
        Mockito.when(
                noiService.getKpis(null, fromMonth, toMonth)
        ).thenReturn(List.of());
        // when & then
        mockMvc.perform(
                        get("/api/noi").with(jwt().authorities(Role.PM.authority()))
                                .param("fromMonth", fromMonth.toString())
                                .param("toMonth", toMonth.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());

    }
    // 시작 월이 종료 월보다 늦으면 400과 공통 오류 메시지를 반환한다.
    @Test
    void returnsBadRequestWhenStartMonthIsAfterEndMonth() throws Exception {
        // given
        var fromMonth = YearMonth.of(2026, 3);
        var toMonth = YearMonth.of(2026, 1);
        Mockito.when(
                noiService.getKpis(null, fromMonth, toMonth)
        ).thenThrow(new BusinessException(ErrorCode.INVALID_MONTH_RANGE));
        // when & then

        mockMvc.perform(
                get("/api/noi").with(jwt().authorities(Role.PM.authority()))
                        .param("fromMonth", fromMonth.toString())
                        .param("toMonth", toMonth.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_MONTH_RANGE.getMessage()));
    }

    // 시작 월과 종료 월이 같아도 정상 조회된다.
    @Test
    void returnsKpisWhenStartAndEndMonthAreSame() throws Exception {
        // given
        var buildingId =1L;
        var month = YearMonth.of(2026,1);

        var response = new NoiResponse(
                1L, month.atDay(1),
                BigDecimal.valueOf(10_000_000), BigDecimal.valueOf(1_000_000),
                BigDecimal.ZERO, BigDecimal.valueOf(3_000_000),
                BigDecimal.valueOf(8_000_000), BigDecimal.valueOf(5_000_000),
                BigDecimal.valueOf(3_000_000),
                BigDecimal.valueOf(20), // 공실률 (%)
                null, false, true,
                BigDecimal.valueOf(13_000_000), BigDecimal.valueOf(2_000_000), BigDecimal.valueOf(65), 0, true
        );

        Mockito.when(
                noiService.getKpis(buildingId, month, month)
        ).thenReturn(List.of(response));
        // when & then
        mockMvc.perform(
                get("/api/noi").with(jwt().authorities(Role.PM.authority()))
                        .param("buildingId", String.valueOf(buildingId))
                        .param("fromMonth", month.toString())
                        .param("toMonth", month.toString())
        ).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].buildingId").value(buildingId))
                .andExpect(jsonPath("$[0].vacancyRate").value(20))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].month").value(month.atDay(1).toString()));
    }

}

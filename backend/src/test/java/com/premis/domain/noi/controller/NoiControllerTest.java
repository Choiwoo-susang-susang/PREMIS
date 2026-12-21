package com.premis.domain.noi.controller;

import com.premis.domain.noi.dto.NoiResponse;
import com.premis.domain.noi.service.NoiService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(NoiController.class)
public class NoiControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NoiService noiService;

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
                true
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
                true
        );
        Mockito.when(
                noiService.getKpis(buildingId, fromMonth, toMonth)
        ).thenReturn(List.of(januaryResponse, februaryResponse));

        // when & then
        mockMvc.perform(get("/api/analytics/kpis")
                        .param("buildingId", String.valueOf(buildingId))
                        .param("fromMonth", fromMonth.toString())
                        .param("toMonth", toMonth.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].buildingId").value(buildingId))
                .andExpect(jsonPath("$[0].vacancyRate").value(20));
    }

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
                null, false, true
        );
        var secondResponse = new NoiResponse(
                2L, toMonth.atDay(1),
                BigDecimal.valueOf(12_000_000), BigDecimal.valueOf(2_000_000),
                BigDecimal.ZERO, BigDecimal.valueOf(4_000_000),
                BigDecimal.valueOf(10_000_000), BigDecimal.valueOf(6_000_000),
                BigDecimal.valueOf(4_000_000),
                BigDecimal.valueOf(5), // 공실률 (%)
                null, false, true
        );
        Mockito.when(
                noiService.getKpis(null, fromMonth, toMonth)
        ).thenReturn(List.of(firstResponse, secondResponse));

        // when & then
        mockMvc.perform(
                get("/api/analytics/kpis")
                        .param("fromMonth", fromMonth.toString())
                        .param("toMonth", toMonth.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].buildingId").value(1L))
                .andExpect(jsonPath("$[0].vacancyRate").value(20))
                .andExpect(jsonPath("$[1].buildingId").value(2L))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].vacancyRate").value(5));
    }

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
                        get("/api/analytics/kpis")
                                .param("fromMonth", fromMonth.toString())
                                .param("toMonth", toMonth.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());

    }
    @Test
    void returnsBadRequestWhenStartMonthIsAfterEndMonth() throws Exception {
        // given
        var fromMonth = YearMonth.of(2026, 3);
        var toMonth = YearMonth.of(2026, 1);
        Mockito.when(
                noiService.getKpis(null, fromMonth, toMonth)
        ).thenThrow(IllegalArgumentException.class);
        // when & then

        mockMvc.perform(
                get("/api/analytics/kpis")
                        .param("fromMonth", fromMonth.toString())
                        .param("toMonth", toMonth.toString()))
                .andExpect(status().isBadRequest());
    }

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
                null, false, true
        );

        Mockito.when(
                noiService.getKpis(buildingId, month, month)
        ).thenReturn(List.of(response));
        // when & then
        mockMvc.perform(
                get("/api/analytics/kpis")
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

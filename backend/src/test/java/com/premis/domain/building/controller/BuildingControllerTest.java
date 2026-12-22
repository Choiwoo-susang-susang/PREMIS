package com.premis.domain.building.controller;

/*
 * 1217_김주형_건물 목록 입력값 검사·오류 메시지 테스트 생성
 * 1222_김주형_건물 등록 응답·층수 제한 테스트 추가
 */

import com.premis.domain.building.dto.BuildingCreateResponse;
import com.premis.domain.building.service.BuildingService;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BuildingController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, CorsConfig.class})
class BuildingControllerTest {

    @Autowired
    private MockMvc mockMvc;
    // 테스트에서는 Keycloak에 접속하지 않도록 토큰 해석기를 가짜로 둔다
    @MockitoBean
    private JwtDecoder jwtDecoder;
    @MockitoBean
    private BuildingService buildingService;

    @Test
    @DisplayName("페이지 크기가 0이면 400을 돌려준다")
    void rejectsInvalidPageSize() throws Exception {
        mockMvc.perform(get("/api/buildings").with(role("PM")).param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("입력값을 확인해 주세요."));
    }

    @Test
    @DisplayName("건물을 등록하면 건물 번호와 만든 호실 수를 돌려준다")
    void returnsCreatedUnitCount() throws Exception {
        when(buildingService.createBuilding(any())).thenReturn(new BuildingCreateResponse(7L, 12));

        mockMvc.perform(post("/api/buildings").with(role("PM")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"가람타워\",\"address\":\"서울\",\"ownerId\":1,"
                                + "\"floors\":3,\"unitsPerFloor\":4,\"unitArea\":66}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(7))
                .andExpect(jsonPath("$.data.unitCount").value(12));
    }

    @Test
    @DisplayName("층수가 60층, 층당 호실이 30호를 넘으면 400을 돌려준다")
    void rejectsTooManyUnits() throws Exception {
        mockMvc.perform(post("/api/buildings").with(role("PM")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"가람타워\",\"address\":\"서울\",\"ownerId\":1,"
                                + "\"floors\":61,\"unitsPerFloor\":31,\"unitArea\":66}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.floors").value("층수는 1층부터 60층까지 입력할 수 있습니다."))
                .andExpect(jsonPath("$.data.unitsPerFloor").value("층당 호실 수는 1호부터 30호까지 입력할 수 있습니다."));
        verifyNoInteractions(buildingService);
    }

    private RequestPostProcessor role(String role) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}

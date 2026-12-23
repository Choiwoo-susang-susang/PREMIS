package com.premis.domain.building.controller;

/*
 * 1222_김주형_건물 즐겨찾기 API 입력 검사와 응답 형식 테스트 추가
 */

import com.premis.domain.building.dto.BuildingResponse;
import com.premis.domain.building.dto.FavoriteBuildingResponse;
import com.premis.domain.building.service.BuildingService;
import com.premis.domain.building.service.FavoriteBuildingService;
import com.premis.global.config.CorsConfig;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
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

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(FavoriteBuildingController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, CorsConfig.class})
class FavoriteBuildingControllerTest {

    @Autowired
    private MockMvc mockMvc;
    // 테스트에서는 Keycloak에 접속하지 않도록 토큰 해석기를 가짜로 둔다
    @MockitoBean
    private JwtDecoder jwtDecoder;
    @MockitoBean
    private BuildingService buildingService;
    @MockitoBean
    private FavoriteBuildingService favoriteBuildingService;

    @Test
    @DisplayName("토큰의 sub로 내 즐겨찾기 건물 목록을 돌려준다")
    void returnsMyFavorites() throws Exception {
        when(buildingService.getFavoriteBuildings("sub-5")).thenReturn(
                List.of(new BuildingResponse(1L, "가람타워", "서울", "강남구", true, 12, 3, 2)));

        mockMvc.perform(get("/api/me/favorite-buildings").with(user("EXECUTIVE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].expiringCount").value(2));
    }

    @Test
    @DisplayName("즐겨찾기를 저장하면 저장한 건물 번호를 돌려준다")
    void savesFavorites() throws Exception {
        when(favoriteBuildingService.saveFavorites("sub-5", List.of(1L, 2L)))
                .thenReturn(new FavoriteBuildingResponse(List.of(1L, 2L)));

        mockMvc.perform(put("/api/me/favorite-buildings").with(user("PM")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"buildingIds\":[1,2]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.buildingIds[1]").value(2));
    }

    @Test
    @DisplayName("없는 건물을 저장하면 404를 돌려준다")
    void returnsNotFound() throws Exception {
        when(favoriteBuildingService.saveFavorites("sub-5", List.of(99L)))
                .thenThrow(new BusinessException(ErrorCode.BUILDING_NOT_FOUND));

        mockMvc.perform(put("/api/me/favorite-buildings").with(user("PM")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"buildingIds\":[99]}"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("건물 목록이 없거나 빈 번호가 있으면 400을 돌려준다")
    void rejectsInvalidInput() throws Exception {
        for (String body : List.of("{}", "{\"buildingIds\":[null]}")) {
            mockMvc.perform(put("/api/me/favorite-buildings").with(user("PM")).contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(favoriteBuildingService);
    }

    private RequestPostProcessor user(String role) {
        return jwt().jwt(token -> token.subject("sub-5")).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}

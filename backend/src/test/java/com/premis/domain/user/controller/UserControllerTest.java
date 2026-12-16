package com.premis.domain.user.controller;

/*
 * 1216_백종민_/api/me 401·200·403 자동 테스트
 */

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.premis.domain.user.service.UserService;
import com.premis.global.config.CorsConfig;
import com.premis.global.security.SecurityConfig;
import com.premis.global.security.SecurityErrorHandler;

@WebMvcTest(UserController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, CorsConfig.class, UserService.class})
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    // 테스트에서는 Keycloak에 접속하지 않도록 토큰 해석기를 가짜로 둔다
    @MockitoBean
    private JwtDecoder jwtDecoder;

    // 토큰 없이 /api/me를 호출하면 401과 공통 실패 응답
    @Test
    void me_returns401_whenNoToken() throws Exception {
        mockMvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }

    // PM 역할 토큰이면 200과 내 정보(사번·이름·역할)
    @Test
    void me_returns200WithUserInfo_whenPmRole() throws Exception {
        mockMvc.perform(get("/api/me").with(jwt()
                        .jwt(token -> token
                                .claim("preferred_username", "p0001")
                                .claim("family_name", "테")
                                .claim("given_name", "피엠")
                                .claim("email", "p0001@premis.test")
                                .claim("realm_access", Map.of("roles", List.of("default-roles-premis", "PM"))))
                        .authorities(new SimpleGrantedAuthority("ROLE_PM"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.username").value("p0001"))
                .andExpect(jsonPath("$.data.name").value("테피엠"))
                .andExpect(jsonPath("$.data.role").value("PM"));
    }

    // 업무 역할(4개)이 없는 토큰이면 403
    @Test
    void me_returns403_whenNoBusinessRole() throws Exception {
        mockMvc.perform(get("/api/me").with(jwt()
                        .jwt(token -> token
                                .claim("preferred_username", "n0001")
                                .claim("realm_access", Map.of("roles", List.of("default-roles-premis"))))
                        .authorities(List.of())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }
}
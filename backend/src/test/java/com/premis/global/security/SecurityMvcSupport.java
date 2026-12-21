package com.premis.global.security;

/*
 * 1220_이관용_테스트용 가짜 토큰 추상 클래스 생성
 */

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.when;

abstract class SecurityMvcSupport {


    @Autowired
    protected MockMvc mvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    protected void givenRoles(String... roles) {

        Jwt jwt = Jwt.withTokenValue("sample")
                .header("alg", "RS256")
                .subject("user-id")
                .claim("preferred_username", "170001")
                .claim("name", "테스트")
                .claim("email", "170001@premis.example")
                .claim("realm_access", Map.of(
                        "roles", List.of(roles)
                ))
                .build();
        when(jwtDecoder.decode("sample")).thenReturn(jwt);
    }




}

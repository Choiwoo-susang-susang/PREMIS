package com.premis.global.security;

/*
 * 1216_백종민_Spring에게 Keycloak 토큰에셔 역할의 위치를 알려주는 클래스 생성
 *
 */


import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

public class KeycloakRoleConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    public static final Set<String> BUSINESS_ROLES = Set.of("EXECUTIVE", "PM", "ACCOUNTANT", "ADMIN");

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt){
        List<SimpleGrantedAuthority> authorities = businessRoles(jwt).stream()
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
        return new JwtAuthenticationToken(jwt, authorities, jwt.getClaimAsString("preferred_username"));
    }

    public static List<String> businessRoles(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        if(realmAccess == null || !(realmAccess.get("roles") instanceof Collection<?> roles)){
            return List.of();
        }

        return roles.stream()
                .map(String::valueOf)
                .filter(BUSINESS_ROLES::contains)
                .sorted()
                .toList();
    }
}

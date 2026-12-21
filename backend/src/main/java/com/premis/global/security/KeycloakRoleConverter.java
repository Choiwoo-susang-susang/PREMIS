package com.premis.global.security;

/*
 * 1216_백종민_Spring에게 Keycloak 토큰에셔 역할의 위치를 알려주는 클래스 생성
 * 1220_이관용_ApiPermissions를 통하여 권한에 따른 접근을 제한하라도록 수성
 * 1221_백종민_업무 역할이 1개일때만 권한 부여
 */


import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

public class KeycloakRoleConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    //public static final Set<String> BUSINESS_ROLES = Set.of("EXECUTIVE", "PM", "ACCOUNTANT", "ADMIN");
    //Role Enum 클래스가 대신 함

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt){

        List<String> roles = businessRoles(jwt);
        List<SimpleGrantedAuthority> authorities = roles.size() == 1
                ? List.of(Role.valueOf(roles.get(0)).authority())
                : List.of();
        return new JwtAuthenticationToken(jwt, authorities, jwt.getClaimAsString("preferred_username"));
    }

    public static List<String> businessRoles(Jwt jwt) {
        if (!(jwt.getClaim("realm_access") instanceof Map<?, ?> realmAccess)
                || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
            return List.of();
        }


        return roles.stream()
                .map(String::valueOf)
                .filter(Role::isPremisRole)
                .sorted()
                .distinct()
                .toList();
    }
}

package com.premis.domain.user.service;

/*
 * 1216_백종민_토큰에서 내 정보(사번·이름·이메일·역할) 꺼내기
 */

import java.util.List;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import com.premis.domain.user.dto.UserResponse;
import com.premis.global.security.KeycloakRoleConverter;

@Service
public class UserService {

    public UserResponse getMe(Jwt jwt) {
        List<String> roles = KeycloakRoleConverter.businessRoles(jwt);
        return new UserResponse(
                jwt.getClaimAsString("preferred_username"),
                fullName(jwt),
                jwt.getClaimAsString("email"),
                roles.get(0));
    }

    private String fullName(Jwt jwt) {
        String familyName = jwt.getClaimAsString("family_name");
        String givenName = jwt.getClaimAsString("given_name");
        if (familyName == null && givenName == null) {
            return jwt.getClaimAsString("name");
        }
        return (familyName == null ? "" : familyName) + (givenName == null ? "" : givenName);
    }
}
package com.premis.domain.user.service;

/*
 * 1216_백종민_토큰에서 내 정보(사번·이름·이메일·역할) 꺼내기
 * 1217_백종민_토큰 정보로 user_account 생성·갱신
 */

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.premis.domain.user.dto.UserResponse;
import com.premis.domain.user.entity.UserAccount;
import com.premis.domain.user.repository.UserAccountRepository;
import com.premis.global.security.KeycloakRoleConverter;

@Service
public class UserService {


    private final UserAccountRepository userAccountRepository;

    public UserService(UserAccountRepository userAccountRepository) {

        this.userAccountRepository = userAccountRepository;

    }

    @Transactional
    public UserResponse getMe(Jwt jwt) {

        String username = jwt.getClaimAsString("preferred_username");
        String name = fullName(jwt);
        String email = jwt.getClaimAsString("email");
        List<String> roles = KeycloakRoleConverter.businessRoles(jwt);
        String role = roles.get(0);
        OffsetDateTime loginAt = loginTime(jwt);

        Optional<UserAccount> found = userAccountRepository.findByKeycloakSub(jwt.getSubject());
        UserAccount user;
        if(found.isPresent()) {
            user = found.get();
            if(!user.isActive()){
                throw new AccessDeniedException("사용 중지된 계정");

            }
            user.updateFromToken(username, name, email, role, loginAt);
        } else {
            user = UserAccount.create(jwt.getSubject(), username, name, email, role, loginAt);
        }
        userAccountRepository.save(user);

        return new UserResponse(user.getUsername(), user.getName(), user.getEmail(), user.getRole());


    }

    private OffsetDateTime loginTime(Jwt jwt) {
        Instant authTime = jwt.getClaimAsInstant("auth_time");
        Instant time = (authTime != null) ? authTime : Instant.now();
        return time.atOffset(ZoneOffset.UTC);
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
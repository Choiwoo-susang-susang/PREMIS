package com.premis.domain.user.service;

/*
 * 1217_백종민_/api/me 호출 때 user_account 생성·갱신 확인
 */

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;

import com.premis.domain.user.dto.UserResponse;
import com.premis.domain.user.entity.UserAccount;
import com.premis.domain.user.repository.UserAccountRepository;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    // 2026-12-17 09:00:00 (한국 시각)
    private static final long AUTH_TIME = 1797465600L;

    // DB 대신 쓰는 가짜 저장소
    @Mock
    private UserAccountRepository userAccountRepository;

    // 가짜 저장소를 넣은 진짜 UserService
    @InjectMocks
    private UserService userService;

    // 처음 로그인한 사람이면 토큰 값으로 user_account를 새로 저장한다
    @Test
    void getMe_createsUserAccount_whenFirstLogin() {
        given(userAccountRepository.findByKeycloakSub("sub-p0001")).willReturn(Optional.empty());

        UserResponse response = userService.getMe(pmToken());

        ArgumentCaptor<UserAccount> saved = ArgumentCaptor.forClass(UserAccount.class);
        verify(userAccountRepository).save(saved.capture());
        assertThat(saved.getValue().getKeycloakSub()).isEqualTo("sub-p0001");
        assertThat(saved.getValue().getUsername()).isEqualTo("p0001");
        assertThat(saved.getValue().getRole()).isEqualTo("PM");
        assertThat(saved.getValue().isActive()).isTrue();
        assertThat(response.name()).isEqualTo("테스트피엠");
    }

    // 이미 저장된 사람이면 새로 만들지 않고 이름·이메일·역할을 토큰 값으로 바꾼다
    @Test
    void getMe_updatesExistingUserAccount_whenAlreadySaved() {
        UserAccount existing = UserAccount.create("sub-p0001", "p0001", "옛이름",
                "old@premis.test", "ACCOUNTANT", OffsetDateTime.now());
        given(userAccountRepository.findByKeycloakSub("sub-p0001")).willReturn(Optional.of(existing));

        userService.getMe(pmToken());

        verify(userAccountRepository).save(existing);
        assertThat(existing.getName()).isEqualTo("테스트피엠");
        assertThat(existing.getEmail()).isEqualTo("p0001@premis.test");
        assertThat(existing.getRole()).isEqualTo("PM");
    }

    // 토큰에 auth_time(실제 로그인 시각)이 있으면 그 값을 last_login_at에 넣는다
    @Test
    void getMe_savesAuthTimeAsLastLogin_whenTokenHasAuthTime() {
        given(userAccountRepository.findByKeycloakSub("sub-p0001")).willReturn(Optional.empty());

        userService.getMe(pmToken());

        ArgumentCaptor<UserAccount> saved = ArgumentCaptor.forClass(UserAccount.class);
        verify(userAccountRepository).save(saved.capture());
        assertThat(saved.getValue().getLastLoginAt().toInstant())
                .isEqualTo(Instant.ofEpochSecond(AUTH_TIME));
    }

    // 사용 중지(is_active=false)된 사람이면 거절하고 아무것도 저장하지 않는다
    @Test
    void getMe_throwsAccessDenied_whenAccountInactive() {
        UserAccount inactive = UserAccount.create("sub-p0001", "p0001", "테스트피엠",
                "p0001@premis.test", "PM", OffsetDateTime.now());
        ReflectionTestUtils.setField(inactive, "active", false);
        given(userAccountRepository.findByKeycloakSub("sub-p0001")).willReturn(Optional.of(inactive));

        assertThatThrownBy(() -> userService.getMe(pmToken()))
                .isInstanceOf(AccessDeniedException.class);
        verify(userAccountRepository, never()).save(any());
    }

    // PM 역할을 가진 p0001의 가짜 토큰 (DB·Keycloak과 상관없는 값)
    private Jwt pmToken() {
        return Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject("sub-p0001")
                .claim("preferred_username", "p0001")
                .claim("family_name", "테스트")
                .claim("given_name", "피엠")
                .claim("email", "p0001@premis.test")
                .claim("auth_time", AUTH_TIME)
                .claim("realm_access", Map.of("roles", List.of("default-roles-premis", "PM")))
                .build();
    }
}

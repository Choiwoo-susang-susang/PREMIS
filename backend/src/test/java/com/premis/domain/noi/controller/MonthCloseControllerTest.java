package com.premis.domain.noi.controller;

import com.premis.batch.admin.BatchRun;
import com.premis.batch.job.MonthCloseJobRunner;
import com.premis.domain.noi.entity.MonthClose;
import com.premis.domain.noi.entity.MonthCloseStatus;
import com.premis.domain.noi.service.MonthCloseService;
import com.premis.domain.user.entity.UserAccount;
import com.premis.domain.user.repository.UserAccountRepository;
import com.premis.global.config.CorsConfig;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import com.premis.global.security.Role;
import com.premis.global.security.SecurityConfig;
import com.premis.global.security.SecurityErrorHandler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.Optional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(MonthCloseController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, CorsConfig.class})
public class MonthCloseControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MonthCloseService monthCloseService;

    @MockitoBean
    private MonthCloseJobRunner monthCloseJobRunner;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private UserAccountRepository userAccountRepository;

    // 회계 담당자가 미확정 월을 조회하면 해당 월의 첫날과 OPEN 상태를 반환한다.
    @Test
    void returnsMonthCloseSuccessfully() throws Exception {
        // given
        var month = YearMonth.of(2026, 1);
        var monthClose = Mockito.mock(MonthClose.class);

        Mockito.when(monthClose.getMonth()).thenReturn(month.atDay(1));
        Mockito.when(monthClose.getStatus()).thenReturn(MonthCloseStatus.OPEN);
        Mockito.when(monthClose.getClosedBy()).thenReturn(null);
        Mockito.when(monthCloseService.getMonthClose(month))
                .thenReturn(monthClose);

        // when & then
        mockMvc.perform(get("/api/month-closes/{month}", month)
                        .with(jwt().authorities(Role.ACCOUNTANT.authority())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.month").value("2026-01-01"))
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.data.closedBy").doesNotExist())
                .andExpect(jsonPath("$.data.closedAt").doesNotExist());

        Mockito.verify(monthCloseService).getMonthClose(month);
    }
    // 회계 담당자가 마감을 취소하면 OPEN 상태를 반환하고 확정자와 확정일시는 비어 있다.
    @Test
    void cancelsMonthCloseSuccessfully() throws Exception {
        // given
        var month = YearMonth.of(2026, 1);
        var monthClose = Mockito.mock(MonthClose.class);

        Mockito.when(monthClose.getMonth()).thenReturn(month.atDay(1));
        Mockito.when(monthClose.getStatus()).thenReturn(MonthCloseStatus.OPEN);
        Mockito.when(monthClose.getClosedBy()).thenReturn(null);
        Mockito.when(monthCloseService.cancelMonthClose(month))
                .thenReturn(monthClose);

        // when&then
        mockMvc.perform(post("/api/month-closes/{month}/cancel", month)
                        .with(jwt().authorities(Role.ACCOUNTANT.authority())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.month").value("2026-01-01"))
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.data.closedBy").doesNotExist())
                .andExpect(jsonPath("$.data.closedAt").doesNotExist());
        Mockito.verify(monthCloseService).cancelMonthClose(month);
    }

    // 회계 담당자의 JWT로 계정을 찾아 해당 사용자 ID로 월마감을 확정한다.
    @Test
    void confirmsMonthCloseSuccessfully() throws Exception {
        // given
        var month = YearMonth.of(2026, 1);
        var monthClose = Mockito.mock(MonthClose.class);
        Long userId = 1L;
        var subject = "test-user";
        var userAccount = Mockito.mock(UserAccount.class);
        Mockito.when(userAccount.getId()).thenReturn(userId);
        Mockito.when(userAccountRepository.findByKeycloakSub(subject))
                .thenReturn(Optional.of(userAccount));

        Mockito.when(monthClose.getMonth()).thenReturn(month.atDay(1));
        Mockito.when(monthClose.getStatus()).thenReturn(MonthCloseStatus.LOCKED);
        Mockito.when(monthClose.getClosedBy()).thenReturn(userId);
        Mockito.when(monthClose.getClosedAt()).thenReturn(OffsetDateTime.parse("2026-02-01T00:00:00Z"));
        Mockito.when(monthCloseService.confirmMonthClose(month, userId)).thenReturn(monthClose);

        // when & then
        mockMvc.perform(post("/api/month-closes/{month}/confirm", month)
                        .with(jwt().jwt(token -> token.subject(subject))
                                .authorities(Role.ACCOUNTANT.authority())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.month").value("2026-01-01"))
                .andExpect(jsonPath("$.data.status").value("LOCKED"))
                .andExpect(jsonPath("$.data.closedBy").value(userId.intValue()))
                .andExpect(jsonPath("$.data.closedAt").value("2026-02-01T00:00:00Z"));

        Mockito.verify(userAccountRepository).findByKeycloakSub(subject);
        Mockito.verify(monthCloseService).confirmMonthClose(month, userId);
    }
    // 인증 정보가 없으면 401로 거부한다.
    @Test
    void rejectsUnauthenticatedMonthCloseRequest() throws Exception {

        mockMvc.perform(get("/api/month-closes/2026-01"))
                        .andExpect(status().isUnauthorized());
        Mockito.verifyNoInteractions(userAccountRepository);
    }
    // ADMIN 단독 권한으로는 월마감 정보를 조회할 수 없다.
    @Test
    void rejectsMonthCloseRequestWithoutPermission() throws Exception {

        mockMvc.perform(get("/api/month-closes/2026-01")
                        .with(jwt().authorities(Role.ADMIN.authority())))
                .andExpect(status().isForbidden());
        Mockito.verifyNoInteractions(monthCloseService);
        Mockito.verifyNoInteractions(userAccountRepository);
    }

    // 해당 월의 마감 정보가 없으면 404와 공통 오류 메시지를 반환한다.
    @Test
    void returnsNotFoundWhenMonthCloseIsMissing() throws Exception {
        // given
        var month = YearMonth.of(2026, 1);
        Mockito.when(monthCloseService.getMonthClose(month))
                .thenThrow(new BusinessException(ErrorCode.MONTH_CLOSE_NOT_FOUND));

        // when & then
        mockMvc.perform(get("/api/month-closes/{month}", month)
                        .with(jwt().authorities(Role.ACCOUNTANT.authority())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(ErrorCode.MONTH_CLOSE_NOT_FOUND.getMessage()));

        Mockito.verify(monthCloseService).getMonthClose(month);
    }

    // 확정되지 않은 월을 취소하면 409와 공통 오류 메시지를 반환한다.
    @Test
    void returnsConflictWhenCancelingUnlockedMonth() throws Exception {
        // given: 서비스가 취소를 거절하는 상황
        var month = YearMonth.of(2026, 1);
        Mockito.when(monthCloseService.cancelMonthClose(month))
                .thenThrow(new BusinessException(ErrorCode.MONTH_NOT_LOCKED));

        // when & then: 취소를 요청하면 409가 와야 한다
        mockMvc.perform(post("/api/month-closes/{month}/cancel", month)
                        .with(jwt().authorities(Role.ACCOUNTANT.authority())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(ErrorCode.MONTH_NOT_LOCKED.getMessage()));

        Mockito.verify(monthCloseService).cancelMonthClose(month);
    }

    // 이미 확정된 월이거나, KPI가 계산되지 않은 건물이 있거나, 최근 배치가 성공하지 않았으면 확정하지 않고 409와 공통 오류 메시지를 반환한다.
    @ParameterizedTest
    @EnumSource(value = ErrorCode.class, names = {"MONTH_ALREADY_LOCKED", "KPI_NOT_CALCULATED", "MONTH_CLOSE_BATCH_NOT_SUCCEEDED"})
    void returnsConflictWhenMonthCannotBeConfirmed(ErrorCode errorCode) throws Exception {
        // given: 사용자는 찾았지만 서비스가 확정을 거절하는 상황
        var month = YearMonth.of(2026, 1);
        Long userId = 1L;
        var subject = "test-user";
        var userAccount = Mockito.mock(UserAccount.class);
        Mockito.when(userAccount.getId()).thenReturn(userId);
        Mockito.when(userAccountRepository.findByKeycloakSub(subject))
                .thenReturn(Optional.of(userAccount));
        Mockito.when(monthCloseService.confirmMonthClose(month, userId))
                .thenThrow(new BusinessException(errorCode));

        // when & then: 확정을 요청하면 409가 와야 한다
        mockMvc.perform(post("/api/month-closes/{month}/confirm", month)
                        .with(jwt().jwt(token -> token.subject(subject))
                                .authorities(Role.ACCOUNTANT.authority())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(errorCode.getMessage()));

        Mockito.verify(monthCloseService).confirmMonthClose(month, userId);
    }

    // 재계산을 요청하면 배치를 시작하고 202와 배치 실행 ID를 바로 반환한다.
    @Test
    void acceptsRecalculateRequest() throws Exception {
        var month = YearMonth.of(2026, 1);
        givenUser("test-user", 1L);
        var batchRun = Mockito.mock(BatchRun.class);
        Mockito.when(batchRun.getId()).thenReturn(7L);
        Mockito.when(monthCloseJobRunner.start(month, 1L)).thenReturn(batchRun);

        mockMvc.perform(post("/api/month-closes/{month}/recalculate", month)
                        .with(jwt().jwt(token -> token.subject("test-user"))
                                .authorities(Role.ACCOUNTANT.authority())))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.batchRunId").value(7));
    }

    // 확정된 월이거나 배치가 실행 중이면 재계산하지 않고 409와 공통 오류 메시지를 반환한다.
    @ParameterizedTest
    @EnumSource(value = ErrorCode.class, names = {"MONTH_CLOSE_LOCKED", "BATCH_ALREADY_RUNNING"})
    void returnsConflictWhenMonthCannotBeRecalculated(ErrorCode errorCode) throws Exception {
        var month = YearMonth.of(2026, 1);
        givenUser("test-user", 1L);
        Mockito.when(monthCloseJobRunner.start(month, 1L)).thenThrow(new BusinessException(errorCode));

        mockMvc.perform(post("/api/month-closes/{month}/recalculate", month)
                        .with(jwt().jwt(token -> token.subject("test-user"))
                                .authorities(Role.ACCOUNTANT.authority())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(errorCode.getMessage()));
    }

    // 회계 담당자가 아니면 재계산을 요청할 수 없다.
    @ParameterizedTest
    @EnumSource(value = Role.class, names = "ACCOUNTANT", mode = EnumSource.Mode.EXCLUDE)
    void rejectsRecalculateWithoutPermission(Role role) throws Exception {
        mockMvc.perform(post("/api/month-closes/2026-01/recalculate")
                        .with(jwt().authorities(role.authority())))
                .andExpect(status().isForbidden());

        Mockito.verifyNoInteractions(monthCloseJobRunner);
    }

    // JWT의 사용자 식별값으로 찾을 계정을 준비한다.
    private void givenUser(String subject, Long userId) {
        var userAccount = Mockito.mock(UserAccount.class);
        Mockito.when(userAccount.getId()).thenReturn(userId);
        Mockito.when(userAccountRepository.findByKeycloakSub(subject)).thenReturn(Optional.of(userAccount));
    }
}

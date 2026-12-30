package com.premis.domain.noi.controller;

import com.premis.batch.job.MonthCloseJobRunner;
import com.premis.domain.noi.dto.MonthCloseRecalculateResponse;
import com.premis.domain.noi.dto.MonthCloseResponse;
import com.premis.domain.noi.service.MonthCloseService;
import com.premis.domain.user.entity.UserAccount;
import com.premis.domain.user.repository.UserAccountRepository;
import com.premis.global.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;

@RestController
@RequestMapping("/api/month-closes")
@RequiredArgsConstructor
public class MonthCloseController {
    // service 주입
    private final MonthCloseService monthCloseService;
    private final UserAccountRepository userAccountRepository;
    private final MonthCloseJobRunner monthCloseJobRunner;


    // 월 마감 확정
    @PostMapping("/{month}/confirm")
    public ApiResponse<MonthCloseResponse> confirmMonthClose(
            @PathVariable YearMonth month,
            @AuthenticationPrincipal Jwt jwt
            ){
        // JWT의 Keycloak 사용자 식별값(sub)으로 우리 DB의 사용자를 찾아 확정자로 기록한다.
        var userId = findUserId(jwt);
        var monthClose = monthCloseService.confirmMonthClose(month, userId);

        return ApiResponse.ok(MonthCloseResponse.from(monthClose));
    }

    // 월 마감 조회
    @GetMapping("{month}")
    public ApiResponse<MonthCloseResponse> getMonthClose (
            @PathVariable YearMonth month
            ){
        var monthClose = monthCloseService.getMonthClose(month);
        return ApiResponse.ok(MonthCloseResponse.from(monthClose));
    }

    // 월마감 취소
    @PostMapping("/{month}/cancel")
    public ApiResponse<MonthCloseResponse> cancelMonthClose(
            @PathVariable YearMonth month
    ){
        var monthClose = monthCloseService.cancelMonthClose(month);

        return ApiResponse.ok(MonthCloseResponse.from(monthClose));
    }

    // 월마감 재계산, 배치는 뒤에서 실행하고 접수 결과만 바로 돌려준다.
    @PostMapping("/{month}/recalculate")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<MonthCloseRecalculateResponse> recalculateMonthClose(
            @PathVariable YearMonth month,
            @AuthenticationPrincipal Jwt jwt
    ) {
        var userId = findUserId(jwt);
        var batchRun = monthCloseJobRunner.start(month, userId);
        return ApiResponse.ok(new MonthCloseRecalculateResponse(batchRun.getId()));
    }

    // JWT의 Keycloak 사용자 식별값(sub)으로 우리 DB의 사용자를 찾는다.
    private Long findUserId(Jwt jwt) {
        return userAccountRepository.findByKeycloakSub(jwt.getSubject())
                .map(UserAccount::getId)
                .orElseThrow(() -> new AccessDeniedException("user_account에 없는 사용자"));

    }
}

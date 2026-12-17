package com.premis.domain.noi.controller;

import com.premis.domain.noi.dto.NoiResponse;
import com.premis.domain.noi.service.NoiService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class NoiController {
    // Service 주입
    private final NoiService noiService;

    @GetMapping("/kpis")
    public List<NoiResponse> getKpis(
            @RequestParam(required = false) Long buildingId,
            @RequestParam YearMonth fromMonth,
            @RequestParam YearMonth toMonth
    ) {
        // TODO: NoiService.getKpis를 구현하고 조회 기간을 검증한 뒤 각 월을 1일 기준 LocalDate로 변환한다.
        // TODO: buildingId가 없으면 전체 건물을 조회하고, 있으면 해당 건물만 조회한다.
        // TODO: 서비스에서 월별 공실률을 계산해 KPI 목록을 List<NoiResponse>로 변환한다.
        // TODO: API-47 응답에 수납률과 산출 상태를 포함하도록 DTO를 확장한다.
        throw new ResponseStatusException(HttpStatus.NOT_IMPLEMENTED, "월별 KPI 조회 기능은 구현 중입니다.");
    }
}

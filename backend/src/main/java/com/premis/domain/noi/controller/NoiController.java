package com.premis.domain.noi.controller;

import com.premis.domain.noi.dto.NoiResponse;
import com.premis.domain.noi.service.NoiService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/api/noi")
@RequiredArgsConstructor
public class NoiController {
    // Service 주입
    private final NoiService noiService;

    // 기간 내 월별 KPI를 조회한다. 건물 ID를 생략하면 전체 건물을 조회한다.
    @GetMapping
    public List<NoiResponse> getKpis(
            @RequestParam(required = false) Long buildingId,
            @RequestParam YearMonth fromMonth,
            @RequestParam YearMonth toMonth
    ) {
        return noiService.getKpis(buildingId, fromMonth, toMonth);
    }
}

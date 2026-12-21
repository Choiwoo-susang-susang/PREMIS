package com.premis.domain.noi.controller;

import com.premis.domain.noi.dto.NoiResponse;
import com.premis.domain.noi.service.NoiService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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
        return noiService.getKpis(buildingId, fromMonth, toMonth);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Void> handleIllegalArgumentException() {
        return ResponseEntity.badRequest().build();
    }
}

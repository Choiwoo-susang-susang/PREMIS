package com.premis.batch.admin;

/*
 * 1230_김주형_배치 수동 실행, 실행 이력 목록·상세 API 생성 (API-12, 13, 14)
 */

import com.premis.batch.admin.dto.BatchRunRequest;
import com.premis.batch.admin.dto.BatchRunResponse;
import com.premis.batch.admin.dto.BatchRunStartResponse;
import com.premis.global.common.ApiResponse;
import com.premis.global.common.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;

// 접근 권한은 ApiPermissions에서 관리한다 (시스템 관리자)
@RestController
@RequiredArgsConstructor
public class BatchAdminController {

    private final BatchAdminService batchAdminService;

    @PostMapping("/api/batch-runs")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<BatchRunStartResponse> run(@AuthenticationPrincipal Jwt jwt,
                                                  @Valid @RequestBody BatchRunRequest request) {
        return ApiResponse.ok(batchAdminService.run(jwt, request));
    }

    @GetMapping("/api/batch-runs")
    public ApiResponse<PageResponse<BatchRunResponse>> getBatchRuns(
            @RequestParam(required = false) BatchJobType jobType,
            @RequestParam(required = false) YearMonth targetMonth,
            @RequestParam(required = false) BatchRunStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.ok(batchAdminService.getBatchRuns(jobType, targetMonth, status, page, size));
    }

    @GetMapping("/api/batch-runs/{batchRunId}")
    public ApiResponse<BatchRunResponse> getBatchRun(@PathVariable Long batchRunId) {
        return ApiResponse.ok(batchAdminService.getBatchRun(batchRunId));
    }
}

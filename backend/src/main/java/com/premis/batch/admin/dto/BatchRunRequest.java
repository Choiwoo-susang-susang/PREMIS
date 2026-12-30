package com.premis.batch.admin.dto;

/*
 * 1230_김주형_배치 수동 실행 요청 생성
 */

import com.premis.batch.admin.BatchJobType;
import jakarta.validation.constraints.NotNull;

import java.time.YearMonth;

public record BatchRunRequest(
        @NotNull(message = "배치 종류를 선택해 주세요.") BatchJobType jobType,
        @NotNull(message = "대상 월을 입력해 주세요.") YearMonth targetMonth
) {
}

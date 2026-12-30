package com.premis.batch.admin;

/*
 * 1230_김주형_배치 수동 실행, 실행 이력 API 응답과 권한 테스트 생성
 */

import com.premis.batch.admin.dto.BatchRunRequest;
import com.premis.batch.admin.dto.BatchRunResponse;
import com.premis.batch.admin.dto.BatchRunStartResponse;
import com.premis.global.common.PageResponse;
import com.premis.global.config.CorsConfig;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import com.premis.global.security.Role;
import com.premis.global.security.SecurityConfig;
import com.premis.global.security.SecurityErrorHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.YearMonth;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BatchAdminController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, CorsConfig.class})
class BatchAdminControllerTest {

    private static final YearMonth DECEMBER = YearMonth.of(2026, 12);
    private static final String BILLING = """
            {"jobType": "MONTHLY_BILLING", "targetMonth": "2026-12"}
            """;

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private JwtDecoder jwtDecoder;
    @MockitoBean
    private BatchAdminService batchAdminService;

    @Test
    @DisplayName("관리자가 실행하면 202와 이력 번호를 돌려준다")
    void acceptsRun() throws Exception {
        given(batchAdminService.run(any(), eq(new BatchRunRequest(BatchJobType.MONTHLY_BILLING, DECEMBER))))
                .willReturn(new BatchRunStartResponse(7L));

        mockMvc.perform(post("/api/batch-runs").contentType(MediaType.APPLICATION_JSON).content(BILLING)
                        .with(jwt().authorities(Role.ADMIN.authority())))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.batchRunId").value(7));
    }

    @Test
    @DisplayName("같은 배치가 실행 중이면 409다")
    void rejectsDuplicateRun() throws Exception {
        given(batchAdminService.run(any(), any())).willThrow(new BusinessException(ErrorCode.BATCH_ALREADY_RUNNING));

        mockMvc.perform(post("/api/batch-runs").contentType(MediaType.APPLICATION_JSON).content(BILLING)
                        .with(jwt().authorities(Role.ADMIN.authority())))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("대상 월이 없거나 없는 배치 종류면 400이다")
    void rejectsBadInput() throws Exception {
        for (String body : List.of("{\"jobType\": \"MONTHLY_BILLING\"}",
                "{\"jobType\": \"UNKNOWN\", \"targetMonth\": \"2026-12\"}")) {
            mockMvc.perform(post("/api/batch-runs").contentType(MediaType.APPLICATION_JSON).content(body)
                            .with(jwt().authorities(Role.ADMIN.authority())))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(batchAdminService);
    }

    @Test
    @DisplayName("관리자가 아니면 실행도 조회도 할 수 없다")
    void allowsAdminOnly() throws Exception {
        mockMvc.perform(post("/api/batch-runs").contentType(MediaType.APPLICATION_JSON).content(BILLING)
                        .with(jwt().authorities(Role.ACCOUNTANT.authority())))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/batch-runs").with(jwt().authorities(Role.PM.authority())))
                .andExpect(status().isForbidden());
        verifyNoInteractions(batchAdminService);
    }

    @Test
    @DisplayName("이력 목록은 조건을 그대로 넘기고 대상 월을 연-월로 보여 준다")
    void returnsBatchRuns() throws Exception {
        BatchRun run = BatchRun.start(BatchJobType.MONTHLY_BILLING, DECEMBER, null);
        run.fail("71건 청구, 청구하지 못한 계약 번호: [5]");
        given(batchAdminService.getBatchRuns(BatchJobType.MONTHLY_BILLING, DECEMBER, BatchRunStatus.FAILED, 0, 20))
                .willReturn(new PageResponse<>(List.of(BatchRunResponse.from(run)), 0, 20, 1, 1));

        mockMvc.perform(get("/api/batch-runs").param("jobType", "MONTHLY_BILLING").param("targetMonth", "2026-12")
                        .param("status", "FAILED").with(jwt().authorities(Role.ADMIN.authority())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].targetMonth").value("2026-12"))
                .andExpect(jsonPath("$.data.content[0].errorMessage").value("71건 청구, 청구하지 못한 계약 번호: [5]"));
    }

    @Test
    @DisplayName("없는 이력을 찾으면 404다")
    void returnsNotFound() throws Exception {
        given(batchAdminService.getBatchRun(99L)).willThrow(new BusinessException(ErrorCode.BATCH_RUN_NOT_FOUND));

        mockMvc.perform(get("/api/batch-runs/99").with(jwt().authorities(Role.ADMIN.authority())))
                .andExpect(status().isNotFound());
    }
}

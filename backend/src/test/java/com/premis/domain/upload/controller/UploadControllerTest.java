package com.premis.domain.upload.controller;
/*
 * 1230_이관용_파일 업로드 테스트 코드 작성
 */

import com.premis.domain.upload.entity.UploadBatch;
import com.premis.domain.upload.entity.UploadError;
import com.premis.domain.upload.entity.UploadStatus;
import com.premis.domain.upload.entity.UploadType;
import com.premis.domain.upload.repository.UploadBatchRepository;
import com.premis.domain.upload.repository.UploadErrorRepository;
import com.premis.domain.upload.service.UploadService;
import com.premis.global.config.CorsConfig;
import com.premis.global.security.SecurityConfig;
import com.premis.global.security.SecurityErrorHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.*;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UploadController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, CorsConfig.class, UploadService.class})
public class UploadControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private UploadBatchRepository batchRepository;

    @MockitoBean
    private UploadErrorRepository errorRepository;

    private void givenRole(String role) {
        Jwt jwt = Jwt.withTokenValue("sample").header("alg", "RS256")
                .claim("preferred_username", "tester")
                .claim("realm_access", Map.of("roles", List.of(role))).build();
        given(jwtDecoder.decode("sample")).willReturn(jwt);
    }

    @Test
    @DisplayName("F-09 로그인 없이 업로드 입력을 요청하면 401 반환한다")
    void historyRequiresLogin() throws Exception {

        mvc.perform(get("/api/uploads"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(batchRepository);

    }


    @Test
    @DisplayName("F-09 종류와 상태로 검색한 업로드 이력을 페이지로 반환한다")
    void historyReturnsFilteredPage() throws Exception {
        givenRole("PM");
        UploadBatch batch = new UploadBatch(UploadType.EXPENSE, "운영비.xlsx", "a".repeat(64), 1L);
        ReflectionTestUtils.setField(batch, "id", 7L);
        batch.finishValidation(3, null, true);
        PageRequest page = PageRequest.of(1, 20);
        given(batchRepository.search(EnumSet.allOf(UploadType.class), UploadType.EXPENSE, UploadStatus.FAILED, page))
                .willReturn(new PageImpl<>(List.of(batch), page, 21));

        mvc.perform(get("/api/uploads").header("Authorization", "Bearer sample")
                        .param("type", "EXPENSE").param("status", "FAILED").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.totalElements").value(21))
                .andExpect(jsonPath("$.data.content[0].uploadId").value(7))
                .andExpect(jsonPath("$.data.content[0].fileName").value("운영비.xlsx"))
                .andExpect(jsonPath("$.data.content[0].totalRows").value(3))
                .andExpect(jsonPath("$.data.content[0].status").value("FAILED"))
                .andExpect(jsonPath("$.data.content[0].fileHash").doesNotExist());


    }

    @Test
    @DisplayName("F-09 페이지 번호가 음수이면 400을 반환한다")
    void negativePageReturns400() throws Exception {
        givenRole("ACCOUNTANT");

        mvc.perform(get("/api/uploads")
                        .header("Authorization", "Bearer sample")
                        .param("page", "-1"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(batchRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"DEPOSIT","EXPENSE"})
    @DisplayName("F-09 관리자가 입금이나 운영비 이력과 오류를 요청하면 403을 반환한다")
    void adminCannotReadBusinessHistoryOrErrors(String type) throws Exception {
        givenRole("ADMIN");
        mvc.perform(get("/api/uploads")
                        .header("Authorization", "Bearer sample")
                        .param("type", type))
                .andExpect(status().isForbidden());

        UploadBatch batch = new UploadBatch(UploadType.valueOf(type),"업무.xlsx","a".repeat(64), 1L);
        given(batchRepository.findById(7L)).willReturn(Optional.of(batch));
        mvc.perform(get("/api/uploads/7/errors").header("Authorization", "Bearer sample"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(errorRepository);
    }

    @Test
    @DisplayName("F-09 없는 업로드의 오류를 요청하면 404를 반환한다")
    void missingUploadReturns404() throws Exception {
        givenRole("EXECUTIVE");

        given(batchRepository.findById(7L)).willReturn(Optional.empty());

        mvc.perform(get("/api/uploads/7/errors").header("Authorization", "Bearer sample"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(errorRepository);
    }

    @Test
    @DisplayName("F-09 오류가 없는 업로드는 빈 목록을 반환한다")
    void existingUploadWithoutErrorsReturnsEmptyList() throws Exception {
        givenRole("PM");
        UploadBatch batch = new UploadBatch(UploadType.DEPOSIT,"입금.xlsx","a".repeat(64), 1L);
        batch.finishValidation(1,BigDecimal.TEN,false);

        given(batchRepository.findById(7L)).willReturn(Optional.of(batch));
        given(errorRepository.findByBatchIdOrderByIdAsc(7L)).willReturn(List.of());

        mvc.perform(get("/api/uploads/7/errors").header("Authorization", "Bearer sample"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data").isEmpty());
    }
    @Test
    @DisplayName("F-09 관리자는 이관 파일의 오류를 조회 할 수 있다")
    void adminCanReadMigrationErrors() throws Exception {
        givenRole("ADMIN");

        UploadBatch batch = new UploadBatch(UploadType.LEGACY_PAYMENT,"수납대장.xlsx","b".repeat(64), 2L);

        given(batchRepository.findById(7L)).willReturn(Optional.of(batch));

        given(errorRepository.findByBatchIdOrderByIdAsc(7L)).willReturn(List.of(new UploadError(batch,"수납",4,"금액 형식 오류")));

        mvc.perform(get("/api/uploads/7/errors").header("Authorization", "Bearer sample"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].sheetName").value("수납"))
                .andExpect(jsonPath("$.data[0].rowNo").value(4))
                .andExpect(jsonPath("$.data[0].message").value("금액 형식 오류"));
    }

}

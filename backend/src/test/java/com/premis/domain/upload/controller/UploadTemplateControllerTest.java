package com.premis.domain.upload.controller;

/*
 * 1230_이관용_엑셀 파일 양식 다운로드 테스트 코드
 */

import com.premis.domain.upload.service.UploadTemplateService;
import com.premis.global.config.CorsConfig;
import com.premis.global.security.SecurityConfig;
import com.premis.global.security.SecurityErrorHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UploadTemplateController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, CorsConfig.class, UploadTemplateService.class})
class UploadTemplateControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private void givenRole(String role) {
        Jwt jwt = Jwt.withTokenValue("sample").header("alg", "RS256")
                .claim("preferred_username", "tester")
                .claim("realm_access", Map.of("roles", List.of(role))).build();
        given(jwtDecoder.decode("sample")).willReturn(jwt);
    }

    @ParameterizedTest
    @CsvSource({
            "PM, DEPOSIT, 입금.xlsx",
            "PM, EXPENSE, 운영비.xlsx",
            "PM, LEGACY_CONTRACT, 계약대장.xlsx",
            "PM, LEGACY_PAYMENT, 수납대장.xlsx",
            "EXECUTIVE, DEPOSIT, 입금.xlsx",
            "EXECUTIVE, EXPENSE, 운영비.xlsx",
            "EXECUTIVE, LEGACY_CONTRACT, 계약대장.xlsx",
            "EXECUTIVE, LEGACY_PAYMENT, 수납대장.xlsx",
            "ACCOUNTANT, DEPOSIT, 입금.xlsx",
            "ACCOUNTANT, EXPENSE, 운영비.xlsx",
            "ACCOUNTANT, LEGACY_CONTRACT, 계약대장.xlsx",
            "ACCOUNTANT, LEGACY_PAYMENT, 수납대장.xlsx",
            "ADMIN, LEGACY_CONTRACT, 계약대장.xlsx",
            "ADMIN, LEGACY_PAYMENT, 수납대장.xlsx"
    })
    @DisplayName("F-09 허용된 양식은 한글 파일명과 엑셀 원본을 반환한다")
    void downloadsTemplate(String role, String type, String fileName) throws Exception {
        givenRole(role);
        byte[] expected = new ClassPathResource("excel-templates/" + type + ".xlsx").getContentAsByteArray();
        assertThat(expected).isNotEmpty();

        var response = mvc.perform(get("/api/upload-templates/{type}", type)
                        .header("Authorization", "Bearer sample"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andExpect(content().bytes(expected))
                .andReturn().getResponse();

        ContentDisposition disposition = ContentDisposition.parse(response.getHeader(HttpHeaders.CONTENT_DISPOSITION));
        assertThat(disposition.isAttachment()).isTrue();
        assertThat(disposition.getFilename()).isEqualTo(fileName);
    }

    @ParameterizedTest
    @ValueSource(strings = {"DEPOSIT", "EXPENSE"})
    @DisplayName("F-09 관리자가 입금이나 운영비 양식을 요청하면 403을 반환한다")
    void adminCannotDownloadBusinessTemplate(String type) throws Exception {
        givenRole("ADMIN");
        mvc.perform(get("/api/upload-templates/{type}", type)
                        .header("Authorization", "Bearer sample"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("F-09 로그인 없이 양식을 요청하면 401을 반환한다")
    void requiresLogin() throws Exception {
        mvc.perform(get("/api/upload-templates/LEGACY_CONTRACT"))
                .andExpect(status().isUnauthorized());
    }
}

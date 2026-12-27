package com.premis.domain.masterlease.controller;

/*
 * 1224_김주형_마스터리스 API 응답, 입력 검사, 권한 테스트 생성
 * 1227_김주형_계약서 첨부, 다운로드 테스트 추가
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.contract.dto.ContractFile;
import com.premis.domain.masterlease.dto.MasterLeaseCreateResponse;
import com.premis.domain.masterlease.dto.MasterLeaseFileResponse;
import com.premis.domain.masterlease.service.MasterLeaseFileService;
import com.premis.domain.masterlease.service.MasterLeaseService;
import com.premis.global.config.CorsConfig;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import com.premis.global.security.SecurityConfig;
import com.premis.global.security.SecurityErrorHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MasterLeaseController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, CorsConfig.class})
class MasterLeaseControllerTest {

    private static final String LEASE = """
            {"startDate": "2027-01-01", "endDate": "2029-12-31",
             "monthlyPayment": 70000000, "deposit": 0, "assigneeId": 7}
            """;

    @Autowired
    private MockMvc mockMvc;
    // 테스트에서는 Keycloak에 접속하지 않도록 토큰 해석기를 가짜로 둔다
    @MockitoBean
    private JwtDecoder jwtDecoder;
    @MockitoBean
    private MasterLeaseService masterLeaseService;
    @MockitoBean
    private MasterLeaseFileService masterLeaseFileService;

    @Test
    @DisplayName("마스터리스를 등록하면 201과 마스터리스 번호, 결재 번호를 돌려준다")
    void createsMasterLease() throws Exception {
        when(masterLeaseService.createMasterLease(any(), eq(1L), any()))
                .thenReturn(new MasterLeaseCreateResponse(10L, 20L));

        mockMvc.perform(post("/api/buildings/1/master-leases").with(role("PM"))
                        .contentType(MediaType.APPLICATION_JSON).content(LEASE))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.masterLeaseId").value(10))
                .andExpect(jsonPath("$.data.approvalId").value(20));
    }

    @Test
    @DisplayName("월 지급액이 0원이거나 필수값이 없으면 400을 받는다")
    void rejectsInvalidInput() throws Exception {
        mockMvc.perform(post("/api/buildings/1/master-leases").with(role("PM"))
                        .contentType(MediaType.APPLICATION_JSON).content(LEASE.replace("70000000", "0")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.monthlyPayment").value("월 지급액은 0원보다 커야 합니다."));
        mockMvc.perform(post("/api/buildings/1/master-leases").with(role("PM"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.assigneeId").value("수신자를 선택해 주세요."));
        verifyNoInteractions(masterLeaseService);
    }

    @Test
    @DisplayName("등록은 PM만 할 수 있다")
    void allowsOnlyPmToCreate() throws Exception {
        for (String role : List.of("EXECUTIVE", "ACCOUNTANT", "ADMIN")) {
            mockMvc.perform(post("/api/buildings/1/master-leases").with(role(role))
                            .contentType(MediaType.APPLICATION_JSON).content(LEASE))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(masterLeaseService);
    }

    @Test
    @DisplayName("목록은 승인 상태 조건을 넘겨 조회하고, 상세는 회계도 볼 수 있다")
    void allowsReading() throws Exception {
        mockMvc.perform(get("/api/buildings/1/master-leases").param("approvalStatus", "APPROVED")
                        .with(role("EXECUTIVE")))
                .andExpect(status().isOk());
        verify(masterLeaseService).getMasterLeases(1L, ApprovalStatus.APPROVED);
        mockMvc.perform(get("/api/master-leases/10").with(role("ACCOUNTANT")))
                .andExpect(status().isOk());
        verify(masterLeaseService).getMasterLease(10L);
    }

    @Test
    @DisplayName("PM이 계약서를 첨부하면 파일 이름과 크기를 돌려준다")
    void attachesFile() throws Exception {
        when(masterLeaseFileService.attachFile(any(), any()))
                .thenReturn(new MasterLeaseFileResponse(10L, "마스터리스_계약서_10.pdf", 5));

        mockMvc.perform(multipart("/api/master-leases/10/file").file("file", "%PDF-".getBytes()).with(role("PM")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fileName").value("마스터리스_계약서_10.pdf"))
                .andExpect(jsonPath("$.data.size").value(5));
    }

    @Test
    @DisplayName("파일을 보내지 않으면 400, PM이 아니면 403을 받고 첨부하지 않는다")
    void rejectsInvalidAttach() throws Exception {
        mockMvc.perform(multipart("/api/master-leases/10/file").with(role("PM")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(multipart("/api/master-leases/10/file").file("file", "%PDF-".getBytes()).with(role("ACCOUNTANT")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(masterLeaseFileService);
    }

    @Test
    @DisplayName("파일이 제한보다 크면 400과 안내를 받는다")
    void rejectsTooLargeFile() throws Exception {
        when(masterLeaseFileService.attachFile(any(), any())).thenThrow(new MaxUploadSizeExceededException(1));

        mockMvc.perform(multipart("/api/master-leases/10/file").file("file", "%PDF-".getBytes()).with(role("PM")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("파일은 20MB까지 첨부할 수 있습니다."));
    }

    @Test
    @DisplayName("계약서를 한글 이름의 첨부 파일로 내려받고, 없으면 404를 받는다")
    void downloadsFile() throws Exception {
        when(masterLeaseFileService.getFile(10L)).thenReturn(new ContractFile(
                "마스터리스_계약서_10.pdf", MediaType.APPLICATION_PDF, new ByteArrayResource("%PDF-".getBytes())));
        when(masterLeaseFileService.getFile(11L)).thenThrow(new BusinessException(ErrorCode.CONTRACT_FILE_NOT_FOUND));

        String disposition = mockMvc.perform(get("/api/master-leases/10/file").with(role("ACCOUNTANT")))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().bytes("%PDF-".getBytes()))
                .andReturn().getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION);
        assertThat(disposition).startsWith("attachment");
        assertThat(ContentDisposition.parse(disposition).getFilename()).isEqualTo("마스터리스_계약서_10.pdf");
        mockMvc.perform(get("/api/master-leases/11/file").with(role("PM")))
                .andExpect(status().isNotFound());
    }

    private RequestPostProcessor role(String role) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}

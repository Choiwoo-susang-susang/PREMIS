package com.premis.domain.contract.controller;

/*
 * 1223_김주형_관리비 항목 목록 API 응답과 권한 테스트 생성
 * 1223_김주형_계약 등록 API 응답, 입력 검사, 권한 테스트 추가
 * 1224_김주형_계약서 첨부, 다운로드 API 테스트 추가
 * 1227_김주형_계약 목록 API 테스트 추가
 * 1228_김주형_계약 상세 API 테스트 추가
 */

import com.premis.domain.contract.dto.ContractCreateResponse;
import com.premis.domain.contract.dto.ContractFile;
import com.premis.domain.contract.dto.ContractFileResponse;
import com.premis.domain.contract.dto.ContractSearchCondition;
import com.premis.domain.contract.dto.MgmtFeeItemResponse;
import com.premis.domain.contract.entity.ContractStatus;
import com.premis.domain.contract.service.ContractFileService;
import com.premis.domain.contract.service.ContractQueryService;
import com.premis.domain.contract.service.ContractService;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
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

@WebMvcTest(ContractController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, CorsConfig.class})
class ContractControllerTest {

    private static final String CONTRACT = """
            {"unitId": 1, "tenantId": 1, "deposit": 10000000,
             "startDate": "2027-01-01", "endDate": "2027-12-31", "rent": 1000000,
             "mgmtItems": [{"itemId": 1, "amount": 100000}], "assigneeId": 7}
            """;

    @Autowired
    private MockMvc mockMvc;
    // 테스트에서는 Keycloak에 접속하지 않도록 토큰 해석기를 가짜로 둔다
    @MockitoBean
    private JwtDecoder jwtDecoder;
    @MockitoBean
    private ContractService contractService;
    @MockitoBean
    private ContractFileService contractFileService;
    @MockitoBean
    private ContractQueryService contractQueryService;

    @Test
    @DisplayName("사용 중인 관리비 항목을 과세 여부와 함께 돌려준다")
    void returnsActiveMgmtFeeItems() throws Exception {
        when(contractService.getMgmtFeeItems(true)).thenReturn(List.of(
                new MgmtFeeItemResponse(1L, "CLEANING", "청소비", true),
                new MgmtFeeItemResponse(2L, "ELECTRICITY", "전기료", false)));

        mockMvc.perform(get("/api/mgmt-fee-items").param("isActive", "true").with(role("PM")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].name").value("청소비"))
                .andExpect(jsonPath("$.data[0].isTaxable").value(true))
                .andExpect(jsonPath("$.data[1].isTaxable").value(false));
    }

    @Test
    @DisplayName("isActive를 보내지 않으면 조건 없이 조회한다")
    void passesNullWithoutCondition() throws Exception {
        mockMvc.perform(get("/api/mgmt-fee-items").with(role("ACCOUNTANT")))
                .andExpect(status().isOk());
        verify(contractService).getMgmtFeeItems(null);
    }

    @Test
    @DisplayName("로그인하지 않으면 401을 받는다")
    void rejectsAnonymous() throws Exception {
        mockMvc.perform(get("/api/mgmt-fee-items"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(contractService);
    }

    @Test
    @DisplayName("계약을 등록하면 201과 계약 번호, 결재 번호, 관리비 합계를 돌려준다")
    void createsContract() throws Exception {
        when(contractService.createContract(any(), any()))
                .thenReturn(new ContractCreateResponse(10L, 20L, BigDecimal.valueOf(100_000)));

        mockMvc.perform(post("/api/contracts").with(role("PM"))
                        .contentType(MediaType.APPLICATION_JSON).content(CONTRACT))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.contractId").value(10))
                .andExpect(jsonPath("$.data.approvalId").value(20))
                .andExpect(jsonPath("$.data.mgmtFeeTotal").value(100000));
    }

    @Test
    @DisplayName("필수값이 없거나 관리비 금액이 음수면 400을 받고 등록하지 않는다")
    void rejectsInvalidContract() throws Exception {
        mockMvc.perform(post("/api/contracts").with(role("PM")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mgmtItems\": []}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.unitId").value("호실을 선택해 주세요."))
                .andExpect(jsonPath("$.data.assigneeId").value("수신자를 선택해 주세요."));
        mockMvc.perform(post("/api/contracts").with(role("PM")).contentType(MediaType.APPLICATION_JSON)
                        .content(CONTRACT.replace("\"amount\": 100000", "\"amount\": -1")))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(contractService);
    }

    @Test
    @DisplayName("기간이 겹치는 계약이 있으면 409를 받는다")
    void returnsConflictWhenOverlapped() throws Exception {
        when(contractService.createContract(any(), any()))
                .thenThrow(new BusinessException(ErrorCode.CONTRACT_PERIOD_OVERLAP));

        mockMvc.perform(post("/api/contracts").with(role("PM"))
                        .contentType(MediaType.APPLICATION_JSON).content(CONTRACT))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("같은 호실에 기간이 겹치는 계약이 있습니다."));
    }

    @Test
    @DisplayName("PM이 아니면 계약을 등록할 수 없다")
    void rejectsOtherRoles() throws Exception {
        for (String role : List.of("EXECUTIVE", "ACCOUNTANT", "ADMIN")) {
            mockMvc.perform(post("/api/contracts").with(role(role))
                            .contentType(MediaType.APPLICATION_JSON).content(CONTRACT))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(contractService);
    }

    @Test
    @DisplayName("PM이 계약서를 첨부하면 파일 이름과 크기를 돌려준다")
    void attachesFile() throws Exception {
        when(contractFileService.attachFile(any(), any()))
                .thenReturn(new ContractFileResponse(10L, "계약서_10.pdf", 5));

        mockMvc.perform(multipart("/api/contracts/10/file").file("file", "%PDF-".getBytes()).with(role("PM")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fileName").value("계약서_10.pdf"))
                .andExpect(jsonPath("$.data.size").value(5));
    }

    @Test
    @DisplayName("파일을 보내지 않으면 400, PM이 아니면 403을 받고 첨부하지 않는다")
    void rejectsInvalidAttach() throws Exception {
        mockMvc.perform(multipart("/api/contracts/10/file").with(role("PM")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(multipart("/api/contracts/10/file").file("file", "%PDF-".getBytes()).with(role("ACCOUNTANT")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(contractFileService);
    }

    @Test
    @DisplayName("파일이 제한보다 크면 400과 안내를 받는다")
    void rejectsTooLargeFile() throws Exception {
        when(contractFileService.attachFile(any(), any())).thenThrow(new MaxUploadSizeExceededException(1));

        mockMvc.perform(multipart("/api/contracts/10/file").file("file", "%PDF-".getBytes()).with(role("PM")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("파일은 20MB까지 첨부할 수 있습니다."));
    }

    @Test
    @DisplayName("계약서를 한글 이름의 첨부 파일로 내려받고, 없으면 404를 받는다")
    void downloadsFile() throws Exception {
        when(contractFileService.getFile(10L)).thenReturn(new ContractFile(
                "계약서_10.pdf", MediaType.APPLICATION_PDF, new ByteArrayResource("%PDF-".getBytes())));
        when(contractFileService.getFile(11L)).thenThrow(new BusinessException(ErrorCode.CONTRACT_FILE_NOT_FOUND));

        String disposition = mockMvc.perform(get("/api/contracts/10/file").with(role("ACCOUNTANT")))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().bytes("%PDF-".getBytes()))
                .andReturn().getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION);
        assertThat(disposition).startsWith("attachment");
        assertThat(ContentDisposition.parse(disposition).getFilename()).isEqualTo("계약서_10.pdf");
        mockMvc.perform(get("/api/contracts/11/file").with(role("PM")))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("계약 목록은 보낸 조건만 채워 조회하고, 쪽 크기는 20이 기본이다")
    void searchesContracts() throws Exception {
        mockMvc.perform(get("/api/contracts").param("buildingId", "1").param("status", "ACTIVE")
                        .param("from", "2027-01-01").with(role("ACCOUNTANT")))
                .andExpect(status().isOk());
        verify(contractQueryService).getContracts(new ContractSearchCondition(
                1L, null, ContractStatus.ACTIVE, null, null, LocalDate.of(2027, 1, 1), null), 0, 20);
    }

    @Test
    @DisplayName("없는 상태나 음수 쪽 번호면 400, 관리자면 403을 받는다")
    void rejectsInvalidSearch() throws Exception {
        mockMvc.perform(get("/api/contracts").param("status", "UNKNOWN").with(role("PM")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/contracts").param("page", "-1").with(role("PM")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/contracts").with(role("ADMIN")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(contractQueryService);
    }

    @Test
    @DisplayName("계약 상세는 회계도 볼 수 있고, 없는 계약이면 404, 관리자면 403을 받는다")
    void getsContract() throws Exception {
        when(contractQueryService.getContract(99L))
                .thenThrow(new BusinessException(ErrorCode.CONTRACT_NOT_FOUND));

        mockMvc.perform(get("/api/contracts/1").with(role("ACCOUNTANT"))).andExpect(status().isOk());
        mockMvc.perform(get("/api/contracts/99").with(role("PM"))).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/contracts/1").with(role("ADMIN"))).andExpect(status().isForbidden());
    }

    private RequestPostProcessor role(String role) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}

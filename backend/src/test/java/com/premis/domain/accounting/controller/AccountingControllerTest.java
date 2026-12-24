package com.premis.domain.accounting.controller;

/*
 * 1224_이관용_전표 목록 API 테스트 생성
 */

import com.premis.domain.accounting.dto.JournalEntryListResponse;
import com.premis.domain.accounting.entity.JournalEntryType;
import com.premis.domain.accounting.service.AccountingService;
import com.premis.global.config.CorsConfig;
import com.premis.global.security.SecurityConfig;
import com.premis.global.security.SecurityErrorHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;


import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AccountingController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, CorsConfig.class})
public class AccountingControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private JwtDecoder jwtDecoder;
    @MockitoBean
    private AccountingService accountingService;

    private RequestPostProcessor role(String role) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    @DisplayName("조회 조건을 서비스에 넘기고 합계를 돌려준다")
    void returnsJournalEntries() throws Exception {
        // given
        when(accountingService.getJournalEntries(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30),
                1L, JournalEntryType.RECEIPT, null, "103", null, 0, 20))
                .thenReturn(new JournalEntryListResponse(List.of(), 0, 20, 10, 1,
                        new BigDecimal("53867300"), new BigDecimal("53867300")));

        // when & then
        mockMvc.perform(get("/api/journal-entries").with(role("ACCOUNTANT"))
                        .param("from", "2026-11-01")
                        .param("to", "2026-11-30")
                        .param("buildingId", "1")
                        .param("entryType", "RECEIPT")
                        .param("accountCode", "103"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(10))
                .andExpect(jsonPath("$.data.totalDebit").value(53867300));
    }

    @Test
    @DisplayName("기간이 없거나 날짜·종류·페이지 크기가 잘못되면 400을 돌려준다")
    void rejectsInvalidParameters() throws Exception {
        mockMvc.perform(get("/api/journal-entries").with(role("PM")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/journal-entries").with(role("PM"))
                        .param("from", "11월").param("to", "2026-11-30"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/journal-entries").with(role("PM"))
                        .param("from", "2026-11-01").param("to", "2026-11-30").param("entryType", "ETC"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/journal-entries").with(role("PM"))
                        .param("from", "2026-11-01").param("to", "2026-11-30").param("size", "101"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("시스템 관리자는 전표를 조회할 수 없다")
    void rejectsAdmin() throws Exception {
        mockMvc.perform(get("/api/journal-entries").with(role("ADMIN"))
                        .param("from", "2026-11-01").param("to", "2026-11-30"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("없는 전표는 404, 숫자가 아닌 전표 id는 400을 돌려준다")
    void rejectsWrongEntryId() throws Exception {
        // given
        when(accountingService.getJournalEntry(999L))
                .thenThrow(new BusinessException(ErrorCode.JOURNAL_ENTRY_NOT_FOUND));

        // when & then
        mockMvc.perform(get("/api/journal-entries/999").with(role("PM")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("해당 전표를 찾을 수 없습니다."));
        mockMvc.perform(get("/api/journal-entries/abc").with(role("PM")))
                .andExpect(status().isBadRequest());
    }
}

package com.premis.domain.accounting.controller;

/*
 * 1224_이관용_전표 목록 조회 API 생성 (API-44)
 */

import com.premis.domain.accounting.dto.JournalEntryListResponse;
import com.premis.domain.accounting.entity.JournalEntryStatus;
import com.premis.domain.accounting.entity.JournalEntryType;
import com.premis.domain.accounting.service.AccountingService;
import com.premis.global.common.ApiResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.time.LocalDate;
import com.premis.domain.accounting.dto.JournalEntryDetailResponse;
import org.springframework.web.bind.annotation.PathVariable;


@RestController
public class AccountingController {

    private final AccountingService accountingService;
    public AccountingController(AccountingService accountingService) {
        this.accountingService = accountingService;
    }

    @GetMapping("/api/journal-entries")
    public ApiResponse<JournalEntryListResponse> getJournalEntries(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long buildingId,
            @RequestParam(required = false) JournalEntryType entryType,
            @RequestParam(required = false) JournalEntryStatus status,
            @RequestParam(required = false) String accountCode,
            @RequestParam(required = false) String entryNo,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ){
        return ApiResponse.ok(accountingService.getJournalEntries(from, to, buildingId, entryType, status, accountCode,entryNo,page, size));
    }

    @GetMapping("/api/journal-entries/{entryId}")
    public ApiResponse<JournalEntryDetailResponse> getJournalEntry(@PathVariable Long entryId) {
        return ApiResponse.ok(accountingService.getJournalEntry(entryId));
    }

}

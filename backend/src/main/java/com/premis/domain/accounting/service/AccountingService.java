package com.premis.domain.accounting.service;

/*
 * 1223_이관용_청구 전표 자동 분개 생성
 */

import com.premis.domain.accounting.dto.ChargeJournalRequest;
import com.premis.domain.accounting.entity.AccountCode;
import com.premis.domain.accounting.entity.JournalAccount;
import com.premis.domain.accounting.entity.JournalEntry;
import com.premis.domain.accounting.repository.AccountCodeRepository;
import com.premis.domain.accounting.repository.JournalEntryRepository;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.premis.domain.accounting.dto.JournalEntryListResponse;
import com.premis.domain.accounting.dto.JournalEntryResponse;
import com.premis.domain.accounting.dto.JournalTotal;
import com.premis.domain.accounting.entity.JournalEntryStatus;
import com.premis.domain.accounting.entity.JournalEntryType;
import com.premis.domain.building.entity.Building;
import com.premis.domain.building.repository.BuildingRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.premis.domain.accounting.dto.JournalEntryDetailResponse;


@Service
public class AccountingService {

    private static final Logger log = LoggerFactory.getLogger(AccountingService.class);

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    // 전표번호 모양. 괄호 안의 숫자가 전표 id다. 예: JE-202611-000082 → 82
    private static final Pattern ENTRY_NO = Pattern.compile("(?i)JE-\\d{6}-(\\d{1,18})");

    private final AccountCodeRepository accountCodeRepository;
    private final JournalEntryRepository journalEntryRepository;
    private final BuildingRepository buildingRepository;

    public AccountingService(AccountCodeRepository accountCodeRepository, JournalEntryRepository journalEntryRepository,  BuildingRepository buildingRepository) {
        this.accountCodeRepository = accountCodeRepository;
        this.journalEntryRepository = journalEntryRepository;
        this.buildingRepository = buildingRepository;
    }

    // 청구 -> 차변 : 미수금 / 대변 : 임대수익·관리비수익·부가세예수금
    @Transactional(propagation = Propagation.MANDATORY)
    public Long postCharge(ChargeJournalRequest request) {
        checkPositive(request.totalAmount());

        JournalEntry entry = JournalEntry.charge(
                request.invoiceId(),
                request.buildingId(),
                request.billingMonth(),
                LocalDate.now(SEOUL));
        entry.debit(account(JournalAccount.RECEIVABLE), request.totalAmount());
        entry.credit(account(JournalAccount.RENT_REVENUE), request.rentSupplyAmount());
        entry.credit(account(JournalAccount.MGMT_REVENUE), request.mgmtSupplyAmount());
        entry.credit(account(JournalAccount.VAT_PAYABLE), request.vatAmount());

        return save(entry);
    }

    // 수납 -> 차변 : 보통예금 / 대변 : 미수금
    @Transactional(propagation = Propagation.MANDATORY)
    public Long postReceipt(Long allocationId, Long buildingId, LocalDate depositDate, BigDecimal amount) {
        checkPositive(amount);

        JournalEntry entry = JournalEntry.receipt(
                allocationId,
                buildingId,
                YearMonth.from(depositDate),
                LocalDate.now(SEOUL));
        entry.debit(account(JournalAccount.BANK_DEPOSIT), amount);
        entry.credit(account(JournalAccount.RECEIVABLE), amount);

        return save(entry);
    }

    // 임대인 지급액 -> 차변 : 지급임차료 / 대변 : 미지급금
    @Transactional(propagation = Propagation.MANDATORY)
    public Long postLeasePayment(Long expenseEntryId, Long buildingId, YearMonth expenseMonth, BigDecimal amount) {
        checkPositive(amount);

        JournalEntry entry = JournalEntry.expense(
                expenseEntryId,
                buildingId,
                expenseMonth,
                LocalDate.now(SEOUL));
        entry.debit(account(JournalAccount.LEASE_EXPENSE), amount);
        entry.credit(account(JournalAccount.PAYABLE), amount);

        return save(entry);
    }

    // 전표 목록과 합계 조회
    @Transactional(readOnly = true)
    public JournalEntryListResponse getJournalEntries(LocalDate from, LocalDate to, Long buildingId,
                                                      JournalEntryType entryType, JournalEntryStatus status,
                                                      String accountCode, String entryNo,
                                                      int page, int size) {
        if (from.isAfter(to)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }

        Long entryId = null;
        if (entryNo != null && !entryNo.isBlank()) {
            Matcher matcher = ENTRY_NO.matcher(entryNo.trim());
            if (!matcher.matches()) {
                throw new BusinessException(ErrorCode.INVALID_INPUT);
            }
            entryId = Long.valueOf(matcher.group(1));
        }

        Page<JournalEntry> found = journalEntryRepository.search(
                from, to, buildingId, entryType, status, accountCode, entryId,
                PageRequest.of(page, size));

        List<Long> entryIds = new ArrayList<>();
        for (JournalEntry entry : found.getContent()) {
            entryIds.add(entry.getId());
        }
        List<JournalEntry> entries = journalEntryRepository.findWithLines(entryIds);

        JournalEntryStatus totalStatus = status;
        if (totalStatus == null) {
            totalStatus = JournalEntryStatus.POSTED;
        }
        JournalTotal total = journalEntryRepository.sum(from, to, buildingId, entryType, totalStatus, accountCode, entryId);

        return new JournalEntryListResponse(
                toResponses(entries),
                page,
                size,
                found.getTotalElements(),
                found.getTotalPages(),
                total.debit(),
                total.credit());
    }

    // 전표 한 건과 분개줄 조회
    @Transactional(readOnly = true)
    public JournalEntryDetailResponse getJournalEntry(Long entryId) {
        List<JournalEntry> found = journalEntryRepository.findWithLines(List.of(entryId));
        if (found.isEmpty()) {
            throw new BusinessException(ErrorCode.JOURNAL_ENTRY_NOT_FOUND);
        }

        JournalEntryResponse summary = toResponses(found).getFirst();
        return JournalEntryDetailResponse.of(summary, found.getFirst().getLines());
    }

    private List<JournalEntryResponse> toResponses(List<JournalEntry> entries) {

        Set<Long> buildingIds = new HashSet<>();
        for (JournalEntry entry : entries) {
            buildingIds.add(entry.getBuildingId());
        }

        Map<Long, String> buildingNames = new HashMap<>();
        for (Building building : buildingRepository.findAllById(buildingIds)) {
            buildingNames.put(building.getId(), building.getName());
        }

        List<JournalEntryResponse> responses = new ArrayList<>();
        for (JournalEntry entry : entries) {
            responses.add(JournalEntryResponse.of(entry, buildingNames.get(entry.getBuildingId())));
        }
        return responses;
    }



    private void checkPositive(BigDecimal amount){
        if (amount.signum() <= 0){
            throw new BusinessException(ErrorCode.INVALID_JOURNAL_AMOUNT);
        }
    }

    private AccountCode account(JournalAccount account){
        Optional<AccountCode> found = accountCodeRepository
                .findByCodeAndActiveTrue(account.getCode());

        if(found.isEmpty()){
            log.error("계정 과목을 찾을수 없음 : {} {}",account.getCode(),account.getAccountName());
            throw new BusinessException(ErrorCode.ACCOUNT_CODE_NOT_FOUND);
        }
        return found.get();
    }

    private Long save(JournalEntry entry) {
        if(!entry.isBalanced()){
            log.error("청구 전표의 차변과 대변이 일치 하지 않음: invoiceId={}",entry.getInvoiceId());
            throw new BusinessException(ErrorCode.JOURNAL_NOT_BALANCED);
        }

        JournalEntry saveEntry = journalEntryRepository.save(entry);
        return saveEntry.getId();
    }

}

package com.premis.domain.payment.service;

/*
 * 1230_백종민_입금 목록과 입금에 연결할 수 있는 청구를 찾는 서비스 추가
 */

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.premis.domain.billing.dto.UnpaidInvoiceResponse;
import com.premis.domain.billing.repository.InvoiceRepository;
import com.premis.domain.payment.dto.BankDepositResponse;
import com.premis.domain.payment.dto.BankDepositRow;
import com.premis.domain.payment.dto.BankDepositSearchCondition;
import com.premis.domain.payment.dto.PaymentCandidateCondition;
import com.premis.domain.payment.entity.BankDeposit;
import com.premis.domain.payment.repository.BankDepositRepository;
import com.premis.global.common.PageResponse;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;

@Service
@Transactional(readOnly = true)
public class PaymentService {

    private static final int PAGE_SIZE = 20;

    private final BankDepositRepository bankDepositRepository;
    private final InvoiceRepository invoiceRepository;

    public PaymentService(BankDepositRepository bankDepositRepository, InvoiceRepository invoiceRepository) {
        this.bankDepositRepository = bankDepositRepository;
        this.invoiceRepository = invoiceRepository;
    }

    public PageResponse<BankDepositResponse> getDeposits(BankDepositSearchCondition condition, int page) {
        checkSearch(condition, page);
        return PageResponse.of(search(condition, page).map(BankDepositResponse::of));
    }

    // 조건을 안 주면 입금에서 찾은 계약의 청구를, 조건을 주면 그 조건에 맞는 청구를 찾는다
    public List<UnpaidInvoiceResponse> getCandidates(Long depositId, PaymentCandidateCondition condition) {
        BankDeposit deposit = findDeposit(depositId);
        return condition.isEmpty() ? findByContract(deposit) : findByCondition(condition);
    }

    private void checkSearch(BankDepositSearchCondition condition, int page) {
        if (page < 0 || condition.isPeriodReversed()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
    }

    private Page<BankDepositRow> search(BankDepositSearchCondition condition, int page) {
        return bankDepositRepository.search(condition.matchStatus(), digitsOnly(condition.virtualAccountNo()),
                condition.from(), condition.to(), condition.uploadId(), PageRequest.of(page, PAGE_SIZE));
    }

    private BankDeposit findDeposit(Long depositId) {
        return bankDepositRepository.findById(depositId)
                .orElseThrow(() -> new BusinessException(ErrorCode.DEPOSIT_NOT_FOUND));
    }

    // 찾은 계약이 없으면 contractId가 null이라 아직 다 받지 못한 청구가 모두 나온다
    private List<UnpaidInvoiceResponse> findByContract(BankDeposit deposit) {
        return invoiceRepository.findUnpaid(deposit.getContractId(), null, null, null, null);
    }

    private List<UnpaidInvoiceResponse> findByCondition(PaymentCandidateCondition condition) {
        return invoiceRepository.findUnpaid(null, digitsOnly(condition.virtualAccountNo()), condition.buildingId(),
                blankToNull(condition.unitNo()), blankToNull(condition.companyName()));
    }

    // 9001-0000-0001처럼 적어도 찾을 수 있게 숫자만 남긴다
    private String digitsOnly(String text) {
        String value = blankToNull(text);
        return value == null ? null : value.replaceAll("\\D", "");
    }

    // 화면에서 빈 칸으로 보낸 조건은 안 보낸 것과 같게 본다
    private String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
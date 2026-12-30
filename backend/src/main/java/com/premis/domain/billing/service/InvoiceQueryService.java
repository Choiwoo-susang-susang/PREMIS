package com.premis.domain.billing.service;

/*
 * 1230_김주형_청구 목록, 상세 조회 생성
 */

import com.premis.domain.accounting.dto.JournalEntryDetailResponse;
import com.premis.domain.accounting.repository.JournalEntryRepository;
import com.premis.domain.accounting.service.AccountingService;
import com.premis.domain.billing.dto.InvoiceDetailResponse;
import com.premis.domain.billing.dto.InvoiceDetailResponse.Cancellation;
import com.premis.domain.billing.dto.InvoiceDetailResponse.Line;
import com.premis.domain.billing.dto.InvoiceListResponse;
import com.premis.domain.billing.dto.InvoiceResponse;
import com.premis.domain.billing.entity.Invoice;
import com.premis.domain.billing.entity.InvoiceLine;
import com.premis.domain.billing.entity.InvoiceStatus;
import com.premis.domain.billing.repository.InvoiceLineRepository;
import com.premis.domain.billing.repository.InvoiceRepository;
import com.premis.domain.contract.entity.MgmtFeeItem;
import com.premis.domain.contract.repository.ContractRepository;
import com.premis.domain.contract.repository.MgmtFeeItemRepository;
import com.premis.domain.user.repository.UserAccountRepository;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class InvoiceQueryService {

    private final InvoiceRepository invoiceRepository;
    private final InvoiceLineRepository invoiceLineRepository;
    private final MgmtFeeItemRepository mgmtFeeItemRepository;
    private final ContractRepository contractRepository;
    private final UserAccountRepository userAccountRepository;
    private final JournalEntryRepository journalEntryRepository;
    private final AccountingService accountingService;

    public InvoiceQueryService(InvoiceRepository invoiceRepository,
                               InvoiceLineRepository invoiceLineRepository,
                               MgmtFeeItemRepository mgmtFeeItemRepository,
                               ContractRepository contractRepository,
                               UserAccountRepository userAccountRepository,
                               JournalEntryRepository journalEntryRepository,
                               AccountingService accountingService) {
        this.invoiceRepository = invoiceRepository;
        this.invoiceLineRepository = invoiceLineRepository;
        this.mgmtFeeItemRepository = mgmtFeeItemRepository;
        this.contractRepository = contractRepository;
        this.userAccountRepository = userAccountRepository;
        this.journalEntryRepository = journalEntryRepository;
        this.accountingService = accountingService;
    }

    public InvoiceListResponse getInvoices(YearMonth month, Long buildingId, InvoiceStatus status, Long tenantId,
                                           int page, int size) {
        LocalDate billingMonth = month.atDay(1);
        Page<InvoiceResponse> invoices = invoiceRepository.search(
                billingMonth, buildingId, status, tenantId, PageRequest.of(page, size));
        return InvoiceListResponse.of(invoices, invoiceRepository.sum(billingMonth, buildingId, status, tenantId));
    }

    // 청구 한 건에 항목 줄, 취소 정보, 전표를 붙여 돌려준다
    public InvoiceDetailResponse getInvoice(Long invoiceId) {
        InvoiceResponse row = invoiceRepository.findRow(invoiceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVOICE_NOT_FOUND));
        Invoice invoice = invoiceRepository.findById(invoiceId).orElseThrow();
        String virtualAccountNo = contractRepository.findById(invoice.getContractId()).orElseThrow()
                .getVirtualAccountNo();
        return new InvoiceDetailResponse(row, virtualAccountNo,
                findLines(invoiceId), findCancellation(invoice), findJournal(invoiceId));
    }

    // 항목 번호 대신 화면에 보여 줄 관리비 이름을 붙인다
    private List<Line> findLines(Long invoiceId) {
        List<InvoiceLine> lines = invoiceLineRepository.findByInvoiceIdOrderByIdAsc(invoiceId);
        List<Long> itemIds = lines.stream().map(InvoiceLine::getItemId).filter(Objects::nonNull).toList();
        Map<Long, String> itemNames = mgmtFeeItemRepository.findAllById(itemIds).stream()
                .collect(Collectors.toMap(MgmtFeeItem::getId, MgmtFeeItem::getName));
        return lines.stream()
                .map(line -> Line.of(line, itemNames.get(line.getItemId())))
                .toList();
    }

    private Cancellation findCancellation(Invoice invoice) {
        if (invoice.getStatus() != InvoiceStatus.CANCELLED) {
            return null;
        }
        String name = userAccountRepository.findById(invoice.getCancelledBy()).orElseThrow().getName();
        return new Cancellation(name, invoice.getCancelledAt(), invoice.getCancelReason());
    }

    private JournalEntryDetailResponse findJournal(Long invoiceId) {
        return journalEntryRepository.findByInvoiceId(invoiceId)
                .map(entry -> accountingService.getJournalEntry(entry.getId()))
                .orElse(null);
    }
}

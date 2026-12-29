package com.premis.domain.billing.service;

/*
 * 1229_김주형_계약 1건의 월 청구 생성 추가
 * 1229_김주형_늦게 승인된 계약과 갱신의 지난달 차액을 조정 줄로 추가
 */

import com.premis.domain.accounting.dto.ChargeJournalRequest;
import com.premis.domain.accounting.service.AccountingService;
import com.premis.domain.billing.dto.BillingAmount;
import com.premis.domain.billing.entity.Invoice;
import com.premis.domain.billing.entity.InvoiceLine;
import com.premis.domain.billing.repository.InvoiceLineRepository;
import com.premis.domain.billing.repository.InvoiceRepository;
import com.premis.domain.building.entity.Unit;
import com.premis.domain.building.repository.UnitRepository;
import com.premis.domain.contract.entity.Contract;
import com.premis.domain.contract.entity.ContractSource;
import com.premis.domain.contract.entity.ContractTerm;
import com.premis.domain.contract.entity.ContractTermMgmtItem;
import com.premis.domain.contract.entity.MgmtFeeItem;
import com.premis.domain.contract.repository.ContractRepository;
import com.premis.domain.contract.repository.ContractTermMgmtItemRepository;
import com.premis.domain.contract.repository.ContractTermRepository;
import com.premis.domain.contract.repository.MgmtFeeItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class BillingService {

    private final InvoiceRepository invoiceRepository;
    private final InvoiceLineRepository invoiceLineRepository;
    private final ContractRepository contractRepository;
    private final ContractTermRepository contractTermRepository;
    private final ContractTermMgmtItemRepository termMgmtItemRepository;
    private final MgmtFeeItemRepository mgmtFeeItemRepository;
    private final UnitRepository unitRepository;
    private final AccountingService accountingService;

    public BillingService(InvoiceRepository invoiceRepository,
                          InvoiceLineRepository invoiceLineRepository,
                          ContractRepository contractRepository,
                          ContractTermRepository contractTermRepository,
                          ContractTermMgmtItemRepository termMgmtItemRepository,
                          MgmtFeeItemRepository mgmtFeeItemRepository,
                          UnitRepository unitRepository,
                          AccountingService accountingService) {
        this.invoiceRepository = invoiceRepository;
        this.invoiceLineRepository = invoiceLineRepository;
        this.contractRepository = contractRepository;
        this.contractTermRepository = contractTermRepository;
        this.termMgmtItemRepository = termMgmtItemRepository;
        this.mgmtFeeItemRepository = mgmtFeeItemRepository;
        this.unitRepository = unitRepository;
        this.accountingService = accountingService;
    }

    // 계약 1건의 한 달 청구서와 전표를 만든다. 합계가 0원 이하면 만들지 않고 false
    // terms는 그 달에 걸친 한 계약의 조건이고 시작일 순서다. 월 중간에 갱신하면 2개
    @Transactional
    public boolean createInvoice(List<ContractTerm> terms, YearMonth month, Long batchRunId) {
        // 조건이 2개면 갱신 후 조건을 청구서에 연결한다
        ContractTerm lastTerm = terms.getLast();
        List<BillingAmount> amounts = calculateAmounts(terms, month);
        amounts.addAll(calculateAdjustments(lastTerm.getContractId(), month));

        BigDecimal rent = BigDecimal.ZERO;
        BigDecimal mgmt = BigDecimal.ZERO;
        BigDecimal vat = BigDecimal.ZERO;
        for (BillingAmount amount : amounts) {
            if (amount.isRent()) {
                rent = rent.add(amount.supplyAmount());
            } else {
                mgmt = mgmt.add(amount.supplyAmount());
            }
            vat = vat.add(amount.vatAmount());
        }
        BigDecimal total = rent.add(mgmt).add(vat);
        if (total.signum() <= 0) {
            return false;
        }

        Invoice invoice = invoiceRepository.save(
                new Invoice(lastTerm.getContractId(), lastTerm.getId(), month, total, batchRunId));
        saveLines(invoice.getId(), amounts, month);

        Unit unit = unitRepository.findById(lastTerm.getUnitId()).orElseThrow();
        accountingService.postCharge(new ChargeJournalRequest(
                invoice.getId(), unit.getBuilding().getId(), month, total, rent, mgmt, vat));
        return true;
    }

    // 임대료 한 줄과 관리비 항목별 한 줄의 금액을 계산
    private List<BillingAmount> calculateAmounts(List<ContractTerm> terms, YearMonth month) {
        List<BillingAmount> amounts = new ArrayList<>();
        addAmount(amounts, null, month, BillingCalculator.prorate(sumRent(terms, month), 1, month), true);

        Map<Long, BigDecimal> mgmtSums = sumMgmt(terms, month);
        for (MgmtFeeItem item : mgmtFeeItemRepository.findAllById(mgmtSums.keySet())) {
            BigDecimal supply = BillingCalculator.prorate(mgmtSums.get(item.getId()), 1, month);
            addAmount(amounts, item.getId(), month, supply, item.isTaxable());
        }
        return amounts;
    }

    // 지난달까지 달마다 (올바른 금액 - 이미 청구한 금액)을 구한다. 차이가 없으면 줄을 만들지 않는다
    private List<BillingAmount> calculateAdjustments(Long contractId, YearMonth billingMonth) {
        List<ContractTerm> allTerms = contractTermRepository.findByContractIdOrderByStartDateAsc(contractId);
        List<InvoiceLine> billedLines = invoiceLineRepository.findBilledLines(contractId);
        YearMonth firstMonth = findFirstMonth(contractId, allTerms, billedLines, billingMonth);

        List<BillingAmount> adjustments = new ArrayList<>();
        for (YearMonth month = firstMonth; month.isBefore(billingMonth); month = month.plusMonths(1)) {
            adjustments.addAll(subtractBilled(calculateAmounts(allTerms, month), billedLines, month));
        }
        return adjustments;
    }
    
    // 비교를 시작할 달. 청구한 적이 있으면 처음 청구한 달, 없으면 계약이 시작한 달이다
    // 청구한 적이 없는 이관 계약은 지난 금액을 청구하지 않는다. 시스템을 쓰기 전에 받은 돈을 알 수 없다
    private YearMonth findFirstMonth(Long contractId, List<ContractTerm> allTerms,
                                     List<InvoiceLine> billedLines, YearMonth billingMonth) {
        if (!billedLines.isEmpty()) {
            return YearMonth.from(billedLines.getFirst().getServiceMonth());
        }
        Contract contract = contractRepository.findById(contractId).orElseThrow();
        if (contract.getSource() == ContractSource.LEGACY) {
            return billingMonth;
        }
        return YearMonth.from(allTerms.getFirst().getStartDate());
    }

    // 한 달의 올바른 금액에서 그 달에 이미 청구한 금액을 항목별로 뺀다. 임대료는 항목 번호가 null이다
    private List<BillingAmount> subtractBilled(List<BillingAmount> correctAmounts,
                                               List<InvoiceLine> billedLines, YearMonth month) {
        Map<Long, BigDecimal> supplies = new HashMap<>();
        Map<Long, BigDecimal> vats = new HashMap<>();
        for (BillingAmount amount : correctAmounts) {
            supplies.merge(amount.itemId(), amount.supplyAmount(), BigDecimal::add);
            vats.merge(amount.itemId(), amount.vatAmount(), BigDecimal::add);
        }
        for (InvoiceLine line : billedLines) {
            if (line.getServiceMonth().equals(month.atDay(1))) {
                supplies.merge(line.getItemId(), line.getSupplyAmount().negate(), BigDecimal::add);
                vats.merge(line.getItemId(), line.getVatAmount().negate(), BigDecimal::add);
            }
        }

        List<BillingAmount> differences = new ArrayList<>();
        for (Long itemId : supplies.keySet()) {
            if (supplies.get(itemId).signum() != 0) {
                differences.add(new BillingAmount(itemId, month, supplies.get(itemId), vats.get(itemId)));
            }
        }
        return differences;
    }

    // 조건마다 월 임대료 x 날 수를 더한다. 원 미만을 한 번만 버리려고 나누기는 다 더한 뒤에 한다
    private BigDecimal sumRent(List<ContractTerm> terms, YearMonth month) {
        BigDecimal sum = BigDecimal.ZERO;
        for (ContractTerm term : terms) {
            long days = BillingCalculator.countRentDays(term, month);
            sum = sum.add(term.getRent().multiply(BigDecimal.valueOf(days)));
        }
        return sum;
    }

    // 관리비 항목마다 월 금액 x 날 수를 더한다. 렌트프리 기간에도 관리비는 받는다
    private Map<Long, BigDecimal> sumMgmt(List<ContractTerm> terms, YearMonth month) {
        Map<Long, BigDecimal> sums = new HashMap<>();
        for (ContractTerm term : terms) {
            long days = BillingCalculator.countDays(term.getStartDate(), term.getEndDate(), month);
            for (ContractTermMgmtItem item : termMgmtItemRepository.findByContractTermIdOrderByItemIdAsc(term.getId())) {
                sums.merge(item.getItemId(), item.getAmount().multiply(BigDecimal.valueOf(days)), BigDecimal::add);
            }
        }
        return sums;
    }

    // 0원인 줄은 청구서에 넣지 않는다
    private void addAmount(List<BillingAmount> amounts, Long itemId, YearMonth month,
                           BigDecimal supply, boolean taxable) {
        if (supply.signum() == 0) {
            return;
        }
        BigDecimal vat = taxable ? BillingCalculator.calculateVat(supply) : BigDecimal.ZERO;
        amounts.add(new BillingAmount(itemId, month, supply, vat));
    }

    private void saveLines(Long invoiceId, List<BillingAmount> amounts, YearMonth month) {
        for (BillingAmount amount : amounts) {
            invoiceLineRepository.save(toLine(invoiceId, amount, month));
        }
    }

    // 청구월보다 앞선 달의 금액이면 조정 줄이다
    private InvoiceLine toLine(Long invoiceId, BillingAmount amount, YearMonth billingMonth) {
        YearMonth serviceMonth = amount.serviceMonth();
        if (serviceMonth.isBefore(billingMonth)) {
            return InvoiceLine.adjustment(invoiceId, amount.itemId(), serviceMonth,
                    amount.supplyAmount(), amount.vatAmount());
        }
        if (amount.isRent()) {
            return InvoiceLine.rent(invoiceId, serviceMonth, amount.supplyAmount(), amount.vatAmount());
        }
        return InvoiceLine.mgmt(invoiceId, amount.itemId(), serviceMonth, amount.supplyAmount(), amount.vatAmount());
    }
}
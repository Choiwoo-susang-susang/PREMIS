package com.premis.batch.job;

/*
 * 1229_김주형_한 달치 계약을 모두 청구하는 배치 생성
 */

import com.premis.batch.admin.BatchJobType;
import com.premis.batch.admin.BatchRun;
import com.premis.batch.admin.BatchRunRepository;
import com.premis.domain.billing.service.BillingService;
import com.premis.domain.contract.entity.ContractTerm;
import com.premis.domain.contract.repository.ContractTermRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 계약마다 따로 저장하려고 이 클래스에는 @Transactional을 붙이지 않는다
@Component
public class MonthlyBillingJob {

    private static final Logger log = LoggerFactory.getLogger(MonthlyBillingJob.class);

    private final ContractTermRepository contractTermRepository;
    private final BillingService billingService;
    private final BatchRunRepository batchRunRepository;

    public MonthlyBillingJob(ContractTermRepository contractTermRepository,
                             BillingService billingService,
                             BatchRunRepository batchRunRepository) {
        this.contractTermRepository = contractTermRepository;
        this.billingService = billingService;
        this.batchRunRepository = batchRunRepository;
    }

    // 실행 기록을 남기면서 한 달치를 청구한다. triggeredBy는 수동으로 실행한 사용자이고, 자동이면 null
    public BatchRun run(YearMonth month, Long triggeredBy) {
        BatchRun batchRun = batchRunRepository.save(
            BatchRun.start(BatchJobType.MONTHLY_BILLING, month, triggeredBy));
        try {
            billAll(batchRun, month);
        } catch (RuntimeException e) {
            log.error("월 청구를 실행하지 못함: month={}", month, e);
            batchRun.fail("월 청구를 실행하지 못했습니다. " + e.getMessage());
        }
        return batchRunRepository.save(batchRun);
    }

    // 계약 1건이 실패해도 나머지는 계속 청구한다. 실패한 계약은 다시 실행하면 청구된다
    private void billAll(BatchRun batchRun, YearMonth month) {
        int count = 0;
        List<Long> failedContractIds = new ArrayList<>();
        for (Map.Entry<Long, List<ContractTerm>> entry : findTermsByContract(month).entrySet()) {
            try {
                if (billingService.createInvoice(entry.getValue(), month, batchRun.getId())) {
                    count++;
                }
                } catch (RuntimeException e) {
                    log.error("계약을 청구하지 못함: contractId={}, month={}", entry.getKey(), month, e);
                    failedContractIds.add(entry.getKey());
                }
            }
            
        if (failedContractIds.isEmpty()) {
            batchRun.succeed(count);
        } else {
            batchRun.fail(count + "건 청구, 청구하지 못한 계약 번호: " + failedContractIds);
        }
    }
    
    // 청구할 조건을 계약 번호별로 묶는다. 월 중간에 갱신한 계약은 조건이 2개다
    private Map<Long, List<ContractTerm>> findTermsByContract(YearMonth month) {
        Map<Long, List<ContractTerm>> termsByContract = new LinkedHashMap<>();
        for (ContractTerm term : contractTermRepository.findBillable(month.atDay(1), month.atEndOfMonth())) {
            termsByContract.computeIfAbsent(term.getContractId(), id -> new ArrayList<>()).add(term);
        }
        return termsByContract;
    }
}
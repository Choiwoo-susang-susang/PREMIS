package com.premis.batch.job;

/*
 * 1229_김주형_한 달치 계약을 모두 청구하는 Step 작업 생성
 */

import com.premis.domain.billing.service.BillingService;
import com.premis.domain.contract.entity.ContractTerm;
import com.premis.domain.contract.repository.ContractTermRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.stereotype.Component;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 계약마다 따로 저장하려고 이 클래스에는 @Transactional을 붙이지 않는다
@Slf4j
@Component
@RequiredArgsConstructor
public class MonthlyBillingTasklet implements Tasklet {

    private final ContractTermRepository contractTermRepository;
    private final BillingService billingService;

    // 계약 1건이 실패해도 나머지는 계속 청구한다. 실패한 계약은 다시 실행하면 청구된다
    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) {
        Map<String, Object> params = chunkContext.getStepContext().getJobParameters();
        YearMonth month = YearMonth.parse((String) params.get("targetMonth"));
        Long batchRunId = (Long) params.get("batchRunId");

        int count = 0;
        List<Long> failedContractIds = new ArrayList<>();
        for (Map.Entry<Long, List<ContractTerm>> entry : findTermsByContract(month).entrySet()) {
            try {
                if (billingService.createInvoice(entry.getValue(), month, batchRunId)) {
                    count++;
                }
            } catch (RuntimeException e) {
                log.error("계약을 청구하지 못함: contractId={}, month={}", entry.getKey(), month, e);
                failedContractIds.add(entry.getKey());
            }
        }

        contribution.incrementWriteCount(count);
        if (!failedContractIds.isEmpty()) {
            throw new IllegalStateException(count + "건 청구, 청구하지 못한 계약 번호: " + failedContractIds);
        }
        return RepeatStatus.FINISHED;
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

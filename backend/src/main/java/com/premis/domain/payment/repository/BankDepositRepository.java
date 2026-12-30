package com.premis.domain.payment.repository;

/*
 * 1230_백종민_입금을 찾은 계약, 이미 쓴 금액과 함께 찾는 조회 추가
 */

import java.time.LocalDate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.premis.domain.payment.dto.BankDepositRow;
import com.premis.domain.payment.entity.BankDeposit;
import com.premis.domain.payment.entity.DepositMatchStatus;

public interface BankDepositRepository extends JpaRepository<BankDeposit, Long> {

    // 값이 null인 조건은 건너뛴다. 계약을 못 찾은 입금도 나와야 해서 left join으로 붙인다
    // 환불은 매칭할 대상이 아니라서 매칭 상태를 고르면 빠진다
    @Query("""
            select new com.premis.domain.payment.dto.BankDepositRow(
                d, b.name, u.unitNo, n.companyName,
                (select coalesce(sum(a.amount), 0) from PaymentAllocation a
                 where a.depositId = d.id and a.cancelledAt is null),
                (select coalesce(sum(r.amount), 0) from BankDeposit r where r.refundOfId = d.id))
            from BankDeposit d
            left join Contract c on c.id = d.contractId
            left join Unit u on u.id = c.unitId
            left join u.building b
            left join Tenant n on n.id = c.tenantId
            where (:matchStatus is null or (d.matchStatus = :matchStatus and d.refundOfId is null))
              and (:virtualAccountNo is null or d.virtualAccountNo = :virtualAccountNo)
              and (cast(:from as LocalDate) is null or d.depositDate >= :from)
              and (cast(:to as LocalDate) is null or d.depositDate <= :to)
              and (:uploadId is null or d.uploadId = :uploadId)
            order by d.depositDate desc, d.id desc
            """)
    Page<BankDepositRow> search(@Param("matchStatus") DepositMatchStatus matchStatus,
                                @Param("virtualAccountNo") String virtualAccountNo,
                                @Param("from") LocalDate from,
                                @Param("to") LocalDate to,
                                @Param("uploadId") Long uploadId,
                                Pageable pageable);
}
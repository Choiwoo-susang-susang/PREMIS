package com.premis.domain.billing.repository;

/*
 * 1229_김주형_청구 항목 줄 저장소 생성
 */

import com.premis.domain.billing.entity.InvoiceLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface InvoiceLineRepository extends JpaRepository<InvoiceLine, Long> {
    
    List<InvoiceLine> findByInvoiceIdOrderByIdAsc(Long invoiceId);

    // 계약에 지금까지 청구한 모든 줄. 취소한 청구는 뺀다. 오래된 달부터 나온다
    @Query("""
            select l from InvoiceLine l
            where l.invoiceId in (
                select i.id from Invoice i
                where i.contractId = :contractId
                and i.status <> InvoiceStatus.CANCELLED
        )
            order by l.serviceMonth, l.id
            """)
        List<InvoiceLine> findBilledLines(@Param("contractId") Long contractId);
}

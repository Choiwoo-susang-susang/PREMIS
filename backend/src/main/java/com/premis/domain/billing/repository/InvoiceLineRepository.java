package com.premis.domain.billing.repository;

/*
 * 1229_김주형_청구 항목 줄 저장소 생성
 */

import com.premis.domain.billing.entity.InvoiceLine;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InvoiceLineRepository extends JpaRepository<InvoiceLine, Long> {
    
    List<InvoiceLine> findByInvoiceIdOrderByIdAsc(Long invoiceId);
}

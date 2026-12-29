package com.premis.domain.billing.repository;

/*
 * 1229_김주형_월 청구 저장소 생성
 */

import com.premis.domain.billing.entity.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
}

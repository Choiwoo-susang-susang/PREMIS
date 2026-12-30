package com.premis.domain.billing.repository;

/*
 * 1229_김주형_월 청구 저장소 생성
 * 1230_백종민_입금을 연결할 수 있는 아직 다 받지 못한 청구 조회 추가
 */

import com.premis.domain.billing.dto.UnpaidInvoiceResponse;
import com.premis.domain.billing.entity.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    // 완납하거나 취소한 청구는 빼고 청구월이 오래된 것부터 준다. 값이 null인 조건은 건너뛴다
    @Query("""
            select new com.premis.domain.billing.dto.UnpaidInvoiceResponse(
                i.id, c.id, b.name, u.unitNo, n.companyName, c.virtualAccountNo,
                i.billingMonth, i.dueDate, i.totalAmount, i.paidAmount, i.status)
            from Invoice i
            join Contract c on c.id = i.contractId
            join Unit u on u.id = c.unitId
            join u.building b
            join Tenant n on n.id = c.tenantId
            where i.status in (InvoiceStatus.UNPAID, InvoiceStatus.PARTIAL)
              and (:contractId is null or c.id = :contractId)
              and (:virtualAccountNo is null or c.virtualAccountNo = :virtualAccountNo)
              and (:buildingId is null or b.id = :buildingId)
              and (:unitNo is null or u.unitNo = :unitNo)
              and (:companyName is null or lower(n.companyName) like lower(concat('%', :companyName, '%')))
            order by i.billingMonth, i.id
            """)
    List<UnpaidInvoiceResponse> findUnpaid(@Param("contractId") Long contractId,
                                           @Param("virtualAccountNo") String virtualAccountNo,
                                           @Param("buildingId") Long buildingId,
                                           @Param("unitNo") String unitNo,
                                           @Param("companyName") String companyName);
}

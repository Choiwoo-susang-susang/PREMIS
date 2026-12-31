package com.premis.domain.billing.repository;

/*
 * 1229_김주형_청구 저장소 생성
 * 1230_김주형_청구 목록 검색과 합계 추가
 * 1230_백종민_입금을 연결할 수 있는 아직 다 받지 못한 청구 조회 추가
 */

import com.premis.domain.billing.dto.InvoiceResponse;
import com.premis.domain.billing.dto.InvoiceTotal;
import com.premis.domain.billing.dto.UnpaidInvoiceResponse;
import com.premis.domain.billing.entity.Invoice;
import com.premis.domain.billing.entity.InvoiceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    // 청구 한 줄에 건물, 호실, 임차인 이름을 붙인다
    String SELECT_ROW = """
            select new com.premis.domain.billing.dto.InvoiceResponse(
                i.id, c.id, u.building.name, u.unitNo, n.companyName,
                i.billingMonth, i.dueDate, i.totalAmount, i.paidAmount, i.status)
            """;

    String FROM_INVOICE = """
            from Invoice i
            join Contract c on c.id = i.contractId
            join Unit u on u.id = c.unitId
            join Tenant n on n.id = c.tenantId
            """;

    // 비운 조건은 검사하지 않는다
    String SEARCH_CONDITION = """
            where i.billingMonth = :month
            and (:buildingId is null or u.building.id = :buildingId)
            and (:status is null or i.status = :status)
            and (:tenantId is null or c.tenantId = :tenantId)
            """;

    @Query(SELECT_ROW + FROM_INVOICE + SEARCH_CONDITION + " order by i.id desc")
    Page<InvoiceResponse> search(@Param("month") LocalDate month, @Param("buildingId") Long buildingId,
                                 @Param("status") InvoiceStatus status, @Param("tenantId") Long tenantId,
                                 Pageable pageable);

    // 취소한 청구는 목록에는 나오지만 합계에서는 뺀다
    @Query("select new com.premis.domain.billing.dto.InvoiceTotal("
            + "coalesce(sum(i.totalAmount), 0), coalesce(sum(i.paidAmount), 0)) "
            + FROM_INVOICE + SEARCH_CONDITION + " and i.status <> InvoiceStatus.CANCELLED")
     InvoiceTotal sum(@Param("month") LocalDate month, @Param("buildingId") Long buildingId,
                      @Param("status") InvoiceStatus status, @Param("tenantId") Long tenantId);

    @Query(SELECT_ROW + FROM_INVOICE + " where i.id = :invoiceId")
    Optional<InvoiceResponse> findRow(@Param("invoiceId") Long invoiceId);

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

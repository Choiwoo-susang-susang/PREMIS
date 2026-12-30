package com.premis.domain.billing.service;

/*
 * 1230_김주형_청구 목록의 검색 조건과 합계, 청구 상세 테스트 생성
 */

import com.premis.domain.accounting.service.AccountingService;
import com.premis.domain.billing.dto.InvoiceDetailResponse;
import com.premis.domain.billing.dto.InvoiceDetailResponse.Line;
import com.premis.domain.billing.dto.InvoiceListResponse;
import com.premis.domain.billing.dto.InvoiceResponse;
import com.premis.domain.billing.entity.InvoiceStatus;
import com.premis.global.config.JpaAuditingConfig;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import({JpaAuditingConfig.class, InvoiceQueryService.class, AccountingService.class})
class InvoiceQueryServiceTest {

    private static final YearMonth APRIL = YearMonth.of(2027, 4);
    private static final Long GANGNAM = 1L;
    private static final Long SEOCHO = 2L;
    private static final Long UNPAID = 1L;
    private static final Long PARTIAL = 2L;
    private static final Long CANCELLED = 3L;
    private static final Long MARCH = 4L;

    @Autowired
    private InvoiceQueryService invoiceQueryService;
    @Autowired
    private JdbcTemplate jdbc;

    // 4월에 강남빌딩 미납 110만과 취소 99만, 서초빌딩 220만 중 100만 납부. 3월에 강남빌딩 완납 110만
    @BeforeEach
    void setUp() {
        jdbc.update("insert into app.owner(id, name, biz_no, is_active, created_at) "
                + "values (1, '임대인', '1234567890', true, now())");
        jdbc.update("insert into app.building(id, owner_id, name, is_active, created_at) "
                + "values (1, 1, '강남빌딩', true, now()), (2, 1, '서초빌딩', true, now())");
        jdbc.update("insert into app.unit(id, building_id, unit_no, floor, area, target_rent, is_active, created_at) "
                + "values (1, 1, '302', 3, 66, 0, true, now()), (2, 2, '501', 5, 66, 0, true, now())");
        jdbc.update("insert into app.tenant(id, tenant_code, company_name, is_active, created_at) "
                + "values (1, 'T00001', '가나상사', true, now()), (2, 'T00002', '다라상사', true, now())");
        jdbc.update("insert into app.user_account(id, keycloak_sub, username, name, email, is_active, created_at) "
                + "values (1, 'sub', 'acc', '회계담당', 'a@b.c', true, now())");
        saveContract(1L, 1L, 1L, "900100000001");
        saveContract(2L, 2L, 2L, "900100000002");
        saveInvoice(UNPAID, 1L, "2027-04-01", 1_100_000, 0, "UNPAID");
        saveInvoice(PARTIAL, 2L, "2027-04-01", 2_200_000, 1_000_000, "PARTIAL");
        saveInvoice(CANCELLED, 1L, "2027-04-01", 990_000, 0, "CANCELLED");
        saveInvoice(MARCH, 1L, "2027-03-01", 1_100_000, 1_100_000, "PAID");
        jdbc.update("update app.invoice set cancelled_by = 1, cancelled_at = now(), cancel_reason = '금액 오류' "
                + "where id = ?", CANCELLED);
    }

    @Test
    @DisplayName("그 달의 청구만 최신 순으로, 건물·호실·임차인 이름과 함께 돌려준다")
    void findsMonth() {
        InvoiceListResponse april = find(null, null, null);

        assertThat(ids(april)).containsExactly(CANCELLED, PARTIAL, UNPAID);
        InvoiceResponse partial = april.content().get(1);
        assertThat(partial.buildingName()).isEqualTo("서초빌딩");
        assertThat(partial.unitNo()).isEqualTo("501");
        assertThat(partial.tenantName()).isEqualTo("다라상사");
        assertThat(partial.status()).isEqualTo(InvoiceStatus.PARTIAL);
    }

    @Test
    @DisplayName("취소한 청구는 목록에는 있지만 합계에서는 빠진다")
    void excludesCancelledFromTotal() {
        InvoiceListResponse april = find(null, null, null);

        assertThat(april.totalAmount()).isEqualByComparingTo("3300000");
        assertThat(april.paidAmount()).isEqualByComparingTo("1000000");
        assertThat(april.unpaidAmount()).isEqualByComparingTo("2300000");
        assertThat(find(null, InvoiceStatus.CANCELLED, null).totalAmount()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("건물, 상태, 임차인으로 거르면 합계도 같은 조건으로 바뀐다")
    void filters() {
        assertThat(ids(find(GANGNAM, null, null))).containsExactly(CANCELLED, UNPAID);
        assertThat(find(GANGNAM, null, null).totalAmount()).isEqualByComparingTo("1100000");
        assertThat(ids(find(null, InvoiceStatus.UNPAID, null))).containsExactly(UNPAID);
        assertThat(ids(find(null, null, 2L))).containsExactly(PARTIAL);
    }

    @Test
    @DisplayName("한 쪽만 봐도 합계는 전체 금액이다")
    void totalsAllPages() {
        InvoiceListResponse firstPage = invoiceQueryService.getInvoices(APRIL, null, null, null, 0, 1);

        assertThat(firstPage.content()).hasSize(1);
        assertThat(firstPage.totalElements()).isEqualTo(3);
        assertThat(firstPage.totalAmount()).isEqualByComparingTo("3300000");
    }

    @Test
    @DisplayName("맞는 청구가 없으면 빈 목록과 0원을 돌려준다")
    void returnsEmpty() {
        InvoiceListResponse none = find(SEOCHO, InvoiceStatus.PAID, null);

        assertThat(none.content()).isEmpty();
        assertThat(none.totalAmount()).isEqualByComparingTo("0");
        assertThat(none.unpaidAmount()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("상세는 관리비 이름이 붙은 항목 줄, 가상계좌번호, 전표를 돌려준다")
    void returnsDetail() {
        jdbc.update("insert into app.mgmt_fee_item(id, code, name, is_taxable, is_active, created_at) "
                + "values (5, 'CLEAN', '청소비', true, true, now())");
        saveLine("RENT", null, "2027-04-01", false, 850_000, 85_000);
        saveLine("MGMT", 5L, "2027-04-01", false, 200_000, 20_000);
        saveLine("RENT", null, "2027-03-01", true, -50_000, -5_000);
        saveJournal();

        InvoiceDetailResponse detail = invoiceQueryService.getInvoice(UNPAID);

        assertThat(detail.invoice().tenantName()).isEqualTo("가나상사");
        assertThat(detail.virtualAccountNo()).isEqualTo("900100000001");
        assertThat(detail.lines()).extracting(Line::itemName).containsExactly(null, "청소비", null);
        assertThat(detail.lines()).extracting(Line::adjustment).containsExactly(false, false, true);
        assertThat(detail.lines()).extracting(line -> line.amount().intValue())
                .containsExactly(935_000, 220_000, -55_000);
        assertThat(detail.cancellation()).isNull();
        assertThat(detail.journal().lines()).hasSize(2);
        assertThat(detail.journal().entry().sourceId()).isEqualTo(UNPAID);
    }

    @Test
    @DisplayName("취소한 청구는 취소한 사람과 사유가 있고, 전표가 없으면 비어 있다")
    void returnsCancellation() {
        InvoiceDetailResponse detail = invoiceQueryService.getInvoice(CANCELLED);

        assertThat(detail.cancellation().cancelledByName()).isEqualTo("회계담당");
        assertThat(detail.cancellation().reason()).isEqualTo("금액 오류");
        assertThat(detail.cancellation().cancelledAt()).isNotNull();
        assertThat(detail.journal()).isNull();
    }

    @Test
    @DisplayName("없는 청구 번호면 찾을 수 없다고 알린다")
    void rejectsUnknown() {
        assertThatThrownBy(() -> invoiceQueryService.getInvoice(999L))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVOICE_NOT_FOUND));
    }

    private InvoiceListResponse find(Long buildingId, InvoiceStatus status, Long tenantId) {
        return invoiceQueryService.getInvoices(APRIL, buildingId, status, tenantId, 0, 20);
    }

    private List<Long> ids(InvoiceListResponse invoices) {
        return invoices.content().stream().map(InvoiceResponse::invoiceId).toList();
    }

    private void saveContract(Long id, Long unitId, Long tenantId, String virtualAccountNo) {
        jdbc.update("insert into app.contract(id, unit_id, tenant_id, approval_status, deposit, source, "
                + "renewal_status, virtual_account_no, created_at) "
                + "values (?, ?, ?, 'APPROVED', 10000000, 'MANUAL', 'NONE', ?, now())",
                id, unitId, tenantId, virtualAccountNo);
    }

    private void saveInvoice(Long id, Long contractId, String month, int total, int paid, String status) {
        jdbc.update("insert into app.invoice(id, contract_id, contract_term_id, billing_month, due_date, "
                + "total_amount, paid_amount, status, source, created_at) "
                + "values (?, ?, 1, cast(? as date), cast(? as date), ?, ?, ?, 'BATCH', now())",
                id, contractId, month, month, total, paid, status);
    }

    private void saveLine(String lineType, Long itemId, String serviceMonth, boolean adjustment, int supply, int vat) {
        jdbc.update("insert into app.invoice_line(invoice_id, line_type, item_id, service_month, is_adjustment, "
                + "supply_amount, vat_amount, created_at) values (?, ?, ?, cast(? as date), ?, ?, ?, now())",
                UNPAID, lineType, itemId, serviceMonth, adjustment, supply, vat);
    }

    private void saveJournal() {
        jdbc.update("insert into app.account_code(id, code, name, type, is_active, created_at) "
                + "values (1, '1100', '미수금', 'ASSET', true, now()), (2, '4100', '임대수익', 'REVENUE', true, now())");
        jdbc.update("insert into app.journal_entry(id, entry_date, accounting_month, building_id, entry_type, status, "
                + "invoice_id, created_at) values (1, date '2027-04-01', date '2027-04-01', 1, 'CHARGE', 'POSTED', ?, now())",
                UNPAID);
        jdbc.update("insert into app.journal_line(id, entry_id, account_id, debit, credit, created_at) "
                + "values (1, 1, 1, 1100000, 0, now()), (2, 1, 2, 0, 1100000, now())");
    }
}

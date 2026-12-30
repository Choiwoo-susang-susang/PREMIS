package com.premis.domain.payment.entity;

/*
 * 1230_백종민_은행에서 받은 입금과 환불을 저장하는 엔티티 추가
 */

import java.math.BigDecimal;
import java.time.LocalDate;

import com.premis.global.common.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "bank_deposit", schema = "app")
public class BankDeposit extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 올린 엑셀 파일과 그 안의 행 번호. 이관 자료는 비어 있을 수 있다
    @Column(name = "upload_id")
    private Long uploadId;

    @Column(name = "row_no")
    private Integer rowNo;

    // 같은 입금을 두 번 넣지 않으려고 쓴다
    @Column(name = "bank_txn_no", length = 50)
    private String bankTxnNo;

    @Column(name = "deposit_date", nullable = false)
    private LocalDate depositDate;

    // 화면에 보여 주기만 한다. 매칭에는 쓰지 않는다
    @Column(name = "depositor_name", length = 100)
    private String depositorName;

    // 숫자만 저장한다. 비어 있으면 자동 매칭을 할 수 없다
    @Column(name = "virtual_account_no", length = 20)
    private String virtualAccountNo;

    // 가상계좌번호로 찾은 계약. 못 찾았으면 비어 있다
    @Column(name = "contract_id")
    private Long contractId;

    @Column(name = "tenant_id")
    private Long tenantId;

    // 환불은 음수로 저장한다
    @Column(nullable = false, precision = 15, scale = 0)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_status", nullable = false, length = 10)
    private DepositMatchStatus matchStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    private DepositSource source;

    // 환불일 때만 들어 있는, 처음 받은 입금 번호
    @Column(name = "refund_of_id")
    private Long refundOfId;

    public boolean isRefund() {
        return refundOfId != null;
    }
}
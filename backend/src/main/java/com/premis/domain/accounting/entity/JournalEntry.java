package com.premis.domain.accounting.entity;

/*
 * 1222_이관용_청구·수납·운영비 전표 엔티티 생성
 */

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.math.BigDecimal;
import java.util.function.Function;


@Getter
@Entity
@Table(schema = "app")
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class JournalEntry{

    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyyMM");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "entry_date", updatable = false, nullable = false)
    private LocalDate entryDate;

    @Column(name="accounting_month",nullable = false,updatable = false)
    private LocalDate accountingMonth;

    @Column(name = "building_id", nullable = false, updatable = false)
    private Long buildingId;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, updatable = false, length = 10)
    private JournalEntryType entryType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private JournalEntryStatus status = JournalEntryStatus.POSTED;

    // 원거래는 전표 종류에 맞는 하나만
    @Column(name = "invoice_id", unique = true, updatable = false)
    private Long invoiceId;

    @Column(name = "allocation_id", unique = true, updatable = false)
    private Long allocationId;

    @Column(name = "expense_entry_id", unique = true, updatable = false)
    private Long expenseEntryId;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;


    @OneToMany(mappedBy = "entry", cascade = CascadeType.PERSIST)
    @OrderBy("id")
    private List<JournalLine> lines = new ArrayList<>();

    private JournalEntry(JournalEntryType entryType, Long buildingId,
                         YearMonth accountingMonth, LocalDate entryDate) {
        this.entryType = entryType;
        this.buildingId = buildingId;
        this.accountingMonth = accountingMonth.atDay(1);
        this.entryDate = entryDate;
    }

    public static JournalEntry charge(Long invoiceId, Long buildingId,
                                      YearMonth accountingMonth, LocalDate entryDate) {
        JournalEntry entry = new JournalEntry(JournalEntryType.CHARGE, buildingId, accountingMonth, entryDate);
        entry.invoiceId = invoiceId;
        return entry;
    }

    public static JournalEntry receipt(Long allocationId, Long buildingId,
                                       YearMonth accountingMonth, LocalDate entryDate) {
        JournalEntry entry = new JournalEntry(JournalEntryType.RECEIPT,buildingId, accountingMonth, entryDate);
        entry.allocationId = allocationId;
        return entry;
    }

    public static JournalEntry expense(Long expenseEntryId, Long buildingId,
                                       YearMonth accountingMonth, LocalDate entryDate) {
        JournalEntry entry = new JournalEntry(JournalEntryType.EXPENSE, buildingId, accountingMonth, entryDate);
        entry.expenseEntryId = expenseEntryId;
        return entry;
    }



    //차변 : 전표 왼쪽에 무엇이 생겼나 기록하는 란
    public void debit(AccountCode account, BigDecimal amount) {
        addLine(account, amount);
    }

    //대변 : 전표 오른쪽에 생긴 차변의 원인을 기록하는 란
    public void credit(AccountCode account, BigDecimal amount) {
        addLine(account, amount.negate()); // 부호를 바꾸는 이유는 -값을 입력 받은 경우에는 차변에 기록해야하기 떄문
    }


    //+값이 들어오면 차변에 기록, -값이 들어오면 대변에 기록,0 값이 들어오면 기록하지 않음
    private void addLine(AccountCode account, BigDecimal signedAmount) {
        if(signedAmount.signum() > 0) {
            lines.add(new JournalLine(this,account,signedAmount,BigDecimal.ZERO));
        }else if (signedAmount.signum() < 0) {
            lines.add(new JournalLine(this,account,BigDecimal.ZERO,signedAmount.negate()));
        }
    }


    private BigDecimal sum(Function<JournalLine, BigDecimal> side) {

        BigDecimal total = BigDecimal.ZERO;

        for (JournalLine line : lines) {
            total = total.add(side.apply(line));
        }

        return total;
    }

    public boolean isBalanced() {

        BigDecimal debitTotal = sum(JournalLine::getDebit);

        BigDecimal creditTotal = sum(JournalLine::getCredit);

        return debitTotal.compareTo(creditTotal) == 0;
    }

    // 전표 금액. 차변과 대변의 합계가 같으므로 차변만 더한다
    public BigDecimal getAmount() {
        return sum(JournalLine::getDebit);
    }

    public Long getSourceId() {
        return switch (entryType) {
            case CHARGE -> invoiceId;
            case RECEIPT -> allocationId;
            case EXPENSE -> expenseEntryId;
        };
    }

    //전표 번호는 db에 저장은 하지 않고 회계월과 id 로 만듬 ex) JE-202612-000123
    public String getEntryNo() {
        return "JE-%s-%06d".formatted(accountingMonth.format(MONTH_FORMAT), id);
    }




}

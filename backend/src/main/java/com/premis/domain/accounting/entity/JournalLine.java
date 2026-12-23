package com.premis.domain.accounting.entity;

/*
 * 1222_이관용_전표의 차변·대변 줄 엔티티 생성
 */

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Entity
@Table(name = "journal_line", schema = "app")
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class JournalLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "entry_id", nullable = false, updatable = false)
    private JournalEntry entry;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false, updatable = false)
    private AccountCode account;

    @Column(nullable = false, updatable = false, precision = 15, scale = 0)
    private BigDecimal debit;

    @Column(nullable = false, updatable = false, precision = 15, scale = 0)
    private BigDecimal credit;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    JournalLine(JournalEntry entry, AccountCode account, BigDecimal debit, BigDecimal credit) {
        this.entry = entry;
        this.account = account;
        this.debit = debit;
        this.credit = credit;
    }
}

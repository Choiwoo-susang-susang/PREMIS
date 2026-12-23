package com.premis.domain.accounting.entity;

/*
 * 1222_이관용_계정과목 엔티티 생성
 */

import com.premis.global.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@NoArgsConstructor(access= AccessLevel.PROTECTED)
@Table(name = "account_code", schema = "app")
public class AccountCode extends BaseEntity{

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 10,updatable = false)
    private String code;

    @Column(nullable = false, length = 50,updatable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10,updatable = false)
    private AccountType type;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    public AccountCode(String code, String name, AccountType type) {
        this.code = code;
        this.name = name;
        this.type = type;
    }


}

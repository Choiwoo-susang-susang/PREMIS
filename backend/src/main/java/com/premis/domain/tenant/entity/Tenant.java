package com.premis.domain.tenant.entity;

/*
 * 1222_김주형_임차인 엔티티 생성 (호실 상세의 임차인 이름 표시용)
 * 1222_김주형_임차인 코드·사업자번호·대표자·사용 여부 추가
 */

import com.premis.global.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Generated;

// 연락처·계좌(phone_enc, account_enc)는 암호화 기능이 생기면 추가한다
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "tenant", schema = "app")
public class Tenant extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // DB가 T + 5자리 번호를 자동으로 넣는다 (T00001). 등록한 뒤에는 바꿀 수 없다
    @Generated
    @Column(name = "tenant_code", nullable = false, insertable = false, updatable = false, length = 20)
    private String tenantCode;

    @Column(name = "company_name", nullable = false, length = 100)
    private String companyName;

    @Column(name = "biz_no", length = 12)
    private String bizNo;

    @Column(length = 50)
    private String representative;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    public Tenant(String companyName, String representative, String bizNo) {
        update(companyName, representative, bizNo);
    }

    public final void update(String companyName, String representative, String bizNo) {
        this.companyName = companyName;
        this.representative = representative;
        this.bizNo = bizNo;
    }

    public void changeActive(boolean active) {
        this.active = active;
    }
}

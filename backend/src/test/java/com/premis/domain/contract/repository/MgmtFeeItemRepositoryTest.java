package com.premis.domain.contract.repository;

/*
 * 1223_김주형_관리비 항목 조회 조건과 순서 테스트 생성
 */

import com.premis.domain.contract.entity.MgmtFeeItem;
import com.premis.global.config.JpaAuditingConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import(JpaAuditingConfig.class)
class MgmtFeeItemRepositoryTest {

    @Autowired
    private MgmtFeeItemRepository mgmtFeeItemRepository;

    @BeforeEach
    void setUp() {
        saveItem("CLEANING", "청소비", true, true);
        saveItem("LUMP", "일괄", true, false);
        saveItem("ELECTRICITY", "전기료", false, true);
    }

    @Test
    @DisplayName("사용 중인 항목만 찾으면 이관용 일괄 항목은 빠진다")
    void findsActiveItems() {
        assertThat(mgmtFeeItemRepository.findByActiveOrderByIdAsc(true))
                .extracting(MgmtFeeItem::getName).containsExactly("청소비", "전기료");
        assertThat(mgmtFeeItemRepository.findByActiveOrderByIdAsc(false))
                .extracting(MgmtFeeItem::getName).containsExactly("일괄");
    }

    @Test
    @DisplayName("전부 찾으면 일괄 항목까지 등록된 순서로 나온다")
    void findsAllItems() {
        assertThat(mgmtFeeItemRepository.findAllByOrderByIdAsc())
                .extracting(MgmtFeeItem::getName).containsExactly("청소비", "일괄", "전기료");
    }

    // 항목은 DB 초기 데이터로만 들어와 생성자가 없으므로 테스트에서만 값을 직접 채운다
    private void saveItem(String code, String name, boolean taxable, boolean active) {
        MgmtFeeItem item = BeanUtils.instantiateClass(MgmtFeeItem.class);
        ReflectionTestUtils.setField(item, "code", code);
        ReflectionTestUtils.setField(item, "name", name);
        ReflectionTestUtils.setField(item, "taxable", taxable);
        ReflectionTestUtils.setField(item, "active", active);
        mgmtFeeItemRepository.saveAndFlush(item);
    }
}

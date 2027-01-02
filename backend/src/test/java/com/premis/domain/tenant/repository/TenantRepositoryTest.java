package com.premis.domain.tenant.repository;

/*
 * 0102_김주형_임차인 연락처·계좌 암호화 저장 테스트
 */

import static org.assertj.core.api.Assertions.assertThat;

import com.premis.domain.tenant.entity.Tenant;
import com.premis.global.config.JpaAuditingConfig;
import com.premis.global.crypto.EncryptedStringConverter;
import jakarta.persistence.EntityManager;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true",
        // 테스트에서만 쓰는 키
        "premis.crypto.key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import(JpaAuditingConfig.class)
public class TenantRepositoryTest {

    private static final String PHONE = "010-0000-1234";
    private static final String ACCOUNT = "우리은행 1002-000-123456";

    @Autowired
    private TenantRepository repository;

    @Autowired
    private EntityManager em;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        // 임차인 코드는 실제 DB에서 자동으로 붙는다. 테스트 DB에서는 기본값을 넣어 준다
        jdbc.execute("alter table app.tenant alter column tenant_code set default 'T00001'");
    }

    @Test
    @DisplayName("DB에는 암호문만 저장되고, 조회하면 원래 값이 나온다")
    void savedEncrypted() {
        Long id = saveTenant();

        Map<String, Object> row = findRow(id);
        assertThat((String) row.get("phone_enc")).isNotBlank().doesNotContain("1234");
        assertThat((String) row.get("account_enc")).isNotBlank().doesNotContain("123456", "우리은행");

        Tenant found = repository.findById(id).orElseThrow();
        assertThat(found.getPhone()).isEqualTo(PHONE);
        assertThat(found.getAccount()).isEqualTo(ACCOUNT);
    }

    @Test
    @DisplayName("복호화하지 못한 임차인의 상호를 고쳐도 원래 암호문은 그대로 남는다")
    void unreadableValueIsKept() {
        Long id = saveTenant();
        jdbc.update("update app.tenant set phone_enc = 'broken' where id = ?", id);

        Tenant found = repository.findById(id).orElseThrow();
        assertThat(found.getPhone()).isEqualTo(EncryptedStringConverter.UNREADABLE);
        Object accountBefore = findRow(id).get("account_enc");
        found.update("바뀐 상호", null, null);
        em.flush();

        Map<String, Object> row = findRow(id);
        assertThat(row.get("company_name")).isEqualTo("바뀐 상호");
        assertThat(row.get("phone_enc")).isEqualTo("broken");
        assertThat(row.get("account_enc")).isEqualTo(accountBefore);
    }

    private Long saveTenant() {
        Tenant tenant = new Tenant("푸른소프트", "안가온", null);
        tenant.changeContact(PHONE, ACCOUNT);
        Long id = repository.saveAndFlush(tenant).getId();
        em.clear();
        return id;
    }

    private Map<String, Object> findRow(Long id) {
        return jdbc.queryForMap(
                "select company_name, phone_enc, account_enc from app.tenant where id = ?", id);
    }
}

package com.premis.domain.contract.repository;

/*
 * 1223_백종민_새 계약 조건과 관리비가 저장되고 찾아지는지 테스트 추가
 */

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import com.premis.domain.contract.entity.ContractChangeMgmtItem;
import com.premis.domain.contract.entity.ContractChangeRequest;
import com.premis.domain.contract.entity.ContractChangeType;
import com.premis.global.config.JpaAuditingConfig;

@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import(JpaAuditingConfig.class)
class ContractChangeRequestRepositoryTest {

    @Autowired
    private ContractChangeRequestRepository requestRepository;

    @Autowired
    private ContractChangeMgmtItemRepository itemRepository;

    // 결재 번호로 상신 내용을 찾고, 관리비는 항목 번호 순으로 나온다
    @Test
    void findByApprovalId_returnsRequestWithItems_whenSaved() {
        ContractChangeRequest saved = saveRequest();
        saveItems(saved.getId());

        assertRequestFound();
        assertThat(requestRepository.findByApprovalId(999L)).isEmpty();
        assertItemsInOrder(saved.getId());
    }

    private ContractChangeRequest saveRequest() {
        return requestRepository.saveAndFlush(new ContractChangeRequest(
                100L, 10L, ContractChangeType.RENEWAL,
                LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31), BigDecimal.valueOf(1_200_000),
                null, null, 2L));
    }

    // 정렬되는지 보려고 2번 항목을 먼저 넣는다
    private void saveItems(Long changeRequestId) {
        itemRepository.saveAllAndFlush(List.of(
                new ContractChangeMgmtItem(changeRequestId, 2L, BigDecimal.valueOf(50_000)),
                new ContractChangeMgmtItem(changeRequestId, 1L, BigDecimal.valueOf(200_000))));
    }

    private void assertRequestFound() {
        assertThat(requestRepository.findByApprovalId(100L)).hasValueSatisfying(found -> {
            assertThat(found.getContractId()).isEqualTo(10L);
            assertThat(found.getChangeType()).isEqualTo(ContractChangeType.RENEWAL);
            assertThat(found.getNewRent()).isEqualByComparingTo("1200000");
        });
    }

    private void assertItemsInOrder(Long changeRequestId) {
        assertThat(itemRepository.findByChangeRequestIdOrderByItemIdAsc(changeRequestId))
                .extracting(ContractChangeMgmtItem::getItemId).containsExactly(1L, 2L);
    }
}

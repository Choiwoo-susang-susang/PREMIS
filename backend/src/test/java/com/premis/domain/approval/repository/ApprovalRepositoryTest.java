package com.premis.domain.approval.repository;

/*
 * 1221_백종민_결재함 목록 조건(상태·종류·수신자·상신자)과 최신순 정렬 확인
 * 1222_백종민_결재 이력 순서와 잠금 조회 확인 추가
 * 1223_백종민_이미 대기 중인 결재가 있는지 확인하는 조회 테스트 추가
 */

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;

import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalAction;
import com.premis.domain.approval.entity.ApprovalEvent;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.approval.entity.ApprovalType;

@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
class ApprovalRepositoryTest {

    // user_account.id 역할: 1·3 경영진, 2·4 PM, 5 회계
    private static final long EXEC_1 = 1L;
    private static final long PM_2 = 2L;
    private static final long EXEC_3 = 3L;
    private static final long PM_4 = 4L;
    private static final long ACC_5 = 5L;

    private static final PageRequest NEWEST_FIRST = PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "id"));

    @Autowired
    private ApprovalRepository repository;

    @Autowired
    private ApprovalEventRepository eventRepository;

    private Approval pmContract;
    private Approval pmMasterLease;
    private Approval rejectedContract;
    private Approval approvedReport;

    @BeforeEach
    void setUp() {
        pmContract = Approval.submit(ApprovalType.CONTRACT_CHANGE, 10L, PM_2, EXEC_1);
        pmMasterLease = Approval.submit(ApprovalType.MASTER_LEASE, 20L, PM_2, EXEC_3);
        rejectedContract = Approval.submit(ApprovalType.CONTRACT_CHANGE, 11L, PM_4, EXEC_1);
        ReflectionTestUtils.setField(rejectedContract, "status", ApprovalStatus.REJECTED);
        approvedReport = Approval.submit(ApprovalType.REPORT, 30L, ACC_5, EXEC_1);
        ReflectionTestUtils.setField(approvedReport, "status", ApprovalStatus.APPROVED);
        repository.saveAllAndFlush(List.of(pmContract, pmMasterLease, rejectedContract, approvedReport));
    }

    // 조건이 없으면 전체를 최신순(나중에 올린 것 먼저)으로 준다
    @Test
    void search_returnsAllNewestFirst_whenNoCondition() {
        Page<Approval> page = repository.search(null, null, null, null, NEWEST_FIRST);

        assertThat(page.getTotalElements()).isEqualTo(4);
        assertThat(page.getContent()).extracting(Approval::getId).containsExactly(
                approvedReport.getId(), rejectedContract.getId(), pmMasterLease.getId(), pmContract.getId());
    }

    // 수신자를 주면 그 사람이 받은 결재만 준다 (받은 결재)
    @Test
    void search_returnsReceivedOnly_whenAssigneeGiven() {
        Page<Approval> page = repository.search(null, null, EXEC_1, null, NEWEST_FIRST);

        assertThat(page.getContent()).extracting(Approval::getAssigneeId).containsOnly(EXEC_1);
        assertThat(page.getTotalElements()).isEqualTo(3);
    }

    // 상신자와 상태를 함께 주면 두 조건을 모두 만족하는 결재만 준다 (올린 결재 중 대기)
    @Test
    void search_combinesConditions_whenRequesterAndStatusGiven() {
        Page<Approval> page = repository.search(ApprovalStatus.PENDING, null, null, PM_2, NEWEST_FIRST);

        assertThat(page.getContent()).extracting(Approval::getId)
                .containsExactly(pmMasterLease.getId(), pmContract.getId());
    }

    // 종류와 상태를 함께 주면 그 종류의 그 상태만 준다
    @Test
    void search_returnsMatchingType_whenTypeAndStatusGiven() {
        Page<Approval> page = repository.search(ApprovalStatus.REJECTED, ApprovalType.CONTRACT_CHANGE,
                null, null, NEWEST_FIRST);

        assertThat(page.getContent()).extracting(Approval::getId).containsExactly(rejectedContract.getId());
    }

    // 대상 ID는 결재 종류에 맞는 칸에만 들어간다
    @Test
    void submit_setsOnlyMatchingTarget_whenTypeGiven() {
        assertThat(pmMasterLease.getMasterLeaseId()).isEqualTo(20L);
        assertThat(pmMasterLease.getContractId()).isNull();
        assertThat(pmMasterLease.getReportId()).isNull();
        assertThat(pmMasterLease.getStatus()).isEqualTo(ApprovalStatus.PENDING);
    }

    // 이력은 그 결재 것만, 처리한 순서대로 준다
    @Test
    void findEvents_returnsInOrder_whenApprovalGiven() {
        eventRepository.saveAllAndFlush(List.of(
                ApprovalEvent.of(rejectedContract.getId(), PM_4, ApprovalAction.SUBMIT, null),
                ApprovalEvent.of(pmContract.getId(), PM_2, ApprovalAction.SUBMIT, null),
                ApprovalEvent.of(rejectedContract.getId(), EXEC_1, ApprovalAction.REJECT, "임대료 확인")));

        List<ApprovalEvent> events = eventRepository.findByApprovalIdOrderByIdAsc(rejectedContract.getId());

        assertThat(events).extracting(ApprovalEvent::getAction)
                .containsExactly(ApprovalAction.SUBMIT, ApprovalAction.REJECT);
    }

    // 잠그고 찾아도 같은 결재가 나오고, 없는 번호면 비어 있다
    @Test
    void findByIdForUpdate_returnsApproval_whenExists() {
        assertThat(repository.findByIdForUpdate(pmContract.getId())).contains(pmContract);
        assertThat(repository.findByIdForUpdate(999_999L)).isEmpty();
    }

    // 대기 중인 결재만 결재 중으로 본다. 반려·승인된 결재는 다시 올리는 것을 막지 않는다
    @Test
    void existsPending_returnsTrue_whenOnlyPending() {
        assertThat(repository.existsByContractIdAndStatus(10L, ApprovalStatus.PENDING)).isTrue();
        assertThat(repository.existsByContractIdAndStatus(11L, ApprovalStatus.PENDING)).isFalse();
        assertThat(repository.existsByMasterLeaseIdAndStatus(20L, ApprovalStatus.PENDING)).isTrue();
        assertThat(repository.existsByReportIdAndStatus(30L, ApprovalStatus.PENDING)).isFalse();
    }
}

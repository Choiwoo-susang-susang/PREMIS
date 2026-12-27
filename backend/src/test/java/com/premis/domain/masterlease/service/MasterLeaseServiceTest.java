package com.premis.domain.masterlease.service;

/*
 * 1224_김주형_마스터리스 등록이 저장되는 값과 막는 조건, 목록·상세 조회 테스트 생성
 * 1225_백종민_결재를 올릴 때 쓰는 알림 서비스 연결 추가
 */

import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalAction;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.approval.service.ApprovalNotifier;
import com.premis.domain.approval.service.ApprovalSubmitService;
import com.premis.domain.masterlease.dto.MasterLeaseCreateRequest;
import com.premis.domain.masterlease.dto.MasterLeaseCreateResponse;
import com.premis.domain.masterlease.dto.MasterLeaseDetailResponse;
import com.premis.domain.masterlease.dto.MasterLeaseResponse;
import com.premis.domain.masterlease.entity.MasterLease;
import com.premis.domain.masterlease.repository.MasterLeaseRepository;
import com.premis.domain.notification.service.NotificationService;
import com.premis.domain.user.entity.UserAccount;
import com.premis.global.config.JpaAuditingConfig;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import({JpaAuditingConfig.class, ApprovalSubmitService.class, MasterLeaseService.class,
        ApprovalNotifier.class, NotificationService.class})
class MasterLeaseServiceTest {

    // 오늘이 항상 기간 안에 들도록 작년 1월 1일부터 3년으로 둔다
    private static final LocalDate START = LocalDate.now().withDayOfYear(1).minusYears(1);
    private static final LocalDate END = START.plusYears(3).minusDays(1);
    private static final LocalDate CHANGE_START = START.plusYears(2);

    @Autowired
    private MasterLeaseService masterLeaseService;
    @Autowired
    private MasterLeaseRepository masterLeaseRepository;
    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private JdbcTemplate jdbc;

    private final Jwt jwt = Jwt.withTokenValue("token").header("alg", "none").subject("pm").build();
    private Long pmId;
    private Long executiveId;

    @BeforeEach
    void setUp() {
        jdbc.update("insert into app.owner(id, name, biz_no, is_active, created_at) "
                + "values (1, '임대인', '1234567890', true, now())");
        jdbc.update("insert into app.building(id, owner_id, name, is_active, created_at) "
                + "values (1, 1, '강남빌딩', true, now())");
        pmId = saveUser("pm", "PM");
        executiveId = saveUser("executive", "EXECUTIVE");
    }

    @Test
    @DisplayName("등록하면 건물의 소유주로 채워 승인 대기로 저장하고 결재를 올린다")
    void savesPendingLease() {
        MasterLeaseCreateResponse response = create(request(START, END, 70_000_000));

        MasterLease lease = findLease(response);
        assertThat(lease.getApprovalStatus()).isEqualTo(ApprovalStatus.PENDING);
        assertThat(lease.getOwner().getId()).isEqualTo(1L);
        assertThat(lease.getMonthlyPayment()).isEqualByComparingTo("70000000");
        assertThat(lease.getCreatedBy()).isEqualTo(pmId);
        assertThat(findApproval(response).getMasterLeaseId()).isEqualTo(lease.getId());
    }

    @Test
    @DisplayName("같은 건물에 승인 대기 건이 있으면 막고, 반려되면 다시 등록할 수 있다")
    void allowsOnlyOnePending() {
        MasterLeaseCreateResponse first = create(request(START, END, 100));
        assertError(request(START, END, 100), ErrorCode.MASTER_LEASE_PENDING);

        changeStatus(first, ApprovalStatus.REJECTED);

        assertThat(create(request(START, END, 100)).masterLeaseId()).isNotNull();
    }

    @Test
    @DisplayName("기간이나 렌트프리가 잘못되면 막는다")
    void rejectsInvalidDates() {
        assertError(request(START, START, 100), ErrorCode.INVALID_CONTRACT_PERIOD);
        assertError(rentFree(START, null), ErrorCode.INVALID_RENT_FREE);
        assertError(rentFree(END, END.plusDays(1)), ErrorCode.INVALID_RENT_FREE);
    }

    @Test
    @DisplayName("없는 건물이면 404, 수신자가 경영진이 아니면 400으로 막는다")
    void rejectsUnknownBuildingOrAssignee() {
        assertThatThrownBy(() -> masterLeaseService.createMasterLease(jwt, 99L, request(START, END, 100)))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.BUILDING_NOT_FOUND));
        assertError(new MasterLeaseCreateRequest(START, END, BigDecimal.TEN, BigDecimal.ZERO, null, null, pmId),
                ErrorCode.INVALID_ASSIGNEE);
    }

    @Test
    @DisplayName("기간 중 조건 변경은 매월 1일부터만 올릴 수 있다")
    void checksChangeStart() {
        changeStatus(create(request(START, END, 100)), ApprovalStatus.APPROVED);

        assertError(request(CHANGE_START.plusDays(1), END, 200), ErrorCode.INVALID_CHANGE_START);
        assertError(request(START, END, 200), ErrorCode.MASTER_LEASE_OVERLAP);
        assertThat(create(request(CHANGE_START, END, 200)).masterLeaseId()).isNotNull();
    }

    @Test
    @DisplayName("사용 중지된 건물에는 등록하지 않는다")
    void rejectsInactiveBuilding() {
        jdbc.update("update app.building set is_active = false");

        assertError(request(START, END, 100), ErrorCode.BUILDING_INACTIVE);
    }

    @Test
    @DisplayName("목록은 최신 순이고 승인 상태로 거를 수 있으며, 지금 유효한지 함께 돌려준다")
    void returnsList() {
        MasterLeaseCreateResponse base = create(request(START, END, 100));
        changeStatus(base, ApprovalStatus.APPROVED);
        MasterLeaseCreateResponse change = create(request(CHANGE_START, END, 200));

        assertThat(masterLeaseService.getMasterLeases(1L, null)).extracting(MasterLeaseResponse::masterLeaseId)
                .containsExactly(change.masterLeaseId(), base.masterLeaseId());
        List<MasterLeaseResponse> approved = masterLeaseService.getMasterLeases(1L, ApprovalStatus.APPROVED);
        assertThat(approved).hasSize(1);
        assertThat(approved.getFirst().isEffective()).isTrue();
        assertThat(approved.getFirst().hasContractFile()).isFalse();
    }

    @Test
    @DisplayName("상세에는 소유주, 수신자, 반려 사유, 결재 이력이 나온다")
    void returnsDetail() {
        MasterLeaseCreateResponse created = create(request(START, END, 100));
        findApproval(created).reject(executiveId, "금액 확인");
        reload();

        MasterLeaseDetailResponse detail = masterLeaseService.getMasterLease(created.masterLeaseId());

        assertThat(detail.ownerName()).isEqualTo("임대인");
        assertThat(detail.approval().approvalId()).isEqualTo(created.approvalId());
        assertThat(detail.approval().assigneeName()).isEqualTo("executive");
        assertThat(detail.approval().reason()).isEqualTo("금액 확인");
        assertThat(detail.approval().events()).hasSize(1);
        assertThat(detail.approval().events().getFirst().action()).isEqualTo(ApprovalAction.SUBMIT);
        assertThatThrownBy(() -> masterLeaseService.getMasterLease(99L))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.MASTER_LEASE_NOT_FOUND));
    }

    private Long saveUser(String sub, String role) {
        return entityManager.persistAndFlush(UserAccount.create(
                sub, sub, sub, sub + "@premis.test", role, OffsetDateTime.now())).getId();
    }

    private MasterLeaseCreateRequest request(LocalDate start, LocalDate end, long payment) {
        return new MasterLeaseCreateRequest(start, end, BigDecimal.valueOf(payment), BigDecimal.ZERO,
                null, null, executiveId);
    }

    private MasterLeaseCreateRequest rentFree(LocalDate freeStart, LocalDate freeEnd) {
        return new MasterLeaseCreateRequest(START, END, BigDecimal.TEN, BigDecimal.ZERO,
                freeStart, freeEnd, executiveId);
    }

    private MasterLeaseCreateResponse create(MasterLeaseCreateRequest request) {
        MasterLeaseCreateResponse response = masterLeaseService.createMasterLease(jwt, 1L, request);
        reload();
        return response;
    }

    // 결재 결과를 마스터리스에 반영하는 기능은 결재 쪽에 있어서, 여기서는 상태만 바꿔 둔다
    private void changeStatus(MasterLeaseCreateResponse created, ApprovalStatus status) {
        jdbc.update("update app.master_lease set approval_status = ? where id = ?",
                status.name(), created.masterLeaseId());
        entityManager.clear();
    }

    // 메모리에 남은 값이 아니라 DB에 저장된 값을 보게 한다
    private void reload() {
        entityManager.flush();
        entityManager.clear();
    }

    private Approval findApproval(MasterLeaseCreateResponse created) {
        return entityManager.find(Approval.class, created.approvalId());
    }

    private MasterLease findLease(MasterLeaseCreateResponse created) {
        return masterLeaseRepository.findById(created.masterLeaseId()).orElseThrow();
    }

    private void assertError(MasterLeaseCreateRequest request, ErrorCode errorCode) {
        assertThatThrownBy(() -> masterLeaseService.createMasterLease(jwt, 1L, request))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(errorCode));
    }
}

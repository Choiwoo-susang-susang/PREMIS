package com.premis.domain.contract.service;

/*
 * 1223_백종민_계약 갱신·변경·정정 검사 규칙 테스트 추가
 */

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;

import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.approval.service.ApprovalSubmitService;
import com.premis.domain.contract.dto.ContractChangeSubmitRequest;
import com.premis.domain.contract.dto.MgmtItemRequest;
import com.premis.domain.contract.entity.Contract;
import com.premis.domain.contract.entity.ContractChangeMgmtItem;
import com.premis.domain.contract.entity.ContractChangeRequest;
import com.premis.domain.contract.entity.ContractChangeType;
import com.premis.domain.contract.entity.ContractTerm;
import com.premis.domain.contract.repository.ContractChangeMgmtItemRepository;
import com.premis.domain.contract.repository.ContractChangeRequestRepository;
import com.premis.domain.contract.repository.ContractRepository;
import com.premis.domain.contract.repository.ContractTermRepository;
import com.premis.domain.contract.repository.MgmtFeeItemRepository;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;

@ExtendWith(MockitoExtension.class)
class ContractChangeServiceTest {

    private static final long CONTRACT = 10L;
    private static final long EXECUTIVE = 7L;

    // 오늘이 든 달의 1일. 계약은 여섯 달 전 1일에 시작해 여섯 달 뒤 말일쯤 끝난다
    private static final LocalDate THIS_MONTH = LocalDate.now(ZoneId.of("Asia/Seoul")).withDayOfMonth(1);
    private static final LocalDate START = THIS_MONTH.minusMonths(6);
    private static final LocalDate END = THIS_MONTH.plusMonths(6).minusDays(1);

    @Mock
    private ContractRepository contractRepository;

    @Mock
    private ContractTermRepository contractTermRepository;

    @Mock
    private MgmtFeeItemRepository mgmtFeeItemRepository;

    @Mock
    private ContractChangeRequestRepository changeRequestRepository;

    @Mock
    private ContractChangeMgmtItemRepository changeMgmtItemRepository;

    @Mock
    private ApprovalSubmitService approvalSubmitService;

    @InjectMocks
    private ContractChangeService contractChangeService;

    @Captor
    private ArgumentCaptor<List<ContractChangeMgmtItem>> itemsCaptor;

    // 기본 상태: 승인된 계약, 조건 1개, 관리비 항목은 1번과 2번만 있음
    @BeforeEach
    void setUp() {
        givenContract(ApprovalStatus.APPROVED, term(START, END));
        givenMgmtFeeItems();
        givenApprovalSubmitted();
        givenChangeRequestSaved();
    }

    // 끝나는 다음 날부터 시작하면 갱신을 올릴 수 있고, 상신 내용과 관리비가 저장된다
    @Test
    void submit_savesRequestAndItems_whenRenewal() {
        LocalDate newStart = END.plusDays(1);

        Long approvalId = submit(renewal(newStart));

        assertThat(approvalId).isEqualTo(100L);
        assertRenewalSaved(newStart);
        assertMgmtItemsSaved();
    }

    // 갱신 시작일이 종료일 다음 날이 아니면 400
    @Test
    void submit_throwsInvalidRenewalStart_whenNotNextDay() {
        assertError(request(ContractChangeType.RENEWAL, END, END.plusYears(1)), ErrorCode.INVALID_RENEWAL_START);
        assertError(request(ContractChangeType.RENEWAL, END.plusDays(2), END.plusYears(1)),
                ErrorCode.INVALID_RENEWAL_START);
    }

    // 계약 기간 안의 1일부터면 변경을 올릴 수 있다
    @Test
    void submit_returnsApprovalId_whenChangeStartsOnFirstDay() {
        assertThat(submit(request(ContractChangeType.CHANGE, THIS_MONTH.plusMonths(1), END))).isEqualTo(100L);
    }

    // 1일이 아니거나, 계약 첫날이거나, 계약이 끝난 뒤면 변경 시작일로 쓸 수 없다
    @Test
    void submit_throwsInvalidChangeStart_whenNotFirstDayOrOutsideTerm() {
        assertError(request(ContractChangeType.CHANGE, THIS_MONTH.plusDays(1), END), ErrorCode.INVALID_CHANGE_START);
        assertError(request(ContractChangeType.CHANGE, START, END), ErrorCode.INVALID_CHANGE_START);
        assertError(request(ContractChangeType.CHANGE, END.plusDays(1), END.plusYears(1)),
                ErrorCode.INVALID_CHANGE_START);
    }

    // 아직 시작하지 않은 계약은 변경할 수 없지만 입력 실수는 정정할 수 있다
    @Test
    void submit_allowsOnlyCorrection_whenContractNotStarted() {
        LocalDate start = THIS_MONTH.plusMonths(2);
        givenContract(ApprovalStatus.APPROVED, term(start, END));

        assertError(request(ContractChangeType.CHANGE, start.plusMonths(1), END), ErrorCode.CONTRACT_NOT_ACTIVE);
        assertThat(submit(request(ContractChangeType.CORRECTION, start, END))).isEqualTo(100L);
    }

    // 정정은 기존 조건과 기간이 같아야 한다. 조건이 여러 개면 그중 하나와 같으면 된다
    @Test
    void submit_checksSamePeriod_whenCorrection() {
        givenContract(ApprovalStatus.APPROVED,
                term(START, THIS_MONTH.minusDays(1)), term(THIS_MONTH, END));

        assertThat(submit(request(ContractChangeType.CORRECTION, THIS_MONTH, END))).isEqualTo(100L);
        assertError(request(ContractChangeType.CORRECTION, THIS_MONTH, END.plusDays(1)),
                ErrorCode.CORRECTION_PERIOD_MISMATCH);
    }

    // 승인되지 않은 계약과 이미 끝난 계약은 409, 없는 계약은 404
    @Test
    void submit_throwsError_whenContractNotOpen() {
        assertNotActiveWhenStatusIs(ApprovalStatus.PENDING);
        assertNotActiveWhenStatusIs(ApprovalStatus.REJECTED);
        assertNotActiveWhenStatusIs(ApprovalStatus.DISMISSED);
        assertNotActiveWhenEnded();
        assertNotFoundWhenMissing();
    }

    // 종료일이 시작일과 같거나 앞서면 400, 신규(NEW)는 이 주소로 올릴 수 없다
    @Test
    void submit_throws400_whenPeriodReversedOrTypeNew() {
        assertError(request(ContractChangeType.CHANGE, THIS_MONTH, THIS_MONTH), ErrorCode.INVALID_CONTRACT_PERIOD);
        assertError(request(ContractChangeType.NEW, START, END), ErrorCode.INVALID_INPUT);
    }

    // 렌트프리는 한쪽만 넣거나, 거꾸로 넣거나, 새 조건의 기간을 벗어나면 400
    @Test
    void submit_throwsInvalidRentFree_whenHalfOrOutOfPeriod() {
        assertRentFreeError(START, null);
        assertRentFreeError(null, END);
        assertRentFreeError(START.plusMonths(2), START.plusMonths(1));
        assertRentFreeError(START.minusDays(1), START.plusMonths(1));
        assertRentFreeError(START, END.plusDays(1));
    }

    // 같은 관리비 항목을 두 번 넣거나 없는 항목을 넣으면 400, 관리비가 없는 것은 괜찮다
    @Test
    void submit_checksMgmtItems_whenSubmitted() {
        assertError(correction(null, null, List.of(item(1L, 100), item(1L, 200))), ErrorCode.INVALID_MGMT_ITEM);
        assertError(correction(null, null, List.of(item(1L, 100), item(99L, 200))), ErrorCode.INVALID_MGMT_ITEM);
        assertThat(submit(correction(null, null, List.of()))).isEqualTo(100L);
    }

    private void givenContract(ApprovalStatus status, ContractTerm... terms) {
        Contract contract = BeanUtils.instantiateClass(Contract.class);
        ReflectionTestUtils.setField(contract, "approvalStatus", status);
        lenient().when(contractRepository.findById(CONTRACT)).thenReturn(Optional.of(contract));
        lenient().when(contractTermRepository.findByContractIdOrderByStartDateAsc(CONTRACT)).thenReturn(List.of(terms));
    }

    // 1번과 2번 항목만 있는 것으로 센다
    private void givenMgmtFeeItems() {
        lenient().when(mgmtFeeItemRepository.countByIdIn(anyCollection())).thenAnswer(call ->
                call.<Collection<Long>>getArgument(0).stream().filter(id -> id <= 2).count());
    }

    // 결재를 올리면 번호 100인 결재가 나온다
    private void givenApprovalSubmitted() {
        lenient().when(approvalSubmitService.submit(any(), eq(ApprovalType.CONTRACT_CHANGE), eq(CONTRACT), eq(EXECUTIVE)))
                .thenAnswer(call -> {
                    Approval approval = Approval.submit(ApprovalType.CONTRACT_CHANGE, CONTRACT, 2L, EXECUTIVE);
                    ReflectionTestUtils.setField(approval, "id", 100L);
                    return approval;
                });
    }

    // 상신 내용을 저장하면 번호 500이 붙는다
    private void givenChangeRequestSaved() {
        lenient().when(changeRequestRepository.save(any())).thenAnswer(call -> {
            ContractChangeRequest saved = call.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 500L);
            return saved;
        });
    }

    private Long submit(ContractChangeSubmitRequest request) {
        Jwt jwt = Jwt.withTokenValue("sample").header("alg", "RS256").subject("sub-2").build();
        return contractChangeService.submit(jwt, CONTRACT, request).approvalId();
    }

    private void assertRenewalSaved(LocalDate newStart) {
        ArgumentCaptor<ContractChangeRequest> saved = ArgumentCaptor.forClass(ContractChangeRequest.class);
        verify(changeRequestRepository).save(saved.capture());
        assertThat(saved.getValue().getApprovalId()).isEqualTo(100L);
        assertThat(saved.getValue().getContractId()).isEqualTo(CONTRACT);
        assertThat(saved.getValue().getChangeType()).isEqualTo(ContractChangeType.RENEWAL);
        assertThat(saved.getValue().getNewStart()).isEqualTo(newStart);
        assertThat(saved.getValue().getCreatedBy()).isEqualTo(2L);
    }

    private void assertMgmtItemsSaved() {
        verify(changeMgmtItemRepository).saveAll(itemsCaptor.capture());
        assertThat(itemsCaptor.getValue()).extracting(ContractChangeMgmtItem::getItemId).containsExactly(1L, 2L);
        assertThat(itemsCaptor.getValue()).extracting(ContractChangeMgmtItem::getChangeRequestId)
                .containsOnly(500L);
    }

    private void assertNotActiveWhenStatusIs(ApprovalStatus status) {
        givenContract(status, term(START, END));
        assertError(request(ContractChangeType.CORRECTION, START, END), ErrorCode.CONTRACT_NOT_ACTIVE);
    }

    private void assertNotActiveWhenEnded() {
        LocalDate yesterday = LocalDate.now(ZoneId.of("Asia/Seoul")).minusDays(1);
        givenContract(ApprovalStatus.APPROVED, term(START, yesterday));
        assertError(request(ContractChangeType.CORRECTION, START, yesterday), ErrorCode.CONTRACT_NOT_ACTIVE);
    }

    private void assertNotFoundWhenMissing() {
        given(contractRepository.findById(CONTRACT)).willReturn(Optional.empty());
        assertError(request(ContractChangeType.CORRECTION, START, END), ErrorCode.CONTRACT_NOT_FOUND);
    }

    private void assertError(ContractChangeSubmitRequest request, ErrorCode expected) {
        assertThatThrownBy(() -> submit(request))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(expected);
    }

    private void assertRentFreeError(LocalDate freeStart, LocalDate freeEnd) {
        assertError(correction(freeStart, freeEnd, List.of()), ErrorCode.INVALID_RENT_FREE);
        verifyNoInteractions(approvalSubmitService, changeRequestRepository);
    }

    private ContractTerm term(LocalDate start, LocalDate end) {
        ContractTerm term = BeanUtils.instantiateClass(ContractTerm.class);
        ReflectionTestUtils.setField(term, "startDate", start);
        ReflectionTestUtils.setField(term, "endDate", end);
        return term;
    }

    // 1년 갱신. 첫 달은 렌트프리, 관리비는 두 항목
    private ContractChangeSubmitRequest renewal(LocalDate newStart) {
        return request(ContractChangeType.RENEWAL, newStart, newStart.plusYears(1),
                newStart, newStart.plusMonths(1), List.of(item(1L, 200_000), item(2L, 50_000)));
    }

    private ContractChangeSubmitRequest request(ContractChangeType type, LocalDate start, LocalDate end) {
        return request(type, start, end, null, null, List.of(item(1L, 200_000)));
    }

    private ContractChangeSubmitRequest correction(LocalDate freeStart, LocalDate freeEnd, List<MgmtItemRequest> items) {
        return request(ContractChangeType.CORRECTION, START, END, freeStart, freeEnd, items);
    }

    private ContractChangeSubmitRequest request(ContractChangeType type, LocalDate start, LocalDate end,
                                                LocalDate freeStart, LocalDate freeEnd, List<MgmtItemRequest> items) {
        return new ContractChangeSubmitRequest(type, start, end, BigDecimal.valueOf(1_200_000),
                freeStart, freeEnd, items, EXECUTIVE);
    }

    private MgmtItemRequest item(Long itemId, long amount) {
        return new MgmtItemRequest(itemId, BigDecimal.valueOf(amount));
    }
}

package com.premis.domain.masterlease.service;

/*
 * 1224_김주형_마스터리스 등록과 결재 상신, 목록·상세 조회 생성
 * 1227_백종민_반려된 마스터리스를 고쳐서 다시 올리는 기능 추가
 */

import com.premis.domain.approval.dto.ApprovalEventResponse;
import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalEvent;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.approval.repository.ApprovalEventRepository;
import com.premis.domain.approval.repository.ApprovalRepository;
import com.premis.domain.approval.service.ApprovalSubmitService;
import com.premis.domain.building.entity.Building;
import com.premis.domain.building.repository.BuildingRepository;
import com.premis.domain.masterlease.dto.MasterLeaseCreateRequest;
import com.premis.domain.masterlease.dto.MasterLeaseCreateResponse;
import com.premis.domain.masterlease.dto.MasterLeaseDetailResponse.ApprovalInfo;
import com.premis.domain.masterlease.dto.MasterLeaseDetailResponse;
import com.premis.domain.masterlease.dto.MasterLeaseResponse;
import com.premis.domain.masterlease.entity.MasterLease;
import com.premis.domain.masterlease.repository.MasterLeaseRepository;
import com.premis.domain.user.entity.UserAccount;
import com.premis.domain.user.repository.UserAccountRepository;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class MasterLeaseService {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final MasterLeaseRepository masterLeaseRepository;
    private final BuildingRepository buildingRepository;
    private final UserAccountRepository userAccountRepository;
    private final ApprovalRepository approvalRepository;
    private final ApprovalEventRepository approvalEventRepository;
    private final ApprovalSubmitService approvalSubmitService;

    public MasterLeaseService(MasterLeaseRepository masterLeaseRepository,
                              BuildingRepository buildingRepository,
                              UserAccountRepository userAccountRepository,
                              ApprovalRepository approvalRepository,
                              ApprovalEventRepository approvalEventRepository,
                              ApprovalSubmitService approvalSubmitService) {
        this.masterLeaseRepository = masterLeaseRepository;
        this.buildingRepository = buildingRepository;
        this.userAccountRepository = userAccountRepository;
        this.approvalRepository = approvalRepository;
        this.approvalEventRepository = approvalEventRepository;
        this.approvalSubmitService = approvalSubmitService;
    }

    // 마스터리스와 결재를 한 묶음으로 저장. 하나라도 실패하면 모두 취소
    @Transactional
    public MasterLeaseCreateResponse createMasterLease(Jwt jwt, Long buildingId, MasterLeaseCreateRequest request) {
        Building building = findActiveBuilding(buildingId);
        checkPeriod(request);
        checkRentFree(request);
        checkPending(buildingId);
        checkOverlap(buildingId, request);

        MasterLease lease = masterLeaseRepository.save(new MasterLease(
                building, request.startDate(), request.endDate(), request.monthlyPayment(), request.deposit(),
                request.rentFreeStart(), request.rentFreeEnd(), findUserId(jwt)));
        Approval approval = approvalSubmitService.submit(
                jwt, ApprovalType.MASTER_LEASE, lease.getId(), request.assigneeId());
        return new MasterLeaseCreateResponse(lease.getId(), approval.getId());
    }

    // 최근에 올린 것부터 돌려준다. status가 null이면 전체를 찾는다
    public List<MasterLeaseResponse> getMasterLeases(Long buildingId,ApprovalStatus status) {
        findBuilding(buildingId);
        LocalDate today = LocalDate.now(SEOUL);
        return masterLeaseRepository.findByBuilding(buildingId, status).stream()
                .map(lease -> MasterLeaseResponse.of(lease, today))
                .toList();
    }

    // 가장 최근에 올린 결재와 그 이력을 함께 돌려준다
    public MasterLeaseDetailResponse getMasterLease(Long masterLeaseId) {
        MasterLease lease = masterLeaseRepository.findById(masterLeaseId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MASTER_LEASE_NOT_FOUND));
        ApprovalInfo approval = approvalRepository.findFirstByMasterLeaseIdOrderByIdDesc(masterLeaseId)
                .map(this::toApprovalInfo)
                .orElse(null);
        return MasterLeaseDetailResponse.of(lease, approval);
    }

    @Transactional
    public Approval resubmit(Approval rejected, MasterLeaseCreateRequest request) {
        MasterLease lease = findLease(rejected);
        Building building = findActiveBuilding(lease.getBuilding().getId());
        checkPeriod(request);
        checkRentFree(request);
        checkPending(building.getId());
        checkOverlap(building.getId(), request);

        lease.revise(request.startDate(), request.endDate(), request.monthlyPayment(), request.deposit(),
                request.rentFreeStart(), request.rentFreeEnd());
        return approvalSubmitService.resubmit(rejected, request.assigneeId());
    }

    private MasterLease findLease(Approval rejected) {
        return masterLeaseRepository.findById(rejected.getMasterLeaseId())
                .orElseThrow(() -> new IllegalStateException("결재 " + rejected.getId() + "번에 올린 마스터리스가 없습니다."));
    }

    private void checkPeriod(MasterLeaseCreateRequest request) {
        if (!request.endDate().isAfter(request.startDate())) {
            throw new BusinessException(ErrorCode.INVALID_CONTRACT_PERIOD);
        }
    }

    // 렌트프리는 둘 다 비우거나, 둘 다 넣고 계약 기간 안에 있어야 한다
    private void checkRentFree(MasterLeaseCreateRequest request) {
        LocalDate freeStart = request.rentFreeStart();
        LocalDate freeEnd = request.rentFreeEnd();
        if (freeStart == null && freeEnd == null) {
            return;
        }
        if (freeStart == null || freeEnd == null || freeEnd.isBefore(freeStart)
                || freeStart.isBefore(request.startDate()) || freeEnd.isAfter(request.endDate())) {
            throw new BusinessException(ErrorCode.INVALID_RENT_FREE);
        }
    }

    // 승인 대기는 건물마다 1건만 가능
    private void checkPending(Long buildingId) {
        if (masterLeaseRepository.existsByBuildingIdAndApprovalStatus(buildingId, ApprovalStatus.PENDING)) {
            throw new BusinessException(ErrorCode.MASTER_LEASE_PENDING);
        }
    }

    // 승인된 마스터리스 기간 중에 조건을 바꾸면, 승인될 때 기존 것을 새 시작일 전날로 끝낸다
    // 그래서 기존의 것 1개의 기간 안에서 매월 1일에 시작할 때만 겹칠 수 있다
    private void checkOverlap(Long buildingId, MasterLeaseCreateRequest request) {
        List<MasterLease> overlaps = masterLeaseRepository.findApprovedOverlaps(
                buildingId, request.startDate(), request.endDate());
        if (overlaps.isEmpty()) {
            return;
        }
        if (overlaps.size() > 1 || !request.startDate().isAfter(overlaps.getFirst().getStartDate())) {
            throw new BusinessException(ErrorCode.MASTER_LEASE_OVERLAP);
        }
        if (request.startDate().getDayOfMonth() != 1) {
            throw new BusinessException(ErrorCode.INVALID_CHANGE_START);
        }
    }

    private Building findActiveBuilding(Long buildingId) {
        Building building = findBuilding(buildingId);
        if (!building.isActive()) {
            throw new BusinessException(ErrorCode.BUILDING_INACTIVE);
        }
        return building;
    }

    private Building findBuilding(Long buildingId) {
        return buildingRepository.findById(buildingId)
                .orElseThrow(() -> new BusinessException(ErrorCode.BUILDING_NOT_FOUND));
    }

    private Long findUserId(Jwt jwt) {
        return userAccountRepository.findByKeycloakSub(jwt.getSubject())
                .map(UserAccount::getId)
                .orElseThrow(() -> new AccessDeniedException("user_account에 없는 사용자"));
    }

    private ApprovalInfo toApprovalInfo(Approval approval) {
        List<ApprovalEvent> events = approvalEventRepository.findByApprovalIdOrderByIdAsc(approval.getId());
        Map<Long, String> names = findUserNames(approval, events);
        return new ApprovalInfo(approval.getId(), approval.getAssigneeId(), names.get(approval.getAssigneeId()),
                approval.getRejectReason(),
                events.stream().map(event -> ApprovalEventResponse.of(event, names)).toList());
    }

    // 수신자와 이력에 나오는 사람들의 이름을 한 번에 찾는다
    private Map<Long, String> findUserNames(Approval approval, List<ApprovalEvent> events) {
        Set<Long> userIds = new HashSet<>();
        userIds.add(approval.getAssigneeId());
        events.forEach(event -> userIds.add(event.getActorId()));
        return userAccountRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(UserAccount::getId, UserAccount::getName));
    }
}

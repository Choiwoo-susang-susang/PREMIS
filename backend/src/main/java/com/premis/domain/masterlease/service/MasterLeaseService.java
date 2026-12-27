package com.premis.domain.masterlease.service;

/*
 * 1224_김주형_마스터리스 등록과 결재 상신 생성
 * 1227_백종민_반려된 마스터리스를 고쳐서 다시 올리는 기능 추가
 */

import com.premis.domain.approval.entity.Approval;
import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.approval.entity.ApprovalType;
import com.premis.domain.approval.service.ApprovalSubmitService;
import com.premis.domain.building.entity.Building;
import com.premis.domain.building.repository.BuildingRepository;
import com.premis.domain.masterlease.dto.MasterLeaseCreateRequest;
import com.premis.domain.masterlease.dto.MasterLeaseCreateResponse;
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
import java.util.List;

@Service
@Transactional(readOnly = true)
public class MasterLeaseService {

    private final MasterLeaseRepository masterLeaseRepository;
    private final BuildingRepository buildingRepository;
    private final UserAccountRepository userAccountRepository;
    private final ApprovalSubmitService approvalSubmitService;

    public MasterLeaseService(MasterLeaseRepository masterLeaseRepository,
                              BuildingRepository buildingRepository,
                              UserAccountRepository userAccountRepository,
                              ApprovalSubmitService approvalSubmitService) {
        this.masterLeaseRepository = masterLeaseRepository;
        this.buildingRepository = buildingRepository;
        this.userAccountRepository = userAccountRepository;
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
        Building building = buildingRepository.findById(buildingId)
                .orElseThrow(() -> new BusinessException(ErrorCode.BUILDING_NOT_FOUND));
        if (!building.isActive()) {
            throw new BusinessException(ErrorCode.BUILDING_INACTIVE);
        }
        return building;
    }

    private Long findUserId(Jwt jwt) {
        return userAccountRepository.findByKeycloakSub(jwt.getSubject())
                .map(UserAccount::getId)
                .orElseThrow(() -> new AccessDeniedException("user_account에 없는 사용자"));
    }
}

package com.premis.domain.masterlease.repository;

/*
 * 1224_김주형_마스터리스 승인 대기와 승인된 기간 겹침 조회, 건물별 목록 생성
 * 1227_백종민_결재로 올린 마스터리스와 건물 이름 조회 추가
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.masterlease.entity.MasterLease;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

import com.premis.domain.masterlease.dto.MasterLeaseSummary;
import java.util.Collection;
import java.util.Optional;

public interface MasterLeaseRepository extends JpaRepository<MasterLease, Long> {

    boolean existsByBuildingIdAndApprovalStatus(Long buildingId, ApprovalStatus approvalStatus);

    // status가 null이면 전체. 최근에 올린 것부터
    @Query("""
            select m from MasterLease m
            where m.building.id = :buildingId
            and (:status is null or m.approvalStatus = :status)
            order by m.id desc
            """)
    List<MasterLease> findByBuilding(@Param("buildingId") Long buildingId, @Param("status") ApprovalStatus status);

    // 승인된 마스터리스 중 기간이 하루라도 겹치는 것
    @Query("""
            select m from MasterLease m
            where m.building.id = :buildingId
            and m.approvalStatus = ApprovalStatus.APPROVED
            and m.startDate <= :end
            and m.endDate >= :start
            order by m.startDate
            """)
    List<MasterLease> findApprovedOverlaps(@Param("buildingId") Long buildingId,
                                           @Param("start") LocalDate start, @Param("end") LocalDate end);

    // 이 마스터리스와 기간이 겹치는 승인된 것. 자기 자신은 뺀다
    default List<MasterLease> findApprovedOverlaps(MasterLease lease) {
        return findApprovedOverlaps(lease.getBuilding().getId(), lease.getStartDate(), lease.getEndDate()).stream()
                .filter(found -> !found.getId().equals(lease.getId()))
                .toList();
    }

    @Query("select m from MasterLease m join Approval a on a.masterLeaseId = m.id where a.id = :approvalId")
    Optional<MasterLease> findByApprovalId(@Param("approvalId") Long approvalId);

    // 결재 여러 건의 건물 이름을 한 번에 찾는다
    @Query("""
            select new com.premis.domain.masterlease.dto.MasterLeaseSummary(a.id, m.building.name)
            from Approval a
            join MasterLease m on m.id = a.masterLeaseId
            where a.id in :approvalIds
            """)
    List<MasterLeaseSummary> findSummaries(@Param("approvalIds") Collection<Long> approvalIds);

}

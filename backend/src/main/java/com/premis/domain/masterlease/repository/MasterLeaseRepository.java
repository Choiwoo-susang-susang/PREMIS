package com.premis.domain.masterlease.repository;

/*
 * 1224_김주형_마스터리스 승인 대기와 승인된 기간 겹침 조회, 건물별 목록 생성
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.masterlease.entity.MasterLease;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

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
}

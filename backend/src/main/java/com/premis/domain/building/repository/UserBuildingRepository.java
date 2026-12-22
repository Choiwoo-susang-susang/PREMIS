package com.premis.domain.building.repository;

/*
 * 1222_김주형_사용자별 건물 즐겨찾기 조회·삭제 생성
 */

import com.premis.domain.building.entity.UserBuilding;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface UserBuildingRepository extends JpaRepository<UserBuilding, Long> {

    List<UserBuilding> findByUserId(Long userId);

    // 새로 저장하기 전에 바로 지우도록 삭제문 직접 실행
    @Modifying
    @Query("delete from UserBuilding f where f.userId = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}

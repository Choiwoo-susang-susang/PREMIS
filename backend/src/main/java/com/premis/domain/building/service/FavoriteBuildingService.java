package com.premis.domain.building.service;

/*
 * 1222_김주형_사용자별 건물 즐겨찾기 조회·저장 생성
 */

import com.premis.domain.building.dto.FavoriteBuildingResponse;
import com.premis.domain.building.entity.UserBuilding;
import com.premis.domain.building.repository.BuildingRepository;
import com.premis.domain.building.repository.UserBuildingRepository;
import com.premis.domain.user.entity.UserAccount;
import com.premis.domain.user.repository.UserAccountRepository;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class FavoriteBuildingService {

    private final UserBuildingRepository userBuildingRepository;
    private final BuildingRepository buildingRepository;
    private final UserAccountRepository userAccountRepository;

    public FavoriteBuildingService(UserBuildingRepository userBuildingRepository,
                                   BuildingRepository buildingRepository,
                                   UserAccountRepository userAccountRepository) {
        this.userBuildingRepository = userBuildingRepository;
        this.buildingRepository = buildingRepository;
        this.userAccountRepository = userAccountRepository;
    }

    public Set<Long> findBuildingIds(String keycloakSub) {
        return userBuildingRepository.findByUserId(findUserId(keycloakSub)).stream()
                .map(UserBuilding::getBuildingId)
                .collect(Collectors.toSet());
    }

    // 기존 즐겨찾기를 모두 지우고 받은 목록으로 다시 저장한다
    @Transactional
    public FavoriteBuildingResponse saveFavorites(String keycloakSub, List<Long> requestedIds) {
        Long userId = findUserId(keycloakSub);
        List<Long> buildingIds = requestedIds.stream().distinct().toList();
        if (buildingRepository.findAllById(buildingIds).size() != buildingIds.size()) {
            throw new BusinessException(ErrorCode.BUILDING_NOT_FOUND);
        }
        userBuildingRepository.deleteByUserId(userId);
        userBuildingRepository.saveAll(buildingIds.stream()
                .map(buildingId -> new UserBuilding(userId, buildingId))
                .toList());
        return new FavoriteBuildingResponse(buildingIds);
    }

    // 토큰의 sub로 user_account 번호를 찾는다. /api/me를 한 번도 부르지 않은 사용자는 없다
    private Long findUserId(String keycloakSub) {
        return userAccountRepository.findByKeycloakSub(keycloakSub)
                .map(UserAccount::getId)
                .orElseThrow(() -> new AccessDeniedException("user_account에 없는 사용자"));
    }
}

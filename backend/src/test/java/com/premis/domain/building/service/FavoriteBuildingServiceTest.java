package com.premis.domain.building.service;

/*
 * 1222_김주형_건물 즐겨찾기 통째 교체·없는 건물·없는 사용자 테스트 추가
 */

import com.premis.domain.building.entity.Building;
import com.premis.domain.building.entity.UserBuilding;
import com.premis.domain.building.repository.BuildingRepository;
import com.premis.domain.building.repository.UserBuildingRepository;
import com.premis.domain.user.entity.UserAccount;
import com.premis.domain.user.repository.UserAccountRepository;
import com.premis.global.exception.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FavoriteBuildingServiceTest {

    @Mock
    private UserBuildingRepository userBuildingRepository;
    @Mock
    private BuildingRepository buildingRepository;
    @Mock
    private UserAccountRepository userAccountRepository;
    @Captor
    private ArgumentCaptor<List<UserBuilding>> savedFavorites;
    @InjectMocks
    private FavoriteBuildingService favoriteBuildingService;

    @Test
    @DisplayName("내 즐겨찾기 건물 번호를 찾는다")
    void findsBuildingIds() {
        givenUser();
        when(userBuildingRepository.findByUserId(5L))
                .thenReturn(List.of(new UserBuilding(5L, 1L), new UserBuilding(5L, 2L)));

        assertThat(favoriteBuildingService.findBuildingIds("sub-5")).containsExactlyInAnyOrder(1L, 2L);
    }

    @Test
    @DisplayName("기존 즐겨찾기를 먼저 지우고 받은 목록을 중복 없이 저장한다")
    void replacesFavorites() {
        givenUser();
        when(buildingRepository.findAllById(List.of(1L, 2L))).thenReturn(List.of(building(), building()));

        assertThat(favoriteBuildingService.saveFavorites("sub-5", List.of(1L, 2L, 1L)).buildingIds())
                .containsExactly(1L, 2L);

        InOrder order = inOrder(userBuildingRepository);
        order.verify(userBuildingRepository).deleteByUserId(5L);
        order.verify(userBuildingRepository).saveAll(savedFavorites.capture());
        assertThat(savedFavorites.getValue()).extracting(UserBuilding::getUserId).containsOnly(5L);
        assertThat(savedFavorites.getValue()).extracting(UserBuilding::getBuildingId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("없는 건물이 섞여 있으면 기존 즐겨찾기를 그대로 둔다")
    void keepsFavoritesWhenBuildingIsMissing() {
        givenUser();
        when(buildingRepository.findAllById(List.of(1L, 99L))).thenReturn(List.of(building()));

        assertThatThrownBy(() -> favoriteBuildingService.saveFavorites("sub-5", List.of(1L, 99L)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("해당 건물을 찾을 수 없습니다.");
        verifyNoInteractions(userBuildingRepository);
    }

    @Test
    @DisplayName("사용자 정보가 없으면 접근을 막는다")
    void rejectsUnknownUser() {
        when(userAccountRepository.findByKeycloakSub("unknown")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> favoriteBuildingService.findBuildingIds("unknown"))
                .isInstanceOf(AccessDeniedException.class);
    }

    private void givenUser() {
        UserAccount user = BeanUtils.instantiateClass(UserAccount.class);
        ReflectionTestUtils.setField(user, "id", 5L);
        when(userAccountRepository.findByKeycloakSub("sub-5")).thenReturn(Optional.of(user));
    }

    private Building building() {
        return new Building(null, "가람타워", "서울", "강남구");
    }
}

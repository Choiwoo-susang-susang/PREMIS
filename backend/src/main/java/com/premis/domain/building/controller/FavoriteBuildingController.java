package com.premis.domain.building.controller;

/*
 * 1222_김주형_건물 즐겨찾기 API 생성 (API-83, 84)
 */

import com.premis.domain.building.dto.BuildingResponse;
import com.premis.domain.building.dto.FavoriteBuildingRequest;
import com.premis.domain.building.dto.FavoriteBuildingResponse;
import com.premis.domain.building.service.BuildingService;
import com.premis.domain.building.service.FavoriteBuildingService;
import com.premis.global.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 접근 권한은 ApiPermissions에서 관리한다 (경영진 / PM / 회계)
@RestController
public class FavoriteBuildingController {

    private final BuildingService buildingService;
    private final FavoriteBuildingService favoriteBuildingService;

    public FavoriteBuildingController(BuildingService buildingService,
                                      FavoriteBuildingService favoriteBuildingService) {
        this.buildingService = buildingService;
        this.favoriteBuildingService = favoriteBuildingService;
    }

    @GetMapping("/api/me/favorite-buildings")
    public ApiResponse<List<BuildingResponse>> getFavorites(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(buildingService.getFavoriteBuildings(jwt.getSubject()));
    }
    
    @PutMapping("/api/me/favorite-buildings")
    public ApiResponse<FavoriteBuildingResponse> saveFavorites(@AuthenticationPrincipal Jwt jwt,
                                                                @Valid @RequestBody FavoriteBuildingRequest request) {
        return ApiResponse.ok(favoriteBuildingService.saveFavorites(jwt.getSubject(), request.buildingIds()));
    }
}

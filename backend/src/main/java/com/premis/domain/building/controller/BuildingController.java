package com.premis.domain.building.controller;


/*
 * 1217_김주형_건물·소유주 API 생성 (API-15~19, 26)
 * 1222_김주형_건물 등록 요청·응답 교체 (API-17 호실 자동 생성), 스태킹 플랜 추가 (API-20), 즐겨찾기 조건 추가 (API-15)
 */

import com.premis.domain.building.dto.ActiveResponse;
import com.premis.domain.building.dto.ActiveUpdateRequest;
import com.premis.domain.building.dto.BuildingCreateRequest;
import com.premis.domain.building.dto.BuildingCreateResponse;
import com.premis.domain.building.dto.BuildingDetailResponse;
import com.premis.domain.building.dto.BuildingListResponse;
import com.premis.domain.building.dto.BuildingSaveRequest;
import com.premis.domain.building.dto.IdResponse;
import com.premis.domain.building.dto.OwnerResponse;
import com.premis.domain.building.dto.StackingResponse;
import com.premis.domain.building.service.BuildingService;
import com.premis.global.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;

// 접근 권한은 ApiPermissions에서 관리한다 (조회: 경영진·PM·회계, 등록·수정·사용 중지: PM)
@RestController
public class BuildingController {

    private final BuildingService buildingService;

    public BuildingController(BuildingService buildingService) {
        this.buildingService = buildingService;
    }

    @GetMapping("/api/buildings")
    public ApiResponse<BuildingListResponse> getBuildings(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String district,
            @RequestParam(defaultValue = "false") boolean favoriteOnly,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(buildingService.getBuildings(keyword, district, favoriteOnly, isActive,
                page, size, jwt.getSubject()));
    }

    @GetMapping("/api/buildings/{buildingId}")
    public  ApiResponse<BuildingDetailResponse> getBuilding(@PathVariable Long buildingId) {
        return ApiResponse.ok(buildingService.getBuilding(buildingId));
    }

    @GetMapping("/api/buildings/{buildingId}/stacking")
    public ApiResponse<StackingResponse> getStacking(@PathVariable Long buildingId,
                                                     @RequestParam(required = false) YearMonth baseMonth) {
        return ApiResponse.ok(buildingService.getStacking(buildingId, baseMonth));
    }

    @PostMapping("/api/buildings")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<BuildingCreateResponse> createBuilding(@Valid @RequestBody BuildingCreateRequest request) {
        return ApiResponse.ok(buildingService.createBuilding(request));
    }
    
    @PutMapping("/api/buildings/{buildingId}")
    public ApiResponse<IdResponse> updateBuilding(@PathVariable Long buildingId,
                                                  @Valid @RequestBody BuildingSaveRequest request) {
        return ApiResponse.ok(buildingService.updateBuilding(buildingId, request));
    }

    @PatchMapping("/api/buildings/{buildingId}/active")
    public ApiResponse<ActiveResponse> changeBuildingActive(@PathVariable Long buildingId,
                                                            @Valid @RequestBody ActiveUpdateRequest request) {
        return ApiResponse.ok(buildingService.changeBuildingActive(buildingId, request.isActive()));
    }

    @GetMapping("/api/owners")
    public ApiResponse<List<OwnerResponse>> getOwners(@RequestParam(required = false) Boolean isActive) {
        return ApiResponse.ok(buildingService.getOwners(isActive));
    }
}

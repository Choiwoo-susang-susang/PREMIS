package com.premis.domain.building.controller;

/*
 * 1217_김주형_호실 API 생성 (API-21, 22, 24, 25)
 * 1222_김주형_호실 상세 API 추가 (API-23)
 */

import com.premis.domain.building.dto.ActiveResponse;
import com.premis.domain.building.dto.ActiveUpdateRequest;
import com.premis.domain.building.dto.IdResponse;
import com.premis.domain.building.dto.UnitDetailResponse;
import com.premis.domain.building.dto.UnitResponse;
import com.premis.domain.building.dto.UnitSaveRequest;
import com.premis.domain.building.entity.UnitStatus;
import com.premis.domain.building.service.UnitService;
import com.premis.global.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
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
public class UnitController {

    private final UnitService unitService;

    public UnitController(UnitService unitService) {
        this.unitService = unitService;
    }
    
    @GetMapping("/api/buildings/{buildingId}/units")
    public ApiResponse<List<UnitResponse>> getUnits(@PathVariable Long buildingId,
                                                    @RequestParam(required = false) Integer floor,
                                                    @RequestParam(required = false) UnitStatus status,
                                                    @RequestParam(required = false) Boolean isActive,
                                                    @RequestParam(required = false) YearMonth baseMonth) {
        return ApiResponse.ok(unitService.getUnits(buildingId, floor, status, isActive, baseMonth));
    }

    @GetMapping("/api/units/{unitId}")
    public ApiResponse<UnitDetailResponse> getUnit(@PathVariable Long unitId,
                                                   @RequestParam(required = false) YearMonth baseMonth) {
        return ApiResponse.ok(unitService.getUnit(unitId, baseMonth));
    }

    @PostMapping("/api/buildings/{buildingId}/units")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<IdResponse> createUnit(@PathVariable Long buildingId,
                                              @Valid @RequestBody UnitSaveRequest request) {
        return ApiResponse.ok(unitService.createUnit(buildingId, request));
    }

    @PutMapping("/api/units/{unitId}")
    public ApiResponse<IdResponse> updateUnit(@PathVariable Long unitId,
                                              @Valid @RequestBody UnitSaveRequest request) {
        return ApiResponse.ok(unitService.updateUnit(unitId, request));
    }

    @PatchMapping("/api/units/{unitId}/active")
    public ApiResponse<ActiveResponse> changeUnitActive(@PathVariable Long unitId,
                                                       @Valid @RequestBody ActiveUpdateRequest request) {
        return ApiResponse.ok(unitService.changeUnitActive(unitId, request.isActive()));
    }
}

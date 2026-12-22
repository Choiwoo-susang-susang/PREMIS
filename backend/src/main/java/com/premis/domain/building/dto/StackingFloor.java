package com.premis.domain.building.dto;

/*
 * 1222_김주형_스태킹 플랜의 한 층 생성
 */

import java.util.List;

public record StackingFloor(int floor, List<StackingUnit> units) {
}

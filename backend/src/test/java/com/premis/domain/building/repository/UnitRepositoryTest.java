package com.premis.domain.building.repository;

/*
 1230_김암_공실 후보 호실 조회의 조건과 정렬 검증
 */

import com.premis.domain.building.entity.Unit;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
        "spring.jpa.properties.hibernate.auto_quote_keyword=true"
})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
class UnitRepositoryTest {

    @Autowired
    private UnitRepository repository;

    @Autowired
    private JdbcTemplate jdbc;

    // 1번 강남빌딩(강남구): 101호, 102호, 201호, 사용 중지한 301호
    // 2번 서초빌딩(서초구): 101호 / 3번 폐쇄빌딩(강남구, 사용 중지): 101호
    @BeforeEach
    void setUp() {
        jdbc.update("insert into app.owner(id, name, biz_no, is_active, created_at) "
                + "values (1, '임대인', '1234567890', true, now())");
        insertBuilding(1L, "강남빌딩", "강남구", true);
        insertBuilding(2L, "서초빌딩", "서초구", true);
        insertBuilding(3L, "폐쇄빌딩", "강남구", false);
        insertUnit(1L, 1L, "102", 1, true);
        insertUnit(2L, 1L, "101", 1, true);
        insertUnit(3L, 1L, "201", 2, true);
        insertUnit(4L, 1L, "301", 3, false);
        insertUnit(5L, 2L, "101", 1, true);
        insertUnit(6L, 3L, "101", 1, true);
    }

    // 조건이 없으면 사용 중인 건물의 사용 중인 호실을 건물 이름, 높은 층, 호실 번호 순으로 가져온다.
    @Test
    void findsActiveUnitsOfActiveBuildingsInOrder() {
        var result = repository.findVacancyCandidates(null, null);

        assertThat(result).extracting(Unit::getId).containsExactly(3L, 2L, 1L, 5L);
    }

    // 구를 고르면 그 구의 호실만 가져온다.
    @Test
    void filtersByDistrict() {
        var result = repository.findVacancyCandidates("서초구", null);

        assertThat(result).extracting(Unit::getId).containsExactly(5L);
    }

    // 건물을 고르면 그 건물의 호실만 가져온다.
    @Test
    void filtersByBuilding() {
        var result = repository.findVacancyCandidates(null, 1L);

        assertThat(result).extracting(Unit::getId).containsExactly(3L, 2L, 1L);
    }

    // 구와 건물이 서로 맞지 않으면 빈 목록이다.
    @Test
    void returnsEmptyWhenBuildingIsNotInDistrict() {
        assertThat(repository.findVacancyCandidates("서초구", 1L)).isEmpty();
    }

    // 호실마다 건물을 다시 조회하지 않도록 건물까지 한 번에 가져온다.
    @Test
    void fetchesBuildingTogether() {
        var result = repository.findVacancyCandidates(null, null);

        assertThat(result).allMatch(unit -> Hibernate.isInitialized(unit.getBuilding()));
    }

    private void insertBuilding(Long id, String name, String district, boolean active) {
        jdbc.update("insert into app.building(id, owner_id, name, district, is_active, created_at) "
                + "values (?, 1, ?, ?, ?, now())", id, name, district, active);
    }

    private void insertUnit(Long id, Long buildingId, String unitNo, int floor, boolean active) {
        jdbc.update("insert into app.unit(id, building_id, unit_no, floor, area, target_rent, is_active, created_at) "
                + "values (?, ?, ?, ?, 66, 1000000, ?, now())", id, buildingId, unitNo, floor, active);
    }
}

package com.premis.domain.noi.repository;

import com.premis.domain.noi.entity.NoiDriverItem;
import com.premis.domain.noi.entity.NoiDriverType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

/*
 * 1231_김암_NOI 변동원인 저장소 구현
 * */
public interface NoiDriverItemRepository extends JpaRepository<NoiDriverItem, Long> {
    void deleteByKpiId(Long kpiId);

    // 원인을 종류별로, 운영비는 항목별로 묶어 더한다. 영향이 큰 순서로 돌려준다.
    @Query(value = """
            SELECT d.driver_type AS driverType,
            d.category_id AS categoryId,
            ec.name AS categoryName,
            SUM(d.amount) AS amount
            FROM app.noi_driver_item d
            LEFT JOIN
            app.expense_category ec ON ec.id = d.category_id
            WHERE d.kpi_id =:kpiId
            GROUP BY d.driver_type,
            d.category_id, ec.name
            ORDER BY ABS(SUM(d.amount)) DESC
            """, nativeQuery = true)
    List<DriverSummaryProjection> findSummaries(@Param("kpiId") Long kpiId);

    interface DriverSummaryProjection {
        NoiDriverType getDriverType();

        Long getCategoryId();

        String getCategoryName();

        BigDecimal getAmount();
    }
}

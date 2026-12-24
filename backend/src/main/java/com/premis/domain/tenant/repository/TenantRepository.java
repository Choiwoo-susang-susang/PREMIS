package com.premis.domain.tenant.repository;

/*
 * 1222_김주형_임차인 조회 생성
 * 1222_김주형_임차인 검색, 사업자번호 중복 확인 추가
 */

import com.premis.domain.tenant.entity.Tenant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TenantRepository extends JpaRepository<Tenant, Long> {

    // 상호나 임차인 코드에 검색어가 들어간 임차인을 찾는다. active가 null이면 사용 여부는 검사하지 않는다
    @Query("""
            select t from Tenant t
            where (lower(t.companyName) like lower(concat('%', :keyword, '%'))
                    or lower(t.tenantCode) like lower(concat('%', :keyword, '%')))
                and (:active is null or t.active = :active)
            order by t.companyName, t.id
            """)
    Page<Tenant> search(@Param("keyword") String keyword, @Param("active") Boolean active, Pageable pageable);

    boolean existsByBizNo(String bizNo);

    boolean existsByBizNoAndIdNot(String bizNo, Long id);
}

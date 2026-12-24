package com.premis.global.security;

/*
 * 1217_이관용_역할에 따라서 api 접근 권한을 정의하는 클래스 생성
 * 1222_이관용_수정된 api 맞게 api 추가 및 접근 권한 변경
 */


import com.premis.domain.upload.entity.UploadType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;


import static com.premis.global.security.Role.*;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;


final class ApiPermissions {

    private static final boolean BUSINESS_FILE = false;
    private static final boolean MIGRATION_FILE = true;


    private static final String[] BUSINESS_ROLES = {
            PM.name(),
            EXECUTIVE.name(),
            ACCOUNTANT.name(),
    };

    private static final String[] ALL_ROLES = {
            PM.name(),
            EXECUTIVE.name(),
            ACCOUNTANT.name(),
            ADMIN.name(),
    };


    static void configure(AuthorizeHttpRequestsConfigurer<HttpSecurity>
                                  .AuthorizationManagerRequestMatcherRegistry auth){


        var paths = PathPatternRequestMatcher.withDefaults();
        var history = paths.matcher(GET, "/api/uploads");
        var upload = paths.matcher(POST, "/api/uploads");

        //===============모든 역할 허용 API===============
        auth.requestMatchers(GET, "/api/me", "/api/notifications", "/api/notifications/unread-count",
                "/api/migrations", "/api/migrations/{migrationId}").hasAnyRole(ALL_ROLES);
        auth.requestMatchers(PATCH, "/api/notifications/{id}/read", "/api/notifications/read-all")
                .hasAnyRole(ALL_ROLES);


        auth.requestMatchers(
                request -> history.matches(request)
                        && request.getParameterValues("type") == null
        ).hasAnyRole(ALL_ROLES);

        auth.requestMatchers(
                withUploadType(history, MIGRATION_FILE)
        ).hasAnyRole(ALL_ROLES);

        auth.requestMatchers(GET,
                "/api/upload-templates/LEGACY_CONTRACT",
                "/api/upload-templates/LEGACY_PAYMENT",
                "/api/uploads/{uploadId}/errors"
        ).hasAnyRole(ALL_ROLES);





        // ===============시스템 관리자 제외 허용 API===============
        auth.requestMatchers(GET,
                "/api/home",
                "/api/me/favorite-buildings",

                "/api/buildings",
                "/api/buildings/{buildingId}",
                "/api/buildings/{buildingId}/stacking",
                "/api/buildings/{buildingId}/units",

                "/api/buildings/{buildingId}/master-leases",
                "/api/master-leases/{masterLeaseId}",
                "/api/master-leases/{masterLeaseId}/file",

                "/api/units/{unitId}",
                "/api/units/vacant",
                "/api/owners",
                "/api/owners/{ownerId}",

                "/api/tenants",
                "/api/tenants/{tenantId}",
                "/api/tenants/{tenantId}/transactions",

                "/api/mgmt-fee-items",

                "/api/contracts",
                "/api/contracts/expiring",
                "/api/contracts/{contractId}",
                "/api/contracts/{contractId}/file",

                "/api/approvals",
                "/api/approvals/{approvalId}",
                "/api/approvers",

                "/api/invoices",
                "/api/invoices/excel",
                "/api/invoices/{invoiceId}",

                "/api/bank-deposits",
                "/api/bank-deposits/{depositId}/candidates",

                "/api/receivables",
                "/api/receivables/summary",

                "/api/expenses",
                "/api/expense-categories",

                "/api/journal-entries",
                "/api/journal-entries/{entryId}",

                "/api/month-closes",
                "/api/month-closes/{month}",

                "/api/noi",
                "/api/noi/drivers",
                "/api/noi/drivers/{driverId}/evidence",
                "/api/noi/forecast",

                "/api/dashboards",

                "/api/monthly-reports",
                "/api/monthly-reports/{reportId}",
                "/api/monthly-reports/{reportId}/pdf"

        ).hasAnyRole(BUSINESS_ROLES);

        auth.requestMatchers(PUT,
                "/api/home/widgets",
                "/api/me/favorite-buildings"
        ).hasAnyRole(BUSINESS_ROLES);

        auth.requestMatchers(POST,
                "/api/dashboards/{id}/guest-token",
                "/api/simulations/tenant-churn"
        ).hasAnyRole(BUSINESS_ROLES);


        auth.requestMatchers(
                withUploadType(history, BUSINESS_FILE)
        ).hasAnyRole(BUSINESS_ROLES);

        auth.requestMatchers(GET,
                "/api/upload-templates/DEPOSIT",
                "/api/upload-templates/EXPENSE"
        ).hasAnyRole(BUSINESS_ROLES);





        // ===============PM===============
        auth.requestMatchers(POST,
                "/api/buildings",
                "/api/buildings/{buildingId}/units",
                "/api/tenants",
                "/api/owners",
                "/api/contracts",
                "/api/contracts/{contractId}/change-requests",
                "/api/contracts/{contractId}/file",
                "/api/approvals/{approvalId}/resubmit",
                "/api/buildings/{buildingId}/master-leases",
                "/api/master-leases/{masterLeaseID}/file"

        ).hasRole(PM.name());

        auth.requestMatchers(PUT,
                "/api/buildings/{buildingId}",
                "/api/units/{unitId}",
                "/api/tenants/{tenantId}",
                "/api/owners/{ownerId}"
        ).hasRole(PM.name());

        auth.requestMatchers(PATCH,
                "/api/buildings/{buildingId}/active",
                "/api/units/{unitId}/active",
                "/api/tenants/{tenantId}/active",
                "/api/contracts/{contractId}/renewal-status"
        ).hasRole(PM.name());





        // ===============경영진===============
        auth.requestMatchers(POST,
                "/api/approvals/{approvalId}/approve",
                "/api/approvals/{approvalId}/reject",
                "/api/monthly-reports/{reportId}/comment-draft",
                "/api/approvals/{approvalId}/dismiss"
        ).hasRole(EXECUTIVE.name());

        auth.requestMatchers(PUT,
                "/api/monthly-reports/{reportId}/comment"
        ).hasRole(EXECUTIVE.name());

        // 회계 담당
        auth.requestMatchers(POST,
                "/api/bank-deposits/imports",
                "/api/payment-allocations",
                "/api/payment-allocations/{allocationId}/cancel",
                "/api/expenses/imports",
                "/api/month-closes/{month}/recalculate",
                "/api/month-closes/{month}/confirm",
                "/api/month-closes/{month}/cancel",
                "/api/monthly-reports",
                "/api/invoices/{invoiceId}/reissue"
        ).hasRole(ACCOUNTANT.name());

        auth.requestMatchers(
                withUploadType(upload, BUSINESS_FILE)
        ).hasRole(ACCOUNTANT.name());





        // ===============시스템 관리자===============
        auth.requestMatchers(GET,
                "/api/admin/home",
                "/api/admin/users",
                "/api/admin/audit-logs",
                "/api/batch-runs",
                "/api/batch-runs/{batchRunId}"
        ).hasRole(ADMIN.name());

        auth.requestMatchers(POST,
                "/api/batch-runs",
                "/api/migrations",
                "/api/migrations/{migrationId}/verify",
                "/api/migrations/{migrationId}/confirm"
        ).hasRole(ADMIN.name());
        auth.requestMatchers(
                withUploadType(upload, MIGRATION_FILE)
        ).hasAnyRole(ADMIN.name());



    }

    private static RequestMatcher withUploadType(RequestMatcher endpoint, boolean migration) {
        return request -> {
            if (!endpoint.matches(request)) {
                return false;
            }
            String[] values = request.getParameterValues("type");
            if (values == null || values.length != 1) {
                return false;
            }
            try {
                UploadType type = UploadType.valueOf(values[0]);
                return type.isMigration() == migration;
            } catch (IllegalArgumentException e) {
                return false;
            }
        };
    }


}

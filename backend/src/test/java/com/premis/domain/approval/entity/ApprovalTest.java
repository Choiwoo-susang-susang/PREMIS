package com.premis.domain.approval.entity;

/*
 * 1222_백종민_결재 처리 규칙(수신자만, 한 번만, 보고서 기각 불가) 확인
 */

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;

class ApprovalTest {

    private static final long PM = 2L;
    private static final long ASSIGNEE = 7L;
    private static final long OTHER_EXECUTIVE = 8L;

    // 수신자가 승인하면 상태·처리자·처리 일시가 함께 채워진다
    @Test
    void approve_setsDecision_whenAssignee() {
        Approval approval = pending(ApprovalType.CONTRACT_CHANGE);

        approval.approve(ASSIGNEE);

        assertThat(approval.getStatus()).isEqualTo(ApprovalStatus.APPROVED);
        assertThat(approval.getApproverId()).isEqualTo(ASSIGNEE);
        assertThat(approval.getDecidedAt()).isNotNull();
        assertThat(approval.getRejectReason()).isNull();
    }

    // 반려하면 사유가 남는다
    @Test
    void reject_keepsReason_whenAssignee() {
        Approval approval = pending(ApprovalType.REPORT);

        approval.reject(ASSIGNEE, "수치 확인 필요");

        assertThat(approval.getStatus()).isEqualTo(ApprovalStatus.REJECTED);
        assertThat(approval.getRejectReason()).isEqualTo("수치 확인 필요");
    }

    // 수신자가 아닌 경영진이 처리하면 막고 상태는 그대로다
    @Test
    void approve_throwsNotAssignee_whenOtherExecutive() {
        Approval approval = pending(ApprovalType.CONTRACT_CHANGE);

        assertError(() -> approval.approve(OTHER_EXECUTIVE), ErrorCode.NOT_APPROVAL_ASSIGNEE);
        assertThat(approval.getStatus()).isEqualTo(ApprovalStatus.PENDING);
    }

    // 이미 승인한 결재는 다시 반려할 수 없다
    @Test
    void reject_throwsAlreadyDecided_whenApproved() {
        Approval approval = pending(ApprovalType.CONTRACT_CHANGE);
        approval.approve(ASSIGNEE);

        assertError(() -> approval.reject(ASSIGNEE, "다시 검토"), ErrorCode.APPROVAL_ALREADY_DECIDED);
        assertThat(approval.getStatus()).isEqualTo(ApprovalStatus.APPROVED);
    }

    // 월간 보고서 결재는 기각할 수 없다
    @Test
    void dismiss_throwsNotAllowed_whenReport() {
        Approval approval = pending(ApprovalType.REPORT);

        assertError(() -> approval.dismiss(ASSIGNEE, "진행 안 함"), ErrorCode.REPORT_DISMISS_NOT_ALLOWED);
        assertThat(approval.getStatus()).isEqualTo(ApprovalStatus.PENDING);
    }

    private Approval pending(ApprovalType type) {
        return Approval.submit(type, 10L, PM, ASSIGNEE);
    }

    private void assertError(ThrowingCallable call, ErrorCode expected) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(expected);
    }
}

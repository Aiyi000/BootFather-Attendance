package com.bootfather.module.attendance.service;

import com.bootfather.module.attendance.domain.Approval;
import org.springframework.stereotype.Component;

/** 钉钉钩子空实现（2d 换真实钉钉待办/工作通知实现）。 */
@Component
public class NoopDingTalkApprovalHook implements DingTalkApprovalHook {

    @Override
    public void notifyOnFlowStarted(Approval approval) {
    }

    @Override
    public void notifyOnTaskDone(Approval approval, String completedNodeCode) {
    }

    @Override
    public void notifyOnCancelled(Approval approval) {
    }
}

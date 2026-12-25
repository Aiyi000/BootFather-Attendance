package com.bootfather.module.attendance.service;

import com.bootfather.core.auth.model.AuthSubject;
import com.bootfather.core.auth.satoken.AuthContextHelper;
import com.bootfather.core.auth.seam.IdentityDirectorySeam;
import com.bootfather.module.attendance.domain.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 操作日志（移植代码口径）：落平台不可篡改审计表 bf_iam_audit_log，
 * 与 @OperationLog 注解审计同表。无登录上下文（定时任务/监听器）时 operator 为空，
 * 绝不因记日志失败影响业务（原系统口径：日志失败只记 warn）。
 */
@Service
public class OperationLogService {

    private static final Logger log = LoggerFactory.getLogger(OperationLogService.class);

    private final IdentityDirectorySeam identityDirectory;

    public OperationLogService(IdentityDirectorySeam identityDirectory) {
        this.identityDirectory = identityDirectory;
    }

    public void log(String module, String action, String targetType, String targetId,
                    String detail, String deptName) {
        AuthSubject subject = AuthContextHelper.currentSubject().orElse(null);
        write(subject == null ? null : subject.userId(),
                subject == null ? "" : subject.displayName(), module, action, detail);
    }

    public void logAs(User operator, String module, String action, String targetType, String targetId,
                      String detail, String deptName) {
        write(operator == null ? null : operator.getId(),
                operator == null ? "" : operator.getDisplayName(), module, action, detail);
    }

    private void write(Long operatorId, String operatorName, String module, String action, String detail) {
        try {
            identityDirectory.recordOperationAudit(new IdentityDirectorySeam.OperationAuditEvent(
                    0L, operatorId, operatorName == null ? "" : operatorName,
                    truncate(module, 64), truncate(action, 64), "INTERNAL", "", "", true, 0L,
                    truncate(detail, 512)));
        } catch (Exception e) {
            log.warn("操作日志写入失败（不影响业务）：{} {}", module, action, e);
        }
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}

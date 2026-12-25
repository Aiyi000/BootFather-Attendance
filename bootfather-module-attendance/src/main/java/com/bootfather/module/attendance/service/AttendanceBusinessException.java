package com.bootfather.module.attendance.service;

import com.bootfather.core.framework.api.StandardErrorCode;
import com.bootfather.core.framework.exception.BootFatherException;

/**
 * 考勤业务校验异常（对应原系统 IllegalStateException -&gt; HTTP 400 语义）。
 * 平台全局异常处理对 IllegalStateException 按系统异常处理，故移植代码统一抛本类，
 * 错误文案与原系统逐字一致。
 */
public class AttendanceBusinessException extends BootFatherException {

    public AttendanceBusinessException(String message) {
        super(StandardErrorCode.BAD_REQUEST, message);
    }

    public AttendanceBusinessException(String message, Throwable cause) {
        super(StandardErrorCode.BAD_REQUEST, message);
        initCause(cause);
    }
}

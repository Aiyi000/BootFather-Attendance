package com.bootfather.module.attendance.service;

import com.bootfather.core.framework.api.StandardErrorCode;
import com.bootfather.core.framework.exception.BootFatherException;

/** 无权操作异常（对应原系统 ForbiddenException -&gt; HTTP 403 语义）。 */
public class ForbiddenException extends BootFatherException {

    public ForbiddenException(String message) {
        super(StandardErrorCode.AUTH_FORBIDDEN, message);
    }
}

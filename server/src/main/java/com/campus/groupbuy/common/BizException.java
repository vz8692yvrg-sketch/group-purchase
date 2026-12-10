package com.campus.groupbuy.common;

import lombok.Getter;

/**
 * 业务异常：由全局异常处理器统一转换为响应体，不向前端暴露堆栈
 */
@Getter
public class BizException extends RuntimeException {

    private final int code;

    public BizException(ResultCode rc) {
        super(rc.getMessage());
        this.code = rc.getCode();
    }

    public BizException(ResultCode rc, String message) {
        super(message);
        this.code = rc.getCode();
    }
}

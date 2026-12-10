package com.campus.groupbuy.common;

/**
 * 统一业务错误码
 */
public enum ResultCode {

    SUCCESS(0, "成功"),
    PARAM_ERROR(40001, "参数校验失败"),
    UNAUTHORIZED(40101, "未登录或令牌失效"),
    FORBIDDEN(40301, "越权访问"),
    NOT_FOUND(40401, "资源不存在"),
    ILLEGAL_STATE(40901, "状态跃迁非法"),
    DUPLICATE(40902, "重复提交"),
    TOO_MANY_REQUESTS(42901, "触发限流"),
    SYSTEM_ERROR(50000, "系统异常");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}

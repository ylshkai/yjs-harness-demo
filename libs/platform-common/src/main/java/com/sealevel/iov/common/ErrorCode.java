package com.sealevel.iov.common;

public enum ErrorCode {

    INVALID_PARAM("A0400", 400, "参数校验失败"),
    IDEMPOTENCY_KEY_REUSED("A0408", 409, "幂等键已用于不同请求"),
    IDEMPOTENCY_IN_PROGRESS("A0409", 409, "相同幂等键的请求正在处理中"),
    DOWNSTREAM_UNAVAILABLE("A0503", 503, "下游服务不可用"),
    INTERNAL_ERROR("A9999", 500, "系统内部错误"),

    VEHICLE_NOT_FOUND("V0404", 404, "车辆不存在"),
    VEHICLE_ALREADY_BOUND("V0409", 409, "车辆已绑定终端"),
    VEHICLE_NOT_BOUND("V0410", 409, "车辆未绑定终端"),
    VEHICLE_STATE_CONFLICT("V0411", 409, "车辆当前状态不允许该操作"),

    TERMINAL_NOT_FOUND("T0404", 404, "终端不存在"),
    TERMINAL_UNAVAILABLE("T0409", 409, "终端不可用或已被占用"),
    TERMINAL_BIND_CONFLICT("T0410", 409, "终端绑定信息不一致"),
    VEHICLE_ALREADY_EXISTS("V0408", 409, "车辆已存在且数据不一致");

    private final String code;
    private final int httpStatus;
    private final String defaultMessage;

    ErrorCode(String code, int httpStatus, String defaultMessage) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.defaultMessage = defaultMessage;
    }

    public String code() {
        return code;
    }

    public int httpStatus() {
        return httpStatus;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}

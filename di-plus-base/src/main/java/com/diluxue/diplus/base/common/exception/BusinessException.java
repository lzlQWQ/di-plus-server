package com.diluxue.diplus.base.common.exception;

import com.diluxue.diplus.base.common.code.ErrorCode;

/**
 * 业务逻辑异常；全局异常处理器会按异常携带的错误码生成统一响应。
 *
 * @author lzl
 * @date 2026-08-19
 */
public class BusinessException extends RuntimeException {

    /**
     * 业务错误码，用于将 Service 层业务失败转换为统一响应。
     */
    private final ErrorCode errorCode;

    /**
     * 可选业务附加响应数据，仅在需要向前端回传结构化业务明细（如最新报价）时设置。
     */
    private final Object data;

    public BusinessException() {
        this.errorCode = null;
        this.data = null;
    }

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMsg());
        this.errorCode = errorCode;
        this.data = null;
    }

    public BusinessException(String message) {
        super(message);
        this.errorCode = null;
        this.data = null;
    }

    /**
     * 使用指定错误码和业务提示创建异常。
     *
     * @param errorCode 统一错误码
     * @param message   覆盖错误码默认消息的业务提示，可为空
     */
    public BusinessException(ErrorCode errorCode, String message) {
        super(message == null ? errorCode.getMsg() : message);
        this.errorCode = errorCode;
        this.data = null;
    }

    /**
     * 使用指定错误码、业务提示和可选附加数据创建异常。
     *
     * 执行流程：步骤一 -> 若业务提示为空则沿用错误码默认文案初始化父类消息 ->
     * 步骤二 -> 保存错误码与附加业务数据供全局异常处理器透传。
     *
     * @param errorCode 统一错误码
     * @param message   覆盖错误码默认消息的业务提示，可为空
     * @param data      需要随失败响应返回的结构化业务数据，可为空
     */
    public BusinessException(ErrorCode errorCode, String message, Object data) {
        super(message == null ? errorCode.getMsg() : message);
        this.errorCode = errorCode;
        this.data = data;
    }

    public BusinessException(String message, Throwable cause) {
        super(message, cause);
        this.errorCode = null;
        this.data = null;
    }

    public BusinessException(Throwable cause) {
        super(cause);
        this.errorCode = null;
        this.data = null;
    }

    public BusinessException(String message, Throwable cause, boolean enableSuppression, boolean writableStackTrace) {
        super(message, cause, enableSuppression, writableStackTrace);
        this.errorCode = null;
        this.data = null;
    }

    /**
     * 返回业务错误码。
     *
     * @return 业务错误码；未指定时返回 {@code null}
     */
    public ErrorCode getErrorCode() {
        return errorCode;
    }

    /**
     * 返回业务异常携带的可选结构化数据。
     *
     * 执行流程：步骤一 -> 直接返回构造时保存的附加数据对象引用。
     *
     * @return 附加业务数据；未设置时返回 {@code null}
     */
    public Object getData() {
        return data;
    }
}

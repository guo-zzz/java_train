package edu.csu.campusloop.common;

public class BizException extends RuntimeException {
    private final ResultCode resultCode;
    private final Object detail;

    public BizException(ResultCode resultCode) {
        this(resultCode, resultCode.message(), null);
    }

    public BizException(ResultCode resultCode, String message) {
        this(resultCode, message, null);
    }

    public BizException(ResultCode resultCode, Object detail) {
        this(resultCode, resultCode.message(), detail);
    }

    private BizException(ResultCode resultCode, String message, Object detail) {
        super(message);
        this.resultCode = resultCode;
        this.detail = detail;
    }

    public ResultCode resultCode() {
        return resultCode;
    }

    public Object detail() {
        return detail;
    }

    public static void isTrue(boolean condition, ResultCode resultCode) {
        if (!condition) {
            throw new BizException(resultCode);
        }
    }
}

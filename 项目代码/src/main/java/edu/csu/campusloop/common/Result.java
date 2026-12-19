package edu.csu.campusloop.common;

public record Result<T>(int code, String msg, T data) {
    public static <T> Result<T> ok(T data) {
        return new Result<>(ResultCode.SUCCESS.code(), ResultCode.SUCCESS.message(), data);
    }

    public static <T> Result<T> fail(ResultCode resultCode) {
        return failWithDetail(resultCode, null);
    }

    public static <T> Result<T> failWithDetail(ResultCode resultCode, T detail) {
        return new Result<>(resultCode.code(), resultCode.message(), detail);
    }

    public boolean successful() {
        return code == ResultCode.SUCCESS.code();
    }
}

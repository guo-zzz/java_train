package edu.csu.campusloop.common;

import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BizException.class)
    public ResponseEntity<Result<Object>> business(BizException error) {
        return json(new Result<>(error.resultCode().code(), error.getMessage(), error.detail()));
    }

    @ExceptionHandler(BindException.class)
    public ResponseEntity<Result<Void>> invalidField(BindException error) {
        var fieldError = error.getBindingResult().getFieldError();
        if (fieldError == null || fieldError.isBindingFailure()) {
            return json(Result.fail(ResultCode.PARAM_ERROR));
        }
        return json(new Result<>(ResultCode.PARAM_ERROR.code(), fieldError.getField() + " 参数不符合要求", null));
    }

    @ExceptionHandler({ConstraintViolationException.class, HandlerMethodValidationException.class,
            ServletRequestBindingException.class, HttpMessageNotReadableException.class,
            TypeMismatchException.class, MissingServletRequestPartException.class})
    public ResponseEntity<Result<Void>> invalidRequest() {
        return json(Result.fail(ResultCode.PARAM_ERROR));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Result<Void>> uploadLimit() {
        return json(Result.fail(ResultCode.INVALID_IMAGE));
    }

    /** 请求方法或内容类型写错属于调用方参数问题，返回 1001，不落 3001 服务端错误与 ERROR 日志。 */
    @ExceptionHandler({HttpRequestMethodNotSupportedException.class, HttpMediaTypeNotSupportedException.class})
    public ResponseEntity<Result<Void>> unsupportedRequest() {
        return json(Result.fail(ResultCode.PARAM_ERROR));
    }

    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<Result<Void>> duplicate() {
        return json(Result.fail(ResultCode.DUPLICATE));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Result<Void>> missing() {
        return json(Result.fail(ResultCode.NOT_FOUND));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> unknown(Exception failure) {
        LOG.error("Request {} failed: {} {}", MDC.get("requestId"), failure.getClass().getName(),
                failure.getStackTrace().length == 0 ? "" : failure.getStackTrace()[0]);
        return json(Result.fail(ResultCode.SYSTEM_ERROR));
    }
    private static <T> ResponseEntity<Result<T>> json(Result<T> body) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(body);
    }
}

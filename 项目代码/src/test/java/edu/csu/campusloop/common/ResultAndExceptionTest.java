package edu.csu.campusloop.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;

/** 04-03 公共组件：统一返回、分页与全局异常映射的纯单元测试。 */
class ResultAndExceptionTest {
    @Test
    void resultFactoriesCarryCodeMessageAndData() {
        Result<String> ok = Result.ok("data");
        assertEquals(0, ok.code());
        assertEquals("data", ok.data());
        assertTrue(ok.successful());

        Result<String> failed = Result.fail(ResultCode.PARAM_ERROR);
        assertEquals(1001, failed.code());
        assertEquals(ResultCode.PARAM_ERROR.message(), failed.msg());
        assertFalse(failed.successful());

        Result<String> detailed = Result.failWithDetail(ResultCode.DEPENDENCY_DOWN, "detail");
        assertEquals(3002, detailed.code());
        assertEquals("detail", detailed.data());
    }

    @Test
    void pageDefensivelyCopiesRowsAndReportsZeroPages() {
        List<String> rows = new ArrayList<>(List.of("a"));
        Page<String> page = new Page<>(1, rows, 0, 1, 12);
        rows.add("b");
        assertEquals(List.of("a"), page.list());
        assertThrows(UnsupportedOperationException.class, () -> page.list().add("c"));
        Page<String> empty = new Page<>(0, List.of(), 0, 1, 12);
        assertEquals(0, empty.pages());
        assertEquals(0L, empty.total());
    }

    @Test
    void bizExceptionKeepsCodeAndMessage() {
        BizException custom = new BizException(ResultCode.DEPENDENCY_DOWN, "待联调");
        assertEquals(ResultCode.DEPENDENCY_DOWN, custom.resultCode());
        assertEquals("待联调", custom.getMessage());

        BizException thrown = assertThrows(BizException.class,
                () -> BizException.isTrue(false, ResultCode.NOT_FOUND));
        assertEquals(1006, thrown.resultCode().code());
        assertEquals(ResultCode.NOT_FOUND.message(), thrown.getMessage());
    }

    @Test
    void businessExceptionKeepsBusinessCode() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        var response = handler.business(new BizException(ResultCode.ITEM_LIMIT, "额度已满"));
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals(2003, response.getBody().code());
        assertEquals("额度已满", response.getBody().msg());
    }

    @Test
    void fieldErrorReturnsFieldSpecificParamMessage() {
        BeanPropertyBindingResult binding = new BeanPropertyBindingResult(new Object(), "input");
        binding.addError(new FieldError("input", "phone", "bad"));
        var body = new GlobalExceptionHandler().invalidField(new BindException(binding)).getBody();
        assertNotNull(body);
        assertEquals(1001, body.code());
        assertEquals("phone 参数不符合要求", body.msg());
    }

    @Test
    void bindingFailureFallsBackToGenericParamMessage() {
        BeanPropertyBindingResult binding = new BeanPropertyBindingResult(new Object(), "input");
        binding.addError(new FieldError("input", "page", "abc", true,
                new String[]{"typeMismatch"}, null, "类型不正确"));
        var body = new GlobalExceptionHandler().invalidField(new BindException(binding)).getBody();
        assertNotNull(body);
        assertEquals(1001, body.code());
        assertEquals(ResultCode.PARAM_ERROR.message(), body.msg());
    }

    @Test
    void protocolExceptionsMapToDocumentedCodes() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        assertEquals(1001, handler.invalidRequest().getBody().code());
        assertEquals(1001, handler.unsupportedRequest().getBody().code());
        assertEquals(2001, handler.uploadLimit().getBody().code());
        assertEquals(1007, handler.duplicate().getBody().code());
        assertEquals(1006, handler.missing().getBody().code());
    }
}

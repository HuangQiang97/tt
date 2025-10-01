package tiktoc.common.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;
import tiktoc.common.dto.common.CommonResult;

/**
 * 全局异常处理
 *
 * @author huangqiang
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    @ResponseBody
    @ExceptionHandler(value = ApiException.class)
    public CommonResult<Void> handle(ApiException e) {
        return CommonResult.failed(HttpStatus.INTERNAL_SERVER_ERROR, e.getResultCode());
    }
}

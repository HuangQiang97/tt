package tiktoc.common.exception;

import lombok.Getter;
import tiktoc.common.constant.ResultCode;

/**
 * 自定义API异常
 *
 * @author huangqiang
 */
@Getter
public class ApiException extends RuntimeException {
    private final ResultCode resultCode;

    public ApiException(ResultCode resultCode) {
        super(resultCode.message);
        this.resultCode = resultCode;
    }

}

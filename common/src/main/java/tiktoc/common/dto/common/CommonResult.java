package tiktoc.common.dto.common;

import cn.hutool.json.JSONUtil;
import lombok.Getter;
import lombok.Setter;
import org.springframework.http.HttpStatus;
import tiktoc.common.constant.ResultCode;

/**
 * 通用返回对象
 *
 * @author huangqiang
 */
@Setter
@Getter
public class CommonResult<T> {
    private final HttpStatus httpStatus;
    private final Long code;
    private final String message;
    private final T data;

    protected CommonResult(HttpStatus httpStatus, Long code, String message, T data) {
        this.httpStatus = httpStatus;
        this.code = code;
        this.message = message;
        this.data = data;
    }


    /**
     * 成功返回结果
     *
     * @param data 获取的数据
     */
    public static <T> CommonResult<T> success(T data) {
        return new CommonResult<>(HttpStatus.OK, 0L, "ok", data);
    }

    /**
     * 成功返回结果
     */
    public static <T> CommonResult<T> success() {
        return new CommonResult<>(HttpStatus.OK, 0L, "ok", null);
    }

    /**
     * 失败返回结果
     */
    public static <T> CommonResult<T> failed(HttpStatus httpStatus, ResultCode resultCode) {
        return new CommonResult<>(httpStatus, resultCode.code, resultCode.message, null);
    }

    /**
     * 失败返回结果
     */
    public static <T> CommonResult<T> validateFailed(ResultCode resultCode) {
        return new CommonResult<>(HttpStatus.BAD_REQUEST, resultCode.code, resultCode.message, null);
    }


    /**
     * 未登录返回结果
     */
    public static <T> CommonResult<T> unauthorized() {
        return failed(HttpStatus.UNAUTHORIZED, ResultCode.UNAUTHORIZED);
    }

    /**
     * 未授权返回结果
     */
    public static <T> CommonResult<T> forbidden() {
        return failed(HttpStatus.FORBIDDEN, ResultCode.FORBIDDEN);

    }

    @Override
    public String toString() {
        return JSONUtil.toJsonStr(this);
    }
}

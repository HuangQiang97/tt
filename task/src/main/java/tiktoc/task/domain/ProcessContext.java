package tiktoc.task.domain;

import io.micrometer.core.instrument.Timer;
import lombok.Data;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 处理上下文基类，提供子上下文注册和参数传递功能
 *
 * @author huangqiang 2025/4/18 下午10:24
 * @version 1.0
 * @since 1.0
 */
@Data
public abstract class ProcessContext {
    // 子上下文
    protected Map<String, ProcessContext> childContextMap;
    // 父上下文
    protected ProcessContext parentContext;
    // 当前层级上下文参数
    protected Map<String, String> parameterMap;
    // 耗时计数器对象
    protected Timer.Sample sample;

    protected ProcessContext() {
        this.childContextMap = new ConcurrentHashMap<>();
        this.parameterMap = new ConcurrentHashMap<>();
    }

    public void registerChildContext(String contextKey, ProcessContext contextValue) {
        childContextMap.put(contextKey, contextValue);
    }

    public String getParameter(String key) {
        if (parameterMap.containsKey(key)) {
            return parameterMap.get(key);
        }
        if (parentContext != null) {
            return parentContext.getParameter(key);
        }
        return null;
    }

    public void setParameter(String key, String value) {
        parameterMap.put(key, value);
    }
}
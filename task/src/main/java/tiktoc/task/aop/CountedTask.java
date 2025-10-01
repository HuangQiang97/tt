package tiktoc.task.aop;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 统计被注解方法的执行次数和成功/失败状态。
 * 当方法正常返回时，视为success；当方法抛出任何异常时，视为failure。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface CountedTask {

    /**
     * 指标的名称
     */
    String value();

    /**
     * 指标的描述信息
     */
    String description() default "";
}
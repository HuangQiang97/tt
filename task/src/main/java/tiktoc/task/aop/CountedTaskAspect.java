package tiktoc.task.aop;

import io.micrometer.core.instrument.MeterRegistry;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 失败率统计注解切面
 */
@Aspect
@Component
public class CountedTaskAspect {

    private final MeterRegistry meterRegistry;

    @Autowired
    public CountedTaskAspect(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    /**
     * 匹配所有被 @CountedTask 注解的方法。
     */
    @Pointcut("@annotation(countedTask)")
    public void countedTaskPointcut(CountedTask countedTask) {
    }

    /**
     * Around Advice
     * http://localhost:19980/actuator/metrics/处查看
     *
     * @throws Throwable 抛出Throwable，确保原始异常能被上层调用者捕获
     */
    @Around(value = "countedTaskPointcut(countedTask)", argNames = "pjp,countedTask")
    public Object measureAndCount(ProceedingJoinPoint pjp, CountedTask countedTask) throws Throwable {
        // 计数指标名
        String metricName = countedTask.value();
        String status = "success";
        String reason = "none";
        try {
            return pjp.proceed();
        } catch (Throwable throwable) {
            status = "failure";
            reason = throwable.getMessage();
            throw throwable;
        } finally {
            meterRegistry.counter(
                    metricName,
                    "status", status, "reason", reason
            ).increment();
        }
    }
}
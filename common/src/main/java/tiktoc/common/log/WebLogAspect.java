package tiktoc.common.log;

import cn.hutool.core.text.CharSequenceUtil;
import cn.hutool.core.util.URLUtil;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.util.Strings;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.Signature;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 统一日志处理切面
 *
 * @author huangqiang
 */
@Aspect
@Component
@Order(1)
@Slf4j
public class WebLogAspect {

    @Pointcut("execution(public * tiktoc.*.controller.*.*(..))")
    public void webLog() {
        // This pointcut captures all public methods in controllers under the tiktoc
        // package.
    }


    @Around("webLog()")
    public Object doAround(ProceedingJoinPoint joinPoint) throws Throwable {
        long startTime = System.currentTimeMillis();
        // 获取当前请求对象
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            throw new IllegalAccessError("null request attributes for {}" + joinPoint.getSignature());
        }
        HttpServletRequest request = attributes.getRequest();
        // 记录请求信息
        WebLog webLog = new WebLog();
        Object result = joinPoint.proceed();
        Signature signature = joinPoint.getSignature();
        MethodSignature methodSignature = (MethodSignature) signature;
        Method method = methodSignature.getMethod();
        if (method.isAnnotationPresent(Operation.class)) {
            Operation log = method.getAnnotation(Operation.class);
            webLog.setDescription(log.summary());
        }
        long endTime = System.currentTimeMillis();
        String urlStr = request.getRequestURL().toString();
        webLog.setBasePath(CharSequenceUtil.removeSuffix(urlStr, URLUtil.url(urlStr).getPath()));
        webLog.setIp(request.getRemoteUser());
        webLog.setMethod(request.getMethod());
        webLog.setParameter(getParameter(method, joinPoint.getArgs()));
        webLog.setResult(result);
        webLog.setSpendTime((int) (endTime - startTime));
        webLog.setStartTime(startTime);
        webLog.setUri(request.getRequestURI());
        webLog.setUrl(request.getRequestURL().toString());

        return result;
    }

    /**
     * 根据方法和传入的参数获取请求参数
     */
    private Object getParameter(Method method, Object[] args) {
        List<Object> argList = new ArrayList<>();
        Parameter[] parameters = method.getParameters();
        Map<String, Object> paramMap = new HashMap<>();

        for (int i = 0; i < parameters.length; i++) {
            Parameter parameter = parameters[i];
            Object value = args[i];

            boolean handled = handleAnnotation(parameter, value, argList);
            if (!handled) {
                handled = handleAnnotation(parameter, value, RequestParam.class, paramMap);
            }
            if (!handled) {
                handleAnnotation(parameter, value, PathVariable.class, paramMap);
            }
        }

        argList.add(paramMap);

        return argList.size() == 1 ? argList.getFirst() : argList;
    }

    private boolean handleAnnotation(Parameter parameter, Object value, List<Object> argList) {
        if (parameter.isAnnotationPresent(RequestBody.class)) {
            argList.add(value);
            return true;
        }
        return false;
    }

    private boolean handleAnnotation(Parameter parameter, Object value, Class<? extends Annotation> annotationClass,
                                     Map<String, Object> paramMap) {
        if (parameter.isAnnotationPresent(annotationClass)) {
            String key = getKey(parameter, annotationClass);
            paramMap.put(key, value);
            return true;
        }
        return false;
    }

    private String getKey(Parameter parameter, Class<?> annotationClass) {
        String key = parameter.getName();
        if (annotationClass.equals(RequestParam.class)) {
            RequestParam requestParam = parameter.getAnnotation(RequestParam.class);
            if (!Strings.isBlank(requestParam.value())) {
                key = requestParam.value();
            }
        } else if (annotationClass.equals(PathVariable.class)) {
            PathVariable pathVariable = parameter.getAnnotation(PathVariable.class);
            if (!Strings.isBlank(pathVariable.value())) {
                key = pathVariable.value();
            }
        }
        return key;
    }
}

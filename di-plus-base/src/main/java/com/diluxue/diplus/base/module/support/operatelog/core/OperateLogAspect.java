package com.diluxue.diplus.base.module.support.operatelog.core;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.Signature;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.HandlerMapping;

import java.lang.reflect.Method;

/**
 * 操作日志业务语义增强切面。
 *
 * <p>全部已认证接口由统一 HTTP 审计过滤器采集；本切面只把既有 {@link OperateLog}、
 * Swagger 模块和操作说明补充到请求状态，不创建线程池、不直接写库，因此不会重复落日志。</p>
 */
@Aspect
public abstract class OperateLogAspect {

    private static final String POINT_CUT = "@within(com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog) || "
            + "@annotation(com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog)";

    /** 保留既有配置扩展点，兼容管理端配置类。 */
    public abstract OperateLogConfig getOperateLogConfig();

    /** 声明操作日志注解切点。 */
    @Pointcut(POINT_CUT)
    public void logPointCut() {
    }

    /** 接口正常返回后补充业务语义。 */
    @AfterReturning(pointcut = "logPointCut()")
    public void doAfterReturning(JoinPoint joinPoint) {
        enrich(joinPoint);
    }

    /** 接口抛出异常后仍补充业务语义。 */
    @AfterThrowing(value = "logPointCut()")
    public void doAfterThrowing(JoinPoint joinPoint) {
        enrich(joinPoint);
    }

    private void enrich(JoinPoint joinPoint) {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return;
        }
        Object value = attributes.getRequest().getAttribute(AuditRequestState.ATTRIBUTE);
        if (!(value instanceof AuditRequestState state)) {
            return;
        }
        Method method = method(joinPoint);
        if (method == null) {
            return;
        }
        Tag tag = AnnotationUtils.findAnnotation(method.getDeclaringClass(), Tag.class);
        Operation operation = AnnotationUtils.findAnnotation(method, Operation.class);
        String routePath = attributes.getRequest().getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE) instanceof String route
                ? route : null;
        String handler = method.getDeclaringClass().getName() + "." + method.getName();
        state.setHandler(routePath, handler, tag == null ? null : tag.name(), operation == null ? null : operation.summary());
    }

    private Method method(JoinPoint joinPoint) {
        Signature signature = joinPoint.getSignature();
        return signature instanceof MethodSignature methodSignature ? methodSignature.getMethod() : null;
    }
}

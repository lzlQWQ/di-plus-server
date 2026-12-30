package com.diluxue.diplus.base.module.support.repeatsubmit;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.base.module.support.repeatsubmit.ticket.AbstractRepeatSubmitTicket;
import com.diluxue.diplus.base.module.support.repeatsubmit.ticket.AbstractRepeatSubmitTicket.Attempt;
import org.apache.commons.lang3.StringUtils;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;

/**
 * 重复提交 aop切口 <br>
 * -------------------------<br>
 * 着重说明：<br>
 * 注解属性 intervalMilliSecond 是指 一段时间内只允许有一次请求；<br>
 * intervalMilliSecond = 0: 表示只有上个请求执行完以后才可以执行<br>
 * intervalMilliSecond > 0: 表示指定时间内只才能执行，特别提醒<br>
 * ------------------------<br>
 * 特殊说明 intervalMilliSecond > 0 <br>
 * 若假设 方法执行时间为 100ms，若 intervalMilliSecond = 50，则 同一时间内可能会有2个请求同时在执行！<br>
 * 若假设 方法执行时间为 100ms，若 intervalMilliSecond = 200，则 同一时间内只能有1请求执行，且执行完后100ms，才会执行下一次请求<br>
 *
 * @author lzl
 * @date 2026-08-19
 */
@Aspect
@Slf4j
public class RepeatSubmitAspect {

    private final AbstractRepeatSubmitTicket repeatSubmitTicket;

    /**
     * 获取凭证信息
     */
    public RepeatSubmitAspect(AbstractRepeatSubmitTicket repeatSubmitTicket) {
        this.repeatSubmitTicket = repeatSubmitTicket;
    }

    /**
     * 读取请求及显式声明的单条修改目标 -> 尝试占位 -> 占位成功后执行入口并按间隔策略释放。
     * 无请求上下文或空凭证时直接执行，占位失败时返回重复提交提示。
     *
     * @param point 已完成参数绑定和入口校验的控制器调用
     * @return 原接口结果或重复提交响应
     * @throws Throwable 业务执行失败时由统一异常链处理
     */
    @Around("@annotation(com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit)")
    public Object around(ProceedingJoinPoint point) throws Throwable {
        // 非 HTTP 调用没有网页或开放平台身份。
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            // 保留不经过请求切面的原调用行为。
            return point.proceed();
        }

        // 仅读取已完成绑定的单个目标，禁止通过同名属性、原始报文或请求头改变防重范围。
        Object[] arguments = point.getArgs();
        // 批量操作、普通表单和未标明单记录范围的请求维持原路径级判断。
        Long targetId = arguments.length == 1 && arguments[0] instanceof RepeatSubmit.SingleRecord record
                ? record.getId() : null;
        // 读取当前请求，统一按可信身份决定最终键。
        HttpServletRequest request = attributes.getRequest();
        // 占位和释放必须使用同一个键，避免业务执行期间参数发生变化。
        String ticket = this.repeatSubmitTicket.generateTicket(request, targetId);
        // 未绑定登录用户时沿用空凭证分支。
        if (StringUtils.isEmpty(ticket)) {
            // 继续由接口自己的认证和权限规则处理。
            return point.proceed();
        }

        // 从实际命中的方法获取原有防重间隔。
        Method method = ((MethodSignature) point.getSignature()).getMethod();
        // 读取该入口的声明，保留按方法配置的窗口。
        RepeatSubmit annotation = method.getAnnotation(RepeatSubmit.class);
        // 零毫秒仅拦截在途提交，正数使用原有定时过期策略。
        long intervalMilliSecond = annotation.intervalMilliSecond();

        // 只让成功占位的请求进入业务方法。
        Attempt attempt = this.repeatSubmitTicket.tryLock(ticket, System.currentTimeMillis(), intervalMilliSecond);
        if (attempt == null) {
            // 重复请求不能释放首个请求持有的凭证。
            return ResponseDTO.error(UserErrorCode.REPEAT_SUBMIT);
        }

        try {
            // 占位后执行原有业务校验及事务。
            return point.proceed();
        } catch (Throwable throwable) {
            // 沿用异常传播和清理路径，不记录防重键和提交内容。
            log.error(throwable.getMessage(), throwable);
            throw throwable;
        } finally {
            // 成功和失败都仅释放本次持有的在途凭证，不能误删过期后其他请求的占位。
            this.repeatSubmitTicket.unLock(attempt);
        }
    }

}

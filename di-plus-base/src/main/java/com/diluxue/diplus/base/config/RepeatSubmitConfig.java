package com.diluxue.diplus.base.config;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import com.diluxue.diplus.base.common.constant.StringConst;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.constant.RedisKeyConst;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import com.diluxue.diplus.base.module.support.repeatsubmit.RepeatSubmitAspect;
import com.diluxue.diplus.base.module.support.repeatsubmit.ticket.RepeatSubmitRedisTicket;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.RedisTemplate;

/**
 * 重复提交配置
 *
 * @author lzl
 * @date 2026-08-19
 */
@Configuration
public class RepeatSubmitConfig {

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Resource
    private RedisService redisService;

    @Bean
    public RepeatSubmitAspect repeatSubmitAspect() {
        RepeatSubmitRedisTicket ticket = new RepeatSubmitRedisTicket(redisTemplate, this::ticket);
        return new RepeatSubmitAspect(ticket);
    }

    /**
     * 获取指明某个用户的防重复提交凭证 key。
     * 执行流程：获取当前请求用户 ID -> 未登录时返回空串，表示不启用防重复提交 ->
     * 已登录时按 repeat-submit 前缀统一包装用户 ID 与请求路径，返回凭证 key。
     *
     * @param request 当前 HTTP 请求
     * @return 带统一前缀的防重复提交凭证 key；未登录时返回空串
     */
    private String ticket(HttpServletRequest request) {
        Long userId = RequestUtil.getRequestUserId();
        if (null == userId) {
            return StringConst.EMPTY;
        }
        // 按统一前缀规则生成防重复提交凭证 key：{项目名}:{环境}:repeat-submit:{userId}:{servletPath}
        return redisService.generateRedisKey(RedisKeyConst.Support.REPEAT_SUBMIT, userId + ":" + request.getServletPath());
    }
}

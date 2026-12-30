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
import org.springframework.http.HttpMethod;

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
     * 已认证的开放平台请求使用专属账号与请求号 -> 网页默认使用用户与路径，
     * 仅显式声明单条修改的 PUT 追加已绑定主键 -> 由统一 Redis 服务补齐前缀。
     *
     * @param request 当前 HTTP 请求
     * @param targetId 显式选择单记录防重的请求主键，缺失或无效时沿用路径级防重
     * @return 带统一前缀的防重复提交凭证 key；未登录时返回空串
     */
    private String ticket(HttpServletRequest request, Long targetId) {
        // 使用已认证的操作者作为隔离边界，未登录时保留原处理方式。
        Long userId = RequestUtil.getRequestUserId();
        if (null == userId) {
            return StringConst.EMPTY;
        }
        // 应用可能同时提交多张单据。身份来自已完成鉴权和数据库占号的网关，不能仅凭客户端请求头切换。
        Long account = RequestUtil.getOpenAccount();
        if (account != null) {
            // 委托办理也按来源账号和已占用的请求号防重，不使用员工或目标主键。
            return redisService.generateRedisKey(RedisKeyConst.Support.REPEAT_SUBMIT,
                    "api:" + account + ":" + request.getHeader("X-Request-Id"));
        }
        // 普通表单、批量动作和缺少有效主键的请求仍在整条路径内互斥。
        String scope = userId + RedisKeyConst.SEPARATOR + request.getServletPath();
        // 同一操作者允许并行保存不同目标，修改同一条记录的不同字段仍算重复提交。
        if (targetId != null && targetId > 0 && HttpMethod.PUT.matches(request.getMethod())) {
            scope += RedisKeyConst.SEPARATOR + targetId;
        }
        // 身份和目标仅决定业务后缀，项目及环境前缀仍由统一规则生成。
        return redisService.generateRedisKey(RedisKeyConst.Support.REPEAT_SUBMIT, scope);
    }
}

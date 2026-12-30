package com.diluxue.diplus.boot.module.system.user;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.config.RepeatSubmitConfig;
import com.diluxue.diplus.base.constant.RedisKeyConst;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import com.diluxue.diplus.boot.module.system.user.controller.admin.UserController;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserIdDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserUpdateDTO;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 使用真实员工控制器和防重切面，在首个保存尚未返回时嵌套调用，确定性验证在途互斥范围。
 *
 * @author DiPlus
 * @since 2026/12/30
 */
class UserUpdateRepeatSubmitTest {

    /** 在途请求异常中止后由 Redis 兜底释放的秒数。 */
    private static final long EXPECTED_IN_FLIGHT_TTL_SECONDS = 60L;

    /** 记录交给统一 Redis 键生成器的业务后缀和当前持有标识。 */
    private final Map<String, String> inFlight = new HashMap<>();

    /** 只模拟释放阶段的连接异常，初始占位仍成功。 */
    private boolean releaseUnavailable;

    /** 使用业务替身控制首个请求返回时机。 */
    private final UserService service = mock(UserService.class);

    /** 在同一个登录身份下模拟相同和不同的员工修改。 */
    private final MockHttpServletRequest request = new MockHttpServletRequest("PUT", "/admin/user");

    /** 挂载实际配置的防重切面。 */
    private UserController controller;

    /**
     * 绑定网页身份 -> 用集合模拟 Redis 原子占位及删除 -> 代理实际员工控制器。
     */
    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        // 绑定已认证的管理员和普通网页请求。
        RequestUser admin = mock(RequestUser.class);
        when(admin.getUserId()).thenReturn(101L);
        RequestUtil.setRequestUser(admin);
        request.setServletPath("/admin/user");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        // 只处理统一防重前缀，保留实际生成的业务后缀用于断言。
        RedisService redis = mock(RedisService.class);
        when(redis.generateRedisKey(eq(RedisKeyConst.Support.REPEAT_SUBMIT), anyString()))
                .thenAnswer(call -> call.getArgument(1, String.class));
        // 使用和生产相同的在途过期参数模拟占位，避免依赖真实时钟和外部 Redis。
        RedisTemplate<String, Object> template = mock(RedisTemplate.class);
        // 只模拟在途标记需要的写入操作。
        ValueOperations<String, Object> values = mock(ValueOperations.class);
        when(template.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(anyString(), anyString(), eq(EXPECTED_IN_FLIGHT_TTL_SECONDS), eq(TimeUnit.SECONDS)))
                .thenAnswer(call -> inFlight.putIfAbsent(call.getArgument(0, String.class),
                        call.getArgument(1, String.class)) == null);
        // 释放时只移除持有者的业务后缀，便于检查其他请求的锁仍在。
        when(template.execute(any(RedisScript.class), anyList(), anyString())).thenAnswer(call -> {
            // 连接中断时无法主动释放，保留原占位供过期兜底。
            if (releaseUnavailable) {
                throw new RedisConnectionFailureException("模拟释放阶段连接中断");
            }
            // 正常连接按键和持有标识同时匹配才删除。
            return inFlight.remove(call.getArgument(1, List.class).getFirst(), call.getArgument(2, String.class)) ? 1L : 0L;
        });

        // 使用实际配置生成票据，避免测试重写防重范围选择规则。
        RepeatSubmitConfig config = new RepeatSubmitConfig();
        ReflectionTestUtils.setField(config, "redisService", redis);
        ReflectionTestUtils.setField(config, "redisTemplate", template);
        // 保留控制器原注解和请求类型，仅替换需要访问数据库的服务。
        UserController target = new UserController();
        ReflectionTestUtils.setField(target, "userService", service);
        // 让嵌套请求也经过与入口相同的防重切面。
        AspectJProxyFactory factory = new AspectJProxyFactory(target);
        factory.addAspect(config.repeatSubmitAspect());
        controller = factory.getProxy();
    }

    /** 释放请求身份和 HTTP 上下文，避免污染下一用例。 */
    @AfterEach
    void clearRequest() {
        // 清除操作者与线程绑定的 HTTP 请求。
        RequestUtil.remove();
        RequestContextHolder.resetRequestAttributes();
    }

    /** 员工甲占位 -> 员工乙可以进入 -> 换请求号及姓名重复提交甲仍被拒绝 -> 返回后允许再保存。 */
    @Test
    void allowDifferentEmployeesWhileBlockingTheSameEmployee() {
        // 相邻大整数主键不能因数字精度或显示信息而合并。
        UserUpdateDTO first = new UserUpdateDTO();
        first.setId(9007199254740992L);
        // 第二位员工与第一位员工主键仅相差一。
        UserUpdateDTO second = new UserUpdateDTO();
        second.setId(9007199254740993L);
        // 独立请求只复用目标主键，避免误按对象或整份报文判重。
        UserUpdateDTO repeated = new UserUpdateDTO();
        repeated.setId(first.getId());
        repeated.setRealName("员工甲修订");
        // 在第二人进入时核对两把锁同时存在。
        when(service.updateUser(same(second))).thenAnswer(call -> {
            assertEquals(Set.of("101:/admin/user:9007199254740992", "101:/admin/user:9007199254740993"), inFlight.keySet());
            return "ok";
        });
        // 首人尚未返回时发起另一个独立保存，再修改同一人的另一字段。
        when(service.updateUser(same(first))).thenAnswer(call -> {
            assertTrue(controller.update(second).getOk());
            // 正常网页自行附带请求号不能绕过对同一员工的防重。
            request.addHeader("X-Request-Id", "web-retry");
            assertEquals(UserErrorCode.REPEAT_SUBMIT.getCode(), controller.update(repeated).getCode());
            assertEquals(Set.of("101:/admin/user:9007199254740992"), inFlight.keySet());
            return "ok";
        });
        // 重复请求未触达业务，原请求返回后立即允许再次保存。
        assertTrue(controller.update(first).getOk());
        verify(service).updateUser(same(second));
        verify(service, never()).updateUser(same(repeated));
        assertTrue(inFlight.isEmpty());
        assertTrue(controller.update(repeated).getOk());
        assertTrue(inFlight.isEmpty());
    }

    /** 启停请求同样有主键且使用 PUT，但没有声明单记录防重，两个目标仍共享路径占位。 */
    @Test
    void keepStatusChangesPathScoped() {
        // 使用真实启停请求，核对不会按同名 id 自动细分。
        request.setServletPath("/admin/user/status");
        // 第一个启停操作占用当前路径。
        UserIdDTO first = new UserIdDTO();
        first.setId(201L);
        // 使用不同主键验证仍会共享同一条路径占位。
        UserIdDTO second = new UserIdDTO();
        second.setId(202L);
        // 第二人被路径占位拦截，首个请求完成前占位仍在。
        when(service.updateDisableFlag(first.getId())).thenAnswer(call -> {
            assertEquals(UserErrorCode.REPEAT_SUBMIT.getCode(), controller.updateStatus(second).getCode());
            assertEquals(Set.of("101:/admin/user/status"), inFlight.keySet());
            return "ok";
        });
        // 首次启停成功完成并释放占位，第二次请求未进入业务层。
        assertTrue(controller.updateStatus(first).getOk());
        verify(service, never()).updateDisableFlag(second.getId());
        assertTrue(inFlight.isEmpty());
    }

    /** 保存过程抛出异常 -> 原异常继续向上抛出 -> 仅释放本次持有的占位 -> 允许重试。 */
    @Test
    void releaseOwnedTicketWhenUpdateFails() {
        // 同一位员工第一次保存失败，第二次正常返回。
        UserUpdateDTO employee = new UserUpdateDTO();
        employee.setId(201L);
        when(service.updateUser(same(employee))).thenThrow(new IllegalStateException("模拟保存失败")).thenReturn("ok");
        // 接口不得吞掉异常或将其转换为重复提交。
        assertThrows(IllegalStateException.class, () -> controller.update(employee));
        assertTrue(inFlight.isEmpty());
        // 无需等待 60 秒兜底即可重试。
        assertTrue(controller.update(employee).getOk());
        assertTrue(inFlight.isEmpty());
    }

    /** 已写入成功 -> 释放时 Redis 不可用 -> 原成功结果仍返回，标记保留原过期时间。 */
    @Test
    void preserveSuccessfulUpdateWhenReleaseIsUnavailable() {
        // 仅关闭释放阶段的连接，业务保存照常完成。
        releaseUnavailable = true;
        // 用明确的返回值检查切面不会把写入成功替换成系统错误。
        UserUpdateDTO employee = new UserUpdateDTO();
        employee.setId(201L);
        when(service.updateUser(same(employee))).thenReturn("保存成功");
        assertEquals("保存成功", controller.update(employee).getData());
        // 没有无条件删除或重新执行业务。
        assertEquals(Set.of("101:/admin/user:201"), inFlight.keySet());
        verify(service).updateUser(same(employee));
    }

    /** 业务异常 -> 释放时同时发生连接异常 -> 上层收到原业务异常对象。 */
    @Test
    void preserveBusinessExceptionWhenReleaseIsUnavailable() {
        // 使保存与释放分别失败，验证后者不会掩盖前者。
        releaseUnavailable = true;
        // 以同一员工的原始异常对象校验异常传播。
        UserUpdateDTO employee = new UserUpdateDTO();
        employee.setId(201L);
        // 仅允许原业务异常继续抛出，不得误报为重复提交或 Redis 连接失败。
        IllegalStateException failure = new IllegalStateException("模拟业务校验失败");
        when(service.updateUser(same(employee))).thenThrow(failure);
        assertSame(failure, assertThrows(IllegalStateException.class, () -> controller.update(employee)));
        assertEquals(Set.of("101:/admin/user:201"), inFlight.keySet());
    }
}

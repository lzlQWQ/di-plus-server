package com.diluxue.diplus.boot;

import cn.dev33.satoken.stp.StpLogic;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditContentSanitizer;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.base.module.support.datachangelog.service.impl.DataChangeLogServiceImpl;
import com.diluxue.diplus.base.module.support.errorlog.ErrorLogDao;
import com.diluxue.diplus.base.module.support.errorlog.domain.ErrorLogEntity;
import com.diluxue.diplus.base.module.support.errorlog.domain.ErrorLogVO;
import com.diluxue.diplus.base.module.support.errorlog.impl.ErrorLogServiceImpl;
import com.diluxue.diplus.boot.module.support.datachangelog.controller.admin.DataChangeLogController;
import com.diluxue.diplus.boot.module.support.errorlog.controller.admin.AdminErrorLogController;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 字段级诊断权限贯穿真实控制器和查询服务，仅模拟数据读取与可信商户范围解析。
 *
 * @author Codex
 * @since 2026/10/21
 */
class SupportDiagnosticPermissionTest {

    /**
     * 数据变更日志测试记录主键。
     */
    private static final long DATA_CHANGE_LOG_ID = 1L;

    /**
     * 错误日志测试记录主键。
     */
    private static final long ERROR_LOG_ID = 2L;

    /**
     * 异常文本清洗最大长度上限。
     */
    private static final int SANITIZE_LIMIT = 2000;

    /**
     * 权限校验期望执行次数（无权限与有权限各一次）。
     */
    private static final int EXPECTED_PERMISSION_CHECKS = 2;

    /**
     * 原始数据快照诊断权限码。
     */
    private static final String RAW_PERMISSION = "support:dataChangeLog:raw";

    /**
     * 错误堆栈诊断权限码。
     */
    private static final String STACK_PERMISSION = "support:errorLog:stack";

    /**
     * 清理当前线程请求上下文，防止用例间污染。
     *
     * 执行流程：步骤一 -> 每个测试用例执行完毕后移除线程绑定的请求用户上下文。
     */
    @AfterEach
    void clearIdentity() {
        // 移除线程级请求用户上下文
        RequestUtil.remove();
    }

    /**
     * 验证 raw 权限只打开已脱敏快照，普通详情仍隐藏原始字段。
     *
     * 执行流程：步骤一 -> 准备带敏感字段的数据变更日志实体与控制器依赖 ->
     * 步骤二 -> 模拟无 raw 权限查询详情并断言快照为空 ->
     * 步骤三 -> 模拟具备 raw 权限查询详情并断言返回已脱敏快照且不含明文密钥。
     *
     * @throws Exception JSON 解析异常时使测试失败
     */
    @Test
    void rawPermissionControlsSnapshotsAndKeepsSanitization() throws Exception {
        // 最小日志头投影需要真实实体字段映射，离线测试不连接数据库。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "audit-detail"), DataChangeLogEntity.class);
        // 确保请求身份为空以模拟无限制内部查看上下文
        RequestUtil.remove();
        // 创建 JSON 映射器供服务脱敏与断言解析共用
        ObjectMapper mapper = new ObjectMapper();
        // 创建数据变更日志 DAO 替身
        DataChangeLogDao dao = mock(DataChangeLogDao.class);
        // 构造包含手机号、密码与令牌敏感字段的合成变更记录
        DataChangeLogEntity entity = new DataChangeLogEntity();
        // 设置数据变更日志主键
        entity.setId(DATA_CHANGE_LOG_ID);
        // 设置变更前快照 JSON
        entity.setBeforeData("{\"name\":\"合成商品\",\"phone\":\"13812345678\",\"password\":\"synthetic-secret\"}");
        // 设置变更后快照 JSON
        entity.setAfterData("{\"name\":\"合成商品更新\",\"phone\":\"13812345678\",\"token\":\"synthetic-token\"}");
        // 模拟按主键读取返回合成实体
        when(dao.selectById(DATA_CHANGE_LOG_ID)).thenReturn(entity);
        // 创建真实数据变更日志服务实例
        DataChangeLogServiceImpl service = new DataChangeLogServiceImpl();
        // 注入模拟 DAO
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        // 注入 JSON 映射器
        ReflectionTestUtils.setField(service, "objectMapper", mapper);
        // 注入真实审计内容脱敏器
        ReflectionTestUtils.setField(service, "auditContentSanitizer", new AuditContentSanitizer(mapper));
        // 创建真实数据变更日志管理端控制器
        DataChangeLogController controller = new DataChangeLogController();
        // 注入数据变更日志查询服务
        ReflectionTestUtils.setField(controller, "dataChangeLogService", service);
        // 创建管理端认证逻辑替身
        StpLogic logic = mock(StpLogic.class);
        try (MockedStatic<StpAdminUtil> admin = mockStatic(StpAdminUtil.class)) {
            // 将静态管理端权限工具绑定至模拟 StpLogic
            admin.when(StpAdminUtil::getLogic).thenReturn(logic);
            // 模拟当前人员无 raw 诊断权限
            when(logic.hasPermission(RAW_PERMISSION)).thenReturn(false);
            // 查询普通详情视图
            DataChangeLogVO hidden = controller.queryDetail(DATA_CHANGE_LOG_ID).getData();
            assertNull(hidden.getBeforeData());
            assertNull(hidden.getAfterData());
            // 模拟当前人员具备 raw 诊断权限
            when(logic.hasPermission(RAW_PERMISSION)).thenReturn(true);
            // 查询带诊断快照的详情视图
            DataChangeLogVO visible = controller.queryDetail(DATA_CHANGE_LOG_ID).getData();
            // 收集变更前后快照文本逐一核验脱敏效果
            String[] snapshots = new String[]{visible.getBeforeData(), visible.getAfterData()};
            for (String json : snapshots) {
                // 解析返回的快照 JSON 结构
                JsonNode snapshot = mapper.readTree(json);
                assertTrue(snapshot.get("name").asText().startsWith("合成商品"));
                assertFalse(snapshot.has("password"));
                assertFalse(snapshot.has("token"));
                assertFalse(json.contains("synthetic-"));
                assertNotEquals("13812345678", snapshot.get("phone").asText());
            }
            // 验证控制器精确执行了两次权限核验
            verify(logic, times(EXPECTED_PERMISSION_CHECKS)).hasPermission(RAW_PERMISSION);
        }
    }

    /**
     * 验证 stack 权限只打开已经过统一清洗的异常内容，普通详情不返回异常信息。
     *
     * 执行流程：步骤一 -> 使用真实脱敏器清洗异常文本并构造错误日志实体与控制器依赖 ->
     * 步骤二 -> 模拟无 stack 权限查询详情并断言异常信息与堆栈为空 ->
     * 步骤三 -> 模拟具备 stack 权限查询详情并断言返回已脱敏异常内容。
     */
    @Test
    void stackPermissionControlsSanitizedStoredException() {
        // 清理请求上下文以模拟系统级不限商户读取
        RequestUtil.remove();
        // 创建真实审计脱敏器清洗模拟异常消息
        AuditContentSanitizer sanitizer = new AuditContentSanitizer(new ObjectMapper());
        // 生成已脱敏的安全异常摘要字符串
        String safe = sanitizer.sanitizeException(
                "合成异常 password=synthetic-secret token=synthetic-token", SANITIZE_LIMIT).value();
        // 构造错误日志持久化实体
        ErrorLogEntity entity = new ErrorLogEntity();
        entity.setId(ERROR_LOG_ID);
        entity.setExceptionMessage(safe);
        entity.setStackTrace(safe + "\n at synthetic.Example.execute(Example.java:1)");
        // 创建错误日志 DAO 替身并模拟按主键命中
        ErrorLogDao dao = mock(ErrorLogDao.class);
        when(dao.selectById(ERROR_LOG_ID)).thenReturn(entity);
        // 创建真实错误日志服务并注入模拟 DAO
        ErrorLogServiceImpl service = new ErrorLogServiceImpl();
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        // 创建真实管理端错误日志控制器并注入服务
        AdminErrorLogController controller = new AdminErrorLogController();
        ReflectionTestUtils.setField(controller, "errorLogService", service);
        // 创建管理端认证逻辑替身
        StpLogic logic = mock(StpLogic.class);
        try (MockedStatic<StpAdminUtil> admin = mockStatic(StpAdminUtil.class)) {
            // 绑定静态管理端认证工具到模拟 StpLogic
            admin.when(StpAdminUtil::getLogic).thenReturn(logic);
            // 模拟无 stack 权限时隐藏异常消息与堆栈
            when(logic.hasPermission(STACK_PERMISSION)).thenReturn(false);
            // 调用详情查询获取普通视图
            ErrorLogVO hidden = controller.queryDetail(ERROR_LOG_ID).getData();
            assertNull(hidden.getExceptionMessage());
            assertNull(hidden.getStackTrace());
            // 模拟具备 stack 权限时开放脱敏异常详情
            when(logic.hasPermission(STACK_PERMISSION)).thenReturn(true);
            // 调用详情查询获取诊断视图
            ErrorLogVO visible = controller.queryDetail(ERROR_LOG_ID).getData();
            assertEquals(safe, visible.getExceptionMessage());
            assertTrue(visible.getStackTrace().contains("synthetic.Example.execute"));
            // 逐项检查异常消息与堆栈均已替换为脱敏占位且无明文凭据泄露
            String[] values = new String[]{visible.getExceptionMessage(), visible.getStackTrace()};
            for (String value : values) {
                assertTrue(value.contains("[REDACTED]"));
                assertFalse(value.contains("synthetic-secret"));
                assertFalse(value.contains("synthetic-token"));
            }
            // 验证控制器精确执行了两次 stack 权限核验
            verify(logic, times(EXPECTED_PERMISSION_CHECKS)).hasPermission(STACK_PERMISSION);
        }
    }
}

package com.diluxue.diplus.base.module.support.audit.persistence;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.module.support.audit.context.AuditClientTypeEnum;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.context.AuditSourceAppEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.event.ErrorAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.event.LoginAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.event.OperateAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.base.module.support.audit.web.AuditResponseSummary;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.base.module.support.errorlog.ErrorLogDao;
import com.diluxue.diplus.base.module.support.errorlog.domain.ErrorLogEntity;
import com.diluxue.diplus.base.module.support.loginlog.LoginLogDao;
import com.diluxue.diplus.base.module.support.loginlog.domain.LoginLogEntity;
import com.diluxue.diplus.base.module.support.operatelog.OperateLogDao;
import com.diluxue.diplus.base.module.support.operatelog.domain.OperateLogEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditContentSanitizer;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.verify;

/**
 * 统一审计上下文冻结与四类审计日志持久化单元测试。
 *
 * @author lzl
 */
class AuditPersistenceConsumerTest {

    /**
     * 执行流程：模拟超长批量授权与清理失败 -> 捕获操作、错误两路写入 ->
     * 核对逐片真实字节、提交状态、目标和差异顺序及普通字段上限。
     * @throws Exception 写入的字符串不能独立解析时失败
     */
    @Test
    void oversizedAuditParametersPreserveAllChangesAndOutcomes() throws Exception {
        // 使用真实清洗器，DAO 用捕获器观察落库前的完整实体。
        ObjectMapper mapper = new ObjectMapper();
        // 模拟实际服务注入的同一个清洗器。
        AuditPersistenceConsumer consumer = new AuditPersistenceConsumer(new AuditContentSanitizer(mapper));
        // 操作和错误日志必须独立保留完整的批量信息。
        OperateLogDao operations = mock(OperateLogDao.class);
        ErrorLogDao errors = mock(ErrorLogDao.class);
        // 在无数据库环境中捕获每次插入。
        ReflectionTestUtils.setField(consumer, "operateLogDao", operations);
        ReflectionTestUtils.setField(consumer, "errorLogDao", errors);
        // 模拟 1,500 个有序变更，每项故意夹带应被排除的凭据。
        var changes = IntStream.range(0, 1500).mapToObj(i -> Map.of("item", "授权📦" + i,
                "before", false, "after", true, "token", "blocked")).toList();
        // 整批只提交一次，清理失败列表和安全目标不能在每片重复计入。
        String payload = mapper.writeValueAsString(Map.of("grantChanges", Map.of("changes", changes, "committed", true,
                "result", "COMMITTED_CLEANUP_INCOMPLETE", "failedUserIds", List.of("3", "7")),
                "accountOperation", Map.of("targets", List.of(Map.of("id", "9")))));
        // 超长文本同时压测公共请求字段和与操作相关的描述字段。
        String longValue = "说明📦".repeat(10_000);
        // 保留同一个请求号以便合并排查。
        AuditContext context = AuditContext.builder().requestId("request-one").userName(longValue)
                .traceId(longValue).userAgent(longValue).ipChain(longValue).clientIp(longValue)
                .serverInstance(longValue).clientIpRegion(longValue).build();
        // 同一请求分别经过操作和错误写入。
        consumer.consume(new OperateAuditEventCommand(context, longValue, longValue, longValue, longValue, longValue,
                longValue, payload, "{}", longValue, 400, false, longValue, 10L));
        consumer.consume(new ErrorAuditEventCommand(context, longValue, longValue, longValue, longValue, longValue,
                longValue, payload, longValue, longValue, 400, 1, 1, longValue, longValue, longValue, longValue, 10L));
        // 至少需要两片，校验每条操作和错误参数相同。
        var op = ArgumentCaptor.forClass(OperateLogEntity.class);
        var err = ArgumentCaptor.forClass(ErrorLogEntity.class);
        // 不操作真实库，仅检查数据库接收的边界。
        verify(operations, atLeast(2)).insert(op.capture());
        verify(errors, atLeast(2)).insert(err.capture());
        assertEquals(op.getAllValues().size(), err.getAllValues().size());
        // 三组计数必须等于原始数量且所有差异按原顺序可读。
        int changed = 0;
        int failed = 0;
        int targets = 0;
        // 以写入顺序核对分片序号和数据内容。
        for (int i = 0; i < op.getAllValues().size(); i++) {
            // 取出同一编号在两张表的实体。
            var row = op.getAllValues().get(i);
            var error = err.getAllValues().get(i);
            // 审计输出应保留请求号和清洗后的有限字段。
            assertEquals("request-one", row.getRequestId());
            assertEquals(row.getParam(), error.getParam());
            assertTrue(row.getParam().getBytes(StandardCharsets.UTF_8).length <= 65_535);
            assertTrue(row.getContent().getBytes(StandardCharsets.UTF_8).length <= 65_535);
            assertFalse(row.getParam().contains("blocked"));
            assertEquals(100, row.getOperateUserName().length());
            assertEquals(64, row.getTraceId().length());
            assertEquals(2000, row.getUserAgent().length());
            assertEquals(1000, row.getIpChain().length());
            assertTrue(row.getIp().length() <= 45);
            assertEquals(128, row.getServerInstance().length());
            assertTrue(row.getIpRegion().length() <= 255);
            assertEquals(500, row.getUrl().length());
            assertEquals(16, row.getMethod().length());
            assertEquals(100, row.getResponseCode().length());
            assertEquals(64, error.getExceptionFingerprint().length());
            assertEquals(500, error.getOperation().length());
            assertEquals(16_000, error.getStackTrace().length());
            // 每条都是独立 JSON，提交事实和清理状态始终可核对。
            var part = mapper.readTree(row.getParam());
            assertEquals(i + 1, part.path("auditPart").asInt());
            assertEquals(op.getAllValues().size(), part.path("auditParts").asInt());
            assertTrue(part.at("/grantChanges/committed").asBoolean());
            assertEquals("COMMITTED_CLEANUP_INCOMPLETE", part.at("/grantChanges/result").asText());
            // 累加变更并验证不会出现缺失或重复。
            for (var item : part.at("/grantChanges/changes")) {
                assertEquals("授权📦" + changed++, item.path("item").asText());
            }
            // 清理失败和账号目标只在一个片段中出现。
            failed += part.at("/grantChanges/failedUserIds").size();
            targets += part.at("/accountOperation/targets").size();
        }
        // 原差异、清理失败及目标数量应与源数据一一对应。
        assertEquals(changes.size(), changed);
        assertEquals(2, failed);
        assertEquals(1, targets);
    }

    /**
     * 执行流程：模拟超长登录名与变更快照 -> 核对登录列上限以及变更明细保留、整侧快照省略。
     */
    @Test
    void boundsLoginAndChangeFieldsWithoutPartialSnapshots() {
        // 创建离线消费器。
        AuditPersistenceConsumer consumer = new AuditPersistenceConsumer(new AuditContentSanitizer(new ObjectMapper()));
        // 分别捕获登录和数据变更写入。
        LoginLogDao logins = mock(LoginLogDao.class);
        DataChangeLogDao changes = mock(DataChangeLogDao.class);
        // 使用模拟 DAO 防止真实写入。
        ReflectionTestUtils.setField(consumer, "loginLogDao", logins);
        ReflectionTestUtils.setField(consumer, "dataChangeLogDao", changes);
        // 让普通列和快照都超过可用容量。
        String huge = "测".repeat(30_000);
        // 登录失败是另一条进入审计消费者的路径。
        AuditContext context = AuditContext.builder().requestId(huge).build();
        consumer.consume(new LoginAuditEventCommand(context, huge, 0, 1, huge, "password=blocked " + huge));
        // 手动结构化差异也不得夹带密码。
        var field = AuditFieldChange.builder().field("account.password").after("blocked").build();
        // 超长快照整侧舍弃，并保留完整的合法快照。
        consumer.consume(new DataChangeAuditEventCommand(context, 1L, 1, 2, 1, huge, huge, huge, huge, huge, huge,
                huge, List.of(field), "{\"text\":\"" + huge + "\"}", "{\"ok\":true}", "invalid blocked"));
        // 捕获待持久化实体。
        var login = ArgumentCaptor.forClass(LoginLogEntity.class);
        var change = ArgumentCaptor.forClass(DataChangeLogEntity.class);
        verify(logins).insert(login.capture());
        verify(changes).insert(change.capture());
        // 登录事件保留摘要，禁止写入超长账号和凭据。
        assertEquals(64, login.getValue().getRequestId().length());
        assertEquals(200, login.getValue().getLoginName().length());
        assertEquals(100, login.getValue().getFailureCode().length());
        assertEquals(2000, login.getValue().getRemark().length());
        assertFalse(login.getValue().getRemark().contains("blocked"));
        // 数据变更不保留非法或被截断的原始 JSON。
        assertEquals(500, change.getValue().getTargetDataName().length());
        assertNull(change.getValue().getBeforeData());
        assertEquals("{\"ok\":true}", change.getValue().getAfterData());
        assertNull(change.getValue().getExtensionData());
        assertNull(change.getValue().getChangeDetail().getFields().getFirst().getAfter());
    }

    @AfterEach
    void clearAuditContext() {
        AuditContextHolder.clear();
    }

    @Test
    void freezeContextCapturesRequestUser() {
        AuditRequestState state = new AuditRequestState(
                "req-admin", "10.0.0.1", "10.0.0.1", true, "JUnit",
                AuditClientTypeEnum.PC, AuditSourceAppEnum.ADMIN, "node-1");
        RequestUser user = createRequestUser(1L, "系统管理员");
        state.setRequestUser(user);
        AuditContext context = state.freezeContext();
        assertEquals(1L, context.getUserId());
        assertEquals("系统管理员", context.getUserName());
        assertEquals(UserTypeEnum.ADMIN_USER.getValue(), context.getUserType());
    }

    @Test
    void consumerPersistsAllFourAuditTables() {
        LoginLogDao loginLogDao = mock(LoginLogDao.class);
        OperateLogDao operateLogDao = mock(OperateLogDao.class);
        ErrorLogDao errorLogDao = mock(ErrorLogDao.class);
        DataChangeLogDao dataChangeLogDao = mock(DataChangeLogDao.class);

        AuditPersistenceConsumer consumer = new AuditPersistenceConsumer(new AuditContentSanitizer(new ObjectMapper()));
        ReflectionTestUtils.setField(consumer, "loginLogDao", loginLogDao);
        ReflectionTestUtils.setField(consumer, "operateLogDao", operateLogDao);
        ReflectionTestUtils.setField(consumer, "errorLogDao", errorLogDao);
        ReflectionTestUtils.setField(consumer, "dataChangeLogDao", dataChangeLogDao);

        AuditContext context = AuditContext.builder()
                .requestId("req-100")
                .userId(20L)
                .userType(UserTypeEnum.ADMIN_USER.getValue())
                .userName("管理员")
                .sourceApp(AuditSourceAppEnum.ADMIN)
                .clientType(AuditClientTypeEnum.PC)
                .clientIp("127.0.0.1")
                .build();

        consumer.consume(new LoginAuditEventCommand(context, "admin", 0, 1, null, "登录成功"));
        consumer.consume(new OperateAuditEventCommand(
                context, "部门管理", "新增部门", "/admin/department", "/admin/department",
                "POST", "DepartmentController#create", "{}", "{}", "0", 200, true, null, 15L));
        consumer.consume(new ErrorAuditEventCommand(
                context, "部门管理", "删除部门", "/admin/department/1", "/admin/department/{id}",
                "DELETE", "DepartmentController#delete", "{}", "30001", "存在子部门", 200, 1, 1,
                "BusinessException", "存在子部门", "fp-1", null, 8L));
        AuditFieldChange fieldChange = AuditFieldChange.builder()
                .field("departmentName")
                .label("部门名称")
                .before("旧部门")
                .after("新部门")
                .masked(false)
                .build();
        consumer.consume(new DataChangeAuditEventCommand(
                context, 500L, 1, 2, 1, "研发部", "修改部门",
                "/admin/department/500", "/admin/department/{id}", "PUT", "DepartmentController#update",
                "名称变更", List.of(fieldChange), "{\"departmentName\":\"旧部门\"}", "{\"departmentName\":\"新部门\"}", null));

        ArgumentCaptor<LoginLogEntity> loginCaptor = ArgumentCaptor.forClass(LoginLogEntity.class);
        verify(loginLogDao).insert(loginCaptor.capture());
        assertEquals(20L, loginCaptor.getValue().getUserId());
        assertEquals("管理员", loginCaptor.getValue().getUserName());

        ArgumentCaptor<OperateLogEntity> operateCaptor = ArgumentCaptor.forClass(OperateLogEntity.class);
        verify(operateLogDao).insert(operateCaptor.capture());
        assertEquals(20L, operateCaptor.getValue().getOperateUserId());
        assertEquals("部门管理", operateCaptor.getValue().getModule());

        ArgumentCaptor<ErrorLogEntity> errorCaptor = ArgumentCaptor.forClass(ErrorLogEntity.class);
        verify(errorLogDao).insert(errorCaptor.capture());
        assertEquals(20L, errorCaptor.getValue().getUserId());
        assertEquals("30001", errorCaptor.getValue().getResponseCode());

        ArgumentCaptor<DataChangeLogEntity> changeCaptor = ArgumentCaptor.forClass(DataChangeLogEntity.class);
        verify(dataChangeLogDao).insert(changeCaptor.capture());
        assertEquals(20L, changeCaptor.getValue().getOperatorUserId());
        assertEquals(500L, changeCaptor.getValue().getTargetDataId());
    }

    /**
     * 执行流程：模拟超长校验与错误消息 -> 检查响应摘要 -> 捕获非 HTTP 命令的错误日志实体并复核列长及凭据清洗。
     */
    @Test
    void boundsAuditMessagesBeforeSerializationAndPersistence() {
        // 最后一位是代理对起点，截断不能留下孤立字符。
        String prefix = "校".repeat(1999);
        // 构造跨过列长的消息，模拟批量参数校验。
        String message = prefix + "📦" + "超长".repeat(5000);
        // 操作摘要应保留截断提示。
        var summary = new AuditResponseSummary(false, 10001, message, null, false);
        // 验证裁剪边界和完整文案的区别。
        assertEquals(prefix, summary.message());
        assertTrue(summary.truncated());
        // 直接提交事件以覆盖绕开 Web 层的错误日志。
        ErrorLogDao dao = mock(ErrorLogDao.class);
        // 测试真实持久化转换，只替换底层数据库。
        AuditPersistenceConsumer consumer = new AuditPersistenceConsumer(new AuditContentSanitizer(new ObjectMapper()));
        // 注入模拟对象后发布长度超限的消息及内部异常。
        ReflectionTestUtils.setField(consumer, "errorLogDao", dao);
        consumer.consume(new ErrorAuditEventCommand(AuditContext.builder().build(), "库存", "查询", "/test", "/test",
                "GET", "test", null, "10001", message, 200, 5, 2,
                "test", "Authorization: Bearer test, " + message, "fp", null, 1L));
        // 捕获写入参数，不连接实际数据库。
        var entity = ArgumentCaptor.forClass(ErrorLogEntity.class);
        // 检查对外文案和内部异常均按列上限保留且敏感值已移除。
        verify(dao).insert(entity.capture());
        assertEquals(prefix, entity.getValue().getResponseMessage());
        assertEquals(2000, entity.getValue().getExceptionMessage().length());
        assertTrue(entity.getValue().getExceptionMessage().startsWith("Authorization=[REDACTED], "));
    }

    private RequestUser createRequestUser(Long userId, String userName) {
        return new RequestUser() {
            @Override
            public Long getId() {
                return userId;
            }

            @Override
            public String getUserName() {
                return userName;
            }

            @Override
            public UserTypeEnum getUserType() {
                return UserTypeEnum.ADMIN_USER;
            }

            @Override
            public String getIp() {
                return "127.0.0.1";
            }

            @Override
            public String getUserAgent() {
                return "JUnit";
            }
        };
    }
}

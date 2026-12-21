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
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.base.module.support.errorlog.ErrorLogDao;
import com.diluxue.diplus.base.module.support.errorlog.domain.ErrorLogEntity;
import com.diluxue.diplus.base.module.support.loginlog.LoginLogDao;
import com.diluxue.diplus.base.module.support.loginlog.domain.LoginLogEntity;
import com.diluxue.diplus.base.module.support.operatelog.OperateLogDao;
import com.diluxue.diplus.base.module.support.operatelog.domain.OperateLogEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * 统一审计上下文冻结与四类审计日志持久化单元测试。
 *
 * @author lzl
 */
class AuditPersistenceConsumerTest {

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

        AuditPersistenceConsumer consumer = new AuditPersistenceConsumer();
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

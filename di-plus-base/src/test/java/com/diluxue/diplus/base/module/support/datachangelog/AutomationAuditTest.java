package com.diluxue.diplus.base.module.support.datachangelog;

import cn.dev33.satoken.stp.StpLogic;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.DataChangeLogDetail;
import com.diluxue.diplus.base.module.support.datachangelog.domain.DataChangeLogFieldChange;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.base.module.support.datachangelog.service.impl.DataChangeLogServiceImpl;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 公司配置审计沿用共享档案的逐字段裁剪，原始快照权限不能绕开。
 * @author Codex
 * @since 2026/12/28
 */
class AutomationAuditTest {
    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    @Test
    void queryAndRawDetailRequireMenuAndFieldPermissions() {
        int type = DataChangeLogBusinessTypeEnum.AUTOMATION_VALUE;
        var dao = mock(DataChangeLogDao.class);
        var service = new DataChangeLogServiceImpl();
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        var row = new DataChangeLogEntity();
        row.setBusinessType(type);
        row.setBeforeData("before");
        row.setAfterData("after");
        row.setChangeDetail(new DataChangeLogDetail(List.of(
                new DataChangeLogFieldChange("ext_warehouseId", "ext_warehouseId", "8", "9", false),
                new DataChangeLogFieldChange("ext_approve", "ext_approve", "false", "true", false)), false));
        when(dao.selectById(1L)).thenReturn(row);
        assertTrue(DataChangeLogQueryDTO.excludedBasicTypes().contains(type));
        assertThrows(BusinessException.class, () -> service.queryDetail(1L, true));
        var grants = new UserPermission();
        grants.setPermissionList(List.of("automation:query"));
        grants.setFieldPermissions(List.of(new UserPermission.FieldGrant("automation", "ext_warehouseId", true, false)));
        RequestUtil.setPermissionSource(() -> grants);
        var access = new FieldAccess();
        access.setExtensionDefinitions(() -> List.of(
                new FieldAccess.Definition("automation", "公司自动化配置", "ext_warehouseId", "收货仓库", true),
                new FieldAccess.Definition("automation", "公司自动化配置", "ext_approve", "自动审核", true)));
        assertFalse(DataChangeLogQueryDTO.excludedBasicTypes().contains(type));
        try (var ignored = access.activate(); var auth = mockStatic(StpAdminUtil.class)) {
            var logic = mock(StpLogic.class);
            auth.when(StpAdminUtil::getLogic).thenReturn(logic);
            when(logic.hasPermission("support:dataChangeLog:detail")).thenReturn(true);
            var view = service.queryDetail(1L, true);
            assertNull(view.getBeforeData());
            assertNull(view.getAfterData());
            assertEquals(1, view.getChangeDetail().getFields().size());
            var field = view.getChangeDetail().getFields().getFirst();
            assertEquals("收货仓库", field.getLabel());
            assertNull(field.getBefore());
            assertEquals("已变更", field.getAfter());
        }
    }
}

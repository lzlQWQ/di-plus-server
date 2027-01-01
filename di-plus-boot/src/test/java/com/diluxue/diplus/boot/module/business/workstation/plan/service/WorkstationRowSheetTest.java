package com.diluxue.diplus.boot.module.business.workstation.plan.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.entity.WorkstationLineEntity;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.entity.WorkstationPlanEntity;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 工位方案工作簿的业务边界。 */
class WorkstationRowSheetTest {
    /** 测试身份不持有超管标记，按动作逐项授予。 */
    private static void identity(String... permissions) {
        var rights = new UserPermission();
        rights.setPermissionList(List.of(permissions));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> rights);
    }

    /** 不在测试间复用身份或动作。 */
    @AfterEach
    void resetIdentity() {
        RequestUtil.setPermissionSource(null);
        RequestUtil.remove();
    }

    /** 制单、人员和设备仍走原权限，预览既不加写锁，也不改变方案版本。 */
    @Test
    void draftPreviewRechecksSourcesAndOriginalRows() {
        identity("workstation:plan:query", "workstation:plan:import", "workstation:plan:update");
        var sources = mock(WorkstationSources.class);
        var reader = spy(new WorkstationPlanReader(null, null, sources, null, null, mock(PageDesignService.class)));
        var doc = new WorkstationPlanEntity();
        doc.setId(7L);
        doc.setMpsId(12L);
        doc.setVersion(2);
        doc.setStatus("DRAFT");
        var line = new WorkstationLineEntity();
        line.setPlanId(7L);
        line.setId(9L);
        var rows = List.of(line);
        doReturn(doc).when(reader).get(7L, false);
        doReturn(rows).when(reader).lines(7L, false);
        assertSame(rows, reader.lineDocument(7L, "lines", true).getLines());
        verify(sources).order(12L, false, true);
        verify(sources).resources(doc, rows, false, true);
        verify(sources).write(false, "lines");
        assertEquals(2, doc.getVersion());
        doc.setStatus("APPROVED");
        assertThrows(BusinessException.class, () -> reader.lineDocument(7L, "lines", true));
        identity("workstation:plan:query", "workstation:plan:export");
        assertSame(doc, reader.lineDocument(7L, "lines", false));
        verify(sources).resources(doc, rows, false, false);
        assertThrows(BusinessException.class, () -> reader.lineDocument(7L, "lines", true));
        line.setPlanId(8L);
        assertThrows(BusinessException.class, () -> reader.lineDocument(7L, "lines", false));
    }
}

package com.diluxue.diplus.boot.module.business.annual.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.annual.domain.entity.AnnualAllocationEntity;
import com.diluxue.diplus.boot.module.business.annual.domain.entity.AnnualAssignmentEntity;
import com.diluxue.diplus.boot.module.business.annual.domain.entity.AnnualPlanEntity;
import com.diluxue.diplus.boot.module.business.annual.domain.entity.AnnualQuotaEntity;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 企划上下游的预览不开放原主档更新，且与分配行版本绑定。 */
class AnnualRowSheetTest {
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

    /** 原企划审核后不能通过明细导入覆盖额度。 */
    @Test
    void planPreviewRequiresAnEditableDraft() {
        identity("annual:plan:query", "annual:plan:import", "annual:plan:update");
        var sources = mock(AnnualSources.class);
        var access = mock(AnnualAccess.class);
        var reader = new AnnualPlanReader(null, sources, access, null, mock(PageDesignService.class));
        var doc = new AnnualPlanEntity();
        doc.setId(3L);
        doc.setStatus("DRAFT");
        var row = new AnnualQuotaEntity();
        row.setPlanId(3L);
        row.setId(22L);
        var rows = List.of(row);
        when(access.plan(3L, false)).thenReturn(doc);
        when(access.quotas(3L, false)).thenReturn(rows);
        assertSame(rows, reader.lineDocument(3L, "lines", true).getLines());
        verify(sources).validatePlan(doc, rows, false);
        verify(access).write("annualPlan", false, "lines");
        assertThrows(BusinessException.class, () -> reader.lineDocument(3L, "steps", true));
        doc.setStatus("APPROVED");
        assertThrows(BusinessException.class, () -> reader.lineDocument(3L, "lines", true));
        identity("annual:plan:query", "annual:plan:export");
        assertSame(doc, reader.lineDocument(3L, "lines", false));
        row.setPlanId(8L);
        assertThrows(BusinessException.class, () -> reader.lineDocument(3L, "lines", false));
    }

    /** 分配必须仍属同一已审核企划，有剩余额度和有效设计师。 */
    @Test
    void allocationPreviewRechecksParentCapacityAndStaff() {
        identity("annual:plan:query", "annual:allocation:query", "annual:allocation:import", "annual:allocation:update");
        var sources = mock(AnnualSources.class);
        var access = mock(AnnualAccess.class);
        var reader = new AnnualAllocationReader(null, sources, access, null, mock(PageDesignService.class), null, null);
        var parent = new AnnualPlanEntity();
        parent.setId(3L);
        parent.setVersion(5);
        parent.setStatus("APPROVED");
        var quota = new AnnualQuotaEntity();
        quota.setId(22L);
        quota.setPlanId(3L);
        quota.setQuantity(1);
        var doc = new AnnualAllocationEntity();
        doc.setId(10L);
        doc.setStatus("DRAFT");
        doc.setPlanId(3L);
        doc.setPlanVersion(5);
        var row = new AnnualAssignmentEntity();
        row.setId(88L);
        row.setAllocationId(10L);
        row.setQuotaId(22L);
        row.setDesignerId(31L);
        row.setItemName("独立样本");
        var rows = List.of(row);
        when(access.parent(10L, false)).thenReturn(parent);
        when(access.batch(10L, parent, false)).thenReturn(doc);
        when(access.lines(10L, false)).thenReturn(rows);
        when(access.quotas(3L, false)).thenReturn(List.of(quota));
        when(access.consumed(3L, 10L, false)).thenReturn(Map.of());
        assertSame(rows, reader.lineDocument(10L, "lines", true).getLines());
        verify(sources).validateStaff(rows, false);
        verify(sources).validatePlan(parent, List.of(quota), false);
        parent.setVersion(6);
        assertThrows(BusinessException.class, () -> reader.lineDocument(10L, "lines", true));
        parent.setVersion(5);
        when(access.consumed(3L, 10L, false)).thenReturn(Map.of(22L, 1L));
        assertThrows(BusinessException.class, () -> reader.lineDocument(10L, "lines", true));
        row.setStyleId(55L);
        assertThrows(BusinessException.class, () -> reader.lineDocument(10L, "lines", true));
        identity("annual:allocation:query", "annual:allocation:import", "annual:allocation:update");
        assertThrows(BusinessException.class, () -> reader.lineDocument(10L, "lines", true));
    }
}

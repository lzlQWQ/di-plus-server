package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.annual.domain.entity.AnnualAllocationEntity;
import com.diluxue.diplus.boot.module.business.annual.domain.entity.AnnualAssignmentEntity;
import com.diluxue.diplus.boot.module.business.annual.domain.entity.AnnualPlanEntity;
import com.diluxue.diplus.boot.module.business.annual.domain.entity.AnnualQuotaEntity;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.entity.WorkstationLineEntity;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.entity.WorkstationPlanEntity;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import static com.diluxue.diplus.boot.module.system.design.PageDesignService.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 在三种真实实体和公共工作簿之间核验行键、版本和权限。只写内存响应。
 * @author DiPlus
 * @since 2026/12/31
 */
class PlanRowWorkbookTest {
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

    /** 使用真实 xlsx 导出作为预览来源，读写权、行键和版本逐项失效时须拒绝。 */
    private static void roundTrip(PageModule module, String prefix, PageDesignService.Row doc, DetailColumn line,
                                  Runnable replaceRow) throws Exception {
        var records = mock(PageRecords.class);
        var access = mock(FieldAccess.class);
        var workbook = new PageWorkbook(records, access);
        var field = new Field("ext_2", "试验字段", Kind.TEXT, null, "rows.lines", true, true, true, false, true);
        var visible = List.of(new Visible(field, true, true, List.of()));
        when(records.schema(module)).thenReturn(new Schema(3, visible, List.of(), null));
        when(access.canView(module.source, "lines")).thenReturn(true);
        line.setRowExtensions(Map.of("ext_2", List.of("样本说明")));
        identity(prefix + "query", prefix + "export");
        var response = new MockHttpServletResponse();
        workbook.exportRows(module, "lines", doc, 8, response);
        var file = new MockMultipartFile("file", response.getContentAsByteArray());
        when(access.canEdit(module.source, "lines")).thenReturn(true);
        assertThrows(BusinessException.class, () -> workbook.previewRows(module, "lines", doc, 8, file));
        identity(prefix + "query", prefix + "import");
        assertThrows(BusinessException.class, () -> workbook.previewRows(module, "lines", doc, 8, file));
        identity(prefix + "query", prefix + "import", prefix + "update");
        assertEquals(Map.of("9007199254740993", line.getRowExtensions()),
                workbook.previewRows(module, "lines", doc, 8, file));
        assertThrows(BusinessException.class, () -> workbook.previewRows(module, "lines", doc, 9, file));
        assertThrows(BusinessException.class, () -> workbook.previewRows(module, "steps", doc, 8, file));
        when(records.schema(module)).thenReturn(new Schema(4, visible, List.of(), null));
        assertThrows(BusinessException.class, () -> workbook.previewRows(module, "lines", doc, 8, file));
        when(records.schema(module)).thenReturn(new Schema(3, List.of(new Visible(field, true, false, List.of())), List.of(), null));
        assertThrows(BusinessException.class, () -> workbook.previewRows(module, "lines", doc, 8, file));
        when(records.schema(module)).thenReturn(new Schema(3, visible, List.of(), null));
        when(access.canEdit(module.source, "lines")).thenReturn(false);
        assertThrows(BusinessException.class, () -> workbook.previewRows(module, "lines", doc, 8, file));
        when(access.canEdit(module.source, "lines")).thenReturn(true);
        replaceRow.run();
        assertThrows(BusinessException.class, () -> workbook.previewRows(module, "lines", doc, 8, file));
        verify(records, never()).excel(any(), anyBoolean());
    }

    /** 工位方案不能把明细行号当作保存主键。 */
    @Test
    void workstationPlanUsesStableKeys() throws Exception {
        var doc = new WorkstationPlanEntity();
        doc.setId(12L);
        var line = new WorkstationLineEntity();
        line.setId(9007199254740993L);
        doc.setLines(List.of(line));
        roundTrip(PageModule.workstationPlan, "workstation:plan:", doc, line, () -> line.setId(19L));
    }

    /** 年度企划不能把明细行号当作保存主键。 */
    @Test
    void annualPlanUsesStableKeys() throws Exception {
        var doc = new AnnualPlanEntity();
        doc.setId(12L);
        var line = new AnnualQuotaEntity();
        line.setId(9007199254740993L);
        doc.setLines(List.of(line));
        roundTrip(PageModule.annualPlan, "annual:plan:", doc, line, () -> line.setId(19L));
    }

    /** 企划分配不能把明细行号当作保存主键。 */
    @Test
    void annualAllocationUsesStableKeys() throws Exception {
        var doc = new AnnualAllocationEntity();
        doc.setId(12L);
        var line = new AnnualAssignmentEntity();
        line.setId(9007199254740993L);
        doc.setLines(List.of(line));
        roundTrip(PageModule.annualAllocation, "annual:allocation:", doc, line, () -> line.setId(19L));
    }
}

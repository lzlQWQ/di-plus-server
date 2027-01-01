package com.diluxue.diplus.boot.module.business.annual.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.dict.domain.vo.DictDataVO;
import com.diluxue.diplus.boot.module.business.annual.dao.*;
import com.diluxue.diplus.boot.module.business.annual.domain.dto.AnnualAllocationUpdateDTO;
import com.diluxue.diplus.boot.module.business.annual.domain.dto.AnnualPlanUpdateDTO;
import com.diluxue.diplus.boot.module.business.annual.domain.entity.*;
import com.diluxue.diplus.boot.module.business.annual.domain.vo.*;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 企划、设计师、批次及真实成款的边界测试。仅假设合成主键、名称与本次构造的权限。
 * @author DiPlus
 * @since 2026/12/31
 */
class AnnualFlowTest {
    /** 年度与分配的字段范围互不代替。 */
    @Test
    void registriesAreSeparate() {
        var registry = new FieldAccess(AnnualPlanVO.View.class, AnnualPlanVO.Create.class,
                AnnualPlanExcelVO.class, AnnualPlanExcelVO.Line.class, AnnualAllocationVO.View.class,
                AnnualAllocationVO.Create.class, AnnualAllocationExcelVO.class, AnnualAllocationExcelVO.Line.class);
        assertTrue(registry.definition("annualAllocationCreate", "planId").editable());
        assertFalse(registry.definition("annualAllocation", "planId").editable());
        assertFalse(registry.definition("annualAllocation", "styleId").editable());
        assertFalse(registry.definition("annualPlan", "allocated").editable());
        assertFalse(registry.definition("annualPlan", "remaining").editable());
        assertTrue(registry.definition("annualPlanCreate", "quantity").editable());
        assertTrue(registry.definition("annualAllocation", "designerId").editable());
    }

    /** 存量行不得借漏传、重复或跨主单操作隐式删除。 */
    @Test
    void removedMustBeExplicitAndDisjoint() {
        var ids = Set.of(1L, 2L);
        assertEquals(Set.of(2L), AnnualAccess.removed(ids, Arrays.asList(null, 1L), List.of(2L)));
        assertThrows(BusinessException.class, () -> AnnualAccess.removed(ids, List.of(1L), null));
        assertThrows(BusinessException.class, () -> AnnualAccess.removed(ids, List.of(1L, 1L), List.of(2L)));
        assertThrows(BusinessException.class, () -> AnnualAccess.removed(ids, List.of(2L), List.of(2L)));
        assertThrows(BusinessException.class, () -> AnnualAccess.removed(ids, List.of(3L), List.of(2L)));
    }

    /** 季节和系列不能互相替代，停用分类或停用字典项都不可选。 */
    @Test
    void dictionaryIdentityAndState() {
        var opt = new DictDataVO();
        opt.setDictCode("product_series");
        opt.setDataValue("A");
        opt.setDataLabel("基础");
        opt.setDisabledFlag(false);
        opt.setDictDisabledFlag(false);
        assertTrue(AnnualSources.available(opt, "seriesId"));
        assertFalse(AnnualSources.available(opt, "seasonId"));
        opt.setDisabledFlag(true);
        assertFalse(AnnualSources.available(opt, "seriesId"));
        opt.setDisabledFlag(false);
        opt.setDictDisabledFlag(true);
        assertFalse(AnnualSources.available(opt, "seriesId"));
    }

    /** 当前身份不能用姓名相同的人或调岗后的人员替代原分配。 */
    @Test
    void designerMustMatchIdDepartmentAndSnapshot() {
        var r = row(9L, 1L);
        var u = new UserEntity();
        u.setRealName("设计甲");
        u.setId(3L);
        u.setDepartmentId(8L);
        assertTrue(AnnualSources.sameDesigner(r, u));
        u.setDepartmentId(10L);
        assertFalse(AnnualSources.sameDesigner(r, u));
        u.setDepartmentId(8L);
        u.setId(4L);
        assertFalse(AnnualSources.sameDesigner(r, u));
        u.setId(3L);
        u.setRealName("设计乙");
        assertFalse(AnnualSources.sameDesigner(r, u));
        assertFalse(AnnualSources.sameDesigner(r, null));
    }

    /** 单个名额对应一条分配行。 */
    private static AnnualAssignmentEntity row(long id, long quotaId) {
        var r = new AnnualAssignmentEntity();
        r.setId(id);
        r.setQuotaId(quotaId);
        r.setDesignerId(3L);
        r.setDesignerName("设计甲");
        r.setDesignerDepartmentId(8L);
        r.setItemName("企划上衣");
        return r;
    }

    /** 其他部门的批次也占用真实额度，同一设计师可承接多款。 */
    @Test
    void draftsAndOtherBatchesShareCapacity() {
        var q = new AnnualQuotaEntity();
        q.setId(110L);
        q.setQuantity(3);
        var rows = List.of(row(1L, 110L), row(2L, 110L));
        AnnualAllocationService.capacity(List.of(q), Map.of(110L, 1L), rows);
        assertThrows(BusinessException.class, () -> AnnualAllocationService.capacity(List.of(q), Map.of(110L, 2L), rows));
        assertThrows(BusinessException.class, () -> AnnualAllocationService.capacity(List.of(q), Map.of(), List.of(row(3L, 111L))));
    }

    /** 批次须一次性全选，重放及混用已生成行均无效。 */
    @Test
    void generationRejectsPartialForeignDuplicateOrIssuedSlots() {
        var rows = List.of(row(1, 10), row(2, 10));
        AnnualAllocationService.exactly(List.of(2L, 1L), rows);
        assertThrows(BusinessException.class, () -> AnnualAllocationService.exactly(List.of(1L), rows));
        assertThrows(BusinessException.class, () -> AnnualAllocationService.exactly(List.of(1L, 1L), rows));
        assertThrows(BusinessException.class, () -> AnnualAllocationService.exactly(List.of(1L, 5L), rows));
        rows.getFirst().setStyleId(77L);
        assertThrows(BusinessException.class, () -> AnnualAllocationService.exactly(List.of(1L, 2L), rows));
    }

    /** 设置合成登录人，不使用真实会话。 */
    private static void identity(String... permissions) {
        var rights = new UserPermission();
        rights.setPermissionList(List.of(permissions));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> rights);
    }

    /** 旧版本、没有审核资格或存在实际分配时都不能撤审上游。 */
    @Test
    void cannotRevokeConsumedPlan() {
        var access = mock(AnnualAccess.class);
        var plans = mock(AnnualPlanDao.class);
        var svc = new AnnualPlanService(access, mock(AnnualSources.class), plans, mock(AnnualQuotaDao.class),
                mock(DataScopeOperations.class), mock(BizNoUtil.class), mock(PageDesignService.class));
        var doc = new AnnualPlanEntity();
        doc.setId(1L);
        doc.setStatus("APPROVED");
        doc.setVersion(2);
        when(access.plan(1L, true)).thenReturn(doc);
        when(access.used(1L)).thenReturn(true);
        var request = new AnnualPlanUpdateDTO.Action(1L, 2);
        identity("annual:plan:query", "annual:allocation:unapprove");
        assertThrows(BusinessException.class, () -> svc.unapprove(request));
        verify(access, never()).plan(anyLong(), anyBoolean());
        identity("annual:plan:query", "annual:plan:unapprove");
        assertThrows(BusinessException.class, () -> svc.unapprove(new AnnualPlanUpdateDTO.Action(1L, 1)));
        verify(access, never()).used(anyLong());
        assertThrows(BusinessException.class, () -> svc.unapprove(request));
        verify(access).used(1L);
        verifyNoInteractions(plans);
        assertEquals("APPROVED", doc.getStatus());
    }

    /** 生成后的名额禁止撤回，缺少款号建档资格不能重复生成。 */
    @Test
    void cannotUndoOrReplayRealOutputs() {
        var access = mock(AnnualAccess.class);
        var batches = mock(AnnualAllocationDao.class);
        var products = mock(ProductItemService.class);
        var service = new AnnualAllocationService(access, mock(AnnualSources.class), batches, mock(AnnualAssignmentDao.class),
                mock(DataScopeOperations.class), mock(BizNoUtil.class), mock(PageDesignService.class), products);
        var plan = new AnnualPlanEntity();
        var doc = new AnnualAllocationEntity();
        doc.setId(8L);
        doc.setVersion(3);
        doc.setStatus("APPROVED");
        var slot = row(7L, 6L);
        slot.setStyleId(4L);
        when(access.parent(8L, true)).thenReturn(plan);
        when(access.batch(8L, plan, true)).thenReturn(doc);
        when(access.lines(8L, true)).thenReturn(List.of(slot));
        identity("annual:plan:query", "annual:allocation:query", "annual:allocation:unapprove", "annual:allocation:generate");
        assertThrows(BusinessException.class, () -> service.unapprove(new AnnualAllocationUpdateDTO.Action(8L, 3)));
        verify(access).lines(8L, true);
        assertThrows(BusinessException.class, () -> service.generate(new AnnualAllocationUpdateDTO.Generate(8L, 3, List.of(7L))));
        identity("annual:plan:query", "annual:allocation:query", "annual:allocation:generate", "product:item:add", "product:item:query");
        assertThrows(BusinessException.class, () -> service.generate(new AnnualAllocationUpdateDTO.Generate(8L, 3, List.of(7L))));
        verifyNoInteractions(products, batches);
    }

    /** 不保留请求身份。 */
    @AfterEach
    void release() {
        RequestUtil.remove();
    }
}

package com.diluxue.diplus.boot.module.business.cost.share.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.business.workpay.service.WorkpayService;
import com.diluxue.diplus.boot.module.business.cost.share.domain.dto.CostShareQueryDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.boot.module.business.cost.share.dao.CostShareDao;
import com.diluxue.diplus.boot.module.business.cost.share.domain.dto.CostShareUpdateDTO;
import com.diluxue.diplus.boot.module.business.cost.share.service.CostShareService.Action;
import com.diluxue.diplus.boot.module.business.cost.share.domain.entity.CostShareEntity.Status;
import com.diluxue.diplus.boot.module.business.cost.share.domain.entity.CostShareEntity;
import com.diluxue.diplus.boot.module.business.cost.share.domain.entity.CostShareProjectEntity;
import com.diluxue.diplus.boot.module.business.cost.share.domain.vo.CostShareVO;
import java.math.BigDecimal;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

/** 验证分摊到分、调账及授权目录。 */
class CostShareServiceTest {
    /** 建立不同制造数及成本的受摊项目。 */
    private CostShareProjectEntity row(String quantity, String cost) {
        var row = new CostShareProjectEntity();
        row.setQuantity(new BigDecimal(quantity));
        row.setCost(new BigDecimal(cost));
        return row;
    }

    /** 数量分摊 -> 改为金额 -> 比较重算结果及零权重。 */
    @Test
    void recalculatesUsingDifferentBases() {
        var rows = List.of(row("1", "0"), row("2", "9000.00000001"));
        CostShareService.allocate(rows, new BigDecimal("100.00"), true);
        assertEquals(new BigDecimal("33.33"), rows.getFirst().getAllocated());
        assertEquals(new BigDecimal("66.67"), rows.getLast().getAllocated());
        CostShareService.allocate(rows, new BigDecimal("100.00"), false);
        assertEquals(new BigDecimal("0.00"), rows.getFirst().getAllocated());
        assertEquals(new BigDecimal("100.00"), rows.getLast().getAllocated());
        assertThrows(BusinessException.class, () -> CostShareService.allocate(List.of(rows.getFirst()), BigDecimal.ONE, false));
    }

    /** 检查多行小额尾差 -> 无负数且守恒。 */
    @Test
    void tinyAmountsConserveEveryCent() {
        var rows = IntStream.rangeClosed(1, 100).mapToObj(i -> row("1","1")).toList();
        for (int cents : List.of(1, 5, 50, 99, 12345)) {
            var total = BigDecimal.valueOf(cents, 2);
            CostShareService.allocate(rows, total, true);
            assertTrue(rows.stream().allMatch(row -> row.getAllocated().signum() >= 0));
            assertEquals(total, rows.stream().map(CostShareProjectEntity::getAllocated).reduce(BigDecimal.ZERO, BigDecimal::add));
        }
    }

    /** 调账金额按最终值重算 -> 重复调用不会重复扣减，非正金额拒绝。 */
    @Test
    void wagesAndAdjustmentAreIncludedOnce() {
        var doc = new CostShareEntity();
        doc.setWageAmount(new BigDecimal("235.20"));
        doc.setExpense(new BigDecimal("17.50"));
        doc.setAdjustment(new BigDecimal("-1.60"));
        CostShareService.total(doc);
        CostShareService.total(doc);
        assertEquals(new BigDecimal("251.10"), doc.getAmount());
        doc.setAdjustment(new BigDecimal("-252.70"));
        assertThrows(BusinessException.class, () -> CostShareService.total(doc));
    }

    /** 构造真实授权目录 -> 关键字段只读，录入与修改分开。 */
    @Test
    void permissionsAreSeparate() {
        var access = new FieldAccess(CostShareVO.class, CostShareVO.Create.class,
                CostShareVO.Project.class, CostShareVO.ProjectCreate.class);
        assertFalse(access.definition("costShare", "amount").editable());
        assertFalse(access.definition("costShareProject", "allocated").editable());
        assertTrue(access.definition("costShareCreate", "expense").editable());
        assertFalse(access.definition("costShare", "expense").editable());
        assertFalse(access.canView("costShare", "wageAmount"));
    }

    /** 无工资及明细查看授权 -> 序列化不能带出数字、原单和嵌套来源。 */
    @Test
    void anonymousResponseCannotRevealPayroll() {
        var access = new FieldAccess(CostShareVO.class, CostShareVO.Create.class,
                CostShareVO.Project.class, CostShareVO.ProjectCreate.class);
        var mapper = new ObjectMapper().registerModule(access.jacksonModule());
        var vo = new CostShareVO();
        vo.setId(9007199254740993L);
        vo.setWageId(10L);
        vo.setWageAmount(BigDecimal.TEN);
        vo.setAmount(BigDecimal.TEN);
        vo.setProjects(List.of(new CostShareVO.Project()));
        var node = mapper.valueToTree(vo);
        assertEquals("9007199254740993", node.get("id").asText());
        for (var key : List.of("wageId", "wageAmount", "amount", "projects")) assertFalse(node.has(key));
    }

    /** 原单已持锁时存在有效分摊 -> 工资与制单均不可撤销。 */
    @Test
    void referencesBlockBothReversals() {
        var dao = mock(CostShareDao.class);
        var service = new CostShareService(null, null, null, null, null, null, null, null, null, null, null, null);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        when(dao.wageUsed(1L)).thenReturn(true);
        when(dao.mpsUsed(2L)).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.assertWageFree(1L));
        assertThrows(BusinessException.class, () -> service.assertMpsFree(2L));
        assertDoesNotThrow(() -> service.assertWageFree(3L));
        assertDoesNotThrow(() -> service.assertMpsFree(4L));
    }

    /** 仅查询用户尝试各独立动作 -> 进入持久化前拒绝。 */
    @Test
    void queryGrantCannotWriteOrIssueVoucher() {
        var permissions = new UserPermission();
        permissions.setPermissionList(List.of("cost:share:query"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        try {
            RequestUtil.setPermissionSource(() -> permissions);
            var service = new CostShareService(null, null, null, null, null, null, null, null, null, null, null, null);
            for (var action : Action.values()) {
                assertThrows(BusinessException.class, () -> service.change(new CostShareUpdateDTO(), action));
            }
            assertThrows(BusinessException.class, () -> service.create(new CostShareUpdateDTO.Add()));
            assertThrows(BusinessException.class, () -> service.voucher(1L, true));
            assertThrows(BusinessException.class, () -> service.workbook(1L, false));
            assertThrows(BusinessException.class, () -> service.workbook(1L, true));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 审核后才能结转，作废或冲销不再允许任何写操作。 */
    @Test
    void transitionsHaveNoTerminalReplay() {
        assertTrue(CostShareService.voucherEligible("REVERSED", false));
        assertFalse(CostShareService.voucherEligible("REVERSED", true));
        assertFalse(CostShareService.voucherEligible("DRAFT", false));
        assertTrue(CostShareService.voucherEligible("POSTED", true));
        assertEquals(Status.APPROVED, Action.POST.from);
        assertEquals(Status.POSTED, Action.REVERSE.from);
        assertEquals(Status.REVERSED, Action.REVERSE.to);
        for (var action : Action.values()) {
            assertNotEquals(Status.REVERSED, action.from);
            assertNotEquals(Status.CANCELLED, action.from);
        }
    }

    /** 仅其他部门或无范围时先拒绝 -> 工资服务不可触达。 */
    @Test
    void outsideDepartmentCannotReserveWage() {
        var actor = mock(RequestUser.class);
        when(actor.getDepartmentId()).thenReturn(1L);
        var rights = new UserPermission();
        rights.setPermissionList(List.of("cost:share:query", "cost:share:add"));
        var scope = mock(DataScopeResolver.class);
        var fields = mock(FieldAccess.class);
        var payroll = mock(WorkpayService.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(scope.resolve(DataScopeTypeEnum.COST_SHARE)).thenReturn(
                new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 9L, List.of()),
                new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 9L, List.of(2L)));
        var service = new CostShareService(null, null, scope, fields, null, null, payroll, null, null, null, null, null);
        RequestUtil.setRequestUser(actor);
        try {
            RequestUtil.setPermissionSource(() -> rights);
            var draft = new CostShareUpdateDTO.Add();
            draft.setWageId(4L);
            assertThrows(BusinessException.class, () -> service.create(draft));
            assertThrows(BusinessException.class, () -> service.create(draft));
            verify(scope, times(2)).resolve(DataScopeTypeEnum.COST_SHARE);
            verifyNoInteractions(payroll);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 逐一提交无查看权的表头排序 -> 统一白名单拒绝。 */
    @Test
    void controlledHeadersBlockUnseenColumns() {
        var access = new FieldAccess(CostShareVO.class, CostShareVO.Create.class,
                CostShareVO.Project.class, CostShareVO.ProjectCreate.class);
        try (var ignored = access.activate()) {
            for (var key : List.of("number", "date", "subject", "remark", "wageAmount")) {
                var query = new CostShareQueryDTO();
                var order = new PageParam.HeaderSort();
                order.setField(key);
                order.setAsc(true);
                query.setHeaderSort(order);
                assertThrows(BusinessException.class, () -> PageUtil.validateHeaders(query));
            }
        }
    }
}

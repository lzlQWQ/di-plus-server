package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.util.HashMap;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 工价提交及审批隔离，覆盖撤权、停用流程和动态字段写保护。 */
class RatePoliciesTest {
    /** 只模拟同版本的不可变事件。 */
    private final SupplyDao dao = mock(SupplyDao.class);
    /** 工价字段权限。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 公司配置，与检验提交开关相互独立。 */
    private final AutomationService automation = mock(AutomationService.class);
    /** 只使用工价流程需要的服务依赖。 */
    private final SupplyService service = new SupplyService(dao, null, fields, null, null, null, null, null,
            null, null, null, null, null, null, null);
    /** 当前工价草稿。 */
    private final SupplyRecord rate = new SupplyRecord();

    /** 模拟操作者 -> 初始化草稿及公司配置。 */
    @BeforeEach
    void prepare() {
        // 当前经办人可查看全部审批依据。
        var user = mock(RequestUser.class);
        when(user.getUserId()).thenReturn(11L);
        RequestUtil.setRequestUser(user);
        when(fields.canView(eq("supplyRate"), anyString())).thenReturn(true);
        ReflectionTestUtils.setField(service, "automation", automation);
        // 当前草稿版本来自其他人员的上次操作。
        rate.id = 19L;
        rate.kind = SupplyKind.Rate.name();
        rate.version = 3;
        rate.status = "DRAFT";
        rate.setUpdateBy(12L);
    }

    /** 清理当前请求，避免后续测试共享审批身份。 */
    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    /** 模拟锁后命令 -> 仅检查单据状态、字段和提交人。 */
    private void action(String name) {
        ReflectionTestUtils.invokeMethod(service, "verifyRateApproval", rate, name);
    }

    /** 关闭时可直审 -> 开启后须提交 -> 失去价格查看权限后不得提交。 */
    @Test
    void requiresSubmissionOnlyWhenEnabled() {
        // 未启用流程时原审核动作不依赖新增权限。
        when(automation.get(RatePolicies.SUBMIT)).thenReturn(false);
        action("approve");
        assertThrows(BusinessException.class, () -> action("submit"));
        // 开启流程不影响普通草稿编辑。
        when(automation.get(RatePolicies.SUBMIT)).thenReturn(true);
        action("update");
        action("submit");
        for (String name : List.of("approve", "reject", "unsubmit")) {
            assertThrows(BusinessException.class, () -> action(name));
        }
        // 工价单价不可见时禁止盲目提交。
        when(fields.canView("supplyRate", "price")).thenReturn(false);
        assertThrows(BusinessException.class, () -> action("submit"));
        assertTrue(SupplyKind.Rate.verifyExtensions());
        assertFalse(SupplyKind.Rate.requiresTransfer());
    }

    /** 关闭开关后原提交仍锁定 -> 禁止重入和自审 -> 允许其他人审批或驳回。 */
    @Test
    void submittedRateDoesNotBecomeEditableWhenDisabled() {
        // 该草稿的当前版本就是提交事件。
        when(dao.submittedRates(List.of(rate))).thenReturn(List.of(rate.id));
        for (String name : List.of("update", "submit", "void")) {
            assertThrows(BusinessException.class, () -> action(name));
        }
        action("approve");
        action("reject");
        // 当前提交人有撤回权时仍可撤回，不能自己审核或驳回。
        rate.setUpdateBy(11L);
        action("unsubmit");
        assertThrows(BusinessException.class, () -> action("approve"));
        assertThrows(BusinessException.class, () -> action("reject"));
        verifyNoInteractions(automation);
        // 非草稿不能用撤回代替冲销。
        rate.status = "APPROVED";
        assertThrows(BusinessException.class, () -> action("unsubmit"));
    }

    /** 草稿禁止财审 -> 业务审核后允许一次财审 -> 已有外发时禁止撤销。 */
    @Test
    void protectsFinanceCheckAndExistingOutsourcing() {
        // 财审只看原工价的审批依据，不依赖入库或采购字段。
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service,
                "rateFinanceTransition", rate, "financeApprove"));
        rate.status = "APPROVED";
        ReflectionTestUtils.invokeMethod(service, "rateFinanceTransition", rate, "financeApprove");
        assertTrue(rate.financeChecked);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service,
                "rateFinanceTransition", rate, "financeApprove"));
        // 关联单据释放之前，财审保持不变。
        when(dao.usedRecord(rate.id)).thenReturn(true, false);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service,
                "rateFinanceTransition", rate, "financeReverse"));
        assertTrue(rate.financeChecked);
        ReflectionTestUtils.invokeMethod(service, "rateFinanceTransition", rate, "financeReverse");
        assertFalse(rate.financeChecked);
        assertEquals("APPROVED", rate.status);
        // 财审标志失权不能重审。
        when(fields.canView("supplyRate", "financeChecked")).thenReturn(false);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service,
                "rateFinanceTransition", rate, "financeApprove"));
    }

    /** 当前页批量查事件 -> 未审与已审分离 -> 字段撤权后不可回显。 */
    @Test
    void projectsOnlyAuthorizedDrafts() {
        // 混合三种状态，已审核行不参与提交查询。
        var done = new SupplyRecord();
        done.status = "APPROVED";
        done.id = 23L;
        var draft = new SupplyRecord();
        draft.status = "DRAFT";
        draft.id = 24L;
        var rows = List.of(done, rate, draft);
        var output = rows.stream().map(row -> new HashMap<String, Object>()).toList();
        // 按当前版本一次查出待审主键。
        when(dao.submittedRates(List.of(rate, draft))).thenReturn(List.of(rate.id));
        when(automation.get(RatePolicies.SUBMIT)).thenReturn(true);
        ReflectionTestUtils.invokeMethod(service, "bindSubmissions", SupplyKind.Rate, rows, output);
        assertTrue(output.getFirst().isEmpty());
        assertEquals("已提交", output.get(1).get("submitted"));
        assertEquals("未提交", output.getLast().get("submitted"));
        // 撤权不暴露提交状态，也不再查询事件。
        output.forEach(HashMap::clear);
        when(fields.canView("supplyRate", "submitted")).thenReturn(false);
        ReflectionTestUtils.invokeMethod(service, "bindSubmissions", SupplyKind.Rate, rows, output);
        assertTrue(output.stream().allMatch(HashMap::isEmpty));
        verify(dao).submittedRates(List.of(rate, draft));
    }
}

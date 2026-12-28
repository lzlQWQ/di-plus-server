package com.diluxue.diplus.boot.module.business.finance.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.service.BasicBankAccountService;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.LongStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.advance;
import static com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.payableadjust;
import static com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.receivableopening;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 财务往来来源的菜单、字段、身份、有效期和已选回显边界。
 * @author Codex
 * @since 2026/12/28
 */
class FinanceSourcesTest {
    /** 菜单授权独立于来源字段权限。 */
    private final UserPermission grants = new UserPermission();
    /** 单独撤回来源编码、名称和状态的查看权。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 供应商和加工厂来源只接受已核实的身份。 */
    private final PartnerArchiveService partners = mock(PartnerArchiveService.class);
    /** 使用锁后客户状态模拟并发停用。 */
    private final CustomerArchiveService customers = mock(CustomerArchiveService.class);
    /** 区分币种当日校验与历史回显。 */
    private final BasicCurrencyService currencies = mock(BasicCurrencyService.class);
    /** 仅在预收款入口提供账户候选。 */
    private final BasicBankAccountService accounts = mock(BasicBankAccountService.class);
    /** 科目来源失权时禁止查询共用业务表。 */
    private final SupplyDao supply = mock(SupplyDao.class);
    /** 未使用扩展查询的用例不得越过身份检查触及扩展表。 */
    private final FinanceSources sources = new FinanceSources(fields, partners, null, null, customers, currencies, accounts, supply);

    /** 执行流程：绑定普通用户 -> 赋予来源菜单 -> 默认允许查看字段。 */
    @BeforeEach
    void login() {
        // 普通账号，来源菜单与字段可分别撤销。
        RequestUtil.setRequestUser(mock(RequestUser.class));
        // 覆盖应收、币种、银行及科目四类档案。
        grants.setPermissionList(List.of("customer:archive:query", "basic:currency:query", "basic:bankaccount:query", "supply:subject:query"));
        RequestUtil.setPermissionSource(() -> grants);
        // 用例按单个字段覆盖查看权限。
        when(fields.canView(anyString(), anyString())).thenReturn(true);
    }

    /** 执行流程：清理请求身份 -> 后续用例不继承授权。 */
    @AfterEach
    void logout() {
        // 移除请求绑定和惰性加载的权限。
        RequestUtil.remove();
    }

    /** 执行流程：伪造跨入口类型与账户字段 -> 验证候选、读取和写入均不能触及来源档案。 */
    @Test
    void rejectsWrongPartnerKindAndBankAccountOutsideAdvance() {
        // 非应收入口不能按客户主键回查。
        assertTrue(sources.names(payableadjust, "partnerId", "CUSTOMER", List.of(7L), false).isEmpty());
        // 应收单禁止绑定供应商，非预收单不能选择账户。
        assertThrows(BusinessException.class, () -> sources.names(advance, "partnerId", "SUPPLIER", List.of(7L), true));
        assertThrows(BusinessException.class, () -> sources.importOptions(receivableopening, "accountId", null));
        // 错误入口在来源查询之前失败。
        verifyNoInteractions(customers, partners, accounts);
    }

    /** 执行流程：撤销档案字段或来源查询 -> 检查读取隐藏、保存及自动补齐被拒绝。 */
    @Test
    void revokedPermissionsCannotBeBypassedWithSelectedIdsOrLookups() {
        // 科目状态被隐藏时不能通过候选探测审核结果。
        when(fields.canView("supplySubject", "status")).thenReturn(false);
        assertThrows(BusinessException.class, () -> sources.options(advance, "subjectId", null, null, 7L));
        // 币种编码不可见时不允许反查原值或直接按编码合并余额。
        when(fields.canView("basicCurrency", "code")).thenReturn(false);
        assertTrue(sources.names(advance, "currencyId", null, Set.of(7L), false).isEmpty());
        assertThrows(BusinessException.class, () -> sources.currencyCode(7L));
        // 仅有名称查看权，没有查询菜单时也禁止回显。
        grants.setPermissionList(List.of());
        assertThrows(BusinessException.class, () -> sources.options(advance, "accountId", null, null, 7L));
        verifyNoInteractions(supply, currencies, accounts);
    }

    /** 执行流程：隐藏客户编码 -> 保留历史停用名称 -> 新增复查锁定状态并拒绝整单。 */
    @Test
    void historicalCustomersRespectCodePermissionAndWritesCheckLockedStatus() {
        // 同批主键重复出现时只校验一次。
        var customer = new CustomerArchiveEntity();
        customer.setId(11L);
        customer.setName("示例客户");
        customer.setCode("不可披露的编码");
        customer.setStatus(0);
        // 锁后记录已停用，历史客户仍保留名称。
        when(customers.queryBasicMapByIds(Set.of(11L))).thenReturn(Map.of(11L, customer));
        when(customers.lockByIds(Set.of(11L))).thenReturn(List.of(customer));
        when(fields.canView("customer", "code")).thenReturn(false);
        // 读取隐藏编码，绑定不允许使用已停用档案。
        assertEquals(Map.of(11L, "示例客户"), sources.names(advance, "partnerId", "CUSTOMER", List.of(11L), false));
        assertThrows(BusinessException.class, () -> sources.names(advance, "partnerId", "CUSTOMER", List.of(11L, 11L), true));
        verify(customers).lockByIds(Set.of(11L));
    }

    /** 执行流程：回查历史币种 -> 写入时复核有效期 -> 缺少任意主键拒绝。 */
    @Test
    void historicalCurrencyDoesNotRequireCurrentPeriodButWritesRequireAllKeys() {
        // 读取历史关联不允许隐式执行当日有效期校验。
        when(currencies.referenceLabels(Set.of(8L))).thenReturn(Map.of(8L, "USD · 美元"));
        assertEquals("USD · 美元", sources.names(advance, "currencyId", null, Set.of(8L), false).get(8L));
        verify(currencies, never()).verifyReference(8L);
        // 仅返回一个来源时禁止整批保存。
        when(currencies.referenceLabels(Set.of(8L, 9L))).thenReturn(Map.of(8L, "USD · 美元"));
        assertThrows(BusinessException.class, () -> sources.names(advance, "currencyId", null, List.of(9L, 8L, 9L), true));
        verify(currencies).verifyReference(8L);
        verify(currencies).verifyReference(9L);
    }

    /** 执行流程：构造超出首屏的重名选项 -> 校验选中补齐、失效隐藏及导入不截断。 */
    @Test
    void selectedAccountMustRemainInAuthorizedCandidates() {
        // 选择器使用 100 条上限，导入不能因此误判重名。
        var options = LongStream.rangeClosed(1, 104).mapToObj(i -> new SelectOptionVO(i, "收款账户")).toList();
        when(accounts.queryOptions()).thenReturn(options);
        // 已选项追加一次，不重复或伪造无权主键。
        assertEquals(104L, sources.options(advance, "accountId", null, "", 104L).getLast().getValue());
        assertEquals(100, sources.options(advance, "accountId", null, null, 5L).size());
        assertTrue(sources.options(advance, "accountId", null, "无匹配", 105L).isEmpty());
        // 导入完整匹配全部选项，交给导入器处理重名冲突。
        assertEquals(104, sources.importOptions(advance, "accountId", null).size());
    }
}

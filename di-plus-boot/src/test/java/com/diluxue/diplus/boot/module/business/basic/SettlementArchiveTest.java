package com.diluxue.diplus.boot.module.business.basic;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.dao.BasicBankAccountDao;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.dto.query.BasicBankAccountQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.entity.BasicBankAccountEntity;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.vo.BasicBankAccountExcelVO;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.vo.BasicBankAccountVO;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.service.BasicBankAccountService;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.service.impl.BasicBankAccountServiceImpl;
import com.diluxue.diplus.boot.module.business.basic.country.dao.BasicCountryDao;
import com.diluxue.diplus.boot.module.business.basic.country.domain.dto.query.BasicCountryQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.country.domain.entity.BasicCountryEntity;
import com.diluxue.diplus.boot.module.business.basic.country.domain.vo.BasicCountryExcelVO;
import com.diluxue.diplus.boot.module.business.basic.country.domain.vo.BasicCountryVO;
import com.diluxue.diplus.boot.module.business.basic.country.service.impl.BasicCountryServiceImpl;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.entity.BasicCovenantEntity;
import com.diluxue.diplus.boot.module.business.basic.covenant.service.BasicCovenantService;
import com.diluxue.diplus.boot.module.business.basic.currency.dao.BasicCurrencyDao;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.dto.query.BasicCurrencyQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.entity.BasicCurrencyEntity;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.vo.BasicCurrencyExcelVO;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.vo.BasicCurrencyVO;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
import com.diluxue.diplus.boot.module.business.basic.currency.service.impl.BasicCurrencyServiceImpl;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyReferences;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 基础档案新引用与历史引用、跨月复制、普通导出权限回归。只替换持久层和跨域协作者。 */
class SettlementArchiveTest {
    /** 不创建完整订单服务，限定于单头档案引用。 */
    @InjectMocks private OrderReferences orders;
    /** 当前操作员的来源字段权限。 */
    @Mock private FieldAccess fields;
    /** 可控制当期币种是否可引用。 */
    @Mock private BasicCurrencyService currencies;
    /** 用真实查询条件验证停用账户过滤。 */
    @Mock private BasicBankAccountService banks;
    /** 用真实查询条件验证条款启用及单据类型。 */
    @Mock private BasicCovenantService terms;
    /** 本轮月度结转所用的事务代理。 */
    @Mock private ObjectProvider<BasicCurrencyService> self;
    /** 仅模拟币种表访问。 */
    @Mock private BasicCurrencyDao rates;
    /** 每个用例独立管理模拟对象生命周期。 */
    private AutoCloseable mocks;

    /** 执行流程：初始化模拟服务 -> 加载查询元数据 -> 绑定普通用户来源权限。 */
    @BeforeEach
    void setup() {
        // 仅替换依赖，不绑定外部数据库。
        mocks = MockitoAnnotations.openMocks(this);
        // 为真实 Lambda SQL 提供列名元数据。
        var metadata = new MapperBuilderAssistant(new MybatisConfiguration(), "settlement");
        for (var type : List.of(BasicCurrencyEntity.class, BasicCountryEntity.class, BasicBankAccountEntity.class,
                BasicCovenantEntity.class, SupplyRecord.class)) {
            // 独立于 Spring 容器初始化每个来源表。
            TableInfoHelper.initTableInfo(metadata, type);
        }
        // 当前用户具备来源查询及字段查看，各例再按需收窄。
        var grants = new UserPermission();
        grants.setPermissionList(List.of("basic:currency:query", "basic:bankaccount:query", "basic:covenant:query", "supply:subject:query"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
    }

    /** 执行流程：清除当前用户 -> 释放本用例模拟对象。 */
    @AfterEach
    void close() throws Exception {
        // 避免串用其他测试的权限。
        RequestUtil.remove();
        mocks.close();
    }

    /** 执行流程：读取闰年一月整月汇率 -> 结转二月 -> 检查来源与重复执行。 */
    @Test
    void monthEndCarryPreservesSourceAndSkipsExisting() {
        // 使用真实结转逻辑，仅替换新增入口以捕获写入计划。
        var service = spy(new BasicCurrencyServiceImpl(fields, self, null));
        // 隔离环境没有 MyBatis 会话代理，显式提供链式查询所需的实体类型。
        doReturn(BasicCurrencyEntity.class).when(service).getEntityClass();
        ReflectionTestUtils.setField(service, "baseMapper", rates);
        when(self.getObject()).thenReturn(currencies);
        // 原记录是默认币种且历史汇率非整数。
        var source = new BasicCurrencyEntity();
        source.setId(41L);
        source.setCode("USD");
        source.setDefaultFlag(true);
        source.setExchangeRate(new BigDecimal("7.123456"));
        source.setBeginDate(LocalDate.of(2028, 1, 1));
        source.setEndDate(LocalDate.of(2028, 1, 31));
        // 第二次已有重合期间，不得再次写入。
        when(rates.selectList(any())).thenReturn(List.of(source));
        when(rates.overlaps(any())).thenReturn(false, true);
        var month = YearMonth.of(2028, 2);
        // 闰月最后一天是 29 号，既不溢出到三月也不复制默认标志。
        assertTrue(service.carryForward(month).getFirst().ready());
        assertFalse(service.carryForward(month).getFirst().ready());
        verify(currencies).insertPeriod(argThat(row -> row.getId() == null && !row.getDefaultFlag()
                && month.atDay(1).equals(row.getBeginDate()) && month.atEndOfMonth().equals(row.getEndDate())
                && source.getExchangeRate().equals(row.getExchangeRate())));
        // 来源历史行保留原期和原默认状态。
        assertEquals(LocalDate.of(2028, 1, 31), source.getEndDate());
        assertTrue(source.getDefaultFlag());
    }

    /** 执行流程：模拟到期 -> 验证生效首尾及锁 -> 确认订单写入复用同一校验。 */
    @Test
    void expiredCurrencyCannotBeAttached() {
        // 空结果模拟来源到期，确认确实按上海业务日两端闭区间查询。
        var service = new BasicCurrencyServiceImpl(fields, self, null);
        ReflectionTestUtils.setField(service, "baseMapper", rates);
        when(rates.selectOne(any(), eq(true))).thenAnswer(call -> {
            // 检查实际拼出的约束与绑定参数。
            LambdaQueryWrapper<?> query = call.getArgument(0);
            String sql = query.getSqlSegment();
            assertTrue(sql.contains("begin_date <=") && sql.contains("end_date >=") && sql.contains("FOR SHARE"), sql);
            assertEquals(2, query.getParamNameValuePairs().values().stream().filter(DateUtil.today()::equals).count());
            return null;
        });
        // 真实档案服务返回的过期异常须阻止创建，不能继续读取名称。
        var expired = assertThrows(BusinessException.class, () -> service.verifyReference(41L));
        verify(rates).selectOne(any(), eq(true));
        doThrow(expired).when(currencies).verifyReference(41L);
        var row = new TradeOrderEntity();
        row.setCurrencyId(41L);
        assertSame(expired, assertThrows(BusinessException.class, () -> resolve(row, null)));
        verify(currencies, never()).queryDetail(any());
    }

    /** 执行流程：模拟停用银行与条款 -> 校验锁及适用单据 -> 禁止无权来源查询。 */
    @Test
    void disabledBankAndTermCannotBeAttached() {
        // 启用过滤后没有可用银行，拒绝写入。
        var row = new TradeOrderEntity();
        row.setBankAccountId(51L);
        assertThrows(BusinessException.class, () -> resolve(row, null));
        verify(banks).getOne(argThat(query -> query.getSqlSegment().contains("disabled_flag =")
                && query.getSqlSegment().contains("FOR SHARE")));
        // 切换为条款时，还须限定档案适用单据。
        row.setBankAccountId(null);
        row.setCovenantId(61L);
        assertThrows(BusinessException.class, () -> resolve(row, null));
        verify(terms).getOne(argThat(query -> query.getSqlSegment().contains("disabled_flag =")
                && query.getSqlSegment().contains("covenant_type =") && query.getSqlSegment().contains("FOR SHARE")));
        // 撤销来源类型权限后不得再查条款。
        when(fields.canView("basicCovenant", "covenantType")).thenReturn(false);
        assertThrows(BusinessException.class, () -> resolve(row, null));
        verifyNoMoreInteractions(terms);
    }

    /** 执行流程：查询已停用科目 -> 拒绝新引用 -> 允许历史展示 -> 撤权后隐藏。 */
    @Test
    void bankSubjectRequiresApprovalAndSourceRights() {
        // 仅过滤后列表可包含停用档案，写入只查已审核。
        var dao = mock(SupplyDao.class);
        var supply = new SupplyReferences(dao, fields);
        assertThrows(BusinessException.class, () -> supply.verify(SupplyKind.Subject, 71L));
        verify(dao).selectOne(argThat(query -> query.getSqlSegment().contains("status =")
                && query.getSqlSegment().contains("FOR SHARE")
                && ((LambdaQueryWrapper<?>) query).getParamNameValuePairs().containsValue("APPROVED")));
        // 历史回显查询包含停用状态。
        supply.labels(SupplyKind.Subject, Set.of(71L));
        verify(dao).selectList(argThat(query -> query.getSqlSegment().contains("status IN")
                && ((LambdaQueryWrapper<?>) query).getParamNameValuePairs().containsValue("DISABLED")));
        // 无科目名称权时回显无值，禁止再次读取来源。
        when(fields.canView(SupplyKind.Subject.resource, "name")).thenReturn(false);
        assertTrue(supply.labels(SupplyKind.Subject, Set.of(71L)).isEmpty());
        verifyNoMoreInteractions(dao);
    }

    /** 执行流程：只授予银行科目列 -> 撤销来源权限 -> 读取导出行 -> 确认无关联值且保留独立历史文字。 */
    @Test
    void bankExportCannotRevealHiddenSubject() {
        // 目标表可见，来源权限未授予。
        var access = new FieldAccess(BasicBankAccountVO.class, BasicBankAccountExcelVO.class);
        var grant = new UserPermission();
        grant.setFieldPermissions(List.of(new UserPermission.FieldGrant("basicBankAccount", "voucherSubjectName", true, false)));
        RequestUtil.setPermissionSource(() -> grant);
        // 关联旧文字不应被当成手工历史值回退展示。
        var linked = new BasicBankAccountEntity();
        linked.setVoucherSubjectId(71L);
        linked.setVoucherSubjectName("受限旧名");
        var legacy = new BasicBankAccountEntity();
        legacy.setVoucherSubjectName("独立文本");
        // 两条记录共用真实来源权限检查及导出映射。
        var dao = mock(BasicBankAccountDao.class);
        when(dao.selectList(any())).thenReturn(List.of(linked, legacy));
        var subjects = mock(SupplyDao.class);
        var service = new BasicBankAccountServiceImpl(access);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        ReflectionTestUtils.setField(service, "supply", new SupplyReferences(subjects, access));
        ReflectionTestUtils.setField(service, "auditUsers", mock(UserService.class));
        var pages = mock(PageDesignService.class);
        when(pages.restrict(any(), anyString(), any())).thenAnswer(call -> call.getArgument(0));
        ReflectionTestUtils.setField(service, "pageFields", pages);
        // 不能用主键或旧名绕过科目授权。
        try (var ignored = access.activate()) {
            var rows = service.exportRows(new BasicBankAccountQueryDTO());
            assertNull(rows.getFirst().getVoucherSubjectName());
            assertEquals("独立文本", rows.getLast().getVoucherSubjectName());
            verifyNoInteractions(subjects);
        }
    }

    /** 执行流程：模拟编辑历史订单 -> 保留原币种、汇率、账户及正文 -> 不读取实时档案。 */
    @Test
    void unrelatedEditDoesNotRefreshArchivedValues() {
        // 模拟修改订单非关联字段，来源主键均保持不变。
        var old = new TradeOrderEntity();
        old.setCurrencyId(41L);
        old.setCurrencyName("原币种");
        old.setExchangeRate(new BigDecimal("7.12"));
        old.setBankAccountId(51L);
        old.setBankAccountName("原账户");
        old.setCovenantId(61L);
        old.setCovenantName("原模板");
        old.setTerms("原约定");
        var row = new TradeOrderEntity();
        row.setCurrencyId(old.getCurrencyId());
        row.setExchangeRate(old.getExchangeRate());
        row.setBankAccountId(old.getBankAccountId());
        row.setCovenantId(old.getCovenantId());
        row.setTerms(old.getTerms());
        // 不重读已停用或过期的档案。
        resolve(row, old);
        assertEquals("原币种", row.getCurrencyName());
        assertEquals(new BigDecimal("7.12"), row.getExchangeRate());
        assertEquals("原账户", row.getBankAccountName());
        assertEquals("原模板", row.getCovenantName());
        assertEquals("原约定", row.getTerms());
        verifyNoInteractions(banks, terms, currencies);
    }

    /** 执行流程：绑定面料采购类型 -> 调用实际订单来源解析 -> 恢复线程上下文。 */
    private void resolve(TradeOrderEntity row, TradeOrderEntity old) {
        // 按内部转单的标准上下文复核档案。
        OrderKind.FABRIC_PURCHASE.withTarget(() -> {
            // 任何异常都应中止本次保存。
            orders.resolve(row, old);
            return null;
        });
    }

    /** 执行流程：按列表范围加载两个档案 -> 投影审计四列 -> 撤销更新列授权后重新导出。 */
    @Test
    void ordinaryCountryAndCurrencyExportsFollowAuditColumns() throws Exception {
        // 注册和落盘工作簿相同的资源及导出列。
        var access = new FieldAccess(BasicCountryVO.class, BasicCountryExcelVO.class,
                BasicCurrencyVO.class, BasicCurrencyExcelVO.class);
        // 创建及更新时间刻意跨日，避免字段错位。
        var created = LocalDateTime.of(2028, 1, 31, 23, 59, 58);
        var updated = created.plusSeconds(3);
        // 模拟列表审计服务返回授权姓名，原主键禁止出现在 Excel 中。
        var users = mock(UserService.class);
        doAnswer(call -> {
            // 批次为单条样例。
            List<UserService.AuditRow> rows = call.getArgument(0);
            rows.getFirst().setCreateByName("创建员工");
            rows.getFirst().setUpdateByName("更新员工");
            return null;
        }).when(users).fillAuditNames(anyList(), anyString(), eq(false));
        // 只保留已有的单表筛选条件。
        var pages = mock(PageDesignService.class);
        when(pages.restrict(any(), anyString(), any())).thenAnswer(call -> call.getArgument(0));
        // 国家地区原记录。
        var countries = mock(BasicCountryDao.class);
        var country = new BasicCountryEntity();
        country.setCreateBy(31L);
        country.setUpdateBy(32L);
        country.setCreateTime(created);
        country.setUpdateTime(updated);
        when(countries.selectList(any())).thenReturn(List.of(country));
        var countryService = new BasicCountryServiceImpl(access);
        // 币种原记录。
        var currency = new BasicCurrencyEntity();
        currency.setCreateBy(31L);
        currency.setUpdateBy(32L);
        currency.setCreateTime(created);
        currency.setUpdateTime(updated);
        when(rates.selectList(any())).thenReturn(List.of(currency));
        var currencyService = new BasicCurrencyServiceImpl(access, self, null);
        // 使用真实导出服务和授权裁列，仅持久层与人员投影隔离。
        ReflectionTestUtils.setField(countryService, "baseMapper", countries);
        ReflectionTestUtils.setField(currencyService, "baseMapper", rates);
        for (var service : List.of(countryService, currencyService)) {
            // 与实际列表共用审计姓名服务。
            ReflectionTestUtils.setField(service, "auditUsers", users);
            ReflectionTestUtils.setField(service, "pageFields", pages);
        }
        // 两次导出分别赋权，避免在不同资源间串用授权。
        try (var ignored = access.activate()) {
            // 先只开放四个审计列，再撤回两个更新列。
            for (String resource : List.of("basicCountry", "basicCurrency")) {
                // 只给当前资源授权查看。
                var grant = new UserPermission();
                grant.setFieldPermissions(List.of("createBy", "createTime", "updateBy", "updateTime").stream()
                        .map(key -> new UserPermission.FieldGrant(resource, key, true, false)).toList());
                RequestUtil.setPermissionSource(() -> grant);
                // 两个资源使用原普通工作簿的投影入口。
                var data = "basicCountry".equals(resource) ? countryService.exportRows(new BasicCountryQueryDTO())
                        : currencyService.exportRows(new BasicCurrencyQueryDTO());
                var type = data.getFirst().getClass();
                var all = access.prepareExport(type, data);
                assertEquals(List.of(List.of("创建人"), List.of("创建时间"), List.of("更新人"), List.of("更新时间")), all.heads());
                assertEquals(List.of("创建员工", "2028-01-31 23:59:58", "更新员工", "2028-02-01 00:00:01"), all.rows().getFirst());
                // 以控制器所用的 ExcelUtil 写入真实工作簿，再从字节流读取标题与实际时间单元格。
                var response = new MockHttpServletResponse();
                ExcelUtil.exportExcel(response, "档案.xlsx", "档案", type, data);
                try (var book = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
                    // 授权的审计信息恰占四列，不能夹带人员标识。
                    var sheet = book.getSheetAt(0);
                    assertEquals(4, sheet.getRow(0).getLastCellNum());
                    assertEquals("创建人", sheet.getRow(0).getCell(0).getStringCellValue());
                    assertEquals("2028-02-01 00:00:01", sheet.getRow(1).getCell(3).getStringCellValue());
                }
                // 同一份数据在写流前重新检查授权，不得泄露更新列。
                grant.setFieldPermissions(grant.getFieldPermissions().subList(0, 2));
                var limited = access.prepareExport(type, data);
                assertEquals(List.of(List.of("创建人"), List.of("创建时间")), limited.heads());
                assertEquals(List.of("创建员工", "2028-01-31 23:59:58"), limited.rows().getFirst());
            }
        }
    }
}

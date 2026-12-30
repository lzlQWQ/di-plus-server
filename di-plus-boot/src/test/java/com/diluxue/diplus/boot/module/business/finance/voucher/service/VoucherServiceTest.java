package com.diluxue.diplus.boot.module.business.finance.voucher.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.finance.voucher.dao.VoucherDao;
import com.diluxue.diplus.boot.module.business.finance.voucher.dao.VoucherExternalClaimDao;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.entity.VoucherExternalClaimEntity;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.dto.VoucherUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.dto.VoucherQueryDTO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.vo.VoucherVO;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import java.io.IOException;
import java.util.Map;
import java.util.Collections;
import static org.mockito.Mockito.*;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.entity.VoucherLine;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.entity.VoucherSourceEntity;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.entity.VoucherEntity;
import com.diluxue.diplus.boot.module.business.finance.voucher.dao.VoucherSourceDao;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import org.springframework.dao.DuplicateKeyException;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;
import static com.diluxue.diplus.boot.module.business.finance.voucher.service.VoucherKind.*;
import static com.diluxue.diplus.boot.module.business.finance.voucher.service.VoucherKind.State.*;

/** 纯业务测试，不访问服务和外部财务软件。 */
class VoucherServiceTest {

    /**
     * 验证共表的三种授权来源。执行流程：拒绝无权和错源请求 -> 验证空集合不查表 ->
     * 各类主键分别批查，凭证追加本人范围 -> 应用只有模板详情权时拒绝账套访问。
     */
    @Test
    void referencesDistinguishCompanyConfigurationsAndScopedVouchers() {
        // 注册正式字段映射，核对逻辑删除由 MP 处理。
        ensureColumns();
        assertTrue(TableInfoHelper.getTableInfo(VoucherEntity.class).isWithLogicDelete());
        // 只有凭证使用本人范围，配置查询不能借用或改变该范围。
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(DataScopeTypeEnum.FINANCE_VOUCHER)).thenReturn(
                new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 17L, List.of()));
        // 不注入原单、分录和页面设计依赖，主档引用不应触发额外读取。
        var dao = mock(VoucherDao.class);
        var service = new VoucherService(dao, null, null, null, null, null, null, resolver,
                new DataScopeOperations(resolver), null, null, null, null);
        // 同一批 ID 分别属于三种资源，额外的第四个键模拟越界。
        var ids = List.of(101L, 102L, 103L, 104L);
        var stored = Map.of("book", 101L, "template", 102L, "voucher", 103L);
        when(dao.selectList(any())).thenAnswer(call -> {
            // 断言查询只投影主键，使用真实的类别和完整批次，凭证按创建人收窄。
            LambdaQueryWrapper<VoucherEntity> query = call.getArgument(0);
            var sql = query.getSqlSegment();
            var args = query.getParamNameValuePairs().values();
            assertEquals("id", query.getSqlSelect());
            assertTrue(sql.contains("kind =") && sql.contains("id IN"), sql);
            assertTrue(args.containsAll(ids));
            // 模拟数据库按类别命中，不按主键第一项兜底。
            var kinds = stored.keySet().stream().filter(args::contains).toList();
            assertEquals(1, kinds.size());
            var kind = kinds.getFirst();
            assertEquals("voucher".equals(kind), sql.contains("create_by ="));
            assertEquals("voucher".equals(kind), args.contains(17L));
            var row = new VoucherEntity();
            row.id = stored.get(kind);
            return List.of(row);
        });
        // 账套权限不替代模板与凭证授权。
        var grants = new UserPermission();
        grants.setPermissionList(List.of("finance:book:query"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
        try {
            // 错来源与无权的空集合也要拒绝。
            assertEquals(Set.of(PageModule.financeBook, PageModule.financeTemplate, PageModule.financeVoucher), service.referenceModules());
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.financeTradeFee, ids));
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.financeVoucher, List.of()));
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.financeTemplate, ids));
            assertTrue(service.referenceIds(PageModule.financeBook, List.of()).isEmpty());
            verifyNoInteractions(dao, resolver);
            // 同一批主键在三个入口只返回对应类别。
            grants.setPermissionList(List.of("finance:book:query", "finance:template:query", "finance:voucher:query"));
            assertEquals(List.of(101L), service.referenceIds(PageModule.financeBook, ids));
            assertEquals(List.of(102L), service.referenceIds(PageModule.financeTemplate, ids));
            verifyNoInteractions(resolver);
            assertEquals(List.of(103L), service.referenceIds(PageModule.financeVoucher, ids));
            verify(resolver).resolve(DataScopeTypeEnum.FINANCE_VOUCHER);
            // 应用仅有模板详情权，空列表的模板字段可查，账套仍须独立授权。
            RequestUtil.setOpenAccount(43L);
            RequestUtil.setOpenRouteVerifier(key -> {
                if (!"GET /openapi/accounting/template/{id}".equals(key)) throw new BusinessException(UserErrorCode.NO_PERMISSION);
            });
            assertTrue(service.referenceIds(PageModule.financeTemplate, List.of()).isEmpty());
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.financeBook, ids));
            verify(dao, times(3)).selectList(any());
        } finally {
            // 清理授权上下文，不影响已有凭证回归用例。
            RequestUtil.remove();
        }
    }

    /**
     * 合并原单长键和编号按同一顺序返回。执行流程：核对多个原单 -> 检查开放应用和旧单没有新增键 ->
     * 撤销末张原单权限时详情拒绝，不返回部分编号或主键。
     */
    @Test
    void mergedVoucherSourceKeysFollowNumbersOnlyAfterEverySourceIsVerified() {
        // 只给原单和模板相关字段查看权，不展开科目、账户及分录。
        ensureColumns();
        var fields = mock(FieldAccess.class);
        when(fields.canView("financeVoucher", "sourceId")).thenReturn(true);
        when(fields.canView("financeVoucher", "sourceType")).thenReturn(true);
        when(fields.canView("financeVoucher", "templateId")).thenReturn(true);
        when(fields.canView("financeTemplate", "sourceType")).thenReturn(true);
        when(fields.canView("financeTemplate", "name")).thenReturn(true);
        // 使用真实凭证查询和来源验证逻辑，往来单通过其服务边界模拟。
        var dao = mock(VoucherDao.class);
        var links = mock(VoucherSourceDao.class);
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(DataScopeTypeEnum.FINANCE_VOUCHER)).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 8L, List.of()));
        var service = new VoucherService(dao, null, links, null, null, null, fields, resolver,
                new DataScopeOperations(resolver), null, mock(PageDesignService.class), null, null);
        var finance = mock(FinanceService.class);
        ReflectionTestUtils.setField(service, "finance", finance);
        // 两张原单的号码排序与主键相反，按号重排会导致错配。
        var voucherRow = new VoucherEntity();
        voucherRow.id = 51L;
        voucherRow.bookId = 12L;
        voucherRow.templateId = 11L;
        voucherRow.sourceId = 9007199254740993123L;
        voucherRow.sourceType = FinanceKind.payablestatement.name();
        voucherRow.status = DRAFT.name();
        var config = new VoucherEntity();
        config.id = voucherRow.templateId;
        config.name = "应付";
        when(dao.selectOne(any())).thenReturn(voucherRow, config, voucherRow, config, voucherRow, config, voucherRow);
        var selected = List.of(voucherRow.sourceId, 9007199254740993124L).stream().map(id -> {
            // 关联记录均属于当前凭证和账套，保留实际原单键。
            var link = new VoucherSourceEntity();
            link.documentId = voucherRow.id;
            link.bookId = voucherRow.bookId;
            link.sourceId = id;
            link.sourceType = voucherRow.sourceType;
            link.released = false;
            return link;
        }).toList();
        when(links.selectList(any())).thenReturn(selected).thenReturn(selected).thenReturn(List.of()).thenReturn(selected);
        var first = new FinanceDocument();
        first.number = "Z01";
        var second = new FinanceDocument();
        second.number = "A01";
        when(finance.voucherSource(FinanceKind.payablestatement, selected.getFirst().sourceId, false, false, false)).thenReturn(first);
        when(finance.voucherSource(FinanceKind.payablestatement, selected.getLast().sourceId, false, false, false))
                .thenReturn(second, second).thenThrow(new BusinessException(UserErrorCode.NO_PERMISSION));
        // 管理端的原始单据查看权独立于应用路由。
        var grants = new UserPermission();
        grants.setPermissionList(List.of("finance:voucher:query", "finance:template:query"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        try {
            var detail = service.detail(voucher, voucherRow.id).fields();
            assertEquals(List.of("Z01", "A01"), detail.get("sourceNumbers"));
            assertEquals(List.of("9007199254740993123", "9007199254740993124"), detail.get("sourceDocumentIds"));
            // 即使下游原单路由已获授权，已有应用输出仍不加新字段。
            RequestUtil.setOpenAccount(43L);
            RequestUtil.setOpenRouteVerifier(route -> {});
            assertFalse(service.detail(voucher, voucherRow.id).fields().containsKey("sourceDocumentIds"));
            RequestUtil.setOpenAccount(null);
            // 旧单仅按表头回读，不能复用上次关联缓存。
            var legacy = service.detail(voucher, voucherRow.id).fields();
            assertEquals("9007199254740993123", legacy.get("sourceId"));
            assertFalse(legacy.containsKey("sourceDocumentIds"));
            assertThrows(BusinessException.class, () -> service.detail(voucher, voucherRow.id));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 当前和历史占用均给出相同处理方式，号码文本中的索引名不会造成误报。 */
    @Test void identifiesOnlyExternalNumberConflicts() {
        for (String key : List.of("finance_voucher.uk_voucher_external", "uk_voucher_external",
                "finance_voucher_external_claim.uk_voucher_external_owner", "uk_voucher_external_owner")) {
            assertTrue(VoucherService.duplicateExternalNumber(new DuplicateKeyException("写入失败",
                    new java.sql.SQLException("Duplicate entry 'A-1' for key '" + key + "'"))));
        }
        assertFalse(VoucherService.duplicateExternalNumber(new DuplicateKeyException(
                "Duplicate entry 'uk_voucher_external_owner' for key 'finance_voucher.uk_voucher_number'")));
        assertFalse(VoucherService.duplicateExternalNumber(new DuplicateKeyException(null)));
    }
    /** 配置和模板锁按公司共享；凭证锁必须收敛创建人范围，缺失范围拒绝。 */
    @Test void voucherLockRespectsScope() throws IOException {
        var configuration = new Configuration();
        for (var file : List.of("FinanceDocumentDao","VoucherDao")) {
            var path = "mapper/business/finance/" + file + ".xml";
            try (var input = Resources.getResourceAsStream(path)) {
                new XMLMapperBuilder(input,configuration,path,configuration.getSqlFragments()).parse();
            }
        }
        var sql = configuration.getMappedStatement(VoucherDao.class.getName()+".lock");
        var self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF,5L,List.of());
        assertTrue(sql.getBoundSql(Map.of("id",1L,"kind","voucher","dataScope",self)).getSql().contains("d.create_by"));
        assertTrue(sql.getBoundSql(Map.of("id",1L,"kind","voucher")).getSql().contains("1 = 0"));
        assertFalse(sql.getBoundSql(Map.of("id",1L,"kind","book")).getSql().contains("1 = 0"));
    }

    /** 开关关闭不产生访问；开关开启、缺制证权和无单项审核权均在锁单前拒绝。 */
    @Test void automationAndReviewCannotBorrowPermissions() {
        var config = mock(AutomationService.class);
        var dao = mock(VoucherDao.class);
        var service = new VoucherService(dao,null,null,null,config,null,null,null,null,null,null,null,null);
        var grants = new UserPermission();
        grants.setPermissionList(List.of("finance:voucher:query","finance:voucher:batchApprove"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
        try {
            when(config.get(VoucherPolicies.AUTO)).thenReturn(false,true);
            service.afterStatementApproval(18L,1);
            assertThrows(BusinessException.class,() -> service.afterStatementApproval(18L,1));
            var batch = new VoucherUpdateDTO.Batch(List.of(new VoucherUpdateDTO.Action(18L,1,null)));
            assertThrows(BusinessException.class,() -> service.batch("batchApprove",batch));
            verifyNoInteractions(dao);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 公司初次配置不允许自动制证，拒绝数字替代布尔开关。 */
    @Test void automationStartsDisabled() {
        var key = VoucherPolicies.AUTO;
        assertEquals("false",key.defaultValue());
        assertEquals("accountCheckAutoWmsOutVoucher",key.code());
        assertEquals("ext_accountCheckAutoWmsOutVoucher",key.field());
        assertThrows(IllegalArgumentException.class,() -> key.parser().apply("1"));
    }

    /** 借贷两侧独立赋值，保持原始十进制精度。 */
    private VoucherLine line(String debit, String credit) {
        var row = new VoucherLine();
        row.subjectId = 1L;
        row.debit = new BigDecimal(debit);
        row.credit = new BigDecimal(credit);
        return row;
    }

    /** 将有向本币原价与调价后金额传入模板生成。 */
    private VoucherSourceEntity source(String amount, String before) {
        var row = new VoucherSourceEntity();
        row.amount = new BigDecimal(amount);
        row.originalAmount = before == null ? null : new BigDecimal(before);
        return row;
    }

    /** 两张原单折扣与涨价方向不同 -> 每组自平 -> 不净额相抵，保留大额精度。 */
    @Test void derivesSignedAdjustmentsForEveryOrigin() {
        var config = new VoucherEntity();
        config.debitId = 1L;
        config.creditId = 2L;
        config.adjustmentId = 3L;
        var rows = VoucherService.entries(config,List.of(
                source("9007199254740993.01","9007199254740993.02"),source("5.00","4.80")));
        assertEquals(List.of(1L,3L,2L,1L,3L,2L),rows.stream().map(VoucherUpdateDTO.Line::subjectId).toList());
        assertEquals(new BigDecimal("0.01"),rows.get(1).credit());
        assertEquals(new BigDecimal("0.20"),rows.get(4).debit());
        assertEquals(new BigDecimal("9007199254740993.01"),rows.get(2).credit());
        assertEquals(new BigDecimal("5.00"),rows.getLast().credit());
        var negative = VoucherService.entries(config,List.of(source("-3.60",null),source("2.00","2.00")));
        assertEquals(List.of(2L,1L,1L,2L),negative.stream().map(VoucherUpdateDTO.Line::subjectId).toList());
        assertEquals(new BigDecimal("3.60"),negative.getFirst().debit());
        assertThrows(BusinessException.class,() -> VoucherService.entries(config,
                Collections.nCopies(67,source("2.10","2.00"))));
    }

    /** 构造只包含选单定位字段的制证请求，不模拟记录类的空值。 */
    private VoucherUpdateDTO select(Long id, Integer version, List<VoucherUpdateDTO.Source> sources) {
        return new VoucherUpdateDTO(null,null,null,null,null,null,null,1L,0,id,version,
                null,null,null,null,null,sources,null);
    }

    /** 兼容原接口并确保锁序 -> 单选多选混用、重复主键一律拒绝。 */
    @Test void selectsSourcesInDeterministicOrder() {
        var first = new VoucherUpdateDTO.Source(2L,0);
        var second = new VoucherUpdateDTO.Source(5L,3);
        assertEquals(List.of(first,second),VoucherService.orderedSources(select(null,null,List.of(second,first))));
        assertThrows(BusinessException.class,() -> VoucherService.orderedSources(select(null,null,List.of(first,first))));
        assertThrows(BusinessException.class,() -> VoucherService.orderedSources(select(5L,3,List.of(first))));
        assertEquals(List.of(second),VoucherService.orderedSources(select(5L,3,null)));
    }

    /** 在不连接数据库时登记 MyBatis-Plus 查询所需的列信息 -> 避免覆盖应用已有映射。 */
    private void ensureColumns() {
        var builder = new MapperBuilderAssistant(new MybatisConfiguration(),"voucher");
        for (var type : List.of(VoucherEntity.class,VoucherSourceEntity.class,VoucherExternalClaimEntity.class,
                VoucherLine.class,SupplyRecord.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) TableInfoHelper.initTableInfo(builder,type);
        }
    }

    /** 账套和模板的名称只在各自有权时进入分页 SQL，凭证不能借共享 DTO 探测名称。 */
    @Test
    @SuppressWarnings("unchecked")
    void nameHeadersAreLimitedToAuthorizedConfigurationPages() {
        // 只模拟分页边界，保留真实字段映射、筛选转义与排序构造。
        ensureColumns();
        var dao = mock(VoucherDao.class);
        // 测试对名称单独撤权，不得通过排序绕过。
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 空记录只检查 SQL，不读取实际业务数据。
        var service = new VoucherService(dao, null, null, null, null, null, fields, null, null, null,
                mock(PageDesignService.class), null, null);
        when(dao.selectPage(any(Page.class), any())).thenAnswer(call -> {
            // 查询区编号、启用条件和列头条件必须一起进入数据库分页。
            var wrapper = call.getArgument(1, LambdaQueryWrapper.class);
            var sql = wrapper.getSqlSegment();
            assertTrue(sql.contains("number LIKE") && sql.contains("status =") && sql.contains("name LIKE"), sql);
            assertTrue(sql.contains("ORDER BY name ASC") && sql.contains("create_time DESC") && sql.contains("id DESC"), sql);
            assertTrue(wrapper.getParamNameValuePairs().containsValue("%A\\_\\%%"));
            return new Page<VoucherEntity>();
        });
        // 同时给三个入口查询权，验证凭证入口仍会拒绝。
        var grants = new UserPermission();
        grants.setPermissionList(List.of("finance:book:query", "finance:template:query", "finance:voucher:query"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
        try {
            // 复用旧版快速搜索字段并叠加名称的查排条件。
            var input = new VoucherQueryDTO();
            input.setPageNum(1L);
            input.setPageSize(10L);
            input.setStatus("ENABLED");
            input.setKeyword("BK");
            // 下划线和百分号必须按字面量查询。
            var filter = new PageParam.HeaderFilter();
            filter.setField("name");
            filter.setValue("A_%");
            input.setHeaderFilters(List.of(filter));
            // 同值的名称必须保留稳定的次级顺序。
            var sort = new PageParam.HeaderSort();
            sort.setField("name");
            sort.setAsc(true);
            input.setHeaderSort(sort);
            service.page(book, input);
            service.page(template, input);
            assertThrows(BusinessException.class, () -> service.page(voucher, input));
            // 账套按排序和筛选分别复核，模板的同名权限不借给账套。
            when(fields.canView("financeBook", "name")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.page(book, input));
            input.setHeaderSort(null);
            assertThrows(BusinessException.class, () -> service.page(book, input));
            assertThrows(BusinessException.class, () -> service.page(voucher, input));
            // 控件列不能伪造为业务字段。
            filter.setField("choose");
            assertThrows(BusinessException.class, () -> service.page(template, input));
            verify(dao, times(2)).selectPage(any(Page.class), any());
        } finally {
            // 清理模拟登录态，避免影响后续授权断言。
            RequestUtil.remove();
        }
    }

    /** 隐藏外来号 -> 核对账套可选 -> 修改摘要、日期和账套 -> 模板绑定或字段缺权时拒绝。 */
    @Test void importedDraftKeepsItsKeyWithoutBlockingAuthorizedChanges() {
        // 使用与真实详情一致的授权投影和共享账套读取。
        ensureColumns();
        // 模拟有权查询的共享账套。
        var dao = mock(VoucherDao.class);
        // 仅隐藏外来号和分录，保留本次编辑的单头字段。
        var fields = mock(FieldAccess.class);
        // 不触发真实账务写入。
        var service = new VoucherService(dao,null,null,null,null,null,fields,null,null,null,null,null,null);
        // 使用普通编辑用户，避免依赖管理员豁免。
        var grants = new UserPermission();
        grants.setPermissionList(List.of("finance:book:query","finance:voucher:query","finance:voucher:update"));
        // 凭证 A001 已占用 4 号账套，当前用户没有其编号查看权。
        var draft = new VoucherEntity();
        draft.id = 55L;
        draft.bookId = 4L;
        draft.status = DRAFT.name();
        draft.externalNo = "A001";
        // 读取授权和修改授权分别控制，隐藏列不出现在详情。
        when(fields.canView(anyString(),anyString())).thenReturn(true);
        when(fields.canView(voucher.resource,"externalNo")).thenReturn(false);
        when(fields.canView(voucher.resource,"lines")).thenReturn(false);
        when(fields.canEdit(anyString(),anyString())).thenReturn(true);
        when(dao.selectOne(any())).thenReturn(new VoucherEntity());
        // 当前请求仅具备上面列明的操作权。
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
        try {
            // 不暴露外来号也可按账套自身权限选择。
            VoucherVO detail = ReflectionTestUtils.invokeMethod(service,"project",voucher,draft,true);
            assertFalse(detail.fields().containsKey("externalNo"));
            assertEquals(Boolean.FALSE, detail.fields().get("bookLocked"));
            // 提交原账套与可改字段，核对日期和摘要生效且外来号不变。
            var edit = new VoucherUpdateDTO(55L,0,null,4L,null,null,null,null,null,null,null,
                    null,LocalDate.of(2026,12,30),"修订摘要",null,null,null,null);
            ReflectionTestUtils.invokeMethod(service,"patch",voucher,draft,edit,false);
            assertEquals(edit.date(),draft.date);
            assertEquals(edit.remark(),draft.remark);
            assertEquals("A001",draft.externalNo);
            // 换账套只改变账套本身，不改变外来号。
            var move = new VoucherUpdateDTO(55L,0,null,5L,null,null,null,null,null,null,null,
                    null,null,null,null,null,null,null);
            ReflectionTestUtils.invokeMethod(service,"patch",voucher,draft,move,false);
            assertEquals(5L,draft.bookId);
            assertEquals("A001",draft.externalNo);
            // 模板生成的凭证和手工草稿分开判断。
            draft.externalNo = null;
            draft.templateId = 2L;
            assertThrows(BusinessException.class,() -> ReflectionTestUtils.invokeMethod(service,"patch",voucher,draft,edit,false));
            assertEquals(5L,draft.bookId);
            // 手工草稿允许正常换账套，撤销字段权后仍然不能改。
            draft.templateId = null;
            detail = ReflectionTestUtils.invokeMethod(service,"project",voucher,draft,true);
            assertEquals(Boolean.FALSE,detail.fields().get("bookLocked"));
            ReflectionTestUtils.invokeMethod(service,"patch",voucher,draft,edit,false);
            assertEquals(4L,draft.bookId);
            draft.externalNo = "A001";
            when(fields.canEdit(voucher.resource,"bookId")).thenReturn(false);
            detail = ReflectionTestUtils.invokeMethod(service,"project",voucher,draft,true);
            assertFalse(detail.fields().containsKey("bookLocked"));
            assertThrows(BusinessException.class,() -> ReflectionTestUtils.invokeMethod(service,"patch",voucher,draft,move,false));
            assertEquals(4L,draft.bookId);
        } finally {
            // 避免测试用户污染其他用例。
            RequestUtil.remove();
        }
    }

    /** 外来凭证首次占用 -> 跨账套保存 -> 换回时复用旧占用 -> 作废时释放两笔。 */
    @Test void externalClaimsFollowTheWholeDraftAcrossBooks() {
        // 注册内置查询依赖的实体列名，不连接数据库。
        ensureColumns();
        // 父单和占用分别验证，避免只有子表通过而主表失败。
        var dao = mock(VoucherDao.class);
        var claims = mock(VoucherExternalClaimDao.class);
        var service = new VoucherService(dao,null,null,claims,null,null,null,null,
                mock(DataScopeOperations.class),null,null,null,null);
        // 父单和占用均成功，下面分别核对真实写入次数和内容。
        when(dao.insert(any(VoucherEntity.class))).thenReturn(1);
        when(dao.update(any(VoucherEntity.class),any())).thenReturn(1);
        when(claims.insert(any(VoucherExternalClaimEntity.class))).thenReturn(1);
        when(claims.update(any(VoucherExternalClaimEntity.class),any())).thenReturn(1);
        // 初次保存时由主单关联到 4 号账套。
        var draft = new VoucherEntity();
        draft.id = 55L;
        draft.status = DRAFT.name();
        draft.bookId = 4L;
        draft.externalNo = "A001";
        ReflectionTestUtils.invokeMethod(service,"persist",voucher,draft,null,null);
        // 捕获原始占用并模拟持久化后的主键及版本。
        var capture = ArgumentCaptor.forClass(VoucherExternalClaimEntity.class);
        verify(claims).insert(capture.capture());
        var original = capture.getValue();
        assertEquals(55L,original.documentId);
        assertEquals(4L,original.bookId);
        assertEquals("A001",original.externalNo);
        assertFalse(original.released);
        assertEquals(0,original.version);
        original.id = 12L;
        // 原占用必须保留，新账套独立占用。
        when(claims.selectList(any())).thenReturn(List.of(original));
        draft.bookId = 5L;
        ReflectionTestUtils.invokeMethod(service,"persist",voucher,draft,DRAFT.name(),4L);
        verify(claims,times(2)).insert(capture.capture());
        var second = capture.getValue();
        assertEquals(5L,second.bookId);
        assertEquals(55L,second.documentId);
        assertEquals("A001",second.externalNo);
        second.id = 13L;
        // A 到 B 再回到 A，以及随后修改普通字段，都不能重复登记或提前释放。
        when(claims.selectList(any())).thenReturn(List.of(original,second));
        draft.bookId = 4L;
        ReflectionTestUtils.invokeMethod(service,"persist",voucher,draft,DRAFT.name(),5L);
        ReflectionTestUtils.invokeMethod(service,"persist",voucher,draft,DRAFT.name(),4L);
        verify(claims,times(2)).insert(any(VoucherExternalClaimEntity.class));
        verify(claims,times(2)).selectList(any());
        verify(claims,never()).update(any(VoucherExternalClaimEntity.class),any());
        // 作废按历史行各自的版本释放，单次修改不能命中其他凭证。
        draft.status = VOID.name();
        second.version = 2;
        ReflectionTestUtils.invokeMethod(service,"persist",voucher,draft,DRAFT.name(),4L);
        var released = ArgumentCaptor.forClass(VoucherExternalClaimEntity.class);
        verify(claims,times(2)).update(released.capture(),any());
        assertEquals(List.of(0,2),released.getAllValues().stream().map(row -> row.version).toList());
        assertTrue(released.getAllValues().stream().allMatch(row -> row.released));
    }

    /** 主单版本失败 -> 不写占用；旧占用丢失、目标重复或部分释放失败 -> 拒绝整个保存。 */
    @Test void externalClaimsRejectParentConflictsMissingOwnersAndReleaseFailures() {
        // 模拟主单首次乐观锁冲突，后续主单通过后才访问占用表。
        ensureColumns();
        var dao = mock(VoucherDao.class);
        var claims = mock(VoucherExternalClaimDao.class);
        var service = new VoucherService(dao,null,null,claims,null,null,null,null,
                mock(DataScopeOperations.class),null,null,null,null);
        when(dao.update(any(VoucherEntity.class),any())).thenReturn(0,1);
        // 旧账套为 4，新账套为 5，同一凭证只使用一个外来号。
        var draft = new VoucherEntity();
        draft.id = 55L;
        draft.status = DRAFT.name();
        draft.bookId = 5L;
        draft.externalNo = "A001";
        assertThrows(BusinessException.class,() ->
                ReflectionTestUtils.invokeMethod(service,"persist",voucher,draft,DRAFT.name(),4L));
        verifyNoInteractions(claims);
        // 原账套没有占用时不能静默补到另一个账套。
        assertThrows(BusinessException.class,() ->
                ReflectionTestUtils.invokeMethod(service,"persist",voucher,draft,DRAFT.name(),4L));
        verify(claims,never()).insert(any(VoucherExternalClaimEntity.class));
        // 同号已被另一张有效凭证占用，数据冲突不能把数据库原文返回给用户。
        var old = new VoucherExternalClaimEntity();
        old.id = 12L;
        old.bookId = 4L;
        old.externalNo = "A001";
        old.version = 0;
        when(claims.selectList(any())).thenReturn(List.of(old));
        when(claims.insert(any(VoucherExternalClaimEntity.class))).thenThrow(new DuplicateKeyException("A001"));
        var conflict = assertThrows(BusinessException.class,() ->
                ReflectionTestUtils.invokeMethod(service,"persist",voucher,draft,DRAFT.name(),4L));
        assertFalse(conflict.getMessage().contains("A001"));
        verify(claims).insert(any(VoucherExternalClaimEntity.class));
        // 第二笔释放冲突须抛出异常交由事务回滚。
        var latest = new VoucherExternalClaimEntity();
        latest.id = 13L;
        latest.bookId = 5L;
        latest.externalNo = "A001";
        latest.version = 0;
        when(claims.selectList(any())).thenReturn(List.of(old,latest));
        when(claims.update(any(VoucherExternalClaimEntity.class),any())).thenReturn(1,0);
        draft.status = VOID.name();
        assertThrows(BusinessException.class,() ->
                ReflectionTestUtils.invokeMethod(service,"persist",voucher,draft,DRAFT.name(),5L));
        verify(claims,times(2)).update(any(VoucherExternalClaimEntity.class),any());
    }

    /** 反向切换仍按账套主键升序锁定 -> 原账套或目标账套停用时均拒绝。 */
    @Test void switchChecksBothBooksInConsistentOrder() {
        // 限定为账套核验，停用配置必须在任何主单更新前拒绝。
        ensureColumns();
        var dao = mock(VoucherDao.class);
        var fields = mock(FieldAccess.class);
        var service = new VoucherService(dao,null,null,null,null,null,fields,null,null,null,null,null,null);
        var draft = new VoucherEntity();
        draft.bookId = 5L;
        draft.externalNo = "A001";
        // 4 号已启用，5 号已停用。先验证原账套停用，再交换目标验证目标停用。
        var available = new VoucherEntity();
        available.status = ENABLED.name();
        var disabled = new VoucherEntity();
        disabled.status = DISABLED.name();
        when(dao.lock(eq(book.name()),anyLong(),isNull())).thenReturn(1L);
        when(dao.selectOne(any())).thenReturn(available,disabled,available,disabled);
        when(fields.canView(anyString(),anyString())).thenReturn(true);
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(actor);
        RequestUtil.setPermissionSource(UserPermission::new);
        try {
            // 互换的两个请求必须按同一顺序锁定两个账套。
            assertThrows(BusinessException.class,() -> ReflectionTestUtils.invokeMethod(service,"verify",voucher,draft,true,4L));
            draft.bookId = 4L;
            assertThrows(BusinessException.class,() -> ReflectionTestUtils.invokeMethod(service,"verify",voucher,draft,true,5L));
            var order = inOrder(dao);
            for (int attempt = 0; attempt < 2; attempt++) {
                order.verify(dao).lock(book.name(),4L,null);
                order.verify(dao).lock(book.name(),5L,null);
            }
            verify(dao,never()).update(any(VoucherEntity.class),any());
        } finally {
            // 不将临时身份带入后续测试。
            RequestUtil.remove();
        }
    }

    /** 多选按稳定顺序锁定 -> 第二张跨日、过期、失权或已占用均须在发号前拒绝。 */
    @Test void secondOriginMustBeVisibleCurrentAndOnTheSameDay() {
        ensureColumns();
        // 用实际的制证入口，模拟受控的科目、模板及来源服务。
        var dao = mock(VoucherDao.class);
        var links = mock(VoucherSourceDao.class);
        var supply = mock(SupplyDao.class);
        var fields = mock(FieldAccess.class);
        var scope = mock(DataScopeResolver.class);
        var numbers = mock(BizNoUtil.class);
        var service = new VoucherService(dao,null,links,null,null,supply,fields,scope,null,numbers,
                mock(PageDesignService.class),null,null);
        var finance = mock(FinanceService.class);
        ReflectionTestUtils.setField(service,"finance",finance);
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        when(actor.getDepartmentId()).thenReturn(5L);
        when(scope.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL,5L,List.of()));
        when(fields.canView(anyString(),anyString())).thenReturn(true);
        when(fields.canEdit(anyString(),anyString())).thenReturn(true);
        // 已启用的应付模板依赖有效账套和两项审核科目。
        var config = new VoucherEntity();
        config.id = 1L;
        config.status = ENABLED.name();
        config.version = 0;
        config.sourceType = FinanceKind.payablestatement.name();
        config.bookId = 4L;
        config.debitId = 10L;
        config.creditId = 11L;
        var account = new VoucherEntity();
        account.status = ENABLED.name();
        when(dao.lock(anyString(),anyLong(),isNull())).thenReturn(1L);
        when(dao.selectOne(any())).thenAnswer(call -> {
            // 多次尝试共用同一组配置，区分模板与账套，不依赖查询次数。
            LambdaQueryWrapper<VoucherEntity> query = call.getArgument(0);
            query.getSqlSegment();
            return query.getParamNameValuePairs().containsValue(template.name()) ? config : account;
        });
        var debit = new SupplyRecord();
        debit.id = 10L;
        var credit = new SupplyRecord();
        credit.id = 11L;
        when(supply.lock(anyLong())).thenReturn(1L);
        when(supply.selectList(any())).thenReturn(List.of(debit,credit));
        // 刻意反向选单，确保先锁定主键较小的原单。
        var request = select(null,null,List.of(new VoucherUpdateDTO.Source(5L,3),new VoucherUpdateDTO.Source(2L,0)));
        var first = new FinanceDocument();
        first.version = 0;
        first.date = LocalDate.of(2026,12,29);
        first.baseAmount = BigDecimal.ONE;
        var last = new FinanceDocument();
        last.version = 3;
        last.date = first.date.plusDays(1);
        last.baseAmount = BigDecimal.TEN;
        when(finance.voucherSource(FinanceKind.payablestatement,2L,true,false,false)).thenReturn(first);
        when(finance.voucherSource(FinanceKind.payablestatement,5L,true,false,false))
                .thenReturn(last,last).thenThrow(new BusinessException(UserErrorCode.NO_PERMISSION)).thenReturn(last);
        RequestUtil.setRequestUser(actor);
        RequestUtil.setPermissionSource(UserPermission::new);
        try {
            assertThrows(BusinessException.class,() -> service.save(voucher,"generate",request));
            last.date = first.date;
            last.version = 4;
            assertThrows(BusinessException.class,() -> service.save(voucher,"generate",request));
            assertThrows(BusinessException.class,() -> service.save(voucher,"generate",request));
            var order = inOrder(finance);
            for (int attempt = 0; attempt < 3; attempt++) {
                order.verify(finance).voucherSource(FinanceKind.payablestatement,2L,true,false,false);
                order.verify(finance).voucherSource(FinanceKind.payablestatement,5L,true,false,false);
            }
            verifyNoInteractions(links,numbers);
            // 两张单均已核权且版本有效。旧凭证的首单另有其人，仅末单 5 在未释放关联中命中。
            last.version = 3;
            when(links.exists(any(Wrapper.class))).thenAnswer(call -> {
                LambdaQueryWrapper<VoucherSourceEntity> query = call.getArgument(0);
                var sql = query.getSqlSegment();
                var args = query.getParamNameValuePairs().values();
                assertTrue(sql.contains("book_id =") && sql.contains("source_type =")
                        && sql.contains("source_id IN") && sql.contains("released ="),sql);
                assertEquals(5,args.size());
                assertTrue(args.containsAll(List.of(4L,FinanceKind.payablestatement.name(),2L,5L,false)));
                return true;
            }).thenReturn(false);
            assertThrows(BusinessException.class,() -> service.save(voucher,"generate",request));
            verify(dao).exists(any(Wrapper.class));
            verify(links).exists(any(Wrapper.class));
            verifyNoInteractions(numbers);
            // 占用解除后若会话已失效，仍不得抢先占用 Redis 号位。
            var expired = new BusinessException(UserErrorCode.NO_PERMISSION);
            RequestUtil.setSessionVerifier(() -> { throw expired; });
            assertSame(expired,assertThrows(BusinessException.class,() -> service.save(voucher,"generate",request)));
            verifyNoInteractions(numbers);
            RequestUtil.setSessionVerifier(null);
            // 会话有效且关联已释放时可继续发号。以本地异常标记发号边界，不插入实际凭证。
            var reached = new IllegalStateException("已到发号边界");
            when(numbers.generateOrderNo(voucher.numbering)).thenThrow(reached);
            assertSame(reached,assertThrows(IllegalStateException.class,() -> service.save(voucher,"generate",request)));
            verify(links,times(3)).exists(any(Wrapper.class));
            verify(links,never()).insert(any(VoucherSourceEntity.class));
            verify(dao,never()).insert(any(VoucherEntity.class));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 表头没有命中时仍拦截其他合并来源 -> 释放后允许原单冲销。 */
    @Test void reverseRequiresAllSourceReservationsReleased() {
        ensureColumns();
        var dao = mock(VoucherDao.class);
        var links = mock(VoucherSourceDao.class);
        var service = new VoucherService(dao,null,links,null,null,null,null,null,null,null,null,null,null);
        when(links.exists(any(Wrapper.class))).thenReturn(true,false);
        assertThrows(BusinessException.class,() -> service.requireReleased(77L));
        assertDoesNotThrow(() -> service.requireReleased(77L));
        verify(links,times(2)).exists(any(Wrapper.class));
    }

    /** 多行精确求和 -> 借贷一致，可超过 JS 安全整数。 */
    @Test void exactBalance() {
        assertEquals(new BigDecimal("9007199254740993.30"),VoucherService.balance(List.of(
                line("9007199254740993.10","0"),line("0.20","0"),line("0","9007199254740993.30"))));
    }

    /** 非法方向或差一分 -> 拒绝整张凭证。 */
    @Test void rejectsUnbalancedOrInvalidLines() {
        for (var row : List.of(line("1","1"),line("0","0"),line("-1","0"),line("1.01","0"))) {
            assertThrows(BusinessException.class,() -> VoucherService.balance(List.of(row,line("0","1"))));
        }
    }

    /** 模拟拒绝 -> 重试 -> 撤回 -> 反审核 -> 作废。 */
    @Test void uploadIsReversibleAndRetryRequiresFailure() {
        assertEquals(FAILED,VoucherService.next(voucher,"APPROVED","upload",true));
        assertEquals(UPLOADED,VoucherService.next(voucher,"FAILED","retry",false));
        assertEquals(APPROVED,VoucherService.next(voucher,"UPLOADED","withdraw",false));
        assertEquals(DRAFT,VoucherService.next(voucher,"APPROVED","batchUnapprove",false));
        assertEquals(VOID,VoucherService.next(voucher,"DRAFT","void",false));
        for (var action : List.of("upload","retry","unapprove","void","batchApprove","disable")) {
            assertThrows(BusinessException.class,() -> VoucherService.next(voucher,"UPLOADED",action,false));
        }
        assertThrows(BusinessException.class,() -> VoucherService.next(book,"DRAFT","approve",false));
    }
}

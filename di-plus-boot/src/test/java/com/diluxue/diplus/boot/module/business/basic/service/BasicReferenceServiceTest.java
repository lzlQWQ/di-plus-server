package com.diluxue.diplus.boot.module.business.basic.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicAgreementEntity;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicCapacityEntity;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicContractPartyEntity;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicContractTitleEntity;
import com.diluxue.diplus.boot.module.business.basic.contract.service.BasicAgreementService;
import com.diluxue.diplus.boot.module.business.basic.contract.service.BasicCapacityService;
import com.diluxue.diplus.boot.module.business.basic.contract.service.BasicContractPartyService;
import com.diluxue.diplus.boot.module.business.basic.contract.service.BasicContractTitleService;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.entity.BasicFreightEntity;
import com.diluxue.diplus.boot.module.business.basic.freight.service.BasicFreightService;
import com.diluxue.diplus.boot.module.business.basic.pallet.dao.PalletDao;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.entity.PalletEntity;
import com.diluxue.diplus.boot.module.business.basic.pallet.service.PalletService;
import com.diluxue.diplus.boot.module.business.basic.paymethod.dao.BasicPayMethodDao;
import com.diluxue.diplus.boot.module.business.basic.paymethod.domain.entity.BasicPayMethodEntity;
import com.diluxue.diplus.boot.module.business.basic.purpose.dao.BasicPurposeDao;
import com.diluxue.diplus.boot.module.business.basic.purpose.domain.entity.BasicPurposeEntity;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.entity.BasicTradeEntity;
import com.diluxue.diplus.boot.module.business.basic.trade.service.BasicTradeService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 按真实实体元数据离线核对基础档案引用的批量查询、逻辑删除、部门和仓库访问条件。
 *
 * @author Codex
 * @since 2026/12/30
 */
class BasicReferenceServiceTest {
    /** 同一组主键用于不同来源，归属必须由服务决定。 */
    private static final List<Long> KEYS = List.of(701L, 702L);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final BasicAgreementService agreements = mock(BasicAgreementService.class);
    private final BasicCapacityService capacities = mock(BasicCapacityService.class);
    private final BasicContractPartyService parties = mock(BasicContractPartyService.class);
    private final BasicContractTitleService titles = mock(BasicContractTitleService.class);
    private final BasicFreightService freight = mock(BasicFreightService.class);
    private final BasicPayMethodDao methods = mock(BasicPayMethodDao.class);
    private final BasicPurposeDao purposes = mock(BasicPurposeDao.class);
    private final BasicTradeService trade = mock(BasicTradeService.class);
    private final PalletDao pallets = mock(PalletDao.class);
    /** 范围生成使用正式实现，仓储、合同服务只替代末端 I/O。 */
    private final BasicReferenceService service = new BasicReferenceService(agreements, capacities, parties, titles,
            freight, methods, purposes, trade, new DataScopeOperations(resolver));

    /** 逐实体初始化 MyBatis 元数据 -> 核实九张表都自动过滤逻辑删除。 */
    @BeforeAll
    static void initEntities() {
        for (var type : List.of(BasicAgreementEntity.class, BasicCapacityEntity.class, BasicContractPartyEntity.class,
                BasicContractTitleEntity.class, BasicFreightEntity.class, BasicPayMethodEntity.class, BasicPurposeEntity.class,
                BasicTradeEntity.class, PalletEntity.class)) {
            // Lambda 列解析与生产代码共用真实实体注解，不需连接数据库。
            var metadata = TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getName()), type);
            assertTrue(metadata.isWithLogicDelete(), type.getName());
        }
    }

    /** 清除本轮授予的应用身份 -> 清空该线程的权限提供器。 */
    @AfterEach
    void clearContext() {
        RequestUtil.setRequestUser(null);
        RequestUtil.setPermissionSource(null);
    }

    /** 限定只取 id → 两个真实键都必须绑定到 SQL -> 确认不加写锁。 */
    private static boolean bounded(Wrapper<?> query, Object... values) {
        // 先渲染 SQL 让 Lambda 查询参数进入参数表。
        var sql = query.getSqlSegment();
        assertEquals("id", query.getSqlSelect());
        assertTrue(sql.contains("id IN") && !sql.contains("FOR UPDATE"), sql);
        // 额外值只能来自应执行的授权范围。
        var params = ((LambdaQueryWrapper<?>) query).getParamNameValuePairs().values();
        assertTrue(params.containsAll(KEYS) && params.containsAll(List.of(values)), sql);
        return true;
    }

    /** 原档目录无选中行 -> 不读取任何记录；错源入口 -> 必须拒绝。 */
    @Test
    void emptyAndForeignSourcesNeverHitStorage() {
        // 普通资料和带部门范围档案都已登记，托盘由自身服务独立处理。
        assertEquals(8, service.referenceModules().size());
        for (var source : service.referenceModules()) {
            assertTrue(service.referenceIds(source, List.of()).isEmpty());
        }
        assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.basicPallet, KEYS));
        verifyNoInteractions(agreements, capacities, parties, titles, freight, trade, methods, purposes, resolver);
    }

    /** 原档按部门限制协议、按本人限制产能 -> 越权行不得由传入集合补回。 */
    @Test
    void contractsUseDetailScopeBeforeProjectingKeys() {
        // 授权范围彼此独立，故意为两个来源设置不同的部门和用户。
        when(resolver.resolve(DataScopeTypeEnum.BASIC_AGREEMENT))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 3L, List.of(41L)));
        when(resolver.resolve(DataScopeTypeEnum.BASIC_CAPACITY))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 62L, List.of()));
        // 模拟范围过滤后只剩一个主键。
        var visible = new BasicAgreementEntity();
        visible.setId(702L);
        when(agreements.list(any(Wrapper.class))).thenReturn(List.of(visible));
        assertEquals(List.of(702L), service.referenceIds(PageModule.basicAgreement, KEYS));
        assertTrue(service.referenceIds(PageModule.basicCapacity, KEYS).isEmpty());
        // 同一批量查询里同时包含主键和正确范围条件。
        verify(agreements).list(argThat((Wrapper<BasicAgreementEntity> q) ->
                bounded(q, 41L) && q.getSqlSegment().contains("department_id")));
        verify(capacities).list(argThat((Wrapper<BasicCapacityEntity> q) ->
                bounded(q, 62L) && q.getSqlSegment().contains("create_by")));
        verifyNoMoreInteractions(agreements, capacities);
    }

    /** 六个无部门范围的档案传入同键 -> 各自仅查一次本表主键；无结果不补值。 */
    @Test
    void independentArchivesOnlyUseTheirOwnIds() {
        for (var module : List.of(PageModule.basicContractTitle, PageModule.basicContractParty, PageModule.basicFreight,
                PageModule.basicTrade, PageModule.basicPurpose, PageModule.basicPayMethod)) {
            assertTrue(service.referenceIds(module, KEYS).isEmpty());
        }
        // 验证没有从公司、结算用途名称、运输方式或付款分类反查其他来源。
        verify(parties).list(argThat((Wrapper<BasicContractPartyEntity> q) -> bounded(q)));
        verify(titles).list(argThat((Wrapper<BasicContractTitleEntity> q) -> bounded(q)));
        verify(freight).list(argThat((Wrapper<BasicFreightEntity> q) -> bounded(q)));
        verify(trade).list(argThat((Wrapper<BasicTradeEntity> q) -> bounded(q)));
        verify(methods).selectList(argThat(q -> bounded(q)));
        verify(purposes).selectList(argThat(q -> bounded(q)));
        verifyNoMoreInteractions(parties, titles, freight, trade, methods, purposes);
        verifyNoInteractions(resolver);
    }

    /** 仓库可查时限制指定仓 -> 撤权后仅允许未绑定仓库的托盘，始终叠加托盘范围。 */
    @Test
    void palletsDoNotInheritWarehouseAccessFromPalletPermission() {
        // 使用正式托盘过滤逻辑，其他协作者故意不提供，禁止沿用托盘详情逐行读单据。
        var service = new PalletService(pallets, null, null, null, null, null, new DataScopeOperations(resolver),
                resolver, null, null, null, null);
        assertEquals(Set.of(PageModule.basicPallet), service.referenceModules());
        assertTrue(service.referenceIds(PageModule.basicPallet, List.of()).isEmpty());
        verifyNoInteractions(resolver, pallets);
        // 分离操作范围和查看范围，仅设置可查仓库 51。
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 3L, List.of(), null, List.of(51L)));
        when(resolver.read(DataScopeTypeEnum.BASIC_PALLET))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 3L, List.of()));
        var auth = new UserPermission();
        auth.setPermissionList(List.of("basic:warehouse:query"));
        RequestUtil.setOpenAccount(27L);
        RequestUtil.setPermissionSource(() -> auth);
        // 有仓库查询权时，按当前可见仓库与托盘本身取交集。
        service.referenceIds(PageModule.basicPallet, KEYS);
        verify(pallets).selectList(argThat(q -> bounded(q, 3L, 51L) && q.getSqlSegment().contains("warehouse_id IN")
                && q.getSqlSegment().contains("create_by")));
        // 撤回仓库查询权，即使仓库范围仍记有 51 也不能再命中。
        clearInvocations(pallets);
        auth.setPermissionList(List.of());
        service.referenceIds(PageModule.basicPallet, KEYS);
        verify(pallets).selectList(argThat(q -> bounded(q, 3L) && q.getSqlSegment().contains("warehouse_id IS NULL")
                && !q.getSqlSegment().contains("warehouse_id IN")));
    }
}

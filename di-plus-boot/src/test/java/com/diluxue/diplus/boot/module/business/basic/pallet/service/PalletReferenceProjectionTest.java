package com.diluxue.diplus.boot.module.business.basic.pallet.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import com.diluxue.diplus.boot.module.business.basic.pallet.dao.PalletDao;
import com.diluxue.diplus.boot.module.business.basic.pallet.dao.PalletLineDao;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.dto.PalletQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.entity.PalletEntity;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.entity.PalletLineEntity;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.vo.PalletVO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.stock.packing.domain.vo.PackingVO;
import com.diluxue.diplus.boot.module.business.stock.packing.service.PackingService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 托盘只读来源键必须保留分组身份，不能绕开原始来源或扩展开放应用合同。
 *
 * @author Codex
 * @since 2026/12/30
 */
class PalletReferenceProjectionTest {
    private final PalletDao pallets = mock(PalletDao.class);
    private final PalletLineDao lines = mock(PalletLineDao.class);
    private final BasicWarehouseDao warehouses = mock(BasicWarehouseDao.class);
    private final BasicLocationDao locations = mock(BasicLocationDao.class);
    private final PackingService packing = mock(PackingService.class);
    private final PageDesignService design = mock(PageDesignService.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final PalletService service = new PalletService(pallets, lines, warehouses, locations, packing, design,
            new DataScopeOperations(resolver), resolver, fields, mock(UserService.class), null, null);

    /** 初始化托盘和箱贴元数据 -> 每例从全部授权开始，再按场景撤回字段权。 */
    @BeforeEach
    void setup() {
        var metadata = new MapperBuilderAssistant(new MybatisConfiguration(), "pallet-projection");
        TableInfoHelper.initTableInfo(metadata, PalletEntity.class);
        TableInfoHelper.initTableInfo(metadata, PalletLineEntity.class);
        var all = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of());
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(all);
        when(resolver.read(DataScopeTypeEnum.BASIC_PALLET)).thenReturn(all);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(design.restrict(any(), anyString(), any())).thenAnswer(call -> call.getArgument(0));
    }

    /** 清理模拟应用账号 -> 同步清除路由验证器。 */
    @AfterEach
    void clearOpenAccount() {
        RequestUtil.setRequestUser(null);
    }

    /** 构造已分配仓库的托盘 -> 明确指定键和汇总，杜绝从名称定位。 */
    private PalletEntity row(Long location) {
        var row = new PalletEntity();
        row.setId(21L);
        row.setWarehouseId(3L);
        row.setLocationId(location);
        row.setBoxCount(1);
        row.setQuantity(4);
        return row;
    }

    /** 同名不同库位各自带键 -> 错仓的记录不得带库位键 -> 开放请求仍仅返回原有名称汇总。 */
    @Test
    void reportProjectsOnlyVisibleGroupKeys() {
        var warehouse = new BasicWarehouseEntity();
        warehouse.setId(3L);
        warehouse.setName("成品仓");
        when(warehouses.selectByIds(any())).thenReturn(List.of(warehouse));
        // 第三个库位即使同名也不能归到当前仓库。
        var slots = List.of(31L, 32L, 33L).stream().map(id -> {
            var slot = new BasicLocationEntity();
            slot.setId(id);
            slot.setName("同名库位");
            slot.setWarehouseId(id == 33L ? 9L : 3L);
            return slot;
        }).toList();
        when(locations.selectByIds(any())).thenReturn(slots);
        when(pallets.selectList(any())).thenReturn(List.of(row(31L), row(32L), row(33L)));
        try (var auth = mockStatic(StpAdminUtil.class)) {
            auth.when(() -> StpAdminUtil.hasPermission(anyString())).thenReturn(true);
            var rows = service.report(new PalletQueryDTO());
            assertEquals(List.of(3L, 3L, 3L), rows.stream().map(PalletVO.Report::getWarehouseId).toList());
            assertEquals(31L, rows.get(0).getLocationId());
            assertEquals(32L, rows.get(1).getLocationId());
            assertNull(rows.get(2).getLocationId());
            // 即便应用有原来的仓位路由，也不能随页面扩展得到新的关联键。
            RequestUtil.setOpenAccount(1L);
            RequestUtil.setOpenRouteVerifier(route -> assertTrue(route.startsWith("GET /openapi/basic/")));
            var api = service.report(new PalletQueryDTO());
            assertEquals(3, api.size());
            assertTrue(api.stream().allMatch(item -> item.getWarehouseId() == null && item.getLocationId() == null));
        }
    }

    /** 装箱单、行和箱贴使用三个不同键 -> 撤回两端任一字段时隐藏 -> 改变箱贴时拒绝。 */
    @Test
    void packingPlanIsNeverInferredFromBoxOrLine() {
        var line = new PalletLineEntity();
        line.setId(71L);
        line.setPalletId(21L);
        line.setBoxId(72L);
        line.setBoxCode("DEMO-BOX");
        line.setQuantity(4);
        when(lines.selectList(any())).thenReturn(List.of(line));
        when(pallets.selectOne(any())).thenReturn(row(null));
        // 原装箱校验已经返回真实计划键，引用显示不能额外发起第二次查询。
        var box = new PackingVO.Box();
        box.id = 72L;
        box.planId = 73L;
        box.boxCode = "DEMO-BOX";
        box.quantity = 4;
        when(packing.loadForPallet("DEMO-BOX", 3L, false)).thenReturn(box);
        try (var auth = mockStatic(StpAdminUtil.class)) {
            auth.when(() -> StpAdminUtil.hasPermission(anyString())).thenReturn(true);
            assertEquals(73L, service.queryDetail(21L).getLines().getFirst().getPackingId());
            verify(packing).loadForPallet("DEMO-BOX", 3L, false);
            // 来源单号和托盘行箱码的字段查看权互不替代。
            when(fields.canView("stockPacking", "number")).thenReturn(false);
            assertNull(service.queryDetail(21L).getLines().getFirst().getPackingId());
            when(fields.canView("stockPacking", "number")).thenReturn(true);
            when(fields.canView("basicPalletLine", "boxCode")).thenReturn(false);
            assertNull(service.queryDetail(21L).getLines().getFirst().getPackingId());
            // 原应用可见箱贴，不能自动获得新页面使用的装箱单键。
            when(fields.canView("basicPalletLine", "boxCode")).thenReturn(true);
            RequestUtil.setOpenAccount(1L);
            RequestUtil.setOpenRouteVerifier(route -> assertTrue(route.startsWith("GET /openapi/")));
            assertNull(service.queryDetail(21L).getLines().getFirst().getPackingId());
            // 箱码移到其他箱贴后，原托盘即使不显示动态字段也必须拒绝。
            box.id = 99L;
            assertThrows(BusinessException.class, () -> service.queryDetail(21L));
        }
    }
}

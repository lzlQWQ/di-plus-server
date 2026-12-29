package com.diluxue.diplus.boot.module.business.basic.pallet.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import com.diluxue.diplus.boot.module.business.basic.pallet.dao.PalletDao;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.dto.PalletAddDTO;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.dto.PalletQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.dto.PalletUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.entity.PalletEntity;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.entity.PalletLineEntity;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.vo.PalletExcelVO;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.vo.PalletVO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.WarehouseUsage;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * 托盘字段、手填编码锁定与装卸汇总边界。
 * @author Codex
 * @since 2026/12/29
 */
class PalletServiceTest {
    /** 检查输入输出映射与只读列无冲突。 */
    @Test
    void registersFields() {
        assertDoesNotThrow(() -> new FieldAccess(PalletVO.class, PalletVO.Create.class, PalletVO.Line.class,
                PalletVO.LineCreate.class, PalletVO.Report.class, PalletAddDTO.class, PalletUpdateDTO.class,
                PalletUpdateDTO.Key.class, PalletExcelVO.class));
    }

    /** 旧码保留前导零，自动编码不允许改写。 */
    @Test
    void preservesIdentity() {
        var row = new PalletEntity();
        row.setCode("001");
        row.setAutoCode(false);
        assertEquals("0002", PalletService.editedCode(row, " 0002 "));
        row.setAutoCode(true);
        assertEquals("001", PalletService.editedCode(row, "001"));
        assertThrows(BusinessException.class, () -> PalletService.editedCode(row, "002"));
        assertThrows(BusinessException.class, () -> PalletService.editedCode(row, " "));
    }

    /** 最后一箱卸盘后件数必须归零，禁止负数以及空箱占位。 */
    @Test
    void checksOccupancy() {
        assertDoesNotThrow(() -> PalletService.checkTotals(0, 0));
        assertDoesNotThrow(() -> PalletService.checkTotals(2, 12));
        assertThrows(BusinessException.class, () -> PalletService.checkTotals(0, 1));
        assertThrows(BusinessException.class, () -> PalletService.checkTotals(1, 0));
        assertThrows(BusinessException.class, () -> PalletService.checkTotals(-1, -1));
    }

    /** 换仓必须空盘，同仓移动保持在盘数量。 */
    @Test
    void requiresEmptyBeforeWarehouseChange() {
        var row = new PalletEntity();
        row.setWarehouseId(1L);
        row.setBoxCount(1);
        assertDoesNotThrow(() -> PalletService.checkMove(row, 1L));
        assertThrows(BusinessException.class, () -> PalletService.checkMove(row, 2L));
        assertThrows(BusinessException.class, () -> PalletService.checkMove(row, null));
        row.setBoxCount(0);
        assertDoesNotThrow(() -> PalletService.checkMove(row, 2L));
    }

    /** 模拟移位前的真实箱贴 -> 拒绝残留箱贴、账面空盘和数量不一致，允许完整空盘及同仓实盘。 */
    @Test
    void checksActualContentsBeforeMoving() {
        // 空盘可跨仓，残留关系即使箱数归零也不能转移。
        var row = new PalletEntity();
        row.setBoxCount(0);
        row.setQuantity(0);
        assertDoesNotThrow(() -> PalletService.checkContents(row, List.of()));
        // 原箱有三件，件数缺一或原箱消失均应阻断。
        var box = new PalletLineEntity();
        box.setQuantity(3);
        assertThrows(BusinessException.class, () -> PalletService.checkContents(row, List.of(box)));
        row.setBoxCount(1);
        row.setQuantity(2);
        assertThrows(BusinessException.class, () -> PalletService.checkContents(row, List.of(box)));
        row.setQuantity(3);
        assertThrows(BusinessException.class, () -> PalletService.checkContents(row, List.of()));
        assertDoesNotThrow(() -> PalletService.checkContents(row, List.of(box)));
    }

    /** 报表应区分未绑定与不可回显，不能借分组数或下级标签泄露不可见的仓位。 */
    @Test
    void distinguishesUnboundPositionsFromUnavailableLabels() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), PalletEntity.class);
        var pallets = mock(PalletDao.class);
        when(pallets.selectList(any())).thenReturn(List.of(emptyPallet(null, null), emptyPallet(1L, null),
                emptyPallet(1L, 11L), emptyPallet(1L, 12L), emptyPallet(1L, 13L),
                emptyPallet(2L, 21L), emptyPallet(3L, null)));
        var first = new BasicWarehouseEntity();
        first.setId(1L);
        first.setName("成品仓");
        var second = new BasicWarehouseEntity();
        second.setId(2L);
        second.setCode("隐藏编码");
        var warehouses = mock(BasicWarehouseDao.class);
        when(warehouses.selectByIds(any())).thenReturn(List.of(first, second));
        var slot = new BasicLocationEntity();
        slot.setId(11L);
        slot.setWarehouseId(1L);
        slot.setName("第一排");
        var hidden = new BasicLocationEntity();
        hidden.setId(21L);
        hidden.setWarehouseId(2L);
        hidden.setName("不可显示的下级标签");
        var locations = mock(BasicLocationDao.class);
        when(locations.selectByIds(any())).thenReturn(List.of(slot, hidden));
        var resolver = mock(DataScopeResolver.class);
        var all = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of());
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(all);
        when(resolver.read(DataScopeTypeEnum.BASIC_PALLET)).thenReturn(all);
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("basicWarehouse", "code")).thenReturn(false);
        var design = mock(PageDesignService.class);
        when(design.restrict(any(), anyString(), any())).thenAnswer(call -> call.getArgument(0));
        var service = new PalletService(pallets, null, warehouses, locations, null, design,
                new DataScopeOperations(resolver), resolver, fields, mock(UserService.class), null, null);
        try (var auth = mockStatic(StpAdminUtil.class)) {
            auth.when(() -> StpAdminUtil.hasPermission(anyString())).thenReturn(true);
            var report = service.report(new PalletQueryDTO());
            assertEquals(List.of("未绑定", "成品仓", "成品仓", "成品仓", "—"),
                    report.stream().map(PalletVO.Report::getWarehouseName).toList());
            assertEquals(List.of("未绑定", "未绑定", "第一排", "—", "—"),
                    report.stream().map(PalletVO.Report::getLocationName).toList());
            assertEquals(List.of(1L, 1L, 1L, 2L, 2L), report.stream().map(PalletVO.Report::getPalletCount).toList());
            auth.when(() -> StpAdminUtil.hasPermission("basic:location:query")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.report(new PalletQueryDTO()));
        }
    }

    /** 构造零箱零件的空盘，不依赖共享演示数据。 */
    private static PalletEntity emptyPallet(Long warehouse, Long location) {
        var row = new PalletEntity();
        row.setWarehouseId(warehouse);
        row.setLocationId(location);
        row.setBoxCount(0);
        row.setQuantity(0);
        return row;
    }

    /** 模拟当前人可见的库位占用 -> 分别核对编辑、原值、筛选和失去仓库查看权。 */
    @Test
    void filtersBoundSlotsOnlyForNewChoices() {
        // 按真实实体构建条件，使用正式部门范围组件，不依赖共享数据。
        var metadata = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(metadata, BasicLocationEntity.class);
        TableInfoHelper.initTableInfo(metadata, PalletEntity.class);
        // 商品仓 1 下，库位 11 已占用，12 空闲。
        var warehouse = new BasicWarehouseEntity();
        warehouse.setEnabled(true);
        warehouse.setType(WarehouseUsage.types("sale", "finished").iterator().next());
        var warehouses = mock(BasicWarehouseDao.class);
        when(warehouses.selectById(1L)).thenReturn(warehouse);
        var bound = new BasicLocationEntity();
        bound.setId(11L);
        var free = new BasicLocationEntity();
        free.setId(12L);
        var locations = mock(BasicLocationDao.class);
        when(locations.selectList(any())).thenReturn(List.of(bound, free));
        var occupying = new PalletEntity();
        occupying.setLocationId(11L);
        var pallets = mock(PalletDao.class);
        when(pallets.selectList(any())).thenReturn(List.of(occupying));
        // 登录人有仓库查看、操作、关联标签与托盘查看权。
        var resolver = mock(DataScopeResolver.class);
        var all = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of());
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(all);
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE)).thenReturn(all);
        when(resolver.read(DataScopeTypeEnum.BASIC_PALLET)).thenReturn(all);
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var service = new PalletService(pallets, null, warehouses, locations, null, null,
                new DataScopeOperations(resolver), resolver, fields, null, null, null);
        var query = new PalletQueryDTO.Options();
        query.setWarehouseId(1L);
        query.setField("locationId");
        try (var auth = mockStatic(StpAdminUtil.class)) {
            auth.when(() -> StpAdminUtil.hasPermission(anyString())).thenReturn(true);
            // 新选只能用空位，原选回显和列表查询仍可找到已占用位置。
            assertEquals(List.of(12L), service.queryOptions(query).stream().map(SelectOptionVO::getValue).toList());
            query.setSelectedId(11L);
            assertEquals(2, service.queryOptions(query).size());
            query.setSelectedId(null);
            query.setFilter(true);
            assertEquals(2, service.queryOptions(query).size());
            // 即使仍有操作范围，撤销查看范围后也不能读取仓位。
            query.setFilter(false);
            when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY))
                    .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 1L, List.of(), null, List.of(2L)));
            assertThrows(BusinessException.class, () -> service.queryOptions(query));
        }
    }
}

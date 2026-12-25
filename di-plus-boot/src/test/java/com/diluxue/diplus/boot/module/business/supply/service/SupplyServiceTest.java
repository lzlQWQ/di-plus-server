package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import java.math.BigDecimal;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SupplyServiceTest {
    /** 同一模板核验空关联、可见关联和被裁剪的关联 -> 只拒绝被裁剪的已映射字段。 */
    @Test
    void snapshotRejectsRedactedSourcesButAllowsActualNullAndUnmappedFields() {
        // 未填写的预留单允许以空值发送，收货来源必须可见。
        var row = new SupplyRecord();
        row.sourceId = 42L;
        row.price = BigDecimal.ZERO;
        // 价格为零仍是实际值，不可按空值放行。
        var paths = Set.of("sourceId", "reservationId", "extensions.ext_batch");
        assertDoesNotThrow(() -> SupplyService.verifySnapshot(row, Map.of("sourceId", "42"), paths));
        assertThrows(BusinessException.class, () -> SupplyService.verifySnapshot(row, Map.of(), paths));
        assertThrows(BusinessException.class, () -> SupplyService.verifySnapshot(row, Map.of(), Set.of("price")));
        assertDoesNotThrow(() -> SupplyService.verifySnapshot(row, Map.of(), Set.of("remark")));
    }

    /** 选中 BOM -> 验证多物料授权不一致及全部被裁剪 -> 拒发任一缺失的已映射列。 */
    @Test
    void snapshotRejectsMissingRevisionAndPartialMaterialColumns() {
        // 原 BOM 保有已落库的材料行。
        var row = new SupplyRecord();
        // 面辅料权限独立，第二行的规格不可见。
        Map<String,Object> partial = Map.of("revision", List.of(
                Map.of("materialId", "1", "specName", ""), Map.of("materialId", "2")));
        assertDoesNotThrow(() -> SupplyService.verifySnapshot(row, partial, Set.of("revision", "revision.materialId")));
        assertThrows(BusinessException.class, () -> SupplyService.verifySnapshot(row, partial, Set.of("revision.specName")));
        assertThrows(BusinessException.class, () -> SupplyService.verifySnapshot(row, Map.of("revision", List.of()), Set.of("revision")));
    }

    @Test
    void everyDocumentHasARegisteredNumberAndResolvableSources() {
        for (var k: SupplyKind.values()) {
            assertNotNull(BizOrderTypeEnum.valueOf("SUPPLY_"+k.name().toUpperCase(Locale.ROOT)));
            for (var source:k.sources) assertNotEquals(k,SupplyKind.valueOf(source));
            assertTrue(k.inputs.containsAll(k.required));
            assertFalse(k.inputs.contains("status"));
            assertFalse(k.inputs.contains("number"));
            assertEquals("APPROVED",SupplyService.next(k,"DRAFT","approve"));
            assertThrows(BusinessException.class,()->SupplyService.next(k,"DRAFT","post"));
            if (k.posting) {
                assertEquals("POSTED",SupplyService.next(k,"APPROVED","post"));
                assertEquals("REVERSED",SupplyService.next(k,"POSTED","reverse"));
                assertThrows(BusinessException.class,()->SupplyService.next(k,"POSTED","post"));
            } else assertThrows(BusinessException.class,()->SupplyService.next(k,"APPROVED","post"));
        }
    }
    /** 仓库范围只按授权主键判断，旧仓库、库位与授权不能再作为普通单据读写。 */
    @Test
    void warehouseScopesAndRoutes() {
        // 只授权 2 号仓时，不包含其他业务仓或空主键。
        var limited=new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES,1L,List.of(),null,List.of(2L));
        assertTrue(SupplyService.includes(limited,2L));
        assertFalse(SupplyService.includes(limited,3L));
        assertFalse(SupplyService.includes(new ResolvedDataScope(ResolvedDataScope.Kind.ALL,1L,List.of()),null));
        assertFalse(SupplyService.includes(new ResolvedDataScope(ResolvedDataScope.Kind.NONE,1L,List.of()),2L));
        // 控制器使用枚举绑定入口，三项旧路径均不能再发起写入。
        for (var kind:List.of("Warehouse","Bin","Grant")) {
            assertThrows(IllegalArgumentException.class,()->SupplyKind.valueOf(kind));
        }
    }

    /** 收货候选只从有操作权的业务仓生成，缺少来源字段权时整个候选接口拒绝。 */
    @Test
    void receiptUsesEnabledBasicWarehouseOnly() {
        // 让功能权限通过，单独考察来源字段权限和查询时传入的可操作仓库范围。
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 根、正常仓和停用仓同时位于查询结果中。
            var root=new BasicWarehouseEntity();
            root.setId(1L);
            root.setEnabled(true);
            var open=new BasicWarehouseEntity();
            open.setId(2L);
            open.setParentId(1L);
            open.setCode("CK01");
            open.setName("东区成品仓");
            open.setEnabled(true);
            var disabled=new BasicWarehouseEntity();
            disabled.setId(3L);
            disabled.setParentId(1L);
            disabled.setEnabled(false);
            // 只模拟可操作范围，不提供查询范围作为替代。
            var scope=new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES,1L,List.of(),null,List.of(1L,2L,3L));
            var resolver=mock(DataScopeResolver.class);
            when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE)).thenReturn(scope);
            var dao=mock(BasicWarehouseDao.class);
            when(dao.selectTree(scope,null,null)).thenReturn(List.of(root,open,disabled));
            var fields=mock(FieldAccess.class);
            when(fields.canView(anyString(),anyString())).thenReturn(true);
            var service=new SupplyService(null,null,fields,null,null,resolver,null,null,null,null,null,null,dao,null,null);
            // 返回值是基础档案主键，标签来自仓库编码和名称。
            assertEquals(List.of(new SupplyService.Option("2","CK01 · 东区成品仓")),
                    service.options(SupplyKind.Receipt,"warehouseId",null,null));
            // 关闭仓库名称权限时，不允许通过供货候选越权检索。
            when(fields.canView("basicWarehouse","name")).thenReturn(false);
            assertThrows(BusinessException.class,()->service.options(SupplyKind.Receipt,"warehouseId",null,null));
        } finally {
            // 释放本用例的模拟身份。
            RequestUtil.remove();
        }
    }

    @Test
    void payableUsesDecimalWithoutRoundingQuantity() {
        assertEquals("0.0000003300",SupplyService.money(new BigDecimal("0.00000011"),new BigDecimal("3")).toPlainString());
        assertThrows(BusinessException.class,()->SupplyService.money(BigDecimal.ONE,BigDecimal.ZERO));
    }
}

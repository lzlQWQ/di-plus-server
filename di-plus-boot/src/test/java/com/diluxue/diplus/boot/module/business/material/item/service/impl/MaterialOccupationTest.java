package com.diluxue.diplus.boot.module.business.material.item.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.material.control.dao.MaterialOverageControlDao;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialBarcodeDao;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialBatchDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialBarcodeEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemDetails;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemLinks;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductMaterialService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 正式面料的单据占用保护。SQL 的开发单头、明细及结案覆盖见 WarehouseReferenceTest。 */
class MaterialOccupationTest {
    private final MaterialItemDao items = mock(MaterialItemDao.class);
    private final MaterialBarcodeDao codes = mock(MaterialBarcodeDao.class);
    private final MaterialItemDetails details = mock(MaterialItemDetails.class);
    private final MaterialItemLinks links = mock(MaterialItemLinks.class);
    private final ProductMaterialService usage = mock(ProductMaterialService.class);
    private final MaterialItemEntity low = fabric(11L, 3);
    private final MaterialItemEntity high = fabric(22L, 7);
    private MaterialItemServiceImpl service;

    private static MaterialItemEntity fabric(long id, int version) {
        var row = new MaterialItemEntity();
        row.setId(id);
        row.setVersion(version);
        row.setAccessoryFlag(false);
        row.setDisabledFlag(false);
        row.setPurchaseUnitId(41L);
        row.setProcessUnitId(42L);
        return row;
    }

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setup() {
        for (Class<?> type : List.of(MaterialItemEntity.class, MaterialBarcodeEntity.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) {
                TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "material-occupation"), type);
            }
        }
        var fields = mock(FieldAccess.class);
        var scopes = mock(DataScopeOperations.class);
        var resolver = mock(DataScopeResolver.class);
        var warehouses = mock(BasicWarehouseDao.class);
        ObjectProvider<ProductMaterialService> provider = mock(ObjectProvider.class);
        service = new MaterialItemServiceImpl(fields, details, null, null, null, null, null, scopes, resolver,
                mock(MaterialOverageControlDao.class));
        ReflectionTestUtils.setField(service, "entityClass", MaterialItemEntity.class);
        ReflectionTestUtils.setField(service, "baseMapper", items);
        ReflectionTestUtils.setField(service, "warehouses", warehouses);
        ReflectionTestUtils.setField(service, "barcodes", codes);
        ReflectionTestUtils.setField(service, "links", links);
        ReflectionTestUtils.setField(service, "productMaterials", provider);
        when(provider.getObject()).thenReturn(usage);
        when(fields.canView("materialItem", "mergedIntoId")).thenReturn(true);
        when(fields.canView("materialItem", "name")).thenReturn(true);
        when(warehouses.lockRoot()).thenReturn(1L);
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 8L, List.of());
        when(resolver.resolve(DataScopeTypeEnum.MATERIAL_ITEM)).thenReturn(scope);
        for (var row : List.of(low, high)) {
            when(items.lockVersion(row.getId(), scope)).thenReturn(row.getVersion());
            when(items.accessory(row.getId())).thenReturn(false);
        }
        // 模拟两次范围内的锁后回读。实际服务须按主键升序取得两个不同版本。
        LambdaQueryChainWrapper<MaterialItemEntity> chain = mock(LambdaQueryChainWrapper.class);
        when(scopes.query(any(LambdaQueryChainWrapper.class), eq(DataScopeTypeEnum.MATERIAL_ITEM), any())).thenReturn(chain);
        when(chain.one()).thenReturn(low, high);
    }

    private void merge(boolean sourceFirst) {
        var source = sourceFirst ? low : high;
        var target = sourceFirst ? high : low;
        var request = new MaterialBatchDTO.Merge();
        request.setId(source.getId());
        request.setVersion(source.getVersion());
        request.setTargetId(target.getId());
        request.setTargetVersion(target.getVersion());
        try (var auth = mockStatic(StpAdminUtil.class)) {
            auth.when(() -> StpAdminUtil.hasPermission("material:item:disabled")).thenReturn(true);
            service.mergeSingle(request);
        }
    }

    private void noChanges() {
        verify(items, never()).update(any(), any());
        verifyNoInteractions(details, links, usage);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void occupiedFabricCannotBeDeletedEvenAfterDeactivation(boolean disabled) {
        low.setDisabledFlag(disabled);
        when(items.usedByOrder(11L)).thenReturn(true);
        var request = new MaterialItemUpdateDTO();
        request.setId(11L);
        request.setVersion(3);
        var error = assertThrows(BusinessException.class, () -> service.delete(request));
        assertEquals("已有单据引用，不能删除", error.getMessage());
        assertNull(error.getData());
        verify(items).usedByOrder(11L);
        verify(items, never()).referencedByLocation(any());
        verifyNoInteractions(codes);
        noChanges();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void disabledSourceOrSurvivorStopsBeforeTheOccupationCheck(boolean disableSource) {
        (disableSource ? low : high).setDisabledFlag(true);
        when(items.usedByOrder(11L)).thenReturn(true);
        var error = assertThrows(BusinessException.class, () -> merge(true));
        assertEquals("只能合并启用的档案", error.getMessage());
        verify(items, never()).usedByOrder(any());
        verifyNoInteractions(codes);
        noChanges();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void occupiedSourceStopsBeforeRedirectionInEitherLockOrder(boolean sourceFirst) {
        long source = sourceFirst ? 11L : 22L;
        when(items.usedByOrder(source)).thenReturn(true);
        var error = assertThrows(BusinessException.class, () -> merge(sourceFirst));
        assertEquals("原物料已有不可转移的业务引用", error.getMessage());
        assertNull(error.getData());
        var order = inOrder(items);
        order.verify(items).lockVersion(eq(11L), any());
        order.verify(items).lockVersion(eq(22L), any());
        order.verify(items).usedByOrder(source);
        verify(items, never()).usedByOrder(sourceFirst ? 22L : 11L);
        verify(items, never()).referencedByLocation(any());
        noChanges();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void survivorMayAlreadyBeReferenced(boolean occupiedTarget) {
        when(items.usedByOrder(11L)).thenReturn(occupiedTarget);
        // 只要可重定向就到达此边界，在模拟依赖上中止，绝不进入持久化。
        var reached = new IllegalStateException("已到款号用料重定向");
        doThrow(reached).when(usage).redirect(any());
        assertSame(reached, assertThrows(IllegalStateException.class, () -> merge(false)));
        verify(items).usedByOrder(22L);
        verify(items, never()).usedByOrder(11L);
        verify(usage).redirect(argThat(r -> r.getId() == 22L && r.getTargetId() == 11L
                && r.getVersion() == 7 && r.getTargetVersion() == 3));
        verify(items, never()).update(any(), any());
        verifyNoInteractions(details, links);
    }
}

package com.diluxue.diplus.boot.module.business.material.item.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.material.control.dao.MaterialOverageControlDao;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.query.MaterialItemQueryDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemImporter;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * 面料、辅料货位筛选、导出与主档并发保护。
 * @author lzl
 */
class MaterialLocationTest {
    private final FieldAccess fields = mock(FieldAccess.class);
    private final MaterialItemDao items = mock(MaterialItemDao.class);
    private final DataScopeOperations scopes = mock(DataScopeOperations.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final MaterialOverageControlDao overageControls = mock(MaterialOverageControlDao.class);
    private final MaterialItemServiceImpl service = new MaterialItemServiceImpl(fields, null, null, null, null,
            null, null, scopes, resolver, overageControls);

    @ParameterizedTest
    @EnumSource(MaterialArchive.class)
    void filterAndHeaderUseCurrentArchiveAndWarehouseScope(MaterialArchive archive) {
        ReflectionTestUtils.setField(service, "baseMapper", items);
        ReflectionTestUtils.setField(service, "partnerArchives", mock(PartnerArchiveService.class));
        var warehouses = new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 1L, List.of(), null, List.of(3L));
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(warehouses);
        var importer = new MaterialItemImporter(mock(jakarta.validation.Validator.class), null, fields, null, null, null);
        // 使用实际 DTO 默认值模拟只传货位的旧请求。纯 mock 会把未提供的 Boolean/Long 变成 false/0，
        // 误构造出待整理、规范二级与供方等互斥条件，导致测试没有进入仓库范围检查。
        var query = spy(new MaterialItemQueryDTO());
        query.setLocationName("  东区  ");
        var wrapper = new LambdaQueryWrapper<>(MaterialItemEntity.class);
        // 只替换构造 SQL 的入口，其他属性保持 Spring 绑定时的真实空值。
        doReturn(wrapper).when(query).toWrapper(false);
        when(scopes.read(same(wrapper), eq(archive.scope), any())).thenReturn(wrapper);
        try (var active = mockStatic(MaterialArchive.class); var auth = mockStatic(StpAdminUtil.class)) {
            active.when(MaterialArchive::current).thenReturn(archive);
            auth.when(() -> StpAdminUtil.hasPermission(anyString())).thenReturn(true);
            when(fields.canView(archive.resource, "locations")).thenReturn(true);
            when(fields.canView(archive.resource, "locationId")).thenReturn(true);
            assertThat(importer.exportColumns()).doesNotContain("locationNames");
            assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(service, "selectRows", query, null))
                    .isInstanceOf(BusinessException.class).hasMessage("无权按货位查询");
            when(fields.canView("basicLocation", "name")).thenReturn(true);
            assertThat(importer.exportColumns()).containsOnlyOnce("locationNames");
            ReflectionTestUtils.invokeMethod(service, "selectRows", query, null);
            verify(items).selectWithLocation(null, wrapper, "东区", warehouses);
            auth.when(() -> StpAdminUtil.hasPermission("basic:location:query")).thenReturn(false);
            assertThat(importer.exportColumns()).doesNotContain("locationNames");
        }
    }

    @Test
    void concurrentChangeBlocksDeleteAndEditBeforeRelationsAreTouched() {
        var warehouse = mock(BasicWarehouseDao.class);
        ReflectionTestUtils.setField(service, "baseMapper", items);
        ReflectionTestUtils.setField(service, "warehouses", warehouse);
        when(warehouse.lockRoot()).thenReturn(1L);
        var input = new MaterialItemUpdateDTO();
        input.setId(7L);
        input.setVersion(2);
        when(fields.submitted(input, "locations")).thenReturn(true);
        when(items.lockVersion(7L, null)).thenReturn(3);
        when(items.accessory(7L)).thenReturn(false);
        assertThatThrownBy(() -> service.delete(input)).isInstanceOf(BusinessException.class).hasMessage("记录已变更，请刷新");
        assertThatThrownBy(() -> service.update(input)).isInstanceOf(BusinessException.class).hasMessage("记录已变更，请刷新");
        var order = inOrder(warehouse, items);
        order.verify(warehouse).lockRoot();
        order.verify(items).lockVersion(7L, null);
        order.verify(warehouse).lockRoot();
        order.verify(items).lockVersion(7L, null);
        verify(items, never()).referencedByLocation(any());
        verifyNoInteractions(scopes);
    }

    /** 先核实档案边界，其他类型的版本冲突不能透露该记录的存在。 */
    @Test
    void wrongArchiveIsHiddenBeforeReportingStaleVersion() {
        var warehouse = mock(BasicWarehouseDao.class);
        ReflectionTestUtils.setField(service, "baseMapper", items);
        ReflectionTestUtils.setField(service, "warehouses", warehouse);
        when(warehouse.lockRoot()).thenReturn(1L);
        var input = new MaterialItemUpdateDTO();
        input.setId(7L);
        input.setVersion(2);
        when(items.lockVersion(7L, null)).thenReturn(3);
        when(items.accessory(7L)).thenReturn(true);
        assertThatThrownBy(() -> service.delete(input)).isInstanceOf(BusinessException.class).hasMessage("记录不存在或不可访问");
        verify(items, never()).referencedByLocation(any());
        verifyNoInteractions(scopes);
    }
}

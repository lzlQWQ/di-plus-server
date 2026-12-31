package com.diluxue.diplus.boot.module.business.material.item.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import java.util.HashMap;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemCustomerDao;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialLinkSource;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.query.MaterialItemQueryDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemCustomerEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.vo.MaterialItemVO;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyReferences;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/** 面辅料来源范围、整组维护、失权拒发与导入回归。 */
class MaterialItemLinksTest {
    private final FieldAccess access = mock(FieldAccess.class);
    private final MaterialItemDao items = mock(MaterialItemDao.class);
    private final MaterialItemCustomerDao customers = mock(MaterialItemCustomerDao.class);
    private final SupplyReferences supply = mock(SupplyReferences.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final MaterialItemLinks links = new MaterialItemLinks(items, customers, access, resolver, supply);

    private MaterialLinkSource source(long id, boolean enabled) {
        var value = new MaterialLinkSource();
        value.setId(id);
        value.setName("样例");
        value.setCode("C" + id);
        value.setEnabled(enabled);
        return value;
    }

    private MaterialItemCustomerEntity customer(long id) {
        var value = new MaterialItemCustomerEntity();
        value.setMaterialId(10L);
        value.setCustomerId(id);
        return value;
    }

    @ParameterizedTest
    @EnumSource(MaterialArchive.class)
    void partialSourceVisibilityCannotRevealOrReplaceCustomers(MaterialArchive archive) {
        var view = new MaterialItemVO();
        view.setId(10L);
        var old = new MaterialItemEntity();
        old.setCustomerIds(List.of("41", "42"));
        var input = new MaterialItemUpdateDTO();
        var desired = new MaterialItemEntity();
        desired.setCustomerIds(List.of());
        when(access.canView(anyString(), anyString())).thenReturn(true);
        when(access.submitted(input, "customerIds")).thenReturn(true);
        when(customers.selectList(any())).thenReturn(List.of(customer(41), customer(42)));
        when(items.linkSources(eq("customerIds"), any(), isNull(), isNull(), anyBoolean())).thenReturn(List.of(source(41, true)));
        try (var active = mockStatic(MaterialArchive.class); var auth = mockStatic(StpAdminUtil.class)) {
            active.when(MaterialArchive::current).thenReturn(archive);
            auth.when(() -> StpAdminUtil.hasPermission(anyString())).thenReturn(true);
            links.fill(List.of(view), archive, false);
            assertThat(view.getCustomerIds()).isNull();
            assertThat(view.getCustomerNames()).isNull();
            assertThatThrownBy(() -> links.verifyWebhook(view, Set.of("customerNames"))).isInstanceOf(BusinessException.class);
            links.fill(List.of(view), archive, true);
            assertThat(view.getCustomerNames()).isNull();
            assertThatThrownBy(() -> links.verify(desired, old, input, true)).isInstanceOf(BusinessException.class);
            verify(access).requireEdit(archive.resource, "customerIds");
            when(access.submitted(input, "customerIds")).thenReturn(false);
            links.verify(desired, old, input, true);
        }
    }

    @Test
    void productMappingExcludesEmbeddedStylesByIdAndExcelCode() throws java.io.IOException {
        var configuration = new MybatisConfiguration();
        // 只读取生产映射及其公用款号片段，其他领域语句无需解析。
        for (String xml : List.of("mapper/system/design/PageRecordDao.xml", "mapper/business/product/item/ProductItemDao.xml",
                "mapper/business/material/MaterialItemDao.xml")) {
            try (var stream = Resources.getResourceAsStream(xml)) {
                new XMLMapperBuilder(stream, configuration, xml, configuration.getSqlFragments()).parse();
            }
        }
        var query = configuration.getMappedStatement(MaterialItemDao.class.getName() + ".linkSources", false);
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 15L, List.of());
        for (boolean lock : List.of(true, false)) {
            var params = new HashMap<String, Object>();
            params.put("field", "bindItemId");
            params.put("scope", scope.withProductStage(ResolvedDataScope.ProductStage.FORMAL));
            params.put("lock", lock);
            if (lock) params.put("ids", List.of(9L));
            else params.put("codes", List.of("A01"));
            String sql = query.getBoundSql(params).getSql().replaceAll("\\s+", " ");
            assertThat(sql).contains("t.owner_set_id IS NULL", "t.create_by = ?", lock ? "t.id IN" : "t.code IN");
            assertThat(sql.contains("FOR SHARE")).isEqualTo(lock);
            assertThat(sql).contains("t.design_flag = 0");
            // 已有部门范围不能代替款号阶段，服装分类也不能被误加款号列。
            params.put("scope", scope.withProductStage(ResolvedDataScope.ProductStage.NONE));
            assertThat(query.getBoundSql(params).getSql()).contains("AND 1 = 0");
            params.put("field", "clothingCategoryId");
            assertThat(query.getBoundSql(params).getSql()).contains("FROM product_category t", "t.create_by = ?")
                    .doesNotContain("design_flag", "AND 1 = 0");
        }
    }

    @Test
    void productSelectionAndFilterBothRequireScopedVisibleRow() {
        var row = new MaterialItemEntity();
        row.setBindItemId(9L);
        var range = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 15L, List.of());
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(range);
        var filter = new MaterialItemQueryDTO();
        filter.setBindItemId(9L);
        when(access.canView(anyString(), anyString())).thenReturn(true);
        try (var auth = mockStatic(StpAdminUtil.class)) {
            auth.when(() -> StpAdminUtil.hasPermission("product:item:query")).thenReturn(true);
            assertThatThrownBy(() -> links.verifyFilters(filter)).isInstanceOf(BusinessException.class);
            assertThatThrownBy(() -> links.verify(row, null, null, true)).isInstanceOf(BusinessException.class);
            verify(items).linkSources("bindItemId", List.of(9L), null, range, true);
            verify(items).linkSources("bindItemId", List.of(9L), null, range, false);
            verify(access).requireEdit("materialItemCreate", "bindItemId");
        }
    }

    @Test
    void disabledSubjectCanRemainButCannotBeIntroducedOrImported() {
        when(supply.readable(SupplyKind.Subject)).thenReturn(true);
        when(access.canView("materialItem", "voucherSubjectId")).thenReturn(true);
        when(items.linkSources(eq("voucherSubjectId"), any(), any(), isNull(), anyBoolean())).thenReturn(List.of(source(5, false)));
        var row = new MaterialItemEntity();
        row.setVoucherSubjectId(5L);
        var input = new MaterialItemUpdateDTO();
        when(access.submitted(input, "voucherSubjectId")).thenReturn(true);
        links.verify(row, row, input, true);
        assertThatThrownBy(() -> links.verify(row, null, null, true)).isInstanceOf(BusinessException.class);
        assertThat(links.importCodes("voucherSubjectId", List.of("C5"))).isEmpty();
        var view = new MaterialItemVO();
        view.setVoucherSubjectId(5L);
        links.fill(List.of(view), MaterialArchive.FABRIC, false);
        assertThat(view.getVoucherSubjectName()).isEqualTo("C5 · 样例");
        links.fill(List.of(view), MaterialArchive.FABRIC, true);
        assertThat(view.getVoucherSubjectName()).isEqualTo("C5");
        when(supply.readable(SupplyKind.Subject)).thenReturn(false);
        links.fill(List.of(view), MaterialArchive.FABRIC, false);
        assertThat(view.getVoucherSubjectId()).isNull();
        assertThat(view.getVoucherSubjectName()).isNull();
    }

    @Test
    void excelAmbiguityAndRepeatedOrInvalidIdsFailClosed() {
        assertThat(MaterialItemImporter.sourceId(Map.of("C5", 5L), " C5 ")).isEqualTo(5L);
        assertThatThrownBy(() -> MaterialItemImporter.sourceId(Map.of("C5", -1L), "C5")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MaterialItemLinks.ids(List.of("2", "2"))).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> MaterialItemLinks.ids(List.of("0"))).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> MaterialItemLinks.ids(List.of("9223372036854775808"))).isInstanceOf(BusinessException.class);
        assertThat(MaterialItemLinks.ids(List.of("9007199254740993"))).containsExactly(9007199254740993L);
    }
}

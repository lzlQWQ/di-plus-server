package com.diluxue.diplus.boot.module.business.material.item.service;

import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemExcelVO;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.domain.vo.MaterialItemExcelVO;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.material.item.domain.vo.MaterialItemVO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemAddDTO;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialItemParts;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemLocationDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemLocationEntity;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import org.springframework.test.util.ReflectionTestUtils;
import static org.mockito.Mockito.*;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 面辅料独占明细与主档字段的一致性。 */
class MaterialItemDetailsTest {
    private final FieldAccess fields = org.mockito.Mockito.mock(FieldAccess.class);
    private final MaterialItemDetails details = new MaterialItemDetails(null, null, null, null, null, null, null, null, null, fields);
    private final MaterialItemEntity item = new MaterialItemEntity();
    private final MaterialItemUpdateDTO data = new MaterialItemUpdateDTO();

    /** 先验证两种资源的字段目录，再接入全局注册表。 */
    @Test
    void locationColumnsShareMaterialDefinitions() {
        var registry = new FieldAccess(List.of(new FieldAccess.Variant("materialItem", "materialAccessory",
                "辅料档案", () -> false), new FieldAccess.Variant("materialItemCreate", "materialAccessoryCreate",
                "辅料档案·新增", () -> false)), MaterialItemVO.class, MaterialItemVO.CreateFields.class, MaterialItemParts.LocationView.class,
                MaterialItemAddDTO.class, MaterialItemUpdateDTO.class, MaterialItemExcelVO.class);
        for (var resource : MaterialArchive.values()) {
            for (String key : List.of("locations", "locationSpecName", "locationColorCode", "locationId")) {
                assertThat(registry.definition(resource.resource, key).editable()).isTrue();
            }
            assertThat(registry.definition(resource.resource, "locationNames")).isNull();
            for (String key : MaterialItemLinks.KEYS) {
                assertThat(registry.definition(resource.resource, key).editable()).isTrue();
                assertThat(registry.definition(resource.resource + "Create", key).editable()).isTrue();
            }
        }
    }

    @Test
    void archivesHaveSeparateButEquivalentPermissionCatalogs() {
        var previous = FieldAccess.current();
        try {
            var access = MvcConfig.fieldAccess();
            assertThat(access.isRegistered(ProductItemExcelVO.class)).isTrue();
            var source = access.catalog().stream().filter(v -> "materialItem".equals(v.resourceCode())).toList();
            assertThat(source).extracting(FieldAccess.Definition::fieldCode)
                    .contains("defaultSpec", "specPrice", "specDiameter", "defaultUnit", "clothWeight", "paperPot");
            assertThat(access.definition("productItemSize", "netWeight").editable()).isTrue();
            assertThat(access.definition("productItemColor", "embroideryColorCode").editable()).isTrue();
            for (var field : source) {
                var peer = access.definition("materialAccessory", field.fieldCode());
                assertThat(peer.resourceName()).isEqualTo("辅料档案");
                assertThat(peer.editable()).isEqualTo(field.editable());
            }
            assertThat(MaterialArchive.ACCESSORY.scope).isNotEqualTo(MaterialArchive.FABRIC.scope);
        } finally {
            FieldAccess.setDefault(previous);
        }
    }

    @Test
    void exportModelIsInApplicationRegistry() {
        var previous = FieldAccess.current();
        try {
            assertThat(MvcConfig.fieldAccess().isRegistered(MaterialItemExcelVO.class)).isTrue();
        } finally {
            FieldAccess.setDefault(previous);
        }
    }

    @Test
    void separateTotalsAndLegacySummary() {
        item.setComposition("历史成分");
        details.prepare(data, item, null);
        assertThat(item.getComposition()).isEqualTo("历史成分");
        data.setElements(List.of(element("表层", "棉", "62.50"), element("表层", "麻", "37.50"),
                element("内层", "羊毛", "100")));
        details.prepare(data, item, null);
        assertThat(item.getComposition()).isEqualTo("表层 棉62.5%、表层 麻37.5%、内层 羊毛100%");
        data.setComposition(item.getComposition());
        details.prepare(new MaterialItemUpdateDTO(), item, data);
        assertThat(item.getComposition()).isNull();
    }

    @Test
    void rejectsCrossLayerTotalsAndExcessPrecision() {
        data.setElements(List.of(element("表", "棉", "65"), element("里", "丝", "35")));
        assertThatThrownBy(() -> details.prepare(data, item, null)).isInstanceOf(BusinessException.class);
        data.setElements(List.of(element("里", "棉", "65.001"), element("里", "丝", "34.999")));
        assertThatThrownBy(() -> details.prepare(data, item, null)).isInstanceOf(BusinessException.class);
    }

    @Test
    void fileNoteMustBelongToCurrentGroup() {
        var note = new MaterialItemParts.FileNote();
        note.setFileId(9L);
        data.setImageNotes(List.of(note));
        item.setAttachmentIds(List.of("9"));
        assertThatThrownBy(() -> details.prepare(data, item, null)).isInstanceOf(BusinessException.class);
        MaterialItemUpdateDTO previous = new MaterialItemUpdateDTO();
        previous.setElements(List.of());
        previous.setImageIds(List.of("9"));
        details.prepare(data, item, previous);
        assertThat(data.getImageNotes()).isEmpty();
    }

    @Test
    void rejectsDuplicateTrimmedAttributes() {
        var first = new MaterialItemParts.Attribute();
        first.setName("用途 ");
        first.setValueText("成衣");
        var second = new MaterialItemParts.Attribute();
        second.setName("用途");
        second.setValueText("制样");
        data.setAttributes(List.of(first, second));
        assertThatThrownBy(() -> details.prepare(data, item, null)).isInstanceOf(BusinessException.class);
    }

    @Test
    void oldSpecNamesBecomeRowsAndNewRowsDriveSummary() {
        item.setSpecifications(List.of("148cm", "156cm"));
        details.prepare(data, item, null);
        assertThat(data.getSpecs()).extracting(MaterialItemParts.Spec::getName).containsExactly("148cm", "156cm");
        var spec = new MaterialItemParts.Spec();
        spec.setName("加宽");
        spec.setCode("001");
        var next = new MaterialItemUpdateDTO();
        next.setSpecs(List.of(spec));
        details.prepare(next, item, data);
        assertThat(item.getSpecifications()).containsExactly("加宽");
        next.setSpecs(List.of(spec, spec));
        assertThatThrownBy(() -> details.prepare(next, item, data)).isInstanceOf(BusinessException.class);
    }

    @Test
    void specRenameKeepsHiddenPriceAndCanClearAuthorizedDimension() {
        var previous = new MaterialItemParts.Spec();
        previous.setName("旧规格");
        previous.setId(42L);
        previous.setSpecPrice(new BigDecimal("13.2500"));
        previous.setSpecWidth("3/4");
        previous.setSpecLength("003");
        var original = new MaterialItemUpdateDTO();
        original.setSpecs(List.of(previous));
        original.setElements(List.of());
        var changed = new MaterialItemParts.Spec();
        changed.setId(42L);
        changed.setName("新规格");
        changed.setSpecPrice(BigDecimal.ZERO);
        changed.setSpecWidth(null);
        data.setSpecs(List.of(changed));
        org.mockito.Mockito.when(fields.canEdit("materialItem", "specWidth")).thenReturn(true);
        org.mockito.Mockito.when(fields.canEdit("materialItem", "specLength")).thenReturn(true);
        details.prepare(data, item, original);
        assertThat(changed.getSpecPrice()).isEqualByComparingTo("13.25");
        assertThat(changed.getSpecWidth()).isNull();
        assertThat(changed.getSpecLength()).isEqualTo("003");
        changed.setId(43L);
        assertThatThrownBy(() -> details.prepare(data, item, original)).isInstanceOf(BusinessException.class);
    }

    @Test
    void exclusiveDefaultAndExactMeasurements() {
        org.mockito.Mockito.when(fields.canEdit("materialItem", "defaultSpec")).thenReturn(true);
        org.mockito.Mockito.when(fields.canEdit("materialItem", "specWeight")).thenReturn(true);
        var a = new MaterialItemParts.Spec();
        var b = new MaterialItemParts.Spec();
        a.setName("001");
        b.setName("002");
        a.setDefaultSpec(true);
        b.setDefaultSpec(true);
        data.setSpecs(List.of(a, b));
        assertThatThrownBy(() -> details.prepare(data, item, null)).isInstanceOf(BusinessException.class);
        b.setDefaultSpec(false);
        a.setSpecWeight(new BigDecimal("0.00001"));
        assertThatThrownBy(() -> details.prepare(data, item, null)).isInstanceOf(BusinessException.class);
        a.setSpecWeight(new BigDecimal("0.00010"));
        details.prepare(data, item, null);
        assertThat(a.getSpecWeight()).isEqualByComparingTo("0.0001");
    }

    @Test
    void excelEscapingKeepsLineBreaksEmptyColumnsAndCodes() {
        String line = MaterialItemImporter.line("001", "a|b", null, "原文\n备注\\");
        var result = MaterialItemImporter.parse(line + "\n002", 4);
        assertThat(result.get(0)).containsExactly("001", "a|b", null, "原文\n备注\\");
        assertThat(result.get(1)).containsExactly("002", null, null, null);
        assertThatThrownBy(() -> MaterialItemImporter.parse("A|B|C", 2)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void exchangeCombinationsKeepsIdsAndChecksBothRestores() {
        var items = mock(MaterialItemDao.class);
        var bindings = mock(MaterialItemLocationDao.class);
        var service = locations(items, bindings, List.of(1L, 2L));
        var exchange = List.of(line(1L, "B"), line(2L, "A"));
        try (var ignored = grantQuery()) {
            when(items.restoreCombination(any())).thenReturn(1);
            assertThat(service.saveLocations(item, exchange)).isTrue();
            var order = inOrder(bindings, items);
            order.verify(bindings, times(2)).update(any(MaterialItemLocationEntity.class), any());
            order.verify(items).restoreCombination(argThat(r -> r.getId() == 1L && r.getVersion() == 3 && r.getSpecName().equals("B")));
            order.verify(items).restoreCombination(argThat(r -> r.getId() == 2L && r.getSpecName().equals("A")));
            verify(bindings, never()).insert(any(MaterialItemLocationEntity.class));
            when(items.restoreCombination(any())).thenReturn(1, 0);
            assertThatThrownBy(() -> service.saveLocations(item, exchange)).isInstanceOf(BusinessException.class);
        }
    }

    @Test
    void hiddenCombinationSurvivesClearAndRejectsCollisionOrOrphan() {
        var bindings = mock(MaterialItemLocationDao.class);
        var service = locations(mock(MaterialItemDao.class), bindings, List.of(1L));
        try (var ignored = grantQuery()) {
            assertThat(service.saveLocations(item, List.of(line(1L, "A")))).isFalse();
            assertThatThrownBy(() -> service.saveLocations(item, List.of(line(1L, "B")))).isInstanceOf(BusinessException.class);
            assertThatThrownBy(() -> service.saveLocations(item, List.of(line(2L, "B")))).isInstanceOf(BusinessException.class);
            item.setSpecifications(List.of("A"));
            assertThatThrownBy(() -> service.saveLocations(item, null)).isInstanceOf(BusinessException.class);
            verify(bindings, never()).update(any(MaterialItemLocationEntity.class), any());
            item.setSpecifications(List.of("A", "B"));
            assertThat(service.saveLocations(item, List.of())).isTrue();
            verify(bindings).update(any(MaterialItemLocationEntity.class), any());
        }
    }

    private org.mockito.MockedStatic<StpAdminUtil> grantQuery() {
        var auth = mockStatic(StpAdminUtil.class, org.mockito.Mockito.CALLS_REAL_METHODS);
        var logic = mock(cn.dev33.satoken.stp.StpLogic.class);
        auth.when(StpAdminUtil::getLogic).thenReturn(logic);
        when(logic.hasPermission(anyString())).thenReturn(true);
        return auth;
    }

    private MaterialItemDetails locations(MaterialItemDao items, MaterialItemLocationDao bindings, List<Long> visible) {
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
                new org.apache.ibatis.builder.MapperBuilderAssistant(new com.baomidou.mybatisplus.core.MybatisConfiguration(), ""),
                MaterialItemLocationEntity.class);
        var service = new MaterialItemDetails(null, null, null, null, null, null, null, null, items, fields);
        var sources = mock(BasicLocationDao.class);
        var resolver = mock(DataScopeResolver.class);
        ReflectionTestUtils.setField(service, "bindings", bindings);
        ReflectionTestUtils.setField(service, "locations", sources);
        ReflectionTestUtils.setField(service, "resolver", resolver);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 1L, List.of(), null, visible));
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        item.setId(10L);
        item.setSpecifications(List.of("A", "B"));
        var rows = new java.util.ArrayList<MaterialItemLocationEntity>();
        var targets = new java.util.ArrayList<BasicLocationEntity>();
        for (long id = 1; id <= 2; id++) {
            var row = new MaterialItemLocationEntity();
            row.setId(id);
            row.setVersion(3);
            row.setItemId(item.getId());
            row.setLocationId(id);
            row.setSpecName(id == 1 ? "A" : "B");
            row.setColorCode("");
            rows.add(row);
            var target = new BasicLocationEntity();
            target.setId(id);
            target.setWarehouseId(id);
            target.setEnabled(true);
            targets.add(target);
        }
        when(bindings.selectList(any())).thenReturn(rows);
        when(bindings.update(any(MaterialItemLocationEntity.class), any())).thenReturn(1);
        when(sources.lockByIds(any())).thenReturn(targets);
        return service;
    }

    private MaterialItemParts.Location line(Long id, String name) {
        var line = new MaterialItemParts.Location();
        line.setId(id);
        line.setSpecName(name);
        return line;
    }

    private static MaterialItemParts.Element element(String level, String name, String ratio) {
        var row = new MaterialItemParts.Element();
        row.setLevelName(level);
        row.setName(name);
        row.setRatio(new BigDecimal(ratio));
        return row;
    }
}

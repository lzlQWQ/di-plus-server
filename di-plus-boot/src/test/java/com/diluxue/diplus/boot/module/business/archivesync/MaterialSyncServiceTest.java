package com.diluxue.diplus.boot.module.business.archivesync;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.archivesync.dao.ArchiveSyncDao;
import com.diluxue.diplus.boot.module.business.archivesync.domain.dto.ArchiveSyncAddDTO;
import com.diluxue.diplus.boot.module.business.archivesync.service.ArchiveSyncService;
import com.diluxue.diplus.boot.module.business.archivesync.service.MaterialSyncService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialItemParts;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemSpecDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemSpecEntity;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 使用内存替身核对主档、规格及颜色的授权和写入参数。
 * @author lzl
 */
class MaterialSyncServiceTest {
    private static final ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();
    private static final String ITEM = """
            {"kind":"material_item","sourceKey":"80","operation":"INSERT",
             "after":{"accessory_flag":"0","code":"0012","name":"面料一","category_id":"2",
                      "purchase_unit_id":"7","process_unit_id":"8","purchase_price":"12.3400"}}
            """;
    private static final String SPEC = """
            {"kind":"material_item_spec","sourceKey":"31","operation":"INSERT",
             "after":{"item_id":"80","accessory_flag":"0","sort_order":"16","name":"规格甲","spec_price":"0.3400"}}
            """;
    private final ArchiveSyncDao sync = mock(ArchiveSyncDao.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final MaterialItemService items = mock(MaterialItemService.class);
    private final MaterialItemSpecDao specs = mock(MaterialItemSpecDao.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final SnowflakeIdGenerator ids = mock(SnowflakeIdGenerator.class);
    private final ObjectMapper json = new ObjectMapper();
    private final List<String> grants = new ArrayList<>();
    private ArchiveSyncService receiver;

    @BeforeEach
    void setup() {
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
                new org.apache.ibatis.builder.MapperBuilderAssistant(new com.baomidou.mybatisplus.core.MybatisConfiguration(), ""),
                MaterialItemSpecEntity.class);
        RequestUser account = mock(RequestUser.class);
        when(account.getUserId()).thenReturn(91L);
        RequestUtil.setRequestUser(account);
        RequestUtil.setOpenAccount(91L);
        RequestUtil.setOpenRouteVerifier(grants::add);
        UserPermission rights = new UserPermission();
        rights.setPermissionList(List.of("material:item:query", "material:accessory:query"));
        RequestUtil.setPermissionSource(() -> rights);
        when(sync.currentDatabase()).thenReturn("di_plus_coop_qa");
        when(sync.findReceipt("e1")).thenReturn(LocalDateTime.of(2026, 12, 29, 10, 0));
        when(sync.findLocalKey("material_category", "2")).thenReturn("102");
        when(sync.findLocalKey("product_unit", "7")).thenReturn("107");
        when(sync.findLocalKey("product_unit", "8")).thenReturn("108");
        when(ids.nextLongId()).thenReturn(10L, 11L, 12L);
        var material = new MaterialSyncService(items, specs, sync, ids, fields, VALIDATORS.getValidator(), resolver);
        receiver = new ArchiveSyncService(sync, null, null, null, null, material, null, fields, ids, VALIDATORS.getValidator(), json, resolver);
    }

    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    @AfterAll
    static void finish() {
        VALIDATORS.close();
    }

    private ArchiveSyncAddDTO request(String... changes) throws Exception {
        return json.readValue("""
                {"eventKey":"e1","mode":"INCREMENTAL","actions":[],"changes":[%s]}
                """.formatted(String.join(",", changes)), ArchiveSyncAddDTO.class);
    }

    private MaterialItemEntity item(boolean accessory) {
        var row = new MaterialItemEntity();
        row.setId(880L);
        row.setVersion(3);
        row.setCode("0012");
        row.setName("面料一");
        row.setAccessoryFlag(accessory);
        row.setCategoryId(102L);
        row.setPurchaseUnitId(107L);
        row.setProcessUnitId(108L);
        row.setPurchasePrice(new BigDecimal("12.34"));
        return row;
    }

    private MaterialItemSpecEntity spec(String price) {
        var row = new MaterialItemSpecEntity();
        row.setId(331L);
        row.setItemId(880L);
        row.setSortOrder(16);
        row.setName("规格甲");
        row.setSpecPrice(new BigDecimal(price));
        return row;
    }

    private String color(String key, String operation, String before, String after) {
        return """
                {"kind":"material_item_color","sourceKey":"%s","operation":"%s","before":%s,"after":%s}
                """.formatted(key, operation, before, after);
    }

    private String image(String name, String order) {
        return """
                {"item_id":"80","accessory_flag":"0","name":"%s","code":"01","sort_order":"%s"}
                """.formatted(name, order);
    }

    @Test
    void colorChangeKeepsUnrelatedRowsOrdersTiesAndReusesDisabledId() throws Exception {
        var stored = item(false);
        var original = new MaterialItemParts.Color();
        original.setId("820");
        original.setSortOrder(9);
        original.setName("浅蓝");
        original.setCode("01");
        stored.setColors(List.of(original));
        when(sync.findLocalKey("material_item", "80")).thenReturn("880");
        when(sync.findSourceKey("material_item_color", "880:820")).thenReturn("20");
        when(sync.findLocalKey("material_item_color", "30")).thenReturn("880:830");
        when(items.lockSource(880L)).thenReturn(stored);
        doAnswer(call -> {
            var value = call.<MaterialItemUpdateDTO>getArgument(0);
            assertEquals(List.of("830", "10", "820"), value.getColors().stream().map(MaterialItemParts.Color::getId).toList());
            assertEquals("深蓝", value.getColors().get(1).getName());
            stored.setColors(value.getColors());
            return null;
        }).when(items).update(any(MaterialItemUpdateDTO.class));
        var input = request(color("11", "INSERT", null, image("深蓝", "9")),
                color("30", "INSERT", null, image("蓝", "4")));
        assertEquals("APPLIED", receiver.apply(input).getStatus());
        verify(fields).requireEdit("materialItem", "colors");
        verify(sync).insertLink(11L, "material_item_color", "11", "880:10");
        verify(sync, never()).insertLink(anyLong(), eq("material_item_color"), eq("30"), anyString());
    }

    @Test
    void reactivationCannotMoveAColorFromAnotherItem() throws Exception {
        when(sync.findLocalKey("material_item", "80")).thenReturn("880");
        when(sync.findLocalKey("material_item_color", "30")).thenReturn("881:830");
        when(items.lockSource(880L)).thenReturn(item(false));
        var input = request(color("30", "INSERT", null, image("蓝", "4")));
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        verify(items, never()).update(any(MaterialItemUpdateDTO.class));
        verify(sync, never()).insertLink(anyLong(), anyString(), anyString(), anyString());
    }

    @Test
    void colorDeletionChecksOriginalNameAndClearsLastRow() throws Exception {
        var stored = item(false);
        var original = new MaterialItemParts.Color();
        original.setId("820");
        original.setSortOrder(9);
        original.setName("浅蓝");
        original.setCode("01");
        stored.setColors(List.of(original));
        when(sync.findLocalKey("material_item", "80")).thenReturn("880");
        when(sync.findLocalKey("material_item_color", "20")).thenReturn("880:820");
        when(items.lockSource(880L)).thenReturn(stored);
        var stale = request(color("20", "DELETE", image("旧蓝", "9"), null));
        assertThrows(BusinessException.class, () -> receiver.apply(stale));
        verify(items, never()).update(any(MaterialItemUpdateDTO.class));
        doAnswer(call -> {
            assertTrue(call.<MaterialItemUpdateDTO>getArgument(0).getColors().isEmpty());
            stored.setColors(null);
            return null;
        }).when(items).update(any(MaterialItemUpdateDTO.class));
        assertEquals("APPLIED", receiver.apply(request(color("20", "DELETE", image("浅蓝", "9"), null))).getStatus());
        verify(sync, never()).insertLink(anyLong(), anyString(), anyString(), anyString());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void acceptsMaterialAndSpecificationUnderTheirOwnPermissions(boolean accessory) throws Exception {
        String type = accessory ? "1" : "0";
        String resource = accessory ? "materialAccessory" : "materialItem";
        var input = request(ITEM.replace("\"0\"", "\"" + type + "\""), SPEC.replace("\"0\"", "\"" + type + "\""));
        when(items.create(any())).thenAnswer(call -> {
            var add = call.<com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemAddDTO>getArgument(0);
            assertEquals(accessory, MaterialArchive.current().accessory());
            assertEquals("0012", add.getCode());
            assertEquals(107L, add.getPurchaseUnitId());
            assertEquals(108L, add.getProcessUnitId());
            assertEquals(16, add.getSpecs().getFirst().getSortOrder());
            add.getSpecs().getFirst().setId(331L);
            return "880";
        });
        when(items.lockSource(880L)).thenReturn(item(accessory));
        when(specs.selectList(any())).thenReturn(List.of(spec("0.34")));
        assertEquals("APPLIED", receiver.apply(input).getStatus());
        assertEquals(List.of("POST /openapi/material/" + (accessory ? "accessory" : "item")), grants);
        verify(fields).requireEdit(resource, "specifications");
        verify(fields, atLeastOnce()).requireEdit(resource, "specPrice");
        verify(sync).insertLink(10L, "material_item", "80", "880");
        verify(sync).insertLink(11L, "material_item_spec", "31", "331");
        assertEquals(MaterialArchive.FABRIC, MaterialArchive.current());
    }

    /** 面料建档保留自己的操作权限，引用款号还须具备原字段查看权并匹配当前阶段。 */
    @Test
    void itemBindingRequiresCurrentProductStageAndSourceFieldsBeforeCreatingMaterial() throws Exception {
        var input = request(ITEM.replace("\"category_id\":\"2\"", "\"category_id\":\"2\",\"bind_item_id\":\"20\""));
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 91L, List.of())
                .withProductStage(ResolvedDataScope.ProductStage.DESIGN);
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(scope);
        RequestUtil.getUserPermission().setPermissionList(List.of("material:item:query", "product:item:query", "product:item:queryDesignItem"));
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        verify(sync, never()).findProductKey(any(), any());
        when(fields.canView(eq("productItem"), anyString())).thenReturn(true);
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        verify(sync).findProductKey("20", scope);
        verify(items, never()).create(any());
        when(sync.findProductKey("20", scope)).thenReturn(42L);
        var saved = item(false);
        saved.setBindItemId(42L);
        when(items.lockSource(880L)).thenReturn(saved);
        when(items.create(any())).thenAnswer(call -> {
            var add = call.<com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemAddDTO>getArgument(0);
            assertEquals(42L, add.getBindItemId());
            return "880";
        });
        assertEquals("APPLIED", receiver.apply(input).getStatus());
        verify(sync, never()).findLocalKey(eq("product_item"), any());
        verify(fields, atLeastOnce()).requireEdit("materialItemCreate", "bindItemId");
    }

    /** 清空绑定时也先核实来源前值，隐藏款号不可通过原值比较或移除操作探知。 */
    @Test
    void hiddenOriginalItemCannotBeDetachedByArchiveSync() throws Exception {
        var input = request("""
                {"kind":"material_item","sourceKey":"80","operation":"UPDATE",
                 "before":{"accessory_flag":"0","bind_item_id":"20"},
                 "after":{"accessory_flag":"0","bind_item_id":null}}
                """);
        RequestUtil.getUserPermission().setPermissionList(List.of("material:item:query", "product:item:query", "product:item:queryFormalItem"));
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 91L, List.of())
                .withProductStage(ResolvedDataScope.ProductStage.FORMAL);
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(scope);
        when(fields.canView(eq("productItem"), anyString())).thenReturn(true);
        when(sync.findLocalKey("material_item", "80")).thenReturn("880");
        var old = item(false);
        old.setBindItemId(42L);
        when(items.lockSource(880L)).thenReturn(old);
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        verify(sync).findProductKey("20", scope);
        verify(sync, never()).findLocalKey(eq("product_item"), any());
        verify(items, never()).update(any(MaterialItemUpdateDTO.class));
    }

    @Test
    void updatesOnlyPriceUsingOriginalOwnerAndStableSpecificationId() throws Exception {
        var input = request("""
                {"kind":"material_item_spec","sourceKey":"31","operation":"UPDATE",
                 "before":{"item_id":"80","accessory_flag":"0","spec_price":"0.3400"},
                 "after":{"item_id":"80","accessory_flag":"0","spec_price":"1.2300"}}
                """);
        when(sync.findLocalKey("material_item", "80")).thenReturn("880");
        when(sync.findLocalKey("material_item_spec", "31")).thenReturn("331");
        when(items.lockSource(880L)).thenReturn(item(false));
        when(specs.selectList(any())).thenReturn(List.of(spec("0.34")), List.of(spec("1.23")));
        receiver.apply(input);
        verify(items).update(argThat((MaterialItemUpdateDTO dto) -> dto.getId() == 880L && dto.getVersion() == 3
                && dto.getSpecs().getFirst().getId() == 331L
                && dto.getSpecs().getFirst().getSpecPrice().equals(new BigDecimal("1.2300"))));
        assertEquals(List.of("PUT /openapi/material/item"), grants);
        verify(sync, never()).insertLink(any(), any(), any(), any());
    }

    @Test
    void rejectsMissingUnitsUnknownColumnsNumericInputAndMismatchedType() throws Exception {
        for (String invalid : List.of(ITEM.replace("\"8\"", "\"88\""), ITEM.replace("name", "invoice_no"),
                ITEM.replace("\"12.3400\"", "12.34"), ITEM.replace("0012", " 0012"))) {
            var input = request(invalid);
            assertThrows(BusinessException.class, () -> receiver.apply(input));
        }
        var mixed = request(ITEM, SPEC.replace("\"0\"", "\"1\""));
        assertThrows(BusinessException.class, () -> receiver.apply(mixed));
        verifyNoInteractions(items);
    }

    @Test
    void refusesRoundingOrMissingSpecificationLink() throws Exception {
        var input = request(ITEM);
        when(items.create(any())).thenReturn("880");
        var changed = item(false);
        changed.setPurchasePrice(BigDecimal.ONE);
        when(items.lockSource(880L)).thenReturn(changed);
        assertThrows(BusinessException.class, () -> receiver.apply(input));
        var missing = request("""
                {"kind":"material_item_spec","sourceKey":"31","operation":"DELETE",
                 "before":{"item_id":"80","accessory_flag":"0","name":"规格甲"}}
                """);
        when(sync.findLocalKey("material_item", "80")).thenReturn("880");
        when(specs.selectList(any())).thenReturn(List.of());
        assertThrows(BusinessException.class, () -> receiver.apply(missing));
        verify(items, never()).update(any(MaterialItemUpdateDTO.class));
    }
}

package com.diluxue.diplus.boot.module.business.product.item.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.archivesync.domain.dto.ArchiveSyncAddDTO.Change;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSetSkuDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.*;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.TextNode;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

/**
 * 按实际套装组成、主款规格和子款色码验证衣智对应关系。
 * @author lzl
 */
class ProductSetSyncTest {
    /** 页面和同步共用的业务服务。 */
    private final ProductItemServiceImpl service = mock(ProductItemServiceImpl.class, CALLS_REAL_METHODS);
    /** 只返回当前可见款号和规格。 */
    private final ProductItemDao dao = mock(ProductItemDao.class);
    /** 唯一的套装对照持久化入口。 */
    private final ProductSetSkuDao links = mock(ProductSetSkuDao.class);
    /** 控制子款色码可见性。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 停用中的主款规格。 */
    private final ProductSkuEntity parent = sku(1, 11, 101, 102, true);
    /** 已启用的实际子规格。 */
    private final ProductSkuEntity child = sku(2, 22, 201, 202, false);

    /** 建立唯一组成、原款和子款；主款码与子款码主键刻意不同。 */
    @BeforeEach
    void setup() {
        for (Class<?> type : List.of(ProductItemEntity.class, ProductSetSkuEntity.class)) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getName()), type);
        }
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        ReflectionTestUtils.setField(service, "mappingDao", links);
        ReflectionTestUtils.setField(service, "pageDesign", mock(PageDesignService.class));
        ReflectionTestUtils.setField(service, "resolver", mock(DataScopeResolver.class));
        ReflectionTestUtils.setField(service, "scopes", mock(DataScopeOperations.class));
        ReflectionTestUtils.setField(service, "fields", fields);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 只有主档 1 可以按组成 3 引用子款 2。
        var master = new ProductItemEntity();
        master.setId(1L);
        master.setSetFlag(true);
        master.setDisabledFlag(false);
        master.setVersion(4);
        var member = new ProductItemEntity();
        member.setId(2L);
        member.setSetFlag(false);
        member.setDisabledFlag(false);
        var part = new ProductSetPartEntity();
        part.setId(3L);
        part.setSetItemId(1L);
        part.setChildItemId(2L);
        when(dao.selectList(any())).thenReturn(List.of(master));
        when(dao.lockItems(any(), any())).thenReturn(List.of(master, member));
        when(dao.readParts(eq(1L), eq(false), any())).thenReturn(List.of(part));
        when(dao.lockSkus(any(), any())).thenReturn(List.of(parent, child));
        // 子款的业务编码与实际规格行关联。
        var color = new ProductItemColorEntity();
        color.setId(201L);
        color.setCode("01");
        var size = new ProductItemSizeEntity();
        size.setId(202L);
        size.setCode("XL");
        when(dao.readColors(eq(2L), eq(false), any())).thenReturn(List.of(color));
        when(dao.readSizes(eq(2L), eq(false), any())).thenReturn(List.of(size));
        when(dao.update(any(ProductItemEntity.class), any())).thenReturn(1);
        when(links.insert(any(ProductSetSkuEntity.class))).thenReturn(1);
    }

    /** 生成实际在库的色码组合。 */
    private static ProductSkuEntity sku(long owner, long id, long color, long size, boolean disabled) {
        var sku = new ProductSkuEntity();
        sku.setId(id);
        sku.setItemId(owner);
        sku.setItemColorId(color);
        sku.setItemSizeId(size);
        sku.setDisabledFlag(disabled);
        return sku;
    }

    /** 生成已按原键换成本端款色或款码主键的前后镜像。 */
    private static Change axis(String dimension, String code) {
        var row = new Change();
        row.setKind("ba_item_suit_" + dimension);
        row.setOperation("INSERT");
        row.setBefore(Map.of());
        row.setAfter(Map.of("item_id", TextNode.valueOf("1"), "suit_id", TextNode.valueOf("3"),
                "item_" + dimension + "_id", TextNode.valueOf("color".equals(dimension) ? "101" : "102"),
                dimension + "_code", TextNode.valueOf(code)));
        return row;
    }

    /** 两维交叉后只产生一份真实规格对照。 */
    @Test
    void linksExactChildSkuOnce() {
        try (var session = mockStatic(RequestUtil.class)) {
            service.syncSetMappings(1L, List.of(axis("size", "XL"), axis("color", "01")));
        }
        verify(links).insert(argThat((ProductSetSkuEntity link) -> link.getPartId() == 3L
                && link.getSetSkuId() == 11L && link.getChildSkuId() == 22L));
    }

    /** 缺一维、同色码有多个品牌规格、主规格已启用、看不到子款编码均须拒绝。 */
    @Test
    void rejectsMissingAmbiguousEnabledAndHiddenMappingsBeforeWrite() {
        var rows = List.of(axis("color", "01"), axis("size", "XL"));
        assertThrows(BusinessException.class, () -> service.syncSetMappings(1L, rows.subList(0, 1)));
        when(dao.lockSkus(any(), any())).thenReturn(List.of(parent, child, sku(2, 24, 201, 202, false)));
        assertThrows(BusinessException.class, () -> service.syncSetMappings(1L, rows));
        when(dao.lockSkus(any(), any())).thenReturn(List.of(parent, child));
        parent.setDisabledFlag(false);
        assertThrows(BusinessException.class, () -> service.syncSetMappings(1L, rows));
        parent.setDisabledFlag(true);
        when(fields.canView("productItemColor", "code")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.syncSetMappings(1L, rows));
        verifyNoInteractions(links);
    }

    /** 局部改色时沿用已核实的尺码，错误前值不允许覆盖现有映射。 */
    @Test
    void singleColorChangeRequiresMatchingPriorSku() {
        var link = new ProductSetSkuEntity();
        link.setId(73L);
        link.setSetSkuId(11L);
        link.setPartId(3L);
        link.setChildSkuId(22L);
        link.setVersion(2);
        when(dao.readMappings(eq(11L), eq(false), any())).thenReturn(List.of(link));
        var change = axis("color", "01");
        change.setOperation("UPDATE");
        change.setBefore(axis("color", "02").getAfter());
        assertThrows(BusinessException.class, () -> service.syncSetMappings(1L, List.of(change)));
        verifyNoInteractions(links);
        change.setBefore(change.getAfter());
        change.setAfter(new java.util.HashMap<String, JsonNode>(change.getBefore()));
        change.getAfter().put("color_code", TextNode.valueOf("02"));
        // 目标色码 02 的另一件子规格，不能替换未修改的尺码。
        var red = new ProductItemColorEntity();
        red.setId(203L);
        red.setCode("02");
        var original = new ProductItemColorEntity();
        original.setId(201L);
        original.setCode("01");
        when(dao.readColors(eq(2L), eq(false), any())).thenReturn(List.of(original, red));
        when(dao.lockSkus(any(), any())).thenReturn(List.of(parent, child, sku(2, 24, 203, 202, false)));
        when(links.update(any(ProductSetSkuEntity.class), any())).thenReturn(1);
        try (var session = mockStatic(RequestUtil.class)) {
            service.syncSetMappings(1L, List.of(change));
        }
        verify(links).update(any(ProductSetSkuEntity.class), any());
    }
}

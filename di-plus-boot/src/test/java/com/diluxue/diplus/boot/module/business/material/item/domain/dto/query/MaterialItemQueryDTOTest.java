package com.diluxue.diplus.boot.module.business.material.item.domain.dto.query;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.dto.query.MaterialConversionQueryDTO;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.entity.MaterialConversionEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mockStatic;

/**
 * 档案搜索字段权限。
 * @author Codex
 * @since 2026/12/23
 */
class MaterialItemQueryDTOTest {
    /** 分类列按可见编码与名称排序，单独收回来源查询权时拒绝使用。 */
    @Test
    void categoryLabelOnlyUsesTheReadableParts() {
        // 单独运行时初始化实体元数据。
        if (TableInfoHelper.getTableInfo(MaterialItemEntity.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "test"), MaterialItemEntity.class);
        }
        var fields = spy(new FieldAccess());
        try (var ignored = fields.activate(); var permissions = mockStatic(StpAdminUtil.class)) {
            var query = new MaterialItemQueryDTO();
            var order = new PageParam.HeaderSort();
            order.setField("categoryId");
            order.setAsc(true);
            query.setHeaderSort(order);
            doReturn(true).when(fields).canView("materialItem", "categoryId");
            doReturn(true).when(fields).canView("materialCategory", "name");
            assertThrows(BusinessException.class, () -> query.toWrapper(false));
            permissions.when(() -> StpAdminUtil.hasPermission("material:category:query")).thenReturn(true);
            assertThat(query.toWrapper(false).getSqlSegment()).contains("SELECT c.name FROM material_category").doesNotContain("c.code");
            doReturn(true).when(fields).canView("materialCategory", "code");
            assertThat(query.toWrapper(false).getSqlSegment()).contains("CONCAT_WS(' · ', c.code, c.name)");
        }
    }

    /** 执行流程：复现显示名称查排 -> 分别收回两个列表的字段权限 -> 验证中文布尔值和字面通配符。 */
    @Test
    void unitHeadersUseTheDisplayedLabelAndEnforceEachResource() {
        // 使用真实实体元数据构造 MP 的筛选、排序片段，无需字典库或测试授权。
        for (var entity : List.of(MaterialItemEntity.class, MaterialConversionEntity.class)) {
            if (TableInfoHelper.getTableInfo(entity) == null) {
                TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "test"), entity);
            }
        }
        // 两个页面使用同名列，分别检查其资源授权。
        var fields = spy(new FieldAccess());
        try (var ignored = fields.activate()) {
            // 采购单位按显示值筛选，工艺单位按名称排序。
            var filter = new PageParam.HeaderFilter();
            filter.setField("purchaseUnitId");
            filter.setValue("公斤%_");
            var sort = new PageParam.HeaderSort();
            sort.setField("processUnitId");
            sort.setAsc(true);
            var conversion = new MaterialConversionQueryDTO();
            conversion.setHeaderFilters(List.of(filter));
            conversion.setHeaderSort(sort);
            var item = new MaterialItemQueryDTO();
            item.setHeaderFilters(List.of(filter));
            item.setHeaderSort(sort);
            // 单独给过滤列权限不能指定隐藏列排序，另一个资源也不应获得权限。
            doReturn(true).when(fields).canView("materialConversion", "purchaseUnitId");
            assertThrows(BusinessException.class, conversion::toWrapper);
            doReturn(true).when(fields).canView("materialConversion", "processUnitId");
            assertThrows(BusinessException.class, () -> item.toWrapper(false));
            var wrapper = conversion.toWrapper();
            assertThat(wrapper.getSqlSegment()).contains("SELECT u.data_label", "d.dict_code='product_unit'",
                    "d.deleted=0 AND u.deleted=0", "material_conversion.purchase_unit_id), '已失效') LIKE",
                    "ORDER BY COALESCE", "material_conversion.process_unit_id), '已失效') ASC")
                    .doesNotContain("公斤", "disabled_flag=0");
            assertThat(wrapper.getParamNameValuePairs()).containsValue("%公斤\\%\\_%");
            // 物料列表不能误用换算表别名；取消授权后不能再使用原筛选。
            doReturn(true).when(fields).canView("materialItem", "processUnitId");
            assertThrows(BusinessException.class, () -> item.toWrapper(false));
            doReturn(true).when(fields).canView("materialItem", "purchaseUnitId");
            sort.setAsc(false);
            assertThat(item.toWrapper(false).getSqlSegment()).contains("material_item.purchase_unit_id), '已失效') LIKE",
                    "material_item.process_unit_id), '已失效') DESC").doesNotContain("material_conversion.");
            // byWeight 的字段名不含 Flag，按界面的是、否匹配。
            filter.setField("byWeight");
            filter.setValue("是");
            assertThrows(BusinessException.class, conversion::toWrapper);
            doReturn(true).when(fields).canView("materialConversion", "byWeight");
            var weight = conversion.toWrapper();
            assertThat(weight.getSqlSegment()).contains("by_weight WHEN 1 THEN '是' ELSE '否' END LIKE");
            assertThat(weight.getParamNameValuePairs()).containsValue("%是%");
        }
    }

    /** 执行流程：模拟无权限和仅可读名称的账号，检查搜索列及精确筛选。 */
    @Test
    void limitsKeywordAndFiltersToVisibleFields() {
        // 独立运行时为 Lambda 查询初始化元数据。
        if (TableInfoHelper.getTableInfo(MaterialItemEntity.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "test"), MaterialItemEntity.class);
        }
        var fields = spy(new FieldAccess());
        try (var ignored = fields.activate()) {
            var query = new MaterialItemQueryDTO();
            query.setKeyword("布料");
            assertTrue(query.toWrapper(false).getSqlSegment().contains("IS NULL"));
            // 未展示的供应商与备注不能通过查询结果探测。
            doReturn(true).when(fields).canView("materialItem", "name");
            String sql = query.toWrapper(false).getSqlSegment();
            assertTrue(sql.contains("name LIKE"));
            assertFalse(sql.contains("supplier"));
            assertFalse(sql.contains("remark"));
            query.setHasImage(true);
            assertThrows(BusinessException.class, () -> query.toWrapper(false));
        }
    }
}

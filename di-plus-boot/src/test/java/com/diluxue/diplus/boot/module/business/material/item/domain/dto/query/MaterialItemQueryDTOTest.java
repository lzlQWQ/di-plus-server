package com.diluxue.diplus.boot.module.business.material.item.domain.dto.query;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.doReturn;

/**
 * 档案搜索字段权限。
 * @author Codex
 * @since 2026/12/23
 */
class MaterialItemQueryDTOTest {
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

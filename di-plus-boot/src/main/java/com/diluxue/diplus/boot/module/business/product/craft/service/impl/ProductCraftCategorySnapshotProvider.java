package com.diluxue.diplus.boot.module.business.product.craft.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.product.craft.dao.ProductCraftCategoryDao;
import com.diluxue.diplus.boot.module.business.product.craft.domain.entity.ProductCraftCategoryEntity;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 工艺说明分类数据变更审计快照提供器（业务类型编码 103）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Component
@RequiredArgsConstructor
public class ProductCraftCategorySnapshotProvider implements DataChangeLogSnapshotProvider {

    private final ProductCraftCategoryDao productCraftCategoryDao;

    /**
     * 判断是否支持指定审计业务类型编码。
     *
     * <p>执行流程：步骤一 -> 核对业务类型编码是否等于工艺说明分类常量 103。</p>
     *
     * @param businessType 审计业务类型编码
     * @return 等于 103 返回 {@code true}
     */
    @Override
    public boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_CATEGORY_VALUE;
    }

    /**
     * 按主键只读查询工艺说明分类审计快照。
     *
     * <p>执行流程：步骤一 -> 主键为空返回 null -> 步骤二 -> 单表只读投影分类字段 ->
     * 步骤三 -> 不存在返回 null，存在则组装带中文标签的快照对象返回。</p>
     *
     * @param targetDataId 分类主键 ID
     * @return 分类审计快照，不存在返回 {@code null}
     */
    @Override
    public Object snapshot(Long targetDataId) {
        if (targetDataId == null) {
            return null;
        }
        ProductCraftCategoryEntity entity = productCraftCategoryDao.selectOne(Wrappers.<ProductCraftCategoryEntity>lambdaQuery()
                .select(
                        ProductCraftCategoryEntity::getId,
                        ProductCraftCategoryEntity::getParentId,
                        ProductCraftCategoryEntity::getCode,
                        ProductCraftCategoryEntity::getAutoCode,
                        ProductCraftCategoryEntity::getName,
                        ProductCraftCategoryEntity::getSortOrder,
                        ProductCraftCategoryEntity::getRemark,
                        ProductCraftCategoryEntity::getVersion
                )
                .eq(ProductCraftCategoryEntity::getId, targetDataId));
        if (entity == null) {
            return null;
        }
        CraftCategoryAuditSnapshot snapshot = new CraftCategoryAuditSnapshot();
        snapshot.setId(entity.getId());
        snapshot.setParentId(entity.getParentId());
        snapshot.setCode(entity.getCode());
        snapshot.setAutoCode(entity.getAutoCode());
        snapshot.setName(entity.getName());
        snapshot.setSortOrder(entity.getSortOrder());
        snapshot.setRemark(entity.getRemark());
        snapshot.setVersion(entity.getVersion());
        return snapshot;
    }

    /**
     * 工艺说明分类结构化审计快照模型。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    static final class CraftCategoryAuditSnapshot {

        /** 分类主键 ID。 */
        @DataChangeLogFieldLabel("主键 ID")
        private Long id;

        /** 上级分类 ID。 */
        @DataChangeLogFieldLabel("上级分类")
        private Long parentId;

        /** 分类编码。 */
        @DataChangeLogFieldLabel("分类编码")
        private String code;

        /** 是否自动编号。 */
        @DataChangeLogFieldLabel("是否自动编号")
        private Integer autoCode;

        /** 分类名称。 */
        @DataChangeLogFieldLabel("分类名称")
        private String name;

        /** 排序号。 */
        @DataChangeLogFieldLabel("排序号")
        private Integer sortOrder;

        /** 备注。 */
        @DataChangeLogFieldLabel("备注")
        private String remark;

        /** 版本号。 */
        @DataChangeLogFieldLabel("版本号")
        private Integer version;
    }
}

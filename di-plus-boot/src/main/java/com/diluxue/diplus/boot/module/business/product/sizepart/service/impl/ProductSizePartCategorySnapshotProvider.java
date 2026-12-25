package com.diluxue.diplus.boot.module.business.product.sizepart.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.product.sizepart.dao.ProductSizePartCategoryDao;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.entity.ProductSizePartCategoryEntity;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 尺寸部位分类数据变更审计快照提供器（业务类型编码 105）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Component
@RequiredArgsConstructor
public class ProductSizePartCategorySnapshotProvider implements DataChangeLogSnapshotProvider {

    private final ProductSizePartCategoryDao productSizePartCategoryDao;

    /**
     * 判断是否支持指定审计业务类型编码。
     *
     * <p>执行流程：步骤一 -> 核对业务类型编码是否等于尺寸部位分类常量 105。</p>
     *
     * @param businessType 审计业务类型编码
     * @return 等于 105 返回 {@code true}
     */
    @Override
    public boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_PART_CATEGORY_VALUE;
    }

    /**
     * 按主键只读查询尺寸部位分类审计快照。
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
        ProductSizePartCategoryEntity entity = productSizePartCategoryDao.selectOne(
                Wrappers.<ProductSizePartCategoryEntity>lambdaQuery()
                        .select(
                                ProductSizePartCategoryEntity::getId,
                                ProductSizePartCategoryEntity::getParentId,
                                ProductSizePartCategoryEntity::getCode,
                                ProductSizePartCategoryEntity::getAutoCode,
                                ProductSizePartCategoryEntity::getName,
                                ProductSizePartCategoryEntity::getSizeGroupId,
                                ProductSizePartCategoryEntity::getBaseSizeId,
                                ProductSizePartCategoryEntity::getDetailSkipFlag,
                                ProductSizePartCategoryEntity::getFrontImageFileId,
                                ProductSizePartCategoryEntity::getBackImageFileId,
                                ProductSizePartCategoryEntity::getSortOrder,
                                ProductSizePartCategoryEntity::getRemark,
                                ProductSizePartCategoryEntity::getVersion
                        )
                        .eq(ProductSizePartCategoryEntity::getId, targetDataId));
        if (entity == null) {
            return null;
        }
        SizePartCategoryAuditSnapshot snapshot = new SizePartCategoryAuditSnapshot();
        snapshot.setId(entity.getId());
        snapshot.setParentId(entity.getParentId());
        snapshot.setCode(entity.getCode());
        snapshot.setAutoCode(entity.getAutoCode());
        snapshot.setName(entity.getName());
        snapshot.setSizeGroupId(entity.getSizeGroupId());
        snapshot.setBaseSizeId(entity.getBaseSizeId());
        snapshot.setDetailSkipFlag(entity.getDetailSkipFlag());
        snapshot.setFrontImageFileId(entity.getFrontImageFileId());
        snapshot.setBackImageFileId(entity.getBackImageFileId());
        snapshot.setSortOrder(entity.getSortOrder());
        snapshot.setRemark(entity.getRemark());
        snapshot.setVersion(entity.getVersion());
        return snapshot;
    }

    /**
     * 尺寸部位分类结构化审计快照模型。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    static final class SizePartCategoryAuditSnapshot {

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

        /** 关联尺码组 ID。 */
        @DataChangeLogFieldLabel("尺码组")
        private Long sizeGroupId;

        /** 基准尺码 ID。 */
        @DataChangeLogFieldLabel("基准尺码")
        private Long baseSizeId;

        /** 是否明细跳码。 */
        @DataChangeLogFieldLabel("是否明细跳码")
        private Integer detailSkipFlag;

        /** 正面测量示意图文件 ID。 */
        @DataChangeLogFieldLabel("正面测量示意图")
        private Long frontImageFileId;

        /** 背面测量示意图文件 ID。 */
        @DataChangeLogFieldLabel("背面测量示意图")
        private Long backImageFileId;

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

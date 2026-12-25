package com.diluxue.diplus.boot.module.business.product.sizepart.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.product.sizepart.dao.ProductSizePartDao;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.entity.ProductSizePartEntity;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * 尺寸部位档案数据变更审计快照提供器（业务类型编码 106）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Component
@RequiredArgsConstructor
public class ProductSizePartSnapshotProvider implements DataChangeLogSnapshotProvider {

    private final ProductSizePartDao productSizePartDao;

    /**
     * 判断是否支持指定审计业务类型编码。
     *
     * <p>执行流程：步骤一 -> 核对业务类型编码是否等于尺寸部位档案常量 106。</p>
     *
     * @param businessType 审计业务类型编码
     * @return 等于 106 返回 {@code true}
     */
    @Override
    public boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.PRODUCT_SIZE_PART_VALUE;
    }

    /**
     * 按主键只读查询尺寸部位档案审计快照。
     *
     * <p>执行流程：步骤一 -> 主键为空返回 null -> 步骤二 -> 单表只读投影尺寸部位核心业务字段 ->
     * 步骤三 -> 不存在返回 null，存在则组装带中文标签的快照对象返回。</p>
     *
     * @param targetDataId 尺寸部位主键 ID
     * @return 尺寸部位审计快照，不存在返回 {@code null}
     */
    @Override
    public Object snapshot(Long targetDataId) {
        if (targetDataId == null) {
            return null;
        }
        ProductSizePartEntity entity = productSizePartDao.selectOne(Wrappers.<ProductSizePartEntity>lambdaQuery()
                .select(
                        ProductSizePartEntity::getId,
                        ProductSizePartEntity::getCategoryId,
                        ProductSizePartEntity::getCode,
                        ProductSizePartEntity::getAutoCode,
                        ProductSizePartEntity::getName,
                        ProductSizePartEntity::getUnit,
                        ProductSizePartEntity::getMeasureMethod,
                        ProductSizePartEntity::getPositiveError,
                        ProductSizePartEntity::getNegativeError,
                        ProductSizePartEntity::getErrorText,
                        ProductSizePartEntity::getPermissibleTolerance,
                        ProductSizePartEntity::getPreSkipRule,
                        ProductSizePartEntity::getNextSkipRule,
                        ProductSizePartEntity::getLocationRemark,
                        ProductSizePartEntity::getMeasureImageFileId,
                        ProductSizePartEntity::getStatus,
                        ProductSizePartEntity::getSortOrder,
                        ProductSizePartEntity::getVersion
                )
                .eq(ProductSizePartEntity::getId, targetDataId));
        if (entity == null) {
            return null;
        }
        SizePartAuditSnapshot snapshot = new SizePartAuditSnapshot();
        snapshot.setId(entity.getId());
        snapshot.setCategoryId(entity.getCategoryId());
        snapshot.setCode(entity.getCode());
        snapshot.setAutoCode(entity.getAutoCode());
        snapshot.setName(entity.getName());
        snapshot.setUnit(entity.getUnit());
        snapshot.setMeasureMethod(entity.getMeasureMethod());
        snapshot.setPositiveError(entity.getPositiveError());
        snapshot.setNegativeError(entity.getNegativeError());
        snapshot.setErrorText(entity.getErrorText());
        snapshot.setPermissibleTolerance(entity.getPermissibleTolerance());
        snapshot.setPreSkipRule(entity.getPreSkipRule());
        snapshot.setNextSkipRule(entity.getNextSkipRule());
        snapshot.setLocationRemark(entity.getLocationRemark());
        snapshot.setMeasureImageFileId(entity.getMeasureImageFileId());
        snapshot.setStatus(entity.getStatus());
        snapshot.setSortOrder(entity.getSortOrder());
        snapshot.setVersion(entity.getVersion());
        return snapshot;
    }

    /**
     * 尺寸部位档案结构化审计快照模型。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    static final class SizePartAuditSnapshot {

        /** 尺寸部位主键 ID。 */
        @DataChangeLogFieldLabel("主键 ID")
        private Long id;

        /** 所属分类 ID。 */
        @DataChangeLogFieldLabel("所属分类")
        private Long categoryId;

        /** 编码。 */
        @DataChangeLogFieldLabel("编码")
        private String code;

        /** 是否自动编号。 */
        @DataChangeLogFieldLabel("是否自动编号")
        private Integer autoCode;

        /** 名称。 */
        @DataChangeLogFieldLabel("名称")
        private String name;

        /** 单位。 */
        @DataChangeLogFieldLabel("单位")
        private String unit;

        /** 测量方法。 */
        @DataChangeLogFieldLabel("测量方法")
        private String measureMethod;

        /** 正误差。 */
        @DataChangeLogFieldLabel("正误差")
        private BigDecimal positiveError;

        /** 负误差。 */
        @DataChangeLogFieldLabel("负误差")
        private BigDecimal negativeError;

        /** 误差文本。 */
        @DataChangeLogFieldLabel("误差文本")
        private String errorText;

        /** 允许公差。 */
        @DataChangeLogFieldLabel("允许公差")
        private String permissibleTolerance;

        /** 前跳规则。 */
        @DataChangeLogFieldLabel("前跳规则")
        private BigDecimal preSkipRule;

        /** 后跳规则。 */
        @DataChangeLogFieldLabel("后跳规则")
        private BigDecimal nextSkipRule;

        /** 位置备注。 */
        @DataChangeLogFieldLabel("位置备注")
        private String locationRemark;

        /** 测量图文件 ID。 */
        @DataChangeLogFieldLabel("测量图")
        private Long measureImageFileId;

        /** 启用状态。 */
        @DataChangeLogFieldLabel("启用状态")
        private Integer status;

        /** 排序号。 */
        @DataChangeLogFieldLabel("排序号")
        private Integer sortOrder;

        /** 版本号。 */
        @DataChangeLogFieldLabel("版本号")
        private Integer version;
    }
}

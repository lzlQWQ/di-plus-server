package com.diluxue.diplus.boot.module.business.product.craft.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.product.craft.dao.ProductCraftDao;
import com.diluxue.diplus.boot.module.business.product.craft.domain.entity.ProductCraftEntity;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 工艺说明数据变更审计快照提供器（业务类型编码 104）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Component
@RequiredArgsConstructor
public class ProductCraftSnapshotProvider implements DataChangeLogSnapshotProvider {

    private final ProductCraftDao productCraftDao;

    /**
     * 判断是否支持指定审计业务类型编码。
     *
     * <p>执行流程：步骤一 -> 核对业务类型编码是否等于工艺说明常量 104。</p>
     *
     * @param businessType 审计业务类型编码
     * @return 等于 104 返回 {@code true}
     */
    @Override
    public boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_VALUE;
    }

    /**
     * 按主键只读查询工艺说明审计快照（文件仅记录文件 ID 列表）。
     *
     * <p>执行流程：步骤一 -> 主键为空返回 null -> 步骤二 -> 单表只读投影工艺说明业务字段 ->
     * 步骤三 -> 不存在返回 null，存在则组装带中文标签的快照对象返回。</p>
     *
     * @param targetDataId 工艺说明主键 ID
     * @return 工艺说明审计快照，不存在返回 {@code null}
     */
    @Override
    public Object snapshot(Long targetDataId) {
        if (targetDataId == null) {
            return null;
        }
        ProductCraftEntity entity = productCraftDao.selectOne(Wrappers.<ProductCraftEntity>lambdaQuery()
                .select(
                        ProductCraftEntity::getId,
                        ProductCraftEntity::getCategoryId,
                        ProductCraftEntity::getCode,
                        ProductCraftEntity::getAutoCode,
                        ProductCraftEntity::getName,
                        ProductCraftEntity::getDescription,
                        ProductCraftEntity::getImageFileIds,
                        ProductCraftEntity::getAttachmentFileIds,
                        ProductCraftEntity::getRemark,
                        ProductCraftEntity::getVersion
                )
                .eq(ProductCraftEntity::getId, targetDataId));
        if (entity == null) {
            return null;
        }
        CraftAuditSnapshot snapshot = new CraftAuditSnapshot();
        snapshot.setId(entity.getId());
        snapshot.setCategoryId(entity.getCategoryId());
        snapshot.setCode(entity.getCode());
        snapshot.setAutoCode(entity.getAutoCode());
        snapshot.setName(entity.getName());
        snapshot.setDescription(entity.getDescription());
        snapshot.setImageFileIds(entity.getImageFileIds());
        snapshot.setAttachmentFileIds(entity.getAttachmentFileIds());
        snapshot.setRemark(entity.getRemark());
        snapshot.setVersion(entity.getVersion());
        return snapshot;
    }

    /**
     * 工艺说明结构化审计快照模型。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    static final class CraftAuditSnapshot {

        /** 工艺说明主键 ID。 */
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

        /** 工艺描述。 */
        @DataChangeLogFieldLabel("工艺描述")
        private String description;

        /** 图片文件 ID 列表。 */
        @DataChangeLogFieldLabel("图片")
        private List<Long> imageFileIds;

        /** 附件文件 ID 列表。 */
        @DataChangeLogFieldLabel("附件")
        private List<Long> attachmentFileIds;

        /** 备注。 */
        @DataChangeLogFieldLabel("备注")
        private String remark;

        /** 版本号。 */
        @DataChangeLogFieldLabel("版本号")
        private Integer version;
    }
}

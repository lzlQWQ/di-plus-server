package com.diluxue.diplus.boot.module.business.product.suitpart.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.product.suitpart.dao.ProductSuitPartDao;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.entity.ProductSuitPartEntity;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 套装部位档案数据变更审计快照提供器（业务类型编码 102）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Component
@RequiredArgsConstructor
public class ProductSuitPartSnapshotProvider implements DataChangeLogSnapshotProvider {

    private final ProductSuitPartDao productSuitPartDao;

    /**
     * 判断是否支持指定审计业务类型编码。
     *
     * <p>执行流程：步骤一 -> 比对传入业务类型编码是否等于套装部位档案常量 102 并返回结果。</p>
     *
     * @param businessType 审计业务类型编码
     * @return 等于 102 返回 {@code true}
     */
    @Override
    public boolean supports(int businessType) {
        // 仅承接套装部位档案业务类型 102
        return businessType == DataChangeLogBusinessTypeEnum.PRODUCT_SUIT_PART_VALUE;
    }

    /**
     * 按主键只读查询套装部位档案审计快照。
     *
     * <p>执行流程：步骤一 -> 主键为空返回 null -> 步骤二 -> 单表只读投影目标套装部位 ->
     * 步骤三 -> 不存在返回 null，存在则组装带中文标签的只读快照对象返回。</p>
     *
     * @param targetDataId 套装部位主键 ID
     * @return 套装部位审计快照，不存在返回 {@code null}
     */
    @Override
    public Object snapshot(Long targetDataId) {
        if (targetDataId == null) {
            return null;
        }
        // 单表最小只读投影套装部位核心业务属性，不触发写副作用
        ProductSuitPartEntity entity = productSuitPartDao.selectOne(Wrappers.<ProductSuitPartEntity>lambdaQuery()
                .select(
                        ProductSuitPartEntity::getId,
                        ProductSuitPartEntity::getCode,
                        ProductSuitPartEntity::getAutoCode,
                        ProductSuitPartEntity::getName,
                        ProductSuitPartEntity::getNameEn,
                        ProductSuitPartEntity::getNameTw,
                        ProductSuitPartEntity::getNameVi,
                        ProductSuitPartEntity::getNameJa,
                        ProductSuitPartEntity::getRemark,
                        ProductSuitPartEntity::getVersion
                )
                .eq(ProductSuitPartEntity::getId, targetDataId));
        if (entity == null) {
            return null;
        }
        // 组装带 @DataChangeLogFieldLabel 的只读快照供切面比对差异
        SuitPartAuditSnapshot snapshot = new SuitPartAuditSnapshot();
        snapshot.setId(entity.getId());
        snapshot.setCode(entity.getCode());
        snapshot.setAutoCode(entity.getAutoCode());
        snapshot.setName(entity.getName());
        snapshot.setNameEn(entity.getNameEn());
        snapshot.setNameTw(entity.getNameTw());
        snapshot.setNameVi(entity.getNameVi());
        snapshot.setNameJa(entity.getNameJa());
        snapshot.setRemark(entity.getRemark());
        snapshot.setVersion(entity.getVersion());
        return snapshot;
    }

    /**
     * 套装部位档案结构化审计快照模型。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    static final class SuitPartAuditSnapshot {

        /** 套装部位主键 ID。 */
        @DataChangeLogFieldLabel("主键 ID")
        private Long id;

        /** 套装部位编码。 */
        @DataChangeLogFieldLabel("编码")
        private String code;

        /** 是否自动编号。 */
        @DataChangeLogFieldLabel("是否自动编号")
        private Integer autoCode;

        /** 套装部位名称。 */
        @DataChangeLogFieldLabel("名称")
        private String name;

        /** 英文名称。 */
        @DataChangeLogFieldLabel("英文名称")
        private String nameEn;

        /** 繁体名称。 */
        @DataChangeLogFieldLabel("繁体名称")
        private String nameTw;

        /** 越南名称。 */
        @DataChangeLogFieldLabel("越南名称")
        private String nameVi;

        /** 日本名称。 */
        @DataChangeLogFieldLabel("日本名称")
        private String nameJa;

        /** 备注。 */
        @DataChangeLogFieldLabel("备注")
        private String remark;

        /** 版本号。 */
        @DataChangeLogFieldLabel("版本号")
        private Integer version;
    }
}

package com.diluxue.diplus.boot.module.business.customer.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerArchiveDao;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 客户档案数据变更审计安全快照提供器。
 *
 * <p>承接 {@link DataChangeLogBusinessTypeEnum#CUSTOMER_ARCHIVE_VALUE}（6）审计快照读取；
 * 仅投影非敏感核心标识与状态列，并只读派生有效加工厂绑定状态，物理隔离联系方式、银行开票、授信及图片文件 ID 等敏感列。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Component
@RequiredArgsConstructor
public class CustomerArchiveSnapshotProvider implements DataChangeLogSnapshotProvider {

    private final CustomerArchiveDao customerArchiveDao;
    private final BasicWarehouseDao warehouseDao;

    /**
     * 判断是否支持指定审计业务类型编码。
     *
     * <p>执行流程：步骤一 -> 比较传入编码是否等于客户档案编译期编码 6 并返回结果。</p>
     *
     * @param businessType 审计业务类型编码
     * @return 等于 6 时返回 {@code true}
     */
    @Override
    public boolean supports(int businessType) {
        // 仅承接客户档案审计业务类型，不抢占其他模块快照
        return businessType == DataChangeLogBusinessTypeEnum.CUSTOMER_ARCHIVE_VALUE;
    }

    /**
     * 按主键读取客户档案最小安全白名单只读快照（含从 {@code partner_factory} 派生的绑定状态）。
     *
     * <p>执行流程：步骤一 -> 目标主键为空时直接返回 null ->
     * 步骤二 -> 构造仅选择非敏感标注列的单表只读查询，记录不存在返回 null ->
     * 步骤三 -> 无锁只读查询有效关联加工厂 ID，组装含派生绑定列的安全快照返回。</p>
     *
     * @param targetDataId 客户档案主键 ID
     * @return 安全快照对象；不存在时返回 {@code null}
     */
    @Override
    public Object snapshot(Long targetDataId) {
        if (targetDataId == null) {
            return null;
        }
        // 仅投影安全白名单基础列，物理隔离联系方式、银行账号、开票信息、授信与图片文件 ID
        CustomerArchiveEntity entity = customerArchiveDao.selectOne(Wrappers.<CustomerArchiveEntity>lambdaQuery()
                .select(
                        CustomerArchiveEntity::getId,
                        CustomerArchiveEntity::getCode,
                        CustomerArchiveEntity::getAutoCode,
                        CustomerArchiveEntity::getName,
                        CustomerArchiveEntity::getHistoricalName,
                        CustomerArchiveEntity::getShortName,
                        CustomerArchiveEntity::getSortOrder,
                        CustomerArchiveEntity::getIsParentCompany,
                        CustomerArchiveEntity::getParentCompanyId,
                        CustomerArchiveEntity::getWarehouseId,
                        CustomerArchiveEntity::getMainCategories,
                        CustomerArchiveEntity::getCustomerGrade,
                        CustomerArchiveEntity::getCustomerType,
                        CustomerArchiveEntity::getStatus,
                        CustomerArchiveEntity::getCheckState,
                        CustomerArchiveEntity::getFinanceState,
                        CustomerArchiveEntity::getVersion
                )
                .eq(CustomerArchiveEntity::getId, targetDataId));
        if (entity == null) {
            return null;
        }
        Long boundFactoryId = customerArchiveDao.selectActiveFactoryIdByCustomerId(targetDataId);
        CustomerAuditSnapshot snapshot = new CustomerAuditSnapshot();
        snapshot.setId(entity.getId());
        snapshot.setCode(entity.getCode());
        snapshot.setAutoCode(entity.getAutoCode());
        snapshot.setName(entity.getName());
        snapshot.setHistoricalName(entity.getHistoricalName());
        snapshot.setShortName(entity.getShortName());
        snapshot.setSortOrder(entity.getSortOrder());
        snapshot.setIsParentCompany(entity.getIsParentCompany());
        snapshot.setParentCompanyId(entity.getParentCompanyId());
        // 保存当时的关联和标签，避免仓库更名后日志显示新名称。
        snapshot.setWarehouseId(entity.getWarehouseId());
        if (entity.getWarehouseId() != null) {
            var warehouse = warehouseDao.selectById(entity.getWarehouseId());
            if (warehouse != null) {
                snapshot.setWarehouseName(warehouse.getName());
                snapshot.setWarehouseCode(warehouse.getCode());
            }
        }
        snapshot.setMainCategories(entity.getMainCategories());
        snapshot.setCustomerGrade(entity.getCustomerGrade());
        snapshot.setCustomerType(entity.getCustomerType());
        snapshot.setIsFactoryGenCustomer(boundFactoryId != null ? CustomerStatusEnum.FLAG_YES : CustomerStatusEnum.FLAG_NO);
        snapshot.setFactoryId(boundFactoryId);
        snapshot.setStatus(entity.getStatus());
        snapshot.setCheckState(entity.getCheckState());
        snapshot.setFinanceState(entity.getFinanceState());
        snapshot.setVersion(entity.getVersion());
        return snapshot;
    }

    /** 客户档案审计白名单安全快照模型（含派生加工厂绑定状态，不含敏感列）。 */
    @Data
    static final class CustomerAuditSnapshot {

        /** 主键 ID。 */
        @DataChangeLogFieldLabel("主键ID")
        private Long id;

        /** 客户编码。 */
        @DataChangeLogFieldLabel("客户编码")
        private String code;

        /** 自动编号标记。 */
        @DataChangeLogFieldLabel("自动编号标记")
        private Integer autoCode;

        /** 客户名称。 */
        @DataChangeLogFieldLabel("客户名称")
        private String name;

        /** 历史客户全称。 */
        @DataChangeLogFieldLabel("历史客户全称")
        private String historicalName;

        /** 客户简称。 */
        @DataChangeLogFieldLabel("客户简称")
        private String shortName;

        /** 排序序号。 */
        @DataChangeLogFieldLabel("序号")
        private Integer sortOrder;

        /** 是否母公司。 */
        @DataChangeLogFieldLabel("是否母公司")
        private Integer isParentCompany;

        /** 总公司 ID。 */
        @DataChangeLogFieldLabel("总公司ID")
        private Long parentCompanyId;

        /** 默认仓库及历史标签，仅供日志按当前权限裁剪。 */
        @DataChangeLogFieldLabel("仓库")
        private Long warehouseId;
        @DataChangeLogFieldLabel("仓库名称")
        private String warehouseName;
        @DataChangeLogFieldLabel("仓库编码")
        private String warehouseCode;

        /** 客户等级。 */
        @DataChangeLogFieldLabel("客户等级")
        private String customerGrade;

        @DataChangeLogFieldLabel("主营分类")
        private java.util.List<String> mainCategories;

        /** 客户类型。 */
        @DataChangeLogFieldLabel("客户类型")
        private String customerType;

        /** 是否加工厂生成（只读派生）。 */
        @DataChangeLogFieldLabel("是否加工厂生成")
        private Integer isFactoryGenCustomer;

        /** 关联加工厂 ID（只读派生）。 */
        @DataChangeLogFieldLabel("关联加工厂ID")
        private Long factoryId;

        /** 启停状态。 */
        @DataChangeLogFieldLabel("启停状态")
        private Integer status;

        /** 业务审核状态。 */
        @DataChangeLogFieldLabel("业务审核状态")
        private Integer checkState;

        /** 财务审核状态。 */
        @DataChangeLogFieldLabel("财务审核状态")
        private Integer financeState;

        /** 乐观锁版本号。 */
        @DataChangeLogFieldLabel("版本号")
        private Integer version;
    }
}

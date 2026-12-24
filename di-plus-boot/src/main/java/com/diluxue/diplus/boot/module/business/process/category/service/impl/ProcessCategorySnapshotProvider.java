package com.diluxue.diplus.boot.module.business.process.category.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.process.category.dao.ProcessCategoryDao;
import com.diluxue.diplus.boot.module.business.process.category.domain.entity.ProcessCategoryEntity;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 工序分类数据变更审计快照提供器（业务类型编码 402）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Component
@RequiredArgsConstructor
public class ProcessCategorySnapshotProvider implements DataChangeLogSnapshotProvider {

    private final ProcessCategoryDao processCategoryDao;

    /**
     * 判断是否支持指定审计业务类型编码。
     *
     * <p>执行流程：步骤一 -> 比较传入编码是否等于工序分类常量 402 并返回结果。</p>
     *
     * @param businessType 审计业务类型编码
     * @return 等于 402 返回 {@code true}
     */
    @Override
    public boolean supports(int businessType) {
        // 仅承接工序分类业务类型 402
        return businessType == DataChangeLogBusinessTypeEnum.PROCESS_CATEGORY_VALUE;
    }

    /**
     * 按主键只读查询工序分类审计快照。
     *
     * <p>执行流程：步骤一 -> 主键为空返回 null -> 步骤二 -> 读取有效工序分类实体 ->
     * 步骤三 -> 不存在返回 null，存在则组装带中文标签的快照返回。</p>
     *
     * @param targetDataId 工序分类主键 ID
     * @return 工序分类审计快照，不存在返回 {@code null}
     */
    @Override
    public Object snapshot(Long targetDataId) {
        if (targetDataId == null) {
            return null;
        }
        // 单表只读读取目标工序分类（通过实体 autoResultMap 解析 JSON 数组列）
        ProcessCategoryEntity entity = processCategoryDao.selectOne(Wrappers.<ProcessCategoryEntity>lambdaQuery()
                .eq(ProcessCategoryEntity::getId, targetDataId));
        if (entity == null) {
            return null;
        }
        CategoryAuditSnapshot snapshot = new CategoryAuditSnapshot();
        snapshot.setId(entity.getId());
        snapshot.setParentId(entity.getParentId());
        snapshot.setCode(entity.getCode());
        snapshot.setAutoCode(entity.getAutoCode());
        snapshot.setName(entity.getName());
        snapshot.setSortOrder(entity.getSortOrder());
        snapshot.setIsSampleIe(entity.getIsSampleIe());
        snapshot.setIsSampleAddIe(entity.getIsSampleAddIe());
        snapshot.setDepartmentIds(entity.getDepartmentIds());
        snapshot.setItemIds(entity.getItemIds());
        snapshot.setItemCategoryIds(entity.getItemCategoryIds());
        snapshot.setRemark(entity.getRemark());
        snapshot.setVersion(entity.getVersion());
        return snapshot;
    }

    /** 工序分类结构化审计快照模型。 */
    @Data
    static final class CategoryAuditSnapshot {

        /** 主键 ID。 */
        @DataChangeLogFieldLabel("主键ID")
        private Long id;

        /** 上级分类 ID。 */
        @DataChangeLogFieldLabel("上级分类ID")
        private Long parentId;

        /** 分类编码。 */
        @DataChangeLogFieldLabel("分类编码")
        private String code;

        /** 自动编号标记。 */
        @DataChangeLogFieldLabel("自动编号标记")
        private Integer autoCode;

        /** 分类名称。 */
        @DataChangeLogFieldLabel("分类名称")
        private String name;

        /** 排序号。 */
        @DataChangeLogFieldLabel("排序号")
        private Integer sortOrder;

        /** 是否样衣工序。 */
        @DataChangeLogFieldLabel("是否样衣工序")
        private Integer isSampleIe;

        /** 是否样衣额外工序。 */
        @DataChangeLogFieldLabel("是否样衣额外工序")
        private Integer isSampleAddIe;

        /** 关联部门 ID 集合。 */
        @DataChangeLogFieldLabel("关联部门ID")
        private List<Long> departmentIds;

        /** 关联款号 ID 集合。 */
        @DataChangeLogFieldLabel("关联款号ID")
        private List<Long> itemIds;

        /** 关联款号分类 ID 集合。 */
        @DataChangeLogFieldLabel("关联款号分类ID")
        private List<Long> itemCategoryIds;

        /** 备注。 */
        @DataChangeLogFieldLabel("备注")
        private String remark;

        /** 版本号。 */
        @DataChangeLogFieldLabel("版本号")
        private Integer version;
    }
}

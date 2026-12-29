package com.diluxue.diplus.boot.module.business.srm.migration.domain.dto;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationObject;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationSource;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationState;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.entity.SrmMigrationEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 迁移批次搜索范围与表头白名单。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "srmMigration", value = {"batchNo", "sourceSystem", "objectType", "templateVersion", "cutoffTime", "state", "totalCount", "successCount", "skipCount", "failCount", "createTime"})
public class SrmMigrationQueryDTO extends ExtensionQuery {
    /** 来源批次模糊查询。 */
    @Size(max = 64)
    private String batchNo;

    /** 来源，见 {@link MigrationSource}。 */
    private MigrationSource sourceSystem;

    /** 对象，见 {@link MigrationObject}。 */
    private MigrationObject objectType;

    /** 处理阶段，见 {@link MigrationState}。 */
    private MigrationState state;

    /** 异常中心仅列出仍有未处理失败行的批次。 */
    private Boolean failedOnly;

    /** 固定业务条件 -> 白名单表头 -> 追加稳定分页顺序。 */
    public LambdaQueryWrapper<SrmMigrationEntity> toWrapper() {
        // 服务端先核查主动筛选项的字段查看权限。
        var wrapper = Wrappers.lambdaQuery(SrmMigrationEntity.class)
                .like(StringUtils.isNotBlank(batchNo), SrmMigrationEntity::getBatchNo, batchNo)
                .eq(sourceSystem != null, SrmMigrationEntity::getSourceSystem, sourceSystem)
                .eq(objectType != null, SrmMigrationEntity::getObjectType, objectType)
                .eq(state != null, SrmMigrationEntity::getState, state)
                .gt(Boolean.TRUE.equals(failedOnly), SrmMigrationEntity::getFailCount, 0);
        // 只使用已登记列，预检版本号不作为统计维度。
        var columns = Map.<String, SFunction<SrmMigrationEntity, ?>>ofEntries(
                Map.entry("batchNo", SrmMigrationEntity::getBatchNo),
                Map.entry("sourceSystem", SrmMigrationEntity::getSourceSystem),
                Map.entry("objectType", SrmMigrationEntity::getObjectType),
                Map.entry("templateVersion", SrmMigrationEntity::getTemplateVersion),
                Map.entry("cutoffTime", SrmMigrationEntity::getCutoffTime),
                Map.entry("state", SrmMigrationEntity::getState),
                Map.entry("totalCount", SrmMigrationEntity::getTotalCount),
                Map.entry("successCount", SrmMigrationEntity::getSuccessCount),
                Map.entry("skipCount", SrmMigrationEntity::getSkipCount),
                Map.entry("failCount", SrmMigrationEntity::getFailCount),
                Map.entry("createTime", SrmMigrationEntity::getCreateTime));
        // 同秒登记时按主键降序，保证分页不漂移。
        return PageUtil.applyHeaders(this, wrapper, columns)
                .orderByDesc(SrmMigrationEntity::getCreateTime, SrmMigrationEntity::getId);
    }
}

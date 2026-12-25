package com.diluxue.diplus.boot.module.business.material.category.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import java.util.Map;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.material.category.domain.entity.MaterialCategoryEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 物料分类查询条件，搜索词仅在当前数据范围内匹配。
 *
 * @author Codex
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "materialCategory", value = {"id:", "code", "name", "nameEn", "nameTw", "nameVi", "nameJa", "qualifiedLine", "weaveType", "inspectionMinutes", "readyMaterials", "seasonal", "fancyShape", "sizeRuleType", "parentId", "kindId", "sortOrder", "inspectionFree", "shelfLife", "remark", "disabledFlag", "createByName:createBy", "createTime", "updateByName:updateBy", "updateTime"})
public class MaterialCategoryQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /** 档案资料模糊查询词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "搜索词最多 200 字符")
    private String keyword;

    /** 停用状态。 */
    @Schema(description = "停用状态")
    private Boolean disabledFlag;

    /**
     * 构造单表查询，调用方必须再应用数据范围。
     *
     * 执行流程：步骤一 -> 去除首尾空白，空词不筛选 -> 步骤二 -> 组合业务过滤与稳定排序。
     *
     * @return 尚未附加数据范围的查询条件
     */
    public LambdaQueryWrapper<MaterialCategoryEntity> toWrapper() {
        // 避免空查询构造无意义的全列模糊搜索。
        String term = StringUtils.stripToNull(keyword);
        // 精确筛选与表头使用同一查看权限，禁止通过计数判断隐藏字段。
        var fields = FieldAccess.current();
        if ((disabledFlag != null && !fields.canView("materialCategory", "disabledFlag"))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权使用此筛选条件");
        }
        LambdaQueryWrapper<MaterialCategoryEntity> wrapper = Wrappers.lambdaQuery(MaterialCategoryEntity.class)
                .eq(disabledFlag != null, MaterialCategoryEntity::getDisabledFlag, disabledFlag);
        // 关键字和表头共用列映射，只拼接当前账号可见的文本列。
        var columns = Map.<String, SFunction<MaterialCategoryEntity, ?>>ofEntries(
                Map.entry("id", MaterialCategoryEntity::getId),
                Map.entry("code", MaterialCategoryEntity::getCode),
                Map.entry("name", MaterialCategoryEntity::getName),
                Map.entry("nameEn", MaterialCategoryEntity::getNameEn),
                Map.entry("nameTw", MaterialCategoryEntity::getNameTw),
                Map.entry("nameVi", MaterialCategoryEntity::getNameVi),
                Map.entry("nameJa", MaterialCategoryEntity::getNameJa),
                Map.entry("qualifiedLine", MaterialCategoryEntity::getQualifiedLine),
                Map.entry("weaveType", MaterialCategoryEntity::getWeaveType),
                Map.entry("inspectionMinutes", MaterialCategoryEntity::getInspectionMinutes),
                Map.entry("readyMaterials", MaterialCategoryEntity::getReadyMaterials),
                Map.entry("seasonal", MaterialCategoryEntity::getSeasonal),
                Map.entry("fancyShape", MaterialCategoryEntity::getFancyShape),
                Map.entry("sizeRuleType", MaterialCategoryEntity::getSizeRuleType),
                Map.entry("parentId", MaterialCategoryEntity::getParentId),
                Map.entry("kindId", MaterialCategoryEntity::getKindId),
                Map.entry("sortOrder", MaterialCategoryEntity::getSortOrder),
                Map.entry("inspectionFree", MaterialCategoryEntity::getInspectionFree),
                Map.entry("shelfLife", MaterialCategoryEntity::getShelfLife),
                Map.entry("remark", MaterialCategoryEntity::getRemark),
                Map.entry("disabledFlag", MaterialCategoryEntity::getDisabledFlag),
                Map.entry("createTime", MaterialCategoryEntity::getCreateTime),
                Map.entry("updateTime", MaterialCategoryEntity::getUpdateTime));
        if (term != null) {
            var visible = java.util.List.of("code", "name", "remark").stream()
                    .filter(key -> fields.canView("materialCategory", key)).map(columns::get).toList();
            // 没有可搜索字段时返回空集，避免空条件退化成全量查询。
            if (visible.isEmpty()) wrapper.isNull(MaterialCategoryEntity::getId);
            else wrapper.and(group -> visible.forEach(column -> group.or().like(column, term)));
        }
        // 仅允许页面公开列参与筛选和主排序，默认顺序继续参与同值排序。
        return PageUtil.applyHeaders(this, wrapper, columns)
                .orderByAsc(MaterialCategoryEntity::getSortOrder)
                .orderByDesc(MaterialCategoryEntity::getCreateTime, MaterialCategoryEntity::getId);
    }
}

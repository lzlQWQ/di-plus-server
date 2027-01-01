package com.diluxue.diplus.boot.module.business.material.technique.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.material.technique.constant.MaterialTechniqueKind;
import com.diluxue.diplus.boot.module.business.material.technique.domain.entity.MaterialTechniqueEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.*;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 面料工艺目录按类型、上级、关键词和授权表头筛选。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "materialTechnique", value = {
        "kind", "code", "name", "nameEn", "commonName", "remark", "createTime", "updateTime"})
public class MaterialTechniqueQueryDTO extends ExtensionQuery {

    /** 授权文本列关键词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100)
    private String keyword;

    /** 按 {@link MaterialTechniqueKind} 的常量名精确匹配。 */
    @Size(max = 16)
    private String kind;

    /** 传入可见主级的真实主键仅返回其直接子级，缺省只返回主级。 */
    @Positive
    @SerializeAsString
    private Long parentId;

    /**
     * 建立固定列映射 -> 复核条件授权 -> 仅在可见文本中搜索 -> 追加授权表头和稳定顺序。
     * @return 分页和导出共同使用的单表条件
     */
    public LambdaQueryWrapper<MaterialTechniqueEntity> toWrapper() {
        // 页面传入的排序项不得覆盖表头白名单和次排序。
        setSortItemList(null);
        // 获取当前真实账号或受限应用的字段权限。
        var fields = FieldAccess.current();
        // 主级与子级按明确的父键分离，不依赖文本。
        var q = Wrappers.lambdaQuery(MaterialTechniqueEntity.class);
        if (kind != null) {
            // 无权按业务类型搜索时不允许通过数量变化探测类别。
            if (!fields.canView("materialTechnique", "kind")) throw new BusinessException(UserErrorCode.NO_PERMISSION);
            // 非目录类别不能用来过滤。
            if (Arrays.stream(MaterialTechniqueKind.values()).noneMatch(k -> k.equalsValue(kind))) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "请选择有效的工艺类别");
            }
            // 仅登记的五类精确值可进入条件。
            q.eq(MaterialTechniqueEntity::getKind, kind);
        }
        // 父级是否可读由服务先按相同范围核验。
        q.isNull(parentId == null, MaterialTechniqueEntity::getParentId)
                .eq(parentId != null, MaterialTechniqueEntity::getParentId, parentId);
        // 页面的表头值仅可映射以下已登记的列。
        var columns = Map.<String, SFunction<MaterialTechniqueEntity, ?>>of(
                "kind", MaterialTechniqueEntity::getKind, "code", MaterialTechniqueEntity::getCode,
                "name", MaterialTechniqueEntity::getName, "nameEn", MaterialTechniqueEntity::getNameEn,
                "commonName", MaterialTechniqueEntity::getCommonName, "remark", MaterialTechniqueEntity::getRemark,
                "createTime", MaterialTechniqueEntity::getCreateTime, "updateTime", MaterialTechniqueEntity::getUpdateTime);
        // 空白关键词不参与搜索，零可作为真实的文本条件。
        String term = StringUtils.stripToNull(keyword);
        if (term != null) {
            // 按权限取交集，禁止用英文名或通用名探测隐藏文本。
            var visible = List.of("code", "name", "nameEn", "commonName", "remark").stream()
                    .filter(key -> fields.canView("materialTechnique", key)).map(columns::get).toList();
            if (visible.isEmpty()) throw new BusinessException(UserErrorCode.NO_PERMISSION, "没有可搜索的字段");
            // 所有关键词条件收拢在同一 AND 括号内。
            q.and(group -> visible.forEach(column -> group.or().like(column, term)));
        }
        // 表头排序和默认排序均用主键作为稳定的最终排序键。
        return PageUtil.applyHeaders(this, q, columns)
                .orderByDesc(MaterialTechniqueEntity::getCreateTime, MaterialTechniqueEntity::getId);
    }
}

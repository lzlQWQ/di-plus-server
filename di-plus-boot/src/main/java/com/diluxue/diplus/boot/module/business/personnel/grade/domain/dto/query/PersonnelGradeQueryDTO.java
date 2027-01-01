package com.diluxue.diplus.boot.module.business.personnel.grade.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.personnel.grade.domain.entity.PersonnelGradeEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 职务等级按启用状态、关键词和授权表头筛选。
 * @author DiPlus
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "personnelGrade", value = {
        "code", "name", "salary", "complement", "sortOrder", "remark", "createTime", "updateTime"})
public class PersonnelGradeQueryDTO extends ExtensionQuery {

    /** 授权文本列关键词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100)
    private String keyword;

    /** 仅启用、仅停用，省略时不按状态筛选。 */
    private Boolean enabled;

    /**
     * 建立固定列映射 -> 复核条件授权 -> 仅在可见文本中搜索 -> 追加授权表头和稳定顺序。
     * @return 分页和导出共同使用的单表条件
     */
    public LambdaQueryWrapper<PersonnelGradeEntity> toWrapper() {
        // 页面传入的排序项不得覆盖表头白名单和次排序。
        setSortItemList(null);
        // 获取当前真实账号或受限应用的字段权限。
        var fields = FieldAccess.current();
        // 启停状态受单独查看权保护，不允许利用总数绕过授权。
        var q = Wrappers.lambdaQuery(PersonnelGradeEntity.class);
        if (enabled != null) {
            // 即便只导出编码，也不能以无权状态为过滤条件。
            if (!fields.canView("personnelGrade", "enabled")) throw new BusinessException(UserErrorCode.NO_PERMISSION);
            q.eq(PersonnelGradeEntity::getEnabled, enabled);
        }
        // 页面的表头值仅可映射以下已登记的列。
        var columns = Map.<String, SFunction<PersonnelGradeEntity, ?>>of(
                "code", PersonnelGradeEntity::getCode, "name", PersonnelGradeEntity::getName,
                "salary", PersonnelGradeEntity::getSalary,
                "complement", PersonnelGradeEntity::getComplement,
                "sortOrder", PersonnelGradeEntity::getSortOrder,
                "remark", PersonnelGradeEntity::getRemark,
                "createTime", PersonnelGradeEntity::getCreateTime, "updateTime", PersonnelGradeEntity::getUpdateTime);
        // 空白关键词不参与搜索，零可作为真实的文本条件。
        String term = StringUtils.stripToNull(keyword);
        if (term != null) {
            // 按权限取交集，禁止用编码、名称或备注探测隐藏文本。
            var visible = List.of("code", "name", "remark").stream()
                    .filter(key -> fields.canView("personnelGrade", key)).map(columns::get).toList();
            if (visible.isEmpty()) throw new BusinessException(UserErrorCode.NO_PERMISSION, "没有可搜索的字段");
            // 所有关键词条件收拢在同一 AND 括号内。
            q.and(group -> visible.forEach(column -> group.or().like(column, term)));
        }
        // 表头排序和默认排序均用主键作为稳定的最终排序键。
        return PageUtil.applyHeaders(this, q, columns)
                .orderByAsc(fields.canView("personnelGrade", "sortOrder"), PersonnelGradeEntity::getSortOrder)
                .orderByDesc(PersonnelGradeEntity::getCreateTime, PersonnelGradeEntity::getId);
    }
}

package com.diluxue.diplus.boot.module.business.personnel.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.EmployeeEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Positive;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/** 业务员工筛选与列白名单。 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "personnelEmployee", value = {"code", "name", "positionName", "hireDate", "leaveDate", "grade", "skills", "qualityScore", "speedScore", "skillScore", "remark", "createTime", "updateTime"})
public class EmployeeQueryDTO extends ExtensionQuery {
    /** 仅在有查看权限的文本列中查找。 */
    @Size(max = 100)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;

    /** 班组反查必须由服务端复核班组可见性。 */
    @SerializeAsString
    @Positive
    private Long teamId;

    /** 仅当全部评分来源可见时启用按综合分排名。 */
    private boolean ranking;
    /** 固定白名单 -> 裁剪文本筛选列 -> 稳定排序，调用方另加部门范围。 */
    public LambdaQueryWrapper<EmployeeEntity> toWrapper() {
        // 只接受已登记的实体属性。
        var columns = Map.<String, SFunction<EmployeeEntity, ?>>ofEntries(
                Map.entry("code", EmployeeEntity::getCode),
                Map.entry("name", EmployeeEntity::getName),
                Map.entry("positionName", EmployeeEntity::getPositionName),
                Map.entry("hireDate", EmployeeEntity::getHireDate),
                Map.entry("leaveDate", EmployeeEntity::getLeaveDate),
                Map.entry("grade", EmployeeEntity::getGrade),
                Map.entry("skills", EmployeeEntity::getSkills),
                Map.entry("qualityScore", EmployeeEntity::getQualityScore),
                Map.entry("speedScore", EmployeeEntity::getSpeedScore),
                Map.entry("skillScore", EmployeeEntity::getSkillScore),
                Map.entry("remark", EmployeeEntity::getRemark),
                Map.entry("createTime", EmployeeEntity::getCreateTime),
                Map.entry("updateTime", EmployeeEntity::getUpdateTime));
        // 动态字段与记录范围随后由服务层追加。
        var wrapper = Wrappers.lambdaQuery(EmployeeEntity.class);
        // 空白词不参与查询。
        var term = StringUtils.stripToNull(keyword);
        if (term != null) {
            // 不允许用模糊搜索命中隐藏列。
            var visible = List.of("code", "name", "positionName", "grade", "skills", "remark").stream()
                    .filter(key -> FieldAccess.current().canView("personnelEmployee", key)).map(columns::get).toList();
            if (visible.isEmpty()) wrapper.isNull(EmployeeEntity::getId);
            else wrapper.and(group -> visible.forEach(column -> group.or().like(column, term)));
        }

        // 只对已完整评分的记录按合计分降序并列出稳定顺序。
        if (ranking) {
            // 排名期间继续应用表头筛选，排序固定为综合分。
            setHeaderSort(null);
            return PageUtil.applyHeaders(this, wrapper, columns).isNotNull(EmployeeEntity::getTotalScore)
                    .orderByDesc(EmployeeEntity::getTotalScore).orderByAsc(EmployeeEntity::getId);
        }
        // 表头条件由通用检查处理，再按创建顺序稳定翻页。
        return PageUtil.applyHeaders(this, wrapper, columns)
                .orderByDesc(EmployeeEntity::getCreateTime, EmployeeEntity::getId);
    }
}

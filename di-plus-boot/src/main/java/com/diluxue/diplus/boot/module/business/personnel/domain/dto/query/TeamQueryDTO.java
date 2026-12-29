package com.diluxue.diplus.boot.module.business.personnel.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.TeamEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/** 生产班组筛选与列白名单。 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "personnelTeam", value = {"code", "name", "people", "hours", "specialty", "production", "outsourced", "scheduled", "disabled", "remark", "createTime", "updateTime"})
public class TeamQueryDTO extends ExtensionQuery {
    /** 仅在有查看权限的文本列中查找。 */
    @Size(max = 100)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;

    /** 固定白名单 -> 裁剪文本筛选列 -> 稳定排序，调用方另加部门范围。 */
    public LambdaQueryWrapper<TeamEntity> toWrapper() {
        // 只接受已登记的实体属性。
        var columns = Map.<String, SFunction<TeamEntity, ?>>ofEntries(
                Map.entry("code", TeamEntity::getCode),
                Map.entry("name", TeamEntity::getName),
                Map.entry("people", TeamEntity::getPeople),
                Map.entry("hours", TeamEntity::getHours),
                Map.entry("specialty", TeamEntity::getSpecialty),
                Map.entry("production", TeamEntity::getProduction),
                Map.entry("outsourced", TeamEntity::getOutsourced),
                Map.entry("scheduled", TeamEntity::getScheduled),
                Map.entry("disabled", TeamEntity::getDisabled),
                Map.entry("remark", TeamEntity::getRemark),
                Map.entry("createTime", TeamEntity::getCreateTime),
                Map.entry("updateTime", TeamEntity::getUpdateTime));
        // 动态字段与记录范围随后由服务层追加。
        var wrapper = Wrappers.lambdaQuery(TeamEntity.class);
        // 空白词不参与查询。
        var term = StringUtils.stripToNull(keyword);
        if (term != null) {
            // 不允许用模糊搜索命中隐藏列。
            var visible = List.of("code", "name", "specialty", "remark").stream()
                    .filter(key -> FieldAccess.current().canView("personnelTeam", key)).map(columns::get).toList();
            if (visible.isEmpty()) wrapper.isNull(TeamEntity::getId);
            else wrapper.and(group -> visible.forEach(column -> group.or().like(column, term)));
        }

        // 表头条件由通用检查处理，再按创建顺序稳定翻页。
        return PageUtil.applyHeaders(this, wrapper, columns)
                .orderByDesc(TeamEntity::getCreateTime, TeamEntity::getId);
    }
}

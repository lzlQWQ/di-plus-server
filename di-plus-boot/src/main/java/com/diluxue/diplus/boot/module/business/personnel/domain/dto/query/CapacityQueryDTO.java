package com.diluxue.diplus.boot.module.business.personnel.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.CapacityEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Positive;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/** 班组日人力筛选与列白名单。 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "personnelCapacity", value = {"workDate", "people", "hours", "extraPeople", "extraHours", "targetQty", "remark", "createTime", "updateTime"})
public class CapacityQueryDTO extends ExtensionQuery {
    /** 仅在有查看权限的文本列中查找。 */
    @Size(max = 100)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;

    /** 班组反查必须由服务端复核班组可见性。 */
    @SerializeAsString
    @Positive
    private Long teamId;

    /** 固定白名单 -> 裁剪文本筛选列 -> 稳定排序，调用方另加部门范围。 */
    public LambdaQueryWrapper<CapacityEntity> toWrapper() {
        // 只接受已登记的实体属性。
        var columns = Map.<String, SFunction<CapacityEntity, ?>>ofEntries(
                Map.entry("workDate", CapacityEntity::getWorkDate),
                Map.entry("people", CapacityEntity::getPeople),
                Map.entry("hours", CapacityEntity::getHours),
                Map.entry("extraPeople", CapacityEntity::getExtraPeople),
                Map.entry("extraHours", CapacityEntity::getExtraHours),
                Map.entry("targetQty", CapacityEntity::getTargetQty),
                Map.entry("remark", CapacityEntity::getRemark),
                Map.entry("createTime", CapacityEntity::getCreateTime),
                Map.entry("updateTime", CapacityEntity::getUpdateTime));
        // 动态字段与记录范围随后由服务层追加。
        var wrapper = Wrappers.lambdaQuery(CapacityEntity.class);
        // 空白词不参与查询。
        var term = StringUtils.stripToNull(keyword);
        if (term != null) {
            // 不允许用模糊搜索命中隐藏列。
            var visible = List.of("remark").stream()
                    .filter(key -> FieldAccess.current().canView("personnelCapacity", key)).map(columns::get).toList();
            if (visible.isEmpty()) wrapper.isNull(CapacityEntity::getId);
            else wrapper.and(group -> visible.forEach(column -> group.or().like(column, term)));
        }

        // 表头条件由通用检查处理，再按创建顺序稳定翻页。
        return PageUtil.applyHeaders(this, wrapper, columns)
                .orderByDesc(CapacityEntity::getCreateTime, CapacityEntity::getId);
    }
}

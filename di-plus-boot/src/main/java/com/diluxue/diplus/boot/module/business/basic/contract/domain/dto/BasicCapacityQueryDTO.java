package com.diluxue.diplus.boot.module.business.basic.contract.domain.dto;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicCapacityEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 工厂产能计划分页条件。 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "basicCapacity", value = {"id:", "number", "periodStart", "peopleQty", "hours", "days", "attendance", "efficiency", "smv", "capacityQty", "remark", "createTime", "updateTime"})
public class BasicCapacityQueryDTO extends ExtensionQuery {
    /** 仅在有权文本列检索。 */
    @Size(max = 150)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;

    /** 归一关键词 -> 授权表头和文本列 -> 稳定倒序，范围由服务补充。 */
    public LambdaQueryWrapper<BasicCapacityEntity> toWrapper() {
        // 固定白名单，禁止客户端传列名。
        var columns = Map.<String, SFunction<BasicCapacityEntity, ?>>ofEntries(
            Map.entry("id", BasicCapacityEntity::getId),
            Map.entry("number", BasicCapacityEntity::getNumber),
            Map.entry("periodStart", BasicCapacityEntity::getPeriodStart),
            Map.entry("peopleQty", BasicCapacityEntity::getPeopleQty),
            Map.entry("hours", BasicCapacityEntity::getHours),
            Map.entry("days", BasicCapacityEntity::getDays),
            Map.entry("attendance", BasicCapacityEntity::getAttendance),
            Map.entry("efficiency", BasicCapacityEntity::getEfficiency),
            Map.entry("smv", BasicCapacityEntity::getSmv),
            Map.entry("capacityQty", BasicCapacityEntity::getCapacityQty),
            Map.entry("remark", BasicCapacityEntity::getRemark),
            Map.entry("createTime", BasicCapacityEntity::getCreateTime),
            Map.entry("updateTime", BasicCapacityEntity::getUpdateTime));
        // 无可见文本列时不降级为全量查询。
        var q = Wrappers.lambdaQuery(BasicCapacityEntity.class);
        if (keyword != null && !keyword.isBlank()) {
            var visible = List.of("number", "remark").stream()
                    .filter(key -> FieldAccess.current().canView("basicCapacity", key)).map(columns::get).toList();
            if (visible.isEmpty()) q.isNull(BasicCapacityEntity::getId);
            else q.and(g -> visible.forEach(col -> g.or().like(col, keyword.strip())));
        }
        // 仅追加审批通过的表头条件。
        return PageUtil.applyHeaders(this, q, columns).orderByDesc(BasicCapacityEntity::getCreateTime, BasicCapacityEntity::getId);
    }
}

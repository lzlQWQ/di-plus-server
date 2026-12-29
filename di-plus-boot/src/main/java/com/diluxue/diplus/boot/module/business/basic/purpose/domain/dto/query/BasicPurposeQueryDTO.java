package com.diluxue.diplus.boot.module.business.basic.purpose.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.basic.purpose.domain.entity.BasicPurposeEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 结算用途授权列与动态字段联合筛选。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "basicPurpose", value = {"code", "name", "purposeType", "businessType", "includeCurrent", "enabled", "systemPreset", "remark", "createTime", "updateTime"})
public class BasicPurposeQueryDTO extends ExtensionQuery {

    /** 仅查询已授权的文字字段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 120)
    private String keyword;

    /** 步骤一 -> 限定可见列和搜索范围 -> 步骤二 -> 按表头与稳定次序查询。 */
    public LambdaQueryWrapper<BasicPurposeEntity> toWrapper() {
        // 表头列一律使用实体属性。
        var columns = Map.<String, SFunction<BasicPurposeEntity, ?>>ofEntries(
                Map.entry("code", BasicPurposeEntity::getCode),
                Map.entry("name", BasicPurposeEntity::getName),
                Map.entry("purposeType", BasicPurposeEntity::getPurposeType),
                Map.entry("businessType", BasicPurposeEntity::getBusinessType),
                Map.entry("includeCurrent", BasicPurposeEntity::getIncludeCurrent),
                Map.entry("enabled", BasicPurposeEntity::getEnabled),
                Map.entry("systemPreset", BasicPurposeEntity::getSystemPreset),
                Map.entry("remark", BasicPurposeEntity::getRemark),
                Map.entry("createTime", BasicPurposeEntity::getCreateTime),
                Map.entry("updateTime", BasicPurposeEntity::getUpdateTime));
        // 未授权搜索列不能间接影响计数。
        var wrapper = Wrappers.lambdaQuery(BasicPurposeEntity.class);
        if (StringUtils.isNotBlank(keyword)) {
            var visible = List.of("code", "name", "remark").stream()
                    .filter(key -> FieldAccess.current().canView("basicPurpose", key)).map(columns::get).toList();
            if (visible.isEmpty()) wrapper.isNull(BasicPurposeEntity::getId);
            else wrapper.and(group -> visible.forEach(column -> group.or().like(column, keyword.trim())));
        }
        // 追加稳定业务次序。
        return PageUtil.applyHeaders(this, wrapper, columns)
                .orderByDesc(BasicPurposeEntity::getCreateTime, BasicPurposeEntity::getId);
    }
}

package com.diluxue.diplus.boot.module.business.partner.accountchange.domain.dto.query;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.entity.PartnerAccountChangeEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 收款账户变更授权列与动态字段联合筛选。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "partnerAccountChange", value = {"number", "supplier", "remark", "approved", "approvedName", "approvedTime", "createTime", "updateTime"})
public class PartnerAccountChangeQueryDTO extends ExtensionQuery {

    /** 仅在档案中的单户联查时传入。 */
    @SerializeAsString
    private Long accountId;

    /** 仅查询已授权的文字字段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 120)
    private String keyword;

    /** 步骤一 -> 限定可见列和搜索范围 -> 步骤二 -> 按表头与稳定次序查询。 */
    public LambdaQueryWrapper<PartnerAccountChangeEntity> toWrapper() {
        // 表头列一律使用实体属性。
        var columns = Map.<String, SFunction<PartnerAccountChangeEntity, ?>>ofEntries(
                Map.entry("number", PartnerAccountChangeEntity::getNumber),
                Map.entry("supplier", PartnerAccountChangeEntity::getSupplier),
                Map.entry("remark", PartnerAccountChangeEntity::getRemark),
                Map.entry("approved", PartnerAccountChangeEntity::getApproved),
                Map.entry("approvedName", PartnerAccountChangeEntity::getApprovedName),
                Map.entry("approvedTime", PartnerAccountChangeEntity::getApprovedTime),
                Map.entry("createTime", PartnerAccountChangeEntity::getCreateTime),
                Map.entry("updateTime", PartnerAccountChangeEntity::getUpdateTime));
        // 未授权搜索列不能间接影响计数。
        var wrapper = Wrappers.lambdaQuery(PartnerAccountChangeEntity.class);
        // 联查严格限定当前账户，收入可见范围和分页统计。
        if (accountId != null) wrapper.eq(PartnerAccountChangeEntity::getAccountId, accountId);
        if (StringUtils.isNotBlank(keyword)) {
            var visible = List.of("number", "remark").stream()
                    .filter(key -> FieldAccess.current().canView("partnerAccountChange", key)).map(columns::get).toList();
            if (visible.isEmpty()) wrapper.isNull(PartnerAccountChangeEntity::getId);
            else wrapper.and(group -> visible.forEach(column -> group.or().like(column, keyword.trim())));
        }
        // 追加稳定业务次序。
        return PageUtil.applyHeaders(this, wrapper, columns)
                .orderByDesc(PartnerAccountChangeEntity::getCreateTime, PartnerAccountChangeEntity::getId);
    }
}

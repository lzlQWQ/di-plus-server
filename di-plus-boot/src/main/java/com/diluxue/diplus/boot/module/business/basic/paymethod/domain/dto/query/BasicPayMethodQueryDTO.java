package com.diluxue.diplus.boot.module.business.basic.paymethod.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.basic.paymethod.domain.entity.BasicPayMethodEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import java.util.List;
import jakarta.validation.constraints.Positive;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 付款方式授权列与动态字段联合筛选。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "basicPayMethod", value = {"code", "name", "category", "sortOrder", "ncCode", "ncName", "remark", "createTime", "updateTime"})
public class BasicPayMethodQueryDTO extends ExtensionQuery {

    /** 仅查询已授权的文字字段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 120)
    private String keyword;

    /** 一次可选择多组分类，限定直属付款方式。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100)
    private List<@Positive Long> categoryIds;

    /** 步骤一 -> 限定可见列和搜索范围 -> 步骤二 -> 按表头与稳定次序查询。 */
    public LambdaQueryWrapper<BasicPayMethodEntity> toWrapper() {
        // 表头列一律使用实体属性。
        var columns = Map.<String, SFunction<BasicPayMethodEntity, ?>>ofEntries(
                Map.entry("code", BasicPayMethodEntity::getCode),
                Map.entry("name", BasicPayMethodEntity::getName),
                Map.entry("category", BasicPayMethodEntity::getCategory),
                Map.entry("sortOrder", BasicPayMethodEntity::getSortOrder),
                Map.entry("ncCode", BasicPayMethodEntity::getNcCode),
                Map.entry("ncName", BasicPayMethodEntity::getNcName),
                Map.entry("remark", BasicPayMethodEntity::getRemark),
                Map.entry("createTime", BasicPayMethodEntity::getCreateTime),
                Map.entry("updateTime", BasicPayMethodEntity::getUpdateTime));
        // 未授权搜索列不能间接影响计数。
        var wrapper = Wrappers.lambdaQuery(BasicPayMethodEntity.class);
        // 分类过滤先在服务层核对分类字段与实时可见性。
        if (categoryIds != null && !categoryIds.isEmpty()) {
            wrapper.eq(BasicPayMethodEntity::getCategory, false)
                    .in(BasicPayMethodEntity::getParentId, categoryIds);
        }
        if (StringUtils.isNotBlank(keyword)) {
            var visible = List.of("code", "name", "remark").stream()
                    .filter(key -> FieldAccess.current().canView("basicPayMethod", key)).map(columns::get).toList();
            if (visible.isEmpty()) wrapper.isNull(BasicPayMethodEntity::getId);
            else wrapper.and(group -> visible.forEach(column -> group.or().like(column, keyword.trim())));
        }
        // 追加稳定业务次序。
        return PageUtil.applyHeaders(this, wrapper, columns)
                .orderByAsc(BasicPayMethodEntity::getSortOrder)
                .orderByDesc(BasicPayMethodEntity::getCreateTime, BasicPayMethodEntity::getId);
    }
}

package com.diluxue.diplus.boot.module.business.basic.contract.domain.dto;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicAgreementEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 往来框架协议分页条件。 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "basicAgreement", value = {"id:", "number", "name", "beginDate", "endDate", "terms", "approved", "remark", "createTime", "updateTime"})
public class BasicAgreementQueryDTO extends ExtensionQuery {
    /** 仅在有权文本列检索。 */
    @Size(max = 150)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;

    /** 归一关键词 -> 授权表头和文本列 -> 稳定倒序，范围由服务补充。 */
    public LambdaQueryWrapper<BasicAgreementEntity> toWrapper() {
        // 固定白名单，禁止客户端传列名。
        var columns = Map.<String, SFunction<BasicAgreementEntity, ?>>ofEntries(
            Map.entry("id", BasicAgreementEntity::getId),
            Map.entry("number", BasicAgreementEntity::getNumber),
            Map.entry("name", BasicAgreementEntity::getName),
            Map.entry("beginDate", BasicAgreementEntity::getBeginDate),
            Map.entry("endDate", BasicAgreementEntity::getEndDate),
            Map.entry("terms", BasicAgreementEntity::getTerms),
            Map.entry("approved", BasicAgreementEntity::getApproved),
            Map.entry("remark", BasicAgreementEntity::getRemark),
            Map.entry("createTime", BasicAgreementEntity::getCreateTime),
            Map.entry("updateTime", BasicAgreementEntity::getUpdateTime));
        // 无可见文本列时不降级为全量查询。
        var q = Wrappers.lambdaQuery(BasicAgreementEntity.class);
        if (keyword != null && !keyword.isBlank()) {
            var visible = List.of("number", "name", "remark").stream()
                    .filter(key -> FieldAccess.current().canView("basicAgreement", key)).map(columns::get).toList();
            if (visible.isEmpty()) q.isNull(BasicAgreementEntity::getId);
            else q.and(g -> visible.forEach(col -> g.or().like(col, keyword.strip())));
        }
        // 仅追加审批通过的表头条件。
        return PageUtil.applyHeaders(this, q, columns).orderByDesc(BasicAgreementEntity::getCreateTime, BasicAgreementEntity::getId);
    }
}

package com.diluxue.diplus.boot.module.business.basic.contract.domain.dto;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicContractPartyEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 合同主体分页条件。 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "basicContractParty", value = {"id:", "number", "name", "shortName", "nameEn", "nameTw", "nameVi", "nameJa", "legalRepresentative", "companyAddress", "linkName", "linkTel", "disabledFlag", "remark", "createTime", "updateTime"})
public class BasicContractPartyQueryDTO extends ExtensionQuery {
    /** 仅在有权文本列检索。 */
    @Size(max = 150)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;

    /** 归一关键词 -> 授权表头和文本列 -> 稳定倒序，范围由服务补充。 */
    public LambdaQueryWrapper<BasicContractPartyEntity> toWrapper() {
        // 固定白名单，禁止客户端传列名。
        var columns = Map.<String, SFunction<BasicContractPartyEntity, ?>>ofEntries(
            Map.entry("id", BasicContractPartyEntity::getId),
            Map.entry("number", BasicContractPartyEntity::getNumber),
            Map.entry("name", BasicContractPartyEntity::getName),
            Map.entry("shortName", BasicContractPartyEntity::getShortName),
            Map.entry("nameEn", BasicContractPartyEntity::getNameEn),
            Map.entry("nameTw", BasicContractPartyEntity::getNameTw),
            Map.entry("nameVi", BasicContractPartyEntity::getNameVi),
            Map.entry("nameJa", BasicContractPartyEntity::getNameJa),
            Map.entry("legalRepresentative", BasicContractPartyEntity::getLegalRepresentative),
            Map.entry("companyAddress", BasicContractPartyEntity::getCompanyAddress),
            Map.entry("linkName", BasicContractPartyEntity::getLinkName),
            Map.entry("linkTel", BasicContractPartyEntity::getLinkTel),
            Map.entry("disabledFlag", BasicContractPartyEntity::getDisabledFlag),
            Map.entry("remark", BasicContractPartyEntity::getRemark),
            Map.entry("createTime", BasicContractPartyEntity::getCreateTime),
            Map.entry("updateTime", BasicContractPartyEntity::getUpdateTime));
        // 无可见文本列时不降级为全量查询。
        var q = Wrappers.lambdaQuery(BasicContractPartyEntity.class);
        if (keyword != null && !keyword.isBlank()) {
            var visible = List.of("number", "name", "shortName", "nameEn", "nameTw", "nameVi", "nameJa", "legalRepresentative", "companyAddress", "linkName", "remark").stream()
                    .filter(key -> FieldAccess.current().canView("basicContractParty", key)).map(columns::get).toList();
            if (visible.isEmpty()) q.isNull(BasicContractPartyEntity::getId);
            else q.and(g -> visible.forEach(col -> g.or().like(col, keyword.strip())));
        }
        // 仅追加审批通过的表头条件。
        return PageUtil.applyHeaders(this, q, columns).orderByDesc(BasicContractPartyEntity::getCreateTime, BasicContractPartyEntity::getId);
    }
}

package com.diluxue.diplus.boot.module.business.basic.contract.domain.dto;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicContractTitleEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 合同抬头分页条件。 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "basicContractTitle", value = {"id:", "number", "name", "shortName", "nameEn", "nameTw", "nameVi", "nameJa", "legalRepresentative", "companyAddress", "linkName", "linkTel", "disabledFlag", "taxNo", "bankName", "bankAccount", "remark", "createTime", "updateTime"})
public class BasicContractTitleQueryDTO extends ExtensionQuery {
    /** 仅在有权文本列检索。 */
    @Size(max = 150)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;

    /** 归一关键词 -> 授权表头和文本列 -> 稳定倒序，范围由服务补充。 */
    public LambdaQueryWrapper<BasicContractTitleEntity> toWrapper() {
        // 固定白名单，禁止客户端传列名。
        var columns = Map.<String, SFunction<BasicContractTitleEntity, ?>>ofEntries(
            Map.entry("id", BasicContractTitleEntity::getId),
            Map.entry("number", BasicContractTitleEntity::getNumber),
            Map.entry("name", BasicContractTitleEntity::getName),
            Map.entry("shortName", BasicContractTitleEntity::getShortName),
            Map.entry("nameEn", BasicContractTitleEntity::getNameEn),
            Map.entry("nameTw", BasicContractTitleEntity::getNameTw),
            Map.entry("nameVi", BasicContractTitleEntity::getNameVi),
            Map.entry("nameJa", BasicContractTitleEntity::getNameJa),
            Map.entry("legalRepresentative", BasicContractTitleEntity::getLegalRepresentative),
            Map.entry("companyAddress", BasicContractTitleEntity::getCompanyAddress),
            Map.entry("linkName", BasicContractTitleEntity::getLinkName),
            Map.entry("linkTel", BasicContractTitleEntity::getLinkTel),
            Map.entry("disabledFlag", BasicContractTitleEntity::getDisabledFlag),
            Map.entry("taxNo", BasicContractTitleEntity::getTaxNo),
            Map.entry("bankName", BasicContractTitleEntity::getBankName),
            Map.entry("bankAccount", BasicContractTitleEntity::getBankAccount),
            Map.entry("remark", BasicContractTitleEntity::getRemark),
            Map.entry("createTime", BasicContractTitleEntity::getCreateTime),
            Map.entry("updateTime", BasicContractTitleEntity::getUpdateTime));
        // 无可见文本列时不降级为全量查询。
        var q = Wrappers.lambdaQuery(BasicContractTitleEntity.class);
        if (keyword != null && !keyword.isBlank()) {
            var visible = List.of("number", "name", "shortName", "nameEn", "nameTw", "nameVi", "nameJa", "legalRepresentative", "companyAddress", "linkName", "bankName", "remark").stream()
                    .filter(key -> FieldAccess.current().canView("basicContractTitle", key)).map(columns::get).toList();
            if (visible.isEmpty()) q.isNull(BasicContractTitleEntity::getId);
            else q.and(g -> visible.forEach(col -> g.or().like(col, keyword.strip())));
        }
        // 仅追加审批通过的表头条件。
        return PageUtil.applyHeaders(this, q, columns).orderByDesc(BasicContractTitleEntity::getCreateTime, BasicContractTitleEntity::getId);
    }
}

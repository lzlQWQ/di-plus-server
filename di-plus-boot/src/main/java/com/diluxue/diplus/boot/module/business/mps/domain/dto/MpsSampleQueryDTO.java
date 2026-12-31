package com.diluxue.diplus.boot.module.business.mps.domain.dto;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsSampleEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.Map;
import java.util.function.Predicate;
import lombok.Getter;
import lombok.Setter;

/** 制单样衣账的主表筛选。使用真实授权记录集合后再按表头和动态列分页。 */
@Getter
@Setter
@PageParam.Headers(resource = "mpsSample", value = {"number", "date", "kind", "purpose", "inspection", "status",
        "quantity", "returnedQuantity", "remainingQuantity", "remark", "createTime", "updateTime"})
public class MpsSampleQueryDTO extends ExtensionQuery {
    /** 样衣单号片段。 */
    @Size(max = 100)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;
    /** 借出或归还。 */
    @Pattern(regexp = "LOAN|RETURN")
    private String kind;
    /** 草稿或已审核。 */
    @Pattern(regexp = "DRAFT|APPROVED")
    private String status;
    /** 业务日期下限。 */
    private LocalDate startDate;
    /** 业务日期上限。 */
    private LocalDate endDate;

    /** 表头显示中文，已还和剩余量只有借出单有值，不能借助汇总推算受限字段。 */
    public void applyHeaders(LambdaQueryWrapper<MpsSampleEntity> query, Predicate<String> authorized) {
        PageUtil.applyHeaders(this, query, Map.of(
                "number", MpsSampleEntity::getNumber, "date", MpsSampleEntity::getDate,
                "quantity", MpsSampleEntity::getQuantity, "remark", MpsSampleEntity::getRemark,
                "createTime", MpsSampleEntity::getCreateTime, "updateTime", MpsSampleEntity::getUpdateTime),
                Map.of("kind", "(CASE kind WHEN 'LOAN' THEN '借出' WHEN 'RETURN' THEN '归还' END)",
                        "status", "(CASE status WHEN 'DRAFT' THEN '草稿' WHEN 'APPROVED' THEN '已审核' END)",
                        "purpose", "(CASE purpose WHEN 'PHOTO' THEN '拍照' WHEN 'INSPECTION' THEN '送检' END)",
                        "inspection", "(CASE inspection WHEN 'INTERNAL' THEN '内检' WHEN 'EXTERNAL' THEN '外检' WHEN 'HQ' THEN '总部检测' END)",
                        "returnedQuantity", "(CASE WHEN kind = 'LOAN' THEN returned_quantity END)",
                        "remainingQuantity", "(CASE WHEN kind = 'LOAN' THEN quantity - returned_quantity END)"));
        if (getHeaderFilters() != null && getHeaderFilters().stream().anyMatch(f -> !authorized.test(f.getField()))
                || getHeaderSort() != null && !authorized.test(getHeaderSort().getField())) {
            throw new BusinessException("表头字段不可用，请重置筛选条件");
        }
        query.orderByDesc(MpsSampleEntity::getCreateTime, MpsSampleEntity::getId);
    }
}

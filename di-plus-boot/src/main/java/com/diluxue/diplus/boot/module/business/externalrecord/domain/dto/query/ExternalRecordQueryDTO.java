package com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.entity.ExternalRecordEntity;
import jakarta.validation.constraints.Size;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 外部已办记录列表筛选与表头授权。
 *
 * @author lzl
 * @since 2026/12/30
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "externalRecord", value = {"appId", "externalId", "sourceVersion", "docNo", "title",
        "completedAt", "referenceNo", "withdrawn:", "reason", "createTime:", "updateTime:"})
public class ExternalRecordQueryDTO extends PageParam {

    /** 单号或标题搜索。 */
    @Size(max = 120, message = "查询关键词最多 120 个字符")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;

    /** 按公开应用标识精确筛选。 */
    @Size(max = 40, message = "应用标识最多 40 个字符")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String appId;

    /** 来源记录唯一键。 */
    @Size(max = 100, message = "外部记录键最多 100 个字符")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String externalId;

    /** 按来源关联单号精确筛选。 */
    @Size(max = 100, message = "关联单号最多 100 个字符")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String referenceNo;

    /** 是否已撤回。 */
    private Boolean withdrawn;

    /**
     * 步骤一 -> 检查筛选字段可见性并关闭旧排序入口 -> 步骤二 -> 追加固定的表头映射和稳定排序。
     *
     * @param wrapper 已包含应用和业务范围的查询条件
     * @return 仅供分页使用的安全条件
     */
    public LambdaQueryWrapper<ExternalRecordEntity> apply(LambdaQueryWrapper<ExternalRecordEntity> wrapper) {
        // 必须禁止负数 pageSize 退化成不分页的整表读取。
        if (getPageNum() < 1 || getPageSize() < 1 || getPageNum() > Long.MAX_VALUE / getPageSize()) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "分页参数超出范围");
        }
        setSortItemList(null);
        // 关键字跨列查询需要同时拥有单号与标题的查看权限。
        var fields = FieldAccess.current();
        if (StringUtils.isNotBlank(appId) && !fields.canView("externalRecord", "appId")
                || StringUtils.isNotBlank(externalId) && !fields.canView("externalRecord", "externalId")
                || StringUtils.isNotBlank(referenceNo) && !fields.canView("externalRecord", "referenceNo")
                || StringUtils.isNotBlank(keyword) && (!fields.canView("externalRecord", "docNo")
                    || !fields.canView("externalRecord", "title"))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权按该字段查询");
        }
        wrapper.eq(StringUtils.isNotBlank(appId), ExternalRecordEntity::getAppId, appId)
                .eq(StringUtils.isNotBlank(externalId), ExternalRecordEntity::getExternalId, externalId)
                .eq(StringUtils.isNotBlank(referenceNo), ExternalRecordEntity::getReferenceNo, referenceNo)
                .eq(withdrawn != null, ExternalRecordEntity::getWithdrawn, withdrawn);
        if (StringUtils.isNotBlank(keyword)) {
            String term = keyword.strip().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
            wrapper.and(group -> group.like(ExternalRecordEntity::getDocNo, term)
                    .or().like(ExternalRecordEntity::getTitle, term));
        }
        // 固定状态显示表达式与页面文案一致，客户端不提供表达式。
        var columns = Map.<String, SFunction<ExternalRecordEntity, ?>>ofEntries(
                Map.entry("appId", ExternalRecordEntity::getAppId),
                Map.entry("externalId", ExternalRecordEntity::getExternalId),
                Map.entry("sourceVersion", ExternalRecordEntity::getSourceVersion),
                Map.entry("docNo", ExternalRecordEntity::getDocNo),
                Map.entry("title", ExternalRecordEntity::getTitle),
                Map.entry("completedAt", ExternalRecordEntity::getCompletedAt),
                Map.entry("referenceNo", ExternalRecordEntity::getReferenceNo),
                Map.entry("reason", ExternalRecordEntity::getReason),
                Map.entry("createTime", ExternalRecordEntity::getCreateTime),
                Map.entry("updateTime", ExternalRecordEntity::getUpdateTime));
        return PageUtil.applyHeaders(this, wrapper, columns,
                        Map.of("withdrawn", "IF(withdrawn=1,'已撤回','有效')"))
                .orderByDesc(ExternalRecordEntity::getUpdateTime, ExternalRecordEntity::getId);
    }
}

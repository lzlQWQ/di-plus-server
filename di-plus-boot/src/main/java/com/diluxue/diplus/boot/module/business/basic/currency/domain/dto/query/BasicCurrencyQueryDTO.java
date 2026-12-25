package com.diluxue.diplus.boot.module.business.basic.currency.domain.dto.query;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import java.time.LocalDate;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import java.util.Map;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.entity.BasicCurrencyEntity;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 币种档案查询条件，搜索词仅在当前数据范围内匹配。
 *
 * @author Codex
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "basicCurrency", value = {"id:", "code", "name", "symbol", "baseFlag", "exchangeRate", "exchangeRateType", "inExchangeRate", "outExchangeRate", "beginDate", "endDate", "createTime", "updateTime", "createByName:createBy", "updateByName:updateBy"})
public class BasicCurrencyQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /** 档案资料模糊查询词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "搜索词最多 200 字符")
    private String keyword;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    @SerializeAsString
    private Long standardId;

    /**
     * 构造单表查询，调用方必须再应用数据范围。
     *
     * 执行流程：步骤一 -> 去除首尾空白，空词不筛选 -> 步骤二 -> 组合业务过滤与稳定排序。
     *
     * @return 尚未附加数据范围的查询条件
     */
    public LambdaQueryWrapper<BasicCurrencyEntity> toWrapper() {
        // 避免空查询构造无意义的全列模糊搜索。
        String term = StringUtils.stripToNull(keyword);
        // 精确筛选与表头使用同一查看权限，禁止通过计数判断隐藏字段。
        var fields = FieldAccess.current();
        var wrapper = Wrappers.lambdaQuery(BasicCurrencyEntity.class);
        // 关键字和表头共用列映射，只拼接当前账号可见的文本列。
        if (periodStart != null || periodEnd != null) {
            if (!fields.canView("basicCurrency", "beginDate") || !fields.canView("basicCurrency", "endDate")) {
                throw new BusinessException(UserErrorCode.NO_PERMISSION);
            }
            if (periodStart != null && periodEnd != null && periodStart.isAfter(periodEnd)) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "查询起始日不能晚于截止日");
            }
            if (periodStart != null) wrapper.and(q -> q.isNull(BasicCurrencyEntity::getEndDate)
                    .or().ge(BasicCurrencyEntity::getEndDate, periodStart));
            if (periodEnd != null) wrapper.and(q -> q.isNull(BasicCurrencyEntity::getBeginDate)
                    .or().le(BasicCurrencyEntity::getBeginDate, periodEnd));
        }
        if (standardId != null) {
            for (String key : java.util.List.of("standardId", "code", "name", "baseFlag")) {
                if (!fields.canView("basicCurrency", key)) throw new BusinessException(UserErrorCode.NO_PERMISSION);
            }
            wrapper.eq(BasicCurrencyEntity::getStandardId, standardId);
        }
        var columns = Map.<String, SFunction<BasicCurrencyEntity, ?>>ofEntries(
                Map.entry("id", BasicCurrencyEntity::getId),
                Map.entry("code", BasicCurrencyEntity::getCode),
                Map.entry("name", BasicCurrencyEntity::getName),
                Map.entry("symbol", BasicCurrencyEntity::getSymbol),
                Map.entry("baseFlag", BasicCurrencyEntity::getBaseFlag),
                Map.entry("exchangeRate", BasicCurrencyEntity::getExchangeRate),
                Map.entry("exchangeRateType", BasicCurrencyEntity::getExchangeRateType),
                Map.entry("inExchangeRate", BasicCurrencyEntity::getInExchangeRate),
                Map.entry("outExchangeRate", BasicCurrencyEntity::getOutExchangeRate),
                Map.entry("beginDate", BasicCurrencyEntity::getBeginDate),
                Map.entry("endDate", BasicCurrencyEntity::getEndDate),
                Map.entry("createTime", BasicCurrencyEntity::getCreateTime),
                Map.entry("updateTime", BasicCurrencyEntity::getUpdateTime));
        if (term != null) {
            var visible = java.util.List.of("code", "name", "symbol").stream()
                    .filter(key -> fields.canView("basicCurrency", key)).map(columns::get).toList();
            // 没有可搜索字段时返回空集，避免空条件退化成全量查询。
            if (visible.isEmpty()) wrapper.isNull(BasicCurrencyEntity::getId);
            else wrapper.and(group -> visible.forEach(column -> group.or().like(column, term)));
        }
        // 仅允许页面公开列参与筛选和主排序，默认顺序继续参与同值排序。
        return PageUtil.applyHeaders(this, wrapper, columns)
                .orderByDesc(BasicCurrencyEntity::getCreateTime, BasicCurrencyEntity::getId);
    }
}

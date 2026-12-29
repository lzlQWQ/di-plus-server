package com.diluxue.diplus.boot.module.business.basic.trade.domain.dto.query;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import java.util.List;
import java.util.Map;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.entity.BasicTradeEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 港口与进出口费用查询条件，搜索词仅在当前数据范围内匹配。
 *
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "basicTrade", value = {"id:", "name", "tradeKind", "price", "unit", "nameEn", "sortOrder", "remark", "disabledFlag", "createTime", "updateTime", "createByName:createBy", "updateByName:updateBy"})
public class BasicTradeQueryDTO extends ExtensionQuery {

    /** 档案资料模糊查询词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "搜索词最多 200 字符")
    private String keyword;

    /** 费用树当前父节点。 */
    @SerializeAsString
    private Long parentId;

    /** 停用状态。 */
    @Schema(description = "停用状态")
    private Boolean disabledFlag;

    /**
     * 构造单表查询，调用方必须再应用数据范围。
     *
     * 执行流程：步骤一 -> 去除首尾空白，空词不筛选 -> 步骤二 -> 组合业务过滤与稳定排序。
     *
     * @return 尚未附加数据范围的查询条件
     */
    public LambdaQueryWrapper<BasicTradeEntity> toWrapper() {
        // 避免空查询构造无意义的全列模糊搜索。
        String term = StringUtils.stripToNull(keyword);
        // 精确筛选与表头使用同一查看权限，禁止通过计数判断隐藏字段。
        var fields = FieldAccess.current();
        if ((parentId != null && (!fields.canView("basicTrade", "parentId") || !fields.canView("basicTrade", "name") || !fields.canView("basicTrade", "tradeKind"))) || (disabledFlag != null && !fields.canView("basicTrade", "disabledFlag"))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权使用此筛选条件");
        }
        LambdaQueryWrapper<BasicTradeEntity> wrapper = Wrappers.lambdaQuery(BasicTradeEntity.class)
                .eq(parentId != null, BasicTradeEntity::getParentId, parentId)
                .eq(disabledFlag != null, BasicTradeEntity::getDisabledFlag, disabledFlag);
        // 关键字和表头共用列映射，只拼接当前账号可见的文本列。
        var columns = Map.<String, SFunction<BasicTradeEntity, ?>>ofEntries(
                Map.entry("id", BasicTradeEntity::getId),
                Map.entry("name", BasicTradeEntity::getName),
                Map.entry("tradeKind", BasicTradeEntity::getTradeKind),
                Map.entry("price", BasicTradeEntity::getPrice),
                Map.entry("unit", BasicTradeEntity::getUnit),
                Map.entry("nameEn", BasicTradeEntity::getNameEn),
                Map.entry("sortOrder", BasicTradeEntity::getSortOrder),
                Map.entry("remark", BasicTradeEntity::getRemark),
                Map.entry("disabledFlag", BasicTradeEntity::getDisabledFlag),
                Map.entry("createTime", BasicTradeEntity::getCreateTime),
                Map.entry("updateTime", BasicTradeEntity::getUpdateTime));
        if (term != null) {
            var visible = List.of("name", "tradeKind", "unit", "nameEn", "remark").stream()
                    .filter(key -> fields.canView("basicTrade", key)).map(columns::get).toList();
            // 没有可搜索字段时返回空集，避免空条件退化成全量查询。
            if (visible.isEmpty()) wrapper.isNull(BasicTradeEntity::getId);
            else wrapper.and(group -> visible.forEach(column -> group.or().like(column, term)));
        }
        // 仅允许页面公开列参与筛选和主排序，默认顺序继续参与同值排序。
        return PageUtil.applyHeaders(this, wrapper, columns)
                .orderByAsc(BasicTradeEntity::getSortOrder)
                .orderByDesc(BasicTradeEntity::getCreateTime, BasicTradeEntity::getId);
    }
}

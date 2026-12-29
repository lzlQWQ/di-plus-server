package com.diluxue.diplus.boot.module.business.basic.freight.domain.dto.query;

import java.time.LocalDate;
import java.util.List;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import jakarta.validation.constraints.NotBlank;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import java.util.Map;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.entity.BasicFreightEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 分段运价查询条件，搜索词仅在当前数据范围内匹配。
 *
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "basicFreight", value = {"id:", "name", "depart", "destination", "beginDate", "endDate", "minQty", "maxQty", "unit", "price", "arrivalDays", "remark", "approvedFlag", "disabledFlag", "createTime", "updateTime", "createByName:createBy", "updateByName:updateBy"})
public class BasicFreightQueryDTO extends ExtensionQuery {

    /** 档案资料模糊查询词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "搜索词最多 200 字符")
    private String keyword;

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
    public LambdaQueryWrapper<BasicFreightEntity> toWrapper() {
        // 避免空查询构造无意义的全列模糊搜索。
        String term = StringUtils.stripToNull(keyword);
        // 精确筛选与表头使用同一查看权限，禁止通过计数判断隐藏字段。
        var fields = FieldAccess.current();
        if ((disabledFlag != null && !fields.canView("basicFreight", "disabledFlag"))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权使用此筛选条件");
        }
        LambdaQueryWrapper<BasicFreightEntity> wrapper = Wrappers.lambdaQuery(BasicFreightEntity.class)
                .eq(disabledFlag != null, BasicFreightEntity::getDisabledFlag, disabledFlag);
        // 关键字和表头共用列映射，只拼接当前账号可见的文本列。
        var columns = Map.<String, SFunction<BasicFreightEntity, ?>>ofEntries(
                Map.entry("id", BasicFreightEntity::getId),
                Map.entry("name", BasicFreightEntity::getName),
                Map.entry("depart", BasicFreightEntity::getDepart),
                Map.entry("destination", BasicFreightEntity::getDestination),
                Map.entry("beginDate", BasicFreightEntity::getBeginDate),
                Map.entry("endDate", BasicFreightEntity::getEndDate),
                Map.entry("minQty", BasicFreightEntity::getMinQty),
                Map.entry("maxQty", BasicFreightEntity::getMaxQty),
                Map.entry("unit", BasicFreightEntity::getUnit),
                Map.entry("price", BasicFreightEntity::getPrice),
                Map.entry("arrivalDays", BasicFreightEntity::getArrivalDays),
                Map.entry("remark", BasicFreightEntity::getRemark),
                Map.entry("approvedFlag", BasicFreightEntity::getApprovedFlag),
                Map.entry("disabledFlag", BasicFreightEntity::getDisabledFlag),
                Map.entry("createTime", BasicFreightEntity::getCreateTime),
                Map.entry("updateTime", BasicFreightEntity::getUpdateTime));
        if (term != null) {
            var visible = List.of("name", "depart", "destination", "unit", "remark").stream()
                    .filter(key -> fields.canView("basicFreight", key)).map(columns::get).toList();
            // 没有可搜索字段时返回空集，避免空条件退化成全量查询。
            if (visible.isEmpty()) wrapper.isNull(BasicFreightEntity::getId);
            else wrapper.and(group -> visible.forEach(column -> group.or().like(column, term)));
        }
        // 仅允许页面公开列参与筛选和主排序，默认顺序继续参与同值排序。
        return PageUtil.applyHeaders(this, wrapper, columns)
                .orderByDesc(BasicFreightEntity::getCreateTime, BasicFreightEntity::getId);
    }

    /** 单次试算需要完整路线、计价单位、日期和数量，不能与可选分页筛选混用。 */
    @Data
    @Schema(name = "BasicFreightMatch")
    public static class Match {
        /** 供应商。 */
        @NotNull @Positive @SerializeAsString
        private Long supplierId;
        /** 运输方式。 */
        @NotNull @Positive @SerializeAsString
        private Long transportId;
        /** 出发地。 */
        @NotBlank @Size(max = 100)
        private String depart;
        /** 目的地。 */
        @NotBlank @Size(max = 100)
        private String destination;
        /** 计价单位。 */
        @NotBlank @Size(max = 20)
        private String unit;
        /** 财务单据选定的币种档案，纯运价试算可不提供。 */
        @Positive @SerializeAsString
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Long currencyId;
        /** 运输日期。 */
        @NotNull
        private LocalDate date;
        /** 计费数量。 */
        @NotNull @Positive
        private Integer qty;
    }
}

package com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.supplier.constant.PartnerSupplierEnum;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.query.PartnerSupplierQueryDTO;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 供应商专用批量动作与调序统一请求参数。
 *
 * <p>服务层每个动作入口按契约严格校验仅允许携带本动作的专属字段，拒收跨动作参数及未知属性：
 * 启停仅收 {@code targets + status}；改备用字段 1 仅收 {@code targets + extendStr1}；
 * 普通审核/财审/附件审核仅收 {@code targets + approved}；本页调序仅收定位、相邻行定位、{@code direction} 与 {@code query}。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
public class PartnerSupplierActionDTO {

    /** 单次批量动作允许的最大目标档案条数。 */
    public static final int MAX_BATCH_SIZE = 200;

    /** 批量操作目标定位列表（启停、改备用字段1、三类审核使用）。 */
    @Schema(description = "批量操作目标定位列表")
    @Size(max = MAX_BATCH_SIZE, message = "单次批量操作最多 200 条记录")
    @Valid
    private List<@NotNull(message = "目标定位项不能为空") Target> targets;

    /**
     * 目标启停状态（仅 {@code PUT /status} 使用）：0 停用、1 启用。
     *
     * @see PartnerArchiveEnum#STATUS_DISABLED
     * @see PartnerArchiveEnum#STATUS_ENABLED
     */
    @Schema(description = "目标启停状态：0停用、1启用")
    private Integer status;

    /** 备用字段 1 目标值（仅 {@code PUT /extension} 使用，允许传 null 显式清空）。 */
    @Schema(description = "备用字段1目标值")
    @Size(max = 255, message = "备用字段1长度不能超过 255 个字符")
    private String extendStr1;

    /** 标记本次请求是否显式传递了 {@code extendStr1}（区分省略与显式清空）。 */
    @JsonIgnore
    private boolean extendStr1Submitted;

    /** 审核/撤审动作方向（仅三类审核端点使用：{@code true} 审核，{@code false} 撤销审核）。 */
    @Schema(description = "审核动作方向：true审核、false撤销审核")
    private Boolean approved;

    /** 当前调序目标档案主键 ID（仅 {@code PUT /order} 使用）。 */
    @Schema(description = "当前调序供应商 ID")
    @SerializeAsString
    @Positive(message = "当前供应商 ID 必须为正数")
    private Long id;

    /** 当前调序目标主表版本号（仅 {@code PUT /order} 使用）。 */
    @Schema(description = "当前调序供应商主表版本号")
    @PositiveOrZero(message = "当前主表版本号不能小于 0")
    private Integer version;

    /** 当前调序目标扩展表版本号（仅 {@code PUT /order} 使用）。 */
    @Schema(description = "当前调序供应商扩展表版本号")
    @PositiveOrZero(message = "当前扩展表版本号不能小于 0")
    private Integer extensionVersion;

    /** 相邻调序目标档案主键 ID（仅 {@code PUT /order} 使用）。 */
    @Schema(description = "相邻调序供应商 ID")
    @SerializeAsString
    @Positive(message = "相邻供应商 ID 必须为正数")
    private Long adjacentId;

    /** 相邻调序目标主表版本号（仅 {@code PUT /order} 使用）。 */
    @Schema(description = "相邻调序供应商主表版本号")
    @PositiveOrZero(message = "相邻主表版本号不能小于 0")
    private Integer adjacentVersion;

    /** 相邻调序目标扩展表版本号（仅 {@code PUT /order} 使用）。 */
    @Schema(description = "相邻调序供应商扩展表版本号")
    @PositiveOrZero(message = "相邻扩展表版本号不能小于 0")
    private Integer adjacentExtensionVersion;

    /**
     * 本页调序方向（仅 {@code PUT /order} 使用：{@code up} 上移 / {@code down} 下移）。
     *
     * @see PartnerSupplierEnum#DIRECTION_UP
     * @see PartnerSupplierEnum#DIRECTION_DOWN
     */
    @Schema(description = "调序方向：up上移、down下移")
    private String direction;

    /** 调序时当前列表查询与分页参数（仅 {@code PUT /order} 使用）。 */
    @Schema(description = "当前列表分页查询条件")
    @Valid
    private PartnerSupplierQueryDTO query;

    /** 顶层未知属性集合，用于拒绝客户端注入审核人、时间或其他非法参数。 */
    @JsonIgnore
    private final Set<String> unknownFields = new LinkedHashSet<>();

    /**
     * 设置备用字段 1 并记录已显式提交，供快捷修改区分省略与显式清空。
     *
     * <p>执行流程：步骤一 -> 赋值 extendStr1 -> 步骤二 -> 将 extendStr1Submitted 置为 true。</p>
     *
     * @param extendStr1 备用字段 1 值，可为 {@code null}
     */
    public void setExtendStr1(String extendStr1) {
        this.extendStr1 = extendStr1;
        this.extendStr1Submitted = true;
    }

    /**
     * 捕获顶层未声明属性，拦截客户端试图传入审核人、审核时间等非法字段。
     *
     * <p>执行流程：步骤一 -> 键非空时记入顶层未知属性集合。</p>
     *
     * @param name  JSON 属性名
     * @param value JSON 属性值
     */
    @JsonAnySetter
    public void captureUnknownField(String name, Object value) {
        if (name != null) {
            unknownFields.add(name);
        }
    }

    /**
     * 返回顶层未识别属性只读集合。
     *
     * <p>执行流程：步骤一 -> 返回内部未知属性集合的不可变视图。</p>
     *
     * @return 顶层未知属性集合
     */
    public Set<String> unknownFields() {
        return Collections.unmodifiableSet(unknownFields);
    }

    /**
     * 供应商双版本定位项（主表版本 + 扩展表版本）。
     *
     * @author lzl
     * @since 2026/12/23
     */
    @Data
    public static class Target {

        /** 供应商档案主键 ID。 */
        @Schema(description = "供应商档案主键 ID")
        @SerializeAsString
        @NotNull(message = "供应商 ID 不能为空")
        @Positive(message = "供应商 ID 必须为正数")
        private Long id;

        /** 主表乐观锁版本号。 */
        @Schema(description = "主表乐观锁版本号")
        @NotNull(message = "主表版本号不能为空")
        @PositiveOrZero(message = "主表版本号不能小于 0")
        private Integer version;

        /** 供应商扩展表乐观锁版本号。 */
        @Schema(description = "扩展表乐观锁版本号")
        @NotNull(message = "扩展表版本号不能为空")
        @PositiveOrZero(message = "扩展表版本号不能小于 0")
        private Integer extensionVersion;
    }
}

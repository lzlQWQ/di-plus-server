package com.diluxue.diplus.boot.module.business.partner.factory.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.factory.constant.PartnerFactoryEnum;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 加工厂专用批量动作请求参数，供启停（{@code PUT /status}）、快捷修改备用字段 1（{@code PUT /extension}）、
 * 移动加工类型（{@code PUT /types}）与批量生成客户（{@code PUT /gen-customer}）四个专用端点复用。
 *
 * <p>各端点在服务层按自身允许的参数白名单严格校验，拒绝传入其他动作专属字段，
 * 并通过 {@code extendStr1Submitted} 区分显式提交 {@code null} 清空与未提交。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
public class PartnerFactoryActionDTO {

    /** 目标加工厂定位与两级版本号列表，不能为空且批内主键不可重复。 */
    @Schema(description = "目标加工厂定位列表")
    @NotEmpty(message = "请选择要操作的加工厂")
    @Size(max = PartnerFactoryEnum.MAX_BATCH_SIZE, message = "单次最多操作 200 条加工厂")
    @Valid
    private List<@NotNull(message = "目标加工厂定位不能为空") Target> targets;

    /**
     * 目标启停状态（0 停用、1 启用），仅 {@code PUT /status} 端点使用。
     *
     * @see PartnerArchiveEnum#STATUS_DISABLED
     * @see PartnerArchiveEnum#STATUS_ENABLED
     */
    @Schema(description = "目标启停状态：0停用、1启用（仅启停端点使用）")
    private Integer status;

    /** 目标备用字段 1 值（允许显式置 {@code null} 清空），仅 {@code PUT /extension} 端点使用。 */
    @Schema(description = "备用字段1（仅修改备用字段端点使用）")
    @Size(max = 255, message = "备用字段1 最多 255 字符")
    private String extendStr1;

    /** 记录本次请求是否显式提交了 {@code extendStr1} 键，用于区分未提交与显式清空。 */
    @JsonIgnore
    private boolean extendStr1Submitted;

    /** 目标单一加工类型字典项 ID，仅 {@code PUT /types} 移动加工类型端点使用。 */
    @Schema(description = "目标加工类型 ID（仅移动加工类型端点使用）")
    @SerializeAsString
    @Positive(message = "目标加工类型 ID 必须为正数")
    private Long typeId;

    /**
     * 设置目标备用字段 1 值并标记该键已在本次请求中显式提交。
     *
     * <p>执行流程：步骤一 -> 保存备用字段 1 值 -> 步骤二 -> 置位 extendStr1Submitted 标记。</p>
     *
     * @param extendStr1 备用字段 1 文本，可为 {@code null} 表示显式清空
     */
    public void setExtendStr1(String extendStr1) {
        this.extendStr1 = extendStr1;
        // 标记请求体实际携带了 extendStr1 键，便于支持显式置空与跨动作参数隔离校验
        this.extendStr1Submitted = true;
    }

    /**
     * 加工厂档案乐观锁定位参数，同时携带主表版本与加工厂扩展表版本。
     *
     * @author lzl
     * @since 2026/12/23
     */
    @Data
    public static class Target {

        /** 加工厂档案主键 ID。 */
        @Schema(description = "加工厂档案主键 ID")
        @SerializeAsString
        @NotNull(message = "加工厂 ID 不能为空")
        @Positive(message = "加工厂 ID 必须为正数")
        private Long id;

        /** 档案主表乐观锁版本号。 */
        @Schema(description = "主表乐观锁版本号")
        @NotNull(message = "主表版本号不能为空")
        @PositiveOrZero(message = "主表版本号不能小于 0")
        private Integer version;

        /** 加工厂扩展表乐观锁版本号。 */
        @Schema(description = "扩展表乐观锁版本号")
        @NotNull(message = "扩展表版本号不能为空")
        @PositiveOrZero(message = "扩展表版本号不能小于 0")
        private Integer extensionVersion;
    }
}

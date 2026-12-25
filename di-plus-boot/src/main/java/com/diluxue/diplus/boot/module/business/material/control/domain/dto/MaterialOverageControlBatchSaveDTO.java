package com.diluxue.diplus.boot.module.business.material.control.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.boot.module.business.material.control.constant.MaterialOverageControlEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 物料超数控制批量保存请求参数（仅新增与修改，不含删除）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class MaterialOverageControlBatchSaveDTO {

    /**
     * 当前界面控制主体编码：1 供应商、2 物料。
     *
     * @see MaterialOverageControlEnums.BillType
     */
    @Schema(description = "控制主体：1供应商、2物料", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "控制主体不能为空")
    @CheckEnum(value = MaterialOverageControlEnums.BillType.class, message = "控制主体取值不合法")
    private Integer billType;

    /**
     * 当前界面物料维度编码：1 按物料、2 按物料分类。
     *
     * @see MaterialOverageControlEnums.MateType
     */
    @Schema(description = "物料维度：1按物料、2按物料分类", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "物料维度不能为空")
    @CheckEnum(value = MaterialOverageControlEnums.MateType.class, message = "物料维度取值不合法")
    private Integer mateType;

    /** 当前选中的供应商 ID（控制主体为 1 供应商时必填正数，为 2 物料时忽略并归 0）。 */
    @Schema(description = "供应商 ID")
    @SerializeAsString
    @PositiveOrZero(message = "供应商 ID 不能为负数")
    private Long providerId;

    /** 待新增或修改的规则明细行列表（1–200 行）。 */
    @Schema(description = "待保存规则行列表", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "请至少提交一条待保存的规则")
    @Size(max = MaterialOverageControlEnums.MAX_BATCH_SIZE, message = "单次批量保存最多提交 200 条规则")
    @Valid
    private List<MaterialOverageControlRowDTO> rows;
}

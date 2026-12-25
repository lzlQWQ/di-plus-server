package com.diluxue.diplus.boot.module.business.material.control.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 物料超数控制 15 列同步 Excel 导入原始字符串输入模型。
 *
 * <p>全部列保持原始 {@link String} 类型，确保非法枚举或数值原样进入行级错误收集与前端纠错回显。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class MaterialOverageControlImportDTO {

    /** 控制主体（供应商 / 物料）。 */
    @NotBlank(message = "控制主体不能为空")
    @Size(max = 20, message = "控制主体最多 20 字符")
    private String billType;

    /** 供应商编码（控制主体为供应商时必填）。 */
    @Size(max = 50, message = "供应商编码最多 50 字符")
    private String providerCode;

    /** 物料维度（按物料 / 按物料分类）。 */
    @NotBlank(message = "物料维度不能为空")
    @Size(max = 20, message = "物料维度最多 20 字符")
    private String mateType;

    /** 物料编码（按物料维度选填，留空表示全物料兜底）。 */
    @Size(max = 50, message = "物料编码最多 50 字符")
    private String materialCode;

    /** 物料分类编码（按物料分类维度必填）。 */
    @Size(max = 50, message = "物料分类编码最多 50 字符")
    private String categoryCode;

    /** 单据类别（12 种单据类别中文名称）。 */
    @NotBlank(message = "单据类别不能为空")
    @Size(max = 30, message = "单据类别最多 30 字符")
    private String dataType;

    /** 超数类型（按明细数量 / 按分类合计 / 按明细汇总）。 */
    @Size(max = 30, message = "超数类型最多 30 字符")
    private String superNumberType;

    /** 最小数量（不包含，非负，最多 4 位小数，可空）。 */
    @Size(max = 30, message = "最小数量最多 30 字符")
    private String minQty;

    /** 最大数量（包含，大于 0，最多 4 位小数，可空）。 */
    @Size(max = 30, message = "最大数量最多 30 字符")
    private String maxQty;

    /** 控制方式（物料数量 / 比例 / 订单数量）。 */
    @NotBlank(message = "控制方式不能为空")
    @Size(max = 20, message = "控制方式最多 20 字符")
    private String controlType;

    /** 超数率（%，比例/订单数量时必填）。 */
    @Size(max = 30, message = "超数率最多 30 字符")
    private String overRate;

    /** 超数值（物料数量时必填）。 */
    @Size(max = 30, message = "超数值最多 30 字符")
    private String overQty;

    /** 超数上限（可空，填写时必须大于 0）。 */
    @Size(max = 30, message = "超数上限最多 30 字符")
    private String overLimit;

    /** 序号（非负整数，留空默认 0）。 */
    @Size(max = 20, message = "序号最多 20 字符")
    private String sortOrder;

    /** 备注。 */
    @Size(max = 500, message = "备注最多 500 字符")
    private String remark;
}

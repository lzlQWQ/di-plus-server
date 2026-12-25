package com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 尺寸部位档案 13 列同步 Excel 导入原始字符串行 DTO。
 *
 * <p>严格遵循公共导入框架约定：全部 13 个模板列均为纯 {@code String} 字段，
 * 不包含主键、自动编号标记或审计列。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProductSizePartImportDTO {

    /** 所属分类编码（必填）。 */
    @NotBlank(message = "所属分类编码不能为空")
    @Size(max = 50, message = "所属分类编码最多 50 字符")
    private String categoryCode;

    /** 尺寸部位编码（留空自动发 ZP 码）。 */
    @Size(max = 50, message = "编码最多 50 字符")
    private String code;

    /** 尺寸部位名称（必填）。 */
    @NotBlank(message = "名称不能为空")
    @Size(max = 100, message = "名称最多 100 字符")
    private String name;

    /** 计量单位（留空默认 cm）。 */
    @Size(max = 50, message = "单位最多 50 字符")
    private String unit;

    /** 测量方法。 */
    @Size(max = 200, message = "测量方法最多 200 字符")
    private String measureMethod;

    /** 正误差原文（允许负值，最多 4 位小数）。 */
    @Size(max = 32, message = "正误差格式过长")
    private String positiveError;

    /** 负误差原文（允许负值，最多 4 位小数）。 */
    @Size(max = 32, message = "负误差格式过长")
    private String negativeError;

    /** 误差文本。 */
    @Size(max = 100, message = "误差文本最多 100 字符")
    private String errorText;

    /** 允许公差。 */
    @Size(max = 100, message = "允许公差最多 100 字符")
    private String permissibleTolerance;

    /** 前跳规则原文（允许负值，最多 4 位小数）。 */
    @Size(max = 32, message = "前跳规则格式过长")
    private String preSkipRule;

    /** 后跳规则原文（允许负值，最多 4 位小数）。 */
    @Size(max = 32, message = "后跳规则格式过长")
    private String nextSkipRule;

    /** 位置备注。 */
    @Size(max = 500, message = "位置备注最多 500 字符")
    private String locationRemark;

    /** 启用状态原文（启用/停用 或 1/0，留空默认启用）。 */
    @Size(max = 16, message = "启用状态格式过长")
    private String status;
}

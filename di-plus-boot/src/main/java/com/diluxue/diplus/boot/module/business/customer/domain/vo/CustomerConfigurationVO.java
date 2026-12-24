package com.diluxue.diplus.boot.module.business.customer.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 客户档案页面生效配置视图对象。
 *
 * <p>向管理端返回多语言动态开关、导入启用状态及固定模板列契约元信息，不回传底层系统参数原文。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
public class CustomerConfigurationVO {

    /** 客户编码留空时是否启用平台统一自动编号（前缀 CU）。 */
    @Schema(description = "是否启用自动编号")
    private Boolean autoCodeEnabled;

    /** 当前企业是否启用多语言（复用系统配置 {@code partner.use_intl}）。 */
    @Schema(description = "是否启用多语言")
    private Boolean useIntl;

    /** 普通 26 列 Excel 导入是否开启。 */
    @Schema(description = "是否开启普通导入")
    private Boolean importEnabled;

    /** 多语言 6 列导入导出是否开启（与 {@code useIntl} 一致）。 */
    @Schema(description = "是否开启多语言导入导出")
    private Boolean translationImportEnabled;

    /** 普通 26 列导入模板版本号。 */
    @Schema(description = "普通导入模板版本号")
    private String importTemplateVersion;

    /** 普通 26 列导入模板固定列标题有序列表。 */
    @Schema(description = "普通导入模板列标题列表")
    private List<String> importColumns;

    /** 普通 26 列导入模板必填列标题列表。 */
    @Schema(description = "普通导入模板必填列标题列表")
    private List<String> importRequiredColumns;

    /** 多语言 6 列导入模板版本号，未启用多语言时为 {@code null}。 */
    @Schema(description = "多语言导入模板版本号")
    private String translationTemplateVersion;

    /** 多语言 6 列导入模板固定列标题有序列表，未启用多语言时为空列表。 */
    @Schema(description = "多语言导入模板列标题列表")
    private List<String> translationColumns;

    /** 多语言 6 列导入模板必填列标题列表，未启用多语言时为空列表。 */
    @Schema(description = "多语言导入模板必填列标题列表")
    private List<String> translationRequiredColumns;
}

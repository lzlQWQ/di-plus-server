package com.diluxue.diplus.boot.module.business.partner.archive.domain.vo;

import lombok.Data;

import java.util.List;

/**
 * 往来单位页面生效配置视图对象。
 *
 * <p>仅向业务入口返回生效的开关条件与已确认的导入模板契约，不回传底层系统参数原值。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
public class PartnerConfigurationVO {

    /** 档案新建留空编码时是否启用平台统一自动编号（加工厂 PF / 供应商 PS）。 */
    private Boolean autoCodeEnabled;

    /** 供应商是否允许重名；仅供应商档案入口按运行配置返回，加工厂与分类固定为 {@code false}。 */
    private Boolean allowDuplicateName;

    /** 当前企业是否启用多语言资料（译名维护、导入与导出）。 */
    private Boolean useIntl;

    /** 供应商证书功能可用性；本期定案不启用证书表，固定为 {@code false}。 */
    private Boolean certificateEnabled;

    /** 当前入口是否开放普通 Excel 导入（两棵分类树固定为 {@code false}）。 */
    private Boolean importEnabled;

    /** 当前入口是否开放供应商多语言导入导出（仅供应商档案且启用多语言时为 {@code true}）。 */
    private Boolean translationImportEnabled;

    /** 普通导入模板版本号，无导入入口时为 {@code null}。 */
    private String importTemplateVersion;

    /** 普通导入模板固定列标题有序列表，无导入入口时为空列表。 */
    private List<String> importColumns;

    /** 普通导入模板必填列标题列表，无导入入口时为空列表。 */
    private List<String> importRequiredColumns;

    /** 多语言导入模板版本号，未开放时为 {@code null}。 */
    private String translationTemplateVersion;

    /** 多语言导入模板固定列标题有序列表，未开放时为空列表。 */
    private List<String> translationColumns;

    /** 多语言导入模板必填列标题列表，未开放时为空列表。 */
    private List<String> translationRequiredColumns;
}

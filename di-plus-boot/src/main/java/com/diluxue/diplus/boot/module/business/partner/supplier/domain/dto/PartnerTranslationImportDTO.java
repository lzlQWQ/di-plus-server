package com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 供应商多语言 6 列 Excel 导入原始字符串输入模型。
 *
 * <p>仅按编号定位已有供应商并核对名称一致，不改主名称；四语译名仅在非空且非纯空白时覆盖更新，
 * 空白不清空已有译名。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
public class PartnerTranslationImportDTO {

    /** 第 1 列：供应商编号（用于定位已有供应商档案）。 */
    @NotBlank(message = "编号不能为空")
    @Size(max = 64, message = "编号长度不能超过 64 个字符")
    private String code;

    /** 第 2 列：供应商名称（仅核对与既有名称一致，不改名）。 */
    @NotBlank(message = "名称不能为空")
    @Size(max = 160, message = "名称长度不能超过 160 个字符")
    private String name;

    /** 第 3 列：繁体中文译名。 */
    @Size(max = 500, message = "繁体中文长度不能超过 500 个字符")
    private String nameTw;

    /** 第 4 列：英语译名。 */
    @Size(max = 500, message = "英语长度不能超过 500 个字符")
    private String nameEn;

    /** 第 5 列：越南语译名。 */
    @Size(max = 500, message = "越南语长度不能超过 500 个字符")
    private String nameVi;

    /** 第 6 列：日语译名。 */
    @Size(max = 500, message = "日语长度不能超过 500 个字符")
    private String nameJa;
}

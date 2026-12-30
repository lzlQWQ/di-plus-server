package com.diluxue.diplus.boot.module.business.customer.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 客户档案多语言 6 列 Excel 导入原始字符串输入模型。
 *
 * <p>固定 6 列（编码、名称、繁体中文、英语、越南语、日语），按编码定位既有有效客户并核对中文名称一致，
 * 仅覆盖非空译名列，不改写中文主名。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
public class CustomerTranslationImportDTO {

    /** 第 1 列：客户编码（必填，定位既有客户）。 */
    @NotBlank(message = "编码不能为空")
    @Size(max = 255, message = "编码最多 255 字符")
    private String code;

    /** 第 2 列：客户名称（必填，仅核对与现有主名一致，不修改主名）。 */
    @NotBlank(message = "名称不能为空")
    @Size(max = 160, message = "名称最多 160 字符")
    private String name;

    /** 第 3 列：繁体中文译名（留空不覆盖）。 */
    @Size(max = 500, message = "繁体中文最多 500 字符")
    private String nameTw;

    /** 第 4 列：英语译名（留空不覆盖）。 */
    @Size(max = 500, message = "英语最多 500 字符")
    private String nameEn;

    /** 第 5 列：越南语译名（留空不覆盖）。 */
    @Size(max = 500, message = "越南语最多 500 字符")
    private String nameVi;

    /** 第 6 列：日语译名（留空不覆盖）。 */
    @Size(max = 500, message = "日语最多 500 字符")
    private String nameJa;
}

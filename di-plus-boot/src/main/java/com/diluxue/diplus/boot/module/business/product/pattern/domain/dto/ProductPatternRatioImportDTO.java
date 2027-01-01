package com.diluxue.diplus.boot.module.business.product.pattern.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 单张版单的尺码比导入原文，未通过的单元格须可原样纠错。
 * @author Codex
 * @since 2027/01/01
 */
@Data
public class ProductPatternRatioImportDTO {
    /** 当前版单关联的款号编码。 */
    @NotBlank @Size(max = 64)
    private String itemCode;
    /** 当前版单版号。 */
    @NotBlank @Size(max = 48)
    private String patternCode;
    /** 版次按文本保留前导零。 */
    @NotBlank @Size(max = 48)
    private String revision;
    /** 只匹配本款唯一且启用的尺码编码。 */
    @NotBlank @Size(max = 64)
    private String sizeCode;
    /** 非负系数，零值仍有效。 */
    @NotBlank @Size(max = 17)
    private String coefficient;
    /** 可选合计，限定本批全部行。 */
    @Size(max = 20)
    private String total;
}

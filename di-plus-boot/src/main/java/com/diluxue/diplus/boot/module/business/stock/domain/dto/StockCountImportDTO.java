package com.diluxue.diplus.boot.module.business.stock.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 实盘工作簿仅允许修改数量。定位列全部保留文本，以免 Excel 改写长主键或前导零。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
public class StockCountImportDTO {
    /** 已保存的盘点单号。 */
    @NotBlank(message = "盘点单号不能为空")
    @Size(max = 100)
    private String number;
    /** 模板生成时的单据版本。 */
    @NotBlank(message = "版本不能为空")
    @Pattern(regexp = "[0-9]{1,10}", message = "请保留原版本")
    private String version;
    /** 带字母前缀的原明细行标识。 */
    @NotBlank(message = "明细标识不能为空")
    @Pattern(regexp = "R[0-9]{1,19}", message = "请保留原明细标识")
    private String rowKey;
    /** 必须与明细原批号一致。 */
    @NotBlank(message = "库存批次不能为空")
    @Size(max = 255)
    private String lot;
    /** 零为有效实盘量。 */
    @NotBlank(message = "请逐行填写实盘数量")
    @Pattern(regexp = "[0-9]{1,26}(\\.[0-9]{1,10})?", message = "实盘数量须为非负数，最多26位整数和10位小数")
    private String quantity;
}

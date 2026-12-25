package com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 尺寸部位单尺码尺寸值与明细跳码值视图项。
 *
 * <p>随父视图 {@link ProductSizePartVO#getSizeValues()} 受 {@code productSizePart.sizeValues} 整体控制。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProductSizePartValueItemVO {

    /** 尺码主键 ID。 */
    @Schema(description = "尺码 ID")
    @SerializeAsString
    private Long sizeId;

    /** 尺寸值（非负，最多 4 位小数）。 */
    @Schema(description = "尺寸值")
    private BigDecimal sizeValue;

    /** 明细跳码值（允许负档差，最多 4 位小数）。 */
    @Schema(description = "明细跳码值")
    private BigDecimal skipValue;
}

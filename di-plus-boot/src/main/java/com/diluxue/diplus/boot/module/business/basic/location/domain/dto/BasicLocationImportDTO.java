package com.diluxue.diplus.boot.module.business.basic.location.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 库位导入原始文本。
 * @author lzl
 */
@Data
public class BasicLocationImportDTO {

    /** 仓库编码。 */
    @NotBlank
    @Size(max = 255)
    private String warehouseCode;

    /** 仓库名称。 */
    @NotBlank
    @Size(max = 160)
    private String warehouseName;

    /** 库位编码。 */
    @Size(max = 50)
    private String code;

    /** 库位名称。 */
    @NotBlank
    @Size(max = 100)
    private String name;

    /** 是否启用。 */
    private String enabled;

    /** 是否空箱。 */
    private String isEmptyBox;

    /** 是否补空箱。 */
    private String replenishEmptyBox;

    /** 货架号。 */
    private String shelfNo;

    /** 层号。 */
    private String layerNo;

    /** 层高。 */
    private String layerHeight;
}

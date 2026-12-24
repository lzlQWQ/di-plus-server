package com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto;

import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseQualityEnum;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseTypeEnum;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 仓库导入原始文本。
 * @author lzl
 */
@Data
public class BasicWarehouseImportDTO {

    /** 上级编码。 */
    @Size(max = 255)
    private String parentCode;

    /** 编码。 */
    @Size(max = 255)
    private String code;

    /** 名称。 */
    @NotBlank
    @Size(max = 160)
    private String name;

    /** 类型，见 {@link WarehouseTypeEnum}。 */
    private String type;

    /** 仓库类型，见 {@link WarehouseQualityEnum}。 */
    private String warehouseType;

    /** 楼层。 */
    @Size(max = 5)
    private String floor;

    /** 备注。 */
    @Size(max = 255)
    private String remark;
}

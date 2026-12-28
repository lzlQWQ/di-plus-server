package com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 默认仓库规则导入按文本接收，保留编码前导零。 @author DiPlus @since 2026/12/28 */
@Data
public class BasicWarehouseRuleImportDTO {

    /** 规则名称。 */
    @NotBlank
    @Size(max = 100)
    private String name;

    /** 业务类型。 */
    @NotBlank
    @Size(max = 200)
    private String business;

    /** 部门名称。 */
    @Size(max = 200)
    private String departmentName;

    /** 物料分类编码。 */
    @Size(max = 200)
    private String categoryCode;

    /** 仓库编码。 */
    @NotBlank
    @Size(max = 200)
    private String warehouseCode;

    /** 优先级。 */
    @Size(max = 200)
    private String priority;

    /** 备注。 */
    @Size(max = 500)
    private String remark;

    /** 同库存导入，一格多行，每行以字段名或编码指定一个新增动态字段。 */
    @Size(max = 32767)
    private String extensions;

}

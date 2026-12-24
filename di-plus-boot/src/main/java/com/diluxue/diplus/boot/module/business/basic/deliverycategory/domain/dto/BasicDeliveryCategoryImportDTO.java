package com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 档案导入按文本接收，保留历史编码及银行账号前导零。 */
@Data
public class BasicDeliveryCategoryImportDTO {

    /** 分类编码。 */
    @Size(max = 48)
    private String code;

    /** 分类名称。 */
    @NotBlank
    @Size(max = 100)
    private String name;

    /** 上级分类。 */
    @Size(max = 300)
    private String parentId;

}

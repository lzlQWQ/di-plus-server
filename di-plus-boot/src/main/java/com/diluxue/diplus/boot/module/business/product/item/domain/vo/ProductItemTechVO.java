package com.diluxue.diplus.boot.module.business.product.item.domain.vo;

import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemTechUpdateDTO;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import java.math.BigDecimal;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 款号单组技术资料，仅返回通过字段和关联权限的值。 */
@Data
public class ProductItemTechVO {
    /** 分组版本，独立于款号主档。 */
    private Integer version;
    /** 审核锁状态，客户端不可写。 */
    private Boolean approvedFlag;
    /** 保留表单顺序的明细。 */
    private List<Row> rows;

    /** 仅图片字段可见时附带文件预览。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class Row extends ProductItemTechUpdateDTO.Row {
        /** 按可见的长宽高计算的单箱体积（立方米）。 */
        @JsonSerialize(using = ProductItemTechUpdateDTO.DecimalText.class)
        private BigDecimal volume;
        /** 由面积与系数相乘，单位为克。 */
        @JsonSerialize(using = ProductItemTechUpdateDTO.DecimalText.class)
        private BigDecimal fillWeight;
        /** 文件管理预览对象。 */
        private FileVO pictureFile;
        /** 仅纸样原文件可见时提供文件展示信息。 */
        private FileVO paperFileInfo;
    }
}

package com.diluxue.diplus.boot.module.business.product.item.domain.vo;

import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductMaterialDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialItemParts;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.util.List;

/** 已存快照按款号范围读取，按来源字段的实时查看权裁剪。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ProductMaterialVO extends ProductMaterialDTO {
    private Snapshot snapshot;
    /** 由主档读取时按只读授权组装。 */
    private ProductMaterialConfirmationVO confirmation;

    /** 存储选用时的实际文本，字典更名不影响历史款号。 */
    @Data
    public static class Snapshot {
        private Boolean accessory;
        private String code;
        private String name;
        private List<MaterialItemParts.Spec> specs;
        private List<String> colors;
        /** 含税采购价，与采购单位一并复制。 */
        private String purchasePrice;
        private String purchaseUnit;
        private String processUnit;
        private List<String> units;
        private List<String> seasons;
        private String composition;
        private String gramWeight;
        private String fabricWidth;
    }
}

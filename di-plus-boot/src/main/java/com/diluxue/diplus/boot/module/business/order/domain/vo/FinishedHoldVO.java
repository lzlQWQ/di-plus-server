package com.diluxue.diplus.boot.module.business.order.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import lombok.Data;

/**
 * 预留关联和候选投影，批号与仓库同时依赖成品台账权限。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@FieldResource(value = "productionFinishedHold", name = "生产订单成品预留", purpose = FieldResource.Purpose.OUTPUT)
public class FinishedHoldVO {
    /** 预留流水主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;
    /** 订单配码行。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单配码行", editable = false, order = 1)
    private Long lineId;
    /** 库存批次。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品批次", editable = false, order = 2)
    private Long lotId;
    /** 预留件数。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "预留件数", editable = false, order = 3)
    private BigDecimal quantity;
    /** 成品台账实时批号。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "stockFinished", value = "batch")
    private String batch;
    /** 实际存放仓库。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "stockFinished", value = "warehouseName")
    private String warehouseName;
    /** 库存候选的可用量。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "stockFinished", value = "available")
    private BigDecimal available;

    /** 只允许新增预留，数量或来源有误须先释放。 */
    @Data
    @FieldResource(value = "productionFinishedHoldCreate", name = "生产订单成品预留·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 选择配码行。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单配码行", editable = true, order = 1)
        private Boolean lineId;
        /** 选择批次。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品批次", editable = true, order = 2)
        private Boolean lotId;
        /** 填写件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "预留件数", editable = true, order = 3)
        private Boolean quantity;
    }
}

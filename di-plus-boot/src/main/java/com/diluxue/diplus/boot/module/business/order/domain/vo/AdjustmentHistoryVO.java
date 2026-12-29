package com.diluxue.diplus.boot.module.business.order.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

/** 按当前生产订单字段权限重新裁剪历史，不返回操作人主键。 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@FieldResource(value = "fabricPurchase", purpose = FieldResource.Purpose.OUTPUT)
public class AdjustmentHistoryVO {
    /** 轨迹主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;
    /** 当时的明细行号。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "lines")
    private Integer positionNo;
    /** 申请、通过或驳回。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "adjustmentStatus")
    private String operation;
    /** 操作时间。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateTime")
    private LocalDateTime time;
    /** 操作人姓名。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String operatorName;
    /** 原 PO。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "fabricPurchaseLine", value = "po")
    private String oldPo;
    /** 申请 PO。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "fabricPurchaseLine", value = "requestedPo")
    private String newPo;
    /** 原件数。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "fabricPurchaseLine", value = "quantity")
    private BigDecimal oldQuantity;
    /** 申请件数。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "fabricPurchaseLine", value = "requestedQuantity")
    private BigDecimal newQuantity;
    /** 调整前单价，受采购明细价格授权。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "fabricPurchaseLine", value = "price")
    private BigDecimal oldPrice;
    /** 调整后单价，受采购明细价格授权。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "fabricPurchaseLine", value = "price")
    private BigDecimal newPrice;
    /** 申请原因。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "adjustmentReason")
    private String adjustmentReason;
    /** 驳回说明。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "adjustmentReply")
    private String reply;
}

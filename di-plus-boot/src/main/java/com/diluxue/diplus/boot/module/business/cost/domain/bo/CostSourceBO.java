package com.diluxue.diplus.boot.module.business.cost.domain.bo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import java.math.BigDecimal;
import java.util.List;
import lombok.Data;

/**
 * 制单成本归集来源，保留逐笔来源、金额和范围依据。仅供服务复核和留存，不直接作为接口响应。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Data
public class CostSourceBO {
    /** 单据主键，供校验来源范围。 */
    @SerializeAsString
    private Long id;
    /** 外协明细主键，分批入退时独立追溯。 */
    @SerializeAsString
    private Long lineId;
    /** 同时具有单号和成本来源查看权才可输出的单据编号。 */
    private String number;
    /** 单据所属的原始业务入口。 */
    private String kind;
    /** 来源单据版本，重新试算时核验变化。 */
    private Integer version;
    /** 实际收发仓，供复核仓库范围。 */
    @SerializeAsString
    private Long warehouseId;
    /** 单头直接来源主键。 */
    @SerializeAsString
    private Long sourceId;
    /** 外发单原工价审批单。 */
    @SerializeAsString
    private Long rateId;
    /** 已核验归属的直接来源主键。 */
    @SerializeAsString
    private Long originId;
    /** 直接来源单据类型。 */
    private String originKind;
    /** 归属外协加工单主键，费用只按根单计一次。 */
    @SerializeAsString
    private Long rootId;
    /** 归属外协单据类型。 */
    private String rootKind;
    /** 当前外协加工单是否登记了待核销的用料。 */
    private Boolean hasMaterials;
    /** 已审加工单的原始用料，逐个验证是否有核销。 */
    @SerializeElementsAsString
    private List<Long> requiredMaterialIds;
    /** 次品退厂从外协入库开始依次经过的调拨单主键。 */
    @SerializeElementsAsString
    private List<Long> transferIds;
    /** 原库存批次，退料按原批计算。 */
    @SerializeAsString
    private Long lotId;
    /** 原库存批次类型。 */
    private String lotKind;
    /** 内部批次关联的库存或加工入库单主键。 */
    @SerializeAsString
    private Long lotDocumentId;
    /** 内部批次关联的库存或加工入库单类别。 */
    private String lotDocumentKind;
    /** 实际领用物料主键。 */
    @SerializeAsString
    private Long materialId;
    /** 按物料名称查看权裁剪的原料名称。 */
    private String name;
    /** 原料所属面辅料档案入口。 */
    private Boolean accessoryFlag;
    /** 采购单主键，仅采购批次有值。 */
    @SerializeAsString
    private Long purchaseOrderId;
    /** 采购入口，用以校验采购价和汇率字段权限。 */
    private String purchaseKind;
    /** 原币币种，缺汇率时禁止直接按本币核算。 */
    @SerializeAsString
    private Long currencyId;
    /** 原采购单记录的折算汇率。 */
    @JsonSerialize(using = ToStringSerializer.class)
    private BigDecimal exchangeRate;
    /** 原始数量，退料和退货的方向由核算服务判定。 */
    @JsonSerialize(using = ToStringSerializer.class)
    private BigDecimal quantity;
    /** 报工或验收中应剔除的不合格数量。 */
    @JsonSerialize(using = ToStringSerializer.class)
    private BigDecimal rejected;
    /** 已过账的外协实际损耗。 */
    @JsonSerialize(using = ToStringSerializer.class)
    private BigDecimal lossQuantity;
    /** 来源原币单价，缺价保留为空。 */
    @JsonSerialize(using = ToStringSerializer.class)
    private BigDecimal price;
    /** 已审加工单明确登记的其他费用，空值和零分开处理。 */
    @JsonSerialize(using = ToStringSerializer.class)
    private BigDecimal extraFee;
}

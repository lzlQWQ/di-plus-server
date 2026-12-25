package com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseQualityEnum;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseTypeEnum;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 仓库修改资料与专用动作。
 * @author lzl
 */
@Data
@FieldResource(value = "basicWarehouse", purpose = FieldResource.Purpose.UPDATE)
public class BasicWarehouseUpdateDTO {
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private java.util.Map<String, java.util.List<String>> extensions;


    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @Positive
    private Long id;

    /** 并发校验版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @PositiveOrZero
    private Integer version;

    /** 仓库编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotBlank(message = "仓库编码不能为空", groups = FieldAccess.Update.class)
    @Size(max = 255, groups = FieldAccess.Update.class)
    private String code;

    /** 仓库名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotBlank(message = "仓库名称不能为空", groups = FieldAccess.Update.class)
    @Size(max = 160, groups = FieldAccess.Update.class)
    private String name;

    /** 客户。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Positive(groups = FieldAccess.Update.class)
    private Long customerId;

    /** 公司。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Positive(groups = FieldAccess.Update.class)
    private Long companyId;

    /** 所属部门。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Positive(groups = FieldAccess.Update.class)
    private Long departmentId;

    /** 类型，见 {@link WarehouseTypeEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    @Positive(groups = FieldAccess.Update.class)
    @Max(value = 21, groups = FieldAccess.Update.class)
    private Integer type;

    /** 仓库类型，见 {@link WarehouseQualityEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    @Positive(groups = FieldAccess.Update.class)
    @Max(value = 5, groups = FieldAccess.Update.class)
    private Integer warehouseType;

    /** 生产单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Size(max = 50, groups = FieldAccess.Update.class)
    private String produceUnit;

    /** 楼层。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Size(max = 5, groups = FieldAccess.Update.class)
    private String floor;

    /** 重货最大存储层号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @PositiveOrZero(groups = FieldAccess.Update.class)
    private Integer heavyGoodsMaxLayerNo;

    /** 聚水潭主仓编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Size(max = 20, groups = FieldAccess.Update.class)
    private String jstWarehouseMainCode;

    /** 聚水潭分仓编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Size(max = 50, groups = FieldAccess.Update.class)
    private String jstWarehouseCode;

    /** oracleNs仓库id。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Size(max = 50, groups = FieldAccess.Update.class)
    private String oracleNsErpId;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Size(max = 255, groups = FieldAccess.Update.class)
    private String remark;

    /** 调入仓库。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Positive(groups = FieldAccess.Update.class)
    private Long warehouseInId;

    /** 调入库位。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Positive(groups = FieldAccess.Update.class)
    private Long locationInId;

    /** 是否启用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean enabled;

    /** 区分库位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean imsDistinguishStock;

    /** 增加库存。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean isAddStock;

    /** 允许多次入库。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean cardAgainIn;

    /** 负库存。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean isNegative;

    /** 含税。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean includingTax;

    /** 生产订单。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean apsOrder;

    /** 订单物料结案。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean orderMateClose;

    /** 参与成品出入库计算。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean imsInOutCount;

    /** 是否中转仓。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean isTransit;

    /** 是否参与自动调拨运算。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean isAutoAllot;

    /** 销售订单结案仓库。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean imsOrderClose;

    /** 成品库存区分生产订单。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean imsStockDiffOrder;

    /** 有单价金额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean genBillDefaultPrice;

    /** 是否抽库存仓。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean isExtractStock;

    /** 不库存预留。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean notReserveStock;

    /** 库位手输建档。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean isDict;

    /** 空箱解绑库位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean emptyBoxUnbindLocation;

    /** 移动目标上级。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(groups = Move.class)
    @Positive
    private Long targetParentId;

    /** 换序方向。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(groups = Order.class)
    @Pattern(regexp = "UP|DOWN")
    private String direction;

    /** 预期相邻仓库。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(groups = Order.class)
    @Positive
    private Long adjacentId;

    /** 预期相邻仓库版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(groups = Order.class)
    @PositiveOrZero
    private Integer adjacentVersion;

    /** 移动上级时的定位参数。 */
    public interface Move {}

    /** 相邻换序参数。 */
    public interface Order {}
}

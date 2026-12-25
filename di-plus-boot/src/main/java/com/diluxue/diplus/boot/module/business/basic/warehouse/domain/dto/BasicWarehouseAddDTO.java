package com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseQualityEnum;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseTypeEnum;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 仓库新增资料。
 * @author lzl
 */
@Data
@FieldResource(value = "basicWarehouse", purpose = FieldResource.Purpose.CREATE)
public class BasicWarehouseAddDTO {
    /** 随本次创建在相同事务内按动态字段新增权逐项校验。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String,java.util.List<String>> extensions;


    /** 上级仓库。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(requiredOnCreate = true)
    @NotNull
    @Positive
    private Long parentId;

    /** 仓库编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Size(max = 255)
    private String code;

    /** 仓库名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(requiredOnCreate = true)
    @NotBlank(message = "仓库名称不能为空")
    @Size(max = 160)
    private String name;

    /** 客户。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Positive
    private Long customerId;

    /** 公司。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Positive
    private Long companyId;

    /** 所属部门。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Positive
    private Long departmentId;

    /** 类型，见 {@link WarehouseTypeEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Positive
    @Max(value = 21)
    private Integer type;

    /** 仓库类型，见 {@link WarehouseQualityEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Positive
    @Max(value = 5)
    private Integer warehouseType;

    /** 生产单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Size(max = 50)
    private String produceUnit;

    /** 楼层。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Size(max = 5)
    private String floor;

    /** 重货最大存储层号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @PositiveOrZero
    private Integer heavyGoodsMaxLayerNo;

    /** 聚水潭主仓编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Size(max = 20)
    private String jstWarehouseMainCode;

    /** 聚水潭分仓编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Size(max = 50)
    private String jstWarehouseCode;

    /** oracleNs仓库id。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Size(max = 50)
    private String oracleNsErpId;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Size(max = 255)
    private String remark;

    /** 调入仓库。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Positive
    private Long warehouseInId;

    /** 调入库位。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Positive
    private Long locationInId;

    /** 是否启用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private Boolean enabled;

    /** 区分库位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private Boolean imsDistinguishStock;

    /** 增加库存。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private Boolean isAddStock;

    /** 允许多次入库。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private Boolean cardAgainIn;

    /** 负库存。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private Boolean isNegative;

    /** 含税。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private Boolean includingTax;

    /** 生产订单。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private Boolean apsOrder;

    /** 订单物料结案。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private Boolean orderMateClose;

    /** 参与成品出入库计算。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private Boolean imsInOutCount;

    /** 是否中转仓。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private Boolean isTransit;

    /** 是否参与自动调拨运算。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private Boolean isAutoAllot;

    /** 销售订单结案仓库。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private Boolean imsOrderClose;

    /** 成品库存区分生产订单。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private Boolean imsStockDiffOrder;

    /** 有单价金额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private Boolean genBillDefaultPrice;

    /** 是否抽库存仓。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private Boolean isExtractStock;

    /** 不库存预留。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private Boolean notReserveStock;

    /** 库位手输建档。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private Boolean isDict;

    /** 空箱解绑库位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private Boolean emptyBoxUnbindLocation;
}

package com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseQualityEnum;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseTypeEnum;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 仓库可见信息与字段目录。
 * @author lzl
 */
@Data
@FieldResource(value = "basicWarehouse", purpose = FieldResource.Purpose.OUTPUT, name = "仓库档案")
public class BasicWarehouseVO implements UserService.AuditRow {

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long id;

    /** 并发校验版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Integer version;

    /** 固定根节点。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean root;

    /** 直接命中筛选条件。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean matched;

    /** 上级仓库。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上级仓库", editable = true, order = 1)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long parentId;

    /** 同级顺序。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "同级顺序", editable = true, order = 2)
    private Integer sortOrder;

    /** 仓库编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库编码", editable = true, order = 3)
    private String code;

    /** 仓库名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库名称", editable = true, order = 4)
    private String name;

    /** 客户。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户", editable = true, order = 5)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long customerId;

    /** 公司。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "公司", editable = true, order = 6)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long companyId;

    /** 所属部门。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "所属部门", editable = true, order = 7)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long departmentId;

    /** 类型，见 {@link WarehouseTypeEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "类型", editable = true, order = 8)
    private Integer type;

    /** 仓库类型，见 {@link WarehouseQualityEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库类型", editable = true, order = 9)
    private Integer warehouseType;

    /** 生产单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产单位", editable = true, order = 10)
    private String produceUnit;

    /** 楼层。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "楼层", editable = true, order = 11)
    private String floor;

    /** 重货最大存储层号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "重货最大存储层号", editable = true, order = 12)
    private Integer heavyGoodsMaxLayerNo;

    /** 聚水潭主仓编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "聚水潭主仓编号", editable = true, order = 13)
    private String jstWarehouseMainCode;

    /** 聚水潭分仓编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "聚水潭分仓编号", editable = true, order = 14)
    private String jstWarehouseCode;

    /** oracleNs仓库id。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "oracleNs仓库id", editable = true, order = 15)
    private String oracleNsErpId;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 16)
    private String remark;

    /** 调入仓库。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调入仓库", editable = true, order = 17)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long warehouseInId;

    /** 调入库位。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调入库位", editable = true, order = 18)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long locationInId;

    /** 是否启用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否启用", editable = true, order = 19)
    private Boolean enabled;

    /** 区分库位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "区分库位", editable = true, order = 20)
    private Boolean imsDistinguishStock;

    /** 增加库存。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "增加库存", editable = true, order = 21)
    private Boolean isAddStock;

    /** 允许多次入库。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "允许多次入库", editable = true, order = 22)
    private Boolean cardAgainIn;

    /** 负库存。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "负库存", editable = true, order = 23)
    private Boolean isNegative;

    /** 含税。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "含税", editable = true, order = 24)
    private Boolean includingTax;

    /** 生产订单。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产订单", editable = true, order = 25)
    private Boolean apsOrder;

    /** 订单物料结案。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单物料结案", editable = true, order = 26)
    private Boolean orderMateClose;

    /** 参与成品出入库计算。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "参与成品出入库计算", editable = true, order = 27)
    private Boolean imsInOutCount;

    /** 是否中转仓。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否中转仓", editable = true, order = 28)
    private Boolean isTransit;

    /** 是否参与自动调拨运算。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否参与自动调拨运算", editable = true, order = 29)
    private Boolean isAutoAllot;

    /** 销售订单结案仓库。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "销售订单结案仓库", editable = true, order = 30)
    private Boolean imsOrderClose;

    /** 成品库存区分生产订单。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品库存区分生产订单", editable = true, order = 31)
    private Boolean imsStockDiffOrder;

    /** 有单价金额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "有单价金额", editable = true, order = 32)
    private Boolean genBillDefaultPrice;

    /** 是否抽库存仓。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否抽库存仓", editable = true, order = 33)
    private Boolean isExtractStock;

    /** 不库存预留。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "不库存预留", editable = true, order = 34)
    private Boolean notReserveStock;

    /** 库位手输建档。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位手输建档", editable = true, order = 35)
    private Boolean isDict;

    /** 空箱解绑库位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "空箱解绑库位", editable = true, order = 36)
    private Boolean emptyBoxUnbindLocation;

    /** 创建人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 37)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long createBy;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 38)
    private LocalDateTime createTime;

    /** 修改人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改人", editable = false, order = 39)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long updateBy;

    /** 修改时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改时间", editable = false, order = 40)
    private LocalDateTime updateTime;

    /** 创建人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "createBy")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String createByName;

    /** 修改人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "updateBy")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String updateByName;

    /** 系统生成编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "code")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean autoCode;

    /** 上级仓库名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "parentId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String parentName;

    /** 客户编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "customerId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String customerCode;

    /** 客户名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "customerId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String customerName;

    /** 公司名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "companyId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String companyName;

    /** 部门名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "departmentId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String departmentName;

    /** 调入仓库编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "warehouseInId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String warehouseInCode;

    /** 调入仓库名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "warehouseInId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String warehouseInName;

    /** 调入仓库是否启用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "warehouseInId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean warehouseInEnabled;

    /** 调入库位编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "locationInId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String locationInCode;

    /** 调入库位名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "locationInId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String locationInName;

    /** 调入库位是否启用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "locationInId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean locationInEnabled;
}

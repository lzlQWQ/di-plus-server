package com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 仓库持久化记录。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("basic_warehouse")
public class BasicWarehouseEntity extends BaseEntity {

    /** 整树查询的命中标记，导航祖先不作为筛选结果导出。 */
    @TableField(exist = false)
    private transient Boolean headerMatch;

    /** 仓库主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 上级仓库。 */
    @DataChangeLogFieldLabel("上级仓库")
    @SerializeAsString
    private Long parentId;

    /** 同级顺序。 */
    @DataChangeLogFieldLabel("同级顺序")
    private Integer sortOrder;

    /** 仓库编码。 */
    @DataChangeLogFieldLabel("仓库编码")
    private String code;

    /** 系统生成编码。 */
    private Boolean autoCode;

    /** 仓库名称。 */
    @DataChangeLogFieldLabel("仓库名称")
    private String name;

    /** 客户。 */
    @DataChangeLogFieldLabel("客户")
    @SerializeAsString
    private Long customerId;

    /** 公司。 */
    @DataChangeLogFieldLabel("公司")
    @SerializeAsString
    private Long companyId;

    /** 所属部门。 */
    @DataChangeLogFieldLabel("所属部门")
    @SerializeAsString
    private Long departmentId;

    /** 类型。参见 {@link com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseTypeEnum}。 */
    @DataChangeLogFieldLabel("类型")
    private Integer type;

    /** 仓库类型。参见 {@link com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseQualityEnum}。 */
    @DataChangeLogFieldLabel("仓库类型")
    private Integer warehouseType;

    /** 生产单位。 */
    @DataChangeLogFieldLabel("生产单位")
    private String produceUnit;

    /** 楼层。 */
    @DataChangeLogFieldLabel("楼层")
    private String floor;

    /** 重货最大存储层号。 */
    @DataChangeLogFieldLabel("重货最大存储层号")
    private Integer heavyGoodsMaxLayerNo;

    /** 聚水潭主仓编号。 */
    @DataChangeLogFieldLabel("聚水潭主仓编号")
    private String jstWarehouseMainCode;

    /** 聚水潭分仓编号。 */
    @DataChangeLogFieldLabel("聚水潭分仓编号")
    private String jstWarehouseCode;

    /** oracleNs仓库id。 */
    @DataChangeLogFieldLabel("oracleNs仓库id")
    private String oracleNsErpId;

    /** 备注。 */
    @DataChangeLogFieldLabel("备注")
    private String remark;

    /** 调入仓库。 */
    @DataChangeLogFieldLabel("调入仓库")
    @SerializeAsString
    private Long warehouseInId;

    /** 调入库位。 */
    @DataChangeLogFieldLabel("调入库位")
    @SerializeAsString
    private Long locationInId;

    /** 是否启用。 */
    @DataChangeLogFieldLabel("是否启用")
    private Boolean enabled;

    /** 区分库位。 */
    @DataChangeLogFieldLabel("区分库位")
    private Boolean imsDistinguishStock;

    /** 增加库存。 */
    @DataChangeLogFieldLabel("增加库存")
    private Boolean isAddStock;

    /** 允许多次入库。 */
    @DataChangeLogFieldLabel("允许多次入库")
    private Boolean cardAgainIn;

    /** 负库存。 */
    @DataChangeLogFieldLabel("负库存")
    private Boolean isNegative;

    /** 含税。 */
    @DataChangeLogFieldLabel("含税")
    private Boolean includingTax;

    /** 生产订单。 */
    @DataChangeLogFieldLabel("生产订单")
    private Boolean apsOrder;

    /** 订单物料结案。 */
    @DataChangeLogFieldLabel("订单物料结案")
    private Boolean orderMateClose;

    /** 参与成品出入库计算。 */
    @DataChangeLogFieldLabel("参与成品出入库计算")
    private Boolean imsInOutCount;

    /** 是否中转仓。 */
    @DataChangeLogFieldLabel("是否中转仓")
    private Boolean isTransit;

    /** 是否参与自动调拨运算。 */
    @DataChangeLogFieldLabel("是否参与自动调拨运算")
    private Boolean isAutoAllot;

    /** 销售订单结案仓库。 */
    @DataChangeLogFieldLabel("销售订单结案仓库")
    private Boolean imsOrderClose;

    /** 成品库存区分生产订单。 */
    @DataChangeLogFieldLabel("成品库存区分生产订单")
    private Boolean imsStockDiffOrder;

    /** 有单价金额。 */
    @DataChangeLogFieldLabel("有单价金额")
    private Boolean genBillDefaultPrice;

    /** 是否抽库存仓。 */
    @DataChangeLogFieldLabel("是否抽库存仓")
    private Boolean isExtractStock;

    /** 不库存预留。 */
    @DataChangeLogFieldLabel("不库存预留")
    private Boolean notReserveStock;

    /** 库位手输建档。 */
    @DataChangeLogFieldLabel("库位手输建档")
    private Boolean isDict;

    /** 空箱解绑库位。 */
    @DataChangeLogFieldLabel("空箱解绑库位")
    private Boolean emptyBoxUnbindLocation;

    /** 变更时的上级仓库，仅审计查询填充。 */
    @TableField(exist = false)
    private String parentLabel;

    /** 变更时的客户，仅审计查询填充。 */
    @TableField(exist = false)
    private String customerLabel;

    /** 变更时的客户编码，仅审计查询填充。 */
    @TableField(exist = false)
    private String customerCodeLabel;

    /** 变更时的公司，仅审计查询填充。 */
    @TableField(exist = false)
    private String companyLabel;

    /** 变更时的所属部门，仅审计查询填充。 */
    @TableField(exist = false)
    private String departmentLabel;

    /** 变更时的调入仓库，仅审计查询填充。 */
    @TableField(exist = false)
    private String warehouseInLabel;

    /** 变更时的调入库位，仅审计查询填充。 */
    @TableField(exist = false)
    private String locationInLabel;

    /** 并发修改校验版本。 */
    @Version
    private Integer version;

    /** 逻辑删除后不再参与唯一性校验。 */
    @TableLogic
    private Boolean deleted;
}

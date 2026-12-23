package com.diluxue.diplus.boot.module.business.product.size.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 尺码档案持久化实体。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_size")
public class ProductSizeEntity extends BaseEntity {

    /** 主键 ID。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 建档员工所属部门。 */
    @SerializeAsString
    private Long departmentId;

    /** 尺码组 ID。 */
    @SerializeAsString
    private Long groupId;

    /** 尺码编码。 */
    private String code;

    /** 由服务端发号的编码存档后只读。 */
    private Boolean autoCode;

    /** 尺码名称。 */
    private String name;

    /** 客户编码。 */
    private String customerCode;

    /** 客户产品名称。 */
    private String customerProductName;

    /** 尺码别名。 */
    private String aliasName;

    /** 号型。 */
    private String sizeSpec;

    /** 杯型。 */
    private String cupModel;

    /** 型号 1。 */
    @TableField("model_1")
    private String model1;

    /** 型号 2。 */
    @TableField("model_2")
    private String model2;

    /** 型号 3。 */
    @TableField("model_3")
    private String model3;

    /** 型号 4。 */
    @TableField("model_4")
    private String model4;

    /** 排序号。 */
    private Integer sortOrder;

    /** 停用状态。 */
    private Boolean disabledFlag;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /** 删除状态。 */
    @TableLogic
    private Boolean deleted;
}

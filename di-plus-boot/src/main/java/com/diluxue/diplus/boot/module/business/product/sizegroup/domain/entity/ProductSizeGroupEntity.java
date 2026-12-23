package com.diluxue.diplus.boot.module.business.product.sizegroup.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 尺码组持久化实体。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_size_group")
public class ProductSizeGroupEntity extends BaseEntity {

    /** 主键 ID。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 建档员工所属部门。 */
    @SerializeAsString
    private Long departmentId;

    /** 组编码。 */
    private String code;

    /** 由服务端发号的编码存档后只读。 */
    private Boolean autoCode;

    /** 组名称。 */
    private String name;

    /** 尺码组类型。 */
    private Integer groupType;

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

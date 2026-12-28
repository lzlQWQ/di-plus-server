package com.diluxue.diplus.boot.module.business.product.item.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import java.time.LocalDateTime;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 独立保存的技术资料分组版本，空组首次保存前默认版本为零。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_item_tech_version")
public class ProductItemTechVersionEntity extends BaseEntity {
    /** 主键。 */
    @TableId @SerializeAsString
    private Long id;
    /** 所属款号。 */
    @SerializeAsString
    private Long itemId;
    /** 技术资料分组。 */
    private String groupCode;
    /** 包装和费用可独立审核，已审核组禁止修改。 */
    private Boolean approvedFlag;
    /** 审核人，撤审清空。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @SerializeAsString
    private Long approverId;
    /** 审核时间，撤审清空。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime approveTime;
    /** 乐观锁版本。 */
    @Version
    private Integer version;
}

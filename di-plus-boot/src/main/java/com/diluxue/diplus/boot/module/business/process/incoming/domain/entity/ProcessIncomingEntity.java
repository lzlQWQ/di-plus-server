package com.diluxue.diplus.boot.module.business.process.incoming.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 来料加工工序持久化记录。
 * @author DiPlus
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("process_incoming")
public class ProcessIncomingEntity extends BaseEntity {

    /** 工序主键。 */
    @TableId
    private Long id;

    /** 以实际建档人所属部门确定部门记录范围。 */
    private Long departmentId;

    /** 编码。 */
    @DataChangeLogFieldLabel("编码")
    private String code;

    /** 名称。 */
    @DataChangeLogFieldLabel("名称")
    private String name;

    /** 是否可供新来料选用，停用后历史关联按原身份回读。 */
    @DataChangeLogFieldLabel("启用")
    private Boolean enabled;

    /** 备注。 */
    @DataChangeLogFieldLabel("备注")
    private String remark;

    /** 乐观锁版本号。 */
    @Version
    @DataChangeLogFieldLabel("版本号")
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}

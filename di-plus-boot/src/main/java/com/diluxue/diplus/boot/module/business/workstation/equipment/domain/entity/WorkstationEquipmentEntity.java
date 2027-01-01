package com.diluxue.diplus.boot.module.business.workstation.equipment.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.boot.module.business.workstation.equipment.constant.WorkstationEquipmentStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 设备组与机台持久化记录。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("workstation_equipment")
public class WorkstationEquipmentEntity extends BaseEntity {

    /** 目录主键。 */
    @TableId
    private Long id;

    /** 以实际建档人所属部门确定部门记录范围。 */
    private Long departmentId;

    /** 启用状态，采用 {@link WorkstationEquipmentStatus} 的常量名。 */
    @DataChangeLogFieldLabel("启用状态")
    private String status;

    /** 所属设备组的真实主键，仅机台记录使用。 */
    @DataChangeLogFieldLabel("所属设备组")
    private Long parentId;

    /** 编码。 */
    @DataChangeLogFieldLabel("编码")
    private String code;

    /** 编码来源由服务端生成。 */
    @DataChangeLogFieldLabel("自动编码")
    private Boolean autoCode;

    /** 名称。 */
    @DataChangeLogFieldLabel("名称")
    private String name;

    /** 规格型号。 */
    @DataChangeLogFieldLabel("规格型号")
    private String specification;

    /** 工位编号。 */
    @DataChangeLogFieldLabel("工位编号")
    private String stationNo;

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

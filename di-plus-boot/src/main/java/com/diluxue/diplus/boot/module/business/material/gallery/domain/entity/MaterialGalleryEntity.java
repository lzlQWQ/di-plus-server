package com.diluxue.diplus.boot.module.business.material.gallery.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 材质图册持久化记录。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("material_gallery")
public class MaterialGalleryEntity extends BaseEntity {

    /** 档案主键。 */
    @TableId
    private Long id;

    /** 以实际建档人所属部门确定部门记录范围。 */
    private Long departmentId;

    /** 所属分类的真实主键。 */
    @DataChangeLogFieldLabel("所属分类")
    private Long categoryId;

    /** 材质名称。 */
    @DataChangeLogFieldLabel("材质名称")
    private String name;

    /** 本次上传的受保护图片主键。 */
    @DataChangeLogFieldLabel("图片")
    private Long picture;

    /** 备注。 */
    @DataChangeLogFieldLabel("备注")
    private String remark;

    /** 状态。 */
    @DataChangeLogFieldLabel("状态")
    private String status;

    /** 审核人。 */
    @DataChangeLogFieldLabel("审核人")
    private Long approvedBy;

    /** 审核时间。 */
    @DataChangeLogFieldLabel("审核时间")
    private LocalDateTime approvedTime;

    /** 乐观锁版本号。 */
    @Version
    @DataChangeLogFieldLabel("版本号")
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}

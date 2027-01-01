package com.diluxue.diplus.boot.module.business.material.gallery.category.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 材质分类持久化记录。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("material_gallery_category")
public class MaterialGalleryCategoryEntity extends BaseEntity {

    /** 档案主键。 */
    @TableId
    private Long id;

    /** 以实际建档人所属部门确定部门记录范围。 */
    private Long departmentId;

    /** 上级分类的真实主键。 */
    @DataChangeLogFieldLabel("上级分类")
    private Long parentId;

    /** 分类编码。 */
    @DataChangeLogFieldLabel("分类编码")
    private String code;

    /** 分类名称。 */
    @DataChangeLogFieldLabel("分类名称")
    private String name;

    /** 排序。 */
    @DataChangeLogFieldLabel("排序")
    private Integer sortOrder;

    /** 本次上传的受保护图片主键。 */
    @DataChangeLogFieldLabel("图片")
    private Long picture;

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

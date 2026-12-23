package com.diluxue.diplus.boot.module.business.material.category.domain.entity;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 物料分类持久化记录。
 * @author Codex
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "material_category", autoResultMap = true)
public class MaterialCategoryEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 分类编码。 */
    private String code;

    /** 由服务端发号的编码存档后只读。 */
    private Boolean autoCode;

    /** 分类名称。 */
    private String name;

    /** 上级分类。 */
    @SerializeAsString
    private Long parentId;

    /** 物料类型。 */
    @SerializeAsString
    private Long kindId;

    /** 排序号。 */
    private Integer sortOrder;

    /** 免检。 */
    private Boolean inspectionFree;

    /** 保质期（天）。 */
    private Integer shelfLife;

    /** 备注。 */
    private String remark;

    /** 停用。 */
    private Boolean disabledFlag;

    /** 版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}

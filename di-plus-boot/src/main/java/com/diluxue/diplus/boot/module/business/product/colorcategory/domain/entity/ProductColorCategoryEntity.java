package com.diluxue.diplus.boot.module.business.product.colorcategory.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 颜色分类持久化实体。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_color_category")
public class ProductColorCategoryEntity extends BaseEntity {

    /** 主键 ID。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 建档员工所属部门。 */
    @SerializeAsString
    private Long departmentId;

    /** 父分类 ID，根节点为空。 */
    @SerializeAsString
    private Long parentId;

    /** 分类编码。 */
    private String code;

    /** 由服务端发号的编码存档后只读。 */
    private Boolean autoCode;

    /** 分类名称。 */
    private String name;

    /** 分类用途。 */
    private Integer categoryType;

    /** 英文名。 */
    private String nameEn;

    /** 繁体中文名。 */
    private String nameTw;

    /** 越南语名。 */
    private String nameVi;

    /** 日文名。 */
    private String nameJa;

    /** 线色分类标记。 */
    private Boolean threadFlag;

    /** 排序号。 */
    private Integer sortOrder;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /** 删除状态。 */
    @TableLogic
    private Boolean deleted;
}

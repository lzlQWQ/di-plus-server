package com.diluxue.diplus.boot.module.business.product.craft.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 工艺说明分类持久化实体（对应表 {@code product_craft_category}）。
 *
 * <p>采用无虚拟根多级树（顶级 {@code parentId = 0}），编码未删除全局唯一且支持自动发 {@code CF} 码锁码，
 * 名称在同上级未删除分类下唯一。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_craft_category")
public class ProductCraftCategoryEntity extends BaseEntity {

    /** 雪花主键 ID。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 上级分类 ID（0 表示顶级无虚拟根）。 */
    @SerializeAsString
    private Long parentId;

    /** 分类编码（未删除全局唯一）。 */
    private String code;

    /**
     * 是否系统自动编号（0 手工或导入填写，1 系统自动生成）。
     *
     * @see ProductArchiveEnums#FLAG_NO
     * @see ProductArchiveEnums#FLAG_YES
     */
    private Integer autoCode;

    /** 分类名称（同上级未删除唯一）。 */
    private String name;

    /** 同级排序号（非负整数）。 */
    private Integer sortOrder;

    /** 备注（非空列，默认空串）。 */
    private String remark;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除标记（0 有效，1 已删除）。 */
    @TableLogic
    private Integer deleted;
}

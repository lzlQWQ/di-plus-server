package com.diluxue.diplus.boot.module.business.product.sizepart.domain.entity;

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
 * 尺寸部位分类持久化实体（对应表 {@code product_size_part_category}）。
 *
 * <p>无虚拟根多级分类树，支持关联尺码组、基准尺码、明细跳码开关及正背面受保护测量示意图。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_size_part_category")
public class ProductSizePartCategoryEntity extends BaseEntity {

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
     * 是否系统自动编号（0 否、1 是）。
     *
     * @see ProductArchiveEnums#FLAG_NO
     * @see ProductArchiveEnums#FLAG_YES
     */
    private Integer autoCode;

    /** 分类名称（同上级未删除唯一）。 */
    private String name;

    /** 关联尺码组 ID（可空）。 */
    @SerializeAsString
    private Long sizeGroupId;

    /** 基准尺码 ID（可空，须归属所绑尺码组）。 */
    @SerializeAsString
    private Long baseSizeId;

    /**
     * 是否开启明细跳码（0 否、1 是）。
     *
     * @see ProductArchiveEnums#FLAG_NO
     * @see ProductArchiveEnums#FLAG_YES
     */
    private Integer detailSkipFlag;

    /** 正面测量示意图受保护文件 ID（可空）。 */
    @SerializeAsString
    private Long frontImageFileId;

    /** 背面测量示意图受保护文件 ID（可空）。 */
    @SerializeAsString
    private Long backImageFileId;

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

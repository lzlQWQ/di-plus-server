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

import java.math.BigDecimal;

/**
 * 尺寸部位档案持久化实体（对应表 {@code product_size_part}）。
 *
 * <p>按 {@code (category_id, code)} 在分类内未删除记录中唯一；误差与前后跳规则允许负值。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_size_part")
public class ProductSizePartEntity extends BaseEntity {

    /** 雪花主键 ID。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 所属尺寸部位分类 ID。 */
    @SerializeAsString
    private Long categoryId;

    /** 尺寸部位编码（分类内未删除唯一）。 */
    private String code;

    /**
     * 是否系统自动编号（0 否、1 是）。
     *
     * @see ProductArchiveEnums#FLAG_NO
     * @see ProductArchiveEnums#FLAG_YES
     */
    private Integer autoCode;

    /** 尺寸部位名称（必填）。 */
    private String name;

    /** 计量单位（非空列，默认 cm）。 */
    private String unit;

    /** 测量方法（非空列，默认空串）。 */
    private String measureMethod;

    /** 正误差（可空，允许负值，最多 4 位小数）。 */
    private BigDecimal positiveError;

    /** 负误差（可空，允许负值，最多 4 位小数）。 */
    private BigDecimal negativeError;

    /** 误差文本（非空列，默认空串）。 */
    private String errorText;

    /** 允许公差（非空列，默认空串）。 */
    private String permissibleTolerance;

    /** 前跳规则（可空，允许负值，最多 4 位小数）。 */
    private BigDecimal preSkipRule;

    /** 后跳规则（可空，允许负值，最多 4 位小数）。 */
    private BigDecimal nextSkipRule;

    /** 位置备注（非空列，默认空串）。 */
    private String locationRemark;

    /** 测量图受保护文件 ID（可空）。 */
    @SerializeAsString
    private Long measureImageFileId;

    /**
     * 启停状态（0 停用、1 启用，新建默认 1）。
     *
     * @see ProductArchiveEnums.EnableStatus
     */
    private Integer status;

    /** 分类内排序号（非负整数）。 */
    private Integer sortOrder;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除标记（0 有效，1 已删除）。 */
    @TableLogic
    private Integer deleted;
}

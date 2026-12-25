package com.diluxue.diplus.boot.module.business.product.craft.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.json.typehandler.LongJsonListTypeHandler;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 工艺说明持久化实体（对应表 {@code product_craft}）。
 *
 * <p>归属有效工艺说明分类，留空自动发 {@code CR} 编号并永久锁定；图片与附件 ID 列表采用受保护私有目录存储。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "product_craft", autoResultMap = true)
public class ProductCraftEntity extends BaseEntity {

    /** 雪花主键 ID。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 所属工艺说明分类 ID。 */
    @SerializeAsString
    private Long categoryId;

    /** 工艺说明编码（未删除全局唯一）。 */
    private String code;

    /**
     * 是否系统自动编号（0 手工或导入填写，1 系统自动生成）。
     *
     * @see ProductArchiveEnums#FLAG_NO
     * @see ProductArchiveEnums#FLAG_YES
     */
    private Integer autoCode;

    /** 工艺说明名称（必填，不查重）。 */
    private String name;

    /** 工艺描述（多行纯文本，最长 2,000 字符，非空列默认空串）。 */
    private String description;

    /** 受保护工艺图片文件 ID 有序数组。 */
    @SerializeElementsAsString
    @TableField(typeHandler = LongJsonListTypeHandler.class)
    private List<Long> imageFileIds;

    /** 受保护工艺附件文件 ID 有序数组。 */
    @SerializeElementsAsString
    @TableField(typeHandler = LongJsonListTypeHandler.class)
    private List<Long> attachmentFileIds;

    /** 备注（非空列，默认空串）。 */
    private String remark;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除标记（0 有效，1 已删除）。 */
    @TableLogic
    private Integer deleted;
}

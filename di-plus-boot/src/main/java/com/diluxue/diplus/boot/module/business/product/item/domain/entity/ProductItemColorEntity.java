package com.diluxue.diplus.boot.module.business.product.item.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 款色持久化实体。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_item_color")
public class ProductItemColorEntity extends BaseEntity {

    /** 主键 ID。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 款号 ID。 */
    @SerializeAsString
    private Long itemId;

    /** 来源颜色 ID。 */
    @SerializeAsString
    private Long colorId;

    /** 本款色号。 */
    private String code;

    /** 本款色名。 */
    private String name;

    /** 印绣花色号。 */
    private String embroideryColorCode;

    /** 印绣花色名。 */
    private String embroideryColorName;

    /** 英文名。 */
    private String nameEn;

    /** 繁体中文名。 */
    private String nameTw;

    /** 越南语名。 */
    private String nameVi;

    /** 日文名。 */
    private String nameJa;

    /** 客户色号。 */
    private String customerColorCode;

    /** 客户色名。 */
    private String customerColorName;

    /** 内胆色号。 */
    private String liningColorCode;

    /** 内胆色名。 */
    private String liningColorName;

    /** 色图文件 ID。 */
    @SerializeAsString
    private Long imageFileId;

    /** 成衣图文件 ID。 */
    @SerializeAsString
    private Long garmentFileId;

    /** 排序号。 */
    private Integer sortOrder;

    /** 停用状态。 */
    private Boolean disabledFlag;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /** 删除状态。 */
    @TableLogic
    private Boolean deleted;
}

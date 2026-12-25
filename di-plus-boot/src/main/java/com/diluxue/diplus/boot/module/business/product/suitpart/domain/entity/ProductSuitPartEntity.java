package com.diluxue.diplus.boot.module.business.product.suitpart.domain.entity;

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
 * 套装部位档案持久化实体（对应表 {@code product_suit_part}）。
 *
 * <p>单表全企业共享档案，无启停状态，支持留空自动发 {@code SP} 编号并永久锁码，
 * 四语种名称与备注均按原文独立存储，不自动复制中文名称。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_suit_part")
public class ProductSuitPartEntity extends BaseEntity {

    /** 雪花主键 ID。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 套装部位编码（未删除全局唯一，区分大小写）。 */
    private String code;

    /**
     * 是否系统自动编号（0 手工或导入填写，1 系统自动生成；自动编码保存后永久锁定不可修改）。
     *
     * @see ProductArchiveEnums#FLAG_NO
     * @see ProductArchiveEnums#FLAG_YES
     */
    private Integer autoCode;

    /** 套装部位名称（必填，不查重）。 */
    private String name;

    /** 英文名称（非空列，默认空串）。 */
    private String nameEn;

    /** 繁体名称（非空列，默认空串）。 */
    private String nameTw;

    /** 越南名称（非空列，默认空串）。 */
    private String nameVi;

    /** 日本名称（非空列，默认空串）。 */
    private String nameJa;

    /** 备注（非空列，默认空串）。 */
    private String remark;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除标记（0 有效，1 已删除）。 */
    @TableLogic
    private Integer deleted;
}

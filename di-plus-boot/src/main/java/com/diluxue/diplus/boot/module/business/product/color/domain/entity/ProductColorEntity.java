package com.diluxue.diplus.boot.module.business.product.color.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 颜色档案持久化实体。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_color")
public class ProductColorEntity extends BaseEntity {

    /** 主键 ID。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 建档员工所属部门。 */
    @SerializeAsString
    private Long departmentId;

    /** 颜色分类 ID。 */
    @SerializeAsString
    private Long categoryId;

    /** 颜色编码。 */
    private String code;

    /** 由服务端发号的编码存档后只读。 */
    private Boolean autoCode;

    /** 颜色名称。 */
    private String name;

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

    /** 色图文件 ID。 */
    @SerializeAsString
    private Long imageFileId;

    /** 常用色标记。 */
    private Boolean commonFlag;

    /** 排序号。 */
    private Integer sortOrder;

    /** 颜色审核状态。 */
    private Boolean approvedFlag;

    /** 审核人 ID。 */
    @SerializeAsString
    private Long approvedBy;

    /** 审核时间。 */
    private LocalDateTime approvedTime;

    /** 停用状态。 */
    private Boolean disabledFlag;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /** 删除状态。 */
    @TableLogic
    private Boolean deleted;
}

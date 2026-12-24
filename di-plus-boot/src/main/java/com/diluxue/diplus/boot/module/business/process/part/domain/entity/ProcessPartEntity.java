package com.diluxue.diplus.boot.module.business.process.part.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 部位档案持久化实体，映射表 {@code process_part}。
 *
 * <p>4 种固定部位类型（1 裁床、2 工序、3 来料、5 整件）各自独立维护无虚拟根多级树；
 * {@code defaultOperationId} 仅作为部位自身的推荐默认工序属性，绝不反向改写 {@code process_operation_part}。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("process_part")
public class ProcessPartEntity extends BaseEntity {

    /** 部位主键 ID（雪花算法生成）。 */
    @TableId
    @SerializeAsString
    private Long id;

    /**
     * 部位类型（1 裁床部位、2 工序部位、3 来料部位、5 整件部位；编辑不可改）。
     *
     * @see ProcessEnums.PartType
     */
    private Integer partType;

    /** 上级部位 ID（同类型多级树，0 表示顶级）。 */
    @SerializeAsString
    private Long parentId;

    /** 部位编码（留空自动生成 PT 编号，同类型未删除记录唯一）。 */
    private String code;

    /**
     * 是否系统自动编号（0 手工或导入填写，1 系统自动生成）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    private Integer autoCode;

    /** 编码简称（最长 30 字符）。 */
    private String shortCode;

    /** 部位名称（同类型同上级未删除记录唯一）。 */
    private String name;

    /** 英文名称。 */
    private String nameEn;

    /** 繁体名称。 */
    private String nameTw;

    /** 越南名称。 */
    private String nameVi;

    /** 日本名称。 */
    private String nameJa;

    /** 默认工序 ID（仅推荐属性，不反向改写工序关联部位表）。 */
    @SerializeAsString
    private Long defaultOperationId;

    /**
     * 是否为辅料 BOM 默认部位（0 否、1 是；默认 0）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    private Integer isAccessoryBomPart;

    /**
     * 部位标识（1 数码印、2 素片）。
     *
     * @see ProcessEnums.PartIdentification
     */
    private Integer partIdentification;

    /** 同级排序号（升序排列，非负整数）。 */
    private Integer sortOrder;

    /**
     * 启停状态（0 停用、1 启用；默认 1）。
     *
     * @see ProcessEnums.EnableStatus
     */
    private Integer status;

    /** 备注。 */
    private String remark;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除标志（0 有效、1 已删除）。 */
    @TableLogic
    private Integer deleted;
}

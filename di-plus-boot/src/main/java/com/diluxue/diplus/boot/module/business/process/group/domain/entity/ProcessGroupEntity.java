package com.diluxue.diplus.boot.module.business.process.group.domain.entity;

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
 * 工序组档案持久化实体，映射表 {@code process_group}。
 *
 * <p>单表维护，不设启停状态；通过数据库生成列 {@code active_code}/{@code active_name}
 * 保障未删除记录编码与名称全局唯一，通过 {@code @Version} 实现并发乐观锁。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("process_group")
public class ProcessGroupEntity extends BaseEntity {

    /** 工序组主键 ID（雪花算法生成）。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 工序组编码（留空自动生成 PG 编号，未删除记录全局唯一）。 */
    private String code;

    /**
     * 是否系统自动编号（0 手工或导入填写，1 系统自动生成）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    private Integer autoCode;

    /** 工序组名称（未删除记录全局唯一）。 */
    private String name;

    /** 英文名称。 */
    private String nameEn;

    /** 繁体名称。 */
    private String nameTw;

    /** 越南名称。 */
    private String nameVi;

    /** 日本名称。 */
    private String nameJa;

    /**
     * 工序组类型（1 裁剪、2 车缝、3 尾部；不含洗水）。
     *
     * @see ProcessEnums.GroupType
     */
    private Integer type;

    /** 列表展示排序号（升序排列，非负整数）。 */
    private Integer sortOrder;

    /**
     * 是否吊挂（0 否、1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    private Integer isHanging;

    /**
     * 默认工序组默认工序（0 否、1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    private Integer isDefaultGroupDefaultOp;

    /**
     * 物流点（0 模板、1 零部件、2 充绒、3 无线外、4 压标、5 组装）。
     *
     * @see ProcessEnums.LogisticsPoint
     */
    private Integer logisticsPoint;

    /**
     * 是否产量计划车缝价（0 否、1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    private Integer isSewingPrice;

    /** 备注。 */
    private String remark;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除标志（0 有效、1 已删除）。 */
    @TableLogic
    private Integer deleted;
}

package com.diluxue.diplus.boot.module.business.partner.factory.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 加工厂生产线明细持久化实体，映射 {@code partner_factory_line} 表。
 *
 * <p>独立分配雪花主键，按所属加工厂 ID 归属维护；增删生产线明细不反写加工厂基本信息的
 * {@code work_line_qty} 或人数指标。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("partner_factory_line")
public class PartnerFactoryLineEntity extends BaseEntity {

    /** 生产线主键 ID，由全局雪花算法策略生成。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 所属加工厂档案 ID，逻辑关联 {@code partner_factory.id}。 */
    @SerializeAsString
    private Long factoryId;

    /** 生产线展示排序号，可为空。 */
    private Integer sortOrder;

    /** 厂区名称（必填，最多 100 字符）。 */
    private String factoryPremises;

    /** 组别名称（必填，最多 100 字符）。 */
    private String groupName;

    /** 生产线人数（非负整数，可为空）。 */
    private Integer peopleQty;

    /** 默认工时（非负数值，最多 2 位小数）。 */
    private BigDecimal defaultWorkingHours;

    /** 默认天数（非负数值，最多 2 位小数）。 */
    private BigDecimal defaultDays;

    /** 默认出勤率（非负数值，最多 2 位小数）。 */
    private BigDecimal defaultAttendanceRate;

    /** 平均效率（非负数值，最多 2 位小数）。 */
    private BigDecimal averageEfficiency;

    /** 生产线备注（最多 500 字符）。 */
    private String remark;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /**
     * 逻辑删除状态，0 表示有效，1 表示已删除。
     *
     * @see DeletedEnum
     */
    @TableLogic
    private Integer deleted;
}

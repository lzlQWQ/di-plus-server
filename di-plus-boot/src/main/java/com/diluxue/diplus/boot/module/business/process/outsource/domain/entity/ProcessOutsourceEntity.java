package com.diluxue.diplus.boot.module.business.process.outsource.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.json.typehandler.LongJsonListTypeHandler;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.List;

/**
 * 外发工序档案持久化实体，映射 {@code process_outsource} 表。
 *
 * <p>承载 3 种固定加工类型（裁片加工、外发加工、面料加工）下的外发工序主档资料，
 * 关联工序组与关联工序使用结构化 JSON 有序数组存储，乐观锁由 {@link Version} 统一托管。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "process_outsource", autoResultMap = true)
public class ProcessOutsourceEntity extends BaseEntity {

    /** 雪花主键 ID。 */
    @TableId
    @SerializeAsString
    private Long id;

    /**
     * 加工类型编码（2 裁片加工、4 外发加工、6 面料加工；创建后不可变更）。
     *
     * @see ProcessEnums.OutsourceType
     */
    private Integer outsourceType;

    /** 外发工序编码（同加工类型下未删除记录唯一，留空自动生成 OW 编码）。 */
    private String code;

    /**
     * 是否系统自动编号（0 手工填写，1 系统自动生成；自动编码保存后永久锁定）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    private Integer autoCode;

    /** 外发工序名称。 */
    private String name;

    /** 加工厂分类字典项 ID（关联专管字典 {@code partner_factory_type}）。 */
    @SerializeAsString
    private Long factoryTypeId;

    /**
     * 交接点编码（1 裁床、2 裁片加工、3 车缝、4 外发加工、5 尾部、6 面料加工；不含洗水）。
     *
     * @see ProcessEnums.OutsourceSendType
     */
    private Integer sendType;

    /** 工价（非负数值，最多保留 4 位小数）。 */
    private BigDecimal price;

    /**
     * 业务类型编码（1 印花、2 绣花、3 水洗、4 特殊工艺、5 生成生产订单、6 生成面料生产订单）。
     *
     * @see ProcessEnums.OutsourceBusinessType
     */
    private Integer businessType;

    /**
     * 特殊工艺类型编码（1 印花档案、2 绣花档案、3 水洗档案、4 其他加工档案；仅 {@code businessType = 4} 有效）。
     *
     * @see ProcessEnums.SpecialProcessType
     */
    private Integer specialProcessType;

    /** 有序关联工序组主键 ID 列表（持久化为 JSON 非空数组）。 */
    @SerializeElementsAsString
    @TableField(value = "group_ids", typeHandler = LongJsonListTypeHandler.class)
    private List<Long> groupIds;

    /** 有序关联工序主键 ID 列表（持久化为 JSON 非空数组）。 */
    @SerializeElementsAsString
    @TableField(value = "operation_ids", typeHandler = LongJsonListTypeHandler.class)
    private List<Long> operationIds;

    /**
     * 启停状态（0 停用，1 启用；新建默认启用）。
     *
     * @see ProcessEnums.EnableStatus
     */
    private Integer status;

    /**
     * 是否外厂裁剪（0 否，1 是；仅外发加工类型有效）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    private Integer isOutsourceCut;

    /**
     * 是否整件缝制（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    private Integer isWholeSew;

    /**
     * 是否整件外发（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    private Integer isWholeOutsource;

    /**
     * 按二次发卡回收（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    private Integer backBySecondCard;

    /**
     * 是否外协入库（0 否，1 是；新建默认 1）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    private Integer isOutsourcingIn;

    /**
     * 是否扫码入库时过滤（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    private Integer isScanInFilter;

    /**
     * 默认报价单（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    private Integer defaultQuote;

    /**
     * 默认款号报价单（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    private Integer defaultItemQuote;

    /**
     * 默认订单报价单（0 否，1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    private Integer defaultOrderQuote;

    /** 备注。 */
    private String remark;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /**
     * 逻辑删除状态（0 有效，1 已删除）。
     *
     * @see DeletedEnum
     */
    @TableLogic
    private Integer deleted;
}

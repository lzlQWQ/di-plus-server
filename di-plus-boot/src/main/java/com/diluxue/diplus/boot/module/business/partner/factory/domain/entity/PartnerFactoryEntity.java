package com.diluxue.diplus.boot.module.business.partner.factory.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.json.typehandler.LongJsonListTypeHandler;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.factory.constant.PartnerFactoryEnum;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.List;

/**
 * 加工厂扩展资料持久化实体，映射 {@code partner_factory} 表。
 *
 * <p>与 {@code partner_archive} 主表共享同一雪花主键，使用 {@link IdType#INPUT} 显式承接主表主键；
 * 未在首期开放的后置列（外发工序、外发企业、付款公司、送货港口、关联客户）仅保留表结构映射，
 * 编辑时保持数据库原值不被覆盖。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "partner_factory", autoResultMap = true)
public class PartnerFactoryEntity extends BaseEntity {

    /** 往来单位档案主键 ID，与 {@code partner_archive.id} 共用。 */
    @TableId(type = IdType.INPUT)
    @SerializeAsString
    private Long id;

    /**
     * 交接点编码（手工可选 2、4、7、8；历史回显或导入保留 1、3、5）。
     *
     * @see PartnerFactoryEnum.HandoverPoint
     */
    private Integer handoverPoint;

    /** 生产效率（填写时须大于 0 且不超过 2，保留 2 位小数）。 */
    private BigDecimal produceEfficiency;

    /** 排产人数（新档可空，与生产线人数独立维护）。 */
    private Integer scheduleCount;

    /**
     * 是否参与自动排产，0 表示否，1 表示是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    private Integer isAutoAps;

    /** 排产顺序号，新档默认 0。 */
    private Integer apsIdx;

    /** 外发工序 ID 列表（后置模块保留列，JSON 数组非空）。 */
    @SerializeElementsAsString
    @TableField(value = "process_ids", typeHandler = LongJsonListTypeHandler.class)
    private List<Long> processIds;

    /** 开户银行二（加工厂第二组银行名称，与第一组及收款账户独立维护）。 */
    @TableField("bank_name_2")
    private String bankName2;

    /** 税号。 */
    private String taxNumber;

    /** 国家地区手填文本。 */
    private String countryRegion;

    /** 外发企业标识（后置模块保留列）。 */
    private String outTenantId;

    /** 付款公司 ID（后置模块保留列）。 */
    @SerializeAsString
    private Long payCompanyId;

    /** 送货港口 ID（后置模块保留列）。 */
    @SerializeAsString
    private Long deliveryPortId;

    /**
     * 是否生成客户标志，0 表示否，1 表示是（后置模块保留列，新档默认 0）。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    private Integer isGenCustomer;

    /** 关联客户 ID（后置模块保留列）。 */
    @SerializeAsString
    private Long customerId;

    /**
     * 发出超期拒收开关，0 表示否，1 表示是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    private Integer sendRefuse;

    /**
     * 返工超期拒收开关，0 表示否，1 表示是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    private Integer returnRefuse;

    /** 日产量（与人数、生产线数各自独立填写，不相互推算）。 */
    private Integer dailyQty;

    /** 生产单位（保存生产单位字典显示文字）。 */
    private String produceUnit;

    /** CPM 指标（非负数值，最多 4 位小数）。 */
    private BigDecimal cpm;

    /**
     * 外发模式编码，0 表示 CMT，1 表示 FOB。
     *
     * @see PartnerFactoryEnum.OutsourceType
     */
    private Integer outsourceType;

    /**
     * 是否向总部买料，0 表示否，1 表示是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    private Integer isMaterial;

    /** 认证要求文字列表（按首次选择顺序去重保存为 JSON 数组）。 */
    @TableField(value = "certification_require", typeHandler = JacksonTypeHandler.class)
    private List<String> certificationRequire;

    /** 品质情况文字列表（按首次选择顺序去重保存为 JSON 数组）。 */
    @TableField(value = "quality_requirement", typeHandler = JacksonTypeHandler.class)
    private List<String> qualityRequirement;

    /** 基本信息手填生产线数量（与生产线明细表行数独立，不联动回写）。 */
    private Integer workLineQty;

    /** 车工人数。 */
    private Integer latheOperatorQty;

    /** 其他人员数量。 */
    private Integer otherStaffQty;

    /** 总人数。 */
    private Integer totalStaffQty;

    /**
     * 是否集团排产工厂，0 表示否，1 表示是，存量历史可为 {@code null}。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    private Integer isGroupSchedule;

    /**
     * 是否工厂排产，0 表示否，1 表示是，存量历史可为 {@code null}。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    private Integer isFactorySchedule;

    /** 扩展表乐观锁版本号，与主表版本分别校验。 */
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

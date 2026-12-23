package com.diluxue.diplus.boot.module.business.partner.category.domain.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 往来单位分类持久化实体，映射 {@code partner_category} 表。
 *
 * <p>加工厂分类（{@code category_type = 2}）与供应商分类（{@code category_type = 1}）共用同一物理表、
 * 各自维护独立树结构与整树唯一编码；一级分类 {@code parent_id} 为空，与页面虚拟根分离。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("partner_category")
public class PartnerCategoryEntity extends BaseEntity {

    /** 主键 ID，由全局雪花算法策略生成。 */
    @TableId
    @SerializeAsString
    private Long id;

    /**
     * 分类身份类型，1 表示供应商分类，2 表示加工厂分类；建档后不可变更。
     *
     * @see PartnerArchiveEnum
     */
    private Integer categoryType;

    /** 上级分类 ID，一级分类为空。 */
    @SerializeAsString
    private Long parentId;

    /** 分类编码，同一分类身份整树内有效记录唯一，建成后只读。 */
    private String code;

    /** 分类名称。 */
    private String name;

    /** 英文名。 */
    private String nameEn;

    /** 繁体中文名。 */
    private String nameTw;

    /** 越南语名。 */
    private String nameVi;

    /** 日文名。 */
    private String nameJa;

    /** 外部 ERP 系统的分类标识，保留前导零。 */
    private String erpMappingId;

    /** 是否定制。 */
    private Boolean customized;

    /** 行业编码。 */
    private String industryCode;

    /** 备注。 */
    private String remark;

    /** 来源企业标识；非空表示外部企业下发分类，禁止本地维护。 */
    private String sourceTenantId;

    /** 来源分类标识；非空表示外部企业下发分类。 */
    private String sourceId;

    /** 同级排序号，数值越小越靠前。 */
    private Integer sortOrder;

    /** 数据库持久化生成列 {@code IF(deleted = 0, code, NULL)}，只读不写，支撑删后重用编码。 */
    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private String activeCode;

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

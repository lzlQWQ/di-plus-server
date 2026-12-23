package com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity;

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
 * 供应商付款方式明细持久化实体，映射 {@code partner_supplier_pay_type} 表。
 *
 * <p>单行记录一种付款约定，允许同名行，允许 0 个或 1 个默认项；
 * 维护时与父档审核状态及行版本共同校验，非空默认项在同事务回写主档默认付款方式。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("partner_supplier_pay_type")
public class PartnerSupplierPayTypeEntity extends BaseEntity {

    /** 付款方式明细主键 ID，由全局雪花算法生成。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 所属供应商档案 ID，逻辑关联 {@code partner_supplier.id}。 */
    @SerializeAsString
    private Long supplierId;

    /** 明细展示序号，升序排列。 */
    private Integer sortOrder;

    /** 付款方式名称，取自启用中的 {@code partner_pay_type} 字典项名称。 */
    private String name;

    /**
     * 是否默认付款方式标志：0 非默认、1 默认。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    private Integer isDefault;

    /** 手工填写的付款方式备注。 */
    private String remark;

    /** 行级乐观锁版本号。 */
    @Version
    private Integer version;

    /**
     * 逻辑删除状态：0 有效、1 已删除。
     *
     * @see DeletedEnum
     */
    @TableLogic
    private Integer deleted;
}

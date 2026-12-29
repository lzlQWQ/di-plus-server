package com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.entity;

import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 送货地址档案持久化记录。
 * @author Codex
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "basic_delivery_address", autoResultMap = true)
public class BasicDeliveryAddressEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 地址编码。 */
    @DataChangeLogFieldLabel("地址编码")
    private String code;

    /** 地址名称。 */
    @DataChangeLogFieldLabel("地址名称")
    private String name;

    /** 简称。 */
    @DataChangeLogFieldLabel("简称")
    private String shortName;

    /** 送货地址。 */
    @DataChangeLogFieldLabel("送货地址")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String address;

    /** 联系人。 */
    @DataChangeLogFieldLabel("联系人")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String linkName;

    /** 联系电话。 */
    @DataChangeLogFieldLabel("联系电话")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String linkTel;

    /** 传真。 */
    @DataChangeLogFieldLabel("传真")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String fax;

    /** 邮编。 */
    @DataChangeLogFieldLabel("邮编")
    private String postalCode;

    /** 工厂送货地址。 */
    @DataChangeLogFieldLabel("工厂送货地址")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private Boolean factoryDeliveryAddress;

    /** 英文名称。 */
    @DataChangeLogFieldLabel("英文名称")
    private String nameEn;

    /** 英文地址。 */
    @DataChangeLogFieldLabel("英文地址")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String addressEn;

    /** 日文名称。 */
    @DataChangeLogFieldLabel("日文名称")
    private String nameJa;

    /** 日文地址。 */
    @DataChangeLogFieldLabel("日文地址")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String addressJa;

    /** 备注。 */
    @DataChangeLogFieldLabel("备注")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String remark;

    /** 停用状态。 */
    @DataChangeLogFieldLabel("停用状态")
    private Boolean disabledFlag;

    /** 系统生成编码。 */
    private Boolean autoCode;

    /** 公司默认送货地址。 */
    @DataChangeLogFieldLabel("默认送货地址")
    private Boolean defaultFlag;

    /** 版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}

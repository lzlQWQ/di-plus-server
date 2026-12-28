package com.diluxue.diplus.boot.module.business.customer.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 收货地址随客户保存。并发编辑同时核验客户主档版本。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("customer_address")
public class CustomerAddressEntity extends BaseEntity {
    @TableId
    private Long id;
    private Long customerId;
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String address;
    private Boolean preferred;
    private Integer sortOrder;
    @Version
    private Integer version;
    @TableLogic
    private Integer deleted;
}

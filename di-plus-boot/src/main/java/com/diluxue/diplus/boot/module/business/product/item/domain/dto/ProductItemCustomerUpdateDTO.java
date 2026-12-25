package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.HashSet;
import java.util.Set;

/**
 * 款号客户整组保存时的行数据，通过自定义 setter 记录本次请求实际提交的受控列集合。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
public class ProductItemCustomerUpdateDTO implements DetailColumn {
    /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
    @lombok.EqualsAndHashCode.Exclude
    @lombok.ToString.Exclude
    private java.util.Map<String,java.util.List<String>> rowExtensions;


    /** 款号客户关系主键 ID，新增行留空，编辑已有行回传定位。 */
    @Positive
    @SerializeAsString
    private Long id;

    /** 记录本次反序列化实际到达的受控列名称，用于区分省略与显式清空，禁止客户端伪造。 */
    @JsonIgnore
    private final Set<String> submittedFields = new HashSet<>();

    /** 关联客户档案 ID，新增行必填，已有行允许省略且禁止原地改配。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long customerId;

    /** 该客户使用的客户款号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 64)
    private String customerItemCode;

    /** 该客户使用的客户款名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 160)
    private String customerItemName;

    /** 是否为主客户标记。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean primaryFlag;

    /** 行乐观锁版本号，用于并发修改检测。 */
    @PositiveOrZero
    private Integer version;

    /**
     * 设置关联客户 ID 并登记该列已提交。
     *
     * <p>执行流程：步骤一 -> 登记 customerId 出现标记 -> 步骤二 -> 保存目标客户主键。</p>
     *
     * @param customerId 关联客户主键 ID
     */
    public void setCustomerId(Long customerId) {
        // 独立记录字段到达状态，供服务层核验新增必填与禁止已有行原地换绑
        this.submittedFields.add("customerId");
        this.customerId = customerId;
    }

    /**
     * 设置客户款号并登记该列已提交。
     *
     * <p>执行流程：步骤一 -> 登记 customerItemCode 出现标记 -> 步骤二 -> 保存客户款号（含显式 null 清空）。</p>
     *
     * @param customerItemCode 客户款号
     */
    public void setCustomerItemCode(String customerItemCode) {
        // 区分省略保留原值与显式传入 null 清空
        this.submittedFields.add("customerItemCode");
        this.customerItemCode = customerItemCode;
    }

    /**
     * 设置客户款名并登记该列已提交。
     *
     * <p>执行流程：步骤一 -> 登记 customerItemName 出现标记 -> 步骤二 -> 保存客户款名（含显式 null 清空）。</p>
     *
     * @param customerItemName 客户款名
     */
    public void setCustomerItemName(String customerItemName) {
        // 区分省略保留原值与显式传入 null 清空
        this.submittedFields.add("customerItemName");
        this.customerItemName = customerItemName;
    }

    /**
     * 设置主客户标记并登记该列已提交。
     *
     * <p>执行流程：步骤一 -> 登记 primaryFlag 出现标记 -> 步骤二 -> 保存主客户布尔标记。</p>
     *
     * @param primaryFlag 主客户标记
     */
    public void setPrimaryFlag(Boolean primaryFlag) {
        // 独立记录主选标记提交状态，避免无权或未提交时覆盖锁定原值
        this.submittedFields.add("primaryFlag");
        this.primaryFlag = primaryFlag;
    }
}

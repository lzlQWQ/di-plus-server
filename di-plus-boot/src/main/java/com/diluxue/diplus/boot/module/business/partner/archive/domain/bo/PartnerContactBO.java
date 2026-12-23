package com.diluxue.diplus.boot.module.business.partner.archive.domain.bo;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 往来单位档案其他联系人 JSON 结构对象，映射 {@code partner_archive.other_contacts} 数组元素。
 *
 * <p>保留原始位置 {@code slot}（从 1 起），不压缩历史空位；同时在反序列化通过 setter 赋值时
 * 记录实际到达的属性名集合，供合并逻辑区分未提交（保留原值）与显式提交 {@code null}（清空）。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Getter
@NoArgsConstructor
@EqualsAndHashCode
@ToString
public class PartnerContactBO {

    /** 属性名常量：位置槽位号。 */
    public static final String PROP_SLOT = "slot";

    /** 属性名常量：联系人姓名。 */
    public static final String PROP_NAME = "name";

    /** 属性名常量：联系人电话。 */
    public static final String PROP_PHONE = "phone";

    /** 属性名常量：联系人邮箱。 */
    public static final String PROP_EMAIL = "email";

    /** 属性名常量：联系人职务。 */
    public static final String PROP_POSITION = "position";

    /** 属性名常量：联系人备注。 */
    public static final String PROP_REMARK = "remark";

    /** 联系人位置槽位号（正整数，从 1 起，档案内唯一且保留历史空位）。 */
    @DataChangeLogFieldLabel("联系人位置")
    private Integer slot;

    /** 联系人姓名，最多 100 个字符。 */
    @DataChangeLogFieldLabel("联系人姓名")
    private String name;

    /** 联系人电话，最多 64 个字符，审计忽略明文。 */
    @DataChangeLogFieldLabel("联系人电话")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String phone;

    /** 联系人邮箱，最多 255 个字符，审计忽略明文。 */
    @DataChangeLogFieldLabel("联系人邮箱")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String email;

    /** 联系人职务，最多 100 个字符。 */
    @DataChangeLogFieldLabel("联系人职务")
    private String position;

    /** 联系人备注，最多 500 个字符。 */
    @DataChangeLogFieldLabel("联系人备注")
    private String remark;

    /** 记录本次请求反序列化或业务赋值实际触达的属性名集合，不参与数据库 JSON 持久化与值比较。 */
    @JsonIgnore
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private final Set<String> submittedFields = new LinkedHashSet<>();

    /**
     * 设置联系人位置槽位号并登记该属性已提交。
     *
     * <p>执行流程：步骤一 -> 写入槽位号 -> 步骤二 -> 将 slot 记入已提交属性集。</p>
     *
     * @param slot 正整数槽位号
     */
    public void setSlot(Integer slot) {
        this.slot = slot;
        // 登记位置属性已在当前输入中显式出现
        this.submittedFields.add(PROP_SLOT);
    }

    /**
     * 设置联系人姓名并登记该属性已提交。
     *
     * <p>执行流程：步骤一 -> 写入联系人姓名 -> 步骤二 -> 将 name 记入已提交属性集。</p>
     *
     * @param name 联系人姓名，可为 {@code null} 表示显式清空
     */
    public void setName(String name) {
        this.name = name;
        // 登记姓名属性已在当前输入中显式出现
        this.submittedFields.add(PROP_NAME);
    }

    /**
     * 设置联系人电话并登记该属性已提交。
     *
     * <p>执行流程：步骤一 -> 写入联系人电话 -> 步骤二 -> 将 phone 记入已提交属性集。</p>
     *
     * @param phone 联系人电话，可为 {@code null} 表示显式清空
     */
    public void setPhone(String phone) {
        this.phone = phone;
        // 登记电话属性已在当前输入中显式出现
        this.submittedFields.add(PROP_PHONE);
    }

    /**
     * 设置联系人邮箱并登记该属性已提交。
     *
     * <p>执行流程：步骤一 -> 写入联系人邮箱 -> 步骤二 -> 将 email 记入已提交属性集。</p>
     *
     * @param email 联系人邮箱，可为 {@code null} 表示显式清空
     */
    public void setEmail(String email) {
        this.email = email;
        // 登记邮箱属性已在当前输入中显式出现
        this.submittedFields.add(PROP_EMAIL);
    }

    /**
     * 设置联系人职务并登记该属性已提交。
     *
     * <p>执行流程：步骤一 -> 写入联系人职务 -> 步骤二 -> 将 position 记入已提交属性集。</p>
     *
     * @param position 联系人职务，可为 {@code null} 表示显式清空
     */
    public void setPosition(String position) {
        this.position = position;
        // 登记职务属性已在当前输入中显式出现
        this.submittedFields.add(PROP_POSITION);
    }

    /**
     * 设置联系人备注并登记该属性已提交。
     *
     * <p>执行流程：步骤一 -> 写入联系人备注 -> 步骤二 -> 将 remark 记入已提交属性集。</p>
     *
     * @param remark 联系人备注，可为 {@code null} 表示显式清空
     */
    public void setRemark(String remark) {
        this.remark = remark;
        // 登记备注属性已在当前输入中显式出现
        this.submittedFields.add(PROP_REMARK);
    }

    /**
     * 判断指定联系人属性在当前对象中是否曾被显式赋值。
     *
     * <p>执行流程：步骤一 -> 检查已提交属性集合是否包含目标属性名并返回结果。</p>
     *
     * @param property 属性名常量
     * @return 已显式提交返回 {@code true}
     */
    public boolean hasSubmitted(String property) {
        return property != null && submittedFields.contains(property);
    }

    /**
     * 返回当前对象已显式提交的属性名只读集合。
     *
     * <p>执行流程：步骤一 -> 将内部已提交属性集包装为不可变视图返回。</p>
     *
     * @return 只读属性名集合
     */
    public Set<String> submittedFields() {
        return Collections.unmodifiableSet(submittedFields);
    }

    /**
     * 判断当前联系人除槽位号之外的全部业务内容是否均为空。
     *
     * <p>执行流程：步骤一 -> 逐项检查姓名、电话、邮箱、职务与备注是否均为空或纯空白。</p>
     *
     * @return 全部业务字段均为空返回 {@code true}
     */
    @JsonIgnore
    public boolean isContentBlank() {
        return isBlankText(name)
                && isBlankText(phone)
                && isBlankText(email)
                && isBlankText(position)
                && isBlankText(remark);
    }

    /**
     * 复制生成独立的联系人实例，避免合并或脱敏过滤修改共享原对象。
     *
     * <p>执行流程：步骤一 -> 创建新实例并逐项复制 6 个持久化字段 -> 步骤二 -> 返回独立副本。</p>
     *
     * @return 独立的联系人副本
     */
    public PartnerContactBO copy() {
        // 构造不携带旧提交痕迹的新实例，逐项回填 6 个业务字段
        PartnerContactBO clone = new PartnerContactBO();
        clone.slot = this.slot;
        clone.name = this.name;
        clone.phone = this.phone;
        clone.email = this.email;
        clone.position = this.position;
        clone.remark = this.remark;
        return clone;
    }

    /**
     * 判断字符串是否为 null 或仅包含空白字符。
     *
     * <p>执行流程：步骤一 -> 判空或判空白并返回布尔结果。</p>
     *
     * @param value 待检查文本
     * @return 为空或纯空白返回 {@code true}
     */
    private static boolean isBlankText(String value) {
        return value == null || value.isBlank();
    }
}

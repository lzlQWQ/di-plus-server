package com.diluxue.diplus.boot.module.business.basic.deliverycompany.domain.entity;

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
 * 送货公司档案持久化记录。
 * @author Codex
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "basic_delivery_company", autoResultMap = true)
public class BasicDeliveryCompanyEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 公司编码。 */
    @DataChangeLogFieldLabel("公司编码")
    private String code;

    /** 公司名称。 */
    @DataChangeLogFieldLabel("公司名称")
    private String name;

    /** 公司分类。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("公司分类")
    private Long categoryId;

    /** 简称。 */
    @DataChangeLogFieldLabel("简称")
    private String shortName;

    /** 联系人。 */
    @DataChangeLogFieldLabel("联系人")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String linkName;

    /** 联系电话。 */
    @DataChangeLogFieldLabel("联系电话")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String linkTel;

    /** 公司地址。 */
    @DataChangeLogFieldLabel("公司地址")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String address;

    /** 英文名称。 */
    @DataChangeLogFieldLabel("英文名称")
    private String nameEn;

    /** 英文地址。 */
    @DataChangeLogFieldLabel("英文地址")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String addressEn;

    /** 商业识别号（BIM）。 */
    @DataChangeLogFieldLabel("商业识别号（BIM）")
    private String bim;

    /** 税号（TIN）。 */
    @DataChangeLogFieldLabel("税号（TIN）")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String tin;

    /** 公司印章。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("公司印章")
    private Long sealFileId;

    /** 备注。 */
    @DataChangeLogFieldLabel("备注")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String remark;

    /** 停用状态。 */
    @DataChangeLogFieldLabel("停用状态")
    private Boolean disabledFlag;

    /** 系统生成编码。 */
    private Boolean autoCode;

    /** 版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}

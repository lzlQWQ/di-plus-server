package com.diluxue.diplus.boot.module.business.partner.bank.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 往来单位银行目录持久化实体，映射 {@code partner_bank} 表。
 *
 * <p>加工厂与供应商收款账户共用银行目录，代码与行号按文本原样保存并保留前导零。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("partner_bank")
public class PartnerBankEntity extends BaseEntity {

    /** 主键 ID，由全局雪花算法策略生成。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 开户银行名称，必填且最多 160 个字符。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String bankName;

    /** 银行代码，可空，按文本保留前导零，最多 50 个字符。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String bankCode;

    /** 开户行行号，可空，按文本保留前导零，最多 50 个字符。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String bankNumber;

    /** 乐观锁版本号，由 MyBatis-Plus 乐观锁拦截器自动校验并递增。 */
    @Version
    private Integer version;

    /**
     * 逻辑删除状态，0 表示有效，1 表示已删除。
     *
     * @see DeletedEnum
     */
    @TableLogic
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer deleted;
}

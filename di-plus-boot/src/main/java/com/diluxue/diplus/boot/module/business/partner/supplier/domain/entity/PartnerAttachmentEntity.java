package com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.supplier.constant.PartnerSupplierEnum;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 往来单位附件持久化实体，映射 {@code partner_attachment} 表。
 *
 * <p>本期仅开放供应商档案附件列表，强制限定 {@code supplierId} 非空、{@code fileType = 2}，
 * 且 {@code agreementId} 与 {@code changeId} 恒为 {@code null}。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("partner_attachment")
public class PartnerAttachmentEntity extends BaseEntity {

    /** 附件明细主键 ID，由全局雪花算法生成。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 所属供应商档案 ID，本期必填且与协议/变更归属互斥。 */
    @SerializeAsString
    private Long supplierId;

    /** 所属框架协议 ID（后置模块保留列，本期恒为 {@code null}）。 */
    @SerializeAsString
    private Long agreementId;

    /** 所属账户变更单 ID（后置模块保留列，本期恒为 {@code null}）。 */
    @SerializeAsString
    private Long changeId;

    /** 附件登记名称，可与原始文件名不同。 */
    private String name;

    /** 关联公共文件表主键 ID，逻辑关联 {@code file.id}。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long fileId;

    /**
     * 附件类别编码，本期供应商附件列表固定为 2。
     *
     * @see PartnerSupplierEnum#ATTACHMENT_FILE_TYPE_FILE
     */
    private Integer fileType;

    /** 列表展示序号，升序排列。 */
    private Integer sortOrder;

    /**
     * 图片竖向展示标志：0 否、1 是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    private Integer isErect;

    /** 上传人用户 ID。 */
    @SerializeAsString
    private Long uploadBy;

    /** 上传时间。 */
    private LocalDateTime uploadTime;

    /** 跨企业同步来源附件行标识。 */
    private String sourceId;

    /** 附件备注。 */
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

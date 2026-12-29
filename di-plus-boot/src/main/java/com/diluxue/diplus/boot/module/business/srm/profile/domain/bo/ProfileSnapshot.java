package com.diluxue.diplus.boot.module.business.srm.profile.domain.bo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;
import java.math.BigDecimal;
import java.util.List;

/**
 * 审批基线快照，不含任何收款资料或临时签名。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
public class ProfileSnapshot {
    /** 往来单位。 */
    @SerializeAsString
    private Long archiveId;
    /** 档案类型。 */
    private Integer archiveType;
    /** 主档版本。 */
    private Integer archiveVersion;
    /** 业务版本。 */
    private Integer version;
    /** 编码。 */
    private String code;
    /** 名称。 */
    private String name;
    /** 简称。 */
    private String shortName;
    /** 邮箱。 */
    private String email;
    /** 联系人。 */
    private String contactName;
    /** 联系电话。 */
    private String contactPhone;
    /** 联系地址。 */
    private String address;
    /** 信用代码。 */
    private String creditCode;
    /** 微信。 */
    private String wechat;
    /** 备注。 */
    private String remark;
    /** 启停状态。 */
    private Integer status;
    /** 供货类型。 */
    private String supplyType;
    /** 加工类型。 */
    private String processType;
    /** 加工工艺。 */
    private String processCraft;
    /** 开票能力。 */
    private String invoiceAbility;
    /** 票种。 */
    private String invoiceKind;
    /** 票面税率。 */
    private BigDecimal invoiceRate;
    /** 实收税点。 */
    private BigDecimal actualRate;
    /** 联系网址。 */
    private String website;
    /** 营业执照。 */
    @SerializeAsString
    private Long licenseFileId;
    /** 可开票确认截图。 */
    @SerializeAsString
    private Long invoiceFileId;
    /** 开发说明。 */
    private String development;
    /** 来源流程。 */
    private String sourceProcess;
    /** 外部标识。 */
    private String externalId;
    /** 企业税号。 */
    private String enterpriseTaxNumber;
    /** 引入人。 */
    @SerializeAsString
    private Long introducerId;
    /** 默认维护人。 */
    @SerializeAsString
    private Long ownerId;
    /** 供货分类。 */
    @SerializeElementsAsString
    private List<Long> categoryIds;
    /** 主要分类。 */
    @SerializeAsString
    private Long primaryCategoryId;
    /** 供货分类路径。 */
    private List<String> categoryPaths;
    /** 主要分类路径。 */
    private String primaryCategoryPath;
    /** 受影响组合数。 */
    private Integer relationCount;
    /** 是否清退。 */
    private Boolean exited;
    /** 是否准入。 */
    private Boolean admitted;
    /** 08 在发起时锁定的全机构供应链总监主键，内部流转专用，不进入任何资料 VO。 */
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<Long> supplyDirectors;
    /** 多人会签的剩余处理人，随申请版本在锁内更新，不接受客户端输入。 */
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<Long> pendingSupplyDirectors;
}

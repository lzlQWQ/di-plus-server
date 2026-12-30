package com.diluxue.diplus.boot.module.business.srm.profile.domain.vo;

import com.diluxue.diplus.boot.module.business.partner.supplier.constant.ExternalSupplierMode;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import lombok.Data;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 准入档案及快照，原档字段按真实身份逐项裁剪。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@FieldResource(value = "srmProfile", name = "供方准入档案", purpose = FieldResource.Purpose.OUTPUT)
public class ProfileVO implements PageDesignService.Row {
    /** 准入资料创建人姓名。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 53)
    private String createByName;
    /** 准入资料更新人姓名。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 54)
    private String updateByName;
    /** 近五年授权范围内应付未结原单数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "未结应付单数", editable = false, order = 50)
    private Integer openPayableCount;
    /** 授权范围内在途已审采购单数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "在途采购单数", editable = false, order = 51)
    private Integer transitCount;
    /** 正在审批的组合申请数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "在审组合申请数", editable = false, order = 52)
    private Integer pendingChangeCount;
    /** 档案主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;
    /** 往来单位。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long archiveId;
    /** 档案类型。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "档案类型", editable = false, order = 3)
    private Integer archiveType;
    /** 主档版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer archiveVersion;
    /** 管理端当前档案不可变更的提示，不向历史快照或开放平台回填。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String changeRestriction;
    /** 管理端按原档审核锁判断是否需先撤审，未授权时不透露审核结果。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String supplyTypeRestriction;
    /** 业务版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;
    /** 编码。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String code;
    /** 名称。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String name;
    /** 简称。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String shortName;
    /** 邮箱。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String email;
    /** 联系人。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String contactName;
    /** 联系电话。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String contactPhone;
    /** 联系地址。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String address;
    /** 信用代码。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String creditCode;
    /** 微信。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String wechat;
    /** 备注。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;
    /** 启停状态。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer status;

    /** 标识外部接入的供方。资料修改依原档和准入权限，核准范围另按状态查看权返回。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean externalManaged;

    /** 外部接入状态，见 {@link ExternalSupplierMode}。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String externalMode;
    /** 供货类型。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供货类型", editable = true, order = 17)
    private String supplyType;
    /** 加工类型。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工类型", editable = true, order = 18)
    private String processType;
    /** 加工工艺。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工工艺", editable = true, order = 19)
    private String processCraft;
    /** 开票能力。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开票能力", editable = true, order = 20)
    private String invoiceAbility;
    /** 票种。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "票种", editable = true, order = 21)
    private String invoiceKind;
    /** 票面税率。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "票面税率", editable = true, order = 22)
    private BigDecimal invoiceRate;
    /** 实收税点。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实收税点", editable = true, order = 23)
    private BigDecimal actualRate;
    /** 联系网址。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系网址", editable = true, order = 24)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String website;
    /** 营业执照。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "营业执照", editable = true, order = 25)
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long licenseFileId;
    /** 可开票确认截图。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可开票确认截图", editable = true, order = 26)
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long invoiceFileId;
    /** 开发说明。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发说明", editable = true, order = 27)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String development;
    /** 来源流程。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源流程", editable = true, order = 28)
    private String sourceProcess;
    /** 外部标识。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外部标识", editable = true, order = 29)
    private String externalId;
    /** 企业税号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "企业税号", editable = true, order = 30)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String enterpriseTaxNumber;
    /** 引入人。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "引入人", editable = true, order = 31)
    @SerializeAsString
    private Long introducerId;
    /** 默认维护人。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "默认维护人", editable = true, order = 32)
    @SerializeAsString
    private Long ownerId;
    /** 供货分类。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供货分类", editable = true, order = 33)
    @SerializeElementsAsString
    private List<Long> categoryIds;
    /** 仅供资料变更使用的分类主键与组合版本，保留已解除的分类以识别恢复。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryIds")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<Long, Integer> categoryVersions;
    /** 主要分类。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主要分类", editable = true, order = 34)
    @SerializeAsString
    private Long primaryCategoryId;
    /** 供货分类路径。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryIds")
    private List<String> categoryPaths;
    /** 主要分类路径。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "primaryCategoryId")
    private String primaryCategoryPath;
    /** 受影响组合数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "受影响组合数", editable = false, order = 37)
    private Integer relationCount;
    /** 是否清退。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否清退", editable = false, order = 38)
    private Boolean exited;
    /** 是否准入。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否准入", editable = false, order = 39)
    private Boolean admitted;
    /** 引入人姓名。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "introducerId")
    private String introducerName;
    /** 维护人姓名。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "ownerId")
    private String ownerName;
    /** 营业执照。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "licenseFileId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private FileVO licenseFile;
    /** 开票凭据。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "invoiceFileId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private FileVO invoiceFile;
    /** 创建时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 44)
    private LocalDateTime createTime;
    /** 更新时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 45)
    private LocalDateTime updateTime;
    /** 档案动态字段。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> extensions;
    /** 新增独立授权，禁止以编辑权代替。 */
    @FieldResource(value = "srmProfileCreate", name = "供方准入档案·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class CreateFields {
        /** 仅控制新建填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供货类型", editable = true, order = 17)
        private Boolean supplyType;
        /** 仅控制新建填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工类型", editable = true, order = 18)
        private Boolean processType;
        /** 仅控制新建填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工工艺", editable = true, order = 19)
        private Boolean processCraft;
        /** 仅控制新建填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开票能力", editable = true, order = 20)
        private Boolean invoiceAbility;
        /** 仅控制新建填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "票种", editable = true, order = 21)
        private Boolean invoiceKind;
        /** 仅控制新建填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "票面税率", editable = true, order = 22)
        private Boolean invoiceRate;
        /** 仅控制新建填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实收税点", editable = true, order = 23)
        private Boolean actualRate;
        /** 仅控制新建填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系网址", editable = true, order = 24)
        private Boolean website;
        /** 仅控制新建填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "营业执照", editable = true, order = 25)
        private Boolean licenseFileId;
        /** 仅控制新建填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可开票确认截图", editable = true, order = 26)
        private Boolean invoiceFileId;
        /** 仅控制新建填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发说明", editable = true, order = 27)
        private Boolean development;
        /** 仅控制新建填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源流程", editable = true, order = 28)
        private Boolean sourceProcess;
        /** 仅控制新建填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外部标识", editable = true, order = 29)
        private Boolean externalId;
        /** 仅控制新建填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "企业税号", editable = true, order = 30)
        private Boolean enterpriseTaxNumber;
        /** 仅控制新建填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "引入人", editable = true, order = 31)
        private Boolean introducerId;
        /** 仅控制新建填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "默认维护人", editable = true, order = 32)
        private Boolean ownerId;
        /** 仅控制新建填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供货分类", editable = true, order = 33)
        private Boolean categoryIds;
        /** 仅控制新建填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主要分类", editable = true, order = 34)
        private Boolean primaryCategoryId;
    }
}

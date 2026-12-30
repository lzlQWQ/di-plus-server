package com.diluxue.diplus.boot.module.business.partner.factory.domain.vo;

import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerBasicReferences;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.bo.PartnerContactBO;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.factory.constant.PartnerFactoryEnum;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 加工厂档案展示视图对象（列表与详情共用），统一定义 {@code partnerFactory} 字段权限目录。
 *
 * <p>仅开放首期有真实来源的加工厂主档与扩展字段，未开放的后置模块保留列不在此模型定义或暴露；
 * 其他联系人按 6 个细粒度字段标识注册，实际数组输出由 {@code otherContactSlot} 权限与服务层逐项裁剪共同保护。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = PartnerFactoryEnum.RESOURCE_FACTORY, name = "加工厂档案", purpose = FieldResource.Purpose.OUTPUT)
public class PartnerFactoryVO implements UserService.AuditRow, PartnerBasicReferences.View {

    /** 加工厂档案主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 列表及管理端详情按权限返回当前准入状态。未获准入查看权时不披露。 */
    @Schema(description = "供方是否已准入")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfile")
    private Boolean admitted;

    /** 详情仅返回已授权字段的可办性，不附带关联记录。 */
    @Schema(description = "详情能否直接修改加工厂编码，绑定客户时仍需校验客户编码授权")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private Boolean codeWritable;

    /** 关联客户不可见时仍按实际权限判定改名能力。 */
    @Schema(description = "详情能否修改加工厂名称，绑定客户时仍需校验客户名称授权")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private Boolean nameWritable;

    /** 档案主表乐观锁版本号。 */
    @Schema(description = "主表乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 加工厂扩展表乐观锁版本号。 */
    @Schema(description = "扩展表乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer extensionVersion;

    /**
     * 往来单位身份类型编码（固定为 2 加工厂，系统只读）。
     *
     * @see PartnerArchiveEnum
     */
    @Schema(description = "档案身份类型：2加工厂")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "档案类型", editable = false, order = 1)
    private Integer archiveType;

    /** 加工厂编码（留空新建时自动生成 PF 编号，手工编码允许修改）。 */
    @Schema(description = "编码")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编码", editable = true, order = 2)
    private String code;

    /** 外部编码。 */
    @Schema(description = "外部编码")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外部编码", editable = true, order = 3)
    private String externalCode;

    /** 加工厂名称（同加工厂身份内唯一）。 */
    @Schema(description = "名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 4)
    private String name;

    /** 加工厂简称。 */
    @Schema(description = "简称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "简称", editable = true, order = 5)
    private String shortName;

    /** 加工类型有序 ID 列表（按首次选择顺序升序）。 */
    @Schema(description = "加工类型 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工类型", editable = true, order = 6)
    private List<Long> typeIds;

    /** 加工类型有序名称列表（与 {@code typeIds} 共用字段权限）。 */
    @Schema(description = "加工类型名称列表")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "typeIds")
    private List<String> typeNames;

    /** 加工厂多选分类有序 ID 列表（按首次选择顺序升序）。 */
    @Schema(description = "加工厂分类 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工厂分类", editable = true, order = 7)
    private List<Long> categoryIds;

    /** 加工厂分类有序名称列表（与 {@code categoryIds} 共用字段权限）。 */
    @Schema(description = "加工厂分类名称列表")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryIds")
    private List<String> categoryNames;

    /** 档案邮箱地址（与主联系人邮箱独立维护）。 */
    @Schema(description = "邮箱地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "邮箱地址", editable = true, order = 8)
    private String email;

    /** 主联系人姓名。 */
    @Schema(description = "主联系人姓名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主联系人姓名", editable = true, order = 9)
    private String contactName;

    /** 主联系人电话。 */
    @Schema(description = "主联系人电话")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主联系人电话", editable = true, order = 10)
    private String contactPhone;

    /** 主联系人邮箱。 */
    @Schema(description = "主联系人邮箱")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主联系人邮箱", editable = true, order = 11)
    private String contactEmail;

    /** 主联系人职务。 */
    @Schema(description = "主联系人职务")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主联系人职务", editable = true, order = 12)
    private String contactPosition;

    /** 主联系人备注。 */
    @Schema(description = "主联系人备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主联系人备注", editable = true, order = 13)
    private String contactRemark;

    /** 其他联系人有序列表（按槽位查看权整体省略，子属性由服务层逐项裁剪）。 */
    @Schema(description = "其他联系人列表")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = PartnerArchiveService.FIELD_OTHER_CONTACT_SLOT)
    private List<PartnerContactBO> otherContacts;

    /** 权限目录定义锚点：其他联系人位置（不参与 JSON 序列化输出）。 */
    @JsonIgnore
    @Schema(hidden = true)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他联系人位置", editable = true, order = 14)
    private Integer otherContactSlot;

    /** 权限目录定义锚点：其他联系人姓名（不参与 JSON 序列化输出）。 */
    @JsonIgnore
    @Schema(hidden = true)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他联系人姓名", editable = true, order = 15)
    private String otherContactName;

    /** 权限目录定义锚点：其他联系人电话（不参与 JSON 序列化输出）。 */
    @JsonIgnore
    @Schema(hidden = true)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他联系人电话", editable = true, order = 16)
    private String otherContactPhone;

    /** 权限目录定义锚点：其他联系人邮箱（不参与 JSON 序列化输出）。 */
    @JsonIgnore
    @Schema(hidden = true)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他联系人邮箱", editable = true, order = 17)
    private String otherContactEmail;

    /** 权限目录定义锚点：其他联系人职务（不参与 JSON 序列化输出）。 */
    @JsonIgnore
    @Schema(hidden = true)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他联系人职务", editable = true, order = 18)
    private String otherContactPosition;

    /** 权限目录定义锚点：其他联系人备注（不参与 JSON 序列化输出）。 */
    @JsonIgnore
    @Schema(hidden = true)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他联系人备注", editable = true, order = 19)
    private String otherContactRemark;

    /** 联系地址。 */
    @Schema(description = "联系地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系地址", editable = true, order = 20)
    private String address;

    /** 其他地址。 */
    @Schema(description = "其他地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他地址", editable = true, order = 21)
    private String otherAddress;

    /** 手填国家地区文本。 */
    @Schema(description = "国家地区")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "国家地区", editable = true, order = 22)
    private String countryRegion;

    /** 微信号。 */
    @Schema(description = "微信")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "微信", editable = true, order = 23)
    private String wechat;

    /** QQ 号。 */
    @Schema(description = "QQ")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "QQ", editable = true, order = 24)
    private String qq;

    /** 统一社会信用代码。 */
    @Schema(description = "信用代码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "信用代码", editable = true, order = 25)
    private String creditCode;

    /** 传真号码。 */
    @Schema(description = "传真")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "传真", editable = true, order = 26)
    private String fax;

    /** 档案登记收款人（与收款账户表的收款方独立）。 */
    @Schema(description = "档案收款人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "档案收款人", editable = true, order = 27)
    private String payee;

    /** 档案默认付款方式字典项 ID。 */
    @Schema(description = "付款方式字典项 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款方式", editable = true, order = 28)
    private Long payTypeId;

    /** 付款方式显示名称（匹配字典展示名称或未匹配字典的历史原名，与 {@code payTypeId} 共用字段权限）。 */
    @Schema(description = "付款方式名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "payTypeId")
    private String payTypeName;

    /** 折扣率百分数（13 表示 13%）。 */
    @Schema(description = "折扣率（%）")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "折扣率", editable = true, order = 29)
    private BigDecimal discountRate;

    /** 开户银行（第一组）。 */
    @Schema(description = "开户银行")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开户银行", editable = true, order = 30)
    private String bankName1;

    /** 银行账号（第一组）。 */
    @Schema(description = "银行账号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "银行账号", editable = true, order = 31)
    private String bankAccount1;

    /** 开户银行 2（第二组）。 */
    @Schema(description = "开户银行2")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开户银行2", editable = true, order = 32)
    private String bankName2;

    /** 银行账号 2（第二组）。 */
    @Schema(description = "银行账号2")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "银行账号2", editable = true, order = 33)
    private String bankAccount2;

    /** 支付宝账号。 */
    @Schema(description = "支付宝账号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "支付宝账号", editable = true, order = 34)
    private String alipayAccount;

    /** 税号。 */
    @Schema(description = "税号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "税号", editable = true, order = 35)
    private String taxNumber;

    /** 发票类型字典项 ID。 */
    @Schema(description = "发票类型字典项 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发票类型", editable = true, order = 36)
    private Long invoiceTypeId;

    /** 发票类型名称（与 {@code invoiceTypeId} 共用字段权限）。 */
    @Schema(description = "发票类型名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "invoiceTypeId")
    private String invoiceTypeName;

    /** 票点百分数（13 表示 13%）。 */
    @Schema(description = "票点（%）")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "票点", editable = true, order = 37)
    private BigDecimal invoiceTax;

    /** 税率百分数（13 表示 13%）。 */
    @Schema(description = "税率（%）")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "税率", editable = true, order = 38)
    private BigDecimal taxRate;

    /**
     * 是否开票，0 表示否，1 表示是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "是否开票：0否、1是")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否开票", editable = true, order = 39)
    private Integer isInvoice;

    /** 增值税登记号。 */
    @Schema(description = "增值税登记号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "增值税登记号", editable = true, order = 40)
    private String vatRegNumber;

    /** 贸易条件。 */
    @Schema(description = "贸易条件")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "贸易条件", editable = true, order = 41)
    private String trade;

    /** 纳税类型。 */
    @Schema(description = "纳税类型")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纳税类型", editable = true, order = 42)
    private String payTaxType;

    /**
     * 交接点编码（手工可选 2/4/7/8，历史回显 1/3/5）。
     *
     * @see PartnerFactoryEnum.HandoverPoint
     */
    @Schema(description = "交接点")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交接点", editable = true, order = 43)
    private Integer handoverPoint;

    /** 生产效率（大于 0 且不超过 2）。 */
    @Schema(description = "生产效率")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产效率", editable = true, order = 44)
    private BigDecimal produceEfficiency;

    /** 排产人数（新档可空）。 */
    @Schema(description = "排产人数")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排产人数", editable = true, order = 45)
    private Integer scheduleCount;

    /** 排产顺序（新档默认 0）。 */
    @Schema(description = "排产顺序")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排产顺序", editable = true, order = 46)
    private Integer apsIdx;

    /**
     * 是否参与自动排产，0 表示否，1 表示是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "参与自动排产：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "参与自动排产", editable = true, order = 47)
    private Integer isAutoAps;

    /**
     * 发出超期拒收，0 表示否，1 表示是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "发出超期拒收：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发出超期拒收", editable = true, order = 48)
    private Integer sendRefuse;

    /**
     * 返工超期拒收，0 表示否，1 表示是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "返工超期拒收：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "返工超期拒收", editable = true, order = 49)
    private Integer returnRefuse;

    /**
     * 是否集团排产工厂，0 表示否，1 表示是，存量历史可为 {@code null}。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "集团排产：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "集团排产", editable = true, order = 50)
    private Integer isGroupSchedule;

    /**
     * 是否工厂排产，0 表示否，1 表示是，存量历史可为 {@code null}。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "工厂排产：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工厂排产", editable = true, order = 51)
    private Integer isFactorySchedule;

    /** 日产量。 */
    @Schema(description = "日产量")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日产量", editable = true, order = 52)
    private Integer dailyQty;

    /** 生产单位（字典显示文字）。 */
    @Schema(description = "生产单位")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产单位", editable = true, order = 53)
    private String produceUnit;

    /** CPM 指标。 */
    @Schema(description = "CPM")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "CPM", editable = true, order = 54)
    private BigDecimal cpm;

    /**
     * 外发模式，0 表示 CMT，1 表示 FOB。
     *
     * @see PartnerFactoryEnum.OutsourceType
     */
    @Schema(description = "外发模式：0 CMT、1 FOB")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外发模式", editable = true, order = 55)
    private Integer outsourceType;

    /**
     * 是否向总部买料，0 表示否，1 表示是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "是否向总部买料：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否向总部买料", editable = true, order = 56)
    private Integer isMaterial;

    /** 认证要求文字列表。 */
    @Schema(description = "认证要求")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "认证要求", editable = true, order = 57)
    private List<String> certificationRequire;

    /** 品质情况文字列表。 */
    @Schema(description = "品质情况")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "品质情况", editable = true, order = 58)
    private List<String> qualityRequirement;

    /** 手填生产线数量。 */
    @Schema(description = "生产线数量")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产线数量", editable = true, order = 59)
    private Integer workLineQty;

    /** 车工人数。 */
    @Schema(description = "车工人数")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "车工人数", editable = true, order = 60)
    private Integer latheOperatorQty;

    /** 其他人员数量。 */
    @Schema(description = "其他人员数量")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他人员数量", editable = true, order = 61)
    private Integer otherStaffQty;

    /** 总人数。 */
    @Schema(description = "总人数")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "总人数", editable = true, order = 62)
    private Integer totalStaffQty;

    /** PC 端角色 ID 列表（仅登记档案角色关联，不直接给员工授权）。 */
    @Schema(description = "PC 角色 ID 列表")
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PC角色", editable = true, order = 63)
    private List<Long> pcRoleIds;

    /** PC 端角色名称列表（与 {@code pcRoleIds} 共用字段权限）。 */
    @Schema(description = "PC 角色名称列表")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "pcRoleIds")
    private List<String> pcRoleNames;

    /** 基本图片一文件 ID。 */
    @Schema(description = "图片一文件 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片一", editable = true, order = 64)
    private Long imageFileId1;

    /** 基本图片一文件预览信息（与 {@code imageFileId1} 共用字段权限）。 */
    @Schema(description = "图片一预览文件")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "imageFileId1")
    private FileVO imageFile1;

    /** 基本图片二文件 ID。 */
    @Schema(description = "图片二文件 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片二", editable = true, order = 65)
    private Long imageFileId2;

    /** 基本图片二文件预览信息（与 {@code imageFileId2} 共用字段权限）。 */
    @Schema(description = "图片二预览文件")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "imageFileId2")
    private FileVO imageFile2;

    /** 基本图片三文件 ID。 */
    @Schema(description = "图片三文件 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片三", editable = true, order = 66)
    private Long imageFileId3;

    /** 基本图片三文件预览信息（与 {@code imageFileId3} 共用字段权限）。 */
    @Schema(description = "图片三预览文件")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "imageFileId3")
    private FileVO imageFile3;

    /** 备用字段 1（支持列表快捷修改）。 */
    @Schema(description = "备用字段1")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备用字段1", editable = true, order = 67)
    private String extendStr1;

    /** 备用字段 2。 */
    @Schema(description = "备用字段2")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备用字段2", editable = true, order = 68)
    private String extendStr2;

    /** 备用字段 3。 */
    @Schema(description = "备用字段3")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备用字段3", editable = true, order = 69)
    private String extendStr3;

    /** 备注。 */
    @Schema(description = "备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 70)
    private String remark;

    /**
     * 启停状态，0 表示停用，1 表示启用（仅通过专用启停端点变更，需同时具备启停操作权与状态修改权）。
     *
     * @see PartnerArchiveEnum#STATUS_DISABLED
     * @see PartnerArchiveEnum#STATUS_ENABLED
     */
    @Schema(description = "启停状态：0停用、1启用")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = true, order = 71)
    private Integer status;

    /** 来源企业标识（系统只读）。 */
    @Schema(description = "来源企业标识")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源企业", editable = false, order = 72)
    private String sourceTenantId;

    /** 来源档案标识（系统只读）。 */
    @Schema(description = "来源档案标识")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源档案ID", editable = false, order = 73)
    private String sourceId;

    /** 创建人用户 ID（系统只读）。 */
    @Schema(description = "创建人 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 74)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Long createBy;

    /** 创建人姓名（按所属业务审计字段授权）。 */
    @Schema(description = "创建人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间（系统只读）。 */
    @Schema(description = "创建时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 75)
    private LocalDateTime createTime;

    /** 更新人用户 ID（系统只读）。 */
    @Schema(description = "更新人 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 76)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Long updateBy;

    /** 更新人姓名（按所属业务审计字段授权）。 */
    @Schema(description = "更新人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间（系统只读）。 */
    @Schema(description = "更新时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 77)
    private LocalDateTime updateTime;

    /**
     * 是否生成客户标志，0 表示否，1 表示是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "是否生成客户：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否生成客户", editable = true, order = 78)
    private Integer isGenCustomer;

    /** 关联客户主键 ID（系统只读；无客户查询权限时省略）。 */
    @Schema(description = "关联客户 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关联客户", editable = false, order = 79)
    private Long customerId;

    /** 关联客户编码（跨资源复用 {@code customer.code} 查看权，服务层另校 {@code customer:archive:query}）。 */
    @Schema(description = "关联客户编码")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = CustomerStatusEnum.RESOURCE_CUSTOMER, value = "code")
    private String customerCode;

    /** 关联客户名称（跨资源复用 {@code customer.name} 查看权，服务层另校 {@code customer:archive:query}）。 */
    @Schema(description = "关联客户名称")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = CustomerStatusEnum.RESOURCE_CUSTOMER, value = "name")
    private String customerName;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "countryRegion")
    @SerializeAsString
    private Long countryId;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 121)
    @SerializeAsString
    private Long currencyId;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "汇率", editable = true, order = 122)
    private BigDecimal exchangeRate;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "接单公司", editable = true, order = 123)
    @SerializeElementsAsString
    private List<Long> orderCompanyIds;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "countryRegion")
    private String countryName;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "currencyId")
    private String currencyName;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "orderCompanyIds")
    private String orderCompanyNames;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款公司", editable = true, order = 124)
    @SerializeAsString
    private Long payCompanyId;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "payCompanyId")
    private String payCompanyName;

    /** 关联外发工序有序 ID 列表（按首次选择顺序排列；无外发工序查询权时省略）。 */
    @Schema(description = "外发工序 ID 列表")
    @SerializeElementsAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外发工序", editable = true, order = 125)
    private List<Long> processIds;

    /** 关联外发工序有序名称列表（跨资源复用 {@code processOutsource.name} 查看权，停用项附带停用标注）。 */
    @Schema(description = "外发工序名称列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, value = "name")
    private List<String> processNames;

    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合同条款", editable = true, order = 126)
    private Long covenantId;

    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "covenantId")
    private String covenantName;

    /** 关联生产节点有序 ID 列表（仅返回当前用户在节点数据范围内可见的有效节点；无权查看时省略）。 */
    @Schema(description = "生产节点 ID 列表")
    @SerializeElementsAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产节点", editable = true, order = 127)
    private List<Long> nodeIds;

    /** 关联生产节点有序名称列表（与 {@code nodeIds} 一一对应，服务层另验 {@code aps:node:query}、节点数据范围与 {@code apsNode.name} 查看权）。 */
    @Schema(description = "生产节点名称列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nodeIds")
    private List<String> nodeNames;

    @FieldResource(value = "partnerFactoryCreate", name = "加工厂档案·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class CreateFields {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合同条款", editable = true, order = 1)
        private Boolean covenantId;
    }
}

package com.diluxue.diplus.boot.module.business.srm.bid.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.boot.module.business.srm.bid.constant.SrmBidEnum;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 内部询价 · 工艺需求行返回字段。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmBid", name = "内部询价", purpose = FieldResource.Purpose.OUTPUT)
public class SrmBidLineVO implements DetailColumn {
    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;
    /** 工艺类型。见 {@link SrmBidEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺类型", editable = false, order = 18)
    private String kind;
    /** 规范供货分类。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规范供货分类", editable = false, order = 19)
    private Long categoryId;
    /** 报价或需求数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报价或需求数量", editable = false, order = 20)
    private BigDecimal quantity;
    /** 计量单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计量单位", editable = false, order = 21)
    private String unitName;
    /** 绣花部位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "绣花部位", editable = false, order = 22)
    private String part;
    /** 针数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "针数", editable = false, order = 23)
    private Integer stitches;
    /** 绣花图稿。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "绣花图稿", editable = false, order = 24)
    private Long artworkId;
    /** 规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 25)
    private String spec;
    /** 材质。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "材质", editable = false, order = 26)
    private String material;
    /** 模具。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "模具", editable = false, order = 27)
    private String mold;
    /** 压条宽度。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "压条宽度", editable = false, order = 28)
    private BigDecimal width;
    /** 压条工艺。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "压条工艺", editable = false, order = 29)
    private String technique;
    /** 轮次。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "轮次", editable = false, order = 30)
    private Integer roundNo;
    /** 报价截止时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "deadline")
    private LocalDateTime deadline;
    /** 单据状态（行）。见 {@link SrmBidEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, value = "lineStatus", name = "需求行状态", editable = false, order = 31)
    private String lineStatus;
    /** 已核准报价。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已核准报价", editable = false, order = 32)
    private Long awardId;
    /** 审批负责人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审批负责人", editable = false, order = 33)
    private Long approverId;
    /** 待审申请。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "待审申请", editable = false, order = 34)
    private Long pendingId;
    /** 采购价草稿。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购价草稿", editable = false, order = 35)
    private Long pricingId;
    /** 外协加工单。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外协加工单", editable = true, order = 36)
    private Long cooperationId;
    /** 中标档案是否可关联外协单，沿用外协单字段，未授权时不返回供方身份判断。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "cooperationId")
    private Boolean canLinkCooperation;
    /** 经办人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private Long createBy;
    /** 经办人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;
    /** 经办时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createTime")
    private LocalDateTime createTime;
    /** 分类名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryId")
    private String categoryName;
    /** 图稿文件。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "artworkId")
    private FileVO artwork;
    /** 同口径最低总价报价。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "同口径最低总价报价", editable = false, order = 37)
    private Long lowestQuoteId;
    /** 明细扩展值。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> rowExtensions;
}

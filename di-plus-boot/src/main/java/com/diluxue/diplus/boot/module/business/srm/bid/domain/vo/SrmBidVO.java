package com.diluxue.diplus.boot.module.business.srm.bid.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.srm.bid.constant.SrmBidEnum;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 内部询价 · 询价需求返回字段。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmBid", name = "内部询价", purpose = FieldResource.Purpose.OUTPUT)
public class SrmBidVO implements PageDesignService.Row {
    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;
    /** 询价单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "询价单号", editable = false, order = 1)
    private String bidNo;
    /** 样单。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样单", editable = false, order = 2)
    private Long sampleId;
    /** 设计师。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "设计师", editable = false, order = 3)
    private Long designerId;
    /** 组别。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "组别", editable = false, order = 4)
    private String teamName;
    /** 工序序号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序序号", editable = false, order = 5)
    private String processNo;
    /** 需求说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "需求说明", editable = false, order = 6)
    private String description;
    /** 是否需样。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否需样", editable = false, order = 7)
    private Boolean needSample;
    /** 需样日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "需样日期", editable = false, order = 8)
    private LocalDate sampleDate;
    /** 报价截止时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报价截止时间", editable = true, order = 9)
    private LocalDateTime deadline;
    /** 单据状态。见 {@link SrmBidEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单据状态", editable = false, order = 10)
    private String status;
    /** 并发版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;
    /** 经办人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "经办人", editable = false, order = 11)
    private Long createBy;
    /** 经办人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;
    /** 经办时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "经办时间", editable = false, order = 12)
    private LocalDateTime createTime;
    /** 样单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sampleId")
    private String sampleNo;
    /** 款号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sampleId")
    private String styleCode;
    /** 款名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sampleId")
    private String styleName;
    /** 设计师姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "designerId")
    private String designerName;
    /** 六小时内到期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "六小时内到期", editable = false, order = 13)
    private Boolean urgent;
    /** 扩展值。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;
    /** 需求明细。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "需求明细", editable = false, order = 14)
    private List<SrmBidLineVO> lines;
    /** 分配明细。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分配明细", editable = true, order = 15)
    private List<SrmBidAssignmentVO> assignments;
    /** 报价明细。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报价明细", editable = false, order = 16)
    private List<SrmBidQuoteVO> quotes;
    /** 操作记录。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "操作记录", editable = true, order = 17)
    private List<SrmBidEventVO> events;

    /** 审批时可在显式确认前提下一并创建采购价草稿。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审批联动转草稿", editable = false, order = 70)
    private Boolean autoDraft;

    /** 需求和报价的新增授权与后续动作分离。 */
    @FieldResource(value = "srmBidCreate", name = "内部询价·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 样单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样单", editable = true, order = 1)
        private Boolean sampleId;
        /** 设计师。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "设计师", editable = true, order = 2)
        private Boolean designerId;
        /** 组别。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "组别", editable = true, order = 3)
        private Boolean teamName;
        /** 工序序号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序序号", editable = true, order = 4)
        private Boolean processNo;
        /** 需求说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "需求说明", editable = true, order = 5)
        private Boolean description;
        /** 是否需样。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否需样", editable = true, order = 6)
        private Boolean needSample;
        /** 需样日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "需样日期", editable = true, order = 7)
        private Boolean sampleDate;
        /** 报价截止时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报价截止时间", editable = true, order = 8)
        private Boolean deadline;
        /** 需求明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "需求明细", editable = true, order = 9)
        private Boolean lines;
        /** 工艺类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺类型", editable = true, order = 10)
        private Boolean kind;
        /** 规范供货分类。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规范供货分类", editable = true, order = 11)
        private Boolean categoryId;
        /** 报价或需求数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报价或需求数量", editable = true, order = 12)
        private Boolean quantity;
        /** 计量单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计量单位", editable = true, order = 13)
        private Boolean unitName;
        /** 绣花部位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "绣花部位", editable = true, order = 14)
        private Boolean part;
        /** 针数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "针数", editable = true, order = 15)
        private Boolean stitches;
        /** 绣花图稿。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "绣花图稿", editable = true, order = 16)
        private Boolean artworkId;
        /** 规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = true, order = 17)
        private Boolean spec;
        /** 材质。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "材质", editable = true, order = 18)
        private Boolean material;
        /** 模具。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "模具", editable = true, order = 19)
        private Boolean mold;
        /** 压条宽度。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "压条宽度", editable = true, order = 20)
        private Boolean width;
        /** 压条工艺。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "压条工艺", editable = true, order = 21)
        private Boolean technique;
        /** 报价单价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报价单价", editable = true, order = 22)
        private Boolean price;
        /** 币种。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 23)
        private Boolean currencyId;
        /** 单价含税。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价含税", editable = true, order = 24)
        private Boolean taxIncluded;
        /** 税费。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "税费", editable = true, order = 25)
        private Boolean taxFee;
        /** 开模费。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开模费", editable = true, order = 26)
        private Boolean moldFee;
        /** 开模费计入本批。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开模费计入本批", editable = true, order = 27)
        private Boolean allocated;
        /** 预计出样日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "预计出样日期", editable = true, order = 28)
        private Boolean deliveryDate;
        /** 报价凭证。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报价凭证", editable = true, order = 29)
        private Boolean proofId;
        /** 本轮质量说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本轮质量说明", editable = true, order = 32)
        private Boolean qualityNote;
        /** 报价备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报价备注", editable = true, order = 30)
        private Boolean remark;
        /** 报价明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报价明细", editable = true, order = 31)
        private Boolean quotes;
    }
}

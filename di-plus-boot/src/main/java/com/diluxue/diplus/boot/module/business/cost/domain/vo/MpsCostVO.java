package com.diluxue.diplus.boot.module.business.cost.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 制单成本核算。来源与成本字段均授权后才返回，操作日志不写入成本内容。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "mpsCost", name = "制单成本核算", purpose = FieldResource.Purpose.OUTPUT)
public class MpsCostVO implements PageDesignService.Row {
    /** 扩展备注继承制单范围，动态列由统一服务按当前查看权裁剪。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private ReportNotes.Value note;

    /** 制单主键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    /** 制单并发版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 成本修订号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer revision;

    /** 当前可操作。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean canOperate;

    /** 试算校验标记。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String fingerprint;

    /** 制单动态值。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String,List<String>> extensions;

    /** 制单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单号", editable = false, order = 1)
    private String number;

    /** 开单日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开单日期", editable = false, order = 2)
    private LocalDate date;

    /** 制单件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单件数", editable = false, order = 3)
    private String totalQuantity;

    /** 已确认。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已确认", editable = false, order = 4)
    private Boolean confirmed;

    /** 核算状态的子类，未确认时区分结案归集与撤销。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty("confirmed")
    private Boolean collected;

    /** 操作人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "操作人", editable = false, order = 5)
    private String operatorName;

    /** 操作时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "操作时间", editable = false, order = 6)
    private LocalDateTime operationTime;

    /** 面料金额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面料金额", editable = false, order = 7)
    private String fabricAmount;

    /** 辅料金额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "辅料金额", editable = false, order = 8)
    private String accessoryAmount;

    /** 报工费用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报工费用", editable = false, order = 9)
    private String laborAmount;

    /** 外协费用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外协费用", editable = false, order = 10)
    private String cooperationAmount;

    /** 其他费用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他费用", editable = false, order = 11)
    private String otherAmount;

    /** 总成本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "总成本", editable = false, order = 12)
    private String totalAmount;

    /** 单件成本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单件成本", editable = false, order = 13)
    private String unitCost;

    /** 来源变化。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源变化", editable = false, order = 14)
    private Boolean changed;

    /** 试算提示。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "试算提示", editable = false, order = 15)
    private List<String> issues;

    /** 费用明细。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "费用明细", editable = false, order = 16)
    private List<MpsCostLineVO> lines;
}

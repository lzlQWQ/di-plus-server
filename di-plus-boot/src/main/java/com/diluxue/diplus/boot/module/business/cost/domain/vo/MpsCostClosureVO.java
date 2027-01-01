package com.diluxue.diplus.boot.module.business.cost.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

/**
 * 归集预览和不可变的历史记录。来源沿用分摊单和制造项目原字段授权。
 * @author DiPlus
 * @since 2027/01/01
 */
@Data
@FieldResource(value = "mpsCostClosure", name = "制单成本归集", purpose = FieldResource.Purpose.OUTPUT)
public class MpsCostClosureVO {
    /** 生产制单主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long id;
    /** 当前制单版本，仅可操作预览提供。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer version;
    /** 原已确认核算修订。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer revision;
    /** 同版末次归集序号，初次采集前为零。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer seq;
    /** 仅可操作预览返回的并发校验值。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String fingerprint;
    /** 制单号。 */
    @FieldProperty(resource = "mpsCost", value = "number")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String number;
    /** 原确认件数。 */
    @FieldProperty(resource = "mpsCost", value = "totalQuantity")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String totalQuantity;
    /** 原确认总成本。 */
    @FieldProperty(resource = "mpsCost", value = "totalAmount")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String baseAmount;
    /** 归集状态。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "归集状态", editable = false, order = 1)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String state;
    /** 已审分摊额。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已审分摊额", editable = false, order = 2)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String allocated;
    /** 归集后总成本。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "归集后总成本", editable = false, order = 3)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String totalAmount;
    /** 归集后单价。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "归集后单价", editable = false, order = 4)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String unitCost;
    /** 分摊依据。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分摊依据", editable = false, order = 5)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<Source> sources;
    /** 结案说明。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "结案说明", editable = true, order = 6)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String reason;
    /** 办理时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "办理时间", editable = false, order = 7)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime operationTime;
    /** 本次预览与上次采集依据是否一致。 */
    @FieldProperty("state")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean current;

    /** 仅展示本制单一行，单号、日期、状态和分得金额保留采集时的业务值。 */
    @Data
    @FieldResource(value = "costShare", purpose = FieldResource.Purpose.OUTPUT)
    public static class Source {
        /** 分摊单号。 */
        @FieldProperty("number")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String number;
        /** 归属日期。 */
        @FieldProperty("date")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String date;
        /** 采集时分摊状态。 */
        @FieldProperty("status")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String status;
        /** 本制单分得金额。 */
        @FieldProperty(resource = "costShareProject", value = "allocated")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String allocated;
    }
}

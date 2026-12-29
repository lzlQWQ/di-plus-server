package com.diluxue.diplus.boot.module.business.product.pattern.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.entity.ProductPatternEntity.Line;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 按字段授权返回工艺库，行同时受分组权限控制。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "productCraftBank", name = "工艺库", purpose = FieldResource.Purpose.OUTPUT)
public class ProductCraftBankVO implements UserService.AuditRow, PageDesignService.Row {
    /** 变更摘要不包含业务原值。 */
    public record History(LocalDateTime time, String action) {}
    /** 记录键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long id;
    /** 版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer version;
    /** 动态列。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
    /** 名称。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 1)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String name;
    /** 分类。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类", editable = true, order = 2)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String category;
    /** 说明。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "说明", editable = true, order = 3)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;
    /** 工艺动作。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺动作", editable = true, order = 4)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<Line> actions;
    /** 工序序号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序序号", editable = true, order = 5)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonIgnore
    private Boolean sequence;
    /** 工艺节点。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺节点", editable = true, order = 6)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonIgnore
    private Boolean node;
    /** 审核状态随已授权的动作行返回，不接受直接改写。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "节点组审核状态", editable = false, order = 35)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonIgnore
    private Boolean nodeApproved;
    /** 工序说明。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序说明", editable = true, order = 7)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonIgnore
    private Boolean operation;
    /** 动作。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "动作", editable = true, order = 8)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonIgnore
    private Boolean motion;
    /** 动作频次。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "动作频次", editable = true, order = 9)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonIgnore
    private Boolean frequency;
    /** 单次秒数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单次秒数", editable = true, order = 10)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonIgnore
    private Boolean seconds;
    /** 基准费率。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "基准费率", editable = true, order = 11)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonIgnore
    private Boolean rate;
    /** 费率单位。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "费率单位", editable = true, order = 12)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonIgnore
    private Boolean rateUnit;
    /** 单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 13)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String number;
    /** 审核状态。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核状态", editable = false, order = 14)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean approved;
    /** 标准工时（秒）。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "标准工时（秒）", editable = false, order = 15)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal totalSeconds;
    /** 工价合计。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工价合计", editable = false, order = 16)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal totalPrice;
    /** 创建人。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 17)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long createBy;
    /** 更新人。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 18)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long updateBy;
    /** 创建时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 19)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime createTime;
    /** 更新时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 20)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime updateTime;
    /** 动作标准秒数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "动作标准秒数", editable = false, order = 21)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonIgnore
    private Boolean standardSeconds;
    /** 动作工价。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "动作工价", editable = false, order = 22)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonIgnore
    private Boolean price;
    /** 创建人。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String createByName;
    /** 更新人。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String updateByName;

    /** 新增填写权和修改权独立。 */
    @FieldResource(value = "productCraftBankCreate", name = "工艺库·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 1)
        private Boolean name;
        /** 分类。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类", editable = true, order = 2)
        private Boolean category;
        /** 说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "说明", editable = true, order = 3)
        private Boolean remark;
        /** 工艺动作。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺动作", editable = true, order = 4)
        private Boolean actions;
        /** 工序序号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序序号", editable = true, order = 5)
        private Boolean sequence;
        /** 工艺节点。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺节点", editable = true, order = 6)
        private Boolean node;
        /** 工序说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序说明", editable = true, order = 7)
        private Boolean operation;
        /** 动作。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "动作", editable = true, order = 8)
        private Boolean motion;
        /** 动作频次。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "动作频次", editable = true, order = 9)
        private Boolean frequency;
        /** 单次秒数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单次秒数", editable = true, order = 10)
        private Boolean seconds;
        /** 基准费率。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "基准费率", editable = true, order = 11)
        private Boolean rate;
        /** 费率单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "费率单位", editable = true, order = 12)
        private Boolean rateUnit;
    }
}

package com.diluxue.diplus.boot.module.business.material.pricing.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Data;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;

/** 报价分项独立裁剪，归属由业务主键核验。 */
@Data
@FieldResource(value = "materialPricingPart", name = "采购报价分项", purpose = FieldResource.Purpose.OUTPUT)
public class MaterialPricingPartVO implements DetailColumn {
    /** 分项主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;
    /** 当前操作主体获准查看的动态列。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> rowExtensions;
    /** 类别。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "类别", editable = true, order = 1)
    private String kind;
    /** 纱线编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纱线编码", editable = true, order = 2)
    private String code;
    /** 纱线名称或项目。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纱线名称或项目", editable = true, order = 3)
    private String name;
    /** 外发工序。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外发工序", editable = true, order = 4)
    private Long processId;
    /** 加工厂。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工厂", editable = true, order = 5)
    private Long factoryId;
    /** 用纱量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用纱量", editable = true, order = 6)
    private BigDecimal quantity;
    /** 分项单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分项单价", editable = true, order = 7)
    private BigDecimal price;
    /** 材料费。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "材料费", editable = true, order = 8)
    private BigDecimal materialCost;
    /** 损耗率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "损耗率（%）", editable = true, order = 9)
    private BigDecimal lossRate;
    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
    private String remark;
    /** 外发工序代码与名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "processId")
    private String processName;
    /** 加工厂代码与名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "factoryId")
    private String factoryName;
    /** 受计算输入权限共同限制的参考金额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分项金额", editable = false, order = 11)
    private BigDecimal amount;

    /** 新增分项授权独立于存量修改。 */
    @Data
    @FieldResource(value = "materialPricingPartCreate", name = "采购报价分项·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 类别。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "类别", editable = true, order = 1)
        private Boolean kind;
        /** 纱线编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纱线编码", editable = true, order = 2)
        private Boolean code;
        /** 纱线名称或项目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纱线名称或项目", editable = true, order = 3)
        private Boolean name;
        /** 外发工序。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外发工序", editable = true, order = 4)
        private Boolean processId;
        /** 加工厂。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工厂", editable = true, order = 5)
        private Boolean factoryId;
        /** 用纱量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用纱量", editable = true, order = 6)
        private Boolean quantity;
        /** 分项单价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分项单价", editable = true, order = 7)
        private Boolean price;
        /** 材料费。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "材料费", editable = true, order = 8)
        private Boolean materialCost;
        /** 损耗率（%）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "损耗率（%）", editable = true, order = 9)
        private Boolean lossRate;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
        private Boolean remark;
    }
}

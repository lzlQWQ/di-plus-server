package com.diluxue.diplus.boot.module.business.material.process.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessInput;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessOwner;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessSource;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessStatus;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 面料工序档案、加工用料及工艺详情。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@FieldResource(value = "materialProcess", name = "面料加工工序", purpose = FieldResource.Purpose.OUTPUT)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MaterialProcessVO implements PageDesignService.Row, UserService.ApprovedRow {
    /** 工序档案主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;
    /** 原工序档案版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;
    /** 当前原档版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer ownerVersion;
    /** 原档类型，取值见 {@link MaterialProcessOwner}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原档类型", editable = false, order = 1)
    private String ownerKind;
    /** 原档。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原档", editable = false, order = 2)
    private Long ownerId;
    /** 原档的授权编码和名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "ownerId")
    private String ownerLabel;
    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 3)
    private String remark;
    /** 工序档案号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序档案号", editable = false, order = 5)
    private String number;
    /** 工序状态，取值见 {@link MaterialProcessStatus}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序状态", editable = false, order = 6)
    private String status;
    /** 审核人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核人", editable = false, order = 7)
    private Long approvedBy;
    /** 审核人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "approvedBy")
    private String approvedByName;
    /** 审核时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核时间", editable = false, order = 8)
    private LocalDateTime approvedTime;
    /** 创建人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 9)
    private Long createBy;
    /** 创建人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "createBy")
    private String createByName;
    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 10)
    private LocalDateTime createTime;
    /** 更新人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 11)
    private Long updateBy;
    /** 更新人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "updateBy")
    private String updateByName;
    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 12)
    private LocalDateTime updateTime;
    /** 按发布版本提交的主档扩展。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
    /** 加工工序。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工工序", editable = true, order = 20)
    private List<Step> steps;
    /** 加工用料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工用料", editable = true, order = 21)
    private List<Line> materials;
    /** 工艺明细。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺明细", editable = true, order = 22)
    private List<Craft> crafts;

    /**
     * 加工工序的授权详情，原档与分组内主键分别核对。
     * @author Codex
     * @since 2026/12/31
     */
    @Data
    @FieldResource(value = "materialProcess", name = "面料加工工序", purpose = FieldResource.Purpose.OUTPUT)
    public static class Step implements DetailColumn {
        /** 原行主键。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @SerializeAsString
        private Long id;
        /** 组内显示顺序。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(value = "steps")
        private Integer stepSeq;
        /** 外发工序。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外发工序", editable = true, order = 40)
        private Long operationId;
        /** 外发工序的授权编码和名称。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(value = "operationId")
        private String operationLabel;
        /** 录入方式，取值见 {@link MaterialProcessInput}。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "录入方式", editable = true, order = 41)
        private Integer inputType;
        /** 加工面料。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工面料", editable = true, order = 42)
        private Long processingMaterialId;
        /** 加工面料的授权编码和名称。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(value = "processingMaterialId")
        private String processingMaterialLabel;
        /** 加工方类型，取值见 {@link MaterialProcessSource}。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工方类型", editable = true, order = 43)
        private String recipientKind;
        /** 供应商或加工厂。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商或加工厂", editable = true, order = 44)
        private Long recipientId;
        /** 供应商或加工厂的授权编码和名称。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(value = "recipientId")
        private String recipientLabel;
        /** 加工单价。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工单价", editable = true, order = 45)
        private BigDecimal price;
        /** 损耗率。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "损耗率", editable = true, order = 46)
        private BigDecimal wasteRate;
        /** 原料配比说明。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原料配比说明", editable = true, order = 47)
        private String ratioNote;
        /** 工序要求。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序要求", editable = true, order = 48)
        private String requirement;
        /** 工序备注。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序备注", editable = true, order = 49)
        private String stepRemark;
        /** 同一原档和分组内按行授权的扩展值。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
    }

    /**
     * 加工用料的授权详情，原档与分组内主键分别核对。
     * @author Codex
     * @since 2026/12/31
     */
    @Data
    @FieldResource(value = "materialProcess", name = "面料加工工序", purpose = FieldResource.Purpose.OUTPUT)
    public static class Line implements DetailColumn {
        /** 原行主键。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @SerializeAsString
        private Long id;
        /** 本档案所属工序行。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @SerializeAsString
        private Long stepId;
        /** 组内显示顺序。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(value = "materials")
        private Integer materialSeq;
        /** 原料类别，取值见 {@link MaterialProcessSource}。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原料类别", editable = true, order = 80)
        private String materialKind;
        /** 原料。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原料", editable = true, order = 81)
        private Long materialId;
        /** 原料的授权编码和名称。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(value = "materialId")
        private String materialLabel;
        /** 款号。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = true, order = 82)
        private Long styleId;
        /** 款号的授权编码和名称。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(value = "styleId")
        private String styleLabel;
        /** 原料供应商。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原料供应商", editable = true, order = 83)
        private Long supplierId;
        /** 原料供应商的授权编码和名称。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(value = "supplierId")
        private String supplierLabel;
        /** 原料色号。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原料色号", editable = true, order = 84)
        private String colorCode;
        /** 原料颜色。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原料颜色", editable = true, order = 85)
        private String colorName;
        /** 原料比例。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原料比例", editable = true, order = 86)
        private BigDecimal ratio;
        /** 原料用量。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原料用量", editable = true, order = 87)
        private BigDecimal quantity;
        /** 用料单位。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用料单位", editable = true, order = 88)
        private String unit;
        /** 面料配色。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面料配色", editable = true, order = 89)
        private String fabricColorMatch;
        /** 扣具规格。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "扣具规格", editable = true, order = 90)
        private String buckleSpec;
        /** 扣向。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "扣向", editable = true, order = 91)
        private String orientation;
        /** 原料长度。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原料长度", editable = true, order = 92)
        private String lengthNote;
        /** 复合规格。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "复合规格", editable = true, order = 93)
        private String compositeSpec;
        /** 生成采购单标记。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生成采购单标记", editable = true, order = 94)
        private Boolean generateOrder;
        /** 原料型号。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原料型号", editable = true, order = 95)
        private String model;
        /** 原料重量。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原料重量", editable = true, order = 96)
        private BigDecimal weight;
        /** 用料备注。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用料备注", editable = true, order = 97)
        private String lineRemark;
        /** 同一原档和分组内按行授权的扩展值。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
    }

    /**
     * 工艺明细的授权详情，原档与分组内主键分别核对。
     * @author Codex
     * @since 2026/12/31
     */
    @Data
    @FieldResource(value = "materialProcess", name = "面料加工工序", purpose = FieldResource.Purpose.OUTPUT)
    public static class Craft implements DetailColumn {
        /** 原行主键。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @SerializeAsString
        private Long id;
        /** 本档案所属工序行。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @SerializeAsString
        private Long stepId;
        /** 组内显示顺序。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(value = "crafts")
        private Integer craftSeq;
        /** 工艺内容。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺内容", editable = true, order = 120)
        private String craft;
        /** 工艺备注。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺备注", editable = true, order = 121)
        private String craftRemark;
        /** 同一原档和分组内按行授权的扩展值。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
    }

    /**
     * 新增档案与明细使用单独填写权。组内新行不借用原行修改权。
     * @author Codex
     * @since 2026/12/31
     */
    @FieldResource(value = "materialProcessCreate", name = "面料加工工序·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 原档类型，取值见 {@link MaterialProcessOwner}。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原档类型", editable = true, order = 1)
        private Boolean ownerKind;
        /** 原档。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原档", editable = true, order = 2)
        private Boolean ownerId;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 3)
        private Boolean remark;
        /** 加工工序。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工工序", editable = true, order = 20)
        private Boolean steps;
        /** 外发工序。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外发工序", editable = true, order = 40)
        private Boolean operationId;
        /** 录入方式，取值见 {@link MaterialProcessInput}。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "录入方式", editable = true, order = 41)
        private Boolean inputType;
        /** 加工面料。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工面料", editable = true, order = 42)
        private Boolean processingMaterialId;
        /** 加工方类型，取值见 {@link MaterialProcessSource}。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工方类型", editable = true, order = 43)
        private Boolean recipientKind;
        /** 供应商或加工厂。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商或加工厂", editable = true, order = 44)
        private Boolean recipientId;
        /** 加工单价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工单价", editable = true, order = 45)
        private Boolean price;
        /** 损耗率。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "损耗率", editable = true, order = 46)
        private Boolean wasteRate;
        /** 原料配比说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原料配比说明", editable = true, order = 47)
        private Boolean ratioNote;
        /** 工序要求。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序要求", editable = true, order = 48)
        private Boolean requirement;
        /** 工序备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序备注", editable = true, order = 49)
        private Boolean stepRemark;
        /** 加工用料。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工用料", editable = true, order = 21)
        private Boolean materials;
        /** 原料类别，取值见 {@link MaterialProcessSource}。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原料类别", editable = true, order = 80)
        private Boolean materialKind;
        /** 原料。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原料", editable = true, order = 81)
        private Boolean materialId;
        /** 款号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = true, order = 82)
        private Boolean styleId;
        /** 原料供应商。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原料供应商", editable = true, order = 83)
        private Boolean supplierId;
        /** 原料色号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原料色号", editable = true, order = 84)
        private Boolean colorCode;
        /** 原料颜色。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原料颜色", editable = true, order = 85)
        private Boolean colorName;
        /** 原料比例。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原料比例", editable = true, order = 86)
        private Boolean ratio;
        /** 原料用量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原料用量", editable = true, order = 87)
        private Boolean quantity;
        /** 用料单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用料单位", editable = true, order = 88)
        private Boolean unit;
        /** 面料配色。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面料配色", editable = true, order = 89)
        private Boolean fabricColorMatch;
        /** 扣具规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "扣具规格", editable = true, order = 90)
        private Boolean buckleSpec;
        /** 扣向。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "扣向", editable = true, order = 91)
        private Boolean orientation;
        /** 原料长度。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原料长度", editable = true, order = 92)
        private Boolean lengthNote;
        /** 复合规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "复合规格", editable = true, order = 93)
        private Boolean compositeSpec;
        /** 生成采购单标记。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生成采购单标记", editable = true, order = 94)
        private Boolean generateOrder;
        /** 原料型号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原料型号", editable = true, order = 95)
        private Boolean model;
        /** 原料重量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原料重量", editable = true, order = 96)
        private Boolean weight;
        /** 用料备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用料备注", editable = true, order = 97)
        private Boolean lineRemark;
        /** 工艺明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺明细", editable = true, order = 22)
        private Boolean crafts;
        /** 工艺内容。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺内容", editable = true, order = 120)
        private Boolean craft;
        /** 工艺备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺备注", editable = true, order = 121)
        private Boolean craftRemark;
    }

    /**
     * 仅当前有权读取的原档选项，页面按原键和版本选择。
     * @author Codex
     * @since 2026/12/31
     */
    @Data
    @AllArgsConstructor
    public static class Option {
        /** 原档主键。 */
        @SerializeAsString
        private Long value;
        /** 唯一编码和名称联合显示，禁止同名回填。 */
        private String label;
        /** 来源档案当前版本。 */
        private Integer version;
        /** 原档是否允许新建或修改关联。 */
        private Boolean active;
    }
}

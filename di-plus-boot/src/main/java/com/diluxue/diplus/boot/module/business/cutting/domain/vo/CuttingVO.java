package com.diluxue.diplus.boot.module.business.cutting.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.cutting.constant.CuttingState;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 裁剪计划列表、详情与工票。配码资料沿用原制单字段。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@FieldResource(value = "cuttingPlan", name = "裁剪计划与工票", purpose = FieldResource.Purpose.OUTPUT)
public class CuttingVO implements PageDesignService.Row {
    /** 主键。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;
    /** 裁剪计划号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "裁剪计划号", editable = false, order = 2)
    private String number;
    /** 制单配码行。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单配码行", editable = false, order = 3)
    private Long mpsLineId;
    /** 管理端按可见配码关联制单主档，与配码行主键区分。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty("mpsLineId")
    @Schema(hidden = true)
    private Long mpsId;
    /** 来源排产。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源排产", editable = false, order = 4)
    private Long scheduleId;
    /** 制单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "mpsLineId")
    private String mpsNumber;
    /** 排产单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "scheduleId")
    private String scheduleNumber;
    /** 款号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "mpsOrder")
    private String itemCode;
    /** 颜色。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "mpsOrder")
    private String color;
    /** 尺码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(resource = "mpsOrder")
    private String sizeName;
    /** 计划裁剪日。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划裁剪日", editable = true, order = 10)
    private LocalDate cutDate;
    /** 计划件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划件数", editable = true, order = 11)
    private Integer quantity;
    /** 独立录入的实际裁剪件数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实裁件数", editable = true, order = 23)
    private Integer actualQty;
    /** 审核时锁定归属的超裁件数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "超裁件数", editable = false, order = 24)
    private Integer excessQty;
    /** 唛架号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "唛架号", editable = true, order = 12)
    private String marker;
    /** 唛架长度（米）。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "唛架长度（米）", editable = true, order = 13)
    private BigDecimal markerLength;
    /** 拉布层数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拉布层数", editable = true, order = 14)
    private Integer layers;
    /** 每层件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每层件数", editable = true, order = 15)
    private Integer ratio;
    /** 每扎件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每扎件数", editable = true, order = 16)
    private Integer bundleSize;
    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 17)
    private String remark;
    /** 计划状态，见 {@link CuttingState}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划状态", editable = false, order = 18)
    private String status;
    /** 并发版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;
    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 20)
    private LocalDateTime createTime;
    /** 修改时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改时间", editable = false, order = 21)
    private LocalDateTime updateTime;
    /** 松布责任人，按岗位确认顺序返回业务员工主键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "松布责任人", editable = true, order = 25)
    private List<String> loosenEmployeeIds;
    /** 与松布责任人逐项对应的授权姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty("loosenEmployeeIds")
    private List<String> loosenEmployeeNames;
    /** 拉布责任人，按岗位确认顺序返回业务员工主键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拉布责任人", editable = true, order = 26)
    private List<String> spreadEmployeeIds;
    /** 与拉布责任人逐项对应的授权姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty("spreadEmployeeIds")
    private List<String> spreadEmployeeNames;
    /** 裁剪责任人，按岗位确认顺序返回业务员工主键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "裁剪责任人", editable = true, order = 27)
    private List<String> cutEmployeeIds;
    /** 与裁剪责任人逐项对应的授权姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty("cutEmployeeIds")
    private List<String> cutEmployeeNames;
    /** 绑菲责任人，按岗位确认顺序返回业务员工主键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "绑菲责任人", editable = true, order = 28)
    private List<String> bindEmployeeIds;
    /** 与绑菲责任人逐项对应的授权姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty("bindEmployeeIds")
    private List<String> bindEmployeeNames;
    /** 根据页设计裁剪后的主表动态值。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
    /** 审核生成的工票只能按独立动作改变。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工票明细", editable = false, order = 30)
    private List<Bundle> tickets;

    /** 新建和编辑分开授权，来源在新建后冻结。 */
    @FieldResource(value = "cuttingPlanCreate", name = "裁剪计划·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 松布责任人的新增录入权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "松布责任人", editable = true, order = 12)
        private Boolean loosenEmployeeIds;
        /** 拉布责任人的新增录入权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拉布责任人", editable = true, order = 13)
        private Boolean spreadEmployeeIds;
        /** 裁剪责任人的新增录入权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "裁剪责任人", editable = true, order = 14)
        private Boolean cutEmployeeIds;
        /** 绑菲责任人的新增录入权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "绑菲责任人", editable = true, order = 15)
        private Boolean bindEmployeeIds;
        /** 制单配码行。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单配码行", editable = true, order = 1)
        private Boolean mpsLineId;
        /** 来源排产。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源排产", editable = true, order = 2)
        private Boolean scheduleId;
        /** 计划裁剪日。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划裁剪日", editable = true, order = 3)
        private Boolean cutDate;
        /** 计划件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划件数", editable = true, order = 4)
        private Boolean quantity;
        /** 新增时录入实裁。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实裁件数", editable = true, order = 11)
        private Boolean actualQty;
        /** 唛架号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "唛架号", editable = true, order = 5)
        private Boolean marker;
        /** 唛架长度（米）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "唛架长度（米）", editable = true, order = 6)
        private Boolean markerLength;
        /** 拉布层数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拉布层数", editable = true, order = 7)
        private Boolean layers;
        /** 每层件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每层件数", editable = true, order = 8)
        private Boolean ratio;
        /** 每扎件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每扎件数", editable = true, order = 9)
        private Boolean bundleSize;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
        private Boolean remark;
    }

    /** 独立扎包。扫码按区分大小写的原工票号精确匹配。 */
    @Data
    @FieldResource(value = "cuttingPlan", purpose = FieldResource.Purpose.OUTPUT)
    public static class Bundle {
        /** 主键。 */
        @SerializeAsString
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long id;
        /** 工票号。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工票号", editable = false, order = 32)
        private String ticketNo;
        /** 扎序。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "扎序", editable = false, order = 33)
        private Integer seq;
        /** 本扎件数。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本扎件数", editable = true, order = 34)
        private Integer ticketQty;
        /** 工票状态，见 {@link CuttingState}。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工票状态", editable = false, order = 35)
        private String ticketStatus;
        /** 原扎工票号。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原扎工票号", editable = false, order = 36)
        private String parentNo;
        /** 异常原因。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "异常原因", editable = true, order = 37)
        private String reason;
        /** 扫码时间。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "扫码时间", editable = false, order = 38)
        private LocalDateTime scanTime;
    }

    /** 来源仅提供已核验配码与可裁量，不披露其他部门占用明细。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldResource(value = "cuttingPlan", purpose = FieldResource.Purpose.OUTPUT, plain = "sourceVersion")
    public record Source(@FieldProperty @SerializeAsString Long mpsLineId, @FieldProperty("mpsLineId") String mpsNumber,
                         @FieldProperty @SerializeAsString Long scheduleId, @FieldProperty("scheduleId") String scheduleNumber,
                         @FieldProperty(resource = "mpsOrder") String itemCode, @FieldProperty(resource = "mpsOrder") String color,
                         @FieldProperty(resource = "mpsOrder") String sizeName, @FieldProperty LocalDate cutDate,
                         @FieldProperty Integer quantity, Integer sourceVersion,
                         @FieldProperty("mpsLineId") @SerializeAsString @Schema(hidden = true) Long mpsId) {}
}

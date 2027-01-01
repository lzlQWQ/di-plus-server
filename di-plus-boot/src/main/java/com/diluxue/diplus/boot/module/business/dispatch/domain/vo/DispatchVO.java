package com.diluxue.diplus.boot.module.business.dispatch.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import com.diluxue.diplus.boot.module.business.dispatch.constant.DispatchStatus;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;

/**
 * 派工查询、质检及计薪引用。主键和版本只用于定位。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "dispatchJob", name = "工序派工", purpose = FieldResource.Purpose.OUTPUT)
public class DispatchVO implements PageDesignService.Row {
    /**
     * 派工前的制单工序快照。工价和工时由制单及工序档案双重授权，不能通过派工单回写。
     * @param stepId 制单工序行主键，仅用于区分同一工序的不同行
     * @param processId 派工时提交的工序档案主键
     * @param processName 制单工序名称
     * @param processCode 制单工序编码
     * @param workHours 制单工时
     * @param price 制单工价
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldResource(value = "dispatchJob", purpose = FieldResource.Purpose.OUTPUT)
    public record TicketProcess(
            @SerializeAsString @FieldProperty(resource = "mpsOrder", value = "steps") Long stepId,
            @SerializeAsString @FieldProperty Long processId,
            @FieldProperty("processId") String processName,
            @FieldProperty(resource = "mpsOrder", value = "operationCode") String processCode,
            @SerializeAsString @FieldProperty(resource = "mpsOrder") BigDecimal workHours,
            @SerializeAsString @FieldProperty(resource = "mpsOrder") BigDecimal price) {}

    /** 派工主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;
    /** 派工单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "派工单号", order = 2)
    private String number;
    /** 派工状态，见 {@link DispatchStatus}。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "派工状态", order = 3)
    private String status;
    /** 裁剪工票。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "裁剪工票", order = 4)
    private Long ticketId;
    /** 工票号。 */
    @FieldProperty("ticketId")
    private String ticketNumber;
    /** 管理端通过已授权的历史工票读取计划主键，不允许作为派工行写回。 */
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty("ticketId")
    @Schema(hidden = true)
    private Long planId;
    /** 生产工序。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产工序", order = 6)
    private Long processId;
    /** 工序名称。 */
    @FieldProperty("processId")
    private String processName;
    /** 派工员工。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "派工员工", order = 8, editable = true)
    private Long employeeId;
    /** 派工员工姓名。 */
    @FieldProperty("employeeId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String employeeName;
    /** 计划日期。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划日期", order = 10, editable = true)
    private LocalDate planDate;
    /** 日计划件数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日计划件数", order = 11, editable = true)
    @SerializeAsString
    private BigDecimal planQuantity;
    /** 实际件数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实际件数", order = 12, editable = true)
    @SerializeAsString
    private BigDecimal quantity;
    /** 上线时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上线时间", order = 13, editable = true)
    private LocalDateTime onlineAt;
    /** 下线时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "下线时间", order = 14, editable = true)
    private LocalDateTime offlineAt;
    /** 接收员工。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "接收员工", order = 15, editable = true)
    private Long receiverId;
    /** 接收员工姓名。 */
    @FieldProperty("receiverId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String receiverName;
    /** 送出班组，仅在具有原档和本域查看权限时显示。 */
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送出班组", order = 25, editable = true)
    private Long sendTeamId;
    /** 送出班组当前授权名称。 */
    @FieldProperty("sendTeamId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String sendTeamName;
    /** 接收班组，仅在具有原档和本域查看权限时显示。 */
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "接收班组", order = 26, editable = true)
    private Long receiveTeamId;
    /** 接收班组当前授权名称。 */
    @FieldProperty("receiveTeamId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String receiveTeamName;
    /** 交接仓库，仅在具有原档和本域查看权限时显示。 */
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交接仓库", order = 27, editable = true)
    private Long warehouseId;
    /** 交接仓库当前授权名称。 */
    @FieldProperty("warehouseId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String warehouseName;
    /** 交接库位，仅在具有原档和本域查看权限时显示。 */
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交接库位", order = 28, editable = true)
    private Long locationId;
    /** 交接库位当前授权名称。 */
    @FieldProperty("locationId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String locationName;
    /** 交接发出时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交接发出时间", order = 17)
    private LocalDateTime sentAt;
    /** 交接签收时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交接签收时间", order = 18)
    private LocalDateTime receivedAt;
    /** 本次交接累计签收，按实际件数查看权输出。 */
    @FieldProperty("quantity")
    @SerializeAsString
    private BigDecimal receivedQuantity;
    /** 本次返工件数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本次返工件数", order = 19, editable = true)
    @SerializeAsString
    private BigDecimal reworkQuantity;
    /** 本轮返工累计修复，按返工件数查看权输出。 */
    @FieldProperty("reworkQuantity")
    @SerializeAsString
    private BigDecimal repairedQuantity;
    /** 最近操作原因。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "最近操作原因", order = 20, editable = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String reason;
    /** 计划备注。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划备注", order = 21, editable = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;
    /** 并发版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;
    /** 创建时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", order = 23)
    private LocalDateTime createTime;
    /** 更新时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", order = 24)
    private LocalDateTime updateTime;
    /** 来源生产制单。 */
    @SerializeAsString
    @FieldProperty("ticketId")
    private Long mpsId;
    /** 制单配码行。 */
    @SerializeAsString
    @FieldProperty("ticketId")
    private Long mpsLineId;
    /** 公司动态字段。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> extensions;

    /** 派工初次填写权与原单修改独立。 */
    @FieldResource(value = "dispatchJobCreate", name = "工序派工·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 裁剪工票。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "裁剪工票", order = 1, editable = true)
        @SerializeAsString
        private Long ticketId;
        /** 生产工序。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产工序", order = 2, editable = true)
        @SerializeAsString
        private Long processId;
        /** 派工员工。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "派工员工", order = 3, editable = true)
        @SerializeAsString
        private Long employeeId;
        /** 计划日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划日期", order = 4, editable = true)
        private LocalDate planDate;
        /** 日计划件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日计划件数", order = 5, editable = true)
        private BigDecimal planQuantity;
        /** 计划备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划备注", order = 6, editable = true)
        private String remark;
    }
}

package com.diluxue.diplus.boot.module.business.task.domain.vo;

import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 订单任务展示，人员与生产单投影由来源权限和本页权限共同决定。
 * @author DiPlus
 * @since 2026/12/28
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@FieldResource(value = "orderTask", name = "订单任务", purpose = FieldResource.Purpose.OUTPUT)
public class OrderTaskVO implements PageDesignService.Row, UserService.AuditRow {
    /** 主键。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;
    /** 任务单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "任务单号", editable = false, order = 2)
    private String number;
    /** 生产订单。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产订单", editable = false, order = 3)
    private Long productionId;
    /** 生产单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "productionId")
    private String productionNo;
    /** 受任务仓库字段和仓库档案权限共同约束的关联键。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "办理仓库", editable = true, order = 4)
    private Long warehouseId;
    /** 当前可见仓库的编码及名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "warehouseId")
    private String warehouseName;
    /** 周期节点。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "周期节点", editable = false, order = 5)
    private Long milestoneId;
    /** 节点名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "milestoneId")
    private String nodeName;
    /** 任务名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "任务名称", editable = true, order = 7)
    private String title;
    /** 责任人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "责任人", editable = true, order = 8)
    private Long assigneeId;
    /** 责任人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "assigneeId")
    private String assigneeName;
    /** 截止日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "截止日期", editable = true, order = 10)
    private LocalDate dueDate;
    /** 任务说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "任务说明", editable = true, order = 11)
    private String remark;
    /** 任务状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "任务状态", editable = false, order = 12)
    private String status;
    /** 是否逾期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否逾期", editable = false, order = 13)
    private Boolean overdue;
    /** 接收时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "接收时间", editable = false, order = 14)
    private LocalDateTime receivedAt;
    /** 完成时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "完成时间", editable = false, order = 15)
    private LocalDateTime completedAt;
    /** 完成说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "完成说明", editable = true, order = 16)
    private String result;
    /** 撤销原因。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "撤销原因", editable = true, order = 17)
    private String cancelReason;
    /** 撤销时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "撤销时间", editable = false, order = 18)
    private LocalDateTime cancelledAt;
    /** 催办次数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "催办次数", editable = false, order = 19)
    private Integer remindCount;
    /** 最后催办时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "最后催办时间", editable = false, order = 20)
    private LocalDateTime lastRemindAt;
    /** 归属部门。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "归属部门", editable = false, order = 21)
    private Long departmentId;
    /** 创建人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 22)
    private Long createBy;
    /** 创建人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;
    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 24)
    private LocalDateTime createTime;
    /** 修改人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改人", editable = false, order = 25)
    private Long updateBy;
    /** 修改人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;
    /** 修改时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改时间", editable = false, order = 27)
    private LocalDateTime updateTime;
    /** 并发版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;
    /** 本人负责。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean mine;
    /** 是否处于任务原始管理范围，按钮和状态须另外校验。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean manageable;
    /** 扩展字段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String,List<String>> extensions;

    /** 仅供新建表单使用的授权字段。 */
    @FieldResource(value = "orderTaskCreate", name = "订单任务·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 生产订单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产订单", editable = true, order = 1)
        private Boolean productionId;
        /** 周期节点。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "周期节点", editable = true, order = 2)
        private Boolean milestoneId;
        /** 任务名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "任务名称", editable = true, order = 3)
        private Boolean title;
        /** 责任人。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "责任人", editable = true, order = 4)
        private Boolean assigneeId;
        /** 截止日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "截止日期", editable = true, order = 5)
        private Boolean dueDate;
        /** 任务说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "任务说明", editable = true, order = 6)
        private Boolean remark;
    }

    /** 操作日志限时间与动作，不提供内容快照。 */
    public record History(LocalDateTime occurTime, String operation) {}

    /** 可选生产单仅提供定位及单号。 */
    public record Option(@SerializeAsString Long id, String orderNo) {}

    /** 预填目标单所需的生产单和操作仓，入库时同时提供已授权的可用报工。 */
    public record Transfer(@SerializeAsString Long productionId, @SerializeAsString Long warehouseId,
                           String warehouseName, List<Progress> reports) {}

    /** 仅承接自制入库候选已裁剪的列，禁止传出底层报工记录。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Progress(String value, String label, String styleId, String styleName, String skuId, String skuName,
                           String mpsLineId, String mpsLineName, String po, String color, String size, String unit, String available) {}

}

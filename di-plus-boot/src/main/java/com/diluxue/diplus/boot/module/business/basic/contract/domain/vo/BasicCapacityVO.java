package com.diluxue.diplus.boot.module.business.basic.contract.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 工厂产能计划授权输出。 */
@Data
@FieldResource(value = "basicCapacity", name = "工厂产能计划", purpose = FieldResource.Purpose.OUTPUT)
public class BasicCapacityVO implements UserService.AuditRow, PageDesignService.Row {
    /** 动态值在业务服务按已授权主键批量读取。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    /** 编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 2)
    private String number;

    /** 加工厂。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工厂", editable = true, order = 3)
    @SerializeAsString
    private Long factoryId;

    /** 加工厂名称，只在业务列和来源可见时返回。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "factoryId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String factoryName;

    /** 生产线。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产线", editable = true, order = 4)
    @SerializeAsString
    private Long lineId;

    /** 生产线名称，只在业务列和来源可见时返回。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "lineId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String lineName;

    /** 计划月份。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划月份", editable = true, order = 5)
    private LocalDate periodStart;

    /** 车工人数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "车工人数", editable = true, order = 6)
    private Integer peopleQty;

    /** 日工时。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日工时", editable = true, order = 7)
    private BigDecimal hours;

    /** 工作天数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工作天数", editable = true, order = 8)
    private BigDecimal days;

    /** 出勤率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出勤率（%）", editable = true, order = 9)
    private BigDecimal attendance;

    /** 效率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "效率（%）", editable = true, order = 10)
    private BigDecimal efficiency;

    /** 单件标准分钟。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单件标准分钟", editable = true, order = 11)
    private BigDecimal smv;

    /** 计划件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划件数", editable = false, order = 12)
    private BigDecimal capacityQty;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 13)
    private String remark;

    /** 版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 创建人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 16)
    @SerializeAsString
    private Long createBy;

    /** 仅展示有权读取的人员姓名。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String createByName;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 17)
    private LocalDateTime createTime;

    /** 更新人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 18)
    @SerializeAsString
    private Long updateBy;

    /** 仅展示有权读取的人员姓名。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String updateByName;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 19)
    private LocalDateTime updateTime;

    /** 新建与原档编辑分开授权。 */
    @FieldResource(value = "basicCapacityCreate", name = "工厂产能计划·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Creation {
        /** 加工厂。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工厂", editable = true, order = 1)
        private Boolean factoryId;

        /** 生产线。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产线", editable = true, order = 2)
        private Boolean lineId;

        /** 计划月份。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计划月份", editable = true, order = 3)
        private Boolean periodStart;

        /** 车工人数。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "车工人数", editable = true, order = 4)
        private Boolean peopleQty;

        /** 日工时。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日工时", editable = true, order = 5)
        private Boolean hours;

        /** 工作天数。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工作天数", editable = true, order = 6)
        private Boolean days;

        /** 出勤率（%）。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出勤率（%）", editable = true, order = 7)
        private Boolean attendance;

        /** 效率（%）。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "效率（%）", editable = true, order = 8)
        private Boolean efficiency;

        /** 单件标准分钟。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单件标准分钟", editable = true, order = 9)
        private Boolean smv;

        /** 备注。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 11)
        private Boolean remark;
    }
}

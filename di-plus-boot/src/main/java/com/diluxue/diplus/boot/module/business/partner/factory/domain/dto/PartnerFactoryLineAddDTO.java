package com.diluxue.diplus.boot.module.business.partner.factory.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.partner.factory.constant.PartnerFactoryEnum;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 加工厂生产线批量新增请求参数，单行新增同样以 {@code rows} 单元素数组提交。
 *
 * <p>嵌套明细行通过显式 JSON setter 记录本次到达的可写属性与未知属性，
 * 由服务层在锁父档后逐行校验字段权限、必填项与数值精度。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = PartnerFactoryEnum.RESOURCE_FACTORY_LINE, purpose = FieldResource.Purpose.CREATE)
public class PartnerFactoryLineAddDTO {

    /** 所属加工厂档案主键 ID。 */
    @Schema(description = "所属加工厂档案主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "所属加工厂档案主键 ID 不能为空")
    @Positive(message = "所属加工厂档案主键 ID 必须为正数")
    private Long archiveId;

    /** 所属加工厂主表乐观锁版本号。 */
    @Schema(description = "所属加工厂主表版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "所属加工厂主表版本号不能为空")
    @PositiveOrZero(message = "所属加工厂主表版本号不能小于 0")
    private Integer version;

    /** 所属加工厂扩展表乐观锁版本号。 */
    @Schema(description = "所属加工厂扩展表版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "所属加工厂扩展表版本号不能为空")
    @PositiveOrZero(message = "所属加工厂扩展表版本号不能小于 0")
    private Integer extensionVersion;

    /** 待新增的生产线明细行列表。 */
    @Schema(description = "生产线明细行列表")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotEmpty(message = "生产线明细不能为空")
    @Size(max = PartnerFactoryEnum.MAX_BATCH_SIZE, message = "单次最多提交 200 条生产线")
    @Valid
    private List<@NotNull(message = "生产线明细行不能为空") Row> rows;

    /**
     * 加工厂生产线单行可写明细结构，记录本次请求到达的可写属性及未识别属性。
     *
     * @author lzl
     * @since 2026/12/23
     */
    @Getter
    @NoArgsConstructor
    public static class Row implements com.diluxue.diplus.boot.module.system.design.DetailColumn {

        /** 随本行提交的动态列，只写有权的变更项。 */
        @lombok.Setter
        private java.util.Map<String, java.util.List<String>> rowExtensions;

        /** 属性名常量：序号。 */
        public static final String PROP_SORT_ORDER = "sortOrder";

        /** 属性名常量：厂区。 */
        public static final String PROP_FACTORY_PREMISES = "factoryPremises";

        /** 属性名常量：组别。 */
        public static final String PROP_GROUP_NAME = "groupName";

        /** 属性名常量：人数。 */
        public static final String PROP_PEOPLE_QTY = "peopleQty";

        /** 属性名常量：默认工时。 */
        public static final String PROP_DEFAULT_WORKING_HOURS = "defaultWorkingHours";

        /** 属性名常量：默认天数。 */
        public static final String PROP_DEFAULT_DAYS = "defaultDays";

        /** 属性名常量：默认出勤率。 */
        public static final String PROP_DEFAULT_ATTENDANCE_RATE = "defaultAttendanceRate";

        /** 属性名常量：平均效率。 */
        public static final String PROP_AVERAGE_EFFICIENCY = "averageEfficiency";

        /** 属性名常量：备注。 */
        public static final String PROP_REMARK = "remark";

        /** 同资源已识别但禁止普通写入的系统只读展示属性白名单。 */
        private static final Set<String> IGNORED_READONLY_FIELDS = Set.of(
                "factoryId",
                "createBy",
                "createByName",
                "createTime",
                "updateBy",
                "updateByName",
                "updateTime"
        );

        /** 生产线序号。 */
        @Schema(description = "序号")
        private Integer sortOrder;

        /** 厂区名称（必填）。 */
        @Schema(description = "厂区")
        private String factoryPremises;

        /** 组别名称（必填）。 */
        @Schema(description = "组别")
        private String groupName;

        /** 生产线人数。 */
        @Schema(description = "人数")
        private Integer peopleQty;

        /** 默认工时（最多 2 位小数）。 */
        @Schema(description = "默认工时")
        private BigDecimal defaultWorkingHours;

        /** 默认天数（最多 2 位小数）。 */
        @Schema(description = "默认天数")
        private BigDecimal defaultDays;

        /** 默认出勤率（最多 2 位小数）。 */
        @Schema(description = "默认出勤率")
        private BigDecimal defaultAttendanceRate;

        /** 平均效率（最多 2 位小数）。 */
        @Schema(description = "平均效率")
        private BigDecimal averageEfficiency;

        /** 备注。 */
        @Schema(description = "备注")
        private String remark;

        /** 记录本次提交触达的可写业务属性名集合。 */
        @JsonIgnore
        private final Set<String> submittedFields = new LinkedHashSet<>();

        /** 记录本次提交中出现的未识别 JSON 属性名集合，服务层据此返回 30001。 */
        @JsonIgnore
        private final Set<String> unknownFields = new LinkedHashSet<>();

        /**
         * 捕获未映射到可写属性的 JSON 键：同资源系统只读属性忽略，其余未知键登记拦截。
         *
         * <p>执行流程：步骤一 -> 键名为空或命中只读白名单时返回 ->
         * 步骤二 -> 登记为未知属性供服务层返回参数错误。</p>
         *
         * @param name  JSON 属性名
         * @param value JSON 属性值
         */
        @JsonAnySetter
        public void captureOtherProperty(String name, Object value) {
            if (name == null || IGNORED_READONLY_FIELDS.contains(name)) {
                return;
            }
            // 记录未识别键名，交由服务层按 30001 拒绝请求
            unknownFields.add(name);
        }

        /**
         * 设置序号并登记该属性已提交。
         *
         * <p>执行流程：步骤一 -> 写入序号 -> 步骤二 -> 登记已提交属性。</p>
         *
         * @param sortOrder 序号，可为 {@code null}
         */
        public void setSortOrder(Integer sortOrder) {
            this.sortOrder = sortOrder;
            this.submittedFields.add(PROP_SORT_ORDER);
        }

        /**
         * 设置厂区并登记该属性已提交。
         *
         * <p>执行流程：步骤一 -> 写入厂区名称 -> 步骤二 -> 登记已提交属性。</p>
         *
         * @param factoryPremises 厂区名称
         */
        public void setFactoryPremises(String factoryPremises) {
            this.factoryPremises = factoryPremises;
            this.submittedFields.add(PROP_FACTORY_PREMISES);
        }

        /**
         * 设置组别并登记该属性已提交。
         *
         * <p>执行流程：步骤一 -> 写入组别名称 -> 步骤二 -> 登记已提交属性。</p>
         *
         * @param groupName 组别名称
         */
        public void setGroupName(String groupName) {
            this.groupName = groupName;
            this.submittedFields.add(PROP_GROUP_NAME);
        }

        /**
         * 设置人数并登记该属性已提交。
         *
         * <p>执行流程：步骤一 -> 写入人数 -> 步骤二 -> 登记已提交属性。</p>
         *
         * @param peopleQty 人数，可为 {@code null}
         */
        public void setPeopleQty(Integer peopleQty) {
            this.peopleQty = peopleQty;
            this.submittedFields.add(PROP_PEOPLE_QTY);
        }

        /**
         * 设置默认工时并登记该属性已提交。
         *
         * <p>执行流程：步骤一 -> 写入默认工时 -> 步骤二 -> 登记已提交属性。</p>
         *
         * @param defaultWorkingHours 默认工时，可为 {@code null}
         */
        public void setDefaultWorkingHours(BigDecimal defaultWorkingHours) {
            this.defaultWorkingHours = defaultWorkingHours;
            this.submittedFields.add(PROP_DEFAULT_WORKING_HOURS);
        }

        /**
         * 设置默认天数并登记该属性已提交。
         *
         * <p>执行流程：步骤一 -> 写入默认天数 -> 步骤二 -> 登记已提交属性。</p>
         *
         * @param defaultDays 默认天数，可为 {@code null}
         */
        public void setDefaultDays(BigDecimal defaultDays) {
            this.defaultDays = defaultDays;
            this.submittedFields.add(PROP_DEFAULT_DAYS);
        }

        /**
         * 设置默认出勤率并登记该属性已提交。
         *
         * <p>执行流程：步骤一 -> 写入默认出勤率 -> 步骤二 -> 登记已提交属性。</p>
         *
         * @param defaultAttendanceRate 默认出勤率，可为 {@code null}
         */
        public void setDefaultAttendanceRate(BigDecimal defaultAttendanceRate) {
            this.defaultAttendanceRate = defaultAttendanceRate;
            this.submittedFields.add(PROP_DEFAULT_ATTENDANCE_RATE);
        }

        /**
         * 设置平均效率并登记该属性已提交。
         *
         * <p>执行流程：步骤一 -> 写入平均效率 -> 步骤二 -> 登记已提交属性。</p>
         *
         * @param averageEfficiency 平均效率，可为 {@code null}
         */
        public void setAverageEfficiency(BigDecimal averageEfficiency) {
            this.averageEfficiency = averageEfficiency;
            this.submittedFields.add(PROP_AVERAGE_EFFICIENCY);
        }

        /**
         * 设置备注并登记该属性已提交。
         *
         * <p>执行流程：步骤一 -> 写入备注 -> 步骤二 -> 登记已提交属性。</p>
         *
         * @param remark 备注，可为 {@code null}
         */
        public void setRemark(String remark) {
            this.remark = remark;
            this.submittedFields.add(PROP_REMARK);
        }

        /**
         * 判断指定属性在当前提交行中是否实际出现。
         *
         * <p>执行流程：步骤一 -> 检查已提交属性集合是否包含目标属性名。</p>
         *
         * @param property 属性名常量
         * @return 实际出现返回 {@code true}
         */
        public boolean hasSubmitted(String property) {
            return property != null && submittedFields.contains(property);
        }

        /**
         * 返回本次提交行触达的全部可写业务属性只读集合。
         *
         * <p>执行流程：步骤一 -> 返回内部集合的不可变视图。</p>
         *
         * @return 只读已提交属性集合
         */
        public Set<String> submittedFields() {
            return Collections.unmodifiableSet(submittedFields);
        }

        /**
         * 返回本次提交行捕获的全部未知属性名只读集合。
         *
         * <p>执行流程：步骤一 -> 返回内部未知属性集合的不可变视图。</p>
         *
         * @return 只读未知属性集合
         */
        public Set<String> unknownFields() {
            return Collections.unmodifiableSet(unknownFields);
        }
    }
}

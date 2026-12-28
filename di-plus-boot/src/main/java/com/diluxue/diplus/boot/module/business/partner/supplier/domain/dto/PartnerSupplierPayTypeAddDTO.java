package com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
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

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 供应商付款方式明细批量新增请求参数，单行新增同样以 {@code rows} 单元素数组提交。
 *
 * <p>嵌套明细行通过显式 setter 追踪到达属性并拦截未知属性，服务层逐项校验 {@code partnerSupplierPayType} 字段修改权。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "partnerSupplierPayType", purpose = FieldResource.Purpose.CREATE)
public class PartnerSupplierPayTypeAddDTO {

    /** 单次批量提交允许的最大付款方式明细行数。 */
    public static final int MAX_BATCH_ROWS = 200;

    /** 所属供应商档案主键 ID。 */
    @Schema(description = "所属供应商主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "所属供应商 ID 不能为空")
    @Positive(message = "所属供应商 ID 必须为正数")
    private Long archiveId;

    /** 所属供应商主表乐观锁版本号。 */
    @Schema(description = "所属供应商主表版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "所属供应商主表版本号不能为空")
    @PositiveOrZero(message = "所属供应商主表版本号不能小于 0")
    private Integer version;

    /** 所属供应商扩展表乐观锁版本号。 */
    @Schema(description = "所属供应商扩展表版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "所属供应商扩展表版本号不能为空")
    @PositiveOrZero(message = "所属供应商扩展表版本号不能小于 0")
    private Integer extensionVersion;

    /** 待新增的付款方式明细行列表。 */
    @Schema(description = "付款方式明细行列表")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotEmpty(message = "付款方式明细不能为空")
    @Size(max = MAX_BATCH_ROWS, message = "单次最多提交 200 条付款方式明细")
    @Valid
    private List<@NotNull(message = "付款方式明细项不能为空") Row> rows;

    /**
     * 付款方式明细单行可写载体。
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

        /** 属性名常量：付款方式名称。 */
        public static final String PROP_NAME = "name";

        /** 属性名常量：是否默认。 */
        public static final String PROP_IS_DEFAULT = "isDefault";

        /** 属性名常量：付款备注。 */
        public static final String PROP_REMARK = "remark";

        /** 同资源可安全忽略的只读展示属性白名单。 */
        private static final Set<String> IGNORED_READONLY_FIELDS = Set.of(
                "supplierId", "createTime", "updateTime"
        );

        /** 明细序号。 */
        @Schema(description = "序号")
        private Integer sortOrder;

        /** 付款方式名称（选启用 {@code partner_pay_type} 字典项名称）。 */
        @Schema(description = "付款方式名称")
        private String name;

        /**
         * 是否默认付款方式标志：0 非默认、1 默认。
         *
         * @see PartnerArchiveEnum#FLAG_NO
         * @see PartnerArchiveEnum#FLAG_YES
         */
        @Schema(description = "是否默认：0否、1是")
        private Integer isDefault;

        /** 手工填写的付款方式备注。 */
        @Schema(description = "付款备注")
        private String remark;

        /** 本行已显式提交的可写属性集合。 */
        @JsonIgnore
        private final Set<String> submittedFields = new LinkedHashSet<>();

        /** 本行中出现的未识别 JSON 属性集合。 */
        @JsonIgnore
        private final Set<String> unknownFields = new LinkedHashSet<>();

        /**
         * 捕获未映射的 JSON 键：只读展示键忽略，未知键记入集合交服务层拦截。
         *
         * <p>执行流程：步骤一 -> 命中只读白名单时跳过 -> 步骤二 -> 否则登记到 unknownFields。</p>
         *
         * @param name  JSON 属性名
         * @param value JSON 属性值
         */
        @JsonAnySetter
        public void captureOtherProperty(String name, Object value) {
            if (name == null || IGNORED_READONLY_FIELDS.contains(name)) {
                return;
            }
            unknownFields.add(name);
        }

        /** 设置序号并登记已提交。 */
        public void setSortOrder(Integer sortOrder) {
            this.sortOrder = sortOrder;
            this.submittedFields.add(PROP_SORT_ORDER);
        }

        /** 设置付款方式名称并登记已提交。 */
        public void setName(String name) {
            this.name = name;
            this.submittedFields.add(PROP_NAME);
        }

        /** 设置默认标志并登记已提交。 */
        public void setIsDefault(Integer isDefault) {
            this.isDefault = isDefault;
            this.submittedFields.add(PROP_IS_DEFAULT);
        }

        /** 设置付款备注并登记已提交。 */
        public void setRemark(String remark) {
            this.remark = remark;
            this.submittedFields.add(PROP_REMARK);
        }

        /**
         * 判断指定属性是否已在当前行显式提交。
         *
         * <p>执行流程：步骤一 -> 检查 submittedFields 集合包含状态。</p>
         *
         * @param property 属性名常量
         * @return 已提交返回 {@code true}
         */
        public boolean hasSubmitted(String property) {
            return property != null && submittedFields.contains(property);
        }

        /**
         * 返回本行所有已提交可写属性名只读视图。
         *
         * <p>执行流程：步骤一 -> 包装内部 submittedFields 为不可变集合返回。</p>
         *
         * @return 已提交属性名集合
         */
        public Set<String> submittedFields() {
            return Collections.unmodifiableSet(submittedFields);
        }

        /**
         * 返回本行未识别 JSON 属性名只读视图。
         *
         * <p>执行流程：步骤一 -> 包装内部 unknownFields 为不可变集合返回。</p>
         *
         * @return 未知属性名集合
         */
        public Set<String> unknownFields() {
            return Collections.unmodifiableSet(unknownFields);
        }
    }
}

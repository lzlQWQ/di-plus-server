package com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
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
 * 供应商附件列表批量新增请求参数（支持单条新增与多文件批量上传建行）。
 *
 * <p>服务端强制绑定至当前供应商且固定 {@code fileType = 2}，拒绝前端伪造协议/变更归属或类别；
 * 嵌套行通过显式 setter 追踪提交属性并逐项核验 {@code partnerSupplierAttachment} 字段修改权。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "partnerSupplierAttachment", purpose = FieldResource.Purpose.CREATE)
public class PartnerSupplierAttachmentAddDTO {

    /** 单次批量提交允许的最大附件行数。 */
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

    /** 待新增的附件明细行列表。 */
    @Schema(description = "附件明细行列表")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotEmpty(message = "附件明细不能为空")
    @Size(max = MAX_BATCH_ROWS, message = "单次最多提交 200 条附件明细")
    @Valid
    private List<@NotNull(message = "附件明细项不能为空") Row> rows;

    /**
     * 供应商附件单行可写载体。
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

        /** 属性名常量：登记名称。 */
        public static final String PROP_NAME = "name";

        /** 属性名常量：关联公共文件 ID。 */
        public static final String PROP_FILE_ID = "fileId";

        /** 属性名常量：图片竖向标志。 */
        public static final String PROP_IS_ERECT = "isErect";

        /** 属性名常量：备注。 */
        public static final String PROP_REMARK = "remark";

        /** 同资源可安全忽略的只读展示属性白名单。 */
        private static final Set<String> IGNORED_READONLY_FIELDS = Set.of(
                "supplierId", "fileType", "fileName", "fileKey",
                "uploadBy", "uploadName", "uploadTime", "sourceId",
                "createTime", "updateTime"
        );

        /** 列表序号。 */
        @Schema(description = "序号")
        private Integer sortOrder;

        /** 附件登记名称。 */
        @Schema(description = "附件名称")
        private String name;

        /** 关联公共文件表主键 ID（允许先建行后补传）。 */
        @Schema(description = "公共文件 ID")
        @SerializeAsString
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Long fileId;

        /**
         * 图片竖向展示标志：0 否、1 是。
         *
         * @see PartnerArchiveEnum#FLAG_NO
         * @see PartnerArchiveEnum#FLAG_YES
         */
        @Schema(description = "是否竖向：0否、1是")
        private Integer isErect;

        /** 附件备注。 */
        @Schema(description = "备注")
        private String remark;

        /** 本行显式到达的可写属性名集合。 */
        @JsonIgnore
        private final Set<String> submittedFields = new LinkedHashSet<>();

        /** 本行未识别的非法 JSON 属性名集合。 */
        @JsonIgnore
        private final Set<String> unknownFields = new LinkedHashSet<>();

        /**
         * 捕获未映射到可写属性的 JSON 键：只读展示键跳过，其余未知键登记拦截。
         *
         * <p>执行流程：步骤一 -> 命中只读展示白名单时忽略 -> 步骤二 -> 否则登记到 unknownFields。</p>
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

        /** 设置序号并标记已提交。 */
        public void setSortOrder(Integer sortOrder) {
            this.sortOrder = sortOrder;
            this.submittedFields.add(PROP_SORT_ORDER);
        }

        /** 设置登记名称并标记已提交。 */
        public void setName(String name) {
            this.name = name;
            this.submittedFields.add(PROP_NAME);
        }

        /** 设置公共文件 ID 并标记已提交。 */
        public void setFileId(Long fileId) {
            this.fileId = fileId;
            this.submittedFields.add(PROP_FILE_ID);
        }

        /** 设置图片竖向标志并标记已提交。 */
        public void setIsErect(Integer isErect) {
            this.isErect = isErect;
            this.submittedFields.add(PROP_IS_ERECT);
        }

        /** 设置备注并标记已提交。 */
        public void setRemark(String remark) {
            this.remark = remark;
            this.submittedFields.add(PROP_REMARK);
        }

        /**
         * 判断指定属性是否已在当前行显式提交。
         *
         * <p>执行流程：步骤一 -> 检查 submittedFields 是否包含目标属性名。</p>
         *
         * @param property 属性名常量
         * @return 已提交返回 {@code true}
         */
        public boolean hasSubmitted(String property) {
            return property != null && submittedFields.contains(property);
        }

        /**
         * 返回本行已提交可写属性集合只读视图。
         *
         * <p>执行流程：步骤一 -> 包装 submittedFields 为不可变集合返回。</p>
         *
         * @return 已提交属性名集合
         */
        public Set<String> submittedFields() {
            return Collections.unmodifiableSet(submittedFields);
        }

        /**
         * 返回本行未识别属性集合只读视图。
         *
         * <p>执行流程：步骤一 -> 包装 unknownFields 为不可变集合返回。</p>
         *
         * @return 未知属性名集合
         */
        public Set<String> unknownFields() {
            return Collections.unmodifiableSet(unknownFields);
        }
    }
}

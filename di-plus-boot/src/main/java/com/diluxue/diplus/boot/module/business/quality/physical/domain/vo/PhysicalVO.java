package com.diluxue.diplus.boot.module.business.quality.physical.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 单头及行独立授权。行属性使用主资源登记并在服务端逐项投影。 */
@Data
@FieldResource(value = "qualityPhysical", name = "理化待转与物测单", purpose = FieldResource.Purpose.OUTPUT)
public class PhysicalVO implements UserService.AuditRow, PageDesignService.Row {
    /** 单据键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;
    /** 更新版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;
    /** 主表动态值。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
    /** 单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String number;
    /** 来源类型。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类型", editable = true, order = 2)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String sourceType;
    /** 送检来源。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送检来源", editable = true, order = 3)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long sourceId;
    /** 管理端只读关联主单。仅当物测来源是制单配码、订单色行或采购行且已核验原单时返回。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty("sourceId")
    @Schema(hidden = true)
    private Long sourceDocumentId;
    /** 状态。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 4)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String status;
    /** 送检说明。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送检说明", editable = true, order = 5)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;
    /** 检测明细。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检测明细", editable = true, order = 6)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<Line> tests;
    /** 项目。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目", editable = true, order = 7)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonIgnore
    private Boolean testName;
    /** 下限。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "下限", editable = true, order = 8)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonIgnore
    private Boolean lowerLimit;
    /** 上限。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上限", editable = true, order = 9)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonIgnore
    private Boolean upperLimit;
    /** 实测。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实测", editable = true, order = 10)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonIgnore
    private Boolean measured;
    /** 报告图片。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报告图片", editable = true, order = 11)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonIgnore
    private Boolean reportImages;
    /** 判定。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "判定", editable = false, order = 12)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean passed;
    /** 预缩盘点。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "预缩盘点", editable = false, order = 13)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long countId;
    /** 创建时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 14)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime createTime;
    /** 创建人。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 15)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long createBy;
    /** 更新时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 16)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime updateTime;
    /** 更新人。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 17)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long updateBy;
    /** 送检原单摘要。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sourceId")
    private String sourceNumber;
    /** 盘点编号。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "countId")
    private String countNumber;
    /** 建档人姓名。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;
    /** 修改人姓名。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 来源已复核上游权限，订单色行及制单配码分别使用对应主单版本。 */
    public record Candidate(@SerializeAsString Long sourceId, Integer sourceVersion, String sourceNumber,
                            @JsonInclude(JsonInclude.Include.NON_NULL) @SerializeAsString @Schema(hidden = true) Long sourceDocumentId) {
        /** 没有独立来源主单时沿用原三项候选字段 -> 不重复或推测归属。 */
        public Candidate(Long sourceId, Integer sourceVersion, String sourceNumber) {
            // 普通送货、入库和检验候选不携带额外主键。
            this(sourceId, sourceVersion, sourceNumber, null);
        }
    }

    /** 只投影可见字段，文件仅提供预览。 */
    public record Line(@SerializeAsString Long rowKey, String testName, BigDecimal lowerLimit,
                       BigDecimal upperLimit, BigDecimal measured, Boolean passed, List<FileVO> reportImages,
                       Map<String, List<String>> rowExtensions) {}

    /** 限单据查看的审计摘要。 */
    public record History(LocalDateTime time, String action) {}

    /** 新增列独立授权，审核、盘点、编号和计算结果均不能直接写。 */
    @FieldResource(value = "qualityPhysicalCreate", name = "理化待转与物测单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 来源类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类型", editable = true, order = 1)
        private Boolean sourceType;
        /** 送检来源。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送检来源", editable = true, order = 2)
        private Boolean sourceId;
        /** 送检说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送检说明", editable = true, order = 3)
        private Boolean remark;
        /** 检测明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检测明细", editable = true, order = 4)
        private Boolean tests;
        /** 项目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目", editable = true, order = 5)
        private Boolean testName;
        /** 下限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "下限", editable = true, order = 6)
        private Boolean lowerLimit;
        /** 上限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上限", editable = true, order = 7)
        private Boolean upperLimit;
        /** 实测。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实测", editable = true, order = 8)
        private Boolean measured;
        /** 报告图片。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报告图片", editable = true, order = 9)
        private Boolean reportImages;
    }
}

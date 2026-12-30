package com.diluxue.diplus.boot.module.business.product.label.domain.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 打印单及逐行字段授权。
 *
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "productLabel", name = "条码打印单", purpose = FieldResource.Purpose.OUTPUT)
public class ProductLabelVO implements PageDesignService.Row {
    /** 主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long id;
    /** 版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer version;
    /** 打印单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "打印单号", editable = false, order = 3)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String number;
    /** 制单日期。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单日期", editable = true, order = 4)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate date;
    /** 备注。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 5)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;
    /** 审核状态。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核状态", editable = false, order = 6)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean approved;
    /** 累计模拟次数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "累计模拟次数", editable = false, order = 7)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer printCount;
    /** 本次审核后已模拟。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本次审核后已模拟", editable = false, order = 8)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean printed;
    /** 创建时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 9)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime createTime;
    /** 修改时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改时间", editable = false, order = 10)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime updateTime;
    /** 只提供有日志查询权的原单操作时间及动作。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateTime")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<History> history;

    /** 不含员工、请求或具体条码的操作摘要。 */
    public record History(LocalDateTime time, String operation) {}
    /** 打印明细。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "打印明细", editable = true, order = 11)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<Line> lines;
    /** 主单扩展。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 打印明细，来源名称按实时授权投影。 */
    @Data
    @FieldResource(value = "productLabelLine", name = "条码打印单·明细", purpose = FieldResource.Purpose.OUTPUT)
    public static class Line implements DetailColumn {
        /** 明细主键。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        private Long id;
        /** 条码规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条码规格", editable = true, order = 2)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        private Long skuId;
        /** 来源版本。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "skuId")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Integer skuVersion;
        /** 条码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条码", editable = false, order = 4)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String barcode;
        /** 款号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = false, order = 5)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String itemCode;
        /** 颜色。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 6)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String colorName;

        /** 标准颜色的只读来源键，未绑定、无权或失效不返回。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "colorName")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @Schema(hidden = true)
        private Long colorId;
        /** 尺码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = false, order = 7)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String sizeName;

        /** 标准尺码的只读来源键，未绑定、无权或失效不返回。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sizeName")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @Schema(hidden = true)
        private Long sizeId;
        /** 打印数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "打印数量", editable = true, order = 8)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Integer quantity;
        /** 明细扩展。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
    }

    /** 新增主单字段。 */
    @Data
    @FieldResource(value = "productLabelCreate", name = "条码打印单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 制单日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单日期", editable = true, order = 1)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Boolean date;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 2)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Boolean remark;
        /** 打印明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "打印明细", editable = true, order = 3)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Boolean lines;
    }

    /** 新增明细字段。 */
    @Data
    @FieldResource(value = "productLabelLineCreate", name = "条码打印单·明细·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class LineCreate {
        /** 条码规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条码规格", editable = true, order = 1)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Boolean skuId;
        /** 打印数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "打印数量", editable = true, order = 2)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Boolean quantity;
    }
}

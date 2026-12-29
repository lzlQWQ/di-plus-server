package com.diluxue.diplus.boot.module.business.cooperation.domain.bo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 调整审批的不可变快照。写入数据库 JSON 时将全部定点数按字符串存储，避免超过浮点有效位数。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
public record CooperationAdjustmentBO(String contractText, List<Installment> installments, List<Line> lines,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal oldExtraFee,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal extraFee,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal oldTotalAmount,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal totalAmount,
        Set<String> changedFields, List<Breakdown> breakdowns, List<Fee> fees, List<Long> contractFiles) {

    /** 兼容旧申请 JSON -> 无费用拆分和文件引用时按空集合处理，原单费用仍保留。 */
    public CooperationAdjustmentBO {
        fees = fees == null ? List.of() : fees;
        contractFiles = contractFiles == null ? List.of() : contractFiles;
    }

    /** 沿用未变动行已确认的工序，便于下次调整查得完整有效拆价。 */
    public record Breakdown(@SerializeAsString Long lineId, List<Craft> crafts) {}

    /** 申请保存时只冻结行身份。动态值分开存储，仅向已授权的响应副本装填。 */
    public sealed interface AdjustmentRow extends DetailColumn permits Craft, Installment, Fee {
        Long id();
        Map<String,List<String>> rowExtensions();

        default Long getId() { return id(); }
        default Map<String,List<String>> getRowExtensions() { return rowExtensions(); }
        default void setRowExtensions(Map<String,List<String>> values) {
            rowExtensions().clear();
            rowExtensions().putAll(values);
        }
    }

    /** 单行产出工序拆价，名称作为本次合同的工序文本快照。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Craft(@NotBlank @Size(max = 80) String name,
            @NotNull @PositiveOrZero @Digits(integer = 18, fraction = 8)
            @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal price, @Positive @SerializeAsString Long id,
            @JsonInclude(JsonInclude.Include.NON_EMPTY) @Size(max = 100) Map<String,List<String>> rowExtensions)
            implements AdjustmentRow {
        public Craft(String name, BigDecimal price) { this(name, price, null, null); }
        public Craft { rowExtensions = rowExtensions == null ? new LinkedHashMap<>() : new LinkedHashMap<>(rowExtensions); }
    }

    /** 费用行的业务金额与动态列分开保存，整组金额等于加工单单头费用。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Fee(@NotBlank @Size(max = 80) String name,
            @NotNull @Positive @Digits(integer = 18, fraction = 8)
            @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal amount, @Size(max = 200) String note,
            @Positive @SerializeAsString Long id,
            @JsonInclude(JsonInclude.Include.NON_EMPTY) @Size(max = 100) Map<String,List<String>> rowExtensions)
            implements AdjustmentRow {
        /** 复制可编辑值 -> 保存动态列后可安全移除快照中的原文。 */
        public Fee {
            rowExtensions = rowExtensions == null ? new LinkedHashMap<>() : new LinkedHashMap<>(rowExtensions);
        }
    }

    /** 付款计划。日期按 ISO 年月日保存，提交和审核时按真实日历验证。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Installment(@NotBlank @Size(min = 10, max = 10) String date,
            @NotNull @Positive @Digits(integer = 18, fraction = 8)
            @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal amount, @Size(max = 200) String note,
            @Positive @SerializeAsString Long id,
            @JsonInclude(JsonInclude.Include.NON_EMPTY) @Size(max = 100) Map<String,List<String>> rowExtensions,
            @Positive @SerializeAsString Long currencyId, @Null String currencyName,
            @Null @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal rate,
            @Null @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal foreignAmount)
            implements AdjustmentRow {
        /** 无币种的历史分期 -> 保持原有本位币金额。 */
        public Installment(String date, BigDecimal amount, String note, Long id, Map<String,List<String>> rowExtensions) {
            this(date, amount, note, id, rowExtensions, null, null, null, null);
        }
        public Installment(String date, BigDecimal amount, String note) { this(date, amount, note, null, null); }
        public Installment { rowExtensions = rowExtensions == null ? new LinkedHashMap<>() : new LinkedHashMap<>(rowExtensions); }
    }

    /** 以原单行主键为唯一定位条件，不依赖展示顺序。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Line(@SerializeAsString Long lineId,
            @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal oldQuantity,
            @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal quantity,
            @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal oldPrice,
            @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal price, List<Craft> crafts, Boolean craftPatch) {
        public Line(Long lineId, BigDecimal oldQuantity, BigDecimal quantity, BigDecimal oldPrice,
                    BigDecimal price, List<Craft> crafts) {
            this(lineId, oldQuantity, quantity, oldPrice, price, crafts, null);
        }
    }
}

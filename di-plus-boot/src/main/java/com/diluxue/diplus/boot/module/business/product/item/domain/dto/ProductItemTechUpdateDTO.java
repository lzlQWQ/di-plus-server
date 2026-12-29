package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import java.io.IOException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 单组整表提交。原行未带的字段保留，删除整行时省略该行。 */
@Data
public class ProductItemTechUpdateDTO {
    /** 本组上一次读取的版本。 */
    @NotNull @PositiveOrZero
    private Integer version;
    /** 已排序行，空列表表示删除全组。 */
    @NotNull @Size(max = 200)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull @Valid Row> rows;

    /** 保留最小用量的十进制写法，不以科学计数法或浮点数往返前端。 */
    public static final class DecimalText extends JsonSerializer<BigDecimal> {
        @Override
        public void serialize(BigDecimal value, JsonGenerator output, SerializerProvider provider) throws IOException {
            output.writeString(value.stripTrailingZeros().toPlainString());
        }
    }

    /** 拒绝 Jackson 将 1.5 件静默截断成 1 件。保留表格传来的十进制整数字符串。 */
    public static final class BoxPieces extends JsonDeserializer<Integer> {
        @Override
        public Integer deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            if (parser.hasToken(JsonToken.VALUE_NUMBER_INT)) return parser.getIntValue();
            if (parser.hasToken(JsonToken.VALUE_STRING) && parser.getText().matches("[0-9]{1,6}")) {
                return Integer.valueOf(parser.getText());
            }
            return context.reportInputMismatch(Integer.class, "每箱件数必须为 1 至 999999 的整数");
        }
    }

    /** 每组仅接受其字段清单中的非空值，显式清空使用 clearFields。 */
    @Data
    public static class Row implements DetailColumn {
        /** 既有行主键，新增不传。 */
        @Positive @SerializeAsString
        private Long id;
        /** 配色方案。 */
        @Size(max = 120)
        private String schemeName;
        /** 款号用料行。 */
        @Positive @SerializeAsString
        private Long materialLineId;
        /** 款色编码。 */
        @Size(max = 80)
        private String styleColor;
        /** 款码编码。 */
        @Size(max = 80)
        private String styleSize;
        /** 物料色号。 */
        @Size(max = 160)
        private String colorNumber;
        /** 物料规格。 */
        @Size(max = 100)
        private String specName;
        /** 单耗。 */
        @JsonSerialize(using = DecimalText.class)
        @Positive @Digits(integer = 12, fraction = 8)
        private BigDecimal quantity;
        /** 损耗率（%）。 */
        @JsonSerialize(using = DecimalText.class)
        @PositiveOrZero @DecimalMax("100") @Digits(integer = 3, fraction = 8)
        private BigDecimal lossRate;
        /** 单价。 */
        @JsonSerialize(using = DecimalText.class)
        @PositiveOrZero @Digits(integer = 14, fraction = 4)
        private BigDecimal price;
        /** 名称。 */
        @Size(max = 120)
        private String name;
        /** 洗唛编码。 */
        @Size(max = 80)
        private String code;
        /** 国家地区。 */
        @Size(max = 100)
        private String country;
        /** 配发件数，精确接收十进制整数，避免浮点输入静默截断。 */
        @JsonSerialize(using = DecimalText.class)
        @PositiveOrZero @Digits(integer = 10, fraction = 0) @DecimalMax("4294967295")
        private BigDecimal issueQty;
        /** 所属套装组成行主键，标准包装主行不传。 */
        @Positive @SerializeAsString
        private Long packPartId;
        /** 洗涤图示名称。 */
        @Size(max = 120)
        private String washSymbol;
        /** 面料成分。 */
        @Size(max = 300)
        private String composition;
        /** 英文品名。 */
        @Size(max = 200)
        private String englishName;
        /** 报关单位。 */
        @Size(max = 40)
        private String customsUnit;
        /** 吊牌费率（%）。 */
        @JsonSerialize(using = DecimalText.class)
        @PositiveOrZero @Digits(integer = 6, fraction = 6)
        private BigDecimal tagRate;
        /** 报关换算公式。 */
        @Size(max = 300)
        private String formula;
        /** 制版日期。 */
        private LocalDate paperDate;
        /** 纸样原文件。 */
        @Pattern(regexp = "[1-9][0-9]{0,18}")
        private String paperFile;
        /** 关联纸样。 */
        @Positive @SerializeAsString
        private Long paperId;
        /** 图样工艺要求。 */
        @Size(max = 300)
        private String processRemark;
        /** 图片文件。 */
        @Pattern(regexp = "[1-9][0-9]{0,18}")
        private String picture;
        /** 每箱件数。 */
        @JsonDeserialize(using = BoxPieces.class)
        @Positive @Max(999999)
        private Integer pieces;
        /** 箱长（厘米）。 */
        @JsonSerialize(using = DecimalText.class)
        @Positive @Digits(integer = 6, fraction = 3)
        private BigDecimal boxLength;
        /** 箱宽（厘米）。 */
        @JsonSerialize(using = DecimalText.class)
        @Positive @Digits(integer = 6, fraction = 3)
        private BigDecimal boxWidth;
        /** 箱高（厘米）。 */
        @JsonSerialize(using = DecimalText.class)
        @Positive @Digits(integer = 6, fraction = 3)
        private BigDecimal boxHeight;
        /** 空箱重量（千克）。 */
        @JsonSerialize(using = DecimalText.class)
        @PositiveOrZero @Digits(integer = 8, fraction = 4)
        private BigDecimal boxWeight;
        /** 箱内净重（千克）。 */
        @JsonSerialize(using = DecimalText.class)
        @PositiveOrZero @Digits(integer = 8, fraction = 4)
        private BigDecimal netWeight;
        /** 备注。 */
        @Size(max = 300)
        private String remark;
        /** 尺寸单位。 */
        @Pattern(regexp = "cm|in")
        private String measureUnit;
        /** 实测尺寸。 */
        @JsonSerialize(using = DecimalText.class)
        @Positive @Digits(integer = 8, fraction = 4)
        private BigDecimal measureValue;
        /** 正公差。 */
        @JsonSerialize(using = DecimalText.class)
        @PositiveOrZero @Digits(integer = 8, fraction = 4)
        private BigDecimal positiveError;
        /** 负公差。 */
        @JsonSerialize(using = DecimalText.class)
        @PositiveOrZero @Digits(integer = 8, fraction = 4)
        private BigDecimal negativeError;
        /** 洗后尺寸。 */
        @JsonSerialize(using = DecimalText.class)
        @PositiveOrZero @Digits(integer = 8, fraction = 4)
        private BigDecimal washValue;
        /** 原始尺寸。 */
        @JsonSerialize(using = DecimalText.class)
        @PositiveOrZero @Digits(integer = 8, fraction = 4)
        private BigDecimal originalValue;
        /** 客户尺寸。 */
        @JsonSerialize(using = DecimalText.class)
        @PositiveOrZero @Digits(integer = 8, fraction = 4)
        private BigDecimal customerValue;
        /** 前档差。 */
        @JsonSerialize(using = DecimalText.class)
        @Digits(integer = 8, fraction = 4)
        private BigDecimal stepBefore;
        /** 后档差。 */
        @JsonSerialize(using = DecimalText.class)
        @Digits(integer = 8, fraction = 4)
        private BigDecimal stepAfter;
        /** 逐码档差。 */
        @JsonSerialize(using = DecimalText.class)
        @Digits(integer = 8, fraction = 4)
        private BigDecimal stepOverride;
        /** 量体姓名。 */
        @Size(max = 80)
        private String personName;
        /** 工号。 */
        @Size(max = 80)
        private String personCode;
        /** 部门。 */
        @Size(max = 100)
        private String departmentName;
        /** 内部裁剪号。 */
        @Size(max = 50)
        private String internalCutNo;
        /** 配套号。 */
        @Size(max = 50)
        private String matchNo;
        /** 部门号。 */
        @Size(max = 50)
        private String deptNo;
        /** 裁剪号。 */
        @Size(max = 50)
        private String cutNo;
        /** 性别。 */
        @Size(max = 4)
        private String sex;
        /** 配置。 */
        @Size(max = 50)
        private String deploy;
        /** 客户尺寸原文。 */
        @Size(max = 50)
        private String sizeText;
        /** 面积。 */
        @JsonSerialize(using = DecimalText.class)
        @PositiveOrZero @Digits(integer = 8, fraction = 4)
        private BigDecimal fillArea;
        /** 充绒系数。 */
        @JsonSerialize(using = DecimalText.class)
        @PositiveOrZero @Digits(integer = 8, fraction = 4)
        private BigDecimal fillRate;
        /** 需要显式清空的字段名。 */
        @Size(max = 14)
        private List<@NotBlank @Size(max = 32) String> clearFields;
        /** 动态列的值由页面设计服务按权限处理。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @JsonInclude(JsonInclude.Include.NON_EMPTY)
        private Map<String, List<String>> rowExtensions;
    }
}

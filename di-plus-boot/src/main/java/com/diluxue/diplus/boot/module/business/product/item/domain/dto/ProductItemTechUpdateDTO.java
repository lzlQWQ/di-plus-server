package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import java.io.IOException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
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
        /** 图片文件。 */
        @Pattern(regexp = "[1-9][0-9]{0,18}")
        private String picture;
        /** 备注。 */
        @Size(max = 300)
        private String remark;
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

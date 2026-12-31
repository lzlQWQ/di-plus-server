package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import lombok.Data;

/** 款号面辅料输入。只接收来源标识和款号自有信息，快照内容由服务端复制。 */
@Data
public class ProductMaterialDTO implements DetailColumn {
    /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
    @lombok.EqualsAndHashCode.Exclude
    @lombok.ToString.Exclude
    private java.util.Map<String,java.util.List<String>> rowExtensions;

    @SerializeAsString @Positive
    private Long id;
    /** 复制既有款号用料时引用原行，禁止客户端回写快照正文。 */
    @SerializeAsString @Positive
    private Long fromLineId;
    @SerializeAsString @NotNull @Positive
    private Long materialId;
    @NotNull @PositiveOrZero
    private Integer sourceVersion;
    /** 每款最多一条主面料。 */
    private Boolean primaryFlag;
    @Size(max = 120)
    private String usageName;
    @Positive @Digits(integer = 12, fraction = 8)
    private BigDecimal quantity;
    @Size(max = 300)
    private String remark;
    /** 实际使用的物料规格。 */
    @Size(max = 100)
    private String specName;
    /** 物料色号。 */
    @Size(max = 160)
    private String colorNumber;
    /** 替代色按 productMaterialConfirmation 授权，未提交时保留原值。 */
    @Size(max = 160)
    private String alternateColor;
    @com.fasterxml.jackson.annotation.JsonIgnore
    private boolean alternateSubmitted;

    /** 仅档案接收服务可填写来源用料的历史克重和成分。保留显式空值，普通表单不能提交。 */
    @com.fasterxml.jackson.annotation.JsonIgnore
    @lombok.ToString.Exclude
    private java.util.Map<String, String> archiveValues;

    public void setAlternateColor(String value) {
        alternateColor = value;
        alternateSubmitted = true;
    }
    /** 款色编码。 */
    @Size(max = 80)
    private String styleColor;
    /** 款码编码。 */
    @Size(max = 80)
    private String styleSize;
    /** 用料损耗率。 */
    @PositiveOrZero @Digits(integer = 4, fraction = 8)
    private BigDecimal lossRate;

}

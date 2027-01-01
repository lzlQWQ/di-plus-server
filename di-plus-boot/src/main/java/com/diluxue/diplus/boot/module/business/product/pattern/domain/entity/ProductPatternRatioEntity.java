package com.diluxue.diplus.boot.module.business.product.pattern.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 同一版单按本款尺码主键唯一，清除后保留原行用于同键恢复。
 * @author Codex
 * @since 2027/01/01
 */
@Data
@TableName("product_pattern_size_ratio")
@EqualsAndHashCode(callSuper = true)
public class ProductPatternRatioEntity extends BaseEntity {
    /** 系数行主键，也是动态明细的稳定行键。 */
    @TableId
    private Long id;
    /** 仅指向 PATTERN，不能绑定工艺库。 */
    private Long patternId;
    /** 款号自己的尺码行，不是标准尺码主键。 */
    private Long itemSizeId;
    /** 初次登记或恢复时的本款尺码编码。 */
    private String sizeCode;
    /** 初次登记或恢复时的本款尺码名称。 */
    private String sizeName;
    /** 单尺码系数，保留四位小数，零为有效值。 */
    private BigDecimal coefficient;
    /** 登记时在本款尺码中的位置，从一开始。 */
    private Integer sortOrder;
    /** 清除、恢复和更改均须匹配原行版本。 */
    @Version
    private Integer version;
    /** 已清除的行不能用于展示合计或阻止款码变动。 */
    @TableLogic
    private Boolean deleted;

    /** 仅供主单审计比较，不含内部主键、行版本及动态字段。 */
    public record Value(String sizeCode, String sizeName, String coefficient) {}
}

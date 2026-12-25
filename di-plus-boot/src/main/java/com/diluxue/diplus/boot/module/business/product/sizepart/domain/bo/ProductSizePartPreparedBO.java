package com.diluxue.diplus.boot.module.business.product.sizepart.domain.bo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 尺寸部位档案导入整批校验转换后的内部准备对象（不对外绑定）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProductSizePartPreparedBO {

    /** 原始 Excel 物理行号。 */
    private Integer rowNumber;

    /** 已解析的所属尺寸部位分类 ID。 */
    @SerializeAsString
    private Long categoryId;

    /** 所属分类编码（用于事务内重新核验与报错上下文）。 */
    private String categoryCode;

    /** 是否由服务端在保存阶段自动发 ZP 码。 */
    private boolean autoCode;

    /** 手填或导入的尺寸部位编码（autoCode=true 时为空）。 */
    private String code;

    /** 规范化后的尺寸部位名称。 */
    private String name;

    /** 计量单位（默认 cm）。 */
    private String unit;

    /** 测量方法（非空默认空串）。 */
    private String measureMethod;

    /** 正误差（可空，允许负值）。 */
    private BigDecimal positiveError;

    /** 负误差（可空，允许负值）。 */
    private BigDecimal negativeError;

    /** 误差文本（非空默认空串）。 */
    private String errorText;

    /** 允许公差（非空默认空串）。 */
    private String permissibleTolerance;

    /** 前跳规则（可空，允许负值）。 */
    private BigDecimal preSkipRule;

    /** 后跳规则（可空，允许负值）。 */
    private BigDecimal nextSkipRule;

    /** 位置备注（非空默认空串）。 */
    private String locationRemark;

    /**
     * 启用状态（0 停用、1 启用）。
     *
     * @see ProductArchiveEnums.EnableStatus
     */
    private Integer status;
}

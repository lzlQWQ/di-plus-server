package com.diluxue.diplus.boot.module.business.mps.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.util.List;
import java.util.Map;

/** 配码分单明细。 */
@Getter
@Setter
@TableName(value = "mps_line", autoResultMap = true)
public class MpsLine extends BaseEntity implements DetailColumn {
    /** 主键。 */
    @TableId
    public Long id;
    /** 制单。 */
    public Long orderId;
    /** 来源行。 */
    public Long productionLineId;
    /** 款号。 */
    public Long itemId;
    /** 行号。 */
    public Integer seq;
    /** 本次件数。 */
    public BigDecimal quantity;
    /** 款号编码。 */
    public String itemCode;
    /** 款名。 */
    public String itemName;
    /** PO。 */
    public String po;
    /** 颜色。 */
    public String color;
    /** 尺码。 */
    public String sizeName;
    /** 行备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String lineRemark;
    /** 配码所属的原套装款号，与实际生产的子款分别校验范围。 */
    public Long setItemId;
    /** 下达时唯一匹配的套装规格。 */
    public Long setSkuId;
    /** 下达时对应的子款规格。 */
    public Long childSkuId;
    /** 下达时的用量，原订单套数乘用量得到子件数。 */
    public Integer piecesPerSet;
    /** 乐观锁版本。 */
    @Version
    public Integer version;
    /** 逻辑删除。 */
    @TableLogic
    public Boolean deleted;
    /** 扩展值在动态字段服务中存储。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Map<String, List<String>> rowExtensions;
}

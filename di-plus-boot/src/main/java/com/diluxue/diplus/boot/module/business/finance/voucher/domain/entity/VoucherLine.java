package com.diluxue.diplus.boot.module.business.finance.voucher.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 记账凭证分录，由服务层执行字段投影。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("finance_voucher_line")
public class VoucherLine extends BaseEntity implements DetailColumn {
    /** 主键。 */
    @TableId
    public Long id;
    /** 凭证。 */
    public Long documentId;
    /** 分录行序。 */
    public Integer seq;
    /** 科目。 */
    public Long subjectId;
    /** 借方金额。 */
    public BigDecimal debit;
    /** 贷方金额。 */
    public BigDecimal credit;
    /** 分录摘要。 */
    public String memo;
    /** 乐观锁版本。 */
    @Version
    public Integer version;
    /** 逻辑删除。 */
    @TableLogic
    public Boolean deleted;
    /** 公司配置的扩展列由页面设计模块负责保存。 */
    @TableField(exist=false)
    public Map<String,List<String>> rowExtensions;
}

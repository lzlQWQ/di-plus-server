package com.diluxue.diplus.boot.module.business.finance.voucher.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

/** 财务账套、制证模板与凭证，由服务层执行字段投影。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("finance_voucher")
public class VoucherEntity extends BaseEntity implements PageDesignService.Row {
    /** 主键。 */
    @TableId
    public Long id;
    /** 页面类型。 */
    public String kind;
    /** 统一编号。 */
    public String number;
    /** 凭证或配置状态。 */
    public String status;
    /** 账套或模板名称。 */
    public String name;
    /** 凭证建档部门。 */
    public Long departmentId;
    /** 账套。 */
    public Long bookId;
    /** 来源类型。 */
    public String sourceType;
    /** 借方科目。 */
    public Long debitId;
    /** 贷方科目。 */
    public Long creditId;
    /** 应付对账可指定独立调价差额科目。 */
    public Long adjustmentId;
    /** 制证模板。 */
    public Long templateId;
    /** 原单。 */
    public Long sourceId;
    /** 制证时原单版本。 */
    public Integer sourceVersion;
    /** 外来凭证号。 */
    public String externalNo;
    /** 记账日期。 */
    public LocalDate date;
    /** 本币合计。 */
    public BigDecimal amount;
    /** 备注或摘要。 */
    public String remark;
    /** 模拟上传次数。 */
    public Integer attempts;
    /** 模拟失败原因。 */
    public String failure;
    /** 乐观锁版本。 */
    @Version
    public Integer version;
    /** 逻辑删除。 */
    @TableLogic
    public Boolean deleted;
    /** 公司配置的扩展列由页面设计模块负责保存。 */
    @TableField(exist=false)
    public Map<String,List<String>> extensions;
    /** 原单占用仅随凭证生成，不接收客户端修改。 */
    @TableField(exist=false)
    public List<VoucherSourceEntity> sources;
    /** 明细工作簿按已授权父单读取。 */
    @TableField(exist=false)
    public List<VoucherLine> lines;
}

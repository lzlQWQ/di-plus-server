package com.diluxue.diplus.boot.module.business.finance.importbill.domain.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 进口单。独占的报关和装箱信息随主单版本保存，活跃入库占用和费用来源另按实际主键登记。
 * @author DiPlus
 * @since 2026/12/31
 */
@Getter
@Setter
@TableName(value = "finance_import_bill", autoResultMap = true)
public class ImportBillEntity extends BaseEntity {
    /** 进口单主键。 */
    @TableId
    public Long id;
    /** 创建人当时所在部门。 */
    public Long departmentId;
    /** 自动生成的单号。 */
    public String number;
    /** 草稿、已审核或已作废。 */
    public String status;
    /** 填单日期。 */
    public LocalDate billDate;
    /** 船名航次或航班。 */
    public String voyage;
    /** 起运港。 */
    public Long departurePortId;
    /** 到达港。 */
    public Long arrivalPortId;
    /** 预计离港。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public LocalDate etd;
    /** 预计抵港。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public LocalDate eta;
    /** 报关单号。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String customsNumber;
    /** 报关日期。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public LocalDate declarationDate;
    /** 备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String remark;
    /** 报关明细。仅存核对所需的来源版本、批次、数量和本单申报资料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(value = "declarations", typeHandler = JacksonTypeHandler.class)
    public List<Line> lines;
    /** 最近一次有效审核的时间。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public LocalDateTime approvedTime;
    /** 乐观锁。 */
    @Version
    public Integer version;
    /** 历史主单永久保留，作废不删除。 */
    @TableLogic
    public Boolean deleted;

    /** 申报数量与入库数量单位可不同。十进制按字符串写入 JSON，避免浮点精度损失。 */
    public record Line(Long sourceId, Integer sourceVersion, String sourceBatch,
                       @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal sourceQty, String customsCode, String customsName, String reportUnit,
                       @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal declareQty,
                       String declareCurrency, @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal declarePrice,
                       List<Packing> packing) {}

    /** 同一批次可以分到多个箱号，体积为本批次在该箱中占用的立方米。 */
    public record Packing(String containerNo, String blNo, Integer boxQty,
                          @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal volume,
                          @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal grossWeight,
                          @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal netWeight) {}
}

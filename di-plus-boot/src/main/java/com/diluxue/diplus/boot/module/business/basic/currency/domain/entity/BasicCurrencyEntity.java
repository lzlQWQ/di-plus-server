package com.diluxue.diplus.boot.module.business.basic.currency.domain.entity;

import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import java.time.LocalDate;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 币种档案持久化记录。
 * @author Codex
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "basic_currency", autoResultMap = true)
public class BasicCurrencyEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 币种编码。 */
    @DataChangeLogFieldLabel("币种编码")
    private String code;

    /** 币种名称。 */
    @DataChangeLogFieldLabel("币种名称")
    private String name;

    /** 符号。 */
    @DataChangeLogFieldLabel("符号")
    private String symbol;

    /** 本位币。 */
    @DataChangeLogFieldLabel("本位币")
    private Boolean baseFlag;

    /** 汇率。 */
    @DataChangeLogFieldLabel("汇率")
    private BigDecimal exchangeRate;

    /** 汇率类型。 */
    @DataChangeLogFieldLabel("汇率类型")
    private String exchangeRateType;

    /** 买入汇率。 */
    @DataChangeLogFieldLabel("买入汇率")
    private BigDecimal inExchangeRate;

    /** 卖出汇率。 */
    @DataChangeLogFieldLabel("卖出汇率")
    private BigDecimal outExchangeRate;

    /** 生效日期。 */
    @DataChangeLogFieldLabel("生效日期")
    private LocalDate beginDate;

    /** 截止日期。 */
    @DataChangeLogFieldLabel("截止日期")
    private LocalDate endDate;

    /** 版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;

    @DataChangeLogFieldLabel("默认币种")
    private Boolean defaultFlag;

    @DataChangeLogFieldLabel("汇率所属本位币")
    private Long standardId;
}

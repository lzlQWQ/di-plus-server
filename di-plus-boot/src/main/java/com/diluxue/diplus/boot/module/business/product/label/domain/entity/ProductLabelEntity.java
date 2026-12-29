package com.diluxue.diplus.boot.module.business.product.label.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;
import com.baomidou.mybatisplus.annotation.TableLogic;

/**
 * 条码打印单及模拟状态。
 *
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName("product_label")
public class ProductLabelEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    private Long id;
    /** 版本。 */
    @Version
    private Integer version;
    /** 打印单号。 */
    private String number;
    /** 制单日期。 */
    private LocalDate date;
    /** 备注。 */
    private String remark;
    /** 审核状态。 */
    private Boolean approved;
    /** 累计模拟次数。 */
    private Integer printCount;
    /** 本次审核后已模拟。 */
    private Boolean printed;
    /** 归属部门。 */
    private Long departmentId;
    /** 逻辑删除标记。 */
    @TableLogic
    private Boolean deleted;
}

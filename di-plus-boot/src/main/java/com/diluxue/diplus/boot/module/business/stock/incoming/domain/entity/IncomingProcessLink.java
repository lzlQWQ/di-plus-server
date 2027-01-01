package com.diluxue.diplus.boot.module.business.stock.incoming.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;

/**
 * 客供来料工序明细随主单版本维护，工序名称与编码取正式选用时的档案。
 * @author DiPlus
 * @since 2026/12/31
 */
@Getter
@Setter
@TableName("stock_incoming_process")
public class IncomingProcessLink extends BaseEntity {
    /** 独立明细主键，禁止用档案键或来料键代替。 */
    @TableId
    private Long id;
    /** 当前做板、直收或下游单据主键。 */
    private Long incomingId;
    /** 引用专用来料加工工序档案。 */
    private Long processId;
    /** 选用时的档案版本，转单保留该版本。 */
    private Integer processVersion;
    /** 选用时档案编码。 */
    private String processCode;
    /** 选用时档案名称。 */
    private String processName;
    /** 多道工序的先后次序，起始为一。 */
    @TableField("sequence_no")
    private Integer position;
    /** 草稿更换工序后保留旧行，普通读取自动排除。 */
    @TableLogic
    private Boolean deleted;
}

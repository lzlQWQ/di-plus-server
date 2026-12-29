package com.diluxue.diplus.boot.module.business.basic.pallet.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 托盘当前占用的封箱记录，卸盘时释放箱号。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("basic_pallet_line")
public class PalletLineEntity extends BaseEntity {
    /** 雪花主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 所属托盘。 */
    @DataChangeLogFieldLabel("所属托盘")
    @SerializeAsString
    private Long palletId;

    /** 装箱记录。 */
    @DataChangeLogFieldLabel("装箱记录")
    @SerializeAsString
    private Long boxId;

    /** 箱码。 */
    @DataChangeLogFieldLabel("箱码")
    private String boxCode;

    /** 件数。 */
    @DataChangeLogFieldLabel("件数")
    private Integer quantity;

    /** 并发校验版本。 */
    @Version
    private Integer version;
}

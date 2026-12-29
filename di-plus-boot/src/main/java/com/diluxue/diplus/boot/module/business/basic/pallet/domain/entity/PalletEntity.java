package com.diluxue.diplus.boot.module.business.basic.pallet.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 托盘档案，装卸与汇总始终在同一事务更新。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("basic_pallet")
public class PalletEntity extends BaseEntity {
    /** 雪花主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 托盘编码。 */
    @DataChangeLogFieldLabel("托盘编码")
    private String code;

    /** 自动编码。 */
    @DataChangeLogFieldLabel("自动编码")
    private Boolean autoCode;

    /** 托盘名称。 */
    @DataChangeLogFieldLabel("托盘名称")
    private String name;

    /** 所属部门。 */
    @DataChangeLogFieldLabel("所属部门")
    @SerializeAsString
    private Long departmentId;

    /** 仓库。 */
    @DataChangeLogFieldLabel("仓库")
    @SerializeAsString
    private Long warehouseId;

    /** 库位。 */
    @DataChangeLogFieldLabel("库位")
    @SerializeAsString
    private Long locationId;

    /** 箱数。 */
    @DataChangeLogFieldLabel("箱数")
    private Integer boxCount;

    /** 件数。 */
    @DataChangeLogFieldLabel("件数")
    private Integer quantity;

    /** 备注。 */
    @DataChangeLogFieldLabel("备注")
    private String remark;

    /** 并发校验版本。 */
    @Version
    private Integer version;

    /** 删除保留历史，释放活动编码与库位。 */
    @TableLogic
    private Boolean deleted;
}

package com.diluxue.diplus.boot.module.business.sales.packaging.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;

/**
 * 仅启用成功时追加的不可变方案和计价凭据，按方案版本唯一。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName(value = "sales_packaging_history", autoResultMap = true)
public class PackagingSnapshotEntity extends BaseEntity {
    /** 快照记录主键。 */
    @TableId
    private Long id;
    /** 方案主键。 */
    private Long packagingId;
    /** 启用完成后的方案版本。 */
    private Integer schemeVersion;
    /** 原始业务值，禁止把动态值、人员名称或订单资料写入。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private PackagingEntity content;
}

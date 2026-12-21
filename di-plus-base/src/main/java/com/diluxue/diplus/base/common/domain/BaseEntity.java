package com.diluxue.diplus.base.common.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * 所有持久化实体的公共审计字段。
 */
@Data
@NoArgsConstructor
@SuperBuilder
public class BaseEntity {

    /** 创建人用户id */
    @DataChangeLogFieldLabel("创建人")
    @TableField(fill = FieldFill.INSERT)
    @SerializeAsString
    private Long createBy;

    /** 创建时间 */
    @DataChangeLogFieldLabel("创建时间")
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 修改人用户id */
    @DataChangeLogFieldLabel("更新人")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    @SerializeAsString
    private Long updateBy;

    /** 修改时间 */
    @DataChangeLogFieldLabel("更新时间")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}

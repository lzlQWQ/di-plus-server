package com.diluxue.diplus.boot.module.system.position.domain.entity;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

import lombok.Data;

/**
 * 职务表 实体类
 *
 * @author lzl
 * @date 2026-08-19
 */

@Data
@NoArgsConstructor
@SuperBuilder
@TableName("position")
public class PositionEntity extends BaseEntity {

    /**
     * 职务ID
     */
    @TableId
    @SerializeAsString
    private Long id;

    /**
     * 职务名称
     */
    private String positionName;

    /**
     * 职级
     */
    private String positionLevel;

    /**
     * 排序
     */
    private Integer sort;

    /**
     * 备注
     */
    private String remark;

    private Integer deleted;

    /**
     * 创建时间
     */

    /**
     * 更新时间
     */

}

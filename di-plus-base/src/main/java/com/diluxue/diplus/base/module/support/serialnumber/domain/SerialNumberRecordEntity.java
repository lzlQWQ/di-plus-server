package com.diluxue.diplus.base.module.support.serialnumber.domain;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import com.diluxue.diplus.base.common.domain.BaseEntity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 单据序列号 表结构
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@TableName("serial_number_record")
public class SerialNumberRecordEntity extends BaseEntity {

    /**
     * 单号id
     */
    @TableId
    @SerializeAsString
    private Long id;

    /**
     * 单号id（关联 serial_number.id）
     */
    @SerializeAsString
    private Integer serialNumberId;

    /**
     * 记录日期
     */
    private LocalDate recordDate;

    /**
     * 最后更新值
     */
    private Long lastNumber;

    /**
     * 上次生成时间
     */
    private LocalDateTime lastTime;

    /**
     * 数量
     */
    private Long count;

    /**
     * 逻辑删除标记，0 表示有效，1 表示已删除。
     */
    private Integer deleted;



}

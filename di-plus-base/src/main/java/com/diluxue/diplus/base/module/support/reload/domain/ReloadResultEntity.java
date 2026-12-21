package com.diluxue.diplus.base.module.support.reload.domain;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * reload结果 <br>
 * reload_result 数据表 实体类
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@NoArgsConstructor
@SuperBuilder
@TableName("reload_result")
public class ReloadResultEntity extends BaseEntity {

    /**
     * 主键
     */
    @TableId
    @SerializeAsString
    private Long id;

    /**
     * 加载项标签（业务唯一键）
     */
    private String tag;

    /**
     * 运行标识
     */
    private String identification;

    /**
     * 参数
     */
    private String args;

    /**
     * 运行结果
     */
    private Boolean result;

    /**
     * 异常
     */
    private String exception;

    /**
     * 逻辑删除标记，0 表示有效，1 表示已删除。
     */
    private Integer deleted;

    /**
     * 创建时间
     */


}

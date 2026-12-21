package com.diluxue.diplus.base.module.support.changelog.domain.entity;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 系统更新日志
 *
 * @author lzl
 * @date 2026-08-19
 */

@Data
@NoArgsConstructor
@SuperBuilder
@TableName("change_log")
public class ChangeLogEntity extends BaseEntity {

    /**
     * 更新日志id
     */
    @TableId
    @SerializeAsString
    private Long id;

    /**
     * 版本
     */
    private String updateVersion;

    /**
     * 更新类型:[1:特大版本功能更新;2:功能更新;3:bug修复]
     */
    private Integer type;

    /**
     * 发布人
     */
    private String publishAuthor;

    /**
     * 发布日期
     */
    private LocalDate publicDate;

    /**
     * 更新内容
     */
    private String content;

    /**
     * 跳转链接
     */
    private String link;

    /**
     * 逻辑删除标记，0 表示有效，1 表示已删除。
     */
    private Integer deleted;

    /**
     * 创建时间
     */

    /**
     * 更新时间
     */

}

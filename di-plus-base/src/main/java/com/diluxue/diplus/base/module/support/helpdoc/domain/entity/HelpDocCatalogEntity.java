package com.diluxue.diplus.base.module.support.helpdoc.domain.entity;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import com.diluxue.diplus.base.common.domain.BaseEntity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * 帮助文档的 类型
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@TableName("help_doc_catalog")
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class HelpDocCatalogEntity extends BaseEntity {

    /** 帮助文档分类主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /**
     * 名称
     */
    private String name;

    /**
     * 父id
     */
    @SerializeAsString
    private Long parentId;

    /**
     * 排序
     */
    private Integer sort;

    /**
     * 逻辑删除标记，0 表示有效，1 表示已删除。
     */
    private Integer deleted;



}

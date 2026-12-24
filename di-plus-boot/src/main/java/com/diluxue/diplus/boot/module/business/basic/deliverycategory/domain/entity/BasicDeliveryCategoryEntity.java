package com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.entity;

import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 送货公司分类持久化记录。
 * @author Codex
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "basic_delivery_category", autoResultMap = true)
public class BasicDeliveryCategoryEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 分类编码。 */
    @DataChangeLogFieldLabel("分类编码")
    private String code;

    /** 分类名称。 */
    @DataChangeLogFieldLabel("分类名称")
    private String name;

    /** 上级分类。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("上级分类")
    private Long parentId;

    /** 停用状态。 */
    @DataChangeLogFieldLabel("停用状态")
    private Boolean disabledFlag;

    /** 系统生成编码。 */
    private Boolean autoCode;

    /** 版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}

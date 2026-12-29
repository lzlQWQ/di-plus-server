package com.diluxue.diplus.boot.module.business.basic.paymethod.domain.entity;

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
 * 付款方式持久化记录。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("basic_pay_method")
public class BasicPayMethodEntity extends BaseEntity {

    /** 主键。 */
    @SerializeAsString
    @TableId
    @DataChangeLogFieldLabel("主键")
    private Long id;

    /** 编码。 */
    @DataChangeLogFieldLabel("编码")
    private String code;

    /** 自动编码。 */
    @DataChangeLogFieldLabel("自动编码")
    private Boolean autoCode;

    /** 名称。 */
    @DataChangeLogFieldLabel("名称")
    private String name;

    /** 分类节点。 */
    @DataChangeLogFieldLabel("分类节点")
    private Boolean category;

    /** 上级分类。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("上级分类")
    private Long parentId;

    /** 排序号。 */
    @DataChangeLogFieldLabel("排序号")
    private Integer sortOrder;

    /** NC 编码。 */
    @DataChangeLogFieldLabel("NC 编码")
    private String ncCode;

    /** NC 名称。 */
    @DataChangeLogFieldLabel("NC 名称")
    private String ncName;

    /** 备注。 */
    @DataChangeLogFieldLabel("备注")
    private String remark;

    /** 版本号。 */
    @Version
    @DataChangeLogFieldLabel("版本号")
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    @DataChangeLogFieldLabel("逻辑删除")
    private Boolean deleted;
}

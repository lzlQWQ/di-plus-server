package com.diluxue.diplus.boot.module.business.srm.directory.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.boot.module.business.srm.directory.constant.SrmMainEnum;
import java.util.List;
import com.baomidou.mybatisplus.annotation.TableField;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 供货分类持久化。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("partner_srm_category")
public class SrmDirectoryEntity extends BaseEntity {

    /** 规范分类主键。 */
    @TableId
    private Long id;

    /** 规范二级编码。 */
    @DataChangeLogFieldLabel("规范二级编码")
    private String code;

    /** 系统发号。 */
    @DataChangeLogFieldLabel("系统发号")
    private Boolean autoCode;

    /** 主分类，见 {@link SrmMainEnum}。 */
    @DataChangeLogFieldLabel("主分类")
    private String mainName;

    /** 一级分类。 */
    @DataChangeLogFieldLabel("一级分类")
    private String firstName;

    /** 二级分类。 */
    @DataChangeLogFieldLabel("二级分类")
    private String name;

    /** 重要性。 */
    @DataChangeLogFieldLabel("重要性")
    private Integer importance;

    /** 备注。 */
    @DataChangeLogFieldLabel("备注")
    private String remark;

    /** 物料节点。 */
    @TableField(exist = false)
    @DataChangeLogFieldLabel("物料节点")
    private List<Long> materialCategoryIds;

    /** 工艺说明。 */
    @TableField(exist = false)
    @DataChangeLogFieldLabel("工艺说明")
    private List<Long> craftIds;

    /** 分类别名。 */
    @TableField(exist = false)
    @DataChangeLogFieldLabel("分类别名")
    private List<String> aliases;

    /** 启用。 */
    @DataChangeLogFieldLabel("启用")
    private Boolean enabled;

    /** 并发版本。 */
    @Version
    private Integer version;

    /** 首选原物料节点，所有节点按映射表联查。 */
    private Long materialCategoryId;
}

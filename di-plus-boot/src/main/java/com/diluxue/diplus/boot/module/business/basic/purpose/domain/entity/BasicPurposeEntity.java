package com.diluxue.diplus.boot.module.business.basic.purpose.domain.entity;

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
 * 结算用途持久化记录。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("basic_purpose")
public class BasicPurposeEntity extends BaseEntity {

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

    /** 用途类型。 */
    @DataChangeLogFieldLabel("用途类型")
    private Integer purposeType;

    /** 业务类型。 */
    @DataChangeLogFieldLabel("业务类型")
    private String businessType;

    /** 含本期。 */
    @DataChangeLogFieldLabel("含本期")
    private Boolean includeCurrent;

    /** 启用。 */
    @DataChangeLogFieldLabel("启用")
    private Boolean enabled;

    /** 系统预置。 */
    @DataChangeLogFieldLabel("系统预置")
    private Boolean systemPreset;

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

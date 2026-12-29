package com.diluxue.diplus.boot.module.business.srm.relation.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.CooperationState;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 供货组合。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "partner_srm_relation", autoResultMap = true)
public class RelationEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    @SerializeAsString
    @DataChangeLogFieldLabel("主键")
    private Long id;

    /** 往来单位。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("往来单位")
    private Long archiveId;

    /** 供货分类。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("供货分类")
    private Long categoryId;

    /** 主要分类。 */
    @DataChangeLogFieldLabel("主要分类")
    private Boolean primaryFlag;

    /** 合作状态，见 {@link CooperationState}。 */
    @DataChangeLogFieldLabel("合作状态")
    private CooperationState cooperationState;

    /** 维护人。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("维护人")
    private Long ownerId;

    /** 有效关联。 */
    @DataChangeLogFieldLabel("有效关联")
    private Boolean enabled;

    /** 正式合作起次。 */
    @DataChangeLogFieldLabel("正式合作起次")
    private Integer formalRound;

    /** 本次正式合作起始。 */
    @DataChangeLogFieldLabel("本次正式合作起始")
    private LocalDateTime formalTime;

    /** 本状态生效时间。 */
    @DataChangeLogFieldLabel("本状态生效时间")
    private LocalDateTime stateTime;

    /** 解除时间。 */
    @DataChangeLogFieldLabel("解除时间")
    private LocalDateTime removedTime;

    /** 并发版本号。 */
    @DataChangeLogFieldLabel("并发版本号")
    private Integer version;
}

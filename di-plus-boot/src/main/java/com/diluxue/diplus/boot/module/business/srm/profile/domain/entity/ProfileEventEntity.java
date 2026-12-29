package com.diluxue.diplus.boot.module.business.srm.profile.domain.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableId;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.business.srm.profile.constant.ProfileEnum.Stage;
import com.diluxue.diplus.boot.module.business.srm.profile.constant.ProfileEnum.State;
import lombok.EqualsAndHashCode;
import lombok.Data;

/**
 * 逐次记录申请动作及审批意见，历史不可覆盖。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "partner_srm_profile_event", autoResultMap = true)
public class ProfileEventEntity extends BaseEntity {
    /** 事件主键。 */
    @TableId
    private Long id;
    /** 申请主键。 */
    private Long changeId;
    /** 本次办理或归档节点，见 {@link Stage}。 */
    private Stage stage;
    /** 办理结果。 */
    private State decision;
    /** 审批意见。 */
    private String opinion;
    /** 本次办理后版本。 */
    private Integer changeVersion;
}

package com.diluxue.diplus.boot.module.business.srm.profile.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import com.diluxue.diplus.boot.module.business.srm.profile.constant.ProfileEnum.State;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

/**
 * 按申请来源范围及分派节点分页。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@PageParam.Headers(resource = "srmProfileChange", value = {"action", "status", "stage", "createTime"})
public class ProfileChangeQueryDTO extends ExtensionQuery {
    /** 档案身份。 */
    @NotNull
    private Integer archiveType;
    /** 档案主键。 */
    @Positive
    @SerializeAsString
    private Long archiveId;
    /** 申请状态。 */
    private State status;
    /** 我的待办。 */
    private Boolean mine;
}

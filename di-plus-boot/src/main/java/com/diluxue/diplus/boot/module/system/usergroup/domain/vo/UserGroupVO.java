package com.diluxue.diplus.boot.module.system.usergroup.domain.vo;

import com.diluxue.diplus.base.common.enumeration.EnableStatusEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 系统用户分组展示视图对象。
 *
 * @author lzl
 * @since 2026/12/09
 */
@Data
@Schema(description = "系统用户分组展示视图")
public class UserGroupVO {

    /**
     * 用户分组主键。
     */
    @Schema(description = "用户分组主键")
    @SerializeAsString
    private Long id;

    /**
     * 分组名称。
     */
    @Schema(description = "分组名称")
    private String groupName;

    /**
     * 分组备注说明。
     */
    @Schema(description = "分组备注说明")
    private String remark;

    /**
     * 展示顺序，数值越小越靠前。
     */
    @Schema(description = "展示顺序")
    private Integer sortOrder;

    /**
     * 分组启用状态：0 停用，1 启用。
     *
     * @see EnableStatusEnum
     */
    @Schema(description = "启用状态：0 停用，1 启用")
    private Integer status;

    /**
     * 当前分组内已关联的成员总数。
     */
    @Schema(description = "分组成员数")
    private Integer memberCount;

    /**
     * 创建时间。
     */
    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    /**
     * 更新时间。
     */
    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}

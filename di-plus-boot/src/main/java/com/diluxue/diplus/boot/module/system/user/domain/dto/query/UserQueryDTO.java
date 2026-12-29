package com.diluxue.diplus.boot.module.system.user.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 员工分页查询条件对象。
 *
 * @author lzl
 * @since 2026-08-19
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "systemUser", value = {"id:", "departmentName:departmentId", "realName", "gender", "username", "phone", "email", "administratorFlag", "disabledFlag", "positionName:positionId", "roleNameList:roleIdList"})
public class UserQueryDTO extends PageParam {

    /** 允许粘贴完整开放应用专号，或最长 40 个字符的应用名及“（API）”后缀。 */
    public static final int MAX_KEYWORD_LENGTH = 45;
    public static final int MAX_USER_ID_LIST_SIZE = 99;

    @Schema(description = "搜索词，支持完整登录账号和开放应用专号")
    @Size(max = MAX_KEYWORD_LENGTH, message = "搜索词最多{max}字符")
    private String keyword;

    @Schema(description = "所属部门ID（查询本部门及所有子部门）")
    @SerializeAsString
    private Long departmentId;

    @Schema(description = "服务端展开的部门ID集合", hidden = true)
    @SerializeElementsAsString
    private List<Long> departmentIdList;

    @Schema(description = "是否禁用")
    private Boolean disabledFlag;

    @Schema(description = "员工id集合")
    @Size(max = MAX_USER_ID_LIST_SIZE, message = "最多查询99个员工")
    @SerializeElementsAsString
    private List<Long> userIdList;

    @Schema(description = "删除标识", hidden = true)
    private Integer deleted;
}

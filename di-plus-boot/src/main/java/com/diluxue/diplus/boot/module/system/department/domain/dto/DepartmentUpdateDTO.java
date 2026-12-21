package com.diluxue.diplus.boot.module.system.department.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 更新部门请求参数。
 *
 * @author lzl
 * @since 2026-12-18
 */
@Data
public class DepartmentUpdateDTO {

    @Schema(description = "部门名称")
    @NotBlank(message = "部门名称不能为空")
    @Size(max = 50, message = "部门名称最多50字符")
    private String departmentName;

    @Schema(description = "上级部门ID，顶级为0")
    @NotNull(message = "上级部门不能为空")
    @Min(value = 0, message = "上级部门ID非法")
    @SerializeAsString
    private Long parentId;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "负责人用户ID")
    @SerializeAsString
    private Long managerId;

    @Schema(description = "备注")
    @Size(max = 255, message = "备注最多255字符")
    private String remark;
}

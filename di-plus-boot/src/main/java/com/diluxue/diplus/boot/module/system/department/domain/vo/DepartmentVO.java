package com.diluxue.diplus.boot.module.system.department.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 部门展示视图对象。
 *
 * @author lzl
 * @since 2026-12-18
 */
@Data
public class DepartmentVO {

    @Schema(description = "部门主键ID")
    @SerializeAsString
    private Long id;

    @Schema(description = "部门名称")
    private String departmentName;

    @Schema(description = "上级部门ID")
    @SerializeAsString
    private Long parentId;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "负责人用户ID")
    @SerializeAsString
    private Long managerId;

    @Schema(description = "负责人姓名")
    private String managerName;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}

package com.diluxue.diplus.boot.module.system.department.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 部门下拉树精简选项视图对象，仅提供部门层级与名称，不关联或输出任何员工负责人资料。
 *
 * @author lzl
 * @since 2026/12/21
 */
@Data
@Schema(description = "部门精简选项树节点")
public class DepartmentOptionVO {

    /** 部门主键标识，跨端按字符串序列化避免长整型精度丢失。 */
    @Schema(description = "部门主键ID")
    @SerializeAsString
    private Long id;

    /** 部门展示名称。 */
    @Schema(description = "部门名称")
    private String departmentName;

    /** 下级子部门选项列表，叶子节点固定返回空列表。 */
    @Schema(description = "子部门列表")
    private List<DepartmentOptionVO> children;
}

package com.diluxue.diplus.boot.module.system.department.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 部门树节点视图对象。
 *
 * @author lzl
 * @since 2026-12-18
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DepartmentTreeVO extends DepartmentVO {

    @Schema(description = "子部门列表")
    private List<DepartmentTreeVO> children;
}

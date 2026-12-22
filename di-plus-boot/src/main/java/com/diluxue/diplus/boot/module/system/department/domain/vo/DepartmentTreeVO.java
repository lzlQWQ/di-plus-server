package com.diluxue.diplus.boot.module.system.department.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 部门树节点视图对象，继承部门展示视图的负责人姓名权限控制规则。
 *
 * @author lzl
 * @since 2026-12-18
 */
@Data
@EqualsAndHashCode(callSuper = true)
@FieldResource(value = "systemUser", purpose = FieldResource.Purpose.OUTPUT)
public class DepartmentTreeVO extends DepartmentVO {

    /** 子部门树节点列表，属于部门层级普通属性。 */
    @Schema(description = "子部门列表")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private List<DepartmentTreeVO> children;
}

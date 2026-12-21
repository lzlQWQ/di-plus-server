package com.diluxue.diplus.base.module.support.table.domain.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 自定义表格列
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class TableColumnUpdateDTO {

    @NotNull(message = "表id不能为空")
    private Integer tableId;

    @NotEmpty(message = "请上传列")
    private List<TableColumnItemDTO> columnList;

}

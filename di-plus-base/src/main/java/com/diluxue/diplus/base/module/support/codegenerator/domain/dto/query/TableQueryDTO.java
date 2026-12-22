package com.diluxue.diplus.base.module.support.codegenerator.domain.dto.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.diluxue.diplus.base.common.domain.PageParam;


/**
 * 查询表数据
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@PageParam.Headers(value = {"tableName", "tableComment", "configTime"})
public class TableQueryDTO extends PageParam {

    @Schema(description = "表名关键字")
    private String tableNameKeywords;

}

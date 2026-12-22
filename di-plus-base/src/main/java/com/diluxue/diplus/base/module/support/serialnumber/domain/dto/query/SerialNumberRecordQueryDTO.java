package com.diluxue.diplus.base.module.support.serialnumber.domain.dto.query;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import com.diluxue.diplus.base.common.domain.PageParam;

/**
 * 单据序列号 生成记录 查询
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@PageParam.Headers(value = {"serialNumberId", "recordDate", "count", "lastNumber", "lastTime"})
public class SerialNumberRecordQueryDTO extends PageParam {

    @Schema(description = "单号id")
    @NotNull(message = "单号id不能为空")
    @SerializeAsString
    private Integer serialNumberId;
}

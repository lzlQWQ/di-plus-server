package com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.util.List;

/**
 * 数据变更审计日志分页与导出查询条件。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(value = {"occurTime", "operatorUserName", "businessType", "changeAction", "sourceType", "changeSummary", "requestId"})
public class DataChangeLogQueryDTO extends PageParam {

    /** 按稳定业务编码筛选变更记录，语义见 {@link DataChangeLogBusinessTypeEnum}。 */
    @SchemaEnum(DataChangeLogBusinessTypeEnum.class)
    private Integer businessType;

    /** 被变更业务数据的主键标识。 */
    @Schema(description = "业务id")
    @SerializeAsString
    private Long targetDataId;

    /** 变更摘要模糊检索关键字。 */
    @Schema(description = "关键字")
    private String keywords;

    /** 操作者用户主键标识。 */
    @SerializeAsString
    private Long operatorUserId;

    /** 操作者名称模糊检索词。 */
    private String operatorUserName;

    /** 变更动作编码筛选。 */
    private Integer changeAction;

    /** 变更来源编码筛选。 */
    private Integer sourceType;

    /** 请求关联标识精确筛选。 */
    private String requestId;

    /** 查询起始日期（含当日零点）。 */
    private LocalDate startDate;

    /** 查询结束日期（含当日结束前）。 */
    private LocalDate endDate;
}

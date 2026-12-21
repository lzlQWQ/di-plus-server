package com.diluxue.diplus.base.module.support.datachangelog.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;

/**
 * 数据变动表单
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class DataChangeLogDTO {

    /**
     * 业务id
     */
    @SerializeAsString
    private Long targetDataId;

    /**
     * 数据变更所属业务类型，产品分类独立于历史分类。
     * @see DataChangeLogBusinessTypeEnum
     */
    private DataChangeLogBusinessTypeEnum businessType;

    /**
     * 操作内容
     */
    private String changeSummary;

    /**
     * diff 差异：旧的数据
     */
    private String beforeData;

    /**
     * 差异：新的数据
     */
    private String afterData;

    /**
     * 扩展字段
     */
    private String extensionData;

}

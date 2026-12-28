package com.diluxue.diplus.boot.module.business.product.item.domain.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 多来源只读摘要。业务服务先按来源字段权裁剪，不公开实体、人员或动态字段原值。
 *
 * @param id 目标单头或档案、规格、批次主键
 * @param code 单号、款号、条码或批次
 * @param name 款名、版本名、品牌或仓库
 * @param date 开单、交货或生效日期
 * @param status 业务状态
 * @param quantity 整单数量或现存量
 * @param amount 整单金额或出货价
 * @param color 款色
 * @param size 款码
 * @param brandName 成品品牌
 * @param subItemCode 成品子款号
 * @param subItemName 成品子款名
 * @author Codex
 * @since 2026/12/28
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProductUsageVO(
        @Schema(description = "来源主键，按字符串传输") String id,
        @Schema(description = "单号、款号、条码或批次") String code,
        @Schema(description = "款名、版本名、品牌或仓库") String name,
        @Schema(description = "业务日期") String date,
        @Schema(description = "状态名称") String status,
        @Schema(description = "单据合计数量或库存余额") String quantity,
        @Schema(description = "单据合计金额或出货价") String amount,
        @Schema(description = "款色") String color,
        @Schema(description = "款码") String size,
        @Schema(description = "成品品牌") String brandName,
        @Schema(description = "成品子款号") String subItemCode,
        @Schema(description = "成品子款名") String subItemName) {
}

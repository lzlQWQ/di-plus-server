package com.diluxue.diplus.boot.module.business.supply.domain.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 面辅料检验日统计，隐藏未授权的明细指标。
 * @param bizDate 送检日
 * @param batches 已审核检验单数
 * @param failedBatches 存在不合格数量的检验单数
 * @param exemptBatches 免检单数
 * @param dyeLots 各面料单内不同缸号数量之和
 * @param testedItems 理化项目数
 * @param failedItems 理化超限项目数
 * @author Codex
 * @since 2026/12/28
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record InspectionStatisticsVO(String bizDate, Integer batches, Integer failedBatches, Integer exemptBatches,
                                     Integer dyeLots, Integer testedItems, Integer failedItems) {
}

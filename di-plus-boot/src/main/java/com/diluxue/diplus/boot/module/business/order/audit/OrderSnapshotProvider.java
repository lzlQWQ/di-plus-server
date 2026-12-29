package com.diluxue.diplus.boot.module.business.order.audit;

import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import org.springframework.stereotype.Component;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import lombok.RequiredArgsConstructor;
import java.util.Map;

/** 复用系统审计，记录版本、流转状态与计划行键，不写入银行、合同、价格、排产周期方案、周期节点或附件正文。 */
@Component
@RequiredArgsConstructor
public class OrderSnapshotProvider implements DataChangeLogSnapshotProvider {
    private final TradeOrderDao dao;
    private final DataScopeOperations scopes;

    @Override
    public boolean supports(int type) {
        return type == DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE;
    }

    /**
     * 按单据类型与当前数据范围读取最小脱敏快照，确保新增 periodId、periodName 及周期节点等受限字段绝不落入审计快照。
     *
     * 执行流程：步骤一 -> 核对单据类型与目标主键非空 ->
     * 步骤二 -> 仅投影 version 与 status 并在当前数据范围内查询 ->
     * 步骤三 -> 记录存在时返回仅含版本和状态的脱敏映射，否则返回 null。
     *
     * @param id 单据主键 ID
     * @return 脱敏后的最小快照映射或 {@code null}
     */
    @Override
    public Object snapshot(Long id) {
        var kind = OrderKind.current();
        if (kind == null || id == null) return null;
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getVersion, TradeOrderEntity::getStatus)
                .eq(TradeOrderEntity::getKind, kind.name()).eq(TradeOrderEntity::getId, id);
        if (kind == OrderKind.PRODUCTION_ORDER) {
            query.select(TradeOrderEntity::getVersion, TradeOrderEntity::getStatus, TradeOrderEntity::getMaterialPlanApproved,
                    TradeOrderEntity::getProductionReviews,
                    TradeOrderEntity::getMaterialPlanRows, TradeOrderEntity::getMaterialConfirmedRows);
        }
        var row = dao.selectOne(scopes.query(query, kind.scope, TradeOrderEntity::getDepartmentId));
        if (row == null) return null;
        if (kind == OrderKind.PRODUCTION_ORDER) {
            // 主键组合按固定顺序比较，避免数据库返回集合顺序变化产生虚假变更。仅保留状态和行键。
            var result = new java.util.LinkedHashMap<String, Object>();
            result.put("version", row.getVersion());
            result.put("status", row.getStatus());
            var stages = row.getProductionReviews() == null ? java.util.Set.<String>of() : row.getProductionReviews();
            result.put("生产订单提交", stages.contains("submitted"));
            result.put("生产订单下发", stages.contains("released"));
            result.put("款色审核", stages.contains("colors"));
            result.put("箱规配比审核", stages.contains("packing"));
            result.put("工时审核", stages.contains("hours"));
            result.put("生产说明审核", stages.contains("instructions"));
            result.put("面料用料审核", stages.contains("fabric"));
            result.put("辅料用料审核", stages.contains("accessory"));
            result.put("物料计划整单审核", Boolean.TRUE.equals(row.getMaterialPlanApproved()));
            if (row.getMaterialPlanRows() != null) {
                for (var key : new java.util.TreeSet<>(row.getMaterialPlanRows())) result.put("部分审核行 " + key, true);
            }
            if (row.getMaterialConfirmedRows() != null) {
                for (var key : new java.util.TreeSet<>(row.getMaterialConfirmedRows())) result.put("备料确认 " + key, true);
            }
            return result;
        }
        return Map.of("version", row.getVersion(), "status", row.getStatus());
    }
}

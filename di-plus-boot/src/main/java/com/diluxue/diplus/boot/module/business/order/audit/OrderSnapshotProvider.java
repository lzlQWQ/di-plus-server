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

/** 复用系统审计，仅记录版本与流转状态，不写入银行、合同、价格或附件正文。 */
@Component
@RequiredArgsConstructor
public class OrderSnapshotProvider implements DataChangeLogSnapshotProvider {
    private final TradeOrderDao dao;
    private final DataScopeOperations scopes;

    @Override
    public boolean supports(int type) {
        return type == DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE;
    }

    @Override
    public Object snapshot(Long id) {
        var kind = OrderKind.current();
        if (kind == null || id == null) return null;
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getVersion, TradeOrderEntity::getStatus)
                .eq(TradeOrderEntity::getKind, kind.name()).eq(TradeOrderEntity::getId, id);
        var row = dao.selectOne(scopes.query(query, kind.scope, TradeOrderEntity::getDepartmentId));
        if (row == null) return null;
        return Map.of("version", row.getVersion(), "status", row.getStatus());
    }
}

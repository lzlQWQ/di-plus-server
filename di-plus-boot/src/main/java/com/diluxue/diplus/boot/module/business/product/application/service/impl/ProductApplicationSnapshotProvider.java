package com.diluxue.diplus.boot.module.business.product.application.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.product.application.dao.ProductApplicationDao;
import com.diluxue.diplus.boot.module.business.product.application.domain.entity.ProductApplicationEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.util.Map;

/**
 * 审计仅记版本和办理状态，不留存客户或申请内容。
 * @author Codex
 * @since 2026/12/29
 */
@Component
@RequiredArgsConstructor
public class ProductApplicationSnapshotProvider implements DataChangeLogSnapshotProvider {
    private final ProductApplicationDao dao;
    private final DataScopeOperations scopes;

    /** 执行流程：比对业务编码 -> 只处理申请。 */
    @Override
    public boolean supports(int type) {
        return type == DataChangeLogBusinessTypeEnum.PRODUCT_APPLICATION_VALUE;
    }

    /** 执行流程：查询写范围内的版本和关联 -> 不可见或已删除则返回空 -> 记录脱敏状态。 */
    @Override
    public Object snapshot(Long id) {
        // 从数据库重读，不采信客户端提交的目标状态。
        var query = Wrappers.lambdaQuery(ProductApplicationEntity.class).eq(ProductApplicationEntity::getId,id)
                .select(ProductApplicationEntity::getVersion, ProductApplicationEntity::getItemId,
                        ProductApplicationEntity::getQuoteId, ProductApplicationEntity::getWithdrawnFlag);
        // 应用独立申请范围。
        var row = dao.selectOne(scopes.query(query,DataScopeTypeEnum.PRODUCT_APPLICATION,ProductApplicationEntity::getDepartmentId));
        return row == null ? null : Map.of("revision", row.getVersion(), "withdrawnFlag", row.getWithdrawnFlag(),
                "generatedFlag", row.getItemId() != null, "linkedQuote", row.getQuoteId() != null);
    }
}

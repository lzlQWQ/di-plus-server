package com.diluxue.diplus.base.module.support.datachangelog.aop;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;

/** 公共日志通过此接口调用业务模块的实时授权，不依赖启动模块实现。 */
public interface MaterialItemAuditAccess {
    /** 未获面辅料查询权返回空范围。 */
    ResolvedDataScope readScope();
    ResolvedDataScope accessoryScope();

    /** 仅保留有查看权的结构化变更，禁止返回原始快照。 */
    void filter(DataChangeLogVO row);
}

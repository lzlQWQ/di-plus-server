package com.diluxue.diplus.base.module.support.datachangelog.aop;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;

/**
 * 由业务模块解析仓库范围，并按当前权限裁剪历史关联值。
 *
 * @author lzl
 * @since 2026/12/24
 */
public interface WarehouseAuditAccess {

    /** 缺仓库查询权返回空范围，禁止读取两类记录。 */
    ResolvedDataScope readScope();

    /** 库位日志在仓库范围之外另需库位查询权。 */
    boolean canQueryLocation();

    /** 列表、详情与导出只保留授权的结构化差异。 */
    void filter(DataChangeLogVO row);
}

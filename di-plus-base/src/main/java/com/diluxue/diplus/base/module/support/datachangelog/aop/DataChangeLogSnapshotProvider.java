package com.diluxue.diplus.base.module.support.datachangelog.aop;

/**
 * 数据变更业务快照提供器。
 *
 * <p>每种业务类型只提供按主键读取当前快照的窄接口，切面据此在业务调用前后生成结构化差异。</p>
 */
public interface DataChangeLogSnapshotProvider {

    /** 是否支持指定业务类型。 */
    boolean supports(int businessType);

    /** 按目标数据 ID 读取当前快照，不存在时返回 {@code null}。 */
    Object snapshot(Long targetDataId);
}

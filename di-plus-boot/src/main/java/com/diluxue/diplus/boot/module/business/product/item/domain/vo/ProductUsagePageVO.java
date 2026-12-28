package com.diluxue.diplus.boot.module.business.product.item.domain.vo;

import com.diluxue.diplus.base.common.domain.PageResult;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.Getter;

/**
 * 使用记录分页与列权限。空结果依然提供可见列，界面无需用首行值推断权限。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Getter
public class ProductUsagePageVO extends PageResult<ProductUsageVO> {
    /** 已经通过目标字段、关联字段和依赖权限复核的列。 */
    @Schema(description = "有权展示的列，不含主键")
    private final List<String> columns;

    /**
     * 将同一查询产生的总数、分页记录与列授权一次返回。
     *
     * @param page 页号
     * @param size 每页记录数
     * @param total 已授权总数
     * @param rows 当前页
     * @param columns 允许展示的业务列
     */
    public ProductUsagePageVO(int page, int size, long total, List<ProductUsageVO> rows, List<String> columns) {
        this.columns = List.copyOf(columns);
        setPageNum((long) page);
        setPageSize((long) size);
        setTotal(total);
        setPages((total + size - 1) / size);
        setEmptyFlag(rows.isEmpty());
        setList(rows);
    }
}

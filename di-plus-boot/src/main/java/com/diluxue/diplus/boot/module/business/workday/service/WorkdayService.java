package com.diluxue.diplus.boot.module.business.workday.service;

import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.boot.module.business.workday.domain.dto.WorkdayDTO;
import com.diluxue.diplus.boot.module.business.workday.domain.vo.WorkdayExcelVO;
import com.diluxue.diplus.boot.module.business.workday.domain.vo.WorkdayVO;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 共享日期配置与排程计算，各业务单据仍独立校验来源及权限。
 * @author Codex
 * @since 2026/12/28
 */
public interface WorkdayService {
    /** 含首尾工作日的建议排期。 */
    record Period(LocalDate startDate, LocalDate endDate) {}
    /** 固定列和已授权扩展列共享同一批行。 */
    record ExportData(List<WorkdayExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}

    /** 校验月份 -> 加载自然日及可见配置。 */
    List<WorkdayVO> query(WorkdayDTO input);
    /** 验证新增权限 -> 仅补缺，重复生成保留例外。 */
    int generate(WorkdayDTO.Generate input);
    /** 锁定日期 -> 验证版本与逐列权限 -> 整批保存。 */
    int update(WorkdayDTO.Update input);
    /** 提取查询投影 -> 裁剪可见动态列。 */
    ExportData exportRows(WorkdayDTO input);
    /** 按工序串行计算，遇休息顺延。 */
    List<Period> plan(LocalDate start, List<Integer> durations);
    /**
     * 读取已配置的非工作日，不追加查询区间之外的日期。
     * @param start 自然日起点，含
     * @param end 自然日终点，含
     * @return 休息日及节假日日期。未授权或日期越界时拒绝查询。
     */
    Set<LocalDate> closedDates(LocalDate start, LocalDate end);
    /** 生产排产内部约束，只验证可安排性，无日历字段输出。 */
    void validateProductionDate(LocalDate date);
    /** Webhook 按主键重读，缺失时拒绝。 */
    WorkdayVO webhook(Long id);
    /** 工作簿修改前复核权限和锁定版本。 */
    void verifyExtensionUpdate(Long id, Integer version);
    /** 工作簿或独立编辑扩展字段 -> 复核日期版本 -> 实际改变才写入审计。 */
    boolean updateExtensions(Long id, Integer version, Map<String, List<String>> extensions);
}

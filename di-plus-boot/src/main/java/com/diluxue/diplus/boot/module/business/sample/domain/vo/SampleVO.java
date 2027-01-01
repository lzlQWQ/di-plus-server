package com.diluxue.diplus.boot.module.business.sample.domain.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonValue;
import java.time.LocalDate;
import java.util.*;

/** 对外使用经权限裁剪的入口专属投影，未授权的属性不生成键。 */
public record SampleVO(@JsonValue Map<String,Object> fields) {
    /** 专用历史仅返回操作和发生时间，不透出单号、人员和单据内容。 */
    public record History(java.time.LocalDateTime occurTime,String operation) {}

    /**
     * 按样单、节点、员工汇总的只读进度，不输出人员主键。
     * @param id 组内最小明细主键，仅供展示定位
     * @param nodeName 字典中的节点名称
     * @param employeeName 授权范围内的员工姓名
     * @param startDate 最早计划开始日，没有排期时为空
     * @param endDate 最晚计划结束日，没有排期时为空
     * @param plannedQuantity 已审排期件数
     * @param reportedQuantity 已审进度单的完成件数
     * @param lastReportDate 最近上报的业务日期，没有进度时为空
     * @param attainment 按件数计算的达成率百分数，不覆盖手填进度
     * @param overdue 已过计划结束日且完成件数小于计划件数
     * @param orderLineName 当前可见的样单配码，历史无键保留空值
     * @param scheduleLineName 当前可见的排期任务，不按工作号推断
     * @param reports 按次查看时为本组可见的已审报工行，只有计划时为空列表，原汇总不生成此键
     */
    public record ProgressRow(String id, String nodeName, String employeeName, LocalDate startDate,
                              LocalDate endDate, String plannedQuantity, String reportedQuantity,
                              LocalDate lastReportDate, String attainment, boolean overdue, String orderLineName, String scheduleLineName,
                              @JsonInclude(JsonInclude.Include.NON_NULL) List<ProgressReport> reports) {}

    /**
     * 节点跟踪中的单次报工。只投影有权读取的进度行，不复用包含金额和人员主键的单据模型。
     * @param id 原报工行字符串主键，同单同日的多次填报分别保留
     * @param date 进度单的业务日期，历史缺值不按创建日期补写
     * @param number 进度单号，不以内部主键替代
     * @param seq 原进度单行序
     * @param quantity 本行实际完成件数，十进制字符串
     */
    public record ProgressReport(String id, LocalDate date, String number, Integer seq, String quantity) {}
}

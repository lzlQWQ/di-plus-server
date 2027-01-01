package com.diluxue.diplus.boot.module.business.workpay.hours.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.workpay.hours.constant.WorkHoursStatus;
import com.diluxue.diplus.boot.module.business.workpay.hours.domain.entity.WorkHoursEntity;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

/**
 * 计时工单的状态、时段和件数规则。只操作事务内已锁定的数据，不推断旧工资工时。
 * @author Codex
 * @since 2027/01/01
 */
@Slf4j
final class WorkHoursRules {

    /** 只接受同一天内的时分，不允许时区、秒或跨日缩写。 */
    private static final Pattern CLOCK = Pattern.compile("(?:[01][0-9]|2[0-3]):[0-5][0-9]");
    /** 一个自然日的计时上限。 */
    private static final BigDecimal DAY = BigDecimal.valueOf(24);

    private WorkHoursRules() {}

    /** 业务冲突只返回固定原因，不记录人员、工价和来源信息。 */
    static void check(boolean valid, String reason) {
        if (!valid) {
            log.error("计时工单校验失败，原因 {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 以原状态选择唯一合法的去向，撤销顺序与正向相反。 */
    static WorkHoursStatus next(WorkHoursStatus current, String action) {
        var next = switch (current) {
            case DRAFT -> switch (action) {
                case "approve" -> WorkHoursStatus.APPROVED;
                case "void" -> WorkHoursStatus.VOID;
                default -> null;
            };
            case APPROVED -> switch (action) {
                case "finance" -> WorkHoursStatus.FINANCED;
                case "revoke" -> WorkHoursStatus.DRAFT;
                default -> null;
            };
            case FINANCED -> "unfinance".equals(action) ? WorkHoursStatus.APPROVED : null;
            case VOID -> null;
        };
        check(next != null, "请按草稿、审核、财核的顺序办理，撤销时先撤销财核");
        return next;
    }

    /** 时分或手工两者选一。分钟除以六十后按工资数量精度入账，金额只在行尾舍入。 */
    static void calculate(WorkHoursEntity row) {
        String start = StringUtils.stripToNull(row.getStartTime());
        String end = StringUtils.stripToNull(row.getEndTime());
        row.setStartTime(start);
        row.setEndTime(end);
        var hours = row.getManualHours();
        if (hours == null) {
            // 字符串统一定长后再比较时分。
            check(start != null && end != null && CLOCK.matcher(start).matches() && CLOCK.matcher(end).matches()
                    && end.compareTo(start) > 0, "请填写同一天内连续的起止时间，结束时间须晚于开始时间");
            long minutes = ChronoUnit.MINUTES.between(LocalTime.parse(start), LocalTime.parse(end));
            hours = BigDecimal.valueOf(minutes).divide(BigDecimal.valueOf(60), 8, RoundingMode.HALF_UP);
        } else {
            check(start == null && end == null, "请在时段和手填小时中选择一种计时方式");
        }
        check(hours.signum() > 0 && hours.compareTo(DAY) <= 0 && hours.scale() <= 8, "请核对手填工时，单日最多二十四小时");
        // 正加班是总小时的可选分项，历史或未登记分项的工单继续沿用唯一总量。
        var regular = row.getRegularHours();
        var overtime = row.getOvertimeHours();
        if (regular != null || overtime != null) {
            check(regular != null && overtime != null && regular.signum() >= 0 && overtime.signum() >= 0
                            && regular.scale() <= 8 && overtime.scale() <= 8,
                    "请同时填写正班和加班小时，均须非负且最多八位小数");
            check(regular.add(overtime).compareTo(hours) == 0, "正班与加班小时相加须等于核定工时");
        }
        var price = row.getPrice();
        check(price != null && price.signum() > 0 && price.scale() <= 6 && price.precision() - price.scale() <= 10, "请核对计时单价");
        row.setHours(hours);
        row.setAmount(hours.multiply(price).setScale(2, RoundingMode.HALF_UP));
        check(row.getAmount().signum() > 0, "计时金额不足一分，请核对计时单价和时长");
    }

    /** 同员工、同日有效工单排除当前行后核对重复与累计。时段首尾相接不算重叠。 */
    static void attendance(WorkHoursEntity row, List<WorkHoursEntity> others) {
        var total = row.getHours();
        for (var old : others) {
            // 同一事项不得由手填与时段两条口径重复登记，分段时仅接受有明确区分的时段。
            if (old.getStartTime() != null && row.getStartTime() != null) {
                check(old.getEndTime().compareTo(row.getStartTime()) <= 0 || old.getStartTime().compareTo(row.getEndTime()) >= 0,
                        "该员工当天已有重叠的计时时段，请核对原工单");
            } else {
                boolean duplicate = Objects.equals(old.getPlanId(), row.getPlanId())
                        && Objects.equals(old.getOperationId(), row.getOperationId())
                        && Objects.equals(old.getDispatchId(), row.getDispatchId())
                        && Objects.equals(old.getTaskName(), row.getTaskName());
                check(!duplicate, "同一员工当天已登记该计时事项，请合并手填工时或按实际时段拆分");
            }
            total = total.add(old.getHours());
        }
        check(total.compareTo(DAY) <= 0, "该员工当天的有效计时已超过二十四小时");
    }

    /** 在裁剪计划锁内按工序累计，不按员工、部门、月份分摊可用件数。派工另受本单签收件数约束。 */
    static void capacity(WorkHoursEntity row, List<WorkHoursEntity> others, int planned, int actual, BigDecimal received) {
        check(row.getQuantity() != null && row.getQuantity() > 0, "请填写本次完成件数");
        long sum = row.getQuantity();
        long dispatched = sum;
        for (var old : others) {
            sum += old.getQuantity();
            if (Objects.equals(old.getDispatchId(), row.getDispatchId())) dispatched += old.getQuantity();
        }
        check(sum <= planned && sum <= actual, "该计划工序的累计完成件数超出计划或实裁件数");
        if (row.getDispatchId() != null) {
            check(received != null && received.compareTo(BigDecimal.valueOf(dispatched)) >= 0, "该派工累计完成件数超过签收件数");
        }
    }
}

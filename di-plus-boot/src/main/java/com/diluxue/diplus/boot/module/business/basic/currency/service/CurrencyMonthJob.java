package com.diluxue.diplus.boot.module.business.basic.currency.service;

import java.time.YearMonth;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 月初结转独立于外部调度中心，未配置时不注册任务。 */
@Slf4j
@Component
@RequiredArgsConstructor
@EnableScheduling
@ConditionalOnProperty(name = "basic.currency.monthly-enabled", havingValue = "true")
public class CurrencyMonthJob {
    private final BasicCurrencyService currencies;

    @Scheduled(cron = "0 5 0 1 * *", zone = "Asia/Shanghai")
    public void execute() {
        var month = YearMonth.now(ZoneId.of("Asia/Shanghai"));
        var rows = currencies.carryForward(month);
        log.info("月度汇率结转 {}，候选 {}，新增 {}", month, rows.size(),
                rows.stream().filter(BasicCurrencyService.MonthResult::ready).count());
    }
}

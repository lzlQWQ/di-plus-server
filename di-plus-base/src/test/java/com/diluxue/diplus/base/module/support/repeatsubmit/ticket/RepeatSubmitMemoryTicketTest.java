package com.diluxue.diplus.base.module.support.repeatsubmit.ticket;

import com.diluxue.diplus.base.module.support.repeatsubmit.ticket.AbstractRepeatSubmitTicket.Attempt;
import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 以可控时间验证内存票据的过期、重占和释放与 Redis 同步。
 *
 * @author DiPlus
 * @since 2026/12/30
 */
class RepeatSubmitMemoryTicketTest {

    /** 复用同一个网页请求范围，以便覆盖过期重占。 */
    private static final String KEY = "101:/admin/user:201";

    /** 允许在测试中推进毫秒时间，避免真实等待。 */
    private final RepeatSubmitMemoryTicket tickets = new RepeatSubmitMemoryTicket((request, target) -> KEY);

    /** 首次取得 -> 到期前仍互斥 -> 边界时可重占 -> 旧持有者释放不影响新请求。 */
    @Test
    void protectNewOwnerAfterExpiry() {
        // 约定在首次占位 60 秒后才允许下一次取得同一请求范围。
        long expiry = TimeUnit.SECONDS.toMillis(60L);
        // 过期前同一毫秒和最后一毫秒都不能再次占用。
        Attempt first = tickets.tryLock(KEY, 0L, 0L);
        assertNotNull(first);
        assertNull(tickets.tryLock(KEY, 0L, 0L));
        assertNull(tickets.tryLock(KEY, expiry - 1, 0L));
        // 到期后取得新占位，旧请求的延迟释放应被忽略。
        Attempt second = tickets.tryLock(KEY, expiry, 0L);
        assertNotNull(second);
        tickets.unLock(first);
        assertNull(tickets.tryLock(KEY, expiry, 0L));
        // 新持有者主动释放后，即使相同毫秒内也可以再次取得。
        tickets.unLock(second);
        assertNotNull(tickets.tryLock(KEY, expiry, 0L));
        tickets.unLock(second);
        assertNull(tickets.tryLock(KEY, expiry, 0L));
    }

    /** 冷却期间即使原调用完成也不释放，到达配置毫秒时恢复可用。 */
    @Test
    void preserveCooldownUntilConfiguredBoundary() {
        // 冷却窗口与在途兜底时间独立。
        long interval = 3000L;
        // 首次调用正常结束，随后仍处于冷却期。
        Attempt first = tickets.tryLock(KEY, 0L, interval);
        assertNotNull(first);
        tickets.unLock(first);
        assertNull(tickets.tryLock(KEY, interval - 1, interval));
        assertNotNull(tickets.tryLock(KEY, interval, interval));
    }
}

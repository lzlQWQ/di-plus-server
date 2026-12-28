package com.diluxue.diplus.boot.module.business.cooperation.service;

import java.math.BigDecimal;
import java.sql.DriverManager;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 隔离 MySQL 8 原始映射只读验证，全部数据由 CTE 提供。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Tag("integration")
class OutsideMysqlIT {
    /** 同秒出库 100、退 5、同笔核销 70+3 冲销后改成 75+5。保留待退 4、待核 1+1。 */
    private static final String FIXTURE = """
            WITH cooperation_document(id, kind, source_id, status, deleted) AS (
                SELECT 1,'fabricpick',NULL,'POSTED',0 UNION ALL SELECT 2,'refund',1,'POSTED',0
                UNION ALL SELECT 3,'consume',1,'POSTED',0 UNION ALL SELECT 4,'refund',1,'APPROVED',0
                UNION ALL SELECT 5,'consume',1,'DRAFT',0 UNION ALL SELECT 6,'refund',1,'VOID',0
                UNION ALL SELECT 7,'consume',1,'DRAFT',1
            ),
            cooperation_line(id, document_id, stock_id, source_line_id, quantity, loss_quantity, create_time, deleted) AS (
                SELECT 10,1,5,NULL,100,NULL,NOW(),0 UNION ALL SELECT 20,2,5,10,5,NULL,NOW(),0
                UNION ALL SELECT 30,3,5,10,75,5,NOW(),0 UNION ALL SELECT 40,4,5,10,4,NULL,NOW(),0
                UNION ALL SELECT 50,5,5,10,1,1,NOW(),0 UNION ALL SELECT 60,6,5,10,80,NULL,NOW(),0
                UNION ALL SELECT 70,7,5,10,20,NULL,NOW(),0 UNION ALL SELECT 80,5,5,10,50,NULL,NOW(),1
            ),
            supply_event(id, record_id, lot_id, action_name, delta, event_time) AS (
                SELECT 1000,10,5,'coop-post',-100,NOW() UNION ALL SELECT 1001,20,5,'coop-post',5,NOW()
            ),
            cooperation_outside_event(id, document_id, pick_line_id, action, quantity, loss_quantity, create_time) AS (
                SELECT 1002,2,10,'post',5,0,NOW() UNION ALL SELECT 1003,3,10,'post',70,3,NOW()
                UNION ALL SELECT 1004,3,10,'reverse',70,3,NOW() UNION ALL SELECT 1005,3,10,'post',75,5,NOW()
            ),
            """;

    /** 执行流程：加载正式 SQL -> 以无副作用 CTE 替代真实表 -> 校验每笔在外余额和最终预留。 */
    @Test
    void historyAgreesWithBalanceAfterReverseAndRepost() throws Exception {
        // 未明确传入隔离库时跳过，不使用默认开发环境连接。
        String url = System.getenv("DIPLUS_IT_MYSQL_URL");
        String user = System.getenv("DIPLUS_IT_MYSQL_USERNAME");
        String password = System.getenv("DIPLUS_IT_MYSQL_PASSWORD");
        Assumptions.assumeTrue(url != null && url.startsWith("jdbc:mysql:") && user != null && password != null);
        try (var connection = DriverManager.getConnection(url, user, password)) {
            // 只允许读取，余额和明细分别由正式映射生成。
            connection.setReadOnly(true);
            var params = Map.of("ids", List.of(10L), "lineId", 10L);
            var totals = OutsideServiceTest.statement("totals").getBoundSql(params).getSql().strip();
            var movements = OutsideServiceTest.statement("history").getBoundSql(params).getSql().strip();
            assertTrue(totals.startsWith("WITH ") && movements.startsWith("WITH "));
            try (var statement = connection.prepareStatement(FIXTURE + totals.substring(5))) {
                // 同批次的退料正向仓内流水不能再记为新的领料。
                statement.setLong(1, 10);
                try (var rows = statement.executeQuery()) {
                    assertTrue(rows.next());
                    assertEquals(100, rows.getInt("quantity"));
                    assertEquals(5, rows.getInt("returned"));
                    assertEquals(75, rows.getInt("consumed"));
                    assertEquals(5, rows.getInt("loss_quantity"));
                    assertEquals(6, rows.getInt("reserved"));
                    assertFalse(rows.next());
                }
            }
            try (var statement = connection.prepareStatement(FIXTURE + movements.substring(5))) {
                // 所有流水发生于同一秒，必须按实际流水主键而非字符顺序滚动。
                statement.setLong(1, 10);
                statement.setLong(2, 10);
                try (var rows = statement.executeQuery()) {
                    for (int expected : List.of(15, 95, 22, 95, 100)) {
                        assertTrue(rows.next());
                        assertEquals(0, BigDecimal.valueOf(expected).compareTo(rows.getBigDecimal("running_balance")));
                    }
                    assertFalse(rows.next());
                }
            }
        }
    }
}

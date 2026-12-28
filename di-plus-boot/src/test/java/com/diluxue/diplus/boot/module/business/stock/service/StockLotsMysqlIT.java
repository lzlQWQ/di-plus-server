package com.diluxue.diplus.boot.module.business.stock.service;

import java.math.BigDecimal;
import java.sql.DriverManager;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 隔离 MySQL 8 只读验证。用 CTE 模拟跨仓领料，不写入样例，也不读取已有业务行。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Tag("integration")
class StockLotsMysqlIT {
    /** 同采购行先抵扣在途 12，再分两仓各入库 10。A 领 10，B 仍需承接未消耗的在途 2。 */
    private static final String FIXTURE = """
            WITH supply_record(id,lot_id,warehouse_id,material_id,purchase_id,kind,status,source_id,quantity,
                               reservation_id,deleted,bin_id,batch,color,spec,unit) AS (
                SELECT 1,1,1,90,99,'Inbound','POSTED',NULL,10,NULL,0,NULL,'A','red','s','米'
                UNION ALL SELECT 2,2,2,90,99,'Inbound','POSTED',NULL,10,NULL,0,NULL,'B',NULL,NULL,'米'
                UNION ALL SELECT 3,NULL,NULL,90,99,'Transit','APPROVED',NULL,12,NULL,0,NULL,NULL,NULL,NULL,NULL
                UNION ALL SELECT 4,1,1,90,99,'Issue',?,1,10,3,0,NULL,NULL,NULL,NULL,NULL
            ),
            supply_event(id,lot_id,delta) AS (
                SELECT 10,1,10 UNION ALL SELECT 11,2,10
                UNION ALL SELECT 12,1,-10 WHERE ?='POSTED'
            ),
            cooperation_document AS (SELECT * FROM cooperation_document WHERE FALSE),
            cooperation_line AS (SELECT * FROM cooperation_line WHERE FALSE),
            stock_document AS (SELECT * FROM stock_document WHERE FALSE),
            stock_line AS (SELECT * FROM stock_line WHERE FALSE),
            """;

    /** 只查 B 仓，A 仓的领料在草稿、审核、过账、作废四种状态下均须保持 B 可用 8。 */
    @Test
    void transitAllocationIncludesClaimsOutsideRequestedWarehouse() throws Exception {
        String url = System.getenv("DIPLUS_IT_MYSQL_URL");
        String user = System.getenv("DIPLUS_IT_MYSQL_USERNAME");
        String password = System.getenv("DIPLUS_IT_MYSQL_PASSWORD");
        Assumptions.assumeTrue(url != null && url.startsWith("jdbc:mysql:") && user != null && password != null,
                "未配置隔离 MySQL 8 测试库");
        // 仅替换 CTE 的数据来源，按正式映射查询 B 仓，完整执行投影、预占与窗口分摊。
        var statement = StockLotsTest.snapshotsQuery();
        var bound = statement.getBoundSql(Map.of("history", false, "pending", true, "warehouses", List.of(2L)));
        String sql = bound.getSql().strip();
        assertTrue(sql.startsWith("WITH "));
        try (var connection = DriverManager.getConnection(url, user, password)) {
            connection.setReadOnly(true);
            try (var query = connection.prepareStatement(FIXTURE + sql.substring(5))) {
                for (String status : List.of("DRAFT", "APPROVED", "POSTED", "VOID")) {
                    query.setString(1, status);
                    query.setString(2, status);
                    query.setLong(3, 2L);
                    try (var result = query.executeQuery()) {
                        assertTrue(result.next(), status);
                        assertEquals(2L, result.getLong("id"), status);
                        assertEquals(0, result.getBigDecimal("available").compareTo(BigDecimal.valueOf(8)), status);
                        assertFalse(result.next(), status);
                    }
                }
            }
        }
    }
}

package com.diluxue.diplus.boot.module.business.cost;

import com.diluxue.diplus.boot.module.business.ExtensionSqlFixture;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cost.domain.bo.CostResultBO;
import com.diluxue.diplus.boot.module.business.cost.domain.bo.CostSourceBO;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 制单试算的真实映射注册与成本依据的定点精度回归。 */
class CostSourceMappingTest {
    /** 两个取数入口共享批次价格片段。先注册外协再注册供货，验证跨文件引用及参数绑定。 */
    @Test
    void bothMappersResolveOriginalLotAndPrice() {
        // 加载与部署相同的 XML，禁止因注册顺序不同而遗漏来源字段。
        var configuration = new Configuration();
        ExtensionSqlFixture.registerCooperation(configuration);
        for (var dao : List.of(SupplyDao.class, CooperationDocumentDao.class)) {
            // 渲染实际映射，确认价格与权限依据都在查询结果里。
            var statement = configuration.getMappedStatement(dao.getName() + ".costSources");
            var query = statement.getBoundSql(Map.of("id", 7L));
            var sql = query.getSql();
            assertEquals(CostSourceBO.class, statement.getResultMaps().getFirst().getType());
            assertFalse(query.getParameterMappings().isEmpty());
            assertTrue(query.getParameterMappings().stream().allMatch(p -> "id".equals(p.getProperty())));
            assertTrue(sql.contains("lot_document_id") && sql.contains("purchase_kind"));
            assertTrue(sql.contains("src.material_id") && sql.contains("lot.unit_cost"));
            assertTrue(sql.contains("pur.exchange_rate"));
            if (dao == CooperationDocumentDao.class) {
                assertTrue(sql.contains("t.lot_id=c.current_lot"));
                assertTrue(sql.contains("l.lot_id=c.current_lot"));
                assertEquals(List.of("transferIds", "requiredMaterialIds"),
                        statement.getResultMaps().getFirst().getResultMappings().stream().map(m -> m.getProperty()).toList());
            }
        }
    }

    /** 对照事件写入前后的有效位和末尾零，避免 JSON 数字存储丢失明细和工价精度。 */
    @Test
    void decimalSourcesSurviveHistoryRoundTrip() throws Exception {
        // 包含小于一分的单价、长整数和有尾零的数量。
        var row = new CostSourceBO();
        row.setPrice(new BigDecimal("0.0000000001"));
        row.setQuantity(new BigDecimal("10000000000000000.1234567890"));
        row.setExchangeRate(new BigDecimal("7.1234567890"));
        row.setRejected(BigDecimal.ZERO);
        row.setRequiredMaterialIds(List.of(101L, 102L));
        row.setTransferIds(List.of(123456789123456789L, 987654321987654321L));
        row.setExtraFee(new BigDecimal("0.00000000"));
        row.setLossQuantity(new BigDecimal("0.00000011"));
        // 按正式事件模型验证每个小数字段均为十进制字符串，重新读取后仍保留原值。
        var event = new CostResultBO("2", "1.20", List.of(row));
        var mapper = new ObjectMapper();
        var json = mapper.writeValueAsString(event);
        var source = mapper.readTree(json).get("sources").get(0);
        for (String key : List.of("price", "quantity", "exchangeRate", "rejected", "extraFee", "lossQuantity")) {
            assertTrue(source.get(key).isTextual(), key);
        }
        assertEquals(event, mapper.readValue(json, CostResultBO.class));
    }
}

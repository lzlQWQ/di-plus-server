package com.diluxue.diplus.boot.module.business.basic;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseRuleDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseRuleAddDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseRuleUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo.BasicWarehouseRuleExcelVO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo.BasicWarehouseRuleVO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.WarehouseUsage;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import static com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseTypeEnum.*;
import static org.junit.jupiter.api.Assertions.*;

/** 仓库用途、授权目录和推荐候选的防回归检查。 */
class WarehouseRuleTest {
    @Test
    void fieldsSeparateCreationAndUpdate() {
        new FieldAccess(BasicWarehouseRuleVO.class, BasicWarehouseRuleVO.Creation.class,
                BasicWarehouseRuleExcelVO.class, BasicWarehouseRuleAddDTO.class,
                BasicWarehouseRuleUpdateDTO.class, BasicWarehouseRuleUpdateDTO.Status.class);
    }

    @Test
    void importCanResolveLabelsButRequestsCannotUseUnknownTypes() {
        for (var usage : WarehouseUsage.values()) {
            assertSame(usage, WarehouseUsage.of(usage.getDesc(), true));
            assertSame(usage, WarehouseUsage.of(usage.getValue(), false));
            assertTrue(WarehouseUsage.types(usage.name(), null).contains(GENERAL.getValue()));
        }
        // 新旧模板指向同一类别，保存后按业务键查询并以新名称导出。
        assertSame(WarehouseUsage.selfin, WarehouseUsage.of("自制成品入库", true));
        assertSame(WarehouseUsage.selfin, WarehouseUsage.of("成品入库", true));
        assertEquals("成品入库", WarehouseUsage.of("selfin", false).getDesc());
        // 中文名称兼容仅限工作簿，不放宽业务接口。
        assertThrows(BusinessException.class, () -> WarehouseUsage.of("成品入库", false));
        assertThrows(BusinessException.class, () -> WarehouseUsage.of("自制成品入库", false));
        assertThrows(BusinessException.class, () -> WarehouseUsage.types("unknown", "fabric"));
        assertTrue(WarehouseUsage.receipt.acceptsCategory());
        assertTrue(WarehouseUsage.transferin.acceptsCategory());
        assertFalse(WarehouseUsage.count.acceptsCategory());
        assertFalse(WarehouseUsage.selfin.acceptsCategory());
    }

    @Test
    void receivingAndSavedLinesUseActualGoods() {
        assertTrue(WarehouseUsage.types("receipt", null).containsAll(Set.of(FABRIC.getValue(), ACCESSORY.getValue())));
        assertFalse(WarehouseUsage.types("receipt", null).contains(FINISHED.getValue()));
        WarehouseUsage.check(FABRIC.getValue(), "receipt", "fabric");
        WarehouseUsage.check(ACCESSORY.getValue(), "inbound", "accessory");
        WarehouseUsage.check(FINISHED.getValue(), "processin", null);
        WarehouseUsage.check(FINISHED.getValue(), "selfin", "finished");
        assertThrows(BusinessException.class, () -> WarehouseUsage.check(FABRIC.getValue(), "receipt", "accessory"));
        assertThrows(BusinessException.class, () -> WarehouseUsage.check(GENERAL.getValue(), "receipt", "finished"));
        assertThrows(BusinessException.class, () -> WarehouseUsage.check(ACCESSORY.getValue(), "fabricpick", null));
        assertThrows(BusinessException.class, () -> WarehouseUsage.check(GENERAL.getValue(), "sale", "fabric"));
        assertThrows(BusinessException.class, () -> WarehouseUsage.check(FINISHED.getValue(), "roll", null));
        assertThrows(BusinessException.class, () -> WarehouseUsage.check(null, "transfer", "fabric"));
    }

    @Test
    void recommendationFiltersScopeAndEligibilityBeforeTakingFirst() throws IOException {
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 1L, List.of(), null, List.of(20L));
        String sql = sql("recommend", Map.of("business", "receipt", "scope", scope, "types", Set.of(2),
                "department", 11L, "category", 12L));
        assertTrue(sql.contains("AND w.parent_id IS NOT NULL AND w.enabled = 1"));
        assertTrue(sql.contains("OR r.department_id = ?"));
        assertTrue(sql.contains("OR r.category_id = ?"));
        assertTrue(sql.contains("w.type IN"));
        assertTrue(sql.contains("w.id IN"));
        assertFalse(sql.contains("1 = 0"));
        assertTrue(sql.indexOf("w.id IN") < sql.indexOf("ORDER BY r.priority ASC"));
        assertTrue(sql.endsWith("LIMIT 1"));
        String noScope = sql("recommend", Map.of("business", "receipt", "types", Set.of(2)));
        assertTrue(noScope.contains("1 = 0"));
        assertFalse(noScope.contains("OR r.category_id"));
        assertFalse(noScope.contains("OR r.department_id"));
        assertTrue(sql("recommend", Map.of("scope", scope, "types", Set.of())).contains("1 = 0"));
    }

    @Test
    void ruleChecksUseTheSameActiveCategoryAndKindAsThePicker() throws IOException {
        for (boolean lock : List.of(false, true)) {
            String query = sql("activeCategoryAccessory", Map.of("id", 9L, "lock", lock));
            assertTrue(query.contains("c.disabled_flag = 0 AND d.disabled_flag = 0 AND c.id = ?"));
            assertTrue(query.contains("d.deleted = 0"));
            assertEquals(lock, query.endsWith("FOR SHARE"));
        }
    }

    @Test
    void selectedCategoryDoesNotBypassGoodsAndEnabledPredicates() throws IOException {
        String sql = sql("categoryOptions", Map.of("goods", "accessory", "keyword", "test", "selected", 5L));
        assertTrue(sql.contains("c.disabled_flag = 0"));
        assertTrue(sql.contains("OR c.id = ? ) AND d.data_value NOT IN"));
    }

    private String sql(String statement, Map<String, Object> values) throws IOException {
        var config = new Configuration();
        String path = "mapper/business/basic/BasicWarehouseRuleDao.xml";
        try (var stream = Resources.getResourceAsStream(path)) {
            new XMLMapperBuilder(stream, config, path, config.getSqlFragments()).parse();
        }
        return config.getMappedStatement(BasicWarehouseRuleDao.class.getName() + "." + statement)
                .getBoundSql(new java.util.HashMap<>(values)).getSql().replaceAll("\\s+", " ").trim();
    }
}

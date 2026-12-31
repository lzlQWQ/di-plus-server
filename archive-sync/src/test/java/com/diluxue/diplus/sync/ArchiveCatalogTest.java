package com.diluxue.diplus.sync;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.diluxue.diplus.sync.ArchiveDecoder.JSON;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 从数据库行变化到接收协议，不使用菜单或请求路径判断档案变更。
 * @author lzl
 * @since 2026/12/29
 */
class ArchiveCatalogTest {
    /** 来源数据库与作业使用相同配置，不连接实际业务库。 */
    private final ArchiveCatalog catalog = new ArchiveCatalog();

    /** 流程：加载随包发布的配置，缺文件时让构建直接失败。 */
    ArchiveCatalogTest() throws IOException {}

    /** 衣智套装先写空值再删除：临时插入抵消，原有行按最早前值删除，中间断档则拒绝。 */
    @Test
    void suitPlaceholderCleanupDoesNotCreateFalseMappings() {
        for (String dimension : List.of("color", "size")) {
            // 用同一个来源行模拟批量保存与该事务末尾的清理语句。
            String table = "ba_item_suit_" + dimension;
            var original = Map.<String, Object>of("tenant_id", "171", "id", "2", "suit_id", "3",
                    "item_id", "5", "item_" + dimension + "_id", "8", dimension + "_name", "A");
            var blank = new HashMap<>(original);
            blank.put(dimension + "_name", "");
            var insert = new ArchiveRow(table, "INSERT", Map.of(), blank);
            var update = new ArchiveRow(table, "UPDATE", original, blank);
            var delete = new ArchiveRow(table, "DELETE", blank, Map.of());
            assertTrue(catalog.select("cy", List.of(insert, delete)).isEmpty());
            assertEquals(List.of(new ArchiveRow(table, "DELETE", original, Map.of())),
                    catalog.select("cy", List.of(update, delete)));
            assertThrows(IllegalStateException.class, () -> catalog.select("cy", List.of(delete, insert)));
            assertThrows(IllegalStateException.class, () -> catalog.select("cy", List.of(insert, update)));
        }
    }

    /** 共同主档只投递一次，套装组成、工艺库、工艺说明和工艺路线不得混淆。 */
    @Test
    void productRoutesRespectSharedTablesAndBusinessBoundaries() throws Exception {
        // 实际订阅以发布包为准；衣智增量和存量都需要租户列和稳定主键。
        var routes = catalog.productTables("cy");
        assertEquals("product_item", routes.get("ba_item"));
        assertEquals("product_set_part", routes.get("ba_item_suit"));
        assertEquals("product_item_tech", routes.get("ba_item_craft"));
        assertEquals("product_pattern", routes.get("ba_craft_bank"));
        assertEquals("product_craft_category", routes.get("ba_craft_category"));
        assertFalse(routes.containsKey("ba_craft_catgory"));
        assertFalse(routes.containsKey("ba_item_wp"));
        assertFalse(routes.containsKey("ba_item_catgory"));
        try (var stream = ArchiveCatalog.class.getResourceAsStream("/archive-tables.json")) {
            // 任一来源丢失租户或主键都会令整笔变更无法核对归属。
            var source = JSON.readTree(stream).required("yizhi");
            for (String table : routes.keySet()) {
                // 两个字段均须列入实际投影，不能把同名片段当作完整列名。
                var columns = JSON.treeToValue(source.required(table), String[].class);
                assertTrue(List.of(columns).containsAll(List.of("tenant_id", "id")), table);
            }
        }
        // 排除单据、规格历史、字典和款工艺路线，保留主档及技术资料。
        var targets = catalog.productTables("di_plus");
        assertTrue(targets.keySet().containsAll(List.of("product_item", "product_item_tech_line", "product_sku")));
        assertTrue(List.of("product_price_history", "product_item_route", "product_category", "dict_data")
                .stream().noneMatch(targets::containsKey));
    }

    /** 款号或规格保存后同事务回填结果，发送最终值；遇到非连续前值则整笔拒绝。 */
    @Test
    void itemAndSkuKeepFinalValuesWithinOneTransactionOnly() {
        for (String table : List.of("ba_item", "ba_sku", "product_item", "product_sku")) {
            // 相同编号但不同企业不得误合并；原值与零价均按精确文本保留。
            String database = table.startsWith("ba_") ? "cy" : "di_plus";
            Map<String, Object> first = Map.of("id", "23", "tenant_id", "171", "tag_price", "0.0000");
            Map<String, Object> last = Map.of("id", "23", "tenant_id", "171", "tag_price", "8.9012");
            var insert = new ArchiveRow(table, "INSERT", Map.of(), first);
            var update = new ArchiveRow(table, "UPDATE", first, last);
            var rows = catalog.select(database, List.of(insert, update));
            assertEquals(1, rows.size());
            assertEquals("INSERT", rows.get(0).operation());
            assertEquals("8.9012", rows.get(0).after().get("tag_price"));
            assertEquals("0.0000", catalog.select(database, List.of(update)).get(0).before().get("tag_price"));
            assertThrows(IllegalStateException.class, () -> catalog.select(database, List.of(insert, update, update)));
        }
    }

    /** 流程：核对远程 HTTP 和 HTTPS 原样保留 -> 确认其他协议、回环主机及错误路径仍被拒绝。 */
    @Test
    void deliveryPreservesConfiguredHttpOrHttpsOnly() {
        // 同一远程接收端的两种部署方式均不改写协议、端口及路径。
        for (String address : List.of("http://192.0.2.1:30082/openapi/archive-sync", "https://qa.example/openapi/archive-sync")) {
            // 配置原文与请求基址应一致，避免自动降级或升级。
            assertEquals(address, ArchiveDelivery.apiBase(address).toString());
        }
        // 放开 HTTP 后仍须在添加应用头之前拒绝错误的目标。
        for (String address : List.of("ftp://qa.example/openapi/archive-sync", "http://localhost/openapi/archive-sync",
                "http://qa.example/openapi", "http://qa.example/openapi/archive-sync?other")) {
            // 错误目标在本地拦截，不连接网络。
            assertThrows(IllegalStateException.class, () -> ArchiveDelivery.apiBase(address));
        }
    }

    /** 流程：同一规格在不同提交中刷新 -> 忽略报价、库存和打印 -> 保持零值及四位精度。 */
    @Test
    void priceChangesDoNotDependOnTheEntryPoint() throws Exception {
        Map<String, Object> before = Map.of("id","21","tenant_id","171","item_id","31",
                "out_price","80.0000","tag_price","80.0000","price_state","0","is_delete","0","stock_qty","8");
        // 一次报价回写同时出现报价单、库存与本次变更的两项价格。
        var after = new HashMap<>(before);
        after.put("out_price","90.0123");
        after.put("tag_price","0.0000");
        after.put("stock_qty","10");
        var sku = new ArchiveRow("ba_sku", "UPDATE", before, after);
        var quote = new ArchiveRow("ims_quote", "INSERT", Map.of(), Map.of("id","88"));
        var selected = catalog.select("cy", List.of(quote, sku));
        assertEquals(catalog.select("cy", List.of(sku)), selected);
        assertEquals(1, selected.size());
        // 核验交付协议而不是仅断言表名出现在清单。
        try (var delivery = new ArchiveDelivery("cy", mock(Connection.class, RETURNS_DEEP_STUBS))) {
            var change = delivery.change(selected.get(0));
            assertEquals("product_sku", change.get("kind"));
            assertEquals(Map.of("item_id","31","out_price","90.0123","tag_price","0.0000"), change.get("after"));
            assertEquals(Map.of("item_id","31","out_price","80.0000","tag_price","80.0000"), change.get("before"));
        }
        after.putAll(before);
        after.put("stock_qty","0");
        after.put("print_qty","20");
        assertTrue(catalog.select("cy", List.of(quote, sku)).isEmpty());
    }

    /** 流程：入库中新增面料和规格 -> 主从行同一顺序输出 -> 其他企业及入库单不输出。 */
    @Test
    void warehouseShortcutKeepsTheMaterialOnly() {
        var material = new ArchiveRow("ba_mate","INSERT",Map.of(),
                Map.of("id","17","code"," 0018","tenant_id","171","name","棉"));
        var spec = new ArchiveRow("ba_mate_models","INSERT",Map.of(),
                Map.of("id","9","mate_id","17","tenant_id","171","model","45"));
        var receipt = new ArchiveRow("wms_mate_in","INSERT",Map.of(),Map.of("id","12","tenant_id","171"));
        var other = new ArchiveRow("ba_mate","DELETE",Map.of("id","18","tenant_id","172"),Map.of());
        assertEquals(List.of(material,spec), catalog.select("cy", List.of(receipt,material,other,spec)));
        var moved = new ArchiveRow("ba_mate","UPDATE",material.after(),other.before());
        assertThrows(IllegalStateException.class, () -> catalog.select("cy", List.of(moved)));
    }

    /** 流程：入库快捷新增 -> 同笔补齐单位及规格 -> 以最终值及准确的来源字典身份投递。 */
    @Test
    void newMaterialAndItsSpecUseTheFinalRowAndRealUnitKeys() throws Exception {
        var initial = Map.<String, Object>of("id","250","tenant_id","171","code"," 0017","name","面料",
                "category_id","71","unit","米","craft_unit","米","state","1");
        var complete = new HashMap<>(initial);
        complete.put("craft_unit_id","8113");
        complete.put("craft_unit","cm");
        var spec = new ArchiveRow("ba_mate_models","INSERT",Map.of(),
                Map.of("id","2000","tenant_id","171","mate_id","250","model","54英寸","order_id","0",
                        "state","1","default_model","1","price","80.0123"));
        var rows = catalog.select("cy", List.of(
                new ArchiveRow("wms_mate_in","INSERT",Map.of(), Map.of("id","1","tenant_id","171")),
                new ArchiveRow("ba_mate","INSERT",Map.of(),initial),spec,
                new ArchiveRow("ba_mate","UPDATE",initial,complete)));
        assertEquals(2, rows.size());
        var connection = mock(Connection.class);
        var category = mock(PreparedStatement.class);
        var unit = mock(PreparedStatement.class);
        var categoryResult = mock(ResultSet.class);
        var unitResult = mock(ResultSet.class);
        when(connection.prepareStatement(contains("ba_mate_category"))).thenReturn(category);
        when(connection.prepareStatement(contains("mateUnit"))).thenReturn(unit);
        when(category.executeQuery()).thenReturn(categoryResult);
        when(categoryResult.next()).thenReturn(true,false,true,false,true,false);
        when(categoryResult.getString(1)).thenReturn("1","1",null);
        when(unit.executeQuery()).thenReturn(unitResult);
        when(unitResult.next()).thenReturn(true,false,true,false);
        var unitKeys = Map.of("米","3100","cm","4300");
        doAnswer(invocation -> {
            when(unitResult.getString(1)).thenReturn(unitKeys.get(invocation.getArgument(1, String.class)));
            return null;
        }).when(unit).setString(eq(1),anyString());
        try (var delivery = new ArchiveDelivery("cy", connection)) {
            var main = delivery.change(rows.get(0));
            var detail = delivery.change(rows.get(1));
            assertEquals("material_item", main.get("kind"));
            assertEquals(Map.of("code"," 0017","name","面料","category_id","71","purchase_unit_id","3100",
                    "process_unit_id","4300","accessory_flag","0","disabled_flag","0"),main.get("after"));
            assertEquals("material_item_spec", detail.get("kind"));
            assertEquals(Map.of("item_id","250","name","54英寸","accessory_flag","0","sort_order","0",
                    "default_spec","1","spec_price","80.0123"), detail.get("after"));
            // 分类树与物料类型判断不一致时，不能当普通面料发出。
            assertThrows(IllegalStateException.class, () -> delivery.change(rows.get(0)));
        }
    }

    /** 批量保存同号异名颜色，忽略会被衣智截断、去重的展示串，保留真实来源键、排序和名称。 */
    @Test
    void sameCodeColorsAreDeliveredAsSeparateRowsOfTheirOwner() throws Exception {
        var first = Map.<String,Object>of("tenant_id","171","id","85","mate_id","10","state","1",
                "order_id","8","color_code","01","color_name","白,灰");
        var second = Map.<String,Object>of("tenant_id","171","id","96","mate_id","10","state","1",
                "order_id","8","color_code","01","color_name","藏青");
        var old = Map.<String,Object>of("tenant_id","171","id","10","color_codes","01","color_names","白");
        var shown = new HashMap<>(old);
        shown.put("color_names", "白,灰,藏青");
        var changed = new HashMap<>(first);
        changed.put("color_name","米白");
        changed.put("order_id","126");
        var update = new ArchiveRow("ba_mate_colors","UPDATE",first,changed);
        var another = new ArchiveRow("ba_mate","INSERT",Map.of(),Map.of("id","20","tenant_id","171","code","X"));
        var detail = new ArchiveRow("ba_mate_colors","INSERT",Map.of(),second);
        var rows = catalog.select("cy",List.of(update,another,new ArchiveRow("ba_mate","UPDATE",old,shown),detail));
        assertEquals(List.of(update,detail,another), ArchiveDelivery.groupMaterials(rows));
        var connection = mock(Connection.class);
        var statement = mock(PreparedStatement.class);
        var result = mock(ResultSet.class);
        when(connection.prepareStatement(contains("ba_mate_category"))).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(result);
        when(result.next()).thenReturn(true,false,true,false,true,false);
        when(result.getString(1)).thenReturn("2");
        try (var delivery = new ArchiveDelivery("cy", connection)) {
            var color = delivery.change(update);
            assertEquals("material_item_color",color.get("kind"));
            assertEquals("85",color.get("sourceKey"));
            assertEquals(Map.of("item_id","10","accessory_flag","1","code","01","name","白,灰","sort_order","8"),color.get("before"));
            assertEquals(Map.of("item_id","10","accessory_flag","1","code","01","name","米白","sort_order","126"),color.get("after"));
            assertEquals("96",delivery.change(detail).get("sourceKey"));
            verify(statement,times(3)).setString(1,"10");
        }
    }

    /** 停用和恢复沿用原明细身份；其他企业、仅变更衣智独有属性和换父档均不得进入目标。 */
    @Test
    void aDisabledColorCanReturnOnlyToItsOriginalMaterial() {
        var enabled = Map.<String,Object>of("tenant_id","171","id","81","mate_id","10","state","1",
                "order_id","0","color_code","01","color_name","白");
        var off = new HashMap<>(enabled);
        off.put("state","0");
        var disabled = new ArchiveRow("ba_mate_colors","UPDATE",enabled,off);
        var restored = new ArchiveRow("ba_mate_colors","UPDATE",off,enabled);
        assertEquals(List.of(new ArchiveRow("ba_mate_colors","DELETE",enabled,Map.of())), catalog.select("cy",List.of(disabled)));
        assertEquals(List.of(new ArchiveRow("ba_mate_colors","INSERT",Map.of(),enabled)), catalog.select("cy",List.of(restored)));
        assertTrue(catalog.select("cy", List.of(disabled, restored)).isEmpty());
        var local = new HashMap<>(enabled);
        local.put("foreign_name","White");
        assertTrue(catalog.select("cy",List.of(new ArchiveRow("ba_mate_colors","UPDATE",enabled,local))).isEmpty());
        local.put("mate_id","11");
        assertThrows(IllegalStateException.class, () ->
                catalog.select("cy",List.of(new ArchiveRow("ba_mate_colors","UPDATE",off,local))));
        local.put("tenant_id","172");
        assertTrue(catalog.select("cy",List.of(new ArchiveRow("ba_mate_colors","INSERT",Map.of(),local))).isEmpty());
    }

    /** 流程：只传业务变化 -> 验证审批、明细、主键、清空和单选文字不被拆坏。 */
    @Test
    void fullImagesAreReducedToChangedColumns() throws Exception {
        var before = Map.<String,Object>of("tenant_id","171","id","37","code","0017","link_tel","0199",
                "brand_ids","9,10","brands","甲,乙","main_category_ids","77","factory_certification_require","含,逗号");
        var after = new HashMap<>(before);
        after.put("link_tel",null);
        after.put("brand_ids","10,9");
        after.put("brands","乙,甲");
        after.put("main_category_ids","");
        after.put("modify_user_id","81");
        var update = new ArchiveRow("ba_customer","UPDATE",before,after);
        try (var delivery = new ArchiveDelivery("cy", mock(Connection.class))) {
            var change = delivery.change(catalog.select("cy",List.of(update)).get(0));
            var values = JSON.valueToTree(change.get("after"));
            assertTrue(values.has("contact_phone") && values.get("contact_phone").isNull());
            assertEquals("[\"10\",\"9\"]", values.get("brand_ids").asText());
            assertEquals("[]", values.get("main_categories").asText());
            assertEquals(3,values.size());
            var create = delivery.change(new ArchiveRow("ba_customer","INSERT",Map.of(),before));
            var inserted = JSON.valueToTree(create.get("after"));
            assertEquals("0017", inserted.get("code").asText());
            assertEquals("[\"含,逗号\"]", inserted.get("factory_certification_require").asText());
            var delete = delivery.change(new ArchiveRow("ba_customer","DELETE",
                    Map.of("id","2","code","0017","name","样本","state","0","brand_ids","1,2"),Map.of()));
            assertEquals(Map.of("code","0017","name","样本","status","0"),delete.get("before"));
            assertEquals(Map.of(),delete.get("after"));
        }
    }

    /** 流程：回执晚于业务行到达 -> 整笔排除；无回执时按行用途和独有资料边界取数。 */
    @Test
    void lateReceiptSuppressesTheWholeReceiveTransaction() {
        var bank = new ArchiveRow("product_pattern","INSERT",Map.of(), Map.of("kind","BANK","id","1"));
        var pattern = new ArchiveRow("product_pattern","INSERT",Map.of(), Map.of("kind","ORDER","id","2"));
        var rule = new ArchiveRow("basic_warehouse_rule","INSERT",Map.of(), Map.of("id","5"));
        var workday = new ArchiveRow("basic_workday","INSERT",Map.of(), Map.of("id","6"));
        var receipt = new ArchiveRow("archive_sync_receipt","INSERT", Map.of(),
                Map.of("source_system","YIZHI","source_scope","171","local_scope","di_plus","event_key","e"));
        assertEquals(List.of(bank), catalog.select("di_plus",List.of(bank,pattern,rule,workday)));
        assertTrue(catalog.select("di_plus",List.of(bank,pattern,receipt)).isEmpty());
        assertThrows(IllegalStateException.class, () -> catalog.select("cy",List.of(receipt)));
    }

    /** 流程：精确区分拒绝和未明 -> 同一次恢复不换请求号 -> 人工确认未提交后才换号。 */
    @Test
    void requestIdentityAndRejectionSurviveReplay() throws Exception {
        String key = "binlog:cy:gen1:bin.00002:512";
        var data = Map.of("eventKey",key,"status","REJECTED");
        var rejected = JSON.valueToTree(Map.of("code",30001,"data",data));
        assertEquals("REJECTED",ArchiveDelivery.verifyResponse(rejected,key).get("status").asText());
        assertThrows(IOException.class, () -> ArchiveDelivery.verifyResponse(rejected,key+"1"));
        var ambiguous = JSON.valueToTree(Map.of("code",30001,"data",Map.of("eventKey",key,"status","APPLIED")));
        assertThrows(IOException.class, () -> ArchiveDelivery.verifyResponse(ambiguous,key));
        assertEquals(ArchiveDelivery.requestId(key,"0"), ArchiveDelivery.requestId(key,"0"));
        assertNotEquals(ArchiveDelivery.requestId(key,"0"), ArchiveDelivery.requestId(key,"1"));
    }
}

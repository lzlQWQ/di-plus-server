package com.diluxue.diplus.sync;

import java.io.BufferedWriter;
import java.io.StringWriter;
import java.sql.DriverManager;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static com.diluxue.diplus.sync.ArchiveDecoder.JSON;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 在隔离内存库验证真实查询、产品存量分组及两端来源判定，不连接联调库。
 * @author lzl
 * @since 2026/12/31
 */
class ArchiveProductIntegrationTest {
    /** 输出脱敏的两笔独立测试事件，供接收端跨模块核验；审核资料仅为内存库测试夹具。 */
    @Test
    void exportsReviewExamplesForReceiver() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:h2:mem:;MODE=MySQL"); var sql = db.createStatement();
             var delivery = new ArchiveDelivery("cy", db, new HashMap<>())) {
            sql.execute("CREATE TABLE archive_sync_link(source_system VARCHAR,source_scope VARCHAR,local_scope VARCHAR,"
                    + "kind VARCHAR,local_key VARCHAR,source_key VARCHAR)");
            sql.execute("CREATE TABLE sm_user(tenant_id INT,id INT,name VARCHAR,is_mobile INT)");
            sql.execute("INSERT INTO sm_user VALUES(171,31,'测试审核员',0),(172,32,'测试审核员',0)");
            var first = Map.<String,Object>of("id","71","item_id","7","color_id","21","size_id","22",
                    "barcode","0".repeat(149)+"1","item_check_state","0","price_state","0");
            var second = new HashMap<>(first);
            second.put("id","72");
            second.put("size_id","23");
            second.put("barcode","0".repeat(66)+"2");
            second.put("item_check_state","1");
            second.put("item_check_name",null);
            second.put("item_check_time",null);
            var one = delivery.change(new ArchiveRow("ba_sku","INSERT",Map.of(),first));
            var missing = delivery.change(new ArchiveRow("ba_sku","INSERT",Map.of(),second));
            assertFalse(JSON.valueToTree(missing).required("after").has("barcode_approver_id"));
            second.put("id","73");
            second.put("item_check_name","测试审核员");
            second.put("item_check_time","2026-12-30 12:00:00");
            var reviewed = delivery.change(new ArchiveRow("ba_sku","INSERT",Map.of(),second));
            assertEquals("31", JSON.valueToTree(reviewed).required("after").required("barcode_approver_id").asText());
            JSON.writeValue(java.nio.file.Path.of("target","sku-reviews.json").toFile(),
                    List.of(List.of(one, missing), List.of(one, reviewed)));
        }
    }

    /** 套装编号在首页、普通子款在末页时，两端都应先交付普通款和规格。 */
    @Test
    void ordinaryItemsPrecedeEarlierSetsAcrossSnapshotPages() throws Exception {
        for (boolean old : List.of(true, false)) {
            try (var db = DriverManager.getConnection("jdbc:h2:mem:;MODE=MySQL"); var sql = db.createStatement()) {
                String item = old ? "ba_item" : "product_item", part = old ? "ba_item_suit" : "product_set_part";
                String sku = old ? "ba_sku" : "product_sku";
                sql.execute("CREATE TABLE " + item + "(id INT PRIMARY KEY,tenant_id INT,owner_set_id INT)");
                sql.execute("CREATE TABLE " + sku + "(id INT PRIMARY KEY,tenant_id INT,item_id INT)");
                sql.execute("CREATE TABLE " + part + "(id INT PRIMARY KEY,tenant_id INT,"
                        + (old ? "item_id INT,sub_item_id INT)" : "set_item_id INT,child_item_id INT)"));
                sql.execute("INSERT INTO " + item + " SELECT X,171,NULL FROM SYSTEM_RANGE(1,101)");
                sql.execute("INSERT INTO " + part + " VALUES(80,171,1,101)");
                sql.execute("INSERT INTO " + sku + " VALUES(23,171,101)");
                var fields = JSON.readTree(old ? """
                        {"ba_item":["id","tenant_id"], "ba_item_suit":["id","tenant_id","item_id","sub_item_id"],
                         "ba_sku":["id","tenant_id","item_id"]}
                        """ : """
                        {"product_item":{"columns":["id","owner_set_id"]},
                         "product_set_part":{"columns":["id","set_item_id","child_item_id"]},
                         "product_sku":{"columns":["id","item_id"]}}
                        """);
                var output = new StringWriter();
                try (var writer = new BufferedWriter(output)) {
                    assertEquals(101,ArchiveSyncJob.exportProducts(sql, fields, Set.of(), old, writer));
                }
                var groups = output.toString().lines().toList();
                assertEquals(sku, JSON.readValue(groups.get(99), ArchiveSyncJob.Group.class).rows().get(1).table());
                assertEquals(part, JSON.readValue(groups.get(100), ArchiveSyncJob.Group.class).rows().get(1).table());
            }
        }
    }

    /** 同色同码按款内品牌区分，不能按同名品牌、其他企业或其他款的关系配号。 */
    @Test
    void skuUsesOnlyTheUniqueBrandOfItsOwnStyle(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        var codesAtEvent = new HashMap<String,String>();
        try (var db = DriverManager.getConnection("jdbc:h2:mem:;MODE=MySQL"); var sql = db.createStatement();
             var delivery = new ArchiveDelivery("cy", db, codesAtEvent)) {
            sql.execute("CREATE TABLE archive_sync_link(source_system VARCHAR,source_scope VARCHAR,local_scope VARCHAR,"
                    + "kind VARCHAR,local_key VARCHAR,source_key VARCHAR)");
            sql.execute("CREATE TABLE ba_item(tenant_id INT,id INT,brand VARCHAR)");
            sql.execute("CREATE TABLE ba_brand(tenant_id INT,id INT,name VARCHAR,code VARCHAR)");
            sql.execute("CREATE TABLE ba_item_brand(tenant_id INT,id INT,item_id INT,brand_id INT,brand_item_code VARCHAR)");
            sql.execute("INSERT INTO ba_item VALUES(171,8,'甲')");
            sql.execute("INSERT INTO ba_brand VALUES(171,7,'甲','01'),(171,9,'乙','02')");
            // 源库已经连续改到 Y04，第一次新增规格仍须按封存时的 Y01 交付。
            sql.execute("INSERT INTO ba_item_brand VALUES(171,11,8,7,'Y04'),(171,12,8,9,'Y02'),(171,13,6,7,'其他')");
            var baseline = List.of(new ArchiveRow("ba_item_brand","INSERT",Map.of(),
                    Map.<String,Object>of("id","11","tenant_id","171","brand_item_code","Y01")),
                    new ArchiveRow("ba_item_brand","INSERT",Map.of(),
                    Map.<String,Object>of("id","12","tenant_id","171","brand_item_code","Y02")));
            var path = dir.resolve("products.jsonl");
            var content = JSON.writeValueAsBytes(new ArchiveSyncJob.Group("product_item", baseline));
            java.nio.file.Files.write(path, content);
            var digest = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(content));
            JSON.writeValue(dir.resolve("checkpoint.json").toFile(),Map.of("database","cy","schema","cy",
                    "manifest","products.jsonl","generation","g1","file","bin.01","position",42,"sha256",digest));
            assertThrows(IllegalStateException.class, () -> ArchiveSyncJob.initializeBrands(path,digest,"g1","bin.02",42,codesAtEvent));
            ArchiveSyncJob.initializeBrands(path,digest,"g1","bin.01",42,codesAtEvent);
            var brand = delivery.change(new ArchiveRow("ba_item_brand","INSERT", Map.of(),
                    Map.of("id","11","item_id","8","brand_id","7")));
            assertEquals("1", JSON.valueToTree(brand).required("after").required("primary_flag").asText());
            var one = Map.<String,Object>of("id","5","item_id","8","color_id","2","size_id","3","brand_code","01","brand","甲");
            var two = Map.<String,Object>of("id","6","item_id","8","color_id","2","size_id","3","brand_code","02","brand","乙");
            for (var sku : List.of(one,two)) {
                var result = JSON.valueToTree(delivery.change(new ArchiveRow("ba_sku","INSERT",Map.of(),sku))).required("after");
                assertEquals(sku == one ? "11" : "12", result.required("item_brand_id").asText());
                assertEquals("Y" + sku.get("brand_code"), result.required("brand_item_code").asText());
            }
            var changed = new HashMap<>(two);
            changed.put("id","5");
            var update = JSON.valueToTree(delivery.change(new ArchiveRow("ba_sku","UPDATE",one,changed)));
            assertEquals("11", update.required("before").required("item_brand_id").asText());
            assertEquals("12", update.required("after").required("item_brand_id").asText());
            // 第一笔改品牌款号，不能通过查源库现有 SKU 把后一笔新增规格提前带给接收方。
            var previous = Map.<String,Object>of("id","11","item_id","8","brand_id","7","brand_item_code","Y01","tenant_id","171");
            var renamed = new HashMap<>(previous);
            renamed.put("brand_item_code","Y03");
            var codes = delivery.change(new ArchiveRow("ba_item_brand","UPDATE",previous,renamed));
            assertEquals("product_item_brand", codes.get("kind"));
            assertEquals("11", codes.get("sourceKey"));
            assertEquals(Map.of("item_id","8","brand_item_code","Y01"), codes.get("before"));
            assertEquals(Map.of("item_id","8","brand_item_code","Y03"), codes.get("after"));
            ArchiveDelivery.recordBrands(codesAtEvent,List.of(new ArchiveRow("ba_item_brand","UPDATE",previous,renamed)));
            var newer = new HashMap<>(one);
            newer.put("id","7");
            var following = delivery.change(new ArchiveRow("ba_sku","INSERT",Map.of(),newer));
            assertEquals("7", following.get("sourceKey"));
            assertEquals("Y03", JSON.valueToTree(following).required("after").required("brand_item_code").asText());
            var last = new HashMap<>(renamed);
            last.put("brand_item_code","Y04");
            var secondChange = new ArchiveRow("ba_item_brand","UPDATE",renamed,last);
            ArchiveDelivery.recordBrands(codesAtEvent,List.of(secondChange));
            assertEquals("Y03", JSON.valueToTree(delivery.change(secondChange)).required("before").required("brand_item_code").asText());
            assertEquals("Y04",codesAtEvent.get("11"));
            sql.execute("INSERT INTO ba_item_brand VALUES(171,14,8,7,'重复')");
            assertThrows(IllegalStateException.class, () -> delivery.change(new ArchiveRow("ba_sku","INSERT",Map.of(),one)));
            sql.execute("DELETE FROM ba_item_brand WHERE item_id=8");
            assertThrows(IllegalStateException.class, () -> delivery.change(new ArchiveRow("ba_sku","INSERT",Map.of(),one)));
        }
    }

    /** 子分类移动后可能早于新上级建档；缺失或成环时不能生成可执行清单。 */
    @Test
    void snapshotOrdersParentsAndRejectsOrphansAndCycles() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:h2:mem:;MODE=MySQL"); var sql = db.createStatement()) {
            sql.execute("CREATE TABLE ba_color_category(id INT PRIMARY KEY,parent_id INT,tenant_id INT)");
            sql.execute("INSERT INTO ba_color_category VALUES(1,5,171),(5,NULL,171),(6,0,172)");
            var fields = JSON.readTree("""
                    {"ba_color_category":["id","parent_id","tenant_id"]}
                    """);
            var out = new StringWriter();
            try (var writer = new BufferedWriter(out)) {
                assertEquals(2, ArchiveSyncJob.exportProducts(sql, fields, Set.of(), true, writer));
                writer.flush();
                assertEquals("5", JSON.readTree(out.toString().lines().findFirst().orElseThrow()).findValue("id").asText());
                for (int parent : List.of(1,6)) {
                    sql.execute("UPDATE ba_color_category SET parent_id=" + parent + " WHERE id=5");
                    assertThrows(IllegalStateException.class, () -> ArchiveSyncJob.exportProducts(sql, fields, Set.of(), true, writer));
                }
            }
        }
    }

    /** 只用本企业唯一的非移动用户核对审核人；尺寸单位取主档，不把测量方法当作单位。 */
    @Test
    void technicalReviewAndMeasurementUseTenantReferences() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:h2:mem:;MODE=MySQL");
             var query = db.createStatement();
             var delivery = new ArchiveDelivery("cy", db)) {
            query.execute("CREATE TABLE sm_user(id INT,tenant_id INT,name VARCHAR(30),is_mobile INT)");
            query.execute("INSERT INTO sm_user VALUES(9,171,'甲',0),(8,172,'甲',0),(7,171,'甲',1)");
            var previous = Map.<String,Object>of("id","23","size_state","0");
            var next = Map.<String,Object>of("id","23","size_state","1","size_name","甲","size_time","2026-12-31 09:00:00");
            var row = new ArchiveRow("ba_item","UPDATE",previous,next);
            var review = JSON.valueToTree(delivery.technicalReviews(row)).required(0).required("after");
            assertEquals("9", review.required("approver_id").asText());
            assertEquals("grade", review.required("group_code").asText());
            var undo = delivery.technicalReviews(new ArchiveRow("ba_item","UPDATE",next,previous));
            assertTrue(JSON.valueToTree(undo).required(0).required("after").required("approver_id").isNull());
            query.execute("INSERT INTO sm_user VALUES(10,171,'甲',0)");
            assertThrows(IllegalStateException.class, () -> delivery.technicalReviews(row));
            query.execute("CREATE TABLE ba_item(id INT,tenant_id INT,size_unit VARCHAR(20))");
            query.execute("INSERT INTO ba_item VALUES(23,171,'in'),(23,172,'cm')");
            query.execute("CREATE TABLE archive_sync_link(source_system VARCHAR,source_scope VARCHAR,local_scope VARCHAR,"
                    + "kind VARCHAR,local_key VARCHAR,source_key VARCHAR)");
            var head = new ArchiveRow("ba_item_part_size","INSERT",Map.of(),
                    Map.of("id","7","tenant_id","171","item_id","23","measure","平铺"));
            assertEquals("in", JSON.valueToTree(delivery.change(head)).required("after").required("size_unit").asText());
        }
    }

    /** 款号按秒记录，风格按小时记录；超出目标分钟精度时禁止静默舍入。 */
    @Test
    void itemSecondsAndStyleHoursBecomeMinutesWithoutRounding() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:h2:mem:;MODE=MySQL");
             var delivery = new ArchiveDelivery("cy", db)) {
            // 同一主档从启用到停用，只发送发生变化的业务列。
            var enabled = Map.<String, Object>of("id", "34", "tenant_id", "171", "state", "1", "work_hours", "90");
            var disabled = Map.<String, Object>of("id", "34", "tenant_id", "171", "state", "0", "work_hours", "90");
            var insert = delivery.change(new ArchiveRow("ba_item", "INSERT", Map.of(), enabled));
            assertEquals(Map.of("production_minutes", "1.5000", "disabled_flag", "0"), insert.get("after"));
            var update = delivery.change(new ArchiveRow("ba_item", "UPDATE", enabled, disabled));
            assertEquals(Map.of("disabled_flag", "0"), update.get("before"));
            assertEquals(Map.of("disabled_flag", "1"), update.get("after"));
            var second = new ArchiveRow("ba_item", "INSERT", Map.of(), Map.of("id", "35", "tenant_id", "171", "work_hours", "1"));
            assertThrows(IllegalStateException.class, () -> delivery.change(second));
            // 衣智款式风格 1.5 小时必须得到 90 分钟，不能复用款号的秒数规则。
            var style = delivery.change(new ArchiveRow("ba_item_style", "INSERT", Map.of(),
                    Map.of("id", "36", "tenant_id", "171", "work_hours", "1.50")));
            assertEquals(0, new java.math.BigDecimal("90").compareTo(new java.math.BigDecimal(
                    JSON.valueToTree(style.get("after")).required("work_minutes").asText())));
        }
    }

    /** 跨系统引用用建档原键；重放同一更新不能把零价、清空与未提交混为一谈。 */
    @Test
    void referenceResolutionAndExplicitClearsSurviveReplay() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:h2:mem:;MODE=MySQL;DATABASE_TO_LOWER=TRUE");
             var query = db.createStatement();
             var delivery = new ArchiveDelivery("cy", db)) {
            query.execute("CREATE TABLE archive_sync_link(source_system VARCHAR(20), source_scope VARCHAR(20),"
                    + " local_scope VARCHAR(20), kind VARCHAR(60), local_key VARCHAR(40), source_key VARCHAR(40))");
            query.execute("INSERT INTO archive_sync_link VALUES ('DIPLUS','di_plus','171','product_color','8','700009'),"
                    + "('DIPLUS','di_plus','172','product_color','8','700010')");
            query.execute("INSERT INTO archive_sync_link VALUES ('DIPLUS','di_plus','171','partner_archive','8','88')");
            var factories = new ArchiveRow("ba_item","INSERT",Map.of(),Map.of("id","9","tenant_id","171","factory_id","8,10"));
            assertEquals("DIPLUS:88,10", JSON.valueToTree(delivery.change(factories)).required("after").required("factory_id").asText());
            var chosen = new HashMap<String,Object>(Map.of("id","8","item_id","9","mate_id","13","weight","120.2500"));
            chosen.put("element", null);
            var original = JSON.valueToTree(delivery.change(new ArchiveRow("ba_item_mate","INSERT",Map.of(),chosen))).required("after");
            assertEquals("120.2500", original.required("weight").asText());
            assertTrue(original.required("element").isNull());
            var refreshed = new HashMap<>(chosen);
            refreshed.put("weight", null);
            refreshed.put("element", "棉");
            var refresh = JSON.valueToTree(delivery.change(new ArchiveRow("ba_item_mate","UPDATE",chosen,refreshed)));
            assertEquals("120.2500", refresh.required("before").required("weight").asText());
            assertTrue(refresh.required("after").required("weight").isNull());
            assertEquals("棉",refresh.required("after").required("element").asText());
            // 本地新款引用迪加原建颜色，只有颜色键按接收登记还原。
            var color = new ArchiveRow("ba_item_colors", "INSERT", Map.of(),
                    Map.of("id", "42", "tenant_id", "171", "item_id", "9", "color_id", "8", "color_code", "001"));
            assertEquals(Map.of("item_id", "9", "color_id", "DIPLUS:700009", "code", "001"), delivery.change(color).get("after"));
            // 主档明确清空备注、吊牌价置零，款名保持原样。
            var before = Map.<String, Object>of("id", "9", "tenant_id", "171", "name", "外套", "remark", "样衣", "tag_price", "8.1000");
            var after = new HashMap<>(before);
            after.put("remark", null);
            after.put("tag_price", "0.0000");
            var update = new ArchiveRow("ba_item", "UPDATE", before, after);
            var converted = delivery.change(update);
            assertEquals(converted, delivery.change(update));
            var values = JSON.valueToTree(converted.get("after"));
            assertTrue(values.required("remark").isNull());
            assertEquals("0.0000", values.required("tag_price").asText());
            assertFalse(values.has("name"));
        }
    }

    /** 工艺库保留明确的分类来源和审核状态，其他租户、版单和越界移动不能混入。 */
    @Test
    void onlyTenantBankRowsReachTheProductPatternReceiver() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:h2:mem:;MODE=MySQL");
             var delivery = new ArchiveDelivery("cy", db)) {
            // 同一批次含两家企业、同号版单，收集后只应存在一条工艺库记录。
            var catalog = new ArchiveCatalog();
            var bank = new ArchiveRow("ba_craft_bank", "INSERT", Map.of(),
                    Map.of("id", "60", "tenant_id", "171", "catgory_id", "51", "wp_name", "上袖", "state", "1"));
            var foreign = new ArchiveRow("ba_craft_bank", "INSERT", Map.of(), Map.of("id", "61", "tenant_id", "172"));
            var pattern = new ArchiveRow("ba_version", "INSERT", Map.of(), Map.of("id", "60", "tenant_id", "171"));
            assertEquals(List.of(bank), catalog.select("cy", List.of(pattern, bank, foreign)));
            var change = delivery.change(bank);
            assertEquals("product_pattern", change.get("kind"));
            assertEquals(Map.of("category", "51", "name", "上袖", "approved", "1"), change.get("after"));
            var move = new ArchiveRow("ba_craft_bank", "UPDATE", bank.after(), foreign.after());
            assertThrows(IllegalStateException.class, () -> catalog.select("cy", List.of(move)));
            var local = new ArchiveRow("product_pattern", "INSERT", Map.of(), Map.of("id", "71", "kind", "BANK"));
            var version = new ArchiveRow("product_pattern", "INSERT", Map.of(), Map.of("id", "72", "kind", "PATTERN"));
            assertEquals(List.of(local), catalog.select("di_plus", List.of(local, version)));
        }
    }

    /** 衣智同租户的本地款、接收款和另一企业款同时存在，只有本地款及其明细进入清单。 */
    @Test
    void exportPreservesLocalStyleWithItsOwnColorsSizesAndPrices() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:h2:mem:;MODE=MySQL;DATABASE_TO_LOWER=TRUE");
             var query = db.createStatement()) {
            query.execute("CREATE TABLE ba_item(id INT PRIMARY KEY, tenant_id INT, code VARCHAR(50), state INT)");
            query.execute("CREATE TABLE ba_item_colors(id INT PRIMARY KEY, tenant_id INT, item_id INT, color_code VARCHAR(50), order_id INT)");
            query.execute("CREATE TABLE ba_item_sizes(id INT PRIMARY KEY, tenant_id INT, item_id INT, size_code VARCHAR(50), order_id INT)");
            query.execute("CREATE TABLE ba_sku(id INT PRIMARY KEY, tenant_id INT, item_id INT, color_id INT, size_id INT, tag_price DECIMAL(10,4))");
            query.execute("INSERT INTO ba_item VALUES (10,171,' 001 ',0),(11,171,'002',1),(12,172,'003',1)");
            query.execute("INSERT INTO ba_item_colors VALUES (20,171,10,'01',1),(21,171,11,'02',1),(22,172,10,'03',2)");
            query.execute("INSERT INTO ba_item_sizes VALUES (30,171,10,'XL',1),(31,171,11,'L',1)");
            query.execute("INSERT INTO ba_sku VALUES (40,171,10,20,30,80.0123),(41,171,11,21,31,99.9999)");
            // 仅声明测试库具有的列，从实际导出入口执行 SQL 并检查序列化后的业务值。
            var fields = JSON.readTree("""
                    {"ba_item":["id","tenant_id","code","state"],
                     "ba_item_colors":["id","tenant_id","item_id","color_code","order_id"],
                     "ba_item_sizes":["id","tenant_id","item_id","size_code","order_id"],
                     "ba_sku":["id","tenant_id","item_id","color_id","size_id","tag_price"]}
                    """);
            // 第二款已有接收登记，连同没有单独登记的明细均不得导出。
            var output = new StringWriter();
            try (var writer = new BufferedWriter(output)) {
                assertEquals(1, ArchiveSyncJob.exportProducts(query, fields, Set.of("product_item:11"), true, writer));
            }
            assertEquals(1, output.toString().lines().count());
            // 重新按增量相同的规则投影，校验所有关联均为第一款的真实来源键。
            var group = JSON.readValue(output.toString(), ArchiveSyncJob.Group.class);
            var rows = new ArchiveCatalog().select("cy", group.rows());
            assertEquals(List.of("ba_item", "ba_item_colors", "ba_item_sizes", "ba_sku"),
                    rows.stream().map(ArchiveRow::table).toList());
            assertEquals(" 001 ", rows.get(0).after().get("code"));
            assertEquals("0", rows.get(0).after().get("state"));
            assertEquals("01", rows.get(1).after().get("color_code"));
            assertEquals("XL", rows.get(2).after().get("size_code"));
            assertEquals("20", rows.get(3).after().get("color_id"));
            assertEquals("30", rows.get(3).after().get("size_id"));
            assertEquals("80.0123", rows.get(3).after().get("tag_price"));
        }
    }

    /** 迪加复合键附件随主档，独立工艺库只取 BANK；孤立明细不能被当作独立档案导出。 */
    @Test
    void diPlusExportSeparatesBankFromPatternAndRejectsOrphanFiles() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:h2:mem:;MODE=MySQL;DATABASE_TO_LOWER=TRUE");
             var query = db.createStatement()) {
            query.execute("CREATE TABLE product_item(id BIGINT PRIMARY KEY, code VARCHAR(64), deleted INT, owner_set_id BIGINT)");
            query.execute("CREATE TABLE product_item_attachment(item_id BIGINT, file_id BIGINT, deleted INT, PRIMARY KEY(item_id,file_id))");
            query.execute("CREATE TABLE product_pattern(id BIGINT PRIMARY KEY, kind VARCHAR(16), name VARCHAR(80))");
            query.execute("INSERT INTO product_item VALUES (21,'款甲',1,NULL),(22,'款乙',0,NULL),(700,'子款',1,21)");
            query.execute("INSERT INTO product_item_attachment VALUES (21,200,1),(22,201,0)");
            query.execute("INSERT INTO product_pattern VALUES (31,'BANK','领口压线'),(32,'PATTERN','样版')");
            // 复合键没有 id；生产查询必须按所属款和文件键排序。
            var fields = JSON.readTree("""
                    {"product_item":{"columns":["id","code","deleted","owner_set_id"]},
                     "product_item_attachment":{"columns":["item_id","file_id","deleted"]},
                     "product_pattern":{"columns":["id","kind","name"]}}
                    """);
            // 已删原建款仍须传送删除标记，接收款和其后补附件不回流。
            var output = new StringWriter();
            try (var writer = new BufferedWriter(output)) {
                assertEquals(2, ArchiveSyncJob.exportProducts(query, fields, Set.of("product_item:22"), false, writer));
            }
            // 先完整交付款号，再独立交付工艺库。
            var lines = output.toString().lines().toList();
            assertEquals(2, lines.size());
            var item = JSON.readValue(lines.get(0), ArchiveSyncJob.Group.class);
            assertEquals("product_item", item.type());
            assertEquals(3, item.rows().size());
            assertEquals("1", item.rows().get(0).after().get("deleted"));
            assertEquals("21", item.rows().get(1).after().get("owner_set_id"));
            assertEquals("200", item.rows().get(2).after().get("file_id"));
            var bank = JSON.readValue(lines.get(1), ArchiveSyncJob.Group.class);
            assertEquals("product_pattern", bank.type());
            assertEquals(1, bank.rows().size());
            assertEquals("BANK", bank.rows().get(0).after().get("kind"));
            query.execute("INSERT INTO product_item_attachment VALUES (23,202,0)");
            try (var writer = new BufferedWriter(new StringWriter())) {
                assertThrows(IllegalStateException.class,
                        () -> ArchiveSyncJob.exportProducts(query, fields, Set.of("product_item:22"), false, writer));
            }
        }
    }

    /** 用真实对照查询验证主档、后补明细不回流；本端另建的款号及其明细仍须传递。 */
    @Test
    void ownerLinksPreventEchoInBothDirections() throws Exception {
        for (String database : List.of("cy", "di_plus")) {
            // 每个方向独占一个空库，不能依赖另一方向同号的对照。
            boolean old = "cy".equals(database);
            try (var db = DriverManager.getConnection("jdbc:h2:mem:;MODE=MySQL;DATABASE_TO_LOWER=TRUE");
                 var query = db.createStatement();
                 var delivery = new ArchiveDelivery(database, db)) {
                query.execute("CREATE TABLE archive_sync_link(local_scope VARCHAR(20), kind VARCHAR(60), local_key VARCHAR(40))");
                query.execute("INSERT INTO archive_sync_link VALUES ('171','product_item','10'),('di_plus','product_item','11')");
                // 互换两个编号的建档方，防止仅凭主键或错误租户判断来源。
                for (String id : List.of("10", "11")) {
                    // 对照中只登记主档，验证新补款色和规格不能倒传。
                    boolean nativeOwner = old == id.equals("11");
                    var master = new ArchiveRow(old ? "ba_item" : "product_item", "INSERT", Map.of(), Map.of("id", id));
                    assertEquals(nativeOwner, delivery.owned(master));
                    // 新增抽验不限制既有原建款改名、删除，接收方对同号记录的操作仍不回传。
                    var catalog = new ArchiveCatalog();
                    var before = Map.<String,Object>of("id",id,"tenant_id","171","name","旧款");
                    var after = Map.<String,Object>of("id",id,"tenant_id","171","name","改名");
                    for (var event : List.of(new ArchiveRow(master.table(),"UPDATE",before,after),
                            new ArchiveRow(master.table(),"DELETE",after,Map.of()))) {
                        var selected = catalog.select(database,List.of(event));
                        assertEquals(1,selected.size());
                        assertEquals(event.operation(),selected.get(0).operation());
                        assertEquals(nativeOwner,delivery.owned(selected.get(0)));
                    }
                    for (String detail : old ? List.of("ba_item_colors", "ba_sku") : List.of("product_item_color", "product_sku")) {
                        // 子项主键与父档不同，必须核对 item_id 的来源。
                        var row = new ArchiveRow(detail, "INSERT", Map.of(), Map.of("id", "90", "item_id", id));
                        assertEquals(nativeOwner, delivery.owned(row));
                    }
                }
            }
        }
    }
}

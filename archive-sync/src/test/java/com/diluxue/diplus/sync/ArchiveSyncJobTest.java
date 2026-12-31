package com.diluxue.diplus.sync;

import com.diluxue.diplus.sync.ArchiveDecoder.Event;
import com.diluxue.diplus.sync.ArchiveTransactions.Batch;
import io.debezium.connector.mysql.MySqlOffsetContext;
import io.debezium.connector.mysql.MySqlPartition;
import io.debezium.pipeline.source.spi.EventMetadataProvider;
import io.debezium.pipeline.txmetadata.TransactionMonitor;
import io.debezium.relational.TableId;
import io.debezium.util.SchemaNameAdjuster;
import org.apache.flink.api.common.state.ListState;
import org.apache.flink.api.common.state.ListStateDescriptor;
import org.apache.flink.api.connector.source.SourceOutput;
import org.apache.flink.api.connector.source.SourceReaderContext;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.metrics.groups.UnregisteredMetricsGroup;
import org.apache.flink.cdc.connectors.mysql.source.offset.BinlogOffset;
import org.apache.flink.cdc.connectors.mysql.source.split.MySqlBinlogSplit;
import org.apache.flink.cdc.connectors.mysql.source.reader.MySqlRecordEmitter;
import org.apache.flink.cdc.connectors.mysql.source.split.MySqlSplitState;
import org.apache.flink.cdc.connectors.mysql.source.split.SourceRecords;
import org.apache.flink.runtime.state.FunctionInitializationContext;
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment;
import org.apache.flink.util.Collector;
import org.apache.flink.api.common.state.OperatorStateStore;
import org.apache.flink.api.common.functions.util.ListCollector;
import org.apache.kafka.connect.data.Decimal;
import org.apache.kafka.connect.data.Schema;
import org.apache.kafka.connect.data.SchemaBuilder;
import org.apache.kafka.connect.data.Struct;
import org.apache.kafka.connect.source.SourceRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.diluxue.diplus.sync.ArchiveDecoder.JSON;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 用实际连接器的事务监视器、记录发射器、作业图和隔离内存库验证读取与恢复。
 *
 * @author lzl
 * @since 2026/12/29
 */
class ArchiveSyncJobTest {
    private static final String FILE = "mysql-bin.000017";
    private static final String TX = "file=" + FILE + ",pos=831";
    private static final Set<String> TABLES = Set.of("customer", "link", ArchiveCatalog.RECEIPT);
    private final List<String> results = new ArrayList<>();
    private final Collector<String> collector = new ListCollector<>(results);

    /** 仅替换 MySQL 位点查询。无主附件仍须阻止全量，不能影响增量起点的品牌关系。 */
    @Test
    void incrementalBrandsAreBoundToTheLogStart(@TempDir Path root) throws Exception {
        try (var db = java.sql.DriverManager.getConnection("jdbc:h2:mem:;MODE=MySQL"); var sql = db.createStatement()) {
            sql.execute("CREATE TABLE ba_item(id INT,tenant_id INT)");
            sql.execute("CREATE TABLE ba_item_picture(id INT,tenant_id INT,item_id INT)");
            sql.execute("INSERT INTO ba_item_picture VALUES(6234,171,83453)");
            sql.execute("CREATE TABLE ba_item_brand(id INT,tenant_id INT,brand_item_code VARCHAR)");
            sql.execute("INSERT INTO ba_item_brand VALUES(10,172,'other')");
            var fields = JSON.readTree("""
                    {"ba_item":["id","tenant_id"],"ba_item_picture":["id","tenant_id","item_id"]}
                    """);
            var failure = assertThrows(IllegalStateException.class, () -> ArchiveSyncJob.exportProducts(sql, fields,
                    Set.of(), true, new java.io.BufferedWriter(new java.io.StringWriter())));
            assertTrue(failure.getMessage().contains("ba_item_picture"));
            Connection source = mock(Connection.class, org.mockito.AdditionalAnswers.delegatesTo(db));
            Statement query = mock(Statement.class, org.mockito.AdditionalAnswers.delegatesTo(sql));
            doReturn(query).when(source).createStatement();
            doNothing().when(query).close();
            ResultSet point = mock(ResultSet.class);
            when(point.next()).thenReturn(true);
            when(point.getString("File")).thenReturn(FILE);
            when(point.getLong("Position")).thenReturn(831L);
            doReturn(point).when(query).executeQuery("SHOW BINARY LOG STATUS");
            for (int n : List.of(0, 1)) {
                if (n == 1) {
                    sql.execute("INSERT INTO ba_item_brand VALUES(11,171,'A01')");
                    db.commit();
                }
                String batch = "index" + n;
                assertEquals(n, ArchiveSyncJob.export(source,"cy",batch,"g1",root,"--incremental-brands"));
                Path dir = root.resolve("cy-" + batch);
                Path file = dir.resolve("incremental-brands.json");
                String sha = JSON.readTree(dir.resolve("checkpoint.json").toFile()).required("sha256").asText();
                assertThrows(IllegalArgumentException.class, () ->
                        ArchiveSyncJob.snapshot(file.toString(),"cy",batch,sha,TABLES,collector));
                assertTrue(results.isEmpty());
                var codes = new java.util.HashMap<String,String>();
                assertThrows(IllegalStateException.class, () -> ArchiveSyncJob.initializeBrands(file,sha,"g1",FILE,832,codes));
                assertThrows(IllegalStateException.class, () -> ArchiveSyncJob.initializeBrands(file,sha,"g2",FILE,831,codes));
                ArchiveSyncJob.initializeBrands(file,sha,"g1",FILE,831,codes);
                assertEquals(n == 0 ? Map.of() : Map.of("11","A01"), codes);
                if (n == 1) {
                    var update = new ArchiveRow("ba_item_brand","UPDATE",Map.of("id","11","tenant_id","171","brand_item_code","A01"),
                            Map.of("id","11","tenant_id","171","brand_item_code","A02"));
                    ArchiveDelivery.recordBrands(codes,List.of(update));
                    ArchiveDelivery.recordBrands(codes,List.of(update));
                    assertEquals(Map.of("11","A02"),codes);
                }
                Files.writeString(file," ",java.nio.file.StandardOpenOption.APPEND);
                assertThrows(IllegalStateException.class, () ->
                        ArchiveSyncJob.initializeBrands(file,sha,"g1",FILE,831,new java.util.HashMap<>()));
            }
            when(point.getLong("Position")).thenReturn(831L,831L,900L,900L);
            assertThrows(IllegalStateException.class, () ->
                    ArchiveSyncJob.export(source,"cy","moving","g1",root,"--incremental-brands"));
            assertFalse(Files.exists(root.resolve("cy-moving")));
        }
    }

    @Test
    void exportFeedsSnapshotWithVerifiedCoordinateAndOriginalValues(@TempDir Path root) throws Exception {
        Connection source = mock(Connection.class);
        Statement query = mock(Statement.class);
        when(source.createStatement()).thenReturn(query);
        ResultSet point = mock(ResultSet.class);
        when(point.next()).thenReturn(true);
        when(point.getString("File")).thenReturn(FILE);
        when(point.getLong("Position")).thenReturn(831L);
        when(query.executeQuery("SHOW BINARY LOG STATUS")).thenReturn(point);
        when(query.executeQuery("SELECT id FROM ba_customer WHERE tenant_id=171 LIMIT 1"))
                .thenReturn(mock(ResultSet.class));
        when(query.executeQuery(contains("FROM archive_sync_link WHERE local_scope='171'")))
                .thenReturn(mock(ResultSet.class));
        ResultSet customer = mock(ResultSet.class);
        when(customer.next()).thenReturn(true, false);
        when(customer.getString("id")).thenReturn("123");
        when(customer.getString("code")).thenReturn("0001");
        when(customer.getString("state")).thenReturn("0");
        when(customer.getString("tenant_id")).thenReturn("171");
        when(query.executeQuery(contains(" FROM ba_customer WHERE tenant_id=171 ORDER BY is_parent_company DESC,id")))
                .thenReturn(customer);
        ResultSet address = mock(ResultSet.class);
        when(address.next()).thenReturn(true, false);
        when(address.getString("id")).thenReturn("45");
        when(address.getString("customer_id")).thenReturn("123");
        when(address.getString("tenant_id")).thenReturn("171");
        when(query.executeQuery(contains(" FROM ba_customer_address WHERE tenant_id=171 ORDER BY customer_id,id")))
                .thenReturn(address);
        assertEquals(1, ArchiveSyncJob.export(source, "cy", "b1", "g1", root, false));
        verify(source).setReadOnly(true);
        verify(source).rollback();
        verify(source, never()).commit();
        Path directory = root.resolve("cy-b1");
        var metadata = JSON.readTree(Files.readString(directory.resolve("checkpoint.json")));
        assertEquals(FILE, metadata.required("file").asText());
        assertEquals(831, metadata.required("position").asLong());
        assertEquals("g1", metadata.required("generation").asText());
        ArchiveSyncJob.snapshot(directory.resolve("customers.jsonl").toString(), "cy", "b1",
                metadata.required("sha256").asText(), new ArchiveCatalog().tables("cy"), collector);
        Batch batch = JSON.readValue(results.get(0), Batch.class);
        assertEquals("snapshot:cy:b1:customer_archive:1", batch.key());
        assertEquals("0001", batch.rows().get(0).after().get("code"));
        assertEquals("0", batch.rows().get(0).after().get("state"));
        assertEquals("123", batch.rows().get(1).after().get("customer_id"));
        // 建立一致性视图期间位置变化，不发布可能漏行的清单。
        when(point.getLong("Position")).thenReturn(831L, 831L, 900L, 900L);
        assertThrows(IllegalStateException.class, () -> ArchiveSyncJob.export(source, "cy", "b2", "g1", root, false));
        assertFalse(Files.exists(root.resolve("cy-b2")));
    }

    @Test
    void materialExportKeepsDistinctColorRowsAndSkipsReceivedOwners() throws Exception {
        var query = mock(Statement.class);
        var items = mock(ResultSet.class);
        when(items.next()).thenReturn(true,true,false);
        when(items.getString("id")).thenReturn("11","12");
        when(items.getString("tenant_id")).thenReturn("171");
        var colors = mock(ResultSet.class);
        when(colors.next()).thenReturn(true,true,false);
        when(colors.getString("id")).thenReturn("43","44");
        when(colors.getString("tenant_id")).thenReturn("171");
        when(colors.getString("mate_id")).thenReturn("12");
        when(colors.getString("order_id")).thenReturn("1","3");
        when(colors.getString("state")).thenReturn("1");
        when(colors.getString("color_code")).thenReturn("01");
        when(colors.getString("color_name")).thenReturn("白色","藏,青");
        when(query.executeQuery(anyString())).thenAnswer(call -> {
            String sql = call.getArgument(0);
            assertTrue(sql.contains(" WHERE tenant_id=171 AND "));
            if (sql.contains(" FROM ba_mate ")) return items;
            assertTrue(sql.contains("mate_id IN (12)"));
            if (sql.contains(" FROM ba_mate_colors ")) {
                assertTrue(sql.endsWith("ORDER BY mate_id,order_id,id"));
                return colors;
            }
            return mock(ResultSet.class);
        });
        var output = new java.io.StringWriter();
        try (var writer = new java.io.BufferedWriter(output);
             var src = ArchiveSyncJob.class.getResourceAsStream("/archive-tables.json")) {
            int count = ArchiveSyncJob.exportMaterials(query, JSON.readTree(src).required("yizhi"),
                    Set.of("material_item:11"), true, writer);
            assertEquals(1,count);
        }
        var group = JSON.readValue(output.toString(), ArchiveSyncJob.Group.class);
        var selected = new ArchiveCatalog().select("cy", group.rows());
        assertEquals(List.of("12","43","44"),selected.stream().map(r -> r.after().get("id")).toList());
        assertEquals("藏,青",selected.get(2).after().get("color_name"));
        verify(query).executeQuery(contains("mate_id IN (12) AND type=1"));
    }

    @Test
    void exportKeepsBrandOrderAndDeletionButRejectsUnresolvedOwnership() {
        ArchiveRow remote = new ArchiveRow("customer_archive", "INSERT", Map.of(), Map.of("id", "15"));
        ArchiveRow local = new ArchiveRow("customer_archive", "INSERT", Map.of(), Map.of("id", "16"));
        ArchiveRow foreign = new ArchiveRow("customer_address", "INSERT", Map.of(),
                Map.of("id", "17", "customer_id", "15"));
        ArchiveRow brand = new ArchiveRow("customer_brand", "INSERT", Map.of(),
                Map.of("id", "9", "customer_id", "16", "sort_order", "1", "deleted", "1"));
        ArchiveRow second = new ArchiveRow("customer_brand", "INSERT", Map.of(),
                Map.of("id", "7", "customer_id", "16", "sort_order", "2", "deleted", "0"));
        var groups = ArchiveSyncJob.groupCustomers(List.of(remote, local), List.of(foreign, brand, second),
                Set.of("customer_archive:15"), false);
        assertEquals(1, groups.size());
        assertEquals(List.of(local, brand, second), groups.get(0).rows());
        assertThrows(IllegalStateException.class, () ->
                ArchiveSyncJob.groupCustomers(List.of(local), List.of(foreign), Set.of(), false));
        ArchiveRow child = new ArchiveRow("ba_customer", "INSERT", Map.of(),
                Map.of("id", "12", "headquarters", "未核对母公司"));
        assertThrows(IllegalStateException.class, () ->
                ArchiveSyncJob.groupCustomers(List.of(child), List.of(), Set.of(), true));
    }

    @Test
    void preservesMySqlClockValuesAndOnlyConvertsRealBooleans() {
        assertEquals("1", ArchiveDecoder.text(null, true));
        assertEquals("0", ArchiveDecoder.text(null, false));
        assertEquals("true", ArchiveDecoder.text(null, "true"));
        assertEquals("1970-01-02", ArchiveDecoder.text("io.debezium.time.Date", 1));
        assertEquals("1970-01-01 08:00:00", ArchiveDecoder.text("io.debezium.time.Timestamp", 28_800_000L));
        assertEquals("1970-01-01 08:00:00.000001",
                ArchiveDecoder.text("io.debezium.time.MicroTimestamp", 28_800_000_001L));
        assertEquals("2026-12-29 08:00:00",
                ArchiveDecoder.text("io.debezium.time.ZonedTimestamp", "2026-12-29T00:00:00Z"));
    }

    @Test
    void bothDirectionsBuildOnFlink24WithoutSecrets() throws Exception {
        for (String db : List.of("cy", "di_plus")) {
            StreamExecutionEnvironment env = StreamExecutionEnvironment.getExecutionEnvironment();
            Set<String> candidates = new ArchiveCatalog().tables(db);
            ArchiveSyncJob.assemble(env, new String[]{"binlog", db, "g1", "6101", FILE, "831"}, candidates);
            var trial = ArchiveSource.trialTables(db, candidates);
            var filter = new ArchiveSource(db, trial, "6101", FILE, 831)
                    .build(ArchiveSyncJob.approved(db), "reader", "test")
                    .getConfigFactory().createConfig(0).getTableFilter();
            String schema = "cy".equals(db) ? "cy" : "di_plus_coop_qa";
            for (String table : candidates) {
                assertEquals(trial.contains(table), filter.test(new TableId(schema, null, table)), table);
                assertFalse(filter.test(new TableId("di_plus", null, table)), table);
            }
            assertEquals("di_plus".equals(db), trial.contains(ArchiveCatalog.ACTION));
            assertEquals("di_plus".equals(db), trial.contains("material_item"));
            assertEquals("cy".equals(db), trial.contains("ba_mate"));
            assertTrue(trial.containsAll("cy".equals(db) ? Set.of("ba_item", "ba_item_colors", "ba_item_sizes", "ba_sku", "ba_craft_bank")
                    : Set.of("product_item", "product_item_color", "product_item_size", "product_sku", "product_pattern")));
            assertFalse(trial.contains("basic_warehouse_rule"));
            assertFalse(trial.contains("product_price_history"));
            assertFalse(trial.contains("wms_mate_in"));
            assertEquals(30000, env.getCheckpointConfig().getCheckpointInterval());
            assertTrue(env.getStreamGraph().getStreamNodes().stream().allMatch(node -> node.getParallelism() == 1));
        }
        assertTrue(ArchiveSyncJob.approved("di_plus").requireTls());
        assertEquals("jdbc:mysql://192.168.1.243:3306/di_plus_coop_qa", ArchiveSyncJob.approved("di_plus").url());
        assertThrows(IllegalArgumentException.class, () -> ArchiveSyncJob.approved("di_plus_coop_qa"));
        assertEquals("jdbc:mysql://192.168.1.243:3308/cy", ArchiveSyncJob.approved("cy").url());
        assertThrows(IllegalArgumentException.class, () -> ArchiveSyncJob.approved("prod"));
    }

    @Test
    void diPlusDecoderOnlyAcceptsRowsFromQaSchema() throws Exception {
        var endpoint = ArchiveSyncJob.approved("di_plus");
        var decoder = new ArchiveDecoder(endpoint.system(), endpoint.schema(), Set.of("customer_archive"));
        var value = change("customer_archive", 171);
        value.put("transaction", new Struct(TransactionMonitor.TRANSACTION_BLOCK_SCHEMA)
                .put("id", TX).put("total_order", 1L).put("data_collection_order", 1L));
        var record = new SourceRecord(Map.of(), Map.of(), "test", value.schema(), value);
        value.getStruct("source").put("db", "di_plus");
        assertThrows(IllegalStateException.class, () -> decoder.deserialize(record, collector));
        value.getStruct("source").put("db", "di_plus_coop_qa");
        decoder.deserialize(record, collector);
        assertEquals(1, results.size());
        assertEquals("customer_archive", JSON.readValue(results.get(0), Event.class).row().table());
    }

    @Test
    void retainsWarehouseWithCustomerAndCollectsBarcodeChanges() throws Exception {
        var catalog = new ArchiveCatalog();
        var customer = new ArchiveRow("customer_archive", "INSERT", Map.of(), Map.of("id", "3", "name", "客户"));
        var warehouse = new ArchiveRow("basic_warehouse", "INSERT", Map.of(), Map.of("id", "9", "customer_id", "3"));
        assertTrue(ArchiveSource.trialRows(List.of(warehouse)).isEmpty());
        var combined = ArchiveSource.trialRows(List.of(customer, warehouse));
        assertEquals(List.of(customer, warehouse), catalog.select("di_plus", combined));
        var customerValue = new ArchiveRow("support_page_value", "INSERT", Map.of(),
                Map.of("resource_code", "customer", "field_code", "note", "stored_value", "备注"));
        var otherValue = new ArchiveRow("support_page_value", "INSERT", Map.of(),
                Map.of("resource_code", "productItem", "field_code", "note", "stored_value", "备注"));
        assertNull(ArchiveSource.trialRow("di_plus", otherValue));
        assertEquals(List.of(customerValue), catalog.select("di_plus", ArchiveSource.trialRows(
                List.of(ArchiveSource.trialRow("di_plus", customerValue)))));
        assertThrows(IllegalStateException.class, () -> ArchiveSource.trialTables("di_plus", Set.of("customer_archive")));
        var old = Map.<String, Object>of("tenant_id", "171", "id", "4", "tag_price", "1", "barcode", "A");
        var other = new ArchiveRow("ba_sku", "UPDATE", old,
                Map.of("tenant_id", "171", "id", "4", "tag_price", "1", "barcode", "B"));
        assertEquals(other, ArchiveSource.trialRow("cy", other));
        var mixed = new ArchiveRow("ba_sku", "UPDATE", old,
                Map.of("tenant_id", "171", "id", "4", "tag_price", "2", "barcode", "B"));
        assertEquals(mixed, ArchiveSource.trialRow("cy", mixed));
        assertThrows(IllegalStateException.class, () -> ArchiveSource.trialRow("cy",
                new ArchiveRow("ba_sku", "UPDATE", old, Map.of("tenant_id", "172"))));
    }

    @Test
    void realConnectorProducesOrderedChangesWithoutRecordKeys() throws Exception {
        Set<String> subscriptions = ArchiveSource.trialTables("cy", new ArchiveCatalog().tables("cy"));
        ArchiveSource source = new ArchiveSource("cy", subscriptions, "6101", FILE, 831);
        var connector = source.build(ArchiveSyncJob.approved("cy"), "reader", "test");
        var config = connector.getConfigFactory().createConfig(0);
        SourceReaderContext context = mock(SourceReaderContext.class);
        when(context.metricGroup()).thenReturn(UnregisteredMetricsGroup.createSourceReaderMetricGroup());
        when(context.getConfiguration()).thenReturn(new Configuration());
        // 仅创建读取器验证 Flink 运行时接口，不分配任何分片或连接源库。
        try (var reader = connector.createReader(context)) {
            assertTrue(reader.snapshotState(1).isEmpty());
        }
        assertTrue(config.isIncludeTransactionMetadataEvents());
        assertTrue(config.getTableFilter().test(new TableId("cy", null, "ba_customer")));
        assertFalse(config.getTableFilter().test(new TableId("cy", null, "ba_customer_old")));
        assertFalse(config.getTableFilter().test(new TableId("di_plus", null, "ba_customer")));

        // 用真实的无 GTID 位点构造事务号，由 Debezium 生成 BEGIN、行序和 END。
        var dbz = config.getMySqlConnectorConfig();
        MySqlOffsetContext offset = MySqlOffsetContext.initial(dbz);
        offset.setBinlogStartPoint(FILE, 831);
        offset.startNextTransaction();
        assertEquals(TX, offset.getTransactionId());
        MySqlPartition partition = new MySqlPartition("test");
        List<SourceRecord> events = new ArrayList<>();
        EventMetadataProvider provider = mock(EventMetadataProvider.class);
        when(provider.getTransactionId(any(), any(), isNull(), any())).thenReturn(offset.getTransactionId());
        TransactionMonitor monitor = new TransactionMonitor(dbz, provider, SchemaNameAdjuster.NO_OP, events::add);
        monitor.transactionStartedEvent(partition, offset.getTransactionId(), offset);
        for (String table : List.of("ba_customer", "ba_warehouse", "ba_customer_address")) {
            Struct value = change(table, "ba_warehouse".equals(table) ? 172 : 171);
            monitor.dataEvent(partition, new TableId("cy", null, table), offset, null, value);
            events.add(new SourceRecord(partition.getSourcePartition(), offset.getOffset(), "test.cy." + table,
                    null, null, value.schema(), value));
        }
        monitor.transactionComittedEvent(partition, offset);
        assertEquals(5, events.size());

        // 在两张表之间切包，验证实际发射器仍然发出两端事务边界。
        MySqlRecordEmitter<String> emitter = new MySqlRecordEmitter<>(
                new ArchiveDecoder("cy", "cy", subscriptions), null, true, false, true);
        List<String> decoded = new ArrayList<>();
        SourceOutput<String> output = mock(SourceOutput.class);
        doAnswer(call -> decoded.add(call.getArgument(0))).when(output).collect(anyString());
        MySqlSplitState split = mock(MySqlSplitState.class);
        emitter.emitRecord(new SourceRecords(events.subList(0, 2)), output, split);
        emitter.emitRecord(new SourceRecords(events.subList(2, 5)), output, split);
        assertEquals(5, decoded.size());
        assertNull(JSON.readValue(decoded.get(2), Event.class).row());
        assertEquals(3, JSON.readValue(decoded.get(4), Event.class).order());
        ArchiveTransactions first = new ArchiveTransactions("cy", "g1");
        first.flatMap(decoded.get(0), collector);
        first.flatMap(decoded.get(1), collector);
        first.flatMap(decoded.get(2), collector);
        assertTrue(results.isEmpty());
        ArchiveTransactions restored = restore(first);
        // 恢复时读完整事务，第一行须与检查点一致，不能在已收行上重复追加。
        restored.flatMap(decoded.get(0), collector);
        restored.flatMap(decoded.get(1), collector);
        restored.flatMap(decoded.get(2), collector);
        restored.flatMap(decoded.get(3), collector);
        restored.flatMap(decoded.get(4), collector);
        Batch batch = JSON.readValue(results.get(0), Batch.class);
        assertEquals("binlog:cy:g1:" + FILE + ":831", batch.key());
        assertEquals(List.of("ba_customer", "ba_customer_address"), batch.rows().stream().map(ArchiveRow::table).toList());
        ArchiveRow row = batch.rows().get(1);
        assertEquals("9223372036854775807", row.before().get("owner"));
        assertEquals("123456789012345.6700", row.after().get("price"));
        assertTrue(row.after().containsKey("memo"));
        assertNull(row.after().get("memo"));
        // 模拟目标已提交、最近检查点尚未完成：整笔重放的事件键与数据均不变。
        for (String item : decoded) {
            restored.flatMap(item, collector);
        }
        assertEquals(results.get(0), results.get(1));
    }

    @Test
    void restoresSplitAtBeginAndRejectsChangedPrefix() throws Exception {
        ArchiveSource source = new ArchiveSource("cy", TABLES, "6101", FILE, 831);
        var serializer = source.getSplitSerializer();
        BinlogOffset saved = BinlogOffset.builder().setBinlogFilePosition(FILE, 831)
                .setSkipEvents(4).setSkipRows(2).build();
        MySqlBinlogSplit split = new MySqlBinlogSplit("binlog-split", saved, BinlogOffset.ofNonStopping(),
                List.of(), Map.of(), 0);
        BinlogOffset restored = serializer.deserialize(serializer.getVersion(), serializer.serialize(split))
                .asBinlogSplit().getStartingOffset();
        assertEquals(FILE, restored.getFilename());
        assertEquals(831, restored.getPosition());
        assertEquals(0, restored.getRestartSkipEvents());
        assertEquals(0, restored.getRestartSkipRows());
        ArchiveTransactions tx = new ArchiveTransactions("cy", "g1");
        String begin = JSON.writeValueAsString(new Event(TX, "BEGIN", 0, null));
        tx.flatMap(begin, collector);
        ArchiveRow row = new ArchiveRow("link", "DELETE", Map.of("owner", "1"), Map.of());
        tx.flatMap(JSON.writeValueAsString(new Event(TX, "ROW", 1, row)), collector);
        ArchiveTransactions retry = restore(tx);
        retry.flatMap(begin, collector);
        ArchiveRow other = new ArchiveRow("link", "DELETE", Map.of("owner", "2"), Map.of());
        assertThrows(IllegalStateException.class,
                () -> retry.flatMap(JSON.writeValueAsString(new Event(TX, "ROW", 1, other)), collector));
        assertTrue(results.isEmpty());
    }

    private static Struct change(String table, int tenant) {
        Schema source = SchemaBuilder.struct().field("db", Schema.STRING_SCHEMA)
                .field("table", Schema.STRING_SCHEMA).build();
        Schema image = SchemaBuilder.struct().field("owner", Schema.INT64_SCHEMA)
                .field("tenant_id", Schema.INT32_SCHEMA)
                .field("price", Decimal.schema(4)).field("memo", Schema.OPTIONAL_STRING_SCHEMA).build();
        Schema event = SchemaBuilder.struct().field("source", source).field("op", Schema.STRING_SCHEMA)
                .field("transaction", TransactionMonitor.TRANSACTION_BLOCK_SCHEMA)
                .field("before", image).field("after", image).build();
        return new Struct(event).put("op", "u")
                .put("source", new Struct(source).put("db", "cy").put("table", table))
                .put("before", new Struct(image).put("owner", Long.MAX_VALUE).put("tenant_id", tenant)
                        .put("price", new BigDecimal("0.0000")).put("memo", "旧值"))
                .put("after", new Struct(image).put("owner", 7L).put("tenant_id", tenant)
                        .put("price", new BigDecimal("123456789012345.6700")).put("memo", null));
    }

    /** 仅替换 Flink 状态存储，实际执行作业的写入检查点和恢复方法。 */
    private static ArchiveTransactions restore(ArchiveTransactions first) throws Exception {
        List<String> saved = new ArrayList<>();
        ListState<String> state = mock(ListState.class);
        when(state.get()).thenReturn(saved);
        doAnswer(call -> saved.add(call.getArgument(0))).when(state).add(anyString());
        OperatorStateStore store = mock(OperatorStateStore.class);
        when(store.getListState(any(ListStateDescriptor.class))).thenReturn(state);
        FunctionInitializationContext context = mock(FunctionInitializationContext.class);
        when(context.getOperatorStateStore()).thenReturn(store);
        first.initializeState(context);
        first.snapshotState(null);
        ArchiveTransactions restored = new ArchiveTransactions("cy", "g1");
        restored.initializeState(context);
        return restored;
    }

    @Test
    void receiptAndRowsAreCheckedTogetherBeforeAdjacentTransaction() throws Exception {
        ArchiveTransactions tx = new ArchiveTransactions("cy", "g1");
        ArchiveRow customer = new ArchiveRow("customer", "INSERT", Map.of(), Map.of("id", "1"));
        ArchiveRow receipt = new ArchiveRow(ArchiveCatalog.RECEIPT, "INSERT", Map.of(), Map.of("id", "1"));
        String second = "file=" + FILE + ",pos=900";
        tx.flatMap(JSON.writeValueAsString(new Event(TX, "BEGIN", 0, null)), collector);
        tx.flatMap(JSON.writeValueAsString(new Event(TX, "ROW", 1, customer)), collector);
        tx.flatMap(JSON.writeValueAsString(new Event(TX, "ROW", 2, receipt)), collector);
        assertTrue(results.isEmpty());
        tx.flatMap(JSON.writeValueAsString(new Event(TX, "END", 2, null)), collector);
        assertEquals(List.of(customer, receipt), JSON.readValue(results.get(0), Batch.class).rows());
        tx.flatMap(JSON.writeValueAsString(new Event(second, "BEGIN", 0, null)), collector);
        tx.flatMap(JSON.writeValueAsString(new Event(second, "ROW", 1, customer)), collector);
        tx.flatMap(JSON.writeValueAsString(new Event(second, "END", 1, null)), collector);
        assertEquals(2, results.size());
        assertTrue(JSON.readValue(results.get(1), Batch.class).key().endsWith(":900"));
    }

    @Test
    void rollbackOrMissingRowsNeverDelivered() throws Exception {
        ArchiveTransactions tx = new ArchiveTransactions("cy", "g1");
        ArchiveRow deleted = new ArchiveRow("link", "DELETE", Map.of("owner", "1", "category", "2"), Map.of());
        tx.flatMap(JSON.writeValueAsString(new Event(TX, "BEGIN", 0, null)), collector);
        tx.flatMap(JSON.writeValueAsString(new Event(TX, "ROW", 1, deleted)), collector);
        tx.flatMap(JSON.writeValueAsString(new Event(TX, "ROLLBACK", 0, null)), collector);
        tx.flatMap(JSON.writeValueAsString(new Event(TX, "BEGIN", 0, null)), collector);
        for (Event invalid : List.of(new Event(TX, "ROW", 2, deleted), new Event(TX, "END", 1, null),
                new Event("file=x,pos=777", "BEGIN", 0, null))) {
            assertThrows(IllegalStateException.class, () -> tx.flatMap(JSON.writeValueAsString(invalid), collector));
        }
        assertTrue(results.isEmpty());
    }

    @Test
    void snapshotUsesFrozenGroupsAndRejectsSubstitution(@TempDir Path folder) throws Exception {
        Path path = folder.resolve("snapshot.jsonl");
        ArchiveRow row = new ArchiveRow("customer", "INSERT", Map.of(), Map.of("code", "001"));
        String line = JSON.writeValueAsString(new ArchiveSyncJob.Group("customer", List.of(row)));
        Files.writeString(path, line + "\n" + line.replace("001", "002"));
        String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));
        ArchiveSyncJob.snapshot(path.toString(), "cy", "b1", sha, TABLES, collector);
        assertEquals("snapshot:cy:b1:customer:2", JSON.readValue(results.get(1), Batch.class).key());
        Files.writeString(path, line);
        assertThrows(IllegalStateException.class,
                () -> ArchiveSyncJob.snapshot(path.toString(), "cy", "b1", sha, TABLES, collector));
        assertEquals(2, results.size());
    }
}

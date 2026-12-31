package com.diluxue.diplus.sync;

import com.diluxue.diplus.sync.ArchiveTransactions.Batch;
import com.fasterxml.jackson.databind.JsonNode;
import com.mysql.cj.jdbc.Driver;
import org.apache.flink.api.common.eventtime.WatermarkStrategy;
import org.apache.flink.api.common.functions.OpenContext;
import org.apache.flink.api.common.functions.RichMapFunction;
import org.apache.flink.api.common.typeinfo.Types;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.configuration.RestartStrategyOptions;
import org.apache.flink.streaming.api.datastream.DataStream;
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment;
import org.apache.flink.streaming.api.functions.sink.v2.DiscardingSink;
import org.apache.flink.util.Collector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.StringJoiner;

import static com.diluxue.diplus.sync.ArchiveDecoder.JSON;

/**
 * 每次提交只启动一个方向，顺序执行存量导入或日志接续。
 *
 * @author lzl
 * @since 2026/12/29
 */
public final class ArchiveSyncJob {
    private static final Logger LOG = LoggerFactory.getLogger(ArchiveSyncJob.class);

    /** system 用于作业参数与事件键，schema 是 MySQL 实际库名。 */
    record Endpoint(String host, int port, String system, String schema, boolean requireTls) {
        String url() {
            return "jdbc:mysql://" + host + ":" + port + "/" + schema;
        }

        String setting(String name) {
            String key = "ARCHIVE_" + system.toUpperCase(Locale.ROOT) + "_" + name;
            String value = System.getenv(key);
            if (value == null || value.isBlank()) {
                throw new IllegalStateException("未配置 " + key);
            }
            return value;
        }

        Properties properties() {
            Properties properties = new Properties();
            properties.setProperty("sslMode", requireTls ? "REQUIRED" : "PREFERRED");
            properties.setProperty("connectionTimeZone", "Asia/Shanghai");
            return properties;
        }
    }

    static Endpoint approved(String database) {
        return switch (database) {
            case "cy" -> new Endpoint("192.168.1.243", 3308, database, "cy", false);
            case "di_plus" -> new Endpoint("192.168.1.243", 3306, database, "di_plus_coop_qa", true);
            default -> throw new IllegalArgumentException("不在联调库清单内");
        };
    }

    static Endpoint endpoint(String database) {
        Endpoint endpoint = approved(database);
        if (!endpoint.url().equals(endpoint.setting("JDBC_URL"))) {
            throw new IllegalStateException("联调地址、端口或库名与指定环境不一致");
        }
        return endpoint;
    }

    /** 流程：核对联调环境 -> 注入节点账号 -> 使用当前作业包内的 MySQL 驱动连接指定库。 */
    public static Connection connection(String database) throws SQLException {
        // 只允许与作业方向对应的联调地址和库名。
        Endpoint endpoint = endpoint(database);
        // 沿用各库的 TLS 策略和业务时区，凭据只在执行节点读取。
        Properties properties = endpoint.properties();
        properties.setProperty("user", endpoint.setting("USER"));
        properties.setProperty("password", endpoint.setting("PASSWORD"));
        // 同一 Flink 进程内不同作业的类加载器相互隔离，不能依赖首次 JDBC 自动发现的驱动。
        return new Driver().connect(endpoint.url(), properties);
    }

    /** 流程：限定作业方向和批次 -> 禁用自动重试 -> 按指定模式提交。 */
    public static void main(String[] args) throws Exception {
        if (args.length < 3 || !args[2].matches("[A-Za-z0-9_-]{1,32}")) {
            throw new IllegalArgumentException("须指定模式、系统标识和固定批次或日志世代");
        }
        String database = approved(args[1]).system();
        Configuration configuration = new Configuration();
        configuration.set(RestartStrategyOptions.RESTART_STRATEGY, "none");
        StreamExecutionEnvironment env = StreamExecutionEnvironment.getExecutionEnvironment(configuration);
        assemble(env, args, Set.copyOf(new ArchiveCatalog().tables(database)));
        env.execute("archive-" + database + "-" + args[0] + "-" + args[2]);
    }

    /** 流程：每方向单并行读入 -> 同步交付 -> 确认后才能继续推进。 */
    static void assemble(StreamExecutionEnvironment env, String[] args, Set<String> tables) {
        String database = args[1];
        String id = database + "-" + args[0] + "-" + args[2];
        env.setParallelism(1);
        boolean materials = args.length == 7 && "--include-materials".equals(args[6]);
        if ("export".equals(args[0]) && (args.length == 6 || materials) && "--baseline-verified".equals(args[5])
                && args[3].matches("[A-Za-z0-9_-]{1,32}") && Path.of(args[4]).isAbsolute()) {
            String batch = args[2];
            String generation = args[3];
            env.fromData(args[4]).map(path -> {
                try (Connection source = connection(database)) {
                    return export(source, database, batch, generation, Path.of(path), materials);
                } catch (Exception error) {
                    // JDBC、文件系统和 JSON 错误可能带原始列值，只输出失败类型。
                    throw new IllegalStateException("档案清单未完成，请核对基线、关联和目录：" +
                            error.getClass().getSimpleName());
                }
            }).uid(id + "-export").sinkTo(new DiscardingSink<>()).uid(id + "-done");
            return;
        }
        DataStream<String> batches;
        if ("binlog".equals(args[0]) && args.length == 6) {
            env.enableCheckpointing(30_000);
            ArchiveSource source = new ArchiveSource(database, ArchiveSource.trialTables(database, tables),
                    args[3], args[4], Long.parseLong(args[5]));
            batches = env.fromSource(source, WatermarkStrategy.noWatermarks(), "档案日志", Types.STRING)
                    .uid(id + "-source").flatMap(new ArchiveTransactions(database, args[2])).uid(id + "-tx");
        } else if ("snapshot".equals(args[0]) && args.length == 5) {
            String digest = args[4];
            String batch = args[2];
            batches = env.fromData(args[3]).flatMap((String path, Collector<String> out) ->
                    snapshot(path, database, batch, digest, tables, out)).returns(Types.STRING).uid(id + "-groups");
        } else {
            throw new IllegalArgumentException("请核对 export、snapshot 或 binlog 的参数及基线确认标识");
        }
        batches.map(new Delivery(database)).uid(id + "-delivery")
                .sinkTo(new DiscardingSink<>()).uid(id + "-done");
    }

    record Group(String type, List<ArchiveRow> rows) {}

    record Position(String file, long position) {}

    /** 同一只读视图先导出客户，按需分批追加物料及全部已订阅明细。清单和日志起点不可分开截取。 */
    static int export(Connection source, String database, String batch, String generation, Path directory,
                      boolean materials)
            throws Exception {
        source.setReadOnly(true);
        source.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
        source.setAutoCommit(false);
        boolean old = "cy".equals(database);
        String master = old ? "ba_customer" : "customer_archive";
        String detail = old ? "ba_customer_address" : "customer_address";
        Position start;
        int count;
        Path output = directory.resolve(database + "-" + batch);
        Path manifest = output.resolve(materials ? "archives.jsonl" : "customers.jsonl");
        try (Statement query = source.createStatement();
             InputStream input = ArchiveSyncJob.class.getResourceAsStream("/archive-tables.json")) {
            JsonNode fields = JSON.readTree(input).required(old ? "yizhi" : "tables");
            start = position(query);
            // 第一次读取业务表建立 InnoDB 一致性视图。期间有并发提交则不猜测快照位置。
            try (ResultSet first = query.executeQuery("SELECT id FROM " + master
                    + (old ? " WHERE tenant_id=171" : "") + " LIMIT 1")) {
                first.next();
            }
            if (!start.equals(position(query))) {
                throw new IllegalStateException("建立一致性视图时日志位置改变");
            }
            Set<String> received = new HashSet<>();
            String kinds = "('customer_archive','customer_address','customer_brand'"
                    + (materials ? ",'material_item','material_item_spec'" : "") + ")";
            try (ResultSet links = query.executeQuery("SELECT kind,local_key,source_system,source_scope"
                    + " FROM archive_sync_link WHERE local_scope='" + (old ? "171" : "di_plus")
                    + "' AND kind IN " + kinds)) {
                while (links.next()) {
                    if (!(old ? "DIPLUS" : "YIZHI").equals(links.getString("source_system"))
                            || !(old ? "di_plus" : "171").equals(links.getString("source_scope"))) {
                        throw new IllegalStateException("对照来源不符");
                    }
                    received.add(links.getString("kind") + ":" + ArchiveDelivery.positive(links.getString("local_key")));
                }
            }
            List<ArchiveRow> customers = readRows(query, fields, master, old, "", "is_parent_company DESC,id");
            List<ArchiveRow> details = readRows(query, fields, detail, old, "",
                    old ? "customer_id,id" : "customer_id,sort_order,id");
            if (!old) {
                details.addAll(readRows(query, fields, "customer_brand", false, "", "customer_id,sort_order,id"));
            }
            List<Group> groups = groupCustomers(customers, details, received, old);
            // 新目录独占，避免覆盖已封存的清单；失败后没有接续记录，不能拿半份文件接通。
            Files.createDirectory(output);
            count = groups.size();
            try (BufferedWriter writer = Files.newBufferedWriter(manifest)) {
                for (Group group : groups) {
                    writer.write(JSON.writeValueAsString(group));
                    writer.write('\n');
                }
                if (materials) count += exportMaterials(query, fields, received, old, writer);
            }
        } finally {
            source.rollback();
        }
        Files.writeString(output.resolve("checkpoint.json"), JSON.writeValueAsString(Map.of(
                "database", database, "schema", approved(database).schema(),
                "batch", batch, "generation", generation, "file", start.file(),
                "position", start.position(), "groups", count, "manifest", manifest.getFileName().toString(),
                "sha256", digest(manifest))));
        LOG.info("档案清单已生成，源库={}，分组数={}", database, count);
        return count;
    }

    private static Position position(Statement query) throws SQLException {
        try (ResultSet result = query.executeQuery("SHOW BINARY LOG STATUS")) {
            if (!result.next() || result.getLong("Position") < 4 || !result.getString("File").matches("[A-Za-z0-9_.-]{1,128}")) {
                throw new IllegalStateException("无法取得日志起点");
            }
            return new Position(result.getString("File"), result.getLong("Position"));
        }
    }

    /** 流程：仅查询包内配置列 -> 按数据库原始顺序和精确文本保留值，包含停用与删除标记。 */
    private static List<ArchiveRow> readRows(Statement query, JsonNode fields, String table, boolean old,
                                             String filter, String order) throws SQLException {
        JsonNode names = old ? fields.required(table) : fields.required(table).required("columns");
        StringJoiner columns = new StringJoiner(",");
        names.forEach(name -> columns.add("`" + name.asText() + "`"));
        List<ArchiveRow> rows = new ArrayList<>();
        String where = old ? " WHERE tenant_id=171" : "";
        if (!filter.isEmpty()) where += (old ? " AND " : " WHERE ") + filter;
        try (ResultSet data = query.executeQuery("SELECT " + columns + " FROM " + table + where + " ORDER BY " + order)) {
            while (data.next()) {
                Map<String, Object> image = new LinkedHashMap<>();
                for (JsonNode name : names) {
                    image.put(name.asText(), data.getString(name.asText()));
                }
                rows.add(new ArchiveRow(table, "INSERT", Map.of(), image));
            }
        }
        return rows;
    }

    /** 物料按稳定主键分页，单次只持有一页的主从行。订阅内未接通的明细一并保留，不能拆成主档单独接收。 */
    static int exportMaterials(Statement query, JsonNode fields, Set<String> received, boolean old,
                               BufferedWriter writer) throws Exception {
        String database = old ? "cy" : "di_plus";
        String master = old ? "ba_mate" : "material_item";
        var catalog = new ArchiveCatalog();
        var details = ArchiveSource.trialTables(database, catalog.tables(database)).stream()
                .filter(t -> old ? t.startsWith("ba_mate_") || "wms_barcode".equals(t) : t.startsWith("material_item_"))
                .sorted().toList();
        String last = "0";
        int total = 0;
        while (true) {
            // 游标和明细条件仅取本次查询返回的、已校验的正整数主键。
            var page = readRows(query, fields, master, old, "id>" + last, "id LIMIT 500");
            if (page.isEmpty()) return total;
            Map<String, List<ArchiveRow>> groups = new LinkedHashMap<>();
            for (ArchiveRow item : page) {
                last = ArchiveDelivery.positive(item.after().get("id"));
                if (!received.contains("material_item:" + last)) {
                    groups.put(last, new ArrayList<>(List.of(item)));
                }
            }
            if (!groups.isEmpty()) {
                String keys = String.join(",", groups.keySet());
                for (String detail : details) {
                    JsonNode columns = old ? fields.required(detail) : fields.required(detail).required("columns");
                    Set<String> names = new HashSet<>();
                    columns.forEach(col -> names.add(col.asText()));
                    String parent = old ? "mate_id" : names.contains("item_id") ? "item_id" : "material_id";
                    String order = names.contains("order_id") ? "order_id," : names.contains("sort_order") ? "sort_order,"
                            : names.contains("idx") ? "idx," : "";
                    String filter = parent + " IN (" + keys + ")" + ("wms_barcode".equals(detail) ? " AND type=1" : "");
                    for (ArchiveRow row : readRows(query, fields, detail, old, filter, parent + "," + order + "id")) {
                        var group = groups.get(ArchiveDelivery.positive(row.after().get(parent)));
                        if (group == null || (detail.equals("ba_mate_models") || detail.equals("material_item_spec"))
                                && received.contains("material_item_spec:" + ArchiveDelivery.positive(row.after().get("id")))) {
                            throw new IllegalStateException("物料明细归属与对照不符");
                        }
                        group.add(row);
                    }
                }
                for (var rows : groups.values()) {
                    writer.write(JSON.writeValueAsString(new Group("material_item", rows)));
                    writer.write('\n');
                    total++;
                }
            }
            if (page.size() < 500) return total;
        }
    }

    /** 流程：过滤接收记录 -> 先排母公司 -> 按主键归集地址和品牌；归属不明时整份停止。 */
    static List<Group> groupCustomers(List<ArchiveRow> customers, List<ArchiveRow> details,
                                      Set<String> received, boolean old) {
        Map<String, List<ArchiveRow>> grouped = new LinkedHashMap<>();
        Set<String> parents = new HashSet<>();
        Set<String> ambiguous = new HashSet<>();
        for (ArchiveRow customer : customers) {
            Map<String, Object> row = customer.after();
            if ("1".equals(row.get("is_parent_company")) && !"1".equals(row.get("deleted"))) {
                String key = (String) row.get(old ? "name" : "id");
                if (!parents.add(key)) {
                    ambiguous.add(key);
                }
            }
        }
        for (ArchiveRow customer : customers) {
            Map<String, Object> row = customer.after();
            String id = ArchiveDelivery.positive(row.get("id"));
            if (received.contains("customer_archive:" + id)) {
                continue;
            }
            String parent = (String) row.get(old ? "headquarters" : "parent_company_id");
            if (parent != null && !parent.isEmpty() && (!parents.contains(parent)
                    || ambiguous.contains(parent) || "1".equals(row.get("is_parent_company")))) {
                throw new IllegalStateException("母公司缺失、同名或层级待核对");
            }
            grouped.put(id, new ArrayList<>(List.of(customer)));
        }
        for (ArchiveRow detail : details) {
            String owner = ArchiveDelivery.positive(detail.after().get("customer_id"));
            if (received.contains("customer_archive:" + owner)) {
                continue;
            }
            String kind = old ? "customer_address" : detail.table();
            if (!grouped.containsKey(owner) || received.contains(kind + ":"
                    + ArchiveDelivery.positive(detail.after().get("id")))) {
                throw new IllegalStateException("客户明细主档缺失或建档来源不一致");
            }
            grouped.get(owner).add(detail);
        }
        return grouped.values().stream().map(rows -> new Group("customer_archive", rows)).toList();
    }

    private static String digest(Path manifest) throws Exception {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        try (InputStream input = new DigestInputStream(Files.newInputStream(manifest), sha)) {
            input.transferTo(OutputStream.nullOutputStream());
        }
        return HexFormat.of().formatHex(sha.digest());
    }

    /** 流程：先核对冻结清单摘要 -> 按固定行号和类型交付原建档案，拒绝历史操作与回执。 */
    static void snapshot(String path, String database, String batch, String digest, Set<String> tables,
                         Collector<String> out) throws Exception {
        Path manifest = Path.of(path);
        if (!digest(manifest).equals(digest)) {
            throw new IllegalStateException("存量清单摘要不符");
        }
        try (BufferedReader reader = Files.newBufferedReader(manifest)) {
            long number = 0;
            String line;
            while ((line = reader.readLine()) != null) {
                number++;
                Group group = JSON.readValue(line, Group.class);
                if (!group.type().matches("[A-Za-z0-9_-]{1,64}") || group.rows().isEmpty()
                        || group.rows().stream().anyMatch(row -> !"INSERT".equals(row.operation())
                        || !tables.contains(row.table()) || row.table().startsWith("archive_sync_")
                        || row.after().values().stream().anyMatch(v -> v != null && !(v instanceof String)))) {
                    throw new IllegalArgumentException("存量分组不符合已订阅档案和精确文本要求，行号：" + number);
                }
                String key = "snapshot:" + database + ":" + batch + ":" + group.type() + ":" + number;
                out.collect(JSON.writeValueAsString(new Batch(key, group.rows())));
            }
        }
    }

    /** 每次只等待一笔提交，失败直接停止，由操作人核对接收回执后恢复。 */
    private static final class Delivery extends RichMapFunction<String, Boolean> {
        private final String database;
        private transient ArchiveDelivery target;

        Delivery(String database) {
            this.database = database;
        }

        @Override
        public void open(OpenContext context) throws Exception {
            Connection connection = ArchiveSyncJob.connection(database);
            try {
                connection.setReadOnly(true);
                target = new ArchiveDelivery(database, connection);
            } catch (Exception error) {
                connection.close();
                throw error;
            }
        }

        @Override
        public Boolean map(String input) throws Exception {
            Batch batch = JSON.readValue(input, Batch.class);
            try {
                target.apply(batch.key(), batch.rows());
            } catch (Exception e) {
                LOG.error("档案提交未确认，停止读取，事件键={}，异常类型={}", batch.key(), e.getClass().getName());
                throw e;
            }
            return true;
        }

        @Override
        public void close() throws Exception {
            if (target != null) {
                target.close();
            }
        }
    }
}

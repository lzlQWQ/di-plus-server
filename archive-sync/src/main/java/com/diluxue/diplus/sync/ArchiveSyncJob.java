package com.diluxue.diplus.sync;

import com.diluxue.diplus.sync.ArchiveTransactions.Batch;
import com.fasterxml.jackson.databind.JsonNode;
import com.mysql.cj.jdbc.Driver;
import org.apache.flink.api.common.eventtime.WatermarkStrategy;
import org.apache.flink.api.common.functions.OpenContext;
import org.apache.flink.api.common.functions.RichMapFunction;
import org.apache.flink.api.common.state.ListState;
import org.apache.flink.api.common.state.ListStateDescriptor;
import org.apache.flink.api.common.typeinfo.Types;
import org.apache.flink.runtime.state.FunctionInitializationContext;
import org.apache.flink.runtime.state.FunctionSnapshotContext;
import org.apache.flink.streaming.api.checkpoint.CheckpointedFunction;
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
    private static final String BRANDS = "incremental-brands.json";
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
        boolean products = args.length == 7 && "--products".equals(args[6]);
        boolean brands = args.length == 7 && "--incremental-brands".equals(args[6]) && "cy".equals(database);
        if ("export".equals(args[0]) && (args.length == 6 || materials || products || brands) && "--baseline-verified".equals(args[5])
                && args[3].matches("[A-Za-z0-9_-]{1,32}") && Path.of(args[4]).isAbsolute()) {
            String batch = args[2];
            String generation = args[3];
            env.fromData(args[4]).map(path -> {
                try (Connection source = connection(database)) {
                    return export(source, database, batch, generation, Path.of(path), args.length == 7 ? args[6] : "");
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
        batches.map(new Delivery(args)).uid(id + "-delivery")
                .sinkTo(new DiscardingSink<>()).uid(id + "-done");
    }

    record Group(String type, List<ArchiveRow> rows) {}

    record Position(String file, long position) {}

    /** 同一只读视图先导出客户，按需分批追加物料及全部已订阅明细。清单和日志起点不可分开截取。 */
    static int export(Connection source, String database, String batch, String generation, Path directory,
                      boolean materials)
            throws Exception {
        return export(source, database, batch, generation, directory, materials ? "--include-materials" : "");
    }

    static int export(Connection source, String database, String batch, String generation, Path directory,
                      String option) throws Exception {
        boolean materials = "--include-materials".equals(option);
        boolean products = "--products".equals(option);
        boolean brands = "--incremental-brands".equals(option) && "cy".equals(database);
        if (!option.isEmpty() && !materials && !products && !brands) throw new IllegalArgumentException("导出类型与来源不符");
        source.setReadOnly(true);
        source.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
        source.setAutoCommit(false);
        boolean old = "cy".equals(database);
        String master = brands ? "ba_item_brand" : products ? (old ? "ba_item" : "product_item") : old ? "ba_customer" : "customer_archive";
        String detail = old ? "ba_customer_address" : "customer_address";
        Position start;
        int count;
        Path output = directory.resolve(database + "-" + batch);
        Path manifest = output.resolve(brands ? BRANDS : products ? "products.jsonl" : materials ? "archives.jsonl" : "customers.jsonl");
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
            if (brands) {
                // 只初始化变更前的品牌款号索引，不投递档案。即使查得零行也封存真实位点。
                var rows = readRows(query, JSON.readTree("{\"ba_item_brand\":[\"id\",\"tenant_id\",\"brand_item_code\"]}"),
                        master, true, "", "id");
                Files.createDirectory(output);
                JSON.writeValue(manifest.toFile(), Map.of("purpose", "incremental-brands", "generation", generation,
                        "file", start.file(), "position", start.position(), "brands", rows));
                count = rows.size();
            } else {
                Set<String> received = new HashSet<>();
                String kinds = "('customer_archive','customer_address','customer_brand'"
                        + (materials ? ",'material_item','material_item_spec'" : "") + ")";
                try (ResultSet links = query.executeQuery("SELECT kind,local_key,source_system,source_scope"
                        + " FROM archive_sync_link WHERE local_scope='" + (old ? "171" : "di_plus")
                        + "' AND " + (products ? "(LEFT(kind,8)='product_' OR LEFT(kind,8)='ba_item_' OR kind='ba_size_part_skip_list')" : "kind IN " + kinds))) {
                    while (links.next()) {
                        if (!(old ? "DIPLUS" : "YIZHI").equals(links.getString("source_system"))
                                || !(old ? "di_plus" : "171").equals(links.getString("source_scope"))) {
                            throw new IllegalStateException("对照来源不符");
                        }
                        received.add(links.getString("kind") + ":" + links.getString("local_key"));
                    }
                }
                if (products) {
                    Files.createDirectory(output);
                    try (BufferedWriter writer = Files.newBufferedWriter(manifest)) {
                        count = exportProducts(query, fields, received, old, writer);
                    }
                } else {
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
                }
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

    /** 按引用顺序导出产品基础档案，款号一次封存全部明细，最后处理引用款号的工艺库。 */
    static int exportProducts(Statement query, JsonNode fields, Set<String> received, boolean old,
                              BufferedWriter writer) throws Exception {
        var tables = new ArchiveCatalog().productTables(old ? "cy" : "di_plus");
        String master = old ? "ba_item" : "product_item";
        int count = 0;
        var details = new LinkedHashMap<String,String>();
        for (var entry : tables.entrySet()) {
            String table = entry.getKey(), kind = entry.getValue();
            if (!fields.has(table) || kind.equals("product_pattern")) continue;
            if (kind.startsWith("product_item") || kind.startsWith("product_set_") || kind.equals("product_sku")) {
                details.put(table, kind);
                continue;
            }
        }
        // 先交付被引用的分类和尺码组，再交付主档和对应数值。
        var ordered = tables.entrySet().stream().filter(e -> fields.has(e.getKey()) && !details.containsKey(e.getKey()))
                .sorted(java.util.Comparator.comparingInt(e -> switch (e.getValue()) {
                    case "product_color_category", "product_craft_category", "product_size_group" -> 0;
                    case "product_size_part_category" -> 2;
                    case "product_size_part" -> 3;
                    case "product_size_part_value" -> 4;
                    case "product_pattern" -> 6;
                    default -> 1;
                })).toList();
        for (var entry : ordered) {
            if (!entry.getValue().equals("product_pattern")) {
                count += exportProductTable(query, fields, received, old, writer, entry, "");
            }
        }
        // 按主键区间每次最多保留 100 款。区间无缝覆盖孤儿明细，末页也要检查大于最后一个主键的行。
        boolean embedded = !old && fields.has(master);
        boolean setsOnly = false, hasSets = false;
        String last = "0";
        while (fields.has(master)) {
            var page = readRows(query, fields, master, old, (embedded ? "owner_set_id IS NULL AND " : "") + "id>" + last, "id LIMIT 100");
            String end = page.size() < 100 ? null : ArchiveDelivery.positive(page.get(page.size()-1).after().get("id"));
            Map<String,List<ArchiveRow>> items = new LinkedHashMap<>();
            Map<String,String> skuOwners = new LinkedHashMap<>(), washOwners = new LinkedHashMap<>();
            for (var row : page) {
                String id = ArchiveDelivery.positive(row.after().get("id"));
                if (!received.contains("product_item:" + id)) items.put(id, new ArrayList<>(List.of(row)));
            }
            Map<String,String> sets = new LinkedHashMap<>();
            if (embedded) {
                String range = "owner_set_id>" + last + (end == null ? "" : " AND owner_set_id<=" + end);
                for (var child : readRows(query, fields, master, false, range, "owner_set_id,id")) {
                    String owner = ArchiveDelivery.positive(child.after().get("owner_set_id"));
                    String childId = ArchiveDelivery.positive(child.after().get("id"));
                    sets.put(childId, owner);
                    if (received.contains("product_item:" + owner)) continue;
                    if (!items.containsKey(owner)) throw new IllegalStateException("内建子款缺少所属套装");
                    items.get(owner).add(child);
                }
            }
            for (var entry : details.entrySet()) {
                String table = entry.getKey(), kind = entry.getValue();
                if (table.equals(master)) continue;
                String column = switch (table) {
                    case "product_item_tech" -> "id";
                    case "product_set_part" -> "set_item_id";
                    case "product_set_sku" -> "(SELECT s.item_id FROM product_sku s WHERE s.id=product_set_sku.set_sku_id)";
                    case "ba_item_wash_mark_list" -> "(SELECT w.item_id FROM ba_item_wash_mark w WHERE w.tenant_id=171 AND w.id=ba_item_wash_mark_list.item_wash_mark_id)";
                    default -> "item_id";
                };
                String order = switch (table) {
                    case "product_item_attachment" -> "item_id,file_id";
                    case "product_item_tech_file" -> "item_id,group_code,field_code,file_id";
                    default -> "id";
                };
                String ownerColumn = embedded && !table.equals("product_set_sku") && !table.equals("product_set_part")
                        ? "COALESCE((SELECT i.owner_set_id FROM product_item i WHERE i.id=" + table + "." + column + ")," + column + ")"
                        : column;
                String range = ownerColumn + ">" + last + (end == null ? "" : " AND " + ownerColumn + "<=" + end);
                if (last.equals("0")) range = "(" + range + " OR " + column + " IS NULL OR " + column + "<=0)";
                for (var row : readRows(query, fields, table, old, range, order)) {
                    var image = row.after();
                    String parent = switch (table) {
                        case "ba_item_wash_mark_list" -> washOwners.get(ArchiveDelivery.positive(image.get("item_wash_mark_id")));
                        case "product_set_sku" -> skuOwners.get(ArchiveDelivery.positive(image.get("set_sku_id")));
                        default -> ArchiveDelivery.positive(image.get(column));
                    };
                    String id = image.containsKey("id") ? ArchiveDelivery.positive(image.get("id")) : null;
                    parent = sets.getOrDefault(parent, parent);
                    if (table.equals("ba_item_wash_mark")) washOwners.put(id, parent);
                    if (kind.equals("product_sku")) skuOwners.put(id, parent);
                    if (received.contains("product_item:" + parent)) continue;
                    if (!items.containsKey(parent)) throw new IllegalStateException("款号明细缺少主档：" + table);
                    if (id != null && received.contains(ArchiveDelivery.productIdentity(table, kind, image) + ":" + id)) {
                        throw new IllegalStateException("款号明细建档方与主档不一致：" + table);
                    }
                    items.get(parent).add(row);
                }
            }
            for (var rows : items.values()) {
                // 引用普通款的套装可能先建；在同一快照内二次分页，确保所有普通款和规格已先交付。
                boolean set = rows.stream().anyMatch(row -> row.table().equals(old ? "ba_item_suit" : "product_set_part"));
                hasSets |= set;
                if (set != setsOnly) continue;
                writer.write(JSON.writeValueAsString(new Group("product_item", rows)));
                writer.newLine();
                count++;
            }
            if (end == null) {
                if (!hasSets || setsOnly) break;
                setsOnly = true;
                last = "0";
            } else last = end;
        }
        for (var entry : ordered) {
            if (entry.getValue().equals("product_pattern")) {
                count += exportProductTable(query, fields, received, old, writer, entry, old ? "" : "kind='BANK'");
            }
        }
        return count;
    }

    private static int exportProductTable(Statement query, JsonNode fields, Set<String> received, boolean old,
                                          BufferedWriter writer, Map.Entry<String,String> table, String filter) throws Exception {
        int count = 0;
        var rows = readRows(query, fields, table.getKey(), old, filter, "id");
        if (table.getValue().endsWith("_category")) {
            // 分类可移动到后建的上级；同层仍按原编号顺序，保证恢复时批次键稳定。
            var children = new LinkedHashMap<String,List<ArchiveRow>>();
            for (var row : rows) {
                String parent = java.util.Objects.toString(row.after().get("parent_id"), "0");
                children.computeIfAbsent(parent, ignored -> new ArrayList<>()).add(row);
            }
            var ordered = new ArrayList<>(children.getOrDefault("0", List.of()));
            for (int i = 0; i < ordered.size(); i++) {
                String key = ArchiveDelivery.positive(ordered.get(i).after().get("id"));
                ordered.addAll(children.getOrDefault(key, List.of()));
            }
            if (ordered.size() != rows.size()) throw new IllegalStateException("产品分类缺少上级或循环引用：" + table.getKey());
            rows = ordered;
        }
        for (var row : rows) {
            String kind = ArchiveDelivery.productIdentity(table.getKey(), table.getValue(), row.after());
            if (received.contains(kind + ":" + ArchiveDelivery.positive(row.after().get("id")))) continue;
            writer.write(JSON.writeValueAsString(new Group(kind, List.of(row))));
            writer.newLine();
            count++;
        }
        return count;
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
        if (BRANDS.equals(manifest.getFileName().toString())) throw new IllegalArgumentException("增量品牌索引不能作为存量导入");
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

    /** 增量专用文件与完整产品清单均须核对导出记录和实际启动位点。 */
    static void initializeBrands(Path file, String sha, String generation, String log, long position,
                                 Map<String,String> codes) throws Exception {
        JsonNode meta = JSON.readTree(file.resolveSibling("checkpoint.json").toFile());
        String name = file.getFileName().toString();
        if (!"cy".equals(meta.path("database").asText()) || !"cy".equals(meta.path("schema").asText())
                || !name.equals(meta.path("manifest").asText()) || !generation.equals(meta.path("generation").asText())
                || !log.equals(meta.path("file").asText()) || position != meta.path("position").asLong()
                || !meta.required("sha256").asText().equals(sha)) {
            throw new IllegalStateException("衣智清单与增量启动位置或摘要不符");
        }
        if ("products.jsonl".equals(name)) {
            loadBrandCodes(file, sha, codes);
            return;
        }
        if (!BRANDS.equals(name) || !digest(file).equals(sha)) throw new IllegalStateException("增量品牌文件或摘要不符");
        JsonNode index = JSON.readTree(file.toFile());
        JsonNode rows = index.required("brands");
        if (!"incremental-brands".equals(index.path("purpose").asText()) || !rows.isArray()
                || rows.size() != meta.required("groups").asInt() || !generation.equals(index.path("generation").asText())
                || !log.equals(index.path("file").asText()) || position != index.path("position").asLong()) {
            throw new IllegalStateException("增量品牌内容与封存记录不符");
        }
        for (JsonNode value : rows) {
            var row = JSON.treeToValue(value, ArchiveRow.class);
            if (!"ba_item_brand".equals(row.table()) || !"INSERT".equals(row.operation())
                    || !row.after().containsKey("brand_item_code")) throw new IllegalStateException("无效的款内品牌关系");
            ArchiveDelivery.recordBrands(codes, List.of(row));
        }
        if (codes.size() != rows.size()) throw new IllegalStateException("品牌关系编号重复");
    }

    /** 只从与日志起点一起封存的产品清单初始化品牌款号，不能读取落后作业之后的新值。 */
    static void loadBrandCodes(Path file, String sha, Map<String,String> codes) throws Exception {
        if (!digest(file).equals(sha)) throw new IllegalStateException("衣智产品清单摘要不一致");
        try (var reader = Files.newBufferedReader(file)) {
            String line;
            while ((line = reader.readLine()) != null) {
                ArchiveDelivery.recordBrands(codes, JSON.readValue(line, Group.class).rows());
            }
        }
    }

    private static final class Delivery extends RichMapFunction<String, Boolean> implements CheckpointedFunction {
        private final String database;
        private transient ArchiveDelivery target;

        private final String generation;
        private final String logFile;
        private final long position;
        private transient ListState<String> brandState;
        private transient Map<String,String> brandCodes;

        Delivery(String[] args) {
            database = args[1];
            boolean incremental = "binlog".equals(args[0]);
            generation = incremental ? args[2] : null;
            logFile = incremental ? args[4] : null;
            position = incremental ? Long.parseLong(args[5]) : 0;
        }

        @Override
        public void initializeState(FunctionInitializationContext context) throws Exception {
            brandCodes = new LinkedHashMap<>();
            if (generation == null || !database.equals("cy")) return;
            brandState = context.getOperatorStateStore().getListState(new ListStateDescriptor<>("item-brand-codes", String.class));
            if (context.isRestored()) {
                for (String value : brandState.get()) {
                    var entry = JSON.readTree(value);
                    brandCodes.put(entry.required(0).asText(), entry.required(1).asText(null));
                }
            } else {
                initializeBrands(Path.of(System.getenv("ARCHIVE_CY_PRODUCTS_PATH")),
                        System.getenv("ARCHIVE_CY_PRODUCTS_SHA256"), generation, logFile, position, brandCodes);
            }
        }

        @Override
        public void snapshotState(FunctionSnapshotContext context) throws Exception {
            if (brandState == null) return;
            brandState.clear();
            for (var entry : brandCodes.entrySet()) {
                brandState.add(JSON.writeValueAsString(new String[]{entry.getKey(), entry.getValue()}));
            }
        }

        @Override
        public void open(OpenContext context) throws Exception {
            Connection connection = ArchiveSyncJob.connection(database);
            try {
                connection.setReadOnly(true);
                target = new ArchiveDelivery(database, connection, brandCodes);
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

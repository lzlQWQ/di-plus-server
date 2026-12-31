package com.diluxue.diplus.sync;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import static com.diluxue.diplus.sync.ArchiveCatalog.scalar;

/**
 * Flink 单并行交付端。每个事件只能走一个写入方向，收到确切结果前不推进。
 * @author lzl
 * @since 2026/12/29
 */
final class ArchiveDelivery implements AutoCloseable {
    /** 不输出 JDBC 异常原文和带业务值的 HTTP 响应。 */
    private static final Logger LOG = LoggerFactory.getLogger(ArchiveDelivery.class);
    /** 开放协议保留所有键，包括显式 null。 */
    private static final ObjectMapper JSON = new ObjectMapper();
    /** 主档与收货地址各有自己的来源键。 */
    private static final String CUSTOMER = "customer_archive", ADDRESS = "customer_address", BRAND = "customer_brand";
    /** 规格与款号按所属档案核对来源。 */
    private static final String SKU = "product_sku";
    /** 面辅料共用主表和编码空间。 */
    private static final String MATERIAL = "material_item", SPEC = "material_item_spec";
    /** 同一物料内允许同号异名，颜色身份仅由来源行号决定。 */
    private static final String COLOR = "material_item_color";
    /** 衣智分类树和物料类型须同时指向同一档案身份。 */
    private static final String CATEGORY_TYPE = "SELECT CASE WHEN c.treeid LIKE '101%' AND c.mate_type=1 THEN 1 "
            + "WHEN c.treeid LIKE '102%' AND c.mate_type IN (2,3) THEN 2 END FROM ba_mate_category c ";

    /** 两组审核都需同时传递状态、人员和发生时间。 */
    private static final List<Set<String>> APPROVALS = List.of(Set.of("check_state", "check_user_id", "check_time"),
            Set.of("finance_state", "finance_time", "finance_name"));
    /** 数据源限定在配置中复核过的两个库。 */
    private final String database;
    /** 两个方向使用相同的表和列规则。 */
    private final ArchiveCatalog catalog;
    /** 客户端不跟随重定向，防止把应用请求头发往其他主机。 */
    private final HttpClient client;
    /** 只在当前任务运行期间保持来源查询连接。 */
    private final Connection source;
    private final Map<String,String> brandCodes;

    /** 流程：校验源端 -> 读取字段清单 -> 仅衣智读取方向需要 HTTP 客户端。 */
    ArchiveDelivery(String sourceDatabase, Connection source) throws IOException {
        this(sourceDatabase, source, new LinkedHashMap<>());
    }

    ArchiveDelivery(String sourceDatabase, Connection source, Map<String,String> codes) throws IOException {
        brandCodes = codes;
        database = ArchiveSyncJob.approved(sourceDatabase).system();
        this.source = source;
        catalog = new ArchiveCatalog();
        client = "cy".equals(database) ? HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build() : null;
    }

    /** 跟随完整源事务推进；即使重放命中目标回执，也要推进作业本地的品牌版本。 */
    static void recordBrands(Map<String,String> codes, List<ArchiveRow> rows) {
        for (ArchiveRow row : rows) {
            if (!"ba_item_brand".equals(row.table())) continue;
            var image = row.after().isEmpty() ? row.before() : row.after();
            if (!"171".equals(scalar(image.get("tenant_id")))) throw new IllegalStateException("品牌关系不属于指定企业");
            String id = positive(image.get("id"));
            if (row.after().isEmpty()) codes.remove(id);
            else codes.put(id, scalar(image.get("brand_item_code")));
        }
    }

    /** 流程：按事务筛选 -> 排除接收方的本地补充 -> 按方向一次交付；无法确认时停在原事件。 */
    void apply(String eventKey, List<ArchiveRow> rows) throws Exception {
        // 只在事务全部收齐后检查回执与领域范围。
        if ("cy".equals(database)) recordBrands(brandCodes, rows);
        List<ArchiveRow> selected = catalog.select(database, rows);
        if (selected.isEmpty()) {
            return;
        }
        try {
            // 回执阻断接收事务；对照表继续阻断日后在接收端的修改。
            List<ArchiveRow> local = new ArrayList<>();
            for (ArchiveRow row : selected) {
                if ("ba_item_wash_mark_list".equals(row.table())) {
                    row = new ArchiveRow(row.table(), row.operation(), washOwner(row.before(), selected),
                            washOwner(row.after(), selected));
                }
                if (owned(row)) {
                    local.add(row);
                }
            }
            if (!local.isEmpty()) {
                if (client != null) {
                    send(eventKey, local);
                } else {
                    // 衣智直写与 DiPlus 应用接收互斥，避免同一变化写两次。
                    new YizhiWriter(catalog, source).apply(eventKey, local);
                }
                LOG.info("档案互通 - 已核对提交, eventKey: {}", eventKey);
            }
        } catch (SQLException error) {
            // MySQL 键冲突的原始文本可能包含客户账号、名称或编码。
            LOG.error("档案互通 - 数据库处理失败, eventKey: {}, SQLState: {}, code: {}",
                    eventKey, error.getSQLState(), error.getErrorCode());
            throw new IllegalStateException("数据库结果未确认，请按事件键核对回执");
        }
    }

    /** 洗唛明细没有款号列，先用同事务头行（含已删除前值），否则仅查询本企业头行。 */
    private Map<String,Object> washOwner(Map<String,Object> image, List<ArchiveRow> rows) throws SQLException {
        if (image.isEmpty()) return image;
        String header = positive(image.get("item_wash_mark_id"));
        String item = null;
        for (var row : rows) {
            if (!row.table().equals("ba_item_wash_mark")) continue;
            var head = row.after().isEmpty() ? row.before() : row.after();
            if (header.equals(positive(head.get("id")))) item = positive(head.get("item_id"));
        }
        var result = new LinkedHashMap<>(image);
        result.put("item_id", item == null ? lookup("SELECT item_id FROM ba_item_wash_mark WHERE tenant_id=171 AND id=?", header) : item);
        return result;
    }

    /** 流程：识别主档和明细 -> 查本端接收登记及父档 -> 任一属于接收资料时不回传。 */
    boolean owned(ArchiveRow row) throws SQLException {
        // 删除取原记录信息；变更前后禁止偷偷换主键。
        Map<String, Object> image = row.after().isEmpty() ? row.before() : row.after();
        String product = catalog.productTables(database).get(row.table());
        if (product != null) return productOwned(row, product, image);
        String kind = switch (row.table()) {
            case "ba_customer", CUSTOMER -> CUSTOMER;
            case "ba_customer_address", ADDRESS -> ADDRESS;
            case BRAND -> BRAND;
            case "ba_mate", MATERIAL -> MATERIAL;
            case "ba_mate_models", SPEC -> SPEC;
            case "ba_mate_colors" -> COLOR;
            default -> throw new IllegalStateException("一笔提交中存在尚未接入的档案表：" + row.table());
        };
        String key = positive(image.get("id"));
        if (!row.before().isEmpty() && !key.equals(positive(row.before().get("id")))) {
            throw new IllegalStateException("档案主键发生变化");
        }
        if (SPEC.equals(kind) || COLOR.equals(kind)) {
            String ownerColumn = "cy".equals(database) ? "mate_id" : "item_id";
            String owner = positive(image.get(ownerColumn));
            if (!row.before().isEmpty() && !owner.equals(positive(row.before().get(ownerColumn)))) {
                throw new IllegalStateException("物料明细归属发生变化，需核对物料合并");
            }
            if (received(MATERIAL, owner)) {
                return false;
            }
        } else if (ADDRESS.equals(kind) || BRAND.equals(kind)) {
            // 地址换客户需核对整次合并，不能单独迁移其来源。
            String owner = positive(image.get("customer_id"));
            if (!row.before().isEmpty() && !owner.equals(positive(row.before().get("customer_id")))) {
                throw new IllegalStateException("客户关联归属发生变化，须核对合并");
            }
            if (received(CUSTOMER, owner)) {
                return false;
            }
        }
        return !received(kind, key);
    }

    /** 衣智多表共用迪加一类明细，各表的自增编号不能串用。 */
    static String productIdentity(String table, String kind, Map<String, Object> image) {
        if (table.equals("ba_item_picture")) {
            return switch (Objects.toString(image.get("file_type"), "")) {
                case "1" -> "product_item_image";
                case "2" -> "product_item_attachment";
                default -> throw new IllegalStateException("款号图片与附件用途未核实");
            };
        }
        if (table.startsWith("ba_") && (kind.equals("product_item_tech") || kind.equals("product_item_tech_line")
                || Set.of("ba_item_mate_color", "ba_item_mate_size", "ba_item_suit_color", "ba_item_suit_size",
                        "ba_size_part_skip_list").contains(table))) return table;
        return kind;
    }

    /** 明细沿主档判断建档方，即使接收端新补了一条没有对照的本地明细也不回传。 */
    private boolean productOwned(ArchiveRow row, String kind, Map<String, Object> image) throws SQLException {
        if (kind.equals("product_item_tech_version") && !Set.of("pack", "fee", "grade", "fill").contains(image.get("group_code"))) {
            return false; // 衣智没有对应的分组审核字段。
        }
        if (kind.equals("product_item") && image.get("owner_set_id") != null
                && received("product_item", positive(image.get("owner_set_id")))) return false;
        String parent = switch (kind) {
            case "product_item_tech" -> "cy".equals(database) ? "item_id" : "id";
            case "product_set_part" -> "cy".equals(database) ? "item_id" : "set_item_id";
            case "product_set_sku" -> "cy".equals(database) ? "item_id" : "set_sku_id";
            case "product_size" -> "cy".equals(database) ? "size_group_id" : "group_id";
            case "product_size_part_value" -> "cy".equals(database) ? "part_size_id" : "size_part_id";
            case "product_sku" -> "item_id";
            default -> kind.startsWith("product_item_") ? "item_id" : null;
        };
        if (parent != null) {
            String owner = positive(image.get(parent));
            if (!row.before().isEmpty() && !owner.equals(positive(row.before().get(parent)))) {
                throw new IllegalStateException("产品明细归属发生变化：" + row.table());
            }
            String parentKind = switch (parent) {
                case "size_group_id", "group_id" -> "product_size_group";
                case "part_size_id", "size_part_id" -> "product_size_part";
                case "set_sku_id" -> SKU;
                default -> "product_item";
            };
            if (received(parentKind, owner)) return false;
        }
        if (Set.of("product_item_attachment", "product_item_tech_file").contains(row.table())) {
            return true; // 归属索引以父档为准，不能把文件号当作明细主键。
        }
        String key = positive(image.get("id"));
        if (!row.before().isEmpty() && !key.equals(positive(row.before().get("id")))) {
            throw new IllegalStateException("产品档案主键发生变化");
        }
        return !received(productIdentity(row.table(), kind, image), key);
    }

    /** 流程：本地唯一键查接收记录 -> 只在确定没有登记时允许发送。 */
    private boolean received(String kind, String key) throws SQLException {
        try (PreparedStatement statement = source.prepareStatement(
                "SELECT 1 FROM archive_sync_link WHERE local_scope=? AND kind=? AND local_key=?")) {
            // 每个方向查询自己的库，不用目标库主键猜测原建端。
            statement.setString(1, "cy".equals(database) ? "171" : "di_plus");
            statement.setString(2, kind);
            statement.setString(3, key);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    /** 流程：只允许数字主键 -> 仍以字符串投递，避免丢失精度。 */
    static String positive(Object value) {
        String id = scalar(value);
        if (id == null || !id.matches("[1-9][0-9]{0,19}")) {
            throw new IllegalStateException("档案主键缺失或无效");
        }
        return id;
    }

    /** 流程：先用稳定事件键查既有结果 -> 换列名、编号 -> 发一次写请求 -> 响应不明时只读核对。 */
    private void send(String eventKey, List<ArchiveRow> rows) throws Exception {
        // 已确认成功的提交不再依赖当前可变的人员或母公司资料。
        if (confirmed(eventKey)) {
            return;
        }
        List<Map<String, Object>> changes = new ArrayList<>();
        List<Map<String, Object>> approvals = new ArrayList<>();
        // 套装色码对应依赖本笔新建的款色、款码和规格，在同一请求内最后处理。
        for (ArchiveRow row : groupMaterials(rows).stream().sorted(java.util.Comparator.comparing(
                r -> r.table().equals("ba_item_suit_color") || r.table().equals("ba_item_suit_size"))).toList()) {
            for (var review : technicalReviews(row)) {
                if ("1".equals(((Map<?, ?>) review.get("after")).get("approved_flag"))) approvals.add(review);
                else changes.add(review);
            }
            var change = change(row);
            if (!change.isEmpty()) changes.add(change);
            if (row.table().equals("ba_item") && row.operation().equals("UPDATE")
                    && !Objects.equals(row.before().get("size_unit"), row.after().get("size_unit"))) {
                String item = positive(row.after().get("id"));
                changes.add(Map.of("kind", "ba_item_size_unit", "operation", "UPDATE", "sourceKey", item,
                        "before", unitImage(item, row.before()), "after", unitImage(item, row.after())));
            }
        }
        changes.addAll(approvals);
        if (changes.isEmpty()) return;
        // 模式由原始批次键决定，恢复后仍使用同一组。
        String mode = eventKey.startsWith("snapshot:") ? "SNAPSHOT" : "INCREMENTAL";
        String body = JSON.writeValueAsString(Map.of("eventKey", eventKey, "mode", mode,
                "changes", changes, "actions", List.of()));
        // 每次恢复使用相同的写请求号。只有操作人已核实失败的那一笔才允许换号。
        String attempt = System.getenv("ARCHIVE_API_ATTEMPT");
        String retry = attempt != null && attempt.startsWith(eventKey + "=") ? attempt.substring(eventKey.length() + 1) : "0";
        if (!retry.matches("[0-9]{1,9}")) {
            throw new IllegalArgumentException("人工补办序号无效");
        }
        String requestId = requestId(eventKey, retry);
        HttpRequest write = request("/apply", requestId).POST(HttpRequest.BodyPublishers.ofString(body)).build();
        try {
            JsonNode data = response(write, eventKey);
            String status = data.path("status").asText();
            if (("APPLIED".equals(status) || "ALREADY_APPLIED".equals(status)) && data.hasNonNull("appliedAt")) {
                return;
            }
            if ("REJECTED".equals(status)) {
                throw new IllegalStateException("DiPlus 本次未提交，须核实接收校验和应用权限");
            }
        } catch (IOException uncertain) {
            // 不在这里用新请求号再试。断线或 409 均可能对应已经完成的写入。
            LOG.warn("档案互通 - 待查原请求, requestId: {}", requestId);
        }
        if (!confirmed(eventKey)) {
            throw new IllegalStateException("尚未确认提交，请核对原请求 " + requestId);
        }
    }

    /** 批量编辑可能先写全部主档再写详情。按首次出现的物料分组，主档先于颜色和规格交给接收方。 */
    static List<ArchiveRow> groupMaterials(List<ArchiveRow> rows) {
        Map<String, List<ArchiveRow>> groups = new LinkedHashMap<>();
        List<List<ArchiveRow>> ordered = new ArrayList<>();
        for (ArchiveRow row : rows) {
            boolean main = "ba_mate".equals(row.table());
            if (!main && !"ba_mate_colors".equals(row.table()) && !"ba_mate_models".equals(row.table())) {
                ordered.add(List.of(row));
                continue;
            }
            Map<String, Object> image = row.after().isEmpty() ? row.before() : row.after();
            String parent = positive(image.get(main ? "id" : "mate_id"));
            var group = groups.computeIfAbsent(parent, id -> {
                var items = new ArrayList<ArchiveRow>();
                ordered.add(items);
                return items;
            });
            if (main) group.add(0, row);
            else group.add(row);
        }
        return ordered.stream().flatMap(List::stream).toList();
    }

    /** 流程：事件键与人工补办序号确定写请求号 -> 固定为平台允许的 64 位十六进制。 */
    static String requestId(String eventKey, String attempt) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest((eventKey + "=" + attempt).getBytes(StandardCharsets.UTF_8)));
    }

    /** 流程：查询使用独立请求号 -> 仅识别匹配的已提交回执和明确的未查到。 */
    private boolean confirmed(String key) throws IOException, InterruptedException {
        String path = "/receipt?eventKey=" + URLEncoder.encode(key, StandardCharsets.UTF_8);
        JsonNode result = response(request(path, UUID.randomUUID().toString()).GET().build(), key);
        if ("NOT_FOUND".equals(result.path("status").asText())) {
            return false;
        }
        if ("APPLIED".equals(result.path("status").asText()) && result.hasNonNull("appliedAt")) {
            return true;
        }
        throw new IOException("接收回执状态未知");
    }

    /**
     * 校验写入和回执查询共用的接收地址。流程：解析配置 -> 拒绝不合规地址 -> 原样保留协议和路径。
     * @param address 作业节点提供的 ARCHIVE_API_BASE
     * @return 可拼接接收接口路径的地址
     * @throws IllegalStateException 协议、主机或路径不符合要求
     */
    static URI apiBase(String address) {
        // 在添加专用应用头之前确认目标地址，避免向错误的端点发送密钥。
        URI base = URI.create(Objects.requireNonNull(address));
        // 仅接受 HTTP 和 HTTPS，具体协议由节点指定，不自动降级。
        if (!"http".equalsIgnoreCase(base.getScheme()) && !"https".equalsIgnoreCase(base.getScheme())
                || base.getHost() == null || base.getUserInfo() != null
                || base.getQuery() != null || base.getFragment() != null || !base.getPath().endsWith("/openapi/archive-sync")
                || Set.of("127.0.0.1", "localhost", "[::1]").contains(base.getHost())) {
            // 错误配置可能含有凭据，不记录地址原文。
            LOG.error("档案互通 - 接收地址无效, 配置项: {}", "ARCHIVE_API_BASE");
            throw new IllegalStateException("请核对集群可访问的 DiPlus HTTP 或 HTTPS 接收地址");
        }
        return base;
    }

    /**
     * 流程：校验节点配置，失败时停止发送 -> 拼接接口路径并设置专用应用头。
     * @param path 写入或查询回执的相对路径
     * @param id 本次请求的唯一标识
     * @return 已设置认证头和超时的请求构造器
     */
    private HttpRequest.Builder request(String path, String id) {
        // 变更和回执发往同一套迪加服务。
        URI base = apiBase(System.getenv("ARCHIVE_API_BASE"));
        // 使用集群专用应用，不指定代办人员。
        return HttpRequest.newBuilder(URI.create(base + path)).timeout(Duration.ofSeconds(60))
                .header("Content-Type", "application/json")
                .header("X-App-Id", System.getenv("ARCHIVE_API_APP_ID"))
                .header("X-App-Key", System.getenv("ARCHIVE_API_APP_KEY"))
                .header("X-Request-Id", id);
    }

    /** 流程：核对 HTTP、平台结果和事件身份；异常响应不得进入运行日志。 */
    private JsonNode response(HttpRequest request, String eventKey) throws IOException, InterruptedException {
        HttpResponse<String> result = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (result.statusCode() != 200) {
            throw new IOException("接收接口响应异常，HTTP " + result.statusCode());
        }
        JsonNode body;
        try {
            body = JSON.readTree(result.body());
        } catch (IOException malformed) {
            throw new IOException("接收接口响应无法解析");
        }
        return verifyResponse(body, eventKey);
    }

    /** 流程：先比对原事件 -> 只接收明确的业务拒绝或正常平台响应，不能把异常当成功。 */
    static JsonNode verifyResponse(JsonNode body, String eventKey) throws IOException {
        JsonNode data = body.path("data");
        if (!eventKey.equals(data.path("eventKey").asText()) || !"0".equals(body.path("code").asText())
                && !"REJECTED".equals(data.path("status").asText())) {
            throw new IOException("接收结果未确认或事件不符");
        }
        return data;
    }

    /** 流程：转换有对照的衣智列 -> 更新只取发生变化的字段 -> 审核和明细始终成组传递。 */
    Map<String, Object> change(ArchiveRow row) throws SQLException, IOException {
        String product = catalog.productTables("cy").get(row.table());
        if (product != null) return productChange(row, product);
        String kind = switch (row.table()) {
            case "ba_customer" -> CUSTOMER;
            case "ba_customer_address" -> ADDRESS;
            case "ba_mate" -> MATERIAL;
            case "ba_mate_models" -> SPEC;
            case "ba_mate_colors" -> COLOR;
            default -> throw new IllegalStateException("尚未核实的衣智表：" + row.table());
        };
        // 所有地址变化携带所属客户；主档的普通修改不重写其他字段。
        Map<String, Object> image = row.after().isEmpty() ? row.before() : row.after();
        Set<String> columns = new HashSet<>(image.keySet());
        columns.removeAll(Set.of("id", "tenant_id"));
        if (!ADDRESS.equals(kind) && "UPDATE".equals(row.operation())) {
            columns.removeIf(name -> Objects.equals(row.before().get(name), row.after().get(name)));
        }
        if (COLOR.equals(kind)) {
            columns = Set.copyOf(catalog.fields(COLOR).values());
        } else if (SPEC.equals(kind)) {
            columns.add("mate_id");
            if (!"1".equals(scalar(image.get("state"))) || columns.contains("state") && "UPDATE".equals(row.operation())) {
                throw new IllegalStateException("请核对物料规格启停或删除状态");
            }
            columns.remove("state");
        } else if (MATERIAL.equals(kind)) {
            if (columns.contains("craft_unit_id")) {
                columns.add("craft_unit");
                columns.remove("craft_unit_id");
            }
            if (columns.contains("weight_unit")) {
                columns.add("weight");
                columns.remove("weight_unit");
            }
        } else if (CUSTOMER.equals(kind) && "DELETE".equals(row.operation())) {
            // 删除只核对身份和原状态，不要求重传已失效的关联对象。
            columns = Set.of("code", "name", "state");
        } else if (CUSTOMER.equals(kind)) {
            // 文本名称是选中关系的显示值。更新时以同一提交中的原始编号序列为准。
            if (columns.remove("brands")) {
                columns.add("brand_ids");
            }
            if (columns.remove("main_category_names")) {
                columns.add("main_category_ids");
            }
            for (Set<String> group : APPROVALS) {
                if (group.stream().anyMatch(columns::contains)) {
                    columns.addAll(group);
                }
            }
            // 普通停用不能吞掉尚需核对的合并引用转移。
            if ("0".equals(image.get("state")) && "1".equals(row.before().get("state"))
                    && Objects.toString(image.get("remark"), "").startsWith("被合并至：")) {
                throw new IllegalStateException("客户合并需核对引用转移，不能仅传停用");
            }
        }
        return Map.of("kind", kind, "sourceKey", positive(image.get("id")), "operation", row.operation(),
                "before", convert(kind, columns, row.before(), false),
                "after", convert(kind, columns, row.after(), "INSERT".equals(row.operation())));
    }

    /** 衣智审核写在款号上。撤审在行变更前执行，审核在资料完整落库后执行，仍共用同一回执。 */
    List<Map<String, Object>> technicalReviews(ArchiveRow row) throws SQLException {
        if (!row.table().equals("ba_item") || row.after().isEmpty()) return List.of();
        List<Map<String, Object>> events = new ArrayList<>();
        for (String prefix : List.of("pack", "size", "part_fill", "other_cost")) {
            String group = switch (prefix) {
                case "size" -> "grade";
                case "part_fill" -> "fill";
                case "other_cost" -> "fee";
                default -> "pack";
            };
            String state = prefix + "_state";
            String audit = prefix.equals("other_cost") ? "other_cost_check" : prefix;
            String previous = Objects.toString(row.before().get(state), "0");
            String next = Objects.toString(row.after().get(state), "0");
            if (next.equals(previous)) continue;
            String item = positive(row.after().get("id"));
            events.add(Map.of("kind", "product_item_tech_version", "operation", "UPDATE", "sourceKey", item,
                    "before", reviewImage(item, group, previous, audit, row.before()),
                    "after", reviewImage(item, group, next, audit, row.after())));
        }
        return events;
    }

    private static Map<String,String> unitImage(String item, Map<String,Object> image) {
        Map<String,String> values = new LinkedHashMap<>();
        values.put("item_id", item);
        values.put("size_unit", sizeUnit(scalar(image.get("size_unit"))));
        return values;
    }

    private static String sizeUnit(String unit) {
        if (unit == null || unit.isEmpty()) return null;
        return switch (unit) {
            case "cm", "CM" -> "cm";
            case "英寸", "in", "inch" -> "in";
            default -> throw new IllegalStateException("款号尺寸单位无法核实");
        };
    }

    private Map<String,String> reviewImage(String item, String group, String state, String audit,
                                            Map<String,Object> image) throws SQLException {
        Map<String,String> fields = new LinkedHashMap<>();
        fields.put("item_id", item);
        fields.put("group_code", group);
        fields.put("approved_flag", state);
        String name = scalar(image.get(audit + "_name"));
        fields.put("approver_id", "1".equals(state) && name != null
                ? lookup("SELECT id FROM sm_user WHERE tenant_id=171 AND name=? AND is_mobile=0", name) : null);
        fields.put("approve_time", "1".equals(state) ? scalar(image.get(audit + "_time")) : null);
        return fields;
    }

    /** 反向引用恢复建档端原键；未登记的本端引用由接收端按衣智来源查对照。 */
    private String productReference(String kind, String id) throws SQLException {
        if (id == null || id.isEmpty() || "0".equals(id)) return null;
        try (PreparedStatement q = source.prepareStatement("SELECT source_key FROM archive_sync_link "
                + "WHERE source_system='DIPLUS' AND source_scope='di_plus' AND local_scope='171' AND kind=? AND local_key=?")) {
            q.setString(1, kind);
            q.setString(2, positive(id));
            try (ResultSet rs = q.executeQuery()) {
                return rs.next() ? "DIPLUS:" + positive(rs.getString(1)) : id;
            }
        }
    }

    private static String referenceKind(String kind, String key) {
        return switch (key) {
            case "item_id", "set_item_id", "child_item_id", "sub_item_id" -> "product_item";
            case "group_id", "size_group_id" -> "product_size_group";
            case "color_id" -> "product_color";
            case "size_id", "base_size_id" -> "product_size";
            case "size_part_id" -> "product_size_part";
            case "item_color_id" -> "product_item_color";
            case "item_size_id" -> "product_item_size";
            case "brand_id" -> "product_brand";
            case "style_id" -> "product_style";
            case "material_id" -> MATERIAL;
            case "customer_id", "quote_customer_id" -> CUSTOMER;
            case "technologist_id", "marker_maker_id", "pattern_maker_id", "draftsman_id" -> "employee";
            case "barcode_approver_id", "approved_by", "confirmed_by" -> "user";
            case "unit_id", "season_id", "wave_id", "series_id", "gender_id", "sample_stage_id", "fabric_series_id" -> "dict_data";
            case "parent_id" -> kind;
            case "category_id" -> switch (kind) {
                case "product_item" -> "product_category";
                case "product_color", "product_size_part", "product_craft" -> kind + "_category";
                default -> null;
            };
            default -> null;
        };
    }

    /** 只投递共同业务列。技术资料多张明细表具有各自的行号域，保留原表名供接收端区分。 */
    private Map<String, Object> productChange(ArchiveRow row, String kind) throws SQLException {
        Map<String, Object> image = row.after().isEmpty() ? row.before() : row.after();
        String identity = productIdentity(row.table(), kind, image);
        boolean detail = identity.startsWith("ba_item_");
        Map<String, String> pairs = new LinkedHashMap<>();
        if (detail) {
            image.keySet().stream().filter(k -> !k.equals("tenant_id") && !k.equals("id")).forEach(k -> pairs.put(k, k));
        } else {
            pairs.putAll(catalog.fields(row.table().equals("ba_item_picture") ? identity : kind));
        }
        if ("ba_size_part_skip_list".equals(row.table())) {
            pairs.remove("size_value");
            pairs.put("skip_value", "size");
        }
        if ("ba_item_suit".equals(row.table()) && (image.get("sub_item_id") == null || "0".equals(scalar(image.get("sub_item_id"))))) {
            pairs.put("child_code", "code");
            pairs.put("child_name", "name");
        }
        if ("ba_item".equals(row.table())) {
            for (String key : List.of("customer_id", "customer_ids", "customer_item", "customer_item_name",
                    "factory_id", "factory_item_code")) pairs.put(key, key);
        }
        if ("ba_item_brand".equals(row.table()) && "UPDATE".equals(row.operation())
                && !Objects.equals(row.before().get("brand_item_code"), row.after().get("brand_item_code"))) {
            if (!Objects.equals(row.before().get("brand_id"), row.after().get("brand_id"))) {
                throw new IllegalStateException("品牌换挂须核实规格归属");
            }
            // 只交付款内品牌行。当前源库可能已含下一笔新增规格，须由目标按已接收的关系定位。
            pairs.put("brand_item_code", "brand_item_code");
        }
        if ("ba_craft_bank".equals(row.table())) pairs.remove("item_id");
        if ("ba_item_mate".equals(row.table())) {
            pairs.put("weight", "weight");
            pairs.put("element", "element");
            pairs.put("confirmed_by", "confirm_name");
            pairs.put("approved_by", "check_name");
        }
        if ("ba_sku".equals(row.table()) && "1".equals(scalar(image.get("is_delete")))) {
            throw new IllegalStateException("待删除规格不能作为已删除处理");
        }
        pairs.values().removeIf(key -> !image.containsKey(key));
        if ("UPDATE".equals(row.operation())) {
            if (!Set.of("ba_item_suit_color", "ba_item_suit_size").contains(row.table())) {
                pairs.values().removeIf(k -> Objects.equals(row.before().get(k), row.after().get(k)));
            }
            if ("ba_sku".equals(row.table()) && (!Objects.equals(row.before().get("brand_code"), row.after().get("brand_code"))
                    || !Objects.equals(row.before().get("brand"), row.after().get("brand")))) {
                pairs.put("brand_code", "brand_code");
                pairs.put("brand", "brand");
            }
            if (pairs.isEmpty()) return Map.of();
            if ("ba_item".equals(row.table())) {
                for (var group : List.of(List.of("customer_id", "customer_ids", "customer_item", "customer_item_name"),
                        List.of("factory_id", "factory_item_code"))) {
                    if (group.stream().anyMatch(pairs::containsKey)) group.forEach(k -> pairs.put(k, k));
                }
            }
            if ("ba_item_mate".equals(row.table())) {
                for (String prefix : List.of("approved", "confirmed")) {
                    String audit = prefix.equals("approved") ? "check" : "confirm";
                    if (pairs.containsKey(prefix + "_by") || pairs.containsKey(prefix + "_at")) {
                        pairs.put(prefix + "_by", audit + "_name");
                        pairs.put(prefix + "_by_name", audit + "_name");
                        pairs.put(prefix + "_at", audit + "_time");
                    }
                }
            }
            if ("ba_color".equals(row.table()) && pairs.containsKey("approved_flag")) {
                pairs.put("approved_by", "check_name");
                pairs.put("approved_time", "check_time");
            }
            if ("ba_sku".equals(row.table()) && pairs.containsKey("barcode_approved_flag")) {
                pairs.put("barcode_approver_id", "item_check_name");
                pairs.put("barcode_approve_time", "item_check_time");
            }
            if (row.table().equals("ba_size_part_skip_list") || row.table().equals("ba_size_part_list")) pairs.put("size_id", "size_id");
            for (String key : List.of("item_id", "part_size_id", "size_group_id")) {
                if (image.containsKey(key) && !row.table().equals("ba_item") && !row.table().equals("ba_craft_bank")) {
                    if (detail) pairs.put(key, key);
                    else catalog.fields(kind).forEach((k, v) -> { if (v.equals(key)) pairs.put(k, v); });
                }
            }
        }
        kind = identity;
        return Map.of("kind", kind, "sourceKey", positive(image.get("id")), "operation", row.operation(),
                "before", productValues(kind, pairs, row.before(), false),
                "after", productValues(kind, pairs, row.after(), "INSERT".equals(row.operation())));
    }

    private static final Map<String, String> ITEM_DICTIONARIES = Map.of("unit", "unit", "season", "season",
            "wave", "wave", "seq", "series", "sex", "sex", "sample_stage", "sampleStage", "fabric", "fabric");

    /** 按衣智业务含义转换启停、字典、审核人；不按对端同号猜测关联。 */
    private Map<String, String> productValues(String kind, Map<String, String> pairs,
                                              Map<String, Object> image, boolean insert) throws SQLException {
        if (image.isEmpty()) return Map.of();
        Map<String, String> values = new LinkedHashMap<>();
        for (var pair : pairs.entrySet()) {
            String key = pair.getKey(), column = pair.getValue();
            if (!image.containsKey(column)) throw new IllegalStateException("产品变更缺少原列：" + column);
            String value = scalar(image.get(column));
            if (value != null && key.equals("disabled_flag") && column.equals("state")) {
                value = switch (value) {
                    case "0" -> "1";
                    case "1" -> "0";
                    default -> throw new IllegalStateException("产品启停状态无效");
                };
            }
            if ("product_item".equals(kind) && ITEM_DICTIONARIES.containsKey(column) && value != null) {
                String field = Set.of("sex", "sample_stage").contains(column) ? "dict_value" : "dict_display";
                value = value.isEmpty() ? null : lookup("SELECT id FROM ba_dict_value WHERE tenant_id=171 "
                        + "AND enabled=1 AND dict_code='" + ITEM_DICTIONARIES.get(column) + "' AND " + field + "=?", value);
            }
            // 款号生产工时是秒，款式风格的参考工时是小时，两者不能按同名列共用换算。
            if (key.equals("work_minutes") && value != null) {
                value = new java.math.BigDecimal(value).multiply(java.math.BigDecimal.valueOf(60)).toPlainString();
            }
            if (key.equals("production_minutes") && value != null) {
                try {
                    value = new java.math.BigDecimal(value).divide(java.math.BigDecimal.valueOf(60),
                            4, java.math.RoundingMode.UNNECESSARY).toPlainString();
                } catch (ArithmeticException | NumberFormatException invalid) {
                    throw new IllegalStateException("生产秒数无法精确转换成四位小数分钟");
                }
            }
            if (Set.of("barcode_approver_id", "approved_by", "confirmed_by").contains(key) && value != null) {
                value = value.isEmpty() ? null : lookup("SELECT id FROM sm_user WHERE tenant_id=171 AND name=? AND is_mobile=0", value);
            }
            // 选料当时为空也是原值；不能用物料档案后补的成分或克重代替。
            if (value == null && insert && !(kind.equals("product_item_material")
                    && Set.of("weight", "element").contains(key))) continue;
            // 衣智款内技术资料和套装色码引用款码行，不能去公共尺码档案查同号记录。
            String reference = kind.startsWith("ba_item_") && !key.equals("item_id") ? null : referenceKind(kind, key);
            if (reference != null) value = productReference(reference, value);
            if (Set.of("customer_ids", "factory_id").contains(key) && value != null && !value.isEmpty()) {
                List<String> ids = new ArrayList<>();
                String partner = key.equals("factory_id") ? "partner_archive" : CUSTOMER;
                for (String id : value.split(",", -1)) ids.add(productReference(partner, positive(id)));
                value = String.join(",", ids);
            }
            values.put(key, value);
        }
        if (kind.equals("product_item_brand") && insert) {
            // 衣智主档按名称记品牌，只有本款唯一命中时才作为主选依据。
            String item = positive(image.get("item_id"));
            try (var query = source.prepareStatement("SELECT ib.id FROM ba_item_brand ib JOIN ba_item i "
                    + "ON i.tenant_id=ib.tenant_id AND i.id=ib.item_id JOIN ba_brand b "
                    + "ON b.tenant_id=ib.tenant_id AND b.id=ib.brand_id AND b.name=i.brand "
                    + "WHERE ib.tenant_id=171 AND ib.item_id=? AND TRIM(i.brand)<>''")) {
                query.setString(1, item);
                try (var result = query.executeQuery()) {
                    if (result.next()) {
                        String primary = result.getString(1);
                        if (result.next()) throw new IllegalStateException("款号主品牌不能唯一确定");
                        values.put("primary_flag", primary.equals(positive(image.get("id"))) ? "1" : "0");
                    }
                }
            }
        }
        if (kind.equals("product_sku") && (insert || pairs.containsKey("brand_code"))) {
            values.remove("brand_code");
            values.remove("brand");
            String code = scalar(image.get("brand_code")), name = scalar(image.get("brand"));
            if (code == null || code.isBlank()) {
                if (name != null && !name.isBlank()) throw new IllegalStateException("分品牌规格缺品牌编码");
                if (!insert) {
                    values.put("item_brand_id", null);
                    values.put("brand_item_code", null);
                }
            } else {
                try (var query = source.prepareStatement("SELECT ib.id,b.name,b.code FROM ba_item_brand ib "
                        + "JOIN ba_brand b ON b.tenant_id=ib.tenant_id AND b.id=ib.brand_id "
                        + "WHERE ib.tenant_id=171 AND ib.item_id=? AND b.code=?")) {
                    query.setString(1, positive(image.get("item_id")));
                    query.setString(2, code);
                    try (var result = query.executeQuery()) {
                        if (!result.next() || !code.equals(result.getString(3))
                                || name != null && !name.isBlank() && !name.equals(result.getString(2))) {
                            throw new IllegalStateException("规格品牌与款内品牌不符");
                        }
                        String id = result.getString(1);
                        if (!brandCodes.containsKey(id)) throw new IllegalStateException("当前日志进度缺少款内品牌来源");
                        String brandItem = brandCodes.get(id);
                        if (result.next()) throw new IllegalStateException("规格品牌不能唯一确定");
                        values.put("item_brand_id", productReference("product_item_brand", id));
                        if (brandItem != null || !insert) values.put("brand_item_code", brandItem);
                    }
                }
            }
        }
        if (kind.equals("ba_item_part_size") && insert) {
            // measure 是测量方法，单位属于整款；不从方法文本推断单位。
            values.put("size_unit", sizeUnit(lookupText("SELECT size_unit FROM ba_item WHERE tenant_id=171 AND id=?",
                    positive(image.get("item_id")))));
        }
        if (kind.equals("ba_item_std_pack") && pairs.containsKey("category_id")) {
            values.put("scheme_name", lookupText("SELECT name FROM ba_item_std_pack_category WHERE tenant_id=171 AND id=?",
                    positive(image.get("category_id"))));
        }
        if (kind.equals("ba_item_wash_mark") && image.get("country_id") != null && pairs.containsKey("country_id")) {
            values.put("country", lookupText("SELECT name FROM ba_country WHERE tenant_id=171 AND id=?",
                    positive(image.get("country_id"))));
        }
        if (kind.equals("ba_item_box") && pairs.containsKey("box_id")) {
            values.put("box_name", lookupText("SELECT name FROM ba_box WHERE tenant_id=171 AND id=?",
                    positive(image.get("box_id"))));
        }
        if (kind.equals("ba_item_customer_size_list") && pairs.containsKey("part_size_id")) {
            values.put("part_name", lookupText("SELECT part_name FROM ba_item_part_size WHERE tenant_id=171 AND item_id="
                    + positive(image.get("item_id")) + " AND id=?", positive(image.get("part_size_id"))));
        }
        return values;
    }

    /** 流程：逐项核对已知业务列 -> 原文本或来源标识转换 -> 未能表达的有效值拒绝整笔。 */
    private Map<String, String> convert(String kind, Set<String> columns, Map<String, Object> image,
                                        boolean create) throws SQLException, IOException {
        if (image.isEmpty()) {
            return Map.of();
        }
        // 不以本端名称、相同主键或空串填补缺失的关联。
        Map<String, String> values = new LinkedHashMap<>();
        Map<String, String> pairs = catalog.fields(kind);
        if (MATERIAL.equals(kind) || SPEC.equals(kind) || COLOR.equals(kind)) {
            // 规格单独编辑也必须按其所属主档鉴别身份，辅助工具标记与面辅料身份无关。
            String type = MATERIAL.equals(kind)
                    ? lookup(CATEGORY_TYPE + "WHERE c.tenant_id=171 AND c.id=?", positive(image.get("category_id")))
                    : lookup(CATEGORY_TYPE + "JOIN ba_mate m ON m.category_id=c.id AND m.tenant_id=c.tenant_id "
                            + "WHERE m.tenant_id=171 AND m.id=?", positive(image.get("mate_id")));
            values.put("accessory_flag", "1".equals(type) ? "0" : "1");
        }
        for (String key : columns) {
            if (!image.containsKey(key)) {
                throw new IllegalStateException("档案变化缺少完整前后值：" + key);
            }
            String value = scalar(image.get(key));
            if (COLOR.equals(kind) && ("color_name".equals(key) || "color_code".equals(key))) {
                value = Objects.toString(value, "");
            }
            if (create && value == null && !key.startsWith("check_") && !key.startsWith("finance_")) {
                continue;
            }
            if (MATERIAL.equals(kind)) {
                if ("unit".equals(key) || "craft_unit".equals(key)) {
                    // craft_unit_id 是该物料的换算明细主键，不能当成单位字典编号。
                    if (value == null || value.isBlank()) {
                        throw new IllegalStateException("物料缺少采购或工艺单位");
                    }
                    value = lookup("SELECT id FROM ba_dict_value WHERE tenant_id=171 AND dict_code='mateUnit' "
                            + "AND enabled=1 AND dict_display=?", value);
                } else if ("state".equals(key)) {
                    value = switch (Objects.toString(value, "")) {
                        case "0" -> "1";
                        case "1" -> "0";
                        default -> throw new IllegalStateException("物料启停状态无效");
                    };
                } else if ("weight".equals(key) && value != null
                        && !Set.of("", "g/㎡", "g/m²", "克/平方米").contains(Objects.toString(image.get("weight_unit"), ""))) {
                    throw new IllegalStateException("请核对克重单位");
                }
            }
            if ((MATERIAL.equals(kind) || SPEC.equals(kind)) && create && "".equals(value)
                    && !pairs.containsValue(key)) {
                continue;
            }
            if (CUSTOMER.equals(kind)) {
                // 衣智主档用逗号连接关系键；保持原顺序，不允许含空项或重复键。
                if ("brand_ids".equals(key) || "main_category_ids".equals(key)) {
                    List<String> ids = value == null || value.isEmpty() ? List.of() :
                            List.of(value.split(",", -1)).stream().map(ArchiveDelivery::positive).toList();
                    if (new HashSet<>(ids).size() != ids.size()) {
                        throw new IllegalStateException("客户关联存在重复键");
                    }
                    values.put("brand_ids".equals(key) ? "brand_ids" : "main_categories", JSON.writeValueAsString(ids));
                    continue;
                }
                // 衣智认证要求是单选文本，名称中的逗号不是分隔符。
                if ("factory_certification_require".equals(key)) {
                    values.put(key, JSON.writeValueAsString(value == null || value.isEmpty() ? List.of() : List.of(value)));
                    continue;
                }
                if ("historical_customer_name".equals(key) && create && Objects.equals(value, image.get("name"))) {
                    continue;
                }
                if ("is_factory_gen_customer".equals(key) && create && "0".equals(value)) {
                    continue;
                }
                if (create && Set.of("picture_url", "picture_url2", "customer_profile_code",
                        "headquarters").contains(key) && "".equals(value)) {
                    continue;
                }
                if ("headquarters".equals(key) && value != null) {
                    // 衣智原字段按名称引用；只解析本租户唯一的母公司，再由接收端查主键对照。
                    value = value.isEmpty() ? null :
                            lookup("SELECT id FROM ba_customer WHERE tenant_id=171 AND is_parent_company=1 AND name=?", value);
                }
                if ("finance_name".equals(key)) {
                    // 衣智财审只保存姓名；同名或没有对照不能任选某人。
                    values.put("finance_by", value == null ? null :
                            lookup("SELECT id FROM sm_user WHERE tenant_id=171 AND name=? AND is_mobile=0", value));
                }
            }
            if (!pairs.containsValue(key)) {
                throw new IllegalStateException("关联资料须先转换：" + key);
            }
            for (Map.Entry<String, String> pair : pairs.entrySet()) {
                if (pair.getValue().equals(key)) {
                    values.put(pair.getKey(), value);
                }
            }
        }
        return values;
    }

    /** 流程：仅在衣智租户内解析文本引用 -> 缺失或重名都留在原事件。 */
    private String lookup(String sql, String value) throws SQLException {
        return positive(lookupText(sql, value));
    }

    private String lookupText(String sql, String value) throws SQLException {
        try (PreparedStatement query = source.prepareStatement(sql)) {
            query.setString(1, value);
            try (ResultSet result = query.executeQuery()) {
                if (result.next()) {
                    String key = result.getString(1);
                    if (!result.next()) {
                        return key;
                    }
                }
                throw new IllegalStateException("衣智引用无法唯一确定");
            }
        }
    }

    /** 流程：结束任务 -> 释放来源只读连接。 */
    @Override
    public void close() throws SQLException {
        source.close();
    }
}

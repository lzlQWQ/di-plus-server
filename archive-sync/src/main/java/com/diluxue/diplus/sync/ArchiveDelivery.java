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
    /** 规格价格仅传三项业务金额；库存、打印和导出次数不参与。 */
    private static final String SKU = "product_sku";
    /** 面辅料共用主表和编码空间。 */
    private static final String MATERIAL = "material_item", SPEC = "material_item_spec";
    /** 同一物料内允许同号异名，颜色身份仅由来源行号决定。 */
    private static final String COLOR = "material_item_color";
    /** 衣智分类树和物料类型须同时指向同一档案身份。 */
    private static final String CATEGORY_TYPE = "SELECT CASE WHEN c.treeid LIKE '101%' AND c.mate_type=1 THEN 1 "
            + "WHEN c.treeid LIKE '102%' AND c.mate_type IN (2,3) THEN 2 END FROM ba_mate_category c ";
    private static final Set<String> PRICES = Set.of("tag_price", "out_price", "cost_price");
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

    /** 流程：校验源端 -> 读取字段清单 -> 仅衣智读取方向需要 HTTP 客户端。 */
    ArchiveDelivery(String sourceDatabase, Connection source) throws IOException {
        database = ArchiveSyncJob.approved(sourceDatabase).system();
        this.source = source;
        catalog = new ArchiveCatalog();
        client = "cy".equals(database) ? HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build() : null;
    }

    /** 流程：按事务筛选 -> 排除接收方的本地补充 -> 按方向一次交付；无法确认时停在原事件。 */
    void apply(String eventKey, List<ArchiveRow> rows) throws Exception {
        // 只在事务全部收齐后检查回执与领域范围。
        List<ArchiveRow> selected = catalog.select(database, rows);
        if (selected.isEmpty()) {
            return;
        }
        try {
            // 回执阻断接收事务；对照表继续阻断日后在接收端的修改。
            List<ArchiveRow> local = new ArrayList<>();
            for (ArchiveRow row : selected) {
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

    /** 流程：识别主档和明细 -> 查本端接收登记及父档 -> 任一属于接收资料时不回传。 */
    private boolean owned(ArchiveRow row) throws SQLException {
        // 删除取原记录信息；变更前后禁止偷偷换主键。
        Map<String, Object> image = row.after().isEmpty() ? row.before() : row.after();
        String kind = switch (row.table()) {
            case "ba_customer", CUSTOMER -> CUSTOMER;
            case "ba_customer_address", ADDRESS -> ADDRESS;
            case BRAND -> BRAND;
            case "ba_sku", SKU -> SKU;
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
        if (SKU.equals(kind) && (!"UPDATE".equals(row.operation())
                || !positive(row.before().get("item_id")).equals(positive(row.after().get("item_id"))))) {
            throw new IllegalStateException("尚未核实的规格新增、删除或归属变化");
        }
        return !received(kind, key);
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
        for (ArchiveRow row : groupMaterials(rows)) {
            changes.add(change(row));
        }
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
        String kind = switch (row.table()) {
            case "ba_customer" -> CUSTOMER;
            case "ba_customer_address" -> ADDRESS;
            case "ba_sku" -> SKU;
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
        } else if (SKU.equals(kind)) {
            // 接收方锁定本地款号并核对规格归属。非价格变更不能丢弃后只交价格。
            if (!"UPDATE".equals(row.operation()) || !PRICES.containsAll(columns)
                    || !"0".equals(scalar(image.get("is_delete"))) || !"0".equals(scalar(image.get("price_state")))) {
                throw new IllegalStateException("请核对规格状态及价格以外的变更");
            }
            columns.add("item_id");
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
        try (PreparedStatement query = source.prepareStatement(sql)) {
            query.setString(1, value);
            try (ResultSet result = query.executeQuery()) {
                if (result.next()) {
                    String key = result.getString(1);
                    if (!result.next()) {
                        return positive(key);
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

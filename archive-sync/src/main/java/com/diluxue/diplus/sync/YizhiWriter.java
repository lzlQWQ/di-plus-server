package com.diluxue.diplus.sync;

import com.fasterxml.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.StringJoiner;

import static com.diluxue.diplus.sync.ArchiveCatalog.scalar;
import static com.diluxue.diplus.sync.ArchiveDelivery.positive;

/**
 * 将一次 DiPlus 提交写入衣智企业 171。目标主键、人员及引用只能从本地发号器和两端对照取得。
 * @author lzl
 * @since 2026/12/29
 */
final class YizhiWriter {
    private static final String CUSTOMER = "customer_archive", ADDRESS = "customer_address", BRAND = "customer_brand";
    private static final String MATERIAL = "material_item", SPEC = "material_item_spec", COLOR = "material_item_color";
    /** BaCustomerDAO.checkCanDeleteByIds 中的八类引用，另保护衣智独有联系人及开票、港口资料。 */
    private static final List<String> DEPENDENCIES = List.of("aps_order", "aps_mps", "ims_order", "ims_out",
            "ba_warehouse", "ims_advance_receive", "ba_pdf_color_compare", "ba_pdf_size_compare",
            "ba_customer_link", "ba_customer_delivery_address");
    private static final String RECEIPT = "source_system='DIPLUS' AND source_scope='di_plus' AND local_scope='171'";
    private static final Set<String> APPROVAL = Set.of("check_state", "check_by", "check_time",
            "finance_state", "finance_by", "finance_time", "finance_name");
    private static final Map<String, String> REFERENCES = Map.of(
            "salesman_user_id", "employee", "team_department_id", "department", "warehouse_id", "basic_warehouse",
            "country_id", "basic_country", "default_currency_id", "basic_currency", "voucher_subject_id", "finance_subject",
            "factory_id", "partner_archive", "parent_company_id", CUSTOMER, "check_by", "user", "finance_by", "user");
    private final ArchiveCatalog catalog;
    private final Connection source;

    YizhiWriter(ArchiveCatalog catalog, Connection source) {
        this.catalog = catalog;
        this.source = source;
    }

    /** 每次单独连接，提交结果不确定时从新连接读取回执，不在当前事务内猜测结果。 */
    void apply(String eventKey, List<ArchiveRow> rows) throws Exception {
        String operator = positive(ArchiveSyncJob.approved("cy").setting("OPERATOR_ID"));
        try (Connection target = ArchiveSyncJob.connection("cy")) {
            write(target, eventKey, rows, operator);
        } catch (SQLException failure) {
            try (Connection probe = ArchiveSyncJob.connection("cy")) {
                if (!confirmed(probe, eventKey)) {
                    throw failure;
                }
            }
        }
    }

    /** 唯一回执等待先到的同事件提交或回滚，所有业务检查和写入都在占用回执之后。 */
    void write(Connection target, String eventKey, List<ArchiveRow> rows, String operator) throws Exception {
        require(eventKey != null && !eventKey.isBlank() && eventKey.length() <= 255 && !rows.isEmpty(), "事件键或行缺失");
        // 对不存在的客户编码和业务引用也要持有范围锁，不能在核对后并发插入。
        target.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
        target.setAutoCommit(false);
        try {
            try {
                execute(target, "INSERT INTO archive_sync_receipt(source_system,source_scope,local_scope,event_key)"
                        + " VALUES ('DIPLUS','di_plus','171',?)", eventKey);
            } catch (SQLException conflict) {
                if (conflict.getErrorCode() != 1062) {
                    throw conflict;
                }
                target.rollback();
                require(confirmed(target, eventKey), "重复回执未确认");
                return;
            }
            // 操作账号不代替审核人，也不修改账号和授权。
            one(target, "SELECT id FROM sm_user WHERE tenant_id=171 AND id=? AND state=1 AND is_mobile=0 FOR SHARE", operator);
            List<ArchiveRow> removals = new ArrayList<>();
            Map<String, List<ArchiveRow>> brands = new LinkedHashMap<>();
            Set<String> addressOwners = new LinkedHashSet<>();
            Set<String> created = new LinkedHashSet<>();
            Map<String, JsonNode> specs = new LinkedHashMap<>();
            for (ArchiveRow row : rows) {
                // 先处理本事务中的明细删除，最后核对主档下是否还有未处理的地址。
                if ("product_sku".equals(row.table())) {
                    price(target, row, operator);
                } else if (MATERIAL.equals(row.table())) {
                    material(target, row, operator, specs);
                } else if (SPEC.equals(row.table())) {
                    specification(target, row, operator, specs);
                } else if (BRAND.equals(row.table())) {
                    Map<String, Object> image = row.after().isEmpty() ? row.before() : row.after();
                    brands.computeIfAbsent(positive(image.get("customer_id")), ignored -> new ArrayList<>()).add(row);
                } else if (CUSTOMER.equals(row.table()) && removing(row)) {
                    removals.add(row);
                } else {
                    change(target, row, operator, addressOwners, created);
                }
            }
            for (var entry : specs.entrySet()) {
                refreshSpecs(target, entry.getKey(), entry.getValue(), operator);
            }
            // 更换默认地址时两行可能先设后清，按整笔的最终状态判断。
            for (String owner : addressOwners) {
                optional(target, "SELECT id FROM ba_customer_address WHERE tenant_id=171 AND customer_id=?"
                        + " AND is_default=1 FOR UPDATE", owner);
            }
            for (var entry : brands.entrySet()) {
                brands(target, entry.getKey(), entry.getValue(), operator, created.contains(entry.getKey()));
            }
            for (ArchiveRow row : removals) {
                change(target, row, operator, addressOwners, created);
            }
            target.commit();
        } catch (Exception failure) {
            target.rollback();
            throw failure;
        }
    }

    private static boolean confirmed(Connection target, String eventKey) throws SQLException {
        try (PreparedStatement query = target.prepareStatement("SELECT 1 FROM archive_sync_receipt WHERE " + RECEIPT + " AND event_key=?")) {
            query.setString(1, eventKey);
            try (ResultSet result = query.executeQuery()) {
                return result.next();
            }
        }
    }

    private static boolean removing(ArchiveRow row) {
        return "DELETE".equals(row.operation()) || "1".equals(scalar(row.after().get("deleted")));
    }

    /** 前后值只比较实际变化列；状态和所属主档总是锁定核对。 */
    private void change(Connection target, ArchiveRow row, String operator, Set<String> addressOwners,
                        Set<String> created) throws Exception {
        boolean address = ADDRESS.equals(row.table());
        require(address || CUSTOMER.equals(row.table()), "未接入的写回对象");
        boolean create = "INSERT".equals(row.operation());
        boolean remove = removing(row);
        Map<String, Object> image = remove ? row.before() : row.after();
        require(!create || !remove, "已删存量须先核对历史对应");
        if (!row.after().isEmpty()) {
            flag(row.after(), "deleted");
        }
        if (create) {
            // 衣智这些列可空；快照缺列不能让数据库默认值代替来源资料。
            require(image.keySet().containsAll(address ? Set.of("address", "preferred") : Set.of("code", "name")),
                    "缺少建档必传字段");
        }
        String key = positive(image.get("id"));
        String table = address ? "ba_customer_address" : "ba_customer";
        String parent = null;
        if (address) {
            parent = local(target, CUSTOMER, positive(image.get("customer_id")));
            lockOwner(target, parent, operator, created.contains(positive(image.get("customer_id"))));
            addressOwners.add(parent);
        }
        if (!create) {
            require("0".equals(scalar(row.before().get("deleted"))), "不恢复或再次删除历史记录");
        }
        // 清单由作业包提供，日志列名不能直接拼入 SQL。
        Set<String> changed = new LinkedHashSet<>(image.keySet());
        if ("UPDATE".equals(row.operation())) {
            require(row.before().keySet().equals(row.after().keySet()), "客户前后列不完整");
            changed.removeIf(k -> Objects.equals(row.before().get(k), row.after().get(k)));
        }
        changed.removeAll(Set.of("id", "deleted", "customer_id", "salesman_department_id"));
        if (changed.isEmpty() && !remove && !create) {
            return;
        }
        if (!address) {
            if (!create && !remove) {
                approvalChange(row, changed);
            }
            changed.addAll(APPROVAL);
            changed.add("status");
        }
        String id = create ? null : local(target, row.table(), key);
        if (!create) {
            if (!address) {
                permission(target, id, operator, false);
                String factory = one(target, "SELECT IFNULL(is_factory_gen_customer,0) FROM ba_customer"
                        + " WHERE tenant_id=171 AND id=? AND (out_tenant_id IS NULL OR out_tenant_id=171) FOR UPDATE", id);
                require("0".equals(factory) || !remove && Collections.disjoint(changed, Set.of("code", "name",
                        "is_factory_gen_customer", "factory_id")), "加工厂生成客户不能删除、改名、改码或解绑");
            }
            Map<String, String> before = values(target, row.table(), row.before(), changed);
            if (address) {
                before.put("customer_id", parent);
            }
            verify(target, table, id, before);
        }
        if (remove) {
            if (!address) {
                require("0".equals(scalar(image.get("check_state"))) && "0".equals(scalar(image.get("finance_state"))),
                        "已审核客户不可直接删除");
                checkRemoval(target, id);
            }
            execute(target, "DELETE FROM " + table + " WHERE tenant_id=171 AND id=?" + (address ? " AND customer_id=?" : ""),
                    address ? new String[]{id, parent} : new String[]{id});
            return;
        }
        Map<String, String> values = values(target, row.table(), image, changed);
        if (address) {
            values.put("customer_id", parent);
        } else {
            uniqueCustomer(target, values, id);
        }
        if (create) {
            id = insert(target, table, values, operator, address);
            link(target, row.table(), key, id);
            if (!address) {
                created.add(key);
            }
        } else {
            update(target, table, id, values, operator, parent);
        }
        // MySQL 的小数缩位、时间精度和字符替换不能作为成功提交。
        verify(target, table, id, values);
    }

    /** 表和字段只取作业固定名称或随包清单，明细同时校验所属主档。 */
    private static void update(Connection target, String table, String id, Map<String, String> values,
                               String operator, String parent) throws SQLException {
        StringJoiner assignments = new StringJoiner(",");
        values.keySet().forEach(name -> assignments.add("`" + name + "`=?"));
        List<String> args = new ArrayList<>(values.values());
        Collections.addAll(args, operator, id);
        String condition = "";
        if (parent != null) {
            condition = "ba_customer_address".equals(table) ? " AND customer_id=?" : " AND mate_id=?";
            args.add(parent);
        }
        execute(target, "UPDATE " + table + " SET " + assignments + ",modify_user_id=?,modify_time=NOW()"
                + " WHERE tenant_id=171 AND id=?" + condition, args.toArray(String[]::new));
    }

    /** 面辅料在同一租户共用编码；身份按分类树和物料类型交叉检查，不能使用辅助工具标记。 */
    private void material(Connection target, ArchiveRow row, String operator, Map<String, JsonNode> specs) throws Exception {
        require(!removing(row), "物料删除须先核对库存、采购、用料和替代关系");
        Map<String, Object> image = row.after();
        String sourceId = positive(image.get("id"));
        boolean create = "INSERT".equals(row.operation());
        Set<String> changed = changed(row);
        boolean accessory = flag(image, "accessory_flag");
        require(!flag(image, "deleted") && image.get("category_id") != null, "物料缺少有效分类");
        if (!create) {
            require(!flag(row.before(), "deleted") && !changed.contains("accessory_flag"), "面料和辅料不能跨类型改档");
        }
        String id = create ? null : local(target, MATERIAL, sourceId);
        String oldCategory = create ? null : lockMaterial(target, id, operator);
        if (!create) {
            require(oldCategory.equals(reference(target, "material_category", positive(row.before().get("category_id")))),
                    "物料原分类不符");
        }
        String category = reference(target, "material_category", positive(image.get("category_id")));
        if (!category.equals(oldCategory)) {
            permission(target, category, operator, true);
        }
        String type = one(target, "SELECT CASE WHEN treeid LIKE '101%' AND mate_type=1 THEN 0"
                + " WHEN treeid LIKE '102%' AND mate_type IN (2,3) THEN 1 END FROM ba_mate_category"
                + " WHERE tenant_id=171 AND id=? FOR SHARE", category);
        require(type.equals(accessory ? "1" : "0"), "衣智分类与面辅料身份不一致");
        // 建档部门、迁移前原文留在 DiPlus；规格名称数组是同笔明细的有序汇总。
        boolean summary = changed.remove("specifications");
        boolean colorChange = changed.remove("colors");
        changed.removeAll(Set.of("accessory_flag", "department_id", "category_alias", "purchase_unit_text"));
        if (changed.contains("supplier_name") || changed.contains("supplier_id")) {
            changed.add("supplier_id");
            changed.remove("supplier_name");
        }
        boolean units = create || changed.contains("purchase_unit_id") || changed.contains("process_unit_id");
        if (units) {
            changed.add("purchase_unit_id");
            changed.add("process_unit_id");
        }
        if (create) {
            require(image.keySet().containsAll(Set.of("code", "name", "disabled_flag")), "物料缺少编码、名称或启停状态");
        }
        if (!changed.isEmpty()) {
            if (changed.contains("disabled_flag")) {
                changed.add("name");
            }
            changed.add("disabled_flag");
            String oldUnit = null;
            if (!create) {
                Map<String, String> before = materialValues(target, row.before(), changed, false);
                verify(target, "ba_mate", id, before);
                oldUnit = before.get("craft_unit");
            }
            Map<String, String> values = materialValues(target, image, changed, create);
            checkMaterial(target, id, values);
            if (create) {
                id = insert(target, "ba_mate", values, operator, false);
                link(target, MATERIAL, sourceId, id);
            } else {
                update(target, "ba_mate", id, values, operator, null);
            }
            if (units) {
                craftUnit(target, id, sourceId, operator, values.get("unit"), values.get("craft_unit"), oldUnit, image);
            }
            verify(target, "ba_mate", id, values);
        }
        if (colorChange) {
            colors(target, id, row.before().get("colors"), image.get("colors"), operator);
        }
        if (summary || create) {
            if (!create && !specs.containsKey(id)) {
                checkDefaultSpec(target, id);
            }
            String json = scalar(image.get("specifications"));
            JsonNode expected = json == null ? ArchiveDecoder.JSON.createArrayNode() : ArchiveDecoder.JSON.readTree(json);
            require(expected.isArray(), "物料规格清单不是数组");
            specs.put(id, expected);
        }
    }

    /** 颜色按物料独立维护，色号和色名都不是行标识。同一物料可有同号异名的多行。 */
    private static Map<String, JsonNode> colorRows(Object value) throws Exception {
        Map<String, JsonNode> rows = new LinkedHashMap<>();
        if (value == null) {
            return rows;
        }
        JsonNode array = value instanceof String text ? ArchiveDecoder.JSON.readTree(text) : ArchiveDecoder.JSON.valueToTree(value);
        require(array.isArray(), "物料颜色不是数组");
        for (JsonNode row : array) {
            require(row.path("id").isTextual() && row.path("code").isTextual() && row.path("name").isTextual()
                    && (row.has("sortOrder") ? row.size() == 4 && row.get("sortOrder").isIntegralNumber() : row.size() == 3),
                    "物料颜色缺少稳定编号、色号或色名，或含未识别字段");
            String code = row.get("code").textValue(), name = row.get("name").textValue();
            require((!code.isBlank() || !name.isBlank()) && code.length() <= 40 && name.length() <= 50,
                    "衣智颜色为空或超过色号、色名长度");
            require(rows.put(positive(row.get("id").textValue()), row) == null, "物料内颜色行编号重复");
        }
        return rows;
    }

    /** 仅处理来源物料下有对照的颜色。当地补录的行保留原位置，新行用衣智自增键。 */
    private void colors(Connection target, String mate, Object old, Object next, String operator) throws Exception {
        Map<String, JsonNode> before = colorRows(old), after = colorRows(next);
        if (before.isEmpty() && after.isEmpty()) {
            return;
        }
        require(optional(target, "SELECT 1 FROM sm_parameter_value WHERE tenant_id=171 AND"
                + " ((code='mateColorKey' AND NOT (value <=> '1')) OR (code='mateDefaultColor' AND NOT (value <=> '4')))"
                + " LIMIT 1 FOR SHARE") == null, "物料颜色查重或默认规则已变");
        one(target, "SELECT id FROM ba_mate WHERE tenant_id=171 AND id=? AND sync_mate_id IS NULL"
                + " AND COALESCE(is_gen_barcode,'0')='0' AND (EXISTS (SELECT 1 FROM ba_mate_colors c"
                + " WHERE c.tenant_id=171 AND c.mate_id=ba_mate.id) OR"
                + " LENGTH(CONCAT_WS('',color_code,color_name,color_names,color_codes))=0) FOR UPDATE", mate);
        Map<String, String> ids = new LinkedHashMap<>();
        List<Integer> slots = new ArrayList<>();
        int last = checkColors(target, mate, before, ids, slots);
        for (var entry : before.entrySet()) {
            String key = entry.getKey();
            JsonNode prior = entry.getValue(), replacement = after.get(key);
            String code = prior.get("code").textValue(), name = prior.get("name").textValue();
            if (replacement == null || !prior.get("code").equals(replacement.get("code"))
                    || !prior.get("name").equals(replacement.get("name"))) {
                unusedColor(target, mate, ids.get(key), code, name);
                if (replacement == null) {
                    // 价格、翻译、图片等衣智专有资料不能随源端删行丢失；删除后保留对照防止旧号重用。
                    execute(target, "DELETE FROM ba_mate_colors WHERE tenant_id=171 AND mate_id=? AND id=?"
                            + " AND state=1 AND default_color=0 AND is_common_color=0 AND price IS NULL"
                            + " AND begin_time IS NULL AND end_time IS NULL AND LENGTH(CONCAT_WS('',name_tw,name_en,name_vi,"
                            + "name_ja,color_code_ja,foreign_name,picture_url,source_id))=0", mate, ids.get(key));
                }
            }
        }
        Map<String, Integer> oldOrder = new LinkedHashMap<>();
        for (String key : ids.keySet()) {
            oldOrder.put(key, slots.get(oldOrder.size()));
        }
        int position = 0;
        for (var entry : after.entrySet()) {
            String key = entry.getKey();
            JsonNode row = entry.getValue(), previous = before.get(key);
            int order = position < slots.size() ? slots.get(position) : Math.incrementExact(last);
            last = Math.max(order, last);
            Map<String, String> fields = new LinkedHashMap<>();
            fields.put("order_id", Integer.toString(order));
            for (String column : List.of("code", "name")) {
                if (previous == null || !row.get(column).equals(previous.get(column))) {
                    fields.put("color_" + column, row.get(column).textValue());
                }
            }
            if (previous == null) {
                // DiPlus 以“所属物料:颜色行”保留接收身份，换物料也不能把原行冒充本地新增。
                require(optional(source, "SELECT 1 FROM archive_sync_link WHERE source_system='YIZHI' AND source_scope='171'"
                        + " AND local_scope='di_plus' AND kind='material_item_color' AND SUBSTRING_INDEX(local_key,':',-1)=?", key) == null,
                        "不能将已接收的物料颜色移入其他物料");
                fields.put("mate_id", mate);
                fields.put("state", "1");
                String id = insert(target, "ba_mate_colors", fields, operator, true);
                link(target, COLOR, key, id);
            } else if (fields.size() > 1 || oldOrder.get(key) != order) {
                update(target, "ba_mate_colors", ids.get(key), fields, operator, mate);
            }
            position++;
        }
        checkColors(target, mate, after, new LinkedHashMap<>(), new ArrayList<>());
        refreshColors(target, mate, operator);
    }

    /** 锁定目标所有颜色，以原顺序逐行验对照及内容，不从汇总字段拆分或猜测来源。 */
    private static int checkColors(Connection target, String mate, Map<String, JsonNode> expected,
                                   Map<String, String> ids, List<Integer> slots) throws SQLException {
        var order = expected.entrySet().iterator();
        int last = 0;
        try (PreparedStatement query = target.prepareStatement("SELECT c.id,c.color_code,c.color_name,c.order_id,l.source_key,c.state"
                + " FROM ba_mate_colors c LEFT JOIN archive_sync_link l ON " + RECEIPT
                + " AND l.kind='material_item_color' AND l.local_key=CAST(c.id AS CHAR CHARACTER SET utf8mb4)"
                + " COLLATE utf8mb4_0900_as_cs"
                + " WHERE c.tenant_id=171 AND c.mate_id=? ORDER BY c.order_id,c.id FOR UPDATE")) {
            query.setString(1, mate);
            try (ResultSet rows = query.executeQuery()) {
                while (rows.next()) {
                    int slot = rows.getInt(4);
                    require(!rows.wasNull(), "衣智颜色缺少序号");
                    last = Math.max(last, slot);
                    String key = rows.getString(5);
                    if (key == null) {
                        continue;
                    }
                    require(rows.getInt(6) == 1 && order.hasNext(), "衣智有已停用或额外的已关联物料颜色");
                    var entry = order.next();
                    require(key.equals(entry.getKey()) && entry.getValue().get("code").asText().equals(rows.getString(2))
                            && entry.getValue().get("name").asText().equals(rows.getString(3)), "物料颜色归属、顺序或原值不符");
                    ids.put(key, positive(rows.getString(1)));
                    slots.add(slot);
                }
            }
        }
        require(!order.hasNext(), "物料颜色对照缺失或不属于本物料");
        return last;
    }

    /** 原系统五类按色号、色名引用，另有条码和工序登记直接保存颜色主键。 */
    private static void unusedColor(Connection target, String mate, String id, String code, String name) throws SQLException {
        one(target, "SELECT id FROM ba_mate_colors WHERE tenant_id=171 AND mate_id=? AND id=?"
                + " AND COALESCE(is_gen_barcode,'0')='0' FOR UPDATE", mate, id);
        for (String table : List.of("wms_barcode", "ipt_wms_process_register")) {
            require(optional(target, "SELECT 1 FROM " + table + " WHERE tenant_id=171 AND mate_color_id=?"
                    + " LIMIT 1 FOR UPDATE", id) == null, "物料颜色已被引用：" + table);
        }
        for (String table : List.of("ba_item", "aps_order", "aps_mps", "wms_pur_list", "wms_in_list")) {
            boolean direct = table.startsWith("wms_");
            String owner = table.substring(table.indexOf('_') + 1) + "_id";
            String from = direct ? table + " c WHERE c.tenant_id=171 AND c.mate_id=?"
                    : table + "_mate m JOIN " + table + "_mate_color c ON c.tenant_id=m.tenant_id AND c.mate_id=m.id"
                    + " AND c." + owner + "=m." + owner + " WHERE m.tenant_id=171 AND m.mate_id=?";
            require(optional(target, "SELECT 1 FROM " + from + " AND COALESCE(c.color_code,'')=?"
                    + " AND COALESCE(c.color_name,'')=? LIMIT 1 FOR UPDATE", mate, code, name) == null,
                    "物料颜色已被引用：" + table);
        }
    }

    /** 与 BaMateDAO.updateSumFields 一致：两个 500 字字段仅供显示，所有原文均已按行回读核实。 */
    private static void refreshColors(Connection target, String mate, String operator) throws SQLException {
        require(optional(target, "SELECT 1 FROM ba_mate_colors a JOIN ba_mate_colors b ON b.tenant_id=a.tenant_id"
                + " AND b.mate_id=a.mate_id AND b.id>a.id WHERE a.tenant_id=171 AND a.mate_id=?"
                + " AND REPLACE(TRIM(IFNULL(a.color_code,'')),CHAR(9),'')=REPLACE(TRIM(IFNULL(b.color_code,'')),CHAR(9),'')"
                + " AND REPLACE(TRIM(IFNULL(a.color_name,'')),CHAR(9),'')=REPLACE(TRIM(IFNULL(b.color_name,'')),CHAR(9),'')"
                + " LIMIT 1 FOR UPDATE", mate) == null, "同物料色号和色名同时重复");
        Map<String, String> summary = new LinkedHashMap<>();
        try (PreparedStatement query = target.prepareStatement("SELECT LEFT(GROUP_CONCAT(DISTINCT color_code),500),"
                + "LEFT(GROUP_CONCAT(DISTINCT color_name),500) FROM ba_mate_colors WHERE tenant_id=171 AND mate_id=?")) {
            query.setString(1, mate);
            try (ResultSet row = query.executeQuery()) {
                require(row.next() && query.getWarnings() == null, "颜色汇总未完整生成");
                summary.put("color_codes", row.getString(1));
                summary.put("color_names", row.getString(2));
            }
        }
        try (PreparedStatement query = target.prepareStatement("SELECT color_code,color_name FROM ba_mate_colors"
                + " WHERE tenant_id=171 AND mate_id=? AND state=1 ORDER BY order_id,id LIMIT 1 FOR UPDATE")) {
            query.setString(1, mate);
            try (ResultSet row = query.executeQuery()) {
                boolean active = row.next();
                summary.put("color_code", active ? row.getString(1) : null);
                summary.put("color_name", active ? row.getString(2) : null);
            }
        }
        update(target, "ba_mate", mate, summary, operator, null);
        verify(target, "ba_mate", mate, summary);
    }

    /** 先锁定目标物料和分类授权，再核实外部下发、审核状态及规格归属。 */
    private static String lockMaterial(Connection target, String id, String operator) throws SQLException {
        String category = one(target, "SELECT category_id FROM ba_mate WHERE tenant_id=171 AND id=?"
                + " AND check_state=0 AND (out_tenant_id IS NULL OR out_tenant_id=171) FOR UPDATE", id);
        permission(target, category, operator, true);
        return category;
    }

    private static Set<String> changed(ArchiveRow row) {
        Map<String, Object> image = row.after().isEmpty() ? row.before() : row.after();
        Set<String> fields = new LinkedHashSet<>(image.keySet());
        if ("UPDATE".equals(row.operation())) {
            require(row.before().keySet().equals(row.after().keySet()) && Objects.equals(row.before().get("id"), image.get("id")),
                    "物料行主键变化或缺少前后列");
            fields.removeIf(k -> Objects.equals(row.before().get(k), image.get(k)));
        }
        fields.removeAll(Set.of("id", "deleted"));
        return fields;
    }

    /** 只换号实际变动的关联，不从名称补造供应商或单位。 */
    private Map<String, String> materialValues(Connection target, Map<String, Object> image, Set<String> fields,
                                                boolean create) throws SQLException {
        Map<String, String> pairs = catalog.fields(MATERIAL);
        Map<String, String> result = new LinkedHashMap<>();
        for (String field : fields) {
            require(image.containsKey(field), "缺少物料字段：" + field);
            String value = scalar(image.get(field));
            String column = pairs.get(field);
            if (column == null) {
                require(create && (value == null || ("[]".equals(value)
                        && Set.of("image_ids", "attachment_ids").contains(field))), "物料字段待核实：" + field);
                continue;
            }
            switch (field) {
                case "code", "name" -> require(value != null && !value.isBlank(), "物料编码或名称为空");
                case "disabled_flag" -> value = flag(image, field) ? "0" : "1";
                case "category_id" -> value = reference(target, "material_category", positive(value));
                case "purchase_unit_id", "process_unit_id" -> {
                    String key = reference(target, "product_unit", positive(value));
                    value = one(target, "SELECT dict_display FROM ba_dict_value WHERE tenant_id=171"
                            + " AND dict_code='mateUnit' AND enabled=1 AND id=? FOR SHARE", key);
                    require(!value.isBlank() && key.equals(one(target, "SELECT id FROM ba_dict_value WHERE tenant_id=171"
                            + " AND dict_code='mateUnit' AND enabled=1 AND dict_display=? FOR SHARE", value)),
                            "物料单位名称不能唯一还原");
                }
                case "supplier_id" -> {
                    String label = scalar(image.get("supplier_name"));
                    if (value == null) {
                        require(label == null || label.isEmpty(), "手填供应商不能猜测对应关系");
                    } else {
                        one(source, "SELECT id FROM partner_archive WHERE id=? AND archive_type=1 AND deleted=0", positive(value));
                        value = reference(target, "partner_archive", value);
                        String name = one(target, "SELECT name FROM ba_provider WHERE tenant_id=171 AND id=? AND state=1 FOR SHARE", value);
                        require(label == null || label.isEmpty() || label.equals(name), "来源供应商名称与对照不符");
                    }
                }
                case "voucher_subject_id" -> {
                    if (value != null) {
                        value = resolve(target, field, value);
                    }
                }
                case "bind_item_id", "clothing_category_id" -> {
                    if (value != null) {
                        boolean item = "bind_item_id".equals(field);
                        value = reference(target, item ? "product_item" : "product_category", value);
                        one(target, "SELECT id FROM " + (item ? "ba_item" : "ba_item_catgory")
                                + " WHERE tenant_id=171 AND id=? FOR SHARE", value);
                    }
                }
                default -> { /* 其余字段按已核实清单原值写入，写后逐列验证。 */ }
            }
            result.put(column, value);
        }
        return result;
    }

    /** 衣智 171 当前启用有效物料同名检查；编码查重与 DAO 使用同一规范化表达式。 */
    private static void checkMaterial(Connection target, String id, Map<String, String> values) throws SQLException {
        String other = id == null ? "" : " AND id<>?";
        for (String field : List.of("code", "name", "bind_item_id")) {
            String value = values.get(field);
            if (value == null || "name".equals(field) && !"1".equals(values.get("state"))) {
                continue;
            }
            String condition = switch (field) {
                case "code" -> "REPLACE(TRIM(code),CHAR(9),'')=REPLACE(TRIM(?),CHAR(9),'')";
                case "name" -> "state=1 AND name=? AND EXISTS(SELECT 1 FROM sm_parameter_value WHERE tenant_id=171"
                        + " AND module_code='pmPlan' AND code='wmsOrderNameRepetition' AND value='1')";
                default -> "bind_item_id=?";
            };
            require(optional(target, "SELECT 1 FROM ba_mate WHERE tenant_id=171 AND " + condition + other + " LIMIT 1 FOR UPDATE",
                    id == null ? new String[]{value} : new String[]{value, id}) == null, "物料编码、名称或绑定款号重复：" + field);
        }
        if (id != null && values.containsKey("weight")) {
            one(target, "SELECT id FROM ba_mate WHERE tenant_id=171 AND id=?"
                    + " AND COALESCE(weight_unit,'') IN ('','g/㎡','g/m²','克/平方米') FOR UPDATE", id);
        }
        if (id != null && values.containsKey("unit")) {
            for (String table : List.of("wms_pur_list", "wms_in_list")) {
                require(optional(target, "SELECT 1 FROM " + table
                        + " WHERE tenant_id=171 AND mate_id=? LIMIT 1 FOR UPDATE", id) == null, "有采购或入库引用，不能改单位");
            }
        }
    }

    /** 同单位固定一比一；异单位须已有对照且换算率、方向与两边一致，不使用后续事务的陌生换算规则。 */
    private void craftUnit(Connection target, String id, String sourceId, String operator, String purchase,
                           String process, String oldUnit, Map<String, Object> image) throws SQLException {
        Map<String, String> unit = new LinkedHashMap<>();
        unit.put("unit", process);
        unit.put("mode", "1");
        unit.put("rate", "1");
        String purchaseId = positive(image.get("purchase_unit_id")), processId = positive(image.get("process_unit_id"));
        if (!purchaseId.equals(processId)) {
            String rule = one(source, "SELECT id FROM material_conversion WHERE deleted=0 AND disabled_flag=0 AND by_weight=0"
                    + " AND purchase_unit_id=? AND process_unit_id=?", purchaseId, processId);
            String mapped = reference(target, "material_conversion", rule);
            try (PreparedStatement query = target.prepareStatement("SELECT mode,rate FROM ba_unit_conver WHERE tenant_id=171"
                    + " AND id=? AND mate_unit=? AND craft_unit=? AND rate>0 AND mode IN (0,1)"
                    + " AND COALESCE(formula,'')='' AND cloth_weight IS NULL FOR SHARE")) {
                bind(query, mapped, purchase, process);
                try (ResultSet row = query.executeQuery()) {
                    require(row.next(), "采购和工艺单位之间缺少可精确表达的换算关系");
                    unit.put("mode", row.getString(1));
                    unit.put("rate", row.getString(2));
                }
            }
            one(source, "SELECT id FROM material_conversion WHERE deleted=0 AND disabled_flag=0 AND id=?"
                    + " AND purchase_unit_id=? AND process_unit_id=? AND by_weight=0 AND IF(?=1,"
                    + " purchase_qty*CAST(? AS DECIMAL(12,6))=process_qty,process_qty*CAST(? AS DECIMAL(12,6))=purchase_qty)",
                    rule, purchaseId, processId, unit.get("mode"), unit.get("rate"), unit.get("rate"));
        }
        String detail;
        if (oldUnit == null) {
            unit.put("mate_id", id);
            unit.put("order_id", "1");
            unit.put("is_default", "1");
            unit.put("state", "1");
            detail = insert(target, "ba_mate_units", unit, operator, true);
            link(target, "material_item_craft_unit", sourceId, detail);
        } else {
            detail = local(target, "material_item_craft_unit", sourceId);
            one(target, "SELECT u.id FROM ba_mate_units u JOIN ba_mate m ON m.tenant_id=u.tenant_id"
                    + " AND m.id=u.mate_id AND m.craft_unit_id=u.id WHERE u.tenant_id=171 AND u.mate_id=?"
                    + " AND u.id=? AND u.state=1 AND u.is_default=1 AND COALESCE(u.formula,'')=''"
                    + " AND u.unit=? AND u.mode=m.mode AND u.rate=m.unit_rate AND COALESCE(m.formula,'')=''"
                    + " AND u.cloth_weight IS NULL AND u.paper_pot IS NULL AND u.space_diff IS NULL FOR UPDATE", id, detail, oldUnit);
            require(optional(target, "SELECT 1 FROM ba_mate_units WHERE tenant_id=171 AND mate_id=? AND id<>?"
                    + " AND (is_default=1 OR unit IN (?,?)) LIMIT 1 FOR UPDATE", id, detail, purchase, process) == null,
                    "默认单位与既有辅助单位冲突");
            update(target, "ba_mate_units", detail, unit, operator, id);
        }
        verify(target, "ba_mate_units", detail, unit);
        Map<String, String> defaults = Map.of("craft_unit_id", detail, "mode", unit.get("mode"), "unit_rate", unit.get("rate"));
        update(target, "ba_mate", id, defaults, operator, null);
        verify(target, "ba_mate", id, defaults);
    }

    /** 规格使用衣智真实自增键，任何改变或删除都要同时匹配所属物料、租户及已登记的明细。 */
    private void specification(Connection target, ArchiveRow row, String operator, Map<String, JsonNode> specs) throws SQLException {
        boolean create = "INSERT".equals(row.operation()), remove = removing(row);
        require(!create || !remove, "已删除规格须先核对历史对应");
        Map<String, Object> image = remove ? row.before() : row.after();
        String key = positive(image.get("id"));
        String owner = local(target, MATERIAL, positive(image.get("item_id")));
        String category = lockMaterial(target, owner, operator);
        one(target, "SELECT id FROM ba_mate_category WHERE tenant_id=171 AND id=? AND"
                + " ((treeid LIKE '101%' AND mate_type=1) OR (treeid LIKE '102%' AND mate_type IN (2,3))) FOR SHARE", category);
        Set<String> changes = changed(row);
        require(create || !changes.contains("item_id") && !flag(row.before(), "deleted"), "物料规格归属变更或非法恢复");
        changes.remove("item_id");
        // 衣智规格没有说明列，不把说明写入规格名称或区间文字。
        changes.remove("remark");
        if (changes.isEmpty() && !remove && !create) {
            return;
        }
        if (create) {
            require(image.keySet().containsAll(Set.of("name", "sort_order", "default_spec")), "缺少规格名称、顺序或默认标记");
        }
        boolean refresh = create || remove || !Collections.disjoint(changes, Set.of("name", "code", "default_spec", "sort_order"));
        if (refresh && !specs.containsKey(owner)) {
            checkDefaultSpec(target, owner);
        }
        String id = create ? null : local(target, SPEC, key);
        if (!create) {
            Map<String, String> previous = specValues(row.before(), changes);
            previous.put("mate_id", owner);
            previous.put("state", "1");
            verify(target, "ba_mate_models", id, previous);
            if (remove || changes.contains("name") || changes.contains("code")) {
                one(target, "SELECT id FROM ba_mate_models WHERE tenant_id=171 AND id=? AND mate_id=?"
                        + " AND is_gen_barcode='0' AND COALESCE(new_model,'')='' AND COALESCE(all_model,'')=''"
                        + " AND COALESCE(`start`,'')='' AND COALESCE(`end`,'')='' FOR UPDATE", id, owner);
                for (String table : List.of("ba_item_mate", "aps_order_mate", "aps_mps_mate", "wms_pur_list")) {
                    require(optional(target, "SELECT 1 FROM " + table
                            + " WHERE tenant_id=171 AND mate_id=? AND model=? LIMIT 1 FOR UPDATE",
                            owner, scalar(row.before().get("name"))) == null, "规格已被引用：" + table);
                }
            }
        }
        if (remove) {
            execute(target, "DELETE FROM ba_mate_models WHERE tenant_id=171 AND id=? AND mate_id=?", id, owner);
        } else {
            Map<String, String> fields = specValues(image, changes);
            for (String keyField : List.of("model", "models_code")) {
                String input = fields.get(keyField);
                if (input != null && !input.isEmpty()) {
                    String match = "model".equals(keyField)
                            ? "REPLACE(TRIM(model),CHAR(9),'')=REPLACE(TRIM(?),CHAR(9),'')" : "models_code=?";
                    require(optional(target, "SELECT 1 FROM ba_mate_models WHERE tenant_id=171 AND mate_id=? AND "
                            + match + (create ? "" : " AND id<>?") + " LIMIT 1 FOR UPDATE",
                            create ? new String[]{owner, input} : new String[]{owner, input, id}) == null, "同物料规格名称或编码重复");
                }
            }
            if (create) {
                fields.put("mate_id", owner);
                fields.put("state", "1");
                id = insert(target, "ba_mate_models", fields, operator, true);
                link(target, SPEC, key, id);
            } else {
                update(target, "ba_mate_models", id, fields, operator, owner);
            }
            verify(target, "ba_mate_models", id, fields);
        }
        if (refresh) {
            specs.putIfAbsent(owner, null);
        }
    }

    private Map<String, String> specValues(Map<String, Object> image, Set<String> fields) {
        Map<String, String> result = new LinkedHashMap<>();
        Map<String, String> pairs = catalog.fields(SPEC);
        for (String field : fields) {
            String value = scalar(image.get(field));
            require(pairs.containsKey(field), "规格字段缺少对照：" + field);
            if ("name".equals(field)) {
                require(value != null && !value.isBlank(), "规格名称为空");
            } else if ("default_spec".equals(field)) {
                flag(image, field);
            }
            result.put(pairs.get(field), value);
        }
        return result;
    }

    /** 按本事务的目标明细计算原系统汇总列；不能截断编码或将另一套系统的幅宽覆盖为默认规格。 */
    private static void refreshSpecs(Connection target, String id, JsonNode expected, String operator) throws SQLException {
        Set<String> codes = new LinkedHashSet<>();
        List<String> names = new ArrayList<>();
        String defaultName = null;
        try (PreparedStatement query = target.prepareStatement("SELECT model,models_code,default_model,state"
                + " FROM ba_mate_models WHERE tenant_id=171 AND mate_id=? ORDER BY order_id,id FOR UPDATE")) {
            query.setString(1, id);
            try (ResultSet rows = query.executeQuery()) {
                while (rows.next()) {
                    String code = rows.getString(2);
                    if (code != null) {
                        require(!code.contains(","), "规格编码含分隔符");
                        codes.add(code);
                    }
                    if (rows.getInt(4) == 1) {
                        names.add(rows.getString(1));
                        if (rows.getInt(3) == 1) {
                            require(defaultName == null, "默认规格冲突");
                            defaultName = rows.getString(1);
                        }
                    }
                }
            }
        }
        if (expected != null) {
            require(ArchiveDecoder.JSON.valueToTree(names).equals(expected), "主档与明细规格顺序不一致");
        }
        Map<String, String> summary = new LinkedHashMap<>();
        summary.put("models_codes", codes.isEmpty() ? null : String.join(",", codes));
        summary.put("model_count", Integer.toString(names.size()));
        summary.put("model", defaultName);
        update(target, "ba_mate", id, summary, operator, null);
        verify(target, "ba_mate", id, summary);
    }

    /** 历史物料也可能手工保存幅宽。只有旧值可以由默认规格解释，才允许随明细刷新。 */
    private static void checkDefaultSpec(Connection target, String owner) throws SQLException {
        String current = optional(target, "SELECT model FROM ba_mate WHERE tenant_id=171 AND id=? FOR UPDATE", owner);
        if (current != null && !current.isEmpty()) {
            require(current.equals(one(target, "SELECT model FROM ba_mate_models WHERE tenant_id=171 AND mate_id=?"
                    + " AND default_model=1 AND state=1 FOR UPDATE", owner)), "物料原幅宽与默认规格不一致");
        }
    }

    /** 原系统授权为个人与角色的并集。只配可查看、或操作清单不含本客户时拒绝；不补任何授权。 */
    private static void permission(Connection target, String object, String operator, boolean material) throws SQLException {
        boolean limited = false, permitted = false;
        String direct = material ? "SELECT catgory_id,operable FROM sm_user_mate_catgory"
                : "SELECT customer_id,operable FROM sm_user_customer";
        String kind = material ? "mateCategory" : "customer";
        for (String sql : List.of(direct + " WHERE tenant_id=171 AND user_id=?"
                        + " AND (queryable=1 OR operable=1) FOR SHARE",
                "SELECT v.data_id,v.operable FROM sm_role_user u JOIN sm_role r ON r.id=u.role_id AND r.tenant_id=171"
                        + " JOIN sm_role_data d ON d.role_id=r.id AND d.data_code='" + kind + "'"
                        + " JOIN sm_role_data_value v ON v.role_data_id=d.id"
                        + " WHERE u.user_id=? AND (v.queryable=1 OR v.operable=1) FOR SHARE")) {
            try (PreparedStatement query = target.prepareStatement(sql)) {
                query.setString(1, operator);
                try (ResultSet rows = query.executeQuery()) {
                    while (rows.next()) {
                        limited = true;
                        permitted |= rows.getBoolean(2) && object.equals(rows.getString(1));
                    }
                }
            }
        }
        require(!limited || permitted, material ? "衣智账号无此物料分类权限" : "衣智账号无此客户操作权限");
    }

    /** 子表也要锁定原客户并核对审核状态，防止仅修改地址或品牌绕开主档保护。 */
    private static void lockOwner(Connection target, String id, String operator, boolean creating) throws SQLException {
        if (creating) {
            return;
        }
        permission(target, id, operator, false);
        one(target, "SELECT id FROM ba_customer WHERE tenant_id=171 AND id=? AND check_state=0 AND finance_state=0"
                + " AND (out_tenant_id IS NULL OR out_tenant_id=171) FOR UPDATE", id);
    }

    /** 审核资料只能随对应的审核或撤审流转。已审状态允许单独启停。 */
    private static void approvalChange(ArchiveRow row, Set<String> changed) {
        boolean check = changed.contains("check_state"), finance = changed.contains("finance_state");
        require(check || Collections.disjoint(changed, Set.of("check_by", "check_time")), "业务审核人或时间被单独修改");
        require(finance || Collections.disjoint(changed, Set.of("finance_by", "finance_name", "finance_time")),
                "财审人或时间被单独修改");
        require(!(check && finance), "业务审核和财审须按原顺序流转");
        if (check || finance || flag(row.before(), "check_state")) {
            require(changed.stream().allMatch(k -> APPROVAL.contains(k) || "status".equals(k)), "已审核客户必须先撤审再修改");
        }
    }

    /** 仅用衣智规范化表达式查重，落库仍使用原始编码；按各语种名称分别核对。 */
    private static void uniqueCustomer(Connection target, Map<String, String> values, String id) throws SQLException {
        for (String field : List.of("code", "name", "name_en", "name_tw", "name_ja", "name_vi")) {
            String value = values.get(field);
            if (value == null || value.isBlank()) {
                continue;
            }
            String compare = "code".equals(field)
                    ? "REPLACE(TRIM(code),CHAR(9),'')=REPLACE(TRIM(?),CHAR(9),'')" : field + "=?";
            String sql = "SELECT 1 FROM ba_customer WHERE tenant_id=171 AND " + compare
                    + (id == null ? "" : " AND id<>?") + " LIMIT 1 FOR UPDATE";
            require(optional(target, sql, id == null ? new String[]{value} : new String[]{value, id}) == null,
                    "客户编码或名称重复：" + field);
        }
    }

    /** 锁定全部引用范围。衣智专有资料或无来源证明的从表记录阻止删除，不能按客户号批量清空。 */
    private static void checkRemoval(Connection target, String customer) throws SQLException {
        for (String table : DEPENDENCIES) {
            require(optional(target, "SELECT 1 FROM " + table
                    + " WHERE tenant_id=171 AND customer_id=? LIMIT 1 FOR UPDATE", customer) == null,
                    "不能删除客户，仍有引用或本地资料：" + table);
        }
        require(optional(target, "SELECT 1 FROM ba_customer WHERE tenant_id=171 AND id=? AND ("
                + "CHAR_LENGTH(CONCAT_WS('',link_name1,link_tel1,link_name2,link_tel2,link_name3,link_tel3,link_name4,link_tel4,"
                + "brand_ids,brands,picture_url,picture_url2))>0 OR depot_id IS NOT NULL) FOR UPDATE", customer) == null,
                "客户仍有本地联系人、所属公司、图片或品牌资料");
        for (String table : List.of("ba_customer_address", "ba_customer_ml_set", "ba_customer_picture")) {
            String kind = "ba_customer_address".equals(table) ? ADDRESS : table;
            List<String> ids = new ArrayList<>();
            try (PreparedStatement query = target.prepareStatement("SELECT id FROM " + table
                    + " WHERE tenant_id=171 AND customer_id=? FOR UPDATE")) {
                query.setString(1, customer);
                try (ResultSet rows = query.executeQuery()) {
                    while (rows.next()) {
                        ids.add(positive(rows.getString(1)));
                    }
                }
            }
            for (String id : ids) {
                one(target, "SELECT source_key FROM archive_sync_link WHERE " + RECEIPT
                        + " AND kind=? AND local_key=? FOR UPDATE", kind, id);
                execute(target, "DELETE FROM " + table + " WHERE tenant_id=171 AND customer_id=? AND id=?", customer, id);
            }
        }
    }

    private static void link(Connection target, String kind, String key, String id) throws SQLException {
        execute(target, "INSERT INTO archive_sync_link(id,source_system,source_scope,local_scope,kind,source_key,local_key)"
                + " VALUES(UUID_SHORT(),'DIPLUS','di_plus','171',?,?,?)", kind, key, id);
    }

    /** 只用本次提交的前后行和衣智锁定的原顺序重排；不查询 DiPlus 后续事务中的品牌关系。 */
    private void brands(Connection target, String owner, List<ArchiveRow> changes, String operator,
                        boolean creating) throws SQLException {
        String id = local(target, CUSTOMER, owner);
        lockOwner(target, id, operator, creating);
        List<String> original;
        List<String> labels;
        try (PreparedStatement query = target.prepareStatement(
                "SELECT brand_ids,brands FROM ba_customer WHERE tenant_id=171 AND id=? FOR UPDATE")) {
            query.setString(1, id);
            try (ResultSet row = query.executeQuery()) {
                require(row.next(), "品牌所属客户不存在");
                original = split(row.getString(1));
                labels = split(row.getString(2));
            }
        }
        require(original.size() == labels.size() && Set.copyOf(original).size() == original.size(), "客户品牌与名称不能逐项对应");
        // 未登记的衣智本地品牌不占用 DiPlus 位置，写回时保留名称和相对位置。
        Map<String, String> names = new LinkedHashMap<>();
        List<String> slots = new ArrayList<>();
        for (int index = 0; index < original.size(); index++) {
            String brand = positive(original.get(index));
            names.put(brand, labels.get(index));
            if (optional(target, "SELECT source_key FROM archive_sync_link WHERE " + RECEIPT
                    + " AND kind='customer_brand' AND local_key=? FOR UPDATE", id + ":" + brand) != null) {
                slots.add(brand);
            }
        }
        Set<String> managed = new LinkedHashSet<>(slots);
        Map<String, ArchiveRow> finalChanges = new LinkedHashMap<>();
        for (ArchiveRow change : changes) {
            Map<String, Object> image = change.after().isEmpty() ? change.before() : change.after();
            String key = positive(image.get("id"));
            if (!change.before().isEmpty()) {
                require(owner.equals(positive(change.before().get("customer_id")))
                        && key.equals(positive(change.before().get("id")))
                        && positive(image.get("brand_id")).equals(positive(change.before().get("brand_id"))),
                        "品牌关联换主键或换归属");
            }
            ArchiveRow previous = finalChanges.get(key);
            if (previous != null) {
                require(previous.after().equals(change.before()) && !change.after().isEmpty(), "同一品牌的变更行不连续");
                change = new ArchiveRow(BRAND, previous.operation(), previous.before(), change.after());
            }
            finalChanges.put(key, change);
        }
        // 每个位置从 1 起。先移除所有变化前的位置，再填入最终位置，支持两个品牌互换顺序。
        Map<Integer, String> positions = new LinkedHashMap<>();
        for (ArchiveRow change : finalChanges.values()) {
            Map<String, Object> image = change.after().isEmpty() ? change.before() : change.after();
            String key = positive(image.get("id"));
            String brand = reference(target, "product_brand", positive(image.get("brand_id")));
            String pair = id + ":" + brand;
            boolean existed = !change.before().isEmpty() && !flag(change.before(), "deleted");
            boolean active = !change.after().isEmpty() && !flag(change.after(), "deleted");
            require(!names.containsKey(brand) || managed.contains(brand), "不能覆盖衣智本地品牌");
            if ("INSERT".equals(change.operation())) {
                link(target, BRAND, key, pair);
            } else {
                require(pair.equals(one(target, "SELECT local_key FROM archive_sync_link WHERE " + RECEIPT
                        + " AND kind='customer_brand' AND source_key=? FOR UPDATE", key)), "品牌关联对照不符");
            }
            require(managed.contains(brand) == existed, "品牌关系前态不符");
            if (existed) {
                int old = Integer.parseInt(positive(change.before().get("sort_order"))) - 1;
                require(old < slots.size() && brand.equals(slots.set(old, null)), "品牌原顺序不符");
            }
            if (active) {
                String name = one(target, "SELECT name FROM ba_brand WHERE tenant_id=171 AND id=? FOR SHARE", brand);
                require(!name.isBlank() && !name.contains(","), "品牌名称无法无损保存");
                names.put(brand, name);
                int index = Integer.parseInt(positive(image.get("sort_order"))) - 1;
                require(positions.put(index, brand) == null, "客户品牌位置重复");
            }
        }
        int size = slots.size() - Collections.frequency(slots, null) + positions.size();
        while (slots.size() < size) {
            slots.add(null);
        }
        for (var entry : positions.entrySet()) {
            require(entry.getKey() < size && slots.set(entry.getKey(), entry.getValue()) == null, "品牌目标位置冲突");
        }
        List<String> updated = slots.subList(0, size);
        require(!updated.contains(null) && Set.copyOf(updated).size() == size, "客户品牌顺序不连续或重复");
        List<String> merged = new ArrayList<>();
        int index = 0;
        for (String old : original) {
            if (!managed.contains(old)) {
                merged.add(old);
            } else if (index < size) {
                merged.add(updated.get(index++));
            }
        }
        merged.addAll(updated.subList(index, size));
        Map<String, String> result = Map.of("brand_ids", String.join(",", merged),
                "brands", String.join(",", merged.stream().map(names::get).toList()));
        execute(target, "UPDATE ba_customer SET brand_ids=?,brands=?,modify_user_id=?,modify_time=NOW()"
                + " WHERE tenant_id=171 AND id=?", result.get("brand_ids"), result.get("brands"), operator, id);
        verify(target, "ba_customer", id, result);
    }

    private static List<String> split(String text) {
        return text == null || text.isEmpty() ? List.of() : List.of(text.split(",", -1));
    }

    /** 客户、物料主档按原系统共享序列发号，明细只读取本次插入的自增键。 */
    private static String insert(Connection target, String table, Map<String, String> values, String operator,
                                 boolean generated) throws SQLException {
        List<String> args = new ArrayList<>(values.values());
        boolean modifyOnly = Set.of("ba_mate_models", "ba_mate_units", "ba_mate_colors").contains(table);
        args.add(operator);
        if (!modifyOnly) {
            args.add(operator);
        }
        String id = null;
        if (!generated) {
            id = positive(one(target, "ba_mate".equals(table) ? "SELECT nextval('ba_mate')" : "SELECT nextval('ba_customer')"));
            args.add(id);
        }
        String sql = "INSERT INTO " + table + " (`" + String.join("`,`", values.keySet())
                + "`,tenant_id," + (modifyOnly ? "modify_user_id,modify_time" : "create_user_id,modify_user_id,create_time,modify_time")
                + (generated ? "" : ",id")
                + ") VALUES (" + String.join(",", Collections.nCopies(values.size(), "?"))
                + (modifyOnly ? ",171,?,NOW()" : ",171,?,?,NOW(),NOW()") + (generated ? "" : ",?") + ")";
        try (PreparedStatement statement = target.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(statement, args.toArray(String[]::new));
            require(statement.executeUpdate() == 1 && statement.getWarnings() == null, "新增档案未完整写入");
            if (generated) {
                try (ResultSet result = statement.getGeneratedKeys()) {
                    require(result.next(), "衣智明细未返回主键");
                    id = positive(result.getString(1));
                }
            }
            return id;
        }
    }

    /** 引用按建档端回查，不能用相同数字或名称猜测对应。 */
    private static String local(Connection target, String kind, String key) throws SQLException {
        return positive(one(target, "SELECT local_key FROM archive_sync_link WHERE " + RECEIPT
                + " AND kind=? AND source_key=? FOR UPDATE", kind, key));
    }

    private String reference(Connection target, String kind, String key) throws SQLException {
        String original = optional(source, "SELECT source_key FROM archive_sync_link WHERE source_system='YIZHI'"
                + " AND source_scope='171' AND local_scope='di_plus' AND kind=? AND local_key=?", kind, positive(key));
        return original == null ? local(target, kind, key) : positive(original);
    }

    /** 人员、企业和审核状态必须使用目标端真实记录；引用不到或一对多时不落库。 */
    private String resolve(Connection target, String field, String key) throws SQLException {
        String kind = REFERENCES.get(field);
        if ("factory_id".equals(field)) {
            one(source, "SELECT id FROM partner_archive WHERE id=? AND archive_type=2 AND deleted=0", positive(key));
        }
        String id = reference(target, kind, key);
        String query = switch (kind) {
            case CUSTOMER -> "SELECT name FROM ba_customer WHERE tenant_id=171 AND is_parent_company=1 AND id=?";
            case "employee" -> "SELECT id FROM ba_employee WHERE tenant_id=171 AND id=?";
            case "department" -> "SELECT id FROM ba_depot WHERE tenant_id=171 AND is_outer=0 AND id=?";
            case "basic_warehouse" -> "SELECT id FROM ba_warehouse WHERE tenant_id=171 AND id=?";
            case "basic_country" -> "SELECT id FROM ba_country WHERE tenant_id=171 AND id=?";
            case "basic_currency" -> "SELECT id FROM ba_currency WHERE tenant_id=171 AND id=?";
            case "finance_subject" -> "SELECT id FROM ba_voucher_subject WHERE tenant_id=171 AND id=?";
            case "partner_archive" -> "SELECT id FROM ba_depot WHERE tenant_id=171 AND is_outer=1 AND id=?";
            case "user" -> "SELECT name FROM sm_user WHERE tenant_id=171 AND is_mobile=0 AND id=?";
            default -> throw new IllegalStateException("未识别的引用：" + field);
        };
        String result = one(target, query + " FOR SHARE", id);
        if ("finance_by".equals(field)) {
            require(!result.isBlank() && id.equals(one(target,
                    "SELECT id FROM sm_user WHERE tenant_id=171 AND is_mobile=0 AND name=? FOR SHARE", result)), "财审姓名不能唯一定位");
        } else if ("check_by".equals(field)) {
            return id;
        } else if (CUSTOMER.equals(kind)) {
            require(!result.isBlank() && id.equals(one(target,
                    "SELECT id FROM ba_customer WHERE tenant_id=171 AND is_parent_company=1 AND name=? FOR SHARE", result)),
                    "母公司名称不能唯一定位");
        }
        return result;
    }

    /** 把一张行映像投影到允许写入的列，区分清空和未传。 */
    private Map<String, String> values(Connection target, String kind, Map<String, Object> image,
                                       Set<String> fields) throws Exception {
        Map<String, String> pairs = catalog.fields(kind);
        Map<String, String> result = new LinkedHashMap<>();
        if (ADDRESS.equals(kind) && fields.contains("preferred")) {
            flag(image, "preferred");
        }
        if (CUSTOMER.equals(kind)) {
            require(image.keySet().containsAll(APPROVAL), "客户缺少审核资料");
            boolean checked = flag(image, "check_state");
            boolean financed = flag(image, "finance_state");
            flag(image, "status");
            require(!financed || checked, "财审缺少业务审核");
            require((image.get("check_by") != null) == checked && (image.get("check_time") != null) == checked
                    && (image.get("finance_by") != null) == financed && (image.get("finance_time") != null) == financed
                    && (financed || image.get("finance_name") == null), "审核人或时间不完整");
            result.put("finance_name", financed ? resolve(target, "finance_by", scalar(image.get("finance_by"))) : null);
        }
        for (String field : fields) {
            if ("finance_by".equals(field) || "finance_name".equals(field)) {
                continue;
            }
            String column = pairs.get(field);
            require(column != null && image.containsKey(field), "缺少衣智字段对照：" + field);
            String value = scalar(image.get(field));
            if (value != null && REFERENCES.containsKey(field)) {
                value = resolve(target, field, value);
            } else if ("image_file_id_1".equals(field) || "image_file_id_2".equals(field)) {
                require(value == null, "图片原件尚未转存");
            } else if ("factory_certification_require".equals(field) || "main_categories".equals(field)) {
                JsonNode items = value == null ? ArchiveDecoder.JSON.createArrayNode() : ArchiveDecoder.JSON.readTree(value);
                require(items.isArray(), "客户多选值不是数组");
                if ("main_categories".equals(field)) {
                    StringJoiner ids = new StringJoiner(","), names = new StringJoiner(",");
                    for (JsonNode item : items) {
                        require(item.isTextual() && !item.asText().isBlank(), "主营分类缺少原字典值");
                        String sourceId = one(source, "SELECT d.id FROM dict_data d JOIN dict k ON d.dict_id=k.id"
                                + " WHERE k.dict_code='product_series' AND k.deleted=0 AND d.deleted=0 AND d.data_value=?",
                                item.textValue());
                        // 衣智系列分类和普通字典不共用编号，即使显示名称相同也不能互换。
                        String series = reference(target, "product_series", sourceId);
                        String name = one(target, "SELECT name FROM ba_series_category WHERE tenant_id=171 AND id=? FOR SHARE", series);
                        require(!name.isBlank() && !name.contains(","), "主营分类名称无法无损拼接");
                        ids.add(series);
                        names.add(name);
                    }
                    result.put("main_category_names", items.isEmpty() ? null : names.toString());
                    value = items.isEmpty() ? null : ids.toString();
                } else {
                    require(items.isEmpty() || items.size() == 1 && items.get(0).isTextual(), "衣智认证要求只能保存单项");
                    value = items.isEmpty() ? null : certification(items.get(0).textValue());
                }
            }
            if ("code".equals(field) || "name".equals(field) || ADDRESS.equals(kind) && "address".equals(field)) {
                require(value != null && !value.isBlank(), "客户编码、名称或收货地址为空");
            }
            result.put(column, value);
        }
        return result;
    }

    /** 衣智单选保存显示名。只有字典值与显示名一一对应，反向才可还原原值。 */
    private String certification(String key) throws SQLException {
        String from = " FROM dict_data d JOIN dict k ON d.dict_id=k.id"
                + " WHERE k.dict_code='partner_factory_cert_require' AND k.deleted=0 AND d.deleted=0 AND ";
        String label = one(source, "SELECT d.data_label" + from + "d.data_value=?", key);
        require(!label.isBlank() && key.equals(one(source, "SELECT d.data_value" + from + "d.data_label=?", label)),
                "工厂认证要求无法按名称唯一还原");
        return label;
    }

    private static boolean flag(Map<String, Object> image, String key) {
        String value = scalar(image.get(key));
        require("0".equals(value) || "1".equals(value), "状态无效：" + key);
        return "1".equals(value);
    }

    /** 只允许已对应、未审核规格的三个价格字段变化。先锁款号及实际规格，再按原值和精度核验。 */
    private void price(Connection target, ArchiveRow row, String operator) throws SQLException {
        Map<String, Object> old = row.before(), next = row.after();
        Set<String> prices = Set.of("tag_price", "out_price", "cost_price");
        require("UPDATE".equals(row.operation()) && old.keySet().equals(next.keySet())
                && old.keySet().containsAll(prices) && !flag(old, "deleted") && !flag(old, "price_approved_flag"),
                "仅支持未审核规格的价格修改");
        Set<String> changes = new LinkedHashSet<>(old.keySet());
        changes.removeIf(column -> Objects.equals(old.get(column), next.get(column)));
        require(!changes.isEmpty() && prices.containsAll(changes), "规格变更包含价格以外字段");
        String id = local(target, "product_sku", positive(old.get("id")));
        String item = reference(target, "product_item", positive(old.get("item_id")));
        one(target, "SELECT id FROM ba_item WHERE tenant_id=171 AND id=? FOR SHARE", item);
        Map<String, String> before = new LinkedHashMap<>(), after = new LinkedHashMap<>();
        before.put("price_state", "0");
        before.put("item_id", item);
        before.put("is_delete", "0");
        for (String key : changes) {
            String value = scalar(next.get(key));
            if (value != null) {
                BigDecimal amount = new BigDecimal(value);
                require(amount.signum() >= 0 && amount.stripTrailingZeros().scale() <= 4
                        && amount.compareTo(BigDecimal.valueOf(1_000_000)) < 0, "衣智价格超出 decimal(10,4)");
            }
            before.put(key, scalar(old.get(key)));
            after.put(key, value);
        }
        verify(target, "ba_sku", id, before);
        List<String> args = new ArrayList<>(after.values());
        Collections.addAll(args, operator, id, item);
        execute(target, "UPDATE ba_sku SET " + String.join("=?,", changes)
                + "=?,modify_time=NOW(),modify_name=(SELECT name FROM sm_user WHERE tenant_id=171 AND id=?)"
                + " WHERE tenant_id=171 AND id=? AND item_id=? AND price_state=0 AND is_delete=0", args.toArray(String[]::new));
        verify(target, "ba_sku", id, after);
    }

    /** 使用数据库返回类型核对精度，文本必须逐字相同。 */
    private static void verify(Connection target, String table, String id, Map<String, String> values) throws SQLException {
        String sql = "SELECT `" + String.join("`,`", values.keySet()) + "` FROM " + table
                + " WHERE tenant_id=171 AND id=? FOR UPDATE";
        try (PreparedStatement query = target.prepareStatement(sql)) {
            query.setString(1, id);
            try (ResultSet result = query.executeQuery()) {
                require(result.next(), "档案目标不存在：" + table);
                int i = 0;
                for (Map.Entry<String, String> entry : values.entrySet()) {
                    String expected = entry.getValue(), actual = result.getString(++i);
                    boolean same = Objects.equals(expected, actual);
                    if (!same && expected != null && actual != null) {
                        int type = result.getMetaData().getColumnType(i);
                        if (type == Types.NUMERIC || type == Types.DECIMAL) {
                            same = new BigDecimal(expected).compareTo(new BigDecimal(actual)) == 0;
                        }
                    }
                    require(same, "档案原值不符或写入损失：" + table + "." + entry.getKey());
                }
            }
        }
    }

    private static void execute(Connection target, String sql, String... args) throws SQLException {
        try (PreparedStatement statement = target.prepareStatement(sql)) {
            bind(statement, args);
            require(statement.executeUpdate() == 1 && statement.getWarnings() == null, "档案写入行数或精度异常");
        }
    }

    private static String one(Connection db, String sql, String... args) throws SQLException {
        String result = optional(db, sql, args);
        require(result != null, "缺少有效档案对应或目标记录");
        return result;
    }

    private static String optional(Connection db, String sql, String... args) throws SQLException {
        try (PreparedStatement query = db.prepareStatement(sql)) {
            bind(query, args);
            try (ResultSet result = query.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                String value = result.getString(1);
                require(!result.next(), "档案对应不唯一");
                return value;
            }
        }
    }

    private static void bind(PreparedStatement statement, String... args) throws SQLException {
        for (int i = 0; i < args.length; i++) {
            statement.setString(i + 1, args[i]);
        }
    }

    private static void require(boolean valid, String reason) {
        if (!valid) {
            throw new IllegalStateException(reason);
        }
    }
}

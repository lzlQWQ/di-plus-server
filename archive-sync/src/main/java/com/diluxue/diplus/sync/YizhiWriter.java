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
            Map<String, List<ArchiveRow>> parties = new LinkedHashMap<>();
            Set<String> addressOwners = new LinkedHashSet<>();
            Set<String> created = new LinkedHashSet<>();
            Map<String, JsonNode> specs = new LinkedHashMap<>();
            Map<String, ArchiveRow> embedded = new LinkedHashMap<>();
            Map<String, List<ArchiveRow>> brandCodes = new LinkedHashMap<>();
            for (ArchiveRow row : rows) {
                if ("product_sku".equals(row.table()) && "UPDATE".equals(row.operation()) && !removing(row)
                        && !Objects.equals(row.before().get("brand_item_code"), row.after().get("brand_item_code"))) {
                    String line = positive(row.after().get("item_brand_id"));
                    brandCodes.computeIfAbsent(line, ignored -> new ArrayList<>()).add(row);
                }
                if (!"product_item".equals(row.table())) continue;
                Map<String, Object> image = removing(row) ? row.before() : row.after();
                if ("UPDATE".equals(row.operation())) {
                    require(Objects.equals(row.before().get("owner_set_id"), row.after().get("owner_set_id")),
                            "不能改挂内建子款");
                }
                if (image.get("owner_set_id") != null) {
                    if (eventKey.startsWith("snapshot:") && !removing(row)
                            && optional(target, "SELECT local_key FROM archive_sync_link WHERE " + RECEIPT
                            + " AND kind='product_item_embedded' AND source_key=? FOR UPDATE", positive(image.get("id"))) != null) {
                        continue;
                    }
                    ArchiveRow member = eventKey.startsWith("snapshot:") && removing(row)
                            ? new ArchiveRow(row.table(), "DELETE", image, Map.of()) : row;
                    require(embedded.put(positive(image.get("id")), member) == null, "同笔内建子款重复");
                }
            }
            for (var entry : brandCodes.entrySet()) {
                changeBrandCode(target, entry.getKey(), entry.getValue(), operator);
            }
            for (ArchiveRow row : rows) {
                // 先处理本事务中的明细删除，最后核对主档下是否还有未处理的地址。
                if (eventKey.startsWith("snapshot:") && row.table().startsWith("product_")) {
                    row = snapshotProduct(target, row, operator);
                    if (row == null) continue;
                }
                if ("product_sku".equals(row.table()) && "UPDATE".equals(row.operation())
                        && Set.of("tag_price", "out_price", "cost_price").containsAll(changed(row)) && !removing(row)) {
                    price(target, row, operator);
                } else if ("product_item".equals(row.table())
                        && (removing(row) ? row.before() : row.after()).get("owner_set_id") != null) {
                    continue;
                } else if ("product_set_part".equals(row.table())) {
                    var image = removing(row) ? row.before() : row.after();
                    String child = positive(image.get("child_item_id"));
                    require(!"UPDATE".equals(row.operation()) || Objects.equals(row.before().get("child_item_id"),
                            row.after().get("child_item_id")), "不能直接改挂套装子款");
                    ArchiveRow member = embedded.remove(child);
                    if (member != null || optional(target, "SELECT local_key FROM archive_sync_link WHERE " + RECEIPT
                            + " AND kind='product_item_embedded' AND source_key=? FOR UPDATE", child) != null) {
                        embeddedPart(target, row, member, operator);
                    } else product(target, row, operator);
                } else if ("product_item".equals(row.table()) && removing(row)) {
                    removals.add(row);
                } else if (Set.of("product_item_factory", "product_item_customer").contains(row.table())) {
                    String owner = positive((removing(row) ? row.before() : row.after()).get("item_id"));
                    parties.computeIfAbsent(owner, ignored -> new ArrayList<>()).add(row);
                } else if ("product_set_sku".equals(row.table())) {
                    setSku(target, row, operator);
                } else if ("product_size_part_value".equals(row.table())) {
                    partValues(target, row, operator);
                } else if ("product_item_tech".equals(row.table())) {
                    tech(target, row, operator, eventKey.startsWith("snapshot:"));
                } else if (Set.of("product_item_tech_line", "product_item_tech_version").contains(row.table())) {
                    techGroup(target, row, operator);
                } else if (row.table().startsWith("product_")) {
                    product(target, row, operator);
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
            for (ArchiveRow child : embedded.values()) embeddedPart(target, null, child, operator);
            for (var entry : parties.entrySet()) {
                itemParties(target, entry.getKey(), entry.getValue(), operator);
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
                if ("product_item".equals(row.table())) product(target, row, operator);
                else change(target, row, operator, addressOwners, created);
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
                    "档案行主键变化或缺少前后列");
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
        String direct = material ? "SELECT catgory_id,operable FROM sm_user_mate_catgory"
                : "SELECT customer_id,operable FROM sm_user_customer";
        String kind = material ? "mateCategory" : "customer";
        permission(target, object, operator, direct, kind);
    }

    /** 个人与角色范围合并；存在限制时必须明确可操作。 */
    private static void permission(Connection target, String object, String operator, String direct, String kind) throws SQLException {
        boolean limited = false, permitted = false;
        String scope = switch (kind) {
            case "member" -> " AND type IN (1,6) AND IFNULL(bill_type,'')=''";
            case "depot" -> " AND type=1 AND IFNULL(bill_type,'')=''";
            default -> "";
        };
        for (String sql : List.of(direct + " WHERE tenant_id=171 AND user_id=?" + scope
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
                        permitted |= rows.getBoolean(2) && object != null && object.equals(rows.getString(1));
                    }
                }
            }
        }
        require(!limited || permitted, switch (kind) {
            case "mateCategory" -> "衣智账号无此物料分类权限";
            case "customer" -> "衣智账号无此客户操作权限";
            default -> "衣智账号无操作权限：" + kind;
        });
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

    /** 仅允许已核实的实体表。多表聚合字段另行处理，不能将源主键直接用作目标键。 */
    private static final Map<String, String> PRODUCT_TABLES = Map.ofEntries(
            Map.entry("product_item", "ba_item"), Map.entry("product_item_color", "ba_item_colors"),
            Map.entry("product_item_size", "ba_item_sizes"), Map.entry("product_item_brand", "ba_item_brand"),
            Map.entry("product_item_material", "ba_item_mate"), Map.entry("product_set_part", "ba_item_suit"),
            Map.entry("product_sku", "ba_sku"), Map.entry("product_brand", "ba_brand"),
            Map.entry("product_style", "ba_item_style"), Map.entry("product_color", "ba_color"),
            Map.entry("product_color_category", "ba_color_category"), Map.entry("product_size_group", "ba_size_group"),
            Map.entry("product_size", "ba_size_group_list"), Map.entry("product_size_translate", "ba_size_translate"),
            Map.entry("product_suit_part", "ba_part"), Map.entry("product_size_part", "ba_size_part"),
            Map.entry("product_size_part_category", "ba_size_part_category"), Map.entry("product_standard", "ba_standard"),
            Map.entry("product_craft", "ba_craft"), Map.entry("product_craft_category", "ba_craft_category"),
            Map.entry("product_pattern", "ba_craft_bank"));
    private static final Set<String> SEQUENCES = Set.of("ba_item", "ba_brand", "ba_sku", "ba_item_mate",
            "ba_item_style", "ba_color_category", "ba_size_group", "ba_part", "ba_size_part", "ba_size_part_category",
            "ba_item_part_size", "ba_item_other_cost", "ba_item_part_fill", "ba_item_customer_size", "ba_item_box",
            "ba_item_std_pack", "ba_item_wash_mark");

    private static void categoryPermission(Connection db, String category, String operator) throws SQLException {
        permission(db, category, operator, "SELECT item_catgory_id,operable FROM sm_user_item_catgory", "itemCategory");
    }

    /** 子表不能绕过主档、分类范围及外部来源限制。 */
    private static void lockItem(Connection db, String item, String operator) throws SQLException {
        String category = one(db, "SELECT category_id FROM ba_item WHERE tenant_id=171 AND id=?"
                + " AND (out_tenant_id IS NULL OR out_tenant_id=171) FOR UPDATE", item);
        categoryPermission(db, category, operator);
        String creator = optional(db, "SELECT create_user_id FROM ba_item WHERE tenant_id=171 AND id=? FOR SHARE", item);
        permission(db, creator, operator, "SELECT user_members_id,operable FROM sm_user_members", "member");
        permission(db, item, operator, "SELECT item_id,operable FROM sm_user_ba_item", "item");
    }

    private String productReference(Connection db, String kind, String value) throws SQLException {
        String key = reference(db, kind, value);
        String table = switch (kind) {
            case "product_category" -> "ba_item_catgory";
            case "user" -> "sm_user";
            case "employee" -> "ba_employee";
            case CUSTOMER -> "ba_customer";
            case MATERIAL -> "ba_mate";
            default -> PRODUCT_TABLES.get(kind);
        };
        require(table != null, "未核实的产品关联：" + kind);
        return one(db, "SELECT id FROM " + table + " WHERE tenant_id=171 AND id=? FOR SHARE", key);
    }

    /** 由来源身份和业务键定位引用；字典文本须能唯一反查。 */
    private String productValue(Connection db, String kind, String field, String column, String value) throws SQLException {
        if ("parent_id".equals(field) && (value == null || value.equals("0"))) return "-1";
        if ("quote_customer_id".equals(field) && value == null) return "0";
        if (value == null) return null;
        String ref = switch (field) {
            case "item_id", "set_item_id", "child_item_id" -> "product_item";
            case "item_color_id" -> "product_item_color";
            case "item_size_id" -> "product_item_size";
            case "category_id" -> switch (kind) {
                case "product_item" -> "product_category";
                case "product_color" -> "product_color_category";
                case "product_size_part" -> "product_size_part_category";
                case "product_craft" -> "product_craft_category";
                default -> throw new IllegalStateException("未核实分类：" + kind);
            };
            case "style_id" -> "product_style";
            case "group_id", "size_group_id" -> "product_size_group";
            case "base_size_id", "size_id" -> "product_size";
            case "color_id" -> "product_color";
            case "brand_id" -> "product_brand";
            case "quote_customer_id" -> CUSTOMER;
            case "material_id" -> MATERIAL;
            case "technologist_id", "marker_maker_id", "pattern_maker_id", "draftsman_id" -> "employee";
            case "parent_id" -> kind;
            default -> null;
        };
        if (ref != null) {
            return productReference(db, ref, value);
        }
        return switch (field) {
            case "production_minutes" -> new BigDecimal(value).multiply(BigDecimal.valueOf(60)).toPlainString();
            case "work_minutes" -> new BigDecimal(value).divide(BigDecimal.valueOf(60), 2,
                    java.math.RoundingMode.UNNECESSARY).toPlainString();
            case "category" -> {
                require(!value.isBlank(), "工艺库分类不能为空");
                String category = local(db, "product_pattern_category", value);
                yield one(db, "SELECT id FROM ba_craft_catgory WHERE tenant_id=171 AND id=? FOR SHARE", category);
            }
            case "approved_by", "barcode_approver_id", "confirmed_by" -> {
                String id = productReference(db, "user", value);
                String name = one(db, "SELECT name FROM sm_user WHERE tenant_id=171 AND id=? FOR SHARE", id);
                require(id.equals(one(db, "SELECT id FROM sm_user WHERE tenant_id=171 AND name=? FOR SHARE", name)),
                        "审核人姓名不能唯一反查");
                yield name;
            }
            case "disabled_flag" -> {
                require("1".equals(value) || "0".equals(value), "产品启停状态无效");
                yield "state".equals(column) ? ("0".equals(value) ? "1" : "0") : value;
            }
            case "unit_id", "season_id", "gender_id", "sample_stage_id", "wave_id", "fabric_series_id", "series_id" -> {
                String id = reference(db, "dict_data", value);
                String text = Set.of("gender_id", "sample_stage_id").contains(field) ? "dict_value" : "dict_display";
                String type = switch (column) {
                    case "seq" -> "series";
                    case "sample_stage" -> "sampleStage";
                    default -> column;
                };
                String label = one(db, "SELECT " + text + " FROM ba_dict_value WHERE tenant_id=171 AND enabled=1"
                        + " AND dict_code=? AND id=? FOR SHARE", type, id);
                require(id.equals(one(db, "SELECT id FROM ba_dict_value WHERE tenant_id=171 AND enabled=1"
                        + " AND dict_code=? AND " + text + "=? FOR SHARE", type, label)), "款号字典值不能唯一还原");
                yield label;
            }
            default -> {
                require(!field.endsWith("_id") && !field.endsWith("_ids"), "产品关联未准备：" + field);
                yield value;
            }
        };
    }

    /** 只比较本次实际变化的共同字段；保留衣智独有资料。 */
    private Map<String, String> productValues(Connection db, String kind, Map<String, Object> image,
                                              Set<String> fields) throws SQLException {
        Map<String, String> values = new LinkedHashMap<>();
        for (var entry : catalog.fields(kind).entrySet()) {
            String key = entry.getKey(), column = entry.getValue();
            if (fields.contains(key)) {
                values.put(column, productValue(db, kind, key, column, scalar(image.get(key))));
            }
        }
        if ("product_item_material".equals(kind) && fields.contains("snapshot")) {
            Object raw = image.get("snapshot");
            JsonNode snapshot;
            try {
                snapshot = raw instanceof String json ? ArchiveDecoder.JSON.readTree(json) : ArchiveDecoder.JSON.valueToTree(raw);
            } catch (java.io.IOException error) {
                throw new IllegalStateException("用料快照无法解析", error);
            }
            require(snapshot != null && snapshot.isObject(), "用料快照缺失");
            JsonNode weight = snapshot.path("gramWeight"), element = snapshot.path("composition");
            require((weight.isMissingNode() || weight.isNull() || weight.isTextual() || weight.isNumber())
                    && (element.isMissingNode() || element.isNull() || element.isTextual()), "用料快照字段格式不符");
            String gram = weight.asText(null);
            values.put("weight", gram == null ? null : new BigDecimal(gram)
                    .setScale(4, java.math.RoundingMode.UNNECESSARY).toPlainString());
            values.put("element", element.asText(null));
        }
        return values;
    }

    /** 业务表有共享序列和自增两种发号方式。业务行写入后立即登记来源，供同一事务后续明细使用。 */
    private static String insertProduct(Connection db, String table, Map<String, String> values, String operator)
            throws SQLException {
        Map<String, String> input = new LinkedHashMap<>(values);
        if (SEQUENCES.contains(table)) input.put("id", positive(one(db, "SELECT nextval('" + table + "')")));
        if (!Set.of("ba_item_sizes", "ba_sku", "ba_size_part_list", "ba_size_part_skip_list", "ba_item_mate_color", "ba_item_mate_size",
                "ba_item_part_size_list", "ba_item_part_size_original_list", "ba_item_part_size_wash_list",
                "ba_item_part_size_customer_list", "ba_item_part_size_skip_list", "ba_item_part_fill_list",
                "ba_item_customer_size", "ba_item_customer_size_list").contains(table)) {
            input.put("modify_user_id", operator);
        }
        if (Set.of("ba_item", "ba_item_brand", "ba_item_mate", "ba_brand", "ba_color", "ba_craft", "ba_craft_bank",
                "ba_part", "ba_size_group_list", "ba_size_translate", "ba_standard", "ba_item_part_size",
                "ba_item_craft", "ba_item_other_cost", "ba_item_box", "ba_item_box_list", "ba_item_std_pack",
                "ba_item_wash_mark", "ba_item_wash_mark_list").contains(table)) {
            input.put("create_user_id", operator);
        }
        input.put("tenant_id", "171");
        String sql = "INSERT INTO " + table + " (`" + String.join("`,`", input.keySet()) + "`) VALUES ("
                + String.join(",", Collections.nCopies(input.size(), "?")) + ")";
        try (PreparedStatement statement = db.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(statement, input.values().toArray(String[]::new));
            require(statement.executeUpdate() == 1 && statement.getWarnings() == null, "新增产品档案失败：" + table);
            if (input.containsKey("id")) return input.get("id");
            try (ResultSet keys = statement.getGeneratedKeys()) {
                require(keys.next(), "未取得产品档案编号：" + table);
                return positive(keys.getString(1));
            }
        }
    }

    /** 以接收端的款色、款码生成业务冗余列，不能借用别款的已配对行。 */
    private void skuDetails(Connection db, Map<String, Object> image, Map<String, String> values, boolean create,
                            String operator) throws SQLException {
        String item = values.get("item_id");
        String code = one(db, "SELECT code FROM ba_item WHERE tenant_id=171 AND id=? FOR SHARE", item);
        values.put("item_code", code);
        if ("".equals(values.get("sub_item_code"))) values.put("sub_item_code", code);
        for (String detail : List.of("color", "size")) {
            for (String suffix : List.of("_code", "_name")) {
                String column = detail + suffix;
                values.put(column, one(db, "SELECT " + column + " FROM ba_item_" + detail
                        + "s WHERE tenant_id=171 AND item_id=? AND id=? FOR SHARE", item, values.get(detail + "_id")));
            }
        }
        String brandCode = scalar(image.get("brand_item_code"));
        require(image.get("item_brand_id") != null || brandCode == null || brandCode.isBlank(), "品牌款号缺少款号品牌关系");
        if (image.get("item_brand_id") != null) {
            String brand = productReference(db, "product_item_brand", positive(image.get("item_brand_id")));
            String id = one(db, "SELECT brand_id FROM ba_item_brand WHERE tenant_id=171 AND item_id=? AND id=? FOR SHARE",
                    item, brand);
            values.put("brand_code", one(db, "SELECT code FROM ba_brand WHERE tenant_id=171 AND id=? FOR SHARE", id));
            values.put("brand", one(db, "SELECT name FROM ba_brand WHERE tenant_id=171 AND id=? FOR SHARE", id));
            require(brand.equals(one(db, "SELECT id FROM ba_item_brand WHERE tenant_id=171 AND item_id=? AND brand_id=?"
                    + " FOR UPDATE", item, id)), "本款品牌关系不唯一");
            String actual = optional(db, "SELECT brand_item_code FROM ba_item_brand WHERE tenant_id=171 AND item_id=?"
                    + " AND id=? FOR UPDATE", item, brand);
            if (create && (actual == null || actual.isBlank()) && brandCode != null && !brandCode.isBlank()) {
                permission(db, id, operator, "SELECT brand,operable FROM sm_user_brand", "brand");
                execute(db, "UPDATE ba_item_brand SET brand_item_code=?,modify_user_id=? WHERE tenant_id=171"
                        + " AND item_id=? AND id=?", brandCode, operator, item, brand);
                verify(db, "ba_item_brand", brand, Map.of("brand_item_code", brandCode));
                refreshProduct(db, "ba_item_brand", item);
            } else {
                require(Objects.equals(actual, brandCode) || (actual == null || actual.isBlank())
                        && (brandCode == null || brandCode.isBlank()), "同一款号品牌的品牌款号不一致");
            }
        }
        values.put("is_delete", "0");
    }

    private static void productUnique(Connection db, String table, Map<String, String> values, String id) throws SQLException {
        String key = switch (table) {
            case "ba_item", "ba_brand", "ba_color", "ba_size_group", "ba_part" -> "code";
            case "ba_sku" -> "barcode";
            case "ba_item_colors" -> "color_code";
            case "ba_item_sizes" -> "size_code";
            case "ba_item_brand" -> "brand_id";
            default -> null;
        };
        if (key == null || !values.containsKey(key)) return;
        String value = values.get(key);
        require(value != null && !value.isBlank(), "产品编码为空：" + table);
        String comparison = table.equals("ba_item") ? "REPLACE(TRIM(code),CHAR(9),'')=REPLACE(TRIM(?),CHAR(9),'')" : key + "=?";
        String sql = "SELECT 1 FROM " + table + " WHERE tenant_id=171 AND " + comparison + " AND id<>?";
        String other = Set.of("ba_item_sizes", "ba_item_colors", "ba_item_brand").contains(table)
                ? optional(db, sql + " AND item_id=? FOR UPDATE", value, id, values.get("item_id"))
                : optional(db, sql + " FOR UPDATE", value, id);
        require(other == null, "产品编码已占用：" + table);
    }

    private static void productPermission(Connection db, String table, String id, Map<String, String> values,
                                          String operator) throws SQLException {
        switch (table) {
            case "ba_item" -> {
                if (id != null) lockItem(db, id, operator);
                if (values.containsKey("category_id")) categoryPermission(db, values.get("category_id"), operator);
            }
            case "ba_color", "ba_color_category" -> permission(db,
                    table.equals("ba_color") ? values.get("category_id") : id, operator,
                    "SELECT category_id,operable FROM sm_user_color_category", "colorCategory");
            case "ba_size_group", "ba_size_group_list" -> permission(db,
                    table.equals("ba_size_group") ? id : values.get("size_group_id"), operator,
                    "SELECT size_group,operable FROM sm_user_size_group", "sizeGroup");
            case "ba_brand", "ba_item_brand" -> permission(db, table.equals("ba_brand") ? id : values.get("brand_id"),
                    operator, "SELECT brand,operable FROM sm_user_brand", "brand");
            default -> { }
        }
        if (values.containsKey("item_id") && values.get("item_id") != null) lockItem(db, values.get("item_id"), operator);
    }

    /** 同一来源行只能写其既有对照，新增不得认领同码旧档。变更前核对归属、状态和实际改动列。 */
    private void product(Connection db, ArchiveRow row, String operator) throws Exception {
        String kind = row.table(), table = PRODUCT_TABLES.get(kind);
        require(table != null, "产品资料需要专用映射：" + kind);
        boolean create = row.operation().equals("INSERT"), remove = removing(row);
        require(!remove || !create, "已删产品须先核对历史对应");
        Map<String, Object> image = remove ? row.before() : row.after();
        String key = positive(image.get("id"));
        String id = create ? null : local(db, kind, key);
        Set<String> fields = changed(row);
        if (table.equals("ba_sku") && !create && !remove) {
            require(fields.stream().noneMatch(Set.of("item_color_id", "item_size_id", "item_brand_id", "item_id")::contains),
                    "规格归属变化须重新核对");
            require(!fields.contains("barcode") || !flag(row.before(), "barcode_approved_flag"), "已审条码不得修改");
            require(Collections.disjoint(fields, Set.of("tag_price", "out_price", "cost_price"))
                    || !flag(row.before(), "price_approved_flag"), "已审价格不得修改");
        }
        if (table.equals("ba_item") && create) {
            require(image.get("category_id") != null && image.get("name") != null && image.get("code") != null,
                    "款号缺少分类、名称或编码");
        }
        if (table.equals("ba_sku") && create) {
            require(image.get("barcode") != null && image.get("item_id") != null && image.get("item_color_id") != null
                    && image.get("item_size_id") != null, "规格缺少条码、款号、款色或款码");
        }
        if (table.equals("ba_craft_bank")) {
            require("BANK".equals(image.get("kind")), "版单不属于工艺库");
            require(image.get("category") != null, "工艺库分类缺少人工核实的对应");
            if (flag(image, "approved")) {
                Object raw = image.get("actions");
                JsonNode actions = raw instanceof String json ? ArchiveDecoder.JSON.readTree(json) : ArchiveDecoder.JSON.valueToTree(raw);
                require(actions != null && actions.isArray() && !actions.isEmpty(), "已审工艺库缺少真实动作");
            }
        }
        // 更新时把归属列带入核对，不允许改挂到其他主档。
        Set<String> verifyFields = new LinkedHashSet<>(fields);
        if (remove) verifyFields.addAll(image.keySet());
        for (String field : List.of("item_id", "set_item_id", "brand_id", "group_id", "category_id", "material_id",
                "approved_flag", "approved", "category", "price_approved_flag", "barcode_approved_flag")) {
            if (image.containsKey(field)) verifyFields.add(field);
        }
        Map<String, String> old = create ? Map.of() : productValues(db, kind, row.before(), verifyFields);
        Map<String, String> values = productValues(db, kind, image, verifyFields);
        if (table.equals("ba_craft_bank") && !create && fields.contains("approved") && !flag(image, "approved")) {
            values.put("check_name", null);
            values.put("check_time", null);
        }
        if (table.equals("ba_sku") && !create && fields.contains("price_approved_flag") && !flag(image, "price_approved_flag")) {
            values.put("check_name", null);
            values.put("check_time", null);
        }
        if (table.equals("ba_item_mate")) {
            if (!create) materialFlags(old, row.before());
            materialFlags(values, image);
        }
        productGrants(db, row, operator, fields, values);
        if (!create) {
            require(!old.isEmpty(), "无可核对的产品原值：" + table);
            require(Objects.equals(old.get("item_id"), values.get("item_id")), "产品明细归属变更");
            productPermission(db, table, id, old, operator);
            verify(db, table, id, old);
        }
        if (remove) {
            if (table.equals("ba_item")) {
                deleteItem(db, id);
                return;
            }
            if (table.equals("ba_sku")) {
                deleteSku(db, id, old.get("item_id"), operator);
                return;
            }
            if (table.equals("ba_item_mate")) {
                require("0".equals(old.get("confirm_state")) && "0".equals(old.get("state")), "已确认或审核用料不得删除");
                materialCells(db, row, id, old.get("item_id"), operator);
            }
            if (Set.of("ba_item_colors", "ba_item_sizes", "ba_item_suit").contains(table)) {
                one(db, "SELECT id FROM " + table + " WHERE tenant_id=171 AND id=? AND IFNULL(is_gen_sku,0)=0 FOR UPDATE", id);
            } else if (table.equals("ba_item_brand")) {
                require(optional(db, "SELECT 1 FROM ba_sku s JOIN ba_brand b ON s.brand_code=b.code AND s.tenant_id=b.tenant_id"
                        + " WHERE s.tenant_id=171 AND s.item_id=? AND b.id=? LIMIT 1 FOR UPDATE",
                        old.get("item_id"), old.get("brand_id")) == null, "品牌仍有规格");
            }
            checkProductReferences(db, table, id);
            execute(db, "DELETE FROM " + table + " WHERE tenant_id=171 AND id=?", id);
            refreshProduct(db, table, old.get("item_id"));
            return;
        }
        if (create || !old.equals(values)) productPermission(db, table, id, values, operator);
        productUnique(db, table, values, create ? "0" : id);
        if (values.containsKey("parent_id") && (create || !Objects.equals(values.get("parent_id"), old.get("parent_id")))) {
            String parent = values.get("parent_id");
            String prefix = parent.equals("-1") ? "" : one(db, "SELECT treeid FROM " + table
                    + " WHERE tenant_id=171 AND id=? FOR UPDATE", parent);
            String last = optional(db, "SELECT treeid FROM " + table
                    + " WHERE tenant_id=171 AND parent_id=? ORDER BY LENGTH(treeid) DESC,treeid DESC LIMIT 1 FOR UPDATE", parent);
            require(last == null || last.startsWith(prefix), "分类树父级不符");
            int position = last == null ? 1 : Integer.parseInt(last.substring(prefix.length())) + 1;
            require(position <= 9999, "分类同级序号超限");
            String path = prefix.isEmpty() ? Integer.toString(position) : prefix + String.format(java.util.Locale.ROOT, "%04d", position);
            if (!create) {
                require(!id.equals(parent) && optional(db, "SELECT id FROM " + table
                        + " WHERE tenant_id=171 AND parent_id=? LIMIT 1 FOR UPDATE", id) == null, "移动非叶分类须先核对子树");
            }
            values.put("treeid", path);
        }
        if (create) {
            require(!values.isEmpty(), "缺少产品业务列：" + kind);
            if (table.equals("ba_sku")) skuDetails(db, image, values, true, operator);
            if (table.equals("ba_item_suit")) {
                String child = values.get("sub_item_id");
                lockItem(db, child, operator);
                values.put("code", one(db, "SELECT code FROM ba_item WHERE tenant_id=171 AND id=? FOR SHARE", child));
                values.put("name", one(db, "SELECT name FROM ba_item WHERE tenant_id=171 AND id=? FOR SHARE", child));
            }
            id = insertProduct(db, table, values, operator);
            link(db, kind, key, id);
            if (table.equals("ba_sku")) {
                for (String detail : List.of("ba_item", "ba_item_colors", "ba_item_sizes")) {
                    String column = detail.equals("ba_item") ? "item_id" : detail.equals("ba_item_colors") ? "color_id" : "size_id";
                    execute(db, "UPDATE " + detail + " SET is_gen_sku=1 WHERE tenant_id=171 AND id=?", values.get(column));
                }
            }
        } else {
            values.entrySet().removeIf(e -> old.containsKey(e.getKey()) && Objects.equals(old.get(e.getKey()), e.getValue()));
            if (values.isEmpty()) {
                require(table.equals("ba_item_mate") && !Collections.disjoint(fields, Set.of("style_color", "style_size"))
                        || table.equals("ba_sku") && fields.equals(Set.of("brand_item_code")),
                        "未核实产品变化：" + kind);
            } else {
                List<String> args = new ArrayList<>(values.values());
                args.add(id);
                execute(db, "UPDATE " + table + " SET `" + String.join("`=?,`", values.keySet())
                        + "`=? WHERE tenant_id=171 AND id=?", args.toArray(String[]::new));
            }
        }
        if (table.equals("ba_item_mate")) {
            materialCells(db, row, id, create ? values.get("item_id") : old.get("item_id"), operator);
        }
        if (!values.isEmpty()) verify(db, table, id, values);
        refreshProduct(db, table, create ? values.get("item_id") : old.get("item_id"));
    }

    /** 衣智桌面端按角色或部门授权，租户排除的模块不接受写入。 */
    private static void productGrants(Connection db, ArchiveRow row, String operator, Set<String> fields,
                                      Map<String, String> values) throws SQLException {
        boolean create = "INSERT".equals(row.operation());
        String module = switch (row.table()) {
            case "product_brand" -> "baBrand";
            case "product_style" -> "baItemStyle";
            case "product_color" -> "baColor";
            case "product_color_category" -> "baColorCategory";
            case "product_size", "product_size_group" -> "baSizeGroupList";
            case "product_size_part_category", "product_size_part", "product_size_part_value" -> "baSizePart";
            case "product_size_translate" -> "baSizeTranslate";
            case "product_suit_part" -> "baPart";
            case "product_standard" -> "baStandard";
            case "product_craft", "product_craft_category" -> "baCraft";
            case "product_pattern" -> "baCraftBank";
            case "product_item_tech_line" -> {
                Map<String, Object> image = removing(row) ? row.before() : row.after();
                yield "standard".equals(image.get("group_code")) ? "baItemStdPack" : "baItem";
            }
            default -> "baItem";
        };
        Set<String> grants = new LinkedHashSet<>();
        grants.add(removing(row) && !row.table().equals("product_sku") ? "delete" : "edit");
        if (module.equals("baItem")) {
            switch (row.table()) {
                case "product_item" -> {
                    if (create) grants.add("1".equals(values.get("is_design")) ? "newDesign" : "newItem");
                    if (!create && fields.contains("code")) grants.add("editCode");
                    if (!create && fields.contains("name")) grants.add("editName");
                    if (!create && fields.contains("disabled_flag")) grants.add("stoped");
                    if (!removing(row)) {
                        for (String field : List.of("images_approved_flag", "attachments_approved_flag")) {
                            if (!fields.contains(field)) continue;
                            boolean approved = flag(row.after(), field);
                            if (create && !approved) continue;
                            grants.add(field.equals("images_approved_flag") ? approved ? "pictureCheck" : "unPictureCheck"
                                    : approved ? "fileCheck" : "unFileCheck");
                        }
                    }
                }
                case "product_item_color" -> grants.add(create ? "colorAdd" : "colorEdit");
                case "product_item_size" -> grants.add(create ? "sizeAdd" : "sizeEdit");
                case "product_set_part", "product_set_sku" -> grants.add("suitEdit");
                case "product_item_tech" -> grants.add(fields.contains("crafts") ? "craftEdit" : "partSizeEdit");
                case "product_item_tech_line" -> {
                    Map<String, Object> image = removing(row) ? row.before() : row.after();
                    if ("grade".equals(image.get("group_code")) || "fitting".equals(image.get("group_code"))) {
                        grants.add("partSizeEdit");
                    }
                    for (String grant : List.of("fabricBomEdit", "accessBomEdit")) {
                        if (fields.contains(grant)) grants.add(grant);
                    }
                    if ("wash".equals(image.get("group_code"))) grants.add(removing(row) ? "washMarkDelete" : "washMarkEdit");
                    if ("customs".equals(image.get("group_code"))) grants.add("customsInfo");
                }
                case "product_sku" -> {
                    if (create) grants.add("genSKU");
                    if (removing(row) || !create && !Collections.disjoint(fields,
                            Set.of("barcode", "old_barcode", "external_barcode", "disabled_flag"))) {
                        productGrant(db, operator, "baSku", "edit");
                    }
                }
                case "product_item_material" -> {
                    String category = one(db, "SELECT category_id FROM ba_mate WHERE tenant_id=171 AND id=? FOR SHARE",
                            values.get("mate_id"));
                    permission(db, category, operator, true);
                    String type = one(db, "SELECT CASE WHEN treeid LIKE '101%' AND mate_type=1 THEN 1"
                            + " WHEN treeid LIKE '102%' AND mate_type IN (2,3) THEN 2 END FROM ba_mate_category"
                            + " WHERE tenant_id=171 AND id=? FOR SHARE", category);
                    grants.add(type.equals("1") ? "fabricBomEdit" : "accessBomEdit");
                    if (!removing(row) && (fields.contains("approved_at") || fields.contains("approved_by_name")
                            || fields.contains("approved_by")) && (!create || row.after().get("approved_at") != null)) {
                        boolean approved = row.after().get("approved_at") != null;
                        grants.add(type.equals("1") ? approved ? "fabricBomCheck" : "unFabricBomCheck"
                                : approved ? "accessBomCheck" : "unAccessBomCheck");
                    }
                    if (create || fields.contains("material_id")) values.put("mate_type", type);
                }
                default -> { }
            }
            if (fields.contains("cost_price") && (!create || values.get("cost_price") != null)) {
                grants.add("displayPriceAmount");
                grants.add("costPriceEdit");
            }
            if (fields.contains("out_price") && (!create || values.get("out_price") != null)) {
                one(db, "SELECT u.id FROM sm_user u WHERE u.tenant_id=171 AND u.id=? AND (u.code='admin'"
                        + " OR NOT EXISTS (SELECT 1 FROM sm_parameter_value WHERE tenant_id=171 AND module_code='pmPlan'"
                        + " AND code='priceAuthority' AND value='1') OR EXISTS (SELECT 1 FROM sm_role_price p"
                        + " JOIN sm_role_user ru ON ru.role_id=p.role_id JOIN sm_role r ON r.id=ru.role_id"
                        + " WHERE r.tenant_id=171 AND ru.user_id=u.id AND p.price_type=3)) FOR SHARE", operator);
            }
        }
        for (String approval : List.of("approved_flag", "approved", "barcode_approved_flag", "price_approved_flag")) {
            if (fields.contains(approval) && !removing(row)) {
                if ("product_item_tech_version".equals(row.table()) && "grade".equals(row.after().get("group_code"))) {
                    boolean approved = flag(row.after(), approval);
                    if (!create || approved) grants.add(approved ? "partSizeCheck" : "unPartSizeCheck");
                    continue;
                }
                if ("product_sku".equals(row.table())) {
                    boolean checked = flag(row.after(), approval);
                    if (!create || checked) productGrant(db, operator,
                            approval.equals("price_approved_flag") ? "pmSkuPrice" : "baSku", checked ? "check" : "unCheck");
                    continue;
                }
                if (flag(row.after(), approval)) grants.add("check");
                else if (!create) grants.add("unCheck");
            }
        }
        for (String grant : grants) productGrant(db, operator, module, grant);
    }

    private static void productGrant(Connection db, String operator, String module, String grant) throws SQLException {
            String allowed = optional(db, "SELECT p.code FROM sm_user u JOIN sm_role_module rm ON"
                    + " ((rm.type=2 AND rm.role_id=u.depot_id) OR (IFNULL(rm.type,1)=1 AND EXISTS"
                    + " (SELECT 1 FROM sm_role_user ru JOIN sm_role r ON r.id=ru.role_id AND r.tenant_id=171"
                    + " WHERE ru.user_id=u.id AND ru.role_id=rm.role_id))) JOIN sm_module m ON m.id=rm.module_id"
                    + " JOIN sm_role_permission rp ON rp.role_module_id=rm.id JOIN sm_module_permission p"
                    + " ON p.module_code=m.code AND p.grant_code=rp.grant_code AND p.grant_code<>''"
                    + " WHERE u.tenant_id=171 AND u.id=? AND m.code=? AND p.grant_code=? AND NOT EXISTS"
                    + " (SELECT 1 FROM sm_tenant_module_exclude x WHERE x.tenant_id=171 AND x.module_id=m.id)"
                    + " LIMIT 1 FOR SHARE", operator, module, grant);
        require(allowed != null, "衣智账号缺少操作权限：" + module + "." + grant);
    }

    /** 衣智列表依赖主档汇总；真实明细仍逐行保存，汇总只按原页面长度展示。 */
    private static void refreshProduct(Connection db, String table, String item) throws SQLException {
        if ("ba_item_brand".equals(table)) {
            String from = "),500) FROM ba_item_brand ib JOIN ba_brand b ON b.tenant_id=ib.tenant_id AND b.id=ib.brand_id"
                    + " WHERE ib.tenant_id=171 AND ib.item_id=ba_item.id)";
            execute(db, "UPDATE ba_item SET brands=(SELECT LEFT(GROUP_CONCAT(DISTINCT b.name" + from
                    + ",brand_codes=(SELECT LEFT(GROUP_CONCAT(DISTINCT b.code" + from
                    + ",brand_item_codes=(SELECT LEFT(GROUP_CONCAT(DISTINCT ib.brand_item_code" + from
                    + " WHERE tenant_id=171 AND id=?", item);
        } else if (Set.of("ba_item_colors", "ba_item_sizes", "ba_item_suit").contains(table)) {
            // 以同一笔事务下的最终明细归并，不依赖来源库的后续状态。
            String from = " FROM " + table + " WHERE tenant_id=171 AND item_id=ba_item.id)";
            String assignment = switch (table) {
                case "ba_item_colors" -> "color_codes=(SELECT LEFT(GROUP_CONCAT(color_code ORDER BY order_id,id),500)" + from
                        + ",color_names=(SELECT LEFT(GROUP_CONCAT(color_name ORDER BY order_id,id),500)" + from;
                case "ba_item_sizes" -> "size_names=(SELECT LEFT(GROUP_CONCAT(size_name ORDER BY order_id,id),500)" + from
                        + ",models=(SELECT LEFT(GROUP_CONCAT(DISTINCT model),500)" + from;
                default -> "suit_qty=(SELECT COUNT(*)" + from;
            };
            execute(db, "UPDATE ba_item SET " + assignment + " WHERE tenant_id=171 AND id=?", item);
        }
    }

    /** 尺寸和跳码各自拥有衣智行号，同一来源行按用途分别建立对照。 */
    private void partValues(Connection db, ArchiveRow row, String operator) throws SQLException {
        boolean create = row.operation().equals("INSERT"), remove = removing(row);
        Map<String, Object> image = remove ? row.before() : row.after();
        String part = productReference(db, "product_size_part", positive(image.get("size_part_id")));
        String size = productReference(db, "product_size", positive(image.get("size_id")));
        productGrants(db, row, operator, changed(row), Map.of());
        one(db, "SELECT p.id FROM ba_size_part p JOIN ba_size_part_category c ON c.id=p.category_id"
                + " AND c.tenant_id=p.tenant_id JOIN ba_size_group_list s ON s.size_group_id=c.size_group_id"
                + " AND s.tenant_id=p.tenant_id WHERE p.tenant_id=171 AND p.id=? AND s.id=? FOR SHARE", part, size);
        for (String field : List.of("size_value", "skip_value")) {
            boolean skip = "skip_value".equals(field);
            String kind = skip ? "ba_size_part_skip_list" : "product_size_part_value";
            String table = skip ? "ba_size_part_skip_list" : "ba_size_part_list";
            String sourceId = positive(image.get("id"));
            Map<String, String> values = new LinkedHashMap<>(Map.of("part_size_id", part, "size_id", size));
            values.put("size", scalar(image.get(field)));
            if (create) {
                require(!remove, "已删除的尺寸行须先核实存量");
                String id = insertProduct(db, table, values, operator);
                link(db, kind, sourceId, id);
                verify(db, table, id, values);
            } else {
                String id = local(db, kind, sourceId);
                Map<String, String> old = new LinkedHashMap<>(values);
                old.put("size", scalar(row.before().get(field)));
                verify(db, table, id, old);
                if (remove) execute(db, "DELETE FROM " + table + " WHERE tenant_id=171 AND id=?", id);
                else if (!old.equals(values)) {
                    execute(db, "UPDATE " + table + " SET size=? WHERE tenant_id=171 AND id=?", values.get("size"), id);
                    verify(db, table, id, values);
                }
            }
        }
    }

    /** 将技术资料按稳定行号展开，未提交的组保持不变。 */
    private void tech(Connection db, ArchiveRow row, String operator, boolean snapshot) throws Exception {
        Map<String, Object> image = removing(row) ? row.before() : row.after();
        String key = positive(image.get("id"));
        String item = local(db, "product_item", key);
        lockItem(db, item, operator);
        for (String group : changed(row)) {
            if (image.get(group) == null && row.before().get(group) == null) continue;
            boolean craft = "crafts".equals(group);
            Map<String, JsonNode> old = techRows(row.before().get(group));
            Map<String, JsonNode> next = removing(row) ? Map.of() : techRows(image.get(group));
            if (old.isEmpty() && next.isEmpty()) continue;
            require(craft || "measurements".equals(group), "款号技术组待核实：" + group);
            productGrants(db, row, operator, Set.of(group), Map.of());
            String table = craft ? "ba_item_craft" : "ba_item_part_size";
            String kind = table;
            String status = craft ? "craft_state" : "size_state";
            Set<String> keys = new LinkedHashSet<>(old.keySet());
            keys.addAll(next.keySet());
            for (String line : keys) {
                String sourceId = key + ":" + line;
                JsonNode previous = old.get(line), current = next.get(line);
                String id = previous == null ? null : local(db, kind, sourceId);
                Map<String, String> before = techColumns(item, previous, craft);
                Map<String, String> values = techColumns(item, current, craft);
                if (snapshot && optional(db, "SELECT local_key FROM archive_sync_link WHERE " + RECEIPT
                        + " AND kind=? AND source_key=? FOR UPDATE", kind, sourceId) != null) {
                    id = local(db, kind, sourceId);
                    verify(db, table, id, values);
                    if (!craft) measurement(db, item, id, sourceId, current, current, operator);
                    continue;
                }
                one(db, "SELECT id FROM ba_item WHERE tenant_id=171 AND id=? AND IFNULL(" + status + ",0)=0 FOR UPDATE", item);
                if (id != null) verify(db, table, id, before);
                if (previous == null) {
                    id = insertProduct(db, table, values, operator);
                    link(db, kind, sourceId, id);
                }
                if (!craft) measurement(db, item, id, sourceId, previous, current, operator);
                if (current == null) {
                    execute(db, "DELETE FROM " + table + " WHERE tenant_id=171 AND id=? AND item_id=?", id, item);
                } else {
                    if (previous != null && !before.equals(values)) {
                        List<String> args = new ArrayList<>(values.values());
                        args.add(id);
                        execute(db, "UPDATE " + table + " SET `" + String.join("`=?,`", values.keySet())
                                + "`=? WHERE tenant_id=171 AND id=?", args.toArray(String[]::new));
                    }
                    verify(db, table, id, values);
                }
            }
        }
    }

    private static Map<String, JsonNode> techRows(Object data) throws Exception {
        Map<String, JsonNode> rows = new LinkedHashMap<>();
        if (data == null) return rows;
        JsonNode array = data instanceof String text ? ArchiveDecoder.JSON.readTree(text) : ArchiveDecoder.JSON.valueToTree(data);
        require(array.isArray(), "技术资料须为有序明细");
        for (JsonNode line : array) {
            String id = positive(line.path("id").asText());
            require(rows.put(id, line) == null, "技术明细行号重复");
            ((com.fasterxml.jackson.databind.node.ObjectNode) line).put("idx", rows.size());
        }
        return rows;
    }

    private static Map<String, String> techColumns(String item, JsonNode line, boolean craft) {
        if (line == null) return Map.of();
        Map<String, String> values = new LinkedHashMap<>();
        values.put("item_id", item);
        values.put("idx", line.get("idx").asText());
        values.put(craft ? "name" : "part_name", line.required("position").asText());
        values.put(craft ? "remarks" : "remark", line.path(craft ? "instruction" : "remark").asText(null));
        if (!craft) values.put("error", line.path("tolerance").asText(null));
        return values;
    }

    private static void measurement(Connection db, String item, String part, String key, JsonNode before,
                                    JsonNode after, String operator) throws SQLException {
        String table = "ba_item_part_size_list", kind = table;
        String old = before == null ? null : local(db, kind, key);
        Map<String, String> values = new LinkedHashMap<>(Map.of("item_id", item, "part_size_id", part));
        if (before != null) {
            values.put("size_id", itemSize(db, item, before));
            values.put("size", before.required("length").asText());
            verify(db, table, old, values);
            if (before.equals(after)) return;
        }
        if (after == null) {
            execute(db, "DELETE FROM ba_item_part_size_list WHERE tenant_id=171 AND id=?", old);
            return;
        }
        values.put("size_id", itemSize(db, item, after));
        values.put("size", after.required("length").asText());
        if (before == null) {
            old = insertProduct(db, table, values, operator);
            link(db, kind, key, old);
        } else {
            execute(db, "UPDATE ba_item_part_size_list SET size_id=?,size=? WHERE tenant_id=171 AND id=?",
                    values.get("size_id"), values.get("size"), old);
        }
        verify(db, table, old, values);
    }

    private static String itemSize(Connection db, String item, JsonNode line) throws SQLException {
        return one(db, "SELECT id FROM ba_item_sizes WHERE tenant_id=171 AND item_id=? AND size_code=? FOR SHARE",
                item, line.path("sizeCode").asText(null));
    }

    /** 多条客户及指定工厂共用款号汇总列。先撤出原值，再加入新值，允许同事务交换主选。 */
    private void itemParties(Connection db, String key, List<ArchiveRow> rows, String operator) throws SQLException {
        String item = local(db, "product_item", key);
        lockItem(db, item, operator);
        Map<String, String> current = new LinkedHashMap<>();
        try (PreparedStatement query = db.prepareStatement("SELECT customer_id,customer_item,customer_item_name,"
                + "customer_ids,factory_id,factory_item_code FROM ba_item WHERE tenant_id=171 AND id=? FOR UPDATE")) {
            query.setString(1, item);
            try (ResultSet result = query.executeQuery()) {
                require(result.next(), "款号客户或指定工厂缺少主档");
                for (String column : List.of("customer_id", "customer_item", "customer_item_name", "customer_ids",
                        "factory_id", "factory_item_code")) current.put(column, result.getString(column));
            }
        }
        List<String> factories = new ArrayList<>(split(current.get("factory_id")));
        List<String> customers = new ArrayList<>(split(current.get("customer_ids")));
        boolean factoryChange = false, customerChange = false;
        for (boolean previous : List.of(true, false)) {
            for (ArchiveRow row : rows) {
                if (verifyOnly(row) && !previous) continue;
                Map<String, Object> image = previous ? row.before() : row.after();
                if (image.isEmpty() || flag(image, "deleted")) continue;
                require(key.equals(positive(image.get("item_id"))), "客户或工厂不可跨款改挂");
                productGrants(db, row, operator, changed(row), Map.of());
                boolean factory = "product_item_factory".equals(row.table());
                String partner = factory ? resolve(db, "factory_id", positive(image.get("factory_id")))
                        : productReference(db, CUSTOMER, positive(image.get("customer_id")));
                String line = positive(image.get("id")), relation = item + ":" + partner;
                if (!previous && row.before().isEmpty()) {
                    link(db, row.table(), line, relation);
                } else {
                    require(relation.equals(one(db, "SELECT local_key FROM archive_sync_link WHERE " + RECEIPT
                            + " AND kind=? AND source_key=? FOR UPDATE", row.table(), line)), "客户或工厂明细归属不符");
                }
                if (factory) {
                    permission(db, partner, operator, "SELECT depot_id,operable FROM sm_user_depot", "depot");
                    String number = scalar(image.get("factory_item_code"));
                    if (verifyOnly(row)) {
                        require(Collections.frequency(factories, partner) == 1 && Objects.equals(current.get("factory_item_code"), number),
                                "存量工厂或工厂款号不符");
                        continue;
                    }
                    factoryChange = true;
                    if (previous) {
                        require(factories.remove(partner) && Objects.equals(current.get("factory_item_code"), number),
                                "指定工厂原值不符");
                        if (factories.isEmpty()) current.put("factory_item_code", null);
                    } else {
                        require(!factories.contains(partner) && (factories.isEmpty()
                                || Objects.equals(current.get("factory_item_code"), number)), "工厂重复或工厂款号无法无损对应");
                        factories.add(partner);
                        current.put("factory_item_code", number);
                    }
                } else {
                    permission(db, partner, operator, false);
                    if (verifyOnly(row)) {
                        if (flag(image, "primary_flag")) {
                            require(partner.equals(current.get("customer_id")) && !customers.contains(partner)
                                    && Objects.equals(scalar(image.get("customer_item_code")), current.get("customer_item"))
                                    && Objects.equals(scalar(image.get("customer_item_name")), current.get("customer_item_name")),
                                    "存量主选客户原值不符");
                        } else require(Collections.frequency(customers, partner) == 1 && !partner.equals(current.get("customer_id")),
                                "存量其他客户原值不符");
                        continue;
                    }
                    customerChange = true;
                    if (flag(image, "primary_flag")) {
                        String code = scalar(image.get("customer_item_code")), name = scalar(image.get("customer_item_name"));
                        if (previous) {
                            require(partner.equals(current.get("customer_id")) && Objects.equals(code, current.get("customer_item"))
                                    && Objects.equals(name, current.get("customer_item_name")), "主选客户原值不符");
                        } else require(current.get("customer_id") == null, "款号已有主选客户");
                        current.put("customer_id", previous ? null : partner);
                        current.put("customer_item", previous ? null : code);
                        current.put("customer_item_name", previous ? null : name);
                    } else if (previous) require(customers.remove(partner), "其他客户原值不符");
                    else {
                        require(!customers.contains(partner), "其他客户重复");
                        customers.add(partner);
                    }
                }
            }
        }
        Map<String, String> values = new LinkedHashMap<>();
        if (customerChange) {
            require(!customers.contains(current.get("customer_id")), "主选与其他客户重复");
            for (String field : List.of("customer_id", "customer_item", "customer_item_name")) values.put(field, current.get(field));
            values.put("customer_ids", String.join(",", customers));
            values.put("customer_names", partyLabels(db, "ba_customer", "name", customers));
        }
        if (factoryChange) {
            values.put("factory_id", String.join(",", factories));
            values.put("factory_item_code", current.get("factory_item_code"));
            values.put("factory_codes", partyLabels(db, "ba_depot", "code", factories));
            values.put("factory_names", partyLabels(db, "ba_depot", "name", factories));
        }
        if (values.isEmpty() && rows.stream().allMatch(YizhiWriter::verifyOnly)) return;
        require(!values.isEmpty(), "客户或指定工厂缺少有效变化");
        List<String> args = new ArrayList<>(values.values());
        args.add(item);
        execute(db, "UPDATE ba_item SET `" + String.join("`=?,`", values.keySet())
                + "`=? WHERE tenant_id=171 AND id=?", args.toArray(String[]::new));
        verify(db, "ba_item", item, values);
    }

    private static String partyLabels(Connection db, String table, String field, List<String> ids) throws SQLException {
        StringJoiner labels = new StringJoiner(",");
        for (String id : ids) {
            String value = one(db, "SELECT " + field + " FROM " + table + " WHERE tenant_id=171 AND id=? FOR SHARE", positive(id));
            require(!value.contains(","), "往来单位原文含分隔符");
            labels.add(value);
        }
        return labels.toString();
    }

    /** 衣智的套装关系以子款为单位分别存颜色和尺码；共享组合不得重复插入。 */
    private void setSku(Connection db, ArchiveRow row, String operator) throws SQLException {
        boolean remove = removing(row), insert = "INSERT".equals(row.operation());
        boolean restore = !insert && flag(row.before(), "deleted");
        boolean create = insert || restore;
        require(!create || !remove, "已删套装规格须先核对存量");
        Map<String, Object> image = remove ? row.before() : row.after();
        String key = positive(image.get("id"));
        String parent = local(db, "product_sku", positive(image.get("set_sku_id")));
        String part = local(db, "product_set_part", positive(image.get("part_id")));
        String child = reference(db, "product_sku", positive(image.get("child_sku_id")));
        String oldChild = insert ? null : reference(db, "product_sku", positive(row.before().get("child_sku_id")));
        String prefix = parent + ":" + part + ":";
        String previous = (restore ? "deleted:" : "") + prefix + oldChild;
        String linkWhere = RECEIPT + " AND kind='product_set_sku' AND source_key=?";
        if (!insert) {
            require(Objects.equals(row.before().get("set_sku_id"), image.get("set_sku_id"))
                    && Objects.equals(row.before().get("part_id"), image.get("part_id"))
                    && previous.equals(one(db, "SELECT local_key FROM archive_sync_link WHERE " + linkWhere
                            + " FOR UPDATE", key)), "套装规格对照归属或原值不符");
        }
        String item = one(db, "SELECT i.item_id FROM ba_sku i JOIN ba_item_suit p ON p.tenant_id=i.tenant_id"
                + " AND p.item_id=i.item_id JOIN ba_sku c ON c.tenant_id=i.tenant_id AND c.item_id=p.sub_item_id"
                + " WHERE i.tenant_id=171 AND i.id=? AND p.id=? AND c.id=? AND i.is_delete=0 AND c.is_delete=0 FOR UPDATE",
                parent, part, child);
        lockItem(db, item, operator);
        lockItem(db, one(db, "SELECT item_id FROM ba_sku WHERE tenant_id=171 AND id=? FOR SHARE", child), operator);
        productGrants(db, row, operator, changed(row), Map.of());
        for (String kind : List.of("color", "size")) {
            String table = "ba_item_suit_" + kind;
            String detail = one(db, "SELECT " + kind + "_id FROM ba_sku WHERE tenant_id=171 AND id=? FOR SHARE", parent);
            String code = one(db, "SELECT " + kind + "_code FROM ba_sku WHERE tenant_id=171 AND id=? FOR SHARE", child);
            String name = one(db, "SELECT " + kind + "_name FROM ba_sku WHERE tenant_id=171 AND id=? FOR SHARE", child);
            Map<String, String> values = Map.of("item_id", item, "suit_id", part, "item_" + kind + "_id", detail,
                    kind + "_code", code, kind + "_name", name);
            String id = optional(db, "SELECT id FROM " + table + " WHERE tenant_id=171 AND item_id=? AND suit_id=?"
                    + " AND item_" + kind + "_id=? FOR UPDATE", item, part, detail);
            boolean shared = optional(db, "SELECT 1 FROM archive_sync_link l JOIN ba_sku s"
                    + " ON l.local_key LIKE CONCAT(s.id,':',?,':%') WHERE " + RECEIPT
                    + " AND l.kind='product_set_sku' AND l.source_key<>? AND s.tenant_id=171 AND s.item_id=?"
                    + " AND s." + kind + "_id=? LIMIT 1 FOR UPDATE", part, key, item, detail) != null;
            if (!create) {
                require(id != null, "套装规格对照已丢失");
                Map<String, String> old = new LinkedHashMap<>(values);
                for (String column : List.of(kind + "_code", kind + "_name")) {
                    old.put(column, one(db, "SELECT " + column + " FROM ba_sku WHERE tenant_id=171 AND id=? FOR SHARE", oldChild));
                }
                verify(db, table, id, old);
                if (remove) {
                    if (!shared) execute(db, "DELETE FROM " + table + " WHERE tenant_id=171 AND id=? AND suit_id=?", id, part);
                    continue;
                }
                if (!old.equals(values)) {
                    require(!shared, "套装规格与其他规格共用，不能单独调整：" + kind);
                    execute(db, "UPDATE " + table + " SET " + kind + "_code=?," + kind
                            + "_name=?,modify_user_id=? WHERE tenant_id=171 AND id=?", code, name, operator, id);
                }
            } else if (id == null) {
                require(!shared, "套装共用对照已丢失");
                id = insertProduct(db, table, values, operator);
            } else require(shared, "不能认领衣智原有套装规格");
            verify(db, table, id, values);
        }
        String current = (remove ? "deleted:" : "") + prefix + child;
        if (insert) link(db, row.table(), key, current);
        else if (!current.equals(previous)) execute(db, "UPDATE archive_sync_link SET local_key=? WHERE " + linkWhere
                + " AND local_key=?", current, key, previous);
    }

    /** 对照 BaItemDAO.checkCanDeleteByIds；保留未随本次删除的关联资料，不做跨企业级联。 */
    private static void deleteItem(Connection db, String id) throws SQLException {
        for (String table : List.of("ba_sku", "ba_item_mate", "ba_item_part_fill", "ba_item_wp", "ba_item_cut_route",
                "ba_item_customer_size", "aps_order", "aps_mps", "ims_order_list", "ims_in_list", "ims_out_list",
                "ims_allot_list", "ims_quote", "aps_item_ie", "ba_gst_item_ie_group", "ba_item_std_pack",
                "ba_item_picture", "ba_item_part_size", "ba_item_craft", "ba_item_sizes", "ba_item_colors",
                "ba_item_suit", "ba_item_brand", "ba_item_box", "ba_item_pack", "ba_item_other_cost", "ba_craft_bank")) {
            require(optional(db, "SELECT 1 FROM " + table + " WHERE tenant_id=171 AND item_id=? LIMIT 1 FOR UPDATE", id)
                    == null, "衣智款号仍有引用：" + table);
        }
        require(optional(db, "SELECT 1 FROM ba_item_suit WHERE tenant_id=171 AND sub_item_id=? LIMIT 1 FOR UPDATE", id)
                == null, "衣智款号属于其他套装");
        execute(db, "DELETE FROM ba_item WHERE tenant_id=171 AND id=? AND IFNULL(check_state,0)=0", id);
    }

    /** 不同技术组在衣智分表保存，分组审核则保存在款号。同组变更沿用该组自己的审核保护。 */
    private void techGroup(Connection db, ArchiveRow row, String operator) throws SQLException {
        boolean remove = removing(row), create = "INSERT".equals(row.operation());
        Map<String, Object> image = remove ? row.before() : row.after();
        String item = local(db, "product_item", positive(image.get("item_id")));
        String group = scalar(image.get("group_code"));
        String prefix = switch (group) {
            case "pack" -> "pack";
            case "fee" -> "other_cost";
            case "grade", "fitting" -> "size";
            case "fill" -> "part_fill";
            case "customer", "box", "consumption", "standard", "customs", "wash" -> null;
            default -> throw new IllegalStateException("款号技术组未核实：" + group);
        };
        lockItem(db, item, operator);
        require(create || group.equals(row.before().get("group_code")), "技术资料跨组移动");
        productGrants(db, row, operator, changed(row), Map.of());
        if (row.table().equals("product_item_tech_version")) {
            require(prefix != null, "仅本地管理的技术版本不应提交");
            require(!remove, "技术组版本删除须先核实审核记录");
            String key = positive(image.get("id"));
            String localKey = item + ":" + group;
            if (create) link(db, row.table(), key, localKey);
            else require(localKey.equals(one(db, "SELECT local_key FROM archive_sync_link WHERE " + RECEIPT
                    + " AND kind=? AND source_key=? FOR UPDATE", row.table(), key)), "技术组与款号不符");
            String state = prefix + "_state";
            String audit = prefix.equals("other_cost") ? "other_cost_check" : prefix;
            String actor = audit + "_name", time = audit + "_time";
            boolean approved = flag(image, "approved_flag");
            String old = create ? "0" : scalar(row.before().get("approved_flag"));
            verify(db, "ba_item", item, Map.of(state, old));
            if (verifyOnly(row)) {
                Map<String, String> expected = new LinkedHashMap<>();
                expected.put(actor, approved ? productValue(db, row.table(), "approved_by", actor, positive(image.get("approver_id"))) : null);
                expected.put(time, scalar(image.get("approve_time")));
                verify(db, "ba_item", item, expected);
                return;
            }
            if (old.equals(approved ? "1" : "0")) return;
            String name = approved ? productValue(db, row.table(), "approved_by", actor, positive(image.get("approver_id"))) : null;
            String date = scalar(image.get("approve_time"));
            require(approved == (date != null), "技术组审核资料不全");
            execute(db, "UPDATE ba_item SET " + state + "=?," + actor + "=?," + time
                    + "=? WHERE tenant_id=171 AND id=? AND " + state + "=?", approved ? "1" : "0", name, date, item, old);
            return;
        }
        if (prefix != null && !verifyOnly(row)) {
            one(db, "SELECT id FROM ba_item WHERE tenant_id=171 AND id=? AND IFNULL(" + prefix + "_state,0)=0 FOR UPDATE", item);
        }
        if (group.equals("grade") || group.equals("fitting")) {
            String unit = scalar(image.get("measure_unit"));
            require("cm".equals(unit) || "in".equals(unit), "尺寸单位不明确");
            String actual = optional(db, "SELECT size_unit FROM ba_item WHERE tenant_id=171 AND id=? FOR UPDATE", item);
            String expected = unit.equals("cm") ? "cm" : "英寸";
            if ((actual == null || actual.isBlank()) && !remove && !verifyOnly(row)) {
                execute(db, "UPDATE ba_item SET size_unit=? WHERE tenant_id=171 AND id=?", expected, item);
                verify(db, "ba_item", item, Map.of("size_unit", expected));
            } else {
                require(expected.equals(actual) || unit.equals("cm") && "CM".equals(actual), "与全款尺寸单位不一致");
            }
            require(create || unit.equals(scalar(row.before().get("measure_unit"))), "不能单行更换全款尺寸单位");
        }
        if (group.equals("box") || group.equals("customer") || group.equals("fitting")) {
            boxOrCustomer(db, row, operator, item, group.equals("box"));
            return;
        }
        if (group.equals("consumption")) {
            consumption(db, row, operator, item);
            return;
        }
        if (Set.of("standard", "customs", "wash").contains(group)) {
            productLabels(db, row, operator, item, group);
            return;
        }
        String key = positive(image.get("id"));
        String table = switch (group) {
            case "pack" -> "ba_item_pack";
            case "fee" -> "ba_item_other_cost";
            case "fill" -> "ba_item_part_fill";
            default -> "ba_item_part_size";
        };
        Map<String, String> columns = switch (group) {
            case "pack" -> Map.of("name", "name", "remark", "remarks");
            case "fee" -> Map.of("name", "item", "price", "price", "remark", "group_remark");
            case "fill" -> Map.of("name", "part_name", "fill_rate", "rate");
            default -> Map.of("name", "part_name", "positive_error", "error",
                    "negative_error", "neg_error", "step_before", "pre_rule", "step_after", "next_rule", "remark", "remark");
        };
        require(image.get("picture") == null, "技术资料须先核实文件原件");
        String id = create ? null : local(db, row.table(), key);
        Map<String, String> values = new LinkedHashMap<>();
        values.put("item_id", item);
        values.put("idx", scalar(image.get("sort_order")));
        columns.forEach((field, column) -> values.put(column, scalar(image.get(field))));
        if (create) {
            require(!remove, "已删技术明细须先核对存量");
            id = insertProduct(db, table, values, operator);
            link(db, row.table(), key, id);
        } else {
            Map<String, String> before = new LinkedHashMap<>();
            before.put("item_id", item);
            before.put("idx", scalar(row.before().get("sort_order")));
            columns.forEach((field, column) -> before.put(column, scalar(row.before().get(field))));
            verify(db, table, id, before);
            if (!remove && !before.equals(values)) {
                List<String> args = new ArrayList<>(values.values());
                args.add(id);
                execute(db, "UPDATE " + table + " SET `" + String.join("`=?,`", values.keySet())
                        + "`=? WHERE tenant_id=171 AND id=?", args.toArray(String[]::new));
            }
        }
        if (group.equals("grade") || group.equals("fill")) {
            Map<String, String> parts = group.equals("grade") ? Map.of("measure_value", "ba_item_part_size_list",
                    "step_override", "ba_item_part_size_skip_list", "wash_value", "ba_item_part_size_wash_list",
                    "original_value", "ba_item_part_size_original_list", "customer_value", "ba_item_part_size_customer_list")
                    : Map.of("fill_area", "ba_item_part_fill_list");
            String size = one(db, "SELECT id FROM ba_item_sizes WHERE tenant_id=171 AND item_id=? AND size_code=? FOR SHARE",
                    item, scalar(image.get("style_size")));
            require(create || Objects.equals(image.get("style_size"), row.before().get("style_size")), "技术明细款码改变须核对");
            for (var entry : parts.entrySet()) {
                String child = entry.getValue();
                boolean fill = group.equals("fill");
                Map<String, String> data = new LinkedHashMap<>(Map.of("item_id", item,
                        fill ? "part_fill_id" : "part_size_id", id, "size_id", size));
                String column = fill ? "area" : "size";
                String sourceKey = row.table() + ":" + key;
                if (create) {
                    data.put(column, scalar(image.get(entry.getKey())));
                    String childId = insertProduct(db, child, data, operator);
                    link(db, child, sourceKey, childId);
                    verify(db, child, childId, data);
                } else {
                    String childId = local(db, child, sourceKey);
                    data.put(column, scalar(row.before().get(entry.getKey())));
                    verify(db, child, childId, data);
                    if (remove) execute(db, "DELETE FROM " + child + " WHERE tenant_id=171 AND id=?", childId);
                    else if (changed(row).contains(entry.getKey())) {
                        data.put(column, scalar(image.get(entry.getKey())));
                        execute(db, "UPDATE " + child + " SET " + column + "=? WHERE tenant_id=171 AND id=?",
                                data.get(column), childId);
                        verify(db, child, childId, data);
                    }
                }
            }
        }
        if (remove) execute(db, "DELETE FROM " + table + " WHERE tenant_id=171 AND id=?", id);
        else verify(db, table, id, values);
    }

    private static void materialFlags(Map<String, String> values, Map<String, Object> image) {
        values.put("confirm_state", image.get("confirmed_at") == null ? "0" : "1");
        values.put("state", image.get("approved_at") == null ? "0" : "1");
    }

    /** 色、码只在本款匹配，用料行号与物料主档编号不可混用。 */
    private static void materialCells(Connection db, ArchiveRow row, String mate, String item, String operator)
            throws SQLException {
        for (String dimension : List.of("color", "size")) {
            boolean color = dimension.equals("color");
            String table = "ba_item_mate_" + dimension;
            String key = positive((removing(row) ? row.before() : row.after()).get("id"));
            String field = "style_" + dimension;
            boolean hasOld = row.before().get(field) != null, hasNew = !removing(row) && row.after().get(field) != null;
            if (!hasOld && !hasNew) continue;
            String id = hasOld ? local(db, table, key) : null;
            Map<String, String> old = hasOld ? cellValues(db, row.before(), mate, item, color) : Map.of();
            if (hasOld) verify(db, table, id, old);
            if (!hasNew) {
                execute(db, "DELETE FROM " + table + " WHERE tenant_id=171 AND id=? AND mate_id=?", id, mate);
                if (!removing(row)) refreshMaterialDimension(db, item, mate, dimension);
                continue;
            }
            Map<String, String> next = cellValues(db, row.after(), mate, item, color);
            if (!hasOld) {
                id = insertProduct(db, table, next, operator);
                link(db, table, key, id);
            } else if (!old.equals(next)) {
                List<String> args = new ArrayList<>(next.values());
                args.add(id);
                execute(db, "UPDATE " + table + " SET `" + String.join("`=?,`", next.keySet())
                        + "`=? WHERE tenant_id=171 AND id=?", args.toArray(String[]::new));
            }
            verify(db, table, id, next);
            refreshMaterialDimension(db, item, mate, dimension);
        }
    }

    private static Map<String, String> cellValues(Connection db, Map<String, Object> image, String mate,
                                                   String item, boolean color) throws SQLException {
        String dimension = color ? "color" : "size";
        String line = one(db, "SELECT id FROM ba_item_" + dimension + "s WHERE tenant_id=171 AND item_id=? AND "
                + dimension + "_code=? FOR SHARE", item, scalar(image.get("style_" + dimension)));
        Map<String, String> values = new LinkedHashMap<>(Map.of("item_id", item, "mate_id", mate));
        values.put(color ? "item_color_id" : "size_id", line);
        values.put(color ? "color_code" : "model", scalar(image.get(color ? "color_number" : "spec_name")));
        values.put(color ? "size_qty" : "qty", scalar(image.get("quantity")));
        values.put(color ? "wast_rate" : "wast", scalar(image.get("loss_rate")));
        return values;
    }

    /** 箱规和量体单在衣智各分两表，一条来源明细须同时保存表头及其尺码或尺寸原文。 */
    private void boxOrCustomer(Connection db, ArchiveRow row, String operator, String item, boolean box) throws SQLException {
        boolean create = row.operation().equals("INSERT"), remove = removing(row);
        require(!create || !remove, "已删箱规和量体单须先核实存量");
        Map<String, Object> image = remove ? row.before() : row.after();
        String key = positive(image.get("id"));
        String table = box ? "ba_item_box" : "ba_item_customer_size";
        String detail = table + "_list";
        String id = create ? null : local(db, row.table(), key);
        String child = create ? null : local(db, detail, key);
        for (boolean previous : List.of(true, false)) {
            if (previous && create || !previous && (remove || verifyOnly(row))) continue;
            Map<String, Object> sourceRow = previous ? row.before() : image;
            Map<String, String> head = new LinkedHashMap<>(Map.of("item_id", item));
            Map<String, String> cell = new LinkedHashMap<>(head);
            if (box) {
                String scheme = scalar(sourceRow.get("scheme_name"));
                require(scheme != null && !scheme.isBlank(), "箱规方案缺少原文");
                String boxId = local(db, "product_item_box_scheme", scheme);
                one(db, "SELECT id FROM ba_box WHERE tenant_id=171 AND id=? FOR SHARE", boxId);
                head.put("box_id", boxId);
                head.put("unit", "cm");
                BigDecimal volume = BigDecimal.ONE;
                for (String dimension : List.of("length", "width", "height")) {
                    String value = scalar(sourceRow.get("box_" + dimension));
                    head.put(dimension, value);
                    volume = volume == null || value == null ? null : volume.multiply(new BigDecimal(value));
                }
                head.put("volume", volume == null ? null : volume.toPlainString());
                head.put("nw", scalar(sourceRow.get("net_weight")));
                cell.put("box_id", boxId);
                cell.put("size_id", one(db, "SELECT id FROM ba_item_sizes WHERE tenant_id=171 AND item_id=? AND size_code=? FOR SHARE",
                        item, scalar(sourceRow.get("style_size"))));
                cell.put("box_number", scalar(sourceRow.get("pieces")));
            } else {
                head.put("name", scalar(sourceRow.get("person_name")));
                head.put("employee_code", scalar(sourceRow.get("person_code")));
                boolean fitting = "fitting".equals(sourceRow.get("group_code"));
                if (fitting) {
                    require(sourceRow.get("department_name") == null, "量体部门名称缺少可还原的对应");
                    head.put("idx", scalar(sourceRow.get("sort_order")));
                } else head.put("idx", scalar(sourceRow.get("internal_cut_no")));
                for (String field : List.of("match_no", "dept_no", "cut_no", "sex", "deploy", "remark")) {
                    head.put(field, scalar(sourceRow.get(field)));
                }
                cell.put("part_size_id", one(db, "SELECT id FROM ba_item_part_size WHERE tenant_id=171 AND item_id=?"
                        + " AND part_name=? FOR SHARE", item, scalar(sourceRow.get("name"))));
                cell.put("size_value", scalar(sourceRow.get(fitting ? "measure_value" : "size_text")));
            }
            if (!previous) {
                id = saveProductRow(db, table, row.table(), key, id, head, operator);
            }
            cell.put(box ? "item_box_id" : "customer_size_id", id);
            if (!previous) child = saveProductRow(db, detail, detail, key, child, cell, operator);
            verify(db, table, id, head);
            verify(db, detail, child, cell);
        }
        if (remove) {
            execute(db, "DELETE FROM " + detail + " WHERE tenant_id=171 AND item_id=? AND id=?", item, child);
            execute(db, "DELETE FROM " + table + " WHERE tenant_id=171 AND item_id=? AND id=?", item, id);
        }
    }

    private static String saveProductRow(Connection db, String table, String kind, String key, String id,
                                         Map<String, String> values, String operator) throws SQLException {
        if (id == null) {
            id = insertProduct(db, table, values, operator);
            link(db, kind, key, id);
        } else {
            List<String> args = new ArrayList<>(values.values());
            args.add(id);
            execute(db, "UPDATE " + table + " SET `" + String.join("`=?,`", values.keySet())
                    + "`=? WHERE tenant_id=171 AND id=?", args.toArray(String[]::new));
        }
        return id;
    }

    private static void refreshMaterialDimension(Connection db, String item, String mate, String dimension) throws SQLException {
        execute(db, "UPDATE ba_item_mate SET diff_" + dimension + "=EXISTS(SELECT 1 FROM ba_item_mate_" + dimension
                + " WHERE tenant_id=171 AND item_id=? AND mate_id=?) WHERE tenant_id=171 AND item_id=? AND id=?",
                item, mate, item, mate);
    }

    /** 衣智差色、差码各以款用料和对应款色或款码为唯一键，不能把多套方案合为一条。 */
    private void consumption(Connection db, ArchiveRow row, String operator, String item) throws SQLException {
        boolean create = row.operation().equals("INSERT"), remove = removing(row);
        Map<String, Object> image = remove ? row.before() : row.after();
        String key = positive(image.get("id"));
        String mate = local(db, "product_item_material", positive(image.get("material_line_id")));
        String type = one(db, "SELECT mate_type FROM ba_item_mate WHERE tenant_id=171 AND item_id=? AND id=?"
                + (verifyOnly(row) ? "" : " AND IFNULL(state,0)=0") + " FOR UPDATE", item, mate);
        require(Set.of("1", "2").contains(type), "款号用料类型错误");
        productGrants(db, row, operator, Set.of(type.equals("1") ? "fabricBomEdit" : "accessBomEdit"), Map.of());
        require(create || Objects.equals(row.before().get("material_line_id"), image.get("material_line_id")),
                "改挂款号用料须核实原对应");
        require(image.get("style_color") != null || image.get("style_size") != null, "用量缺少款色或款码");
        for (String dimension : List.of("color", "size")) {
            String field = "style_" + dimension;
            if (!create) require(Objects.equals(row.before().get(field), image.get(field)), "用量款色或款码变化须先核对");
            if (image.get(field) == null) continue;
            boolean color = dimension.equals("color");
            String table = "ba_item_mate_" + dimension;
            String sourceId = row.table() + ":" + key;
            String id = create ? null : local(db, table, sourceId);
            for (boolean previous : List.of(true, false)) {
                if (previous && create || !previous && (remove || verifyOnly(row))) continue;
                Map<String, Object> sourceRow = previous ? row.before() : image;
                Map<String, String> values = cellValues(db, sourceRow, mate, item, color);
                values.put("price", scalar(sourceRow.get("price")));
                values.put(color ? "remark" : "remarks1", scalar(sourceRow.get("remark")));
                if (!previous) id = saveProductRow(db, table, table, sourceId, id, values, operator);
                verify(db, table, id, values);
            }
            if (remove) execute(db, "DELETE FROM " + table + " WHERE tenant_id=171 AND id=? AND mate_id=?", id, mate);
            if (!verifyOnly(row)) refreshMaterialDimension(db, item, mate, dimension);
        }
    }

    /** 标准配置包、报关和洗标使用独立分类及国家对照；不按展示名称认领衣智档案。 */
    private void productLabels(Connection db, ArchiveRow row, String operator, String item, String group) throws SQLException {
        boolean create = row.operation().equals("INSERT"), remove = removing(row);
        require(!create || !remove, "已删技术资料须核对存量");
        String key = positive((remove ? row.before() : row.after()).get("id"));
        String table = switch (group) {
            case "standard" -> "ba_item_std_pack";
            case "customs" -> "ba_item_customs";
            default -> "ba_item_wash_mark";
        };
        String id = create ? null : local(db, table, key);
        for (boolean previous : List.of(true, false)) {
            if (previous && create || !previous && (remove || verifyOnly(row))) continue;
            Map<String, Object> image = previous ? row.before() : row.after();
            Map<String, String> values = new LinkedHashMap<>(Map.of("item_id", item));
            String color = scalar(image.get("style_color"));
            if (group.equals("standard")) {
                String category = local(db, "product_item_std_pack_category", scalar(image.get("scheme_name")));
                one(db, "SELECT id FROM ba_item_std_pack_category WHERE tenant_id=171 AND id=? FOR SHARE", category);
                values.put("category_id", category);
                String parent = "-1", owner = item;
                if (image.get("pack_part_id") != null) {
                    String part = local(db, "product_set_part", positive(image.get("pack_part_id")));
                    owner = one(db, "SELECT sub_item_id FROM ba_item_suit WHERE tenant_id=171 AND item_id=? AND id=? FOR SHARE",
                            item, part);
                    lockItem(db, owner, operator);
                    parent = one(db, "SELECT p.id FROM ba_item_std_pack p JOIN ba_item_colors c ON c.tenant_id=p.tenant_id"
                            + " AND c.item_id=p.item_id AND c.id=p.item_color_id WHERE p.tenant_id=171 AND p.item_id=?"
                            + " AND p.category_id=? AND p.parent_id=-1 AND c.color_code=? FOR UPDATE", item, category, color);
                    one(db, "SELECT source_key FROM archive_sync_link WHERE " + RECEIPT
                            + " AND kind='ba_item_std_pack' AND local_key=? FOR SHARE", parent);
                }
                values.put("item_id", owner);
                values.put("parent_id", parent);
                values.put("item_color_id", one(db, "SELECT id FROM ba_item_colors WHERE tenant_id=171 AND item_id=?"
                        + " AND color_code=? FOR SHARE", owner, color));
                values.put("price", scalar(image.get("price")));
                values.put("issue_qty", scalar(image.get("issue_qty")));
                require(create || Objects.equals(row.before().get("scheme_name"), image.get("scheme_name"))
                        && Objects.equals(row.before().get("pack_part_id"), image.get("pack_part_id")), "标准配置包不得改挂分类或子款");
            } else {
                values.put("idx", scalar(image.get("sort_order")));
                String country = image.get("country") == null ? null : local(db, "product_item_country", scalar(image.get("country")));
                if (country != null) one(db, "SELECT id FROM ba_country WHERE tenant_id=171 AND id=? FOR SHARE", country);
                if (group.equals("customs")) {
                    values.put("country_region_id", country);
                    values.put("country_code", one(db, "SELECT short_code FROM ba_country WHERE tenant_id=171 AND id=? FOR SHARE", country));
                    values.put("tariff_no", scalar(image.get("code")));
                    values.put("customs_product_name", scalar(image.get("name")));
                    values.put("customs_product_name_en", scalar(image.get("english_name")));
                    values.put("item_color_codes", color == null ? "" : color);
                    values.put("item_color_names", color == null ? "" : one(db,
                            "SELECT color_name FROM ba_item_colors WHERE tenant_id=171 AND item_id=? AND color_code=? FOR SHARE",
                            item, color));
                    for (String field : List.of("customs_unit", "tag_rate", "formula")) values.put(field, scalar(image.get(field)));
                } else {
                    require(image.get("picture") == null, "洗标图示缺少已核实的文件原件");
                    values.put("country_id", country);
                    for (String field : List.of("name", "code", "remark")) values.put(field, scalar(image.get(field)));
                }
            }
            if (!previous) id = saveProductRow(db, table, table, key, id, values, operator);
            verify(db, table, id, values);
            if (group.equals("wash") && image.get("wash_symbol") != null) {
                String detail = "ba_item_wash_mark_list";
                Map<String, String> line = Map.of("item_wash_mark_id", id, "idx", "1", "name", scalar(image.get("wash_symbol")));
                String child = create || row.before().get("wash_symbol") == null ? null : local(db, detail, key);
                if (!previous) child = saveProductRow(db, detail, detail, key, child, line, operator);
                verify(db, detail, child, line);
                if (previous && (remove || row.after().get("wash_symbol") == null)) {
                    execute(db, "DELETE FROM ba_item_wash_mark_list WHERE tenant_id=171 AND id=? AND item_wash_mark_id=?", child, id);
                }
            }
        }
        if (remove) {
            if (group.equals("standard")) require(optional(db, "SELECT id FROM ba_item_std_pack WHERE tenant_id=171"
                    + " AND parent_id=? LIMIT 1 FOR UPDATE", id) == null, "配置包仍有子款");
            if (group.equals("wash")) require(optional(db, "SELECT id FROM ba_item_wash_mark_list WHERE tenant_id=171"
                    + " AND item_wash_mark_id=? LIMIT 1 FOR UPDATE", id) == null, "洗标仍有图示");
            execute(db, "DELETE FROM " + table + " WHERE tenant_id=171 AND id=?", id);
        }
    }

    /** 与 BaSkuDAO.deleteById 一致：冻结引用，删除后重算本款各关联行的生成标记。 */
    private static void deleteSku(Connection db, String id, String item, String operator) throws SQLException {
        require(optional(db, "SELECT 1 FROM archive_sync_link WHERE " + RECEIPT + " AND kind='product_set_sku'"
                + " AND local_key NOT LIKE 'deleted:%' AND (local_key LIKE CONCAT(?,':%') OR local_key LIKE CONCAT('%:',?))"
                + " LIMIT 1 FOR UPDATE", id, id) == null, "规格仍被套装引用");
        for (String table : List.of("ims_in_list", "ims_out_list", "mes_customer_sku")) {
            require(optional(db, "SELECT 1 FROM " + table + " WHERE tenant_id=171 AND sku_id=? LIMIT 1 FOR UPDATE", id)
                    == null, "规格已被引用：" + table);
        }
        execute(db, "DELETE FROM ba_sku WHERE tenant_id=171 AND id=? AND item_id=? AND item_check_state=0"
                + " AND price_state=0 AND is_delete=0", id, item);
        for (String detail : List.of("colors", "sizes", "suit")) {
            String match = switch (detail) {
                case "colors" -> "s.color_id=d.id";
                case "sizes" -> "s.size_id=d.id";
                default -> "s.sub_item_code=d.code";
            };
            try (PreparedStatement statement = db.prepareStatement("UPDATE ba_item_" + detail + " d SET is_gen_sku="
                    + "CASE WHEN EXISTS(SELECT 1 FROM ba_sku s WHERE s.tenant_id=d.tenant_id AND s.item_id=d.item_id AND "
                    + match + ") THEN 1 ELSE NULL END WHERE d.tenant_id=171 AND d.item_id=?")) {
                statement.setString(1, item);
                statement.executeUpdate();
                require(statement.getWarnings() == null, "规格生成状态更新异常");
            }
        }
        execute(db, "UPDATE ba_item SET is_gen_sku=EXISTS(SELECT 1 FROM ba_sku WHERE tenant_id=171 AND item_id=?),"
                + "modify_user_id=?,modify_time=NOW() WHERE tenant_id=171 AND id=?", item, operator, item);
    }

    /** 仅删除无引用的产品资料。衣智原有的级联行必须先逐条核对，不能借主档删除未同步的资料。 */
    private static void checkProductReferences(Connection db, String table, String id) throws SQLException {
        if (Set.of("ba_color_category", "ba_craft_category").contains(table)) {
            one(db, "SELECT id FROM " + table + " WHERE tenant_id=171 AND id=? AND treeid<>'1' FOR UPDATE", id);
        }
        List<String> references = switch (table) {
            case "ba_item_style" -> List.of("ba_item.item_type_id");
            case "ba_brand" -> List.of("ba_item_brand.brand_id");
            case "ba_standard" -> List.of("ba_item.standard_id", "ba_item_mate.standard_id");
            case "ba_part" -> List.of("ba_item.part_id");
            case "ba_color" -> List.of("ba_wp_price.color_id", "ba_item_colors.color_id");
            case "ba_color_category" -> List.of("ba_color_category.parent_id", "ba_color.category_id");
            case "ba_size_group" -> List.of("ba_item.size_id", "ba_size_group_list.size_group_id",
                    "ba_item_suit.size_group_id", "ba_size_part_category.size_group_id");
            case "ba_size_group_list" -> List.of("ba_wp_price.size_id", "ba_item_sizes.size_id", "ba_item.base_size_id",
                    "ba_size_part_category.base_size_id", "ba_size_part_list.size_id", "ba_size_part_skip_list.size_id");
            case "ba_size_part" -> List.of("ba_item_part_size.part_id", "ba_size_part_list.part_size_id",
                    "ba_size_part_skip_list.part_size_id");
            case "ba_size_part_category" -> List.of("ba_size_part_category.parent_id", "ba_size_part.category_id");
            case "ba_craft_category" -> List.of("ba_craft_category.parent_id", "ba_craft.category_id");
            case "ba_item_colors" -> List.of("ba_sku.color_id", "ba_item_suit_color.item_color_id",
                    "ba_item_mate_color.item_color_id", "ba_item_mate_process_color.item_color_id", "ba_item_std_pack.item_color_id");
            case "ba_item_sizes" -> List.of("ba_sku.size_id", "ba_item_suit_size.item_size_id", "ba_item_mate_size.size_id");
            case "ba_item_suit" -> List.of("ba_item_suit_color.suit_id", "ba_item_suit_size.suit_id");
            case "ba_item_mate" -> List.of("ba_item_mate_color.mate_id", "ba_item_mate_size.mate_id",
                    "ba_item_mate_country.mate_id", "ba_item_mate_part.mate_id", "ba_item_mate_price.mate_id",
                    "ba_item_mate_process.item_mate_id", "ba_item_mate_process_color.item_mate_id",
                    "ba_item_mate.process_mate_id", "ba_item_mate.main_item_mate_id");
            case "ba_item_brand", "ba_craft", "ba_size_translate" -> List.of();
            default -> throw new IllegalStateException("产品删除须先核实业务引用：" + table);
        };
        for (String field : references) {
            int dot = field.indexOf('.');
            require(optional(db, "SELECT 1 FROM " + field.substring(0, dot) + " WHERE tenant_id=171 AND "
                    + field.substring(dot + 1) + "=? LIMIT 1 FOR UPDATE", id) == null, "产品资料仍被引用：" + field);
        }
        if (table.equals("ba_standard") || table.equals("ba_part")) {
            String list = table.equals("ba_standard") ? "standard_ids" : "part_ids";
            require(optional(db, "SELECT 1 FROM ba_item WHERE tenant_id=171 AND FIND_IN_SET(?," + list
                    + ") LIMIT 1 FOR UPDATE", id) == null, "款号仍引用：" + list);
        }
    }

    /** 内建子款由衣智套装行承载，不能另建独立款号，也不能将套装行号当作款号主键。 */
    private void embeddedPart(Connection db, ArchiveRow part, ArchiveRow child, String operator) throws SQLException {
        ArchiveRow action = part == null ? child : part;
        boolean create = "INSERT".equals(action.operation()), remove = removing(action);
        if (create || remove) {
            require(part != null && child != null && part.operation().equals(child.operation())
                    && removing(child) == remove && !(create && remove), "内建子款增删须与套装关系同笔");
        }
        Map<String, Object> member = child == null ? Map.of() : remove ? child.before() : child.after();
        Map<String, Object> image = part == null ? Map.of() : remove ? part.before() : part.after();
        String key = positive(child == null ? image.get("child_item_id") : member.get("id"));
        String owner = positive(part == null ? member.get("owner_set_id") : image.get("set_item_id"));
        String item = local(db, "product_item", owner);
        lockItem(db, item, operator);
        String id = create ? null : local(db, "product_item_embedded", key);
        Map<String, String> old = new LinkedHashMap<>(), next = new LinkedHashMap<>();
        next.put("item_id", item);
        next.put("sub_item_id", null);
        if (part != null) {
            productGrants(db, part, operator, changed(part), Map.of());
            if (!create) {
                require(id.equals(local(db, "product_set_part", positive(image.get("id"))))
                        && owner.equals(positive(part.before().get("set_item_id"))), "内建子款套装归属不符");
            }
            for (var field : catalog.fields("product_set_part").entrySet()) {
                if (Set.of("child_item_id", "set_item_id").contains(field.getKey())) continue;
                if (!create) old.put(field.getValue(), scalar(part.before().get(field.getKey())));
                next.put(field.getValue(), scalar(image.get(field.getKey())));
            }
        } else {
            productGrant(db, operator, "baItem", "edit");
            productGrant(db, operator, "baItem", "suitEdit");
        }
        if (child != null) {
            require(owner.equals(positive(member.get("owner_set_id"))) && (create || !"INSERT".equals(child.operation()))
                    && removing(child) == remove, "内建子款与主款不匹配");
            productGrants(db, child, operator, changed(child), Map.of());
            for (String field : changed(child)) {
                if (Set.of("code", "name", "owner_set_id", "department_id").contains(field)) continue;
                require(create && (member.get(field) == null || field.endsWith("_flag")
                        && "0".equals(scalar(member.get(field)))), "内建子款无法无损保存：" + field);
            }
            for (String field : List.of("code", "name")) {
                if (!create) old.put(field, scalar(child.before().get(field)));
                String text = scalar(member.get(field));
                require(text != null && !text.isBlank(), "内建子款缺少编码或名称");
                next.put(field, text);
            }
            require(optional(db, "SELECT 1 FROM ba_item_suit WHERE tenant_id=171 AND item_id=? AND code=?"
                    + " AND id<>? LIMIT 1 FOR UPDATE", item, next.get("code"), create ? "0" : id) == null, "套装子款编码重复");
        }
        if (create) {
            id = insertProduct(db, "ba_item_suit", next, operator);
            link(db, "product_set_part", positive(image.get("id")), id);
            link(db, "product_item_embedded", key, id);
        } else {
            old.put("item_id", item);
            old.put("sub_item_id", null);
            verify(db, "ba_item_suit", id, old);
            one(db, "SELECT id FROM ba_item_suit WHERE tenant_id=171 AND id=? AND IFNULL(is_gen_sku,0)=0"
                    + " AND next_item_id IS NULL AND (out_tenant_id IS NULL OR out_tenant_id=171) FOR UPDATE", id);
            if (remove) {
                checkProductReferences(db, "ba_item_suit", id);
                execute(db, "DELETE FROM ba_item_suit WHERE tenant_id=171 AND item_id=? AND id=?", item, id);
            } else {
                next.entrySet().removeIf(e -> Objects.equals(old.get(e.getKey()), e.getValue()));
                require(!next.isEmpty(), "内建子款缺少可写变更");
                List<String> args = new ArrayList<>(next.values());
                args.add(id);
                execute(db, "UPDATE ba_item_suit SET `" + String.join("`=?,`", next.keySet())
                        + "`=? WHERE tenant_id=171 AND id=?", args.toArray(String[]::new));
            }
        }
        if (!remove) verify(db, "ba_item_suit", id, next);
        if (create || remove) refreshProduct(db, "ba_item_suit", item);
    }

    /** 同一前后像只使用已有的原值核验分支，不可产生写入。 */
    private static boolean verifyOnly(ArchiveRow row) {
        return row.before().equals(row.after());
    }

    /** 存量行是当前事实，不是新增指令。已对照行只核实，缺失不能自动重建。 */
    private ArchiveRow snapshotProduct(Connection db, ArchiveRow row, String operator) throws SQLException {
        require("INSERT".equals(row.operation()), "产品存量行类型不符");
        String kind = row.table(), table = PRODUCT_TABLES.get(kind);
        Map<String, Object> image = row.after();
        if (!image.containsKey("id")) {
            require(!removing(row), "缺少可核实的存量删除键：" + kind);
            return row;
        }
        String key = positive(image.get("id"));
        String identity = image.get("owner_set_id") == null ? kind : "product_item_embedded";
        String lookupKey = key;
        if ("product_item_tech_line".equals(kind)) {
            identity = switch (scalar(image.get("group_code"))) {
                case "standard" -> "ba_item_std_pack";
                case "customs" -> "ba_item_customs";
                case "wash" -> "ba_item_wash_mark";
                case "consumption" -> image.get("style_color") == null ? "ba_item_mate_size" : "ba_item_mate_color";
                default -> kind;
            };
            if ("consumption".equals(image.get("group_code"))) lookupKey = kind + ":" + key;
        }
        String id = optional(db, "SELECT local_key FROM archive_sync_link WHERE " + RECEIPT
                + " AND kind=? AND source_key=? FOR UPDATE", identity, lookupKey);
        if (id == null && !removing(row)) return row;
        if (Set.of("product_item_customer", "product_item_factory").contains(kind) && removing(row)) {
            String item = local(db, "product_item", positive(image.get("item_id")));
            lockItem(db, item, operator);
            boolean factory = "product_item_factory".equals(kind);
            String partner = factory ? resolve(db, "factory_id", positive(image.get("factory_id")))
                    : productReference(db, CUSTOMER, positive(image.get("customer_id")));
            require(id == null || id.equals(item + ":" + partner), "已删往来单位归属不符");
            String column = factory ? "factory_id" : "customer_ids";
            List<String> others = split(optional(db, "SELECT " + column + " FROM ba_item WHERE tenant_id=171 AND id=? FOR UPDATE", item));
            if (!others.contains(partner) && (factory || !partner.equals(optional(db,
                    "SELECT customer_id FROM ba_item WHERE tenant_id=171 AND id=? FOR UPDATE", item)))) return null;
            require(id != null, "已删往来单位仍有未对应的目标关系");
            var active = new LinkedHashMap<>(image);
            active.put("deleted", "0");
            return new ArchiveRow(kind, "DELETE", active, Map.of());
        }
        if ("product_item_embedded".equals(identity)) {
            require(id != null, "已删内建子款缺少对应");
            if (removing(row)) return new ArchiveRow(kind, "DELETE", image, Map.of());
            String item = local(db, "product_item", positive(image.get("owner_set_id")));
            lockItem(db, item, operator);
            Map<String, String> expected = new LinkedHashMap<>();
            expected.put("item_id", item);
            expected.put("sub_item_id", null);
            expected.put("code", scalar(image.get("code")));
            expected.put("name", scalar(image.get("name")));
            verify(db, "ba_item_suit", positive(id), expected);
            return null;
        }
        if ("product_set_part".equals(kind) && id != null) {
            String embeddedId = optional(db, "SELECT local_key FROM archive_sync_link WHERE " + RECEIPT
                    + " AND kind='product_item_embedded' AND source_key=? FOR UPDATE", positive(image.get("child_item_id")));
            if (embeddedId != null) {
                require(id.equals(embeddedId), "套装与内建子款对应不一致");
                if (removing(row)) return new ArchiveRow(kind, "DELETE", image, Map.of());
                var fields = new LinkedHashSet<>(image.keySet());
                fields.remove("child_item_id");
                var expected = productValues(db, kind, image, fields);
                expected.put("sub_item_id", null);
                lockItem(db, expected.get("item_id"), operator);
                verify(db, "ba_item_suit", positive(id), expected);
                return null;
            }
        }
        if (id != null && Set.of("product_item_customer", "product_item_factory", "product_item_tech_version",
                "product_item_tech_line", "product_set_sku", "product_size_part_value").contains(kind)) {
            if (removing(row)) return new ArchiveRow(kind, "DELETE", image, Map.of());
            return new ArchiveRow(kind, "UPDATE", image, image);
        }
        require(table != null && identity.equals(kind), "专用产品明细须核对存量对应：" + kind);
        if (id != null) {
            id = positive(id);
            String actual = optional(db, "SELECT id FROM " + table + " WHERE tenant_id=171 AND id=? FOR UPDATE", id);
            if (!removing(row)) {
                require(actual != null, "存量对应目标缺失：" + kind);
                Map<String, String> values = productValues(db, kind, image, image.keySet());
                require(!values.isEmpty(), "存量缺少可核对的共同字段：" + kind);
                productPermission(db, table, id, values, operator);
                if (table.equals("ba_sku")) skuDetails(db, image, values, false, operator);
                if (table.equals("ba_item_mate")) {
                    productGrants(db, row, operator, image.keySet(), values);
                    materialFlags(values, image);
                    for (String dimension : List.of("color", "size")) {
                        String detail = "ba_item_mate_" + dimension;
                        if (image.get("style_" + dimension) != null) {
                            verify(db, detail, local(db, detail, key),
                                    cellValues(db, image, id, values.get("item_id"), dimension.equals("color")));
                        } else require(optional(db, "SELECT local_key FROM archive_sync_link WHERE " + RECEIPT
                                + " AND kind=? AND source_key=? FOR UPDATE", detail, key) == null, "存量用料有额外色码");
                    }
                }
                verify(db, table, id, values);
                return null;
            }
            if (actual != null) return new ArchiveRow(kind, "DELETE", image, Map.of());
        }
        // 对照残留但原目标已删，仍须排除业务键被其他行占用。明细只在已核实的所属档案内查询。
        String field = switch (kind) {
            case "product_sku" -> "barcode";
            case "product_style", "product_standard", "product_pattern" -> "name";
            case "product_item_brand" -> "brand_id";
            case "product_set_part" -> "child_item_id";
            case "product_item_material" -> "material_id";
            case "product_size_translate" -> "size_code";
            default -> "code";
        };
        String column = catalog.fields(kind).get(field);
        String raw = scalar(image.get(field));
        require(column != null && raw != null && !raw.isBlank(), "已删存量缺少可核实的业务键：" + kind);
        String value = productValue(db, kind, field, column, raw);
        String condition = table.equals("ba_item") ? "REPLACE(TRIM(code),CHAR(9),'')=REPLACE(TRIM(?),CHAR(9),'')" : column + "=?";
        List<String> args = new ArrayList<>(List.of(value));
        String owner = switch (kind) {
            case "product_size" -> "group_id";
            case "product_set_part" -> "set_item_id";
            default -> kind.startsWith("product_item_") ? "item_id" : null;
        };
        if (owner != null) {
            String parent = catalog.fields(kind).get(owner);
            condition += " AND " + parent + "=?";
            args.add(productValue(db, kind, owner, parent, positive(image.get(owner))));
        }
        require(optional(db, "SELECT 1 FROM " + table + " WHERE tenant_id=171 AND " + condition
                + " LIMIT 1 FOR UPDATE", args.toArray(String[]::new)) == null, "已删存量仍有目标记录：" + kind);
        return null;
    }

    /** 衣智每个款号品牌共用一个品牌款号。必须由同一笔提交覆盖该关系下全部规格。 */
    private void changeBrandCode(Connection db, String line, List<ArchiveRow> rows, String operator) throws SQLException {
        ArchiveRow first = rows.get(0);
        String owner = positive(first.after().get("item_id"));
        String item = local(db, "product_item", owner);
        lockItem(db, item, operator);
        productGrant(db, operator, "baItem", "edit");
        String relation = local(db, "product_item_brand", line);
        String brand = one(db, "SELECT brand_id FROM ba_item_brand WHERE tenant_id=171 AND item_id=? AND id=? FOR UPDATE",
                item, relation);
        permission(db, brand, operator, "SELECT brand,operable FROM sm_user_brand", "brand");
        require(relation.equals(one(db, "SELECT id FROM ba_item_brand WHERE tenant_id=171 AND item_id=?"
                + " AND brand_id=? FOR UPDATE", item, brand)), "本款品牌关系不唯一");
        String code = one(db, "SELECT code FROM ba_brand WHERE tenant_id=171 AND id=? FOR SHARE", brand);
        require(!code.isBlank() && brand.equals(one(db, "SELECT id FROM ba_brand WHERE tenant_id=171 AND code=? FOR SHARE", code)),
                "规格品牌编码无法唯一还原");
        String before = scalar(first.before().get("brand_item_code")), after = scalar(first.after().get("brand_item_code"));
        Map<String, String> values = new LinkedHashMap<>();
        values.put("brand_item_code", before);
        verify(db, "ba_item_brand", relation, values);
        Set<String> submitted = new LinkedHashSet<>();
        for (ArchiveRow row : rows) {
            require(owner.equals(positive(row.before().get("item_id"))) && owner.equals(positive(row.after().get("item_id")))
                    && line.equals(positive(row.before().get("item_brand_id")))
                    && Objects.equals(before, scalar(row.before().get("brand_item_code")))
                    && Objects.equals(after, scalar(row.after().get("brand_item_code"))), "同款同品牌的规格品牌款号不一致");
            require(submitted.add(local(db, "product_sku", positive(row.after().get("id")))), "规格重复修改品牌款号");
        }
        try (PreparedStatement query = db.prepareStatement("SELECT id,is_delete FROM ba_sku WHERE tenant_id=171"
                + " AND item_id=? AND brand_code=? FOR UPDATE")) {
            bind(query, item, code);
            try (ResultSet result = query.executeQuery()) {
                while (result.next()) {
                    require("0".equals(result.getString(2)) && submitted.remove(result.getString(1)),
                            "品牌款号仍有未同笔修改的共享规格");
                }
            }
        }
        require(submitted.isEmpty(), "规格与本款品牌关系不符");
        execute(db, "UPDATE ba_item_brand SET brand_item_code=?,modify_user_id=? WHERE tenant_id=171 AND item_id=? AND id=?",
                after, operator, item, relation);
        values.put("brand_item_code", after);
        verify(db, "ba_item_brand", relation, values);
        refreshProduct(db, "ba_item_brand", item);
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
        lockItem(target, item, operator);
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
        productGrants(target, row, operator, changes, after);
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

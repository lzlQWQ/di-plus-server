package com.diluxue.diplus.sync;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 双向作业共用一份字段清单。页面仅用于确认覆盖面，不作为事件来源。
 * @author lzl
 * @since 2026/12/29
 */
final class ArchiveCatalog {
    /** 监控接收事务，避免本地合并或明细被误回传。 */
    static final String RECEIPT = "archive_sync_receipt";
    /** 唯一参与配对的衣智企业。 */
    static final String TENANT = "171";
    /** 来源方只有 DiPlus 时存在的多行操作记录。 */
    static final String ACTION = "archive_sync_action";
    /** 衣智保存后会在同一事务中删除名称为空的套装颜色、尺码。 */
    private static final Set<String> SUIT_AXES = Set.of("ba_item_suit_color", "ba_item_suit_size");
    /** 主档可能回填默认选项，颜色明细可能先保存再调整顺序。 */
    private static final Set<String> COALESCE = Set.of("ba_mate", "material_item", "ba_customer",
            "customer_archive", "ba_mate_colors", "product_item", "ba_item", "product_sku", "ba_sku");
    /** 按源表定位本次产品档案的接收类型，共用主表仅投递一次。 */
    private final Map<String, String> productSources = new LinkedHashMap<>(), productTargets = new LinkedHashMap<>();
    /** 字段名只从随包发布的清单取得。 */
    private final Map<String, Set<String>> columns = new HashMap<>();
    /** 仅接受清单中登记的动态资源。 */
    private final Set<String> resources;
    /** 共用表区分档案和其他业务的行条件。 */
    private final JsonNode match;
    /** 从 DiPlus 到衣智的显式列对照。 */
    private final Map<String, Map<String, String>> pairs = new HashMap<>();
    /** 按源库登记，未列入的表不会进入作业。 */
    private final Set<String> diPlus = new HashSet<>(), yizhi = new HashSet<>();

    /** 流程：读内置清单 -> 剔除仅本地保存的资料 -> 登记两边业务列、行条件和控制表。 */
    ArchiveCatalog() throws IOException {
        // 装载失败时禁止以全库或空表代替。
        try (InputStream input = ArchiveCatalog.class.getResourceAsStream("/archive-tables.json")) {
            // 使用发布包内的配置，运行参数不能扩展写入范围。
            JsonNode root = new ObjectMapper().readTree(Objects.requireNonNull(input));
            match = root.required("match");
            resources = names(root.required("resources"));
            root.required("tables").fields().forEachRemaining(entry -> {
                // 本端独有数据不触发另一端写入。
                JsonNode rule = entry.getValue();
                if (rule.path("localOnly").asBoolean()) {
                    return;
                }
                String table = entry.getKey();
                diPlus.add(table);
                columns.put(table, names(rule.required("columns")));
                // 款号分类和款工艺路线各有独立任务；同表的版单由行条件排除。
                if (table.startsWith("product_") && !table.equals("product_category") && !table.startsWith("product_item_route")) {
                    productTargets.put(table, table);
                    rule.required("cy").forEach(source -> {
                        // 衣智套装组成独立维护；款号、图片等一对多去向由主记录解释。
                        String name = source.asText();
                        if (!name.equals("ba_item_wp") && !name.equals("ba_item_part_set")) {
                            productSources.put(name, switch (name) {
                                case "ba_item" -> "product_item";
                                case "ba_item_picture" -> "product_item_image";
                                default -> table;
                            });
                        }
                    });
                }
                if (rule.has("fields")) {
                    // 显式字段映射不依赖驼峰或同名猜测。
                    Map<String, String> fields = new LinkedHashMap<>();
                    rule.get("fields").fields().forEachRemaining(f -> fields.put(f.getKey(), f.getValue().asText()));
                    pairs.put(table, Map.copyOf(fields));
                }
                if (rule.has("colorFields")) {
                    // DiPlus 物料上的颜色数组对应衣智多条颜色明细，按行号分别登记对照。
                    Map<String, String> fields = new LinkedHashMap<>();
                    rule.get("colorFields").fields().forEachRemaining(f -> fields.put(f.getKey(), f.getValue().asText()));
                    pairs.put("material_item_color", Map.copyOf(fields));
                }
            });
            // 衣智的全局字典类型不属于单个企业，不能直接从全局下发。
            root.required("yizhi").fields().forEachRemaining(entry -> {
                if (!entry.getKey().equals("ba_dict")) {
                    yizhi.add(entry.getKey());
                    columns.put(entry.getKey(), names(entry.getValue()));
                }
            });
            diPlus.add(ACTION);
            diPlus.add(RECEIPT);
            yizhi.add(RECEIPT);
        }
    }

    /** 按源库取产品路由；订阅、快照与交付必须使用相同的范围。 */
    Map<String, String> productTables(String database) {
        return switch (database) {
            case "cy" -> Collections.unmodifiableMap(productSources);
            case "di_plus" -> Collections.unmodifiableMap(productTargets);
            default -> throw new IllegalArgumentException("非联调库");
        };
    }

    /** 流程：按原有拼写取列名 -> 去重 -> 冻结允许集合。 */
    private static Set<String> names(JsonNode list) {
        // 大小写按两端真实列名保留。
        Set<String> result = new HashSet<>();
        list.forEach(n -> result.add(n.textValue()));
        return Set.copyOf(result);
    }

    /** 流程：限定源库 -> 返回本方向只读订阅清单。 */
    Set<String> tables(String database) {
        return switch (database) {
            case "cy" -> Set.copyOf(yizhi);
            case "di_plus" -> Set.copyOf(diPlus);
            default -> throw new IllegalArgumentException("非联调库");
        };
    }

    /** 流程：取本地业务表的列对照 -> 未完成业务映射时停止原提交。 */
    Map<String, String> fields(String kind) {
        if (!pairs.containsKey(kind)) {
            throw new IllegalStateException("未核对的档案映射：" + kind);
        }
        return pairs.get(kind);
    }

    /** 流程：先扫描整笔回执 -> 逐行核对范围 -> 只保留有业务差异的变更。 */
    List<ArchiveRow> select(String database, List<ArchiveRow> rows) {
        // 回执可能在最后一行，不能边读边投递。
        for (ArchiveRow row : rows) {
            if (RECEIPT.equals(row.table()) && "INSERT".equals(row.operation())) {
                // 配对企业与方向不匹配时不得直接跳过本次提交。
                boolean old = "cy".equals(database);
                if (!(old ? "DIPLUS" : "YIZHI").equals(row.after().get("source_system"))
                        || !(old ? "di_plus" : TENANT).equals(row.after().get("source_scope"))
                        || !(old ? TENANT : "di_plus").equals(row.after().get("local_scope"))) {
                    throw new IllegalStateException("接收回执与联调范围不符");
                }
                return List.of();
            }
        }
        // 顺序即原提交内的行序，不按业务表重新排序。
        List<ArchiveRow> selected = new ArrayList<>();
        Map<String, Integer> headers = new HashMap<>();
        Set<String> subscribed = tables(database);
        for (ArchiveRow row : rows) {
            if (!subscribed.contains(row.table()) || RECEIPT.equals(row.table())) {
                continue;
            }
            if (ACTION.equals(row.table())) {
                if ("INSERT".equals(row.operation()) && "di_plus".equals(row.after().get("scope"))) {
                    selected.add(row);
                }
                continue;
            }
            // 行进出业务范围时不能当作普通修改或误删跨租户记录。
            Map<String, Object> before = project(database, row.table(), row.before());
            Map<String, Object> after = project(database, row.table(), row.after());
            if (before.equals(after)) {
                continue;
            }
            if ("UPDATE".equals(row.operation()) && (before.isEmpty() || after.isEmpty())) {
                throw new IllegalStateException("档案跨越企业或业务类型：" + row.table());
            }
            ArchiveRow change = new ArchiveRow(row.table(), row.operation(), before, after);
            if ("ba_mate_colors".equals(row.table()) && "UPDATE".equals(row.operation())
                    && !ArchiveDelivery.positive(before.get("mate_id")).equals(ArchiveDelivery.positive(after.get("mate_id")))) {
                throw new IllegalStateException("颜色不能改挂另一种物料");
            }
            if (COALESCE.contains(row.table()) || SUIT_AXES.contains(row.table())) {
                // 保留第一次出现的位置；同事务内的中间值不得覆盖已经变更的最终资料。
                String id = ArchiveDelivery.positive((after.isEmpty() ? before : after).get("id"));
                if (!before.isEmpty() && !id.equals(ArchiveDelivery.positive(before.get("id")))) {
                    throw new IllegalStateException("同一变更内主档编号不一致");
                }
                Integer previous = headers.putIfAbsent(row.table() + ":" + id, selected.size());
                if (previous != null) {
                    ArchiveRow start = selected.get(previous);
                    // 套装新增后即删没有业务结果；修改后删除保留原前值，回放按删除处理。
                    boolean removed = SUIT_AXES.contains(row.table()) && "DELETE".equals(row.operation());
                    if (start == null || (!removed && !"UPDATE".equals(row.operation())) || !start.after().equals(before)) {
                        throw new IllegalStateException("主档连续变化不完整或涉及删除重建");
                    }
                    // 新增后即删仅保留槽位，不能构造前后镜像都为空的删除，也不能移动其他行的索引。
                    selected.set(previous, removed && start.before().isEmpty() ? null
                            : new ArchiveRow(row.table(), removed ? "DELETE" : start.operation(), start.before(), after));
                    continue;
                }
            }
            selected.add(change);
        }
        selected.removeIf(row -> row == null || row.before().equals(row.after()));
        if ("cy".equals(database)) {
            // 衣智停用颜色后不再出现在可选数组中，重新启用按原来源键恢复。
            for (var it = selected.listIterator(); it.hasNext();) {
                ArchiveRow row = it.next();
                if (!"ba_mate_colors".equals(row.table())) {
                    continue;
                }
                boolean before = activeColor(row.before());
                boolean after = activeColor(row.after());
                if (!before && !after) {
                    it.remove();
                } else if (!before) {
                    it.set(new ArchiveRow(row.table(), "INSERT", Map.of(), row.after()));
                } else if (!after) {
                    it.set(new ArchiveRow(row.table(), "DELETE", row.before(), Map.of()));
                }
            }
        }
        return selected;
    }

    /** 校验颜色状态，避免缺失状态时误发删除。 */
    private static boolean activeColor(Map<String, Object> image) {
        if (image.isEmpty()) return false;
        return switch (Objects.toString(scalar(image.get("state")), "")) {
            case "1" -> true;
            case "0" -> false;
            default -> throw new IllegalStateException("物料颜色状态无效");
        };
    }

    /** 流程：判断企业与业务用途 -> 裁剪无关列 -> 保留空值和精确文本。 */
    private Map<String, Object> project(String database, String table, Map<String, Object> image) {
        if (image.isEmpty()) {
            return Map.of();
        }
        // 无租户列的关系由交付侧按主档查归属，不能以缺列代表本企业。
        Set<String> allowed = columns.get(table);
        if ("cy".equals(database) && allowed.contains("tenant_id")) {
            if (image.get("tenant_id") == null) {
                throw new IllegalStateException("缺少企业：" + table);
            }
            if (!TENANT.equals(image.get("tenant_id").toString())) {
                return Map.of();
            }
        }
        if (match.has(table)) {
            // 同一表可能存版单、内部部门或库存条码。
            JsonNode condition = match.get(table);
            Object flag = image.get(condition.get(0).textValue());
            if (flag == null) {
                throw new IllegalStateException("缺少档案类型：" + table);
            }
            if (!condition.get(1).textValue().equals(scalar(flag))) {
                return Map.of();
            }
        }
        if (table.startsWith("support_page_") && !resources.contains(image.get("resource_code"))) {
            return Map.of();
        }
        // 一行中的空值表示清空，不能使用禁止 null 的 Map.copyOf。
        Map<String, Object> values = new LinkedHashMap<>();
        image.forEach((key, value) -> {
            if (allowed.contains(key)) {
                values.put(key, value);
            }
        });
        if (values.isEmpty()) {
            throw new IllegalStateException("订阅字段与实际表不符：" + table);
        }
        return values;
    }

    /** 流程：统一布尔编码 -> 保留其他值原文，尤其不能清理编码空格。 */
    static String scalar(Object value) {
        if (value instanceof Boolean flag) {
            return flag ? "1" : "0";
        }
        return Objects.toString(value, null);
    }
}

package com.diluxue.diplus.boot.module.system.openapi;

import java.util.List;
import java.util.Map;

/**
 * 独立业务控制器的脱敏请求和返回示例。字段模型与授权由真实控制器和开放目录提供。
 * 只构造所选操作的样例，不维护另一份路由注册表。
 *
 * @author DiPlus
 * @since 2026/12/29
 */
final class OpenExamples {
    private OpenExamples() {
    }

    /**
     * 构造两张销售出库单的分行计价样例。创建携带来源版本，编辑只提交发生变更的行。
     * @param create 是否展示建票参数
     * @return 脱敏的分行请求样例
     */
    static List<Map<String, Object>> invoiceItems(boolean create) {
        if (!create) return List.of(Map.of("sourceLineId", "54", "declarePrice", "29.50", "remark", "按确认单调整"));
        return List.of(Map.of("sourceId", "31", "sourceLineId", "52", "sourceVersion", 1, "currencyCode", "CNY"),
                Map.of("sourceId", "32", "sourceLineId", "54", "sourceVersion", 2, "currencyCode", "CNY",
                        "declarePrice", "29.00", "remark", "按合同申报"));
    }

    /**
     * 执行流程：按已注册路径定位业务域 -> 精确匹配 HTTP 方法和路径 -> 返回该操作的示例字段。
     * @param key 已验证的完整开放接口键
     * @return 请求体、查询或成功数据中的指定字段，未定制的操作继续使用模型示例
     */
    static Map<String, Object> select(String key) {
        // 示例使用虚构的本地键和安全显示文本，无字段值的记录省略整行。
        if (key.startsWith("GET /openapi/pageFields/") && key.endsWith("/references")) {
            return Map.of("data", Map.of("columns", List.of(Map.of("code", "ext_10001", "label", "展示备注")),
                    "rows", List.of(Map.of("id", "10001", "values", Map.of("ext_10001", "已核对")))));
        }
        // 不读取用户数据或实例化其他业务的样例。
        return switch (key.split("/", 4)[2]) {
            case "accounting" -> accounting(key);
            // 年度企划与分配有独立业务前缀，必须直接选用原单及明细工作簿的配套示例。
            case "annual" -> annual(key);
            case "archive-sync" -> {
                // 重试或查回执时，事件键不变，请求号每次重建。
                String event = "demo-171-1";
                var receipt = Map.of("eventKey", event, "status", "APPLIED", "appliedAt", "2026-12-29 10:00:00");
                yield key.equals("GET /openapi/archive-sync/receipt")
                        ? Map.of("query", Map.of("eventKey", event), "data", receipt)
                        : Map.of("body", Map.of("eventKey", event, "mode", "SNAPSHOT", "actions", List.of(),
                                "changes", List.of(Map.of("kind", "customer_archive", "sourceKey", "1001",
                                        "operation", "INSERT", "after", Map.of("code", "001001", "name", "示例客户")))),
                                "data", receipt);
            }
            case "attendance" -> attendance(key);
            case "basic" -> basic(key);
            case "business" -> business(key);
            case "cost" -> cost(key);
            case "cutting" -> cutting(key);
            case "dispatch" -> dispatch(key);
            case "external-record" -> externalRecord(key);
            case "finance" -> finance(key);
            case "material" -> material(key);
            case "order" -> order(key);
            case "partner" -> partner(key);
            case "performance" -> performance(key);
            case "pieces" -> pieces(key);
            case "personnel" -> personnelGrade(key);
            case "process" -> processIncoming(key);
            case "product" -> product(key);
            case "production" -> production(key);
            case "project" -> project(key);
            case "quality" -> quality(key);
            case "sales" -> sales(key);
            case "sample" -> sample(key);
            case "srm" -> srm(key);
            case "stock" -> stock(key);
            case "workpay" -> workpay(key);
            default -> Map.of();
        };
    }

    /**
     * 职务等级示例使用虚构档案。选择器只给编码与名称，金额示例以已获得全部薪资授权为前提。
     * @param key 开放接口键
     * @return 按操作裁剪的路径、入参或示范结果
     */
    private static Map<String, Object> personnelGrade(String key) {
        var row = Map.of("id", "43101", "version", 0, "code", "DEMO-G1", "name", "示例一级",
                "salary", "1200.00", "complement", 5, "sortOrder", 10, "enabled", true);
        return switch (key) {
            case "GET /openapi/personnel/grade/page" -> Map.of("query", Map.of("pageNum", 1, "pageSize", 20, "enabled", true),
                    "data", Map.of("pageNum", 1, "pageSize", 20, "total", 1, "pages", 1, "emptyFlag", false, "list", List.of(row)));
            case "GET /openapi/personnel/grade/{id}" -> Map.of("path", Map.of("id", "43101"), "data", row);
            case "GET /openapi/personnel/grade/{id}/salary" -> Map.of("path", Map.of("id", "43101"),
                    "data", Map.of("salary", "1200.00"));
            case "GET /openapi/personnel/grade/options" -> Map.of("query", Map.of("keyword", "DEMO-G1"),
                    "data", List.of(Map.of("value", "43101", "label", "DEMO-G1 · 示例一级")));
            case "GET /openapi/personnel/grade/exports" -> Map.of("query", Map.of("pageNum", 1, "pageSize", 20, "enabled", true));
            case "POST /openapi/personnel/grade" -> Map.of("body", Map.of("code", "DEMO-G1", "name", "示例一级",
                    "salary", "1200.00", "complement", 5, "sortOrder", 10), "data", "43101");
            case "PUT /openapi/personnel/grade" -> Map.of("body", Map.of("id", "43101", "version", 0, "complement", 6));
            case "PUT /openapi/personnel/grade/availability" -> Map.of("body", Map.of("id", "43101", "version", 1, "enabled", false));
            case "DELETE /openapi/personnel/grade" -> Map.of("body", Map.of("id", "43102", "version", 0));
            default -> Map.of();
        };
    }

    /**
     * 来料专用工序档案示例 -> 区分工序键和来料键 -> 按真实操作映射查询、版本与状态。
     * @param key 开放平台原操作键
     * @return 当前工序示例，其他工序沿用通用示例
     */
    private static Map<String, Object> processIncoming(String key) {
        // 原键使用字符串，状态用布尔值，版本用于并发保护。
        var row = Map.of("id", "42101", "version", 0, "code", "IP01", "name", "包边", "enabled", true);
        return switch (key) {
            case "GET /openapi/process/incoming/page" -> Map.of("query", Map.of("pageNum", 1, "pageSize", 20, "enabled", true),
                    "data", Map.of("pageNum", 1, "pageSize", 20, "emptyFlag", false, "total", 1, "pages", 1, "list", List.of(row)));
            case "GET /openapi/process/incoming/{id}" -> Map.of("path", Map.of("id", "42101"), "data", row);
            case "GET /openapi/process/incoming/options" -> Map.of("query", Map.of("keyword", "包边"),
                    "data", List.of(Map.of("value", "42101", "label", "IP01 · 包边")));
            case "GET /openapi/process/incoming/exports" -> Map.of("query", Map.of("pageNum", 1, "pageSize", 20, "enabled", true));
            case "POST /openapi/process/incoming" -> Map.of("body", Map.of("code", "IP01", "name", "包边"), "data", "42101");
            case "PUT /openapi/process/incoming" -> Map.of("body", Map.of("id", "42101", "version", 0, "remark", "客户包边工序"));
            case "PUT /openapi/process/incoming/availability" -> Map.of("body", Map.of("id", "42101", "version", 1, "enabled", false));
            case "DELETE /openapi/process/incoming" -> Map.of("body", Map.of("id", "42102", "version", 0));
            default -> Map.of();
        };
    }

    /**
     * 各页面独立授权的外部已办记录使用同一组来源样例。
     * 执行流程：构造独立来源与明细 -> 按操作设置递增版本 -> 分离写入和回查示例。
     * @param key 已按页面展开的授权键
     * @return 当前操作的合成请求或返回值
     */
    private static Map<String, Object> externalRecord(String key) {
        // 示例采用完整更正，按列更正须额外回传本地版本。来源标识不随标题或明细改变。
        var module = OpenRoutes.externalModule(key.split("/")[3]);
        if (module == null) return Map.of();
        boolean receipt = module.accountReceipt();
        String externalId = receipt ? "OA-001" : "OA-2026-001";
        if (key.endsWith("/withdrawal") || key.endsWith("/restoration")) {
            // 撤销和恢复只提交原因，不替换原始明细。
            boolean withdraw = key.endsWith("/withdrawal");
            return Map.of("body", Map.of("externalId", externalId, "sourceVersion", withdraw ? "3" : "4",
                    "reason", withdraw ? "来源撤销" : "来源恢复"), "data", "10001");
        }
        // 关联号只用于跨系统对照，不指向任何真实业务记录。
        var line = Map.of("lineNo", "1", "itemCode", "DEMO-STYLE-01", "quantity", "1.0000", "unit", "件", "referenceLineNo", "1");
        boolean create = key.startsWith("POST ");
        var record = new java.util.LinkedHashMap<String, Object>(Map.of("externalId", externalId, "sourceVersion", create ? "1" : "2",
                "docNo", externalId, "title", receipt ? module.title() : create ? "外部审批完成" : "外部审批完成（已更正）",
                "completedAt", create ? "2026-12-28 08:00:00" : "2026-12-28 09:00:00"));
        // 收款账户只交换办结回执，不能提供自定义标题、关联号和明细。
        if (!receipt) {
            record.put("referenceNo", "REF-001");
            record.put("lines", List.of(line));
        }
        if (!key.startsWith("GET ")) return Map.of("body", record, "data", "10001");
        // 查询返回本地记录编号，用于按主键打开详情。
        var item = new java.util.LinkedHashMap<String, Object>(record);
        item.put("id", "10001");
        item.put("kind", module.name());
        item.put("withdrawn", false);
        if (!key.endsWith("/page")) {
            // 本例已接收第二个来源版本，未在网页更正。
            item.put("version", 1);
            item.put("localEdited", false);
            return Map.of("data", item);
        }
        item.remove("lines");
        return Map.of("data", Map.of("list", List.of(item), "pageNum", 1, "pageSize", 20, "total", 1, "pages", 1, "emptyFlag", false));
    }

    /**
     * 仅对 /openapi/accounting/ 中有特定字段组合要求的操作提供示例。
     * @param key 请求方法和路径模板
     * @return 当前操作的示例，未指定时返回空映射
     */
    private static Map<String, Object> accounting(String key) {
        return switch (key) {
            case "GET /openapi/accounting/book/page" ->
                    Map.of("data", Map.of("list", List.of(Map.of("id", "10001", "name", "样本账套", "version",
                    0)), "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/accounting/book/{id}" ->
                    Map.of("data", Map.of("id", "10001", "name", "样本账套", "version", 0));
            case "GET /openapi/accounting/book/{id}/history",
                    "GET /openapi/accounting/template/{id}/history",
                    "GET /openapi/accounting/voucher/{id}/history" ->
                    Map.of("data", List.of(Map.of("occurTime", "2026-12-29 09:00:00", "operation",
                    "新增")));
            case "GET /openapi/accounting/subjects",
                    "GET /openapi/accounting/subjects/print" ->
                    Map.of("data", List.of(Map.of("id", "10001", "name", "应付账款", "version", 0)));
            case "GET /openapi/accounting/template/page" ->
                    Map.of("data", Map.of("list", List.of(Map.of("bookId", "1", "creditId", "3", "debitId",
                    "2", "id", "10001", "name", "应付入账", "sourceType", "payablestatement", "version", 0)), "total", 1),
                    "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/accounting/template/{id}" ->
                    Map.of("data", Map.of("bookId", "1", "creditId", "3", "debitId", "2", "id", "10001",
                    "name", "应付入账", "sourceType", "payablestatement", "version", 0, "adjustmentId", "4",
                    "adjustmentName", "采购调价差额"));
            case "GET /openapi/accounting/voucher/page" ->
                    Map.of("data", Map.of("list", List.of(Map.of("bookId", "1", "date", "2026-12-29",
                    "id", "10001", "lines", List.of(Map.of("debit", "15", "subjectId", "2"), Map.of("credit", "15", "subjectId",
                    "3")), "version", 0)), "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/accounting/voucher/{id}" ->
                    Map.of("data", Map.of("bookId", "1", "date", "2026-12-29", "id", "10001", "lines",
                    List.of(Map.of("debit", "15", "subjectId", "2"), Map.of("credit", "15", "subjectId", "3"),
                            Map.of("debit", "20", "subjectId", "2"), Map.of("credit", "20", "subjectId", "3")),
                    "sourceNumbers", List.of("DEMO-DZ-01", "DEMO-DZ-02"), "version", 0));
            case "GET /openapi/accounting/voucher/{id}/row-fields/export",
                    "POST /openapi/accounting/voucher/{id}/row-fields/import" ->
                    Map.of("query", Map.of("section", "lines"));
            case "POST /openapi/accounting/book" ->
                    Map.of("body", Map.of("name", "样本账套"), "data", "10001");
            case "POST /openapi/accounting/template" ->
                    Map.of("body", Map.of("bookId", "1", "creditId", "3", "debitId", "2", "name", "应付入账",
                    "sourceType", "payablestatement", "adjustmentId", "4"), "data", "10001");
            case "POST /openapi/accounting/voucher" ->
                    Map.of("body", Map.of("bookId", "1", "date", "2026-12-29", "lines", List.of(Map.of("debit",
                    "15", "subjectId", "2"), Map.of("credit", "15", "subjectId", "3"))), "data", "10001");
            case "POST /openapi/accounting/voucher/external" ->
                    Map.of("body", Map.of("bookId", "1", "date", "2026-12-29", "externalNo", "A001",
                    "lines", List.of(Map.of("debit", "15", "subjectId", "2"), Map.of("credit", "15", "subjectId", "3"))),
                    "data", "10001");
            case "POST /openapi/accounting/voucher/generate" ->
                    Map.of("body", Map.of("sources", List.of(Map.of("id", "5", "version", 2), Map.of("id", "6", "version", 3)),
                            "templateId", "4", "templateVersion", 0), "data", "10001");
            case "PUT /openapi/accounting/book" ->
                    Map.of("body", Map.of("id", "10001", "name", "样本账套二期", "version", 0), "data", "10001");
            case "PUT /openapi/accounting/book/disable",
                    "PUT /openapi/accounting/book/enable",
                    "PUT /openapi/accounting/template/disable",
                    "PUT /openapi/accounting/template/enable",
                    "PUT /openapi/accounting/voucher/approve",
                    "PUT /openapi/accounting/voucher/retry",
                    "PUT /openapi/accounting/voucher/unapprove",
                    "PUT /openapi/accounting/voucher/upload",
                    "PUT /openapi/accounting/voucher/void",
                    "PUT /openapi/accounting/voucher/withdraw" ->
                    Map.of("body", Map.of("id", "10001", "version", 0), "data", "10001");
            case "PUT /openapi/accounting/subjects/parent" ->
                    Map.of("body", Map.of("id", "10001", "parentId", "2", "version", 0), "data", "10001");
            case "PUT /openapi/accounting/template" ->
                    Map.of("body", Map.of("id", "10001", "name", "应付入账二期", "version", 0), "data", "10001");
            case "PUT /openapi/accounting/voucher" ->
                    Map.of("body", Map.of("id", "10001", "remark", "复核入账", "version", 0), "data", "10001");
            case "PUT /openapi/accounting/voucher/batchApprove",
                    "PUT /openapi/accounting/voucher/batchUnapprove" ->
                    Map.of("body", Map.of("items", List.of(Map.of("id", "10001", "version", 0))), "data",
                    1);
            default -> Map.of();
        };
    }

    /**
     * 仅对 /openapi/attendance/ 中有特定字段组合要求的操作提供示例。
     * @param key 请求方法和路径模板
     * @return 当前操作的示例，未指定时返回空映射
     */
    private static Map<String, Object> attendance(String key) {
        return switch (key) {
            case "GET /openapi/attendance/record/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("day", "2026-12-28",
                    "employeeId", "11", "id", "10001", "kind", "SCHEDULE", "ruleId", "12", "version", 0, "weekMask", 31)),
                    "pageNum", 1, "pageSize", 20, "pages", 1, "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/attendance/record/{id}" ->
                    Map.of("data", Map.of("day", "2026-12-28", "employeeId", "11", "id", "10001", "kind",
                    "SCHEDULE", "ruleId", "12", "version", 0, "weekMask", 31));
            case "GET /openapi/attendance/rule/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("breakMinutes",
                    60, "endMinute", 1080, "id", "10001", "kind", "SHIFT", "name", "白班", "startMinute", 540, "version",
                    0)), "pageNum", 1, "pageSize", 20, "pages", 1, "total", 1), "query", Map.of("pageNum", 1, "pageSize",
                    20));
            case "GET /openapi/attendance/rule/{id}" ->
                    Map.of("data", Map.of("breakMinutes", 60, "endMinute", 1080, "id", "10001", "kind",
                    "SHIFT", "name", "白班", "startMinute", 540, "version", 0));
            case "GET /openapi/attendance/summary" ->
                    Map.of("data", List.of(Map.of("period", "2026-12", "scheduled", 480, "worked",
                    480, "frozen", false, "version", 0, "revision", "a".repeat(64))),
                    "query", Map.of("employeeId", "11", "month", "2026-12"));
            case "PUT /openapi/attendance/summary/freeze" ->
                    Map.of("body", Map.of("employeeId", "11", "period", "2026-12", "version", 0,
                            "revision", "a".repeat(64)), "data", 1);
            case "PUT /openapi/attendance/summary/release" ->
                    Map.of("body", Map.of("employeeId", "11", "period", "2026-12", "version", 1,
                            "revision", "b".repeat(64)), "data", 1);
            case "GET /openapi/attendance/summary/salary" ->
                    Map.of("data", List.of(Map.of("period", "2026-12", "salary", "200.00", "scheduled",
                    480, "worked", 480)), "query", Map.of("employeeId", "11", "hourlyRate", 25, "month", "2026-12",
                    "overtimeRate", 37.5));
            case "POST /openapi/attendance/record" ->
                    Map.of("body", Map.of("day", "2026-12-28", "employeeId", "11", "kind", "SCHEDULE",
                    "ruleId", "12", "weekMask", 31), "data", 10001);
            case "POST /openapi/attendance/record/batch" ->
                    Map.of("body", Map.of("items", List.of(
                            Map.of("day", "2026-12-28", "employeeId", "11", "kind", "SCHEDULE", "ruleId", "12", "weekMask", 31),
                            Map.of("day", "2026-12-28", "employeeId", "13", "kind", "SCHEDULE", "ruleId", "12", "weekMask", 31))),
                            "data", 2);
            case "POST /openapi/attendance/rule" ->
                    Map.of("body", Map.of("breakMinutes", 0, "endMinute", 720, "kind", "SHIFT", "name",
                    "两段白班", "startMinute", 540, "secondStartMinute", 780, "secondEndMinute", 1080), "data", 10001);
            case "PUT /openapi/attendance/record" ->
                    Map.of("body", Map.of("id", "10001", "version", 0, "weekMask", 63), "data", 10001);
            case "PUT /openapi/attendance/record/approval",
                    "PUT /openapi/attendance/record/cancellation",
                    "PUT /openapi/attendance/record/rejection",
                    "PUT /openapi/attendance/record/restoration",
                    "PUT /openapi/attendance/record/reversal" ->
                    Map.of("body", Map.of("items", List.of(Map.of("id", "10001", "version", 0))), "data",
                    1);
            case "PUT /openapi/attendance/rule" ->
                    Map.of("body", Map.of("id", "10001", "name", "日班", "version", 0), "data", 10001);
            default -> Map.of();
        };
    }

    /**
     * 仅对 /openapi/basic/ 中有特定字段组合要求的操作提供示例。
     * @param key 请求方法和路径模板
     * @return 当前操作的示例，未指定时返回空映射
     */
    private static Map<String, Object> basic(String key) {
        return switch (key) {
            case "DELETE /openapi/basic/freight",
                    "DELETE /openapi/basic/pallet",
                    "DELETE /openapi/basic/pay-method",
                    "DELETE /openapi/basic/purpose",
                    "DELETE /openapi/basic/trade",
                    "PUT /openapi/basic/agreement/approve",
                    "PUT /openapi/basic/agreement/unapprove",
                    "PUT /openapi/basic/delivery-address/default",
                    "PUT /openapi/basic/freight/approval",
                    "PUT /openapi/basic/freight/revocation" ->
                    Map.of("body", Map.of("id", "10001", "version", 0));
            case "DELETE /openapi/basic/pallet/lines" ->
                    Map.of("body", Map.of("id", "10001", "lineId", "345", "version", 0));
            case "GET /openapi/basic/agreement/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("beginDate", "2026-12-01",
                    "endDate", "2027-11-30", "id", "10001", "name", "采购框架协议", "partyId", "31", "supplierId", "32", "terms",
                    "分批验收，逐月结算", "version", 0)), "pageNum", 1, "pageSize", 20, "pages", 1, "total", 1), "query", Map.of("pageNum",
                    1, "pageSize", 20));
            case "GET /openapi/basic/agreement/{id}" ->
                    Map.of("data", Map.of("beginDate", "2026-12-01", "endDate", "2027-11-30", "id",
                    "10001", "name", "采购框架协议", "partyId", "31", "supplierId", "32", "terms", "分批验收，逐月结算", "version", 0));
            case "GET /openapi/basic/agreement/{id}/copy" ->
                    Map.of("data", Map.of("terms", "分批验收，逐月结算"));
            case "GET /openapi/basic/capacity/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.ofEntries(Map.entry("attendance",
                    "95"), Map.entry("days", "22"), Map.entry("efficiency", "85"), Map.entry("factoryId", "41"), Map.entry("hours",
                    "8"), Map.entry("id", "10001"), Map.entry("lineId", "42"), Map.entry("peopleQty", 12), Map.entry("periodStart",
                    "2027-01-01"), Map.entry("smv", "12"), Map.entry("version", 0))), "pageNum", 1, "pageSize", 20, "pages",
                    1, "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/basic/capacity/{id}" ->
                    Map.of("data", Map.ofEntries(Map.entry("attendance", "95"), Map.entry("days", "22"),
                    Map.entry("efficiency", "85"), Map.entry("factoryId", "41"), Map.entry("hours", "8"), Map.entry("id",
                    "10001"), Map.entry("lineId", "42"), Map.entry("peopleQty", 12), Map.entry("periodStart", "2027-01-01"),
                    Map.entry("smv", "12"), Map.entry("version", 0)));
            case "GET /openapi/basic/contract-party/options" ->
                    Map.of("data", List.of(Map.of("label", "示例公司", "value", "10001")));
            case "GET /openapi/basic/contract-party/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("companyId", "21",
                    "id", "10001", "name", "示例公司", "version", 0)), "pageNum", 1, "pageSize", 20, "pages", 1, "total", 1),
                    "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/basic/contract-party/{id}" ->
                    Map.of("data", Map.of("companyId", "21", "id", "10001", "name", "示例公司", "version",
                    0));
            case "GET /openapi/basic/contract-title/options" ->
                    Map.of("data", List.of(Map.of("label", "示例采购抬头", "value", "10001")));
            case "GET /openapi/basic/contract-title/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("id", "10001",
                    "name", "示例采购抬头", "partyId", "31", "version", 0)), "pageNum", 1, "pageSize", 20, "pages", 1, "total",
                    1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/basic/contract-title/{id}" ->
                    Map.of("data", Map.of("id", "10001", "name", "示例采购抬头", "partyId", "31", "version",
                    0));
            case "GET /openapi/basic/freight/exports",
                    "GET /openapi/basic/pallet/exports",
                    "GET /openapi/basic/trade/exports" ->
                    Map.of("query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/basic/freight/matches" ->
                    Map.of("data", Map.ofEntries(Map.entry("currencyId", "13"), Map.entry("currencyName", "人民币"),
                    Map.entry("beginDate", "2026-01-01"), Map.entry("depart",
                    "甲地"), Map.entry("destination", "乙地"), Map.entry("endDate", "2026-12-31"), Map.entry("id", "10001"),
                    Map.entry("maxQty", 100), Map.entry("minQty", 1), Map.entry("name", "分段运价"), Map.entry("price", "12.30"),
                    Map.entry("supplierId", "11"), Map.entry("transportId", "12"), Map.entry("unit", "箱"), Map.entry("version",
                    0)), "query", Map.of("date", "2026-12-29", "depart", "甲地", "destination", "乙地", "qty", 10, "supplierId",
                    "11", "transportId", "12", "unit", "箱", "currencyId", "13"));
            case "GET /openapi/basic/freight/options" ->
                    Map.of("data", List.of(Map.of("label", "分段运价", "value", "10001")));
            case "GET /openapi/basic/freight/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.ofEntries(Map.entry("beginDate",
                    "2026-01-01"), Map.entry("depart", "甲地"), Map.entry("destination", "乙地"), Map.entry("endDate", "2026-12-31"),
                    Map.entry("id", "10001"), Map.entry("maxQty", 100), Map.entry("minQty", 1), Map.entry("name", "分段运价"),
                    Map.entry("price", "12.30"), Map.entry("supplierId", "11"), Map.entry("transportId", "12"), Map.entry("unit",
                    "箱"), Map.entry("version", 0))), "pageNum", 1, "pageSize", 20, "pages", 1, "total", 1), "query", Map.of("pageNum",
                    1, "pageSize", 20));
            case "GET /openapi/basic/freight/suppliers/options" ->
                    Map.of("data", List.of(Map.of("label", "示例供应商", "value", "10001")));
            case "GET /openapi/basic/freight/{id}" ->
                    Map.of("data", Map.ofEntries(Map.entry("beginDate", "2026-01-01"), Map.entry("depart",
                    "甲地"), Map.entry("destination", "乙地"), Map.entry("endDate", "2026-12-31"), Map.entry("id", "10001"),
                    Map.entry("maxQty", 100), Map.entry("minQty", 1), Map.entry("name", "分段运价"), Map.entry("price", "12.30"),
                    Map.entry("supplierId", "11"), Map.entry("transportId", "12"), Map.entry("unit", "箱"), Map.entry("version",
                    0)));
            case "GET /openapi/basic/freight/{id}/history" ->
                    Map.of("data", List.of(Map.ofEntries(Map.entry("beginDate", "2026-01-01"), Map.entry("depart",
                    "甲地"), Map.entry("destination", "乙地"), Map.entry("endDate", "2026-12-31"), Map.entry("id", "10001"),
                    Map.entry("maxQty", 100), Map.entry("minQty", 1), Map.entry("name", "分段运价"), Map.entry("price", "12.30"),
                    Map.entry("supplierId", "11"), Map.entry("transportId", "12"), Map.entry("unit", "箱"), Map.entry("version",
                    0))));
            case "GET /openapi/basic/pallet/options" ->
                    Map.of("data", List.of(Map.of("label", "01 · 一层", "value", "234")), "query", Map.of("field",
                    "locationId", "warehouseId", "123"));
            case "GET /openapi/basic/pallet/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("id", "10001",
                    "locationId", "234", "name", "一号托盘", "remark", "北区", "version", 0, "warehouseId", "123")), "pageNum",
                    1, "pageSize", 20, "pages", 1, "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/basic/pallet/report" ->
                    Map.of("data", List.of(Map.of("boxCount", 1, "loadedCount", 1, "locationName",
                    "北区", "palletCount", 1, "quantity", 8, "warehouseName", "成品仓")), "query", Map.of("warehouseId", "123"));
            case "GET /openapi/basic/pallet/{id}" ->
                    Map.of("data", Map.of("id", "10001", "locationId", "234", "name", "一号托盘", "remark",
                    "北区", "version", 0, "warehouseId", "123"));
            case "GET /openapi/basic/pallet/{id}/history",
                    "GET /openapi/basic/pay-method/{id}/history",
                    "GET /openapi/basic/purpose/{id}/history" ->
                    Map.of("data", List.of(Map.of("occurTime", "2026-12-29 09:00:00", "operation",
                    "新增")));
            case "GET /openapi/basic/pallet/{id}/row-fields/export",
                    "POST /openapi/basic/pallet/{id}/row-fields/import" ->
                    Map.of("query", Map.of("section", "lines"));
            case "GET /openapi/basic/pay-method/categories" ->
                    Map.of("data", List.of(Map.of("category", true, "id", "10001", "name", "银行", "sortOrder",
                    1, "version", 0)));
            case "GET /openapi/basic/pay-method/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("category", true,
                    "id", "10001", "name", "银行", "sortOrder", 1, "version", 0)), "pageNum", 1, "pageSize", 20, "pages",
                    1, "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/basic/pay-method/{id}" ->
                    Map.of("data", Map.of("category", true, "id", "10001", "name", "银行", "sortOrder",
                    1, "version", 0));
            case "GET /openapi/basic/purpose/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("id", "10001",
                    "name", "材料采购", "purposeType", 2, "version", 0)), "pageNum", 1, "pageSize", 20, "pages", 1, "total",
                    1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/basic/purpose/{id}" ->
                    Map.of("data", Map.of("id", "10001", "name", "材料采购", "purposeType", 2, "version",
                    0));
            case "GET /openapi/basic/trade/options" ->
                    Map.of("data", List.of(Map.of("label", "入库", "value", "10001")));
            case "GET /openapi/basic/trade/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("id", "10001",
                    "name", "入库", "tradeKind", "进口费用", "transportId", "12", "version", 0)), "pageNum", 1, "pageSize", 20,
                    "pages", 1, "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/basic/trade/tree" ->
                    Map.of("data", List.of(Map.of("id", "10001", "name", "入库", "tradeKind", "进口费用",
                    "transportId", "12", "version", 0)));
            case "GET /openapi/basic/trade/{id}" ->
                    Map.of("data", Map.of("id", "10001", "name", "入库", "tradeKind", "进口费用", "transportId",
                    "12", "version", 0));
            case "POST /openapi/basic/agreement" ->
                    Map.of("body", Map.of("beginDate", "2026-12-01", "endDate", "2027-11-30", "name",
                    "采购框架协议", "partyId", "31", "supplierId", "32", "terms", "分批验收，逐月结算"), "data", "10001");
            case "POST /openapi/basic/capacity" ->
                    Map.of("body", Map.of("attendance", "95", "days", "22", "efficiency", "85", "factoryId",
                    "41", "hours", "8", "lineId", "42", "peopleQty", 12, "periodStart", "2027-01-01", "smv", "12"), "data",
                    "10001");
            case "POST /openapi/basic/capacity/periods" ->
                    Map.of("body", Map.of("attendance", "95", "days", "22", "efficiency", "85", "factoryId",
                    "41", "hours", "8", "lineId", "42", "peopleQty", 12, "periodStart", "2027-01-01", "smv", "12"), "data",
                    List.of("10001", "10002"), "query", Map.of("months", 2));
            case "POST /openapi/basic/contract-party" ->
                    Map.of("body", Map.of("companyId", "21", "name", "示例公司"), "data", "10001");
            case "POST /openapi/basic/contract-title" ->
                    Map.of("body", Map.of("name", "示例采购抬头", "partyId", "31"), "data", "10001");
            case "POST /openapi/basic/freight" ->
                    Map.of("body", Map.ofEntries(Map.entry("currencyId", "13"), Map.entry("beginDate", "2026-01-01"), Map.entry("depart",
                    "甲地"), Map.entry("destination", "乙地"), Map.entry("endDate", "2026-12-31"), Map.entry("maxQty", 100),
                    Map.entry("minQty", 1), Map.entry("name", "分段运价"), Map.entry("price", "12.30"), Map.entry("supplierId",
                    "11"), Map.entry("transportId", "12"), Map.entry("unit", "箱")), "data", "10001");
            case "POST /openapi/basic/freight/imports" ->
                    Map.of("body", Map.of("rows", List.of(Map.of("data", Map.ofEntries(Map.entry("beginDate",
                    "2026-01-01"), Map.entry("depart", "甲地"), Map.entry("destination", "乙地"), Map.entry("endDate", "2026-12-31"),
                    Map.entry("maxQty", "100"), Map.entry("minQty", "1"), Map.entry("name", "分段运价"), Map.entry("price",
                    "12.30"), Map.entry("supplierId", "GYS001"), Map.entry("transportId", "陆运"), Map.entry("unit", "箱")),
                    "rowNumber", 2))), "data", Map.of("invalidCount", 0, "rows", List.of(), "savedCount", 1, "status",
                    "SUCCESS", "totalCount", 1, "validCount", 1));
            case "POST /openapi/basic/freight/imports/excel" ->
                    Map.of("data", Map.of("invalidCount", 0, "rows", List.of(), "savedCount", 1, "status",
                    "SUCCESS", "totalCount", 1, "validCount", 1));
            case "POST /openapi/basic/pallet" ->
                    Map.of("body", Map.of("locationId", "234", "name", "一号托盘", "remark", "北区", "warehouseId",
                    "123"), "data", "10001");
            case "POST /openapi/basic/pallet/lines" ->
                    Map.of("body", Map.of("boxCode", "BX0001", "id", "10001", "rowExtensions", Map.of(),
                    "version", 0));
            case "POST /openapi/basic/pay-method" ->
                    Map.of("body", Map.of("category", true, "name", "银行", "sortOrder", 1), "data",
                    "10001");
            case "POST /openapi/basic/purpose" ->
                    Map.of("body", Map.of("name", "材料采购", "purposeType", 2), "data", "10001");
            case "POST /openapi/basic/trade" ->
                    Map.of("body", Map.of("name", "入库", "tradeKind", "进口费用", "transportId", "12"),
                    "data", "10001");
            case "PUT /openapi/basic/agreement" ->
                    Map.of("body", Map.of("id", "10001", "remark", "年度协议", "version", 0));
            case "PUT /openapi/basic/capacity" ->
                    Map.of("body", Map.of("id", "10001", "peopleQty", 13, "version", 0));
            case "PUT /openapi/basic/contract-party",
                    "PUT /openapi/basic/contract-title" ->
                    Map.of("body", Map.of("id", "10001", "remark", "采购合同", "version", 0));
            case "PUT /openapi/basic/contract-party/sharing" ->
                    Map.of("body", Map.of("id", "10001", "sharedIds", List.of("22"), "version", 0));
            case "PUT /openapi/basic/freight" ->
                    Map.of("body", Map.of("id", "10001", "name", "分段运价二期", "version", 0));
            case "PUT /openapi/basic/freight/disabled",
                    "PUT /openapi/basic/trade/disabled" ->
                    Map.of("body", Map.of("disabledFlag", true, "id", "10001", "version", 0));
            case "PUT /openapi/basic/pallet" ->
                    Map.of("body", Map.of("id", "10001", "warehouseId", "123", "locationId", "236", "version", 0));
            case "PUT /openapi/basic/pay-method" ->
                    Map.of("body", Map.of("id", "10001", "name", "银行转账", "version", 0));
            case "PUT /openapi/basic/pay-method/position" ->
                    Map.of("body", Map.of("id", "10001", "sortOrder", 2, "version", 0));
            case "PUT /openapi/basic/purpose" ->
                    Map.of("body", Map.of("id", "10001", "name", "面料采购", "version", 0));
            case "PUT /openapi/basic/trade" ->
                    Map.of("body", Map.of("id", "10001", "name", "入库二期", "version", 0));
            default -> Map.of();
        };
    }

    /**
     * 同一批日人力。先只应用第一天的班组标准，再按两天保存的实际工时刷新产能。
     * @param schedule 排程读取应用后的数据，且不返回班组标准
     * @param inherited 第一天跟随班组，第二天已手工指定
     * @return 来源及其预览版本
     */
    private static Map<String, Object> capacityDay(boolean schedule, boolean inherited) {
        var day = new java.util.LinkedHashMap<String, Object>();
        day.put("id", inherited ? "12701" : "12704");
        day.put("version", inherited ? (schedule ? 3 : 2) : 1);
        day.put("teamVersion", 4);
        day.put("workDate", inherited ? "2027-01-04" : "2027-01-05");
        day.put("people", 8);
        day.put("extraPeople", 2);
        day.put("hours", inherited ? (schedule ? "7.50" : "8.00") : "7.00");
        day.put("inheritHours", inherited);
        day.put("extraHours", "0.75");
        day.put("personHours", inherited ? (schedule ? "82.50" : "87.50") : "77.50");
        if (!schedule) day.put("teamHours", "7.50");
        return day;
    }

    /** 与新增、单日修改示例使用相同的工时、主键及版本。 */
    private static Map<String, Object> capacityRecord() {
        return Map.of("extraHours", "0.50", "extraPeople", 1, "id", "10001", "teamId", "12",
                "version", 1, "workDate", "2026-12-29", "people", 8, "hours", "8.00",
                "inheritHours", true, "personHours", "76.50");
    }

    /**
     * 仅对 /openapi/business/ 中有特定字段组合要求的操作提供示例。
     * @param key 请求方法和路径模板
     * @return 当前操作的示例，未指定时返回空映射
     */
    private static Map<String, Object> business(String key) {
        return switch (key) {
            case "GET /openapi/business/personnel/capacities/standards" ->
                    Map.of("query", Map.of("teamId", "9001", "startDate", "2027-01-04", "endDate", "2027-01-05"),
                            "data", List.of(capacityDay(false, true), capacityDay(false, false)));
            case "PUT /openapi/business/personnel/capacities/standards" ->
                    Map.of("body", Map.of("teamId", "9001", "teamVersion", 4,
                            "days", List.of(Map.of("id", "12701", "version", 2))), "data", 1);
            case "GET /openapi/business/personnel/capacities/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(capacityRecord()),
                            "pageNum", 1, "pageSize", 20, "pages", 1, "total", 1),
                            "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/business/personnel/capacities/{id}" -> Map.of("data", capacityRecord());
            case "GET /openapi/business/personnel/employees/{id}/grades" ->
                    Map.of("path", Map.of("id", "10001"), "data", Map.of("id", "10001", "employeeName", "示例员工", "version", 4,
                            "gradeAssignments", List.of(Map.of("id", "73001", "gradeId", "43101", "gradeVersion", 0,
                                    "gradeCode", "DEMO-G1", "gradeName", "示例一级", "gradeDate", "2026-12-20",
                                    "gradeSalary", "1200.00", "assigned", true))));
            case "GET /openapi/business/personnel/employees/{id}/grades/export" -> Map.of("path", Map.of("id", "10001"));
            case "POST /openapi/business/personnel/employees/grades" -> Map.of("body", Map.of("employeeId", "10001",
                    "version", 3, "gradeId", "43101", "gradeVersion", 0, "gradeDate", "2026-12-20"));
            case "DELETE /openapi/business/personnel/employees/grades" -> Map.of("body", Map.of("employeeId", "10001",
                    "version", 4, "gradeId", "43101", "gradeVersion", 0, "gradeDate", "2026-12-21"));
            case "GET /openapi/business/personnel/employees/{id}/operation-skills" ->
                    Map.of("path", Map.of("id", "10001"), "data", Map.of("id", "10001", "employeeName", "示例员工",
                            "version", 2, "revision", 1, "operationSkills", List.of(Map.of("id", "71001", "version", 1,
                                    "skillOperationId", "72001", "operationName", "示例工序", "operationLevel", 0))));
            case "GET /openapi/business/personnel/employees/{id}/operation-skills/options" ->
                    Map.of("path", Map.of("id", "10001"), "query", Map.of("keyword", "示例"),
                            "data", List.of(Map.of("value", "72001", "label", "示例工序")));
            case "GET /openapi/business/personnel/employees/{id}/operation-skills/export" ->
                    Map.of("path", Map.of("id", "10001"));
            case "GET /openapi/business/personnel/employees/{id}/row-fields/export",
                 "POST /openapi/business/personnel/employees/{id}/row-fields/import" ->
                    Map.of("path", Map.of("id", "10001"), "query", Map.of("section", "operationSkills"));
            case "POST /openapi/business/personnel/employees/operation-skills" ->
                    Map.of("body", Map.of("employeeId", "10001", "version", 1, "revision", 1, "operationSkills",
                            List.of(Map.of("skillOperationId", "72001", "operationLevel", 0))));
            case "PUT /openapi/business/personnel/employees/operation-skills" ->
                    Map.of("body", Map.of("employeeId", "10001", "version", 2, "revision", 1, "operationSkills",
                            List.of(Map.of("id", "71001", "version", 1, "skillOperationId", "72001", "operationLevel", 88))));
            case "DELETE /openapi/business/personnel/employees/operation-skills" ->
                    Map.of("body", Map.of("employeeId", "10001", "version", 3, "revision", 1, "rowId", "71001", "rowVersion", 2));
            case "GET /openapi/business/personnel/employees/options" ->
                    Map.of("data", List.of(Map.of("label", "示例员工", "value", "10001")));
            case "GET /openapi/business/personnel/employees/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("hireDate", "2026-12-01",
                    "id", "10001", "name", "示例员工", "version", 0)), "pageNum", 1, "pageSize", 20, "pages", 1, "total", 1),
                    "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/business/personnel/employees/{id}" ->
                    Map.of("data", Map.of("hireDate", "2026-12-01", "id", "10001", "name", "示例员工",
                    "version", 0));
            case "GET /openapi/business/personnel/teams/options" ->
                    Map.of("data", List.of(Map.of("label", "示例班组", "value", "10001")));
            case "GET /openapi/business/personnel/teams/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("hours", "8.00",
                    "id", "10001", "name", "示例班组", "people", 8, "version", 0)), "pageNum", 1, "pageSize", 20, "pages",
                    1, "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/business/personnel/teams/{id}" ->
                    Map.of("data", Map.of("hours", "8.00", "id", "10001", "name", "示例班组", "people",
                    8, "version", 0));
            case "POST /openapi/business/personnel/capacities" ->
                    Map.of("body", Map.of("extraHours", "0.50", "extraPeople", 1, "teamId", "12", "workDate",
                    "2026-12-29", "endDate", "2026-12-31", "weekdays", List.of(1, 2, 3, 4, 5)), "data", "10001");
            case "POST /openapi/business/personnel/employees" ->
                    Map.of("body", Map.of("hireDate", "2026-12-01", "name", "示例员工"), "data", "10001");
            case "POST /openapi/business/personnel/teams" ->
                    Map.of("body", Map.of("hours", "8.00", "name", "示例班组", "people", 8), "data", "10001");
            case "PUT /openapi/business/personnel/capacities" ->
                    Map.of("body", Map.of("hours", "8.00", "id", "10001", "version", 1));
            case "PUT /openapi/business/personnel/employees" ->
                    Map.of("body", Map.of("id", "10001", "name", "示例员工甲", "version", 0));
            case "PUT /openapi/business/personnel/teams" ->
                    Map.of("body", Map.of("id", "10001", "people", 9, "version", 0));
            default -> Map.of();
        };
    }

    /**
     * 仅对 /openapi/cost/ 中有特定字段组合要求的操作提供示例。
     * @param key 请求方法和路径模板
     * @return 当前操作的示例，未指定时返回空映射
     */
    private static Map<String, Object> cost(String key) {
        return switch (key) {
            case "GET /openapi/cost/share/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("date", "2026-12-01",
                    "expense", "100.00", "id", "10001", "projects", List.of(Map.of("cost", "200", "project", "试制", "quantity",
                    "10", "quote", "35")), "remark", "一线", "subject", "制造费用", "version", 0)), "pageNum", 1, "pageSize",
                    20, "pages", 1, "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/cost/share/{id}" ->
                    Map.of("data", Map.of("date", "2026-12-01", "expense", "100.00", "id", "10001",
                    "projects", List.of(Map.of("cost", "200", "project", "试制", "quantity", "10", "quote", "35")), "remark",
                    "一线", "subject", "制造费用", "version", 0));
            case "GET /openapi/cost/share/{id}/allocations" ->
                    Map.of("data", List.of(Map.of("id", "201", "mpsId", "101", "number", "DEMO-MO-01",
                            "quantity", "10", "cost", "200", "monthAllocated", "60", "cumulativeAllocated", "100",
                            "cumulativeUnitCost", "30")));
            case "GET /openapi/cost/share/{id}/row-fields/export",
                    "POST /openapi/cost/share/{id}/row-fields/import" ->
                    Map.of("query", Map.of("section", "projects"));
            case "POST /openapi/cost/share" ->
                    Map.of("body", Map.of("date", "2026-12-01", "expense", "100.00", "remark", "一线",
                    "subject", "制造费用"), "data", "10001");
            case "PUT /openapi/cost/share" ->
                    Map.of("body", Map.of("id", "10001", "remark", "调整说明", "version", 0));
            case "PUT /openapi/cost/share/adjustments" ->
                    Map.of("body", Map.of("adjustment", "1.00", "id", "10001", "reason", "核对尾差", "version",
                    0));
            case "PUT /openapi/cost/share/approvals",
                    "PUT /openapi/cost/share/cancellations",
                    "PUT /openapi/cost/share/postings",
                    "PUT /openapi/cost/share/reversals",
                    "PUT /openapi/cost/share/revocations" ->
                    Map.of("body", Map.of("id", "10001", "version", 0));
            case "PUT /openapi/cost/share/calculations" ->
                    Map.of("body", Map.of("byQuantity", true, "id", "10001", "version", 0));
            case "PUT /openapi/cost/share/projects" ->
                    Map.of("body", Map.of("id", "10001", "projects", List.of(Map.of("cost", "200",
                    "project", "试制", "quantity", "10", "quote", "35")), "version", 0));
            default -> Map.of();
        };
    }

    /**
     * 仅对 /openapi/cutting/ 中有特定字段组合要求的操作提供示例。
     * @param key 请求方法和路径模板
     * @return 当前操作的示例，未指定时返回空映射
     */
    private static Map<String, Object> cutting(String key) {
        return switch (key) {
            case "POST /openapi/cutting/plan/batches" ->
                    Map.of("body", Map.of("plans", List.of(
                            Map.of("mpsLineId", "1001", "sourceVersion", 3, "remaining", 20, "quantity", 10, "cutDate", "2026-12-29",
                                    "loosenEmployeeIds", List.of("801")),
                            Map.of("mpsLineId", "1002", "sourceVersion", 3, "remaining", 12, "quantity", 12, "cutDate", "2026-12-29"))),
                            "data", List.of("10001", "10002"));
            case "GET /openapi/cutting/plan/excesses" ->
                    Map.of("data", List.of(Map.of("id", "103", "mpsId", "100", "mpsLineId", "101",
                    "number", "CJ001", "productionId", "98", "productionLineId", "99", "version", 1, "excessQty", "2")),
                    "query", Map.of("keyword", "CJ001"));
            case "GET /openapi/cutting/plan/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.ofEntries(Map.entry("bundleSize",
                    10), Map.entry("cutDate", "2026-12-30"), Map.entry("id", "10001"), Map.entry("layers", 6), Map.entry("marker",
                    "A"), Map.entry("markerLength", "2.400"), Map.entry("mpsLineId", "101"), Map.entry("quantity", 24),
                    Map.entry("ratio", 4), Map.entry("scheduleId", "102"), Map.entry("version", 0))), "pageNum", 1, "pageSize",
                    20, "pages", 1, "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/cutting/plan/sources" ->
                    Map.of("data", List.of(Map.of("mpsLineId", "101", "scheduleId", "102", "sourceVersion",
                    0)), "query", Map.of("mpsId", "100"));
            case "GET /openapi/cutting/plan/tickets" ->
                    Map.of("data", List.of(Map.of("id", "103", "mpsId", "100", "mpsLineId", "101",
                    "version", 0, "ticketNo", "GP001", "ticketQty", "10")), "query", Map.of("keyword", "GP001"));
            case "GET /openapi/cutting/plan/{id}" ->
                    Map.of("path", Map.of("id", "10001"), "query", Map.of("crewDetails", true),
                            "data", Map.ofEntries(Map.entry("cutEmployeeIds", List.of("801", "802")),
                            Map.entry("cutEmployeeNames", List.of("示例甲", "示例乙")), Map.entry("bundleSize", 10), Map.entry("cutDate",
                    "2026-12-30"), Map.entry("id", "10001"), Map.entry("layers", 6), Map.entry("marker", "A"), Map.entry("markerLength",
                    "2.400"), Map.entry("mpsLineId", "101"), Map.entry("quantity", 24), Map.entry("ratio", 4), Map.entry("scheduleId",
                    "102"), Map.entry("version", 0)));
            case "POST /openapi/cutting/plan" ->
                    Map.of("body", Map.of("cutDate", "2026-12-30", "mpsLineId", "101", "quantity",
                    24, "scheduleId", "102", "sourceVersion", 0, "remaining", 24,
                    "cutEmployeeIds", List.of("801", "802"), "bindEmployeeIds", List.of("803")), "data", "10001");
            case "PUT /openapi/cutting/plan" ->
                    Map.of("body", Map.of("bundleSize", 10, "id", "10001", "layers", 6, "marker", "A",
                    "markerLength", "2.400", "ratio", 4, "version", 0, "spreadEmployeeIds", List.of("801"),
                    "bindEmployeeIds", List.of()), "data", "10001");
            case "PUT /openapi/cutting/plan/approve",
                    "PUT /openapi/cutting/plan/unapprove",
                    "PUT /openapi/cutting/plan/void" ->
                    Map.of("body", Map.of("id", "10001", "version", 0), "data", "10001");
            case "PUT /openapi/cutting/plan/exception" ->
                    Map.of("body", Map.of("id", "10001", "reason", "扎数不符", "ticketNo", "GP001", "version",
                    0), "data", "10001");
            case "PUT /openapi/cutting/plan/restore",
                    "PUT /openapi/cutting/plan/scan",
                    "PUT /openapi/cutting/plan/unscan" ->
                    Map.of("body", Map.of("id", "10001", "ticketNo", "GP001", "version", 0), "data",
                    "10001");
            case "PUT /openapi/cutting/plan/split" ->
                    Map.of("body", Map.of("id", "10001", "splitQty", 4, "ticketNo", "GP001", "version",
                    0), "data", "10001");
            default -> Map.of();
        };
    }

    /**
     * 仅对 /openapi/dispatch/ 中有特定字段组合要求的操作提供示例。
     * @param key 请求方法和路径模板
     * @return 当前操作的示例，未指定时返回空映射
     */
    private static Map<String, Object> dispatch(String key) {
        return switch (key) {
            case "GET /openapi/dispatch/jobs/inspection/options",
                    "GET /openapi/dispatch/jobs/options" ->
                    Map.of("data", List.of(Map.of("label", "PG001 · GP001", "value", "10001")), "query",
                    Map.of("keyword", "GP001"));
            case "GET /openapi/dispatch/jobs/tickets/{id}/processes" ->
                    // 工票主键来自裁剪扫码，派工引用工序档案键，保留制单工序行键供对照。
                    Map.of("data", List.of(Map.of("stepId", "251", "processId", "104", "processCode", "GX-01",
                            "processName", "缝合侧缝", "workHours", "0.25", "price", "1.80")));
            case "GET /openapi/dispatch/jobs/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("employeeId",
                    "11", "id", "10001", "planDate", "2026-12-29", "planQuantity", "10", "processId", "104", "remark",
                    "日计划", "ticketId", "103", "version", 0)), "pageNum", 1, "pageSize", 20, "pages", 1, "total", 1), "query",
                    Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/dispatch/jobs/{id}" ->
                    Map.of("query", Map.of("handoverDetails", true), "path", Map.of("id", "10001"),
                            "data", Map.ofEntries(Map.entry("id", "10001"), Map.entry("version", 4),
                                    Map.entry("status", "PENDING"), Map.entry("ticketId", "103"), Map.entry("processId", "104"),
                                    Map.entry("employeeId", "11"), Map.entry("receiverId", "12"), Map.entry("quantity", "10"),
                                    Map.entry("receivedQuantity", "4"), Map.entry("sendTeamId", "201"),
                                    Map.entry("receiveTeamId", "202"), Map.entry("sendTeamName", "生产一组"),
                                    Map.entry("receiveTeamName", "生产二组"), Map.entry("warehouseId", "301"),
                                    Map.entry("warehouseName", "交接仓"), Map.entry("locationId", "302"), Map.entry("locationName", "一号位")));
            case "POST /openapi/dispatch/jobs" ->
                    Map.of("body", Map.of("employeeId", "11", "planDate", "2026-12-29", "planQuantity",
                    "10", "processId", "104", "remark", "日计划", "ticketId", "103"), "data", "10001");
            case "PUT /openapi/dispatch/jobs" ->
                    Map.of("body", Map.of("id", "10001", "remark", "调整计划", "version", 0));
            case "PUT /openapi/dispatch/jobs/adjustment" ->
                    Map.of("body", Map.of("id", "10001", "quantity", "10", "reason", "核对实际件数", "version",
                    0));
            case "PUT /openapi/dispatch/jobs/receipt" ->
                    Map.of("body", Map.of("id", "10001", "version", 3, "receiptQuantity", "4"));
            case "PUT /openapi/dispatch/jobs/repair" ->
                    Map.of("body", Map.of("id", "10001", "version", 5, "repairQuantity", "2"));
            case "PUT /openapi/dispatch/jobs/approval",
                    "PUT /openapi/dispatch/jobs/cancellation",
                    "PUT /openapi/dispatch/jobs/confirmation",
                    "PUT /openapi/dispatch/jobs/revocation",
                    "PUT /openapi/dispatch/jobs/withdrawal" ->
                    Map.of("body", Map.of("id", "10001", "version", 0));
            case "PUT /openapi/dispatch/jobs/completion" ->
                    Map.of("body", Map.of("id", "10001", "quantity", "10", "scanCode", "GP001", "version",
                    0));
            case "PUT /openapi/dispatch/jobs/handover" ->
                    Map.of("body", Map.of("id", "10001", "receiverId", "12", "version", 2,
                            "sendTeamId", "201", "receiveTeamId", "202", "warehouseId", "301", "locationId", "302"));
            case "PUT /openapi/dispatch/jobs/reversal" ->
                    Map.of("body", Map.of("id", "10001", "reason", "核对实际件数", "version", 0));
            case "PUT /openapi/dispatch/jobs/rework" ->
                    Map.of("body", Map.of("id", "10001", "reason", "跳线", "reworkQuantity", "2", "version",
                    0));
            case "PUT /openapi/dispatch/jobs/start" ->
                    Map.of("body", Map.of("id", "10001", "scanCode", "GP001", "version", 0));
            case "PUT /openapi/dispatch/jobs/supplement" ->
                    Map.of("body", Map.of("id", "10001", "offlineAt", "2026-12-29 10:00:00", "onlineAt",
                    "2026-12-29 09:00:00", "quantity", "10", "reason", "核对实际件数", "version", 0));
            default -> Map.of();
        };
    }

    /**
     * 仅对 /openapi/finance/ 中有特定字段组合要求的操作提供示例。
     * @param key 请求方法和路径模板
     * @return 当前操作的示例，未指定时返回空映射
     */
    private static Map<String, Object> finance(String key) {
        return switch (key) {
            case "GET /openapi/finance/advance/pool" ->
                    Map.of("data", List.of(Map.of("closed", false, "id", "10001", "number", "XS001",
                    "poolVersion", 1, "totalAmount", "208.00", "version", 0, "reservedAmount", "80.00",
                    "remainingAmount", "128.00", "installmentCount", 1, "contractNo", "HT-01")), "query", Map.of("keyword", "XS001"));
            case "GET /openapi/finance/ledger/exports" ->
                    Map.of("query", Map.of("view", "OPEN", "startDate", "2026-12-01", "endDate", "2026-12-28",
                            "openAsOf", "2026-12-28 23:59:59"));
            case "GET /openapi/finance/month-cost/exports" ->
                    Map.of("query", Map.of("book", "finished", "month", "2026-11", "pageNum", 1, "pageSize",
                    20, "warehouseId", "101"));
            case "GET /openapi/finance/month-cost/page" ->
                    Map.of("data", Map.of("canOperate", true, "list", List.of(Map.of("amount", "107.52",
                    "closing", "21", "id", "102", "price", "5.1200", "inbound", "25", "outbound", "4",
                    "inboundAmount", "128.00", "weightedPrice", "5.1200", "weightedOutboundAmount", "20.48")),
                    "month", "2026-11", "status", "草稿", "stockVersion",
                    1, "total", 1, "version", 1), "query", Map.of("book", "finished", "month", "2026-11", "pageNum", 1,
                    "pageSize", 20, "warehouseId", "101"));
            case "GET /openapi/finance/payablestatement/imageFileId1/files/{fileId}",
                    "GET /openapi/finance/payablestatement/imageFileId2/files/{fileId}",
                    "GET /openapi/finance/prepayment/imageFileId1/files/{fileId}",
                    "GET /openapi/finance/prepayment/imageFileId2/files/{fileId}",
                    "GET /openapi/finance/receipt/imageFileId1/files/{fileId}",
                    "GET /openapi/finance/receipt/imageFileId2/files/{fileId}",
                    "GET /openapi/finance/receivableexpense/imageFileId1/files/{fileId}",
                    "GET /openapi/finance/receivableexpense/imageFileId2/files/{fileId}" ->
                    Map.of("query", Map.of("documentId", "10001"));
            case "GET /openapi/finance/settlement/coop/{id}" ->
                    Map.of("data", Map.of("consumptions", List.of(Map.of("fee", "3.00", "id", "301",
                    "number", "HX001", "version", 2)), "id", "10001", "number", "JS001", "rows", List.of(Map.of("amount",
                    "13.00", "lineId", "201", "sequence", 1, "status", "待结")), "version", 0));
            case "GET /openapi/finance/settlement/sale/{id}" ->
                    Map.of("data", Map.of("consumptions", List.of(), "id", "10001", "number", "JS001",
                    "rows", List.of(Map.of("amount", "13.00", "lineId", "201", "sequence", 1, "status", "待结"),
                    Map.of("amount", "22.00", "lineId", "202", "sequence", 2, "status", "待结")), "version", 0));
            case "POST /openapi/finance/tradefee/attachments/uploads" ->
                    Map.of("query", Map.of("documentId", "10001"), "data", Map.of("fileName", "receipt.png",
                            "fileSize", 2048, "id", "10008", "fileType", "png"));
            case "GET /openapi/finance/tradefee/attachments/files/{fileId}" ->
                    Map.of("query", Map.of("documentId", "10001"));
            case "GET /openapi/finance/tradefee/exports" ->
                    Map.of("query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/finance/tradefee/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("id", "10001",
                    "kind", "出口发票", "remark", "发货", "sourceId", "31", "sourceLineId", "52", "version", 0)), "pageNum",
                    1, "pageSize", 20, "pages", 1, "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/finance/tradefee/sources" ->
                    Map.of("data", List.of(
                            Map.of("sourceId", "31", "sourceLineId", "52", "sourceVersion", 1, "customerId", "11",
                                    "customerName", "示例客户", "currencyCode", "CNY", "unit", "件", "quantity", "5", "price", "26"),
                            Map.of("sourceId", "32", "sourceLineId", "54", "sourceVersion", 2, "customerId", "11",
                                    "customerName", "示例客户", "currencyCode", "CNY", "unit", "件", "quantity", "3", "price", "30")),
                            "query", Map.of("kind", "出口发票", "itemized", true, "sourceLineIds", List.of("52", "54")));
            case "GET /openapi/finance/tradefee/{id}" ->
                    Map.of("data", Map.of("id", "10001", "kind", "出口发票", "remark", "发货", "sourceId",
                    "31", "sourceLineIds", List.of("52", "53"), "invoiceLines", List.of(
                            Map.of("sourceId", "31", "sourceLineId", "52", "quantity", "5", "price", "26", "unit", "件"),
                            Map.of("sourceId", "31", "sourceLineId", "53", "quantity", "3", "price", "26", "unit", "件")),
                    "version", 0, "attachments", List.of(Map.of("id", "10008",
                            "fileName", "receipt.png", "fileSize", 2048, "fileType", "png"))));
            case "GET /openapi/finance/tradefee/{id}/history" ->
                    Map.of("data", List.of(Map.of("occurTime", "2026-12-29 09:00:00", "operation",
                    "新增")));
            case "POST /openapi/finance/month-cost/approvals",
                    "POST /openapi/finance/month-cost/closures",
                    "POST /openapi/finance/month-cost/forced-reversals",
                    "POST /openapi/finance/month-cost/locks",
                    "POST /openapi/finance/month-cost/reversals",
                    "POST /openapi/finance/month-cost/revocations",
                    "POST /openapi/finance/month-cost/unlocks" ->
                    Map.of("body", Map.of("book", "finished", "month", "2026-11", "stockVersion", 1,
                    "version", 1, "warehouseId", "101"));
            case "POST /openapi/finance/payablestatement/imageFileId1/uploads",
                    "POST /openapi/finance/payablestatement/imageFileId2/uploads",
                    "POST /openapi/finance/prepayment/imageFileId1/uploads",
                    "POST /openapi/finance/prepayment/imageFileId2/uploads",
                    "POST /openapi/finance/receipt/imageFileId1/uploads",
                    "POST /openapi/finance/receipt/imageFileId2/uploads",
                    "POST /openapi/finance/receivableexpense/imageFileId1/uploads",
                    "POST /openapi/finance/receivableexpense/imageFileId2/uploads" ->
                    Map.of("data", Map.of("fileName", "凭据.png", "fileSize", 2048, "id", "303"), "query",
                    Map.of("documentId", "10001"));
            case "POST /openapi/finance/payablestatement/reviews/group" ->
                    Map.of("body", Map.of("currencyId", "13", "date", "2026-12-29", "exchangeRate",
                    "1", "lines", List.of(Map.of("amount", "100.50", "sourceId", "14", "sourceType", "SUPPLY", "sourceVersion",
                    2, "subjectId", "15")), "partnerId", "12", "partnerType", "SUPPLIER"), "data", List.of("10001"));
            case "POST /openapi/finance/prepayment/reviews/factoryBatch" ->
                    Map.of("body", Map.of("accountId", "16", "currencyId", "13", "date", "2026-12-29",
                    "exchangeRate", "1", "lines", List.of(Map.of("amount", "100.50", "sourceId", "14", "sourceType", "PROCESS",
                    "sourceVersion", 2, "subjectId", "15")), "partnerId", "12", "partnerType", "FACTORY"), "data", List.of("10001"));
            case "POST /openapi/finance/receivablestatement/reviews/group" ->
                    Map.of("body", Map.of("currencyId", "13", "date", "2026-12-29", "exchangeRate",
                    "1", "lines", List.of(Map.of("amount", "100.50", "sourceId", "14", "sourceType", "SALE", "sourceVersion",
                    2, "subjectId", "15")), "partnerId", "12", "partnerType", "CUSTOMER"), "data", List.of("10001"));
            case "POST /openapi/finance/settlement/coop/adjustSettlement" ->
                    Map.of("body", Map.of("delta", "-1.00", "id", "10001", "lineIds", List.of("201"),
                    "version", 0), "data", "10001");
            case "POST /openapi/finance/settlement/coop/cancelSettlement",
                    "POST /openapi/finance/settlement/coop/paySettlement",
                    "POST /openapi/finance/settlement/coop/reversePayment",
                    "POST /openapi/finance/settlement/coop/reviewSettlement",
                    "POST /openapi/finance/settlement/coop/unreviewSettlement" ->
                    Map.of("body", Map.of("id", "10001", "lineIds", List.of("201"), "version", 0),
                    "data", "10001");
            case "POST /openapi/finance/settlement/sale/cancelSettlement",
                    "POST /openapi/finance/settlement/sale/closeSettlement",
                    "POST /openapi/finance/settlement/sale/reopenSettlement",
                    "POST /openapi/finance/settlement/sale/reviewSettlement",
                    "POST /openapi/finance/settlement/sale/transferSettlement",
                    "POST /openapi/finance/settlement/sale/unreviewSettlement" ->
                    Map.of("body", Map.of("id", "10001", "lineIds", List.of("201", "202"), "version", 0),
                    "data", "10001");
            case "POST /openapi/finance/settlement/coop/generateFee" ->
                    Map.of("body", Map.of("consumptionId", "301", "consumptionVersion", 2, "id", "10001",
                    "lineIds", List.of("201"), "version", 0), "data", "10001");
            case "POST /openapi/finance/tradefee" ->
                    Map.of("body", Map.of("kind", "进口费用", "feeId", "35", "feeAmount", "10.00", "voyage", "V-03",
                            "departurePortId", "21", "arrivalPortId", "22", "allocations",
                            List.of(Map.of("sourceId", "51", "sourceVersion", 1, "volume", "2"),
                                    Map.of("sourceId", "52", "sourceVersion", 1, "volume", "1"))), "data", "10001");
            case "PUT /openapi/finance/advance/closePool" ->
                    Map.of("body", Map.of("id", "10001", "poolVersion", 0, "version", 0), "data", Map.of("count",
                    1));
            case "PUT /openapi/finance/advance/financeApprove",
                    "PUT /openapi/finance/advance/financeRevoke",
                    "PUT /openapi/finance/advance/invoiceApprove",
                    "PUT /openapi/finance/advance/invoiceClear",
                    "PUT /openapi/finance/advance/invoiceRevoke",
                    "PUT /openapi/finance/advance/reject",
                    "PUT /openapi/finance/receipt/financeApprove",
                    "PUT /openapi/finance/receipt/financeRevoke",
                    "PUT /openapi/finance/receipt/reject",
                    "PUT /openapi/finance/receivableexpense/financeApprove",
                    "PUT /openapi/finance/receivableexpense/financeRevoke",
                    "PUT /openapi/finance/receivableexpense/reject",
                    "PUT /openapi/finance/receivablestatement/financeApprove",
                    "PUT /openapi/finance/receivablestatement/financeRevoke",
                    "PUT /openapi/finance/receivablestatement/invoiceApprove",
                    "PUT /openapi/finance/receivablestatement/invoiceClear",
                    "PUT /openapi/finance/receivablestatement/invoiceRevoke",
                    "PUT /openapi/finance/receivablestatement/reject" ->
                    Map.of("body", Map.of("documents", List.of(Map.of("id", "10001", "version", 0))),
                    "data", Map.of("count", 1));
            case "PUT /openapi/finance/advance/invoice",
                    "PUT /openapi/finance/receivablestatement/invoice" ->
                    Map.of("body", Map.of("documents", List.of(Map.of("id", "10001", "version", 0)),
                    "invoiceParts", List.of(Map.of("invoiceNo", "FP001", "invoiceAmount", "60.00"),
                            Map.of("invoiceNo", "FP002", "invoiceAmount", "40.50"))), "data", Map.of("count", 1));
            case "PUT /openapi/finance/advance/reopenPool" ->
                    Map.of("body", Map.of("id", "10001", "poolVersion", 1, "version", 0), "data", Map.of("count",
                    1));
            case "PUT /openapi/finance/month-cost/notes" ->
                    Map.of("body", Map.of("book", "finished", "extensions", Map.of("ext_note", List.of("待核实")),
                    "lotId", "102", "month", "2026-11", "noteVersion", 0, "stockVersion", 1, "version", 1, "warehouseId",
                    "101"));
            case "PUT /openapi/finance/month-cost/prices" ->
                    Map.of("body", Map.of("book", "finished", "month", "2026-11", "prices", List.of(Map.of("lotId",
                    "102", "inboundAmount", "128.00", "price", "5.1200")), "stockVersion", 1, "version", 1, "warehouseId", "101"));
            case "PUT /openapi/finance/payableadjust/reviews/submit",
                    "PUT /openapi/finance/payableadjust/reviews/withdraw",
                    "PUT /openapi/finance/payableexpense/reviews/financeCheck",
                    "PUT /openapi/finance/payableexpense/reviews/financeUndo",
                    "PUT /openapi/finance/payableexpense/reviews/submit",
                    "PUT /openapi/finance/payableexpense/reviews/withdraw",
                    "PUT /openapi/finance/payablestatement/reviews/financeCheck",
                    "PUT /openapi/finance/payablestatement/reviews/financeUndo",
                    "PUT /openapi/finance/payablestatement/reviews/invoiceCheck",
                    "PUT /openapi/finance/payablestatement/reviews/invoiceUndo",
                    "PUT /openapi/finance/payablestatement/reviews/managerCheck",
                    "PUT /openapi/finance/payablestatement/reviews/managerUndo",
                    "PUT /openapi/finance/payablestatement/reviews/submit",
                    "PUT /openapi/finance/payablestatement/reviews/withdraw",
                    "PUT /openapi/finance/payout/reviews/cashierCheck",
                    "PUT /openapi/finance/payout/reviews/cashierUndo",
                    "PUT /openapi/finance/payout/reviews/financeCheck",
                    "PUT /openapi/finance/payout/reviews/financeUndo",
                    "PUT /openapi/finance/payout/reviews/invoiceCheck",
                    "PUT /openapi/finance/payout/reviews/invoiceUndo",
                    "PUT /openapi/finance/payout/reviews/withdraw",
                    "PUT /openapi/finance/prepayment/reviews/cashierCheck",
                    "PUT /openapi/finance/prepayment/reviews/cashierUndo",
                    "PUT /openapi/finance/prepayment/reviews/close",
                    "PUT /openapi/finance/prepayment/reviews/financeCheck",
                    "PUT /openapi/finance/prepayment/reviews/financeUndo",
                    "PUT /openapi/finance/prepayment/reviews/invoiceCheck",
                    "PUT /openapi/finance/prepayment/reviews/invoiceUndo",
                    "PUT /openapi/finance/prepayment/reviews/managerCheck",
                    "PUT /openapi/finance/prepayment/reviews/managerUndo",
                    "PUT /openapi/finance/prepayment/reviews/withdraw" ->
                    Map.of("body", Map.of("items", List.of(Map.of("id", "10001", "version", 0))), "data",
                    List.of("10001"));
            case "PUT /openapi/finance/payablestatement/reviews/confirmLines",
                    "PUT /openapi/finance/payablestatement/reviews/resetLines" ->
                    Map.of("body", Map.of("id", "10001", "lines", List.of(Map.of("id", "32")), "version",
                    0), "data", List.of("10001"));
            case "PUT /openapi/finance/payablestatement/reviews/invoice",
                    "PUT /openapi/finance/payout/reviews/invoice",
                    "PUT /openapi/finance/prepayment/reviews/invoice" ->
                    Map.of("body", Map.of("id", "10001", "version", 0, "invoiceParts",
                            List.of(Map.of("invoiceNo", "INV-1", "invoiceAmount", "60.00"),
                                    Map.of("invoiceNo", "INV-2", "invoiceAmount", "40.50"))), "data", List.of("10001"));
            case "PUT /openapi/finance/payablestatement/reviews/price" ->
                    Map.of("body", Map.of("id", "10001", "lines", List.of(Map.of("amount", "25.60",
                    "id", "32")), "version", 0), "data", List.of("10001"));
            case "PUT /openapi/finance/payout/reviews/submit",
                    "PUT /openapi/finance/prepayment/reviews/purchaseRequest",
                    "PUT /openapi/finance/prepayment/reviews/submit" ->
                    Map.of("body", Map.of("dueDate", "2027-01-10", "items", List.of(Map.of("id", "10001",
                    "version", 0))), "data", List.of("10001"));
            case "PUT /openapi/finance/tradefee" ->
                    Map.of("body", Map.of("id", "10001", "remark", "复核", "version", 0, "attachments", List.of("10008")),
                            "data", "10001");
            case "PUT /openapi/finance/tradefee/reviews/approve",
                    "PUT /openapi/finance/tradefee/reviews/confirm",
                    "PUT /openapi/finance/tradefee/reviews/finance",
                    "PUT /openapi/finance/tradefee/reviews/refresh",
                    "PUT /openapi/finance/tradefee/reviews/submit",
                    "PUT /openapi/finance/tradefee/reviews/unapprove",
                    "PUT /openapi/finance/tradefee/reviews/unconfirm",
                    "PUT /openapi/finance/tradefee/reviews/unfinance",
                    "PUT /openapi/finance/tradefee/reviews/verify",
                    "PUT /openapi/finance/tradefee/reviews/void",
                    "PUT /openapi/finance/tradefee/reviews/withdraw" ->
                    Map.of("body", Map.of("id", "10001", "version", 0), "data", "10001");
            case "PUT /openapi/finance/tradefee/reviews/convert" ->
                    Map.of("body", Map.of("currencyId", "62", "exchangeRate", "1", "id", "10001", "partnerId",
                    "61", "subjectId", "63", "version", 0), "data", "10001");
            case "PUT /openapi/finance/tradefee/reviews/reject" ->
                    Map.of("body", Map.of("id", "10001", "reason", "票据数量待复核", "version", 0), "data",
                    "10001");
            default -> Map.of();
        };
    }

    /**
     * 步骤一 -> 按企划或分配选择合成单据 -> 步骤二 -> 预览与更新复用行键及列值，其余操作按各自参数构造。
     * @param key 单个年度业务的开放目录键
     * @return 脱敏示例，实际主键、版本及分类由调用者重新查询
     */
    private static Map<String, Object> annual(String key) {
        boolean plan = key.contains("/annual/plan");
        String id = plan ? "12001" : "14001";
        // 已保存额度行和设计师分配行独立编号，上传返回的行键直接定位原单更新的行。
        String lineId = plan ? "13001" : "15001";
        // 预览响应只含字段补丁。更新参数中的页面版本另取自本次确认的工作簿。
        var rowPatch = Map.of("ext_10004", List.of("A01"));
        var quota = Map.of("seriesId", "305", "middleId", "20", "categoryId", "21", "quantity", 3);
        var assigned = Map.of("quotaId", "13001", "designerId", "201", "itemName", "春季衬衫");
        var annual = Map.of("name", "年度春季企划", "productYear", 2027, "seasonId", "301", "lines", List.of(quota));
        var batch = Map.of("planId", "12001", "planVersion", 2, "lines", List.of(assigned));
        var detail = Map.of("id", id, "version", 1, "number", plan ? "YA001" : "AA001", "status", "DRAFT");
        return switch (key) {
            case "GET /openapi/annual/plan/page", "GET /openapi/annual/allocation/page" ->
                    Map.of("query", Map.of("pageNum", 1, "pageSize", 50),
                            "data", Map.of("pageNum", 1, "pageSize", 50, "pages", 1, "total", 1,
                                    "emptyFlag", false, "list", List.of(detail)));
            case "GET /openapi/annual/plan/{id}", "GET /openapi/annual/allocation/{id}" ->
                    Map.of("path", Map.of("id", id), "data", detail);
            case "GET /openapi/annual/plan/options", "GET /openapi/annual/allocation/options" ->
                    Map.of("query", Map.of("source", plan ? "seriesId" : "designerId"));
            case "GET /openapi/annual/plan/exports", "GET /openapi/annual/allocation/exports" ->
                    Map.of("query", Map.of("status", "DRAFT"));
            case "GET /openapi/annual/plan/{id}/row-fields/export", "GET /openapi/annual/allocation/{id}/row-fields/export" ->
                    Map.of("path", Map.of("id", id), "query", Map.of("section", "lines"));
            case "POST /openapi/annual/plan/{id}/row-fields/import", "POST /openapi/annual/allocation/{id}/row-fields/import" ->
                    Map.of("path", Map.of("id", id), "query", Map.of("section", "lines"), "data", Map.of(lineId, rowPatch));
            case "GET /openapi/annual/plan/{id}/lines/exports", "GET /openapi/annual/allocation/{id}/lines/exports" ->
                    Map.of("path", Map.of("id", id));
            case "POST /openapi/annual/plan", "POST /openapi/annual/allocation" ->
                    Map.of("body", plan ? annual : batch, "data", id);
            case "PUT /openapi/annual/plan", "PUT /openapi/annual/allocation" ->
                    Map.of("body", Map.of("id", id, "version", 1, "rowImportRevision", 5,
                            "lines", List.of(Map.of("id", lineId, "rowExtensions", rowPatch))), "data", id);
            case "POST /openapi/annual/allocation/items" ->
                    Map.of("body", Map.of("id", id, "version", 2, "lineIds", List.of("15001")));
            case "PUT /openapi/annual/plan/approval", "PUT /openapi/annual/allocation/approval",
                 "PUT /openapi/annual/plan/revocation", "PUT /openapi/annual/allocation/revocation",
                 "PUT /openapi/annual/plan/cancellation", "PUT /openapi/annual/allocation/cancellation" ->
                    Map.of("body", Map.of("id", id, "version", 1));
            default -> Map.of();
        };
    }
    /**
     * 仅对 /openapi/material/ 中有特定字段组合要求的操作提供示例。
     * @param key 请求方法和路径模板
     * @return 当前操作的示例，未指定时返回空映射
     */
    private static Map<String, Object> material(String key) {
        // 开发单的临时主键、保存行键和正式面料主键分别举例，避免把三者混用。
        if (key.contains(" /openapi/material/development")) return development(key);
        if (key.contains(" /openapi/material/technique")) {
            // 一级和二级的真实主键分开，查询与保存版本一一对应。
            var main = Map.of("id", "12001", "version", 2, "kind", "TYPE", "code", "FT01",
                    "name", "针织", "nameEn", "Knit", "commonName", "针织面料");
            return switch (key) {
                case "GET /openapi/material/technique/page" -> Map.of(
                        "query", Map.of("kind", "TYPE", "pageNum", 1, "pageSize", 50),
                        "data", Map.of("pageNum", 1, "pageSize", 50, "pages", 1, "total", 1,
                                "emptyFlag", false, "list", List.of(main)));
                case "GET /openapi/material/technique/{id}" -> Map.of("path", Map.of("id", "12001"), "data", main);
                case "GET /openapi/material/technique/exports" -> Map.of("query", Map.of("kind", "TYPE", "parentId", "12001"));
                case "POST /openapi/material/technique" -> Map.of("body", Map.of("kind", "TYPE", "parentId", "12001",
                        "parentVersion", 2, "code", "FT01-01", "name", "单面平针", "nameEn", "Single jersey"), "data", "12002");
                case "PUT /openapi/material/technique" -> Map.of("body", Map.of(
                        "id", "12002", "version", 0, "commonName", "汗布"));
                case "DELETE /openapi/material/technique" -> Map.of("body", Map.of("id", "12002", "version", 1));
                default -> Map.of();
            };
        }
        if (key.contains(" /openapi/material/gallery")) {
            // 分类与材质示例分开，不使用真实文件、应用或账号。
            boolean category = key.contains("/gallery-category");
            var item = category
                    ? Map.of("id", "12011", "version", 3, "code", "GA01", "name", "平纹")
                    : Map.of("id", "12012", "version", 1, "name", "原白平纹", "categoryId", "12011",
                            "categoryLabel", "GA01 · 平纹", "status", "DRAFT", "picture", true, "pictureType", "png");
            var id = category ? "12011" : "12012";
            int version = category ? 3 : 1;
            var action = Map.of("id", id, "version", version);
            if (key.endsWith("/page")) return Map.of("query", Map.of("pageNum", 1, "pageSize", 20),
                    "data", Map.of("pageNum", 1, "pageSize", 20, "pages", 1, "total", 1, "list", List.of(item), "emptyFlag", false));
            if (key.endsWith("/exports")) return Map.of("query", Map.of("keyword", "平纹"));
            if (key.endsWith("/options")) return Map.of("data", List.of(Map.of("value", "12011", "label", "GA01 · 平纹")));
            if (key.endsWith("/{id}/picture")) return Map.of("path", Map.of("id", id), "query", Map.of("version", version));
            if (key.endsWith("/{id}/picture/preview")) return Map.of(
                    "path", Map.of("id", id), "query", Map.of("version", version),
                    "data", Map.of("truncated", false, "sheets", List.of(Map.of(
                            "title", "演示", "columns", List.of("A"), "numbers", List.of(1), "rows", List.of(List.of("布样"))))));
            if (key.endsWith("/{id}/pictures")) return Map.of("path", Map.of("id", id), "query", Map.of("version", version),
                    "body", Map.of("file", "@swatch.png"), "data", "12014");
            if (key.endsWith("/pictures")) return Map.of("body", Map.of("file", "@swatch.png"), "data", "12013");
            if (key.endsWith("/{fileId}")) return Map.of("path", Map.of("fileId", "12013"));
            if (key.endsWith("/{id}")) return Map.of("path", Map.of("id", id), "data", item);
            if (key.endsWith("/unapprove")) return Map.of("body", Map.of("id", id, "version", version + 1));
            if (key.endsWith("/approve") || key.startsWith("DELETE ")) return Map.of("body", action);
            if (key.startsWith("PUT ")) return Map.of("body", Map.of("id", id, "version", version, "remark", "归档"));
            return Map.of("body", category ? Map.of("code", "GA01", "name", "平纹")
                    : Map.of("categoryId", "12011", "categoryVersion", 3, "name", "原白平纹", "picture", "12013"), "data", id);
        }
        if (key.contains(" /openapi/material/process")) return materialProcess(key);
        if (key.contains(" /openapi/workstation/")) {
            // 设备组、机台、人员方案和实际派工的来源键始终分开。
            var equipment = Map.of("id", "32001", "version", 2, "code", "EQ01", "status", "ENABLED", "name", "平缝机组");
            var line = Map.of("stepId", "431", "employeeId", "11");
            var person = Map.of("mode", "PERSON", "mpsId", "430", "mpsVersion", 3, "teamId", "23", "lines", List.of(line));
            var plan = Map.of("id", "32101", "version", 2, "number", "WS001", "mode", "PERSON", "status", "APPROVED",
                    "mpsId", "430", "mpsVersion", 3, "teamId", "23", "lines", List.of(Map.of(
                            "id", "32201", "stepId", "431", "employeeId", "11", "borrowed", false)));
            var action = Map.of("id", "32101", "version", 2);
            return switch (key) {
                case "GET /openapi/workstation/equipment/page", "GET /openapi/workstation/plan/page" -> Map.of(
                        "query", Map.of("pageNum", 1, "pageSize", 50),
                        "data", Map.of("pageNum", 1, "pageSize", 50, "pages", 1, "total", 1,
                                "emptyFlag", false, "list", List.of(key.contains("/equipment/") ? equipment : plan)));
                case "GET /openapi/workstation/equipment/{id}" -> Map.of("path", Map.of("id", "32001"), "data", equipment);
                case "GET /openapi/workstation/equipment/exports" -> Map.of("query", Map.of("parentId", "32001"));
                case "POST /openapi/workstation/equipment" -> Map.of("body", Map.of("status", "ENABLED", "parentId", "32001",
                        "parentVersion", 2, "name", "一号平缝机", "stationNo", "A01"), "data", "32002");
                case "PUT /openapi/workstation/equipment" -> Map.of("body", Map.of(
                        "id", "32002", "version", 0, "specification", "标准针距"));
                case "DELETE /openapi/workstation/equipment" -> Map.of("body", Map.of("id", "32002", "version", 1));
                case "GET /openapi/workstation/plan/{id}" -> Map.of("path", Map.of("id", "32101"), "data", plan);
                case "GET /openapi/workstation/plan/{id}/row-fields/export",
                        "POST /openapi/workstation/plan/{id}/row-fields/import" ->
                        Map.of("path", Map.of("id", "32101"), "query", Map.of("section", "lines"));
                case "GET /openapi/workstation/plan/{id}/lines/exports" -> Map.of("path", Map.of("id", "32101"));
                case "GET /openapi/workstation/plan/exports" -> Map.of("query", Map.of("mode", "PERSON", "status", "DRAFT"));
                case "GET /openapi/workstation/plan/options" -> Map.of("query", Map.of("source", "TEAM", "keyword", "一组"));
                case "GET /openapi/workstation/plan/operations" -> Map.of("query", Map.of("mpsId", "430"),
                        "data", Map.of("version", 3, "steps", List.of(Map.of("id", "431", "operationId", "104", "label", "01 平缝"))));
                case "GET /openapi/workstation/plan/copies/preview" -> Map.of("query", Map.of("sourceId", "32101",
                        "sourceVersion", 2, "mpsId", "440", "skipBorrowed", true), "data",
                        Map.of("assignments", List.of(Map.of("stepId", "441", "employeeId", "11", "borrowed", false))));
                case "GET /openapi/workstation/plan/dispatch-lines" -> Map.of("query", Map.of("ticketId", "103",
                        "operationId", "104", "employeeId", "11"), "data", List.of(Map.of(
                        "id", "32101", "version", 2, "lineId", "32201", "stepId", "431", "label", "WS001 平缝")));
                case "POST /openapi/workstation/plan" -> Map.of("body", person, "data", "32101");
                case "PUT /openapi/workstation/plan" -> Map.of("body", Map.of(
                        "id", "32101", "version", 0, "mpsVersion", 3, "lines", List.of(Map.of("id", "32201", "stationNo", "01"))));
                case "POST /openapi/workstation/plan/copies" -> Map.of("body", Map.of("sourceId", "32101", "sourceVersion", 2,
                        "target", Map.of("mode", "PERSON", "mpsId", "440", "mpsVersion", 1, "teamId", "23",
                                "lines", List.of(Map.of("stepId", "441", "employeeId", "11")))), "data", "32102");
                case "PUT /openapi/workstation/plan/copies" -> Map.of("body", Map.of(
                        "sourceId", "32101", "sourceVersion", 2, "skipBorrowed", true, "target", Map.of(
                        "id", "32102", "version", 0, "mpsVersion", 1, "lines", List.of(
                                Map.of("id", "32203"), Map.of("stepId", "441", "employeeId", "11")))), "data", "32102");
                case "GET /openapi/workstation/plan/dispatches/{id}" -> Map.of("path", Map.of("id", "10001"),
                        "data", List.of(Map.of("id", "32101", "number", "WS001", "mode", "PERSON", "label", "01 平缝")));
                case "POST /openapi/workstation/plan/dispatches" -> Map.of("body", Map.of(
                        "plan", action, "lineId", "32201", "job", Map.of("employeeId", "11", "planDate", "2026-12-31",
                                "planQuantity", "10", "processId", "104", "ticketId", "103")), "data", "10001");
                case "PUT /openapi/workstation/plan/approval", "PUT /openapi/workstation/plan/cancellation",
                        "PUT /openapi/workstation/plan/revocation" -> Map.of("body", action);
                default -> Map.of();
            };
        }
        return switch (key) {
            case "DELETE /openapi/material/accessory/changes/approval",
                    "DELETE /openapi/material/item/changes/approval",
                    "POST /openapi/material/accessory/barcodes",
                    "POST /openapi/material/item/barcodes",
                    "PUT /openapi/material/accessory/changes/approval",
                    "PUT /openapi/material/item/changes/approval" ->
                    Map.of("body", Map.of("id", "10001", "version", 0));
            case "GET /openapi/material/accessory/{id}/barcodes",
                    "GET /openapi/material/item/{id}/barcodes" ->
                    Map.of("data", List.of(Map.of("barcode", "MB000001", "colorCode", "01", "materialId",
                    "10001", "spec", "100")));
            case "GET /openapi/material/conversion/inbound-source",
                    "GET /openapi/material/conversion/issue-source" ->
                    Map.of("data", Map.of("materialId", "123", "materialType", "fabric", "unit", "公斤"),
                    "query", Map.of("sourceId", "102"));
            case "GET /openapi/material/conversion/{id}/history" ->
                    Map.of("data", List.of(Map.of("occurTime", "2026-12-29 09:00:00", "operation",
                    "新增")));
            case "GET /openapi/material/pricing/{id}/row-fields/export",
                    "POST /openapi/material/pricing/{id}/row-fields/import" ->
                    Map.of("query", Map.of("section", "parts"));
            case "POST /openapi/material/accessory/changes" ->
                    Map.of("body", Map.of("changeCategoryId", "1001", "changeName", "示例纽扣", "changeReason",
                    "修订分类", "id", "10001", "version", 0));
            case "POST /openapi/material/item/changes" ->
                    Map.of("body", Map.of("changeCategoryId", "1001", "changeName", "示例斜纹布", "changeReason",
                    "修订分类", "id", "10001", "version", 0));
            case "PUT /openapi/material/accessory/merger",
                    "PUT /openapi/material/item/merger" ->
                    Map.of("body", Map.of("id", "10001", "targetId", "10003", "targetVersion", 2, "version",
                    0));
            case "PUT /openapi/material/category/position" ->
                    Map.of("body", Map.of("direction", "UP", "id", "10001", "version", 0));
            case "PUT /openapi/material/conversion/position" ->
                    Map.of("body", Map.of("direction", "up", "id", "10001", "version", 0));
            default -> Map.of();
        };
    }

    /**
     * 面料开发单使用同一组合成资料串联预览、开单和办理。各动作示例均以重新查询的版本为准。
     * @param key 当前方法和路径模板
     * @return 仅属于本次操作的参数和成功数据，不含真实人员或供方信息
     */
    private static Map<String, Object> development(String key) {
        // 审批行引用已保存的开发明细，转单引用临时资料。两个版本独立递增。
        var first = Map.of("id", "12001", "version", 0);
        var second = Map.of("id", "12002", "version", 0);
        return switch (key) {
            case "GET /openapi/material/development/sources/{id}" ->
                    Map.of("path", Map.of("id", "13001"), "query", Map.of("editing", false),
                            "data", Map.of("materialId", "13001", "materialVersion", 2, "materialCode", "WL261230000001",
                                    "materialName", "斜纹布", "name", "斜纹布", "composition", "纯棉", "weight", "180 g/㎡",
                                    "spec", "常规", "specifications", List.of("常规", "加厚")));
            case "POST /openapi/material/development/temporaries" ->
                    Map.of("body", developmentMaterial(false, false), "data", "11001");
            case "PUT /openapi/material/development/temporaries" ->
                    Map.of("body", Map.of("id", "11001", "version", 0, "costPrice", "12.50"));
            case "GET /openapi/material/development/temporaries/{id}" ->
                    Map.of("path", Map.of("id", "11001"), "data", developmentMaterial(true, false));
            case "GET /openapi/material/development/temporaries/page" ->
                    Map.of("query", Map.of("pageNum", 1, "pageSize", 20, "keyword", "试样", "includeTransferred", false),
                            "data", Map.of("pageNum", 1, "pageSize", 20, "pages", 1, "total", 2, "emptyFlag", false,
                                    "list", List.of(developmentMaterial(true, false), developmentMaterial(true, true))));
            case "POST /openapi/material/development" ->
                    Map.of("body", Map.of("fillDate", "2026-12-30", "name", "春季样布", "technique", "预缩",
                            "lines", List.of(Map.of("temporaryId", "11001", "temporaryVersion", 1),
                                    Map.of("temporaryId", "11002", "temporaryVersion", 0))), "data", "10001");
            case "PUT /openapi/material/development" ->
                    Map.of("body", Map.of("id", "10001", "version", 0, "remark", "核对克重",
                            "lines", List.of(Map.of("id", "12001", "version", 0, "rowExtensions",
                                    Map.of("ext_10003", List.of("A01"))), second)));
            case "GET /openapi/material/development/page" ->
                    Map.of("query", Map.of("pageNum", 1, "pageSize", 20, "status", "DRAFT"),
                            "data", Map.of("pageNum", 1, "pageSize", 20, "pages", 1, "total", 1,
                                    "emptyFlag", false, "list", List.of(developmentHeader(false))));
            case "GET /openapi/material/development/{id}" ->
                    Map.of("path", Map.of("id", "10001"), "data", developmentHeader(true));
            case "GET /openapi/material/development/{id}/history" ->
                    Map.of("path", Map.of("id", "10001"), "data", List.of(
                            Map.of("occurTime", "2026-12-30 09:00:00", "operation", "新增面料开发单")));
            case "GET /openapi/material/development/exports" -> Map.of("query", Map.of("status", "DRAFT"));
            case "PUT /openapi/material/development/lines/approvals" ->
                    Map.of("body", Map.of("id", "10001", "version", 0, "lines", List.of(first, second),
                            "dimensions", List.of("QUALITY", "COLOR")));
            case "PUT /openapi/material/development/lines/rejections" ->
                    Map.of("body", Map.of("id", "10001", "version", 0, "lines", List.of(first),
                            "dimensions", List.of("PRICE"), "reason", "请确认含税报价"));
            case "PUT /openapi/material/development/lines/archives" ->
                    Map.of("body", Map.of("id", "10001", "version", 0, "lines", List.of(first, second)));
            case "GET /openapi/material/development/{id}/row-fields/export" ->
                    Map.of("path", Map.of("id", "10001"), "query", Map.of("section", "lines"));
            case "POST /openapi/material/development/{id}/row-fields/import" ->
                    Map.of("path", Map.of("id", "10001"), "query", Map.of("section", "lines"),
                            "body", Map.of("file", "@development.xlsx"), "data", Map.of("12001", Map.of("ext_10003", List.of("A01"))));
            case "PUT /openapi/material/development/approvals" -> Map.of("body", Map.of("id", "10001", "version", 0));
            case "PUT /openapi/material/development/closures",
                    "PUT /openapi/material/development/revocations" -> Map.of("body", Map.of("id", "10001", "version", 1));
            case "PUT /openapi/material/development/reopenings" -> Map.of("body", Map.of("id", "10001", "version", 2));
            default -> Map.of();
        };
    }

    /**
     * 组合独立临时料与有序多色资料。新建不可写入系统主键、版本、编码及可修改提示。
     * @param saved 是否返回已保存的临时档案
     * @param second 是否为第二份试样
     * @return 合成的临时面料资料
     */
    private static Map<String, Object> developmentMaterial(boolean saved, boolean second) {
        var data = new java.util.LinkedHashMap<String, Object>();
        data.put("name", second ? "试样二" : "试样一");
        data.put("categoryId", "14001");
        data.put("purchaseUnitId", "14002");
        data.put("processUnitId", "14002");
        data.put("gramWeight", second ? "210" : "180");
        data.put("fabricWidth", "150");
        data.put("composition", "纯棉");
        data.put("spec", second ? "加厚" : "常规");
        data.put("colors", List.of(Map.of("code", "01", "name", "湖蓝", "sortOrder", 0),
                Map.of("code", "02", "name", "深蓝", "sortOrder", 1)));
        if (saved) {
            data.put("costPrice", second ? "13.00" : "12.50");
            data.put("id", second ? "11002" : "11001");
            data.put("version", second ? 0 : 1);
            data.put("temporaryCode", second ? "LM261230000002" : "LM261230000001");
            data.put("temporaryEditable", true);
        }
        return data;
    }

    /**
     * 复用列表的单头数据，在详情中将临时主键和版本与开发行主键和版本分开。
     * @param detail 列表不加载明细
     * @return 待审核的面料开发单
     */
    private static Map<String, Object> developmentHeader(boolean detail) {
        var header = new java.util.LinkedHashMap<String, Object>();
        header.put("id", "10001");
        header.put("version", 0);
        header.put("number", "MD261230000001");
        header.put("fillDate", "2026-12-30");
        header.put("name", "春季样布");
        header.put("technique", "预缩");
        header.put("status", "DRAFT");
        header.put("revokeAllowed", false);
        if (detail) {
            var lines = new java.util.ArrayList<Map<String, Object>>();
            for (boolean second : List.of(false, true)) {
                var item = developmentMaterial(true, second);
                item.remove("temporaryEditable");
                item.put("temporaryId", item.put("id", second ? "12002" : "12001"));
                item.put("temporaryVersion", item.put("version", 0));
                item.put("qualityState", "PENDING");
                item.put("qualityAvailable", true);
                item.put("colorState", "PENDING");
                item.put("priceState", "PENDING");
                item.put("archived", false);
                item.put("archiveAvailable", true);
                lines.add(item);
            }
            header.put("lines", lines);
        }
        return header;
    }

    /**
     * 仅对 /openapi/order/ 中有特定字段组合要求的操作提供示例。
     * @param key 请求方法和路径模板
     * @return 当前操作的示例，未指定时返回空映射
     */
    private static Map<String, Object> order(String key) {
        return switch (key) {
            case "PUT /openapi/order/custom/technical-snapshot" ->
                    Map.of("body", Map.of("id", "10001", "version", 1), "data", "10001");
            case "POST /openapi/order/material-plan/reservations" ->
                    Map.of("body", Map.of("id", "410", "version", 3, "rows", List.of(
                            Map.of("sourceBomId", "420", "sourceLineId", "431"))), "data", "410");
            case "POST /openapi/order/production-order/sample-transfers" ->
                    Map.of("query", Map.of("sampleOrderId", "10008", "sampleOrderVersion", 1), "data", "10001");
            case "GET /openapi/order/track/page", "GET /openapi/order/track/exports" ->
                    Map.of("query", Map.of("milestoneName", "裁剪", "milestoneLate", true));
            case "GET /openapi/order/track/{id}" ->
                    // 按订单主键查询，主动要求核对已过账的自制整件入库行。
                    Map.of("query", Map.of("milestoneName", "裁剪", "selfReceipts", true));
            case "GET /openapi/order/custom/exports" ->
                    Map.of("query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/order/custom/page" ->
                    Map.of("data", Map.of("list", List.of(Map.of("customerId", "101", "dueDate", "2027-01-10",
                    "id", "10001", "kind", "CUSTOM", "lines", List.of(Map.of("lineRemark", "按样", "quantity", "2", "skuId",
                    "102")), "version", 0)), "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/order/custom/{id}" ->
                    Map.of("data", Map.of("customerId", "101", "dueDate", "2027-01-10", "id", "10001",
                    "kind", "CUSTOM", "lines", List.of(Map.of("lineRemark", "按样", "quantity", "2", "skuId", "102")),
                    "version", 1, "technicalData", List.of(Map.of("itemCode", "DEMO-01", "version", 3, "attachmentFiles", List.of()))));
            case "GET /openapi/order/custom/{id}/history" ->
                    Map.of("data", List.of(Map.of("occurTime", "2026-12-29 09:00:00", "operation",
                    "新增")));
            case "GET /openapi/order/custom/{id}/row-fields/export",
                    "POST /openapi/order/custom/{id}/row-fields/import" ->
                    Map.of("query", Map.of("section", "lines"));
            case "GET /openapi/order/production-order/sandbox-source/{id}" ->
                    Map.of("data", Map.of("currencyId", "12", "externalNo", "ERP001", "partyId", "11",
                    "remark", "模拟订单"));
            case "GET /openapi/order/production-order/{id}/finished-holds" ->
                    Map.of("data", List.of(Map.of("batch", "PC-35", "id", "51", "lineId", "19", "lotId",
                    "35", "quantity", "3", "warehouseName", "成品仓")));
            case "GET /openapi/order/production-order/{id}/finished-lots" ->
                    Map.of("data", List.of(Map.of("available", "3", "batch", "PC-35", "lineId", "19",
                    "lotId", "35", "warehouseName", "成品仓")), "query", Map.of("lineId", "19", "warehouseId", "20"));
            case "GET /openapi/order/task/approvals/{id}" ->
                    Map.of("data", Map.of("pending", true, "records", List.of(Map.of("action", "抄送",
                    "createTime", "2026-12-29 09:00:00", "revision", 1)), "restartable", false, "retryable", false, "revision",
                    1, "version", 1));
            case "GET /openapi/order/task/{id}/accessory-issues",
                    "GET /openapi/order/task/{id}/fabric-issues" ->
                    Map.of("data", Map.of("productionId", "101", "reports", List.of(), "warehouseId",
                    "602", "warehouseName", "示例仓库"), "query", Map.of("version", 1));
            case "GET /openapi/order/task/{id}/receipts" ->
                    Map.of("data", Map.of("productionId", "101", "reports", List.of(Map.of("available",
                    "15", "label", "BG001", "value", "301")), "warehouseId", "602", "warehouseName", "示例仓库"), "query",
                    Map.of("version", 1));
            case "POST /openapi/order/custom" ->
                    Map.of("body", Map.of("customerId", "101", "dueDate", "2027-01-10", "kind", "CUSTOM",
                    "lines", List.of(Map.of("lineRemark", "按样", "quantity", "2", "skuId", "102"))), "data", "10001");
            case "POST /openapi/order/production-order/finished-holds" ->
                    Map.of("body", Map.of("id", "10001", "lineId", "19", "lotId", "35", "quantity",
                    "3", "version", 0));
            case "PUT /openapi/order/custom" ->
                    Map.of("body", Map.of("dueDate", "2027-01-11", "id", "10001", "version", 0), "data",
                    "10001");
            case "PUT /openapi/order/custom/approve",
                    "PUT /openapi/order/custom/cancel",
                    "PUT /openapi/order/custom/finance",
                    "PUT /openapi/order/custom/produce",
                    "PUT /openapi/order/custom/reverse",
                    "PUT /openapi/order/custom/submit",
                    "PUT /openapi/order/custom/unapprove",
                    "PUT /openapi/order/custom/unfinance",
                    "PUT /openapi/order/custom/withdraw" ->
                    Map.of("body", Map.of("id", "10001", "version", 0), "data", "10001");
            case "PUT /openapi/order/production-order/bom/adjustments" ->
                    Map.of("body", Map.of("id", "10001", "rows", List.of(Map.of("id", "102", "lossRate",
                    "3", "quantity", "1.252")), "version", 0), "data", 1);
            case "PUT /openapi/order/production-order/bom/snapshots" ->
                    Map.of("body", Map.of("id", "10001", "version", 0), "data", 1);
            case "PUT /openapi/order/production-order/finished-holds/releases" ->
                    Map.of("body", Map.of("holdId", "51", "id", "10001", "version", 1));
            case "PUT /openapi/order/production-order/reviews/approveAccessory",
                    "PUT /openapi/order/production-order/reviews/approveColors",
                    "PUT /openapi/order/production-order/reviews/approveFabric",
                    "PUT /openapi/order/production-order/reviews/approveHours",
                    "PUT /openapi/order/production-order/reviews/approveInstructions",
                    "PUT /openapi/order/production-order/reviews/approvePacking",
                    "PUT /openapi/order/production-order/reviews/recall",
                    "PUT /openapi/order/production-order/reviews/release",
                    "PUT /openapi/order/production-order/reviews/submit",
                    "PUT /openapi/order/production-order/reviews/unapproveAccessory",
                    "PUT /openapi/order/production-order/reviews/unapproveColors",
                    "PUT /openapi/order/production-order/reviews/unapproveFabric",
                    "PUT /openapi/order/production-order/reviews/unapproveHours",
                    "PUT /openapi/order/production-order/reviews/unapproveInstructions",
                    "PUT /openapi/order/production-order/reviews/unapprovePacking",
                    "PUT /openapi/order/production-order/reviews/withdraw" ->
                    Map.of("body", Map.of("id", "10001", "version", 0));
            case "PUT /openapi/order/task/approvals/agreements" ->
                    Map.of("body", Map.of("id", "10001", "opinion", "核对无误", "revision", 1, "version",
                    1), "data", "10001");
            case "PUT /openapi/order/task/approvals/copies" ->
                    Map.of("body", Map.of("copyUserId", "201", "id", "10001", "revision", 1, "version",
                    1), "data", "10001");
            case "PUT /openapi/order/task/approvals/rejections" ->
                    Map.of("body", Map.of("id", "10001", "opinion", "请核实数量", "revision", 1, "version",
                    1), "data", "10001");
            case "PUT /openapi/order/task/approvals/restarts",
                    "PUT /openapi/order/task/approvals/retries" ->
                    Map.of("body", Map.of("id", "10001", "revision", 1, "version", 1), "data", "10001");
            case "PUT /openapi/order/task/batch/warehouses" ->
                    Map.of("body", Map.of("tasks", List.of(Map.of("id", "10001", "version", 0)), "warehouseId",
                    "602"), "data", List.of("10001"));
            default -> Map.of();
        };
    }

    /**
     * 仅对 /openapi/partner/ 中有特定字段组合要求的操作提供示例。
     * @param key 请求方法和路径模板
     * @return 当前操作的示例，未指定时返回空映射
     */
    private static Map<String, Object> partner(String key) {
        return switch (key) {
            // 两类列表仅示意有准入查看权的结果，编辑能力由详情单独计算。
            case "GET /openapi/partner/factory/page", "GET /openapi/partner/supplier/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("id", "10001",
                            "code", "DEMO-01", "name", "示例", "admitted", true, "version", 1, "extensionVersion", 1)),
                            "pageNum", 1, "pageSize", 20, "pages", 1, "total", 1));
            // 开放加工厂详情不投影准入状态，已准入档案不能直接改编码。
            case "GET /openapi/partner/factory/{id}" ->
                    Map.of("data", Map.of("id", "10001", "code", "DEMO-01", "name", "示例",
                            "codeWritable", false, "nameWritable", true, "version", 1, "extensionVersion", 1));
            // 已准入供应商不能直接改编码或供货类型，开放详情也不返回管理端的变更申请提示。
            case "GET /openapi/partner/supplier/{id}" ->
                    Map.of("data", Map.of("id", "10001", "code", "DEMO-01", "name", "示例", "admitted", true,
                            "basicWritable", true, "codeWritable", false, "supplierTypeWritable", false,
                            "version", 1, "extensionVersion", 1));
            case "POST /openapi/partner/supplier/external" ->
                    Map.of("body", Map.of("name", "DEMO-外部供方", "supplierType", 3, "externalCode", "EXT-001",
                            "externalMode", "DISPLAY", "externalBasis", "DEMO-外部准入单-001"), "data", 10001);
            case "PUT /openapi/partner/supplier/external" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "extensionVersion", 1, "name", "DEMO-外部供方",
                            "supplierType", 3, "externalCode", "EXT-001", "externalMode", "DISPLAY",
                            "externalBasis", "DEMO-外部准入单-002"));
            case "POST /openapi/partner/supplier/accounts", "POST /openapi/partner/factory/accounts" ->
                    Map.of("data", List.of("10002"));
            case "GET /openapi/partner/supplier/{id}/accounts", "GET /openapi/partner/factory/{id}/accounts" ->
                    Map.of("data", List.of(Map.of("id", "22", "archiveId", "10001", "bankAccount", "****1234",
                            "status", 0, "remark", "待复核")));
            case "GET /openapi/partner/supplier/{id}/accounts/{accountId}/plaintext",
                    "GET /openapi/partner/factory/{id}/accounts/{accountId}/plaintext" ->
                    Map.of("data", Map.of("id", "22", "archiveId", "10001", "bankAccount", "0000001234"));
            case "GET /openapi/partner/account-change/{id}/plaintext" ->
                    Map.of("data", Map.of("id", "10001", "accountId", "22", "beforeBankAccount", "0000001222",
                            "bankAccount", "0000001234"));
            case "DELETE /openapi/partner/account-change",
                    "PUT /openapi/partner/account-change/approval",
                    "PUT /openapi/partner/account-change/revocation" ->
                    Map.of("body", Map.of("id", "10001", "version", 0));
            case "GET /openapi/partner/account-change/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("accountId", "22",
                    "archiveId", "11", "id", "10001", "remark", "更名", "supplier", true, "version", 0)), "pageNum", 1, "pageSize",
                    20, "pages", 1, "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/partner/account-change/{id}" ->
                    Map.of("data", Map.of("accountId", "22", "archiveId", "11", "id", "10001", "remark",
                    "更名", "supplier", true, "version", 0));
            case "GET /openapi/partner/account-change/{id}/history" ->
                    Map.of("data", List.of(Map.of("occurTime", "2026-12-29 09:00:00", "operation",
                    "新增")));
            case "POST /openapi/partner/account-change" ->
                    Map.of("body", Map.of("accountId", "22", "accountVersion", 0, "archiveId", "11",
                    "bankAccount", "000123", "imageId", "33", "payee", "示例户名", "remark", "更名", "supplier", true), "data",
                    "10001");
            case "PUT /openapi/partner/account-change" ->
                    Map.of("body", Map.of("id", "10001", "remark", "核对名称", "version", 0));
            default -> Map.of();
        };
    }

    /**
     * 仅对 /openapi/performance/ 中有特定字段组合要求的操作提供示例。
     * @param key 请求方法和路径模板
     * @return 当前操作的示例，未指定时返回空映射
     */
    private static Map<String, Object> performance(String key) {
        return switch (key) {
            case "GET /openapi/performance/account/deletions",
                    "GET /openapi/performance/account/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("employeeId",
                    "11", "id", "10001", "performanceBonus", "100", "period", "2026-12", "version", 0)), "pageNum", 1,
                    "pageSize", 20, "pages", 1, "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/performance/account/exports",
                    "GET /openapi/performance/rule/exports" ->
                    Map.of("query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/performance/account/pending" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("id", "20", "number",
                    "RW001", "title", "产前复核", "version", 1)), "pageNum", 1, "pageSize", 20, "pages", 1, "total", 1), "query",
                    Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/performance/account/{id}" ->
                    Map.of("data", Map.of("employeeId", "11", "id", "10001", "performanceBonus", "100",
                    "period", "2026-12", "version", 0));
            case "GET /openapi/performance/account/{id}/history",
                    "GET /openapi/performance/rule/{id}/history" ->
                    Map.of("data", List.of(Map.of("occurTime", "2026-12-29 09:00:00", "operation",
                    "新增")));
            case "GET /openapi/performance/rule/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("baseAmount",
                    "120.50", "enabled", true, "grade", "一级", "id", "10001", "kind", "POSITION", "maxHours", "12", "minHours",
                    "0", "position", "车缝", "version", 0)), "pageNum", 1, "pageSize", 20, "pages", 1, "total", 1), "query",
                    Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/performance/rule/{id}" ->
                    Map.of("data", Map.of("baseAmount", "120.50", "enabled", true, "grade", "一级", "id",
                    "10001", "kind", "POSITION", "maxHours", "12", "minHours", "0", "position", "车缝", "version", 0));
            case "POST /openapi/performance/account" ->
                    Map.of("body", Map.of("employeeId", "11", "performanceBonus", "100", "period",
                    "2026-12", "bonusTerm", 2), "data", 10001);
            case "POST /openapi/performance/account/bonus-batches" ->
                    Map.of("body", Map.of("rows", List.of(Map.of("employeeId", "11", "performanceBonus", "100",
                            "period", "2026-12", "bonusTerm", 2))), "data", List.of("10001"));
            case "POST /openapi/performance/account/generation-batches" ->
                    Map.of("body", Map.of("rows", List.of(Map.of("adjustRate", "90", "classRate", "100",
                            "employeeId", "11", "taskId", "20", "taskVersion", 1))), "data", List.of("10002"));
            case "PUT /openapi/performance/account/approval-batches" ->
                    Map.of("body", Map.of("rows", List.of(Map.of("id", "10001", "version", 0),
                            Map.of("id", "10002", "version", 0))), "data", List.of("10001", "10002"));
            case "POST /openapi/performance/account/closures" ->
                    Map.of("body", Map.of("closeReason", "无需核算", "taskId", "20", "taskVersion", 1),
                    "data", 10001);
            case "POST /openapi/performance/account/generations" ->
                    Map.of("body", Map.of("adjustRate", "90", "classRate", "100", "employeeId", "11",
                    "taskId", "20", "taskVersion", 1), "data", 10001);
            case "POST /openapi/performance/rule" ->
                    Map.of("body", Map.of("baseAmount", "120.50", "enabled", true, "grade", "一级", "kind",
                    "POSITION", "maxHours", "12", "minHours", "0", "position", "车缝"), "data", "10001");
            case "PUT /openapi/performance/account" ->
                    Map.of("body", Map.of("id", "10001", "remark", "核对", "version", 0), "data", 10001);
            case "PUT /openapi/performance/account/approvals",
                    "PUT /openapi/performance/account/removals",
                    "PUT /openapi/performance/account/reopenings",
                    "PUT /openapi/performance/account/withdrawals" ->
                    Map.of("body", Map.of("id", "10001", "version", 0), "data", 10001);
            case "PUT /openapi/performance/rule/approvals",
                    "PUT /openapi/performance/rule/withdrawals" ->
                    Map.of("body", Map.of("id", "10001", "version", 0), "data", "10001");
            case "PUT /openapi/performance/rule" ->
                    Map.of("body", Map.of("baseAmount", "125.00", "id", "10001", "version", 0), "data",
                    "10001");
            default -> Map.of();
        };
    }

    /**
     * 仅对 /openapi/pieces/ 中有特定字段组合要求的操作提供示例。
     * @param key 请求方法和路径模板
     * @return 当前操作的示例，未指定时返回空映射
     */
    private static Map<String, Object> pieces(String key) {
        return switch (key) {
            case "GET /openapi/pieces/stock/exports" ->
                    Map.of("query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/pieces/stock/kits" ->
                    Map.of("data", List.of(Map.of("color", "白色", "itemCode", "K001", "kitQty", 5, "perSet",
                    2, "sizeName", "M")), "query", Map.of("ticketId", "101"));
            case "GET /openapi/pieces/stock/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("id", "10001",
                    "quantity", 12, "remark", "交接", "ticketId", "101", "version", 0, "warehouseId", "201", "boxCode", "BOX-01")), "pageNum",
                    1, "pageSize", 20, "pages", 1, "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20, "boxCode", "BOX-01"));
            case "GET /openapi/pieces/stock/stock" ->
                    Map.of("data", List.of(Map.of("available", 10, "balance", 12, "reserved", 2, "warehouseId",
                    "201")), "query", Map.of("ticketId", "101"));
            case "GET /openapi/pieces/stock/warehouses" ->
                    Map.of("data", List.of(Map.of("warehouseId", "201", "warehouseName", "半成品仓")),
                    "query", Map.of("semi", true));
            case "GET /openapi/pieces/stock/{id}" ->
                    Map.of("data", Map.of("id", "10001", "quantity", 12, "remark", "交接", "ticketId",
                    "101", "version", 0, "warehouseId", "201", "boxCode", "BOX-01"));
            case "POST /openapi/pieces/stock/cutIn/batches", "POST /openapi/pieces/stock/semiIn/batches" ->
                    Map.of("body", Map.of("rows", List.of(
                            Map.of("ticketId", "101", "ticketVersion", 0, "quantity", 12, "warehouseId", "201", "boxCode", "BOX-01"),
                            Map.of("ticketId", "102", "ticketVersion", 0, "quantity", 10, "warehouseId", "201", "boxCode", "BOX-02"))),
                            "data", List.of("301", "302"));
            case "PUT /openapi/pieces/stock/approve/batches", "PUT /openapi/pieces/stock/unapprove/batches",
                    "PUT /openapi/pieces/stock/post/batches", "PUT /openapi/pieces/stock/reverse/batches",
                    "PUT /openapi/pieces/stock/void/batches" ->
                    Map.of("body", Map.of("rows", List.of(Map.of("id", "301", "version", 1), Map.of("id", "302", "version", 2))),
                            "data", List.of("301", "302"));
            case "POST /openapi/pieces/stock/cutIn", "POST /openapi/pieces/stock/semiIn" ->
                    Map.of("body", Map.of("quantity", 12, "boxCode", "BOX-01", "ticketId", "101",
                            "ticketVersion", 0, "warehouseId", "201"), "data", 10001);
            case "POST /openapi/pieces/stock/cutOut",
                    "POST /openapi/pieces/stock/semiCount",
                    "POST /openapi/pieces/stock/semiOut" ->
                    Map.of("body", Map.of("quantity", 12, "remark", "交接", "ticketId", "101", "ticketVersion",
                    0, "warehouseId", "201"), "data", 10001);
            case "POST /openapi/pieces/stock/cutIssue" ->
                    Map.of("body", Map.of("factoryId", "203", "quantity", 12, "remark", "交接", "ticketId",
                    "101", "ticketVersion", 0, "warehouseId", "201"), "data", 10001);
            case "POST /openapi/pieces/stock/cutReturn" ->
                    Map.of("body", Map.of("quantity", 12, "remark", "交接", "sourceId", "301", "ticketId",
                    "101", "ticketVersion", 0, "warehouseId", "201"), "data", 10001);
            case "POST /openapi/pieces/stock/cutTransfer",
                    "POST /openapi/pieces/stock/semiTransfer" ->
                    Map.of("body", Map.of("quantity", 12, "remark", "交接", "targetWarehouseId", "202",
                    "ticketId", "101", "ticketVersion", 0, "warehouseId", "201"), "data", 10001);
            case "POST /openapi/pieces/stock/semiAdjust" ->
                    Map.of("body", Map.of("quantity", -2, "remark", "交接", "ticketId", "101", "ticketVersion",
                    0, "warehouseId", "201"), "data", 10001);
            case "PUT /openapi/pieces/stock" ->
                    Map.of("body", Map.of("id", "10001", "quantity", "8", "remark", "核实", "version",
                    0), "data", "10001");
            case "PUT /openapi/pieces/stock/approve",
                    "PUT /openapi/pieces/stock/post",
                    "PUT /openapi/pieces/stock/reverse",
                    "PUT /openapi/pieces/stock/unapprove",
                    "PUT /openapi/pieces/stock/void" ->
                    Map.of("body", Map.of("id", "10001", "version", 0), "data", 10001);
            default -> Map.of();
        };
    }

    /**
     * 仅对 /openapi/product/ 中有特定字段组合要求的操作提供示例。
     * @param key 请求方法和路径模板
     * @return 当前操作的示例，未指定时返回空映射
     */
    private static Map<String, Object> product(String key) {
        return switch (key) {
            case "DELETE /openapi/product/application",
                    "DELETE /openapi/product/price-ratio",
                    "DELETE /openapi/product/size-translate",
                    "PUT /openapi/product/application/withdrawals",
                    "PUT /openapi/product/item/attachments/approve",
                    "PUT /openapi/product/item/attachments/revoke",
                    "PUT /openapi/product/item/images/approve",
                    "PUT /openapi/product/item/images/revoke",
                    "PUT /openapi/product/item/parts/approve",
                    "PUT /openapi/product/item/parts/revoke",
                    "PUT /openapi/product/label/approval",
                    "PUT /openapi/product/label/clearance",
                    "PUT /openapi/product/label/removal",
                    "PUT /openapi/product/label/revocation",
                    "PUT /openapi/product/price-ratio/activation",
                    "PUT /openapi/product/price-ratio/suspension" ->
                    Map.of("body", Map.of("id", "10001", "version", 0));
            case "PUT /openapi/product/item/images/rows/approve", "PUT /openapi/product/item/images/rows/revoke",
                    "PUT /openapi/product/item/attachments/rows/approve", "PUT /openapi/product/item/attachments/rows/revoke" -> {
                // 两组各自使用下方详情的初始版本。连续办理多个动作时须重新读取主档和行版本。
                boolean approve = key.endsWith("/approve");
                int version = approve ? 0 : 1;
                var row = key.contains("/images/") ? Map.of("imageId", "10005", "fileId", "20001", "version", version)
                        : Map.of("fileId", "20002", "version", version);
                yield Map.of("body", Map.of("id", "10001", "version", approve ? 1 : 2, "rows", List.of(row)));
            }
            // 两组各自从已保存的未审版本开始，撤审必须使用审核后的新版本。
            case "PUT /openapi/product/item/measurements/approve", "PUT /openapi/product/item/crafts/approve" ->
                    Map.of("body", Map.of("id", "10001", "version", 1));
            case "PUT /openapi/product/item/measurements/revoke", "PUT /openapi/product/item/crafts/revoke" ->
                    Map.of("body", Map.of("id", "10001", "version", 2));
            case "DELETE /openapi/product/price-ratio/charges" ->
                    Map.of("body", Map.of("dispatchId", "123", "id", "124"));
            case "GET /openapi/product/application/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("designDescription",
                    "直筒", "estimateQty", 20, "id", "10001", "name", "条纹上装", "unitId", "1", "version", 0)), "pageNum", 1,
                    "pageSize", 20, "pages", 1, "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/product/application/{id}" ->
                    Map.of("data", Map.of("designDescription", "直筒", "estimateQty", 20, "id", "10001",
                    "name", "条纹上装", "unitId", "1", "version", 0));
            case "GET /openapi/product/craft-bank/exports",
                    "GET /openapi/product/pattern/exports",
                    "GET /openapi/product/price-ratio/exports",
                    "GET /openapi/product/size-translate/exports" ->
                    Map.of("query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/product/craft-bank/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("actions", List.of(Map.of("frequency",
                    "2", "motion", "取片", "node", "上衣", "operation", "车缝", "rate", "3", "rateUnit", "MINUTE", "seconds",
                    "10", "sequence", "1")), "id", "10001", "name", "车缝", "version", 0)), "pageNum", 1, "pageSize", 20,
                    "pages", 1, "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/product/craft-bank/{id}" ->
                    Map.of("data", Map.of("actions", List.of(Map.of("frequency", "2", "motion", "取片",
                    "node", "上衣", "operation", "车缝", "rate", "3", "rateUnit", "MINUTE", "seconds", "10", "sequence", "1")),
                    "id", "10001", "name", "车缝", "version", 0));
            case "GET /openapi/product/craft-bank/{id}/history",
                    "GET /openapi/product/pattern/{id}/history" ->
                    Map.of("data", List.of(Map.of("action", "新增", "time", "2026-12-29 09:00:00")));
            case "GET /openapi/product/craft-bank/{id}/row-fields/export",
                    "POST /openapi/product/craft-bank/{id}/row-fields/import" ->
                    Map.of("query", Map.of("section", "actions"));
            case "GET /openapi/product/image-search/candidates" ->
                    Map.of("data", Map.of("nextId", "21", "rows", List.of(Map.of("code", "A01", "fileId",
                    "33", "id", "21", "kind", "正面"))), "query", Map.of("source", "style"));
            case "GET /openapi/product/label/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("approved", false,
                    "date", "2026-12-29", "id", "10001", "number", "LB001", "printCount", 0, "version", 0)), "pageNum",
                    1, "pageSize", 20, "pages", 1, "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/product/label/{id}" ->
                    Map.of("data", Map.of("approved", false, "date", "2026-12-29", "id", "10001", "lines",
                    List.of(Map.of("barcode", "AB01", "id", "10002", "quantity", 2, "skuId", "10003", "skuVersion", 1)),
                    "number", "LB001", "printCount", 0, "version", 0));
            case "GET /openapi/product/label/{id}/row-fields/export",
                    "POST /openapi/product/label/{id}/row-fields/import" ->
                    Map.of("query", Map.of("section", "lines"));
            case "GET /openapi/product/pattern/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("id", "10001",
                    "itemId", "1", "name", "样板", "patternCode", "A1", "revision", "1", "sizes", List.of(Map.of("measurement",
                    "100", "partName", "胸围", "ratio", "1", "sizeName", "M")), "version", 0)), "pageNum", 1, "pageSize",
                    20, "pages", 1, "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/product/pattern/{id}" ->
                    Map.of("data", Map.of("id", "10001", "itemId", "1", "name", "样板", "patternCode",
                    "A1", "revision", "1", "sizes", List.of(Map.of("measurement", "100", "partName", "胸围", "ratio", "1",
                    "sizeName", "M")), "version", 0));
            case "GET /openapi/product/pattern/{id}/size-ratios" ->
                    Map.of("data", Map.ofEntries(Map.entry("id", "10001"), Map.entry("version", 3),
                            Map.entry("itemId", "10002"), Map.entry("itemVersion", 5), Map.entry("itemCode", "DEMO-01"),
                            Map.entry("patternCode", "A1"), Map.entry("revision", "1"), Map.entry("approved", false),
                            Map.entry("ieApproved", false), Map.entry("total", "1.2500"),
                            Map.entry("rows", List.of(
                                    // 系数行键供动态列工作簿匹配，授权动态值按示例列编码返回字符串数组。
                                    Map.of("id", "10004", "itemSizeId", "10003", "itemSizeVersion", 2,
                                            "sizeCode", "M", "sizeName", "中码", "disabled", false,
                                            "coefficient", "1.2500", "rowExtensions", Map.of("ext_10005", List.of("标准版"))),
                                    // 未登记的款码只有来源身份与可用状态，不填虚拟系数、原行键或动态值。
                                    Map.of("itemSizeId", "10006", "itemSizeVersion", 1,
                                            "sizeCode", "L", "sizeName", "大码", "disabled", false)))));
            case "PUT /openapi/product/pattern/{id}/size-ratios" ->
                    Map.of("body", Map.of("version", 3, "itemVersion", 5, "rows", List.of(
                            Map.of("itemSizeId", "10003", "itemSizeVersion", 2, "coefficient", "1.3750"))), "data", "10001");
            case "GET /openapi/product/pattern/{id}/size-ratios/import-template",
                    "POST /openapi/product/pattern/{id}/size-ratios/imports/excel" ->
                    Map.of("query", Map.of("version", 3, "itemVersion", 5));
            case "POST /openapi/product/pattern/{id}/size-ratios/imports" ->
                    Map.of("query", Map.of("version", 3, "itemVersion", 5),
                            "body", Map.of("rows", List.of(Map.of("rowNumber", 2, "data", Map.of(
                                    "itemCode", "DEMO-01", "patternCode", "A1", "revision", "1", "sizeCode", "M",
                                    "coefficient", "1.3750", "total", "1.3750")))));
            case "GET /openapi/product/pattern/{id}/row-fields/export",
                    "POST /openapi/product/pattern/{id}/row-fields/import" ->
                    Map.of("query", Map.of("section", "sizes"));
            case "GET /openapi/product/price-ratio/charges" ->
                    Map.of("data", Map.of("adjustPrice", "11.5", "amount", "115", "basePrice", "10",
                    "dispatchId", "123", "id", "124", "multiple", "0.15", "quantity", "10", "skuId", "10"), "query", Map.of("dispatchId",
                    "123"));
            // 以同一独立款展示授权后的只读字段。款号未审核也可以已有下单许可。
            case "GET /openapi/product/item/page", "GET /openapi/product/item/{id}" -> {
                // 版本一对应允许下单成功后的档案，用于下一步取消下单。
                var item = Map.of("id", "10001", "version", 1, "code", "DEMO-01", "name", "示例上装",
                        "approvedFlag", false, "orderAllowedFlag", true, "orderAllowedTime", "2026-12-30 09:00:00",
                        "designFlag", false, "formalTime", "2026-12-29 08:10:00", "disabledFlag", false);
                // 生产订单使用实际归属于本款的启用配码，示例中的规格主键与款色款码逐一对应。
                var detail = new java.util.LinkedHashMap<String, Object>(item);
                detail.put("colors", List.of(Map.of("id", "10002", "itemId", "10001", "code", "NV", "name", "藏青",
                        "disabledFlag", false)));
                detail.put("sizes", List.of(Map.of("id", "10003", "itemId", "10001", "code", "M", "name", "M",
                        "disabledFlag", false)));
                detail.put("skus", List.of(Map.of("id", "10004", "itemId", "10001", "itemColorId", "10002",
                        "itemSizeId", "10003", "disabledFlag", false)));
                detail.put("imagesApprovedFlag", false);
                detail.put("attachmentsApprovedFlag", false);
                detail.put("images", List.of(Map.of("id", "10005", "itemId", "10001", "fileId", "20001",
                        "imageType", 1, "sortOrder", 1, "version", 0, "approvedFlag", false)));
                detail.put("attachments", List.of("20002"));
                detail.put("attachmentReviews", List.of(Map.of("fileId", "20002", "version", 0, "approvedFlag", false)));
                // 分页保留分页结构，详情只返回本款，实际页容量由公司设置提供。
                yield key.endsWith("/page") ? Map.of("data", Map.of("emptyFlag", false, "list", List.of(item),
                        "pageNum", 1, "pageSize", 20, "pages", 1, "total", 1)) : Map.of("data", detail);
            }
            case "GET /openapi/product/price-ratio/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.ofEntries(Map.entry("categoryId",
                    "220"), Map.entry("dispatchType", "整理"), Map.entry("effectiveDate", "2026-12-29"), Map.entry("id",
                    "10001"), Map.entry("link", "后整"), Map.entry("maxQty", "500"), Map.entry("minQty", "0"), Map.entry("multiple",
                    "0.1500"), Map.entry("specialType", 0), Map.entry("version", 0), Map.entry("warehouseId", "310"))),
                    "pageNum", 1, "pageSize", 20, "pages", 1, "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/product/price-ratio/quotes" ->
                    Map.of("data", Map.of("adjustPrice", "11.5", "amount", "115", "basePrice", "10",
                    "multiple", "0.15"), "query", Map.of("dispatchType", "整理", "quantity", "10", "skuId", "10003", "skuVersion",
                    1, "warehouseId", "310"));
            case "GET /openapi/product/price-ratio/{id}" ->
                    Map.of("data", Map.ofEntries(Map.entry("categoryId", "220"), Map.entry("dispatchType",
                    "整理"), Map.entry("effectiveDate", "2026-12-29"), Map.entry("id", "10001"), Map.entry("link", "后整"),
                    Map.entry("maxQty", "500"), Map.entry("minQty", "0"), Map.entry("multiple", "0.1500"), Map.entry("specialType",
                    0), Map.entry("version", 0), Map.entry("warehouseId", "310")));
            case "GET /openapi/product/size-translate/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("addClothingNotes",
                    false, "addNumber", true, "id", "10001", "sizeCode", "XL2", "translation", "加大", "version", 0)), "pageNum",
                    1, "pageSize", 20, "pages", 1, "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/product/size-translate/translations" ->
                    Map.of("data", Map.of("translation", "XL2 加大"), "query", Map.of("skuId", "10003"));
            case "GET /openapi/product/size-translate/{id}" ->
                    Map.of("data", Map.of("addClothingNotes", false, "addNumber", true, "id", "10001",
                    "sizeCode", "XL2", "translation", "加大", "version", 0));
            case "POST /openapi/product/application" ->
                    Map.of("body", Map.of("designDescription", "直筒", "estimateQty", 20, "name", "条纹上装",
                    "unitId", "1"), "data", "10001");
            case "POST /openapi/product/application/items" ->
                    Map.of("body", Map.of("categoryId", "18", "rows", List.of(Map.of("id", "10001",
                    "version", 0))), "data", List.of("10002"));
            case "POST /openapi/product/brand/sync-preview",
                    "POST /openapi/product/category/sync-preview",
                    "POST /openapi/product/color/sync-preview" ->
                    Map.of("body", Map.of("id", "10001", "version", 0), "data", 1);
            case "POST /openapi/product/category/dispatch-preview",
                    "POST /openapi/product/color-category/dispatch-preview",
                    "POST /openapi/product/color/dispatch-preview",
                    "POST /openapi/product/item/dispatch-preview",
                    "POST /openapi/product/size-group/dispatch-preview",
                    "POST /openapi/product/size/dispatch-preview" ->
                    Map.of("body", Map.of("id", "10001", "target", "演示公司", "version", 0), "data", 1);
            case "POST /openapi/product/craft-bank" ->
                    Map.of("body", Map.of("actions", List.of(Map.of("frequency", "2", "motion", "取片",
                    "node", "上衣", "operation", "车缝", "rate", "3", "rateUnit", "MINUTE", "seconds", "10", "sequence", "1")),
                    "name", "车缝"), "data", "10001");
            case "POST /openapi/product/craft-bank/copies" ->
                    Map.of("body", Map.of("id", "10001", "name", "车缝二版", "version", 0), "data", "10002");
            case "POST /openapi/product/item/{itemId}/tech/customer/approve" ->
                    Map.of("body", Map.of("version", 1), "data", Map.of("approvedFlag", true, "rows",
                    List.of(Map.of("id", "107", "internalCutNo", "CJ001", "name", "胸围", "personName", "示例人员", "sizeText",
                    "100")), "version", 2));
            case "POST /openapi/product/item/{itemId}/tech/customer/revoke" ->
                    Map.of("body", Map.of("version", 1), "data", Map.of("approvedFlag", false, "rows",
                    List.of(Map.of("id", "107", "internalCutNo", "CJ001", "name", "胸围", "personName", "示例人员", "sizeText",
                    "100")), "version", 2));
            case "POST /openapi/product/item/{itemId}/tech/paper/approve" ->
                    Map.of("body", Map.of("version", 1), "data", Map.of("approvedFlag", true, "rows",
                    List.of(Map.of("code", "ZY001", "id", "106", "name", "前片", "paperDate", "2026-12-29", "schemeName",
                    "上装")), "version", 2));
            case "POST /openapi/product/item/{itemId}/tech/paper/revoke" ->
                    Map.of("body", Map.of("version", 1), "data", Map.of("approvedFlag", false, "rows",
                    List.of(Map.of("code", "ZY001", "id", "106", "name", "前片", "paperDate", "2026-12-29", "schemeName",
                    "上装")), "version", 2));
            case "POST /openapi/product/label" ->
                    Map.of("body", Map.of("date", "2026-12-29", "lines", List.of(Map.of("quantity",
                    2, "skuId", "10003", "skuVersion", 1)), "remark", "新品吊牌"), "data", "10001");
            case "POST /openapi/product/pattern" ->
                    Map.of("body", Map.of("itemId", "1", "name", "样板", "patternCode", "A1", "revision",
                    "1", "sizes", List.of(Map.of("measurement", "100", "partName", "胸围", "ratio", "1", "sizeName", "M"))),
                    "data", "10001");
            case "POST /openapi/product/pattern/ie-copies" ->
                    Map.of("body", Map.of("id", "10001", "version", 3, "sourceId", "10002", "sourceVersion", 5,
                            "lineIds", List.of("10005", "10006"), "replace", false, "targetLineIds", List.of("10003")), "data", "10001");
            case "POST /openapi/product/pattern/copies" ->
                    Map.of("body", Map.of("id", "10001", "name", "样板二版", "revision", "2", "version",
                    0), "data", "10002");
            case "POST /openapi/product/price-ratio" ->
                    Map.of("body", Map.of("categoryId", "220", "dispatchType", "整理", "effectiveDate",
                    "2026-12-29", "link", "后整", "maxQty", "500", "minQty", "0", "multiple", "0.1500", "specialType", 0,
                    "warehouseId", "310"), "data", "10001");
            case "POST /openapi/product/price-ratio/charges" ->
                    Map.of("body", Map.of("dispatchId", "123", "lookup", Map.of("dispatchType", "整理",
                    "quantity", "10", "skuId", "10", "skuVersion", 0, "warehouseId", "321")), "data", "124");
            case "POST /openapi/product/size-translate" ->
                    Map.of("body", Map.of("addClothingNotes", false, "addNumber", true, "sizeCode",
                    "XL2", "translation", "加大"), "data", "10001");
            case "PUT /openapi/product/application" ->
                    Map.of("body", Map.of("estimateQty", 25, "id", "10001", "version", 0));
            case "PUT /openapi/product/brand/position" ->
                    Map.of("body", Map.of("direction", "up", "id", "10001", "version", 0));
            case "PUT /openapi/product/craft-bank",
                    "PUT /openapi/product/pattern" ->
                    Map.of("body", Map.of("id", "10001", "remark", "复核", "version", 0), "data", "10001");
            case "PUT /openapi/product/craft-bank/approveNode",
                    "PUT /openapi/product/craft-bank/unapproveNode",
                    "PUT /openapi/product/pattern/approveNode",
                    "PUT /openapi/product/pattern/unapproveNode" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "lineId", "10002"), "data", "10001");
            case "PUT /openapi/product/craft-bank/approve",
                    "PUT /openapi/product/craft-bank/unapprove",
                    "PUT /openapi/product/pattern/approve",
                    "PUT /openapi/product/pattern/approveIe",
                    "PUT /openapi/product/pattern/unapprove",
                    "PUT /openapi/product/pattern/unapproveIe" ->
                    Map.of("body", Map.of("id", "10001", "version", 0), "data", "10001");
            case "PUT /openapi/product/customer-price/batch" ->
                    Map.of("body", Map.of("targets", List.of(Map.of("id", "349", "price", "32.50",
                    "version", 2))));
            // 转正示例保留原码。未授权生成规格或资料尚未齐全时，省略该选项或显式传 false。
            case "PUT /openapi/product/item/formalizations" ->
                    Map.of("body", Map.of("rows", List.of(Map.of("id", "10001", "version", 0)),
                            "generateSkus", false, "autoGenerateItemCode", false));
            case "PUT /openapi/product/item/approvals",
                    "PUT /openapi/product/item/designs",
                    "PUT /openapi/product/item/order-allowances",
                    "PUT /openapi/product/item/revocations" ->
                    Map.of("body", Map.of("rows", List.of(Map.of("id", "10001", "version", 0))));
            // 取消时须重新读取当前版本，不能沿用允许下单前的版本。
            case "PUT /openapi/product/item/order-cancellations" ->
                    Map.of("body", Map.of("rows", List.of(Map.of("id", "10001", "version", 1))));
            case "PUT /openapi/product/item/corrections" ->
                    Map.of("body", Map.of("id", "10001", "remark", "核对款式信息", "version", 0));
            case "PUT /openapi/product/item/generated-colors" ->
                    Map.of("body", Map.of("colorIds", List.of("103"), "rows", List.of(Map.of("id",
                    "10001", "version", 0))));
            case "PUT /openapi/product/item/material/approve",
                    "PUT /openapi/product/item/material/revoke" ->
                    Map.of("body", Map.of("id", "10001", "lineIds", List.of("105"), "version", 0));
            case "PUT /openapi/product/item/material/sample" ->
                    Map.of("body", Map.of("id", "10001", "lineIds", List.of("105"), "sampleId", "104",
                    "sampleVersion", 1, "version", 0, "designToItem", false, "generateSkus", false));
            case "PUT /openapi/product/item/peers" ->
                    Map.of("body", Map.of("peerFields", List.of("designDescription", "theme"),
                    "rows", List.of(Map.of("id", "10001", "version", 0)), "source",
                    Map.of("id", "102", "version", 1)));
            case "PUT /openapi/product/item/quotation-withdrawals",
                    "PUT /openapi/product/item/quotations" ->
                    Map.of("body", Map.of("customerId", "101", "rows", List.of(Map.of("id", "10001",
                    "version", 0))));
            case "PUT /openapi/product/item/volumes" ->
                    Map.of("body", Map.of("rows", List.of(Map.of("id", "10001", "version", 0, "volume",
                    "0.1250"))));
            case "PUT /openapi/product/label" ->
                    Map.of("body", Map.of("id", "10001", "lines", List.of(Map.of("id", "10002", "quantity",
                    3)), "version", 0));
            case "PUT /openapi/product/label/reprint" ->
                    Map.of("body", Map.of("id", "10001", "version", 2), "data", Map.of("approved",
                    true, "date", "2026-12-29", "id", "10001", "lines", List.of(Map.of("barcode", "AB01", "id", "10002",
                    "quantity", 2, "skuId", "10003", "skuVersion", 1)), "number", "LB001", "printCount", 2, "printed",
                    true, "version", 3));
            case "PUT /openapi/product/label/simulation" ->
                    Map.of("body", Map.of("id", "10001", "version", 1), "data", Map.of("approved",
                    true, "date", "2026-12-29", "id", "10001", "lines", List.of(Map.of("barcode", "AB01", "id", "10002",
                    "quantity", 2, "skuId", "10003", "skuVersion", 1)), "number", "LB001", "printCount", 1, "printed",
                    true, "version", 2));
            case "PUT /openapi/product/pattern/applyBank" ->
                    Map.of("body", Map.of("bankId", "12", "bankVersion", 0, "id", "10001", "version",
                    0), "data", "10001");
            case "PUT /openapi/product/price-ratio" ->
                    Map.of("body", Map.of("id", "10001", "multiple", "0.16", "version", 0));
            case "PUT /openapi/product/price/batch" ->
                    Map.of("body", Map.of("costPrice", "0.0000", "itemId", "123", "targets", List.of(Map.of("id",
                    "340", "itemId", "123", "version", 0))));
            case "PUT /openapi/product/size-translate" ->
                    Map.of("body", Map.of("id", "10001", "translation", "加大号", "version", 0));
            default -> Map.of();
        };
    }

    /**
     * 仅对 /openapi/production/ 中有特定字段组合要求的操作提供示例。
     * @param key 请求方法和路径模板
     * @return 当前操作的示例，未指定时返回空映射
     */
    private static Map<String, Object> production(String key) {
        return switch (key) {
            case "GET /openapi/production/schedule/workloads/personnel" ->
                    Map.of("query", Map.of("teamId", "9001", "factoryId", "701", "lineId", "801",
                                    "startDate", "2027-01-04", "endDate", "2027-01-05"),
                            "data", List.of(Map.of("source", capacityDay(true, true), "linked", false,
                                            "target", Map.of("bizDate", "2027-01-04", "working", true, "occupied", "0")),
                                    Map.of("source", capacityDay(true, false), "linked", true,
                                            "target", Map.of("id", "9050", "version", 0, "bizDate", "2027-01-05",
                                                    "working", true, "workers", 8, "shiftHours", "8.00",
                                                    "minutesPerPiece", "12", "capacity", "320",
                                                    "occupied", "0", "available", "320"))));
            case "PUT /openapi/production/schedule/workloads/personnel" ->
                    Map.of("body", Map.of("teamId", "9001", "teamVersion", 4, "factoryId", "701", "lineId", "801",
                            "minutesPerPiece", "12", "days", List.of(
                                    Map.of("source", Map.of("id", "12701", "version", 3)),
                                    Map.of("source", Map.of("id", "12704", "version", 1), "id", "9050", "version", 0))),
                            "data", 2);
            case "GET /openapi/production/schedule/macro-plans" ->
                    Map.of("query", Map.of("factoryId", "10005", "lineId", "10006", "startDate", "2027-01-04",
                            "endDate", "2027-01-05", "period", "WEEK"),
                            "data", List.of(Map.of("startDate", "2027-01-04", "endDate", "2027-01-05",
                                    "workingDays", 2, "missingDays", 0, "capacity", "200", "occupied", "100",
                                    "available", "100", "draftQty", "100", "approvedQty", "0",
                                    "plans", List.of(Map.of("id", "10001", "bizDate", "2027-01-04", "quantity", "100")))));
            case "GET /openapi/production/schedule/capacities/history" ->
                    Map.of("data", List.of(Map.of("action", "新增", "time", "2026-12-29 09:00:00")),
                    "query", Map.of("bizDate", "2026-12-30", "factoryId", "2", "lineId", "3"));
            case "POST /openapi/production/schedule/cross/previews" ->
                    Map.of("body", Map.of("alternatives", List.of(Map.of("capacity", "3", "factoryId",
                    "2", "lineId", "4")), "plan", Map.of("bizDate", "2026-12-30", "capacity", "3", "factoryId", "2", "lineId",
                    "3", "productionId", "11", "quantity", "4")), "data", List.of(Map.of("bizDate", "2026-12-30", "capacity",
                    "3", "factoryId", "2", "lineId", "3", "occupied", "0", "quantity", "3"), Map.of("bizDate", "2026-12-30",
                    "capacity", "3", "factoryId", "2", "lineId", "4", "occupied", "0", "quantity", "1")));
            case "POST /openapi/production/schedule/cross/splits" ->
                    Map.of("body", Map.of("alternatives", List.of(Map.of("capacity", "3", "factoryId",
                    "2", "lineId", "4")), "days", List.of(Map.of("bizDate", "2026-12-30", "capacity", "3", "factoryId",
                    "2", "lineId", "3", "occupied", "0", "quantity", "3"), Map.of("bizDate", "2026-12-30", "capacity",
                    "3", "factoryId", "2", "lineId", "4", "occupied", "0", "quantity", "1")), "plan", Map.of("bizDate",
                    "2026-12-30", "capacity", "3", "factoryId", "2", "lineId", "3", "productionId", "11", "quantity", "4")),
                    "data", List.of("10001", "10002"));
            case "PUT /openapi/production/schedule/groups/releases",
                    "PUT /openapi/production/schedule/groups/reversals" ->
                    Map.of("body", Map.of("rows", List.of(Map.of("id", "10001", "version", 0))), "data",
                    1);
            case "PUT /openapi/production/schedule/moves" ->
                    Map.of("body", Map.of("bizDate", "2026-12-30", "factoryId", "2", "id", "10001",
                    "lineId", "3", "version", 0), "data", "10001");
            case "PUT /openapi/production/schedule/workloads" ->
                    Map.of("body", Map.of("days", List.of(Map.of("bizDate", "2026-12-30", "minutesPerPiece",
                    "12", "shiftHours", "8", "workers", 8)), "factoryId", "2", "lineId", "3"), "data", 1);
            default -> Map.of();
        };
    }

    /**
     * 仅对 /openapi/project/ 中有特定字段组合要求的操作提供示例。
     * @param key 请求方法和路径模板
     * @return 当前操作的示例，未指定时返回空映射
     */
    private static Map<String, Object> project(String key) {
        return switch (key) {
            case "GET /openapi/project/bid/exports",
                    "GET /openapi/project/design/exports" ->
                    Map.of("query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/project/bid/page" ->
                    Map.of("data", Map.of("list", List.of(Map.of("customerId", "101", "dueDate", "2027-02-01",
                    "employeeId", "102", "id", "10001", "lines", List.of(Map.of("bidPrice", "20", "color", "青", "consumption",
                    "1.5", "itemName", "上装", "materialId", "104", "price", "10", "quantity", "3", "size", "M", "styleId",
                    "103")), "name", "春季企划", "version", 0)), "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/project/bid/{id}" ->
                    Map.of("data", Map.of("customerId", "101", "contractNo", "HT001", "contractAmount", "75.00",
                            "id", "10001", "lines", List.of(Map.of("id", "1011", "itemName", "上装", "quantity", "3",
                                    "styleId", "103", "passed", true, "orderPrice", "25.00", "orderAmount", "75.00")),
                            "depositAmount", "10.00", "returnedAmount", "10.00", "version", 9, "depositReturns", List.of(
                                    Map.of("position", 1, "returnDate", "2026-12-29", "amount", "10.00", "reversed", false))));
            case "GET /openapi/project/bid/{id}/history",
                    "GET /openapi/project/design/{id}/history" ->
                    Map.of("data", List.of(Map.of("occurTime", "2026-12-29 09:00:00", "operation",
                    "新增")));
            case "GET /openapi/project/bid/{id}/row-fields/export",
                    "GET /openapi/project/design/{id}/row-fields/export",
                    "POST /openapi/project/bid/{id}/row-fields/import",
                    "POST /openapi/project/design/{id}/row-fields/import" ->
                    Map.of("query", Map.of("section", "lines"));
            case "GET /openapi/project/design/page" ->
                    Map.of("data", Map.of("list", List.of(Map.of("customerId", "101", "dueDate", "2027-02-01",
                    "employeeId", "102", "id", "10001", "lines", List.of(Map.of("color", "青", "itemName", "上装", "quantity",
                    "3", "size", "M", "styleId", "103")), "name", "春季企划", "version", 0)), "total", 1), "query", Map.of("pageNum",
                    1, "pageSize", 20));
            case "GET /openapi/project/design/{id}" ->
                    Map.of("data", Map.of("customerId", "101", "dueDate", "2027-02-01", "employeeId",
                    "102", "id", "10001", "lines", List.of(Map.of("color", "青", "itemName", "上装", "quantity", "3", "size",
                    "M", "styleId", "103", "id", "1011", "series", "春夏通勤", "designerId", "2011",
                    "designerIdLabel", "示例设计师")), "name", "春季企划", "version", 1));
            case "POST /openapi/project/bid" ->
                    Map.of("body", Map.of("closingRequired", true, "depositAmount", "10.00", "customerId", "101", "dueDate", "2027-02-01", "employeeId",
                    "102", "lines", List.of(Map.of("bidPrice", "20", "consumption", "1.5", "itemName", "上装", "materialId",
                    "104", "price", "10", "quantity", "3", "styleId", "103")), "name", "春季企划"), "data", "10001");
            case "POST /openapi/project/design" ->
                    Map.of("body", Map.of("customerId", "101", "dueDate", "2027-02-01", "employeeId",
                    "102", "lines", List.of(Map.of("color", "青", "itemName", "上装", "quantity", "3", "size", "M", "styleId",
                    "103")), "name", "春季企划"), "data", "10001");
            case "PUT /openapi/project/bid",
                    "PUT /openapi/project/design" ->
                    Map.of("body", Map.of("id", "10001", "name", "春季企划修订", "version", 0), "data", "10001");
            case "PUT /openapi/project/bid/approve",
                    "PUT /openapi/project/bid/archive",
                    "PUT /openapi/project/bid/cancel",
                    "PUT /openapi/project/bid/confirm",
                    "PUT /openapi/project/bid/item",
                    "PUT /openapi/project/bid/reverse",
                    "PUT /openapi/project/bid/revoke",
                    "PUT /openapi/project/bid/submit",
                    "PUT /openapi/project/bid/transfer",
                    "PUT /openapi/project/bid/unarchive",
                    "PUT /openapi/project/bid/withdraw",
                    "PUT /openapi/project/design/approve",
                    "PUT /openapi/project/design/cancel",
                    "PUT /openapi/project/design/finish",
                    "PUT /openapi/project/design/item",
                    "PUT /openapi/project/design/reverse",
                    "PUT /openapi/project/design/revoke",
                    "PUT /openapi/project/design/submit",
                    "PUT /openapi/project/design/transfer",
                    "PUT /openapi/project/design/withdraw" ->
                    Map.of("body", Map.of("id", "10001", "version", 0), "data", "10001");
            case "PUT /openapi/project/bid/special-approval" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "opinion", "加急参标，已核验立项材料"), "data", "10001");
            case "PUT /openapi/project/design/allocations" ->
                    Map.of("body", Map.of("id", "10001", "version", 0, "lines",
                            List.of(Map.of("id", "1011", "series", "春夏通勤", "designerId", "2011"))), "data", "10001");
            case "PUT /openapi/project/bid/contract" ->
                    Map.of("body", Map.of("id", "10001", "version", 7, "contractNo", "HT001", "deliveryDate", "2027-03-20",
                            "lines", List.of(Map.of("id", "1011", "orderPrice", "25.00"))), "data", "10001");
            case "POST /openapi/project/bid/deposit-returns" ->
                    Map.of("body", Map.of("id", "10001", "version", 8, "amount", "10.00", "returnDate", "2026-12-29",
                            "fileId", "10005"), "data", "10001");
            case "PUT /openapi/project/bid/deposit-returns/reversal" ->
                    Map.of("body", Map.of("id", "10001", "version", 9, "position", 1), "data", "10001");
            case "PUT /openapi/project/bid/award" ->
                    Map.of("body", Map.of("id", "10001", "version", 6, "opinion", "开标结果已核对", "awards",
                            List.of(Map.of("id", "1011", "passed", true), Map.of("id", "1012", "passed", false,
                                    "opinion", "未入选"))), "data", "10001");
            case "PUT /openapi/project/design/review" ->
                    Map.of("body", Map.of("id", "10001", "opinion", "符合要求", "passed", true, "version",
                    0), "data", "10001");
            case "PUT /openapi/project/bid/reject",
                    "PUT /openapi/project/design/reject" ->
                    Map.of("body", Map.of("id", "10001", "opinion", "请复核样衣尺寸", "version", 0), "data",
                    "10001");
            default -> Map.of();
        };
    }

    /**
     * 仅对 /openapi/quality/ 中有特定字段组合要求的操作提供示例。
     * @param key 请求方法和路径模板
     * @return 当前操作的示例，未指定时返回空映射
     */
    private static Map<String, Object> quality(String key) {
        return switch (key) {
            case "GET /openapi/quality/criterion/exports",
                    "GET /openapi/quality/physical/export",
                    "GET /openapi/quality/workshop/export" ->
                    Map.of("query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/quality/criterion/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("id", "10001",
                    "kind", "CATEGORY", "name", "面料", "sortOrder", 0, "version", 0)), "pageNum", 1, "pageSize", 20, "pages",
                    1, "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/quality/criterion/{id}" ->
                    Map.of("data", Map.of("id", "10001", "kind", "CATEGORY", "name", "面料", "sortOrder",
                    0, "version", 0));
            case "GET /openapi/quality/criterion/{id}/history",
                    "GET /openapi/quality/physical/{id}/history" ->
                    Map.of("data", List.of(Map.of("action", "新增", "time", "2026-12-29 09:00:00")));
            case "GET /openapi/quality/criterion/{id}/selection" ->
                    Map.of("data", List.of(Map.of("id", "10001", "kind", "ITEM", "name", "色差", "parentId",
                    "12", "version", 0)), "query", Map.of("version", 0));
            case "GET /openapi/quality/physical/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("id", "10001",
                    "remark", "送检", "sourceId", "11", "sourceType", "FabricDelivery", "tests", List.of(Map.of("lowerLimit",
                    "-3", "measured", "1", "rowKey", "101", "testName", "缩水率", "upperLimit", "3")), "version", 0)), "pageNum",
                    1, "pageSize", 20, "pages", 1, "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/quality/physical/sources" ->
                    // 订单色行以候选主键送检，校验的是所属生产订单版本。
                    Map.of("data", List.of(Map.of("sourceId", "11", "sourceNumber", "DEMO-MO-01", "sourceVersion",
                    2)), "query", Map.of("sourceType", "OrderColor", "keyword", "MO-01"));
            case "GET /openapi/quality/physical/order-color-prints" ->
                    // 按请求顺序返回两份独立的报告，报告版本与生产订单版本分别核对。
                    Map.of("query", Map.of("ids", List.of("7101", "7102"), "versions", List.of(2, 3)),
                            "data", List.of(
                                    Map.of("id", "7101", "version", 2, "sourceId", "11", "sourceType", "OrderColor",
                                            "status", "SUBMITTED",
                                            "tests", List.of(Map.of("rowKey", "101", "testName", "缩水率", "measured", "1"))),
                                    Map.of("id", "7102", "version", 3, "sourceId", "12", "sourceType", "OrderColor",
                                            "status", "APPROVED",
                                            "tests", List.of(Map.of("rowKey", "102", "testName", "缩水率", "measured", "1.1")))));
            case "GET /openapi/quality/physical/{id}",
                    "GET /openapi/quality/physical/{id}/print" ->
                    Map.of("data", Map.of("id", "10001", "remark", "送检", "sourceId", "11", "sourceType",
                    "FabricDelivery", "tests", List.of(Map.of("lowerLimit", "-3", "measured", "1", "rowKey", "101", "testName",
                    "缩水率", "upperLimit", "3")), "version", 0));
            case "GET /openapi/quality/physical/{id}/row-fields/export",
                    "POST /openapi/quality/physical/{id}/row-fields/import" ->
                    Map.of("query", Map.of("section", "tests"));
            case "GET /openapi/quality/workshop/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("dispatchId",
                    "101", "id", "10001", "inspectorId", "102", "remark", "抽检", "status", "DRAFT", "version", 0)), "pageNum",
                    1, "pageSize", 20, "pages", 1, "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/quality/workshop/summary" ->
                    Map.of("data", List.of(Map.of("acceptedQty", "18", "badQty", "2", "color", "白色",
                    "inspectionQty", "20", "itemCode", "K001", "mpsId", "12")), "query", Map.of("mpsId", "12", "pageNum",
                    1, "pageSize", 20));
            case "GET /openapi/quality/workshop/{id}" ->
                    Map.of("data", Map.of("dispatchId", "101", "id", "10001", "inspectorId", "102",
                    "remark", "抽检", "status", "DRAFT", "version", 0));
            case "GET /openapi/quality/workshop/{id}/history" ->
                    Map.of("data", List.of(Map.of("occurTime", "2026-12-29 09:00:00", "operation",
                    "新增")));
            case "POST /openapi/quality/criterion" ->
                    // 模板设置在项目上，必须选定已有分类并传至少一侧限值。
                    Map.of("body", Map.of("kind", "ITEM", "parentId", "12", "name", "缩水率", "sortOrder", 0,
                            "physicalType", "FABRIC", "physicalMin", "-3", "physicalMax", "3"), "data", 10001);
            case "POST /openapi/quality/physical" ->
                    Map.of("body", Map.of("remark", "藏青色耐洗测试", "sourceId", "11", "sourceType", "OrderColor",
                    "sourceVersion", 2), "data", "10001");
            case "POST /openapi/quality/workshop" ->
                    Map.of("body", Map.of("dispatchId", "101", "inspectorId", "102", "remark", "抽检"),
                    "data", "10001");
            case "PUT /openapi/quality/criterion" ->
                    Map.of("body", Map.of("id", "10001", "name", "面料检测", "version", 0), "data", 10001);
            case "PUT /openapi/quality/criterion/status" ->
                    Map.of("body", Map.of("disabledFlag", true, "id", "10001", "version", 0), "data",
                    "10001");
            case "PUT /openapi/quality/physical" ->
                    Map.of("body", Map.of("id", "10001", "tests", List.of(Map.of("lowerLimit", "-3",
                    "measured", "1", "testName", "缩水率", "upperLimit", "3")), "version", 0), "data", "10001");
            case "PUT /openapi/quality/physical/approve",
                    "PUT /openapi/quality/physical/cancelCount",
                    "PUT /openapi/quality/physical/close",
                    "PUT /openapi/quality/physical/generate",
                    "PUT /openapi/quality/physical/reject",
                    "PUT /openapi/quality/physical/reopen",
                    "PUT /openapi/quality/physical/restore",
                    "PUT /openapi/quality/physical/submit",
                    "PUT /openapi/quality/physical/unapprove",
                    "PUT /openapi/quality/physical/void",
                    "PUT /openapi/quality/physical/withdraw",
                    "PUT /openapi/quality/workshop/assign",
                    "PUT /openapi/quality/workshop/result",
                    "PUT /openapi/quality/workshop/reverse",
                    "PUT /openapi/quality/workshop/void" ->
                    Map.of("body", Map.of("id", "10001", "version", 0), "data", "10001");
            case "PUT /openapi/quality/physical/count" ->
                    Map.of("body", Map.of("actualQty", "10", "barcode", "BC001", "id", "10001", "version",
                    0), "data", "10001");
            case "PUT /openapi/quality/workshop" ->
                    Map.of("body", Map.of("id", "10001", "remark", "复测", "version", 0), "data", "10001");
            case "PUT /openapi/quality/workshop/confirm" ->
                    Map.of("body", Map.of("badQty", "2", "defect", "跳线", "id", "10001", "version",
                    0), "data", "10001");
            default -> Map.of();
        };
    }

    /**
     * 仅对 /openapi/sales/ 中有特定字段组合要求的操作提供示例。
     * @param key 请求方法和路径模板
     * @return 当前操作的示例，未指定时返回空映射
     */
    private static Map<String, Object> sales(String key) {
        return switch (key) {
            case "POST /openapi/sales/order/issue-codes", "POST /openapi/sales/order/discard-codes" ->
                    Map.of("body", Map.of("id", "10001", "version", 2), "data", "10001");
            case "GET /openapi/sales/order/{id}/closing-transfers" ->
                    Map.of("data", List.of(Map.of("orderVersion", 3, "lineIds", List.of("10002", "10003"),
                            "allocationId", "10004", "allocationNumber", "DEMO-PH-01", "allocationVersion", 6,
                            "transferId", "10005", "transferNumber", "DEMO-DB-01", "transferStatus", "DRAFT", "transferVersion", 0)));
            case "GET /openapi/sales/order/{id}/piece-codes" ->
                    Map.of("data", List.of(Map.of("seq", 1, "sku", "DEMO-SKU-01", "pieceCode", "DEMO-PCS-01")));
            case "DELETE /openapi/sales/packaging" ->
                    Map.of("body", Map.of("id", "10001", "version", 0), "data", "10001");
            case "GET /openapi/sales/packaging/orders/{id}" ->
                    Map.of("data", List.of(Map.ofEntries(Map.entry("basePrice", "2"), Map.entry("boxType",
                    1), Map.entry("capacity", 20), Map.entry("customerId", "11"), Map.entry("formula", "BasePrice"), Map.entry("height",
                    "25"), Map.entry("id", "10001"), Map.entry("length", "40"), Map.entry("lines", List.of(Map.of("id",
                    "19", "lineRemark", "双层", "materialId", "123", "usageQty", "1.25"))), Map.entry("lowLimit", "3"), Map.entry("name",
                    "单色小箱"), Map.entry("packMethod", 4), Map.entry("qtyEnd", "500"), Map.entry("qtyStart", "1"), Map.entry("unit",
                    "cm"), Map.entry("upLimit", "2"), Map.entry("version", 0), Map.entry("width", "30"))), "query", Map.of("packedQty",
                    100));
            case "GET /openapi/sales/packaging/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("id", "10001",
                    "name", "单色小箱", "packMethod", 4, "version", 0)), "pageNum", 1, "pageSize", 20, "pages", 1, "total",
                    1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/sales/packaging/tree" ->
                    Map.of("data", List.of(Map.of("id", "10001", "name", "单色小箱")));
            case "GET /openapi/sales/packaging/{id}" ->
                    Map.of("data", Map.ofEntries(Map.entry("basePrice", "2"), Map.entry("boxType",
                    1), Map.entry("capacity", 20), Map.entry("customerId", "11"), Map.entry("formula", "BasePrice"), Map.entry("height",
                    "25"), Map.entry("id", "10001"), Map.entry("length", "40"), Map.entry("lines", List.of(Map.of("id",
                    "19", "lineRemark", "双层", "materialId", "123", "usageQty", "1.25"))), Map.entry("lowLimit", "3"), Map.entry("name",
                    "单色小箱"), Map.entry("packMethod", 4), Map.entry("qtyEnd", "500"), Map.entry("qtyStart", "1"), Map.entry("unit",
                    "cm"), Map.entry("upLimit", "2"), Map.entry("version", 0), Map.entry("width", "30")));
            case "GET /openapi/sales/packaging/{id}/row-fields/export",
                    "POST /openapi/sales/packaging/{id}/row-fields/import" ->
                    Map.of("query", Map.of("section", "lines"));
            case "GET /openapi/sales/packaging/{id}/snapshots" ->
                    Map.of("data", List.of(Map.ofEntries(Map.entry("basePrice", "2"), Map.entry("boxType",
                    1), Map.entry("capacity", 20), Map.entry("customerId", "11"), Map.entry("disabledFlag", false), Map.entry("formula",
                    "BasePrice"), Map.entry("height", "25"), Map.entry("id", "10001"), Map.entry("length", "40"), Map.entry("lines",
                    List.of(Map.of("id", "19", "lineRemark", "双层", "materialId", "123", "usageQty", "1.25"))), Map.entry("lowLimit",
                    "3"), Map.entry("name", "单色小箱"), Map.entry("packMethod", 4), Map.entry("qtyEnd", "500"), Map.entry("qtyStart",
                    "1"), Map.entry("unit", "cm"), Map.entry("upLimit", "2"), Map.entry("version", 0), Map.entry("width",
                    "30"))));
            case "POST /openapi/sales/packaging" ->
                    Map.of("body", Map.ofEntries(Map.entry("basePrice", "2"), Map.entry("boxType",
                    1), Map.entry("capacity", 20), Map.entry("customerId", "11"), Map.entry("formula", "BasePrice"), Map.entry("height",
                    "25"), Map.entry("length", "40"), Map.entry("lines", List.of(Map.of("lineRemark", "双层", "materialId",
                    "123", "usageQty", "1.25"))), Map.entry("lowLimit", "3"), Map.entry("name", "单色小箱"), Map.entry("packMethod",
                    4), Map.entry("qtyEnd", "500"), Map.entry("qtyStart", "1"), Map.entry("unit", "cm"), Map.entry("upLimit",
                    "2"), Map.entry("width", "30")), "data", "10001");
            case "POST /openapi/sales/packaging/copies" ->
                    Map.of("body", Map.of("customerId", "11", "id", "10001", "name", "小箱副本", "version",
                    0), "data", "10002");
            case "PUT /openapi/sales/packaging" ->
                    Map.of("body", Map.of("id", "10001", "name", "单色纸箱", "version", 0), "data", "10001");
            case "PUT /openapi/sales/packaging/status" ->
                    Map.of("body", Map.of("disabledFlag", false, "id", "10001", "version", 0), "data",
                    "10001");
            default -> Map.of();
        };
    }

    /**
     * 仅对 /openapi/sample/ 中有特定字段组合要求的操作提供示例。
     * @param key 请求方法和路径模板
     * @return 当前操作的示例，未指定时返回空映射
     */
    private static Map<String, Object> sample(String key) {
        return switch (key) {
            case "GET /openapi/sample/schedule/orders/{id}/progress" ->
                    Map.of("query", Map.of("details", true), "data", List.of(Map.ofEntries(
                            Map.entry("id", "10011"), Map.entry("nodeName", "裁剪"), Map.entry("employeeName", "示例员工"),
                            Map.entry("startDate", "2026-12-22"), Map.entry("endDate", "2026-12-24"),
                            Map.entry("plannedQuantity", "10"), Map.entry("reportedQuantity", "6"),
                            Map.entry("lastReportDate", "2026-12-23"), Map.entry("attainment", "60"), Map.entry("overdue", true),
                            Map.entry("reports", List.of(
                                    Map.of("id", "10013", "date", "2026-12-23", "number", "DEMO-PG-02", "seq", 1, "quantity", "4"),
                                    Map.of("id", "10012", "date", "2026-12-22", "number", "DEMO-PG-01", "seq", 1, "quantity", "2"))))));
            case "GET /openapi/sample/review/{id}/evidence-export" ->
                    Map.of("query", Map.of("version", 1, "allReviews", true));
            case "GET /openapi/sample/order/{id}/processing-source" ->
                    Map.of("data", Map.of("id","10001","version",2,"number","YP-0001","dueDate","2027-01-10",
                            "styleId","10002","styleName","示例样款","factoryId","10003","factoryName","示例加工厂",
                            "lines",List.of(Map.of("id","10004","version",1,"color","藏青","size","M","quantity","2"))));
            case "POST /openapi/sample/order/processing-drafts" ->
                    Map.of("body",Map.of("id","10001","version",2,"lines",List.of(Map.of("id","10004","version",1)),
                            "draft",Map.of("date","2027-01-02","dueDate","2027-01-10","factoryId","10003","processId","10005",
                                    "lines",List.of(Map.of("lineType","OUTPUT","styleId","10002","color","藏青","size","M",
                                            "quantity","2","price","12.50")))), "data","10006");
            case "GET /openapi/sample/quote/{id}/production-materials" ->
                    Map.of("query", Map.of("version", 1, "productionOrderId", "10002", "productionOrderVersion", 2),
                            "data", Map.of("version", 1, "bound", false, "productionOrderId", "10002",
                                    "productionOrderVersion", 2, "orderNo", "DEMO-002", "rows", List.of(Map.ofEntries(
                                            Map.entry("bomId", "10003"), Map.entry("bomVersion", 0), Map.entry("lineId", "10004"),
                                            Map.entry("lineVersion", 1), Map.entry("action", "UPDATE"), Map.entry("materialId", "10005"),
                                            Map.entry("materialName", "DEMO · 示例面料"), Map.entry("accessoryFlag", false), Map.entry("unitName", "米"),
                                            Map.entry("quantity", "1.25"), Map.entry("lossRate", "2"), Map.entry("price", "10")))));
            case "PUT /openapi/sample/quote/production-materials" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "productionOrderId", "10002",
                            "productionOrderVersion", 2, "rows", List.of(Map.of("bomId", "10003", "bomVersion", 0,
                                    "lineId", "10004", "lineVersion", 1, "replace", true))), "data", "10001");
            case "PUT /openapi/sample/quote/labor-cost" ->
                    Map.of("body", Map.of("id", "10001", "version", 1), "data", "10001");
            case "POST /openapi/sample/wage/batches" ->
                    Map.of("body", Map.of("date", "2026-12-29", "sources", List.of(Map.of("id", "101",
                    "kind", "progress", "patternId", "102", "patternVersion", 1, "version", 2))), "data", List.of("10001"));
            default -> Map.of();
        };
    }

    /**
     * 仅对 /openapi/stock/ 中有特定字段组合要求的操作提供示例。
     * @param key 请求方法和路径模板
     * @return 当前操作的示例，未指定时返回空映射
     */
    private static Map<String, Object> stock(String key) {
        return switch (key) {
            case "GET /openapi/stock/consumecount/{id}/row-fields/export",
                    "GET /openapi/stock/consumein/{id}/row-fields/export",
                    "GET /openapi/stock/consumeout/{id}/row-fields/export",
                    "GET /openapi/stock/consumetransfer/{id}/row-fields/export",
                    "GET /openapi/stock/frame/{id}/row-fields/export",
                    "GET /openapi/stock/toolcount/{id}/row-fields/export",
                    "GET /openapi/stock/toolin/{id}/row-fields/export",
                    "GET /openapi/stock/toolout/{id}/row-fields/export",
                    "GET /openapi/stock/tooltransfer/{id}/row-fields/export",
                    "GET /openapi/stock/transport/{id}/row-fields/export",
                    "POST /openapi/stock/consumecount/{id}/row-fields/import",
                    "POST /openapi/stock/consumein/{id}/row-fields/import",
                    "POST /openapi/stock/consumeout/{id}/row-fields/import",
                    "POST /openapi/stock/consumetransfer/{id}/row-fields/import",
                    "POST /openapi/stock/frame/{id}/row-fields/import",
                    "POST /openapi/stock/toolcount/{id}/row-fields/import",
                    "POST /openapi/stock/toolin/{id}/row-fields/import",
                    "POST /openapi/stock/toolout/{id}/row-fields/import",
                    "POST /openapi/stock/tooltransfer/{id}/row-fields/import",
                    "POST /openapi/stock/transport/{id}/row-fields/import" ->
                    Map.of("query", Map.of("section", "lines"));
            case "GET /openapi/stock/count/collection" ->
                    Map.of("data", List.of(Map.of("balance", "2.9", "eventMark", "1", "label", "B001 · 面料",
                    "lotName", "B001", "materialId", "103", "materialName", "面料", "materialType", "fabric", "value", "102")),
                    "query", Map.of("warehouseId", "101"));
            case "GET /openapi/stock/count/frame-scan" ->
                    Map.of("data", List.of(Map.of("balance", "2.9", "eventMark", "1", "label", "B001 · 面料",
                    "lotName", "B001", "materialId", "103", "materialName", "面料", "materialType", "fabric", "value", "102")),
                    "query", Map.of("code", "FR001", "warehouseId", "101"));
            case "GET /openapi/stock/count/scan" ->
                    Map.of("data", List.of(Map.of("balance", "2.9", "eventMark", "1", "label", "B001 · 面料",
                    "lotName", "B001", "materialId", "103", "materialName", "面料", "materialType", "fabric", "value", "102")),
                    "query", Map.of("code", "AC001", "warehouseId", "101"));
            case "GET /openapi/stock/count/{id}/print" ->
                    Map.of("data", Map.of("date", "2026-12-29", "id", "10001", "number", "PD001", "version",
                    0, "warehouseId", "101"));
            case "GET /openapi/stock/delivery-month/status" ->
                    Map.of("data", Map.of("closed", true, "count", 5, "latest", "2026-11", "month",
                    "2026-11", "version", 1), "query", Map.of("month", "2026-11"));
            case "GET /openapi/stock/finished/skc" ->
                    Map.of("data", Map.of("extensionColumns", List.of(), "list", List.of(Map.of("available",
                    "3", "balance", "3", "color", "白色", "id", "10", "itemCode", "K001")), "total", 1), "query", Map.of("pageNum",
                    1, "pageSize", 20));
            case "GET /openapi/stock/finished/skc/lots" ->
                    Map.of("data", Map.of("extensionColumns", List.of(), "list", List.of(Map.of("available",
                    "3", "balance", "3", "batch", "A1", "color", "白色", "id", "10", "itemCode", "K001")), "total", 1), "query",
                    Map.of("groupKey", "10", "pageNum", 1, "pageSize", 20));
            case "GET /openapi/stock/finished/snapshots" ->
                    Map.of("data", List.of(Map.of("balance", "3", "batch", "A1", "eventMark", "1",
                    "id", "10", "revision", "0"), Map.of("balance", "2", "batch", "A2", "eventMark", "2", "id", "11", "revision",
                    "0")), "query", Map.of("ids", "10,11"));
            case "GET /openapi/stock/finished/trace" ->
                    Map.of("data", List.of(Map.of("id", "10", "sourceKind", "配货单", "sourceNumber",
                    "PH01", "sourceQuantity", "3", "sourceStatus", "已审核")), "query", Map.of("lotId", "10"));
            case "GET /openapi/stock/frame/lots" ->
                    Map.of("data", List.of(Map.of("available", "2.5", "balance", "2.5", "lotName",
                    "B001", "value", "102")), "query", Map.of("frameCode", "FR001", "warehouseId", "101"));
            case "GET /openapi/stock/incoming/exports" ->
                    Map.of("query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/stock/incoming/options" ->
                    Map.of("data", List.of(Map.of("label", "客供料仓", "value", "10001")));
            case "GET /openapi/stock/incoming/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("customerId",
                    "123", "customerItem", "Q001", "date", "2026-12-29", "id", "10001", "price", "5.00", "quantity", "50",
                    "unit", "件", "version", 0, "warehouseId", "456")), "pageNum", 1, "pageSize", 20, "pages", 1, "total",
                    1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/stock/incoming/{id}" ->
                    Map.of("data", Map.of("customerId", "123", "customerItem", "Q001", "date", "2026-12-29",
                    "id", "10001", "price", "5.00", "quantity", "50", "unit", "件", "version", 0, "warehouseId", "456"));
            case "GET /openapi/stock/movement/exports" ->
                    Map.of("query", Map.of("dateEnd", "2026-12-29", "dateStart", "2026-12-01", "kind",
                    "otherin", "mode", "detail", "pageNum", 1, "pageSize", 20));
            case "GET /openapi/stock/movement/page" ->
                    Map.of("data", Map.of("columns", List.of(Map.of("key", "number", "numeric", false,
                    "searchable", true, "title", "单号"), Map.of("key", "quantity", "numeric", true, "searchable", false,
                    "title", "数量")), "list", List.of(Map.of("id", "20", "number", "RK001", "quantity", "5")), "total",
                    1), "query", Map.of("dateEnd", "2026-12-29", "dateStart", "2026-12-01", "kind", "otherin", "mode",
                    "detail", "pageNum", 1, "pageSize", 20));
            case "GET /openapi/stock/packing/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("capacity", 8,
                    "documentNumber", "XS001", "id", "1001", "kind", "sale", "mark", "东区", "version", 4,
                    "bundleCode", "BX-DEMO-01")), "pageNum", 1, "pageSize", 20, "pages", 1, "total", 1),
                    "query", Map.of("pageNum", 1, "pageSize", 20, "bundleCode", "BX-DEMO-01"));
            case "GET /openapi/stock/packing/{id}" ->
                    Map.of("data", Map.of("capacity", 8, "documentNumber", "XS001", "id", "10001",
                    "kind", "sale", "mark", "东区", "version", 0));
            case "GET /openapi/stock/packing/{id}/history",
                    "GET /openapi/stock/transport/{id}/history" ->
                    Map.of("data", List.of(Map.of("occurTime", "2026-12-29 09:00:00", "operation",
                    "新增")));
            case "GET /openapi/stock/packing/{id}/labels" ->
                    Map.of("data", Map.of("boxes", List.of(Map.of("boxCode", "BX001", "id", "21", "pieces",
                    List.of(Map.of("id", "22", "packed", true, "pieceCode", "UC001")), "quantity", 1, "weight", "1.25")),
                    "capacity", 8, "documentNumber", "XS001", "id", "10001", "kind", "sale", "mark", "东区", "version", 0));
            case "GET /openapi/stock/packing/{id}/row-fields/export",
                    "POST /openapi/stock/packing/{id}/row-fields/import" ->
                    Map.of("query", Map.of("section", "boxes"));
            case "GET /openapi/stock/transport/page" ->
                    Map.of("data", Map.of("list", List.of(Map.of("crew", "日班一组", "date", "2026-12-29",
                    "destination", "示例装卸区", "id", "10001", "kind", "DISPATCH", "lines", List.of(), "remark", "装车", "version",
                    0)), "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/stock/transport/sources" ->
                    Map.of("data", List.of(Map.of("available", "12", "label", "出库单 XS001", "value",
                    "11")), "query", Map.of("sourceType", "SALE"));
            case "GET /openapi/stock/transport/{id}",
                    "GET /openapi/stock/transport/{id}/ticket" ->
                    Map.of("data", Map.of("crew", "日班一组", "date", "2026-12-29", "destination", "示例装卸区",
                    "id", "10001", "kind", "DISPATCH", "lines", List.of(), "remark", "装车", "version", 0));
            case "GET /openapi/stock/report/page", "GET /openapi/stock/report/events", "GET /openapi/stock/report/exports" ->
                    Map.of("query", Map.of("dateEnd", "2026-12-29", "endTime", "16:30:00"));
            case "POST /openapi/stock/count/scan-previews", "POST /openapi/stock/count/frame-previews" ->
                    Map.of("body", Map.of("warehouseId", "100", "codes", List.of("001", "002")),
                            "data", List.of(List.of(Map.of("value", "101", "label", "批次一", "eventMark", "1")),
                            List.of(Map.of("value", "102", "label", "批次二", "eventMark", "2"))));
            case "POST /openapi/stock/transfer/scan-previews", "POST /openapi/stock/transfer/frame-previews",
                    "POST /openapi/stock/otherout/frame-previews" ->
                    Map.of("body", Map.of("warehouseId", "100", "codes", List.of("001", "002")),
                            "data", List.of(List.of(Map.of("value", "101", "label", "批次一")),
                            List.of(Map.of("value", "102", "label", "批次二"))));
            case "POST /openapi/stock/transfer/batch-transitions/approve", "POST /openapi/stock/transfer/batch-transitions/post",
                    "POST /openapi/stock/transfer/batch-transitions/reverse", "POST /openapi/stock/transfer/batch-transitions/void" ->
                    Map.of("body", Map.of("documents", List.of(Map.of("id", "10001", "version", 1),
                            Map.of("id", "10002", "version", 3))), "data", List.of("10001", "10002"));
            case "GET /openapi/stock/transfer/{id}/reverse-impact" ->
                    Map.of("path", Map.of("id", "10001"), "query", Map.of("version", 3),
                            "data", Map.of("id", "10001", "version", 3, "statusAfter", "APPROVED",
                                    "lineCount", 2, "followUp", "VOID_TO_RELEASE"));
            case "GET /openapi/stock/allocate/{id}/ratios" ->
                    Map.of("data", Map.of("id", "10001", "version", 1, "number", "PH-001", "status", "DRAFT",
                            "warehouseId", "10002", "warehouseName", "示例仓库", "customerId", "10003", "customerName", "示例客户",
                            "lines", List.of(Map.of("id", "10004", "version", 2, "styleId", "10005", "styleName", "示例款号",
                                    "color", "蓝", "size", "M", "unit", "件", "lotName", "示例批次", "quantity", "5")),
                            "groups", List.of()));
            case "PUT /openapi/stock/allocate/ratios" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "clear", false, "groups", List.of(
                            Map.of("boxCount", 2, "tail", false, "lines", List.of(Map.of("id", "10004", "version", 2, "unitsPerBox", 2))),
                            Map.of("boxCount", 1, "tail", true, "lines", List.of(Map.of("id", "10004", "version", 2, "unitsPerBox", 1))))),
                            "data", "10001");
            case "POST /openapi/stock/allocate/ratio-dispatches" ->
                    Map.of("body", Map.of("id", "10001", "version", 4), "data", List.of("20001", "20002", "20003"));
            case "POST /openapi/stock/allocate/packages" ->
                    Map.of("body", Map.of("documents", List.of(Map.of("id", "10001", "version", 1),
                            Map.of("id", "10002", "version", 2)), "capacity", 12, "combineAllocations", true),
                            "data", List.of("20001"));
            case "POST /openapi/stock/count/{id}/workbook/imports" ->
                    Map.of("body", Map.of("rows", List.of(Map.of("data", Map.of("lot", "B001", "number",
                    "PD001", "quantity", "2.8", "rowKey", "R101", "version", "1"), "rowNumber", 2))), "data", Map.of("invalidCount",
                    0, "rows", List.of(), "savedCount", 1, "status", "SUCCESS", "totalCount", 1, "validCount", 1));
            case "POST /openapi/stock/count/{id}/workbook/imports/excel" ->
                    Map.of("data", Map.of("invalidCount", 0, "rows", List.of(), "savedCount", 1, "status",
                    "SUCCESS", "totalCount", 1, "validCount", 1));
            case "POST /openapi/stock/delivery-month/closures",
                    "POST /openapi/stock/delivery-month/reversals" ->
                    Map.of("body", Map.of("month", "2026-11", "version", 1));
            case "POST /openapi/stock/finished/merges" ->
                    Map.of("body", Map.of("lots", List.of(Map.of("batch", "A1", "eventMark", "1", "id",
                    "10", "revision", "0"), Map.of("batch", "A2", "eventMark", "2", "id", "11", "revision", "0")), "targetId",
                    "10"), "data", "10001");
            case "POST /openapi/stock/incoming" ->
                    Map.of("body", Map.of("incomingProcessIds", List.of("42101"), "customerId", "123", "customerItem", "Q001", "date", "2026-12-29",
                    "price", "5.00", "quantity", "50", "unit", "件", "warehouseId", "456"), "data", "10001");
            case "POST /openapi/stock/incoming/direct-receipts" ->
                    Map.of("body", Map.of("customerId", "123", "warehouseId", "456", "customerItem", "Q001", "unit", "件",
                            "quantity", "12", "price", "5.00", "date", "2026-12-29", "processId", "789",
                            "processRemark", "客户要求锁边", "barcode", "000018"), "data", "10001");
            case "POST /openapi/stock/incoming/receipts" ->
                    Map.of("body", Map.of("barcode", "BC001", "date", "2026-12-29", "quantity", "20",
                    "sourceId", "123", "sourceVersion", 0), "data", "10001");
            case "POST /openapi/stock/incoming/returns",
                    "POST /openapi/stock/incoming/settlements",
                    "POST /openapi/stock/incoming/shipments" ->
                    Map.of("body", Map.of("date", "2026-12-29", "quantity", "20", "sourceId", "123",
                    "sourceVersion", 0), "data", "10001");
            case "POST /openapi/stock/material-month/batch-closures",
                    "POST /openapi/stock/month/batch-closures" ->
                    Map.of("body", Map.of("rows", List.of(Map.of("catchUp", true, "month", "2026-11",
                    "version", 1, "warehouseId", "123"))));
            case "POST /openapi/stock/material-month/locks",
                    "POST /openapi/stock/material-month/recalculations",
                    "POST /openapi/stock/material-month/unlocks",
                    "POST /openapi/stock/month/locks",
                    "POST /openapi/stock/month/recalculations",
                    "POST /openapi/stock/month/unlocks" ->
                    Map.of("body", Map.of("month", "2026-11", "version", 1, "warehouseId", "123"));
            case "POST /openapi/stock/packing" ->
                    Map.of("body", Map.of("capacity", 8, "documentId", "1234", "documentVersion", 1,
                    "kind", "sale", "mark", "东区"), "data", "10001");
            case "POST /openapi/stock/transport" ->
                    Map.of("body", Map.of("crew", "日班一组", "date", "2026-12-29", "destination", "示例装卸区",
                    "kind", "DISPATCH", "lines", List.of(), "remark", "装车"), "data", "10001");
            case "PUT /openapi/stock/packing/actions/combine" ->
                    Map.of("body", Map.of("plans", List.of(Map.of("id", "1001", "version", 3),
                            Map.of("id", "1002", "version", 4)), "codes", List.of("BX001", "BX002")), "data", "BX-DEMO-01");
            case "PUT /openapi/stock/packing/actions/uncombine" ->
                    Map.of("body", Map.of("plans", List.of(Map.of("id", "1001", "version", 4),
                            Map.of("id", "1002", "version", 5)), "codes", List.of("BX-DEMO-01")), "data", "BX-DEMO-01");
            case "PUT /openapi/stock/finished/batches" ->
                    Map.of("body", Map.of("lots", List.of(Map.of("batch", "A1", "eventMark", "1", "id",
                    "10", "revision", "0")), "newBatch", "B1"), "data", "10001");
            case "PUT /openapi/stock/frame/bindings" ->
                    Map.of("body", Map.of("frameCode", "FR001", "id", "10001", "version", 0), "data",
                    "10001");
            case "PUT /openapi/stock/frame/releases",
                    "PUT /openapi/stock/incoming/approval",
                    "PUT /openapi/stock/incoming/cancellation",
                    "PUT /openapi/stock/incoming/posting",
                    "PUT /openapi/stock/incoming/reversal",
                    "PUT /openapi/stock/incoming/withdrawal",
                    "PUT /openapi/stock/packing/actions/cancel",
                    "PUT /openapi/stock/packing/actions/resume",
                    "PUT /openapi/stock/packing/actions/reverse",
                    "PUT /openapi/stock/packing/actions/suspend",
                    "PUT /openapi/stock/transport/approve",
                    "PUT /openapi/stock/transport/cancelConversion",
                    "PUT /openapi/stock/transport/convert",
                    "PUT /openapi/stock/transport/dispatch",
                    "PUT /openapi/stock/transport/finish",
                    "PUT /openapi/stock/transport/recall",
                    "PUT /openapi/stock/transport/reopen",
                    "PUT /openapi/stock/transport/submit",
                    "PUT /openapi/stock/transport/unapprove",
                    "PUT /openapi/stock/transport/void",
                    "PUT /openapi/stock/transport/withdraw" ->
                    Map.of("body", Map.of("id", "10001", "version", 0), "data", "10001");
            case "PUT /openapi/stock/incoming" ->
                    Map.of("body", Map.of("id", "10001", "remark", "核对客供料", "version", 0), "data",
                    "10001");
            case "PUT /openapi/stock/packing" ->
                    Map.of("body", Map.of("id", "10001", "mark", "西区", "version", 0), "data", "10001");
            case "PUT /openapi/stock/packing/actions/inspect" ->
                    Map.of("body", Map.of("boxCode", "BX001", "codes", List.of("UC001"), "id", "10001",
                    "version", 0), "data", "10001");
            case "PUT /openapi/stock/packing/actions/open" ->
                    Map.of("body", Map.of("boxCode", "BX001", "id", "10001", "version", 0), "data",
                    "10001");
            case "PUT /openapi/stock/packing/actions/post" ->
                    Map.of("body", Map.of("codes", List.of("BX001"), "id", "10001", "version", 0),
                    "data", "10001");
            case "PUT /openapi/stock/packing/actions/regroup" ->
                    Map.of("body", Map.of("boxCode", "BX001", "codes", List.of("UC001"), "id", "10001",
                    "targetBox", "BX002", "version", 0), "data", "10001");
            case "PUT /openapi/stock/packing/actions/scan",
                    "PUT /openapi/stock/packing/actions/start",
                    "PUT /openapi/stock/packing/actions/stop",
                    "PUT /openapi/stock/packing/actions/unpack" ->
                    Map.of("body", Map.of("boxCode", "BX001", "id", "10001", "pieceCode", "UC001",
                    "version", 0), "data", "10001");
            case "PUT /openapi/stock/packing/actions/seal" ->
                    Map.of("body", Map.of("boxCode", "BX001", "id", "10001", "version", 0, "weight",
                    "1.25"), "data", "10001");
            case "PUT /openapi/stock/transport" ->
                    Map.of("body", Map.of("id", "10001", "remark", "二号装卸区", "version", 0), "data",
                    "10001");
            default -> Map.of();
        };
    }

    /**
     * 仅对 /openapi/workpay/ 中有特定字段组合要求的操作提供示例。
     * @param key 请求方法和路径模板
     * @return 当前操作的示例，未指定时返回空映射
     */
    private static Map<String, Object> workpay(String key) {
        return switch (key) {
            case "GET /openapi/workpay/hours/page", "GET /openapi/workpay/hours/payable" ->
                    Map.of("query", Map.of("pageNum", 1, "pageSize", 20, "employeeId", "11", "month", "2026-12"),
                            "data", Map.of("emptyFlag", false, "pageNum", 1, "pageSize", 20, "pages", 1, "total", 1,
                                    "list", List.of(Map.of("id", "30201", "number", "TW001", "version", 2,
                                            "workDate", "2026-12-28", "taskName", "样片整理", "hours", "1.5", "price", "12", "amount", "18.00"))));
            case "GET /openapi/workpay/hours/{id}" -> Map.of("path", Map.of("id", "30201"),
                    "data", Map.of("id", "30201", "number", "TW001", "version", 2, "employeeId", "11",
                            "workDate", "2026-12-28", "taskName", "样片整理", "hours", "1.5", "price", "12",
                            "amount", "18.00", "status", "FINANCED"));
            case "GET /openapi/workpay/hours/exports" -> Map.of("query", Map.of("month", "2026-12"));
            case "POST /openapi/workpay/hours" -> Map.of("body", Map.of("employeeId", "11", "workDate", "2026-12-28",
                    "taskName", "样片整理", "startTime", "10:00", "endTime", "11:30",
                    "regularHours", "1", "overtimeHours", "0.5", "price", "12"), "data", "30201");
            case "PUT /openapi/workpay/hours" -> Map.of("body", Map.of("id", "30201", "version", 0, "remark", "复核"));
            case "PUT /openapi/workpay/hours/approve", "PUT /openapi/workpay/hours/revoke",
                 "PUT /openapi/workpay/hours/finance", "PUT /openapi/workpay/hours/unfinance",
                 "PUT /openapi/workpay/hours/void" -> Map.of("body", Map.of("id", "30201", "version", 1));
            case "GET /openapi/workpay/sheet/exports" ->
                    Map.of("query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/workpay/sheet/page" ->
                    Map.of("data", Map.of("emptyFlag", false, "list", List.of(Map.of("employeeId",
                    "11", "id", "10001", "includeReward", false, "items", List.of(Map.of("id", "12", "kind", "TEMP", "price",
                    "2", "processName", "临时修片", "quantity", "3")), "month", "2026-12", "version", 0)), "pageNum", 1, "pageSize",
                    20, "pages", 1, "total", 1), "query", Map.of("pageNum", 1, "pageSize", 20));
            case "GET /openapi/workpay/sheet/{id}" ->
                    Map.of("data", Map.of("employeeId", "11", "id", "10001", "includeReward", false,
                    "items", List.of(Map.of("id", "12", "kind", "TEMP", "price", "2", "processName", "临时修片", "quantity",
                    "3")), "month", "2026-12", "version", 0));
            case "GET /openapi/workpay/sheet/{id}/history" ->
                    Map.of("data", List.of(Map.of("occurTime", "2026-12-29 09:00:00", "operation",
                    "新增")));
            case "GET /openapi/workpay/sheet/{id}/row-fields/export",
                    "POST /openapi/workpay/sheet/{id}/row-fields/import" ->
                    Map.of("query", Map.of("section", "items"));
            case "POST /openapi/workpay/sheet" ->
                    Map.of("body", Map.of("employeeId", "11", "includeReward", false, "items", List.of(Map.of("kind",
                    "TEMP", "price", "2", "processName", "临时修片", "quantity", "3")), "month", "2026-12"), "data", "10001");
            case "PUT /openapi/workpay/sheet" ->
                    Map.of("body", Map.of("id", "10001", "includeReward", true, "version", 0), "data",
                    "10001");
            case "PUT /openapi/workpay/sheet/adjust" ->
                    Map.of("body", Map.of("id", "10001", "itemId", "12", "price", "3.25", "reason",
                    "补差", "version", 0), "data", "10001");
            case "PUT /openapi/workpay/sheet/approve",
                    "PUT /openapi/workpay/sheet/post",
                    "PUT /openapi/workpay/sheet/reverse",
                    "PUT /openapi/workpay/sheet/revoke",
                    "PUT /openapi/workpay/sheet/void" ->
                    Map.of("body", Map.of("id", "10001", "version", 0), "data", "10001");
            default -> Map.of();
        };
    }

    /**
     * 生成按供货组合区分的脱敏样本。价格、等级和版本只说明请求结构。
     * 执行流程：按方法和完整路径匹配 -> 选择相应的查询、写入或审批样本，其他操作沿用模型示例。
     * @param key 目录中已授权配置的操作模板
     * @return 当前操作的查询参数、请求体及成功数据
     */
    private static Map<String, Object> srm(String key) {
        // 同一服务中的资料、评分、审批和历史分别给出可提交的字段，避免传入系统计算值。
        return switch (key) {
            case "PUT /openapi/srm/score/reassignment" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "opinion", "原负责人已调离，重新核实审批人"));
            case "GET /openapi/srm/directory/list" ->
                    Map.of("query", Map.of("mainName", "面料"), "data", List.of(Map.ofEntries(Map.entry("id", "10001"),
                        Map.entry("version", 1), Map.entry("mainName", "面料"), Map.entry("firstName", "网布"),
                        Map.entry("name", "网纱"), Map.entry("importance", 2), Map.entry("materialCategoryIds",
                        List.of("11")), Map.entry("code", "SX-DEMO01"), Map.entry("enabled", true),
                        Map.entry("partnerCount", 1), Map.entry("selectableCount", 1))));
            case "GET /openapi/srm/directory/page" ->
                    Map.of("query", Map.of("keyword", "网纱"), "data", Map.of("list", List.of(Map.ofEntries(Map.entry("id",
                        "10001"), Map.entry("version", 1), Map.entry("mainName", "面料"), Map.entry("firstName", "网布"),
                        Map.entry("name", "网纱"), Map.entry("importance", 2), Map.entry("materialCategoryIds",
                        List.of("11")), Map.entry("code", "SX-DEMO01"), Map.entry("enabled", true),
                        Map.entry("partnerCount", 1), Map.entry("selectableCount", 1))), "total", 1, "pages", 1,
                        "pageNum", 1, "pageSize", 20, "emptyFlag", false));
            case "GET /openapi/srm/directory/{id}" ->
                    Map.of("data", Map.ofEntries(Map.entry("id", "10001"), Map.entry("version", 1), Map.entry("mainName",
                        "面料"), Map.entry("firstName", "网布"), Map.entry("name", "网纱"), Map.entry("importance", 2),
                        Map.entry("materialCategoryIds", List.of("11")), Map.entry("code", "SX-DEMO01"),
                        Map.entry("enabled", true), Map.entry("partnerCount", 1), Map.entry("selectableCount", 1)));
            case "GET /openapi/srm/directory/options" ->
                    Map.of("query", Map.of("mainName", "面料"), "data", List.of(Map.of("value", "10001", "label",
                        "SX-DEMO01 面料 / 网布 / 网纱")));
            case "GET /openapi/srm/directory/{id}/partners" ->
                    Map.of("data", List.of(Map.of("archiveId", "21", "code", "PS-DEMO01", "name", "示例纺织厂",
                        "cooperationState", "FORMAL", "selectable", true)));
            case "POST /openapi/srm/directory" ->
                    Map.of("body", Map.of("mainName", "面料", "firstName", "网布", "name", "网纱", "importance", 2,
                        "materialCategoryIds", List.of("11")), "data", "10001");
            case "PUT /openapi/srm/directory" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "importance", 1));
            case "PUT /openapi/srm/directory/status" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "enabled", true));
            case "POST /openapi/srm/directory/precheck" ->
                    Map.of("body", Map.of("rows", List.of(Map.of("mainName", "面料", "firstName", "网布", "name", "网纱",
                        "importance", 2, "materialCategoryIds", List.of("11")))), "data", List.of(Map.of("rowNumber", 1,
                        "message", "")));
            case "GET /openapi/srm/profile/page" ->
                    Map.of("query", Map.of("archiveType", 1), "data", Map.of("list", List.of(Map.of("id", "10001",
                        "version", 1, "archiveId", "10001", "archiveType", 1, "archiveVersion", 3, "code", "PS-DEMO01",
                        "name", "示例纺织厂", "admitted", true, "invoiceAbility", "YES", "supplyType", "FABRIC")), "total", 1,
                        "pages", 1, "pageNum", 1, "pageSize", 20, "emptyFlag", false));
            // 详情保留已解除组合的版本，变更时回传原始版本与目标分类集合。
            case "GET /openapi/srm/profile/{id}" ->
                    Map.of("query", Map.of("archiveType", 1), "data", Map.ofEntries(Map.entry("id", "10001"),
                        Map.entry("version", 1), Map.entry("archiveId", "10001"), Map.entry("archiveType", 1),
                        Map.entry("archiveVersion", 3), Map.entry("code", "PS-DEMO01"), Map.entry("name", "示例纺织厂"),
                        Map.entry("admitted", true), Map.entry("invoiceAbility", "YES"), Map.entry("supplyType", "FABRIC"),
                        Map.entry("categoryIds", List.of("31")), Map.entry("primaryCategoryId", "31"),
                        Map.entry("categoryVersions", Map.of("31", 2, "32", 3))));
            // 待办示例使用需要会签的停用申请，避免将已直接归档的资料变更误列为待财务复核。
            case "GET /openapi/srm/profile/changes/page" ->
                    Map.of("query", Map.of("archiveType", 1, "mine", true), "data", Map.of("list", List.of(Map.of("id",
                        "10002", "version", 1, "archiveId", "21", "archiveType", 1, "action", "DISABLE", "status",
                        "PENDING", "stage", "DIRECTOR1", "reason", "暂停新业务")), "total", 1, "pages", 1, "pageNum", 1,
                        "pageSize", 20, "emptyFlag", false));
            case "GET /openapi/srm/profile/changes/{id}" ->
                    Map.of("data", Map.of("id", "10001", "version", 1, "archiveId", "10001", "archiveType", 1, "action",
                        "CHANGE", "status", "APPROVED", "stage", "ARCHIVE", "reason", "恢复供货分类并切换主要分类", "previous",
                        Map.of("categoryIds", List.of("31"), "primaryCategoryId", "31"), "proposed",
                        Map.of("categoryIds", List.of("31", "32"), "primaryCategoryId", "32")));
            case "POST /openapi/srm/profile/admissions" ->
                    Map.of("body", Map.of("archiveType", 1, "action", "ADMIT", "name", "示例纺织厂", "categoryIds",
                        List.of("31"), "primaryCategoryId", "31", "supplyType", "FABRIC", "invoiceAbility", "UNKNOWN",
                        "reason", "新增网纱供方"), "data", "10001");
            case "POST /openapi/srm/profile/changes" ->
                    Map.of("body", Map.ofEntries(Map.entry("archiveType", 1), Map.entry("action", "CHANGE"),
                        Map.entry("archiveId", "10001"), Map.entry("archiveVersion", 3), Map.entry("version", 1),
                        Map.entry("supplyType", "FABRIC"), Map.entry("categoryIds", List.of("31", "32")),
                        Map.entry("primaryCategoryId", "32"), Map.entry("categoryVersions", Map.of("31", 2, "32", 3)),
                        Map.entry("reason", "恢复供货分类并切换主要分类")), "data", "10001");
            case "POST /openapi/srm/profile/statuses" ->
                    Map.of("body", Map.of("archiveType", 1, "action", "DISABLE", "archiveId", "21", "archiveVersion", 3,
                        "version", 1, "reason", "暂停新业务"), "data", "10002");
            case "PUT /openapi/srm/profile/decision" ->
                    Map.of("body", Map.of("id", "10002", "version", 1, "decision", "APPROVED", "opinion", "已核对未结业务"));
            case "PUT /openapi/srm/profile/finance" ->
                    Map.of("body", Map.of("id", "10003", "version", 3, "decision", "APPROVED", "opinion", "已复核历史在审票据"));
            case "PUT /openapi/srm/relation/decision",
                    "PUT /openapi/srm/relation/acceptance" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "decision", "APPROVED", "opinion", "核对通过"));
            case "PUT /openapi/srm/profile/withdrawal",
                    "PUT /openapi/srm/relation/withdrawal" ->
                    Map.of("body", Map.of("id", "10001", "version", 1));
            case "PUT /openapi/srm/profile" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "archiveType", 1, "extensions",
                        Map.of("demoRemark", List.of("已核对"))));
            case "GET /openapi/srm/relation/page" ->
                    Map.of("query", Map.of("archiveId", "21"), "data", Map.of("list", List.of(Map.of("id", "10001",
                        "version", 1, "archiveId", "21", "categoryId", "31", "primaryFlag", true, "enabled", true,
                        "categoryPath", "面料 / 网布 / 网纱", "cooperationState", "FORMAL", "effectiveGrade", "A")), "total", 1,
                        "pages", 1, "pageNum", 1, "pageSize", 20, "emptyFlag", false));
            case "GET /openapi/srm/relation/{id}" ->
                    Map.of("data", Map.of("id", "10001", "version", 1, "archiveId", "21", "categoryId", "31",
                        "primaryFlag", true, "enabled", true, "categoryPath", "面料 / 网布 / 网纱", "cooperationState",
                        "FORMAL", "effectiveGrade", "A"));
            case "GET /openapi/srm/relation/archive/{archiveId}" ->
                    Map.of("data", List.of(Map.of("id", "10001", "version", 1, "archiveId", "10001", "categoryId", "31",
                        "primaryFlag", true, "enabled", true, "categoryPath", "面料 / 网布 / 网纱", "cooperationState",
                        "FORMAL", "effectiveGrade", "A")));
            case "GET /openapi/srm/relation/{id}/impact" ->
                    Map.of("data", Map.of("impact", "未发现主供物料、未结采购或在审评分"));
            case "GET /openapi/srm/relation/changes/page" ->
                    Map.of("query", Map.of("mine", true), "data", Map.of("list", List.of(Map.of("id", "10001", "version",
                        1, "archiveId", "21", "relationId", "41", "action", "STATE", "status", "PENDING", "previousState",
                        "FORMAL", "targetState", "LIMITED", "reason", "交期延误")), "total", 1, "pages", 1, "pageNum", 1,
                        "pageSize", 20, "emptyFlag", false));
            case "GET /openapi/srm/relation/changes/{id}" ->
                    Map.of("data", Map.of("id", "10001", "version", 1, "archiveId", "21", "relationId", "41", "action",
                        "STATE", "status", "PENDING", "previousState", "FORMAL", "targetState", "LIMITED", "reason",
                        "交期延误"));
            case "PUT /openapi/srm/relation" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "extensions", Map.of("demoRemark", List.of("已核对"))));
            case "POST /openapi/srm/relation/changes/addition" ->
                    Map.of("body", Map.of("archiveId", "21", "action", "ADD", "categoryIds", List.of("32"), "reason",
                        "扩充供货范围"), "data", "10001");
            case "POST /openapi/srm/relation/changes/primary" ->
                    Map.of("body", Map.of("archiveId", "21", "relationId", "41", "version", 1, "action", "PRIMARY",
                        "reason", "常用类别调整"), "data", "10001");
            case "POST /openapi/srm/relation/changes/removal" ->
                    Map.of("body", Map.of("archiveId", "21", "relationId", "41", "version", 1, "action", "REMOVE",
                        "replacementId", "42", "reason", "停止供货"), "data", "10001");
            case "POST /openapi/srm/relation/changes/restoration" ->
                    Map.of("body", Map.of("archiveId", "21", "relationId", "41", "version", 1, "action", "RESTORE",
                        "reason", "已核对历史状态"), "data", "10001");
            case "POST /openapi/srm/relation/changes/state" ->
                    Map.of("body", Map.of("archiveId", "21", "relationId", "42", "version", 1, "action", "STATE",
                        "targetState", "FORMAL", "replacementId", "42", "reason", "转为正式合作并设为主要分类"), "data", "10001");
            case "POST /openapi/srm/relation/changes/transfer" ->
                    Map.of("body", Map.of("archiveId", "21", "relationId", "41", "version", 1, "action", "TRANSFER",
                        "targetOwnerId", "81", "reason", "负责人轮岗"), "data", "10001");
            case "GET /openapi/srm/rules/page" ->
                    Map.of("data", Map.of("list", List.of(Map.of("name", "示例评估规则", "scope", "COMPANY", "effectiveDate",
                        "2026-12-29", "devWeight", "50", "supplyWeight", "50", "minCoverage", "60", "id", "10001",
                        "version", 1, "status", "DRAFT")), "total", 1, "pages", 1, "pageNum", 1, "pageSize", 20,
                        "emptyFlag", false));
            case "GET /openapi/srm/rules/{id}" ->
                    Map.of("data", Map.of("name", "示例评估规则", "scope", "COMPANY", "effectiveDate", "2026-12-29",
                        "devWeight", "50", "supplyWeight", "50", "minCoverage", "60", "id", "10001", "version", 1,
                        "status", "DRAFT"));
            case "POST /openapi/srm/rules" ->
                    Map.of("body", Map.of("name", "示例评估规则", "scope", "COMPANY", "effectiveDate", "2026-12-29",
                        "devWeight", "50", "supplyWeight", "50", "minCoverage", "60", "items", List.of(Map.of("code",
                        "ypjq", "center", "DEV", "name", "样品交期", "description", "按已核验证据评分", "sort", 1, "weight", "30",
                        "required", true), Map.of("code", "sjjg", "center", "DEV", "name", "设计价格", "description",
                        "按已核验证据评分", "sort", 2, "weight", "15", "required", true), Map.of("code", "pz", "center", "DEV",
                        "name", "品质", "description", "按已核验证据评分", "sort", 3, "weight", "35", "required", true),
                        Map.of("code", "kfnl", "center", "DEV", "name", "开发能力", "description", "按已核验证据评分", "sort", 4,
                        "weight", "20", "required", true), Map.of("code", "zl", "center", "SUPPLY", "name", "质量",
                        "description", "按已核验证据评分", "sort", 5, "weight", "33", "required", false), Map.of("code", "jq",
                        "center", "SUPPLY", "name", "交期", "description", "按已核验证据评分", "sort", 6, "weight", "27",
                        "required", false), Map.of("code", "scjg", "center", "SUPPLY", "name", "生产价格", "description",
                        "按已核验证据评分", "sort", 7, "weight", "15", "required", false), Map.of("code", "cnbz", "center",
                        "SUPPLY", "name", "产能保障", "description", "按已核验证据评分", "sort", 8, "weight", "10", "required",
                        false), Map.of("code", "xyph", "center", "SUPPLY", "name", "响应与配合", "description", "按已核验证据评分",
                        "sort", 9, "weight", "8", "required", false), Map.of("code", "sclhx", "center", "SUPPLY", "name",
                        "生产灵活性", "description", "按已核验证据评分", "sort", 10, "weight", "7", "required", false)), "grades",
                        List.of(Map.of("grade", "S", "total", "9", "dev", "8", "supply", "8.5"), Map.of("grade", "A",
                        "total", "8", "dev", "7", "supply", "7.5"), Map.of("grade", "B", "total", "7", "dev", "6",
                        "supply", "6.5"), Map.of("grade", "C", "total", "6", "dev", "5", "supply", "5.5"), Map.of("grade",
                        "D", "total", "5", "dev", "4", "supply", "4.5"), Map.of("grade", "E", "total", "0", "dev", "0",
                        "supply", "0"))), "data", "10001");
            case "POST /openapi/srm/rules/trial" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "reason", "已核对等级门槛"), "data", Map.of("id", "10001",
                        "version", 1, "affected", 1, "upgraded", 0, "downgraded", 0, "suspended", 0, "status", "DRAFT"));
            case "PUT /openapi/srm/rules/publication" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "reason", "已核对等级门槛"), "data", Map.of("id", "10001",
                        "version", 2, "affected", 1, "upgraded", 0, "downgraded", 0, "suspended", 0, "status", "ACTIVE"));
            case "PUT /openapi/srm/rules/recalculation" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "reason", "已核对等级门槛"), "data", Map.of("id", "10001",
                        "version", 1, "affected", 1, "upgraded", 0, "downgraded", 0, "suspended", 0, "status", "ACTIVE"));
            // 只读演练标志不随更新提交，中心按部门匹配，审批人另行指定。
            case "GET /openapi/srm/rules/settings" ->
                    Map.of("data", Map.of("id", "10001", "version", 1, "devDepartmentId", "11", "devApproverId", "81",
                        "supplyDepartmentId", "12", "supplyApproverId", "82", "devIncludeChildren", true,
                        "supplyIncludeChildren", false, "adminTrial", false));
            case "PUT /openapi/srm/rules/settings" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "reason", "调整两中心的评分审批人",
                        "devDepartmentId", "11", "devApproverId", "83", "supplyDepartmentId", "12", "supplyApproverId", "84",
                        "devIncludeChildren", true, "supplyIncludeChildren", false));
            case "PUT /openapi/srm/rules/switches" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "reason", "关闭试用入口", "material", false));
            case "GET /openapi/srm/score/page" ->
                    Map.of("query", Map.of("archiveId", "21"), "data", Map.of("list", List.of(Map.of("id", "10001",
                        "version", 1, "relationId", "10001", "ruleId", "51", "devScore", "8.0", "supplyScore", "8.0",
                        "totalScore", "8.00", "effectiveGrade", "A")), "total", 1, "pages", 1, "pageNum", 1, "pageSize",
                        20, "emptyFlag", false));
            case "GET /openapi/srm/score/{relationId}" ->
                    Map.of("data", Map.of("id", "10001", "version", 1, "relationId", "10001", "ruleId", "51", "devScore",
                        "8.0", "supplyScore", "8.0", "totalScore", "8.00", "effectiveGrade", "A"));
            case "GET /openapi/srm/score/{relationId}/history" ->
                    Map.of("data", List.of(Map.of("id", "10001", "version", 1, "relationId", "10001", "ruleId", "51",
                        "devScore", "8.0", "supplyScore", "8.0", "totalScore", "8.00", "effectiveGrade", "A")));
            case "GET /openapi/srm/score/applications/page" ->
                    Map.of("query", Map.of("mine", true), "data", Map.of("list", List.of(Map.of("id", "10001", "version",
                        1, "relationId", "41", "ruleId", "51", "center", "DEV", "currentVersion", 2, "status",
                        "PENDING")), "total", 1, "pages", 1, "pageNum", 1, "pageSize", 20, "emptyFlag", false));
            case "GET /openapi/srm/score/applications/{id}" ->
                    Map.of("data", Map.of("id", "10001", "version", 1, "relationId", "41", "ruleId", "51", "center",
                        "DEV", "currentVersion", 2, "status", "PENDING", "needConfirm", true,
                        "canApprove", true, "canReturnOrReject", true));
            case "POST /openapi/srm/score/preview" ->
                    Map.of("body", Map.of("relationId", "41", "ruleId", "51", "version", 2, "center", "DEV", "items",
                        List.of(Map.of("code", "ypjq", "score", "8.0", "reason", "核对样品记录"), Map.of("code", "sjjg",
                        "score", "8.0", "reason", "核对样品记录"), Map.of("code", "pz", "score", "8.0", "reason", "核对样品记录"),
                        Map.of("code", "kfnl", "score", "8.0", "reason", "核对样品记录"))), "data", Map.of("relationId", "41",
                        "ruleId", "51", "center", "DEV", "devScore", "8.0"));
            case "POST /openapi/srm/score/applications" ->
                    Map.of("body", Map.of("relationId", "41", "ruleId", "51", "version", 2, "center", "DEV", "items",
                        List.of(Map.of("code", "ypjq", "score", "8.0", "reason", "核对样品记录"), Map.of("code", "sjjg",
                        "score", "8.0", "reason", "核对样品记录"), Map.of("code", "pz", "score", "8.0", "reason", "核对样品记录"),
                        Map.of("code", "kfnl", "score", "8.0", "reason", "核对样品记录"))), "data", "10001");
            case "PUT /openapi/srm/score/approval" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "decision", "APPROVED", "opinion", "核对通过",
                        "confirmVersion", 2), "data", "APPROVED");
            case "PUT /openapi/srm/score/withdrawal" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "opinion", "补充证据"), "data", "WITHDRAWN");
            case "GET /openapi/srm/review/page" ->
                    Map.of("query", Map.of("status", "PENDING"), "data", Map.of("list", List.of(Map.of("id", "10001",
                        "version", 1, "relationId", "41", "kind", "PERIOD", "center", "DEV", "status", "PENDING",
                        "dueDate", "2027-01-15", "canKeep", true)), "total", 1, "pages", 1, "pageNum", 1, "pageSize", 20,
                        "emptyFlag", false));
            case "GET /openapi/srm/review/{id}" ->
                    Map.of("data", Map.of("id", "10001", "version", 1, "relationId", "41", "kind", "PERIOD", "center",
                        "DEV", "status", "PENDING", "dueDate", "2027-01-15", "canKeep", true));
            case "PUT /openapi/srm/review/keep" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "reason", "本期已核实无变化"), "data", List.of(Map.of("id",
                        "10001", "success", true, "message", "已保持")));
            case "PUT /openapi/srm/review/batch-keep" ->
                    Map.of("body", Map.of("items", List.of(Map.of("id", "10001", "version", 1, "reason", "本期已核实无变化"))),
                        "data", List.of(Map.of("id", "10001", "success", true, "message", "已保持")));
            case "POST /openapi/srm/review/scans" ->
                    Map.of("data", Map.of("processed", 1, "failed", 0, "sent", 1));
            case "GET /openapi/srm/review/incidents/page" ->
                    Map.of("data", Map.of("list", List.of(Map.of("id", "41", "version", 1, "archiveId", "21",
                            "categoryId", "31", "categoryPath", "面料 / 网布 / 网纱")), "total", 1, "pages", 1,
                            "pageNum", 1, "pageSize", 20, "emptyFlag", false));
            case "POST /openapi/srm/review/scan-retries" ->
                    Map.of("body", Map.of("id", "41", "version", 1), "data", Map.of("processed", 1, "failed", 0, "sent", 0));
            case "POST /openapi/srm/review/retries" ->
                    Map.of("body", Map.of("id", "10001", "version", 1), "data", Map.of("processed", 1, "failed", 0, "sent", 1));
            case "GET /openapi/srm/evidence" ->
                    Map.of("query", Map.of("relationId", "41", "dateStart", "2026-12-01", "dateEnd", "2026-12-29"),
                        "data", List.of(Map.of("kind", "PURCHASE", "title", "采购", "sampleCount", 1, "rows",
                        List.of(Map.of("id", "10001", "source", "面料采购单", "sourceId", "91", "itemName", "网纱")))));
            case "GET /openapi/srm/selection/status" ->
                    Map.of("query", Map.of("scene", "MATERIAL"), "data", true);
            case "GET /openapi/srm/selection/candidates" ->
                    Map.of("query", Map.of("scene", "MATERIAL", "categoryId", "31"), "data", Map.of("enabled", true,
                        "strict", true, "candidates", List.of(Map.of("archiveId", "21", "code", "PS-DEMO01", "name",
                        "示例纺织厂", "grade", "A", "limited", false, "warning", false, "stamp", "DEMO-STAMP", "lines",
                        List.of(Map.of("lineNo", 1, "categoryId", "31", "categoryName", "网纱", "grade", "A", "state",
                        "FORMAL")))), "conflicts", List.of()));
            case "POST /openapi/srm/selection/previews" ->
                    Map.of("body", Map.of("scene", "PURCHASE", "itemIds", List.of("101", "102")), "data",
                        Map.of("enabled", true, "strict", true, "candidates", List.of(), "conflicts",
                        List.of("两行没有共同可选的供方")));
            case "GET /openapi/srm/selection/page" ->
                    Map.of("query", Map.of("report", "RATIO", "groupBy", "TOTAL"), "data", Map.of("list",
                        List.of(Map.of("totalCount", 10, "missedCount", 1, "ratio", "10%")), "total", 1, "pages", 1,
                        "pageNum", 1, "pageSize", 20, "emptyFlag", false));
            case "GET /openapi/srm/selection/exports" ->
                    Map.of("query", Map.of("report", "DETAIL", "scene", "PURCHASE"));
            case "POST /openapi/srm/selection/editions" ->
                    Map.of("body", Map.of("report", "RATIO", "groupBy", "TOTAL", "startDate", "2026-12-01",
                            "endDate", "2026-12-29"), "data", "10001");
            case "GET /openapi/srm/selection/editions" ->
                    Map.of("query", Map.of("report", "RATIO"), "data", List.of(Map.of("id", "10001",
                            "createTime", "2026-12-29 16:00:00", "report", "RATIO", "groupBy", "TOTAL",
                            "startDate", "2026-12-01", "endDate", "2026-12-29")));
            case "POST /openapi/srm/bid/artworks" ->
                    Map.of("query", Map.of("sampleId", "201", "categoryId", "31"), "body", Map.of("file", "@artwork.png"),
                            "data", Map.of("id", "302", "fileName", "artwork.png", "fileType", "png", "fileSize", 4096));
            case "POST /openapi/srm/bid/proofs" ->
                    Map.of("query", Map.of("id", "10001", "assignmentId", "71"), "body", Map.of("file", "@proof.pdf"),
                            "data", Map.of("id", "301", "fileName", "proof.pdf", "fileType", "pdf", "fileSize", 8192));
            case "GET /openapi/srm/bid/{id}/files/{fileId}", "DELETE /openapi/srm/bid/files/{fileId}" ->
                    Map.of("path", Map.of("fileId", "301"));
            case "GET /openapi/srm/bid/page" ->
                    Map.of("data", Map.of("list", List.of(Map.of("id", "10001", "version", 1, "status", "OPEN",
                        "deadline", "2027-01-05 18:00:00", "sampleId", "201", "teamName", "样品组", "processNo", "01")),
                        "total", 1, "pages", 1, "pageNum", 1, "pageSize", 20, "emptyFlag", false));
            // 示例按需求行关联有效报价，展示可作为采购价来源的供应商报价。
            case "GET /openapi/srm/bid/{id}" ->
                    Map.of("data", Map.of("id", "10001", "version", 1, "status", "OPEN", "deadline",
                        "2027-01-05 18:00:00", "sampleId", "201", "teamName", "样品组", "processNo", "01", "lines",
                        List.of(Map.of("kind", "METAL", "categoryId", "31", "quantity", "100", "unitName", "件", "spec",
                        "12mm", "material", "铜", "mold", "通用", "id", "61", "roundNo", 1, "lineStatus", "QUOTED")),
                        "quotes", List.of(Map.of("id", "81", "lineId", "61", "archiveId", "21", "assignmentId", "71",
                        "price", "1.50", "quantity", "100", "total", "150.00", "roundNo", 1, "current", true,
                        "canTransferPricing", true))));
            case "POST /openapi/srm/bid" ->
                    Map.of("body", Map.of("sampleId", "201", "teamName", "样品组", "processNo", "01", "designerId", "81",
                        "needSample", false, "deadline", "2027-01-05 18:00:00", "lines", List.of(Map.of("kind", "METAL",
                        "categoryId", "31", "quantity", "100", "unitName", "件", "spec", "12mm", "material", "铜", "mold",
                        "通用"))), "data", "10001");
            case "POST /openapi/srm/bid/assign" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "lineId", "61", "archiveId", "21", "confirmed",
                        true, "reason", "已确认供货范围"), "data", "10001");
            case "POST /openapi/srm/bid/withdraw" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "assignmentId", "71", "reason", "更换规格"), "data",
                        "10001");
            case "POST /openapi/srm/bid/quote" ->
                    Map.of("body", Map.ofEntries(Map.entry("id", "10001"), Map.entry("version", 1),
                        Map.entry("assignmentId", "71"), Map.entry("price", "1.50"), Map.entry("quantity", "100"),
                        Map.entry("unitName", "件"), Map.entry("currencyId", "1"), Map.entry("taxIncluded", true),
                        Map.entry("taxFee", "0"), Map.entry("moldFee", "50.00"), Map.entry("allocated", true),
                        Map.entry("deliveryDate", "2027-01-15"), Map.entry("proofId", "301")), "data", "10001");
            case "POST /openapi/srm/bid/award" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "quoteId", "311", "confirmed", true, "reason",
                        "交期满足要求"), "data", "10001");
            case "POST /openapi/srm/bid/change" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "quoteId", "312", "confirmed", true, "reason",
                        "原供方无法按期交货"), "data", "10001");
            case "POST /openapi/srm/bid/reopen" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "lineId", "61", "deadline", "2027-01-08 18:00:00",
                        "reason", "补充技术要求"), "data", "10001");
            case "POST /openapi/srm/bid/approve" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "requestId", "321", "approved", true, "reason",
                        "已核对报价"), "data", "10001");
            case "POST /openapi/srm/bid/transfer" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "lineId", "61", "materialId", "101", "confirmed",
                        true, "spec", "12mm", "minQty", "100", "validFrom", "2027-01-01", "validTo", "2027-01-31",
                        "taxIncluded", true), "data", "10001");
            case "POST /openapi/srm/bid/close" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "reason", "需求已终止"), "data", "10001");
            case "POST /openapi/srm/bid/void" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "reason", "需求重复"), "data", "10001");
            case "GET /openapi/srm/migration/page" ->
                    Map.of("data", Map.of("list", List.of(Map.of("id", "10001", "version", 1, "batchNo", "DEMO-20261229",
                        "sourceSystem", "WEAVER", "objectType", "CATEGORY", "state", "CHECKED", "totalCount", 1,
                        "failCount", 0)), "total", 1, "pages", 1, "pageNum", 1, "pageSize", 20, "emptyFlag", false));
            case "GET /openapi/srm/migration/{id}" ->
                    Map.of("data", Map.of("id", "10001", "version", 1, "batchNo", "DEMO-20261229", "sourceSystem",
                        "WEAVER", "objectType", "CATEGORY", "state", "CHECKED", "totalCount", 1, "failCount", 0, "lines",
                        List.of(Map.of("id", "61", "lineNo", 1, "result", "READY"))));
            case "POST /openapi/srm/migration/prechecks" ->
                    Map.of("body", Map.of("batchNo", "DEMO-20261229", "sourceSystem", "WEAVER", "objectType", "CATEGORY",
                        "templateVersion", "SRM-1", "cutoffTime", "2026-12-29 18:00:00", "lines",
                        List.of(Map.of("sourceId", "DEMO-C1", "sourceTime", "2026-12-28 10:00:00", "targetId", "31",
                        "code", "SX-DEMO01", "name", "网纱", "mainName", "面料", "firstName", "网布"))), "data", Map.of("id",
                        "10001", "version", 1, "batchNo", "DEMO-20261229", "sourceSystem", "WEAVER", "objectType",
                        "CATEGORY", "state", "CHECKED", "totalCount", 1, "failCount", 0));
            case "POST /openapi/srm/migration/confirmations" ->
                    Map.of("body", Map.of("id", "10001", "version", 1), "data", Map.of("id", "10001", "version", 2,
                        "batchNo", "DEMO-20261229", "sourceSystem", "WEAVER", "objectType", "CATEGORY", "state",
                        "IMPORTED", "totalCount", 1, "failCount", 0, "successCount", 1));
            case "POST /openapi/srm/migration/rechecks" ->
                    Map.of("body", Map.of("id", "10001", "version", 1), "data", Map.of("id", "10001", "version", 2,
                        "batchNo", "DEMO-20261229", "sourceSystem", "WEAVER", "objectType", "CATEGORY", "state",
                        "CHECKED", "totalCount", 1, "failCount", 0));
            case "POST /openapi/srm/migration/exclusions" ->
                    Map.of("body", Map.of("id", "10001", "version", 1, "lineId", "61", "reason", "原件不可读"), "data",
                        Map.of("id", "10001", "version", 2, "batchNo", "DEMO-20261229", "sourceSystem", "WEAVER",
                        "objectType", "CATEGORY", "state", "CHECKED", "totalCount", 1, "failCount", 0, "skipCount", 1));
            default -> Map.of();
        };
    }

    /** 工序、开发单和明细各自保留真实键及正确的版本语义。 */
    private static Map<String, Object> materialProcess(String key) {
        // 示例只表示已通过来源授权的虚构档案，不包含环境中的业务资料。
        var original = Map.of("ownerKind", "DEVELOPMENT", "ownerId", "61001", "ownerVersion", 2);
        var option = Map.of("value", "61001", "label", "MD0001 · 演示面料", "active", true, "version", 2);
        var action = Map.of("id", "62001", "version", 2, "ownerVersion", 2);
        var document = Map.of("id", "62001", "version", 2, "number", "MX0001", "ownerKind", "DEVELOPMENT",
                "ownerId", "61001", "ownerVersion", 2, "ownerLabel", "MD0001 · 演示面料", "status", "DRAFT");
        return switch (key) {
            case "GET /openapi/material/process/page" -> Map.of(
                    "query", Map.of("ownerKind", "DEVELOPMENT", "pageNum", 1, "pageSize", 20),
                    "data", Map.of("pageNum", 1, "pageSize", 20, "pages", 1, "total", 1,
                            "emptyFlag", false, "list", List.of(document)));
            case "GET /openapi/material/process/{id}" -> Map.of("path", Map.of("id", "62001"), "data", document);
            case "GET /openapi/material/process/options/{field}" -> Map.of("path", Map.of("field", "ownerId"),
                    "query", Map.of("source", "DEVELOPMENT", "keyword", "MD0001"), "data", List.of(option));
            case "GET /openapi/material/process/owners/{id}" -> Map.of("path", Map.of("id", "61001"),
                    "query", Map.of("ownerKind", "DEVELOPMENT"), "data", option);
            case "GET /openapi/material/process/exports" -> Map.of("query", Map.of("ownerKind", "DEVELOPMENT"));
            case "POST /openapi/material/process" -> Map.of("body", original, "data", "62001");
            case "PUT /openapi/material/process" -> Map.of("body", Map.of(
                    "id", "62001", "version", 1, "ownerVersion", 2,
                    "newMaterials", List.of(Map.of("stepId", "63001", "materialKind", "FABRIC",
                            "materialId", "64001", "ratio", 100)),
                    "newCrafts", List.of(Map.of("stepId", "63001", "craft", "净洗"))));
            case "PUT /openapi/material/process/approve", "DELETE /openapi/material/process" -> Map.of("body", action);
            case "PUT /openapi/material/process/unapprove" -> Map.of("body", Map.of("id", "62001", "version", 3, "ownerVersion", 2));
            case "PUT /openapi/material/process/transfer" -> Map.of("body", Map.of(
                    "id", "62001", "version", 3, "ownerVersion", 2, "fabricId", "65001", "fabricVersion", 1,
                    "replace", true, "targetId", "66001", "targetVersion", 4), "data", "66001");
            case "GET /openapi/material/process/{id}/row-fields/export",
                    "POST /openapi/material/process/{id}/row-fields/import" -> Map.of("path", Map.of("id", "62001"),
                    "query", Map.of("section", "steps"));
            default -> Map.of();
        };
    }
}

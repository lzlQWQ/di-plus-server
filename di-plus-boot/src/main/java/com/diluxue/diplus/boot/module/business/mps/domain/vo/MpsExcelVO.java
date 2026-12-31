package com.diluxue.diplus.boot.module.business.mps.domain.vo;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Visible;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import lombok.extern.slf4j.Slf4j;

/**
 * 生产制单按配码、工序分行的文本工作表。仅接收制单服务已按范围与来源权限投影的数据。
 *
 * @param rows 仅含可见列文本的工作表行
 * @param columns 与行顺序一致的授权列，交由公共 Excel 工具生成工作簿
 * @author DiPlus
 * @since 2026/12/28
 */
@Slf4j
public record MpsExcelVO(List<Map<String, String>> rows, List<DynamicColumn> columns) {
    /** 单层表头占一行，明细展开前必须确保不会超过 XLSX 工作表上限。 */
    private static final int MAX_ROWS = 1_048_575;
    /** 固定展示列按单头、配码、工序排序，关联只允许使用服务端文字，不接收主键。 */
    private static final List<Map.Entry<String, String>> HEAD = List.of(
            Map.entry("number", "制单号"), Map.entry("status", "状态"), Map.entry("cutAllowedFlag", "允许开裁"),
            Map.entry("productionNo", "生产订单"),
            Map.entry("date", "开单日期"), Map.entry("dueDate", "交期"), Map.entry("totalQuantity", "总件数"),
            Map.entry("productionRemark", "生产要求"), Map.entry("packingRemark", "包装要求"),
            Map.entry("remark", "备注"), Map.entry("createTime", "创建时间"), Map.entry("updateTime", "修改时间"));
    /** 配码各行指向独立的生产订单行，保留 PO 和尺码的原始写法。 */
    private static final List<Map.Entry<String, String>> LINES = List.of(
            Map.entry("itemCode", "款号"), Map.entry("itemName", "款名"), Map.entry("po", "PO"),
            Map.entry("color", "颜色"), Map.entry("sizeName", "尺码"), Map.entry("orderQuantity", "订单数量"),
            Map.entry("used", "已下达"), Map.entry("available", "可下达"), Map.entry("quantity", "分单数量"),
            Map.entry("lineRemark", "配码备注"));
    /** 工序独占行，避免工序价随配码行数重复。 */
    private static final List<Map.Entry<String, String>> STEPS = List.of(
            Map.entry("operationCode", "工序编码"), Map.entry("operationName", "工序名称"),
            Map.entry("workHours", "工时"), Map.entry("price", "工价"), Map.entry("stepRemark", "工序备注"));

    /** 工作表状态仅转换业务状态码，未知值不猜测对应的流程。 */
    private enum Status {
        /** 仍可修改的制单。 */
        DRAFT("草稿"),
        /** 可到下游领料的制单。 */
        APPROVED("已审核"),
        /** 保留下达量但停止新增执行的制单。 */
        CLOSED("已结案"),
        /** 已释放额度的制单。 */
        VOID("已作废");

        /** 工作表内使用的中文状态。 */
        private final String label;

        /** 保存系统状态的中文展示名称。 */
        Status(String label) {
            this.label = label;
        }
    }

    /**
     * 根据制单服务复核过的字段和范围建立列白名单，按制单顺序展开明细，再转为按列输出。
     *
     * @param documents 通过来源、范围及字段校验的单据
     * @param fields 已按当前用户裁剪的动态字段
     * @param allowed 制单服务的固定字段及来源校验
     * @return 不含原始人员键、仅有可见列的工作表
     * @throws BusinessException 无获授权列，或展开的总行数超限
     */
    public static MpsExcelVO assemble(List<Map<String, Object>> documents, List<Visible> fields, Predicate<String> allowed) {
        // 单头与两个互相独立的子表分开选列，未授权父组不允许借动态列展开。
        var head = titles(HEAD, allowed);
        // 明细权限已收敛后再处理行级扩展字段。
        var lines = allowed.test("lines") ? titles(LINES, allowed) : new LinkedHashMap<String, String>();
        // 工序是否可见不依赖于配码权限。
        var steps = allowed.test("steps") ? titles(STEPS, allowed) : new LinkedHashMap<String, String>();
        // 只处理契约已登记的组，禁止未来子表的同名字段串入配码。
        var visible = fields.stream().filter(v -> v.field().active() && (!v.field().detail()
                || ("rows.lines".equals(v.field().anchor()) && allowed.test("lines"))
                || ("rows.steps".equals(v.field().anchor()) && allowed.test("steps")))).toList();
        // 保留字段编码以区分管理员自定义的同名列。
        for (var v : visible) {
            // 已发布的动态列只能进入所属区域。
            var field = v.field();
            // 同名列依靠分组与字段编码区分，不允许配码与工序互相填充。
            var key = "dynamic:" + field.code();
            var title = field.name() + " [" + field.code() + "]";
            if (!field.detail()) head.put(key, "单头 · " + title);
            else if ("rows.steps".equals(field.anchor())) steps.put(key, "工序 · " + title);
            else lines.put(key, "配码 · " + title);
        }
        // 必须有至少一个可见业务列，禁止靠行类型列探查无权明细数量。
        if (head.isEmpty() && lines.isEmpty() && steps.isEmpty()) {
            // 记录不含人员、单据或筛选条件的错误。
            log.error("生产制单 - 导出被拒绝, reason: {}", "没有可见列");
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "没有可导出的生产制单字段");
        }
        // 表头顺序与筛选、明细展开使用同一组列。
        var all = new LinkedHashMap<>(head);
        // 两种明细同时出现时用行类型区分，不把工序和配码做笛卡尔积。
        if (!lines.isEmpty() && !steps.isEmpty()) all.put("kind", "行类型");
        // 固定列与动态列分别落在各自的组内。
        all.putAll(lines);
        all.putAll(steps);
        // 完整工作表只存放已授权并转换过的文本。
        var rows = new ArrayList<Map<String, String>>();
        for (var doc : documents) {
            // 不可见的子表不能通过工作表行数反推其规模。
            var sizes = !lines.isEmpty() && doc.get("lines") instanceof List<?> list ? list : List.of();
            // 两个独立子表的行数相加，单头可见时无明细仍显示单据。
            var operations = !steps.isEmpty() && doc.get("steps") instanceof List<?> list ? list : List.of();
            // 校验总行数后再分配数据，超限时响应流尚未打开。
            if ((long) rows.size() + Math.max(1, sizes.size() + operations.size()) > MAX_ROWS) {
                // 仅记录容量上限。
                log.error("生产制单 - 导出超限, maxRows: {}", MAX_ROWS);
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "制单明细过多，请缩小筛选范围");
            }
            // 合计和单头动态值只出现一次，Excel 汇总时不重复累加制单总量。
            var first = cells(doc, head.keySet(), visible, "extensions");
            // 后续行仅沿用可见的单号和生产单号，不回填数据库主键。
            var reference = new HashMap<>(first);
            reference.keySet().retainAll(Set.of("number", "productionNo"));
            // 配码和工序可分别展开，按本单起始行识别第一行。
            int firstIndex = rows.size();
            // 依次写出每个可见的配码行与对应动态列。
            for (var size : sizes) {
                // 只在首行填入完整单头。
                var row = new HashMap<>(rows.size() == firstIndex ? first : reference);
                // 每条明细只带回自己对应的行扩展值。
                row.putAll(cells((Map<?, ?>) size, lines.keySet(), visible, "rowExtensions"));
                if (all.containsKey("kind")) row.put("kind", "配码");
                rows.add(row);
            }
            // 工序没有配码动态列，不使用任何配码行作为工序来源。
            for (var operation : operations) {
                // 配码不可见时由首个工序行承载完整单头。
                var row = new HashMap<>(rows.size() == firstIndex ? first : reference);
                // 仅取当前工序可见的字段。
                row.putAll(cells((Map<?, ?>) operation, steps.keySet(), visible, "rowExtensions"));
                if (all.containsKey("kind")) row.put("kind", "工序");
                rows.add(row);
            }
            // 无可展开行时保留一个单头，纯明细授权时不生成空行。
            if (rows.size() == firstIndex && !head.isEmpty()) rows.add(first);
        }
        // 所有列共享完全一致的行序。
        var columns = new ArrayList<DynamicColumn>();
        all.forEach((key, title) -> columns.add(new DynamicColumn(title, rows.stream().<Object>map(r -> r.get(key)).toList())));
        // 只记录总行数，避免输出工价、人员姓名或检索条件。
        log.info("生产制单 - 生成导出工作表, rowCount: {}", rows.size());
        return new MpsExcelVO(rows, columns);
    }

    /** 按声明顺序保留通过固定字段与来源校验的标题，不使用客户端列名称。 */
    private static LinkedHashMap<String, String> titles(List<Map.Entry<String, String>> fields, Predicate<String> allowed) {
        // 使用有序集合保证同一权限下列序恒定。
        var titles = new LinkedHashMap<String, String>();
        fields.stream().filter(entry -> allowed.test(entry.getKey()))
                .forEach(entry -> titles.put(entry.getKey(), entry.getValue()));
        return titles;
    }

    /** 根据本区域授权列投影业务值，以公共动态字段转换规则处理人员和字典。 */
    private static Map<String, String> cells(Map<?, ?> data, Set<String> keys, List<Visible> visible, String extensions) {
        // 只复制白名单中的原生文本，不复制其他属性或主键。
        var cells = new HashMap<String, String>();
        for (var key : keys) {
            // 动态值只经下方公共人员权限和字典逻辑输出。
            if (!key.startsWith("dynamic:") && data.get(key) != null) {
                cells.put(key, display(key, data.get(key).toString()));
            }
        }
        // 编码与分组须同时匹配，缺少姓名权时公共转换只给出不可见提示。
        if (extensions != null && data.get(extensions) instanceof Map<?, ?> values) {
            for (var v : visible) {
                // 业务键和动态键使用不同命名空间。
                var key = "dynamic:" + v.field().code();
                if (keys.contains(key) && values.get(v.field().code()) instanceof List<?> items) {
                    // 不可直接写入人员主键或不在候选列表中的姓名。
                    cells.put(key, PageWorkbook.display(v, items.stream().map(Object::toString).toList()));
                }
            }
        }
        return cells;
    }

    /** 状态转为中文，十进制按有效精度显示。编码、PO 与尺码保留前导零。 */
    private static String display(String key, String text) {
        // 单据数据由业务服务投影，非法状态和数值不伪装成有效工作表。
        return switch (key) {
            case "status" -> Status.valueOf(text).label;
            case "cutAllowedFlag" -> switch (text) {
                case "true" -> "是";
                case "false" -> "否";
                default -> throw new IllegalArgumentException("开裁许可状态无效");
            };
            case "createTime", "updateTime" -> text.replace('T', ' ');
            case "quantity", "orderQuantity", "available", "used", "totalQuantity", "workHours", "price" ->
                    new BigDecimal(text).stripTrailingZeros().toPlainString();
            default -> text;
        };
    }
}

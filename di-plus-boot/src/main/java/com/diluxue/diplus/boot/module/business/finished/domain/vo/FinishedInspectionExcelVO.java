package com.diluxue.diplus.boot.module.business.finished.domain.vo;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Visible;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import lombok.extern.slf4j.Slf4j;

/**
 * 成品检验单按检验项目分行的文本工作表。仅接收检验单服务已按范围与来源权限投影的数据。
 *
 * @param rows 仅含可见列文本的工作表行
 * @param columns 与行顺序一致的授权列，交由公共 Excel 工具生成工作簿
 * @author DiPlus
 * @since 2026/12/28
 */
@Slf4j
public record FinishedInspectionExcelVO(List<Map<String, String>> rows, List<DynamicColumn> columns) {
    /** 单层表头占一行，明细展开前必须确保不会超过 XLSX 工作表上限。 */
    private static final int MAX_ROWS = 1_048_575;
    /** 单头无需导出附件访问地址、数据库主键。 */
    private static final List<Map.Entry<String, String>> HEAD = List.of(
            Map.entry("number", "检验单号"),
            Map.entry("status", "状态"),
            Map.entry("approvedName", "审核人"),
            Map.entry("approvedAt", "审核时间"),
            Map.entry("date", "送检日期"),
            Map.entry("sampleNo", "样品单号"),
            Map.entry("hasPrenatal", "有产前图"),
            Map.entry("inspectionStage", "检验阶段"),
            Map.entry("minorQty", "轻微缺陷数"),
            Map.entry("majorQty", "严重缺陷数"),
            Map.entry("mpsNo", "制单号"),
            Map.entry("productionNo", "生产订单号"),
            Map.entry("itemCode", "款号"),
            Map.entry("itemName", "款名"),
            Map.entry("po", "PO"),
            Map.entry("color", "颜色"),
            Map.entry("sizeName", "尺码"),
            Map.entry("lineQuantity", "配码件数"),
            Map.entry("batchQty", "送检件数"),
            Map.entry("inspectionQty", "实检件数"),
            Map.entry("badQty", "不良件数"),
            Map.entry("goodQty", "合格件数"),
            Map.entry("passed", "检验合格"),
            Map.entry("parentNo", "原检验单号"),
            Map.entry("planName", "检验方案名称"),
            Map.entry("requirement", "方案要求"),
            Map.entry("defect", "缺陷说明"),
            Map.entry("remark", "备注"),
            Map.entry("createTime", "创建时间"),
            Map.entry("updateTime", "修改时间"));
    /** 检验项目兼容三类标准。 */
    private static final List<Map.Entry<String, String>> LINES = List.of(
            Map.entry("kind", "检验类别"),
            Map.entry("label", "检验项目"),
            Map.entry("standard", "检验标准"),
            Map.entry("tolerance", "尺寸公差"),
            Map.entry("resultStatus", "项目判定"),
            Map.entry("craftPosition", "检验工艺部位"),
            Map.entry("bomInspected", "本轮用料已检"),
            Map.entry("washStandard", "洗后标准尺寸"),
            Map.entry("washActual", "洗后实测尺寸"),
            Map.entry("negativeTolerance", "负公差绝对值"),
            Map.entry("minorDefects", "项目轻微缺陷数"),
            Map.entry("majorDefects", "项目严重缺陷数"),
            Map.entry("actual", "实测尺寸"),
            Map.entry("qualified", "项目合格"),
            Map.entry("note", "检验说明"));

    /** 工作表状态仅转换业务状态码，未知值不猜测对应的流程。 */
    private enum Status {
        /** 仍可修改的检验单。 */
        DRAFT("草稿"),
        /** 已审核的检验单。 */
        APPROVED("已审核"),
        /** 已作废的检验单。 */
        VOID("已作废");

        /** 工作表内使用的中文状态。 */
        private final String label;

        /** 保存系统状态的中文展示名称。 */
        Status(String label) {
            this.label = label;
        }
    }

    /**
     * 根据检验单服务复核过的字段和范围建立列白名单，按检验单顺序展开明细，再转为按列输出。
     *
     * @param documents 通过来源、范围及字段校验的单据
     * @param fields 已按当前用户裁剪的动态字段
     * @param allowed 检验单服务的固定字段及来源校验
     * @return 不含原始人员键、仅有可见列的工作表
     * @throws BusinessException 无获授权列，或展开的总行数超限
     */
    public static FinishedInspectionExcelVO assemble(List<Map<String, Object>> documents, List<Visible> fields, Predicate<String> allowed) {
        // 单头与检验项目分开选列，未授权父组不允许借动态列展开。
        var head = titles(HEAD, allowed);
        // 明细权限已收敛后再处理行级扩展字段。
        var lines = allowed.test("lines") ? titles(LINES, allowed) : new LinkedHashMap<String, String>();
        // 只处理契约已登记的组，禁止未来子表的同名字段串入项目。
        var visible = fields.stream().filter(v -> v.field().active() && (!v.field().detail()
                || ("rows.lines".equals(v.field().anchor()) && allowed.test("lines")))).toList();
        // 保留字段编码以区分管理员自定义的同名列。
        for (var v : visible) {
            // 已发布的动态列只能进入所属区域。
            var field = v.field();
            // 单头和项目分别加入可见列，避免原值覆盖固定列。
            (field.detail() ? lines : head).put("dynamic:" + field.code(),
                    (field.detail() ? "项目 · " : "单头 · ") + field.name() + " [" + field.code() + "]");
        }
        // 必须有至少一个可见业务列，禁止靠行类型列探查无权明细数量。
        if (head.isEmpty() && lines.isEmpty()) {
            // 记录不含人员、单据或筛选条件的错误。
            log.error("成品检验单 - 导出被拒绝, reason: {}", "没有可见列");
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "没有可导出的成品检验单字段");
        }
        // 表头顺序与筛选、明细展开使用同一组列。
        var all = new LinkedHashMap<>(head);
        // 固定列与动态列分别落在各自的组内。
        all.putAll(lines);
        // 完整工作表只存放已授权并转换过的文本。
        var rows = new ArrayList<Map<String, String>>();
        for (var doc : documents) {
            // 不可见的子表不能通过工作表行数反推其规模。
            var sizes = !lines.isEmpty() && doc.get("lines") instanceof List<?> list ? list : List.of();
            // 校验总行数后再分配数据，超限时响应流尚未打开。
            if ((long) rows.size() + Math.max(1, sizes.size()) > MAX_ROWS) {
                // 仅记录容量上限。
                log.error("成品检验单 - 导出超限, maxRows: {}", MAX_ROWS);
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "检验单明细过多，请缩小筛选范围");
            }
            // 合计和单头动态值只出现一次，Excel 汇总时不重复累加检验单总量。
            var first = cells(doc, head.keySet(), visible, "extensions");
            // 后续行仅沿用可见的单号和生产单号，不回填数据库主键。
            var reference = new HashMap<>(first);
            reference.keySet().retainAll(Set.of("number", "productionNo"));
            // 检验项目按原单次序展开，按本单起始行识别第一行。
            int firstIndex = rows.size();
            // 依次写出每个可见的项目行与对应动态列。
            for (var size : sizes) {
                // 只在首行填入完整单头。
                var row = new HashMap<>(rows.size() == firstIndex ? first : reference);
                // 每条明细只带回自己对应的行扩展值。
                row.putAll(cells((Map<?, ?>) size, lines.keySet(), visible, "rowExtensions"));
                rows.add(row);
            }
            // 无可展开行时保留一个单头，纯明细授权时不生成空行。
            if (rows.size() == firstIndex && !head.isEmpty()) rows.add(first);
        }
        // 所有列共享完全一致的行序。
        var columns = new ArrayList<DynamicColumn>();
        all.forEach((key, title) -> columns.add(new DynamicColumn(title, rows.stream().<Object>map(r -> r.get(key)).toList())));
        // 只记录总行数，避免输出实测值、人员姓名或检索条件。
        log.info("成品检验单 - 生成导出工作表, rowCount: {}", rows.size());
        return new FinishedInspectionExcelVO(rows, columns);
    }

    /** 已在查询中排除样品、复检和作废单。仅合计有效初检的可见数据，避免按项目重复累加。 */
    public static FinishedInspectionExcelVO grouped(List<Map<String, Object>> documents, Predicate<String> allowed) {
        var groups = new LinkedHashMap<String, Map<String, String>>();
        var labels = titles(HEAD.stream().filter(entry -> Set.of("mpsNo", "productionNo", "batchQty",
                "inspectionQty", "badQty", "goodQty").contains(entry.getKey())).toList(), allowed);
        for (var doc : documents) {
            var group = groups.computeIfAbsent((String) doc.get("mpsNo"), key -> new LinkedHashMap<>());
            for (var key : labels.keySet()) {
                if (doc.get(key) == null) continue;
                if (key.endsWith("Qty")) {
                    long sum = Long.parseLong(group.getOrDefault(key, "0")) + ((Number) doc.get(key)).longValue();
                    group.put(key, Long.toString(sum));
                } else group.put(key, doc.get(key).toString());
            }
        }
        var rows = List.copyOf(groups.values());
        var columns = new ArrayList<DynamicColumn>();
        labels.forEach((key, title) -> columns.add(new DynamicColumn(title, rows.stream().<Object>map(row -> row.get(key)).toList())));
        return new FinishedInspectionExcelVO(rows, columns);
    }

    /** 按声明顺序保留通过固定字段与来源校验的标题，不使用客户端列名称。 */
    private static LinkedHashMap<String, String> titles(List<Map.Entry<String, String>> fields, Predicate<String> allowed) {
        // 使用有序集合保证同一权限下列序恒定。
        var titles = new LinkedHashMap<String, String>();
        fields.stream().filter(entry -> allowed.test(entry.getKey()))
                .forEach(entry -> titles.put(entry.getKey(), entry.getValue()));
        return titles;
    }

    /**
     * 按单头或项目的授权列投影业务值 -> 校验动态键及所属组 -> 生成打印和整单导出的展示文字。
     * @param data 当前单头或项目的已授权数据
     * @param keys 当前区域可见列键
     * @param visible 经字段权限和明细权限过滤的定义
     * @param extensions 当前区域动态值所在属性
     * @return 无未授权选项键的可见单元格
     */
    private static Map<String, String> cells(Map<?, ?> data, Set<String> keys, List<Visible> visible, String extensions) {
        // 只复制白名单中的原生文本，不复制其他属性或主键。
        var cells = new HashMap<String, String>();
        for (var key : keys) {
            // 动态值只经下方公共人员权限和字典逻辑输出。
            if (!key.startsWith("dynamic:") && data.get(key) != null) {
                cells.put(key, display(key, "passed".equals(key) && Boolean.TRUE.equals(data.get("pendingResult"))
                        ? "PENDING" : data.get(key).toString()));
            }
        }
        // 编码与分组须同时匹配，缺少姓名权时公共转换只给出不可见提示。
        if (extensions != null && data.get(extensions) instanceof Map<?, ?> values) {
            for (var v : visible) {
                // 业务键和动态键使用不同命名空间。
                var key = "dynamic:" + v.field().code();
                if (keys.contains(key) && values.get(v.field().code()) instanceof List<?> items) {
                    // 打印与完整导出不使用维护工作簿的指令转义或失效选项原键。
                    cells.put(key, PageWorkbook.reportText(v, items.stream().map(Object::toString).toList()));
                }
            }
        }
        return cells;
    }

    /** 状态转为中文，十进制按有效精度显示。编码、PO 与尺码保留前导零。 */
    private static String display(String key, String text) {
        // 单据数据由业务服务投影，非法状态和数值不伪装成有效工作表。
        return switch (key) {
            case "inspectionStage" -> switch (text) {
                case "EARLY" -> "初期";
                case "MIDDLE" -> "中期";
                case "FINAL" -> "尾期";
                default -> text;
            };
            case "status" -> Status.valueOf(text).label;
            case "approvedAt", "createTime", "updateTime" -> text.replace('T', ' ');
            case "hasPrenatal", "bomInspected" -> Boolean.parseBoolean(text) ? "是" : "否";
            case "passed", "qualified" -> "PENDING".equals(text) ? "待确认" : Boolean.parseBoolean(text) ? "合格" : "不合格";
            case "resultStatus" -> switch (text) {
                case "PASS" -> "合格";
                case "FAIL" -> "不合格";
                case "PENDING" -> "待确认";
                case "NA" -> "不适用";
                default -> text;
            };
            case "kind" -> switch (text) {
                case "SIZE" -> "尺寸";
                case "MATERIAL" -> "用料";
                case "CRAFT" -> "工艺";
                case "RESULT" -> "检验项目";
                default -> text;
            };
            default -> text;
        };
    }
}

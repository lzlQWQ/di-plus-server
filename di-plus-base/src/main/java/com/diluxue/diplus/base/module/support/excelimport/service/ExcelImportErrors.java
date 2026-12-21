package com.diluxue.diplus.base.module.support.excelimport.service;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
/**
 * 单次调用的字段错误集合，不缓存原始业务数据。
 * @author Codex
 * @since 2026/09/17
 */
public class ExcelImportErrors {
    /** 模板字段顺序决定错误显示位置。 */
    private final List<String> fields;
    /** 原行号下各字段的去重原因。 */
    private final Map<Integer, Map<String, LinkedHashSet<String>>> errors = new HashMap<>();
    /** 初始化排序契约。执行流程：复制字段顺序 -> 后续按该顺序输出。 */
    public ExcelImportErrors(List<String> fields) {
        // 固定模板顺序，避免调用方修改列表影响错误排序。
        this.fields = List.copyOf(fields);
    }
    /** 收集错误。执行流程：定位行及字段 -> 去重保存原因。 */
    public void add(Integer rowNumber, String field, String message) {
        // 原因不拼接原始输入，避免披露敏感业务数据。
        errors.computeIfAbsent(rowNumber, key -> new HashMap<>())
                .computeIfAbsent(field, key -> new LinkedHashSet<>()).add(message);
    }
    /**
     * 输出允许修正的模板字段。
     * 执行流程：读取本行错误集合 -> 按模板顺序筛选失败字段并去重 -> 返回字段列表。
     *
     * @param rowNumber 原 Excel 行号
     * @return 失败字段名；无字段错误时返回空列表，整行错误不扩大字段编辑权限
     */
    public List<String> invalidFields(Integer rowNumber) {
        // 当前行错误只用于定位字段，原始值及错误文案不参与编辑权限判断。
        Map<String, LinkedHashSet<String>> row = errors.getOrDefault(rowNumber, Map.of());
        // 模板定义限制可编辑字段范围，保留模板顺序并消除重复定义。
        return fields.stream().filter(row::containsKey).distinct().toList();
    }
    /** 输出原因。执行流程：按模板排序字段 -> 合并去重原因 -> 返回新列表。 */
    public List<String> reasons(Integer rowNumber) {
        // 正确行没有错误时固定返回空数组。
        Map<String, LinkedHashSet<String>> row = errors.getOrDefault(rowNumber, Map.of());
        // 跨字段重复的原因只展示一次。
        LinkedHashSet<String> reasons = new LinkedHashSet<>();
        // 未声明字段的整行错误排在模板字段之后。
        row.keySet().stream().sorted(Comparator.<String>comparingInt(field -> {
            // 字段位置决定排序；整行错误使用末尾位置。
            int index = fields.indexOf(field);
            return index < 0 ? Integer.MAX_VALUE : index;
        }).thenComparing(Comparator.naturalOrder()))
                .forEach(field -> row.get(field).stream().sorted().forEach(reasons::add));
        return new ArrayList<>(reasons);
    }
}

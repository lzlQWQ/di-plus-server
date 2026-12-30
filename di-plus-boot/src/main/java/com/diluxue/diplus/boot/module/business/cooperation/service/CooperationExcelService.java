package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cooperation.controller.admin.CooperationController.Query;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationUpdateDTO;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationExcelVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Visible;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import java.math.BigDecimal;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationExcelVO.TITLES;

/**
 * 外协工作簿统一入口。导入代理负责整批事务，导出仅消费单据查询已授权的投影。
 * @author Codex
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
public class CooperationExcelService {
    private final CooperationService service;
    private final PageDesignService design;
    /** 以列表接口允许的单次上限分段加载，用户选择的页码不限制导出结果。 */
    private static final int PAGE_SIZE = 500;
    /** 工作簿按明细展开，防止超出 xlsx 数据行容量。 */
    private static final int MAX_DATA_ROWS = 1_048_575;
    /** 单头和明细固定列与动态列使用不同的内部键。 */
    private static final String DYNAMIC_PREFIX = "dynamic:";

    /** 执行流程：事务内复核入口 -> 调用真实建单流程逐单校验和保存 -> 任一异常全部回滚。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void saveAll(CooperationKind kind, List<CooperationUpdateDTO> documents) {
        // 不沿用下载模板时的旧权限。
        RequestUtil.verifyCurrentSession();
        service.require(kind, "query");
        service.require(kind, "import");
        service.require(kind, "add");
        if (kind.posting) service.require(kind, "transfer");
        // 关联资料、来源额度、动态必填、单号和审计统一走当前业务服务。
        for (var document : documents) service.save(kind, document, true);
    }

    /** 执行流程：确定可见列 -> 遍历完整筛选结果 -> 展开已授权明细 -> 转成文本列。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public CooperationExcelVO export(CooperationKind kind, Query query) {
        // 导出与普通查询独立授权，行级范围和来源复核由 exportPage 内部执行。
        service.require(kind, "query");
        service.require(kind, "export");
        boolean showLines = service.authorized(kind, "lines");
        var dynamic = design.schema(kind.resource).fields().stream()
                .filter(v -> showLines || !v.field().detail()).toList();
        var titles = titles(kind, showLines, dynamic);
        if (titles.isEmpty()) throw new BusinessException(UserErrorCode.NO_PERMISSION, "没有可导出的字段");
        // 结果发生并发换页时拒绝输出重复或残缺的工作簿。
        var records = new HashSet<String>();
        var rows = new ArrayList<Map<String, String>>();
        long expected = -1;
        for (int page = 1; page == 1 || records.size() < expected; page++) {
            // 替换分页，不丢失动态筛选、人员和业务日期等已执行条件。
            var current = service.exportPage(kind, new Query(page, PAGE_SIZE, query.keyword(), query.status(),
                    query.extensionFilter(), query.sourceId(), query.employeeId(), query.factoryId(), query.supplierId(),
                    query.startDate(), query.endDate(), query.mpsNo(), query.headerFilters(), query.headerSort(),
                    query.requiredProcess(), query.processId()));
            if (page == 1) expected = current.total();
            if (expected != current.total() || expected > records.size() && current.list().isEmpty()) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "筛选结果已变化，请刷新后重新导出");
            }
            for (var entry : current.list()) {
                // 内部主键仅用于分页去重，不写入表格。
                var header = entry.fields();
                if (!records.add(Objects.requireNonNull(header.get("id")).toString())) {
                    throw new BusinessException(UserErrorCode.PARAM_ERROR, "筛选结果已变化，请刷新后重新导出");
                }
                var lines = showLines && header.get("lines") instanceof List<?> list ? list : List.of();
                // 无可见明细时每单只输出一行，避免用重复次数泄露受限明细数量。
                if (lines.isEmpty()) {
                    rows.add(cells(header, Map.of(), titles.keySet(), dynamic));
                } else {
                    for (Object line : lines) rows.add(cells(header, (Map<?, ?>) line, titles.keySet(), dynamic));
                }
                if (rows.size() > MAX_DATA_ROWS) {
                    throw new BusinessException(UserErrorCode.PARAM_ERROR, "超出工作表容量，请缩小筛选范围");
                }
            }
        }
        // 不再保留主键和原始响应，仅传递已经裁剪的文本。
        var columns = new ArrayList<DynamicColumn>();
        titles.forEach((key, title) -> columns.add(new DynamicColumn(title, rows.stream().<Object>map(row -> row.get(key)).toList())));
        return new CooperationExcelVO(rows, columns);
    }

    /** 执行流程：按本单据字段目录裁剪 -> 插入有权的单头与行动态列。 */
    private Map<String, String> titles(CooperationKind kind, boolean showLines, List<Visible> dynamic) {
        // 不枚举实体属性，所有新增键都必须明确允许导出。
        var titles = new LinkedHashMap<String, String>();
        var keys = new ArrayList<>(List.of("number", "status"));
        keys.addAll(kind.headers);
        if (kind == CooperationKind.buyin || kind == CooperationKind.processin) keys.add("financeApproved");
        keys.addAll(List.of("totalQuantity", "totalAmount", "createByName", "createTime", "updateByName", "updateTime"));
        if (showLines) {
            keys.addAll(kind.columns);
            keys.add(kind.outside() ? "stockId" : "amount");
        }
        keys.stream().filter(key -> service.authorized(kind, key)).forEach(key -> titles.put(key, TITLES.get(key)));
        // 只有授权的单头和行字段可输出，标题含代码以区分重名项。
        for (var visible : dynamic) {
            var field = visible.field();
            titles.put(DYNAMIC_PREFIX + field.code(), (field.detail() ? "明细 · " : "单头 · ")
                    + field.name() + " [" + field.code() + "]");
        }
        return titles;
    }

    /** 执行流程：提取已授权标签 -> 规范化金额和状态 -> 逐列转换字典及人员选项。 */
    private Map<String, String> cells(Map<?, ?> header, Map<?, ?> line, Set<String> keys, List<Visible> dynamic) {
        // 同一行重复单头文本，明细仅包含本行数据。
        var cells = new HashMap<String, String>();
        for (String key : keys) {
            if (key.startsWith(DYNAMIC_PREFIX)) continue;
            // 缺少关联名称时保持空白，不使用任何主键兜底。
            String name = key.endsWith("Id") ? key.substring(0, key.length() - 2) + "Name" : key;
            Object value = line.containsKey(name) ? line.get(name) : header.get(name);
            cells.put(key, display(key, value));
        }
        for (var visible : dynamic) {
            var field = visible.field();
            Object raw = field.detail() ? line.get("rowExtensions") : header.get("extensions");
            if (raw instanceof Map<?, ?> values && values.get(field.code()) instanceof List<?> input) {
                // 复用已授权选项映射，员工只显示姓名。
                cells.put(DYNAMIC_PREFIX + field.code(), PageWorkbook.display(visible, input.stream().map(Object::toString).toList()));
            }
        }
        return cells;
    }

    /** 执行流程：转人类可读标签 -> 十进制去末尾零，其余原样显示。 */
    static String display(String key, Object value) {
        if (value == null) return "";
        String text = value.toString();
        return switch (key) {
            case "receiptImage" -> text.isBlank() ? "" : "是";
            case "financeApproved" -> Boolean.parseBoolean(text) ? "是" : "否";
            case "status" -> switch (text) {
                case "DRAFT" -> "草稿";
                case "APPROVED" -> "已审核";
                case "POSTED" -> "已过账";
                case "VOID" -> "已作废";
                default -> text;
            };
            case "lineType" -> switch (text) {
                case "OUTPUT" -> "产出";
                case "BOM" -> "用料";
                default -> text;
            };
            case "extraFee", "quantity", "lossQuantity", "price", "amount", "totalQuantity", "totalAmount", "available" ->
                    text.isBlank() ? "" : new BigDecimal(text).stripTrailingZeros().toPlainString();
            case "createTime", "updateTime" -> text.replace('T', ' ');
            default -> text;
        };
    }
}

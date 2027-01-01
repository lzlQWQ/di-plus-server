package com.diluxue.diplus.boot.module.business.stock.incoming.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.process.incoming.domain.entity.ProcessIncomingEntity;
import com.diluxue.diplus.boot.module.business.process.incoming.service.ProcessIncomingService;
import com.diluxue.diplus.boot.module.business.stock.incoming.dao.IncomingProcessLinkDao;
import com.diluxue.diplus.boot.module.business.stock.incoming.domain.entity.IncomingProcessLink;
import com.diluxue.diplus.boot.module.business.stock.incoming.domain.vo.IncomingVO;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 已授权来料单的有序工序关联。只有根单允许选用，收发、退货及结算只能沿原单继承。
 * @author DiPlus
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class IncomingProcesses {
    /** 主单与新增填写权共用的工序键集合属性。 */
    private static final String KEY = "incomingProcessIds";
    /** 关联只属于客供主单，不与本厂外发工序共享字段权限。 */
    private static final String RESOURCE = "stockIncoming";
    /** 分段读取，控制大列表或导出的单次主键参数数目。 */
    private static final int CHUNK = 500;
    private final IncomingProcessLinkDao links;
    private final ProcessIncomingService archive;
    private final FieldAccess fields;

    /** 判断关联状态 -> 失败只记录固定原因 -> 由主单事务回滚。 */
    private static void check(boolean valid, String reason) {
        if (!valid) {
            // 禁止记录用户输入的编码、工艺说明或原单信息。
            log.error("来料加工工序关联校验失败，原因 {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 核对主单工序查看权 -> 选用时另核新增或修改填写权 -> 验证原档范围。 */
    private void requireAccess(boolean edit, boolean create) {
        // 只读继承不要求重新编辑原工序，但不得绕过原档查询和原单查看权。
        if (!fields.canView(RESOURCE, KEY) || edit && !fields.canEdit(create ? RESOURCE + "Create" : RESOURCE, KEY)) {
            log.error("来料加工工序关联缺少相应字段权限，操作人 {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
    }

    /** 空值统一为无工序 -> 按提交顺序校验有效主键、重复及长度 -> 固化顺序。 */
    static List<Long> normalized(List<Long> input) {
        if (input == null || input.isEmpty()) return List.of();
        // 禁止隐式去重，避免操作者以为同一道工序可在一张单上重复计数。
        check(input.size() <= 50 && input.stream().allMatch(id -> id != null && id > 0)
                && new HashSet<>(input).size() == input.size(), "请选择不重复的有效来料工序，每单最多 50 道");
        return List.copyOf(input);
    }

    /** 从已核验明细提取有序原键 -> 用于旧值合并或下游继承。 */
    static List<Long> keys(List<IncomingProcessLink> source) {
        // 对关联表中意外的重复或空键同样拒绝，不降级为无工序。
        return normalized(source.stream().map(IncomingProcessLink::getProcessId).toList());
    }

    /** 只按服务层已授权的单据主键取有效明细 -> 依原单顺序返回。 */
    List<IncomingProcessLink> original(Long id) {
        // 后续写操作按主单原版本更新，主单竞争失败会回滚本次关联。
        return links.selectList(Wrappers.lambdaQuery(IncomingProcessLink.class).eq(IncomingProcessLink::getIncomingId, id)
                .orderByAsc(IncomingProcessLink::getPosition, IncomingProcessLink::getId));
    }

    /** 根单新增或修改 -> 同时复核原选、新选档案 -> 只为首次加入的工序读取当前编码及版本。 */
    List<IncomingProcessLink> select(List<Long> requested, List<IncomingProcessLink> before, boolean create) {
        // 输入必须为有序主键，旧单未关联时不自动追加或联表猜测。
        var ids = normalized(requested);
        if (ids.isEmpty() && before.isEmpty()) return List.of();
        requireAccess(true, create);
        // 即使本次移除了部分工序，原范围也须完整。防止借清空或替换试探不可见原档。
        var old = before.stream().collect(Collectors.toMap(IncomingProcessLink::getProcessId, Function.identity()));
        var union = new HashSet<>(old.keySet());
        union.addAll(ids);
        // 同一事务内锁定真实档案及其当前版本。新选必须可用，原单保留原编码及名称。
        var found = archive.sources(union, true);
        requireAccess(true, create);
        var result = new ArrayList<IncomingProcessLink>();
        for (var id : ids) {
            // 用户仅提交原键。编码、名称、档案版本一律取已授权记录。
            var retained = old.get(id);
            result.add(retained == null ? selected(found.get(id)) : retained);
        }
        return result;
    }

    /** 校验新选工序已启用 -> 记录当前档案主键、版本及当时文字。 */
    private static IncomingProcessLink selected(ProcessIncomingEntity row) {
        // 旧单允许继续使用原工序，新增选项必须处于启用状态。
        check(row != null && Boolean.TRUE.equals(row.getEnabled()) && row.getVersion() != null,
                "来料加工工序已变化，请重新选择");
        var item = new IncomingProcessLink();
        item.setProcessId(row.getId());
        item.setProcessVersion(row.getVersion());
        item.setProcessCode(row.getCode());
        item.setProcessName(row.getName());
        return item;
    }

    /** 读取已授权来源 -> 旧单无关联则不补写 -> 复查当前来源授权后沿用原编码和当时版本。 */
    List<IncomingProcessLink> inherit(Long sourceId) {
        // 版本由主单占用事务最终保证，无法按其他同名记录重新关联。
        var rows = original(sourceId);
        if (rows.isEmpty()) return rows;
        requireAccess(false, false);
        // 停用不会中断已有订单的收发、退货或抵减，但源档仍要存在且可见。
        archive.sources(Set.copyOf(keys(rows)), true);
        requireAccess(false, false);
        return rows;
    }

    /** 先按已更新主单版本替换旧行 -> 逐项写入新主键、次序及原工序文字 -> 任一失败整体回滚。 */
    void store(Long incomingId, int replaced, List<IncomingProcessLink> selected) {
        if (replaced == 0 && selected.isEmpty()) return;
        // 只从刚保存的主单获得本次来料键。
        check(incomingId != null, "来料单尚未保存");
        RequestUtil.verifyCurrentSession();
        if (replaced > 0) {
            // 明细跟随主单版本，数量不符时拒绝覆盖并发修改。
            check(links.delete(Wrappers.lambdaQuery(IncomingProcessLink.class)
                    .eq(IncomingProcessLink::getIncomingId, incomingId)) == replaced, "原工序已变化，请刷新后重试");
        }
        // 跨单复制不得沿用旧行主键、创建人或旧单标识。
        int position = 0;
        for (var origin : selected) {
            // 每张单据独立持有工序明细，自身版本由主单统一控制。
            var item = new IncomingProcessLink();
            item.setIncomingId(incomingId);
            item.setPosition(++position);
            item.setProcessId(origin.getProcessId());
            item.setProcessVersion(origin.getProcessVersion());
            item.setProcessCode(origin.getProcessCode());
            item.setProcessName(origin.getProcessName());
            check(links.insert(item) == 1, "来料工序关联保存失败");
        }
    }

    /** 批量回读授权来料及其关联 -> 按当前原档范围复核 -> 整组可见才展示历史文字与原键。 */
    void fill(List<IncomingVO> records) {
        // 不复用实体中参与必填校验的临时字段，避免未过滤的主键落入响应。
        for (var record : records) {
            record.setIncomingProcessIds(null);
            record.setIncomingProcessLabels(null);
        }
        if (records.isEmpty() || !fields.canView(RESOURCE, KEY) || !archive.canReference()) return;
        try {
            // 开放应用未获工序详情授权时保留旧来料结果，不附加专用工序数据。
            RequestUtil.requireOpenRoute("GET /openapi/process/incoming/{id}");
        } catch (BusinessException denied) {
            if (denied.getErrorCode() != UserErrorCode.NO_PERMISSION) throw denied;
            return;
        }
        // 后置路由可能进一步收窄来源字段。
        if (!fields.canView(RESOURCE, KEY) || !archive.canReference()) return;
        // 分段取实际主单的工序行，禁止逐行回查。
        for (int begin = 0; begin < records.size(); begin += CHUNK) {
            var page = records.subList(begin, Math.min(records.size(), begin + CHUNK));
            var ids = page.stream().map(IncomingVO::getId).toList();
            var rows = links.selectList(Wrappers.lambdaQuery(IncomingProcessLink.class)
                    .in(IncomingProcessLink::getIncomingId, ids)
                    .orderByAsc(IncomingProcessLink::getIncomingId, IncomingProcessLink::getPosition, IncomingProcessLink::getId));
            // 仅使用实际主键交集，重复引用只核一次原档。
            var unique = rows.stream().map(IncomingProcessLink::getProcessId).distinct().toList();
            var visible = new HashSet<Long>();
            for (int index = 0; index < unique.size(); index += CHUNK) {
                var selected = Set.copyOf(unique.subList(index, Math.min(unique.size(), index + CHUNK)));
                visible.addAll(archive.sources(selected, false).keySet());
            }
            // 无关联返回空数组。部分越权时保留空值，既不泄露缺失数量也不允许意外清空。
            var byDocument = rows.stream().collect(Collectors.groupingBy(IncomingProcessLink::getIncomingId));
            for (var record : page) project(record, byDocument.getOrDefault(record.getId(), List.of()), visible);
        }
    }

    /** 复核每个历史键 -> 只在整组获准时按单据次序返回；拒绝以档案现名覆盖历史名称。 */
    static void project(IncomingVO record, List<IncomingProcessLink> rows, Set<Long> visible) {
        // 姓名映射只以主键字符串对齐，前端不能按名称猜测。
        var labels = new LinkedHashMap<String, String>();
        for (var row : rows) {
            if (!visible.contains(row.getProcessId()) || !record.getId().equals(row.getIncomingId())) return;
            labels.put(row.getProcessId().toString(), row.getProcessCode() + " · " + row.getProcessName());
        }
        record.setIncomingProcessIds(keys(rows));
        record.setIncomingProcessLabels(labels);
    }
}

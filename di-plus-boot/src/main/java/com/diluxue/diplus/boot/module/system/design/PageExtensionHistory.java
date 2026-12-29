package com.diluxue.diplus.boot.module.system.design;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.DataChangeLogFieldChange;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService.Field;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.system.design.PageDesignService.granted;
import static com.diluxue.diplus.boot.module.system.design.PageDesignService.require;

/**
 * 动态列历史按原单查询，服务端按当前字段、明细组及关联范围裁剪后再分页。
 * @author Codex
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
public class PageExtensionHistory {
    private static final int PAGE_SIZE = 20;
    private static final int BATCH = 100;
    private final PageRecords records;
    private final PageDesignService design;
    private final WebhookSources sources;
    private final ObjectProvider<ProductItemService> products;
    private final DataChangeLogDao logs;

    /** 只读变更摘要，数量代表该格保存的选项或值的个数。 */
    public record Change(String code, String title, String section, String rowId, int beforeCount, int afterCount) {}
    /** 展示授权后的操作及其字段数量，不返回通用日志实体、历史字段值、来源主键和请求参数。 */
    public record Event(String id, LocalDateTime occurTime, String operatorName, String operation, List<Change> changes) {}
    /** 游标取最后一条可见记录，隐藏字段及隐藏事件不参与总数或翻页判定。 */
    public record History(List<Event> items, String next) {}

    /** 复核登录与日志权限 -> 重读原单范围 -> 限定资源、主键和事件类型 -> 裁剪后最多返回二十条。 */
    @Transactional(readOnly = true)
    public History query(PageModule module, Long id, Long before) {
        require(RequestUtil.getOpenAccount() == null && RequestUtil.getInterfaceEntry() != ApiEntryEnum.OPEN_API
                && RequestUtil.getRequestUserId() != null && granted("support:dataChangeLog:query")
                && granted("support:dataChangeLog:detail") && !module.projection() && !module.extensionOnly());
        require(id != null && id > 0 && (before == null || before > 0));
        var visible = new LinkedHashMap<String,Field>();
        var sections = new HashSet<String>();
        for (var field : records.historyFields(module,id)) {
            visible.put(field.code(),field);
            if (field.detail()) sections.add(field.section());
        }
        if (visible.isEmpty()) return new History(List.of(),null);
        sources.verifyHistory(module,id,sections);
        var allowedRows = productRows(module,id,sections);
        var events = new ArrayList<Event>();
        Long cursor = before;
        while (events.size() <= PAGE_SIZE) {
            var batch = load(module,id,cursor);
            for (var row : batch) {
                var changes = project(module,row,visible,allowedRows);
                if (changes.isEmpty()) continue;
                var operator = design.auditOperator(row.getOperatorUserId(),row.getOperatorUserName());
                events.add(new Event(row.getId().toString(),row.getOccurTime(),operator,row.getOperation(),changes));
                if (events.size() > PAGE_SIZE) break;
            }
            if (batch.size() < BATCH) break;
            cursor = batch.getLast().getId();
        }
        RequestUtil.verifyCurrentSession();
        if (events.size() <= PAGE_SIZE) return new History(List.copyOf(events),null);
        events.removeLast();
        return new History(List.copyOf(events),events.getLast().id());
    }

    /** 仅选取必要的结构化差异与操作元数据。相同数值的业务主键不能跨模块匹配。 */
    private List<DataChangeLogEntity> load(PageModule module, Long id, Long before) {
        var query = Wrappers.lambdaQuery(DataChangeLogEntity.class)
                .select(DataChangeLogEntity::getId, DataChangeLogEntity::getOccurTime, DataChangeLogEntity::getOperation,
                        DataChangeLogEntity::getOperatorUserId, DataChangeLogEntity::getOperatorUserName,
                        DataChangeLogEntity::getChangeDetail)
                .eq(DataChangeLogEntity::getBusinessType, DataChangeLogBusinessTypeEnum.PAGE_EXTENSION_VALUE)
                .eq(DataChangeLogEntity::getTargetDataId,id)
                .eq(DataChangeLogEntity::getTargetDataName,module.name())
                .eq(DataChangeLogEntity::getDeleted,0)
                .lt(before != null,DataChangeLogEntity::getId,before)
                .orderByDesc(DataChangeLogEntity::getId);
        return logs.selectList(new Page<>(1,BATCH,false),query);
    }

    /** 重新读取款号详情，避免通过旧主键查看已失去权限的套装子款、客户、用料、加工厂和规格。 */
    private Map<String,Set<String>> productRows(PageModule module, Long id, Set<String> sections) {
        var rows = new HashMap<String,Set<String>>();
        if (module != PageModule.productItem || sections.isEmpty()) return rows;
        var item = products.getObject().queryDetail(id,null);
        require(item != null && id.equals(item.getId()));
        rows.put("parts",keys(item.getParts(),row -> row.getId()));
        rows.put("mappings",keys(item.getMappings(),row -> row.getId()));
        rows.put("factories",keys(item.getFactories(),row -> row.getFactoryId()));
        rows.put("customers",keys(item.getCustomers(),row -> row.getId()));
        rows.put("materials",keys(item.getMaterials(),row -> row.getId()));
        rows.put("skus",keys(item.getSkus(),row -> row.getId()));
        return rows;
    }

    /** 缺少来源组或子行不可见时按空集处理。 */
    private static <T> Set<String> keys(List<T> rows, Function<T,Long> key) {
        var ids = new HashSet<String>();
        if (rows != null) for (T row : rows) {
            Long id = key.apply(row);
            if (id != null) ids.add(id.toString());
        }
        return ids;
    }

    /** 按当前可见字段取中文名称。非法历史结构一律跳过，不把旧标签当作用户文字输出。 */
    static List<Change> project(PageModule module, DataChangeLogEntity row, Map<String,Field> visible,
                                Map<String,Set<String>> allowedRows) {
        var detail = row.getChangeDetail();
        if (detail == null || detail.getFields() == null) return List.of();
        var result = new ArrayList<Change>();
        for (DataChangeLogFieldChange change : detail.getFields()) {
            if (change == null || !change.isMasked() || change.getField() == null) continue;
            Field field = visible.get(change.getField());
            if (field == null || !field.active() || !count(change.getBefore()) || !count(change.getAfter())) continue;
            String key = change.getLabel();
            if (key == null || !(field.detail() ? key.matches("[1-9][0-9]{0,18}") : "0".equals(key))) continue;
            var keys = allowedRows.get(field.section());
            if (keys != null && !keys.contains(key)) continue;
            String section = field.detail() ? DetailColumn.sections(module.name()).get(field.section()) : "主表";
            if (section == null) continue;
            result.add(new Change(field.code(),field.name(),section,field.detail() ? key : null,
                    Integer.parseInt(change.getBefore()),Integer.parseInt(change.getAfter())));
        }
        return List.copyOf(result);
    }

    /** 动态列只接受当前平台最大选项数以内的非负整数。 */
    private static boolean count(String value) {
        return value != null && value.matches("0|[1-9][0-9]?|100");
    }
}

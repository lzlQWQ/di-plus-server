package com.diluxue.diplus.boot.module.business.reportnote.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.reportnote.dao.ReportNoteDao;
import com.diluxue.diplus.boot.module.business.reportnote.domain.entity.ReportNoteEntity;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 仅由已复核来源范围的报表服务调用。备注不改变来源数量、状态、版本或审核人。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ReportNotes {
    /** 当前可见值和备注独立版本。 */
    public record Value(int version, Map<String, List<String>> extensions) {}
    private static final Value EMPTY = new Value(0, Map.of());
    private static final int BATCH = 500;
    private static final String CONFLICT = "备注已变更，请刷新后重试";
    private final ReportNoteDao dao;
    private final PageDesignService design;

    /** 仅记录固定原因，禁止把原单行键或动态值写入业务日志。 */
    private static void check(boolean valid, String reason) {
        if (valid) return;
        log.error("报表备注 - 校验失败，原因: {}", reason);
        throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
    }

    /** 报表查询、备注新增和修改分开复核，开放接口也使用当前请求交集。 */
    private static void require(String resource, String action) {
        var module = PageModule.valueOf(resource);
        var actor = RequestUtil.getRequestUser();
        var permission = RequestUtil.getUserPermission();
        var code = "query".equals(action) ? module.queryPermission() : module.prefix + action;
        if ("report_note".equals(module.table) && resource.equals(module.kind) && actor != null
                && (Boolean.TRUE.equals(actor.getAdministratorFlag()) || permission != null
                    && permission.getPermissionList() != null && permission.getPermissionList().contains(code))) return;
        log.error("报表备注 - 拒绝访问，操作: {}", action);
        throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对报表和备注操作权限");
    }

    /** 收敛到业务服务已验证的稳定行键 -> 分批加载 -> 只填当前可见的动态列。 */
    public Map<String, Value> read(String resource, Collection<String> keys) {
        if (keys.isEmpty()) return Map.of();
        require(resource, "query");
        var unique = keys.stream().distinct().toList();
        var result = new HashMap<String, Value>();
        unique.forEach(key -> result.put(key, EMPTY));
        // 没有任何已授权的备注字段时，不泄漏是否存在备注及其改动版本。
        if (design.schema(resource).fields().isEmpty()) return result;
        for (int i = 0; i < unique.size(); i += BATCH) {
            var batch = unique.subList(i, Math.min(i + BATCH, unique.size()));
            var rows = dao.selectList(Wrappers.lambdaQuery(ReportNoteEntity.class)
                    .select(ReportNoteEntity::getId, ReportNoteEntity::getBusinessKey, ReportNoteEntity::getVersion)
                    .eq(ReportNoteEntity::getResourceCode, resource).in(ReportNoteEntity::getBusinessKey, batch));
            design.fill(resource, rows);
            for (var row : rows) {
                result.put(row.getBusinessKey(), new Value(row.getVersion(), row.getExtensions() == null ? Map.of() : row.getExtensions()));
            }
        }
        return result;
    }

    /** 条件先按原字段规则校验 -> 用裁剪后的本行值匹配 -> 排序后再由调用方分页。 */
    public <T> void restrict(String resource, List<T> rows, Function<T, Value> note, String raw, String sort, Boolean asc) {
        if (StringUtils.isBlank(raw) && sort == null && asc == null) return;
        require(resource, "query");
        check(sort == null && asc == null || StringUtils.isNotBlank(sort) && asc != null, "请选择备注排序列及方向");
        var schema = design.schema(resource);
        var filters = design.filters(resource, raw);
        for (var filter : filters) {
            // 只允许本资源实际发布的可查单头列，禁用任意明细与内置人员条件。
            check(filter.sameRow().isEmpty() && PageWorkbook.reportColumns(schema).stream()
                    .anyMatch(item -> item.field().searchable() && filter.code().equals(item.field().code())),
                    "备注筛选列不可用，请重置条件");
            rows.removeIf(row -> {
                var value = note.apply(row);
                if (value == null) return true;
                var cells = value.extensions().getOrDefault(filter.code(), List.of());
                return cells.stream().noneMatch(cell -> filter.partial()
                        ? StringUtils.containsIgnoreCase(cell, filter.values().getFirst()) : filter.values().contains(cell));
            });
        }
        if (sort != null) {
            PageWorkbook.sortRows(rows, schema, sort, asc, row -> {
                var value = note.apply(row);
                return value == null ? null : value.extensions();
            });
        }
    }

    /** 原报表已复核导出权和来源范围 -> 按实际输出次序追加已授权的备注列。 */
    public List<DynamicColumn> columns(String resource, List<Value> values) {
        if (values.isEmpty()) return List.of();
        require(resource, "query");
        return PageWorkbook.reportColumns(design.schema(resource)).stream().map(column -> {
            var field = column.field();
            var cells = values.stream().<Object>map(value -> value == null ? ""
                    : PageWorkbook.reportText(column, value.extensions().get(field.code()))).toList();
            return new DynamicColumn("备注 · " + field.name() + " [" + field.code() + "]", cells);
        }).toList();
    }

    /** 来源业务已在同一事务内复核稳定键 -> 校验操作与版本 -> 逐字段写入并复用提交后变更审计。 */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void save(String resource, String key, Integer version, Map<String, List<String>> extensions) {
        require(resource, "query");
        check(StringUtils.isNotBlank(key) && key.length() <= 255 && version != null && version >= 0
                && version < Integer.MAX_VALUE && extensions != null && !extensions.isEmpty(), "请核对备注行、版本及修改内容");
        boolean create = version == 0;
        require(resource, create ? "noteAdd" : "noteUpdate");
        // 来源核验可能耗时，写入版本前先核实本次授权仍有效。
        RequestUtil.verifyCurrentSession();
        Long id;
        if (create) {
            // 首次并发插入由资源与真实业务键的唯一索引裁决，绝不转为覆盖已有记录。
            var note = new ReportNoteEntity();
            note.setBusinessKey(key);
            note.setResourceCode(resource);
            note.setVersion(1);
            try {
                check(dao.insert(note) == 1, CONFLICT);
            } catch (DuplicateKeyException conflict) {
                log.error("报表备注 - 首次填写发生并发冲突");
                throw new BusinessException(UserErrorCode.PARAM_ERROR, CONFLICT);
            }
            id = note.getId();
        } else {
            // 不接收前端指定的备注主键；资源、业务键和版本必须同时命中。
            var current = dao.selectOne(Wrappers.lambdaQuery(ReportNoteEntity.class)
                    .select(ReportNoteEntity::getId).eq(ReportNoteEntity::getResourceCode, resource)
                    .eq(ReportNoteEntity::getBusinessKey, key).eq(ReportNoteEntity::getVersion, version));
            check(current != null, CONFLICT);
            id = current.getId();
            check(dao.update(new ReportNoteEntity(), Wrappers.lambdaUpdate(ReportNoteEntity.class)
                    .eq(ReportNoteEntity::getId, id).eq(ReportNoteEntity::getVersion, version)
                    .set(ReportNoteEntity::getVersion, version + 1)) == 1, CONFLICT);
        }
        // 唯一键插入或版本更新可能等待其他事务释放锁。失权时回滚已写入的版本。
        RequestUtil.verifyCurrentSession();
        // 无实际变化或无权字段一并回滚，不能留下空壳行或无意义的新版本。
        check(design.save(resource, id, extensions, create), "备注内容没有变化");
        // 扩展值写入也可能等锁，提交前再次核实，失败时连同动态值和审计一起回滚。
        RequestUtil.verifyCurrentSession();
        log.info("报表备注 - 保存完成，资源: {}, 首次填写: {}", resource, create);
    }
}

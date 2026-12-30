package com.diluxue.diplus.boot.module.business.basic.pallet.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import com.diluxue.diplus.boot.module.business.basic.pallet.dao.PalletDao;
import com.diluxue.diplus.boot.module.business.basic.pallet.dao.PalletLineDao;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.dto.PalletAddDTO;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.dto.PalletQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.dto.PalletUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.entity.PalletEntity;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.entity.PalletLineEntity;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.vo.PalletVO;
import com.diluxue.diplus.boot.module.business.basic.pallet.domain.vo.PalletExcelVO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.WarehouseUsage;
import com.diluxue.diplus.boot.module.business.stock.packing.service.PackingService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 托盘主档与占用关系。装卸仅改变在盘状态，不产生库存流水。
 * @author Codex
 * @since 2026/12/29
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class PalletService implements PageRecords.ReferenceSource {
    /** 档案和行扩展使用同一页面。 */
    private static final String RESOURCE = "basicPallet";
    /** 托盘明细权限与动态列分组。 */
    private static final String LINES = "lines";
    /** 与原系统导出上限一致。 */
    private static final int MAX_ROWS = 10000;
    /** 历史只提供最近操作。 */
    private static final int HISTORY_LIMIT = 50;
    private final PalletDao pallets;
    private final PalletLineDao lines;
    private final BasicWarehouseDao warehouses;
    private final BasicLocationDao locations;
    private final PackingService packing;
    private final PageDesignService design;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final UserService users;
    private final DataChangeLogDao logs;
    private final BizNoUtil numbers;

    /** 条件不满足 -> 脱敏记录原因并让整单回滚。 */
    static void check(boolean valid, String reason) {
        if (!valid) {
            log.error("托盘档案 - 业务校验失败, reason: {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 记录和来源统一拒绝 -> 不透露范围外标识。 */
    private static void require(boolean allowed) {
        if (!allowed) {
            log.error("托盘档案 - 拒绝访问, userId: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "托盘或关联资料不存在或无权操作");
        }
    }

    /** 仓库查询与操作分开解析 -> 无档案授权时仅允许未绑定档案。 */
    private ResolvedDataScope warehouseScope(boolean writing) {
        return resolver.resolve(writing ? DataScopeTypeEnum.WAREHOUSE_OPERATE : DataScopeTypeEnum.WAREHOUSE_QUERY);
    }

    /** 仅接受明确可见的直属仓库或全部范围。 */
    private static boolean includes(ResolvedDataScope scope, Long id) {
        return scope.kind() == ResolvedDataScope.Kind.ALL
                || scope.kind() == ResolvedDataScope.Kind.WAREHOUSES && scope.warehouseIds().contains(id);
    }

    /** 仓库范围与部门、创建人范围取交集 -> 再执行分页、锁定或导出。 */
    private LambdaQueryWrapper<PalletEntity> scoped(LambdaQueryWrapper<PalletEntity> query, boolean writing) {
        var scope = warehouseScope(writing);
        // 无仓库查询权时不能通过汇总窥探其他仓。
        if (!StpAdminUtil.hasPermission("basic:warehouse:query")) query.isNull(PalletEntity::getWarehouseId);
        else if (scope.kind() != ResolvedDataScope.Kind.ALL) {
            query.and(q -> {
                q.isNull(PalletEntity::getWarehouseId);
                if (scope.kind() == ResolvedDataScope.Kind.WAREHOUSES && !scope.warehouseIds().isEmpty()) {
                    q.or().in(PalletEntity::getWarehouseId, scope.warehouseIds());
                }
            });
        }
        return writing ? scopes.query(query, DataScopeTypeEnum.BASIC_PALLET, PalletEntity::getDepartmentId)
                : scopes.read(query, DataScopeTypeEnum.BASIC_PALLET, PalletEntity::getDepartmentId);
    }

    /** 来源标签只拼有查看权的编码和名称。 */
    private String label(String source, String code, String name) {
        var parts = new ArrayList<String>();
        if (fields.canView(source, "code") && StringUtils.isNotBlank(code)) parts.add(code);
        if (fields.canView(source, "name") && StringUtils.isNotBlank(name)) parts.add(name);
        return parts.isEmpty() ? null : String.join(" · ", parts);
    }

    /** 先验关联字段与档案授权 -> 再判断是否可显示任何来源标签。 */
    private boolean visible(boolean location) {
        String source = location ? "basicLocation" : "basicWarehouse";
        boolean allowed = fields.canView(RESOURCE, location ? "locationId" : "warehouseId")
                && StpAdminUtil.hasPermission(location ? "basic:location:query" : "basic:warehouse:query")
                && (fields.canView(source, "code") || fields.canView(source, "name"));
        // 开放平台关联读取独立核验原档案路由，网页沿用当前人档案权限。
        if (allowed) RequestUtil.requireOpenRoute(location ? "GET /openapi/basic/location/{id}" : "GET /openapi/basic/warehouse/{id}");
        return allowed;
    }

    /** 创建和编辑仅可选用启用的成品仓或共用仓 -> 库位限定直属。 */
    public List<SelectOptionVO> queryOptions(PalletQueryDTO.Options query) {
        log.info("托盘档案 - 查询仓位, field: {}", query.getField());
        boolean location = "locationId".equals(query.getField());
        boolean writing = !Boolean.TRUE.equals(query.getFilter());
        require(visible(false) && (!location || visible(true)));
        var scope = warehouseScope(writing);
        String keyword = StringUtils.stripToNull(query.getKeyword());
        Long selected = query.getSelectedId();
        if (location) {
            if (query.getWarehouseId() == null) return List.of();
            // 编辑仓位时不能通过操作范围单独查询不可见的仓库。
            require(includes(scope, query.getWarehouseId()) && (!writing || includes(warehouseScope(false), query.getWarehouseId())));
            // 库位回显也必须属于所选仓。
            var owner = warehouses.selectById(query.getWarehouseId());
            require(owner != null && (!writing || Boolean.TRUE.equals(owner.getEnabled())
                    && WarehouseUsage.types("sale", "finished").contains(owner.getType())));
            var q = Wrappers.lambdaQuery(BasicLocationEntity.class)
                    .select(BasicLocationEntity::getId, BasicLocationEntity::getCode, BasicLocationEntity::getName)
                    .eq(BasicLocationEntity::getWarehouseId, query.getWarehouseId())
                    .eq(writing, BasicLocationEntity::getEnabled, true);
            if (keyword != null) q.and(or -> or
                    .like(fields.canView("basicLocation", "code"), BasicLocationEntity::getCode, keyword)
                    .or().like(fields.canView("basicLocation", "name"), BasicLocationEntity::getName, keyword)
                    .or().eq(selected != null, BasicLocationEntity::getId, selected));
            // 只有编辑候选排除已知占用，保留当前所选库位以便回显；查询仍能筛选已绑定的位置。
            Set<Long> occupied = writing ? occupiedLocations(query.getWarehouseId()) : Set.of();
            // 库位候选按授权标签回显，其他范围内的占用由写入时的唯一约束兜底。
            return locations.selectList(q.orderByDesc(BasicLocationEntity::getCreateTime, BasicLocationEntity::getId)).stream()
                    .filter(row -> row.getId().equals(selected) || !occupied.contains(row.getId()))
                    .map(row -> new SelectOptionVO(row.getId(), label("basicLocation", row.getCode(), row.getName()))).toList();
        }
        var q = Wrappers.lambdaQuery(BasicWarehouseEntity.class)
                .select(BasicWarehouseEntity::getId, BasicWarehouseEntity::getCode, BasicWarehouseEntity::getName)
                .isNotNull(BasicWarehouseEntity::getParentId)
                .eq(writing, BasicWarehouseEntity::getEnabled, true)
                .in(writing, BasicWarehouseEntity::getType, WarehouseUsage.types("sale", "finished"));
        // 编辑时查询范围和操作范围取交集，不把操作范围作为额外可见授权。
        for (var allowed : writing ? List.of(scope, warehouseScope(false)) : List.of(scope)) {
            if (allowed.kind() == ResolvedDataScope.Kind.ALL) continue;
            // 没有仓库范围时不发起无条件查询。
            if (allowed.kind() != ResolvedDataScope.Kind.WAREHOUSES) return List.of();
            q.in(BasicWarehouseEntity::getId, allowed.warehouseIds());
        }
        if (keyword != null) q.and(or -> or
                .like(fields.canView("basicWarehouse", "code"), BasicWarehouseEntity::getCode, keyword)
                .or().like(fields.canView("basicWarehouse", "name"), BasicWarehouseEntity::getName, keyword)
                .or().eq(selected != null, BasicWarehouseEntity::getId, selected));
        return warehouses.selectList(q.orderByAsc(BasicWarehouseEntity::getSortOrder)
                .orderByDesc(BasicWarehouseEntity::getCreateTime, BasicWarehouseEntity::getId)).stream()
                .map(row -> new SelectOptionVO(row.getId(), label("basicWarehouse", row.getCode(), row.getName()))).toList();
    }

    /** 限定已授权仓库 -> 按托盘查询范围读取占用 -> 仅保留库位键用于排除。 */
    private Set<Long> occupiedLocations(Long warehouseId) {
        // 不能以候选变化暴露其他部门无权查询的托盘位置。
        var bound = Wrappers.lambdaQuery(PalletEntity.class).select(PalletEntity::getLocationId)
                .eq(PalletEntity::getWarehouseId, warehouseId).isNotNull(PalletEntity::getLocationId);
        // 候选随时可能变化，最终占用仍由活动库位唯一键校验。
        return pallets.selectList(scoped(bound, false)).stream().map(PalletEntity::getLocationId).collect(Collectors.toSet());
    }

    /** 复核查询区、表头及扩展条件 -> 限制仓库和记录范围。 */
    private LambdaQueryWrapper<PalletEntity> filtered(PalletQueryDTO input) {
        require(input.getCode() == null || fields.canView(RESOURCE, "code"));
        require(input.getName() == null || fields.canView(RESOURCE, "name"));
        require(input.getLoaded() == null || fields.canView(RESOURCE, "loaded"));
        require(input.getWarehouseId() == null || visible(false) && includes(warehouseScope(false), input.getWarehouseId()));
        if (input.getLocationId() != null) {
            require(input.getWarehouseId() != null && visible(true));
            var row = locations.selectById(input.getLocationId());
            require(row != null && input.getWarehouseId().equals(row.getWarehouseId()));
        }
        input.setSortItemList(null);
        return scoped(design.restrict(input.toWrapper(), RESOURCE, input.getExtensionFilter()), false);
    }

    /** 分页计数与明细同条件 -> 批量投影授权名称。 */
    public PageResult<PalletVO> queryPage(PalletQueryDTO query) {
        log.info("托盘档案 - 分页查询, pageNum: {}", query.getPageNum());
        check(query.getPageNum() > 0 && query.getPageSize() > 0, "页码和页大小必须为正数");
        var wrapper = filtered(query);
        Page<PalletEntity> page = pallets.selectPage(PageUtil.convert2PageQuery(query), wrapper);
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /** 批量加载档案 -> 以原仓位关系复核实时名称 -> 回填授权扩展和审计。 */
    private List<PalletVO> views(List<PalletEntity> rows, boolean detail) {
        var owners = rows.stream().map(PalletEntity::getWarehouseId).filter(Objects::nonNull).collect(Collectors.toSet());
        var slots = rows.stream().map(PalletEntity::getLocationId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, BasicWarehouseEntity> wh = !owners.isEmpty() && visible(false)
                ? warehouses.selectByIds(owners).stream().collect(Collectors.toMap(BasicWarehouseEntity::getId, Function.identity())) : Map.of();
        Map<Long, BasicLocationEntity> loc = !slots.isEmpty() && visible(true)
                ? locations.selectByIds(slots).stream().collect(Collectors.toMap(BasicLocationEntity::getId, Function.identity())) : Map.of();
        var result = rows.stream().map(row -> {
            var value = BeanUtil.copy(row, PalletVO.class);
            value.setLoaded(row.getBoxCount() > 0);
            var owner = row.getWarehouseId() == null ? null : wh.get(row.getWarehouseId());
            if (owner != null) value.setWarehouseName(label("basicWarehouse", owner.getCode(), owner.getName()));
            if (value.getWarehouseName() == null) value.setWarehouseId(null);
            var slot = row.getLocationId() == null ? null : loc.get(row.getLocationId());
            if (owner != null && slot != null && owner.getId().equals(slot.getWarehouseId())) {
                value.setLocationName(label("basicLocation", slot.getCode(), slot.getName()));
            }
            if (value.getLocationName() == null) value.setLocationId(null);
            return value;
        }).toList();
        users.fillAuditNames(result, RESOURCE, detail);
        design.fill(RESOURCE, result);
        return result;
    }

    /** 限定 ID -> 应用查询或操作数据范围 -> 写入前比对并锁定原版本。 */
    private PalletEntity find(Long id, Integer version, boolean writing) {
        // 范围增强拒绝带尾部 SQL 的条件，先完成归属过滤再附加数据库行锁。
        var q = Wrappers.lambdaQuery(PalletEntity.class).eq(PalletEntity::getId, id);
        var row = pallets.selectOne(scoped(q, writing).last(version != null, "FOR UPDATE"));
        require(row != null);
        check(version == null || version.equals(row.getVersion()), "托盘已变更，请刷新后重试");
        return row;
    }

    /** 同时具备装箱原记录字段权和托盘明细授权 -> 才加载箱贴。 */
    private boolean canReadLines() {
        return fields.canView(RESOURCE, LINES) && StpAdminUtil.hasPermission("stock:packing:query")
                && List.of("status", "boxes", "boxStatus", "boxCode", "quantity").stream()
                    .allMatch(key -> fields.canView("stockPacking", key));
    }

    /**
     * 按原行读取 -> 复核装箱、库存、仓库及开放路由 -> 同一箱贴及数量仍一致时才交还来源键。
     *
     * @param owner 可见托盘
     * @param line 托盘原有绑定行
     * @param lock 写操作沿用原业务锁定，引用显示不加锁
     * @return 已验证的装箱单主键，仅供明细展示时按字段授权投影
     * @throws BusinessException 原始装箱关系无权或已变化
     */
    private Long verifyBox(PalletEntity owner, PalletLineEntity line, boolean lock) {
        // 开放请求必须获准查询实际来源单据。
        RequestUtil.requireOpenRoute("GET /openapi/stock/packing/{id}");
        // 仅复用既有装箱权限和状态校验的结果，不按箱码另查询主表。
        var box = packing.loadForPallet(line.getBoxCode(), owner.getWarehouseId(), lock);
        // 校验绑定关系，禁止把复用箱码指到其他箱贴。
        require(Objects.equals(box.id, line.getBoxId()) && Objects.equals(box.quantity, line.getQuantity()));
        return box.planId;
    }

    /** 授权主记录 -> 查询当前在盘箱 -> 按稳定行键加载动态列。 */
    public PalletVO queryDetail(Long id) {
        log.info("托盘档案 - 查询详情, id: {}", id);
        var owner = find(id, null, false);
        var result = views(List.of(owner), true).getFirst();
        if (canReadLines()) {
            var records = lines.selectList(Wrappers.lambdaQuery(PalletLineEntity.class)
                    .eq(PalletLineEntity::getPalletId, id)
                    .orderByDesc(PalletLineEntity::getCreateTime, PalletLineEntity::getId));
            // 仅页面展示新关联，保留原开放接口边界。箱码与装箱单号两端均须可见。
            boolean showPacking = RequestUtil.getOpenAccount() == null && fields.canView("basicPalletLine", "boxCode")
                    && fields.canView("stockPacking", "number");
            // 逐行校验沿用装箱业务原有检查，无论是否显示来源都不能省略。
            var values = records.stream().map(line -> {
                // 返回的主键来自已验证的装箱单，禁止使用托盘行 id 或箱贴 id。
                var packingId = verifyBox(owner, line, false);
                // 只将授权关联附在只读响应，不写回实体和托盘明细扩展。
                var value = BeanUtil.copy(line, PalletVO.Line.class);
                if (showPacking) value.setPackingId(packingId);
                return value;
            }).toList();
            design.fillRows(RESOURCE, id, LINES, values, PalletVO.Line::getId);
            result.setLines(values);
        }
        return result;
    }

    /** 工作簿先复核父档和明细 -> 预览另查修改范围。 */
    public PalletVO workbook(Long id, boolean writing) {
        require(canReadLines());
        if (writing) {
            fields.requireEdit(RESOURCE, LINES);
            find(id, null, true);
        }
        return queryDetail(id);
    }

    /** 同一主档查询范围 -> 只返回时间与操作，屏蔽字段差异。 */
    public List<PalletVO.History> history(Long id) {
        RequestUtil.requireOpenRoute("GET /openapi/basic/pallet/{id}");
        find(id, null, false);
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.BASIC_PALLET_VALUE);
        query.setTargetDataId(id);
        return logs.queryByTarget(new Page<>(1, HISTORY_LIMIT, false), query).stream()
                .map(row -> new PalletVO.History(row.getOccurTime(), row.getOperation())).toList();
    }

    /** 有界读取全部命中档案 -> 超限先提示缩小筛选。 */
    private List<PalletEntity> all(PalletQueryDTO query) {
        var rows = pallets.selectList(filtered(query).last("LIMIT " + (MAX_ROWS + 1)));
        check(rows.size() <= MAX_ROWS, "超过一万条，请缩小筛选范围");
        return rows;
    }

    /** 限定来源标签 -> 按可见的仓库与库位主键汇总。 */
    public List<PalletVO.Report> report(PalletQueryDTO query) {
        log.info("托盘档案 - 查询仓位报表, userId: {}", RequestUtil.getRequestUserId());
        require(visible(false) && visible(true) && fields.canView(RESOURCE, "palletCount"));
        var rows = all(query);
        var projected = views(rows, false).iterator();
        // 仅按可见仓位分组。原始关联只判断是否未绑定，不能按不可见主键拆组。
        record Position(Long warehouse, Long location, String warehouseName, String locationName) {}
        // 开放接口仍只输出原有汇总项，网页只交付已通过两端可见性复核的分组键。
        boolean showPosition = RequestUtil.getOpenAccount() == null;
        var groups = new LinkedHashMap<Position, PalletVO.Report>();
        for (var source : rows) {
            var row = projected.next();
            boolean hidden = source.getWarehouseId() != null && row.getWarehouseId() == null;
            var warehouse = source.getWarehouseId() == null ? "未绑定" : StringUtils.defaultIfBlank(row.getWarehouseName(), "—");
            var location = hidden ? "—" : source.getLocationId() == null ? "未绑定" : StringUtils.defaultIfBlank(row.getLocationName(), "—");
            var key = new Position(row.getWarehouseId(), hidden ? null : row.getLocationId(), warehouse, location);
            var group = groups.computeIfAbsent(key, ignored -> {
                var item = new PalletVO.Report();
                // 仅取已经过仓库、库位及归属裁剪的分组键，不从名称或原始实体反查。
                if (showPosition) {
                    item.setWarehouseId(key.warehouse());
                    item.setLocationId(key.location());
                }
                item.setWarehouseName(warehouse);
                item.setLocationName(location);
                item.setPalletCount(0L);
                item.setLoadedCount(0L);
                item.setBoxCount(0L);
                item.setQuantity(0L);
                return item;
            });
            group.setPalletCount(group.getPalletCount() + 1);
            group.setLoadedCount(group.getLoadedCount() + (row.getLoaded() ? 1 : 0));
            group.setBoxCount(group.getBoxCount() + row.getBoxCount());
            group.setQuantity(group.getQuantity() + row.getQuantity());
        }
        return List.copyOf(groups.values());
    }

    /** 导出固定列及动态列。 */
    public record ExportData(List<PalletExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}

    /** 同列表条件 -> 生成受控固定列和动态单元格。 */
    public ExportData exportRows(PalletQueryDTO query) {
        log.info("托盘档案 - 导出, userId: {}", RequestUtil.getRequestUserId());
        var rows = views(all(query), false);
        var data = rows.stream().map(row -> {
            var value = BeanUtil.copy(row, PalletExcelVO.class);
            value.setLoaded(row.getLoaded() ? "非空盘" : "空盘");
            return value;
        }).toList();
        // 普通列表按授权和公司上表设置选列，原样输出文本字段。
        var columns = PageWorkbook.reportColumns(design.schema(RESOURCE)).stream().map(v ->
                new ExcelUtil.DynamicColumn(v.field().name() + " [" + v.field().code() + "]",
                        rows.stream().<Object>map(row -> PageWorkbook.reportText(v,
                                row.getExtensions() == null ? null : row.getExtensions().get(v.field().code()))).toList())).toList();
        return new ExportData(data, columns);
    }

    /** 锁定启用的可操作仓 -> 检查类型及库位归属。 */
    private void position(Long warehouseId, Long locationId) {
        if (warehouseId == null) {
            check(locationId == null, "请先选择仓库");
            return;
        }
        // 新绑定必须同时具备仓库查看与操作范围。
        require(visible(false) && includes(warehouseScope(false), warehouseId) && includes(warehouseScope(true), warehouseId));
        var owners = warehouses.lockByIds(List.of(warehouseId));
        require(!owners.isEmpty() && owners.getFirst().getParentId() != null && Boolean.TRUE.equals(owners.getFirst().getEnabled()));
        WarehouseUsage.check(owners.getFirst().getType(), "sale", "finished");
        if (locationId != null) {
            require(visible(true));
            var rows = locations.lockByIds(List.of(locationId));
            require(!rows.isEmpty() && warehouseId.equals(rows.getFirst().getWarehouseId()) && Boolean.TRUE.equals(rows.getFirst().getEnabled()));
        }
    }

    /** 复核原仓与解绑权 -> 校验目标仓位 -> 按真实在盘关系复核装箱来源，整个变更只更新一次托盘。 */
    private void verifyMove(PalletEntity old, PalletUpdateDTO row) {
        // 锁定主档时已检查原仓操作范围，解绑或更换时仍需当前原仓及库位来源查看权。
        if (old.getWarehouseId() != null) {
            require(visible(false) && includes(warehouseScope(false), old.getWarehouseId()));
        }
        if (old.getLocationId() != null) require(visible(true));
        // 非空盘不能换仓，也不能通过清空仓库绕过校验。
        checkMove(old, row.getWarehouseId());
        // 只允许绑定启用且归属目标仓的库位；允许一次性从旧绑定直接换到新绑定。
        position(row.getWarehouseId(), row.getLocationId());
        // 装卸也必须先锁同一托盘，持有主档锁期间全量核对箱贴即可，不先锁明细造成装箱反向锁序。
        var boxes = lines.selectList(Wrappers.lambdaQuery(PalletLineEntity.class)
                .eq(PalletLineEntity::getPalletId, old.getId()).orderByAsc(PalletLineEntity::getBoxId));
        // 汇总与真实关系不一致时，不能信任空盘标记或根据过期件数移位。
        checkContents(old, boxes);
        if (boxes.isEmpty()) return;
        // 逐箱复核原计划、库存单据、仓库、封箱状态及授权，不动批次与流水。
        require(canReadLines());
        for (var box : boxes) verifyBox(old, box, true);
    }

    /** 按在盘关系重算件数 -> 与锁定托盘的箱数、件数同时比对。 */
    static void checkContents(PalletEntity old, List<PalletLineEntity> boxes) {
        // 先排除已损坏的箱件汇总，再查空盘残留关系及箱内件数不一致。
        checkTotals(old.getBoxCount(), old.getQuantity());
        check(old.getBoxCount() == boxes.size() && old.getQuantity() == boxes.stream().mapToLong(PalletLineEntity::getQuantity).sum(),
                "托盘箱贴与汇总不一致，请核对后再调整仓位");
    }

    /** 归属取当前用户 -> 自动发号或保留旧码 -> 主表与扩展同时落库。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_PALLET_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增托盘")
    public String create(PalletAddDTO input) {
        log.info("托盘档案 - 新建, userId: {}", RequestUtil.getRequestUserId());
        position(input.getWarehouseId(), input.getLocationId());
        var row = BeanUtil.copy(input, PalletEntity.class);
        row.setName(input.getName().strip());
        row.setRemark(StringUtils.stripToNull(input.getRemark()));
        row.setDepartmentId(RequestUtil.getRequestUser().getDepartmentId());
        row.setAutoCode(StringUtils.isBlank(input.getCode()));
        row.setCode(row.getAutoCode() ? numbers.generateOrderNo(BizOrderTypeEnum.BASIC_PALLET) : input.getCode().strip());
        row.setQuantity(0);
        row.setBoxCount(0);
        RequestUtil.verifyCurrentSession();
        try {
            check(pallets.insert(row) == 1, "托盘保存失败");
        } catch (DuplicateKeyException duplicate) {
            check(false, "编码重复或库位已被占用");
        }
        design.save(RESOURCE, row.getId(), input.getExtensions(), true);
        return row.getId().toString();
    }

    /** 提交前验会话 -> 以版本条件更新并复核唯一占用。 */
    private void persist(PalletEntity row, LambdaUpdateWrapper<PalletEntity> changes) {
        var patch = new PalletEntity();
        patch.setVersion(row.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            check(pallets.update(patch, changes.eq(PalletEntity::getId, row.getId())) == 1, "托盘已变更，请刷新");
        } catch (DuplicateKeyException duplicate) {
            check(false, "编码重复或库位已被占用");
        }
    }

    /** 仅取本托盘当前关系 -> 锁定后校验来源。 */
    private PalletLineEntity line(PalletEntity owner, Long id) {
        var line = lines.selectOne(Wrappers.lambdaQuery(PalletLineEntity.class)
                .eq(PalletLineEntity::getPalletId, owner.getId()).eq(PalletLineEntity::getId, id).last("FOR UPDATE"));
        require(line != null);
        verifyBox(owner, line, true);
        return line;
    }

    /** 锁定主记录 -> 过滤变更 -> 同事务保存主从扩展值。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_PALLET_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改托盘")
    public void update(PalletUpdateDTO input) {
        log.info("托盘档案 - 修改, id: {}", input.getId());
        var old = find(input.getId(), input.getVersion(), true);
        var row = fields.merge(BeanUtil.copy(old, PalletUpdateDTO.class), input);
        String code = fields.submitted(input, "code") ? editedCode(row.getCode()) : old.getCode();
        boolean codeChanged = !code.equals(old.getCode());
        boolean move = !Objects.equals(old.getWarehouseId(), row.getWarehouseId());
        // 原仓位未变时允许独立修改非仓位资料，不额外要求装箱权限。
        if (move || !Objects.equals(old.getLocationId(), row.getLocationId())) verifyMove(old, row);
        boolean changed = design.save(RESOURCE, old.getId(), input.getExtensions(), false);
        if (input.getLineChanges() != null && !input.getLineChanges().isEmpty()) {
            require(canReadLines());
            fields.requireEdit(RESOURCE, LINES);
            var keys = List.copyOf(input.getLineChanges().keySet());
            var patches = keys.stream().map(id -> {
                line(old, id);
                var patch = new PalletVO.Line();
                patch.setId(id);
                patch.setRowExtensions(input.getLineChanges().get(id));
                return patch;
            }).toList();
            changed |= design.saveRowChanges(RESOURCE, old.getId(), LINES, patches, keys, keys, Set.of());
        }
        String remark = StringUtils.stripToNull(row.getRemark());
        var changes = Wrappers.lambdaUpdate(PalletEntity.class)
                .set(codeChanged, PalletEntity::getCode, code)
                .set(codeChanged, PalletEntity::getAutoCode, false)
                .set(!row.getName().strip().equals(old.getName()), PalletEntity::getName, row.getName().strip())
                .set(move, PalletEntity::getWarehouseId, row.getWarehouseId())
                .set(!Objects.equals(old.getLocationId(), row.getLocationId()), PalletEntity::getLocationId, row.getLocationId())
                .set(!Objects.equals(old.getRemark(), remark), PalletEntity::getRemark, remark);
        if (changed || StringUtils.isNotBlank(changes.getSqlSet())) persist(old, changes);
    }

    /** 校验空盘 -> 按版本删除并释放库位。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_PALLET_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除托盘")
    public void delete(PalletUpdateDTO.Key input) {
        log.info("托盘档案 - 删除, id: {}", input.getId());
        require(input.getBoxCode() == null && input.getLineId() == null && input.getRowExtensions() == null);
        var row = find(input.getId(), input.getVersion(), true);
        check(row.getBoxCount() == 0 && !lines.exists(Wrappers.lambdaQuery(PalletLineEntity.class)
                .eq(PalletLineEntity::getPalletId, row.getId())), "托盘尚有箱贴，不能删除");
        persist(row, Wrappers.lambdaUpdate(PalletEntity.class).eq(PalletEntity::getBoxCount, 0).set(PalletEntity::getDeleted, true));
    }

    /** 读取同仓封箱 -> 唯一占用箱贴 -> 保存动态列并推进汇总。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_PALLET_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "装盘")
    public void load(PalletUpdateDTO.Key input) {
        log.info("托盘档案 - 装盘, id: {}", input.getId());
        require(canReadLines() && fields.canView("basicPalletLine", "boxCode"));
        fields.requireEdit(RESOURCE, LINES);
        fields.requireEdit("basicPalletLineCreate", "boxCode");
        check(input.getLineId() == null && StringUtils.isNotBlank(input.getBoxCode()), "请扫描箱码");
        var owner = find(input.getId(), input.getVersion(), true);
        check(owner.getWarehouseId() != null, "装盘前请先绑定仓库");
        position(owner.getWarehouseId(), owner.getLocationId());
        RequestUtil.requireOpenRoute("GET /openapi/stock/packing/{id}");
        var box = packing.loadForPallet(input.getBoxCode().strip(), owner.getWarehouseId(), true);
        check(box.quantity != null && box.quantity > 0, "请核对箱贴件数");
        var line = new PalletLineEntity();
        line.setPalletId(owner.getId());
        line.setBoxId(box.id);
        line.setBoxCode(box.boxCode);
        line.setQuantity(box.quantity);
        try {
            check(lines.insert(line) == 1, "装盘失败");
        } catch (DuplicateKeyException duplicate) {
            check(false, "此箱已装盘");
        }
        design.saveRowChanges(RESOURCE, owner.getId(), LINES, List.of(input),
                Collections.singletonList(null), List.of(line.getId()), Set.of());
        totals(owner, 1, box.quantity);
    }

    /** 复核箱贴所属 -> 移除关系与动态值 -> 反向扣减在盘数量。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_PALLET_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "卸盘")
    public void unload(PalletUpdateDTO.Key input) {
        log.info("托盘档案 - 卸盘, id: {}", input.getId());
        require(canReadLines() && fields.canView("basicPalletLine", "boxCode"));
        fields.requireEdit(RESOURCE, LINES);
        require(input.getLineId() != null && input.getBoxCode() == null && input.getRowExtensions() == null);
        var owner = find(input.getId(), input.getVersion(), true);
        var row = line(owner, input.getLineId());
        check(lines.deleteById(row.getId()) == 1, "装盘关系已变更");
        design.saveRowChanges(RESOURCE, owner.getId(), LINES, List.of(), List.of(), List.of(), Set.of(row.getId()));
        totals(owner, -1, -row.getQuantity());
    }

    /** 以原箱数件数为前置条件 -> 检查加减边界 -> 更新一次版本。 */
    private void totals(PalletEntity owner, int boxes, int quantity) {
        int count = Math.addExact(owner.getBoxCount(), boxes);
        int pieces = Math.addExact(owner.getQuantity(), quantity);
        checkTotals(count, pieces);
        persist(owner, Wrappers.lambdaUpdate(PalletEntity.class)
                .eq(PalletEntity::getBoxCount, owner.getBoxCount()).eq(PalletEntity::getQuantity, owner.getQuantity())
                .set(PalletEntity::getBoxCount, count).set(PalletEntity::getQuantity, pieces));
    }

    /** 编辑时保留手填编码的大小写和前导零，不允许清空后重新发号。 */
    static String editedCode(String input) {
        String code = StringUtils.stripToNull(input);
        check(code != null, "托盘编码不能为空");
        return code;
    }

    /** 核对原仓 -> 非空盘禁止改动归属仓库。 */
    static void checkMove(PalletEntity old, Long destination) {
        check(Objects.equals(old.getWarehouseId(), destination) || old.getBoxCount() == 0, "请先卸盘再换仓");
    }

    /** 核验箱件数量 -> 只有归零的托盘可按空盘保存。 */
    static void checkTotals(int count, int pieces) {
        check(count >= 0 && pieces >= count && (count != 0 || pieces == 0), "托盘数量不一致");
    }

    /** 仅公开托盘对应的主档服务 -> 由公共层校验来源与查询权。 */
    @Override
    public Set<PageModule> referenceModules() {
        // 映射固定在业务端，不允许通过请求选择实际表名或服务。
        return Set.of(PageModule.basicPallet);
    }

    /**
     * 复核托盘的原档入口 -> 空集合仅检查权限，非空集合按本批条件过滤 -> 只输出可见主键。
     *
     * @param module 公共层已核验查询权的来源
     * @param ids 已去重、限量的本地档案主键
     * @return 原档范围与本批主键的交集
     * @throws BusinessException 来源不匹配或缺少必要授权时拒绝
     */
    @Override
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        // 日志只保留请求规模，禁止记录具体档案和来源值。
        log.info("托盘 - 复核引用范围, size: {}", ids.size());
        // 另有仓库可见性条件，其他基础档案不得混用此范围。
        require(module == PageModule.basicPallet);
        if (ids.isEmpty()) return List.of();
        // 只读分支保留未绑仓托盘，对已绑仓行同时收窄可查询仓库和托盘范围。
        var query = Wrappers.lambdaQuery(PalletEntity.class).select(PalletEntity::getId).in(PalletEntity::getId, ids);
        // 复用托盘列表的真实访问范围，不联查箱单或托盘行。
        return pallets.selectList(scoped(query, false)).stream().map(PalletEntity::getId).toList();
    }
}

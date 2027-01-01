package com.diluxue.diplus.boot.module.business.finance.importbill.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.trade.dao.BasicTradeDao;
import com.diluxue.diplus.boot.module.business.basic.trade.service.BasicTradeService;
import com.diluxue.diplus.boot.module.business.finance.importbill.dao.ImportBillDao;
import com.diluxue.diplus.boot.module.business.finance.importbill.domain.dto.ImportBillQueryDTO;
import com.diluxue.diplus.boot.module.business.finance.importbill.domain.dto.ImportBillUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.importbill.domain.entity.ImportBillEntity;
import com.diluxue.diplus.boot.module.business.finance.importbill.domain.vo.ImportBillVO;
import com.diluxue.diplus.boot.module.business.finance.tradefee.dao.TradeFeeDao;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.dto.TradeFeeUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.entity.TradeFeeEntity;
import com.diluxue.diplus.boot.module.business.finance.tradefee.service.TradeFeeService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;

import static com.diluxue.diplus.boot.module.business.supply.service.SupplyKind.Inbound;

/**
 * 已过账采购入库作为进口批次，单独保存报关与装箱资料。转出费用仍由进出口费用业务建档。
 * @author DiPlus
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ImportBillService implements PageRecords.ReferenceSource {
    /** 页面、明细与装箱均分阶段授权。 */
    static final String R = "financeImportBill", LINE = R + "Line", PACK = R + "Packing";
    /** 目标模块只在转出或关联展示时使用。 */
    private static final String TARGET = "financeTradeFee";
    /** 只允许已登记的单头信息作为修改项。 */
    private static final Set<String> HEAD = Set.of("billDate", "voyage", "departurePortId", "arrivalPortId",
            "etd", "eta", "customsNumber", "declarationDate", "remark");
    /** 整组替换必须覆盖所有可能被覆盖或删除的业务值。 */
    static final List<String> LINE_KEYS = List.of("sourceId", "customsCode", "customsName", "reportUnit",
            "declareQty", "declareCurrency", "declarePrice", "packing");
    /** 装箱维度有独立的查看和写入权。 */
    static final List<String> PACK_KEYS = List.of("containerNo", "blNo", "boxQty", "volume", "grossWeight", "netWeight");
    /** 按创建人和建档部门划分进口单范围。 */
    private static final DataScopeTypeEnum SCOPE = DataScopeTypeEnum.FINANCE_IMPORT_BILL;
    /** 明确限定表头查询字段。 */
    private static final Map<String, SFunction<ImportBillEntity, ?>> HEADERS = Map.of(
            "number", ImportBillEntity::getNumber, "status", ImportBillEntity::getStatus,
            "billDate", ImportBillEntity::getBillDate, "voyage", ImportBillEntity::getVoyage,
            "customsNumber", ImportBillEntity::getCustomsNumber, "declarationDate", ImportBillEntity::getDeclarationDate,
            "remark", ImportBillEntity::getRemark, "updateTime", ImportBillEntity::getUpdateTime);
    private final ImportBillDao dao;
    private final SupplyDao supply;
    private final ObjectProvider<SupplyService> supplies;
    private final BasicTradeDao ports;
    private final ObjectProvider<BasicTradeService> trades;
    private final TradeFeeDao fees;
    private final ObjectProvider<TradeFeeService> feeService;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final PageDesignService design;
    private final FieldAccess fields;
    private final BizNoUtil numbers;
    private final AuditEventPublisher publisher;
    private final DataChangeLogDao logs;

    /** 只允许管理端本人或具有实际授权的代办身份访问。 */
    private boolean granted(String key) {
        var user = RequestUtil.getRequestUser();
        if (user == null || RequestUtil.getOpenAccount() != null) return false;
        if (Boolean.TRUE.equals(user.getAdministratorFlag())) return true;
        var auth = RequestUtil.getUserPermission();
        return auth != null && auth.getPermissionList() != null && auth.getPermissionList().contains(key);
    }

    /** 未命中与越权使用相同提示，不泄露其他部门的记录。 */
    private static void permit(boolean ok) {
        if (!ok) throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对进口单、来源和关联业务授权");
    }

    /** 业务规则不成立时由事务统一回滚。 */
    static void check(boolean ok, String message) {
        if (!ok) throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }

    /** 入口权限与实际按钮缺一不可。 */
    private void require(String action) {
        permit(granted("finance:importbill:query") && granted("finance:importbill:" + action));
    }

    /** 按资源逐个复核依赖字段。 */
    private boolean view(String resource, String... keys) {
        return Arrays.stream(keys).allMatch(k -> fields.canView(resource, k));
    }

    /** 新增填写与修改已有记录使用不同目录，均须有本单查看权。 */
    private boolean writable(String resource, String key, boolean add) {
        return fields.canView(resource, key) && fields.canEdit(add ? resource + "Create" : resource, key);
    }

    /** 只有单头主键可作为扩展字段归属。 */
    @Override
    public Set<PageModule> referenceModules() {
        return Set.of(PageModule.financeImportBill);
    }

    /** 批量核验原单范围，关联人员的附加查看不能扩大引用授权。 */
    @Override
    public Collection<Long> referenceIds(PageModule module, List<Long> ids) {
        permit(module == PageModule.financeImportBill);
        require("query");
        if (ids.isEmpty()) return List.of();
        log.info("进口单 - 复核引用范围, size: {}", ids.size());
        var query = Wrappers.lambdaQuery(ImportBillEntity.class)
                .select(ImportBillEntity::getId).in(ImportBillEntity::getId, ids);
        return dao.selectList(scopes.query(query, SCOPE, ImportBillEntity::getDepartmentId))
                .stream().map(ImportBillEntity::getId).toList();
    }

    /** 新建记录固定使用当前有建档资格的部门。 */
    private Long department() {
        var id = RequestUtil.getRequestUser().getDepartmentId();
        var scope = resolver.resolve(SCOPE);
        permit(id != null && switch (scope.kind()) {
            case ALL, SELF, SELF_OR_DEPARTMENTS -> true;
            case DEPARTMENTS -> scope.departmentIds().contains(id);
            default -> false;
        });
        return id;
    }

    /** 读详情可按附加范围，写入按普通范围持锁并复核版本。 */
    private ImportBillEntity read(Long id, boolean lock) {
        var q = Wrappers.lambdaQuery(ImportBillEntity.class).eq(ImportBillEntity::getId, id);
        if (lock) scopes.query(q, SCOPE, ImportBillEntity::getDepartmentId).last("FOR UPDATE");
        else scopes.read(q, SCOPE, ImportBillEntity::getDepartmentId);
        var row = dao.selectOne(q);
        permit(row != null);
        return row;
    }

    /** 按已授权的表头、扩展与数据范围筛选，再计算总数和页码。 */
    public PageResult<ImportBillVO> page(ImportBillQueryDTO query) {
        require("query");
        permit((StringUtils.isBlank(query.getNumber()) || view(R, "number"))
                && (StringUtils.isBlank(query.getVoyage()) || view(R, "voyage"))
                && (StringUtils.isBlank(query.getStatus()) || view(R, "status")));
        if (query.getHeaderFilters() != null) query.getHeaderFilters().forEach(item -> permit(view(R, item.getField())));
        if (query.getHeaderSort() != null) permit(view(R, query.getHeaderSort().getField()));
        var q = Wrappers.lambdaQuery(ImportBillEntity.class)
                .select(info -> !"lines".equals(info.getProperty()))
                .like(StringUtils.isNotBlank(query.getNumber()), ImportBillEntity::getNumber, query.getNumber())
                .like(StringUtils.isNotBlank(query.getVoyage()), ImportBillEntity::getVoyage, query.getVoyage())
                .eq(StringUtils.isNotBlank(query.getStatus()), ImportBillEntity::getStatus, query.getStatus());
        PageUtil.applyHeaders(query, q, HEADERS);
        design.restrict(q, R, query.getExtensionFilter());
        scopes.read(q, SCOPE, ImportBillEntity::getDepartmentId);
        q.orderByDesc(ImportBillEntity::getCreateTime, ImportBillEntity::getId);
        var result = dao.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), q);
        return PageUtil.convert2PageResult(result, project(result.getRecords()));
    }

    /** 港口按档案原权取名。档案不可见时标识及名称都留空。 */
    private boolean canTrade() {
        return granted("basic:trade:query") && view("basicTrade", "tradeKind", "name", "price", "unit");
    }

    /** 主单按授权逐项投影，不复制声明行、人员、部门或原始扩展。 */
    private List<ImportBillVO> project(List<ImportBillEntity> rows) {
        var portIds = new HashSet<Long>();
        if (canTrade()) {
            for (var row : rows) {
                if (view(R, "departurePortId")) portIds.add(row.departurePortId);
                if (view(R, "arrivalPortId")) portIds.add(row.arrivalPortId);
            }
        }
        var names = new HashMap<Long, String>();
        if (!portIds.isEmpty()) ports.selectByIds(portIds).forEach(port -> {
            if ("港口".equals(port.getTradeKind())) names.put(port.getId(), port.getName());
        });
        var result = new ArrayList<ImportBillVO>();
        for (var d : rows) {
            var v = new ImportBillVO();
            v.id = d.id;
            v.version = d.version;
            if (view(R, "number")) v.number = d.number;
            if (view(R, "status")) v.status = d.status;
            if (view(R, "billDate")) v.billDate = d.billDate;
            if (view(R, "voyage")) v.voyage = d.voyage;
            if (view(R, "etd")) v.etd = d.etd;
            if (view(R, "eta")) v.eta = d.eta;
            if (view(R, "customsNumber")) v.customsNumber = d.customsNumber;
            if (view(R, "declarationDate")) v.declarationDate = d.declarationDate;
            if (view(R, "remark")) v.remark = d.remark;
            if (view(R, "approvedTime")) v.approvedTime = d.approvedTime;
            if (view(R, "createTime")) v.createTime = d.getCreateTime();
            if (view(R, "updateTime")) v.updateTime = d.getUpdateTime();
            if (view(R, "departurePortId") && names.containsKey(d.departurePortId)) {
                v.departurePortId = d.departurePortId;
                v.departurePortName = names.get(d.departurePortId);
            }
            if (view(R, "arrivalPortId") && names.containsKey(d.arrivalPortId)) {
                v.arrivalPortId = d.arrivalPortId;
                v.arrivalPortName = names.get(d.arrivalPortId);
            }
            result.add(v);
        }
        design.fill(R, result);
        return result;
    }

    /** 选择、详情和办理共用原单、库存与批次的字段授权。 */
    private boolean canSource() {
        return granted("finance:importbill:source") && granted(Inbound.permission + "query")
                && view(R, "lines") && view(LINE, "sourceId", "sourceNumber", "sourceQty", "sourceBatch")
                && view(Inbound.resource, "number", "status", "batch", "quantity")
                && supplies.getObject().canReadLots();
    }

    /** 按原入库单权限锁定全部请求的批次，或按已授权的单号及批次检索一页候选。 */
    private List<SupplyRecord> lots(Collection<Long> ids, String keyword, int page, boolean writing) {
        if (ids != null && ids.isEmpty()) return List.of();
        var q = Wrappers.lambdaQuery(SupplyRecord.class).eq(SupplyRecord::getKind, Inbound.name())
                .eq(SupplyRecord::getStatus, "POSTED").in(ids != null, SupplyRecord::getId, ids)
                .and(StringUtils.isNotBlank(keyword), s -> s.like(SupplyRecord::getNumber, keyword)
                        .or().like(SupplyRecord::getBatch, keyword))
                .orderByDesc(SupplyRecord::getId);
        scopes.query(q, Inbound.scope, SupplyRecord::getDepartmentId);
        if (writing) q.last("FOR UPDATE");
        var rows = ids == null ? supply.selectPage(new Page<>(page, 60, false), q).getRecords() : supply.selectList(q);
        var allowed = supplies.getObject().postedInboundIds(rows, writing);
        return rows.stream().filter(r -> allowed.contains(r.id) && r.quantity != null && r.quantity.signum() > 0
                && r.version != null).toList();
    }

    /** 按原单顺序提供本页未被认领的有效批次，选单后仍需按版本锁后复核。 */
    public List<ImportBillVO.Source> sources(String keyword, int page) {
        require("source");
        permit(canSource());
        check(page > 0 && page <= 10000, "来源页码无效");
        var rows = lots(null, StringUtils.trimToNull(keyword), page, false);
        if (rows.isEmpty()) return List.of();
        var taken = new HashSet<>(dao.taken(rows.stream().map(SupplyRecord::getId).toList(), null));
        return rows.stream().filter(row -> !taken.contains(row.id))
                .map(row -> new ImportBillVO.Source(row.id.toString(), row.version, row.number, row.batch, row.quantity)).toList();
    }

    /** 取详情时所有原单均须有权，防止不完整的显示行被提交为整单替换。 */
    public ImportBillVO detail(Long id) {
        require("query");
        var d = read(id, false);
        var result = project(List.of(d)).getFirst();
        if (canSource() && d.lines != null && !d.lines.isEmpty()) {
            var originals = lots(ids(d), null, 1, false).stream().collect(Collectors.toMap(SupplyRecord::getId, row -> row));
            if (originals.size() == d.lines.size() && d.lines.stream().allMatch(line -> matches(line, originals.get(line.sourceId())))) {
                result.lines = d.lines.stream().map(line -> line(line, originals.get(line.sourceId()))).toList();
            }
        }
        if (view(R, "fees") && granted("finance:tradefee:query") && view(TARGET, "number", "kind", "status")) {
            result.fees = linkedFees(d.id);
        }
        return result;
    }

    /** 关联费用按目标部门与创建人范围独立过滤，禁止通过关联关系读取金额或收款资料。 */
    private List<ImportBillVO.Fee> linkedFees(Long id) {
        var ids = dao.feeIds(id);
        if (ids.isEmpty()) return List.of();
        var q = Wrappers.lambdaQuery(TradeFeeEntity.class)
                .select(TradeFeeEntity::getId, TradeFeeEntity::getNumber, TradeFeeEntity::getStatus)
                .eq(TradeFeeEntity::getKind, "进口费用").in(TradeFeeEntity::getId, ids)
                .orderByDesc(TradeFeeEntity::getId);
        scopes.query(q, DataScopeTypeEnum.FINANCE_TRADE_FEE, TradeFeeEntity::getDepartmentId);
        return fees.selectList(q).stream().map(row -> new ImportBillVO.Fee(row.id.toString(), row.number, row.status)).toList();
    }

    /** 显示时只从当前有权原单取批次及数量，申报金额同时受数量、单价和币种查看权约束。 */
    private ImportBillVO.Line line(ImportBillEntity.Line row, SupplyRecord source) {
        var v = new ImportBillVO.Line();
        v.sourceId = source.id;
        v.sourceNumber = source.number;
        v.sourceBatch = source.batch;
        v.sourceVersion = source.version;
        v.sourceQty = source.quantity;
        if (view(LINE, "customsCode")) v.customsCode = row.customsCode();
        if (view(LINE, "customsName")) v.customsName = row.customsName();
        if (view(LINE, "reportUnit")) v.reportUnit = row.reportUnit();
        if (view(LINE, "declareQty")) v.declareQty = row.declareQty();
        if (view(LINE, "declareCurrency")) v.declareCurrency = row.declareCurrency();
        if (view(LINE, "declarePrice")) v.declarePrice = row.declarePrice();
        if (view(LINE, "declareAmount", "declareQty", "declarePrice", "declareCurrency")) {
            v.declareAmount = row.declareQty().multiply(row.declarePrice()).setScale(2, RoundingMode.HALF_UP);
        }
        if (view(LINE, "packing") && PACK_KEYS.stream().anyMatch(k -> view(PACK, k))) {
            v.packing = row.packing().stream().map(this::pack).toList();
        }
        return v;
    }

    /** 装箱按各自字段查看权投影。 */
    private ImportBillVO.Packing pack(ImportBillEntity.Packing row) {
        var v = new ImportBillVO.Packing();
        if (view(PACK, "containerNo")) v.containerNo = row.containerNo();
        if (view(PACK, "blNo")) v.blNo = row.blNo();
        if (view(PACK, "boxQty")) v.boxQty = row.boxQty();
        if (view(PACK, "volume")) v.volume = row.volume();
        if (view(PACK, "grossWeight")) v.grossWeight = row.grossWeight();
        if (view(PACK, "netWeight")) v.netWeight = row.netWeight();
        return v;
    }

    /** 解析日期时禁止将无效日期自动折算到其他月份或存入数据库范围外的年份。 */
    private static LocalDate date(String value) {
        if (value == null) return null;
        try {
            var parsed = LocalDate.parse(value);
            check(parsed.getYear() >= 1000 && parsed.getYear() <= 9999, "进口单日期超出范围");
            return parsed;
        } catch (DateTimeParseException invalid) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "进口单日期无效");
        }
    }

    /** 港口来自有权档案，拒绝浮点值、负数和超范围标识。 */
    private static Long port(String value) {
        check(value != null && value.matches("[1-9][0-9]{0,18}")
                && new BigDecimal(value).compareTo(BigDecimal.valueOf(Long.MAX_VALUE)) <= 0, "港口标识无效");
        return Long.valueOf(value);
    }

    /** 只更新客户端明确提交且可编辑的字段，未提交值来自锁后快照。 */
    void patch(ImportBillEntity d, Map<String, String> values, boolean add) {
        for (var item : values.entrySet()) {
            String key = item.getKey();
            permit(HEAD.contains(key) && writable(R, key, add));
            var value = StringUtils.trimToNull(item.getValue());
            check(value == null || value.length() <= ("remark".equals(key) ? 500 : 100), "进口单字段超长");
            switch (key) {
                case "billDate" -> d.billDate = date(value);
                case "voyage" -> d.voyage = value;
                case "departurePortId" -> d.departurePortId = port(value);
                case "arrivalPortId" -> d.arrivalPortId = port(value);
                case "etd" -> d.etd = date(value);
                case "eta" -> d.eta = date(value);
                case "customsNumber" -> d.customsNumber = value;
                case "declarationDate" -> d.declarationDate = date(value);
                case "remark" -> d.remark = value;
                default -> permit(false);
            }
        }
        check(d.billDate != null && StringUtils.isNotBlank(d.voyage), "请填写填单日期及船名航次或航班");
        check(d.departurePortId != null && d.arrivalPortId != null && !d.departurePortId.equals(d.arrivalPortId),
                "请选取两个不同的起运港和到达港");
        check(d.etd == null || d.eta == null || !d.eta.isBefore(d.etd), "预计抵港不可早于预计离港");
    }

    /** 以稳定顺序复核两港，跨表写入前不可停用或改为其他业务类型。 */
    private void ports(ImportBillEntity d) {
        permit(canTrade() && view(R, "departurePortId", "arrivalPortId"));
        for (Long id : List.of(d.departurePortId, d.arrivalPortId).stream().sorted().toList()) {
            trades.getObject().reference(id, "港口");
        }
    }

    /** 完整替换时连同将被移除的行一起检查写权，禁止通过删行清空隐藏值。 */
    void requireLines(boolean add) {
        permit(writable(R, "lines", add) && LINE_KEYS.stream().allMatch(k -> writable(LINE, k, add))
                && PACK_KEYS.stream().allMatch(k -> writable(PACK, k, add)));
    }

    /** 只接收互异的真实入库来源。 */
    static List<Long> ids(ImportBillEntity bill) {
        check(bill.lines != null && !bill.lines.isEmpty() && bill.lines.size() <= 50, "请选取一至五十个采购入库批次");
        var result = bill.lines.stream().map(ImportBillEntity.Line::sourceId).distinct().sorted().toList();
        check(result.size() == bill.lines.size(), "同一入库批次不能重复报关");
        return result;
    }

    /** 原单允许出现不影响本批次数量与标识的版本递增，禁止版本倒退。 */
    static boolean matches(ImportBillEntity.Line line, SupplyRecord source) {
        return source != null && source.version != null && source.version >= line.sourceVersion()
                && Objects.equals(source.batch, line.sourceBatch()) && source.quantity != null
                && line.sourceQty().compareTo(source.quantity) == 0;
    }

    /** 校验历史批次与活动占用无缺失，再确认所有新旧原单在本次操作者的实际仓库范围。 */
    private Map<Long, SupplyRecord> lockSources(ImportBillEntity old, List<ImportBillUpdateDTO.Line> submitted, boolean reversing) {
        permit(canSource());
        var all = new TreeSet<Long>();
        if (old != null) all.addAll(ids(old));
        if (submitted != null) {
            var requested = submitted.stream().map(ImportBillUpdateDTO.Line::sourceId).collect(Collectors.toSet());
            check(!requested.isEmpty() && submitted.size() <= 50 && requested.size() == submitted.size(),
                    "请选择一至五十个不同的采购入库批次");
            all.addAll(requested);
        }
        check(!all.isEmpty(), "请选择采购入库批次");
        var rows = lots(all, null, 1, true).stream().collect(Collectors.toMap(SupplyRecord::getId, row -> row));
        permit(rows.size() == all.size());
        if (old != null) {
            for (var line : old.lines) {
                var source = rows.get(line.sourceId());
                check(matches(line, source) && (reversing || submitted != null || source.version.equals(line.sourceVersion())),
                        "入库来源已变化，请复核并重新保存明细");
            }
            check(ids(old).equals(dao.claims(old.id)), "进口单批次占用不完整，请核对原记录");
        }
        if (submitted != null) {
            check(dao.taken(List.copyOf(all), old == null ? null : old.id).isEmpty(), "入库批次已关联其他进口单，请重新选择");
        }
        return rows;
    }

    /** 以锁后的真实批次生成报关快照，不接受客户端传入的原单展示值或计算金额。 */
    static ImportBillEntity.Line freeze(ImportBillUpdateDTO.Line row, SupplyRecord source) {
        check(source != null && row.sourceId().equals(source.id) && row.sourceVersion().equals(source.version),
                "入库批次已变化，请刷新重选");
        var boxes = new HashSet<String>();
        var packing = new ArrayList<ImportBillEntity.Packing>();
        for (var box : row.packing()) {
            var code = StringUtils.trimToNull(box.containerNo());
            check(code != null && boxes.add(code.toUpperCase(Locale.ROOT)), "同一批次的集装箱号不能重复");
            check(box.netWeight() == null || box.grossWeight() == null || box.netWeight().compareTo(box.grossWeight()) <= 0,
                    "净重不能超过毛重");
            packing.add(new ImportBillEntity.Packing(code, StringUtils.trimToNull(box.blNo()), box.boxQty(),
                    box.volume(), box.grossWeight(), box.netWeight()));
        }
        return new ImportBillEntity.Line(source.id, source.version, source.batch, source.quantity, row.customsCode().trim(),
                row.customsName().trim(), row.reportUnit().trim(), row.declareQty(), row.declareCurrency(), row.declarePrice(),
                List.copyOf(packing));
    }

    /** 会话、范围、状态及版本同时满足才允许更新。 */
    private void persist(ImportBillEntity d, String before) {
        RequestUtil.verifyCurrentSession();
        if (before == null) {
            check(dao.insert(d) == 1, "进口单创建失败");
            return;
        }
        var q = Wrappers.lambdaUpdate(ImportBillEntity.class)
                .eq(ImportBillEntity::getId, d.id).eq(ImportBillEntity::getStatus, before);
        check(dao.update(d, scopes.update(q, SCOPE, ImportBillEntity::getDepartmentId)) == 1, "单据已变化，请刷新后重试");
    }

    /** 只在同一事务内替换或释放本单的精确占用，冲突须整单回滚。 */
    void syncClaims(ImportBillEntity d, ImportBillEntity old) {
        if (old != null) check(dao.release(d.id) == ids(old).size(), "原入库占用已变化");
        if ("已作废".equals(d.status)) return;
        var keys = ids(d);
        try {
            check(dao.reserve(d.id, keys) == keys.size(), "未能完整关联采购入库批次");
        } catch (DuplicateKeyException duplicate) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "入库批次已关联其他进口单，请重新选择");
        }
    }

    /** 新增或修改草稿。先校验实权与占用，再生成单号、保存动态字段并登记提交后审计。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String save(ImportBillUpdateDTO input, boolean add) {
        require(add ? "add" : "update");
        permit(view(R, "status"));
        check(add ? input.getId() == null && input.getVersion() == null && input.getLines() != null
                : input.getId() != null && input.getVersion() != null, "请核对单据、版本与明细");
        check(input.getLines() != null || !input.getValues().isEmpty() ||
                input.getExtensions() != null && !input.getExtensions().isEmpty(), "请提交修改内容");
        var old = add ? null : read(input.getId(), true);
        var d = new ImportBillEntity();
        if (add) {
            d.departmentId = department();
            d.status = "草稿";
            d.version = 0;
            d.deleted = false;
        } else {
            check("草稿".equals(old.status) && input.getVersion().equals(old.version), "仅当前版本的草稿可以编辑");
            BeanUtils.copyProperties(old, d);
        }
        patch(d, input.getValues(), add);
        if (input.getLines() != null) requireLines(add);
        var originals = lockSources(old, input.getLines(), false);
        if (input.getLines() != null) d.lines = input.getLines().stream().map(row -> freeze(row, originals.get(row.sourceId()))).toList();
        ports(d);
        design.validateRequired(R, d, old);
        if (add) d.number = numbers.generateOrderNo(BizOrderTypeEnum.FINANCE_IMPORT_BILL);
        persist(d, add ? null : old.status);
        if (input.getLines() != null) syncClaims(d, old);
        design.save(R, d.id, input.getExtensions(), add);
        audit(d, add ? "新增" : "修改", add ? null : old.status);
        return d.id.toString();
    }

    /** 审核人员须能实际核对申报与装箱信息。 */
    private void reviewAccess(ImportBillEntity d) {
        permit(view(R, "number", "billDate", "voyage", "departurePortId", "arrivalPortId")
                && LINE_KEYS.stream().allMatch(k -> view(LINE, k))
                && view(LINE, "declareAmount"));
        if (d.lines.stream().anyMatch(line -> !line.packing().isEmpty())) {
            permit(PACK_KEYS.stream().allMatch(k -> view(PACK, k)));
        }
        if (d.customsNumber != null) permit(view(R, "customsNumber"));
        if (d.declarationDate != null) permit(view(R, "declarationDate"));
    }

    /** 单一操作入口按固定按钮执行审核、反审或作废，客户端只能传入主键和版本。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String review(ImportBillUpdateDTO.Review input, String action) {
        permit(Set.of("approve", "unapprove", "void").contains(action));
        require(action);
        permit(view(R, "status"));
        var d = read(input.id(), true);
        String before = d.status;
        check(input.version().equals(d.version) && ("unapprove".equals(action) ? "已审核" : "草稿").equals(before),
                "当前状态或版本不允许此操作");
        if ("approve".equals(action)) reviewAccess(d);
        lockSources(d, null, !"approve".equals(action));
        ports(d);
        check(!dao.activeFee(d.id), "请先作废本单转出的全部进口费用");
        String operation;
        switch (action) {
            case "approve" -> {
                d.status = "已审核";
                d.approvedTime = LocalDateTime.now();
                operation = "审核";
            }
            case "unapprove" -> {
                d.status = "草稿";
                d.approvedTime = null;
                operation = "反审";
            }
            case "void" -> {
                d.status = "已作废";
                operation = "作废";
            }
            default -> throw new BusinessException(UserErrorCode.PARAM_ERROR, "进口单操作无效");
        }
        persist(d, before);
        if ("void".equals(action)) syncClaims(d, d);
        audit(d, operation, before);
        return d.id.toString();
    }

    /** 按已有费用建档约束构造转单参数。单批直接建立一笔，多批按每批所有箱的体积合计分摊。 */
    static TradeFeeUpdateDTO chargeInput(ImportBillEntity d, ImportBillUpdateDTO.Charge input) {
        var target = new TradeFeeUpdateDTO();
        target.put("kind", "进口费用");
        target.put("feeId", input.feeId().toString());
        target.put("feeAmount", input.feeAmount().toPlainString());
        target.setExtensions(input.extensions());
        if (ids(d).size() == 1) {
            var line = d.lines.getFirst();
            target.put("sourceId", line.sourceId().toString());
            target.setSourceVersion(line.sourceVersion());
        } else {
            target.put("voyage", d.voyage);
            target.put("departurePortId", d.departurePortId.toString());
            target.put("arrivalPortId", d.arrivalPortId.toString());
            target.setAllocations(d.lines.stream().map(line -> {
                var volume = line.packing().stream().map(ImportBillEntity.Packing::volume)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                check(volume.signum() > 0 && volume.scale() <= 6 && volume.precision() - volume.scale() <= 12,
                        "多批转费用时每批都须有有效的装箱体积，合计整数最多十二位");
                return new TradeFeeUpdateDTO.Allocation(line.sourceId(), line.sourceVersion(), volume);
            }).toList());
        }
        return target;
    }

    /** 每次只能有一组有效费用。目标服务继续复核新增、字段、档案、部门、库存批次和项目占用。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String charge(ImportBillUpdateDTO.Charge input) {
        require("charge");
        permit(view(R, "fees", "status", "number") && granted("finance:tradefee:query")
                && granted("finance:tradefee:add") && granted("finance:tradefee:source")
                && view(TARGET, "number", "status", "kind"));
        var d = read(input.id(), true);
        check("已审核".equals(d.status) && input.version().equals(d.version), "只能转出当前版本的已审核进口单");
        if (d.lines.size() > 1) permit(view(R, "voyage") && view(LINE, "packing") && view(PACK, "volume"));
        lockSources(d, null, false);
        ports(d);
        check(!dao.activeFee(d.id), "本单仍有关联费用，请勿重复转出");
        var body = chargeInput(d, input);
        RequestUtil.verifyCurrentSession();
        var first = feeService.getObject().save(body, true);
        var origins = ids(d);
        check(dao.bindFees(d.id, Long.valueOf(first), origins) == origins.size(), "进口费用关联不完整，请刷新后重试");
        persist(d, d.status);
        audit(d, "转费用", d.status);
        return first;
    }

    /** 费用反查进口单。两边均按普通范围读取，无权、无记录与未关联返回相同结果。 */
    public ImportBillVO.Origin origin(Long feeId) {
        require("query");
        permit(granted("finance:tradefee:query") && view(TARGET, "kind", "number", "status")
                && view(R, "number", "fees"));
        var target = Wrappers.lambdaQuery(TradeFeeEntity.class).select(TradeFeeEntity::getId)
                .eq(TradeFeeEntity::getId, feeId).eq(TradeFeeEntity::getKind, "进口费用");
        if (!fees.exists(scopes.query(target, DataScopeTypeEnum.FINANCE_TRADE_FEE, TradeFeeEntity::getDepartmentId))) return null;
        var id = dao.originId(feeId);
        if (id == null) return null;
        var source = Wrappers.lambdaQuery(ImportBillEntity.class).select(ImportBillEntity::getId, ImportBillEntity::getNumber)
                .eq(ImportBillEntity::getId, id);
        var row = dao.selectOne(scopes.query(source, SCOPE, ImportBillEntity::getDepartmentId));
        return row == null ? null : new ImportBillVO.Origin(row.id.toString(), row.number);
    }

    /** 详情与审计权限交集下只返回操作和时间。 */
    public List<ImportBillVO.History> history(Long id) {
        require("history");
        permit(granted("support:dataChangeLog:query") && view(R, "status"));
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.FINANCE_IMPORT_BILL_VALUE);
        query.setTargetDataId(read(id, false).id);
        return logs.queryByTarget(new Page<>(1, 100, false), query).stream()
                .map(item -> new ImportBillVO.History(item.getOccurTime(), item.getOperation())).toList();
    }

    /** 仅在事务提交后下发最小审计摘要，不记录申报、装箱和费用原文。 */
    private void audit(ImportBillEntity d, String action, String previous) {
        var changes = new ArrayList<AuditFieldChange>();
        if (!Objects.equals(previous, d.status)) changes.add(AuditFieldChange.builder().field("status").label("状态")
                .before(previous).after(d.status).build());
        changes.add(AuditFieldChange.builder().field("version").label("版本")
                .before(previous == null ? null : Integer.toString(d.version - 1)).after(d.version.toString()).build());
        String title = action + "进口单";
        var operation = previous == null ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE;
        var event = new DataChangeAuditEventCommand(AuditContextHolder.get(), d.id, DataChangeLogBusinessTypeEnum.FINANCE_IMPORT_BILL_VALUE,
                operation.getValue(), AuditChangeSourceTypeEnum.HUMAN.getValue(), null, title, null, null, null, null, title, changes);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 取消或回滚不写成功事件。 */
            @Override
            public void afterCommit() {
                publisher.publish(event);
            }
        });
    }
}

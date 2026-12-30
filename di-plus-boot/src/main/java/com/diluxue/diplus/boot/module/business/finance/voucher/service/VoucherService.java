package com.diluxue.diplus.boot.module.business.finance.voucher.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.*;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.*;
import com.diluxue.diplus.base.module.support.datachangelog.constant.*;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.cost.share.service.CostShareService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceService;
import com.diluxue.diplus.boot.module.business.finance.voucher.dao.*;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.dto.*;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.entity.*;
import com.diluxue.diplus.boot.module.business.finance.voucher.domain.vo.VoucherVO;
import com.diluxue.diplus.boot.module.business.finance.voucher.service.VoucherKind.State;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import static com.diluxue.diplus.boot.module.business.finance.voucher.service.VoucherKind.*;
import static com.diluxue.diplus.boot.module.business.finance.voucher.service.VoucherKind.State.*;

/** 公司账套、制证模板和记账凭证。所有上传操作仅改变本地模拟状态。 */
@Service
@RequiredArgsConstructor
@Slf4j
public class VoucherService implements PageRecords.ReferenceSource {
    private final VoucherDao documents;
    private final VoucherLineDao lines;
    private final VoucherSourceDao links;
    private final VoucherExternalClaimDao externalClaims;
    private final AutomationService automation;
    private final SupplyDao supply;
    private final FieldAccess fields;
    private final DataScopeResolver resolver;
    private final DataScopeOperations scopes;
    private final BizNoUtil numbers;
    private final PageDesignService design;
    private final DataChangeLogDao logs;
    private final AuditEventPublisher publisher;
    @Autowired
    @Lazy
    private FinanceService finance;
    @Autowired
    @Lazy
    private CostShareService costs;

    /** 公司配置不使用凭证部门范围。 */
    private static final DataScopeTypeEnum SCOPE = DataScopeTypeEnum.FINANCE_VOUCHER;
    /** 独立制造成本单，与往来单分别复核。 */
    private static final String COST = "costshare";
    /** 整行删除、制证审核及批量写入前必须有金额两侧和科目的权限。 */
    private static final List<String> COLUMNS = List.of("subjectId", "debit", "credit", "memo");
    /** 不允许按来源单字段直接查询，防止侧信道获取来源数据。 */
    private static final Map<String,SFunction<VoucherEntity,?>> HEADERS = Map.of(
            "number", VoucherEntity::getNumber, "name", VoucherEntity::getName, "status", VoucherEntity::getStatus,
            "createTime", VoucherEntity::getCreateTime, "updateTime", VoucherEntity::getUpdateTime);

    /**
     * 登记会计主表来源。执行流程：区分共表的三个独立资源 -> 返回固定授权入口。
     * @return 账套、制证模板和记账凭证各自的页面资源
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 凭证明细不能以行号或会计科目键作为单头引用。
        return Set.of(PageModule.financeBook, PageModule.financeTemplate, PageModule.financeVoucher);
    }

    /**
     * 批量核对会计主表。执行流程：核验固定来源及其操作权 -> 空集合直接返回 ->
     * 按真实类别和主键查询，凭证再应用部门和本人范围，账套与模板沿用公司配置范围 -> 返回可见键。
     * @param module 已登记的会计页面资源
     * @param ids 经统一入口校验的本地主键
     * @return 同类别且有权读取的主档键，不返回制证来源、配置内容或分录
     * @throws BusinessException 来源、业务权限或开放应用原单路由不符
     */
    @Override
    public Collection<Long> referenceIds(PageModule module, List<Long> ids) {
        // 只记录查询规模，不输出凭证号、主键或扩展值。
        log.info("会计资料 - 复核引用范围, size: {}", ids.size());
        // 类别来自后端登记的页面枚举，不能只凭主键碰撞命中同表其他业务。
        permit(referenceModules().contains(module));
        var kind = VoucherKind.valueOf(module.kind);
        // 原业务查询和应用详情权限必须与实际类别一致，空集合也检查。
        require(kind, "query");
        RequestUtil.requireOpenRoute("GET /openapi/accounting/" + kind.name() + "/{id}");
        if (ids.isEmpty()) return List.of();
        // 复用列表可见主档的查询条件，逻辑删除由实体映射处理。
        var query = Wrappers.lambdaQuery(VoucherEntity.class).select(VoucherEntity::getId)
                .eq(VoucherEntity::getKind, kind.name()).in(VoucherEntity::getId, ids);
        // 账套与模板和列表一样按公司共享，凭证只走普通记录范围。
        return documents.selectList(kind == voucher ? scopes.query(query, SCOPE, VoucherEntity::getDepartmentId) : query)
                .stream().map(VoucherEntity::getId).toList();
    }

    /** 校验业务前提 -> 失败时仅提示固定规则并回滚。 */
    private static void check(boolean valid, String message) {
        if (!valid) {
            log.error("记账凭证 - 校验失败, 原因: {}", message);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
        }
    }

    /** 检查授权 -> 拒绝时不返回受限单号或金额。 */
    private static void permit(boolean valid) {
        if (!valid) {
            log.error("记账凭证 - 授权不足, 操作人: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对操作、字段、范围及来源权限");
        }
    }

    /** 同时校验当前身份和角色个人合并授权，不缓存上一次请求。 */
    private static boolean granted(String key) {
        var user = RequestUtil.getRequestUser();
        var perms = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag())
                || perms != null && perms.getPermissionList() != null && perms.getPermissionList().contains(key));
    }

    /** 固定入口 -> 同时核对查询及动作权限。 */
    private static void require(VoucherKind k, String op) {
        String prefix = "finance:" + k.name() + ":";
        permit(granted(prefix + "query") && granted(prefix + op));
    }

    /** 明细字段与父组同时可见。 */
    private boolean view(VoucherKind k, String field) {
        return fields.canView(k.resource, field) && (!COLUMNS.contains(field) || k != voucher || fields.canView(k.resource, "lines"));
    }

    /** 创建和编辑分别授权，未授予查看权不能直接写入。 */
    private void write(VoucherKind k, String field, boolean add) {
        permit(view(k, field) && fields.canEdit(k.resource + (add ? "Create" : ""), field));
    }

    /** 只在科目编码、名称、状态同时有权时展示关联。 */
    private boolean canSubject() {
        return granted("supply:subject:query") && List.of("number","name","status").stream()
                .allMatch(key -> fields.canView(SupplyKind.Subject.resource, key));
    }

    /** 按权限读已审核科目 -> 按需返回上级，打印另需独立授权。 */
    public List<VoucherVO.Subject> subjects(boolean printing) {
        permit(canSubject() && (!printing || granted("supply:subject:print")));
        boolean hierarchy = fields.canView(SupplyKind.Subject.resource, "parentId");
        if (printing) permit(hierarchy);
        var rows = supply.selectList(Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getId, SupplyRecord::getName, SupplyRecord::getNumber, SupplyRecord::getSubjectId, SupplyRecord::getVersion)
                .eq(SupplyRecord::getKind, SupplyKind.Subject.name()).eq(SupplyRecord::getStatus, APPROVED.name())
                .orderByAsc(SupplyRecord::getNumber, SupplyRecord::getId));
        var visible = rows.stream().map(SupplyRecord::getId).collect(Collectors.toSet());
        return rows.stream().map(r -> new VoucherVO.Subject(r.id.toString(), r.version, r.number, r.name,
                hierarchy && visible.contains(r.subjectId) ? r.subjectId.toString() : null)).toList();
    }

    /** 逐个按主键排序锁定科目 -> 批量复核类别、状态与名称。 */
    private Map<Long,String> subjects(Collection<Long> ids, boolean active) {
        permit(canSubject());
        RequestUtil.requireOpenRoute("GET /openapi/supply/Subject/{id}");
        var ordered = new TreeSet<>(ids);
        if (active) for (Long id : ordered) permit(supply.lock(id) != null);
        var rows = supply.selectList(Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getId, SupplyRecord::getNumber, SupplyRecord::getName)
                .eq(SupplyRecord::getKind, SupplyKind.Subject.name()).in(SupplyRecord::getId, ordered)
                .eq(active, SupplyRecord::getStatus, APPROVED.name()));
        check(rows.size() == ordered.size(), "请核对凭证科目及启用状态");
        return rows.stream().collect(Collectors.toMap(r -> r.id, r -> r.number + " · " + r.name));
    }

    /** 越权与不存在统一拒绝 -> 锁定后按同一类别、常规范围重读。 */
    private VoucherEntity read(VoucherKind k, Long id, boolean lock) {
        require(k, "query");
        permit(id != null);
        if (lock) permit(documents.lock(k.name(), id, k == voucher ? resolver.resolve(SCOPE) : null) != null);
        var query = Wrappers.lambdaQuery(VoucherEntity.class).eq(VoucherEntity::getKind,k.name()).eq(VoucherEntity::getId,id);
        var row = documents.selectOne(k == voucher ? scopes.query(query,SCOPE,VoucherEntity::getDepartmentId) : query);
        permit(row != null);
        return row;
    }

    /**
     * 先限定资源和已授权表头，再合入扩展字段与凭证范围，分页后按权限投影。
     * @param k 公司账套、模板或记账凭证
     * @param input 选择器与列表共用的分页条件
     * @return 当前页和同条件总数
     * @throws BusinessException 无查询权、字段不可用或条件不合法
     */
    public VoucherVO.Listing page(VoucherKind k, VoucherQueryDTO input) {
        // 公司账套和制证模板虽共表，仍查各自的查询权和记录类型。
        require(k, "query");
        var q = Wrappers.lambdaQuery(VoucherEntity.class).eq(VoucherEntity::getKind,k.name());
        // 名称是配置自身的字段，凭证绝不能借此检索其关联配置。
        PageUtil.validateHeaders(input);
        if (input.getHeaderSort() != null) permitHeader(k, input.getHeaderSort().getField());
        if (input.getHeaderFilters() != null) input.getHeaderFilters().forEach(f -> permitHeader(k, f.getField()));
        // 快速编号与各列表头取交集，保留旧接口的字面包含匹配。
        PageUtil.applyHeaders(input,q,HEADERS);
        if (input.getKeyword() != null && !input.getKeyword().isBlank()) {
            permit(view(k,"number"));
            q.like(VoucherEntity::getNumber,input.getKeyword().strip().replace("\\","\\\\").replace("%","\\%").replace("_","\\_"));
        }
        if (input.getStatus() != null && !input.getStatus().isBlank()) {
            permit(view(k,"status"));
            q.eq(VoucherEntity::getStatus,input.getStatus());
        }
        // 同值使用创建时间和主键稳定排序，避免翻页漏项。
        design.restrict(q,k.resource,input.getExtensionFilter());
        q.orderByDesc(VoucherEntity::getCreateTime,VoucherEntity::getId);
        // 账套、模板沿用公司配置范围，凭证继续按普通部门和本人范围取数。
        var page = documents.selectPage(new Page<>(input.getPageNum(),input.getPageSize()),
                k == voucher ? scopes.query(q,SCOPE,VoucherEntity::getDepartmentId) : q);
        // 只为当前页加载扩展值并逐列投影。
        design.fill(k.resource,page.getRecords());
        return new VoucherVO.Listing(page.getTotal(),page.getRecords().stream().map(d -> project(k,d,false)).toList());
    }

    /**
     * 先排除当前业务不存在的列，再按对应资源复核字段查看权。
     * @param kind 本次查询的业务入口
     * @param field 已通过公共表头白名单的字段
     * @throws BusinessException 业务入口或字段授权不允许查排
     */
    private void permitHeader(VoucherKind kind, String field) {
        // 即使拥有所有字段权限，凭证也没有账套或模板的名称列。
        permit((kind != voucher || !"name".equals(field)) && view(kind, field));
    }

    /** 主单权限 -> 扩展列 -> 来源和分录显示权限。 */
    @Transactional(readOnly=true)
    public VoucherVO detail(VoucherKind k, Long id) {
        var d = read(k,id,false);
        design.fill(k.resource,List.of(d));
        return project(k,d,true);
    }

    /** 仅对有权字段创建输出键。 */
    private void put(Map<String,Object> data, VoucherKind k, String key, Object value) {
        if (value != null && view(k,key)) data.put(key,value instanceof Long ? value.toString() : value);
    }

    /** 列表不展开生成凭证的原单信息，详情重新检查所有来源身份。 */
    private VoucherVO project(VoucherKind k, VoucherEntity d, boolean detail) {
        var out = new LinkedHashMap<String,Object>();
        out.put("id",d.id.toString());
        out.put("version",d.version);
        out.put("extensions",d.extensions);
        put(out,k,"number",d.number);
        put(out,k,"status",d.status);
        put(out,k,"createTime",d.getCreateTime());
        put(out,k,"updateTime",d.getUpdateTime());
        put(out,k,"remark",d.remark);
        if (k != voucher) put(out,k,"name",d.name);
        if (k == book) return new VoucherVO(out);
        if (k == voucher) {
            put(out,k,"externalNo",d.externalNo);
            put(out,k,"attempts",d.attempts);
            put(out,k,"failure",d.failure);
            // 自动生成日期和金额来自原单，不通过列表泄露来源字段。
            if (d.sourceId != null && !detail) return new VoucherVO(out);
            if (d.sourceId != null) {
                permit(view(k,"sourceType") && view(k,"sourceId") && view(k,"templateId"));
                var source = source(d,false);
                RequestUtil.requireOpenRoute("GET /openapi/accounting/template/{id}");
                var config = read(template,d.templateId,false);
                permit(view(template,"name") && view(template,"sourceType"));
                put(out,k,"sourceType",d.sourceType);
                put(out,k,"templateId",d.templateId);
                out.put("templateName",config.name);
                put(out,k,"sourceId",d.sourceId);
                out.put("sourceNumber",source.getFirst());
                out.put("sourceNumbers",source);
                // 合并制证的原单号和真实主键共用已逐项核权的同一序列。旧单、单张和开放应用沿用原输出。
                if (source.size() > 1 && RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN && RequestUtil.getOpenAccount() == null) {
                    out.put("sourceDocumentIds", d.sources.stream().map(item -> item.sourceId.toString()).toList());
                }
            }
            put(out,k,"date",d.date);
            if (view(k,"debit") && view(k,"credit")) put(out,k,"amount",d.amount);
        } else put(out,k,"sourceType",d.sourceType);
        if (!detail) return new VoucherVO(out);
        if (view(k,"bookId") && granted("finance:book:query") && view(book,"name")
                && (d.templateId == null || view(template,"bookId"))) {
            RequestUtil.requireOpenRoute("GET /openapi/accounting/book/{id}");
            var account = read(book,d.bookId,false);
            put(out,k,"bookId",d.bookId);
            out.put("bookName",account.name);
            // 仅供可编辑草稿控制选单。模板锁定与是否能查看来源编号无关。
            if (k == voucher && DRAFT.name().equals(d.status) && view(k,"status")
                    && granted("finance:voucher:update") && fields.canEdit(k.resource,"bookId")) {
                // 仅返回账套绑定状态，不能借此回填未授权的来源编号。
                out.put("bookLocked",bookLocked(d));
            }
        }
        if (k == template && canSubject()) {
            var names = subjects(templateSubjects(d),false);
            if (d.adjustmentId != null && view(k,"adjustmentId")) {
                // 调价科目和名称共用模板授权，缺权不回显原始主键。
                put(out,k,"adjustmentId",d.adjustmentId);
                out.put("adjustmentName",names.get(d.adjustmentId));
            }
            if (view(k,"debitId")) {
                put(out,k,"debitId",d.debitId);
                out.put("debitName",names.get(d.debitId));
            }
            if (view(k,"creditId")) {
                put(out,k,"creditId",d.creditId);
                out.put("creditName",names.get(d.creditId));
            }
        }
        if (k == voucher && view(k,"lines")) {
            var rows = children(d.id);
            design.fillRows(k.resource,d.id,"lines",rows,VoucherLine::getId);
            boolean show = view(k,"subjectId") && canSubject()
                    && (d.templateId == null || view(template,"debitId") && view(template,"creditId"));
            var labels = show ? subjects(rows.stream().map(VoucherLine::getSubjectId).toList(),false) : Map.<Long,String>of();
            out.put("lines",rows.stream().map(r -> {
                var line = new LinkedHashMap<String,Object>();
                line.put("id",r.id.toString());
                line.put("rowExtensions",r.rowExtensions);
                if (show) {
                    put(line,k,"subjectId",r.subjectId);
                    line.put("subjectName",labels.get(r.subjectId));
                }
                put(line,k,"debit",r.debit);
                put(line,k,"credit",r.credit);
                put(line,k,"memo",r.memo);
                return new VoucherVO(line);
            }).toList());
        }
        return new VoucherVO(out);
    }

    /** 仅接受受控父单主键 -> 按保存顺序读取稳定行。 */
    private List<VoucherLine> children(Long id) {
        return lines.selectList(Wrappers.lambdaQuery(VoucherLine.class).eq(VoucherLine::getDocumentId,id)
                .orderByAsc(VoucherLine::getSeq,VoucherLine::getId));
    }

    /** 原单在已持锁的冲销事务中调用 -> 按所有账套检查有效凭证，仅返回是否可释放。 */
    public void requireReleased(Long sourceId) {
        check(sourceId != null && !documents.exists(Wrappers.lambdaQuery(VoucherEntity.class)
                .eq(VoucherEntity::getSourceId,sourceId).ne(VoucherEntity::getStatus,VOID.name()))
                && !links.exists(Wrappers.lambdaQuery(VoucherSourceEntity.class)
                        .eq(VoucherSourceEntity::getSourceId,sourceId).eq(VoucherSourceEntity::getReleased,false)),
                "原单已有有效凭证，请先撤销模拟上传、反审核并作废凭证");
    }

    /** 业务服务独立读取账套、模板和科目，防止同类模板多选时推断归属。 */
    public VoucherEntity statementTemplate() {
        require(template,"query");
        permit(view(template,"status") && view(template,"sourceType"));
        RequestUtil.requireOpenRoute("GET /openapi/accounting/template/{id}");
        var configs = documents.selectList(Wrappers.lambdaQuery(VoucherEntity.class)
                .select(VoucherEntity::getId).eq(VoucherEntity::getKind,template.name())
                .eq(VoucherEntity::getStatus,ENABLED.name()).eq(VoucherEntity::getSourceType,FinanceKind.payablestatement.name()));
        check(configs.size() == 1,"自动制证需要且仅能启用一个应付对账制证模板");
        var config = read(template,configs.getFirst().id,true);
        check(ENABLED.name().equals(config.status) && FinanceKind.payablestatement.name().equals(config.sourceType),
                "应付对账模板已变化，请核对自动制证配置");
        verifyTemplate(config,true);
        return config;
    }

    /** 应付对账审核已锁定原单 -> 复核开关及唯一模板 -> 同一事务仅生成草稿。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public void afterStatementApproval(Long id, Integer version) {
        if (!automation.get(VoucherPolicies.AUTO)) return;
        require(voucher,"generate");
        RequestUtil.requireOpenRoute("POST /openapi/accounting/voucher/generate");
        var config = statementTemplate();
        var input = new VoucherUpdateDTO(null,null,null,null,null,null,null,config.id,config.version,id,version,
                null,null,null,null,null,null,null);
        saveDocument(voucher,"generate",input,true);
    }

    /** 原单锁按主键递增 -> 逐一核权 -> 对比每张原单的金额与日期，旧凭证保留单来源回查。 */
    private List<String> source(VoucherEntity d, boolean lock) {
        // 历史凭证没有独立来源表，以原有表头定位。
        var stored = links.selectList(Wrappers.lambdaQuery(VoucherSourceEntity.class)
                .eq(VoucherSourceEntity::getDocumentId,d.id).orderByAsc(VoucherSourceEntity::getSourceId));
        if (stored.isEmpty()) {
            // 旧版借贷方向已在分录中，表头保留的是绝对值。
            var legacy = new VoucherSourceEntity();
            legacy.sourceId = d.sourceId;
            return List.of(loadSource(d,legacy,lock,false,false));
        }
        // 首单必须与表头一致，避免重复或缺失关联导致绕过上游授权。
        check(d.sourceId.equals(stored.getFirst().sourceId),"凭证与原单关联不一致");
        // 按实际分录组顺序返回所有已通过核验的原单号。
        var numbers = new ArrayList<String>();
        for (var item : stored) {
            // 同账套同类别才能共用一张凭证，作废后仅可回查已释放的关系。
            check(d.bookId.equals(item.bookId) && d.sourceType.equals(item.sourceType)
                    && item.released == VOID.name().equals(d.status),"凭证原单归属或占用状态不一致");
            numbers.add(loadSource(d,item,lock,false,item.originalAmount != null));
        }
        d.sources = stored;
        return numbers;
    }

    /** 选定上游 -> 复核全部依赖 -> 新单记录带方向金额，既有单据流转前复核原值。 */
    private String loadSource(VoucherEntity d, VoucherSourceEntity item, boolean lock, boolean fromApproval, boolean split) {
        // 只使用原服务重新读取的数据，不以客户端内容作为金额或业务日期。
        String number;
        BigDecimal amount;
        LocalDate date;
        Integer version;
        // 仅采用应付调价模板时需要原价；作废后也按生成时的口径鉴权。
        BigDecimal original = null;
        if (COST.equals(d.sourceType)) {
            // 成本分摊单由成本域校验部门、状态、工资及项目。
            var row = costs.voucher(item.sourceId,lock);
            number = row.number();
            amount = row.amount();
            date = row.date();
            version = row.version();
        } else {
            // 往来单按实际类型检查应用授权，调价额需要独立来源可见权限。
            var kind = FinanceKind.valueOf(d.sourceType);
            if (split) permit(view(template,"adjustmentId"));
            RequestUtil.requireOpenRoute("GET /openapi/finance/" + kind.name() + "/{id}");
            var row = finance.voucherSource(kind,item.sourceId,lock,fromApproval,split);
            number = row.number;
            amount = row.baseAmount;
            date = row.date;
            version = row.version;
            if (split) {
                // 按单汇总调价前的原币金额后统一折算，差额用已过账本币减原价，避免逐行舍入误差。
                original = row.lines.stream().map(line -> Objects.requireNonNullElse(line.originalAmount,line.amount))
                        .reduce(BigDecimal.ZERO,BigDecimal::add).multiply(row.exchangeRate).setScale(2,RoundingMode.HALF_UP);
            }
        }
        if (d.id == null) {
            // 模板决定来源类型，所有原单须同日且未变更。
            check(Objects.equals(version,item.sourceVersion) && amount.signum() != 0,"来源版本已变化或金额为零");
            check(d.date == null || d.date.equals(date),"合并制证须选择同一业务日期的原单");
            d.date = date;
            item.amount = amount;
            item.originalAmount = original;
        } else if (lock) {
            // 允许原单在自动制证后过账提版，但日期和两项金额不得变化。
            check(d.date.equals(date) && (item.id == null ? d.amount.compareTo(amount.abs()) == 0
                    : item.amount.compareTo(amount) == 0 && (!split || item.originalAmount.compareTo(original) == 0)),
                    "原单日期或本币金额已变化");
        }
        return number;
    }

    /** 账套共享配置启用后可用；撤回类动作允许已停用档案。 */
    private void verifyBook(VoucherKind k, Long id, boolean active) {
        permit(view(k,"bookId") && view(book,"name") && view(book,"status"));
        RequestUtil.requireOpenRoute("GET /openapi/accounting/book/{id}");
        var account = read(book,id,active);
        check(!active || ENABLED.name().equals(account.status),"请先启用账套");
    }

    /** 取出模板需要复核的全部科目 -> 未指定调价科目时保持两笔分录。 */
    private static List<Long> templateSubjects(VoucherEntity d) {
        return d.adjustmentId == null ? List.of(d.debitId,d.creditId) : List.of(d.debitId,d.creditId,d.adjustmentId);
    }

    /** 模板要求主借贷对 -> 调价差额仅应付对账可设置 -> 锁定账套与科目。 */
    private void verifyTemplate(VoucherEntity d, boolean active) {
        permit(List.of("sourceType","debitId","creditId","name","status").stream().allMatch(key -> view(template,key)));
        check(d.debitId != null && d.creditId != null && !d.debitId.equals(d.creditId),"请选择不同的借贷科目");
        check(COST.equals(d.sourceType) || Arrays.stream(FinanceKind.values()).anyMatch(k -> k.name().equals(d.sourceType)),
                "请选择已支持的来源类型");
        if (d.adjustmentId != null) {
            // 并非所有来源都具备可追溯的调价前本币金额。
            permit(view(template,"adjustmentId"));
            check(FinanceKind.payablestatement.name().equals(d.sourceType)
                    && !d.adjustmentId.equals(d.creditId) && !d.adjustmentId.equals(d.debitId),
                    "仅应付对账模板可另设与借贷双方不同的调价差额科目");
        }
        // 同步复核主科目及调价差额科目的可用性。
        verifyBook(template,d.bookId,active);
        subjects(templateSubjects(d),active);
    }

    /**
     * 检查模板来源 -> 仅模板生成的凭证跟随模板账套，手工和外来草稿允许按权限选择账套。
     * @param document 服务端读取或刚初始化的记录
     * @return 是否受制证模板的账套约束
     */
    private static boolean bookLocked(VoucherEntity document) {
        return document.templateId != null;
    }

    /** 主记录写入前按类型拒绝不相关字段 -> 按提交的可写键合并补丁。 */
    private void patch(VoucherKind k, VoucherEntity d, VoucherUpdateDTO in, boolean add) {
        if (in.name() != null) {
            permit(k != voucher);
            write(k,"name",add);
            d.name = in.name().strip();
        }
        if (in.remark() != null) {
            write(k,"remark",add);
            d.remark = in.remark().strip();
        }
        if (in.bookId() != null) {
            // 复核字段授权后才能读取新账套，未授权时不探测目标。
            permit(k != book);
            write(k,"bookId",add);
            // 模板生成的凭证只允许保留原账套，对接方可回传原值。
            check(!bookLocked(d) || Objects.equals(d.bookId,in.bookId()),"模板生成的凭证不能更换账套");
            d.bookId = in.bookId();
        }
        if (in.date() != null) {
            permit(k == voucher && d.templateId == null);
            write(k,"date",add);
            d.date = in.date();
        }
        if (in.sourceType() != null) {
            permit(k == template);
            write(k,"sourceType",add);
            d.sourceType = in.sourceType();
        }
        if (in.debitId() != null) {
            permit(k == template);
            write(k,"debitId",add);
            d.debitId = in.debitId();
        }
        if (in.creditId() != null) {
            permit(k == template);
            write(k,"creditId",add);
            d.creditId = in.creditId();
        }
        if (in.adjustmentId() != null) {
            // 明确传入 0 代表清除；省略保留旧科目。
            permit(k == template);
            write(k,"adjustmentId",add);
            d.adjustmentId = in.adjustmentId() == 0 ? null : in.adjustmentId();
        }
        if (k != voucher) {
            check(d.name != null && !d.name.isBlank(),"请输入名称");
            check(in.lines() == null,"当前配置不接受凭证分录");
        }
    }

    /** 兼容单来源 -> 拒绝混用、重号和不完整版本 -> 按原单主键确定锁序与分录组顺序。 */
    static List<VoucherUpdateDTO.Source> orderedSources(VoucherUpdateDTO input) {
        if (input.sources() == null) {
            // 原接口要求选单时同时提供期望版本。
            check(input.sourceId() != null && input.sourceVersion() != null,"请选择原单及版本");
            return List.of(new VoucherUpdateDTO.Source(input.sourceId(),input.sourceVersion()));
        }
        // 单选和多选不能混用，重复来源不应被默默忽略。
        check(input.sourceId() == null && input.sourceVersion() == null,"不能同时提交单张来源和原单列表");
        check(input.sources().stream().map(VoucherUpdateDTO.Source::id).distinct().count() == input.sources().size(),
                "原单列表中有重复单据");
        return input.sources().stream().sorted(Comparator.comparing(VoucherUpdateDTO.Source::id)).toList();
    }

    /** 按金额方向生成单边分录 -> 负值交换借贷，零差额不产生空行。 */
    private static void post(List<VoucherUpdateDTO.Line> rows, Long subject, BigDecimal debit) {
        if (debit.signum() != 0) {
            // 金额仅能落在一边；贷方金额在持久化前恢复为正数。
            rows.add(new VoucherUpdateDTO.Line(null,subject,debit.signum() > 0 ? debit : null,
                    debit.signum() < 0 ? debit.negate() : null,null,null));
        }
    }

    /** 逐单计算本币分录 -> 调价模板独立核算原价和差额 -> 保持每个来源借贷自平。 */
    static List<VoucherUpdateDTO.Line> entries(VoucherEntity config, List<VoucherSourceEntity> sources) {
        // 行序与原单顺序一致，不跨单相抵，便于审计负数调整。
        var rows = new ArrayList<VoucherUpdateDTO.Line>();
        for (var item : sources) {
            // 旧模板沿用固定借贷，负数时沿用借方先行的显示顺序。
            if (item.originalAmount == null && item.amount.signum() < 0) {
                post(rows,config.creditId,item.amount.negate());
                post(rows,config.debitId,item.amount);
                continue;
            }
            // 调价前价款 + 本币差额 = 应付金额。差额可为折扣。
            post(rows,config.debitId,Objects.requireNonNullElse(item.originalAmount,item.amount));
            if (item.originalAmount != null) post(rows,config.adjustmentId,item.amount.subtract(item.originalAmount));
            post(rows,config.creditId,item.amount.negate());
        }
        // 写入前给出明确的拆单提示，避免生成过大的动态行集合。
        check(rows.size() <= 200,"合并后超过 200 条分录，请减少本次选择的原单");
        return rows;
    }

    /** 锁定模板及来源 -> 批量核对表头和未释放的合并占用 -> 一次创建全部分录与关联。 */
    private List<VoucherUpdateDTO.Line> generate(VoucherEntity d, VoucherUpdateDTO in, boolean fromApproval) {
        // 传入来源版本，不允许替换任何模板取数。
        check(in.templateId() != null && in.lines() == null && in.date() == null && in.bookId() == null,
                "请选择制证模板和原单，不得指定日期、账套或分录");
        // 原单列表使用原单字段同一套授权。
        var ordered = orderedSources(in);
        for (String key : List.of("templateId","sourceId","bookId","date")) write(voucher,key,true);
        permit(view(voucher,"sourceType") && view(voucher,"amount"));
        // 原审批自动生成与人工操作复用同一模板检查。
        RequestUtil.requireOpenRoute("GET /openapi/accounting/template/{id}");
        var config = read(template,in.templateId(),true);
        check(ENABLED.name().equals(config.status) && config.version.equals(in.templateVersion()),"模板已变化或未启用");
        verifyTemplate(config,true);
        d.bookId = config.bookId;
        d.templateId = config.id;
        d.sourceType = config.sourceType;
        d.sourceId = ordered.getFirst().id();
        d.sourceVersion = ordered.getFirst().version();
        d.sources = new ArrayList<>();
        for (var request : ordered) {
            // 先按来源范围锁单再记录金额，制证与原单冲销共用同一把锁。
            var item = new VoucherSourceEntity();
            item.sourceId = request.id();
            item.sourceVersion = request.version();
            item.bookId = d.bookId;
            item.sourceType = d.sourceType;
            item.released = false;
            item.version = 0;
            loadSource(d,item,true,fromApproval,config.adjustmentId != null);
            d.sources.add(item);
        }
        // 旧凭证可能只有表头。新合并凭证的非首单只存在于关联表，两边都须在发号前检查。
        var sourceIds = ordered.stream().map(VoucherUpdateDTO.Source::id).toList();
        check(!documents.exists(Wrappers.lambdaQuery(VoucherEntity.class)
                .eq(VoucherEntity::getBookId,d.bookId).eq(VoucherEntity::getSourceType,d.sourceType)
                .in(VoucherEntity::getSourceId,sourceIds).ne(VoucherEntity::getStatus,VOID.name()))
                && !links.exists(Wrappers.lambdaQuery(VoucherSourceEntity.class)
                .eq(VoucherSourceEntity::getBookId,d.bookId).eq(VoucherSourceEntity::getSourceType,d.sourceType)
                .in(VoucherSourceEntity::getSourceId,sourceIds).eq(VoucherSourceEntity::getReleased,false)),
                "本账套已有原单制证，请核对");
        return entries(config,d.sources);
    }

    /** 校验每行仅一侧为正 -> 以十进制精确比较总额 -> 返回借方合计。 */
    static BigDecimal balance(List<VoucherLine> rows) {
        check(rows != null && rows.size() >= 2 && rows.size() <= 200,"凭证需包含 2 至 200 条分录");
        BigDecimal debit = BigDecimal.ZERO;
        BigDecimal credit = BigDecimal.ZERO;
        for (var r : rows) {
            check(r.subjectId != null && r.debit != null && r.credit != null && r.debit.signum() >= 0 && r.credit.signum() >= 0
                    && (r.debit.signum() > 0 ^ r.credit.signum() > 0),"每行必须选择科目且仅借方或贷方有正金额");
            debit = debit.add(r.debit);
            credit = credit.add(r.credit);
        }
        check(debit.compareTo(credit) == 0 && debit.precision() - debit.scale() <= 21,"借贷金额不平或超出本币金额范围");
        return debit;
    }

    /** 按主单锁定的旧行合并 -> 检查伪造、重复和删除权限 -> 保留无权列。 */
    private List<VoucherLine> merge(List<VoucherUpdateDTO.Line> input, List<VoucherLine> previous, boolean add, boolean generated) {
        if (input == null) {
            check(!add,"请填写凭证分录");
            return previous;
        }
        write(voucher,"lines",add);
        var old = previous.stream().collect(Collectors.toMap(VoucherLine::getId,r -> r));
        var result = new ArrayList<VoucherLine>();
        for (var line : input) {
            boolean fresh = line.id() == null;
            var r = fresh ? new VoucherLine() : old.remove(line.id());
            check(r != null,"分录重复或不属于当前凭证");
            if (generated && !add) {
                check(!fresh && line.subjectId() == null && line.debit() == null && line.credit() == null
                        && r.seq == result.size()+1,"自动制证的科目、行序和金额不可变更");
            }
            if (fresh) {
                for (String key : List.of("subjectId","debit","credit")) write(voucher,key,add);
                r.debit = BigDecimal.ZERO;
                r.credit = BigDecimal.ZERO;
                r.version = 0;
                r.deleted = false;
            }
            if (line.subjectId() != null) {
                write(voucher,"subjectId",add);
                r.subjectId = line.subjectId();
            }
            if (line.debit() != null) {
                write(voucher,"debit",add);
                r.debit = line.debit();
            }
            if (line.credit() != null) {
                write(voucher,"credit",add);
                r.credit = line.credit();
            }
            if (line.memo() != null) {
                write(voucher,"memo",add);
                r.memo = line.memo().strip();
            }
            r.rowExtensions = line.rowExtensions();
            r.seq = result.size()+1;
            result.add(r);
        }
        if (!old.isEmpty()) {
            check(!generated,"自动生成的分录不能删除");
            COLUMNS.forEach(key -> write(voucher,key,false));
        }
        return result;
    }

    /** 原行限定主单 -> 更新、新增及移除明细 -> 同步行扩展，失败回滚主单。 */
    private void persistLines(VoucherEntity d, List<VoucherLine> rows, List<VoucherLine> previous, boolean add) {
        var original = rows.stream().map(VoucherLine::getId).toList();
        var removed = previous.stream().map(VoucherLine::getId).filter(id -> !original.contains(id)).toList();
        if (!removed.isEmpty()) {
            check(lines.delete(Wrappers.lambdaQuery(VoucherLine.class).eq(VoucherLine::getDocumentId,d.id)
                    .in(VoucherLine::getId,removed)) == removed.size(),"分录移除冲突");
        }
        for (var row : rows) {
            row.documentId = d.id;
            if (row.id == null) check(lines.insert(row) == 1,"保存分录失败");
            else check(lines.update(row,Wrappers.lambdaUpdate(VoucherLine.class).eq(VoucherLine::getId,row.id)
                    .eq(VoucherLine::getDocumentId,d.id)) == 1,"分录版本冲突");
        }
        design.saveRows(voucher.resource,d.id,"lines",rows,original,rows.stream().map(VoucherLine::getId).toList(),add);
    }

    /** 校验建档范围 -> 按类别设定初始状态，不信任请求传入部门、编号和状态。 */
    private VoucherEntity init(VoucherKind k) {
        var d = new VoucherEntity();
        if (k == voucher) {
            d.departmentId = RequestUtil.getRequestUser().getDepartmentId();
            var scope = resolver.resolve(SCOPE);
            permit(d.departmentId != null && switch (scope.kind()) {
                case ALL, SELF, SELF_OR_DEPARTMENTS -> true;
                case DEPARTMENTS -> scope.departmentIds().contains(d.departmentId);
                default -> false;
            });
        }
        d.kind = k.name();
        d.status = (k == voucher ? DRAFT : DISABLED).name();
        d.version = 0;
        d.deleted = false;
        d.attempts = 0;
        return d;
    }

    /** 复核编辑范围和草稿状态 -> 检查所有活动引用，不允许改写仍在使用的配置。 */
    private void editable(VoucherKind k, VoucherEntity d) {
        require(k,"update");
        permit(view(k,"status"));
        check((k == voucher ? DRAFT : DISABLED).name().equals(d.status),"仅草稿凭证或停用配置允许修改");
        if (k == template) {
            check(!documents.exists(Wrappers.lambdaQuery(VoucherEntity.class).eq(VoucherEntity::getTemplateId,d.id)
                    .ne(VoucherEntity::getStatus,VOID.name())),"模板已有有效凭证，请另建模板");
        }
    }

    /** 校验操作独立授权 -> 锁定旧单或取数制证 -> 原子保存单头、动态列、分录与审计。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String save(VoucherKind k, String op, VoucherUpdateDTO in) {
        return saveDocument(k,op,in,false);
    }

    /** 仅内部审核调用可传入自动生成标记，所有入口复用制证权限和版本复核。 */
    private String saveDocument(VoucherKind k, String op, VoucherUpdateDTO in, boolean fromApproval) {
        require(k,op);
        boolean add = !"update".equals(op);
        boolean generated = "generate".equals(op);
        boolean external = "external".equals(op);
        if (generated || external) {
            permit(k == voucher);
            require(k,"add");
            RequestUtil.requireOpenRoute("POST /openapi/accounting/voucher");
        }
        check(add ? in.id() == null && in.version() == null : in.id() != null && in.version() != null,"请核对主键和版本");
        check(generated || in.templateId() == null && in.templateVersion() == null && in.sourceId() == null
                && in.sourceVersion() == null && in.sources() == null,"仅生成凭证允许指定模板和原单");
        check(external ? in.externalNo() != null && !in.externalNo().isBlank() : in.externalNo() == null,"请核对外来凭证号");
        var d = add ? init(k) : read(k,in.id(),true);
        VoucherEntity before = null;
        if (!add) {
            editable(k,d);
            check(in.version().equals(d.version),"记录版本已变化");
            before = new VoucherEntity();
            BeanUtils.copyProperties(d,before);
        }
        // 先核对补丁中的字段修改权，再按固定顺序锁原账套和换入账套。原单仍按改前内容复核。
        patch(k,d,in,add);
        if (!add) verify(k,before,true,d.bookId);
        if (external) {
            write(k,"externalNo",true);
            d.externalNo = in.externalNo().strip();
        }
        var input = generated ? generate(d,in,fromApproval) : in.lines();
        var previous = add || k != voucher ? List.<VoucherLine>of() : children(d.id);
        if (k == template) verifyTemplate(d,true);
        if (k == voucher) {
            check(d.date != null && d.bookId != null,"请选择账套及记账日期");
            // 编辑时已经连同原账套核验，新建或生成时在账套确定后核验。
            if (add) verifyBook(k,d.bookId,true);
            var rows = merge(input,previous,add,d.templateId != null);
            d.amount = balance(rows);
            subjects(rows.stream().map(VoucherLine::getSubjectId).toList(),true);
            d.lines = rows;
        }
        design.validateRequired(k.resource,d,before);
        if (add) {
            // 等待账套、科目或来源锁期间会话可能失效。先复核再申请编号，写入时仍须复核。
            RequestUtil.verifyCurrentSession();
            d.number = numbers.generateOrderNo(k.numbering);
        }
        // 已有凭证在主单版本更新成功后才可追加新账套占用。
        persist(k,d,add ? null : before.status,add ? null : before.bookId);
        design.save(k.resource,d.id,in.extensions(),add);
        if (k == voucher && input != null) persistLines(d,d.lines,previous,add);
        audit(k,d,add ? null : before.status,fromApproval ? "对账审核自动生成" : generated ? "生成" : external ? "导入外来" : add ? "新增" : "修改");
        return d.id.toString();
    }

    /**
     * 会话复核 -> 新增主单或按范围、原状态和版本更新 -> 同事务维护原单和外来号占用。
     * @param k 页面类型
     * @param d 本次确定的主单
     * @param previous 原状态，新建为空
     * @param oldBook 原账套，新建为空
     * @throws BusinessException 版本、归属或唯一键冲突时回滚
     */
    private void persist(VoucherKind k, VoucherEntity d, String previous, Long oldBook) {
        // 写入前确认当前会话仍然有效。
        RequestUtil.verifyCurrentSession();
        try {
            if (previous == null) {
                // 仅新生成的凭证在同一事务插入来源占位。任意原单冲突整张回滚。
                check(documents.insert(d) == 1,"新建记录失败");
                if (d.sources != null) for (var item : d.sources) {
                    item.documentId = d.id;
                    check(links.insert(item) == 1,"原单关联保存失败");
                }
            } else {
                var query = Wrappers.lambdaUpdate(VoucherEntity.class).eq(VoucherEntity::getKind,k.name())
                        .eq(VoucherEntity::getId,d.id).eq(VoucherEntity::getStatus,previous)
                        .set(k == template && d.adjustmentId == null,VoucherEntity::getAdjustmentId,null)
                        .set(d.failure == null,VoucherEntity::getFailure,null);
                check(documents.update(d,k == voucher ? scopes.update(query,SCOPE,VoucherEntity::getDepartmentId) : query) == 1,
                        "记录状态、范围或版本已变化");
                if (VOID.name().equals(d.status) && d.sources != null) {
                    // 每笔释放均校验父单、原占用状态与乐观锁，保留作废凭证的来源关系。
                    for (var item : d.sources) {
                        item.released = true;
                        check(links.update(item,Wrappers.lambdaUpdate(VoucherSourceEntity.class)
                                .eq(VoucherSourceEntity::getDocumentId,d.id).eq(VoucherSourceEntity::getId,item.id)
                                .eq(VoucherSourceEntity::getReleased,false)) == 1,"原单占用状态已变化");
                    }
                }
            }
            // 账套与外来号的历史占用不随普通修改、审核或撤审变化。
            if (k == voucher && d.externalNo != null
                    && (previous == null || !Objects.equals(oldBook,d.bookId) || VOID.name().equals(d.status))) {
                // 同一父单已经锁定，不接受客户端提交的占用标识或原账套。
                maintainExternalClaims(d,oldBook);
            }
        } catch (DuplicateKeyException e) {
            log.error("记账凭证 - 编号或有效来源重复, 入口: {}",k);
            // 仅翻译已确认的两种占用冲突。无外来号查看权时不揭示凭证来源。
            if (k == voucher && d.externalNo != null && duplicateExternalNumber(e)
                    && (previous == null || view(k,"externalNo"))) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR,
                        "本账套的外来凭证号已被占用，请核对原凭证。换账套后，原账套会保留同号占用直至凭证作废。");
            }
            throw new BusinessException(UserErrorCode.PARAM_ERROR,"名称、单号或本账套有效来源重复");
        }
    }

    /**
     * 核对驱动错误末尾的完整约束名，避免把号码文本或其他唯一键误判成外来号重复。
     * @param error 本次事务中的唯一约束异常
     * @return 当前或历史账套的有效外来号已被占用
     */
    static boolean duplicateExternalNumber(DuplicateKeyException error) {
        // 不回显原始号码、内码、表名和索引名。
        String reason = error.getMostSpecificCause().getMessage();
        return reason != null && (reason.endsWith("for key 'finance_voucher.uk_voucher_external'")
                || reason.endsWith("for key 'uk_voucher_external'")
                || reason.endsWith("for key 'finance_voucher_external_claim.uk_voucher_external_owner'")
                || reason.endsWith("for key 'uk_voucher_external_owner'"));
    }

    /**
     * 新建时占用首次账套 -> 换账套时核对旧占用并复用或新建目标占用 -> 作废时逐笔释放全部历史占用。
     * @param d 已在本事务完成受控写入的外来凭证
     * @param oldBook 写入前的账套，首次创建为空
     * @throws BusinessException 占用缺失、错误或释放冲突时回滚主单
     * @throws DuplicateKeyException 其他凭证抢先占用时交由主单持久化入口统一处理
     */
    private void maintainExternalClaims(VoucherEntity d, Long oldBook) {
        if (oldBook != null) {
            // 换账套仅需原账套和目标账套，作废则要释放曾经用过的每一个账套。
            boolean release = VOID.name().equals(d.status);
            // 只使用已核权并锁定的父单主键查找占用。按账套排序使多笔释放的更新顺序稳定。
            var owned = externalClaims.selectList(Wrappers.lambdaQuery(VoucherExternalClaimEntity.class)
                    .select(VoucherExternalClaimEntity::getId,VoucherExternalClaimEntity::getBookId,
                            VoucherExternalClaimEntity::getVersion,VoucherExternalClaimEntity::getExternalNo)
                    .eq(VoucherExternalClaimEntity::getDocumentId,d.id)
                    .eq(VoucherExternalClaimEntity::getReleased,false)
                    .in(!release,VoucherExternalClaimEntity::getBookId,oldBook,d.bookId)
                    .orderByAsc(VoucherExternalClaimEntity::getBookId));
            // 旧账套占用缺失或关联了其他外来号时拒绝换账套和作废，避免静默释放错误记录。
            check(owned.stream().anyMatch(row -> oldBook.equals(row.bookId))
                    && owned.stream().allMatch(row -> d.externalNo.equals(row.externalNo)),"外来凭证占用不一致，请核对原单");
            if (release) {
                for (var row : owned) {
                    // 保留号码和历史归属，释放动作只更新标记、版本及系统审计列。
                    var change = new VoucherExternalClaimEntity();
                    change.version = row.version;
                    change.released = true;
                    // 受父单、原占用状态和行版本共同约束，失败时回滚已完成的释放。
                    check(externalClaims.update(change,Wrappers.lambdaUpdate(VoucherExternalClaimEntity.class)
                            .eq(VoucherExternalClaimEntity::getDocumentId,d.id)
                            .eq(VoucherExternalClaimEntity::getId,row.id)
                            .eq(VoucherExternalClaimEntity::getReleased,false)) == 1,"外来凭证占用状态已变化");
                }
                return;
            }
            // 换回曾使用的账套时复用本单的占用，不与自己冲突。
            if (owned.stream().anyMatch(row -> d.bookId.equals(row.bookId))) return;
        }
        // 只有首次使用此账套才插入，其他主单的并发写入由跨单唯一键拒绝。
        var claim = new VoucherExternalClaimEntity();
        claim.documentId = d.id;
        claim.bookId = d.bookId;
        claim.externalNo = d.externalNo;
        claim.released = false;
        claim.version = 0;
        // 与主表同一事务提交，不允许占用失败后仍保留主单或释放原账套。
        check(externalClaims.insert(claim) == 1,"外来凭证占用保存失败");
    }

    /**
     * 核验模板及来源 -> 按主键顺序复核账套 -> 检查原单金额和科目。
     * @param k 页面类型
     * @param d 未修改的原单
     * @param active 写入前需要活动引用，撤回类操作可以引用已停用配置
     * @param targetBook 通过字段授权的新账套，非编辑场景为空
     * @throws BusinessException 关联记录不可访问、状态失效或金额不平时拒绝
     */
    private void verify(VoucherKind k, VoucherEntity d, boolean active, Long targetBook) {
        if (k == book) return;
        if (k == template) {
            verifyTemplate(d,active);
            return;
        }
        permit(List.of("date","lines","subjectId","debit","credit","amount").stream().allMatch(key -> view(k,key)));
        if (d.templateId != null) {
            permit(view(k,"sourceId") && view(k,"sourceType") && view(k,"templateId"));
            RequestUtil.requireOpenRoute("GET /openapi/accounting/template/{id}");
            var config = read(template,d.templateId,active);
            verifyTemplate(config,active);
            check(!active || ENABLED.name().equals(config.status),"制证模板已停用");
            source(d,active);
        }
        // 两张草稿在不同账套间互换时也遵循相同的加锁顺序，避免循环等待。
        if (targetBook != null && !targetBook.equals(d.bookId)) {
            // 两个账套都要有查询权并且启用，不能通过换账套绕开旧账套限制。
            verifyBook(k,Math.min(d.bookId,targetBook),active);
            verifyBook(k,Math.max(d.bookId,targetBook),active);
        } else {
            // 未更换账套时沿用单账套复核路径。
            verifyBook(k,d.bookId,active);
        }
        var rows = children(d.id);
        check(balance(rows).compareTo(d.amount) == 0,"分录与凭证金额不符");
        subjects(rows.stream().map(VoucherLine::getSubjectId).toList(),active);
    }

    /** 流转白名单 -> 每个动作限定当前状态；模拟失败可以重试或撤回。 */
    static State next(VoucherKind k, String status, String op, boolean failed) {
        var old = State.valueOf(status);
        State target = k != voucher ? switch (op) {
            case "enable" -> old == DISABLED ? ENABLED : null;
            case "disable" -> old == ENABLED ? DISABLED : null;
            default -> null;
        } : switch (op) {
            case "approve","batchApprove" -> old == DRAFT ? APPROVED : null;
            case "unapprove","batchUnapprove" -> old == APPROVED ? DRAFT : null;
            case "void" -> old == DRAFT ? VOID : null;
            case "upload" -> old == APPROVED ? failed ? FAILED : UPLOADED : null;
            case "retry" -> old == FAILED ? failed ? FAILED : UPLOADED : null;
            case "withdraw" -> old == FAILED || old == UPLOADED ? APPROVED : null;
            default -> null;
        };
        check(target != null,"当前状态不允许该操作，请刷新核对");
        return target;
    }

    /** 按主键顺序锁定整个批次 -> 检查独立审核授权 -> 任一失败回滚全部。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public Integer batch(String action, VoucherUpdateDTO.Batch batch) {
        require(voucher,"batchApprove".equals(action) ? "approve" : "unapprove");
        RequestUtil.requireOpenRoute("PUT /openapi/accounting/voucher/" + ("batchApprove".equals(action) ? "approve" : "unapprove"));
        var items = batch.items().stream().sorted(Comparator.comparing(VoucherUpdateDTO.Action::id)).toList();
        check(items.stream().map(VoucherUpdateDTO.Action::id).distinct().count() == items.size(),"批次中有重复凭证");
        for (var item : items) transition(voucher,action,item);
        return items.size();
    }

    /** 锁单核权 -> 验证所有引用 -> 写入模拟结果与审计，不发送外部请求。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String transition(VoucherKind k, String op, VoucherUpdateDTO.Action input) {
        require(k,op);
        permit(view(k,"status"));
        var d = read(k,input.id(),true);
        check(d.version.equals(input.version()),"记录版本已变化");
        String previous = d.status;
        State target = next(k,previous,op,Boolean.TRUE.equals(input.simulateFailure()));
        boolean upload = "upload".equals(op) || "retry".equals(op);
        check(upload || input.simulateFailure() == null,"只有模拟上传或重试允许指定模拟结果");
        verify(k,d,target == ENABLED || "approve".equals(op) || "batchApprove".equals(op) || upload,null);
        if (upload) {
            permit(view(k,"attempts") && view(k,"failure"));
            d.attempts++;
            d.failure = target == FAILED ? "模拟接收方拒绝，可重试" : null;
        } else if ("withdraw".equals(op)) d.failure = null;
        d.status = target.name();
        // 状态流转不改变账套，只有作废会同时释放外来凭证的全部占用。
        persist(k,d,previous,d.bookId);
        String verb = switch (op) {
            case "batchApprove" -> "批量审核";
            case "batchUnapprove" -> "批量反审核";
            case "unapprove" -> "反审核";
            case "withdraw" -> "撤销模拟上传";
            case "retry" -> "重试" + target.getDesc();
            default -> target.getDesc();
        };
        audit(k,d,previous,verb);
        return d.id.toString();
    }

    /** 仅接受已登记的三个资源。 */
    private VoucherKind kind(String resource) {
        return Arrays.stream(VoucherKind.values()).filter(k -> k.resource.equals(resource)).findFirst().orElseThrow();
    }

    /** 主单扩展写入前 -> 复核范围、状态、来源。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public void verifyExtensionUpdate(String resource, Long id) {
        var k = kind(resource);
        var d = read(k,id,true);
        editable(k,d);
        verify(k,d,true,null);
    }

    /** 提版后的扩展写入 -> 沿用主单审计路径。 */
    public void recordExtensionChange(String resource, Long id, Integer version) {
        var k = kind(resource);
        var d = read(k,id,false);
        check(d.version.equals(version),"扩展版本不一致");
        audit(k,d,d.status,"修改动态列");
    }

    /** 明细工作簿独立授权 -> 检查已保存的行和所有来源 -> 只装填授权动态列。 */
    @Transactional(readOnly=true)
    public VoucherEntity workbook(Long id, boolean writing) {
        require(voucher,writing ? "import" : "export");
        var d = read(voucher,id,false);
        if (writing) {
            editable(voucher,d);
            write(voucher,"lines",false);
        }
        verify(voucher,d,false,null);
        d.lines = children(id);
        design.fillRows(voucher.resource,id,"lines",d.lines,VoucherLine::getId);
        return d;
    }

    /** 先校验原单 -> 仅返回最近百条授权操作及时间。 */
    public List<VoucherVO.History> history(VoucherKind k, Long id) {
        permit(granted("support:dataChangeLog:query") && view(k,"status"));
        var d = read(k,id,false);
        if (d.sourceId != null) source(d,false);
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(k.audit.getValue());
        query.setTargetDataId(id);
        return logs.queryByTarget(new Page<>(1,100,false),query).stream()
                .map(r -> new VoucherVO.History(r.getOccurTime(),r.getOperation())).toList();
    }

    /** 冻结状态、版本和操作，不含原始金额与摘要 -> 事务提交后投递变更事件。 */
    private void audit(VoucherKind k, VoucherEntity d, String old, String verb) {
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var changes = new ArrayList<AuditFieldChange>();
        if (!Objects.equals(old,d.status)) changes.add(AuditFieldChange.builder().field("status")
                .label("状态").before(old).after(d.status).build());
        changes.add(AuditFieldChange.builder().field("version").label("版本")
                .before(old == null ? null : Integer.toString(d.version - 1)).after(d.version.toString()).build());
        var action = old == null ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE;
        var event = new DataChangeAuditEventCommand(AuditContextHolder.get(),d.id,k.audit.getValue(),
                action.getValue(),source.getValue(),null,verb+k.title,null,null,null,null,verb+k.title,changes);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 只在事务提交后异步写审计。 */
            @Override public void afterCommit() {
                publisher.publish(event);
            }
        });
        log.info("记账凭证 - {}, 单据: {}",verb,d.id);
    }
}

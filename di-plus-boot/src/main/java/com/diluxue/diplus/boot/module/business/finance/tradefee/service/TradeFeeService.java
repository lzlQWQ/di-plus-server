package com.diluxue.diplus.boot.module.business.finance.tradefee.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.*;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.*;
import com.diluxue.diplus.base.module.support.datachangelog.constant.*;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.entity.BasicCurrencyEntity;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
import com.diluxue.diplus.boot.module.business.basic.trade.service.BasicTradeService;
import com.diluxue.diplus.boot.module.business.basic.trade.dao.BasicTradeDao;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceDocumentDao;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceExcelVO;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceService;
import com.diluxue.diplus.boot.module.business.finance.tradefee.dao.TradeFeeDao;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.dto.TradeFeeQueryDTO;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.dto.TradeFeeUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.entity.TradeFeeEntity;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.entity.TradeFeeEntity.InvoiceItem;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.vo.TradeFeeVO;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.vo.TradeFeeVO.Source;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.quality.workshop.service.WorkshopService;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.service.StockReferences;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.dto.FileUploadDTO;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityFileService;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceExpenseFiles;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceExpenseSources;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.dto.TradeFeeUpdateDTO.Allocation;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.payableexpense;
import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.sale;
import static com.diluxue.diplus.boot.module.business.supply.service.SupplyKind.Inbound;

/**
 * 以已过账货品行和入库批次为来源，进口费用、出口发票和独立申请分别执行审批。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TradeFeeService implements PageRecords.ReferenceSource {
    /** 当前资源，创建授权使用同名 Create 目录。 */
    private static final String R = "financeTradeFee";
    /** 建档和操作范围。 */
    private static final DataScopeTypeEnum SCOPE = DataScopeTypeEnum.valueOf("FINANCE_TRADE_FEE");
    /** 独立单据审核后只生成内部草稿。 */
    private static final AutomationService.Key<Boolean> AUTO = AutomationService.Key.flag("tradeInvoiceExpense",
            "进出口费用", "出口发票审核转异常费用", "出口发票有费用时，审核人须有转费用和目标新增权，仅生成应付异常费用草稿");
    /** 三条路径共享操作历史，名称只使用服务端常量。 */
    private static final Map<String,String> ACTIONS = Map.ofEntries(
            Map.entry("add", "新增"),
            Map.entry("update", "修改"),
            Map.entry("submit", "提交"),
            Map.entry("withdraw", "撤回"),
            Map.entry("approve", "审核"),
            Map.entry("unapprove", "撤审"),
            Map.entry("confirm", "确认申请"),
            Map.entry("unconfirm", "取消确认"),
            Map.entry("reject", "退回"),
            Map.entry("finance", "财审"),
            Map.entry("unfinance", "取消财审"),
            Map.entry("refresh", "刷新申报价"),
            Map.entry("verify", "核价"),
            Map.entry("convert", "转异常费用"),
            Map.entry("void", "作废"));
    /** 支持查询与导出的静态表头。 */
    private static final Map<String,SFunction<TradeFeeEntity,?>> HEADERS = Map.of(
            "number", TradeFeeEntity::getNumber, "kind", TradeFeeEntity::getKind, "status", TradeFeeEntity::getStatus,
            "remark", TradeFeeEntity::getRemark, "createTime", TradeFeeEntity::getCreateTime, "updateTime", TradeFeeEntity::getUpdateTime);
    /** 输入白名单，来源只允许新建时写入。 */
    private static final Set<String> EDIT = Set.of("declarePrice","feeId","feeAmount","voucher","remark");
    /** 可在草稿或退回后重新操作。 */
    private static final Set<String> OPEN = Set.of("草稿","已退回");
    /** 预览不读取附件、占用、内部并发及人员主键，原单和行版本仅用于核对。 */
    private static final Set<String> PRINT_PRIVATE = Set.of("attachmentIds","claimKey","departmentId","createBy",
            "updateBy","deleted","version");
    private final TradeFeeDao dao;
    private final StockDocumentDao stock;
    private final StockLineDao lines;
    private final ObjectProvider<StockService> inventory;
    private final ObjectProvider<StockReferences> references;
    private final ObjectProvider<SupplyService> supplies;
    private final ObjectProvider<WorkshopService> workshops;
    private final SupplyDao supply;
    private final ObjectProvider<BasicTradeService> trades;
    private final BasicTradeDao tradeDao;
    private final ObjectProvider<FinanceService> finance;
    private final FinanceDocumentDao documents;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final BizNoUtil numbers;
    private final ObjectProvider<AutomationService> automation;
    private final AuditEventPublisher publisher;
    private final DataChangeLogDao logs;
    private final FileService files;
    private final SecurityFileService security;
    private final ObjectProvider<FinanceExpenseFiles> expenseFiles;
    private final BasicCurrencyService currencies;
    /** 与通用财务凭据相同的容量限制，文件夹按业务类型隔离。 */
    private static final long FILE_LIMIT = 10L * 1024 * 1024;
    /** 航次和港口只能在创建分摊单据时录入。 */
    private static final Set<String> ROUTE = Set.of("voyage","departurePortId","arrivalPortId");

    /** 独立注册进出口费用开关，避免公司策略与费用单服务相互依赖。 */
    @Component
    public static final class Registration implements AutomationService.Policies {
        @Override
        public List<AutomationService.Key<?>> keys() {
            return List.of(AUTO);
        }
    }

    /** 按身份和实际操作键检查权限 -> 未登录时拒绝。 */
    private boolean granted(String key) {
        // 管理员标志及代办身份来自当前请求。
        var user = RequestUtil.getRequestUser();
        if (user == null) return false;
        if (Boolean.TRUE.equals(user.getAdministratorFlag())) return true;
        // 明确检查目标操作，不能借同组权限越权。
        var auth = RequestUtil.getUserPermission();
        return auth != null && auth.getPermissionList() != null && auth.getPermissionList().contains(key);
    }

    /** 权限失败 -> 不暴露其他部门财务信息。 */
    private static void permit(boolean ok) {
        if (!ok) throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对进出口费用、原单与仓库授权");
    }

    /** 规则失败 -> 回滚单据、占用及财务草稿。 */
    static void check(boolean ok, String msg) {
        if (!ok) throw new BusinessException(UserErrorCode.PARAM_ERROR, msg);
    }

    /** 检查本资源字段组合 -> 每一项须可读。 */
    private boolean view(String... keys) {
        return Arrays.stream(keys).allMatch(k -> fields.canView(R, k));
    }

    /** 查询和具体操作均须授权 -> 禁止只持有业务按钮直接访问。 */
    private void require(String key) {
        permit(granted("finance:tradefee:query") && granted("finance:tradefee:" + key));
    }

    /**
     * 登记进出口费用主档。执行流程：固定原单资源 -> 返回唯一的动态字段来源。
     * @return 费用申请与发票共用的主档资源
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 费用行、已占用出库行和附件均不是单头引用键。
        return Set.of(PageModule.financeTradeFee);
    }

    /**
     * 批量检查进出口费用主档。执行流程：核验原单查询和应用路由 -> 空集合跳过查询 ->
     * 按原业务普通范围过滤本地单号键 -> 仅返回可见单据主键。
     * @param module 进出口发票与费用申请页面
     * @param ids 经统一入口校验的本地费用单据主键
     * @return 有权读取的费用单据主键，不含出入库来源、费用分配和附件
     * @throws BusinessException 来源、业务权限或开放应用原单权限不符
     */
    @Override
    public Collection<Long> referenceIds(PageModule module, List<Long> ids) {
        // 仅记录请求规模，不输出单号和费用来源。
        log.info("进出口费用 - 复核引用范围, size: {}", ids.size());
        // 即使只取字段定义，仍需复核原单入口及开放应用路由。
        permit(module == PageModule.financeTradeFee);
        require("query");
        RequestUtil.requireOpenRoute("GET /openapi/finance/tradefee/{id}");
        if (ids.isEmpty()) return List.of();
        // 仅以未删除的真实费用主键为准，不借用关联人员附加查看权。
        var query = Wrappers.lambdaQuery(TradeFeeEntity.class)
                .select(TradeFeeEntity::getId).in(TradeFeeEntity::getId, ids);
        // 一次批查覆盖独立申请和关联发票。静态来源字段另有授权，不参与扩展取值。
        return dao.selectList(scopes.query(query, SCOPE, TradeFeeEntity::getDepartmentId))
                .stream().map(TradeFeeEntity::getId).toList();
    }

    /** 查看范围或操作范围 -> 仅在写入时加锁。 */
    private TradeFeeEntity read(Long id, boolean lock) {
        // 定位单张单据后继续施加范围限制。
        var q = Wrappers.lambdaQuery(TradeFeeEntity.class).eq(TradeFeeEntity::getId, id);
        if (lock) scopes.query(q,SCOPE,TradeFeeEntity::getDepartmentId).last("FOR UPDATE");
        else scopes.read(q,SCOPE,TradeFeeEntity::getDepartmentId);
        // 隐藏不存在与无权之间的区别。
        var row = dao.selectOne(q);
        permit(row != null);
        return row;
    }

    /** 静态条件权 -> 公司扩展筛选 -> 记录范围与稳定排序。 */
    private LambdaQueryWrapper<TradeFeeEntity> filter(TradeFeeQueryDTO query, boolean display) {
        // 仅开放真实表头，禁止在 SQL 中按无权字段筛选。
        permit((StringUtils.isBlank(query.getNumber()) || view("number"))
                && (StringUtils.isBlank(query.getKind()) || view("kind"))
                && (StringUtils.isBlank(query.getStatus()) || view("status")));
        if (query.getHeaderFilters() != null) query.getHeaderFilters().forEach(item -> permit(view(item.getField())));
        if (query.getHeaderSort() != null) permit(view(query.getHeaderSort().getField()));
        // 查询、分页计数与导出使用同一条件。
        var q = Wrappers.lambdaQuery(TradeFeeEntity.class)
                .like(StringUtils.isNotBlank(query.getNumber()),TradeFeeEntity::getNumber,query.getNumber())
                .eq(StringUtils.isNotBlank(query.getKind()),TradeFeeEntity::getKind,query.getKind())
                .eq(StringUtils.isNotBlank(query.getStatus()),TradeFeeEntity::getStatus,query.getStatus());
        PageUtil.applyHeaders(query, q, HEADERS);
        design.restrict(q,R,query.getExtensionFilter());
        // 关联人员查看只扩大页面显示范围，工作簿仍按原部门与创建人授权。
        if (display) scopes.read(q,SCOPE,TradeFeeEntity::getDepartmentId);
        else scopes.query(q,SCOPE,TradeFeeEntity::getDepartmentId);
        return q.orderByDesc(TradeFeeEntity::getCreateTime,TradeFeeEntity::getId);
    }

    /** 读取单页 -> 批量组装授权展示。 */
    public PageResult<TradeFeeVO> page(TradeFeeQueryDTO query) {
        require("query");
        // 排序由白名单生成，忽略外部自由排序字段。
        var page = dao.selectPage(new Page<>(query.getPageNum(),query.getPageSize()), filter(query,true));
        return PageUtil.convert2PageResult(page, project(page.getRecords()));
    }

    /** 使用列表同一授权投影 -> 返回当前版本。 */
    public TradeFeeVO detail(Long id) {
        require("query");
        var doc = read(id,false);
        var result = project(List.of(doc)).getFirst();
        if (view("attachments") && doc.attachmentIds != null) {
            result.attachments = files.getFileListByIds(doc.attachmentIds).stream()
                    .filter(file -> doc.id.equals(file.getBusinessId()) && validImage(file,doc.id))
                    .map(FinanceExpenseSources::metadata).toList();
        }
        return result;
    }

    /** 仅供统一预览渲染器使用。标题与明细均来自同一批单据最终生效的授权。 */
    public record PrintBatch(List<TradeFeeVO> documents, Map<String,String> titles) {}

    /**
     * 验证独立授权及详情路由 -> 按原始范围批量读取 -> 逐票复核所有来源 -> 按选单顺序返回授权投影。
     * @param ids 工作台已校验的 1 至 20 条不重复单据
     * @return 不含凭据附件或任何外发指令的打印资料
     * @throws BusinessException 无权、单据缺失或来源失效时整批拒绝
     */
    @Transactional(readOnly = true)
    public PrintBatch print(List<Long> ids) {
        // 查询与预览分别授权，应用另须具备实际财务资料的详情接口。
        require("print");
        RequestUtil.requireOpenRoute("GET /openapi/finance/tradefee/{id}");
        // 工作台无法用内部主键代替单号、类型、状态，直接请求也执行同一约束。
        permit(ids != null && !ids.isEmpty() && view("number","kind","status"));
        // 打印不读取附件主键、占用、组织及审计人员资料。数据范围继续由 SQL 限定。
        var query = Wrappers.lambdaQuery(TradeFeeEntity.class).in(TradeFeeEntity::getId,ids)
                .select(TradeFeeEntity.class,field -> !PRINT_PRIVATE.contains(field.getProperty()));
        // 不用本人关联只读范围。任一记录不可用，不返回部分选单。
        var byId = dao.selectList(scopes.query(query,SCOPE,TradeFeeEntity::getDepartmentId)).stream()
                .collect(Collectors.toMap(TradeFeeEntity::getId,row -> row));
        permit(byId.size() == ids.size() && byId.keySet().containsAll(ids));
        // 所有来源同批投影，避免逐张处理时后置的应用依赖权限未作用于前一张票。
        var docs = ids.stream().map(byId::get).toList();
        // 对历史统一价合票也要先检查头行、明细形状及重复行，避免空行或重复行影响合计。
        for (var doc : docs) {
            if (doc.invoiceLineIds == null) continue;
            permit("出口发票".equals(doc.kind) && doc.invoiceLineIds.size() >= 2 && doc.invoiceLineIds.size() <= 50
                    && Objects.equals(doc.sourceLineId,doc.invoiceLineIds.getFirst())
                    && doc.invoiceLineIds.stream().allMatch(id -> id != null && id > 0)
                    && doc.invoiceLineIds.stream().distinct().count() == doc.invoiceLineIds.size());
        }
        // 逐行比对位于原单业务投影内，工作台接触不到来源实体或附件。
        var originalFields = printFieldGrants();
        var rows = project(docs,true);
        // 多种业务混选时，后置应用路由可能收窄前面预加载过的库存维度、人员或关联名称。
        var finalFields = printFieldGrants();
        if (!originalFields.equals(finalFields)) {
            // 只在授权确实收窄时按最终权限重投影一次。继续变化时拒绝，不能返回中间值。
            rows = project(docs,true);
            permit(finalFields.equals(printFieldGrants()));
        }
        // 单头目录只能在全部来源路由裁剪完成后创建，且不能带出内部技术字段。
        permit(view("number","kind","status"));
        RequestUtil.verifyCurrentSession();
        return new PrintBatch(rows,reportTitles());
    }

    /** 仅应用请求核对字段交集 -> 读取有效权限并冻结当前列表 -> 缺少权限资料时拒绝。 */
    private List<UserPermission.FieldGrant> printFieldGrants() {
        // 普通网页没有依赖接口的二次裁剪，避免复制全量权限。
        if (RequestUtil.getOpenAccount() == null) return List.of();
        var rights = RequestUtil.getUserPermission();
        permit(rights != null && rights.getFieldPermissions() != null);
        return List.copyOf(rights.getFieldPermissions());
    }

    /** 草稿专用目录，文件管理的通用直链入口禁止访问。 */
    private static String slot(Long id) {
        return "tradefee-" + (id == null ? "new" : id);
    }

    /** 校验类型、大小、目录和所属单据。新建时上传的凭据绑定后仍使用原目录。 */
    static boolean validImage(FileVO file, Long id) {
        String key = file.getFileKey();
        var folder = FileFolderTypeEnum.FINANCE_EXPENSE;
        return folder.equalsValue(file.getFolderType()) && FileFolderTypeEnum.isFinanceExpenseKey(key)
                && file.getFileSize() != null && file.getFileSize() > 0 && file.getFileSize() < FILE_LIMIT
                && StringUtils.equalsAnyIgnoreCase(file.getFileType(),"jpg","jpeg","png","webp")
                && (key.startsWith(folder.getFolder() + slot(id) + "/")
                    || id != null && id.equals(file.getBusinessId()) && key.startsWith(folder.getFolder() + slot(null) + "/"));
    }

    /** 上传前核对字段、状态及写范围，不能通过关联人员只读权限上传。 */
    private void writable(Long id) {
        require(id == null ? "add" : "update");
        permit(view("attachments","kind","status") && fields.canEdit(id == null ? R+"Create" : R,"attachments")
                && granted("support:file:upload"));
        if (id == null) {
            department();
        } else {
            var q = Wrappers.lambdaQuery(TradeFeeEntity.class).eq(TradeFeeEntity::getId,id).in(TradeFeeEntity::getStatus,OPEN);
            permit(dao.exists(scopes.query(q,SCOPE,TradeFeeEntity::getDepartmentId)));
        }
    }

    /** 上传财务图片 -> 仅返回受控预览需要的元数据。 */
    public FileVO upload(Long id, MultipartFile file) {
        writable(id);
        check(file.getSize() < FILE_LIMIT && StringUtils.endsWithAny(StringUtils.lowerCase(file.getOriginalFilename(),Locale.ROOT),
                ".jpg",".jpeg",".png",".webp"),"请选择小于 10 MiB 的 JPG、PNG 或 WebP 图片");
        var validation = security.checkImage(file,"进出口费用凭据");
        check(Boolean.TRUE.equals(validation.getOk()),validation.getMsg());
        var request = new FileUploadDTO();
        request.setFolder(FileFolderTypeEnum.FINANCE_EXPENSE.getValue());
        request.setSubFolder(slot(id));
        request.setFile(file);
        RequestUtil.verifyCurrentSession();
        var result = files.upload(request,RequestUtil.getRequestUser());
        check(Boolean.TRUE.equals(result.getOk()),"凭据上传失败，请检查文件和存储服务");
        var stored = files.getFileListByIds(List.of(result.getData().getId()));
        permit(stored.size() == 1 && validImage(stored.getFirst(),id));
        return FinanceExpenseSources.metadata(stored.getFirst());
    }

    /** 每次访问都复查当前绑定和查看范围，未绑定凭据只允许上传人临时预览。 */
    public void stream(Long documentId, Long fileId, boolean download, HttpServletResponse response) throws IOException {
        require("query");
        permit(view("attachments"));
        var stored = files.getFileListByIds(List.of(fileId));
        permit(stored.size() == 1 && validImage(stored.getFirst(),documentId));
        var file = stored.getFirst();
        if (file.getBusinessId() == null) {
            writable(documentId);
            permit(RequestUtil.getRequestUserId() != null && RequestUtil.getRequestUserId().equals(file.getCreateBy()));
        } else {
            permit(file.getBusinessId().equals(documentId));
            var doc = read(documentId,false);
            permit(doc.attachmentIds != null && doc.attachmentIds.contains(fileId));
        }
        RequestUtil.verifyCurrentSession();
        expenseFiles.getObject().streamAuthorized(file,download,response);
    }

    /** 保存事务内认领新增文件，移除后的旧凭据仍不可移交其他单据。 */
    private void bind(TradeFeeEntity doc, TradeFeeEntity old) {
        if (doc.attachmentIds == null || doc.attachmentIds.isEmpty()) return;
        var prior = old == null || old.attachmentIds == null ? List.<Long>of() : old.attachmentIds;
        var added = doc.attachmentIds.stream().filter(id -> !prior.contains(id)).sorted().toList();
        if (added.isEmpty()) return;
        permit(granted("support:file:upload") && RequestUtil.getRequestUserId() != null);
        var stored = files.getFileListByIds(added);
        permit(stored.size() == added.size());
        for (var file : stored) {
            permit(validImage(file,old == null ? null : old.id) && file.getBusinessId() == null
                    && RequestUtil.getRequestUserId().equals(file.getCreateBy()));
            permit(files.lambdaUpdate().eq(FileEntity::getId,file.getId())
                    .eq(FileEntity::getFolderType,FileFolderTypeEnum.FINANCE_EXPENSE.getValue())
                    .eq(FileEntity::getCreateBy,RequestUtil.getRequestUserId()).isNull(FileEntity::getBusinessId)
                    .set(FileEntity::getBusinessId,doc.id).update());
        }
    }

    /** 来源候选、详情、转单共用原单字段与按钮复核。 */
    private boolean canSource(boolean saleSource) {
        if (!view("sourceId","sourceNumber","goods","quantity","kind")) return false;
        if (saleSource) {
            // 销售原价及 SKU、库存必须有独立查看权限。
            return view("sourceLineId","price") && granted(sale.permission + "query")
                    && List.of("status","number","warehouseId","customerId","lines","quantity","price","lotId","skuId","styleId")
                    .stream().allMatch(key -> inventory.getObject().authorized(sale,key));
        }
        // 入库批次授权还需检查物料、仓库与库存入口。
        return granted(Inbound.permission+"query") && supplies.getObject().canReadLots()
                && List.of("number","status","quantity","batch").stream().allMatch(key -> fields.canView(Inbound.resource,key));
    }

    /** 分行模式额外使用原单日期、单位与币种档案，金额与单价缺权时不提供可反推的行数据。 */
    private boolean canItemize() {
        return view("declarePrice","amount") && inventory.getObject().authorized(sale,"date")
                && inventory.getObject().authorized(sale,"unit") && granted("basic:currency:query")
                && List.of("code","name","baseFlag","standardId","beginDate","endDate").stream()
                .allMatch(key -> fields.canView("basicCurrency",key));
    }

    /** 应用依赖路由会继续收窄字段。可选投影只隐藏无权来源，选单或写入时明确拒绝。 */
    boolean sourceAccess(boolean outbound, boolean itemized, boolean optional) {
        if (!canSource(outbound) || itemized && !canItemize()) return false;
        try {
            RequestUtil.requireOpenRoute(outbound ? "GET /openapi/stock/sale/{id}" : "GET /openapi/supply/Inbound/{id}");
            if (itemized) RequestUtil.requireOpenRoute("GET /openapi/basic/currency/page");
        } catch (BusinessException denied) {
            if (!optional || RequestUtil.getOpenAccount() == null || denied.getErrorCode() != UserErrorCode.NO_PERMISSION) throw denied;
            // 仅可裁剪缺少关联路由的显示值，已失效会话仍须中止。
            RequestUtil.verifyCurrentSession();
            return false;
        }
        boolean allowed = canSource(outbound) && (!itemized || canItemize());
        if (!optional) permit(allowed);
        return allowed;
    }

    /** 按出库业务日唯一匹配本位币 -> 缺失、日期重叠或资料不完整均不能合票。 */
    static BasicCurrencyEntity baseCurrency(LocalDate date, List<BasicCurrencyEntity> records) {
        if (date == null) return null;
        BasicCurrencyEntity result = null;
        for (var row : records) {
            // 销售出库沿用财务对账的本位币口径，既不套默认币种，也不反算汇率。
            if (!Boolean.TRUE.equals(row.getBaseFlag()) || row.getBeginDate() != null && date.isBefore(row.getBeginDate())
                    || row.getEndDate() != null && date.isAfter(row.getEndDate())) continue;
            if (result != null || row.getId() == null || row.getStandardId() != null
                    || StringUtils.isAnyBlank(row.getCode(),row.getName())) return null;
            result = row;
        }
        return result;
    }

    /** 按出库日期范围批量读取本位币 -> 写入时共享锁复核 -> 同一日期只计算一次。 */
    private Map<LocalDate,BasicCurrencyEntity> baseCurrencies(List<StockDocument> docs, boolean lock) {
        var dates = docs.stream().map(StockDocument::getDate).filter(Objects::nonNull).collect(Collectors.toCollection(TreeSet::new));
        var codes = new HashMap<LocalDate,BasicCurrencyEntity>();
        if (dates.isEmpty()) return codes;
        var query = Wrappers.lambdaQuery(BasicCurrencyEntity.class)
                .select(BasicCurrencyEntity::getId,BasicCurrencyEntity::getCode,BasicCurrencyEntity::getName,BasicCurrencyEntity::getBaseFlag,
                        BasicCurrencyEntity::getStandardId,BasicCurrencyEntity::getBeginDate,BasicCurrencyEntity::getEndDate)
                .eq(BasicCurrencyEntity::getBaseFlag,true)
                .and(it -> it.isNull(BasicCurrencyEntity::getBeginDate).or().le(BasicCurrencyEntity::getBeginDate,dates.last()))
                .and(it -> it.isNull(BasicCurrencyEntity::getEndDate).or().ge(BasicCurrencyEntity::getEndDate,dates.first()))
                .orderByAsc(BasicCurrencyEntity::getId);
        // 档案维护先持币种锁再回查已用期间，分行票已持票锁时不能反向等待。
        if (lock) query.last("FOR SHARE NOWAIT");
        List<BasicCurrencyEntity> records;
        try {
            records = currencies.list(query);
        } catch (DataAccessException ex) {
            if (lock && (ex instanceof PessimisticLockingFailureException
                    || ex.getMostSpecificCause() instanceof SQLException sql && sql.getErrorCode() == 3572)) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR,"币种档案正在更新，请稍后重试");
            }
            throw ex;
        }
        dates.forEach(date -> codes.put(date,baseCurrency(date,records)));
        return codes;
    }

    /** 仅原票已作废且固定单头和行号的只读核验允许追溯冲销之后的销售出库。 */
    static List<String> saleStates(boolean voidHistory, boolean itemized, boolean lock,
                                   Collection<Long> ids, Collection<Long> selected) {
        // 打印、写入、候选和非分行历史仍须已过账。反审、作废也不能绕过逐行金额、货品与权限复核。
        return voidHistory && itemized && !lock && ids != null && !ids.isEmpty() && selected != null && !selected.isEmpty()
                ? List.of("POSTED", "APPROVED", "DRAFT", "VOID") : List.of("POSTED");
    }

    /** 原单头范围 -> 当前操作仓库 -> 货品行与 SKU、库存标签，锁定时读取最新状态。 */
    private List<Source> sales(Collection<Long> ids, boolean lock, int page, boolean itemized,
                               Collection<Long> selected, boolean voidHistory) {
        if (ids != null && ids.isEmpty() || !sourceAccess(true,itemized,ids != null && !lock)) return List.of();
        if (ids == null && selected != null) {
            // 只为已选复核定位原单，随后仍通过相同的范围、字段和引用过滤，禁止按行号直接回显。
            ids = lines.selectList(Wrappers.lambdaQuery(StockLine.class).select(StockLine::getDocumentId)
                    .in(StockLine::getId,selected)).stream().map(StockLine::getDocumentId).distinct().toList();
            if (ids.isEmpty()) return List.of();
        }
        // 已作废的分行票据可能在出库冲销后再经历反审核和作废。
        var q = Wrappers.lambdaQuery(StockDocument.class).eq(StockDocument::getKind,sale.name())
                .in(ids != null,StockDocument::getId,ids)
                .in(StockDocument::getStatus, saleStates(voidHistory, itemized, lock, ids, selected));
        scopes.query(q,sale.scope,StockDocument::getDepartmentId);
        // 写入沿用库存批量审价、财审和收货的出库主键升序，候选仍按新单优先。
        if (lock) q.orderByAsc(StockDocument::getId).last("FOR UPDATE");
        else q.orderByDesc(StockDocument::getId);
        // 候选批量加载，固定来源查询不截断单据。
        var docs = ids == null ? stock.selectPage(new Page<>(page,60,false),q).getRecords() : stock.selectList(q);
        if (docs.isEmpty()) return List.of();
        // 根据已经授权的单头加载全部行后再判定明细引用。
        var headers = docs.stream().collect(Collectors.toMap(StockDocument::getId,x->x));
        var rows = lines.selectList(Wrappers.lambdaQuery(StockLine.class).in(StockLine::getDocumentId,headers.keySet())
                .in(selected != null,StockLine::getId,selected)
                .orderByDesc(StockLine::getDocumentId).orderByAsc(StockLine::getSequence));
        var refs = references.getObject();
        refs.preload(sale, docs, rows);
        var out = new ArrayList<Source>();
        boolean showUnit = inventory.getObject().authorized(sale,"unit");
        var byDate = itemized ? baseCurrencies(docs,lock) : Collections.<LocalDate,BasicCurrencyEntity>emptyMap();
        for (var line : rows) {
            // 同时复核配货行、销售行及源客户。
            var doc = headers.get(line.documentId);
            var customer = refs.label(sale,"customerId",doc.customerId);
            if (!refs.canSeeWarehouse(doc.warehouseId) || lock && !warehouse(doc.warehouseId)
                    || doc.customerId == null || StringUtils.isBlank(customer) || !refs.canSeeLot(line.lotId)
                    || line.sourceLineId != null && refs.label(sale,"sourceLineId",line.sourceLineId) == null
                    || line.salesLineId != null && refs.label(sale,"salesLineId",line.salesLineId) == null) continue;
            // 货品识别只使用原授权名称，不将 ID 拼成标签。
            String sku = refs.label(sale,"skuId",line.skuId);
            String lot = refs.label(sale,"lotId",line.lotId);
            String style = refs.label(sale,"styleId",line.styleId);
            if (style == null || lot == null || line.skuId != null && (sku == null || !refs.canSeeDimension(sale,line,"skuId"))) continue;
            String unit = showUnit && refs.canSeeDimension(sale,line,"unit") ? line.unit : null;
            var currency = byDate.get(doc.date);
            out.add(new Source(doc.id.toString(),line.id.toString(),doc.version,doc.number+"#"+line.sequence,
                    String.join(" · ",style,sku == null ? "未分码" : sku,lot),line.quantity,line.price,unit,
                    itemized ? doc.customerId.toString() : null,itemized ? customer : null,
                    currency == null ? null : currency.getCode(),null,null,null,
                    currency == null ? null : currency.getId(),itemized ? Objects.toString(doc.date,null) : null));
        }
        return out;
    }

    /** 来源锁定时复核操作仓库 -> 仅允许全部或已授权指定仓。 */
    private boolean warehouse(Long id) {
        var range = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
        return id != null && (range.kind() == ResolvedDataScope.Kind.ALL
                || range.kind() == ResolvedDataScope.Kind.WAREHOUSES && range.warehouseIds().contains(id));
    }

    /** 入库单头范围 -> 库存批次与仓库实权 -> 只取有权的批次和数量。 */
    private List<Source> imports(Collection<Long> ids, boolean lock, int page) {
        if (ids != null && ids.isEmpty() || !sourceAccess(false,false,ids != null && !lock)) return List.of();
        // 锁定同一原单，使冲销和转费用串行。
        var q = Wrappers.lambdaQuery(SupplyRecord.class).eq(SupplyRecord::getKind,Inbound.name())
                .eq(SupplyRecord::getStatus,"POSTED").in(ids != null,SupplyRecord::getId,ids)
                .orderByDesc(SupplyRecord::getId);
        scopes.query(q,Inbound.scope,SupplyRecord::getDepartmentId);
        if (lock) q.last("FOR UPDATE");
        // 复用采购入库的仓库与物料授权。
        var rows = ids == null ? supply.selectPage(new Page<>(page,60,false),q).getRecords() : supply.selectList(q);
        return rows.stream().filter(row -> supplies.getObject().canUseLot(row,null,lock))
                .map(row -> new Source(row.id.toString(),null,row.version,row.number,row.batch,row.quantity,null,null)).toList();
    }

    /** 候选先做来源权限投影 -> 按单号、货品或批次检索 -> 排除已占用销售行。 */
    public List<Source> sources(String kind, String keyword, boolean itemized, List<Long> selected) {
        require("source");
        boolean export = "出口发票".equals(kind);
        permit((export || "进口费用".equals(kind)) && canSource(export));
        permit(!itemized || export && canItemize());
        check(selected == null || itemized && !selected.isEmpty() && selected.size() <= 50
                && selected.stream().allMatch(id -> id != null && id > 0) && new HashSet<>(selected).size() == selected.size(),
                "分行复核请选择不重复的 1 至 50 条出库行");
        // 仅返回当前用户可读的前 100 条候选。
        var result = new ArrayList<Source>();
        long count = selected == null ? sourceCount(export) : 0;
        for (int i=1; result.size()<100; i++) {
            var rows = export ? sales(null,false,i,itemized,selected,false) : imports(null,false,i);
            // 授权裁剪后可能为空，不能据此判定已无后续单据。
            if (!rows.isEmpty()) {
                var used = export ? claimed(rows.stream().map(r -> Long.valueOf(r.sourceLineId())).toList(),null) : Set.<Long>of();
                // 防止通过搜索无权字段探测来源。
                for (var r : rows) {
                    if (export && used.contains(Long.valueOf(r.sourceLineId()))) continue;
                    if (StringUtils.isBlank(keyword) || StringUtils.containsIgnoreCase(r.sourceNumber()+" "+r.goods(),keyword.trim())) result.add(r);
                    if (result.size()==100) break;
                }
            }
            if (i*60L >= count) break;
        }
        return result;
    }

    /** 取得当前范围已过账数，仅供分批遍历终止条件。 */
    private long sourceCount(boolean export) {
        if (export) return stock.selectCount(scopes.query(Wrappers.lambdaQuery(StockDocument.class)
                .eq(StockDocument::getKind,sale.name()).eq(StockDocument::getStatus,"POSTED"),sale.scope,StockDocument::getDepartmentId));
        return supply.selectCount(scopes.query(Wrappers.lambdaQuery(SupplyRecord.class)
                .eq(SupplyRecord::getKind,Inbound.name()).eq(SupplyRecord::getStatus,"POSTED"),Inbound.scope,SupplyRecord::getDepartmentId));
    }

    /** 按货品行批量查询全部开票方式的有效占用，跨部门不披露发票明细。 */
    private Set<Long> claimed(List<Long> lineIds, Long exceptId) {
        var occupied = new HashSet<Long>();
        for (int i = 0; i < lineIds.size(); i += 500) {
            occupied.addAll(dao.claimedInvoiceLines(lineIds.subList(i,Math.min(i + 500,lineIds.size())),exceptId));
        }
        return occupied;
    }

    /** 单张发票的全部销售行，兼容升级前的单行发票。 */
    static List<Long> invoiceIds(TradeFeeEntity doc) {
        return doc.invoiceLineIds == null ? List.of(doc.sourceLineId) : doc.invoiceLineIds;
    }

    /** 同一销售单、单位和单价才可合票。所有来源行均须有权查看，禁止部分合计。 */
    static Source mergeInvoice(TradeFeeEntity doc, List<Source> items) {
        if (items.size() != doc.invoiceLineIds.size() || items.stream().anyMatch(Objects::isNull)) return null;
        var first = items.getFirst();
        if (StringUtils.isBlank(first.unit()) || first.price() == null || first.price().signum() <= 0) return null;
        BigDecimal quantity = BigDecimal.ZERO;
        for (int i = 0; i < items.size(); i++) {
            var item = items.get(i);
            if (!doc.sourceId.toString().equals(item.sourceId()) || !doc.invoiceLineIds.get(i).toString().equals(item.sourceLineId())
                    || !first.unit().equals(item.unit()) || item.price() == null || first.price().compareTo(item.price()) != 0
                    || item.quantity() == null || item.quantity().signum() <= 0) return null;
            quantity = quantity.add(item.quantity());
        }
        return new Source(first.sourceId(),first.sourceLineId(),first.sourceVersion(),
                StringUtils.substringBeforeLast(first.sourceNumber(),"#"),first.goods()+" 等 "+items.size()+" 行",
                quantity,first.price(),first.unit());
    }

    /** 同一张票整组使用一个计价方式，创建后来源和计价方式均不可替换。 */
    static void checkMode(TradeFeeEntity doc, TradeFeeUpdateDTO input, boolean add) {
        if (doc.invoiceItems == null && input.getInvoiceItems() == null) return;
        check("出口发票".equals(doc.kind) && (add || doc.invoiceItems != null)
                && input.getSourceVersion() == null && input.getSourceLineIds() == null && input.getAllocations() == null
                && Collections.disjoint(input.getValues().keySet(),Set.of("sourceId","sourceLineId","declarePrice")),
                "分行计价与统一单价不能混用，保存后不可切换计价方式");
    }

    /** 逐行检查实际提交项 -> 仅新建可选择来源 -> 修改只接受本票行号及价差补丁。 */
    void authorizeItems(List<TradeFeeUpdateDTO.InvoiceItem> items, boolean add) {
        check(items.size() >= (add ? 2 : 1) && items.size() <= 50,"新增分行票请选择 2 至 50 条不同货品行");
        String target = add ? R+"Create" : R;
        if (add) {
            require("source");
            permit(fields.canEdit(target,"sourceId") && fields.canEdit(target,"sourceLineId"));
        }
        var ids = new HashSet<Long>();
        for (var item : items) {
            check(item != null && item.sourceLineId() != null && item.sourceLineId() > 0 && ids.add(item.sourceLineId()),
                    "出库货品行无效或重复");
            if (add) {
                check(item.sourceId() != null && item.sourceId() > 0 && item.sourceVersion() != null
                        && item.sourceVersion() >= 0 && StringUtils.isNotBlank(item.currencyCode()),"请选择已确认币种和版本的出库行");
            } else {
                check(item.sourceId() == null && item.sourceVersion() == null && item.currencyCode() == null
                        && (item.declarePrice() != null || item.remark() != null),"修改时只能提交原票行号和变更的申报价或事由");
            }
            if (item.declarePrice() != null) {
                permit(view("declarePrice") && fields.canEdit(target,"declarePrice"));
                if (!add) require("refresh");
                check(item.declarePrice().signum() > 0 && fits(item.declarePrice(),12,6),"人工申报价须为正数，整数最多 12 位，小数最多 6 位");
            }
            if (item.remark() != null) permit(view("remark") && fields.canEdit(target,"remark"));
        }
    }

    /** 所有计价来源均为有效出库行，不按客户名称、缺省单位或默认币种合并。 */
    private static boolean validItem(Source row) {
        return row != null && row.sourceVersion() != null && row.currencyId() != null
                && StringUtils.isNoneBlank(row.sourceDate(),row.customerId(),row.customerName(),row.currencyCode(),row.unit())
                && row.quantity() != null && row.quantity().signum() > 0 && row.price() != null && row.price().signum() > 0;
    }

    /** 锁定原单 -> 对照所选行与币种 -> 冻结可信来源，按货品行主键排序便于全票占用核查。 */
    static void createItems(TradeFeeEntity doc, List<TradeFeeUpdateDTO.InvoiceItem> items, Map<String,Source> sources) {
        var result = new ArrayList<InvoiceItem>();
        for (var selected : items) {
            var row = sources.get(selected.sourceLineId().toString());
            check(validItem(row) && selected.sourceId().toString().equals(row.sourceId())
                    && selected.sourceVersion().equals(row.sourceVersion()) && selected.currencyCode().equals(row.currencyCode()),
                    "出库行、版本或币种已变化，或缺少有效单价、数量、单位及引用权限，请重新选择");
            // 计算使用原单数量，客户端只能提供经授权的申报价和事由。
            var price = selected.declarePrice() == null ? row.price() : selected.declarePrice();
            result.add(new InvoiceItem(selected.sourceId(),selected.sourceLineId(),row.sourceVersion(),row.sourceDate(),
                    Long.valueOf(row.customerId()),row.currencyId(),row.currencyCode(),row.unit(),row.quantity(),row.price(),
                    price,lineAmount(row.quantity(),price),StringUtils.trimToNull(selected.remark())));
        }
        result.sort(Comparator.comparing(InvoiceItem::sourceLineId));
        var first = result.getFirst();
        doc.sourceId = first.sourceId();
        doc.sourceLineId = first.sourceLineId();
        doc.sourceVersion = first.sourceVersion();
        doc.invoiceLineIds = result.stream().map(InvoiceItem::sourceLineId).toList();
        doc.invoiceItems = List.copyOf(result);
    }

    /** 每一行均先四舍五入到分，不能用合计数量乘均价代替。 */
    private static BigDecimal lineAmount(BigDecimal quantity, BigDecimal price) {
        check(price != null && price.signum() > 0,"请填写正数申报价");
        var amount = quantity.multiply(price).setScale(2,RoundingMode.HALF_UP);
        check(amount.signum() > 0 && amount.precision() <= 22,"每行申报金额须至少为一分且在有效范围内");
        return amount;
    }

    /** 修改只覆盖指定行实际提交的值，刷新则逐行恢复原价，整票重新核价。 */
    static void updateItems(TradeFeeEntity doc, List<TradeFeeUpdateDTO.InvoiceItem> changes, boolean refresh) {
        var byId = changes.stream().collect(Collectors.toMap(TradeFeeUpdateDTO.InvoiceItem::sourceLineId,it -> it));
        check(doc.invoiceLineIds.containsAll(byId.keySet()),"只能更改当前发票已有的货品行");
        var result = new ArrayList<InvoiceItem>();
        for (var row : doc.invoiceItems) {
            var patch = byId.get(row.sourceLineId());
            var price = refresh ? row.price() : patch == null || patch.declarePrice() == null ? row.declarePrice() : patch.declarePrice();
            String remark = patch == null || patch.remark() == null ? row.remark() : StringUtils.trimToNull(patch.remark());
            if (refresh || price.compareTo(row.declarePrice()) != 0 || !Objects.equals(remark,row.remark())) doc.verified = false;
            result.add(new InvoiceItem(row.sourceId(),row.sourceLineId(),row.sourceVersion(),row.sourceDate(),row.customerId(),
                    row.currencyId(),row.currencyCode(),row.unit(),row.quantity(),row.price(),price,lineAmount(row.quantity(),price),remark));
        }
        doc.invoiceItems = List.copyOf(result);
    }

    /** 核对整票来源和行金额 -> 任一行失权或变化不展示部分明细、合计，也不能继续审批。 */
    static List<Source> itemDetails(TradeFeeEntity doc, Map<String,Source> live, boolean remarks) {
        if (doc.invoiceItems.size() < 2 || doc.invoiceItems.size() > 50 || doc.invoiceLineIds == null
                || doc.invoiceLineIds.size() != doc.invoiceItems.size() || doc.price != null || doc.declarePrice != null
                || doc.quantity == null || doc.amount == null) return List.of();
        var first = doc.invoiceItems.getFirst();
        if (first == null || !Objects.equals(doc.sourceId,first.sourceId()) || !Objects.equals(doc.sourceLineId,first.sourceLineId())
                || !Objects.equals(doc.sourceVersion,first.sourceVersion())) return List.of();
        var result = new ArrayList<Source>();
        BigDecimal quantity = BigDecimal.ZERO;
        BigDecimal amount = BigDecimal.ZERO;
        long previous = 0;
        for (var row : doc.invoiceItems) {
            if (row == null || row.sourceLineId() == null || row.sourceLineId() <= previous
                    || !row.sourceLineId().equals(doc.invoiceLineIds.get(result.size()))) return List.of();
            previous = row.sourceLineId();
            var current = live.get(row.sourceLineId().toString());
            // 已过账出库仍可收货、财审或审价。允许版本前进，所有经济值和原始关联必须保持不变。
            if (!validItem(current) || !current.sourceId().equals(Objects.toString(row.sourceId(),null))
                    || !row.sourceLineId().toString().equals(current.sourceLineId()) || row.sourceVersion() == null
                    || current.sourceVersion() < row.sourceVersion() || !current.sourceDate().equals(row.sourceDate())
                    || !current.customerId().equals(Objects.toString(row.customerId(),null))
                    || !current.currencyId().equals(row.currencyId()) || !current.currencyCode().equals(row.currencyCode())
                    || !current.unit().equals(row.unit()) || !sameGroup(first,row) || row.quantity() == null || row.price() == null
                    || row.quantity().compareTo(current.quantity()) != 0 || row.price().compareTo(current.price()) != 0
                    || row.declarePrice() == null || row.declarePrice().signum() <= 0 || row.amount() == null || row.amount().signum() <= 0
                    || row.amount().compareTo(row.quantity().multiply(row.declarePrice()).setScale(2,RoundingMode.HALF_UP)) != 0) {
                return List.of();
            }
            quantity = quantity.add(row.quantity());
            amount = amount.add(row.amount());
            result.add(new Source(current.sourceId(),current.sourceLineId(),row.sourceVersion(),current.sourceNumber(),
                    current.goods(),row.quantity(),row.price(),row.unit(),current.customerId(),current.customerName(),
                    row.currencyCode(),row.declarePrice(),row.amount(),remarks ? row.remark() : null,null,null));
        }
        return quantity.compareTo(doc.quantity) == 0 && amount.compareTo(doc.amount) == 0 ? result : List.of();
    }

    /** 同客户、同业务币种及同单位。相邻期间可使用同编码的不同档案，各自保留引用。 */
    private static boolean sameGroup(InvoiceItem first, InvoiceItem row) {
        return Objects.equals(first.customerId(),row.customerId()) && Objects.equals(first.currencyCode(),row.currencyCode())
                && Objects.equals(first.unit(),row.unit());
    }

    /** 有效票与作废票分开回查，禁止同页历史出库扩展有效票的可用范围。 */
    private Map<String,Source> itemSources(List<TradeFeeEntity> docs, boolean voidHistory, boolean printing) {
        var selected = docs.stream().filter(d -> "出口发票".equals(d.kind) && d.invoiceItems != null
                        && voidHistory == "已作废".equals(d.status))
                .flatMap(d -> d.invoiceItems.stream()).filter(Objects::nonNull).toList();
        return sales(selected.stream().map(InvoiceItem::sourceId).distinct().toList(),false,1,true,
                selected.stream().map(InvoiceItem::sourceLineId).distinct().toList(),voidHistory && !printing)
                .stream().collect(Collectors.toMap(Source::sourceLineId,x -> x));
    }

    /** 只为已授权原单生成标签 -> 不可见时一并清掉来源数值。 */
    private List<TradeFeeVO> project(List<TradeFeeEntity> docs) {
        // 列表和详情保留原有授权裁剪及作废历史回查口径。
        return project(docs,false);
    }

    /**
     * 按类型批量加载原单 -> 复核应用路由叠加后的授权 -> 预览时逐行拒绝失效来源 -> 加入动态字段。
     * @param docs 经过所属部门及人员范围核验的单据
     * @param printing 打印只允许仍有效的出入库或检验来源
     * @return 保持输入顺序的可见资料
     */
    private List<TradeFeeVO> project(List<TradeFeeEntity> docs, boolean printing) {
        if (docs.isEmpty()) return List.of();
        // 原单使用独立业务范围，关联人员只读权不扩展到其他业务。
        var sales = sales(docs.stream().filter(d->"出口发票".equals(d.kind) && d.invoiceItems == null)
                .map(d->d.sourceId).distinct().toList(),false,1,false,null,false)
                .stream().collect(Collectors.toMap(Source::sourceLineId,x->x));
        // 只为实际新模式的票据核对日期和币种，旧票不依赖新增的来源权限。
        var itemized = itemSources(docs,false,printing);
        var history = itemSources(docs,true,printing);
        var inbound = imports(docs.stream().filter(d->"进口费用".equals(d.kind)).map(d->d.sourceId).toList(),false,1)
                .stream().collect(Collectors.toMap(Source::sourceId,x->x));
        var fees = docs.stream().flatMap(doc -> java.util.stream.Stream.of(doc.feeId,
                        view("departurePortId") ? doc.departurePortId : null, view("arrivalPortId") ? doc.arrivalPortId : null))
                .filter(Objects::nonNull).distinct().toList();
        var names = new HashMap<Long,String>();
        // 车间检验可选引用，没有原单权限时不回显编号和受检量。
        var qualityIds = docs.stream().filter(d->"费用申请".equals(d.kind) && d.sourceId!=null)
                .map(d->d.sourceId).distinct().toList();
        var quality = new HashMap<Long,String>();
        // 车间检验受检量与已保存的费用申请逐张比对，防止用新任务覆盖旧单数量。
        var inspectionCounts = new HashMap<Long,String>();
        if (!qualityIds.isEmpty() && granted("quality:workshop:query") && view("sourceId","sourceNumber","quantity")) {
            // 原任务服务已核对任务状态、范围和上游可见性。
            workshops.getObject().expenseSources(qualityIds).forEach((id,row) -> {
                quality.put(id,Objects.toString(row.fields().get("number"),null));
                if (printing) inspectionCounts.put(id,Objects.toString(row.fields().get("inspectionQty"),null));
            });
        }
        if (!fees.isEmpty() && canFee()) {
            RequestUtil.requireOpenRoute("GET /openapi/basic/trade/{id}");
            tradeDao.selectByIds(fees).forEach(f -> names.put(f.getId(),f.getName()));
        }
        // 查看目标异常费用时必须具备目标单据与单号权限。
        var expenses = docs.stream().map(d->d.expenseId).filter(Objects::nonNull).distinct().toList();
        var links = new HashMap<Long,String>();
        if (!expenses.isEmpty() && granted(payableexpense.permission+"query") && view("expenseId","expenseNumber")
                && finance.getObject().authorized(payableexpense,"number")) {
            RequestUtil.requireOpenRoute("GET /openapi/finance/payableexpense/{id}");
            var q = Wrappers.lambdaQuery(FinanceDocument.class).in(FinanceDocument::getId,expenses)
                    .eq(FinanceDocument::getKind,payableexpense.name());
            documents.selectList(scopes.query(q,payableexpense.scope,FinanceDocument::getDepartmentId))
                    .forEach(d->links.put(d.id,d.number));
        }
        // 混合分页中后加载的应用依赖仍可收窄前面已读的来源，最终投影前重新裁剪。
        if (RequestUtil.getOpenAccount() != null) {
            if (!sales.isEmpty() && !canSource(true)) sales.clear();
            if ((!itemized.isEmpty() || !history.isEmpty()) && (!canSource(true) || !canItemize())) {
                itemized.clear();
                history.clear();
            }
            if (!inbound.isEmpty() && !canSource(false)) inbound.clear();
            // 叠加其他应用接口的字段限制后，仍须具有实际展示的费用、异常费用及车间来源权限。
            if (printing && !names.isEmpty() && !canFee()) names.clear();
            if (printing && !links.isEmpty() && (!view("expenseId","expenseNumber")
                    || !finance.getObject().authorized(payableexpense,"number"))) links.clear();
            if (printing && !quality.isEmpty()) permit(view("sourceId","sourceNumber","quantity")
                    && List.of("number","status","inspectionQty").stream().allMatch(key -> fields.canView("qualityWorkshop",key)));
        }
        // 按当前身份逐字段投影，授权变更不沿用旧标签。
        var result = new ArrayList<TradeFeeVO>();
        for (var d : docs) {
            var v = new TradeFeeVO();
            v.id = d.id;
            v.version = d.version;
            if (view("number")) v.number = d.number;
            if (view("kind")) v.kind = d.kind;
            if (view("status")) v.status = d.status;
            if (view("voucher")) v.voucher = d.voucher;
            if (view("remark")) v.remark = d.remark;
            if (view("reason")) v.reason = d.reason;
            if (view("createTime")) v.createTime = d.getCreateTime();
            if (view("updateTime")) v.updateTime = d.getUpdateTime();
            var origin = d.sourceLineId != null ? sales.get(d.sourceLineId.toString())
                    : !"进口费用".equals(d.kind) || d.sourceId == null ? null : inbound.get(d.sourceId.toString());
            if (d.invoiceItems != null) {
                if (view("kind")) v.itemized = true;
                var details = itemDetails(d,"已作废".equals(d.status) ? history : itemized,view("remark"));
                // 不回落到首行和旧统一价逻辑。任一明细不可见时隐藏整票来源与合计。
                origin = null;
                if (!details.isEmpty()) {
                    v.invoiceItems = details;
                    v.sourceNumber = details.stream().map(it -> StringUtils.substringBeforeLast(it.sourceNumber(),"#"))
                            .distinct().collect(Collectors.joining("、"));
                    v.goods = details.getFirst().goods()+" 等 "+details.size()+" 行";
                    v.quantity = d.quantity;
                    v.amount = d.amount;
                    if (view("verified")) v.verified = d.verified;
                }
            } else if (d.invoiceLineIds != null) {
                var items = d.invoiceLineIds.stream().map(id -> sales.get(id.toString())).toList();
                // 币种等后续依赖也可以收窄旧合票依赖的单位字段。
                origin = !sales.isEmpty() && inventory.getObject().authorized(sale,"unit") ? mergeInvoice(d,items) : null;
                if (origin != null) {
                    v.sourceLineIds = items.stream().map(Source::sourceLineId).toList();
                    v.invoiceLines = items;
                }
            }
            if (origin != null && origin.sourceId().equals(d.sourceId.toString())) {
                v.sourceId = d.sourceId;
                v.sourceLineId = d.sourceLineId;
                v.sourceNumber = origin.sourceNumber();
                v.goods = origin.goods();
                v.quantity = d.quantity;
                if (view("price")) v.price = d.price;
                if (view("declarePrice")) v.declarePrice = d.declarePrice;
                if (view("amount","declarePrice")) v.amount = d.amount;
                if (view("verified","declarePrice")) v.verified = d.verified;
            }
            if (names.containsKey(d.feeId)) {
                v.feeId = d.feeId;
                v.feeName = names.get(d.feeId);
                if (view("feeAmount")) v.feeAmount = d.feeAmount;
                if (origin != null && d.allocationNumber != null) {
                    if (view("voyage")) v.voyage = d.voyage;
                    if (view("allocationNumber","number")) v.allocationNumber = d.allocationNumber;
                    if (view("volume")) v.volume = d.volume;
                    if (view("totalVolume","volume")) v.totalVolume = d.totalVolume;
                    if (view("allocationTotal","feeAmount")) v.allocationTotal = d.allocationTotal;
                    if (view("departurePortId") && names.containsKey(d.departurePortId)) {
                        v.departurePortId = d.departurePortId;
                        v.departurePortName = names.get(d.departurePortId);
                    }
                    if (view("arrivalPortId") && names.containsKey(d.arrivalPortId)) {
                        v.arrivalPortId = d.arrivalPortId;
                        v.arrivalPortName = names.get(d.arrivalPortId);
                    }
                }
            }
            if ("费用申请".equals(d.kind) && quality.get(d.sourceId)!=null) {
                v.sourceId = d.sourceId;
                v.sourceNumber = quality.get(d.sourceId);
                v.quantity = d.quantity;
            }
            if (links.containsKey(d.expenseId)) {
                v.expenseId = d.expenseId;
                v.expenseNumber = links.get(d.expenseId);
            }
            // 普通详情可以仅显示表头，预览不能将已失效或缺少授权的来源伪装成无来源单据。
            if (printing) verifyPrintSource(d,v,origin,inspectionCounts.get(d.sourceId));
            result.add(v);
        }
        // 动态字段批量读取，复用字段目录。
        design.fill(R,result);
        return result;
    }

    /**
     * 核对可识别的单头 -> 独立费用免来源，关联费用比对实检量，分行票匹配全部行，其余复核原单量价。
     * @param doc 财务原单
     * @param visible 当前权限下重新读取的资料
     * @param origin 统一价发票或进口入库批次
     * @param inspectionQty 已授权的车间检验实检量
     * @throws BusinessException 关联不可用、量价变化或单头无权时中止本批
     */
    static void verifyPrintSource(TradeFeeEntity doc, TradeFeeVO visible, Source origin, String inspectionQty) {
        // 来源是否存在以持久化原单为准，不能凭授权裁剪后的空值来判断。
        permit(StringUtils.isNoneBlank(visible.number,visible.kind,visible.status));
        if ("费用申请".equals(doc.kind)) {
            // 独立费用没有前序任务。引用检验时需要实检数量与原申请一致。
            permit(doc.sourceId == null || doc.sourceId.equals(visible.sourceId) && StringUtils.isNotBlank(visible.sourceNumber)
                    && inspectionQty != null && legacyValue(new BigDecimal(inspectionQty),doc.quantity));
            return;
        }
        // 分行票已经由 itemDetails 逐行复核来源状态、仓库、单位、币种、金额及授权。
        boolean outbound = "出口发票".equals(doc.kind);
        permit((outbound || "进口费用".equals(doc.kind)) && StringUtils.isNotBlank(visible.sourceNumber));
        if (doc.invoiceItems != null) {
            // 不能将分行票回落为仅显示首行、仅单头或部分行。
            permit(outbound && visible.invoiceItems != null && visible.invoiceItems.size() == doc.invoiceItems.size());
            return;
        }
        // 统一价合票使用 mergeInvoice 校验过的整组数量和单价，单行及进口票也要核对本次来源。
        permit(origin != null && doc.sourceId != null && doc.sourceId.equals(visible.sourceId) && origin.sourceVersion() != null
                && (doc.sourceVersion == null || origin.sourceVersion() >= doc.sourceVersion)
                && doc.quantity != null && legacyValue(origin.quantity(),doc.quantity)
                && (!outbound || doc.price != null && legacyValue(origin.price(),doc.price)));
    }

    /** 核对费用选择权限 -> 已停用档案仅可按历史名称显示。 */
    private boolean canFee() {
        return view("feeId","feeName") && granted("basic:trade:query")
                && List.of("tradeKind","name","price","unit").stream().allMatch(key->fields.canView("basicTrade",key));
    }

    /** 正向引用 -> 锁原单后复核来源行、版本、数量和单价。 */
    private void origin(TradeFeeEntity d, boolean creating, List<TradeFeeUpdateDTO.InvoiceItem> submitted, boolean reversing) {
        if (d.invoiceItems != null || submitted != null) {
            // 所有编辑和流转均先按原票全部来源锁单，不能只核对改价行或表头首行。
            permit("出口发票".equals(d.kind) && canSource(true) && canItemize());
            if (submitted != null) authorizeItems(submitted,creating);
            var ids = creating ? submitted.stream().map(TradeFeeUpdateDTO.InvoiceItem::sourceId).distinct().toList()
                    : d.invoiceItems.stream().map(InvoiceItem::sourceId).distinct().toList();
            var selected = creating ? submitted.stream().map(TradeFeeUpdateDTO.InvoiceItem::sourceLineId).toList() : d.invoiceLineIds;
            var sources = sales(ids,true,1,true,selected,false).stream().collect(Collectors.toMap(Source::sourceLineId,it -> it));
            if (creating) createItems(d,submitted,sources);
            else {
                check(!itemDetails(d,sources,false).isEmpty(),"部分来源、版本、币种、价格或权限已变化，请核对整张发票");
                if (submitted != null) updateItems(d,submitted,false);
            }
            return;
        }
        if ("费用申请".equals(d.kind)) {
            check(d.sourceLineId == null && (d.sourceId != null)==(d.sourceVersion != null),"请核对车间检验任务与版本");
            if (d.sourceId == null) return;
            if (creating) require("source");
            permit(granted("quality:workshop:query") && view("sourceId","sourceNumber","quantity"));
            // 以原业务锁和确认状态为准，已出结果可沿用受检量不变的历史任务。
            var task = workshops.getObject().expenseSource(d.sourceId,true).fields();
            var count = new BigDecimal(task.get("inspectionQty").toString());
            int version = Integer.parseInt(task.get("version").toString());
            if (reversing) {
                check(legacyValue(count,d.quantity),"请核对原检验任务数量");
                return;
            }
            check(Objects.equals(d.sourceVersion,version) || !creating && count.compareTo(d.quantity)==0,"检验任务已变更，请重新选择");
            d.sourceVersion = version;
            d.quantity = count;
            return;
        }
        if (creating) require("source");
        boolean export = "出口发票".equals(d.kind);
        check((export || "进口费用".equals(d.kind)) && d.sourceId != null && (d.sourceLineId != null)==export,"请选择正确的来源");
        // 按真实单头重新读取行，不信任客户端提供的单价和数量。
        var rows = export ? sales(List.of(d.sourceId),true,1,false,invoiceIds(d),false) : imports(List.of(d.sourceId),true,1);
        var row = rows.stream().filter(r->Objects.equals(r.sourceLineId(),Objects.toString(d.sourceLineId,null))).findFirst().orElse(null);
        if (d.invoiceLineIds != null) {
            var byLine = rows.stream().collect(Collectors.toMap(Source::sourceLineId,item -> item));
            row = mergeInvoice(d,d.invoiceLineIds.stream().map(id -> byLine.get(id.toString())).toList());
            check(row != null,"请选择有权查看、同一出库单、同单位和同价的有效货品行");
        }
        permit(row != null);
        if (reversing) {
            // 旧版统一价票、入库费用可能已在主表舍入，只准匹配原有表头后逆向退出，不重算或改写原值。
            check(row.sourceVersion() != null && (d.sourceVersion == null || row.sourceVersion() >= d.sourceVersion)
                    && legacyValue(row.quantity(),d.quantity) && (!export || legacyValue(row.price(),d.price)),
                    "原单量价已变化，请核对原始记录");
            return;
        }
        check(Objects.equals(row.sourceVersion(),d.sourceVersion) || !creating && row.quantity().compareTo(d.quantity)==0
                && (!export || row.price() != null && d.price != null && row.price().compareTo(d.price)==0),"来源已变化，请重新选单");
        d.sourceVersion = row.sourceVersion();
        d.quantity = row.quantity();
        d.price = row.price();
        check(d.quantity != null && d.quantity.signum()>0,"来源数量须大于零");
        if (creating && export) check(d.price != null && d.price.signum() > 0,"出库原价须大于零，请重新选择货品行");
    }

    /** 旧票预览和逆向核对按原 DECIMAL(20,6) 存储精度比较，不能用于新增、改价或正向审核。 */
    static boolean legacyValue(BigDecimal original, BigDecimal stored) {
        if (original == null || stored == null) return original == stored;
        return original.setScale(6,RoundingMode.HALF_UP).compareTo(stored) == 0;
    }

    /** 只忽略无意义的尾零，禁止通过舍入让原单量价符合票头精度。 */
    private static boolean fits(BigDecimal value, int integer, int fraction) {
        return value.precision() - value.scale() <= integer && value.stripTrailingZeros().scale() <= fraction;
    }

    /** 库存量价可达十位小数，主单不接受存储时会丢失有效位的数量、统一单价和金额。 */
    private static void headerPrecision(TradeFeeEntity doc) {
        check(doc.quantity == null || fits(doc.quantity,14,6),
                "来源合计数量整数最多 14 位、小数最多 6 位，请重新选择可精确开单的来源组合");
        check(doc.price == null || fits(doc.price,14,6),
                "统一计价的出库原价整数最多 14 位、小数最多 6 位，多行可改用分行计价");
        check(doc.declarePrice == null || fits(doc.declarePrice,14,6),"统一申报价整数最多 14 位、小数最多 6 位");
        check(doc.amount == null || doc.amount.signum() > 0 && fits(doc.amount,20,2),
                "开票金额至少一分，整数最多 20 位，请核对价格或拆分开票");
    }

    /** 计算有效占用与申报总额 -> 明确开票精度。 */
    static void calculate(TradeFeeEntity d) {
        boolean invoice = "出口发票".equals(d.kind);
        check((d.feeId == null) == (d.feeAmount == null) && (invoice || d.feeId != null),"费用项目和费用金额须同时填写");
        check(d.feeAmount == null || d.feeAmount.signum() > 0,"费用金额须大于零");
        if (invoice) {
            if (d.invoiceItems == null) {
                // 统一单价票保留旧算法，合计数量后只舍入一次。
                check(d.declarePrice != null && d.declarePrice.signum() > 0,"请填写正数申报价");
                d.amount = d.quantity.multiply(d.declarePrice).setScale(2,RoundingMode.HALF_UP);
            } else {
                check(d.invoiceItems.size() >= 2 && d.invoiceItems.size() <= 50 && d.price == null && d.declarePrice == null,
                        "请核对分行计价明细与单价");
                var first = d.invoiceItems.getFirst();
                d.quantity = BigDecimal.ZERO;
                d.amount = BigDecimal.ZERO;
                for (var row : d.invoiceItems) {
                    check(sameGroup(first,row),"仅同一客户、币种和计量单位的货品行可合票");
                    d.quantity = d.quantity.add(row.quantity());
                    d.amount = d.amount.add(row.amount());
                }
            }
            d.claimKey = "S:"+d.sourceLineId;
        } else {
            check(d.declarePrice == null,"此类单据不能填写申报价");
            d.claimKey = d.sourceId == null ? null : ("进口费用".equals(d.kind) ? "I:" : "Q:")+d.sourceId+":"+d.feeId;
        }
        headerPrecision(d);
    }

    /** 受控数值输入 -> 禁止指数和超精度 -> 为数据库提供无损十进制。 */
    private static BigDecimal decimal(String raw, int scale) {
        if (raw == null) return null;
        check(raw.matches("[0-9]{1,12}([.][0-9]{1,"+scale+"})?"),"金额或价格格式不正确");
        return new BigDecimal(raw);
    }

    /** 校验已锁定的出库价与申报价 -> 差异时验证事由查看权和非空说明。 */
    static void checkPrice(TradeFeeEntity d, boolean canReadReason) {
        if (d.invoiceItems != null) {
            // 不能用主单事由抵消缺失的逐行价差说明。
            for (var row : d.invoiceItems) {
                if (row.price().compareTo(row.declarePrice()) == 0) continue;
                permit(canReadReason);
                check(StringUtils.isNotBlank(row.remark()),"存在申报价与出库价不同的货品行，请逐行填写差异说明");
            }
            return;
        }
        check(d.price != null && d.price.signum()>0,"缺少有效出货单价");
        check(d.declarePrice != null && d.declarePrice.signum()>0,"请填写正数申报价");
        if (d.price.compareTo(d.declarePrice)!=0) {
            permit(canReadReason);
            check(StringUtils.isNotBlank(d.remark),"申报价与出库价不同，请先填写差异说明");
        }
    }

    /** 只合并授权且实际提交的字段 -> 数值或差异说明变化撤销原核价。 */
    private void patch(TradeFeeEntity d, Map<String,String> values, boolean add) {
        // 主键和版本由 DTO 独立接收，来源在创建后不可替换。
        for (var item : values.entrySet()) {
            String key = item.getKey();
            permit((EDIT.contains(key) || add && (ROUTE.contains(key) || Set.of("kind","sourceId","sourceLineId").contains(key)))
                    && view(key) && fields.canEdit(add ? R+"Create" : R,key));
            String value = StringUtils.trimToNull(item.getValue());
            if (key.endsWith("Id")) {
                check(value == null || value.matches("[1-9][0-9]{0,18}") && new BigDecimal(value).compareTo(BigDecimal.valueOf(Long.MAX_VALUE))<=0,
                        "引用标识无效");
                new BeanWrapperImpl(d).setPropertyValue(key,value == null ? null : Long.valueOf(value));
            } else if ("declarePrice".equals(key)) {
                if (!add) require("refresh");
                d.declarePrice = decimal(value,6);
                d.verified = false;
            } else if ("feeAmount".equals(key)) d.feeAmount = decimal(value,2);
            else {
                check(value == null || value.length() <= ("remark".equals(key) ? 500 : 100),"凭证或事由超长");
                new BeanWrapperImpl(d).setPropertyValue(key,value);
            }
        }
    }

    /** 在公司费用档案中按方向核验项目 -> 防止越类和停用后继续新增。 */
    private void reference(TradeFeeEntity d) {
        if (d.feeId == null) return;
        permit(canFee() && view("feeAmount"));
        RequestUtil.requireOpenRoute("GET /openapi/basic/trade/{id}");
        String kind = switch (d.kind) {
            case "进口费用" -> "进口费用";
            case "出口发票" -> "出口费用";
            default -> "外贸费用";
        };
        trades.getObject().reference(d.feeId,kind);
        if (d.departurePortId != null) {
            permit(view("departurePortId","arrivalPortId","voyage","volume","totalVolume","allocationTotal","allocationNumber"));
            for (Long port : List.of(d.departurePortId,d.arrivalPortId).stream().sorted().toList()) {
                trades.getObject().reference(port,"港口");
            }
        }
    }

    /** 上传与实际建档共用部门范围。 */
    private Long department() {
        var id = RequestUtil.getRequestUser().getDepartmentId();
        var scope = resolver.resolve(SCOPE);
        permit(id != null && switch (scope.kind()) {
            case ALL,SELF,SELF_OR_DEPARTMENTS -> true;
            case DEPARTMENTS -> scope.departmentIds().contains(id);
            default -> false;
        });
        return id;
    }

    /** 累计体积按分四舍五入，再取相邻差；避免逐行取整后尾差吞掉末批费用。 */
    static List<BigDecimal> shares(BigDecimal amount, List<Allocation> items) {
        var total = items.stream().map(Allocation::volume).reduce(BigDecimal.ZERO,BigDecimal::add);
        var result = new ArrayList<BigDecimal>();
        BigDecimal cumulative = BigDecimal.ZERO;
        BigDecimal allocated = BigDecimal.ZERO;
        for (var item : items) {
            cumulative = cumulative.add(item.volume());
            var target = amount.multiply(cumulative).divide(total,2,RoundingMode.HALF_UP);
            var share = target.subtract(allocated);
            check(share.signum() > 0,"分摊后存在不足一分的批次，请核对体积与费用总额");
            result.add(share);
            allocated = target;
        }
        return result;
    }

    /** 按入库主键排序锁定所有来源，逐批复查仓库和版本，在同一事务生成独立审批单据。 */
    private String allocate(TradeFeeEntity base, TradeFeeUpdateDTO input) {
        require("source");
        permit(view("sourceId","number","volume","allocationNumber","allocationTotal","totalVolume")
                && fields.canEdit(R+"Create","sourceId") && fields.canEdit(R+"Create","volume"));
        check(base.voyage != null && base.departurePortId != null && base.arrivalPortId != null
                && !base.departurePortId.equals(base.arrivalPortId),"请填写船名航次或航班，起运港与到达港不能相同");
        check(base.feeId != null && base.feeAmount != null && base.feeAmount.signum() > 0,"请填写进口费用项目和正数总额");
        var items = input.getAllocations().stream().sorted(Comparator.comparing(Allocation::sourceId)).toList();
        var ids = items.stream().map(Allocation::sourceId).distinct().toList();
        check(items.size() == ids.size(),"同一入库批次不可重复分摊");
        var amounts = shares(base.feeAmount,items);
        var origins = imports(ids,true,1).stream().collect(Collectors.toMap(Source::sourceId,row -> row));
        permit(origins.size() == ids.size());
        base.totalVolume = items.stream().map(Allocation::volume).reduce(BigDecimal.ZERO,BigDecimal::add);
        base.allocationTotal = base.feeAmount;
        reference(base);
        Long first = null;
        for (int index = 0; index < items.size(); index++) {
            var item = items.get(index);
            var row = origins.get(item.sourceId().toString());
            check(row != null && item.sourceVersion().equals(row.sourceVersion()) && row.quantity() != null
                    && row.quantity().signum() > 0,"入库批次已变化，请重新选择");
            var doc = new TradeFeeEntity();
            BeanUtils.copyProperties(base,doc);
            doc.sourceId = item.sourceId();
            doc.sourceVersion = item.sourceVersion();
            doc.quantity = row.quantity();
            doc.volume = item.volume();
            doc.feeAmount = amounts.get(index);
            calculate(doc);
            doc.number = numbers.generateOrderNo(BizOrderTypeEnum.FINANCE_TRADE_FEE);
            if (index == 0) base.allocationNumber = doc.number;
            doc.allocationNumber = base.allocationNumber;
            design.validateRequired(R,doc,null);
            persist(doc,null);
            design.save(R,doc.id,input.getExtensions(),true);
            audit(doc,"add",null);
            if (index == 0) first = doc.id;
        }
        return first.toString();
    }

    /** 依赖路由可以继续限制主票资源，在写入前按最终交集重验已提交字段和动作。 */
    private void recheckOpenInvoice(TradeFeeEntity doc, TradeFeeUpdateDTO input, boolean add, String action) {
        if (RequestUtil.getOpenAccount() == null || !"出口发票".equals(doc.kind)) return;
        permit(view("kind","status") && canSource(true) && (doc.invoiceItems == null || canItemize()));
        if (doc.invoiceLineIds != null) permit(inventory.getObject().authorized(sale,"unit"));
        if (doc.feeId != null) permit(canFee() && view("feeAmount"));
        if (input != null) {
            String target = add ? R+"Create" : R;
            for (var key : input.getValues().keySet()) permit(view(key) && fields.canEdit(target,key));
            if (input.getSourceLineIds() != null) permit(fields.canEdit(target,"sourceLineId"));
            if (input.getAttachments() != null) permit(view("attachments") && fields.canEdit(target,"attachments"));
            if (input.getInvoiceItems() != null) authorizeItems(input.getInvoiceItems(),add);
            return;
        }
        permit(view("declarePrice","amount","verified"));
        if ("refresh".equals(action)) permit(fields.canEdit(R,"declarePrice"));
        if ("reject".equals(action)) permit(view("reason") && fields.canEdit(R,"reason"));
        if (Set.of("verify","submit","approve").contains(action)) checkPrice(doc,view("remark"));
    }

    /** 校验建档范围或锁原单版本 -> 复核原始业务 -> 生成单号并保存扩展和审计。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String save(TradeFeeUpdateDTO input, boolean add) {
        require(add ? "add":"update");
        permit(view("kind","status"));
        check(add ? input.getId()==null && input.getVersion()==null
                : input.getId()!=null && input.getVersion()!=null && input.getSourceVersion()==null,"请核对主键和版本");
        var old = add ? null : read(input.getId(),true);
        var d = new TradeFeeEntity();
        if (add) {
            // 只由登录人决定部门和建档权限。
            d.departmentId = department();
            d.version = 0;
            d.deleted = false;
            d.status = "草稿";
            d.verified = false;
            d.sourceVersion = input.getSourceVersion();
        } else {
            check(OPEN.contains(old.status) && Objects.equals(old.version,input.getVersion()),"仅当前草稿或已退回记录可修改");
            if (old.feeId != null) permit(canFee() && view("feeAmount"));
            BeanUtils.copyProperties(old,d);
        }
        // 未提交值沿用锁定快照，不能从客户端改写主键或审计列。
        if (!add && old.allocationNumber != null) {
            check(Collections.disjoint(input.getValues().keySet(),Set.of("feeId","feeAmount")),"分摊后的项目和金额不可直接更改");
        }
        patch(d,input.getValues(),add);
        checkMode(d,input,add);
        if (input.getSourceLineIds() != null) {
            check(add && "出口发票".equals(d.kind) && d.sourceLineId == null && d.sourceId != null,
                    "合票仅限新增出口发票，不能与单行同时提交");
            permit(view("sourceLineId") && fields.canEdit(R+"Create","sourceLineId"));
            d.invoiceLineIds = input.getSourceLineIds().stream().distinct().sorted().toList();
            check(d.invoiceLineIds.size() == input.getSourceLineIds().size(),"同一货品行不可重复开票");
            d.sourceLineId = d.invoiceLineIds.getFirst();
        }
        if (input.getAllocations() != null) {
            check(add && "进口费用".equals(d.kind) && d.sourceId == null && d.sourceLineId == null
                    && d.sourceVersion == null && input.getAttachments() == null,"仅新增进口费用可分摊，请在生成各单后上传凭据");
            return allocate(d,input);
        }
        check(Collections.disjoint(input.getValues().keySet(),ROUTE),"航次与港口只用于新增分摊");
        if (input.getAttachments() != null) {
            permit(view("attachments") && fields.canEdit(add ? R+"Create" : R,"attachments"));
            check(new HashSet<>(input.getAttachments()).size() == input.getAttachments().size(),"请勿重复上传同一凭据");
            d.attachmentIds = List.copyOf(input.getAttachments());
        }
        origin(d,add,input.getInvoiceItems(),false);
        if (!add && "出口发票".equals(d.kind) && !Objects.equals(old.remark,d.remark)
                && d.price != null && d.declarePrice != null && d.price.compareTo(d.declarePrice)!=0) {
            d.verified = false;
        }
        if (add && "出口发票".equals(d.kind) && d.invoiceItems == null && !input.getValues().containsKey("declarePrice")) d.declarePrice = d.price;
        calculate(d);
        reference(d);
        recheckOpenInvoice(d,input,add,null);
        design.validateRequired(R,d,old);
        if (add) d.number = numbers.generateOrderNo(BizOrderTypeEnum.FINANCE_TRADE_FEE);
        persist(d,add ? null : old.status);
        bind(d,old);
        design.save(R,d.id,input.getExtensions(),add);
        audit(d,add ? "add":"update",add ? null : old.status);
        return d.id.toString();
    }

    /** 会话复核 -> 单据、状态、范围和版本共同约束更新 -> 唯一索引拦截重复占用。 */
    private void persist(TradeFeeEntity d, String previous) {
        RequestUtil.verifyCurrentSession();
        if (d.claimKey != null && "出口发票".equals(d.kind)) {
            // 所有开票路径在 origin 中已锁住同一出库单。按实际有效行检查单开与合开的交叉占用。
            check(claimed(invoiceIds(d),d.id).isEmpty(),"所选货品行已开票，请刷新后重选");
        } else if (d.claimKey != null) {
            check(!dao.exists(Wrappers.lambdaQuery(TradeFeeEntity.class).eq(TradeFeeEntity::getClaimKey,d.claimKey)
                    .ne(d.id!=null, TradeFeeEntity::getId,d.id)),"货品已开票或此入库费用已申请");
        }
        if (previous == null) {
            check(dao.insert(d)==1,"进出口财务单据创建失败");
            syncInvoiceClaims(d,true);
            return;
        }
        var q = Wrappers.lambdaUpdate(TradeFeeEntity.class).eq(TradeFeeEntity::getId,d.id).eq(TradeFeeEntity::getStatus,previous);
        check(dao.update(d,scopes.update(q,SCOPE,TradeFeeEntity::getDepartmentId))==1,"版本或状态已变化，请刷新");
        syncInvoiceClaims(d,false);
    }

    /** 发票写入成功后，同一事务逐行核对数据库占用。冲突或不完整时回滚整张发票和下游费用。 */
    void syncInvoiceClaims(TradeFeeEntity doc, boolean add) {
        if (!"出口发票".equals(doc.kind)) return;
        var expected = invoiceIds(doc);
        if (add) {
            try {
                check(dao.reserveInvoiceLines(doc.id,expected) == expected.size(),"出库货品行已变化，无法完整开票");
            } catch (DuplicateKeyException duplicate) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR,"所选货品行已开票，请刷新后重选");
            }
            return;
        }
        // 来源在创建后禁止调整，连非首行也必须与真实占用逐一相符。
        check(expected.equals(dao.lockInvoiceLines(doc.id)),"发票来源占用不一致，请核对后再操作");
        if ("已作废".equals(doc.status)) {
            check(dao.releaseInvoiceLines(doc.id) == expected.size(),"出库货品行未全部释放，作废已取消");
        }
    }

    /** 校验明确的审批层级 -> 限制退回、撤回与逆向必须逐级执行。 */
    static String next(String kind, String status, String action) {
        boolean apply = "费用申请".equals(kind);
        boolean invoice = "出口发票".equals(kind);
        boolean submitted = "已提交".equals(status);
        boolean approved = "已审核".equals(status);
        // 审批状态只能由固定动作推导，退回后允许重新提交。
        String target = switch (action) {
            case "submit" -> OPEN.contains(status) ? "已提交" : null;
            case "withdraw" -> submitted ? "草稿" : null;
            case "approve" -> submitted && !apply ? "已审核" : null;
            case "unapprove" -> approved && !apply ? "已提交" : null;
            case "finance" -> approved && !invoice && !apply ? "已财审" : null;
            case "unfinance" -> "已财审".equals(status) && !apply && !invoice ? "已审核" : null;
            case "confirm" -> apply && submitted ? "已确认" : null;
            case "unconfirm" -> apply && "已确认".equals(status) ? "已提交" : null;
            case "reject" -> submitted || "进口费用".equals(kind) && approved ? "已退回" : null;
            case "verify","refresh" -> invoice && OPEN.contains(status) ? status : null;
            case "convert" -> (invoice && approved || "已财审".equals(status) || "已确认".equals(status)) ? status : null;
            case "void" -> OPEN.contains(status) ? "已作废" : null;
            default -> null;
        };
        check(target != null,"当前单据类别或审批状态不允许此操作");
        return target;
    }

    /** 锁原单 -> 复核明细来源和计价 -> 同事务生成或撤销异常费用草稿。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String review(TradeFeeUpdateDTO.Review input, String action) {
        require(action);
        permit(view("kind","status"));
        var d = read(input.id(),true);
        check(Objects.equals(d.version,input.version()),"单据已变化，请刷新");
        String previous = d.status;
        String target = next(d.kind,previous,action);
        origin(d,false,null,Set.of("void","withdraw","reject","unapprove","unfinance","unconfirm").contains(action));
        headerPrecision(d);
        boolean invoice = "出口发票".equals(d.kind);
        if (invoice) permit(view("declarePrice","amount","verified"));
        // 可兼容已核价但历史说明失效的旧单，提交及审核均重验当前内容。
        if (invoice && Set.of("verify","submit","approve").contains(action)) {
            if (!"verify".equals(action)) check(Boolean.TRUE.equals(d.verified),"请先核价");
            checkPrice(d,view("remark"));
        }
        if (d.feeId != null) permit(canFee() && view("feeAmount"));
        if (Set.of("approve","finance","submit","confirm","convert").contains(action)) reference(d);
        switch (action) {
            case "refresh" -> {
                permit(fields.canEdit(R,"declarePrice"));
                if (d.invoiceItems != null) updateItems(d,List.of(),true);
                else d.declarePrice = d.price;
                d.verified = false;
                calculate(d);
            }
            case "verify" -> {
                check(!d.verified,"当前价格已复核");
                d.verified = true;
            }
            case "reject" -> {
                permit(view("reason") && fields.canEdit(R,"reason"));
                if ("已审核".equals(previous)) require("finance");
                d.reason = StringUtils.trimToNull(input.reason());
                check(d.reason!=null,"请填写退回原因");
            }
            case "submit" -> {
                if ("费用申请".equals(d.kind)) {
                    permit(view("remark"));
                    check(StringUtils.isNotBlank(d.remark),"请填写申请事由");
                }
                d.reason = null;
            }
            case "confirm" -> {
                permit(view("voucher"));
                check(StringUtils.isNotBlank(d.voucher),"请先补齐凭证编号");
            }
            case "approve" -> {
                if (invoice && d.feeId != null && Boolean.TRUE.equals(automation.getObject().get(AUTO))) convert(d,input);
            }
            case "convert" -> convert(d,input);
            case "unconfirm","unapprove","unfinance" -> release(d);
            case "void" -> d.claimKey = null;
            default -> { /* 撤回、财审仅变更状态。 */ }
        }
        recheckOpenInvoice(d,null,false,action);
        d.status = target;
        persist(d,previous);
        audit(d,action,previous);
        return d.id.toString();
    }

    /** 复核目标新增权限与目标业务对象 -> 只创建应付异常费用草稿。 */
    private void convert(TradeFeeEntity d, TradeFeeUpdateDTO.Review input) {
        require("convert");
        RequestUtil.requireOpenRoute("PUT /openapi/finance/tradefee/reviews/convert");
        RequestUtil.requireOpenRoute("POST /openapi/finance/payableexpense");
        permit(view("feeAmount","number","expenseId","expenseNumber"));
        check(d.expenseId==null && d.feeAmount!=null,"没有可转费用或已经生成异常费用");
        check(input.partnerId()!=null && input.currencyId()!=null && input.exchangeRate()!=null && input.subjectId()!=null,
                "请填写转费用的供应商、币种、汇率及科目");
        // 目标的来源权限、有效性、金额精度、往来及字段必填沿用现有财务服务。
        var service = finance.getObject();
        service.require(payableexpense,"add");
        permit(service.authorized(payableexpense,"number"));
        var body = new FinanceUpdateDTO();
        body.put("date",DateUtil.today().toString());
        body.put("partnerType","SUPPLIER");
        body.put("partnerId",input.partnerId().toString());
        body.put("currencyId",input.currencyId().toString());
        body.put("exchangeRate",input.exchangeRate().toPlainString());
        var line = new FinanceUpdateDTO.Item();
        line.put("subjectId",input.subjectId().toString());
        line.put("amount",d.feeAmount.toPlainString());
        line.put("reason","进出口费用");
        body.setLines(List.of(line));
        d.expenseId = Long.valueOf(service.save(payableexpense,body,true));
    }

    /** 锁定目标并核验原单权限 -> 仅允许撤销原始草稿，已用单据先处理下游。 */
    private void release(TradeFeeEntity d) {
        if (d.expenseId == null) return;
        require("convert");
        RequestUtil.requireOpenRoute("GET /openapi/finance/payableexpense/{id}");
        permit(view("expenseId","expenseNumber"));
        var service = finance.getObject();
        service.require(payableexpense,"query");
        permit(service.authorized(payableexpense,"number") && service.authorized(payableexpense,"status"));
        var q = Wrappers.lambdaQuery(FinanceDocument.class).eq(FinanceDocument::getId,d.expenseId)
                .eq(FinanceDocument::getKind,payableexpense.name());
        var row = documents.selectOne(scopes.query(q,payableexpense.scope,FinanceDocument::getDepartmentId).last("FOR UPDATE"));
        permit(row!=null);
        if ("DRAFT".equals(row.status)) {
            check(row.version==0,"关联费用草稿已修改，请先核实并作废目标");
            RequestUtil.requireOpenRoute("POST /openapi/finance/payableexpense/transitions/void");
            service.transition(payableexpense,"void",new FinanceUpdateDTO.Transition(row.id,row.version));
        } else check(Set.of("REVERSED","VOID").contains(row.status),"请先冲销或作废关联异常费用");
        d.expenseId = null;
    }

    /** 通过单据范围与审计权限 -> 只显示操作和时间。 */
    public List<TradeFeeVO.History> history(Long id) {
        require("history");
        permit(granted("support:dataChangeLog:query") && view("status"));
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.FINANCE_TRADE_FEE_VALUE);
        query.setTargetDataId(read(id,false).id);
        return logs.queryByTarget(new Page<>(1,100,false),query).stream()
                .map(item -> new TradeFeeVO.History(item.getOccurTime(),item.getOperation())).toList();
    }

    /** 仅冻结系统状态、版本和动作 -> 事务完成后异步发送。 */
    private void audit(TradeFeeEntity d,String action,String previous) {
        var changes = new ArrayList<AuditFieldChange>();
        if (!Objects.equals(previous,d.status)) changes.add(AuditFieldChange.builder().field("status").label("状态")
                .before(previous).after(d.status).build());
        changes.add(AuditFieldChange.builder().field("version").label("版本")
                .before(previous == null ? null : Integer.toString(d.version-1)).after(d.version.toString()).build());
        String title = ACTIONS.get(action)+"进出口财务单据";
        var source = RequestUtil.getOpenAccount()==null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var operation = previous==null ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE;
        var event = new DataChangeAuditEventCommand(AuditContextHolder.get(),d.id,DataChangeLogBusinessTypeEnum.FINANCE_TRADE_FEE_VALUE,
                operation.getValue(),source.getValue(),null,title,null,null,null,null,title,changes);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 事务已提交 -> 发送受限审计摘要。 */
            @Override public void afterCommit() {
                publisher.publish(event);
            }
        });
    }

    /** 逐行导出已授权的申报信息，价差说明另列，避免暴露内部主键及超长单元格。 */
    static String itemText(List<Source> items, boolean remarks) {
        if (items == null) return "";
        var lines = new StringJoiner("\n");
        for (int i = 0; i < items.size(); i++) {
            var row = items.get(i);
            String prefix = (i + 1)+" · ";
            if (remarks) {
                if (StringUtils.isNotBlank(row.remark())) lines.add(prefix+row.remark());
            } else {
                lines.add(prefix+row.sourceNumber()+" "+row.quantity().toPlainString()+row.unit()+" "+row.currencyCode()
                        +" 原价 "+row.price().toPlainString()+" 申报价 "+row.declarePrice().toPlainString()
                        +" 金额 "+row.amount().toPlainString());
            }
        }
        return lines.toString();
    }

    /** 先按字段查看权建立单头目录 -> 逐行明细另行核实原单及币种授权 -> 返回有序的列名。 */
    private LinkedHashMap<String,String> reportTitles() {
        // 不导出内部引用主键，名称继续按授权投影。
        var titles = new LinkedHashMap<String,String>();
        if (view("number")) titles.put("number","单号");
        if (view("kind")) titles.put("kind","业务类型");
        if (view("status")) titles.put("status","状态");
        if (view("sourceNumber")) titles.put("sourceNumber","来源单号");
        if (view("goods")) titles.put("goods","货品或批次");
        if (view("quantity")) titles.put("quantity","来源数量");
        if (view("price")) titles.put("price","出库价");
        if (view("declarePrice")) titles.put("declarePrice","申报价");
        if (view("amount")) titles.put("amount","开票金额");
        if (view("sourceLineId") && canSource(true) && canItemize()) {
            titles.put("invoiceItems","分行计价明细");
            if (view("remark")) titles.put("itemRemarks","逐行差异说明");
        }
        if (view("verified")) titles.put("verified","已核价");
        if (view("feeName")) titles.put("feeName","费用名称");
        if (view("feeAmount")) titles.put("feeAmount","费用金额");
        if (view("voucher")) titles.put("voucher","凭证编号");
        if (view("allocationNumber","number")) titles.put("allocationNumber","分摊批号");
        if (view("voyage")) titles.put("voyage","船名航次或航班");
        if (view("departurePortId")) titles.put("departurePortName","起运港");
        if (view("arrivalPortId")) titles.put("arrivalPortName","到达港");
        if (view("volume")) titles.put("volume","本批体积（立方米）");
        if (view("totalVolume","volume")) titles.put("totalVolume","总体积（立方米）");
        if (view("allocationTotal","feeAmount")) titles.put("allocationTotal","分摊前总额");
        if (view("remark")) titles.put("remark","事由");
        if (view("reason")) titles.put("reason","退回原因");
        if (view("expenseNumber")) titles.put("expenseNumber","异常费用单号");
        if (view("createTime")) titles.put("createTime","创建时间");
        if (view("updateTime")) titles.put("updateTime","更新时间");
        return titles;
    }

    /** 按完整条件分批查询 -> 合并静态与公司动态列 -> 由统一组件导出。 */
    public FinanceExcelVO export(TradeFeeQueryDTO query) {
        require("export");
        // 导出与打印共用单头查看权和列名，两者操作权限独立。
        var titles = reportTitles();
        // 单头只导出公司发布上表且当前有权查看的扩展列。
        var dynamic = PageWorkbook.reportColumns(design.schema(R));
        dynamic.forEach(v->titles.put("ext:"+v.field().code(),v.field().name()));
        permit(!titles.isEmpty());
        var rows = new ArrayList<Map<String,String>>();
        for (int i=1;;i++) {
            // 复用列表投影，避免把来源实体直接交给工作簿。
            var batch = dao.selectPage(new Page<>(i,200,false),filter(query,false)).getRecords();
            for (var v : project(batch)) {
                var cells = new HashMap<String,String>();
                var bean = new BeanWrapperImpl(v);
                for (String key : titles.keySet()) {
                    if (key.startsWith("ext:")) continue;
                    if ("invoiceItems".equals(key) || "itemRemarks".equals(key)) {
                        cells.put(key,itemText(v.invoiceItems,"itemRemarks".equals(key)));
                        continue;
                    }
                    var value = bean.getPropertyValue(key);
                    cells.put(key,value instanceof Boolean b ? b ? "是":"否" : Objects.toString(value,""));
                }
                if (v.extensions!=null) dynamic.forEach(col->cells.put("ext:"+col.field().code(),
                        PageWorkbook.reportText(col,v.extensions.getOrDefault(col.field().code(),List.of()))));
                rows.add(cells);
            }
            if (batch.size()<200) break;
        }
        var columns = new ArrayList<ExcelUtil.DynamicColumn>();
        titles.forEach((key,name)->columns.add(new ExcelUtil.DynamicColumn(name,rows.stream().<Object>map(r->r.get(key)).toList())));
        return new FinanceExcelVO(rows,columns);
    }
}

package com.diluxue.diplus.boot.module.business.product.label.service;

import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.business.product.item.service.SkuArchiveReferences;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductBarcodeVO;
import com.diluxue.diplus.boot.module.business.product.label.dao.ProductLabelDao;
import com.diluxue.diplus.boot.module.business.product.label.dao.ProductLabelLineDao;
import com.diluxue.diplus.boot.module.business.product.label.domain.dto.ProductLabelAddDTO;
import com.diluxue.diplus.boot.module.business.product.label.domain.dto.ProductLabelQueryDTO;
import com.diluxue.diplus.boot.module.business.product.label.domain.dto.ProductLabelUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.label.domain.entity.ProductLabelEntity;
import com.diluxue.diplus.boot.module.business.product.label.domain.entity.ProductLabelLineEntity;
import com.diluxue.diplus.boot.module.business.product.label.domain.vo.ProductLabelVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 条码打印单保存、清量、审撤和模拟出签，不连接打印设备。
 *
 * @author Codex
 * @since 2026/12/29
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ProductLabelService extends ServiceImpl<ProductLabelDao, ProductLabelEntity> implements PageRecords.ReferenceSource {
    @Resource
    private SkuArchiveReferences skuArchiveReferences;

    /** 单头字段及明细组。 */
    private static final String MAIN = "productLabel";
    /** 打印行独立字段。 */
    private static final String LINE = "productLabelLine";
    /** 只允许打印单归属部门或本人范围内的写操作。 */
    private static final DataScopeTypeEnum SCOPE = DataScopeTypeEnum.PRODUCT_LABEL;
    private final ProductLabelLineDao lines;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final BizNoUtil numbers;
    private final AuditEventPublisher publisher;
    private final DataChangeLogDao logs;

    /** 授权动作及审核前置状态。 */
    @RequiredArgsConstructor
    public enum Action {
        /** 审核。 */
        APPROVE("审核", false),
        /** 撤审。 */
        REVOKE("撤审", true),
        /** 草稿清量。 */
        CLEAR("清量", false),
        /** 草稿删除。 */
        REMOVE("删除", false),
        /** 审核后的首次模拟。 */
        PRINT("模拟打印", true),
        /** 本审核周期内再次模拟。 */
        REPRINT("模拟重打", true);

        /** 审计动作。 */
        private final String title;
        /** 原单应处于的审核状态。 */
        private final boolean approved;
    }

    /**
     * 校验打印单及条码来源，保留可供操作人纠正的业务提示。
     * 执行流程为判断校验结果 -> 通过时继续，失败时记录拒绝原因并抛出参数异常让原事务回滚。
     * @param ok 本次单据、来源或状态约束是否满足
     * @param message 供操作人纠正的固定提示
     * @throws BusinessException 校验失败时携带参数错误码
     */
    private static void check(boolean ok, String message) {
        if (!ok) {
            // 仅记录固定业务提示，避免输出条码和原单内容。
            log.error("条码打印单 - 校验失败, 原因: {}", message);
            // 显式提供业务码，使输入错误和状态冲突按业务拒绝返回。
            throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
        }
    }

    /** 统一无权提示，避免探测主键。 */
    private static void permit(boolean ok) {
        if (!ok) throw new BusinessException(UserErrorCode.NO_PERMISSION, "请检查打印单、款号和条码的字段及数据范围");
    }

    /** 新增和修改分别校验，禁止写入不可见列。 */
    private void writable(String resource, boolean create, String key) {
        // 独立授予填写权不能绕过查看权。
        permit(fields.canView(resource, key));
        fields.requireEdit(create ? resource + "Create" : resource, key);
    }

    /** 主表只按打印单字段计数，来源数据只在详情复核后展示。 */
    public PageResult<ProductLabelVO> queryPage(ProductLabelQueryDTO query) {
        // 限制所有非白名单排序。
        query.setSortItemList(null);
        PageUtil.validateHeaders(query);
        var q = Wrappers.lambdaQuery(ProductLabelEntity.class);
        PageUtil.applyHeaders(query, q, Map.of("number", ProductLabelEntity::getNumber, "date", ProductLabelEntity::getDate,
                "approved", ProductLabelEntity::getApproved, "remark", ProductLabelEntity::getRemark,
                "printed", ProductLabelEntity::getPrinted, "printCount", ProductLabelEntity::getPrintCount,
                "createTime", ProductLabelEntity::getCreateTime, "updateTime", ProductLabelEntity::getUpdateTime));
        if (query.getNumber() != null && !query.getNumber().isBlank()) {
            // 模糊匹配按字面处理，避免通配符扩宽结果。
            permit(fields.canView(MAIN, "number"));
            q.like(ProductLabelEntity::getNumber, query.getNumber().strip().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_"));
        }
        if (query.getApproved() != null) {
            permit(fields.canView(MAIN, "approved"));
            q.eq(ProductLabelEntity::getApproved, query.getApproved());
        }
        // 扩展筛选在分页之前进入数据库。
        design.restrict(q, MAIN, query.getExtensionFilter());
        q.orderByDesc(ProductLabelEntity::getCreateTime, ProductLabelEntity::getId);
        var page = super.page(PageUtil.<ProductLabelEntity>convert2PageQuery(query), scopes.read(q, SCOPE, ProductLabelEntity::getDepartmentId));
        // 批量取扩展值。
        var rows = page.getRecords().stream().map(ProductLabelService::header).toList();
        design.fill(MAIN, rows);
        return PageUtil.convert2PageResult(page, rows);
    }

    /** 转换当前单头，明细不参与列表计数或筛选。 */
    private static ProductLabelVO header(ProductLabelEntity doc) {
        var result = new ProductLabelVO();
        BeanUtils.copyProperties(doc, result);
        return result;
    }

    /** 读取可见记录；写入时用原范围锁定整单并核验版本。 */
    private ProductLabelEntity read(Long id, Integer version) {
        var q = Wrappers.lambdaQuery(ProductLabelEntity.class).eq(ProductLabelEntity::getId, id);
        // 关联人员额外查看权限只适用于读。写入先按原范围收敛再锁定打印单。
        var doc = super.getOne(version == null ? scopes.read(q, SCOPE, ProductLabelEntity::getDepartmentId)
                : scopes.query(q, SCOPE, ProductLabelEntity::getDepartmentId).last("FOR UPDATE"));
        permit(doc != null);
        check(version == null || version.equals(doc.getVersion()), "打印单已变化，请刷新");
        return doc;
    }

    /** 明细仅通过已验权主键读取。 */
    private List<ProductLabelLineEntity> items(Long id) {
        return lines.selectList(Wrappers.lambdaQuery(ProductLabelLineEntity.class)
                .eq(ProductLabelLineEntity::getLabelId, id).orderByAsc(ProductLabelLineEntity::getId));
    }

    /** 复核开放应用来源、普通操作范围和启用状态，批量锁定本次全部条码。 */
    private Map<Long, ProductBarcodeVO> sources(List<ProductLabelLineEntity> rows, boolean active, boolean write) {
        RequestUtil.requireOpenRoute("GET /openapi/product/barcode/{id}");
        permit(fields.canView("productItem", "skus"));
        if (write) {
            // 状态和条码均是决定允许操作的原始依据。
            permit(fields.canView(MAIN, "lines") && fields.canView(LINE, "skuId")
                    && fields.canView(LINE, "barcode") && fields.canView("productBarcode", "barcode"));
            if (active) permit(fields.canView("productBarcode", "barcodeApprovedFlag")
                    && fields.canView("productBarcode", "disabledFlag"));
        }
        // 不重复读取相同的规格。无权或缺失时整单拒绝。
        var ids = rows.stream().map(ProductLabelLineEntity::getSkuId).distinct().sorted().toList();
        check(!ids.isEmpty() && ids.size() == rows.size(), "请选择条码且同一规格不能重复");
        var scope = write ? resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM) : resolver.read(DataScopeTypeEnum.PRODUCT_ITEM);
        // 有品牌分组时同时检查品牌查询、字段、启用状态和普通范围。
        var brands = active && fields.canView("productItem", "brands") && fields.canView("productBrand", "name")
                && fields.canView("productBarcode", "itemBrandId") && StpAdminUtil.hasPermission("product:brand:query")
                ? resolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND) : null;
        var result = lines.sources(ids, scope, brands, active, write).stream()
                .collect(Collectors.toMap(ProductBarcodeVO::getId, Function.identity()));
        if (write) RequestUtil.verifyCurrentSession();
        check(result.size() == ids.size(), "条码不在授权范围、已失效或未审核，请刷新后重选");
        if (active) for (var row : rows) {
            // 已保存行允许无关价格变化，实际条码变化必须重新选码。
            var sku = result.get(row.getSkuId());
            if (row.getId() == null) {
                check(sku.getVersion().equals(row.getSkuVersion()), "条码版本已变化，请重新选码");
                row.setBarcode(sku.getBarcode());
            } else check(sku.getBarcode().equals(row.getBarcode()), "来源条码已变化，请移除后重新选码");
        }
        return result;
    }

    /** 明细导入和导出均排除本人关联额外查看范围。 */
    public ProductLabelVO workbook(Long id, boolean writing) {
        permit(fields.canView(MAIN, "lines"));
        var q = Wrappers.lambdaQuery(ProductLabelEntity.class).eq(ProductLabelEntity::getId, id);
        var doc = super.getOne(scopes.query(q, SCOPE, ProductLabelEntity::getDepartmentId));
        permit(doc != null);
        if (writing) {
            writable(MAIN, false, "lines");
            permit(fields.canView(MAIN, "approved"));
            check(!doc.getApproved(), "已审核打印单不能导入动态列");
        }
        // 原单读取与模板版本不一致时拒绝导入或导出。
        var row = queryDetail(id);
        check(doc.getVersion().equals(row.getVersion()), "打印单已变化，请刷新");
        return row;
    }

    /** 读取当前单据和授权条码投影。 */
    public ProductLabelVO queryDetail(Long id) {
        var doc = read(id, null);
        var result = header(doc);
        design.fill(MAIN, List.of(result));
        // 仅在原单范围内展示最近操作，状态、次数和时间均须可见。
        if (fields.canView(MAIN, "updateTime") && fields.canView(MAIN, "approved") && fields.canView(MAIN, "printCount")
                && StpAdminUtil.hasPermission("support:dataChangeLog:query")) {
            var history = new DataChangeLogQueryDTO();
            history.setTargetDataId(id);
            history.setBusinessType(DataChangeLogBusinessTypeEnum.PRODUCT_LABEL_VALUE);
            result.setHistory(logs.queryByTarget(new Page<>(1, 50, false), history).stream()
                    .map(entry -> new ProductLabelVO.History(entry.getOccurTime(), entry.getOperation())).toList());
        }
        if (!fields.canView(MAIN, "lines")) return result;
        var stored = items(id);
        var source = sources(stored, false, false);
        var visible = new ArrayList<ProductLabelVO.Line>();
        for (var row : stored) {
            // 不拷贝来源内部标识和其他规格资料。
            var sku = source.get(row.getSkuId());
            var target = new ProductLabelVO.Line();
            target.setId(row.getId());
            if (fields.canView(LINE, "quantity")) target.setQuantity(row.getQuantity());
            if (fields.canView(LINE, "skuId")) {
                target.setSkuId(row.getSkuId());
                target.setSkuVersion(row.getSkuVersion());
            }
            if (fields.canView(LINE, "barcode") && fields.canView("productBarcode", "barcode")) target.setBarcode(row.getBarcode());
            if (visible("itemCode", "itemId", "code")) target.setItemCode(sku.getItemCode());
            if (visible("colorName", "itemColorId", "colors")) target.setColorName(sku.getColorName());
            if (visible("sizeName", "itemSizeId", "sizes")) target.setSizeName(sku.getSizeName());
            visible.add(target);
        }
        // 追加列用持久主键映射，清量后不改变主键。
        design.fillRows(MAIN, id, "lines", visible, ProductLabelVO.Line::getId);
        // 已按打印单范围、原条码和打印明细字段裁剪，再补可见标准色与尺码。
        if (skuArchiveReferences != null) skuArchiveReferences.labelLines(visible);
        result.setLines(visible);
        return result;
    }

    /** 打印明细、规格、款号三处均可读才展示。 */
    private boolean visible(String target, String barcode, String item) {
        return fields.canView(LINE, target) && fields.canView("productBarcode", barcode) && fields.canView("productItem", item);
    }

    /** 新建 -> 归属及单号取自服务端 -> 同事务保存整单。 */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public Long create(ProductLabelAddDTO input) {
        check(input.getDate() != null && input.getLines() != null, "请填写制单日期并选择条码");
        var doc = new ProductLabelEntity();
        doc.setDepartmentId(RequestUtil.getRequestUser().getDepartmentId());
        permit(doc.getDepartmentId() != null);
        doc.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.PRODUCT_LABEL));
        doc.setVersion(0);
        doc.setApproved(false);
        doc.setPrintCount(0);
        doc.setPrinted(false);
        // 先校验普通字段后写主单，任何行失败时一起回滚。
        apply(doc, input, true);
        RequestUtil.verifyCurrentSession();
        check(super.save(doc), "条码打印单新增失败");
        read(doc.getId(), 0);
        design.save(MAIN, doc.getId(), input.getExtensions(), true);
        replace(doc.getId(), input.getLines(), true);
        record(doc, "新增", true);
        return doc.getId();
    }

    /** 修改只接受草稿差异，未提交的明细组原样保留。 */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public void update(ProductLabelUpdateDTO.Edit input) {
        var doc = read(input.getId(), input.getVersion());
        permit(fields.canView(MAIN, "approved"));
        check(!doc.getApproved(), "已审核打印单请先撤审");
        boolean changed = apply(doc, input, false);
        changed |= design.save(MAIN, doc.getId(), input.getExtensions(), false);
        if (input.getLines() != null) changed |= replace(doc.getId(), input.getLines(), false);
        else sources(items(doc.getId()), false, true);
        check(changed, "打印单没有变化");
        persist(doc, false);
        record(doc, "修改", false);
    }

    /** 处理普通字段授权，明确区分不提交和空串清空。 */
    private boolean apply(ProductLabelEntity doc, ProductLabelAddDTO input, boolean create) {
        var before = create ? null : header(doc);
        boolean changed = false;
        if (input.getDate() != null) {
            writable(MAIN, create, "date");
            changed = !input.getDate().equals(doc.getDate());
            doc.setDate(input.getDate());
        }
        if (input.getRemark() != null) {
            writable(MAIN, create, "remark");
            changed |= !input.getRemark().equals(doc.getRemark());
            doc.setRemark(input.getRemark());
        }
        // 公司必填校验使用合并后的实际值。
        design.validateRequired(MAIN, doc, before);
        return changed;
    }

    /** 核对明细归属并以旧行主键保存差异，整组删除的行同步回收扩展值。 */
    private boolean replace(Long id, List<ProductLabelAddDTO.Line> submitted, boolean create) {
        writable(MAIN, create, "lines");
        var old = new LinkedHashMap<Long, ProductLabelLineEntity>();
        if (!create) {
            var previous = items(id);
            sources(previous, false, true);
            previous.forEach(row -> old.put(row.getId(), row));
        }
        var next = new ArrayList<ProductLabelLineEntity>();
        var updated = new HashSet<Long>();
        for (var input : submitted) {
            ProductLabelLineEntity row;
            if (input.getId() == null) {
                writable(LINE, true, "skuId");
                writable(LINE, true, "quantity");
                check(input.getSkuId() != null && input.getSkuVersion() != null && input.getQuantity() != null, "新行需要规格、版本和打印数量");
                row = new ProductLabelLineEntity();
                row.setLabelId(id);
                row.setSkuId(input.getSkuId());
                row.setSkuVersion(input.getSkuVersion());
                row.setQuantity(input.getQuantity());
                row.setVersion(0);
            } else {
                // 已有明细不得借替换来源转移行扩展、审核结果。
                row = old.remove(input.getId());
                check(row != null && input.getSkuId() == null && input.getSkuVersion() == null, "明细不属于打印单、重复或被改配");
                if (input.getQuantity() != null) {
                    writable(LINE, false, "quantity");
                    if (!input.getQuantity().equals(row.getQuantity())) updated.add(row.getId());
                    row.setQuantity(input.getQuantity());
                }
            }
            next.add(row);
        }
        // 验权后才释放旧行，以便同一事务重选已变化的条码。
        sources(next, true, true);
        if (!old.isEmpty()) {
            writable(LINE, false, "skuId");
            writable(LINE, false, "quantity");
            check(lines.delete(Wrappers.lambdaQuery(ProductLabelLineEntity.class).eq(ProductLabelLineEntity::getLabelId, id)
                    .in(ProductLabelLineEntity::getId, old.keySet())) == old.size(), "明细删除冲突");
        }
        boolean changed = !updated.isEmpty() || !old.isEmpty();
        for (var row : next) {
            if (row.getId() == null) {
                check(lines.insert(row) == 1, "打印行新增失败");
                changed = true;
            } else if (updated.contains(row.getId())) quantity(row);
        }
        return design.saveRows(MAIN, id, "lines", submitted, submitted.stream().map(ProductLabelAddDTO.Line::getId).toList(),
                next.stream().map(ProductLabelLineEntity::getId).toList(), create) || changed;
    }

    /** 数量写入必须同时匹配单据、行和版本。 */
    private void quantity(ProductLabelLineEntity row) {
        var patch = new ProductLabelLineEntity();
        patch.setQuantity(row.getQuantity());
        patch.setVersion(row.getVersion());
        check(lines.update(patch, Wrappers.lambdaUpdate(ProductLabelLineEntity.class)
                .eq(ProductLabelLineEntity::getLabelId, row.getLabelId()).eq(ProductLabelLineEntity::getId, row.getId())) == 1,
                "打印明细已变化");
    }

    /** 区分审核周期、首次打印及重打，不允许清量后对零张单直接审核。 */
    static void transition(ProductLabelEntity doc, Action action, List<ProductLabelLineEntity> rows) {
        check(Boolean.valueOf(action.approved).equals(doc.getApproved()), "打印单状态不允许此操作");
        boolean positive = rows.stream().anyMatch(row -> row.getQuantity() > 0);
        if (action != Action.REMOVE && action != Action.REVOKE) check(positive, "没有需要打印的数量");
        switch (action) {
            case APPROVE -> doc.setApproved(true);
            case REVOKE -> {
                // 保留历史累计次数，下一次审核重启首打周期。
                doc.setApproved(false);
                doc.setPrinted(false);
            }
            case PRINT, REPRINT -> {
                check(doc.getPrinted() == (action == Action.REPRINT), "首打和重打状态不匹配，请刷新");
                doc.setPrinted(true);
                doc.setPrintCount(Math.incrementExact(doc.getPrintCount()));
            }
            case REMOVE -> doc.setDeleted(true);
            case CLEAR -> rows.forEach(row -> row.setQuantity(0));
        }
    }

    /** 动作入口 -> 锁单并复核来源 -> 带版本更新 -> 仅模拟打印返回标签资料。 */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public ProductLabelVO change(ProductLabelUpdateDTO input, Action action) {
        permit(fields.canView(MAIN, "approved"));
        var doc = read(input.getId(), input.getVersion());
        var rows = items(doc.getId());
        boolean preview = action == Action.PRINT || action == Action.REPRINT;
        if (preview) permit(fields.canView(MAIN, "printed") && fields.canView(MAIN, "printCount"));
        if (action != Action.REMOVE && action != Action.REVOKE) permit(fields.canView(LINE, "quantity"));
        if (action == Action.CLEAR) {
            writable(MAIN, false, "lines");
            writable(LINE, false, "quantity");
        }
        // 停用后可以撤审和清量，不允许重新出签。
        sources(rows, preview || action == Action.APPROVE, true);
        transition(doc, action, rows);
        if (action == Action.CLEAR) rows.forEach(this::quantity);
        persist(doc, action.approved);
        record(doc, action.title, false);
        return preview ? queryDetail(input.getId()) : null;
    }

    /** 锁后再次校验原审核状态及范围，乐观锁插件检查并递增版本。 */
    private void persist(ProductLabelEntity doc, boolean approved) {
        // 主单、来源和公司字段锁等待结束后重新核对会话。
        RequestUtil.verifyCurrentSession();
        var q = Wrappers.lambdaUpdate(ProductLabelEntity.class).eq(ProductLabelEntity::getId, doc.getId())
                .eq(ProductLabelEntity::getApproved, approved);
        // 逻辑删除字段在常规实体更新中排除，因此仅本动作显式设置。
        if (Boolean.TRUE.equals(doc.getDeleted())) q.set(ProductLabelEntity::getDeleted, true);
        check(super.update(doc, scopes.update(q, SCOPE, ProductLabelEntity::getDepartmentId)), "打印单已变化，请刷新");
    }

    /** 成功提交后发布独立变更摘要，不写入条码、备注或动态字段原值。 */
    private void record(ProductLabelEntity doc, String verb, boolean added) {
        RequestUtil.verifyCurrentSession();
        var action = added ? DataChangeLogActionEnum.INSERT : Boolean.TRUE.equals(doc.getDeleted())
                ? DataChangeLogActionEnum.DELETE : DataChangeLogActionEnum.UPDATE;
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var diff = AuditFieldChange.builder().field("version").label("打印单版本")
                .before(added ? null : Integer.toString(doc.getVersion() - 1)).after(doc.getVersion().toString()).build();
        var event = new DataChangeAuditEventCommand(AuditContextHolder.get(), doc.getId(),
                DataChangeLogBusinessTypeEnum.PRODUCT_LABEL.getValue(), action.getValue(), source.getValue(),
                null, verb, null, null, null, null, verb, List.of(diff));
        // 不在事务回滚时留下成功变更。
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                publisher.publish(event);
                log.info("条码打印单 - {}, 单据: {}", verb, event.targetDataId());
            }
        });
    }

    /** 仅公开条码打印单对应的主档服务 -> 由公共层校验来源与查询权。 */
    @Override
    public Set<PageModule> referenceModules() {
        // 映射固定在业务端，不允许通过请求选择实际表名或服务。
        return Set.of(PageModule.productLabel);
    }

    /**
     * 复核条码打印单的原档入口 -> 空集合仅检查权限，非空集合按本批条件过滤 -> 只输出可见主键。
     *
     * @param module 公共层已核验查询权的来源
     * @param ids 已去重、限量的本地档案主键
     * @return 原档范围与本批主键的交集
     * @throws BusinessException 来源不匹配或缺少必要授权时拒绝
     */
    @Override
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        // 日志只保留请求规模，禁止记录具体档案和来源值。
        log.info("条码打印单 - 复核引用范围, size: {}", ids.size());
        // 打印单详情同时要求款号、条码查询权，空键请求也不能绕过。
        permit(module == PageModule.productLabel && StpAdminUtil.hasPermission("product:item:query")
                && StpAdminUtil.hasPermission("product:barcode:query"));
        if (ids.isEmpty()) return List.of();
        // 单头的独立授权与原列表一致。不能沿条码键、规格键或打印明细键反查单头。
        var query = Wrappers.lambdaQuery(ProductLabelEntity.class)
                .select(ProductLabelEntity::getId).in(ProductLabelEntity::getId, ids);
        // 只取单头主键，禁止触发逐行来源和变更日志加载。
        return super.list(scopes.read(query, SCOPE, ProductLabelEntity::getDepartmentId))
                .stream().map(ProductLabelEntity::getId).toList();
    }
}

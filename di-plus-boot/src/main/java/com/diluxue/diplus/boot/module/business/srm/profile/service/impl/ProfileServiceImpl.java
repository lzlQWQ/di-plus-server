package com.diluxue.diplus.boot.module.business.srm.profile.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceLedgerQueryDTO;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceLedgerService;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.diluxue.diplus.boot.module.business.product.craft.domain.entity.ProductCraftEntity;
import com.diluxue.diplus.boot.module.business.product.craft.service.ProductCraftService;
import com.diluxue.diplus.boot.module.business.srm.directory.dao.SrmDirectoryNodeDao;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.entity.SrmDirectoryNodeEntity;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.RelationStatus;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.query.RelationChangeQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.vo.RelationVO;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageChannelEnum;
import com.diluxue.diplus.base.module.support.message.domain.dto.BusinessMessageSendDTO;
import com.diluxue.diplus.base.module.support.message.service.BusinessMessageService;
import org.springframework.stereotype.Component;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.supplier.constant.PartnerSupplierEnum;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity.PartnerSupplierEntity;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.service.PartnerSupplierService;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryAddDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.service.PartnerFactoryService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileAddDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileAdmissionDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileChangeQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.vo.ProfileVO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.vo.ProfileChangeVO;
import com.diluxue.diplus.boot.module.business.srm.profile.constant.ProfileEnum.*;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.bo.ProfileSnapshot;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.entity.ProfileChangeEntity;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.entity.ProfileEntity;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.entity.ProfileEventEntity;
import com.diluxue.diplus.boot.module.business.srm.profile.dao.ProfileDao;
import com.diluxue.diplus.boot.module.business.srm.profile.dao.ProfileChangeDao;
import com.diluxue.diplus.boot.module.business.srm.profile.dao.ProfileEventDao;
import com.diluxue.diplus.boot.module.business.srm.profile.service.ProfileService;
import com.diluxue.diplus.boot.module.business.srm.relation.service.RelationService;
import com.diluxue.diplus.boot.module.business.srm.relation.dao.RelationDao;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.entity.RelationEntity;
import com.diluxue.diplus.boot.module.business.srm.rules.service.SrmRuleService;
import com.diluxue.diplus.boot.module.business.srm.score.service.SrmScoreService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 准入按原身份建档或关联。审批单存储独立的前后资料，办理时复核分派、来源与影响范围。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ProfileServiceImpl extends ServiceImpl<ProfileDao, ProfileEntity> implements ProfileService, PageRecords.ReferenceSource {
    /** 资料扩展与变更单分别使用档案和申请主键。 */
    private static final String PROFILE = "srmProfile";
    /** 单据按部门、创建人及当前任务分派人授权。 */
    private static final String CHANGE = "srmProfileChange";
    /** 共享原档字段：只允许创建时写入。 */
    private static final List<String> ARCHIVE_FIELDS = List.of("code", "name", "shortName", "email", "contactName",
            "contactPhone", "address", "wechat", "creditCode", "remark");
    /** 仅供方准入入口授权的证明材料。 */
    private static final String PROOF = "srm:profile:proof";
    /** 独立的供方资料访问点。 */
    private static final String QUERY = "srm:profile:query";
    /** 仅旧在途申请仍可使用财务复核入口。 */
    private static final String FINANCE = "srm:profile:finance";
    /** 两位总监按分派顺序分别审批。 */
    private static final String APPROVE = "srm:profile:approve";
    /** 申请人可撤回仍在审的单据。 */
    private static final String WITHDRAW = "srm:profile:withdraw";
    /** 与既有工艺说明字段、准入请求长度一致，归档时禁止截断多项来源。 */
    private static final int CRAFT_TEXT_LIMIT = 500;
    private final PartnerArchiveService archives;
    private final PartnerSupplierService suppliers;
    private final PartnerFactoryService factories;
    private final ProfileChangeDao changes;
    private final ProfileEventDao events;
    private final SrmRuleService rules;
    private final SrmScoreService scores;
    private final RelationService relations;
    private final RelationDao relationRows;
    private final SrmDirectoryNodeDao directoryNodes;
    private final ProductCraftService crafts;
    private final DataScopeResolver scopes;
    private final FieldAccess fields;
    private final UserService users;
    private final PageDesignService designs;
    private final FileDao files;
    private final BizNoUtil numbers;
    private final BusinessMessageService messages;
    private final TradeOrderDao orders;
    private final DataScopeOperations sourceScope;
    private final FinanceLedgerService ledger;

    /**
     * 声明档案和申请两个独立的动态字段来源。
     * @return 由本领域校验记录权限的模块
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 申请主键与原档主键不可相互替代。
        return Set.of(PageModule.srmProfile, PageModule.srmProfileChange);
    }

    /**
     * 复核档案身份和原档权限 -> 区分准入档案与申请 -> 在各自可见范围内批量取主键。
     * @param module 供方档案或申请
     * @param ids 引用请求已校验的本地主键，空集合仅核对授权
     * @return 有权查看的档案或申请主键，绝不返回原档资料、证照或申请快照
     */
    @Override
    public Collection<Long> referenceIds(PageModule module, List<Long> ids) {
        // 与 identity 一致，必须同时能查询准入资料并识别供方身份。
        require(referenceModules().contains(module) && allowed(QUERY), "无权查询供方资料");
        requireView(PROFILE, "archiveType");
        // 引用可能展示详情列，供应商与加工厂分别复核查询和详情权，不得用其中一类授权放行另一类。
        var types = Stream.of(PartnerArchiveEnum.SUPPLIER, PartnerArchiveEnum.FACTORY)
                .filter(type -> allowed(type.getQueryPermission()) && allowed(type.getDetailPermission()))
                .map(PartnerArchiveEnum::getValue).toList();
        // 没有可见身份时连列也不返回。无主键时不读取会签或业务记录。
        require(!types.isEmpty(), "缺少供方原档查询或详情权限");
        // 准入扩展只存在于已准入档案，命中本身可能暴露准入状态，沿用原档联查和准入筛选的字段权。
        if (module == PageModule.srmProfile) requireView(PROFILE, "admitted");
        if (ids.isEmpty()) return List.of();
        if (module == PageModule.srmProfileChange) {
            // 本人待签版本、办理人、创建人和部门范围与申请详情完全一致。待准入的新单允许尚未生成原档。
            return changes.selectList(scope(false).select(ProfileChangeEntity::getId)
                            .in(ProfileChangeEntity::getArchiveType, types).in(ProfileChangeEntity::getId, ids))
                    .stream().map(ProfileChangeEntity::getId).toList();
        }
        // 原档查询自动排除已删除记录；同键准入扩展必须存在，不能把单独的供应商或加工厂原档当作准入记录。
        return archives.list(Wrappers.lambdaQuery(PartnerArchiveEntity.class).select(PartnerArchiveEntity::getId)
                        .in(PartnerArchiveEntity::getArchiveType, types).in(PartnerArchiveEntity::getId, ids)
                        .exists("SELECT 1 FROM partner_srm_profile p WHERE p.id = partner_archive.id AND p.archive_id = partner_archive.id"))
                .stream().map(PartnerArchiveEntity::getId).toList();
    }

    /** 核验查询范围与筛选字段 -> 原档分页 -> 批量加载扩展与人员。 */
    @Override
    public PageResult<ProfileVO> queryPage(ProfileQueryDTO query) {
        // 先按真实身份收敛原档，未准入项目仍可供比对。
        var type = identity(query.getArchiveType());
        require(query.getSortItemList() == null || query.getSortItemList().isEmpty(), "请通过表头排序");
        var resource = type.getFieldResourceCode();
        var wrapper = Wrappers.lambdaQuery(PartnerArchiveEntity.class)
                .select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getArchiveType,
                        PartnerArchiveEntity::getCode, PartnerArchiveEntity::getName, PartnerArchiveEntity::getShortName,
                        PartnerArchiveEntity::getCreditCode, PartnerArchiveEntity::getStatus, PartnerArchiveEntity::getExternalMode,
                        PartnerArchiveEntity::getVersion, PartnerArchiveEntity::getCreateBy)
                .eq(PartnerArchiveEntity::getArchiveType, type.getValue());
        // 组合搜索必须具备参与匹配的字段权限。
        if (StringUtils.isNotBlank(query.getKeyword())) {
            requireView(resource, "code", "name", "shortName");
            wrapper.and(w -> w.like(PartnerArchiveEntity::getCode, query.getKeyword())
                    .or().like(PartnerArchiveEntity::getName, query.getKeyword())
                    .or().like(PartnerArchiveEntity::getShortName, query.getKeyword()));
        }
        if (StringUtils.isNotBlank(query.getCreditCode())) {
            requireView(resource, "creditCode");
            wrapper.eq(PartnerArchiveEntity::getCreditCode, query.getCreditCode());
        }
        if (query.getStatus() != null) {
            requireView(resource, "status");
            wrapper.eq(PartnerArchiveEntity::getStatus, query.getStatus());
        }
        // 主键一致，未准入记录不能匹配动态字段。
        if (query.getAdmitted() != null) {
            requireView(PROFILE, "admitted");
            if (query.getAdmitted()) wrapper.inSql(PartnerArchiveEntity::getId, "select archive_id from partner_srm_profile");
            else wrapper.notInSql(PartnerArchiveEntity::getId, "select archive_id from partner_srm_profile");
        }
        // 默认 0 未经核实不能误当成不可开票。
        String invoice = "COALESCE((SELECT p.invoice_ability FROM partner_srm_profile p WHERE p.archive_id=partner_archive.id),'UNKNOWN')";
        if (StringUtils.isNotBlank(query.getInvoiceAbility())) {
            requireView(PROFILE, "invoiceAbility");
            wrapper.apply(invoice + "={0}", query.getInvoiceAbility());
        }
        // 对无单一固定资源的原档字段按实际身份校验表头条件。
        if (query.getHeaderFilters() != null) {
            query.getHeaderFilters().forEach(h -> header(resource, h.getField()));
        }
        if (query.getHeaderSort() != null) header(resource, query.getHeaderSort().getField());
        PageUtil.applyHeaders(query, wrapper, Map.of("code", PartnerArchiveEntity::getCode,
                "name", PartnerArchiveEntity::getName, "shortName", PartnerArchiveEntity::getShortName,
                "status", PartnerArchiveEntity::getStatus), Map.of("invoiceAbility", invoice,
                "supplyType", "(SELECT p.supply_type FROM partner_srm_profile p WHERE p.archive_id=partner_archive.id)"));
        // 先限制动态条件再执行同源分页和计数。
        designs.restrict(wrapper, PROFILE, query.getExtensionFilter());
        wrapper.orderByDesc(PartnerArchiveEntity::getCreateTime, PartnerArchiveEntity::getId);
        var page = archives.page(PageUtil.convert2PageQuery(query), wrapper);
        return PageUtil.convert2PageResult(page, profiles(type, page.getRecords(), false));
    }

    /** 识别来源 -> 复核表头原字段。 */
    private void header(String resource, String field) {
        if ("supplyType".equals(field) && PartnerArchiveEnum.SUPPLIER.getFieldResourceCode().equals(resource)) {
            requireView(resource, "supplierType");
        }
        if (ARCHIVE_FIELDS.contains(field) || "status".equals(field)) requireView(resource, field);
        else requireView(PROFILE, field);
    }

    /** 校验来源与详情访问 -> 按可信身份读取单条记录。 */
    @Override
    public ProfileVO queryDetail(Long id, Integer archiveType) {
        var type = identity(archiveType);
        require(allowed(type.getDetailPermission()), "缺少原档详情权限");
        var archive = archives.getOne(Wrappers.lambdaQuery(PartnerArchiveEntity.class)
                .eq(PartnerArchiveEntity::getId, id).eq(PartnerArchiveEntity::getArchiveType, archiveType));
        require(archive != null, "原档不可用");
        var detail = profiles(type, List.of(archive), true).getFirst();
        currentCategories(type, detail);
        impactDetails(type, detail);
        return detail;
    }

    /** 供货组合是可选的关联资料。缺少组合路由时仍可查看获授权的原档字段。 */
    private void currentCategories(PartnerArchiveEnum type, ProfileVO detail) {
        try {
            // 读取与变更沿用同一组合路由。后续档案、分类等依赖也要分别核验。
            RequestUtil.requireOpenRoute("GET /openapi/srm/relation/archive/{archiveId}");
            loadCategories(type, detail);
        } catch (BusinessException ex) {
            if (RequestUtil.getOpenAccount() == null || ex.getErrorCode() != UserErrorCode.NO_PERMISSION) throw ex;
            // 仅允许省略无读取授权的关联资料。应用授权或会话在本次请求内失效仍须终止。
            RequestUtil.verifyCurrentSession();
        }
    }

    /** 核对组合所属档案和路径字段。下游开放接口可能进一步收窄本次请求的可见范围。 */
    private boolean categorySourceVisible(PartnerArchiveEnum type) {
        return allowed("srm:relation:query") && allowed("srm:directory:query") && archives.canReference(type)
                && List.of("archiveId", "categoryId", "enabled").stream().allMatch(key -> fields.canView("srmRelation", key))
                && List.of("mainName", "firstName", "name").stream().allMatch(key -> fields.canView("srmDirectory", key));
    }

    /**
     * 读取组合台账 -> 按档案及字段权限返回有效路径和主要分类 -> 完整可见时附带全部组合版本。
     * @param type 当前档案身份
     * @param detail 原档详情或变更前的只读基线，权限不完整时不返回对应项目
     */
    private void loadCategories(PartnerArchiveEnum type, ProfileVO detail) {
        // 沿用组合台账的来源、字段和档案身份校验。
        if (detail.getArchiveId() == null || !categorySourceVisible(type)) return;
        boolean categories = fields.canView(PROFILE, "categoryIds");
        boolean primary = fields.canView(PROFILE, "primaryCategoryId") && fields.canView("srmRelation", "primaryFlag");
        if (!categories && !primary) return;
        // 一次读取本档全部组合。解除的行仅用于识别恢复及核验版本，不列入当前供货分类。
        var rows = relations.queryArchive(detail.getArchiveId()).stream()
                .filter(row -> detail.getArchiveId().equals(row.getArchiveId())).toList();
        if (RequestUtil.getOpenAccount() != null) {
            // 子查询完成后按最终交集裁剪。主次不可见时不允许通过历史版本推测分类。
            if (!categorySourceVisible(type)) return;
            categories &= fields.canView(PROFILE, "categoryIds");
            primary &= fields.canView(PROFILE, "primaryCategoryId") && fields.canView("srmRelation", "primaryFlag");
        }
        // 实际展示以有效组合为准，缺失路径不能当作可编辑的完整基线。
        var active = rows.stream().filter(row -> Boolean.TRUE.equals(row.getEnabled()))
                .filter(row -> row.getCategoryId() != null && StringUtils.isNotBlank(row.getCategoryPath()))
                .toList();
        // 版本键可能包含历史分类，只有能查看分类及其主次的人可获得。
        if (categories && primary && rows.stream().allMatch(row -> row.getCategoryId() != null && row.getVersion() != null
                && (Boolean.FALSE.equals(row.getEnabled()) || StringUtils.isNotBlank(row.getCategoryPath())))) {
            // 分类 ID 作为键，避免表格排序或勾选顺序改变后错配版本。
            detail.setCategoryVersions(rows.stream().collect(Collectors.toMap(RelationVO::getCategoryId, RelationVO::getVersion)));
        }
        if (categories) {
            // 台账默认主项优先。按路径展示，不能由排序推测无权查看的主要分类。
            var ordered = active.stream().sorted(Comparator.comparing(RelationVO::getCategoryPath)).toList();
            detail.setCategoryIds(ordered.stream().map(RelationVO::getCategoryId).toList());
            detail.setCategoryPaths(ordered.stream().map(RelationVO::getCategoryPath).toList());
        }
        if (primary) {
            var selected = active.stream().filter(row -> Boolean.TRUE.equals(row.getPrimaryFlag())).toList();
            if (selected.size() == 1) {
                detail.setPrimaryCategoryId(selected.getFirst().getCategoryId());
                detail.setPrimaryCategoryPath(selected.getFirst().getCategoryPath());
            }
        }
    }

    /** 分别复核来源授权 -> 未结采购、未结应付与在审组合申请分别计数，缺失范围留空。 */
    private void impactDetails(PartnerArchiveEnum type, ProfileVO detail) {
        // 外部应用不能借详情端点绕过独立的原单路由授权。
        if (RequestUtil.getOpenAccount() != null || detail == null || detail.getArchiveId() == null) return;
        if (allowed("srm:relation:query") && fields.canView(PROFILE, "pendingChangeCount")
                && fields.canView("srmRelationChange", "archiveId") && fields.canView("srmRelationChange", "status")) {
            var query = new RelationChangeQueryDTO();
            query.setArchiveId(detail.getArchiveId());
            query.setStatus(RelationStatus.PENDING);
            query.setPageNum(1L);
            query.setPageSize(1L);
            detail.setPendingChangeCount(Math.toIntExact(relations.queryChanges(query).getTotal()));
        }
        // 同档面辅料按各自授权范围汇总在途已审、已财审单，不混入草稿、撤销和已结单。
        if (type == PartnerArchiveEnum.SUPPLIER && fields.canView(PROFILE, "transitCount")) {
            for (var kind : List.of(OrderKind.FABRIC_PURCHASE, OrderKind.ACCESSORY_PURCHASE)) {
                if (!allowed(kind.accessory() ? "order:accessorypurchase:query" : "order:fabricpurchase:query")
                        || !fields.canView(kind.resource, "partyId") || !fields.canView(kind.resource, "status")) continue;
                var query = Wrappers.lambdaQuery(TradeOrderEntity.class)
                        .eq(TradeOrderEntity::getKind, kind.name()).eq(TradeOrderEntity::getPartyId, detail.getArchiveId())
                        .in(TradeOrderEntity::getStatus, "APPROVED", "FINANCED");
                var count = orders.selectCount(sourceScope.query(query, kind.scope, TradeOrderEntity::getDepartmentId));
                detail.setTransitCount(Objects.requireNonNullElse(detail.getTransitCount(), 0) + Math.toIntExact(count));
            }
        }
        // 财务沿用台账 OPEN 口径，只对有权查看未结单的人员显示数量。
        if (allowed("finance:ledger:query") && fields.canView(PROFILE, "openPayableCount")
                && List.of("payable", "partnerType", "partnerName", "partnerId", "currencyCode", "kind", "number",
                "entryTime", "net", "settledAmount", "unsettledAmount").stream().allMatch(k -> fields.canView("financeLedger", k))
                && Arrays.stream(FinanceKind.values()).anyMatch(this::hasPayableSource)) {
            var balances = new FinanceLedgerQueryDTO();
            balances.setView(FinanceLedgerQueryDTO.View.OPEN);
            balances.setPayable(true);
            balances.setPartnerId(detail.getArchiveId());
            balances.setPartnerType(FinanceKind.Partner.valueOf(type.name()));
            balances.setEndDate(DateUtil.today());
            balances.setStartDate(balances.getEndDate().minusYears(5));
            balances.setPageNum(1L);
            balances.setPageSize(1L);
            detail.setOpenPayableCount(Math.toIntExact(ledger.queryPage(balances).getTotal()));
        }
    }

    /** 源单字段权、核销权同时可用，方可显示应付汇总。 */
    private boolean hasPayableSource(FinanceKind kind) {
        return kind.payable && !kind.cash() && allowed(kind.permission + "query") && allowed(kind.permission + "matchQuery")
                && (!kind.statement() || fields.canView(kind.resource, "settled"))
                && List.of("balance", "postTime", "reverseTime", "number", "status", "partnerId", "currencyId", "totalAmount",
                "matchTargetId", "matchAmount", "matchStatus", "matchRemaining").stream().allMatch(key -> fields.canView(kind.resource, key));
    }

    /**
     * 复用原档准入查看条件，只投影当前详情可办理的动作。保存仍须重新加锁校验。
     * @param detail 已核验身份和范围的供应商详情
     */
    @Override
    public void fillSupplierAdmission(PartnerSupplierVO detail) {
        detail.setAdmitted(null);
        detail.setSupplierTypeChangeAllowed(null);
        if (!archives.canViewAdmission(PartnerArchiveEnum.SUPPLIER)) return;
        var profile = super.getOne(Wrappers.lambdaQuery(ProfileEntity.class)
                .select(ProfileEntity::getArchiveId, ProfileEntity::getExited)
                .eq(ProfileEntity::getArchiveId, detail.getId()));
        detail.setAdmitted(profile != null);
        // 未准入时走原档直接修改。无申请、原档或字段权限时不查询申请记录。
        if (profile == null || RequestUtil.getOpenAccount() != null || !allowed("srm:profile:change")
                || !allowed("partner:supplier:detail") || !allowed("partner:supplier:update")
                || !fields.canEdit("partnerSupplier", "supplierType") || !fields.canEdit(PROFILE, "supplyType")
                || !fields.canView(CHANGE, "action") || !fields.canView(CHANGE, "reason")
                || !fields.canEdit("srmProfileChangeCreate", "action") || !fields.canEdit("srmProfileChangeCreate", "reason")) return;
        Long department = RequestUtil.getRequestUser().getDepartmentId();
        boolean available = Objects.equals(detail.getCheckState(), PartnerSupplierEnum.AUDIT_UNCHECKED)
                && department != null && department > 0 && inApplicantScope(scopes.resolve(DataScopeTypeEnum.SRM_PROFILE), department)
                && changeRestriction(profile) == null;
        detail.setSupplierTypeChangeAllowed(available);
    }

    /** 资料明细与供货类型入口共用相同的变更条件，普通已停用档案仍按原流程处理。 */
    private String changeRestriction(ProfileEntity profile) {
        if (Boolean.TRUE.equals(profile.getExited())) {
            return fields.canView(PROFILE, "exited") ? "已清退，请先办理启用" : "当前档案不可变更";
        }
        return changes.exists(Wrappers.lambdaQuery(ProfileChangeEntity.class)
                .eq(ProfileChangeEntity::getArchiveId, profile.getArchiveId()).eq(ProfileChangeEntity::getStatus, State.PENDING))
                ? "当前档案有在审申请，请先处理申请" : null;
    }

    /** 以本页主键聚合供货类型、扩展、影响范围 -> 统一裁剪返回字段。 */
    private List<ProfileVO> profiles(PartnerArchiveEnum type, List<PartnerArchiveEntity> rows, boolean detail) {
        if (rows.isEmpty()) return List.of();
        // 原档与扩展同键，不得用供货编码代替归属。
        var ids = rows.stream().map(PartnerArchiveEntity::getId).toList();
        var existing = super.listByIds(ids).stream().collect(Collectors.toMap(ProfileEntity::getId, Function.identity()));
        Map<Long, PartnerSupplierEntity> suppliersById = type == PartnerArchiveEnum.SUPPLIER
                ? suppliers.list(Wrappers.lambdaQuery(PartnerSupplierEntity.class)
                .select(PartnerSupplierEntity::getId, PartnerSupplierEntity::getSupplierType, PartnerSupplierEntity::getCheckState)
                .in(PartnerSupplierEntity::getId, ids)).stream()
                .collect(Collectors.toMap(PartnerSupplierEntity::getId, Function.identity())) : Map.of();
        var impacts = impacts(ids);
        // 只在详情内加载私有证照预览。
        var result = rows.stream().map(row -> {
            var profile = existing.get(row.getId());
            var supplier = suppliersById.get(row.getId());
            var value = original(row, profile, supplier == null ? null : supplier.getSupplierType());
            value.setRelationCount(impacts.get(row.getId()));
            var vo = project(value, detail);
            vo.setExternalManaged(row.getExternalMode() != null);
            if (fields.canView("partnerSupplier", "status")) vo.setExternalMode(row.getExternalMode());
            // 仅详情提示原因，提交仍在事务中重检，不依赖浏览器传回的状态。
            if (detail && RequestUtil.getOpenAccount() == null && allowed("srm:profile:change")) {
                // 来源仅说明接入方式。清退、在审和原档审核锁对本地及同步供方使用相同条件。
                if (profile != null) vo.setChangeRestriction(changeRestriction(profile));
                if (supplier != null && Objects.equals(supplier.getCheckState(), PartnerSupplierEnum.AUDIT_CHECKED)
                        && fields.canEdit(PROFILE, "supplyType") && fields.canEdit("partnerSupplier", "supplierType")) {
                    vo.setSupplyTypeRestriction(fields.canView("partnerSupplier", "checkState")
                            ? "供应商已审核，请在供应商档案撤审后更改供货类型" : "原档当前不可更改供货类型");
                }
            }
            if (profile != null) {
                vo.setCreateTime(profile.getCreateTime());
                vo.setUpdateTime(profile.getUpdateTime());
            }
            return vo;
        }).toList();
        fillNames(result, List.of());
        // 审计姓名按页批量读取，缺授权时不返回人员主键。
        var staff = existing.values().stream().flatMap(v -> Stream.of(v.getCreateBy(), v.getUpdateBy()))
                .filter(Objects::nonNull).collect(Collectors.toSet());
        var names = users.visibleNames(staff);
        for (var view : result) {
            var stored = existing.get(view.getId());
            if (stored == null) continue;
            if (stored.getCreateBy() != null) view.setCreateByName(names.get(stored.getCreateBy()));
            if (stored.getUpdateBy() != null) view.setUpdateByName(names.get(stored.getUpdateBy()));
        }
        designs.fill(PROFILE, result);
        return result;
    }

    /** 汇总受影响分类 -> 未获授权时不输出数量。 */
    private Map<Long, Integer> impacts(Collection<Long> ids) {
        if (!allowed("srm:relation:query") || !fields.canView(PROFILE, "relationCount")) return Map.of();
        Map<Long, Integer> counts = new HashMap<>();
        ids.forEach(id -> counts.put(id, 0));
        super.baseMapper.impacts(ids).forEach(i -> counts.put(i.archiveId(), i.quantity()));
        return counts;
    }

    /** 取原档身份与可核验的扩展资料 -> 固定版本基线。 */
    private ProfileSnapshot original(PartnerArchiveEntity archive, ProfileEntity profile, Integer supplierType) {
        var data = new ProfileSnapshot();
        BeanUtils.copyProperties(archive, data);
        data.setArchiveId(archive.getId());
        data.setArchiveVersion(archive.getVersion());
        data.setAdmitted(profile != null);
        data.setVersion(0);
        data.setInvoiceAbility(Ability.UNKNOWN.name());
        // 外部接入时建档人是技术账号，不可冒充真实业务引入人或维护人。
        if (archive.getExternalMode() == null) {
            data.setIntroducerId(archive.getCreateBy());
            data.setOwnerId(archive.getCreateBy());
        }
        data.setSupplyType(supply(archive.getArchiveType(), supplierType));
        if (profile != null) BeanUtils.copyProperties(profile, data);
        return data;
    }

    /** 身份 -> 原供货类型，不猜测缺失分类。 */
    static String supply(Integer archiveType, Integer type) {
        if (Objects.equals(archiveType, PartnerArchiveEnum.FACTORY_VALUE)) return Supply.FACTORY.name();
        if (Objects.equals(type, PartnerSupplierEnum.SUPPLIER_TYPE_FABRIC)) return Supply.FABRIC.name();
        if (Objects.equals(type, PartnerSupplierEnum.SUPPLIER_TYPE_ACCESSORY)) return Supply.TRIM.name();
        if (Objects.equals(type, PartnerSupplierEnum.SUPPLIER_TYPE_ALL)) return Supply.BOTH.name();
        return null;
    }

    /** 固定原档身份 -> 逐字段复核读权 -> 仅详情提供证照。 */
    private ProfileVO project(ProfileSnapshot value, boolean detail) {
        if (value == null) return null;
        var vo = new ProfileVO();
        BeanUtils.copyProperties(value, vo);
        vo.setId(value.getArchiveId());
        var type = identity(value.getArchiveType());
        var properties = new BeanWrapperImpl(vo);
        for (String key : ARCHIVE_FIELDS) {
            if (!fields.canView(type.getFieldResourceCode(), key) || (!detail && !List.of("code","name","shortName","creditCode").contains(key))) {
                properties.setPropertyValue(key, null);
            }
        }
        if (!fields.canView(type.getFieldResourceCode(), "status")) vo.setStatus(null);
        if (type == PartnerArchiveEnum.SUPPLIER && !fields.canView(type.getFieldResourceCode(), "supplierType")) {
            vo.setSupplyType(null);
        }
        if (!allowed("srm:relation:query")) vo.setRelationCount(null);
        if (!allowed("srm:directory:query") || !fields.canView("srmDirectory", "name")
                || !fields.canView("srmDirectory", "mainName") || !fields.canView("srmDirectory", "firstName")) {
            vo.setCategoryIds(null);
            vo.setCategoryPaths(null);
            vo.setPrimaryCategoryId(null);
            vo.setPrimaryCategoryPath(null);
        }
        // 缺独立证照权限时不输出 ID 或可复用的私有键。
        if (!detail || !allowed(PROOF)) {
            vo.setLicenseFileId(null);
            vo.setInvoiceFileId(null);
        } else {
            vo.setLicenseFile(file(value.getLicenseFileId(), PROFILE, "licenseFileId"));
            vo.setInvoiceFile(file(value.getInvoiceFileId(), PROFILE, "invoiceFileId"));
        }
        return vo;
    }

    /** 按页取可见人员 -> 不返回越权人员主键。 */
    private Map<Long,String> fillNames(List<ProfileVO> rows, List<ProfileChangeEntity> applications) {
        var ids = Stream.concat(rows.stream().flatMap(v -> Stream.of(v.getOwnerId(), v.getIntroducerId())),
                applications.stream().flatMap(a -> Stream.of(a.getApproverId(), a.getCreateBy())))
                .filter(Objects::nonNull).collect(Collectors.toSet());
        var names = users.visibleNames(ids);
        for (var row : rows) {
            if (row.getOwnerId() != null) row.setOwnerName(names.get(row.getOwnerId()));
            if (row.getIntroducerId() != null) row.setIntroducerName(names.get(row.getIntroducerId()));
            if (row.getOwnerName() == null) row.setOwnerId(null);
            if (row.getIntroducerName() == null) row.setIntroducerId(null);
        }
        return names;
    }

    /** 筛选同身份及本人待办 -> 所有条件在计数之前执行。 */
    @Override
    public PageResult<ProfileChangeVO> queryChangePage(ProfileChangeQueryDTO query) {
        var type = identity(query.getArchiveType());
        require(query.getSortItemList() == null || query.getSortItemList().isEmpty(), "请通过表头排序");
        // 会签和普通待办在分页前执行同一身份过滤，不能把部门可见的记录算进本人待办。
        var wrapper = scope(Boolean.TRUE.equals(query.getMine())).eq(ProfileChangeEntity::getArchiveType, type.getValue())
                .eq(query.getArchiveId() != null, ProfileChangeEntity::getArchiveId, query.getArchiveId());
        if (query.getStatus() != null) {
            requireView(CHANGE, "status");
            wrapper.eq(ProfileChangeEntity::getStatus, query.getStatus());
        }
        PageUtil.applyHeaders(query, wrapper, Map.of("action", ProfileChangeEntity::getAction,
                "status", ProfileChangeEntity::getStatus, "stage", ProfileChangeEntity::getStage,
                "createTime", ProfileChangeEntity::getCreateTime));
        designs.restrict(wrapper, CHANGE, query.getExtensionFilter());
        wrapper.orderByDesc(ProfileChangeEntity::getCreateTime, ProfileChangeEntity::getId);
        var page = changes.selectPage(PageUtil.convert2PageQuery(query), wrapper);
        return PageUtil.convert2PageResult(page, changeViews(page.getRecords(), false));
    }

    /** 复用与分页相同的行范围 -> 加载单据与原值。 */
    @Override
    public ProfileChangeVO queryChange(Long id) {
        var row = changes.selectOne(scope(false).eq(ProfileChangeEntity::getId, id));
        require(row != null, "申请不存在或无权查看");
        require(allowed(identity(row.getArchiveType()).getDetailPermission()), "缺少原档详情权限");
        return changeViews(List.of(row), true).getFirst();
    }

    /**
     * 解析原数据范围 -> 合并个人分派和待会签的主键版本 -> 非待办查询另行叠加创建人及部门范围。
     * @param mine 是否只查本人待办
     * @return 受控的申请查询，取会签清单失败时不放宽权限
     */
    private LambdaQueryWrapper<ProfileChangeEntity> scope(boolean mine) {
        // 全部范围仍需按本人身份过滤待办。
        var access = scopes.resolve(DataScopeTypeEnum.SRM_PROFILE);
        var wrapper = Wrappers.lambdaQuery(ProfileChangeEntity.class);
        if (!mine && access.kind() == ResolvedDataScope.Kind.ALL) return wrapper;
        // 会签只增加当前节点成员的可见范围。版本与主键成对查询，签署后旧版本不能继续命中。
        var actor = RequestUtil.getRequestUserId();
        var pending = changes.pendingCountersigns(actor).stream().collect(Collectors.groupingBy(ProfileChangeEntity::getVersion,
                Collectors.mapping(ProfileChangeEntity::getId, Collectors.toList())));
        // 各分派条件同组，避免与外层档案身份和检索条件形成越权并集。
        return wrapper.and(w -> {
            w.eq(ProfileChangeEntity::getApproverId, actor);
            pending.forEach((version, ids) -> w.or(q -> q.eq(ProfileChangeEntity::getVersion, version)
                    .in(ProfileChangeEntity::getId, ids)));
            if (mine) return;
            switch (access.kind()) {
                case SELF -> w.or().eq(ProfileChangeEntity::getCreateBy, access.userId());
                case DEPARTMENTS -> w.or().in(ProfileChangeEntity::getDepartmentId, access.departmentIds());
                case SELF_OR_DEPARTMENTS -> w.or().eq(ProfileChangeEntity::getCreateBy, access.userId())
                        .or().in(ProfileChangeEntity::getDepartmentId, access.departmentIds());
                default -> { }
            }
        });
    }
    /**
     * 取本页在审申请的原档主键 -> 一次读取必要来源标识 -> 只保留普通应用有权办理的档案。
     * @param rows 已按申请权限收敛的本页记录
     * @return 可办理的原档主键集，未匹配的旧档不启用动作，查询失败时中止
     */
    private Set<Long> openDecisionArchives(List<ProfileChangeEntity> rows) {
        // 历史新建准入单尚未绑定原档，无需反查来源。
        var ids = rows.stream().filter(row -> row.getStatus() == State.PENDING)
                .map(ProfileChangeEntity::getArchiveId).filter(Objects::nonNull).distinct().toList();
        // 空集合不得退化为整张档案查询。
        if (ids.isEmpty()) return Set.of();
        // 与提交使用相同的来源规则，原始应用标识和外部键都不加入返回模型。
        return archives.list(Wrappers.lambdaQuery(PartnerArchiveEntity.class)
                        .select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getSourceTenantId,
                                PartnerArchiveEntity::getSourceId, PartnerArchiveEntity::getExternalMode)
                        .in(PartnerArchiveEntity::getId, ids))
                .stream().filter(archive -> !PartnerArchiveService.blocksOpenWrite(archive))
                .map(PartnerArchiveEntity::getId).collect(Collectors.toSet());
    }

    /** 申请记录 -> 裁剪真实档案字段、证照及人员范围 -> 标记允许动作。 */
    private List<ProfileChangeVO> changeViews(List<ProfileChangeEntity> rows, boolean detail) {
        if (rows.isEmpty()) return List.of();
        var actor = RequestUtil.getRequestUserId();
        // 本地人员沿用原业务权限，应用代办才批量核对来源。
        boolean open = PartnerArchiveService.isOpenRequest();
        var actionable = open ? openDecisionArchives(rows) : Set.<Long>of();
        var result = rows.stream().map(row -> {
            var vo = new ProfileChangeVO();
            BeanUtils.copyProperties(row, vo);
            // 多人会签只随阶段查看权展示人数，不在业务快照中输出名单。
            var proposed = row.getProposed();
            if (proposed.getPendingSupplyDirectors() != null) {
                vo.setSupplyDirectorCount(proposed.getSupplyDirectors().size());
                vo.setPendingSupplyDirectorCount(row.getStatus() == State.PENDING && row.getStage() == Stage.DIRECTOR1
                        ? proposed.getPendingSupplyDirectors().size() : 0);
            }
            vo.setPrevious(project(row.getPrevious(), detail));
            vo.setProposed(project(row.getProposed(), detail));
            if (detail) impactDetails(identity(row.getArchiveType()), vo.getPrevious());
            if (detail && allowed(PROOF)) vo.setAttachment(file(row.getAttachmentId(), CHANGE, "attachmentId"));
            else vo.setAttachmentId(null);
            // 应用不能经本地审批入口处理外部供方的启停、清退或历史资料变更。
            boolean pending = row.getStatus() == State.PENDING
                    && (!open || row.getArchiveId() == null || actionable.contains(row.getArchiveId()));
            // 列表、详情与写入共用同一分派判断，关闭开发演练后不能继续自审。
            vo.setCanDecide(pending && assigned(row, actor)
                    && allowed(row.getStage() == Stage.FINANCE ? FINANCE : APPROVE) && fields.canEdit(CHANGE, "opinion"));
            vo.setCanWithdraw(pending && Objects.equals(actor, row.getCreateBy()) && allowed(WITHDRAW));
            return vo;
        }).toList();
        var names = fillNames(result.stream().flatMap(v -> Stream.of(v.getPrevious(), v.getProposed()))
                .filter(Objects::nonNull).toList(), rows);
        for (int i = 0; i < rows.size(); i++) {
            var entity = rows.get(i);
            result.get(i).setCreateByName(names.get(entity.getCreateBy()));
            if (entity.getApproverId() != null) result.get(i).setApproverName(names.get(entity.getApproverId()));
        }
        designs.fill(CHANGE, result);
        return result;
    }

    /** 仅给获授权浏览器提供私有键，签名仍会再次核验。 */
    private FileVO file(Long id, String resource, String field) {
        if (id == null || !fields.canView(resource, field)) return null;
        var entity = files.selectById(id);
        if (entity == null) return null;
        var vo = new FileVO();
        vo.setId(id);
        vo.setFileName(entity.getFileName());
        vo.setFileKey(entity.getFileKey());
        vo.setFolderType(entity.getFolderType());
        return vo;
    }

    /** 反查唯一绑定申请 -> 在审、历史或当前档分别复核访问范围。 */
    @Override
    public boolean checkFile(Long fileId) {
        if (relations.checkFile(fileId)) return true;
        var bound = changes.selectOne(Wrappers.lambdaQuery(ProfileChangeEntity.class)
                .select(ProfileChangeEntity::getId, ProfileChangeEntity::getArchiveId, ProfileChangeEntity::getArchiveType,
                        ProfileChangeEntity::getLicenseFileId, ProfileChangeEntity::getInvoiceFileId)
                .eq(ProfileChangeEntity::getAttachmentId, fileId).or().eq(ProfileChangeEntity::getLicenseFileId, fileId)
                .or().eq(ProfileChangeEntity::getInvoiceFileId, fileId));
        if (bound == null) return false;
        RequestUtil.requireOpenRoute("GET /openapi/srm/profile/changes/{id}");
        var type = identity(bound.getArchiveType());
        require(allowed(PROOF) && allowed(type.getDetailPermission()), "无权查看证明文件");
        var license = fileId.equals(bound.getLicenseFileId());
        var invoice = fileId.equals(bound.getInvoiceFileId());
        requireView(license || invoice ? PROFILE : CHANGE, license ? "licenseFileId" : invoice ? "invoiceFileId" : "attachmentId");
        // 当前档案仍使用的证照可随档查看，申请附件及已经替换的证照按原申请范围核验。
        if (bound.getArchiveId() != null && (license || invoice)) {
            var profile = super.getById(bound.getArchiveId());
            if (profile != null && fileId.equals(license ? profile.getLicenseFileId() : profile.getInvoiceFileId())) return true;
        }
        require(changes.exists(scope(false).eq(ProfileChangeEntity::getId, bound.getId())), "证明文件不在授权范围内");
        return true;
    }

    /** 独立创建权限绑定 -> 填充普通准入申请 -> 校验通过后同事务归档。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_PROFILE_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "提交供方准入申请")
    public Long createAdmission(ProfileAdmissionDTO input) {
        require(input.getAction() == Action.ADMIT && allowed("srm:profile:admit"), "准入操作不匹配");
        var request = new ProfileAddDTO();
        BeanUtils.copyProperties(input, request);
        return submit(request);
    }

    /** 核对资料变更路径 -> 在同一事务内复核档案、锁定组合并归档。 */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_PROFILE_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "提交供方资料变更")
    public Long createChange(ProfileAddDTO input) {
        require(input.getAction() == Action.CHANGE && allowed("srm:profile:change"), "资料变更操作不匹配");
        return submit(input);
    }

    /** 核对状态路径 -> 逐档独立发起，批量调用之间不共享事务。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_PROFILE_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "提交供方启停申请")
    public Long createStatus(ProfileAddDTO input) {
        require(Set.of(Action.ENABLE, Action.DISABLE, Action.EXIT).contains(input.getAction())
                && allowed("srm:profile:status"), "整档状态操作不匹配");
        return submit(input);
    }

    /**
     * 锁定已有档案或准备新档 -> 验证资料和权限 -> 普通准入及变更直接生效，启停清退进入双审 -> 保存申请和事件。
     * @param input 经过入口权限过滤的申请资料
     * @return 申请主键，来源变化、校验或写入失败时整笔回滚
     */
    private Long submit(ProfileAddDTO input) {
        var type = identity(input.getArchiveType());
        var row = new ProfileChangeEntity();
        var actor = RequestUtil.getRequestUserId();
        var department = RequestUtil.getRequestUser().getDepartmentId();
        // 申请人本人必须在提交后的记录范围内，不能创建无权回查或撤回的申请。
        requireApplicant(scopes.resolve(DataScopeTypeEnum.SRM_PROFILE), department);
        fields.requireEdit("srmProfileChangeCreate", "action");
        fields.requireEdit("srmProfileChangeCreate", "reason");
        row.setDepartmentId(department);
        row.setArchiveType(type.getValue());
        row.setArchiveId(input.getArchiveId());
        row.setAction(input.getAction());
        row.setReason(input.getReason().strip());
        row.setAttachmentId(input.getAttachmentId());
        row.setVersion(1);
        row.setStatus(State.PENDING);
        if (row.getArchiveId() != null) {
            require(allowed(type.getDetailPermission()), "缺少原档详情权限");
            require(input.getArchiveVersion() != null && input.getVersion() != null, "缺少来源版本");
            row.setArchiveVersion(input.getArchiveVersion());
            row.setProfileVersion(input.getVersion());
            // 本地人员复用原档权限。应用不能通过准入流程绕开外部专用接口的来源和版本核验。
            var archive = lockForWrite(type, row.getArchiveId(), row.getArchiveVersion());
            row.setPrevious(lockedSource(type, row, archive));
            require(!changes.exists(Wrappers.lambdaQuery(ProfileChangeEntity.class)
                    .eq(ProfileChangeEntity::getArchiveId, row.getArchiveId()).eq(ProfileChangeEntity::getStatus, State.PENDING)),
                    "该档案已有在审申请");
        } else {
            require(row.getAction() == Action.ADMIT, "请先选择档案");
        }
        // 申请人先按当前动态字段权限校验，仅保留规范化差异，审批时再次复核。
        if (row.getAction() == Action.ADMIT || row.getAction() == Action.CHANGE) {
            input.setProfileExtensions(designs.validatePatch(PROFILE, row.getArchiveId(), input.getProfileExtensions(),
                    row.getAction() == Action.ADMIT));
        }
        // 固定变更范围，启停接口不允许夹带资料变更。
        switch (row.getAction()) {
            case ADMIT -> prepareAdmission(type, row, input);
            case CHANGE -> prepareChange(type, row, input);
            case ENABLE, DISABLE, EXIT -> {
                // 启停入口不得借用资料变更的分类调整权限。
                require(input.getCategoryVersions() == null && input.getCategoryIds() == null && input.getPrimaryCategoryId() == null,
                        "整档启停不能调整供货分类");
                prepareStatus(type, row);
            }
        }
        if (row.getAction() == Action.ADMIT || row.getAction() == Action.CHANGE) {
            validateProfile(row.getProposed());
            // 申请人只能选用有权查看的人员，已有资料的未知引入人可保留为空。
            validatePeople(row.getProposed(), row.getPrevious(), true);
            row.setProfileExtensions(new ProfileChangeEntity.ExtensionPatch(input.getProfileExtensions()));
        } else {
            require(input.getProfileExtensions() == null || input.getProfileExtensions().isEmpty(), "启停不能修改档案动态字段");
        }
        // 仅复核本次新增绑定的证明，不复制历史文件关系。
        bindFiles(row);
        route(row, actor);
        // 固定字段按公司设计执行服务器必填与合法值规则。
        designs.validateRequired(CHANGE, row, null);
        if (row.getProfileExtensions() != null) designs.validateRequired(PROFILE, row.getProposed(),
                row.getAction() == Action.ADMIT ? null : row.getPrevious());
        row.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.SRM_PROFILE));
        RequestUtil.verifyCurrentSession();
        // 泛微 04 的询价接入不在本系统范围，普通准入和 05 直接归档，申请记录须保留新档主键。
        if (row.getStage() == Stage.ARCHIVE) {
            // 原档、准入扩展、组合与申请均在同一事务，任一失败全部撤销。
            apply(type, row);
            if (row.getAction() == Action.CHANGE && row.getProposed().getCategoryIds() != null) {
                // 对照页面打开时全部组合版本，按实变动作校验权限并保留恢复组合的历史。
                relations.changeCategories(row.getArchiveId(), row.getProposed().getCategoryIds(),
                        row.getProposed().getPrimaryCategoryId(), row.getProposed().getOwnerId(), input.getCategoryVersions());
            }
        }
        try {
            require(changes.insert(row) == 1, "提交申请失败");
        } catch (DuplicateKeyException conflict) {
            log.error("供方准入 - 申请冲突, archiveId: {}", row.getArchiveId());
            throw new BusinessException("该档案或新建编码已在审");
        }
        designs.save(CHANGE, row.getId(), input.getExtensions(), true);
        // 直接归档写最终结果，不能留下虚假的待审批事件。
        event(row, row.getStage(), row.getStatus(), null);
        log.info("供方准入 - 提交申请, id: {}", row.getId());
        return row.getId();
    }

    /** 校验本人部门 -> 按创建人或部门范围决定能否建单，仓库范围不能用于档案申请。 */
    static void requireApplicant(ResolvedDataScope scope, Long department) {
        require(department != null && department > 0, "申请人缺少所属部门");
        if (!inApplicantScope(scope, department)) {
            log.error("供方准入 - 申请超出数据范围, department: {}", department);
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "无本人部门的档案申请权限");
        }
    }

    /** 预判办理入口与实际受理均要求本人属于申请范围。 */
    private static boolean inApplicantScope(ResolvedDataScope scope, Long department) {
        return switch (scope.kind()) {
            case ALL, SELF, SELF_OR_DEPARTMENTS -> true;
            case DEPARTMENTS -> scope.departmentIds().contains(department);
            default -> false;
        };
    }

    /**
     * 锁定有效原档并核对版本 -> 本地人员沿用业务授权，应用不得绕开来源专用写入口。
     * @param type 经权限校验的原档身份
     * @param archiveId 目标档案
     * @param version 主档期望版本，独立动态值及仅核对节点来源时为空，实际归档仍须核验原版本
     * @return 事务内锁定的原档，应用越界或版本冲突时终止写入
     */
    private PartnerArchiveEntity lockForWrite(PartnerArchiveEnum type, Long archiveId, Integer version) {
        // 在数据库锁内判断真实来源，不接受调用方提交的来源信息。
        var archive = archives.lock(type, archiveId, version);
        if (PartnerArchiveService.blocksOpenWrite(archive)) {
            // 日志中不记录来源标识、应用凭据及申请资料。
            log.error("供方准入 - 应用不可通过本入口修改来源档案, archiveId: {}", archiveId);
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请通过来源系统的专用同步接口更新档案");
        }
        return archive;
    }

    /**
     * 启用及关联准入复核核准范围 -> 锁定身份扩展和准入记录 -> 校验版本并形成变更前资料。
     * @param type 档案身份
     * @param row 申请所携带的操作和版本
     * @param archive 已锁定且核对身份、来源和版本的主档
     * @return 提交或审批时的原值，核准范围不足或版本变化时拒绝
     */
    private ProfileSnapshot lockedSource(PartnerArchiveEnum type, ProfileChangeEntity row, PartnerArchiveEntity archive) {
        // 修改既有资料、停用或清退均不增加合作资格。只有准入和启用可能扩大业务使用范围。
        if (row.getAction() == Action.ADMIT || row.getAction() == Action.ENABLE) {
            require(PartnerArchiveService.allowsEnable(archive), "当前供方未获核准，不能启用或关联准入");
        }
        // 锁住原档的供应商或加工厂扩展，防止来源同步同时改写供货类型。
        row.setExtensionVersion(archives.lockExtensionVersion(type, row.getArchiveId(), row.getExtensionVersion()));
        // 准入扩展和主档各自核对版本，没有准入记录时只有版本零可以关联。
        var profile = super.getOne(Wrappers.lambdaQuery(ProfileEntity.class)
                .eq(ProfileEntity::getId, archive.getId()).last("FOR UPDATE"));
        require(Objects.equals(row.getProfileVersion(), profile == null ? 0 : profile.getVersion()), "准入档案已变化，请刷新后重新提交");
        // 用真实原档与供货组合数量留存申请基线。
        var data = original(archive, profile, type == PartnerArchiveEnum.SUPPLIER
                ? suppliers.getById(archive.getId()).getSupplierType() : null);
        data.setRelationCount(super.baseMapper.impacts(List.of(archive.getId())).stream()
                .map(ProfileDao.Impact::quantity).findFirst().orElse(0));
        return data;
    }

    /** 验证首次准入与身份 -> 新档准备自动编码 -> 锁分类生成对比资料。 */
    private void prepareAdmission(PartnerArchiveEnum type, ProfileChangeEntity row, ProfileAddDTO input) {
        var before = row.getPrevious();
        var data = new ProfileSnapshot();
        BeanUtils.copyProperties(input, data);
        // 加工厂按档案身份确定，不要求在隐藏的面辅料类型中再次选择。
        if (type == PartnerArchiveEnum.FACTORY) data.setSupplyType(Supply.FACTORY.name());
        // 泛微 04 无票类型固定两个税点为零，不沿用切换票种前的输入。
        if (Kind.NONE.name().equals(data.getInvoiceKind())) {
            data.setInvoiceRate(BigDecimal.ZERO);
            data.setActualRate(BigDecimal.ZERO);
        }
        if (before == null) {
            require(allowed(operation(type, "create")), "缺少原档新建权限");
            // 新档字段按对应身份要求逐项验证，不复用另一身份的字段授权。
            var values = new BeanWrapperImpl(input);
            for (String key : ARCHIVE_FIELDS) {
                if (values.getPropertyValue(key) != null) fields.requireEdit(type.getFieldResourceCode(), key);
            }
            require(StringUtils.isNotBlank(data.getName()), "新档全称必填");
            if (type == PartnerArchiveEnum.FACTORY) {
                require(StringUtils.isNoneBlank(data.getShortName(), data.getEmail(), data.getContactName(),
                        data.getContactPhone(), data.getAddress()), "新增加工厂需填写简称、邮箱、联系人、电话和地址");
            } else {
                fields.requireEdit(type.getFieldResourceCode(), "supplierType");
            }
            if (StringUtils.isEmpty(data.getCode())) data.setCode(archives.generateCode(type));
            validateCode(data.getCode());
            require(!archives.lambdaQuery().eq(PartnerArchiveEntity::getArchiveType, type.getValue())
                    .eq(PartnerArchiveEntity::getCode, data.getCode()).exists(), "原档编码已存在，请比对后关联");
            // 历史待审准入的编码尚未写入原档，不能被新流程抢用。
            require(!changes.exists(Wrappers.lambdaQuery(ProfileChangeEntity.class)
                    .eq(ProfileChangeEntity::getArchiveType, type.getValue()).eq(ProfileChangeEntity::getStatus, State.PENDING)
                    .eq(ProfileChangeEntity::getPendingCode, data.getCode())), "该编码已有在审准入申请");
            row.setPendingCode(data.getCode());
            data.setStatus(PartnerArchiveEnum.STATUS_ENABLED);
        } else {
            require(!before.getAdmitted(), "档案已准入");
            require(Objects.equals(before.getStatus(), PartnerArchiveEnum.STATUS_ENABLED), "已停用档案请先办理启用");
            // 关联原档不接收原档改写，即使请求夹带资料也以锁定行替换。
            var values = new BeanWrapperImpl(data);
            var source = new BeanWrapperImpl(before);
            for (String key : ARCHIVE_FIELDS) values.setPropertyValue(key, source.getPropertyValue(key));
            require(input.getSupplyType() == null || Objects.equals(input.getSupplyType(), before.getSupplyType()), "供货类型与原档不一致");
            data.setSupplyType(before.getSupplyType());
            data.setStatus(before.getStatus());
        }
        require((type == PartnerArchiveEnum.FACTORY) == Supply.FACTORY.name().equals(data.getSupplyType()), "供货类型与身份不一致");
        // 缺失原档创建人不将导入账户或跟单人自动设置为引入人。
        if (data.getIntroducerId() == null) data.setIntroducerId(before == null
                ? RequestUtil.getRequestUserId() : before.getIntroducerId());
        if (data.getOwnerId() == null) data.setOwnerId(data.getIntroducerId());
        fields.requireEdit("srmProfileCreate", "categoryIds");
        fields.requireEdit("srmProfileCreate", "primaryCategoryId");
        checkCategories(data);
        // 分类已在当前事务锁定，只从校验通过的加工厂分类带入所关联的工艺。
        if (type == PartnerArchiveEnum.FACTORY) resolveCrafts(data);
        data.setAdmitted(true);
        row.setProposed(data);
    }

    /**
     * 批量读取分类工艺关联 -> 复核来源权限并锁定工艺 -> 按分类和关联顺序去重拼接；无映射沿用手工填写。
     * @param data 通过身份和目录校验的加工厂准入资料，来源缺失或超长时拒绝
     */
    private void resolveCrafts(ProfileSnapshot data) {
        // 规范目录的工艺节点没有独立业务服务，沿用目录子表 DAO 一次读取本次准入涉及的映射。
        var nodes = directoryNodes.selectList(Wrappers.lambdaQuery(SrmDirectoryNodeEntity.class)
                .select(SrmDirectoryNodeEntity::getCategoryId, SrmDirectoryNodeEntity::getCraftId)
                .in(SrmDirectoryNodeEntity::getCategoryId, data.getCategoryIds())
                .isNotNull(SrmDirectoryNodeEntity::getCraftId).orderByAsc(SrmDirectoryNodeEntity::getId).last("FOR SHARE"));
        if (nodes.isEmpty()) return;
        // 目录有工艺关联时不能用手填值替换或借准入读取未授权工艺名称。
        requireView("srmDirectory", "craftIds");
        require(allowed(ProductArchiveEnums.PERM_CRAFT_QUERY), "请先核对工艺说明查询权限");
        requireView(ProductArchiveEnums.RESOURCE_CRAFT, "name");
        RequestUtil.requireOpenRoute("GET /openapi/srm/directory/{id}");
        RequestUtil.requireOpenRoute("GET /openapi/product/craft/page");
        // 按持久化顺序分组，和目录详情保持一致，不能按工艺名称排序后改变业务顺序。
        var byCategory = nodes.stream().collect(Collectors.groupingBy(SrmDirectoryNodeEntity::getCategoryId,
                Collectors.mapping(SrmDirectoryNodeEntity::getCraftId, Collectors.toList())));
        // 保留所选分类原序，去掉重复工艺来源。
        var ids = data.getCategoryIds().stream().flatMap(id -> byCategory.getOrDefault(id, List.of()).stream()).distinct().toList();
        // 同批锁定全部工艺，避免逐分类查询或读取已移除的工艺。
        var names = crafts.lambdaQuery().select(ProductCraftEntity::getId, ProductCraftEntity::getName)
                .in(ProductCraftEntity::getId, ids).orderByAsc(ProductCraftEntity::getId).last("FOR SHARE").list().stream()
                .collect(Collectors.toMap(ProductCraftEntity::getId, ProductCraftEntity::getName));
        require(names.size() == ids.size(), "工艺说明已被移除，请先核实供货分类");
        // 工艺文字归档后不随目录改名变化，超过原字段长度禁止截断。
        var text = ids.stream().map(names::get).distinct().collect(Collectors.joining("、"));
        require(text.length() <= CRAFT_TEXT_LIMIT, "分类带出的加工工艺超过 500 字，请先核实工艺说明");
        data.setProcessCraft(text);
    }

    /**
     * 按原档身份合并可写差异 -> 显式调整分类时补齐前后路径，其他变更不触碰组合 -> 拒绝空变更。
     * @param type 原档身份
     * @param row 已锁定来源的申请
     * @param input 本人实际提交的字段，来源不匹配或无有效变化时拒绝
     */
    private void prepareChange(PartnerArchiveEnum type, ProfileChangeEntity row, ProfileAddDTO input) {
        // 不允许借资料修改替代首次准入。
        var before = row.getPrevious();
        require(before.getAdmitted(), "档案尚未准入");
        require(!Boolean.TRUE.equals(before.getExited()), "已清退，请先办理启用");
        // 以加锁的资料为基线，未提交或无修改权的字段保留原值。
        var baseline = new ProfileAddDTO();
        BeanUtils.copyProperties(before, baseline);
        // 原档身份始终取锁内值。仅供应商可以调整面辅料范围，不能转换为加工厂。
        var merged = fields.merge(baseline, input);
        boolean typeChanged = !Objects.equals(merged.getSupplyType(), before.getSupplyType());
        if (typeChanged) {
            require(type == PartnerArchiveEnum.SUPPLIER && allowed("partner:supplier:update"), "缺少供应商档案修改权限");
            RequestUtil.requireOpenRoute("PUT /openapi/partner/supplier");
            fields.requireEdit(PROFILE, "supplyType");
            fields.requireEdit("partnerSupplier", "supplierType");
            supplierType(merged.getSupplyType());
        }
        // 泛微 05 加工厂不开放分类变更及其带出的工艺，直接请求也必须受相同限制。
        if (type == PartnerArchiveEnum.FACTORY) {
            require(merged.getCategoryIds() == null && merged.getPrimaryCategoryId() == null && merged.getCategoryVersions() == null
                    && Objects.equals(merged.getProcessCraft(), before.getProcessCraft()), "加工厂资料变更不能修改供货分类或加工工艺");
        }
        // 保留原档只读项并叠加资料差异。
        var data = new ProfileSnapshot();
        BeanUtils.copyProperties(before, data);
        BeanUtils.copyProperties(merged, data);
        // 分组调整不能因缺少版本或部分授权而意外解除其他分类。
        if (merged.getCategoryIds() != null || merged.getPrimaryCategoryId() != null || merged.getCategoryVersions() != null) {
            // 申请内留存变更前后全路径，供以后核对。
            prepareCategories(type, before, data, merged.getCategoryVersions());
        } else if (typeChanged) {
            // 未请求调整组合时，核对本档全部有效分类，不以当前用户可见的部分组合取代全量。
            var ids = relationRows.selectList(Wrappers.lambdaQuery(RelationEntity.class)
                    .select(RelationEntity::getCategoryId).eq(RelationEntity::getArchiveId, before.getArchiveId())
                    .eq(RelationEntity::getEnabled, true).orderByAsc(RelationEntity::getId).last("FOR UPDATE"))
                    .stream().map(RelationEntity::getCategoryId).toList();
            require(!ids.isEmpty(), "请一并选择供货分类和主要分类");
            var categories = super.baseMapper.categories(ids);
            require(categories.size() == ids.size() && categories.stream().allMatch(c -> matchesSupply(data.getSupplyType(), c.mainName())),
                    "现有供货分类与供货类型不匹配或已停用，请在供货分类中一并调整");
        }
        // 扩展字段已由公司页面设计服务裁剪成实际变化。
        require(!data.equals(before) || input.getProfileExtensions() != null && !input.getProfileExtensions().isEmpty(),
                "未发现资料变化");
        row.setProposed(data);
    }

    /**
     * 核对组合来源和分类授权 -> 比较全量版本并保存原路径 -> 检验分类唯一性、供货身份和主次差异。
     * @param type 档案身份
     * @param before 变更前的资料，填入原先有效的分类和主要项
     * @param data 拟归档的新资料
     * @param versions 详情打开时的全部分类版本，不可见、缺失或变化时禁止局部覆盖
     */
    private void prepareCategories(PartnerArchiveEnum type, ProfileSnapshot before, ProfileSnapshot data,
                                   Map<Long, Integer> versions) {
        // 开放应用需同时持有读取组合台账的独立路由。
        RequestUtil.requireOpenRoute("GET /openapi/srm/relation/archive/{archiveId}");
        // 组合服务还将按实际增减、恢复、主次动作分别核权。
        fields.requireEdit(PROFILE, "categoryIds");
        fields.requireEdit(PROFILE, "primaryCategoryId");
        // 仅按原档可信标识读取当前有效分类和解除历史，不能由请求指定来源。
        var original = new ProfileVO();
        original.setArchiveId(before.getArchiveId());
        loadCategories(type, original);
        // 提交前预检并发；真正写入时组合服务在锁内再次核对完整版本。
        require(versions != null && versions.equals(original.getCategoryVersions()),
                "供货分类已变化或无法完整查看，请刷新后重试");
        // 保留提交时的原路径，不能用提交后的现状覆盖。
        before.setCategoryIds(original.getCategoryIds());
        before.setCategoryPaths(original.getCategoryPaths());
        before.setPrimaryCategoryId(original.getPrimaryCategoryId());
        before.setPrimaryCategoryPath(original.getPrimaryCategoryPath());
        // 只改变勾选次序不构成分类调整。
        checkCategories(data);
        require(!new HashSet<>(before.getCategoryIds()).equals(new HashSet<>(data.getCategoryIds()))
                || !Objects.equals(before.getPrimaryCategoryId(), data.getPrimaryCategoryId()), "供货分类和主次没有变化");
    }

    /** 校验原档状态操作权 -> 供应商启用时先排除已知重名 -> 复制不变资料，只设置状态和清退标记。 */
    private void prepareStatus(PartnerArchiveEnum type, ProfileChangeEntity row) {
        var before = row.getPrevious();
        boolean enable = row.getAction() == Action.ENABLE;
        require(allowed(operation(type, enable ? "enable" : "disable")), "缺少原档启停操作权限");
        fields.requireEdit(type.getFieldResourceCode(), "status");
        require(before.getAdmitted(), "尚未准入请走原档启停");
        require(!(Boolean.TRUE.equals(before.getExited()) && row.getAction() == Action.EXIT), "档案已清退");
        int target = enable ? PartnerArchiveEnum.STATUS_ENABLED : PartnerArchiveEnum.STATUS_DISABLED;
        require(row.getAction() == Action.EXIT || !Objects.equals(target, before.getStatus()), "当前档案已处于目标状态");
        // 已能判定的重名冲突在申请前提示，不生成无法生效的待办。
        if (enable && type == PartnerArchiveEnum.SUPPLIER) {
            archives.validateSupplierEnable(Set.of(row.getArchiveId()));
        }
        var data = new ProfileSnapshot();
        BeanUtils.copyProperties(before, data);
        data.setStatus(target);
        data.setExited(row.getAction() == Action.EXIT);
        row.setProposed(data);
    }

    /** 原档身份 -> 固定操作权限前缀。 */
    private String operation(PartnerArchiveEnum type, String action) {
        return (type == PartnerArchiveEnum.SUPPLIER ? "partner:supplier:" : "partner:factory:") + action;
    }

    /** 首尾空白、禁用符号及长度 -> 拒绝截断或静默清洗。 */
    public static void validateCode(String code) {
        if (code == null || code.isEmpty()) return;
        require(code.equals(code.strip()) && !StringUtils.containsAny(code, "/*?~")
                && code.codePointCount(0, code.length()) <= 60, "新档编码限60位，禁止首尾空白及 / * ? ~");
    }

    /** 票据及供货类型白名单 -> 校验网址协议及主机。财务负责确认票税。 */
    static void validateProfile(ProfileSnapshot data) {
        require(Arrays.stream(Supply.values()).anyMatch(v -> v.name().equals(data.getSupplyType())), "供货类型不合法");
        if (Supply.FACTORY.name().equals(data.getSupplyType())) {
            require(StringUtils.isNoneBlank(data.getProcessType(), data.getProcessCraft()), "加工厂需填写加工类型和工艺");
        } else require(StringUtils.isAllBlank(data.getProcessType(), data.getProcessCraft()), "供应商不能填写加工工艺");
        require(Arrays.stream(Ability.values()).anyMatch(v -> v.name().equals(data.getInvoiceAbility())), "请选择开票能力");
        require(data.getInvoiceKind() == null || Arrays.stream(Kind.values()).anyMatch(v -> v.name().equals(data.getInvoiceKind())),
                "票种无效");
        if (StringUtils.isBlank(data.getWebsite())) return;
        try {
            var uri = new URI(data.getWebsite());
            require(("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null && uri.getRawUserInfo() == null, "网址应为无账号信息的 HTTP(S) 地址");
        } catch (URISyntaxException e) {
            log.error("供方准入 - 网址格式无效, archiveId: {}", data.getArchiveId());
            throw new BusinessException("联系网址不合法");
        }
    }

    /**
     * 外部准入只写首批本地资料。主档已由来源事务持锁，分类和人员仍按本地范围复核。
     * 步骤一 -> 校验准入、创建字段与关联权限 -> 步骤二 -> 核对分类、维护人及唯一主要分类
     * -> 步骤三 -> 新增资料并在同一事务初始化组合，不接管已有资料或评分。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void initializeExternal(Long archiveId, Integer supplierType, List<Long> categoryIds, Long primaryCategoryId, Long ownerId) {
        require(allowed("srm:profile:admit") && allowed("system:user:query"), "缺少准入或维护人查询权限");
        RequestUtil.requireOpenRoute("GET /openapi/srm/directory/page");
        requireView("systemUser", "realName");
        for (String key : List.of("categoryIds", "primaryCategoryId", "ownerId", "supplyType")) {
            fields.requireEdit("srmProfileCreate", key);
        }
        require(archiveId != null && ownerId != null && primaryCategoryId != null && categoryIds != null,
                "首次供货组合请同时提供供货分类、主要分类和维护人");
        require(super.getOne(Wrappers.lambdaQuery(ProfileEntity.class).eq(ProfileEntity::getId, archiveId)
                .last("FOR UPDATE")) == null, "已建立本地组合，请移除首批组合参数并在本地维护");
        var data = new ProfileSnapshot();
        data.setArchiveId(archiveId);
        data.setArchiveType(PartnerArchiveEnum.SUPPLIER_VALUE);
        data.setSupplyType(supply(PartnerArchiveEnum.SUPPLIER_VALUE, supplierType));
        data.setOwnerId(ownerId);
        data.setInvoiceAbility(Ability.UNKNOWN.name());
        data.setCategoryIds(categoryIds);
        data.setPrimaryCategoryId(primaryCategoryId);
        checkCategories(data);
        // 原系统引入人未知，不能把开放应用或本地维护人虚构成引入人。
        require(users.visibleNames(Set.of(ownerId)).containsKey(ownerId)
                && users.count(Wrappers.lambdaQuery(UserEntity.class).eq(UserEntity::getId, ownerId)
                .eq(UserEntity::getDisabledFlag, false)) == 1, "维护人不可用或超出授权范围");
        var profile = new ProfileEntity();
        profile.setId(archiveId);
        profile.setArchiveId(archiveId);
        profile.setSupplyType(data.getSupplyType());
        profile.setOwnerId(ownerId);
        profile.setInvoiceAbility(data.getInvoiceAbility());
        profile.setVersion(1);
        profile.setExited(false);
        designs.validateRequired(PROFILE, data, null);
        require(super.save(profile), "外部供应商供货资料初始化失败");
        designs.save(PROFILE, archiveId, null, true);
        relations.initialize(archiveId, categoryIds, primaryCategoryId, ownerId);
    }

    /**
     * 核对人员必填项 -> 按实际人员去重并检查启用 -> 提交时再核对本次选人的数据范围。
     * @param data 拟生效的资料
     * @param before 原档锁定值或历史申请原值，首次新建时为空
     * @param submitting 申请人提交时检查新增人员可见性，历史审批仅重查人员有效性
     */
    private void validatePeople(ProfileSnapshot data, ProfileSnapshot before, boolean submitting) {
        // 外部初始化时可能只提供维护人。允许保留存量空值，不能清空已知引入人或跳过新准入必填。
        boolean unknownIntroducer = before != null && Boolean.TRUE.equals(before.getAdmitted()) && before.getIntroducerId() == null;
        require(data.getOwnerId() != null && (data.getIntroducerId() != null || unknownIntroducer), "请核实引入人和维护人");
        // 同一人兼任时只查一次，绝不将技术账号填到空缺的引入人字段。
        var ids = Stream.of(data.getOwnerId(), data.getIntroducerId()).filter(Objects::nonNull).collect(Collectors.toSet());
        require(users.count(Wrappers.lambdaQuery(UserEntity.class).in(UserEntity::getId, ids)
                .eq(UserEntity::getDisabledFlag, false)) == ids.size(), "引入人或维护人不可用");
        if (!submitting) return;
        // 分别比较两个角色，避免未变的维护人恰好也是新引入人时漏掉对新增人选的授权检查。
        var changed = new HashSet<Long>();
        if (before == null || !Objects.equals(data.getOwnerId(), before.getOwnerId())) changed.add(data.getOwnerId());
        if (data.getIntroducerId() != null && (before == null || !Objects.equals(data.getIntroducerId(), before.getIntroducerId()))) {
            changed.add(data.getIntroducerId());
        }
        // 允许本人，选择他人则需要员工查询和逐人可见。
        changed.remove(RequestUtil.getRequestUserId());
        require(changed.isEmpty() || allowed("system:user:query") && users.visibleNames(changed).size() == changed.size(), "人员超出授权范围");
    }

    /** 唯一主要 -> 启用及身份核对 -> 保存审批当时的全路径。 */
    private void checkCategories(ProfileSnapshot data) {
        var ids = data.getCategoryIds();
        require(ids != null && !ids.isEmpty() && ids.contains(data.getPrimaryCategoryId())
                && new HashSet<>(ids).size() == ids.size(), "请选择不重复的供货分类并指定唯一主要分类");
        require(allowed("srm:directory:query"), "缺少供货分类权限");
        requireView("srmDirectory", "mainName", "firstName", "name");
        var paths = super.baseMapper.categories(ids).stream().collect(Collectors.toMap(ProfileDao.Category::id, Function.identity()));
        require(paths.size() == ids.size(), "分类已停用或不存在");
        for (var category : paths.values()) {
            var main = category.mainName();
            require(matchesSupply(data.getSupplyType(), main), "所选分类与供货类型不匹配");
        }
        var names = ids.stream().map(id -> paths.get(id).path()).toList();
        require(data.getCategoryPaths() == null || data.getCategoryPaths().equals(names), "分类路径已变化，请重新提交");
        data.setCategoryPaths(names);
        data.setPrimaryCategoryPath(paths.get(data.getPrimaryCategoryId()).path());
    }

    /** 准入与变更使用同一组主类规则，面辅料不能包含加工厂分类。 */
    static boolean matchesSupply(String supply, String main) {
        return Supply.BOTH.name().equals(supply)
                ? "面料".equals(main) || "辅料".equals(main)
                : Arrays.stream(Supply.values()).anyMatch(s -> s.name().equals(supply) && s.getDesc().equals(main));
    }

    /** 排除沿用的证照 -> 私有目录、本人上传及重复绑定检查。 */
    private void bindFiles(ProfileChangeEntity row) {
        var previous = row.getPrevious();
        var data = row.getProposed();
        if (previous == null || !Objects.equals(data.getLicenseFileId(), previous.getLicenseFileId())) {
            row.setLicenseFileId(data.getLicenseFileId());
        }
        if (previous == null || !Objects.equals(data.getInvoiceFileId(), previous.getInvoiceFileId())) {
            row.setInvoiceFileId(data.getInvoiceFileId());
        }
        var ids = Stream.of(row.getLicenseFileId(), row.getInvoiceFileId(), row.getAttachmentId()).filter(Objects::nonNull).sorted().toList();
        require(ids.size() == new HashSet<>(ids).size(), "不同凭据不能共用同一文件");
        if (!ids.isEmpty()) require(allowed(PROOF) && allowed("support:file:upload"), "缺少证照或上传权限");
        for (var id : ids) archives.verifyBinding(id, null, PartnerArchiveService.FIELD_IMAGE_FILE_ID_1);
    }

    /**
     * 泛微 04 普通准入、05 资料变更直接归档 -> 08 启停清退按双总监分派，开发演练仅派给本人。
     * @param row 待提交的单档申请
     * @param applicant 当前申请人，无身份或正式流程配置有误时拒绝
     */
    private void route(ProfileChangeEntity row, Long applicant) {
        // 未接入钉钉询价的普通准入不经过总监及 IT，信息变更同样由发起节点直接到结束。
        require(applicant != null, "无法确认申请人，请重新登录");
        if (row.getAction() == Action.ADMIT || row.getAction() == Action.CHANGE) {
            // APPROVED 表示已生效，ARCHIVE 区分直接归档和人工审批。
            row.setStage(Stage.ARCHIVE);
            row.setStatus(State.APPROVED);
            return;
        }
        // 仅开发环境管理员新发起的演练单，两个节点及通知都归本人，避免改变已有审批分派。
        if (rules.adminTrial() && applicant.equals(RequestUtil.getRequestUserId())) {
            row.setFirstDirector(applicant);
            row.setSecondDirector(applicant);
        } else {
            // 顺序由服务端岗位配置确定，末位是指定的设计总监，前面的供应链总监按全岗会签。
            var directors = rules.statusDirectors(applicant);
            require(directors.size() >= 2 && !directors.contains(applicant) && new HashSet<>(directors).size() == directors.size(),
                    "请核对供应链总监和设计总监，两人须不同且均不能为申请人");
            // 对外不暴露名单。保留全量成员用于岗位变更复核，另存剩余人员用于本人待签查询。
            var supply = List.copyOf(directors.subList(0, directors.size() - 1));
            row.getProposed().setSupplyDirectors(supply);
            if (supply.size() > 1) row.getProposed().setPendingSupplyDirectors(supply);
            row.setFirstDirector(directors.getFirst());
            row.setSecondDirector(directors.getLast());
        }
        // 08 必须从供应链总监开始，不能直接转入第二节点。
        row.setStage(Stage.DIRECTOR1);
        row.setApproverId(row.getProposed().getPendingSupplyDirectors() == null ? row.getFirstDirector() : null);
    }

    /**
     * 核对当前节点及分派 -> 普通申请禁止自审 -> 仅开发管理员本人新发起、双节点均派给本人的启停清退可演练。
     * @param row 从数据库读取的申请
     * @param actor 当前登录人
     * @return 未授权或节点冲突时返回 false
     */
    private boolean assigned(ProfileChangeEntity row, Long actor) {
        // 在途旧单继续使用原来的总监、财务分派，不能按新路由自动归档。
        if (actor == null || row.getStage() == null) return false;
        // 08 多人会签没有唯一审批人，只允许尚未签署的原始成员处理。
        if (row.getStage() == Stage.DIRECTOR1 && row.getApproverId() == null) {
            var data = row.getProposed();
            return row.getAction() != Action.ADMIT && row.getAction() != Action.CHANGE && !actor.equals(row.getCreateBy())
                    && data.getPendingSupplyDirectors() != null && data.getPendingSupplyDirectors().contains(actor)
                    && data.getSupplyDirectors() != null && data.getSupplyDirectors().contains(actor);
        }
        // 单人节点仍以申请表中的当前负责人为准。
        if (!actor.equals(row.getApproverId())) return false;
        // 当前待办必须与申请时保存的节点人匹配，直接归档没有人工操作。
        boolean matches = switch (row.getStage()) {
            case DIRECTOR1 -> actor.equals(row.getFirstDirector());
            case DIRECTOR2 -> actor.equals(row.getSecondDirector());
            case FINANCE -> actor.equals(row.getFinanceId());
            case ARCHIVE -> false;
        };
        if (!matches || !actor.equals(row.getCreateBy())) return matches;
        // 演练资格每次重新验证。历史单及真实分派即使由管理员申请也不能代审。
        return row.getAction() != Action.ADMIT && row.getAction() != Action.CHANGE
                && actor.equals(row.getFirstDirector()) && actor.equals(row.getSecondDirector())
                && row.getFinanceId() == null && rules.adminTrial();
    }

    /**
     * 对照原路由验证当前在职审批人 -> 岗位或指定人变化时终止本次办理，原单须撤回重提。
     * @param row 已锁定的正式启停申请
     */
    private void checkStatusDirectors(ProfileChangeEntity row) {
        // 未保存岗位名单的历史单仍以原两人配置为准。
        var supply = row.getProposed().getSupplyDirectors();
        if (supply == null) {
            require(rules.directors(row.getCreateBy()).equals(List.of(row.getFirstDirector(), row.getSecondDirector())),
                    "审批负责人已调整，请撤回重提");
            return;
        }
        // 新申请核验整组人员，不能因部分人员调岗而静默少签。
        var current = rules.statusDirectors(row.getCreateBy());
        require(current.size() == supply.size() + 1 && current.getLast().equals(row.getSecondDirector())
                && supply.equals(current.subList(0, supply.size())), "会签岗位或设计总监已调整，请撤回重提");
    }

    /**
     * 供应链总监签署 -> 多人时移除本次处理人，仍有人待签则保留原节点 -> 最后一人同意后交设计总监。
     * @param row 原第一节点申请
     * @param actor 已通过实时校验的签署人
     */
    private void signSupply(ProfileChangeEntity row, Long actor) {
        // 普通单人及旧单没有待签列表。
        var pending = row.getProposed().getPendingSupplyDirectors();
        if (pending != null) {
            // 只移除当前操作者，其他会签人保持原待办。
            var remaining = pending.stream().filter(id -> !actor.equals(id)).toList();
            row.getProposed().setPendingSupplyDirectors(remaining);
            if (!remaining.isEmpty()) return;
        }
        // 所有供应链总监均已签署，才允许转入第二节点。
        row.setStage(Stage.DIRECTOR2);
        row.setApproverId(row.getSecondDirector());
    }

    /** 校验总监分派 -> 逐节点流转。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_PROFILE_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "审批供方档案申请")
    public void updateDecision(ProfileUpdateDTO input) {
        decide(input, false, false);
    }

    /** 仅处理旧单的财务复核 -> 同事务落档、初始化组合或重算。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_PROFILE_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "财务复核供方资料")
    public void updateFinance(ProfileUpdateDTO input) {
        decide(input, true, false);
    }

    /** 本人撤回 -> 保留申请与已处理节点记录。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_PROFILE_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "撤回供方档案申请")
    public void updateWithdrawal(ProfileUpdateDTO input) {
        decide(input, false, true);
    }

    /** 先锁申请、核版本与当前授权 -> 验证路由及本人身份 -> 推进、终止或生效 -> 追加事件。 */
    private void decide(ProfileUpdateDTO input, boolean finance, boolean withdrawal) {
        var row = changes.selectOne(scope(false).eq(ProfileChangeEntity::getId, input.getId()).last("FOR UPDATE"));
        require(row != null && row.getStatus() == State.PENDING && Objects.equals(input.getVersion(), row.getVersion()),
                "无权访问或申请已处理，请刷新");
        var type = identity(row.getArchiveType());
        var actor = RequestUtil.getRequestUserId();
        var stage = row.getStage();
        // 提前记录原分派模式，最后一人签署后审批人会变成设计总监。
        boolean countersign = !withdrawal && stage == Stage.DIRECTOR1 && row.getApproverId() == null;
        var decision = withdrawal ? State.WITHDRAWN : input.getDecision();
        if (withdrawal) {
            require(allowed(WITHDRAW) && Objects.equals(actor, row.getCreateBy()), "仅申请人可以撤回");
        } else {
            require(allowed(finance ? FINANCE : APPROVE) && finance == (stage == Stage.FINANCE)
                    && assigned(row, actor), "当前节点不可办理");
            require(allowed(type.getDetailPermission()), "缺少原档详情权限");
            fields.requireEdit(CHANGE, "opinion");
            requireView(CHANGE, "action", "reason", "stage", "status");
            // 不能从无权查看材料的入口盲批。驳回或退回仍可要求申请人补正材料。
            if (decision == State.APPROVED) require(canApprove(row, type), "缺少本次审批所需的来源、票据、分类或证明查看权");
            require(decision != null && Set.of(State.APPROVED, State.REJECTED, State.RETURNED).contains(decision)
                    && StringUtils.isNotBlank(input.getOpinion()), "请选择审批结论并填写意见");
            // 08 的正式审批仍复查当前总监配置。旧 04/05 沿用提交时的实名分派，不再依赖已移除的财务配置。
            if (row.getAction() != Action.ADMIT && row.getAction() != Action.CHANGE && !actor.equals(row.getCreateBy())) {
                // 负责人变更时避免把原单无意交给新任人员。
                checkStatusDirectors(row);
            }
        }
        // 所有开放办理入口都需复核原档来源，包括首签、退回、驳回与撤回。历史新建准入没有原档。
        if (row.getArchiveId() != null && PartnerArchiveService.isOpenRequest()) {
            // 不因正常原档版本变化阻断清理失效申请，最终归档在 apply 内另查提交版本。
            lockForWrite(type, row.getArchiveId(), null);
        }
        // 核实办理权和真实来源后才写本次意见，撤回不改已有意见。
        if (!withdrawal) row.setOpinion(input.getOpinion().strip());
        // 受控字段不允许审批人随意编辑，生效仅使用已存申请值。
        RequestUtil.verifyCurrentSession();
        if (decision == State.APPROVED) {
            if (stage == Stage.DIRECTOR1) {
                // 保留未签人员的待办，最后一名签署人完成后才进入第二节点。
                signSupply(row, actor);
            } else if (stage == Stage.DIRECTOR2 && row.getAction() == Action.ADMIT) {
                // 仅旧准入申请会走到这里，缺少历史节点须由申请人重新提交。
                require(row.getFinanceId() != null, "原审批单缺少财务节点，请撤回重提");
                row.setStage(Stage.FINANCE);
                row.setApproverId(row.getFinanceId());
            } else {
                apply(type, row);
                row.setStatus(State.APPROVED);
            }
        } else row.setStatus(decision);
        if (row.getStatus() != State.PENDING) row.setApproverId(null);
        // 用原节点、状态、版本及任务人作为写条件，任何竞争整笔回滚。
        var where = Wrappers.lambdaUpdate(ProfileChangeEntity.class)
                .eq(ProfileChangeEntity::getId, input.getId()).eq(ProfileChangeEntity::getStatus, State.PENDING)
                .eq(ProfileChangeEntity::getStage, stage)
                .eq(withdrawal, ProfileChangeEntity::getCreateBy, actor)
                .isNull(countersign, ProfileChangeEntity::getApproverId)
                .eq(!withdrawal && !countersign, ProfileChangeEntity::getApproverId, actor);
        RequestUtil.verifyCurrentSession();
        require(changes.update(row, where) == 1, "申请已变化，请刷新");
        event(row, stage, decision, withdrawal ? null : row.getOpinion());
        log.info("供方准入 - 处理审批, id: {}", row.getId());
    }

    /** 复核实际材料 -> 按节点要求查看权，禁止无权读取凭据的直接批准。 */
    private boolean canApprove(ProfileChangeEntity row, PartnerArchiveEnum type) {
        var data = row.getProposed();
        if (!fields.canView(type.getFieldResourceCode(), "name")) return false;
        if (row.getAttachmentId() != null && (!allowed(PROOF) || !fields.canView(CHANGE, "attachmentId"))) return false;
        if (row.getAction() != Action.ADMIT && row.getAction() != Action.CHANGE) {
            return fields.canView(type.getFieldResourceCode(), "status");
        }
        if (data.getLicenseFileId() != null && (!allowed(PROOF) || !fields.canView(PROFILE, "licenseFileId"))) return false;
        if (data.getInvoiceFileId() != null && (!allowed(PROOF) || !fields.canView(PROFILE, "invoiceFileId"))) return false;
        if (row.getAction() == Action.ADMIT && (!allowed("srm:directory:query")
                || !fields.canView(PROFILE, "categoryIds") || !fields.canView(PROFILE, "primaryCategoryId")
                || !fields.canView(PROFILE, "supplyType") || !fields.canView("srmDirectory", "name")
                || !fields.canView("srmDirectory", "firstName") || !fields.canView("srmDirectory", "mainName"))) return false;
        return row.getStage() != Stage.FINANCE || fields.canView(PROFILE, "invoiceAbility")
                && fields.canView(PROFILE, "invoiceKind") && fields.canView(PROFILE, "actualRate")
                && fields.canView(PROFILE, "invoiceRate");
    }

    /**
     * 直接归档复用本次提交中锁定并校验的来源，跨请求审批重新核对原版本 -> 生效并触发组合或等级联动。
     * @param type 档案身份
     * @param row 当前申请，来源冲突或联动失败时整笔回滚
     */
    private void apply(PartnerArchiveEnum type, ProfileChangeEntity row) {
        // 以已经按权限合并的申请资料生效，不读取审批请求上的业务资料。
        var data = row.getProposed();
        // 直接归档与申请取锁同处一个事务，仅跨请求的历史审批、启停需重锁来源。
        PartnerArchiveEntity archive = null;
        if (row.getArchiveId() != null && row.getStage() != Stage.ARCHIVE) {
            // 沿用同一锁定行判断当前核准范围和本地停用标记，避免在审批期间覆盖新的同步结果。
            archive = lockForWrite(type, row.getArchiveId(), row.getArchiveVersion());
            var current = lockedSource(type, row, archive);
            require(Objects.equals(current.getRelationCount(), row.getPrevious().getRelationCount()),
                    "受影响分类数量变化，请重新发起");
        }
        if (row.getAction() != Action.ADMIT && row.getAction() != Action.CHANGE) {
            // 启停和清退必须经过跨请求的审批复核。
            require(archive != null, "原档状态未复核，请重新发起");
            applyStatus(type, row, archive);
            return;
        }
        // 仅历史审批跨越提交事务，需要再次确认审批人可见的票税和人员有效性。
        if (row.getStage() != Stage.ARCHIVE) {
            requireView(PROFILE, "invoiceAbility", "invoiceKind", "invoiceRate", "actualRate");
            validateProfile(data);
            // 审批不能用本人范围替换申请人的选人范围，只复核在档人员有效性。
            validatePeople(data, row.getPrevious(), false);
        }
        // 即使无需人工审批，票种与税率冲突也不能入档。
        validateInvoice(data);
        if (row.getAction() == Action.ADMIT) {
            // 普通准入提交时已锁定全部分类，只有旧单审批需要重查现有路径。
            if (row.getStage() != Stage.ARCHIVE) checkCategories(data);
            if (row.getArchiveId() == null) row.setArchiveId(createArchive(type, data));
        } else if (row.getStage() == Stage.ARCHIVE && !Objects.equals(data.getSupplyType(), row.getPrevious().getSupplyType())) {
            // 05 直接归档时同步原档。旧审批单不包含这项变更，不能借审批人权限重写。
            changeSupplierType(row);
        }
        var profile = new ProfileEntity();
        BeanUtils.copyProperties(data, profile);
        profile.setId(row.getArchiveId());
        profile.setArchiveId(row.getArchiveId());
        boolean create = row.getAction() == Action.ADMIT;
        profile.setVersion(create ? 1 : row.getProfileVersion());
        if (create) {
            profile.setExited(false);
            require(super.save(profile), "准入档案写入失败");
        } else require(super.updateById(profile), "准入资料已变化");
        designs.save(PROFILE, row.getArchiveId(), row.getProfileExtensions().values(), create);
        // 初始化事件已包含首评与评分，避免重复初始化。
        if (create) relations.initialize(row.getArchiveId(), data.getCategoryIds(), data.getPrimaryCategoryId(), data.getOwnerId());
        else if (!Objects.equals(data.getInvoiceAbility(), row.getPrevious().getInvoiceAbility())) {
            scores.regradeArchive(row.getArchiveId());
        }
    }

    /** 核对开票能力与票种 -> 排除不可开票却填写非零税率的矛盾。 */
    static void validateInvoice(ProfileSnapshot data) {
        if (Ability.YES.name().equals(data.getInvoiceAbility())) {
            require(!Kind.NONE.name().equals(data.getInvoiceKind()), "已确认可开票，票种不能为无，请核实");
        }
        if (Ability.NO.name().equals(data.getInvoiceAbility())) {
            require((data.getInvoiceKind() == null || Kind.NONE.name().equals(data.getInvoiceKind()))
                    && (data.getActualRate() == null || data.getActualRate().signum() == 0)
                    && (data.getInvoiceRate() == null || data.getInvoiceRate().signum() == 0),
                    "不可开票与票种或税率冲突，请核实");
        }
    }

    /** 复用原档新建服务的校验、编号与日志；供货目录和原档分组严禁互传。 */
    private Long createArchive(PartnerArchiveEnum type, ProfileSnapshot data) {
        RequestUtil.requireOpenRoute(type == PartnerArchiveEnum.SUPPLIER
                ? "POST /openapi/partner/supplier" : "POST /openapi/partner/factory");
        if (type == PartnerArchiveEnum.SUPPLIER) {
            var input = new PartnerSupplierAddDTO();
            BeanUtils.copyProperties(data, input, "categoryIds", "enterpriseTaxNumber");
            input.setSupplierType(supplierType(data.getSupplyType()));
            return suppliers.create(input);
        }
        var input = new PartnerFactoryAddDTO();
        BeanUtils.copyProperties(data, input, "categoryIds");
        return factories.create(input);
    }

    /** 供货范围转主档枚举，不允许用空值或加工厂身份覆盖供应商。 */
    static int supplierType(String value) {
        if (Supply.FABRIC.name().equals(value)) return PartnerSupplierEnum.SUPPLIER_TYPE_FABRIC;
        if (Supply.TRIM.name().equals(value)) return PartnerSupplierEnum.SUPPLIER_TYPE_ACCESSORY;
        if (Supply.BOTH.name().equals(value)) return PartnerSupplierEnum.SUPPLIER_TYPE_ALL;
        throw new BusinessException("请选择面料、辅料或面辅料");
    }

    /** 复核已锁定的供应商扩展与审核锁 -> 仅修改供货类型并推进扩展版本，原档与 05 申请同事务留痕。 */
    private void changeSupplierType(ProfileChangeEntity row) {
        var stored = suppliers.getById(row.getArchiveId());
        var previous = row.getPrevious().getSupplyType();
        var proposed = row.getProposed().getSupplyType();
        require(stored != null && Objects.equals(stored.getVersion(), row.getExtensionVersion())
                && Objects.equals(stored.getSupplierType(), supplierType(previous)), "原档供货类型或版本已变化，请重新打开");
        require(!Objects.equals(stored.getCheckState(), PartnerSupplierEnum.AUDIT_CHECKED), "供应商已审核，请先撤审后更改供货类型");
        var patch = new PartnerSupplierEntity();
        patch.setId(row.getArchiveId());
        patch.setVersion(row.getExtensionVersion());
        patch.setSupplierType(supplierType(proposed));
        require(suppliers.updateById(patch), "原档供货类型已变化，请重新打开");
        archives.publishBatchAuditEvent(PartnerArchiveEnum.SUPPLIER, row.getArchiveId(), DataChangeLogActionEnum.UPDATE,
                "变更供货类型", List.of(AuditFieldChange.builder().field("supplierType").label("供货类型")
                        .before(Supply.valueOf(previous).getDesc()).after(Supply.valueOf(proposed).getDesc()).build()));
    }

    /**
     * 核对启停操作 -> 供应商启用时重新查重 -> 按版本写入实际启停和本地停用决定 -> 同事务记录清退状态。
     * @param type 已复核的主档类型
     * @param row 经审批的启停或清退申请
     * @param archive 终审时锁定的主档，版本或状态冲突时整笔回滚
     */
    private void applyStatus(PartnerArchiveEnum type, ProfileChangeEntity row, PartnerArchiveEntity archive) {
        // 应用还需具备该类档案的状态写入权限。
        RequestUtil.requireOpenRoute(type == PartnerArchiveEnum.SUPPLIER
                ? "PUT /openapi/partner/supplier/status" : "PUT /openapi/partner/factory/status");
        // 生效仅使用提交时已核对的状态对比。
        var source = row.getPrevious();
        var target = row.getProposed();
        // 外部暂停时也可发生本地清退。即使实际状态仍为停用，也须保留本地决定，防止来源恢复时重新启用。
        var localDisabled = PartnerArchiveService.localDisabled(archive, target.getStatus());
        boolean statusChanged = !Objects.equals(source.getStatus(), target.getStatus());
        // 审批期间其他档案可能已占用此简称，不能沿用提交申请时的校验结果。
        if (type == PartnerArchiveEnum.SUPPLIER && statusChanged
                && Objects.equals(target.getStatus(), PartnerArchiveEnum.STATUS_ENABLED)) {
            archives.validateSupplierEnable(Set.of(archive.getId()));
        }
        if (statusChanged || localDisabled != null && !Objects.equals(localDisabled, archive.getLocalDisabled())) {
            // 主档状态与本地停用标记共享同一个版本，原始来源及核准范围保持不变。
            var patch = new PartnerArchiveEntity();
            patch.setStatus(target.getStatus());
            patch.setLocalDisabled(localDisabled);
            patch.setVersion(row.getArchiveVersion());
            require(archives.update(patch, Wrappers.lambdaUpdate(PartnerArchiveEntity.class)
                    .eq(PartnerArchiveEntity::getId, row.getArchiveId()).eq(PartnerArchiveEntity::getArchiveType, type.getValue())
                    .eq(PartnerArchiveEntity::getStatus, source.getStatus())), "原档状态已变化");
        }
        if (statusChanged) {
            // 清退记录由审批历史保留，主档不生成相同状态之间的伪变更。
            archives.publishBatchAuditEvent(type, row.getArchiveId(), DataChangeLogActionEnum.UPDATE,
                    "供方整档" + row.getAction().getDesc(), List.of(AuditFieldChange.builder().field("status").label("启停状态")
                            .before(source.getStatus().toString()).after(target.getStatus().toString()).build()));
        }
        // 不重建关系和评分，按申请版本记录本次清退或恢复状态。
        var profile = super.getOne(Wrappers.lambdaQuery(ProfileEntity.class)
                .eq(ProfileEntity::getId, row.getArchiveId()).last("FOR UPDATE"));
        profile.setExited(target.getExited());
        profile.setVersion(row.getProfileVersion());
        require(super.updateById(profile), "准入档案已变化");
    }

    /** 追加独立审计事件 -> 单据版本唯一约束阻止重复生效。 */
    private void event(ProfileChangeEntity row, Stage stage, State decision, String opinion) {
        var entry = new ProfileEventEntity();
        entry.setChangeId(row.getId());
        entry.setChangeVersion(row.getVersion());
        entry.setStage(stage);
        entry.setDecision(decision);
        entry.setOpinion(opinion);
        require(events.insert(entry) == 1, "审批历史写入失败");
        // 普通准入和资料变更在提交页已返回结果，不再给本人制造待办或重复通知。
        if (stage == Stage.ARCHIVE) return;
        // 多人节点只在申请提交时逐一通知，部分人同意不重复提醒其他会签人员。
        if (row.getStatus() == State.PENDING && row.getApproverId() == null) {
            if (decision == State.PENDING) {
                // 收件名单固定于本次申请，不能从浏览器指定。
                row.getProposed().getPendingSupplyDirectors().forEach(id -> notifyParticipant(row, id));
            }
            return;
        }
        // 普通待审发当前人，终态仅通知发起人。
        notifyParticipant(row, row.getApproverId() == null ? row.getCreateBy() : row.getApproverId());
    }

    /**
     * 按真实节点生成站内信 -> 在审批事务内发送，失败时随审批一并回滚。
     * @param row 最新的申请状态
     * @param recipient 分派的审批人或终态通知接收人
     */
    private void notifyParticipant(ProfileChangeEntity row, Long recipient) {
        // 同库站内信和事件一起提交。唯一版本事件保证不重复通知，不在消息中携带原档信息。
        var message = new BusinessMessageSendDTO();
        message.setBusinessType(BusinessMessageBusinessTypeEnum.GENERAL.getValue());
        message.setMessageChannel(BusinessMessageChannelEnum.MAIL.getValue());
        message.setReceiverUserType(UserTypeEnum.ADMIN_USER.getValue());
        message.setReceiverUserId(recipient);
        message.setDataId(row.getId());
        message.setTitle(row.getStatus() == State.PENDING ? "供方申请待审批" : "供方申请已处理");
        message.setContent("请进入「供方准入与变更」按当前授权查看申请。");
        messages.sendMessage(message);
    }

    /** 锁定准入记录 -> 保存有权动态值 -> 仅实际变化推进版本。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(ProfileUpdateDTO input) {
        var type = identity(input.getArchiveType());
        require(allowed("srm:profile:change") && allowed(type.getDetailPermission()), "无权变更档案资料");
        // 独立动态值更新和整档资料变更使用相同的来源边界。
        lockForWrite(type, input.getId(), null);
        var profile = super.getOne(Wrappers.lambdaQuery(ProfileEntity.class)
                .eq(ProfileEntity::getId, input.getId()).last("FOR UPDATE"));
        require(profile != null && Objects.equals(profile.getVersion(), input.getVersion()), "准入档案已变化");
        require(!Boolean.TRUE.equals(profile.getExited()), "已清退，请先办理启用");
        require(!changes.exists(Wrappers.lambdaQuery(ProfileChangeEntity.class)
                .eq(ProfileChangeEntity::getArchiveId, input.getId()).eq(ProfileChangeEntity::getStatus, State.PENDING)),
                "当前档案有在审申请");
        RequestUtil.verifyCurrentSession();
        if (designs.save(PROFILE, input.getId(), input.getExtensions(), false)) {
            require(super.updateById(profile), "档案已变化，请刷新");
        }
    }

    /** 来源身份 -> 同时复核申请入口及原档查询权。 */
    private PartnerArchiveEnum identity(Integer value) {
        var type = PartnerArchiveEnum.fromValue(value);
        require(type != null && allowed(QUERY) && allowed(type.getQueryPermission()), "无权访问该类档案");
        requireView(PROFILE, "archiveType");
        return type;
    }

    /** 逐项校验可见性 -> 禁止隐藏字段通过筛选或计数泄露。 */
    private void requireView(String resource, String... keys) {
        for (var key : keys) require(fields.canView(resource, key), "缺少相关字段查看权限");
    }

    /** 当前会话权限 -> 返回本次操作是否获授权。 */
    private boolean allowed(String key) {
        if (Boolean.TRUE.equals(RequestUtil.getRequestUser().getAdministratorFlag())) return true;
        var grants = RequestUtil.getUserPermission();
        return grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(key);
    }

    /** 业务约束失败 -> 记录无敏感数据的摘要并回滚。 */
    private static void require(boolean condition, String message) {
        if (!condition) {
            log.error("供方准入 - 操作被拒绝, reason: {}", message);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
        }
    }
    /** 防止原档、人员、影像和联系方式进入全局日志。 */
    private record AuditSummary(@DataChangeLogFieldLabel("申请单号") String number,
                                @DataChangeLogFieldLabel("申请类型") String action,
                                @DataChangeLogFieldLabel("处理状态") String status,
                                @DataChangeLogFieldLabel("审批节点") String stage,
                                @DataChangeLogFieldLabel("版本") Integer version) {}

    /** 全局变更审计仅保留申请类型和审批状态，业务历史从授权申请查阅。 */
    @Component
    @RequiredArgsConstructor
    public static class ChangeSnapshot implements DataChangeLogSnapshotProvider {
        private final ProfileChangeDao changes;

        /** 按日志类型区分申请和原档主键。 */
        @Override
        public boolean supports(int type) {
            return type == DataChangeLogBusinessTypeEnum.SRM_PROFILE_VALUE;
        }

        /** 按申请号读取非敏感列 -> 组装不可变差异。 */
        @Override
        public Object snapshot(Long id) {
            var row = changes.selectOne(Wrappers.lambdaQuery(ProfileChangeEntity.class)
                    .select(ProfileChangeEntity::getNumber, ProfileChangeEntity::getAction, ProfileChangeEntity::getStatus,
                            ProfileChangeEntity::getStage, ProfileChangeEntity::getVersion)
                    .eq(ProfileChangeEntity::getId, id));
            return row == null ? null : new AuditSummary(row.getNumber(), row.getAction().getDesc(),
                    row.getStatus().getDesc(), row.getStage().getDesc(), row.getVersion());
        }
    }
}

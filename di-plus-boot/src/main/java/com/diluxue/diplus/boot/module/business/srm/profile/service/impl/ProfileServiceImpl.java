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
import com.diluxue.diplus.boot.module.business.srm.rules.service.SrmRuleService;
import com.diluxue.diplus.boot.module.business.srm.score.service.SrmScoreService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
public class ProfileServiceImpl extends ServiceImpl<ProfileDao, ProfileEntity> implements ProfileService {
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
    /** 财务单独核验开票凭据。 */
    private static final String FINANCE = "srm:profile:finance";
    /** 两位总监按分派顺序分别审批。 */
    private static final String APPROVE = "srm:profile:approve";
    /** 申请人可撤回仍在审的单据。 */
    private static final String WITHDRAW = "srm:profile:withdraw";
    private final PartnerArchiveService archives;
    private final PartnerSupplierService suppliers;
    private final PartnerFactoryService factories;
    private final ProfileChangeDao changes;
    private final ProfileEventDao events;
    private final SrmRuleService rules;
    private final SrmScoreService scores;
    private final RelationService relations;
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
                        PartnerArchiveEntity::getCreditCode, PartnerArchiveEntity::getStatus,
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

    /** 仅原档详情读取当前有效供货组合。准入申请使用提交时的分类快照，不能用当前组合覆盖。 */
    private void currentCategories(PartnerArchiveEnum type, ProfileVO detail) {
        // 沿用组合台账的来源、字段和档案身份校验，不通过档案详情扩大开放应用的读取范围。
        if (RequestUtil.getOpenAccount() != null || detail.getArchiveId() == null || !allowed("srm:relation:query")
                || !allowed("srm:directory:query") || !archives.canReference(type)
                || !List.of("archiveId", "categoryId", "enabled").stream().allMatch(key -> fields.canView("srmRelation", key))
                || !List.of("mainName", "firstName", "name").stream().allMatch(key -> fields.canView("srmDirectory", key))) return;
        boolean categories = fields.canView(PROFILE, "categoryIds");
        boolean primary = fields.canView(PROFILE, "primaryCategoryId") && fields.canView("srmRelation", "primaryFlag");
        if (!categories && !primary) return;
        var active = relations.queryArchive(detail.getArchiveId()).stream()
                .filter(row -> Boolean.TRUE.equals(row.getEnabled()) && detail.getArchiveId().equals(row.getArchiveId()))
                .filter(row -> row.getCategoryId() != null && StringUtils.isNotBlank(row.getCategoryPath()))
                .toList();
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

    /** 以本页主键聚合供货类型、扩展、影响范围 -> 统一裁剪返回字段。 */
    private List<ProfileVO> profiles(PartnerArchiveEnum type, List<PartnerArchiveEntity> rows, boolean detail) {
        if (rows.isEmpty()) return List.of();
        // 原档与扩展同键，不得用供货编码代替归属。
        var ids = rows.stream().map(PartnerArchiveEntity::getId).toList();
        var existing = super.listByIds(ids).stream().collect(Collectors.toMap(ProfileEntity::getId, Function.identity()));
        Map<Long, Integer> types = type == PartnerArchiveEnum.SUPPLIER
                ? suppliers.list(Wrappers.lambdaQuery(PartnerSupplierEntity.class)
                .select(PartnerSupplierEntity::getId, PartnerSupplierEntity::getSupplierType)
                .in(PartnerSupplierEntity::getId, ids)).stream().filter(s -> s.getSupplierType() != null)
                .collect(Collectors.toMap(PartnerSupplierEntity::getId, PartnerSupplierEntity::getSupplierType)) : Map.of();
        var impacts = impacts(ids);
        // 只在详情内加载私有证照预览。
        var result = rows.stream().map(row -> {
            var profile = existing.get(row.getId());
            var value = original(row, profile, types.get(row.getId()));
            value.setRelationCount(impacts.get(row.getId()));
            var vo = project(value, detail);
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
        data.setIntroducerId(archive.getCreateBy());
        data.setOwnerId(archive.getCreateBy());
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
        var wrapper = scope().eq(ProfileChangeEntity::getArchiveType, type.getValue())
                .eq(query.getArchiveId() != null, ProfileChangeEntity::getArchiveId, query.getArchiveId());
        if (query.getStatus() != null) {
            requireView(CHANGE, "status");
            wrapper.eq(ProfileChangeEntity::getStatus, query.getStatus());
        }
        if (Boolean.TRUE.equals(query.getMine())) wrapper.eq(ProfileChangeEntity::getApproverId, RequestUtil.getRequestUserId());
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
        var row = changes.selectOne(scope().eq(ProfileChangeEntity::getId, id));
        require(row != null, "申请不存在或无权查看");
        require(allowed(identity(row.getArchiveType()).getDetailPermission()), "缺少原档详情权限");
        return changeViews(List.of(row), true).getFirst();
    }

    /** 授权部门、创建人及当前指派人取并集。 */
    private LambdaQueryWrapper<ProfileChangeEntity> scope() {
        var access = scopes.resolve(DataScopeTypeEnum.SRM_PROFILE);
        var wrapper = Wrappers.lambdaQuery(ProfileChangeEntity.class);
        if (access.kind() == ResolvedDataScope.Kind.ALL) return wrapper;
        return wrapper.and(w -> {
            w.eq(ProfileChangeEntity::getApproverId, RequestUtil.getRequestUserId());
            switch (access.kind()) {
                case SELF -> w.or().eq(ProfileChangeEntity::getCreateBy, access.userId());
                case DEPARTMENTS -> w.or().in(ProfileChangeEntity::getDepartmentId, access.departmentIds());
                case SELF_OR_DEPARTMENTS -> w.or().eq(ProfileChangeEntity::getCreateBy, access.userId())
                        .or().in(ProfileChangeEntity::getDepartmentId, access.departmentIds());
                default -> { }
            }
        });
    }
    /** 申请记录 -> 裁剪真实档案字段、证照及人员范围 -> 标记允许动作。 */
    private List<ProfileChangeVO> changeViews(List<ProfileChangeEntity> rows, boolean detail) {
        if (rows.isEmpty()) return List.of();
        var actor = RequestUtil.getRequestUserId();
        var result = rows.stream().map(row -> {
            var vo = new ProfileChangeVO();
            BeanUtils.copyProperties(row, vo);
            vo.setPrevious(project(row.getPrevious(), detail));
            vo.setProposed(project(row.getProposed(), detail));
            if (detail) impactDetails(identity(row.getArchiveType()), vo.getPrevious());
            if (detail && allowed(PROOF)) vo.setAttachment(file(row.getAttachmentId(), CHANGE, "attachmentId"));
            else vo.setAttachmentId(null);
            vo.setCanDecide(row.getStatus() == State.PENDING && Objects.equals(actor, row.getApproverId())
                    && allowed(row.getStage() == Stage.FINANCE ? FINANCE : APPROVE) && fields.canEdit(CHANGE, "opinion"));
            vo.setCanWithdraw(row.getStatus() == State.PENDING && Objects.equals(actor, row.getCreateBy()) && allowed(WITHDRAW));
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
        require(changes.exists(scope().eq(ProfileChangeEntity::getId, bound.getId())), "证明文件不在授权范围内");
        return true;
    }

    /** 独立创建权限绑定 -> 填充申请 -> 进入双总监审批。 */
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

    /** 核对资料变更路径 -> 提交到财务。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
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

    /** 锁定已有档案或准备新档 -> 对照变更与审批路由 -> 持久化申请和待办。 */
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
            row.setPrevious(lockedSource(type, row));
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
            case CHANGE -> prepareChange(row, input);
            case ENABLE, DISABLE, EXIT -> prepareStatus(type, row);
        }
        if (row.getAction() == Action.ADMIT || row.getAction() == Action.CHANGE) {
            validateProfile(row.getProposed());
            validatePeople(row.getProposed(), row.getPrevious());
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
        try {
            require(changes.insert(row) == 1, "提交申请失败");
        } catch (DuplicateKeyException conflict) {
            log.error("供方准入 - 申请冲突, archiveId: {}", row.getArchiveId());
            throw new BusinessException("该档案或新建编码已在审");
        }
        designs.save(CHANGE, row.getId(), input.getExtensions(), true);
        event(row, row.getStage(), State.PENDING, null);
        log.info("供方准入 - 提交申请, id: {}", row.getId());
        return row.getId();
    }

    /** 校验本人部门 -> 按创建人或部门范围决定能否建单，仓库范围不能用于档案申请。 */
    static void requireApplicant(ResolvedDataScope scope, Long department) {
        require(department != null && department > 0, "申请人缺少所属部门");
        boolean writable = switch (scope.kind()) {
            case ALL, SELF, SELF_OR_DEPARTMENTS -> true;
            case DEPARTMENTS -> scope.departmentIds().contains(department);
            default -> false;
        };
        if (!writable) {
            log.error("供方准入 - 申请超出数据范围, department: {}", department);
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "无本人部门的档案申请权限");
        }
    }

    /** 锁原档、身份扩展与准入行 -> 检查来源、版本 -> 形成只读前值。 */
    private ProfileSnapshot lockedSource(PartnerArchiveEnum type, ProfileChangeEntity row) {
        var archive = archives.lock(type, row.getArchiveId(), row.getArchiveVersion());
        require(StringUtils.isBlank(archive.getSourceTenantId()) && StringUtils.isBlank(archive.getSourceId()),
                "外部下发档案不允许本地维护");
        row.setExtensionVersion(archives.lockExtensionVersion(type, row.getArchiveId(), row.getExtensionVersion()));
        var profile = super.getOne(Wrappers.lambdaQuery(ProfileEntity.class)
                .eq(ProfileEntity::getId, archive.getId()).last("FOR UPDATE"));
        require(Objects.equals(row.getProfileVersion(), profile == null ? 0 : profile.getVersion()), "准入档案已变化，请刷新后重新提交");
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
        data.setAdmitted(true);
        row.setProposed(data);
    }

    /** 按权限合并显式差异 -> 禁止从资料变更修改组合或原档。 */
    private void prepareChange(ProfileChangeEntity row, ProfileAddDTO input) {
        var before = row.getPrevious();
        require(before.getAdmitted(), "档案尚未准入");
        require(input.getCategoryIds() == null && input.getPrimaryCategoryId() == null, "分类调整请走供货组合申请");
        var baseline = new ProfileAddDTO();
        BeanUtils.copyProperties(before, baseline);
        var merged = fields.merge(baseline, input);
        require(Objects.equals(merged.getSupplyType(), before.getSupplyType()), "变更申请不能改变原档供货类型");
        var data = new ProfileSnapshot();
        BeanUtils.copyProperties(before, data);
        BeanUtils.copyProperties(merged, data);
        require(!data.equals(before) || input.getProfileExtensions() != null && !input.getProfileExtensions().isEmpty(),
                "未发现资料变化");
        row.setProposed(data);
    }

    /** 校验原档状态操作权 -> 复制不变资料，只设置状态和清退标记。 */
    private void prepareStatus(PartnerArchiveEnum type, ProfileChangeEntity row) {
        var before = row.getPrevious();
        boolean enable = row.getAction() == Action.ENABLE;
        require(allowed(operation(type, enable ? "enable" : "disable")), "缺少原档启停操作权限");
        fields.requireEdit(type.getFieldResourceCode(), "status");
        require(before.getAdmitted(), "尚未准入请走原档启停");
        require(!(Boolean.TRUE.equals(before.getExited()) && row.getAction() == Action.EXIT), "档案已清退");
        int target = enable ? PartnerArchiveEnum.STATUS_ENABLED : PartnerArchiveEnum.STATUS_DISABLED;
        require(row.getAction() == Action.EXIT || !Objects.equals(target, before.getStatus()), "当前档案已处于目标状态");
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

    /** 校验人员存在且启用 -> 新增或改变人选时检查人员范围。 */
    private void validatePeople(ProfileSnapshot data, ProfileSnapshot before) {
        require(data.getOwnerId() != null && data.getIntroducerId() != null, "请核实引入人和维护人");
        var ids = new HashSet<>(List.of(data.getOwnerId(), data.getIntroducerId()));
        require(users.count(Wrappers.lambdaQuery(UserEntity.class).in(UserEntity::getId, ids)
                .eq(UserEntity::getDisabledFlag, false)) == ids.size(), "引入人或维护人不可用");
        if (before != null) {
            if (data.getOwnerId().equals(before.getOwnerId())) ids.remove(data.getOwnerId());
            if (data.getIntroducerId().equals(before.getIntroducerId())) ids.remove(data.getIntroducerId());
        }
        ids.remove(RequestUtil.getRequestUserId());
        require(ids.isEmpty() || allowed("system:user:query") && users.visibleNames(ids).size() == ids.size(), "人员超出授权范围");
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
            require(Objects.equals(data.getSupplyType(), Supply.BOTH.name())
                    ? Set.of("面料", "辅料").contains(main)
                    : Arrays.stream(Supply.values()).anyMatch(s -> s.name().equals(data.getSupplyType()) && s.getDesc().equals(main)),
                    "所选分类与供货类型不匹配");
        }
        var names = ids.stream().map(id -> paths.get(id).path()).toList();
        require(data.getCategoryPaths() == null || data.getCategoryPaths().equals(names), "分类路径已变化，请重新提交");
        data.setCategoryPaths(names);
        data.setPrimaryCategoryPath(paths.get(data.getPrimaryCategoryId()).path());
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

    /** 按真实申请人取得公司授权路由 -> 拒绝空节点、自审、重复节点。 */
    private void route(ProfileChangeEntity row, Long applicant) {
        if (row.getAction() != Action.CHANGE) {
            var directors = rules.directors(applicant);
            require(directors.size() == 2, "准入或启停需要两位总监");
            row.setFirstDirector(directors.getFirst());
            row.setSecondDirector(directors.getLast());
        }
        if (row.getAction() == Action.ADMIT || row.getAction() == Action.CHANGE) row.setFinanceId(rules.finance(applicant));
        if (row.getAction() == Action.ADMIT && row.getFinanceId() != null) {
            require(!row.getFinanceId().equals(row.getFirstDirector()) && !row.getFinanceId().equals(row.getSecondDirector()),
                    "供方准入的财务审核人不能兼任总监，请在「供应商配置 → 组织与周期」中调整");
        }
        var actors = Stream.of(row.getFirstDirector(), row.getSecondDirector(), row.getFinanceId()).filter(Objects::nonNull).toList();
        require(!actors.contains(applicant) && new HashSet<>(actors).size() == actors.size()
                && actors.size() == (row.getAction() == Action.ADMIT ? 3 : row.getAction() == Action.CHANGE ? 1 : 2),
                "审批节点缺失、重复或包含申请人");
        row.setStage(row.getAction() == Action.CHANGE ? Stage.FINANCE : Stage.DIRECTOR1);
        row.setApproverId(actors.getFirst());
    }

    /** 校验总监分派 -> 逐节点流转。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_PROFILE_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "审批供方档案申请")
    public void updateDecision(ProfileUpdateDTO input) {
        decide(input, false, false);
    }

    /** 财务复核 -> 同事务落档、初始化组合或重算。 */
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
        var row = changes.selectOne(scope().eq(ProfileChangeEntity::getId, input.getId()).last("FOR UPDATE"));
        require(row != null && row.getStatus() == State.PENDING && Objects.equals(input.getVersion(), row.getVersion()),
                "无权访问或申请已处理，请刷新");
        var type = identity(row.getArchiveType());
        var actor = RequestUtil.getRequestUserId();
        var stage = row.getStage();
        var decision = withdrawal ? State.WITHDRAWN : input.getDecision();
        if (withdrawal) {
            require(allowed(WITHDRAW) && Objects.equals(actor, row.getCreateBy()), "仅申请人可以撤回");
        } else {
            require(allowed(finance ? FINANCE : APPROVE) && finance == (stage == Stage.FINANCE)
                    && actor.equals(row.getApproverId()) && !actor.equals(row.getCreateBy()), "当前节点不可办理");
            require(allowed(type.getDetailPermission()), "缺少原档详情权限");
            fields.requireEdit(CHANGE, "opinion");
            requireView(CHANGE, "action", "reason", "stage", "status");
            // 不能从无权查看材料的入口盲批。驳回或退回仍可要求申请人补正材料。
            if (decision == State.APPROVED) require(canApprove(row, type), "缺少本次审批所需的来源、票据、分类或证明查看权");
            require(decision != null && Set.of(State.APPROVED, State.REJECTED, State.RETURNED).contains(decision)
                    && StringUtils.isNotBlank(input.getOpinion()), "请选择审批结论并填写意见");
            var active = new ProfileChangeEntity();
            active.setAction(row.getAction());
            route(active, row.getCreateBy());
            require(Objects.equals(active.getFirstDirector(), row.getFirstDirector())
                    && Objects.equals(active.getSecondDirector(), row.getSecondDirector())
                    && Objects.equals(active.getFinanceId(), row.getFinanceId()), "审批负责人已调整，请撤回重提");
            row.setOpinion(input.getOpinion().strip());
        }
        // 受控字段不允许审批人随意编辑，生效仅使用已存申请值。
        RequestUtil.verifyCurrentSession();
        if (decision == State.APPROVED) {
            if (stage == Stage.DIRECTOR1) {
                row.setStage(Stage.DIRECTOR2);
                row.setApproverId(row.getSecondDirector());
            } else if (stage == Stage.DIRECTOR2 && row.getAction() == Action.ADMIT) {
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
                .eq(!withdrawal, ProfileChangeEntity::getApproverId, actor);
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

    /** 生效前重读来源 -> 变更档案 -> 触发组合或等级联动，任一步失败回滚。 */
    private void apply(PartnerArchiveEnum type, ProfileChangeEntity row) {
        var data = row.getProposed();
        if (row.getArchiveId() != null) {
            var current = lockedSource(type, row);
            require(Objects.equals(current.getRelationCount(), row.getPrevious().getRelationCount()),
                    "受影响分类数量变化，请重新发起");
        }
        if (row.getAction() != Action.ADMIT && row.getAction() != Action.CHANGE) {
            applyStatus(type, row);
            return;
        }
        requireView(PROFILE, "invoiceAbility", "invoiceKind", "invoiceRate", "actualRate");
        validateProfile(data);
        // 票种冲突不能静默入档。财务可退回并要求补证。
        validateInvoice(data);
        var ids = new HashSet<>(List.of(data.getOwnerId(), data.getIntroducerId()));
        require(users.count(Wrappers.lambdaQuery(UserEntity.class).in(UserEntity::getId, ids)
                .eq(UserEntity::getDisabledFlag, false)) == ids.size(), "引入人或维护人已失效");
        if (row.getAction() == Action.ADMIT) {
            checkCategories(data);
            if (row.getArchiveId() == null) row.setArchiveId(createArchive(type, data));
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

    /** 财务批准前复核票税矛盾，不能把不可开票的非零税率写入生效档案。 */
    static void validateInvoice(ProfileSnapshot data) {
        if (Ability.YES.name().equals(data.getInvoiceAbility())) {
            require(!Kind.NONE.name().equals(data.getInvoiceKind()), "已确认可开票，票种不能为无，请退回核实");
        }
        if (Ability.NO.name().equals(data.getInvoiceAbility())) {
            require((data.getInvoiceKind() == null || Kind.NONE.name().equals(data.getInvoiceKind()))
                    && (data.getActualRate() == null || data.getActualRate().signum() == 0)
                    && (data.getInvoiceRate() == null || data.getInvoiceRate().signum() == 0),
                    "不可开票与票种或税率冲突，请退回核实");
        }
    }

    /** 复用原档新建服务的校验、编号与日志；供货目录和原档分组严禁互传。 */
    private Long createArchive(PartnerArchiveEnum type, ProfileSnapshot data) {
        RequestUtil.requireOpenRoute(type == PartnerArchiveEnum.SUPPLIER
                ? "POST /openapi/partner/supplier" : "POST /openapi/partner/factory");
        if (type == PartnerArchiveEnum.SUPPLIER) {
            var input = new PartnerSupplierAddDTO();
            BeanUtils.copyProperties(data, input, "categoryIds", "enterpriseTaxNumber");
            input.setSupplierType(switch (Supply.valueOf(data.getSupplyType())) {
                case FABRIC -> PartnerSupplierEnum.SUPPLIER_TYPE_FABRIC;
                case TRIM -> PartnerSupplierEnum.SUPPLIER_TYPE_ACCESSORY;
                case BOTH -> PartnerSupplierEnum.SUPPLIER_TYPE_ALL;
                default -> throw new BusinessException("供应商类型无效");
            });
            return suppliers.create(input);
        }
        var input = new PartnerFactoryAddDTO();
        BeanUtils.copyProperties(data, input, "categoryIds");
        return factories.create(input);
    }

    /** 主档启停条件更新 -> 记录整档清退 -> 不改组合限制和历史账款。 */
    private void applyStatus(PartnerArchiveEnum type, ProfileChangeEntity row) {
        RequestUtil.requireOpenRoute(type == PartnerArchiveEnum.SUPPLIER
                ? "PUT /openapi/partner/supplier/status" : "PUT /openapi/partner/factory/status");
        var source = row.getPrevious();
        var target = row.getProposed();
        if (!Objects.equals(source.getStatus(), target.getStatus())) {
            var patch = new PartnerArchiveEntity();
            patch.setStatus(target.getStatus());
            patch.setVersion(row.getArchiveVersion());
            require(archives.update(patch, Wrappers.lambdaUpdate(PartnerArchiveEntity.class)
                    .eq(PartnerArchiveEntity::getId, row.getArchiveId()).eq(PartnerArchiveEntity::getArchiveType, type.getValue())
                    .eq(PartnerArchiveEntity::getStatus, source.getStatus())), "原档状态已变化");
            archives.publishBatchAuditEvent(type, row.getArchiveId(), DataChangeLogActionEnum.UPDATE,
                    "供方整档" + row.getAction().getDesc(), List.of(AuditFieldChange.builder().field("status").label("启停状态")
                            .before(source.getStatus().toString()).after(target.getStatus().toString()).build()));
        }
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
        // 同库站内信和事件一起提交。唯一版本事件保证不重复通知，不在消息中携带原档信息。
        var message = new BusinessMessageSendDTO();
        message.setBusinessType(BusinessMessageBusinessTypeEnum.GENERAL.getValue());
        message.setMessageChannel(BusinessMessageChannelEnum.MAIL.getValue());
        message.setReceiverUserType(UserTypeEnum.ADMIN_USER.getValue());
        message.setReceiverUserId(row.getApproverId() == null ? row.getCreateBy() : row.getApproverId());
        message.setDataId(row.getId());
        message.setTitle(row.getApproverId() == null ? "供方申请已处理" : "供方申请待审批");
        message.setContent("请进入「供方准入与变更」按当前授权查看申请。");
        messages.sendMessage(message);
    }

    /** 锁定准入记录 -> 保存有权动态值 -> 仅实际变化推进版本。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(ProfileUpdateDTO input) {
        var type = identity(input.getArchiveType());
        require(allowed("srm:profile:change") && allowed(type.getDetailPermission()), "无权变更档案资料");
        var archive = archives.lock(type, input.getId(), null);
        require(StringUtils.isAllBlank(archive.getSourceId(), archive.getSourceTenantId()), "外部下发档案禁止修改");
        var profile = super.getOne(Wrappers.lambdaQuery(ProfileEntity.class)
                .eq(ProfileEntity::getId, input.getId()).last("FOR UPDATE"));
        require(profile != null && Objects.equals(profile.getVersion(), input.getVersion()), "准入档案已变化");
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

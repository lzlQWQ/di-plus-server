package com.diluxue.diplus.boot.module.business.basic.contract.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.basic.contract.dao.BasicAgreementDao;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicAgreementAddDTO;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicAgreementQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicAgreementUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicAgreementEntity;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicContractPartyEntity;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.vo.BasicAgreementVO;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.factory.dao.PartnerFactoryDao;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.entity.PartnerFactoryEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.service.PartnerFactoryService;
import com.diluxue.diplus.boot.module.business.partner.supplier.dao.PartnerSupplierDao;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity.PartnerSupplierEntity;
import com.diluxue.diplus.boot.module.business.partner.supplier.service.PartnerSupplierService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 往来框架协议授权、建档及状态流转。 */
@Service
@RequiredArgsConstructor
public class BasicAgreementService extends ServiceImpl<BasicAgreementDao, BasicAgreementEntity> {
    private final PageDesignService design;
    private final ContractAudit audit;
    private final FieldAccess fields;
    private final BizNoUtil numbers;
    private final UserService users;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final PartnerArchiveService archives;
    private final PartnerFactoryDao factoryDetails;
    private final PartnerSupplierDao supplierDetails;
    private final BasicContractPartyService parties;
    private final BasicContractTitleService titles;
    private final PartnerSupplierService suppliers;
    private final PartnerFactoryService factories;
    private final AutomationService settings;

    /** 校验分页 -> 过滤动态列及范围 -> 批量裁剪关联键和人员信息。 */
    public PageResult<BasicAgreementVO> queryPage(BasicAgreementQueryDTO input) {
        // 仅接受可信列名和正数分页。
        check(input.getPageSize() > 0 && input.getPageNum() > 0, "分页参数无效");
        input.setSortItemList(null);
        var q = design.restrict(input.toWrapper(), "basicAgreement", input.getExtensionFilter());
        // 范围参与总数统计。
        Page<BasicAgreementEntity> page = super.page(PageUtil.convert2PageQuery(input), scopes.read(q, DataScopeTypeEnum.BASIC_AGREEMENT, BasicAgreementEntity::getDepartmentId));
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /** 校验原单范围 -> 只返回授权内容。 */
    public BasicAgreementVO queryDetail(Long id) {
        // 不通过响应区分无权和无记录。
        return views(List.of(read(id)), true).getFirst();
    }

    /** 批量映射 -> 裁剪无权来源 -> 读取允许展示的审计姓名。 */
    private List<BasicAgreementVO> views(List<BasicAgreementEntity> rows, boolean detail) {
        // 外键仅供已授权的来源选择器回显。
        var result = BeanUtil.copyList(rows, BasicAgreementVO.class);
        for (var row : result) {
            if (!parties.can("basic:contractParty:query", "basicContractParty", "name")) row.setPartyId(null);
            if (!canFactory()) row.setFactoryId(null);
            if (!canSupplier()) row.setSupplierId(null);
        }
        // 只查当前页所需名称，历史停用保留原键和名称。
        var ownerIds = result.stream().map(BasicAgreementVO::getPartyId).filter(Objects::nonNull).toList();
        Map<Long, String> names = ownerIds.isEmpty() || !parties.can("basic:contractParty:query", "basicContractParty", "name") || !fields.canView("basicAgreement", "partyId")
                ? Map.of() : parties.lambdaQuery().select(BasicContractPartyEntity::getId, BasicContractPartyEntity::getName)
                .in(BasicContractPartyEntity::getId, ownerIds).list().stream()
                .collect(Collectors.toMap(BasicContractPartyEntity::getId, BasicContractPartyEntity::getName));
        result.forEach(row -> {
            if (row.getPartyId() != null) {
                row.setPartyName(names.get(row.getPartyId()));
                if (row.getPartyName() == null) row.setPartyId(null);
            }
        });
        var supplierLabels = labels(result.stream().map(BasicAgreementVO::getSupplierId)
                .filter(Objects::nonNull).toList(), false);
        result.forEach(row -> {
            if (row.getSupplierId() != null) {
                row.setSupplierName(supplierLabels.get(row.getSupplierId()));
                if (row.getSupplierName() == null) row.setSupplierId(null);
            }
        });
        var factoryLabels = labels(result.stream().map(BasicAgreementVO::getFactoryId)
                .filter(Objects::nonNull).toList(), true);
        result.forEach(row -> {
            if (row.getFactoryId() != null) {
                row.setFactoryName(factoryLabels.get(row.getFactoryId()));
                if (row.getFactoryName() == null) row.setFactoryId(null);
            }
        });
        // 避免序列化人员主键。
        users.fillAuditNames(result, "basicAgreement", detail);
        design.fill("basicAgreement", result);
        return result;
    }

    /** 按主键和操作范围重读 -> 无权拒绝。 */
    private BasicAgreementEntity read(Long id) {
        // 记录范围由服务端计算。
        var q = Wrappers.lambdaQuery(BasicAgreementEntity.class).eq(BasicAgreementEntity::getId, id);
        var row = super.getOne(scopes.query(q, DataScopeTypeEnum.BASIC_AGREEMENT, BasicAgreementEntity::getDepartmentId));
        check(row != null, "往来框架协议不存在或不可用");
        return row;
    }

    /** 先持锁核对版本 -> 读取当前值供字段合并。 */
    private BasicAgreementEntity lock(Long id, Integer version) {
        // 引用校验可不指定版本，更新调用由 DTO 强制校验版本。
        var current = baseMapper.lockVersion(id, resolver.resolve(DataScopeTypeEnum.BASIC_AGREEMENT));
        check(current != null && (version == null || current.equals(version)), "往来框架协议已变化或不可用");
        return read(id);
    }

    /** 检查业务前置条件 -> 条件未满足时整单回滚。 */
    private static void check(boolean valid, String reason) {
        if (!valid) throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
    }

    /** 整理文本 -> 校验主从来源与状态 -> 校验已发布的字段规则。 */
    private void validate(BasicAgreementEntity row, BasicAgreementEntity old) {
        // 用户输入和原记录经字段权限合并后统一规范化。
        row.setName(StringUtils.stripToNull(row.getName()));
        row.setTerms(StringUtils.stripToNull(row.getTerms()));
        row.setRemark(StringUtils.stripToNull(row.getRemark()));
        // 校验来源身份和业务约束，异常由外层事务处理。
        parties.requireParty(row.getPartyId(), null);
        check(validDates(row.getBeginDate(), row.getEndDate()), "截止日期早于生效日期");
        requirePartner(row.getSupplierId(), row.getFactoryId());
        design.validateRequired("basicAgreement", row, old);
    }

    /** 校验建档范围 -> 取号保存 -> 同事务写入动态字段和审计。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String create(BasicAgreementAddDTO input) {
        // 同时要求原档可见和新增填写，避免撤销查看权后凭旧表单写入。
        if (input.getName() != null) check(fields.canView("basicAgreement", "name")
                && fields.canEdit("basicAgreementCreate", "name"), "请检查协议名称新增权限");
        if (input.getPartyId() != null) check(fields.canView("basicAgreement", "partyId")
                && fields.canEdit("basicAgreementCreate", "partyId"), "请检查合同主体新增权限");
        if (input.getSupplierId() != null) check(fields.canView("basicAgreement", "supplierId")
                && fields.canEdit("basicAgreementCreate", "supplierId"), "请检查供应商新增权限");
        if (input.getFactoryId() != null) check(fields.canView("basicAgreement", "factoryId")
                && fields.canEdit("basicAgreementCreate", "factoryId"), "请检查加工厂新增权限");
        if (input.getBeginDate() != null) check(fields.canView("basicAgreement", "beginDate")
                && fields.canEdit("basicAgreementCreate", "beginDate"), "请检查生效日期新增权限");
        if (input.getEndDate() != null) check(fields.canView("basicAgreement", "endDate")
                && fields.canEdit("basicAgreementCreate", "endDate"), "请检查截止日期新增权限");
        if (input.getTerms() != null) check(fields.canView("basicAgreement", "terms")
                && fields.canEdit("basicAgreementCreate", "terms"), "请检查协议条款新增权限");
        if (input.getRemark() != null) check(fields.canView("basicAgreement", "remark")
                && fields.canEdit("basicAgreementCreate", "remark"), "请检查备注新增权限");
        // 不允许指定编号和状态。
        var row = BeanUtil.copy(input, BasicAgreementEntity.class);
        // 按本人部门建立单据，不接受客户端传入部门。
        var dept = RequestUtil.getRequestUser().getDepartmentId();
        var scope = resolver.resolve(DataScopeTypeEnum.BASIC_AGREEMENT);
        check(dept != null && dept > 0 && scope.kind() != ResolvedDataScope.Kind.NONE
                && (scope.kind() != ResolvedDataScope.Kind.DEPARTMENTS || scope.departmentIds().contains(dept)), "无当前部门建档权");
        row.setDepartmentId(dept);
        row.setApproved(false);
        validate(row, null);
        // 单号统一由服务端发放，数据库再保证唯一性。
        RequestUtil.verifyCurrentSession();
        row.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.BASIC_AGREEMENT));
        row.setVersion(0);
        try {
            check(super.save(row), "保存往来框架协议失败");
        } catch (DuplicateKeyException conflict) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "往来框架协议业务键重复，请检查后重试");
        }
        // 扩展字段失败回滚主记录。
        design.save("basicAgreement", row.getId(), input.getExtensions(), true);
        audit.record(DataChangeLogBusinessTypeEnum.BASIC_AGREEMENT_VALUE, row.getId(), "新增往来框架协议", 0, true);
        return row.getId().toString();
    }

    /** 锁定最新记录 -> 合并可改字段 -> 差异保存，未提交字段保留。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void update(BasicAgreementUpdateDTO input) {
        // 不用裁剪后的展示对象做更新基线。
        var old = lock(input.getId(), input.getVersion());
        check(fields.canView("basicAgreement", "approved") && !old.getApproved(), "请先确认状态，已审核协议不能修改");
        var merged = fields.merge(BeanUtil.copy(old, BasicAgreementUpdateDTO.class), input);
        var row = BeanUtil.copy(merged, BasicAgreementEntity.class);
        validate(row, old);
        // 只写实际发生变化的授权字段，显式清空保留为 NULL。
        var changes = Wrappers.lambdaUpdate(BasicAgreementEntity.class);
        changes.set(!Objects.equals(old.getName(), row.getName()), BasicAgreementEntity::getName, row.getName());
        changes.set(!Objects.equals(old.getPartyId(), row.getPartyId()), BasicAgreementEntity::getPartyId, row.getPartyId());
        changes.set(!Objects.equals(old.getSupplierId(), row.getSupplierId()), BasicAgreementEntity::getSupplierId, row.getSupplierId());
        changes.set(!Objects.equals(old.getFactoryId(), row.getFactoryId()), BasicAgreementEntity::getFactoryId, row.getFactoryId());
        changes.set(!Objects.equals(old.getBeginDate(), row.getBeginDate()), BasicAgreementEntity::getBeginDate, row.getBeginDate());
        changes.set(!Objects.equals(old.getEndDate(), row.getEndDate()), BasicAgreementEntity::getEndDate, row.getEndDate());
        changes.set(!Objects.equals(old.getTerms(), row.getTerms()), BasicAgreementEntity::getTerms, row.getTerms());
        changes.set(!Objects.equals(old.getRemark(), row.getRemark()), BasicAgreementEntity::getRemark, row.getRemark());
        // 扩展单独变化时同样递增版本。
        boolean dynamic = input.getExtensions() != null && design.save("basicAgreement", old.getId(), input.getExtensions(), false);
        if (!dynamic && StringUtils.isBlank(changes.getSqlSet())) return;
        persist(old, changes, "修改往来框架协议");
    }

    /** 在相同数据范围内按旧版本更新 -> 审计成功操作。 */
    private void persist(BasicAgreementEntity old, LambdaUpdateWrapper<BasicAgreementEntity> changes, String operation) {
        // 框架负责版本条件与自增。
        var patch = new BasicAgreementEntity();
        patch.setVersion(old.getVersion());
        changes.eq(BasicAgreementEntity::getId, old.getId());
        changes.eq(BasicAgreementEntity::getApproved, old.getApproved());
        RequestUtil.verifyCurrentSession();
        try {
            check(super.update(patch, scopes.update(changes, DataScopeTypeEnum.BASIC_AGREEMENT, BasicAgreementEntity::getDepartmentId)), "记录已变化，请刷新");
        } catch (DuplicateKeyException conflict) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "往来框架协议业务键重复，请检查");
        }
        // 审计事件跟随外层事务。
        audit.record(DataChangeLogBusinessTypeEnum.BASIC_AGREEMENT_VALUE, old.getId(), operation, old.getVersion(), false);
    }

    /** 供应商名称权限。 */
    private boolean canSupplier() {
        return parties.can("partner:supplier:query", "partnerSupplier", "name");
    }

    /** 工厂必须同时查看编码和名称。 */
    boolean canFactory() {
        return parties.can("partner:factory:query", "partnerFactory", "name") && fields.canView("partnerFactory", "code");
    }

    /** 生产线需独立查询及班组名称。 */
    boolean canLine() {
        return parties.can("partner:factory:lineQuery", "partnerFactoryLine", "groupName");
    }

    /** 往来身份互斥 -> 原模块复核所属档案与启用状态。 */
    void requirePartner(Long supplier, Long factory) {
        // 禁止使用空协议或同时关联两类往来方。
        check((supplier == null) != (factory == null), "供应商和加工厂必须二选一");
        if (supplier != null) {
            check(canSupplier() && Objects.equals(suppliers.queryDetail(supplier).getStatus(), PartnerArchiveEnum.STATUS_ENABLED),
                    "供应商不可用");
        } else {
            check(canFactory() && Objects.equals(factories.queryDetail(factory).getStatus(), PartnerArchiveEnum.STATUS_ENABLED),
                    "加工厂不可用");
        }
    }

    /** 日期包含起止两天。 */
    static boolean validDates(LocalDate begin, LocalDate end) {
        return begin != null && end != null && !end.isBefore(begin);
    }

    /** 读取可见原记录 -> 仅保留新建有权填写的条款与往来方，名称、主体、有效期重选。 */
    public BasicAgreementVO copy(Long id) {
        // 不直接保存未完成的协议，用户补全后仍由新增入口复核。
        var source = queryDetail(id);
        var result = new BasicAgreementVO();
        if (copyable("supplierId")) {
            result.setSupplierId(source.getSupplierId());
            result.setSupplierName(source.getSupplierName());
        }
        if (copyable("factoryId")) {
            result.setFactoryId(source.getFactoryId());
            result.setFactoryName(source.getFactoryName());
        }
        // 复制时仅传递可新增填写的动态列。原版本供客户端校验两次读取一致。
        result.setVersion(source.getVersion());
        if (source.getExtensions() != null) {
            result.setExtensions(source.getExtensions().entrySet().stream().filter(e -> copyable(e.getKey()))
                    .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
        }
        if (copyable("terms")) result.setTerms(source.getTerms());
        if (copyable("remark")) result.setRemark(source.getRemark());
        return result;
    }

    /** 仅复制能够查看且能新增填写的字段。 */
    private boolean copyable(String key) {
        return fields.canView("basicAgreement", key) && fields.canEdit("basicAgreementCreate", key);
    }

    /** 锁定协议 -> 验证可审或可撤 -> 按原状态和版本生效。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void review(BasicAgreementUpdateDTO.Action input, boolean approve) {
        // 未激活的历史来源不妨碍在没有发单引用时撤审。
        var old = lock(input.getId(), input.getVersion());
        check(fields.canView("basicAgreement", "approved") && approve != old.getApproved(), "请核对审核状态和权限");
        if (approve) {
            requireAgreementAccess(old);
            validate(old, old);
        } else {
            check(!baseMapper.inUse(old.getId()), "协议已用于发单，请先撤审原单");
        }
        // 旧版本、旧状态同在 WHERE 中。
        persist(old, Wrappers.lambdaUpdate(BasicAgreementEntity.class).set(BasicAgreementEntity::getApproved, approve),
                approve ? "审核框架协议" : "撤销框架协议审核");
    }

    /** 协议发单关联必须可见的关键项，禁止从无权字段推算。 */
    private void requireAgreementAccess(BasicAgreementEntity row) {
        check(parties.can("basic:agreement:query", "basicAgreement", "approved")
                && List.of("partyId", "beginDate", "endDate", "terms", row.getFactoryId() != null ? "factoryId" : "supplierId").stream()
                .allMatch(key -> fields.canView("basicAgreement", key)), "请检查往来协议查询和关键字段授权");
    }

    /** 已锁定采购单 -> 校验抬头及主体 -> 按业务日期确定协议；反向操作按原键解除。 */
    public void purchase(TradeOrderEntity row, String resource, boolean approve) {
        if (!approve) {
            release(resource, row.getId());
            return;
        }
        // 即使协议开关关闭，已指定的采购抬头也必须有效。
        Long party = null;
        if (row.getContractTitleId() != null) {
            check(fields.canView(resource, "companyId") && fields.canView(resource, "contractTitleId"), "请检查采购抬头和公司查看权");
            party = titles.forOrder(row.getContractTitleId(), row.getCompanyId()).getPartyId();
        }
        if (!settings.get(ContractPolicies.REQUIRED)) return;
        // 按明确主体和往来方复核，不按同名公司自动推断。
        check(party != null && fields.canView(resource, "partyId") && fields.canView(resource, "orderDate"),
                "发单须选择合同抬头并有供应商和订单日期查看权");
        bind(resource, row.getId(), row.getOrderDate(), party, row.getPartyId(), null);
    }

    /** 已锁定外购或加工单 -> 按实际往来身份查协议；反向操作不依赖开关当前值。 */
    public void cooperation(CooperationDocument row, CooperationKind kind, boolean approve) {
        if (!approve) {
            release(kind.resource, row.id);
            return;
        }
        if (!settings.get(ContractPolicies.REQUIRED)) return;
        // 外协单没有采购公司字段，按往来身份及业务日期取得最近生效的授权协议。
        check(fields.canView(kind.resource, "date") && fields.canView(kind.resource, row.supplierId != null ? "supplierId" : "factoryId"),
                "请检查外协日期和往来方查看权");
        bind(kind.resource, row.id, row.date, null, row.supplierId, row.factoryId);
    }

    /** 往来方、主体、日期与范围联合匹配 -> 持锁重查 -> 写入唯一发单依据。 */
    private void bind(String resource, Long document, LocalDate date, Long party, Long supplier, Long factory) {
        // 避免并发撤审或变更主体后仍使用旧资料。
        requirePartner(supplier, factory);
        check(date != null && parties.can("basic:agreement:query", "basicAgreement", "approved")
                && List.of("beginDate", "endDate", "partyId", supplier != null ? "supplierId" : "factoryId").stream()
                .allMatch(key -> fields.canView("basicAgreement", key)), "请检查协议权限和单据日期");
        var q = Wrappers.lambdaQuery(BasicAgreementEntity.class)
                .select(BasicAgreementEntity::getId, BasicAgreementEntity::getVersion)
                .eq(BasicAgreementEntity::getApproved, true)
                .eq(supplier != null, BasicAgreementEntity::getSupplierId, supplier)
                .eq(factory != null, BasicAgreementEntity::getFactoryId, factory)
                .eq(party != null, BasicAgreementEntity::getPartyId, party)
                .le(BasicAgreementEntity::getBeginDate, date).ge(BasicAgreementEntity::getEndDate, date)
                .orderByDesc(BasicAgreementEntity::getBeginDate, BasicAgreementEntity::getId);
        var found = super.page(new Page<BasicAgreementEntity>(1, 1, false), scopes.query(q,
                DataScopeTypeEnum.BASIC_AGREEMENT, BasicAgreementEntity::getDepartmentId)).getRecords();
        check(!found.isEmpty(), "未找到当前往来方及日期可用的已审核框架协议");
        var match = lock(found.getFirst().getId(), found.getFirst().getVersion());
        requireAgreementAccess(match);
        parties.requireParty(match.getPartyId(), null);
        // 在原单审批事务内保存引用，后续失败一并撤回。
        check(baseMapper.bind(resource, document, match.getId(), RequestUtil.getRequestUserId()) == 1, "协议发单关联失败");
    }

    /** 原单锁已持有 -> 查找原审批写入的引用 -> 核对范围后释放。 */
    private void release(String resource, Long document) {
        var id = baseMapper.linked(resource, document);
        if (id == null) return;
        // 关闭开关不影响反向操作，撤销授权后不能通过撤审绕开来源范围。
        requireAgreementAccess(lock(id, null));
        check(baseMapper.release(resource, document, id) == 1, "发单协议已变化，请刷新");
    }

    /** 批量复核往来档案身份、有效扩展和字段，移除来源时不再回显内部键。 */
    Map<Long, String> labels(List<Long> ids, boolean factory) {
        // 只查有权读取的字段，拒绝缺失扩展或双重身份。
        if (ids.isEmpty() || !(factory ? canFactory() : canSupplier())) return Map.of();
        var kind = factory ? PartnerArchiveEnum.FACTORY : PartnerArchiveEnum.SUPPLIER;
        var lineIds = factoryDetails.selectList(Wrappers.lambdaQuery(PartnerFactoryEntity.class)
                .select(PartnerFactoryEntity::getId).in(PartnerFactoryEntity::getId, ids))
                .stream().map(PartnerFactoryEntity::getId).collect(Collectors.toSet());
        var sellerIds = supplierDetails.selectList(Wrappers.lambdaQuery(PartnerSupplierEntity.class)
                .select(PartnerSupplierEntity::getId).in(PartnerSupplierEntity::getId, ids))
                .stream().map(PartnerSupplierEntity::getId).collect(Collectors.toSet());
        return archives.lambdaQuery().select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getName)
                .in(PartnerArchiveEntity::getId, ids).eq(PartnerArchiveEntity::getArchiveType, kind.getValue()).list()
                .stream().filter(v -> lineIds.contains(v.getId()) == factory && sellerIds.contains(v.getId()) != factory)
                .collect(Collectors.toMap(PartnerArchiveEntity::getId, PartnerArchiveEntity::getName));
    }
}

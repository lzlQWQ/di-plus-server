package com.diluxue.diplus.boot.module.business.finance.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceVO;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.entity.BasicBankAccountEntity;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.service.BasicBankAccountService;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.entity.BasicCurrencyEntity;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.entity.PartnerFactoryEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.service.PartnerFactoryService;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity.PartnerSupplierEntity;
import com.diluxue.diplus.boot.module.business.partner.supplier.service.PartnerSupplierService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

/**
 * 应收、应付和整单导入共享的档案引用。调用方校验单据范围与本单字段，此处独立复核公司共享来源。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FinanceSources {
    /** 交互式候选上限，不用于导入判重和按主键批量回显。 */
    private static final int OPTION_LIMIT = 100;
    /** 名称与编码都可见时采用档案原有的选项分隔符。 */
    private static final String SEPARATOR = " · ";
    /** 供应链科目在审核生效后方可新增引用。 */
    private static final String APPROVED = "APPROVED";
    /** 仅在写入事务内锁定科目及银行账户，防止核验后被并发停用。 */
    private static final String SHARE_LOCK = "FOR SHARE";

    private final FieldAccess fields;
    private final PartnerArchiveService partners;
    private final PartnerFactoryService factories;
    private final PartnerSupplierService suppliers;
    private final CustomerArchiveService customers;
    private final BasicCurrencyService currencies;
    private final BasicBankAccountService accounts;
    private final SupplyDao supply;

    /**
     * 执行流程：读取已授权候选 -> 仅匹配可见文案 -> 额外补入仍有效的已选项。来源无权时拒绝查询。
     * @param kind 当前财务单据
     * @param field 关联字段
     * @param partnerType 对象类别，仅查询往来单位时使用
     * @param keyword 可见名称或编码
     * @param selectedId 已选当前来源主键，不能绕过启用及权限检查
     * @return 通用选项
     */
    public List<SelectOptionVO> options(FinanceKind kind, String field, String partnerType, String keyword, Long selectedId) {
        // 往来单位和客户候选可能较多，筛选和行数限制均交数据库执行。
        if ("partnerId".equals(field)) {
            // 已选项追加也必须使用相同来源身份和启用状态。
            require(visible(kind, field, partnerType));
            // 未选择对象时仅查询首屏；已选项落在首屏外才补查一次。
            var result = new ArrayList<>(partnerPage(kind, partnerType, StringUtils.trimToNull(keyword), null));
            if (selectedId != null && result.stream().noneMatch(row -> selectedId.equals(row.getValue()))) {
                // 已选主键仍受正常候选约束，禁止通过当前查询探测历史停用档案。
                result.addAll(partnerPage(kind, partnerType, null, selectedId));
            }
            return result;
        }
        // 额外选中项只从同一批授权候选中提取，不以外部主键查询历史数据。
        var available = importOptions(kind, field, partnerType);
        // 只能匹配已授权标签，避免通过编码模糊搜索推断被隐藏的值。
        var options = available.stream()
                .filter(row -> StringUtils.isBlank(keyword) || StringUtils.containsIgnoreCase(row.getLabel(), keyword.trim()))
                .limit(OPTION_LIMIT).collect(Collectors.toCollection(ArrayList::new));
        // 选中项不在当前页时追加一次，禁止生成无授权的主键占位。
        if (selectedId != null && options.stream().noneMatch(row -> selectedId.equals(row.getValue()))) {
            available.stream().filter(row -> selectedId.equals(row.getValue())).findFirst().ifPresent(options::add);
        }
        return options;
    }

    /**
     * 执行流程：校验来源操作和字段 -> 读取全部有效候选，不预先合并重名项。
     * @param kind 当前单据
     * @param field 关联字段
     * @param partnerType 对象类别
     * @return 当次导入用来校验唯一匹配的完整候选
     * @throws BusinessException 来源不可见或跨单据类型
     */
    public List<SelectOptionVO> importOptions(FinanceKind kind, String field, String partnerType) {
        // 选项和导入均不得利用本单授权绕过来源档案。
        require(visible(kind, field, partnerType));
        // 日志只保留已校验的字段标识，避免记录客户和银行数据。
        log.info("财务往来 - 读取有效档案候选, field: {}", field);
        // 币种沿用生效期和本位币分组提示；银行仅提供账户简称。
        return switch (field) {
            case "partnerId" -> kind.payable
                    ? partnerOptions(PartnerArchiveEnum.valueOf(partnerType), null, null, false)
                    : customers.queryOptions(false, false, null);
            case "currencyId" -> currencies.queryOptions();
            case "accountId" -> accounts.queryOptions();
            case "subjectId" -> subjects(null, false);
            default -> throw denied();
        };
    }

    /**
     * 执行流程：批量去重 -> 无来源权时回显留空、写入拒绝 -> 依据来源类型查名或锁定复核 -> 写入要求全部命中。
     * @param kind 当前单据
     * @param field 关联字段
     * @param partnerType 来自原单或已校验输入的对象类别
     * @param ids 当前批次引用的主键
     * @param lock 为真时在原单事务中复核启用状态，历史回显允许停用
     * @return 可见的主键和标签
     * @throws BusinessException 写入引用不可用
     */
    public Map<Long, String> names(FinanceKind kind, String field, String partnerType, Collection<Long> ids, boolean lock) {
        // 空集合不能降级为无条件选项查询。
        if (ids.isEmpty()) return Map.of();
        // 读路径隐藏无权的关联键，写路径禁止绕过来源。
        if (!visible(kind, field, partnerType)) {
            require(!lock);
            return Map.of();
        }
        // 统一加锁顺序，重复行共享一次来源校验。
        Set<Long> keys = new TreeSet<>(ids);
        // 公司共享档案均按自身主键和类型回查，不沿用其他单据的部门范围。
        Map<Long, String> result = switch (field) {
            case "partnerId" -> kind.payable
                    ? partnerNames(PartnerArchiveEnum.valueOf(partnerType), keys, lock)
                    : customerNames(keys, lock);
            case "currencyId" -> {
                // 新引用检查当日有效期，历史回显及冲销可使用以前期间的档案。
                if (lock) keys.forEach(currencies::verifyReference);
                yield currencies.referenceLabels(keys);
            }
            case "subjectId" -> labels(subjects(keys, lock));
            case "accountId" -> accountNames(keys, lock);
            default -> throw denied();
        };
        // 缺失或停用任一项均拒绝整单，防止漏记部分金额。
        require(!lock || result.keySet().containsAll(keys));
        return result;
    }

    /**
     * 执行流程：复核授权 -> 按币种主键读取原始编码，禁止拆解选项文字。
     * @param id 本单选用的币种期间
     * @return 跨期间归并余额的币种编码
     * @throws BusinessException 来源失权或已删除
     */
    public String currencyCode(Long id) {
        // 编码直接参与余额归并，调用者必须拥有币种档案查询及编码查看权。
        require(currencyVisible());
        // 只投影业务编码，不返回任何汇率信息。
        var currency = currencies.lambdaQuery().select(BasicCurrencyEntity::getCode)
                .eq(BasicCurrencyEntity::getId, id).one();
        // 不猜测默认币种，避免将金额记入错误账户。
        require(currency != null && StringUtils.isNotBlank(currency.getCode()));
        return currency.getCode();
    }

    /** 执行流程：核对财务入口 -> 按字段查独立档案授权 -> 拒绝未知或身份不符的来源。 */
    private boolean visible(FinanceKind kind, String field, String partnerType) {
        // 查询权限与名称字段都必须可用，供应商编码另按独立查看权裁剪。
        return switch (field) {
            case "partnerId" -> kind.payable
                    ? (PartnerArchiveEnum.SUPPLIER.name().equals(partnerType) || PartnerArchiveEnum.FACTORY.name().equals(partnerType))
                        && partners.canReference(PartnerArchiveEnum.valueOf(partnerType))
                    : FinanceKind.Partner.CUSTOMER.name().equals(partnerType) && granted(CustomerStatusEnum.PERM_QUERY)
                        && fields.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "name");
            case "currencyId" -> currencyVisible();
            case "subjectId" -> granted(SupplyKind.Subject.permission + "query")
                    && fields.canView(SupplyKind.Subject.resource, "number")
                    && fields.canView(SupplyKind.Subject.resource, "name")
                    && fields.canView(SupplyKind.Subject.resource, "status");
            case "accountId" -> kind == FinanceKind.advance && granted("basic:bankaccount:query")
                    && fields.canView("basicBankAccount", "name");
            default -> false;
        };
    }

    /** 核验来源档案与默认科目授权 -> 复用已启用候选 -> 限定审批生效的凭证科目。 */
    public FinanceVO.Subject partnerSubject(FinanceKind kind, Long id, String partnerType) {
        require(visible(kind, "partnerId", partnerType) && visible(kind, "subjectId", partnerType));
        // 加工厂没有默认科目，禁止以工厂主键反查供应商。
        if (FinanceKind.Partner.FACTORY.name().equals(partnerType)) return null;
        String resource = kind.payable ? PartnerArchiveEnum.SUPPLIER.getFieldResourceCode() : CustomerStatusEnum.RESOURCE_CUSTOMER;
        require(fields.canView(resource, "voucherSubjectId"));
        require(!partnerPage(kind, partnerType, null, id).isEmpty());
        // 只读取当前身份下的科目主键，不使用客户或供应商的其他财务资料。
        Long subject;
        if (kind.payable) {
            var row = suppliers.lambdaQuery().select(PartnerSupplierEntity::getVoucherSubjectId)
                    .eq(PartnerSupplierEntity::getId, id).one();
            subject = row == null ? null : row.getVoucherSubjectId();
        } else {
            var row = customers.lambdaQuery().select(CustomerArchiveEntity::getVoucherSubjectId)
                    .eq(CustomerArchiveEntity::getId, id).one();
            subject = row == null ? null : row.getVoucherSubjectId();
        }
        if (subject == null) return null;
        // 停用或已撤审不带入；保存时仍由原单服务再次校验。
        var record = supply.selectOne(Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getNumber, SupplyRecord::getName)
                .eq(SupplyRecord::getId, subject).eq(SupplyRecord::getKind, SupplyKind.Subject.name())
                .eq(SupplyRecord::getStatus, APPROVED));
        return record == null ? null : new FinanceVO.Subject(subject.toString(), record.getNumber() + SEPARATOR + record.getName());
    }

    /** 执行流程：检查币种档案查询权 -> 同时检查名称和编码，保持与档案标签一致。 */
    private boolean currencyVisible() {
        // 余额查询、来源引用与候选使用相同条件。
        return granted("basic:currency:query") && fields.canView("basicCurrency", "code")
                && fields.canView("basicCurrency", "name");
    }

    /** 执行流程：验证登录身份 -> 管理员按系统约定放行，其余账号复核当前请求的有效授权。 */
    private static boolean granted(String code) {
        // 不跨账号保存来源操作权。
        var user = RequestUtil.getRequestUser();
        if (user == null) return false;
        // 管理员可访问登记的档案操作。
        if (Boolean.TRUE.equals(user.getAdministratorFlag())) return true;
        // 开放平台与内部账号使用同一个有效权限上下文。
        var grants = RequestUtil.getUserPermission();
        return grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(code);
    }

    /** 执行流程：写入时按主键顺序锁定主档及扩展并复核启用 -> 批量获取已授权文案。 */
    private Map<Long, String> partnerNames(PartnerArchiveEnum type, Set<Long> ids, boolean lock) {
        // 复用往来单位的身份互斥检查和扩展锁顺序。
        if (lock) ids.forEach(id -> partners.referenceName(type, id));
        // 锁定后仍按来源编码授权生成标签。
        return labels(partnerOptions(type, ids, null, false));
    }

    /** 执行流程：应付按供应商或加工厂身份查候选，应收按客户来源查候选 -> 仅使用已授权文字筛选并限制数量。 */
    private List<SelectOptionVO> partnerPage(FinanceKind kind, String partnerType, String term, Long selectedId) {
        // 应付复用双重身份复核，不允许传入客户主键改变身份。
        if (kind.payable) {
            return partnerOptions(PartnerArchiveEnum.valueOf(partnerType),
                    selectedId == null ? null : Set.of(selectedId), term, true);
        }
        // 与客户原生选项一致，只有编码有权时才参与查询和展示。
        boolean code = fields.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "code");
        // 通过数据库先执行启用状态、可见列匹配和排序，再截取首屏。
        var query = Wrappers.lambdaQuery(CustomerArchiveEntity.class)
                .eq(CustomerArchiveEntity::getStatus, CustomerStatusEnum.ENABLED.getValue())
                .eq(selectedId != null, CustomerArchiveEntity::getId, selectedId)
                .and(term != null, q -> q.like(CustomerArchiveEntity::getName, term)
                        .or(code).like(code, CustomerArchiveEntity::getCode, StringUtils.substringBefore(term, SEPARATOR)))
                .orderByAsc(CustomerArchiveEntity::getSortOrder)
                .orderByDesc(CustomerArchiveEntity::getCreateTime, CustomerArchiveEntity::getId);
        // 仅查询有权输出的档案列。
        if (code) {
            query.select(CustomerArchiveEntity::getId, CustomerArchiveEntity::getName, CustomerArchiveEntity::getCode);
        } else {
            query.select(CustomerArchiveEntity::getId, CustomerArchiveEntity::getName);
        }
        // 远程选项不做全表计数，完整导入仍调用客户原生选项。
        return customers.page(new Page<CustomerArchiveEntity>(1, OPTION_LIMIT, false), query).getRecords().stream()
                .map(row -> new SelectOptionVO(row.getId(), code ? row.getCode() + SEPARATOR + row.getName() : row.getName()))
                .toList();
    }

    /** 执行流程：按身份和主键查询 -> 选项限制启用态 -> 批量核实两侧扩展 -> 裁剪编码。 */
    private List<SelectOptionVO> partnerOptions(PartnerArchiveEnum type, Set<Long> ids, String term, boolean page) {
        // 编码未经授权时，投影中也不包含该值。
        boolean code = fields.canView(type.getFieldResourceCode(), "code");
        // 主表限制当前档案身份，历史回显可保留停用档案。
        var query = Wrappers.lambdaQuery(PartnerArchiveEntity.class)
                .eq(PartnerArchiveEntity::getArchiveType, type.getValue())
                .eq(page || ids == null, PartnerArchiveEntity::getStatus, PartnerArchiveEnum.STATUS_ENABLED)
                .in(ids != null, PartnerArchiveEntity::getId, ids)
                .and(term != null, q -> q.like(PartnerArchiveEntity::getName, term)
                        .or(code).like(code, PartnerArchiveEntity::getCode, StringUtils.substringBefore(term, SEPARATOR)))
                .orderByDesc(PartnerArchiveEntity::getCreateTime, PartnerArchiveEntity::getId);
        // 权限决定最小读取列集合。
        if (code) {
            query.select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getName, PartnerArchiveEntity::getCode);
        } else {
            query.select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getName);
        }
        // 未命中主表时禁止无条件查询身份扩展。
        var rows = page ? partners.page(new Page<PartnerArchiveEntity>(1, OPTION_LIMIT, false), query).getRecords() : partners.list(query);
        if (rows.isEmpty()) return List.of();
        // 使用同一批主键检查同侧存在且对侧不存在。
        var keys = rows.stream().map(PartnerArchiveEntity::getId).toList();
        // 仅获取有效工厂主键，不读取工厂业务明细。
        var factoryIds = factories.lambdaQuery().select(PartnerFactoryEntity::getId)
                .in(PartnerFactoryEntity::getId, keys).list().stream()
                .map(PartnerFactoryEntity::getId).collect(Collectors.toSet());
        // 只读对应供应商扩展身份。
        var supplierIds = suppliers.lambdaQuery().select(PartnerSupplierEntity::getId)
                .in(PartnerSupplierEntity::getId, keys).list().stream()
                .map(PartnerSupplierEntity::getId).collect(Collectors.toSet());
        // 双重身份或缺扩展均不能显示。
        boolean factory = type == PartnerArchiveEnum.FACTORY;
        return rows.stream().filter(row -> factoryIds.contains(row.getId()) == factory
                        && supplierIds.contains(row.getId()) != factory)
                .map(row -> new SelectOptionVO(row.getId(), code ? row.getCode() + SEPARATOR + row.getName() : row.getName()))
                .toList();
    }

    /** 执行流程：写入锁定客户并限定启用态，历史回显批量读取 -> 按客户编码查看权拼接标签。 */
    private Map<Long, String> customerNames(Set<Long> ids, boolean lock) {
        // 锁定时必须使用返回的最新状态，不能依赖选择时结果。
        var rows = lock ? customers.lockByIds(ids) : customers.queryBasicMapByIds(ids).values();
        // 客户编码独立授权，名称权已由入口复核。
        boolean code = fields.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "code");
        // 只保留符合当前用途的客户。
        return rows.stream().filter(row -> !lock || CustomerStatusEnum.ENABLED.getValue().equals(row.getStatus()))
                .collect(Collectors.toMap(CustomerArchiveEntity::getId,
                        row -> code ? row.getCode() + SEPARATOR + row.getName() : row.getName()));
    }

    /** 执行流程：限定科目身份 -> 新引用要求已审 -> 写入按升序加共享锁 -> 组装授权编号与名称。 */
    private List<SelectOptionVO> subjects(Set<Long> ids, boolean lock) {
        // 科目与其他供应链单据共表，必须固定 Subject 身份。档案按公司共享，无部门或仓库范围。
        var query = Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getId, SupplyRecord::getNumber, SupplyRecord::getName)
                .eq(SupplyRecord::getKind, SupplyKind.Subject.name())
                .eq(ids == null || lock, SupplyRecord::getStatus, APPROVED)
                .in(ids != null, SupplyRecord::getId, ids)
                .orderByDesc(!lock, SupplyRecord::getCreateTime, SupplyRecord::getId)
                .orderByAsc(lock, SupplyRecord::getId).last(lock, SHARE_LOCK);
        // 来源服务只有按单读取，没有批量锁定的轻量科目查询，复用所属领域 DAO。
        return supply.selectList(query).stream()
                .map(row -> new SelectOptionVO(row.getId(), row.getNumber() + SEPARATOR + row.getName())).toList();
    }

    /** 执行流程：按主键回查账户 -> 写入时锁定启用账户 -> 仅返回账户简称。 */
    private Map<Long, String> accountNames(Set<Long> ids, boolean lock) {
        // 不读取银行账号、户名或授信额度。
        return accounts.lambdaQuery().select(BasicBankAccountEntity::getId, BasicBankAccountEntity::getName)
                .in(BasicBankAccountEntity::getId, ids).eq(lock, BasicBankAccountEntity::getDisabledFlag, false)
                .orderByAsc(BasicBankAccountEntity::getId).last(lock, SHARE_LOCK).list().stream()
                .collect(Collectors.toMap(BasicBankAccountEntity::getId, BasicBankAccountEntity::getName));
    }

    /** 执行流程：保留选项值 -> 按主键建立映射，不按同名标签去重。 */
    private static Map<Long, String> labels(List<SelectOptionVO> options) {
        // 主键在每个来源内唯一，同名对象依旧独立。
        return options.stream().collect(Collectors.toMap(SelectOptionVO::getValue, SelectOptionVO::getLabel));
    }

    /** 执行流程：核查来源条件 -> 不满足则拒绝整单。 */
    private static void require(boolean allowed) {
        // 不通过错误文本泄露受限档案标识。
        if (!allowed) throw denied();
    }

    /** 执行流程：构造统一错误 -> 仅记录拒绝原因类别 -> 交上层回滚。 */
    private static BusinessException denied() {
        // 无权、失效及身份不符统一处理。
        var error = new BusinessException(UserErrorCode.NO_PERMISSION, "来源档案不可用，请核对查询权限、字段权限及生效状态");
        // 不记录输入字段、选项原值或财务金额。
        log.error("财务往来 - 拒绝引用来源档案, reason: {}", "不可用", error);
        return error;
    }
}

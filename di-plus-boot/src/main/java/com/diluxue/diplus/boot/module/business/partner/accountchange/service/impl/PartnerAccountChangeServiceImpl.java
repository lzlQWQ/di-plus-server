package com.diluxue.diplus.boot.module.business.partner.accountchange.service.impl;

import java.math.BigDecimal;
import com.diluxue.diplus.boot.module.business.partner.account.constant.PartnerAccountEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.partner.account.dao.PartnerAccountDao;
import com.diluxue.diplus.boot.module.business.partner.account.domain.dto.PartnerAccountUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.account.domain.entity.PartnerAccountEntity;
import com.diluxue.diplus.boot.module.business.partner.account.service.PartnerAccountService;
import com.diluxue.diplus.boot.module.business.partner.accountchange.dao.PartnerAccountChangeDao;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.dto.PartnerAccountChangeAddDTO;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.dto.PartnerAccountChangeUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.dto.query.PartnerAccountChangeQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.entity.PartnerAccountChangeEntity;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.vo.PartnerAccountChangeVO;
import com.diluxue.diplus.boot.module.business.partner.accountchange.service.PartnerAccountChangeService;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 收款账户变更校验、行权限与事务审计。
 * @author Codex
 * @since 2026/12/29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PartnerAccountChangeServiceImpl extends ServiceImpl<PartnerAccountChangeDao, PartnerAccountChangeEntity>
        implements PartnerAccountChangeService, DataChangeLogSnapshotProvider, PageRecords.ReferenceSource {

    /** 主资源与新增资源分别认定写权。 */
    private static final String RESOURCE = "partnerAccountChange";
    private final FieldAccess fields;
    private final PageDesignService design;
    private final UserService users;
    private final BizNoUtil numbers;
    private final DataChangeLogDao logs;
    private final DataScopeOperations scopes;
    private final PartnerArchiveService archives;
    private final PartnerAccountService accounts;
    private final PartnerAccountDao accountDao;
    private final FileService files;

    /**
     * 声明收款账户变更的申请主键来源。
     * @return 本领域唯一授权模块，不包括账户本身
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 申请扩展仅可从申请模块读取。
        return Set.of(PageModule.partnerAccountChange);
    }

    /**
     * 复核查询入口 -> 限定原档身份及来源账户 -> 在申请只读范围内批量查询申请主键。
     * @param module 账户变更模块
     * @param ids 引用请求已校验的申请主键，空集合只检查权限
     * @return 原账户关联有效且有权查看的申请主键，不查询账号、户名或影像
     */
    @Override
    public Collection<Long> referenceIds(PageModule module, List<Long> ids) {
        // 保留原查询权以及两类往来单位各自的原档、账户和开放路由校验。
        check(module == PageModule.partnerAccountChange && granted("partner:accountChange:query"), "无权查询收款账户变更");
        // 有键才读取申请。无键仍需按原档权限决定能否查看字段定义。
        var query = Wrappers.lambdaQuery(PartnerAccountChangeEntity.class).select(PartnerAccountChangeEntity::getId);
        if (ids.isEmpty()) {
            // 跳过业务表和范围查询，不把空主键集合传递为无条件检索。
            restrictSources(query);
            return List.of();
        }
        // 只读条件包含来源同一性、逻辑删除、人员关联及部门范围，不能用账户键替代申请键。
        query.in(PartnerAccountChangeEntity::getId, ids);
        return super.list(scope(query, false)).stream().map(PartnerAccountChangeEntity::getId).toList();
    }

    /** 步骤一 -> 排除自由排序 -> 步骤二 -> 同一权限条件下计算总数和当前页。 */
    @Override
    public PageResult<PartnerAccountChangeVO> queryPage(PartnerAccountChangeQueryDTO query) {
        // 分页参数和动态字段在数据库查询前完成校验。
        log.info("收款账户变更 - 分页查询, pageNum: {}", query.getPageNum());
        check(query.getPageNum() > 0 && query.getPageSize() > 0, "请检查分页参数");
        check(query.getAccountId() == null || fields.canView(RESOURCE, "accountId"), "无原账户联查权");
        query.setSortItemList(null);
        var wrapper = design.restrict(query.toWrapper(), RESOURCE, query.getExtensionFilter());
        var page = super.page(PageUtil.convert2PageQuery(query), scope(wrapper, false));
        // 转为注册的字段视图。
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /** 步骤一 -> 按列表同一范围定位 -> 步骤二 -> 读取已授权详情。 */
    @Override
    public PartnerAccountChangeVO queryDetail(Long id) {
        log.info("收款账户变更 - 查看详情, id: {}", id);
        return views(List.of(find(id, null)), true).get(0);
    }

    /** 指定一张变更单 -> 校验原文权及字段交集 -> 按范围只返回该单原文。 */
    @Override
    public PartnerAccountChangeVO queryPlaintext(Long id) {
        // 日志只记定位主键。
        log.info("收款账户变更 - 查看原文, id: {}", id);
        check(granted("partner:accountChange:plaintext") && fields.canView("partnerAccount", "bankAccount")
                && fields.canView(RESOURCE, "beforeBankAccount") && fields.canView(RESOURCE, "bankAccount"), "无原文查看权限");
        // 申请必须在当前用户有效范围且账户归属未变。
        var row = find(id, null);
        var view = new PartnerAccountChangeVO();
        view.setId(id);
        view.setVersion(row.getVersion());
        view.setBeforeBankAccount(row.getBeforeBankAccount());
        view.setBankAccount(row.getBankAccount());
        RequestUtil.verifyCurrentSession();
        return view;
    }

    /** 步骤一 -> 批量映射当前页 -> 步骤二 -> 隐去非管理员详情以外的人员主键。 */
    private List<PartnerAccountChangeVO> views(List<PartnerAccountChangeEntity> rows, boolean detail) {
        var result = BeanUtil.copyList(rows, PartnerAccountChangeVO.class);
        users.fillAuditNames(result, RESOURCE, detail);
        design.fill(RESOURCE, result);
        // 名称只从当前有权引用的主档取值，历史账户资料逐字段与来源权限求交。
        if (!rows.isEmpty() && fields.canView(RESOURCE, "archiveId")) {
            var names = archives.lambdaQuery().select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getName)
                    .in(PartnerArchiveEntity::getId, rows.stream().map(PartnerAccountChangeEntity::getArchiveId).distinct().toList())
                    .list().stream().collect(Collectors.toMap(PartnerArchiveEntity::getId, PartnerArchiveEntity::getName));
            result.forEach(row -> row.setArchiveName(names.get(row.getArchiveId())));
        }
        for (var row : result) {
            // 版本仅由新增输入和审批内部使用，不向无权用户暴露来源修改次数。
            row.setAccountVersion(null);
            if (!detail || !fields.canView("partnerAccount", "payee")) {
                row.setBeforePayee(null);
                row.setPayee(null);
            }
            if (!detail || !fields.canView("partnerAccount", "bankAccount")) {
                row.setBeforeBankAccount(null);
                row.setBankAccount(null);
            }
            // 列表与详情均不回传账号原文。
            row.setBeforeBankAccount(PartnerAccountService.masked(row.getBeforeBankAccount()));
            row.setBankAccount(PartnerAccountService.masked(row.getBankAccount()));
            if (!detail || !fields.canView("partnerAccount", "receivingBank")) {
                row.setBeforeReceivingBank(null);
                row.setReceivingBank(null);
            }
            if (!detail || !fields.canView("partnerAccount", "bankName")) {
                row.setBeforeBankName(null);
                row.setBankName(null);
            }
            if (!detail || !fields.canView("partnerAccount", "bankCode")) {
                row.setBeforeBankCode(null);
                row.setBankCode(null);
            }
            if (!detail || !fields.canView("partnerAccount", "bankNumber")) {
                row.setBeforeBankNumber(null);
                row.setBankNumber(null);
            }
            if (!detail || !fields.canView("partnerAccount", "status")) {
                row.setBeforeStatus(null);
                row.setStatus(null);
            }
            if (!detail || !fields.canView("partnerAccount", "accountType")) {
                row.setBeforeAccountType(null);
                row.setAccountType(null);
            }
            if (!detail || !fields.canView("partnerAccount", "swiftCode")) {
                row.setBeforeSwiftCode(null);
                row.setSwiftCode(null);
            }
            if (!detail || !fields.canView("partnerAccount", "taxpayerNumber")) {
                row.setBeforeTaxpayerNumber(null);
                row.setTaxpayerNumber(null);
            }
            if (!detail || !fields.canView("partnerAccount", "address")) {
                row.setBeforeAddress(null);
                row.setAddress(null);
            }
            if (!detail || !fields.canView("partnerAccount", "phone")) {
                row.setBeforePhone(null);
                row.setPhone(null);
            }
            if (!detail || !fields.canView("partnerAccount", "invoiceType")) {
                row.setBeforeInvoiceType(null);
                row.setInvoiceType(null);
            }
            if (!detail || !fields.canView("partnerAccount", "invoiceTaxRate")) {
                row.setBeforeInvoiceTaxRate(null);
                row.setInvoiceTaxRate(null);
            }
            if (!detail || !fields.canView("partnerAccount", "actualTaxRate")) {
                row.setBeforeActualTaxRate(null);
                row.setActualTaxRate(null);
            }
            // 影像限详情打开时生成临时地址，禁止返回文件私钥和上传人。
            if (detail && fields.canView(RESOURCE, "imageId")) {
                var image = image(row.getImageId(), false);
                var preview = new FileVO();
                preview.setId(image.getId());
                preview.setFileName(image.getFileName());
                preview.setFileType(image.getFileType());
                // 私有凭据由文件入口按当前授权重新签名。
                if (FileFolderTypeEnum.PARTNER_ARCHIVE.equalsValue(image.getFolderType())) preview.setFileKey(image.getFileKey());
                else preview.setFileUrl(image.getFileUrl());
                row.setImage(preview);
            }
        }
        return result;
    }

    /** 步骤一 -> 按可信主键查询 -> 步骤二 -> 写入持有行锁并对比期望版本。 */
    private PartnerAccountChangeEntity find(Long id, Integer version) {
        var query = Wrappers.lambdaQuery(PartnerAccountChangeEntity.class).eq(PartnerAccountChangeEntity::getId, id);
        // 先收敛原账户来源及单据范围，只有变更操作才锁定当前版本。
        var row = super.getOne(scope(query, version != null).last(version != null, "FOR UPDATE"));
        check(row != null, "记录不存在或不可访问");
        check(version == null || version.equals(row.getVersion()), "记录已变更，请刷新");
        return row;
    }

    /** 步骤一 -> 复核新增权限与版本 -> 步骤二 -> 同事务处理业务变更与动态字段，失败整单回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PARTNER_ACCOUNT_CHANGE_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增收款账户变更")
    public String create(PartnerAccountChangeAddDTO input) {
        log.info("收款账户变更 - 新建, userId: {}", RequestUtil.getRequestUserId());
        // 字段请求拦截器已核验新增权限，仅复制登记输入。
        var row = BeanUtil.copy(input, PartnerAccountChangeEntity.class);
        // 来源账户取锁后由服务端记录变更前值。
        row.setDepartmentId(RequestUtil.getRequestUser().getDepartmentId());
        check(row.getDepartmentId() != null, "请先设置建档部门");
        row.setApproved(false);
        var account = lockSource(row, false);
        // 原始申请版本不随账户生效版本的推进而改变。
        row.setSourceVersion(account.getVersion());
        row.setBeforeBankId(account.getBankId());
        // 户名未提交则保留原值，禁止从无权来源发起修改。
        row.setBeforePayee(account.getPayee());
        if (!fields.submitted(input, "payee")) row.setPayee(account.getPayee());
        else check(fields.canView("partnerAccount", "payee"), "无原账户户名查看权");
        // 账号未提交则保留原值，禁止从无权来源发起修改。
        row.setBeforeBankAccount(account.getBankAccount());
        if (!fields.submitted(input, "bankAccount")) row.setBankAccount(account.getBankAccount());
        else check(fields.canView("partnerAccount", "bankAccount"), "无原账户账号查看权");
        // 收款银行未提交则保留原值，禁止从无权来源发起修改。
        row.setBeforeReceivingBank(account.getReceivingBank());
        if (!fields.submitted(input, "receivingBank")) row.setReceivingBank(account.getReceivingBank());
        else check(fields.canView("partnerAccount", "receivingBank"), "无原账户收款银行查看权");
        // 开户行未提交则保留原值，禁止从无权来源发起修改。
        row.setBeforeBankName(account.getBankName());
        if (!fields.submitted(input, "bankName")) row.setBankName(account.getBankName());
        else check(fields.canView("partnerAccount", "bankName"), "无原账户开户行查看权");
        // 银行代码未提交则保留原值，禁止从无权来源发起修改。
        row.setBeforeBankCode(account.getBankCode());
        if (!fields.submitted(input, "bankCode")) row.setBankCode(account.getBankCode());
        else check(fields.canView("partnerAccount", "bankCode"), "无原账户银行代码查看权");
        // 开户行行号未提交则保留原值，禁止从无权来源发起修改。
        row.setBeforeBankNumber(account.getBankNumber());
        if (!fields.submitted(input, "bankNumber")) row.setBankNumber(account.getBankNumber());
        else check(fields.canView("partnerAccount", "bankNumber"), "无原账户开户行行号查看权");
        // 账户状态未提交则保留原值，禁止从无权来源发起修改。
        row.setBeforeStatus(account.getStatus());
        if (!fields.submitted(input, "status")) row.setStatus(account.getStatus());
        else check(fields.canView("partnerAccount", "status"), "无原账户账户状态查看权");
        // 账户性质未提交则保留原值，禁止从无权来源发起修改。
        row.setBeforeAccountType(account.getAccountType());
        if (!fields.submitted(input, "accountType")) row.setAccountType(account.getAccountType());
        else check(fields.canView("partnerAccount", "accountType"), "无原账户账户性质查看权");
        // 国际交易代码未提交则保留原值，禁止从无权来源发起修改。
        row.setBeforeSwiftCode(account.getSwiftCode());
        if (!fields.submitted(input, "swiftCode")) row.setSwiftCode(account.getSwiftCode());
        else check(fields.canView("partnerAccount", "swiftCode"), "无原账户国际交易代码查看权");
        // 纳税人识别号未提交则保留原值，禁止从无权来源发起修改。
        row.setBeforeTaxpayerNumber(account.getTaxpayerNumber());
        if (!fields.submitted(input, "taxpayerNumber")) row.setTaxpayerNumber(account.getTaxpayerNumber());
        else check(fields.canView("partnerAccount", "taxpayerNumber"), "无原账户纳税人识别号查看权");
        // 开票地址未提交则保留原值，禁止从无权来源发起修改。
        row.setBeforeAddress(account.getAddress());
        if (!fields.submitted(input, "address")) row.setAddress(account.getAddress());
        else check(fields.canView("partnerAccount", "address"), "无原账户开票地址查看权");
        // 开票电话未提交则保留原值，禁止从无权来源发起修改。
        row.setBeforePhone(account.getPhone());
        if (!fields.submitted(input, "phone")) row.setPhone(account.getPhone());
        else check(fields.canView("partnerAccount", "phone"), "无原账户开票电话查看权");
        // 票种未提交则保留原值，禁止从无权来源发起修改。
        row.setBeforeInvoiceType(account.getInvoiceType());
        if (!fields.submitted(input, "invoiceType")) row.setInvoiceType(account.getInvoiceType());
        else check(fields.canView("partnerAccount", "invoiceType"), "无原账户票种查看权");
        // 票面税率（%）未提交则保留原值，禁止从无权来源发起修改。
        row.setBeforeInvoiceTaxRate(account.getInvoiceTaxRate());
        if (!fields.submitted(input, "invoiceTaxRate")) row.setInvoiceTaxRate(account.getInvoiceTaxRate());
        else check(fields.canView("partnerAccount", "invoiceTaxRate"), "无原账户票面税率（%）查看权");
        // 实收税点（%）未提交则保留原值，禁止从无权来源发起修改。
        row.setBeforeActualTaxRate(account.getActualTaxRate());
        if (!fields.submitted(input, "actualTaxRate")) row.setActualTaxRate(account.getActualTaxRate());
        else check(fields.canView("partnerAccount", "actualTaxRate"), "无原账户实收税点（%）查看权");
        normalize(row);
        image(row.getImageId(), true);
        row.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.PARTNER_ACCOUNT_CHANGE));
        // 复核公司发布的必填字段。
        design.validateRequired(RESOURCE, row, null);
        // 约束冲突不披露另一条记录。
        RequestUtil.verifyCurrentSession();
        try {
            check(super.save(row), "保存失败");
        } catch (DuplicateKeyException conflict) {
            throw failure("同一账户已有待审申请或单号重复");
        }
        // 新增时即使无扩展值也执行强制规则。
        design.save(RESOURCE, row.getId(), input.getExtensions(), true);
        return row.getId().toString();
    }

    /** 步骤一 -> 复核修改权限与版本 -> 步骤二 -> 同事务处理业务变更与动态字段，失败整单回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PARTNER_ACCOUNT_CHANGE_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改收款账户变更")
    public void update(PartnerAccountChangeUpdateDTO input) {
        log.info("收款账户变更 - 编辑, id: {}", input.getId());
        var old = find(input.getId(), input.getVersion());
        // 只处理当前请求明确提交并有修改权的字段。
        var merged = fields.merge(BeanUtil.copy(old, PartnerAccountChangeUpdateDTO.class), input);
        var row = BeanUtil.copy(old, PartnerAccountChangeEntity.class);
        row.setPayee(merged.getPayee());
        row.setBankAccount(merged.getBankAccount());
        row.setReceivingBank(merged.getReceivingBank());
        row.setBankName(merged.getBankName());
        row.setBankCode(merged.getBankCode());
        row.setBankNumber(merged.getBankNumber());
        row.setStatus(merged.getStatus());
        row.setAccountType(merged.getAccountType());
        row.setSwiftCode(merged.getSwiftCode());
        row.setTaxpayerNumber(merged.getTaxpayerNumber());
        row.setAddress(merged.getAddress());
        row.setPhone(merged.getPhone());
        row.setInvoiceType(merged.getInvoiceType());
        row.setInvoiceTaxRate(merged.getInvoiceTaxRate());
        row.setActualTaxRate(merged.getActualTaxRate());
        row.setImageId(merged.getImageId());
        row.setRemark(merged.getRemark());
        check(!old.getApproved(), "已审核申请不可编辑");
        // 旧单缺乏扩展字段原值，禁止写入无法撤回的变更。
        check(old.getSourceVersion() != null || !changedExtra(row), "旧申请仅支持原户名和账号变更");
        if (old.getSourceVersion() != null) check(StringUtils.isNotBlank(row.getRemark()), "请填写变更原因");
        // 更新申请不能借变更单字段权猜测受限的来源资料。
        if (fields.submitted(input, "payee")) check(fields.canView("partnerAccount", "payee"), "无原账户户名查看权");
        if (fields.submitted(input, "bankAccount")) check(fields.canView("partnerAccount", "bankAccount"), "无原账户账号查看权");
        if (fields.submitted(input, "receivingBank")) check(fields.canView("partnerAccount", "receivingBank"), "无原账户收款银行查看权");
        if (fields.submitted(input, "bankName")) check(fields.canView("partnerAccount", "bankName"), "无原账户开户行查看权");
        if (fields.submitted(input, "bankCode")) check(fields.canView("partnerAccount", "bankCode"), "无原账户银行代码查看权");
        if (fields.submitted(input, "bankNumber")) check(fields.canView("partnerAccount", "bankNumber"), "无原账户开户行行号查看权");
        if (fields.submitted(input, "status")) check(fields.canView("partnerAccount", "status"), "无原账户账户状态查看权");
        if (fields.submitted(input, "accountType")) check(fields.canView("partnerAccount", "accountType"), "无原账户账户性质查看权");
        if (fields.submitted(input, "swiftCode")) check(fields.canView("partnerAccount", "swiftCode"), "无原账户国际交易代码查看权");
        if (fields.submitted(input, "taxpayerNumber")) check(fields.canView("partnerAccount", "taxpayerNumber"), "无原账户纳税人识别号查看权");
        if (fields.submitted(input, "address")) check(fields.canView("partnerAccount", "address"), "无原账户开票地址查看权");
        if (fields.submitted(input, "phone")) check(fields.canView("partnerAccount", "phone"), "无原账户开票电话查看权");
        if (fields.submitted(input, "invoiceType")) check(fields.canView("partnerAccount", "invoiceType"), "无原账户票种查看权");
        if (fields.submitted(input, "invoiceTaxRate")) check(fields.canView("partnerAccount", "invoiceTaxRate"), "无原账户票面税率（%）查看权");
        if (fields.submitted(input, "actualTaxRate")) check(fields.canView("partnerAccount", "actualTaxRate"), "无原账户实收税点（%）查看权");
        lockSource(old, false);
        normalize(row);
        image(row.getImageId(), !Objects.equals(old.getImageId(), row.getImageId()));
        design.validateRequired(RESOURCE, row, old);
        // 显式清空与未提交不同，动态字段独立变更也推进版本。
        var update = patch(old);
        update.set(!Objects.equals(old.getPayee(), row.getPayee()),
                PartnerAccountChangeEntity::getPayee, row.getPayee());
        update.set(!Objects.equals(old.getBankAccount(), row.getBankAccount()),
                PartnerAccountChangeEntity::getBankAccount, row.getBankAccount());
        update.set(!same(old.getReceivingBank(), row.getReceivingBank()), PartnerAccountChangeEntity::getReceivingBank, row.getReceivingBank());
        update.set(!same(old.getBankName(), row.getBankName()), PartnerAccountChangeEntity::getBankName, row.getBankName());
        update.set(!same(old.getBankCode(), row.getBankCode()), PartnerAccountChangeEntity::getBankCode, row.getBankCode());
        update.set(!same(old.getBankNumber(), row.getBankNumber()), PartnerAccountChangeEntity::getBankNumber, row.getBankNumber());
        update.set(!same(old.getStatus(), row.getStatus()), PartnerAccountChangeEntity::getStatus, row.getStatus());
        update.set(!same(old.getAccountType(), row.getAccountType()), PartnerAccountChangeEntity::getAccountType, row.getAccountType());
        update.set(!same(old.getSwiftCode(), row.getSwiftCode()), PartnerAccountChangeEntity::getSwiftCode, row.getSwiftCode());
        update.set(!same(old.getTaxpayerNumber(), row.getTaxpayerNumber()), PartnerAccountChangeEntity::getTaxpayerNumber, row.getTaxpayerNumber());
        update.set(!same(old.getAddress(), row.getAddress()), PartnerAccountChangeEntity::getAddress, row.getAddress());
        update.set(!same(old.getPhone(), row.getPhone()), PartnerAccountChangeEntity::getPhone, row.getPhone());
        update.set(!same(old.getInvoiceType(), row.getInvoiceType()), PartnerAccountChangeEntity::getInvoiceType, row.getInvoiceType());
        update.set(!same(old.getInvoiceTaxRate(), row.getInvoiceTaxRate()), PartnerAccountChangeEntity::getInvoiceTaxRate, row.getInvoiceTaxRate());
        update.set(!same(old.getActualTaxRate(), row.getActualTaxRate()), PartnerAccountChangeEntity::getActualTaxRate, row.getActualTaxRate());
        update.set(!Objects.equals(old.getImageId(), row.getImageId()),
                PartnerAccountChangeEntity::getImageId, row.getImageId());
        update.set(!Objects.equals(old.getRemark(), row.getRemark()),
                PartnerAccountChangeEntity::getRemark, row.getRemark());
        boolean dynamic = input.getExtensions() != null && design.save(RESOURCE, old.getId(), input.getExtensions(), false);
        if (dynamic || StringUtils.isNotBlank(update.getSqlSet())) persist(old, update);
    }

    /**
     * 执行流程：复核申请范围、版本与待审状态 -> 开放应用额外复核原档与账户来源 -> 逻辑删除申请。
     *
     * @param input 申请主键和期望版本
     * @throws BusinessException 已审批、越权、版本冲突或应用不可维护该来源时拒绝
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PARTNER_ACCOUNT_CHANGE_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除收款账户变更")
    public void delete(PartnerAccountChangeUpdateDTO.Action input) {
        // 只记录变更申请标识。
        log.info("收款账户变更 - 删除, id: {}", input.getId());
        // 已核对范围和版本的申请负责提供可信档案与账户标识。
        var old = find(input.getId(), input.getVersion());
        // 审批生效的申请须先由原流程撤审。
        check(!old.getApproved(), "已审核申请不可删除");
        // 本地新增的外部账户申请不能由应用经普通入口删除，源版本变化不妨碍清理失效草稿。
        if (PartnerArchiveService.isOpenRequest()) {
            // 删除不写回账户，仅在锁内确认来源。
            lockSource(old, true);
        }
        // 删除仍受原状态、申请版本及数据范围限制。
        persist(old, patch(old).set(PartnerAccountChangeEntity::getDeleted, true));
    }

    /** 步骤一 -> 限定本记录 -> 步骤二 -> 保留状态前置条件。 */
    private LambdaUpdateWrapper<PartnerAccountChangeEntity> patch(PartnerAccountChangeEntity old) {
        return Wrappers.lambdaUpdate(PartnerAccountChangeEntity.class).eq(PartnerAccountChangeEntity::getId, old.getId())
                .eq(PartnerAccountChangeEntity::getApproved, old.getApproved());
    }

    /** 步骤一 -> 复核会话与版本 -> 步骤二 -> 框架原子推进版本并回填更新人。 */
    private void persist(PartnerAccountChangeEntity old, LambdaUpdateWrapper<PartnerAccountChangeEntity> update) {
        var patch = new PartnerAccountChangeEntity();
        patch.setVersion(old.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            check(super.update(patch, scopes.update(update, DataScopeTypeEnum.PARTNER_ACCOUNT_CHANGE, PartnerAccountChangeEntity::getDepartmentId)), "记录已变更，请刷新");
        } catch (DuplicateKeyException conflict) {
            throw failure("账户已有其他待审申请，请先处理");
        }
    }

    /** 步骤一 -> 识别业务类型 -> 步骤二 -> 仅处理本表审计。 */
    @Override
    public boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.PARTNER_ACCOUNT_CHANGE_VALUE;
    }

    /** 步骤一 -> 按主键读取 -> 步骤二 -> 交给统一审计脱敏和差异处理。 */
    @Override
    public Object snapshot(Long targetDataId) {
        return super.getById(targetDataId);
    }

    /** 步骤一 -> 检查跨字段规则 -> 步骤二 -> 不满足时中止整单。 */
    private static void check(boolean ok, String message) {
        if (!ok) throw failure(message);
    }

    /** 步骤一 -> 仅记固定提示 -> 步骤二 -> 交由统一异常链返回。 */
    private static BusinessException failure(String message) {
        log.error("收款账户变更 - 拒绝操作, reason: {}", message);
        return new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }

    /** 步骤一 -> 检查往来方与收款账户查询 -> 步骤二 -> 原表查询和总数共用来源及建档范围。 */
    private LambdaQueryWrapper<PartnerAccountChangeEntity> scope(LambdaQueryWrapper<PartnerAccountChangeEntity> query, boolean write) {
        // 分页、详情、写入和只读引用采用同一原档及账户范围。
        restrictSources(query);
        // 写入仍限原业务范围，人员关联只叠加到只读查询。
        return write ? scopes.query(query, DataScopeTypeEnum.PARTNER_ACCOUNT_CHANGE, PartnerAccountChangeEntity::getDepartmentId)
                : scopes.read(query, DataScopeTypeEnum.PARTNER_ACCOUNT_CHANGE, PartnerAccountChangeEntity::getDepartmentId);
    }

    /**
     * 执行流程：分别校验两类原档及账户读权 -> 按最后一次来源授权复核先前身份 -> 校验申请与当前有效账户归属一致。
     * @param query 申请查询条件，未获任何身份授权时直接拒绝
     * @throws BusinessException 两种身份均不能读取或依赖的开放路由未授权
     */
    private void restrictSources(LambdaQueryWrapper<PartnerAccountChangeEntity> query) {
        // 先识别可用的供应商身份，供加工厂路由生效后再次求交。
        boolean supplierCandidate = readable(true);
        // 加工厂与供应商分别要求本身份的账户查询权。
        boolean factory = readable(false);
        // 最后一条加工厂路由也能限制供应商名称，不能沿用较宽的中间授权。
        boolean supplier = supplierCandidate && (RequestUtil.getOpenAccount() == null
                || archives.canReference(PartnerArchiveEnum.SUPPLIER));
        // 无可用身份则整体拒绝，否则按当前有效身份收窄申请。
        check(supplier || factory, "无往来单位或账户查询权限");
        if (supplier != factory) query.eq(PartnerAccountChangeEntity::getSupplier, supplier);
        // 当前身份必须与创建时一致。应用请求同时验证源路由。
        query.exists("SELECT 1 FROM partner_archive a JOIN partner_account b ON b.archive_id = a.id AND b.deleted = 0 "
                + "WHERE a.deleted = 0 AND a.id = partner_account_change.archive_id AND b.id = partner_account_change.account_id "
                + "AND a.archive_type = IF(partner_account_change.supplier = 1, 1, 2)");
    }

    /**
     * 执行流程：核对档案和账户读权 -> 依次核验档案和账户路由 -> 再查档案必要字段。
     * @param supplier 是否核验供应商，否时核验加工厂
     * @return 当前身份仍可读取该类档案及账户时为真
     * @throws BusinessException 业务可见但来源路由未授权
     */
    private boolean readable(boolean supplier) {
        // 业务身份决定主档字段与账号权限，不按档案名称推断。
        var type = supplier ? PartnerArchiveEnum.SUPPLIER : PartnerArchiveEnum.FACTORY;
        // 只使用固定的授权路径段。
        var partner = supplier ? "supplier" : "factory";
        // 不具备本身份基本条件时不请求其关联路由。
        if (!archives.canReference(type) || !granted("partner:" + partner + ":accountQuery")) return false;
        // 同一身份的主档和账户接口均须授权。
        RequestUtil.requireOpenRoute("GET /openapi/partner/" + partner + "/page");
        RequestUtil.requireOpenRoute("GET /openapi/partner/" + partner + "/{id}/accounts");
        // 单条申请也复用此判断，账户白名单收窄后不能借主档初始授权放行。
        return RequestUtil.getOpenAccount() == null || archives.canReference(type);
    }

    /** 步骤一 -> 取有效执行人 -> 步骤二 -> 根据本次权限集合判断。 */
    private static boolean granted(String permission) {
        var user = RequestUtil.getRequestUser();
        var grants = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag())
                || grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(permission));
    }

    /**
     * 执行流程：核对账户查看权 -> 按档案身份锁主档、扩展和账户 -> 复核应用来源。
     * 删除仅保护来源归属，其余动作还要求有效档案及一致的账户版本。
     *
     * @param row 经输入权限过滤或从授权范围读取的申请
     * @param deleting 是否仅清理申请，不读取或写回账户业务资料
     * @return 归属、状态和版本满足当前动作要求的锁定账户
     * @throws BusinessException 缺少来源权限、主档或账户失效、版本冲突时拒绝
     */
    private PartnerAccountEntity lockSource(PartnerAccountChangeEntity row, boolean deleting) {
        // 删除已在申请范围内核对来源查询权，不要求读取原户名和账号。
        if (!deleting) {
            // 申请和财务复核必须具有本身份原档、账户和敏感字段查看权。
            check(readable(row.getSupplier()) && fields.canView("partnerAccount", "bankAccount")
                    && fields.canView("partnerAccount", "payee"), "无原收款账户查看权限");
        }
        // 账户维护沿用身份和启用要求，不按新建采购单的引用资格判断。
        var type = row.getSupplier() ? PartnerArchiveEnum.SUPPLIER : PartnerArchiveEnum.FACTORY;
        // 使用服务端锁定的主档判定来源，不能由客户端声明。
        var archive = archives.lock(type, row.getArchiveId(), null);
        // 与账户保存保持一致的主档、扩展、账户行顺序。
        archives.lockExtensionVersion(type, row.getArchiveId(), null);
        // 普通开放入口不能修改外部来源档案的收款资料。
        check(!PartnerArchiveService.blocksOpenWrite(archive), "开放应用不能通过此入口维护外部档案的收款账户");
        // 停用档案不接受申请和审批，仍允许删除未生效的草稿。
        check(deleting || Objects.equals(archive.getStatus(), PartnerArchiveEnum.STATUS_ENABLED), "往来单位已停用，请先启用");
        // 双键锁定限制跨档案和逻辑删除的行。
        var current = accountDao.lockRows(row.getArchiveId(), List.of(row.getAccountId()));
        // 主档来源和账户来源独立，子行另核其同步标志与来源键。
        check(current.size() == 1, "账户不存在或不属于当前档案");
        // 保留锁定的当前行作为后续申请变更前值的依据。
        var account = current.getFirst();
        // 同普通账户维护使用相同的跨应用限制。
        check(!PartnerAccountService.blocksOpenWrite(account), "开放应用不能通过此入口维护外部收款账户");
        // 应用只能清理自身有权处理的草稿，其他动作不得覆盖并发编辑。
        check(deleting || Objects.equals(row.getAccountVersion(), account.getVersion()), "收款账户已变更，不能覆盖");
        return account;
    }

    /** 先按方向核对原值 -> 新申请额外校验全部银行、开票及状态字段，旧申请不改动扩展项。 */
    static boolean matchesSource(PartnerAccountChangeEntity row, PartnerAccountEntity current, boolean approve) {
        // 任一值不匹配则整单拒绝，不覆盖并发修改。
        return same(approve ? row.getBeforePayee() : row.getPayee(), current.getPayee())
                && same(approve ? row.getBeforeBankAccount() : row.getBankAccount(), current.getBankAccount())
                && (row.getSourceVersion() == null || (same(approve ? row.getBeforeReceivingBank() : row.getReceivingBank(), current.getReceivingBank())
                && same(approve ? row.getBeforeBankName() : row.getBankName(), current.getBankName())
                && same(approve ? row.getBeforeBankCode() : row.getBankCode(), current.getBankCode())
                && same(approve ? row.getBeforeBankNumber() : row.getBankNumber(), current.getBankNumber())
                && same(approve ? row.getBeforeStatus() : row.getStatus(), current.getStatus())
                && same(approve ? row.getBeforeAccountType() : row.getAccountType(), current.getAccountType())
                && same(approve ? row.getBeforeSwiftCode() : row.getSwiftCode(), current.getSwiftCode())
                && same(approve ? row.getBeforeTaxpayerNumber() : row.getTaxpayerNumber(), current.getTaxpayerNumber())
                && same(approve ? row.getBeforeAddress() : row.getAddress(), current.getAddress())
                && same(approve ? row.getBeforePhone() : row.getPhone(), current.getPhone())
                && same(approve ? row.getBeforeInvoiceType() : row.getInvoiceType(), current.getInvoiceType())
                && same(approve ? row.getBeforeInvoiceTaxRate() : row.getInvoiceTaxRate(), current.getInvoiceTaxRate())
                && same(approve ? row.getBeforeActualTaxRate() : row.getActualTaxRate(), current.getActualTaxRate())));
    }

    /** 对比银行资料 -> 对比票税及状态；无实质差异不建立申请。 */
    private static boolean changedExtra(PartnerAccountChangeEntity row) {
        // 空值、零和未登记的含义不同。
        return !same(row.getBeforeReceivingBank(), row.getReceivingBank())
                || !same(row.getBeforeBankName(), row.getBankName())
                || !same(row.getBeforeBankCode(), row.getBankCode())
                || !same(row.getBeforeBankNumber(), row.getBankNumber())
                || !same(row.getBeforeStatus(), row.getStatus())
                || !same(row.getBeforeAccountType(), row.getAccountType())
                || !same(row.getBeforeSwiftCode(), row.getSwiftCode())
                || !same(row.getBeforeTaxpayerNumber(), row.getTaxpayerNumber())
                || !same(row.getBeforeAddress(), row.getAddress())
                || !same(row.getBeforePhone(), row.getPhone())
                || !same(row.getBeforeInvoiceType(), row.getInvoiceType())
                || !same(row.getBeforeInvoiceTaxRate(), row.getInvoiceTaxRate())
                || !same(row.getBeforeActualTaxRate(), row.getActualTaxRate());
    }

    /** 税率按数值比较 -> 其余字段按原内容精确比较。 */
    private static boolean same(Object first, Object second) {
        // 数据库定点数可能补尾零，避免撤审误拒。
        return first instanceof BigDecimal left && second instanceof BigDecimal right
                ? left.compareTo(right) == 0 : Objects.equals(first, second);
    }

    /** 归一账号与文字 -> 校验受控取值 -> 拒绝无差异和遮罩值。 */
    static void normalize(PartnerAccountChangeEntity row) {
        // 银行账号保留前导零，拒绝提交脱敏文本。
        if (!same(row.getBeforePayee(), row.getPayee())) row.setPayee(StringUtils.stripToNull(row.getPayee()));
        if (!same(row.getBeforeBankAccount(), row.getBankAccount())) row.setBankAccount(StringUtils.defaultString(row.getBankAccount()).replaceAll("[\\s-]", ""));
        check(!row.getBankAccount().isBlank() && !row.getBankAccount().contains("*") && row.getPayee() != null, "户名或账号无效");
        // 与账户服务保持一致的空值处理。
        if (!same(row.getBeforeReceivingBank(), row.getReceivingBank())) row.setReceivingBank(StringUtils.stripToNull(row.getReceivingBank()));
        if (!same(row.getBeforeBankName(), row.getBankName())) row.setBankName(StringUtils.stripToNull(row.getBankName()));
        if (!same(row.getBeforeBankCode(), row.getBankCode())) row.setBankCode(StringUtils.stripToNull(row.getBankCode()));
        if (!same(row.getBeforeBankNumber(), row.getBankNumber())) row.setBankNumber(StringUtils.stripToNull(row.getBankNumber()));
        if (!same(row.getBeforeSwiftCode(), row.getSwiftCode())) row.setSwiftCode(StringUtils.stripToNull(row.getSwiftCode()));
        if (!same(row.getBeforeTaxpayerNumber(), row.getTaxpayerNumber())) row.setTaxpayerNumber(StringUtils.stripToNull(row.getTaxpayerNumber()));
        if (!same(row.getBeforeAddress(), row.getAddress())) row.setAddress(StringUtils.stripToNull(row.getAddress()));
        if (!same(row.getBeforePhone(), row.getPhone())) row.setPhone(StringUtils.stripToNull(row.getPhone()));
        if (!same(row.getBeforeInvoiceType(), row.getInvoiceType())) row.setInvoiceType(StringUtils.stripToNull(row.getInvoiceType()));
        if (row.getSourceVersion() != null) {
            // 银行名称、状态和账户性质不可显式清空。
            check(row.getBankName() != null && PartnerAccountEnum.isValidStatus(row.getStatus())
                    && PartnerAccountEnum.fromValue(row.getAccountType()) != null, "请核对开户行、状态及账户性质");
            check(PartnerAccountEnum.Invoice.accepts(row.getInvoiceType()), "请核对票种");
        }
        check(!same(row.getBeforePayee(), row.getPayee()) || !same(row.getBeforeBankAccount(), row.getBankAccount())
                || changedExtra(row), "收款资料未改变");
    }

    /** 仅审核实际差异 -> 核对原值和新值查看权 -> 检查对应账户写权。 */
    private void requireReview(String key, String before) {
        // 原字段不可见时不允许盲审。
        check(fields.canView(RESOURCE, key) && fields.canView(RESOURCE, before), "请先取得变更前后资料查看权");
        fields.requireEdit("partnerAccount", key);
    }

    /** 有效申请反查文件 -> 复核申请归属、影像字段权限和档案来源。 */
    @Override
    public boolean checkEvidence(Long fileId) {
        // 非本模块文件交还档案原有校验链，不按上传人猜测业务归属。
        if (!super.lambdaQuery().eq(PartnerAccountChangeEntity::getImageId, fileId).exists()) return false;
        check(granted("partner:accountChange:query") && fields.canView(RESOURCE, "imageId"), "无权查看变更凭据");
        // 明确对变更单数据范围求交，签名与预览复用该校验。
        var query = Wrappers.lambdaQuery(PartnerAccountChangeEntity.class).eq(PartnerAccountChangeEntity::getImageId, fileId);
        check(super.count(scope(query, false)) > 0, "无权查看变更凭据");
        return true;
    }

    /** 步骤一 -> 验证上传人或文件管理权限 -> 步骤二 -> 限定真实文件管理图片。 */
    private FileVO image(Long id, boolean addition) {
        var list = files.getFileListByIds(List.of(id));
        check(list.size() == 1, "凭据不存在");
        var file = list.get(0);
        // 仅历史影像兼容旧目录。新增、换图必须是本人上传的未绑定档案私有文件。
        if (addition) {
            check(granted("support:file:upload"), "无权引用该凭据");
            archives.verifyBinding(id, null, PartnerArchiveService.FIELD_IMAGE_FILE_ID_1);
        }
        check((FileFolderTypeEnum.PARTNER_ARCHIVE.equalsValue(file.getFolderType())
                || !addition && FileFolderTypeEnum.COMMON.equalsValue(file.getFolderType()))
                && StringUtils.equalsAnyIgnoreCase(file.getFileType(), "png", "jpg", "jpeg", "webp"), "请上传 JPG、PNG 或 WebP 私有凭据");
        return file;
    }

    /** 步骤一 -> 复核审核权限与版本 -> 步骤二 -> 同事务处理业务变更与动态字段，失败整单回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PARTNER_ACCOUNT_CHANGE_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "审核收款账户变更")
    public void approve(PartnerAccountChangeUpdateDTO.Action input) {
        transition(input, true);
    }

    /** 步骤一 -> 复核撤审权限与版本 -> 步骤二 -> 同事务处理业务变更与动态字段，失败整单回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PARTNER_ACCOUNT_CHANGE_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "撤审收款账户变更")
    public void revoke(PartnerAccountChangeUpdateDTO.Action input) {
        transition(input, false);
    }

    /** 步骤一 -> 复核原单状态、账户写权及版本 -> 步骤二 -> 调用原账户服务并核对实际变更 -> 步骤三 -> 推进申请状态。 */
    private void transition(PartnerAccountChangeUpdateDTO.Action input, boolean approve) {
        log.info("收款账户变更 - 切换审核状态, id: {}", input.getId());
        var old = find(input.getId(), input.getVersion());
        check(old.getApproved() != approve, "审核状态已变更");
        // 复核人与申请人、最后修改人分离，防止自办自审。
        if (approve) {
            var reviewer = RequestUtil.getRequestUserId();
            check(reviewer != null && !reviewer.equals(old.getCreateBy()) && !reviewer.equals(old.getUpdateBy()), "请由另一位财务人员复核");
        }
        // 只在可查看变更前后及原始凭据时执行。
        check(List.of("archiveId", "accountId", "approved", "imageId", "beforePayee", "beforeBankAccount", "payee", "bankAccount")
                .stream().allMatch(key -> fields.canView(RESOURCE, key)), "请先取得原单、变更前后及凭据查看权");
        var partner = old.getSupplier() ? "supplier" : "factory";
        check(granted("partner:" + partner + ":accountUpdate"), "无原收款账户修改权");
        RequestUtil.requireOpenRoute("PUT /openapi/partner/" + partner + "/accounts");
        // 审核要求影像有效，撤审即使影像失效也允许按版本恢复。
        if (approve) image(old.getImageId(), false);
        var current = lockSource(old, false);
        check(matchesSource(old, current, approve), "账户变更前后值与当前记录不符");
        var type = old.getSupplier() ? PartnerArchiveEnum.SUPPLIER : PartnerArchiveEnum.FACTORY;
        var change = new PartnerAccountUpdateDTO();
        change.setArchiveId(old.getArchiveId());
        change.setVersion(archives.lock(type, old.getArchiveId(), null).getVersion());
        change.setExtensionVersion(archives.lockExtensionVersion(type, old.getArchiveId(), null));
        // 只修改申请实际变化的字段，撤审使用原单服务器记录值。
        var target = new PartnerAccountUpdateDTO.Row();
        target.setId(current.getId());
        target.setVersion(current.getVersion());
        // 只有户名发生变化时才检查写权并提交差异。
        if (!same(old.getBeforePayee(), old.getPayee())) {
            requireReview("payee", "beforePayee");
            target.setPayee(approve ? old.getPayee() : old.getBeforePayee());
        }
        // 只有账号发生变化时才检查写权并提交差异。
        if (!same(old.getBeforeBankAccount(), old.getBankAccount())) {
            requireReview("bankAccount", "beforeBankAccount");
            target.setBankAccount(approve ? old.getBankAccount() : old.getBeforeBankAccount());
        }
        // 只有收款银行发生变化时才检查写权并提交差异。
        if (!same(old.getBeforeReceivingBank(), old.getReceivingBank())) {
            requireReview("receivingBank", "beforeReceivingBank");
            target.setReceivingBank(approve ? old.getReceivingBank() : old.getBeforeReceivingBank());
        }
        // 只有开户行发生变化时才检查写权并提交差异。
        if (!same(old.getBeforeBankName(), old.getBankName())) {
            requireReview("bankName", "beforeBankName");
            target.setBankName(approve ? old.getBankName() : old.getBeforeBankName());
        }
        // 只有银行代码发生变化时才检查写权并提交差异。
        if (!same(old.getBeforeBankCode(), old.getBankCode())) {
            requireReview("bankCode", "beforeBankCode");
            target.setBankCode(approve ? old.getBankCode() : old.getBeforeBankCode());
        }
        // 只有开户行行号发生变化时才检查写权并提交差异。
        if (!same(old.getBeforeBankNumber(), old.getBankNumber())) {
            requireReview("bankNumber", "beforeBankNumber");
            target.setBankNumber(approve ? old.getBankNumber() : old.getBeforeBankNumber());
        }
        // 只有账户状态发生变化时才检查写权并提交差异。
        if (!same(old.getBeforeStatus(), old.getStatus())) {
            requireReview("status", "beforeStatus");
            target.setStatus(approve ? old.getStatus() : old.getBeforeStatus());
        }
        // 只有账户性质发生变化时才检查写权并提交差异。
        if (!same(old.getBeforeAccountType(), old.getAccountType())) {
            requireReview("accountType", "beforeAccountType");
            target.setAccountType(approve ? old.getAccountType() : old.getBeforeAccountType());
        }
        // 只有国际交易代码发生变化时才检查写权并提交差异。
        if (!same(old.getBeforeSwiftCode(), old.getSwiftCode())) {
            requireReview("swiftCode", "beforeSwiftCode");
            target.setSwiftCode(approve ? old.getSwiftCode() : old.getBeforeSwiftCode());
        }
        // 只有纳税人识别号发生变化时才检查写权并提交差异。
        if (!same(old.getBeforeTaxpayerNumber(), old.getTaxpayerNumber())) {
            requireReview("taxpayerNumber", "beforeTaxpayerNumber");
            target.setTaxpayerNumber(approve ? old.getTaxpayerNumber() : old.getBeforeTaxpayerNumber());
        }
        // 只有开票地址发生变化时才检查写权并提交差异。
        if (!same(old.getBeforeAddress(), old.getAddress())) {
            requireReview("address", "beforeAddress");
            target.setAddress(approve ? old.getAddress() : old.getBeforeAddress());
        }
        // 只有开票电话发生变化时才检查写权并提交差异。
        if (!same(old.getBeforePhone(), old.getPhone())) {
            requireReview("phone", "beforePhone");
            target.setPhone(approve ? old.getPhone() : old.getBeforePhone());
        }
        // 只有票种发生变化时才检查写权并提交差异。
        if (!same(old.getBeforeInvoiceType(), old.getInvoiceType())) {
            requireReview("invoiceType", "beforeInvoiceType");
            target.setInvoiceType(approve ? old.getInvoiceType() : old.getBeforeInvoiceType());
        }
        // 只有票面税率（%）发生变化时才检查写权并提交差异。
        if (!same(old.getBeforeInvoiceTaxRate(), old.getInvoiceTaxRate())) {
            requireReview("invoiceTaxRate", "beforeInvoiceTaxRate");
            target.setInvoiceTaxRate(approve ? old.getInvoiceTaxRate() : old.getBeforeInvoiceTaxRate());
        }
        // 只有实收税点（%）发生变化时才检查写权并提交差异。
        if (!same(old.getBeforeActualTaxRate(), old.getActualTaxRate())) {
            requireReview("actualTaxRate", "beforeActualTaxRate");
            target.setActualTaxRate(approve ? old.getActualTaxRate() : old.getBeforeActualTaxRate());
        }
        change.setRows(List.of(target));
        // 财务审核走专用服务入口，撤审恢复原目录关联。
        accounts.applyReview(type, change, approve ? null : old.getBeforeBankId());
        // 全量复核落库结果与申请两侧对应，失败时回滚。
        var saved = accountDao.lockRows(old.getArchiveId(), List.of(current.getId())).getFirst();
        check(saved.getVersion() == current.getVersion() + 1 && matchesSource(old, saved, !approve), "收款账户更新不完整");
        // 状态与账户同事务，版本或唯一键冲突整单回滚。
        persist(old, patch(old).set(PartnerAccountChangeEntity::getApproved, approve)
                .set(PartnerAccountChangeEntity::getAccountVersion, saved.getVersion())
                .set(PartnerAccountChangeEntity::getApprovedTime, approve ? DateUtil.now() : null)
                .set(PartnerAccountChangeEntity::getApprovedName, approve ? RequestUtil.getRequestUser().getUserName() : null));
    }

    /** 步骤一 -> 按原单范围和字段校验 -> 步骤二 -> 限定审计类型与已验证主键读取操作摘要。 */
    @Override
    public List<PartnerAccountChangeVO.History> queryHistory(Long id) {
        log.info("收款账户变更 - 变更记录, id: {}", id);
        var row = find(id, null);
        check(fields.canView(RESOURCE, "approved") && fields.canView(RESOURCE, "approvedTime"), "请先取得审核状态和时间查看权");
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.PARTNER_ACCOUNT_CHANGE_VALUE);
        query.setTargetDataId(row.getId());
        // 屏蔽快照、变更前后值及请求上下文。
        return logs.queryByTarget(new Page<>(1, 100, false), query).stream()
                .map(entry -> new PartnerAccountChangeVO.History(entry.getOccurTime(), entry.getOperation())).toList();
    }
}

package com.diluxue.diplus.boot.module.business.partner.accountchange.service.impl;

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
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.List;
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
        implements PartnerAccountChangeService, DataChangeLogSnapshotProvider {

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

    /** 步骤一 -> 排除自由排序 -> 步骤二 -> 同一权限条件下计算总数和当前页。 */
    @Override
    public PageResult<PartnerAccountChangeVO> queryPage(PartnerAccountChangeQueryDTO query) {
        // 分页参数和动态字段在数据库查询前完成校验。
        log.info("收款账户变更 - 分页查询, pageNum: {}", query.getPageNum());
        check(query.getPageNum() > 0 && query.getPageSize() > 0, "请检查分页参数");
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
            // 影像限详情打开时生成临时地址，禁止返回文件私钥和上传人。
            if (detail && fields.canView(RESOURCE, "imageId")) {
                var image = image(row.getImageId(), false);
                var preview = new FileVO();
                preview.setId(image.getId());
                preview.setFileName(image.getFileName());
                preview.setFileType(image.getFileType());
                preview.setFileUrl(image.getFileUrl());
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
        var account = source(row);
        row.setBeforePayee(account.getPayee());
        row.setBeforeBankAccount(account.getBankAccount());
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
        row.setImageId(merged.getImageId());
        row.setRemark(merged.getRemark());
        check(!old.getApproved(), "已审核申请不可编辑");
        source(old);
        normalize(row);
        image(row.getImageId(), !Objects.equals(old.getImageId(), row.getImageId()));
        design.validateRequired(RESOURCE, row, old);
        // 显式清空与未提交不同，动态字段独立变更也推进版本。
        var update = patch(old);
        update.set(!Objects.equals(old.getPayee(), row.getPayee()),
                PartnerAccountChangeEntity::getPayee, row.getPayee());
        update.set(!Objects.equals(old.getBankAccount(), row.getBankAccount()),
                PartnerAccountChangeEntity::getBankAccount, row.getBankAccount());
        update.set(!Objects.equals(old.getImageId(), row.getImageId()),
                PartnerAccountChangeEntity::getImageId, row.getImageId());
        update.set(!Objects.equals(old.getRemark(), row.getRemark()),
                PartnerAccountChangeEntity::getRemark, row.getRemark());
        boolean dynamic = input.getExtensions() != null && design.save(RESOURCE, old.getId(), input.getExtensions(), false);
        if (dynamic || StringUtils.isNotBlank(update.getSqlSet())) persist(old, update);
    }

    /** 步骤一 -> 复核删除权限与版本 -> 步骤二 -> 同事务处理业务变更与动态字段，失败整单回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PARTNER_ACCOUNT_CHANGE_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除收款账户变更")
    public void delete(PartnerAccountChangeUpdateDTO.Action input) {
        log.info("收款账户变更 - 删除, id: {}", input.getId());
        var old = find(input.getId(), input.getVersion());
        check(!old.getApproved(), "已审核申请不可删除");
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
        // 分身份收敛，不因一类的查询权限放开另一类。
        boolean supplier = readable(true);
        boolean factory = readable(false);
        check(supplier || factory, "无往来单位或账户查询权限");
        if (supplier != factory) query.eq(PartnerAccountChangeEntity::getSupplier, supplier);
        // 当前身份必须与创建时一致。应用请求同时验证源路由。
        query.exists("SELECT 1 FROM partner_archive a JOIN partner_account b ON b.archive_id = a.id AND b.deleted = 0 "
                + "WHERE a.deleted = 0 AND a.id = partner_account_change.archive_id AND b.id = partner_account_change.account_id "
                + "AND a.archive_type = IF(partner_account_change.supplier = 1, 1, 2)");
        return write ? scopes.query(query, DataScopeTypeEnum.PARTNER_ACCOUNT_CHANGE, PartnerAccountChangeEntity::getDepartmentId)
                : scopes.read(query, DataScopeTypeEnum.PARTNER_ACCOUNT_CHANGE, PartnerAccountChangeEntity::getDepartmentId);
    }

    /** 步骤一 -> 核对查询与名称权限 -> 步骤二 -> 按已授权身份校验开放来源。 */
    private boolean readable(boolean supplier) {
        var type = supplier ? PartnerArchiveEnum.SUPPLIER : PartnerArchiveEnum.FACTORY;
        var partner = supplier ? "supplier" : "factory";
        if (!archives.canReference(type) || !granted("partner:" + partner + ":accountQuery")) return false;
        RequestUtil.requireOpenRoute("GET /openapi/partner/" + partner + "/page");
        RequestUtil.requireOpenRoute("GET /openapi/partner/" + partner + "/{id}/accounts");
        return true;
    }

    /** 步骤一 -> 取有效执行人 -> 步骤二 -> 根据本次权限集合判断。 */
    private static boolean granted(String permission) {
        var user = RequestUtil.getRequestUser();
        var grants = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag())
                || grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(permission));
    }

    /** 步骤一 -> 锁定有效往来方及身份扩展 -> 步骤二 -> 校验账户归属、外部来源及提交版本。 */
    private PartnerAccountEntity source(PartnerAccountChangeEntity row) {
        check(readable(row.getSupplier()) && fields.canView("partnerAccount", "bankAccount")
                && fields.canView("partnerAccount", "payee"), "无原收款账户查看权限");
        var type = row.getSupplier() ? PartnerArchiveEnum.SUPPLIER : PartnerArchiveEnum.FACTORY;
        archives.referenceName(type, row.getArchiveId());
        var current = accountDao.lockRows(row.getArchiveId(), List.of(row.getAccountId()));
        check(current.size() == 1 && Objects.equals(current.get(0).getExternalSync(), 0), "账户不存在或为外部同步");
        var account = current.get(0);
        check(Objects.equals(row.getAccountVersion(), account.getVersion()), "收款账户已变更，不能覆盖");
        return account;
    }

    /** 步骤一 -> 依据动作选定期望值 -> 步骤二 -> 同时验证户名与账号，拒绝未经版本推进的外部变更。 */
    static boolean matchesSource(PartnerAccountChangeEntity row, PartnerAccountEntity current, boolean approve) {
        return Objects.equals(approve ? row.getBeforePayee() : row.getPayee(), current.getPayee())
                && Objects.equals(approve ? row.getBeforeBankAccount() : row.getBankAccount(), current.getBankAccount());
    }

    /** 步骤一 -> 按原服务规则归一账号 -> 步骤二 -> 无实质变更拒绝申请。 */
    static void normalize(PartnerAccountChangeEntity row) {
        row.setPayee(row.getPayee().strip());
        row.setBankAccount(row.getBankAccount().replaceAll("[\\s-]", ""));
        check(!row.getBankAccount().isBlank() && !row.getPayee().isBlank(), "户名和账号不能为空");
        check(!row.getBeforePayee().equals(row.getPayee()) || !row.getBeforeBankAccount().equals(row.getBankAccount()),
                "户名和账号均未改变");
    }

    /** 步骤一 -> 验证上传人或文件管理权限 -> 步骤二 -> 限定真实文件管理图片。 */
    private FileVO image(Long id, boolean addition) {
        var list = files.getFileListByIds(List.of(id));
        check(list.size() == 1, "凭据不存在");
        var file = list.get(0);
        if (addition) check(granted("support:file:upload") && (granted("support:file:query")
                || Objects.equals(file.getCreateBy(), RequestUtil.getRequestUserId())), "无权引用该凭据");
        check(FileFolderTypeEnum.COMMON.equalsValue(file.getFolderType())
                && StringUtils.equalsAnyIgnoreCase(file.getFileType(), "png", "jpg", "jpeg", "webp"), "仅支持 JPG、PNG 或 WebP 凭据");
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
        // 只在可查看变更前后及原始凭据时执行。
        check(List.of("archiveId", "accountId", "approved", "imageId", "beforePayee", "beforeBankAccount", "payee", "bankAccount")
                .stream().allMatch(key -> fields.canView(RESOURCE, key)), "请先取得原单、变更前后及凭据查看权");
        var partner = old.getSupplier() ? "supplier" : "factory";
        check(granted("partner:" + partner + ":accountUpdate"), "无原收款账户修改权");
        RequestUtil.requireOpenRoute("PUT /openapi/partner/" + partner + "/accounts");
        // 审核要求影像有效，撤审即使影像失效也允许按版本恢复。
        if (approve) image(old.getImageId(), false);
        var current = source(old);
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
        String payee = approve ? old.getPayee() : old.getBeforePayee();
        String bankAccount = approve ? old.getBankAccount() : old.getBeforeBankAccount();
        if (!Objects.equals(current.getPayee(), payee)) {
            fields.requireEdit("partnerAccount", "payee");
            target.setPayee(payee);
        }
        if (!Objects.equals(current.getBankAccount(), bankAccount)) {
            fields.requireEdit("partnerAccount", "bankAccount");
            target.setBankAccount(bankAccount);
        }
        change.setRows(List.of(target));
        // 原服务执行明细差异更新与父档审计，禁止独写账户表。
        accounts.update(type, change);
        var saved = accountDao.lockRows(old.getArchiveId(), List.of(current.getId())).get(0);
        check(saved.getVersion() == current.getVersion() + 1 && payee.equals(saved.getPayee())
                && bankAccount.equals(saved.getBankAccount()), "收款账户更新不完整");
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

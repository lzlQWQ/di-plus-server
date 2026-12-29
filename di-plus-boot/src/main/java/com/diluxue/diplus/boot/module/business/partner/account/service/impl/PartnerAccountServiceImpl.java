package com.diluxue.diplus.boot.module.business.partner.account.service.impl;

import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.boot.module.business.partner.account.constant.PartnerAccountEnum;
import com.diluxue.diplus.boot.module.business.partner.account.dao.PartnerAccountDao;
import com.diluxue.diplus.boot.module.business.partner.account.domain.dto.PartnerAccountAddDTO;
import com.diluxue.diplus.boot.module.business.partner.account.domain.dto.PartnerAccountUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.account.domain.entity.PartnerAccountEntity;
import com.diluxue.diplus.boot.module.business.partner.account.domain.vo.PartnerAccountVO;
import com.diluxue.diplus.boot.module.business.partner.account.service.PartnerAccountService;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.entity.PartnerBankEntity;
import com.diluxue.diplus.boot.module.business.partner.bank.service.PartnerBankService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * 往来单位收款账户业务服务实现。
 *
 * <p>严格按控制器传入的可信身份隔离加工厂与供应商收款账户，所有批量写操作先锁定父档、
 * 账户行与所选银行目录行并完成整批预检，任一行校验失败整批回滚；已有变更记录的账户不允许删除。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PartnerAccountServiceImpl extends ServiceImpl<PartnerAccountDao, PartnerAccountEntity>
        implements PartnerAccountService {

    /** 账号归一化正则：匹配所有空白字符与连字符。 */
    private static final Pattern ACCOUNT_STRIP_PATTERN = Pattern.compile("[\\s-]+");

    /** 初始乐观锁版本号。 */
    private static final int INITIAL_VERSION = 0;

    /** 单条数据库更新语句期望影响的行数。 */
    private static final int EXPECTED_AFFECTED_ROWS = 1;

    /** 收款方名称最大允许字符长度。 */
    private static final int MAX_PAYEE_LENGTH = 160;

    /** 开户银行名称最大允许字符长度。 */
    private static final int MAX_BANK_NAME_LENGTH = 160;

    /** 银行代码最大允许字符长度。 */
    private static final int MAX_BANK_CODE_LENGTH = 50;

    /** 开户行行号最大允许字符长度。 */
    private static final int MAX_BANK_NUMBER_LENGTH = 50;

    /** 归一化后银行账号最大允许字符长度。 */
    private static final int MAX_BANK_ACCOUNT_LENGTH = 100;

    /** 纳税人识别号最大允许字符长度。 */
    private static final int MAX_TAXPAYER_NUMBER_LENGTH = 100;

    /** 开票地址最大允许字符长度。 */
    private static final int MAX_ADDRESS_LENGTH = 255;

    /** 开票电话最大允许字符长度。 */
    private static final int MAX_PHONE_LENGTH = 64;

    /** 银行国际交易代码最大允许字符长度。 */
    private static final int MAX_SWIFT_CODE_LENGTH = 50;

    /** 备注最大允许字符长度。 */
    private static final int MAX_REMARK_LENGTH = 500;

    /** 新增收款账户必需具备修改权限的字段标识与中文名映射。 */
    private static final Map<String, String> REQUIRED_CREATE_FIELDS = createRequiredFieldsMap();

    private final PartnerArchiveService partnerArchiveService;
    private final PartnerBankService partnerBankService;
    private final FieldAccess fieldAccess;

    /**
     * 构造新增必填受控字段顺序映射，用于在缺权时按固定顺序一次性提示缺失项。
     *
     * <p>执行流程：步骤一 -> 依次登记收款方名称、开户银行、银行账号与账户性质的标识及中文名称并返回。</p>
     *
     * @return 有序必填字段映射
     */
    private static Map<String, String> createRequiredFieldsMap() {
        // 使用 LinkedHashMap 固定缺失提示的字段顺序
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put(PartnerAccountAddDTO.Row.PROP_PAYEE, "收款方名称");
        fields.put(PartnerAccountAddDTO.Row.PROP_BANK_NAME, "开户银行");
        fields.put(PartnerAccountAddDTO.Row.PROP_BANK_ACCOUNT, "银行账号");
        fields.put(PartnerAccountAddDTO.Row.PROP_ACCOUNT_TYPE, "账户性质");
        return fields;
    }

    /**
     * 按可信身份与档案 ID 查询本档全部有效收款账户（含停用记录，供页签维护及供应商开户行选户复用）。
     *
     * <p>执行流程：步骤一 -> 校验身份与档案 ID 非空并记录查询日志 ->
     * 步骤二 -> 核验目标档案存在且属于当前可信身份，不匹配时抛出 DATA_NOT_EXIST ->
     * 步骤三 -> 查询本档有效收款账户按创建时间与主键降序排列并转换为 VO 返回。</p>
     *
     * @param type      可信业务身份枚举
     * @param archiveId 所属档案主键 ID
     * @return 本档有效收款账户视图列表
     */
    @Override
    public List<PartnerAccountVO> queryList(PartnerArchiveEnum type, Long archiveId) {
        if (type == null || archiveId == null || archiveId <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "档案定位参数不合法", "queryList", String.valueOf(archiveId));
        }
        // 记录查询目标档案 ID，不记录账户敏感信息
        log.info("往来单位收款账户 - 查询账户列表, archiveId: {}", archiveId);
        // 先核验目标档案存在且身份与当前固定路由一致，防止跨身份越权查询
        boolean archiveExists = partnerArchiveService.lambdaQuery()
                .select(PartnerArchiveEntity::getId)
                .eq(PartnerArchiveEntity::getArchiveType, type.getValue())
                .eq(PartnerArchiveEntity::getId, archiveId)
                .exists();
        if (!archiveExists) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "往来单位档案不存在或不可访问",
                    "queryList", String.valueOf(archiveId));
        }
        // 按创建时间降序、主键降序读取本档全部有效收款账户（包含停用记录）
        List<PartnerAccountEntity> rows = super.lambdaQuery()
                .eq(PartnerAccountEntity::getArchiveId, archiveId)
                .orderByDesc(PartnerAccountEntity::getCreateTime, PartnerAccountEntity::getId)
                .list();
        // 转换为受字段权限保护的视图对象，具体可见列由全局 Jackson 序列化模块动态裁剪
        var views = BeanUtil.copyList(rows, PartnerAccountVO.class);
        auditUsers.fillAuditNames(views, "partnerAccount", false);
        // 列表、联查与选择始终只返回尾号，明文逐户另查。
        views.forEach(row -> row.setBankAccount(PartnerAccountService.masked(row.getBankAccount())));
        return views;
    }

    /** 核对档案身份和操作权 -> 限定档案与账户 -> 返回单户原文。 */
    @Override
    public PartnerAccountVO queryPlaintext(PartnerArchiveEnum type, Long archiveId, Long accountId) {
        // 该动作单独留痕，操作日志禁录响应原文。
        log.info("往来单位收款账户 - 查看原文, accountId: {}", accountId);
        requireOperationPermission("partner:accountChange:plaintext");
        requireOperationPermission(type.getQueryPermission());
        // 开放应用除明文操作外，也须获授权读取该来源的账户。
        var partner = type == PartnerArchiveEnum.SUPPLIER ? "supplier" : "factory";
        requireOperationPermission("partner:" + partner + ":accountQuery");
        RequestUtil.requireOpenRoute("GET /openapi/partner/" + partner + "/{id}/accounts");
        if (!fieldAccess.canView(RESOURCE_CODE, "bankAccount")) {
            throw businessError(UserErrorCode.NO_PERMISSION, "无银行账号查看权", "plaintext", String.valueOf(accountId));
        }
        // 复核可信来源，禁止跨身份、跨档案和已删除账户。
        if (!partnerArchiveService.lambdaQuery().eq(PartnerArchiveEntity::getId, archiveId)
                .eq(PartnerArchiveEntity::getArchiveType, type.getValue()).exists()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "档案不存在或不可访问", "plaintext", String.valueOf(archiveId));
        }
        // 只查原文所需列，不泄露其他档案信息。
        var row = super.lambdaQuery().select(PartnerAccountEntity::getId, PartnerAccountEntity::getArchiveId,
                        PartnerAccountEntity::getVersion, PartnerAccountEntity::getBankAccount)
                .eq(PartnerAccountEntity::getArchiveId, archiveId).eq(PartnerAccountEntity::getId, accountId).one();
        if (row == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "账户不存在或不可访问", "plaintext", String.valueOf(accountId));
        }
        // 返回前再次校验调用会话。
        RequestUtil.verifyCurrentSession();
        return BeanUtil.copy(row, PartnerAccountVO.class);
    }

    /**
     * 批量新增指定往来单位档案的收款账户，任一行校验失败整批回滚。
     *
     * <p>执行流程：步骤一 -> 校验身份、未知属性与新增必填字段修改权 ->
     * 步骤二 -> 锁定父档并核验供应商外来来源限制 ->
     * 步骤三 -> 按升序锁定本批引用的银行目录行，逐行归一化与权限校验并构造实体 ->
     * 步骤四 -> 复核当前会话后批量持久化并投递事务提交后审计事件。</p>
     *
     * @param type  可信业务身份枚举
     * @param input 批量新增收款账户请求体
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(PartnerArchiveEnum type, PartnerAccountAddDTO input) {
        if (type == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "档案身份不能为空", "create", "null");
        }
        // 记录所属档案主键，便于追踪批量新增
        log.info("往来单位收款账户 - 新增收款账户, archiveId: {}", input.getArchiveId());
        // 拦截嵌套行中的未识别属性，防止绕过顶层过滤传入身份切换键或未知键
        rejectUnknownFields(input.getRows(), "create");
        // 一次性校验全部新增必填受控字段的修改权限
        requireCreateFieldPermissions();

        // 锁定父档主表与本侧身份扩展行，核对两级乐观锁版本与供应商外来来源限制
        PartnerArchiveEntity archive = lockAndValidateArchive(
                type, input.getArchiveId(), input.getVersion(), input.getExtensionVersion());
        // 按去重升序锁定本次选用的银行目录行，使开户与目录删除串行化
        Map<Long, PartnerBankEntity> lockedBanks = lockBanksForCreate(input.getRows());

        // 先完成整批校验与实体构造，确保任一行不合法时不执行任何写库语句
        List<PartnerAccountEntity> entities = new ArrayList<>(input.getRows().size());
        for (PartnerAccountAddDTO.Row row : input.getRows()) {
            entities.add(buildNewAccountEntity(type, archive.getId(), row, lockedBanks));
        }

        // 写库前复核当前请求会话有效性，防止等锁期间授权或登录态失效
        RequestUtil.verifyCurrentSession();
        // 逐条插入收款账户，交由 ASSIGN_ID 自动分配雪花主键
        for (PartnerAccountEntity entity : entities) {
            boolean saved = super.save(entity);
            if (!saved) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "新增收款账户失败，请刷新后重试",
                        "create", String.valueOf(archive.getId()));
            }
        }
        // 在事务提交后向父档投递不含敏感原值的受控审计日志
        partnerArchiveService.publishBatchAuditEvent(
                type,
                archive.getId(),
                DataChangeLogActionEnum.INSERT,
                "新增收款账户（" + entities.size() + " 条）",
                List.of()
        );
        // 记录新增成功计数日志
        log.info("往来单位收款账户 - 新增收款账户成功, count: {}", entities.size());
    }

    /**
     * 批量保存（编辑已有行或混合新增行）指定往来单位档案的收款账户，逐项验权与锁行，任一行失败整批回滚。
     *
     * <p>执行流程：步骤一 -> 校验身份、拒绝顶层 status、拦截未知属性与重复行 ID ->
     * 步骤二 -> 若存在混合新增行则复核新建操作权及必填字段修改权 ->
     * 步骤三 -> 锁定父档、升序锁定全部已有账户行并核验归属、版本与外部同步锁 ->
     * 步骤四 -> 按需升序锁定换选或新增引用的银行目录行，逐行合并权限字段并收集实际变更 ->
     * 步骤五 -> 存在真实变更时复核会话并统一写库，完成后投递事务提交后审计事件。</p>
     *
     * @param type  可信业务身份枚举
     * @param input 批量保存收款账户请求体
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerArchiveEnum type, PartnerAccountUpdateDTO input) {
        // 对外接口不接收任何审核标志，既有账户仅允许改备注。
        saveRows(type, input, false, null);
    }

    /** 由变更单事务传入可信差异 -> 复用账户校验及父档审计。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void applyReview(PartnerArchiveEnum type, PartnerAccountUpdateDTO input, Long restoreBankId) {
        // 审核单严格对应一条既有账户，不能夹带其他新增或编辑。
        if (input.getRows().size() != 1 || input.getRows().getFirst().getId() == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "单张申请只能变更一户", "review", String.valueOf(input.getArchiveId()));
        }
        // 原目录仅从已锁定的申请读取，不能从客户端指定。
        saveRows(type, input, true, restoreBankId);
    }

    /** 锁定父档与账户 -> 校验是否属于财务复核 -> 按差异写入并审计。 */
    private void saveRows(PartnerArchiveEnum type, PartnerAccountUpdateDTO input, boolean reviewed, Long restoreBankId) {
        if (type == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "档案身份不能为空", "update", "null");
        }
        if (input.getStatus() != null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "编辑收款账户不接受顶层目标状态参数",
                    "update", String.valueOf(input.getArchiveId()));
        }
        // 记录目标档案 ID
        log.info("往来单位收款账户 - 保存收款账户, archiveId: {}", input.getArchiveId());
        // 拦截嵌套行中的未识别属性
        rejectUnknownFields(input.getRows(), "update");

        // 分离已有更新行与混合新增行，并校验已有行定位完整性与批内唯一性
        List<PartnerAccountUpdateDTO.Row> existingRows = new ArrayList<>();
        List<PartnerAccountUpdateDTO.Row> newRows = new ArrayList<>();
        Set<Long> uniqueIds = new HashSet<>();
        for (PartnerAccountUpdateDTO.Row row : input.getRows()) {
            if (row.getId() == null) {
                if (row.getVersion() != null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "新增收款账户行不得传入版本号",
                            "update", String.valueOf(input.getArchiveId()));
                }
                newRows.add(row);
            } else {
                if (row.getVersion() == null) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "已有收款账户行必须提供版本号",
                            "update", String.valueOf(row.getId()));
                }
                if (!uniqueIds.add(row.getId())) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "提交列表中存在重复的收款账户",
                            "update", String.valueOf(row.getId()));
                }
                existingRows.add(row);
            }
        }

        // 混合保存包含新增行时，另验对应身份的新增操作权与必填字段修改权
        if (!newRows.isEmpty()) {
            requireOperationPermission(resolveCreatePermission(type));
            requireCreateFieldPermissions();
        }

        // 锁定父档主表与本侧身份扩展行，核对归属身份、两级版本与供应商来源限制
        PartnerArchiveEntity archive = lockAndValidateArchive(
                type, input.getArchiveId(), input.getVersion(), input.getExtensionVersion());
        // 按升序锁定已有账户行并核对归属、版本号与外部同步锁
        Map<Long, PartnerAccountEntity> lockedRowMap = existingRows.isEmpty()
                ? Map.of()
                : lockAndValidateExistingRows(type, archive.getId(), existingRows);

        // 按去重升序锁定本批新增行及换选银行行引用的银行目录
        Map<Long, PartnerBankEntity> lockedBanks = lockBanksForUpdate(newRows, existingRows, lockedRowMap);

        // 全部预检与差异合并先在内存完成，确保任意一行失败均不会部分落库
        List<PartnerAccountEntity> toInsert = new ArrayList<>(newRows.size());
        for (PartnerAccountUpdateDTO.Row newRow : newRows) {
            toInsert.add(buildNewAccountEntity(type, archive.getId(), newRow, lockedBanks));
        }

        List<PartnerAccountEntity> updateLockedList = new ArrayList<>();
        List<PartnerAccountEntity> updateTargetList = new ArrayList<>();
        for (PartnerAccountUpdateDTO.Row editRow : existingRows) {
            PartnerAccountEntity locked = lockedRowMap.get(editRow.getId());
            // 明确拒绝普通请求提交受保护字段，不接受仅靠前端禁用输入。
            if (!reviewed && editRow.submittedFields().stream().anyMatch(key -> !PartnerAccountAddDTO.Row.PROP_REMARK.equals(key))) {
                throw businessError(UserErrorCode.PARAM_ERROR, "敏感资料请通过收款账户变更提交财务复核", "update", String.valueOf(locked.getId()));
            }
            // 财务审核与备注编辑共享校验及乐观锁逻辑。
            PartnerAccountEntity merged = mergeExistingAccount(type, locked, editRow, lockedBanks);
            // 撤审手填银行时恢复精确关联，沿用当时名称与编码。
            if (restoreBankId != null) merged.setBankId(restoreBankId);
            if (hasBusinessChanges(locked, merged)) {
                updateLockedList.add(locked);
                updateTargetList.add(merged);
            }
        }

        // 所有行均无真实字段变化且无新增行时直接结束，不推进版本也不记审计
        if (toInsert.isEmpty() && updateLockedList.isEmpty()) {
            return;
        }

        // 写库前复核当前请求会话有效性
        RequestUtil.verifyCurrentSession();
        // 先持久化混合新增行
        for (PartnerAccountEntity entity : toInsert) {
            boolean saved = super.save(entity);
            if (!saved) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "新增收款账户失败，请刷新后重试",
                        "update", String.valueOf(archive.getId()));
            }
        }
        // 再按差异列和旧版本号更新已发生变化的账户行
        for (int index = 0; index < updateLockedList.size(); index++) {
            persistAccountDiff(archive.getId(), updateLockedList.get(index), updateTargetList.get(index), reviewed);
        }

        // 汇总实际变更条数，在事务提交后向父档投递受控审计事件
        int totalAffected = toInsert.size() + updateLockedList.size();
        partnerArchiveService.publishBatchAuditEvent(
                type,
                archive.getId(),
                DataChangeLogActionEnum.UPDATE,
                "修改收款账户（" + totalAffected + " 条）",
                List.of()
        );
        // 记录批量保存成功日志
        log.info("往来单位收款账户 - 保存收款账户成功, affectedCount: {}", totalAffected);
    }

    /**
     * 批量逻辑删除指定往来单位档案的收款账户，校验归属、版本与外部同步锁，任一行失败整批回滚。
     *
     * <p>执行流程：步骤一 -> 校验身份、拒绝顶层 status 及行内非定位属性 ->
     * 步骤二 -> 锁定父档并按升序锁定全部待删除账户行，核验归属、版本与外部同步锁 ->
     * 步骤三 -> 复核会话后按旧版本号逐条执行条件逻辑删除 ->
     * 步骤四 -> 投递事务提交后审计事件。</p>
     *
     * @param type  可信业务身份枚举
     * @param input 批量删除收款账户请求体
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(PartnerArchiveEnum type, PartnerAccountUpdateDTO input) {
        if (type == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "档案身份不能为空", "delete", "null");
        }
        if (input.getStatus() != null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "删除收款账户不接受目标状态参数",
                    "delete", String.valueOf(input.getArchiveId()));
        }
        // 记录目标档案 ID
        log.info("往来单位收款账户 - 删除收款账户, archiveId: {}", input.getArchiveId());
        // 严格校验删除目标行仅含定位参数且无重复 ID
        validateTargetOnlyRows(input.getRows(), "delete");

        // 锁定父档主表与本侧身份扩展行，核对身份、两级版本与供应商外来来源限制
        PartnerArchiveEntity archive = lockAndValidateArchive(
                type, input.getArchiveId(), input.getVersion(), input.getExtensionVersion());
        // 锁定全部待删除账户行并核对归属、版本与外部同步锁
        Map<Long, PartnerAccountEntity> lockedRowMap = lockAndValidateExistingRows(type, archive.getId(), input.getRows());

        // 写入前复核当前请求会话有效性
        RequestUtil.verifyCurrentSession();
        // 获取统一操作人与上海时区业务时间用于自定义逻辑删除 SQL
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        for (PartnerAccountUpdateDTO.Row row : input.getRows()) {
            PartnerAccountEntity locked = lockedRowMap.get(row.getId());
            // 按归属档案、非外部同步与旧版本号条件逻辑删除，影响行数不为 1 则整批回滚
            int affected = super.baseMapper.logicDelete(
                    locked.getId(),
                    archive.getId(),
                    locked.getVersion(),
                    operatorId,
                    now
            );
            if (affected != EXPECTED_AFFECTED_ROWS) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "收款账户已变更，请刷新后重试",
                        "delete", String.valueOf(locked.getId()));
            }
        }
        // 事务提交后向父档投递删除收款账户受控审计摘要
        partnerArchiveService.publishBatchAuditEvent(
                type,
                archive.getId(),
                DataChangeLogActionEnum.DELETE,
                "删除收款账户（" + input.getRows().size() + " 条）",
                List.of()
        );
        // 记录删除成功数量日志
        log.info("往来单位收款账户 - 删除收款账户成功, count: {}", input.getRows().size());
    }

    /**
     * 批量切换指定往来单位档案的收款账户启停状态（严格 0→1 或 1→0），按目标状态复核操作权与字段修改权。
     *
     * <p>执行流程：步骤一 -> 校验身份与合法目标状态，复核对应身份启停操作权与 status 字段修改权 ->
     * 步骤二 -> 校验目标行定位完整性与唯一性，锁定父档并核验供应商来源限制 ->
     * 步骤三 -> 按升序锁定目标账户行，核验归属、版本、外部同步锁及全部目标处于严格对立前置状态 ->
     * 步骤四 -> 提示原入口改走收款账户变更，不直接变更状态。</p>
     *
     * @param type  可信业务身份枚举
     * @param input 批量启停收款账户请求体
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(PartnerArchiveEnum type, PartnerAccountUpdateDTO input) {
        if (type == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "档案身份不能为空", "changeStatus", "null");
        }
        Integer targetStatus = input.getStatus();
        if (!PartnerAccountEnum.isValidStatus(targetStatus)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "目标账户状态仅支持 0（停用）或 1（启用）",
                    "changeStatus", String.valueOf(targetStatus));
        }
        // 记录启停操作的目标档案主键
        log.info("往来单位收款账户 - 切换账户状态, archiveId: {}", input.getArchiveId());
        // 按目标状态精确校验对应身份的启用或停用操作权，防止仅持有停用权调用启用
        requireOperationPermission(resolveStatusPermission(type, targetStatus));
        // 专用状态切换动作必须校验状态字段修改权，缺权直接返回 30005
        fieldAccess.requireEdit(RESOURCE_CODE, PartnerAccountAddDTO.Row.PROP_STATUS);
        // 严格校验目标行仅含定位参数且无重复 ID
        validateTargetOnlyRows(input.getRows(), "changeStatus");

        // 锁定父档主表与本侧身份扩展行，核验身份、两级版本与供应商来源限制
        PartnerArchiveEntity archive = lockAndValidateArchive(
                type, input.getArchiveId(), input.getVersion(), input.getExtensionVersion());
        // 锁定全部待切换账户行并核验归属、版本与外部同步锁
        Map<Long, PartnerAccountEntity> lockedRowMap = lockAndValidateExistingRows(type, archive.getId(), input.getRows());

        // 计算允许流转的唯一合法前置状态（启用要求原停用，停用要求原启用）
        int expectedStatus = targetStatus == PartnerAccountEnum.STATUS_ENABLED
                ? PartnerAccountEnum.STATUS_DISABLED
                : PartnerAccountEnum.STATUS_ENABLED;
        // 批量先验全部目标的前置状态，任一行已处于目标状态则整批拒绝
        for (PartnerAccountUpdateDTO.Row row : input.getRows()) {
            PartnerAccountEntity locked = lockedRowMap.get(row.getId());
            if (!Objects.equals(locked.getStatus(), expectedStatus)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "所选收款账户已处于目标状态，请刷新后重试",
                        "changeStatus", String.valueOf(locked.getId()));
            }
        }

        // 该旧入口不允许跳过财务复核，保留原权限、越界与冲突提示。
        throw businessError(UserErrorCode.PARAM_ERROR, "启停须通过收款账户变更复核", "changeStatus", String.valueOf(archive.getId()));
    }

    /**
     * 锁定父档主表与本侧身份扩展行，核对两级乐观锁版本号及外企业下发供应商的本地维护限制。
     *
     * <p>执行流程：步骤一 -> 校验父档扩展版本号非空 ->
     * 步骤二 -> 调用共用档案服务按可信身份与旧主版本锁定主档 ->
     * 步骤三 -> 调用共用档案服务校验单一扩展、锁定本侧扩展行并核对扩展版本号 ->
     * 步骤四 -> 若为供应商且主档携带外部来源标识则拒绝本地维护，否则返回已锁定主档。</p>
     *
     * @param type             可信业务身份枚举
     * @param archiveId        父档主键 ID
     * @param version          父档期望主表版本号
     * @param extensionVersion 父档期望扩展表版本号
     * @return 已锁定的有效父档实体
     */
    private PartnerArchiveEntity lockAndValidateArchive(PartnerArchiveEnum type,
                                                        Long archiveId,
                                                        Integer version,
                                                        Integer extensionVersion) {
        if (extensionVersion == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "档案扩展版本号不能为空",
                    "lockArchive", String.valueOf(archiveId));
        }
        // 委托共用档案服务按可信身份锁定有效主档并校验主表版本
        PartnerArchiveEntity archive = partnerArchiveService.lock(type, archiveId, version);
        // 紧随主档行锁之后校验单一身份扩展并锁定本侧扩展行，防止缺失扩展、双重扩展或扩展版本过期
        partnerArchiveService.lockExtensionVersion(type, archiveId, extensionVersion);
        // 外企业下发的供应商禁止本地维护收款账户，加工厂不受该供应商来源限制
        if (type == PartnerArchiveEnum.SUPPLIER && hasExternalSource(archive.getSourceTenantId(), archive.getSourceId())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "外企业下发的供应商不允许本地维护收款账户",
                    "lockArchive", String.valueOf(archiveId));
        }
        return archive;
    }

    /**
     * 按主键升序锁定本档已有收款账户行，核验归属、乐观锁版本号、外部同步标志及供应商外来来源限制。
     *
     * <p>执行流程：步骤一 -> 提取并升序排序去重后的目标行主键 ->
     * 步骤二 -> 通过 DAO 按所属档案与主键升序加行锁，缺失任一行即抛出 DATA_NOT_EXIST ->
     * 步骤三 -> 逐行校验乐观锁版本号、externalSync 锁定及供应商行级外部来源限制后返回索引映射。</p>
     *
     * @param type      可信业务身份枚举
     * @param archiveId 所属档案 ID
     * @param rows      含主键与版本号的目标行列表
     * @return 按主键索引的已锁定有效账户行映射
     */
    private Map<Long, PartnerAccountEntity> lockAndValidateExistingRows(PartnerArchiveEnum type,
                                                                        Long archiveId,
                                                                        List<PartnerAccountUpdateDTO.Row> rows) {
        // 按升序排序主键列表，固定加锁顺序防止并发批量写入发生死锁
        List<Long> sortedIds = rows.stream()
                .map(PartnerAccountUpdateDTO.Row::getId)
                .sorted(Comparator.naturalOrder())
                .toList();
        // 限定 archive_id 与 deleted = 0 执行行锁查询，跨档或已删 ID 不会被命中
        List<PartnerAccountEntity> lockedList = super.baseMapper.lockRows(archiveId, sortedIds);
        Map<Long, PartnerAccountEntity> lockedMap = new HashMap<>(lockedList.size());
        for (PartnerAccountEntity item : lockedList) {
            lockedMap.put(item.getId(), item);
        }
        // 逐行核对存在归属、乐观锁版本、外部同步锁及供应商外部来源锁
        for (PartnerAccountUpdateDTO.Row row : rows) {
            PartnerAccountEntity locked = lockedMap.get(row.getId());
            if (locked == null) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "收款账户不存在或不属于当前档案",
                        "lockRows", String.valueOf(row.getId()));
            }
            if (!Objects.equals(row.getVersion(), locked.getVersion())) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "收款账户已变更，请刷新后重试",
                        "lockRows", String.valueOf(row.getId()));
            }
            if (Objects.equals(locked.getExternalSync(), PartnerAccountEnum.EXTERNAL_SYNC_REMOTE)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "外部集成创建的收款账户禁止直接修改、删除或启停",
                        "lockRows", String.valueOf(row.getId()));
            }
            if (type == PartnerArchiveEnum.SUPPLIER
                    && hasExternalSource(locked.getSourceTenantId(), locked.getSourceId())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "外企业下发的收款账户禁止本地维护",
                        "lockRows", String.valueOf(row.getId()));
            }
        }
        return lockedMap;
    }

    /**
     * 收集新增行中涉及的全部非空银行目录 ID 并按主键升序逐一锁定。
     *
     * <p>执行流程：步骤一 -> 收集各新增行非空 bankId 并校验必须为正数 ->
     * 步骤二 -> 按 TreeSet 自然升序逐一调用银行目录服务加锁并返回映射。</p>
     *
     * @param rows 待新增收款账户行列表
     * @return 按银行目录主键索引的已锁定银行实体映射
     */
    private Map<Long, PartnerBankEntity> lockBanksForCreate(List<PartnerAccountAddDTO.Row> rows) {
        // 使用 TreeSet 去重并按主键升序稳定加锁
        TreeSet<Long> bankIds = new TreeSet<>();
        for (PartnerAccountAddDTO.Row row : rows) {
            Long bankId = row.getBankId();
            if (bankId != null) {
                if (bankId <= 0) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "所选银行目录 ID 必须为正数", "lockBanks", String.valueOf(bankId));
                }
                bankIds.add(bankId);
            }
        }
        return lockBanksInOrder(bankIds);
    }

    /**
     * 收集批量保存中新增行与换选银行行引用的全部银行目录 ID 并按升序锁定。
     *
     * <p>执行流程：步骤一 -> 收集混合新增行中的非空 bankId ->
     * 步骤二 -> 若当前具备开户行修改权，收集已有行中新提交且不同于原银行 ID 的非空 bankId ->
     * 步骤三 -> 按主键升序统一锁定银行目录行并返回映射。</p>
     *
     * @param newRows      混合新增行列表
     * @param existingRows 已有更新行列表
     * @param lockedRowMap 已锁定的旧账户行映射
     * @return 按银行目录主键索引的已锁定银行实体映射
     */
    private Map<Long, PartnerBankEntity> lockBanksForUpdate(List<PartnerAccountUpdateDTO.Row> newRows,
                                                            List<PartnerAccountUpdateDTO.Row> existingRows,
                                                            Map<Long, PartnerAccountEntity> lockedRowMap) {
        // 使用 TreeSet 合并新增行与换选银行行的银行 ID 并保持升序
        TreeSet<Long> bankIds = new TreeSet<>();
        for (PartnerAccountUpdateDTO.Row newRow : newRows) {
            Long bankId = newRow.getBankId();
            if (bankId != null) {
                if (bankId <= 0) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "所选银行目录 ID 必须为正数", "lockBanks", String.valueOf(bankId));
                }
                bankIds.add(bankId);
            }
        }
        // 仅在具备开户银行修改权时处理已有行的银行换选目录重读
        boolean canEditBankName = fieldAccess.canEdit(RESOURCE_CODE, PartnerAccountAddDTO.Row.PROP_BANK_NAME);
        if (canEditBankName) {
            for (PartnerAccountUpdateDTO.Row editRow : existingRows) {
                if (!editRow.hasSubmitted(PartnerAccountAddDTO.Row.PROP_BANK_ID)) {
                    continue;
                }
                Long bankId = editRow.getBankId();
                if (bankId == null) {
                    continue;
                }
                if (bankId <= 0) {
                    throw businessError(UserErrorCode.PARAM_ERROR, "所选银行目录 ID 必须为正数", "lockBanks", String.valueOf(bankId));
                }
                PartnerAccountEntity locked = lockedRowMap.get(editRow.getId());
                if (!Objects.equals(bankId, locked.getBankId())) {
                    bankIds.add(bankId);
                }
            }
        }
        return lockBanksInOrder(bankIds);
    }

    /**
     * 按升序银行 ID 集合逐一调用银行目录服务锁定有效银行行。
     *
     * <p>执行流程：步骤一 -> 集合为空时直接返回空映射 ->
     * 步骤二 -> 遍历升序 ID 逐条锁定银行目录并装入结果映射返回。</p>
     *
     * @param bankIds 升序排列的银行目录主键集合
     * @return 已锁定银行目录实体映射
     */
    private Map<Long, PartnerBankEntity> lockBanksInOrder(TreeSet<Long> bankIds) {
        if (bankIds.isEmpty()) {
            return Map.of();
        }
        // 依次按主键升序锁银行目录行，确保与银行目录删除串行化
        Map<Long, PartnerBankEntity> result = new HashMap<>(bankIds.size());
        for (Long bankId : bankIds) {
            result.put(bankId, partnerBankService.lockById(bankId));
        }
        return result;
    }

    /**
     * 校验新增行全部业务规则与字段权限并构造待持久化的收款账户实体。
     *
     * <p>执行流程：步骤一 -> 校验并归一化户名、账号、账户性质与初始状态（直接启用另验启用权与状态字段修改权） ->
     * 步骤二 -> 若选用银行目录则从已锁定银行快照写入银行资料，否则校验手工开户行与代码/行号 ->
     * 步骤三 -> 按字段修改权填充税号、开票地址电话、国际代码与备注，并初始化默认版本与本地维护标志。</p>
     *
     * @param type        可信业务身份枚举
     * @param archiveId   所属档案主键 ID
     * @param row         单条新增账户行数据
     * @param lockedBanks 已锁定的银行目录实体映射
     * @return 待插入的收款账户实体
     */
    private PartnerAccountEntity buildNewAccountEntity(PartnerArchiveEnum type,
                                                       Long archiveId,
                                                       PartnerAccountAddDTO.Row row,
                                                       Map<Long, PartnerBankEntity> lockedBanks) {
        // 校验并规范化必填收款方名称、银行账号及账户性质
        String payee = normalizeRequiredText(row.getPayee(), MAX_PAYEE_LENGTH, "收款方名称");
        String bankAccount = normalizeBankAccount(row.getBankAccount());
        Integer accountType = validateAccountType(row.getAccountType());

        // 新户默认停用；若请求直接设为启用，必须额外同时具备对应身份启用操作权及状态字段修改权
        int status = resolveInitialStatus(type, row);

        // 预先检查代码与行号字段修改权，防止通过选银行目录或手工提交绕过字段权限
        boolean canEditBankCode = fieldAccess.canEdit(RESOURCE_CODE, PartnerAccountAddDTO.Row.PROP_BANK_CODE);
        boolean canEditBankNumber = fieldAccess.canEdit(RESOURCE_CODE, PartnerAccountAddDTO.Row.PROP_BANK_NUMBER);

        // 构造待插入收款账户实体并按目录选择或手工录入解析银行资料
        PartnerAccountEntity entity = new PartnerAccountEntity();
        entity.setArchiveId(archiveId);
        entity.setPayee(payee);
        if (row.getBankId() != null) {
            PartnerBankEntity bank = lockedBanks.get(row.getBankId());
            entity.setBankId(bank.getId());
            entity.setBankName(bank.getBankName());
            entity.setBankCode(canEditBankCode ? bank.getBankCode() : null);
            entity.setBankNumber(canEditBankNumber ? bank.getBankNumber() : null);
        } else {
            entity.setBankId(null);
            entity.setBankName(normalizeRequiredText(row.getBankName(), MAX_BANK_NAME_LENGTH, "开户银行"));
            entity.setBankCode(canEditBankCode
                    ? normalizeOptionalText(row.getBankCode(), MAX_BANK_CODE_LENGTH, "银行代码")
                    : null);
            entity.setBankNumber(canEditBankNumber
                    ? normalizeOptionalText(row.getBankNumber(), MAX_BANK_NUMBER_LENGTH, "开户行行号")
                    : null);
        }
        entity.setBankAccount(bankAccount);
        entity.setAccountType(accountType);
        entity.setStatus(status);

        // 其余可选税务、开票、国际代码与备注仅在具备对应修改权时写入
        entity.setTaxpayerNumber(fieldAccess.canEdit(RESOURCE_CODE, PartnerAccountAddDTO.Row.PROP_TAXPAYER_NUMBER)
                ? normalizeOptionalText(row.getTaxpayerNumber(), MAX_TAXPAYER_NUMBER_LENGTH, "纳税人识别号")
                : null);
        entity.setAddress(fieldAccess.canEdit(RESOURCE_CODE, PartnerAccountAddDTO.Row.PROP_ADDRESS)
                ? normalizeOptionalText(row.getAddress(), MAX_ADDRESS_LENGTH, "开票地址")
                : null);
        entity.setPhone(fieldAccess.canEdit(RESOURCE_CODE, PartnerAccountAddDTO.Row.PROP_PHONE)
                ? normalizeOptionalText(row.getPhone(), MAX_PHONE_LENGTH, "开票电话")
                : null);
        entity.setSwiftCode(fieldAccess.canEdit(RESOURCE_CODE, PartnerAccountAddDTO.Row.PROP_SWIFT_CODE)
                ? normalizeOptionalText(row.getSwiftCode(), MAX_SWIFT_CODE_LENGTH, "银行国际交易代码")
                : null);
        entity.setRemark(fieldAccess.canEdit(RESOURCE_CODE, PartnerAccountAddDTO.Row.PROP_REMARK)
                ? normalizeOptionalText(row.getRemark(), MAX_REMARK_LENGTH, "备注")
                : null);

        // 固定初始化本地维护标志、初始乐观锁版本与逻辑有效状态
        // 收款银行仅在有权填写时登记。
        if (fieldAccess.canEdit(RESOURCE_CODE, "receivingBank")) entity.setReceivingBank(normalizeOptionalText(row.getReceivingBank(), 160, "收款银行"));
        // 票种仅在有权填写时登记。
        if (fieldAccess.canEdit(RESOURCE_CODE, "invoiceType")) entity.setInvoiceType(normalizeOptionalText(row.getInvoiceType(), 16, "票种"));
        // 票面税率（%）仅在有权填写时登记。
        if (fieldAccess.canEdit(RESOURCE_CODE, "invoiceTaxRate")) entity.setInvoiceTaxRate(row.getInvoiceTaxRate());
        // 实收税点（%）仅在有权填写时登记。
        if (fieldAccess.canEdit(RESOURCE_CODE, "actualTaxRate")) entity.setActualTaxRate(row.getActualTaxRate());
        // 票种只允许受控取值，旧账户可保留空白。
        if (!PartnerAccountEnum.Invoice.accepts(entity.getInvoiceType())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "票种不正确", "create", "invoiceType");
        }
        entity.setExternalSync(PartnerAccountEnum.EXTERNAL_SYNC_LOCAL);
        entity.setVersion(INITIAL_VERSION);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        return entity;
    }

    /**
     * 以数据库锁定原行为基准，按嵌套行提交痕迹与逐项字段修改权合并本次更新结果。
     *
     * <p>执行流程：步骤一 -> 复制数据库锁定原值作为合并基准 ->
     * 步骤二 -> 按提交痕迹与修改权合并户名、账号、账户性质与状态（状态实际变化另验对应身份启停权） ->
     * 步骤三 -> 按目录换选、清除目录或手工修改分别处理银行四项并确保无脏目录绑定 ->
     * 步骤四 -> 逐项合并税务、开票、国际代码与备注后返回合并实体。</p>
     *
     * @param type        可信业务身份枚举
     * @param locked      已锁定的数据库最新原值实体
     * @param row         本次提交的编辑行
     * @param lockedBanks 已锁定的换选银行目录映射
     * @return 合并并校验完毕的目标收款账户实体
     */
    private PartnerAccountEntity mergeExistingAccount(PartnerArchiveEnum type,
                                                      PartnerAccountEntity locked,
                                                      PartnerAccountUpdateDTO.Row row,
                                                      Map<Long, PartnerBankEntity> lockedBanks) {
        // 复制已锁定原行作为基准，防止直接污染原值对照对象
        PartnerAccountEntity target = copyBusinessFields(locked);

        // 合并收款方名称（仅在提交且有修改权时覆盖并校验非空与长度）
        if (row.hasSubmitted(PartnerAccountAddDTO.Row.PROP_PAYEE)
                && fieldAccess.canEdit(RESOURCE_CODE, PartnerAccountAddDTO.Row.PROP_PAYEE)) {
            target.setPayee(normalizeRequiredText(row.getPayee(), MAX_PAYEE_LENGTH, "收款方名称"));
        }

        // 合并银行账号（去除空白与连字符后再验非空与最大长度）
        if (row.hasSubmitted(PartnerAccountAddDTO.Row.PROP_BANK_ACCOUNT)
                && fieldAccess.canEdit(RESOURCE_CODE, PartnerAccountAddDTO.Row.PROP_BANK_ACCOUNT)) {
            target.setBankAccount(normalizeBankAccount(row.getBankAccount()));
        }

        // 合并账户性质（1 私账、2 公账）
        if (row.hasSubmitted(PartnerAccountAddDTO.Row.PROP_ACCOUNT_TYPE)
                && fieldAccess.canEdit(RESOURCE_CODE, PartnerAccountAddDTO.Row.PROP_ACCOUNT_TYPE)) {
            target.setAccountType(validateAccountType(row.getAccountType()));
        }

        // 合并账户状态：有权修改且发生状态切换时另验对应身份的启用或停用操作权
        if (row.hasSubmitted(PartnerAccountAddDTO.Row.PROP_STATUS)
                && fieldAccess.canEdit(RESOURCE_CODE, PartnerAccountAddDTO.Row.PROP_STATUS)) {
            Integer nextStatus = row.getStatus();
            if (!PartnerAccountEnum.isValidStatus(nextStatus)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "账户状态仅支持 0（停用）或 1（启用）",
                        "update", String.valueOf(locked.getId()));
            }
            if (!Objects.equals(nextStatus, locked.getStatus())) {
                requireOperationPermission(resolveStatusPermission(type, nextStatus));
                target.setStatus(nextStatus);
            }
        }

        // 合并开户银行、银行目录 ID、银行代码与开户行行号
        mergeBankFields(locked, row, target, lockedBanks);

        // 合并可选税务、开票地址电话、国际代码与备注（支持显式 null 清空）
        if (row.hasSubmitted(PartnerAccountAddDTO.Row.PROP_TAXPAYER_NUMBER)
                && fieldAccess.canEdit(RESOURCE_CODE, PartnerAccountAddDTO.Row.PROP_TAXPAYER_NUMBER)) {
            target.setTaxpayerNumber(normalizeOptionalText(row.getTaxpayerNumber(), MAX_TAXPAYER_NUMBER_LENGTH, "纳税人识别号"));
        }
        if (row.hasSubmitted(PartnerAccountAddDTO.Row.PROP_ADDRESS)
                && fieldAccess.canEdit(RESOURCE_CODE, PartnerAccountAddDTO.Row.PROP_ADDRESS)) {
            target.setAddress(normalizeOptionalText(row.getAddress(), MAX_ADDRESS_LENGTH, "开票地址"));
        }
        if (row.hasSubmitted(PartnerAccountAddDTO.Row.PROP_PHONE)
                && fieldAccess.canEdit(RESOURCE_CODE, PartnerAccountAddDTO.Row.PROP_PHONE)) {
            target.setPhone(normalizeOptionalText(row.getPhone(), MAX_PHONE_LENGTH, "开票电话"));
        }
        if (row.hasSubmitted(PartnerAccountAddDTO.Row.PROP_SWIFT_CODE)
                && fieldAccess.canEdit(RESOURCE_CODE, PartnerAccountAddDTO.Row.PROP_SWIFT_CODE)) {
            target.setSwiftCode(normalizeOptionalText(row.getSwiftCode(), MAX_SWIFT_CODE_LENGTH, "银行国际交易代码"));
        }
        if (row.hasSubmitted(PartnerAccountAddDTO.Row.PROP_REMARK)
                && fieldAccess.canEdit(RESOURCE_CODE, PartnerAccountAddDTO.Row.PROP_REMARK)) {
            target.setRemark(normalizeOptionalText(row.getRemark(), MAX_REMARK_LENGTH, "备注"));
        }

        // 仅合并财务复核实际提交的收款银行，允许主动清空。
        if (row.hasSubmitted("receivingBank") && fieldAccess.canEdit(RESOURCE_CODE, "receivingBank")) {
            target.setReceivingBank(normalizeOptionalText(row.getReceivingBank(), 160, "收款银行"));
        }
        // 仅合并财务复核实际提交的票种，允许主动清空。
        if (row.hasSubmitted("invoiceType") && fieldAccess.canEdit(RESOURCE_CODE, "invoiceType")) {
            target.setInvoiceType(normalizeOptionalText(row.getInvoiceType(), 16, "票种"));
        }
        // 仅合并财务复核实际提交的票面税率（%），允许主动清空。
        if (row.hasSubmitted("invoiceTaxRate") && fieldAccess.canEdit(RESOURCE_CODE, "invoiceTaxRate")) {
            target.setInvoiceTaxRate(row.getInvoiceTaxRate());
        }
        // 仅合并财务复核实际提交的实收税点（%），允许主动清空。
        if (row.hasSubmitted("actualTaxRate") && fieldAccess.canEdit(RESOURCE_CODE, "actualTaxRate")) {
            target.setActualTaxRate(row.getActualTaxRate());
        }
        return target;
    }

    /**
     * 合并已有收款账户的银行目录关联与银行名称、代码、行号四项属性。
     *
     * <p>执行流程：步骤一 -> 判断是否换选了新的非空银行目录 ID，若是则按目录快照写回并保留前导零 ->
     * 步骤二 -> 若显式清空 bankId 则置空目录绑定并合并其余手工提交的银行属性 ->
     * 步骤三 -> 未换选目录时按字段修改权合并手工变更，并在手工改动导致与原绑定银行不一致时自动清除旧 bankId。</p>
     *
     * @param locked      数据库锁定原行
     * @param row         本次提交编辑行
     * @param target      待写入合并结果的目标实体
     * @param lockedBanks 已锁定的换选银行目录映射
     */
    private void mergeBankFields(PartnerAccountEntity locked,
                                 PartnerAccountUpdateDTO.Row row,
                                 PartnerAccountEntity target,
                                 Map<Long, PartnerBankEntity> lockedBanks) {
        // 读取当前用户对银行名称、代码与行号的修改权
        boolean canEditBankName = fieldAccess.canEdit(RESOURCE_CODE, PartnerAccountAddDTO.Row.PROP_BANK_NAME);
        boolean canEditBankCode = fieldAccess.canEdit(RESOURCE_CODE, PartnerAccountAddDTO.Row.PROP_BANK_CODE);
        boolean canEditBankNumber = fieldAccess.canEdit(RESOURCE_CODE, PartnerAccountAddDTO.Row.PROP_BANK_NUMBER);

        // 分支一：提交了非空且不同于原绑定的银行目录 ID（换选银行），按锁定目录快照写回
        if (canEditBankName && row.hasSubmitted(PartnerAccountAddDTO.Row.PROP_BANK_ID)) {
            Long submittedBankId = row.getBankId();
            if (submittedBankId != null && !Objects.equals(submittedBankId, locked.getBankId())) {
                PartnerBankEntity bank = lockedBanks.get(submittedBankId);
                target.setBankId(bank.getId());
                target.setBankName(bank.getBankName());
                if (canEditBankCode) {
                    target.setBankCode(bank.getBankCode());
                }
                if (canEditBankNumber) {
                    target.setBankNumber(bank.getBankNumber());
                }
                return;
            }
            // 分支二：显式传 bankId = null，解除与银行目录的绑定
            if (submittedBankId == null) {
                target.setBankId(null);
            }
        }

        // 分支三：按提交痕迹和字段修改权合并手工填写的银行名称、代码与行号
        boolean manualBankChanged = false;
        if (canEditBankName && row.hasSubmitted(PartnerAccountAddDTO.Row.PROP_BANK_NAME)) {
            String nextBankName = normalizeRequiredText(row.getBankName(), MAX_BANK_NAME_LENGTH, "开户银行");
            if (!Objects.equals(nextBankName, locked.getBankName())) {
                manualBankChanged = true;
            }
            target.setBankName(nextBankName);
        }
        if (canEditBankCode && row.hasSubmitted(PartnerAccountAddDTO.Row.PROP_BANK_CODE)) {
            String nextBankCode = normalizeOptionalText(row.getBankCode(), MAX_BANK_CODE_LENGTH, "银行代码");
            if (!Objects.equals(nextBankCode, locked.getBankCode())) {
                manualBankChanged = true;
            }
            target.setBankCode(nextBankCode);
        }
        if (canEditBankNumber && row.hasSubmitted(PartnerAccountAddDTO.Row.PROP_BANK_NUMBER)) {
            String nextBankNumber = normalizeOptionalText(row.getBankNumber(), MAX_BANK_NUMBER_LENGTH, "开户行行号");
            if (!Objects.equals(nextBankNumber, locked.getBankNumber())) {
                manualBankChanged = true;
            }
            target.setBankNumber(nextBankNumber);
        }

        // 手工修改了银行信息且原行绑定了目录时自动解除旧目录关联，防止银行文本与 bankId 脱节
        if (manualBankChanged && locked.getBankId() != null) {
            target.setBankId(null);
        }
    }

    /**
     * 按实际差异列与乐观锁旧版本号持久化单条收款账户更新（支持显式置空可空字段）。
     *
     * <p>执行流程：步骤一 -> 构造携带旧版本号的 patch 实体与带归属及非外部同步条件的更新包装器 ->
     * 步骤二 -> 逐列比较原值与目标值，非空改动写入 patch，置空改动通过 wrapper.set(..., null) 显式写 NULL ->
     * 步骤三 -> 调用父类带实体更新触发 @Version 插件与自动填充，返回 false 时抛出版本冲突回滚整批。</p>
     *
     * @param archiveId 所属档案主键 ID
     * @param locked    数据库锁定原行
     * @param target    合并后的目标行
     */
    private void persistAccountDiff(Long archiveId, PartnerAccountEntity locked, PartnerAccountEntity target, boolean reviewed) {
        // 仅携带期望旧版本号的补丁实体（主键留空避免覆盖主键列），由 @Version 拦截器核对并递增版本
        PartnerAccountEntity patch = new PartnerAccountEntity();
        patch.setVersion(locked.getVersion());

        // 构造限定主键、归属档案与本地维护标志的更新条件
        LambdaUpdateWrapper<PartnerAccountEntity> wrapper = Wrappers.lambdaUpdate(PartnerAccountEntity.class)
                .eq(PartnerAccountEntity::getId, locked.getId())
                .eq(PartnerAccountEntity::getArchiveId, archiveId)
                .eq(PartnerAccountEntity::getExternalSync, PartnerAccountEnum.EXTERNAL_SYNC_LOCAL);

        // 逐列收集变化项，可空列由非空变为空时显式写入 NULL
        if (!Objects.equals(locked.getPayee(), target.getPayee())) {
            patch.setPayee(target.getPayee());
        }
        if (!Objects.equals(locked.getBankId(), target.getBankId())) {
            if (target.getBankId() == null) {
                wrapper.set(PartnerAccountEntity::getBankId, null);
            } else {
                patch.setBankId(target.getBankId());
            }
        }
        if (!Objects.equals(locked.getBankName(), target.getBankName())) {
            patch.setBankName(target.getBankName());
        }
        if (!Objects.equals(locked.getBankCode(), target.getBankCode())) {
            if (target.getBankCode() == null) {
                wrapper.set(PartnerAccountEntity::getBankCode, null);
            } else {
                patch.setBankCode(target.getBankCode());
            }
        }
        if (!Objects.equals(locked.getBankNumber(), target.getBankNumber())) {
            if (target.getBankNumber() == null) {
                wrapper.set(PartnerAccountEntity::getBankNumber, null);
            } else {
                patch.setBankNumber(target.getBankNumber());
            }
        }
        if (!Objects.equals(locked.getBankAccount(), target.getBankAccount())) {
            patch.setBankAccount(target.getBankAccount());
        }
        if (!Objects.equals(locked.getAccountType(), target.getAccountType())) {
            patch.setAccountType(target.getAccountType());
        }
        if (!Objects.equals(locked.getStatus(), target.getStatus())) {
            patch.setStatus(target.getStatus());
        }
        if (!Objects.equals(locked.getTaxpayerNumber(), target.getTaxpayerNumber())) {
            if (target.getTaxpayerNumber() == null) {
                wrapper.set(PartnerAccountEntity::getTaxpayerNumber, null);
            } else {
                patch.setTaxpayerNumber(target.getTaxpayerNumber());
            }
        }
        if (!Objects.equals(locked.getAddress(), target.getAddress())) {
            if (target.getAddress() == null) {
                wrapper.set(PartnerAccountEntity::getAddress, null);
            } else {
                patch.setAddress(target.getAddress());
            }
        }
        if (!Objects.equals(locked.getPhone(), target.getPhone())) {
            if (target.getPhone() == null) {
                wrapper.set(PartnerAccountEntity::getPhone, null);
            } else {
                patch.setPhone(target.getPhone());
            }
        }
        if (!Objects.equals(locked.getSwiftCode(), target.getSwiftCode())) {
            if (target.getSwiftCode() == null) {
                wrapper.set(PartnerAccountEntity::getSwiftCode, null);
            } else {
                patch.setSwiftCode(target.getSwiftCode());
            }
        }
        if (!Objects.equals(locked.getRemark(), target.getRemark())) {
            if (target.getRemark() == null) {
                wrapper.set(PartnerAccountEntity::getRemark, null);
            } else {
                patch.setRemark(target.getRemark());
            }
        }

        // 执行带实体乐观锁更新，未命中一行则触发整批回滚
        // 收款银行显式置空也参与乐观锁写入。
        wrapper.set(!Objects.equals(locked.getReceivingBank(), target.getReceivingBank()), PartnerAccountEntity::getReceivingBank, target.getReceivingBank());
        // 票种显式置空也参与乐观锁写入。
        wrapper.set(!Objects.equals(locked.getInvoiceType(), target.getInvoiceType()), PartnerAccountEntity::getInvoiceType, target.getInvoiceType());
        // 票面税率（%）显式置空也参与乐观锁写入。
        wrapper.set(!Objects.equals(locked.getInvoiceTaxRate(), target.getInvoiceTaxRate()), PartnerAccountEntity::getInvoiceTaxRate, target.getInvoiceTaxRate());
        // 实收税点（%）显式置空也参与乐观锁写入。
        wrapper.set(!Objects.equals(locked.getActualTaxRate(), target.getActualTaxRate()), PartnerAccountEntity::getActualTaxRate, target.getActualTaxRate());
        // 普通备注修改也会推进账户版本。在审时禁止抢先推进导致复核失效。
        if (!reviewed) {
            wrapper.notExists("SELECT 1 FROM partner_account_change c WHERE c.deleted = 0 AND c.approved = 0 "
                    + "AND c.account_id = partner_account.id");
        }
        // 证实旧版本和待审条件均成立，否则拒绝写入。
        boolean updated = super.update(patch, wrapper);
        if (!updated) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "账户已变更或已有待审申请，请刷新核对",
                    "update", String.valueOf(locked.getId()));
        }
    }

    /**
     * 解析新增账户的初始状态：未提交或提交 0 时默认停用；直接启用须另行发起财务复核。
     *
     * <p>执行流程：步骤一 -> 未提交状态或显式传 null/0 时返回停用编码 0 ->
     * 步骤二 -> 传 1 时校验授权后拒绝直接启用 ->
     * 步骤三 -> 其他非法编码抛出 30001 参数错误。</p>
     *
     * @param type 可信业务身份枚举
     * @param row  新增账户明细行
     * @return 校验通过的初始状态编码 0
     */
    private int resolveInitialStatus(PartnerArchiveEnum type, PartnerAccountAddDTO.Row row) {
        Integer submittedStatus = row.getStatus();
        if (submittedStatus == null || submittedStatus == PartnerAccountEnum.STATUS_DISABLED) {
            return PartnerAccountEnum.STATUS_DISABLED;
        }
        if (submittedStatus == PartnerAccountEnum.STATUS_ENABLED) {
            // 保留旧入口权限校验，无权拒绝，有权也须先提交财务复核
            requireOperationPermission(resolveStatusPermission(type, PartnerAccountEnum.STATUS_ENABLED));
            fieldAccess.requireEdit(RESOURCE_CODE, PartnerAccountAddDTO.Row.PROP_STATUS);
            throw businessError(UserErrorCode.PARAM_ERROR, "新账户须先停用登记，再提交财务复核启用", "create", "status");
        }
        throw businessError(UserErrorCode.PARAM_ERROR, "账户状态仅支持 0（停用）或 1（启用）",
                "create", String.valueOf(submittedStatus));
    }

    /**
     * 校验当前请求用户是否具备新增收款账户所需的全部必填字段修改权，缺权时一次性列出缺失项抛出 30005。
     *
     * <p>执行流程：步骤一 -> 逐项检查必填字段映射的修改权并收集缺失中文名称 ->
     * 步骤二 -> 缺失列表非空时记录错误日志并抛出 NO_PERMISSION 异常。</p>
     */
    private void requireCreateFieldPermissions() {
        // 收集当前用户缺少修改权的全部新增必填字段中文名
        List<String> missingFields = new ArrayList<>();
        for (Map.Entry<String, String> entry : REQUIRED_CREATE_FIELDS.entrySet()) {
            if (!fieldAccess.canEdit(RESOURCE_CODE, entry.getKey())) {
                missingFields.add(entry.getValue());
            }
        }
        if (!missingFields.isEmpty()) {
            throw businessError(
                    UserErrorCode.NO_PERMISSION,
                    "缺少必填字段修改权限：" + String.join("、", missingFields),
                    "createPermission",
                    String.valueOf(missingFields.size())
            );
        }
    }

    /**
     * 校验当前请求用户是否具备指定操作权限码（超级管理员豁免，其余核对请求有效权限列表）。
     *
     * <p>执行流程：步骤一 -> 读取当前请求用户，超级管理员直接放行 ->
     * 步骤二 -> 检查当前请求有效权限列表是否包含目标权限码，不含则抛出 NO_PERMISSION。</p>
     *
     * @param permission 要求的操作权限码
     */
    private void requireOperationPermission(String permission) {
        // 读取当前请求认证用户，沿用平台超级管理员豁免规则
        RequestUser currentUser = RequestUtil.getRequestUser();
        if (currentUser != null && Boolean.TRUE.equals(currentUser.getAdministratorFlag())) {
            return;
        }
        // 直接复用当前请求上下文已合并的有效权限集合
        UserPermission userPermission = RequestUtil.getUserPermission();
        if (userPermission == null
                || userPermission.getPermissionList() == null
                || !userPermission.getPermissionList().contains(permission)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少对应操作权限，无法执行该操作",
                    "requirePermission", permission);
        }
    }

    /**
     * 拦截明细行中捕获到的任何未识别 JSON 属性，返回统一 30001 参数错误。
     *
     * <p>执行流程：步骤一 -> 遍历明细行检查 unknownFields 集合 ->
     * 步骤二 -> 发现任一未识别属性立即抛出 PARAM_ERROR。</p>
     *
     * @param rows   明细行集合
     * @param action 当前操作名称
     */
    private void rejectUnknownFields(List<? extends PartnerAccountAddDTO.Row> rows, String action) {
        for (PartnerAccountAddDTO.Row row : rows) {
            if (!row.unknownFields().isEmpty()) {
                // 仅在错误日志输出首个未识别属性名，不输出属性值
                String firstUnknown = row.unknownFields().iterator().next();
                throw businessError(UserErrorCode.PARAM_ERROR, "存在未支持的请求属性", action, firstUnknown);
            }
        }
    }

    /**
     * 校验删除或启停目标行仅包含主键与版本号、无重复 ID 且未夹带任何未知或业务编辑属性。
     *
     * <p>执行流程：步骤一 -> 拦截未知属性 ->
     * 步骤二 -> 逐行校验主键非空、版本号非空、批内 ID 不重复且未提交任何业务编辑字段。</p>
     *
     * @param rows   目标行列表
     * @param action 当前操作名称
     */
    private void validateTargetOnlyRows(List<PartnerAccountUpdateDTO.Row> rows, String action) {
        rejectUnknownFields(rows, action);
        // 跟踪批内已出现主键，拦截重复目标
        Set<Long> seenIds = new HashSet<>(rows.size());
        for (PartnerAccountUpdateDTO.Row row : rows) {
            if (row.getId() == null || row.getVersion() == null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "收款账户主键 ID 与版本号不能为空",
                        action, String.valueOf(row.getId()));
            }
            if (!seenIds.add(row.getId())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "提交列表中存在重复的收款账户",
                        action, String.valueOf(row.getId()));
            }
            if (!row.submittedFields().isEmpty()) {
                String extraField = row.submittedFields().iterator().next();
                throw businessError(UserErrorCode.PARAM_ERROR, "当前操作仅接受账户主键与版本号",
                        action, extraField);
            }
        }
    }

    /**
     * 归一化并校验银行账号：去除全部空白字符与连字符后再检验非空与长度上限。
     *
     * <p>执行流程：步骤一 -> 判空并使用正则移除所有空白与连字符 ->
     * 步骤二 -> 校验结果非空且不超过 100 字符，不合法抛出 PARAM_ERROR。</p>
     *
     * @param rawAccount 原始银行账号输入
     * @return 归一化后的有效银行账号
     */
    private String normalizeBankAccount(String rawAccount) {
        if (rawAccount == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "银行账号不能为空", "normalizeAccount", "null");
        }
        // 去除全部空白字符和连字符后再执行非空及长度检查
        String normalized = ACCOUNT_STRIP_PATTERN.matcher(rawAccount).replaceAll("");
        if (normalized.isEmpty() || normalized.contains("*")) {
            throw businessError(UserErrorCode.PARAM_ERROR, "银行账号不能为空", "normalizeAccount", "blank");
        }
        if (normalized.length() > MAX_BANK_ACCOUNT_LENGTH) {
            throw businessError(UserErrorCode.PARAM_ERROR, "银行账号长度不能超过 100 个字符",
                    "normalizeAccount", "length");
        }
        return normalized;
    }

    /**
     * 校验账户性质编码是否属于合法枚举取值（1 私账、2 公账）。
     *
     * <p>执行流程：步骤一 -> 调用 PartnerAccountEnum.fromValue 解析编码 ->
     * 步骤二 -> 未命中时抛出 PARAM_ERROR，否则返回合法编码。</p>
     *
     * @param accountType 待校验账户性质编码
     * @return 合法账户性质编码
     */
    private Integer validateAccountType(Integer accountType) {
        // 委托枚举类集中校验合法性，避免散落魔法数字
        if (PartnerAccountEnum.fromValue(accountType) == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "账户性质仅支持 1（私账）或 2（公账）",
                    "validateAccountType", String.valueOf(accountType));
        }
        return accountType;
    }

    /**
     * 规范化必填文本：去除首尾空白并校验非空与长度上限。
     *
     * <p>执行流程：步骤一 -> 去除首尾空白并判空 ->
     * 步骤二 -> 校验字符长度上限后返回规范化文本。</p>
     *
     * @param raw       原始文本
     * @param maxLength 最大允许长度
     * @param label     字段中文名（用于提示）
     * @return 规范化后的非空文本
     */
    private String normalizeRequiredText(String raw, int maxLength, String label) {
        String normalized = StringUtils.stripToNull(raw);
        if (normalized == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, label + "不能为空", "validateText", label);
        }
        if (normalized.length() > maxLength) {
            throw businessError(UserErrorCode.PARAM_ERROR, label + "长度不能超过 " + maxLength + " 个字符",
                    "validateText", label);
        }
        return normalized;
    }

    /**
     * 规范化可选文本：去除首尾空白、空串转 null（保留前导零），并校验长度上限。
     *
     * <p>执行流程：步骤一 -> 去除首尾空白并将纯空白转为 null ->
     * 步骤二 -> 非空时校验最大长度并返回。</p>
     *
     * @param raw       原始文本
     * @param maxLength 最大允许长度
     * @param label     字段中文名（用于提示）
     * @return 规范化后的文本或 {@code null}
     */
    private String normalizeOptionalText(String raw, int maxLength, String label) {
        // 仅去除首尾空白，完整保留数字编码中的前导零
        String normalized = StringUtils.stripToNull(raw);
        if (normalized != null && normalized.length() > maxLength) {
            throw businessError(UserErrorCode.PARAM_ERROR, label + "长度不能超过 " + maxLength + " 个字符",
                    "validateText", label);
        }
        return normalized;
    }

    /**
     * 判断来源企业标识或来源记录标识是否存在任意非空值（用于识别外企业下发记录）。
     *
     * <p>执行流程：步骤一 -> 任一来源标识非空白时返回 true，否则返回 false。</p>
     *
     * @param sourceTenantId 来源企业标识
     * @param sourceId       来源记录标识
     * @return 属于外企业下发来源返回 {@code true}
     */
    private static boolean hasExternalSource(String sourceTenantId, String sourceId) {
        return StringUtils.isNotBlank(sourceTenantId) || StringUtils.isNotBlank(sourceId);
    }

    /**
     * 按可信身份解析对应的收款账户新增操作权限码。
     *
     * <p>执行流程：步骤一 -> 工厂返回工厂账户新增权限码，供应商返回供应商账户新增权限码。</p>
     *
     * @param type 可信业务身份枚举
     * @return 对应身份的新增操作权限码
     */
    private static String resolveCreatePermission(PartnerArchiveEnum type) {
        return type == PartnerArchiveEnum.FACTORY ? PERM_FACTORY_ACCOUNT_CREATE : PERM_SUPPLIER_ACCOUNT_CREATE;
    }

    /**
     * 按可信身份与目标状态解析对应的收款账户启用或停用操作权限码。
     *
     * <p>执行流程：步骤一 -> 根据身份与目标状态（1 启用 / 0 停用）返回精确权限码。</p>
     *
     * @param type         可信业务身份枚举
     * @param targetStatus 目标状态编码
     * @return 对应身份与动作的精确操作权限码
     */
    private static String resolveStatusPermission(PartnerArchiveEnum type, int targetStatus) {
        if (type == PartnerArchiveEnum.FACTORY) {
            return targetStatus == PartnerAccountEnum.STATUS_ENABLED
                    ? PERM_FACTORY_ACCOUNT_ENABLE
                    : PERM_FACTORY_ACCOUNT_DISABLE;
        }
        return targetStatus == PartnerAccountEnum.STATUS_ENABLED
                ? PERM_SUPPLIER_ACCOUNT_ENABLE
                : PERM_SUPPLIER_ACCOUNT_DISABLE;
    }

    /**
     * 复制账户实体的 13 个可编辑业务属性构造独立合并基准，避免原地修改已锁定原行。
     *
     * <p>执行流程：步骤一 -> 创建新实体并逐项复制标识与 13 个可编辑业务属性后返回。</p>
     *
     * @param source 数据库锁定原行
     * @return 独立业务字段副本
     */
    private static PartnerAccountEntity copyBusinessFields(PartnerAccountEntity source) {
        PartnerAccountEntity copy = new PartnerAccountEntity();
        copy.setId(source.getId());
        copy.setArchiveId(source.getArchiveId());
        copy.setPayee(source.getPayee());
        copy.setBankId(source.getBankId());
        copy.setBankName(source.getBankName());
        copy.setBankCode(source.getBankCode());
        copy.setBankNumber(source.getBankNumber());
        copy.setBankAccount(source.getBankAccount());
        copy.setAccountType(source.getAccountType());
        copy.setStatus(source.getStatus());
        copy.setTaxpayerNumber(source.getTaxpayerNumber());
        copy.setAddress(source.getAddress());
        copy.setPhone(source.getPhone());
        copy.setSwiftCode(source.getSwiftCode());
        copy.setReceivingBank(source.getReceivingBank());
        copy.setInvoiceType(source.getInvoiceType());
        copy.setInvoiceTaxRate(source.getInvoiceTaxRate());
        copy.setActualTaxRate(source.getActualTaxRate());
        copy.setRemark(source.getRemark());
        return copy;
    }

    /**
     * 判断合并后的目标账户相对数据库锁定原行是否存在真实业务字段变化。
     *
     * <p>执行流程：步骤一 -> 逐项比较 13 个可编辑业务字段，任一不等返回 true，全部相同返回 false。</p>
     *
     * @param before 数据库锁定原行
     * @param after  合并后的目标行
     * @return 存在至少一项真实变更返回 {@code true}
     */
    private static boolean hasBusinessChanges(PartnerAccountEntity before, PartnerAccountEntity after) {
        return !Objects.equals(before.getPayee(), after.getPayee())
                || !Objects.equals(before.getBankId(), after.getBankId())
                || !Objects.equals(before.getBankName(), after.getBankName())
                || !Objects.equals(before.getBankCode(), after.getBankCode())
                || !Objects.equals(before.getBankNumber(), after.getBankNumber())
                || !Objects.equals(before.getBankAccount(), after.getBankAccount())
                || !Objects.equals(before.getAccountType(), after.getAccountType())
                || !Objects.equals(before.getStatus(), after.getStatus())
                || !Objects.equals(before.getTaxpayerNumber(), after.getTaxpayerNumber())
                || !Objects.equals(before.getAddress(), after.getAddress())
                || !Objects.equals(before.getPhone(), after.getPhone())
                || !Objects.equals(before.getSwiftCode(), after.getSwiftCode())
                || !Objects.equals(before.getReceivingBank(), after.getReceivingBank())
                || !Objects.equals(before.getInvoiceType(), after.getInvoiceType())
                || !Objects.equals(before.getInvoiceTaxRate(), after.getInvoiceTaxRate())
                || !Objects.equals(before.getActualTaxRate(), after.getActualTaxRate())
                || !Objects.equals(before.getRemark(), after.getRemark());
    }

    /**
     * 构造带统一错误日志的业务异常（日志仅记录安全定位标识，不泄露任何账户敏感数据）。
     *
     * <p>执行流程：步骤一 -> 创建业务异常 -> 步骤二 -> 打印规范 error 日志后返回。</p>
     *
     * @param code      项目统一错误码
     * @param message   面向调用方的安全业务提示
     * @param action    当前操作名称
     * @param targetKey 单个安全定位参数值
     * @return 已记录错误日志的业务异常
     */
    private BusinessException businessError(UserErrorCode code, String message, String action, String targetKey) {
        // 创建携带统一错误码与安全文案的业务异常
        BusinessException exception = new BusinessException(code, message);
        // 按后端日志规范输出单参数 error 日志
        log.error("往来单位收款账户 - {}, target: {}", action, targetKey, exception);
        return exception;
    }
    /** 按业务字段授权批量装配审计姓名。 */
    private final UserService auditUsers;
}

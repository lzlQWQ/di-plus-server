package com.diluxue.diplus.boot.module.business.externalrecord.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.externalrecord.dao.ExternalRecordDao;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordActionDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordAddDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordEditDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordLinePatchDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordUpdateDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.query.ExternalRecordQueryDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.entity.ExternalRecordEntity;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.model.ExternalRecordLine;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.vo.ExternalRecordLineVO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.vo.ExternalRecordModuleVO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.vo.ExternalRecordVO;
import com.diluxue.diplus.boot.module.business.externalrecord.service.ExternalRecordChange.Action;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.WebhookOperationAdvice;
import jakarta.validation.Validator;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * 外部已办记录独立台账。无本地前置单，不产生本地审核、库存或资金效果。
 *
 * @author lzl
 * @since 2026/12/30
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExternalRecordService extends ServiceImpl<ExternalRecordDao, ExternalRecordEntity> {

    /** 仅在本地事务提交后写入，控制器成功时消费一次。 */
    private static final String COMMITTED_LOCAL = ExternalRecordService.class.getName() + ".committedLocal";

    /** 内部授权依据，字段名仅用于校验，禁止将此对象序列化到回调正文。 */
    public record LocalEdit(String kind, Long id, int version, String appId, Long account, Set<String> fields) {}

    /** 复用业务模块已授权的本人和建档部门范围。 */
    private final DataScopeOperations scopes;
    /** 由统一权限注册表校验可写入字段。 */
    private final FieldAccess fields;
    /** 对单列更正后的完整行复用原有明细格式约束。 */
    private final Validator validator;

    /**
     * 步骤一 -> 遍历业务白名单 -> 步骤二 -> 保留当前后台账号可查询的模块。
     * @return 业务模块及名称
     */
    public List<ExternalRecordModuleVO> modules() {
        // 仅用于网页下拉选项，避免应用从公共目录获知未授权入口。
        if (RequestUtil.getOpenAccount() != null) throw denied();
        return ExternalRecordModule.values().stream()
                .filter(module -> module.queryPermissions().stream().allMatch(StpAdminUtil::hasPermission))
                .map(module -> new ExternalRecordModuleVO(module.name(), module.title())).toList();
    }

    /**
     * 步骤一 -> 校验业务模块和数据范围 -> 步骤二 -> 按可见字段分页，不加载明细。
     * @param kind 业务模块
     * @param query 页面条件
     * @return 只含授权范围的分页结果
     */
    public PageResult<ExternalRecordVO> queryPage(String kind, ExternalRecordQueryDTO query) {
        // 明细大列和内部审计信息都不参与列表投影。
        var wrapper = query.apply(visible(module(kind))).select(ExternalRecordEntity.class,
                field -> !List.of("lines", "accountId", "departmentId", "version", "lastAction",
                        "createBy", "updateBy").contains(field.getProperty()));
        Page<ExternalRecordEntity> page = super.page(PageUtil.convert2PageQuery(query), wrapper);
        return PageUtil.convert2PageResult(page, page.getRecords(), ExternalRecordVO.class);
    }

    /**
     * 步骤一 -> 重新核实应用、模块与数据范围 -> 步骤二 -> 转为可裁剪字段的详情和项目行。
     * @param kind 登记的业务模块
     * @param id 已办记录标识
     * @return 外部已办详情
     */
    public ExternalRecordVO queryDetail(String kind, Long id) {
        // 详情不按裸主键取数，且不把持久化行对象直接返回。
        var row = super.getOne(visible(module(kind)).eq(ExternalRecordEntity::getId, id));
        if (row == null) throw denied();
        var view = BeanUtil.copy(row, ExternalRecordVO.class);
        view.setLocalEdited(ExternalRecordChange.LOCAL_EDIT.equals(row.getLastAction()));
        view.setLines(BeanUtil.copyList(row.getLines(), ExternalRecordLineVO.class));
        return view;
    }

    /**
     * 步骤一 -> 核对主记录及项目编辑权 -> 步骤二 -> 根据来源唯一键接收或重放。
     * @param kind 业务模块
     * @param input 首次办结内容
     * @return 已办记录主键
     */
    @Transactional(rollbackFor = Exception.class)
    public String add(String kind, ExternalRecordAddDTO input) {
        // 缺省关联号和明细标准化为空，防止不同首次推送被误认为同内容。
        checkLines("externalRecordCreate", input.getLines());
        return receive(kind, new ExternalRecordChange(Action.ADD, input.getExternalId(), input.getSourceVersion(),
                input.getDocNo(), input.getTitle(), input.getCompletedAt(),
                Objects.requireNonNullElse(input.getReferenceNo(), ""),
                Objects.requireNonNullElse(input.getLines(), List.of()), null), null);
    }

    /**
     * 步骤一 -> 校验明细权限 -> 步骤二 -> 对有效记录执行来源更正或重放。
     * @param kind 业务模块
     * @param input 最新办结内容
     * @return 已办记录主键
     */
    @Transactional(rollbackFor = Exception.class)
    public String edit(String kind, ExternalRecordEditDTO input) {
        if (RequestUtil.getOpenAccount() == null) throw denied();
        var module = module(kind);
        // 旧调用继续要求原有三项单头字段。按列更正需显式核对所依据的详情版本。
        var row = lockSource(module, input.getExternalId());
        if (!Objects.equals(input.getSourceVersion(), row.getSourceVersion())) {
            ExternalRecordChange.checkVersion(row, input.getVersion());
        }
        checkLines("externalRecord", input.getLines());
        var lines = input.getLinePatches() == null ? input.getLines()
                : patchLines(row.getLines(), input.getLines(), input.getLinePatches());
        var change = ExternalRecordChange.correction(input, row, lines);
        change.validateReceipt(module);
        return applySource(module, row, change, input.getVersion());
    }

    /**
     * 本地更正。按模块与建档范围锁定原记录，合并已授权字段，保留来源键、来源版本和状态。
     * @param kind 已办所属业务模块
     * @param input 管理端提交的版本和本次实际改动
     * @return 当前记录主键
     */
    @Transactional(rollbackFor = Exception.class)
    public String updateLocal(String kind, ExternalRecordUpdateDTO input) {
        // 来源应用已有按应用和来源键隔离的更正入口，不允许借用网页身份。
        if (RequestUtil.getOpenAccount() != null) throw denied();
        var module = module(kind);
        // 仅以本地键查找，同一外部键可以属于不同应用。
        var row = super.getOne(visible(module).eq(ExternalRecordEntity::getId, input.getId()).last("FOR UPDATE"));
        if (row == null) throw denied();
        ExternalRecordChange.checkVersion(row, input.getVersion());
        if (row.getWithdrawn()) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "已撤回的记录请先由来源应用恢复");
        }
        // 仅改表头时不要求明细编辑权，替换明细需同时拥有整组各列权限。
        checkLines("externalRecord", input.getLines());
        var before = BeanUtil.copy(row, ExternalRecordUpdateDTO.class);
        var after = fields.merge(before, input);
        if (after.getLinePatches() != null) {
            after.setLines(patchLines(before.getLines(), input.getLines(), after.getLinePatches()));
            // 下标与差异列仅用于本次定位，不计入持久化内容的比较。
            after.setLinePatches(null);
        }
        if (before.equals(after)) return row.getId().toString();
        // 沿用来源协议的整秒、重复行号及收款账户回执校验。
        var change = new ExternalRecordChange(Action.EDIT, row.getExternalId(), row.getSourceVersion(),
                after.getDocNo(), after.getTitle(), after.getCompletedAt(), after.getReferenceNo(), after.getLines(), null);
        change.validateReceipt(module);
        // 仅持久化差异，防止省略字段、隐藏明细和来源状态被整体覆盖。
        var patch = new ExternalRecordEntity();
        if (!Objects.equals(before.getDocNo(), after.getDocNo())) patch.setDocNo(after.getDocNo());
        if (!Objects.equals(before.getTitle(), after.getTitle())) patch.setTitle(after.getTitle());
        if (!Objects.equals(before.getCompletedAt(), after.getCompletedAt())) patch.setCompletedAt(after.getCompletedAt());
        if (!Objects.equals(before.getReferenceNo(), after.getReferenceNo())) patch.setReferenceNo(after.getReferenceNo());
        if (!Objects.equals(before.getLines(), after.getLines())) patch.setLines(after.getLines());
        patch.setLastAction(ExternalRecordChange.LOCAL_EDIT);
        saveChange(module, row, patch);
        // 只有数据库确实写入的差异才参与提交后通知，不影响开放应用自身的更正和重放。
        onLocalCommit(row, patch);
        return row.getId().toString();
    }

    /**
     * 步骤一 -> 取本次真实变化的列名 -> 步骤二 -> 提交后把最小定位信息交给当前 MVC 请求。
     * 没有事务或请求时不通知。回滚不会执行 afterCommit，通知失败也不得影响原单结果。
     * @param row 更正前已锁定的来源记录
     * @param patch 仅含已写入差异的补丁
     */
    static void onLocalCommit(ExternalRecordEntity row, ExternalRecordEntity patch) {
        // 仅支持有明确提交边界的管理端请求，不在业务事务内插入通知。
        var request = RequestContextHolder.getRequestAttributes();
        if (request == null || !TransactionSynchronizationManager.isActualTransactionActive()
                || !TransactionSynchronizationManager.isSynchronizationActive()) return;
        // 明细仅记录发生变化的列，不保留本地值、原始值或来源业务编号。
        var changed = new HashSet<String>();
        if (patch.getDocNo() != null) changed.add("docNo");
        if (patch.getTitle() != null) changed.add("title");
        if (patch.getCompletedAt() != null) changed.add("completedAt");
        if (patch.getReferenceNo() != null) changed.add("referenceNo");
        if (patch.getLines() != null) {
            // 按行序比较，避免同组有任意列可见就暴露隐藏列被更正的事实。
            var before = row.getLines() == null ? List.<ExternalRecordLine>of() : row.getLines();
            var columns = java.util.Map.<String, Function<ExternalRecordLine, String>>of(
                    "lineNo", ExternalRecordLine::getLineNo, "itemCode", ExternalRecordLine::getItemCode,
                    "quantity", ExternalRecordLine::getQuantity, "unit", ExternalRecordLine::getUnit,
                    "referenceLineNo", ExternalRecordLine::getReferenceLineNo);
            columns.forEach((key, getter) -> {
                if (!before.stream().map(getter).toList().equals(patch.getLines().stream().map(getter).toList())) {
                    changed.add(key);
                }
            });
        }
        if (changed.isEmpty()) return;
        // 乐观锁递增一次。入队和投递均需重新命中此版本。
        var edit = new LocalEdit(row.getKind(), row.getId(), row.getVersion() + 1, row.getAppId(),
                row.getAccountId(), Set.copyOf(changed));
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 提交成功后仅标记本请求，避免在已提交但尚未释放的数据库连接上写发件箱。 */
            @Override
            public void afterCommit() {
                try {
                    request.setAttribute(COMMITTED_LOCAL, edit, RequestAttributes.SCOPE_REQUEST);
                } catch (IllegalStateException closed) {
                    log.warn("外部已办本地更正请求已结束，跳过通知");
                }
            }
        });
    }

    /**
     * 步骤一 -> 读取当前请求专有的提交标记 -> 步骤二 -> 移除标记，防止重复消费。
     * @return 已提交的更正定位，没有实际提交时为空
     */
    public static LocalEdit takeLocalEdit() {
        // 只读服务器设置的请求属性，不解析用户传入的头部或表单。
        var request = RequestContextHolder.getRequestAttributes();
        if (request == null || !(request.getAttribute(COMMITTED_LOCAL, RequestAttributes.SCOPE_REQUEST)
                instanceof LocalEdit edit)) return null;
        request.removeAttribute(COMMITTED_LOCAL, RequestAttributes.SCOPE_REQUEST);
        return edit;
    }

    /**
     * 步骤一 -> 核对模块、双重来源、版本与有效更正状态 -> 步骤二 -> 复核双方独立的记录范围。
     * @param edit 密封的更正定位
     * @param recipient 来源应用专用账号的当前数据范围
     * @param actor 本地操作人的当前数据范围
     * @return 双方都可见同一笔有效更正才可继续，撤回或后续更正会使旧事件失效
     */
    public boolean currentLocalEdit(LocalEdit edit, ResolvedDataScope recipient, ResolvedDataScope actor) {
        // 仅取部门和建档人，不加载来源标题、业务正文及明细。
        var row = super.getOne(Wrappers.lambdaQuery(ExternalRecordEntity.class)
                .select(ExternalRecordEntity::getDepartmentId, ExternalRecordEntity::getCreateBy)
                .eq(ExternalRecordEntity::getId, edit.id())
                .eq(ExternalRecordEntity::getKind, edit.kind())
                .eq(ExternalRecordEntity::getAppId, edit.appId())
                .eq(ExternalRecordEntity::getAccountId, edit.account())
                .eq(ExternalRecordEntity::getVersion, edit.version())
                .eq(ExternalRecordEntity::getLastAction, ExternalRecordChange.LOCAL_EDIT)
                .eq(ExternalRecordEntity::getWithdrawn, false));
        return row != null && includes(recipient, row) && includes(actor, row);
    }

    /**
     * 与外部已办查询的原始部门和建档人规则保持一致，未声明的范围拒绝访问。
     * @param scope 显式解析的账号范围
     * @param row 仅含权限所需归属信息的记录
     * @return 是否直接命中，禁止使用原生单据关联人扩权
     */
    static boolean includes(ResolvedDataScope scope, ExternalRecordEntity row) {
        // 两个账号分别展开范围，不能将本地用户的本人权限当成来源应用的本人。
        if (scope == null) return false;
        return switch (scope.kind()) {
            case ALL -> true;
            case SELF -> scope.userId().equals(row.getCreateBy());
            case DEPARTMENTS -> row.getDepartmentId() != null && scope.departmentIds().contains(row.getDepartmentId());
            case SELF_OR_DEPARTMENTS -> scope.userId().equals(row.getCreateBy())
                    || row.getDepartmentId() != null && scope.departmentIds().contains(row.getDepartmentId());
            default -> false;
        };
    }

    /**
     * 步骤一 -> 定位原记录 -> 步骤二 -> 标记已撤回，不删除记录及来源键。
     * @param kind 业务模块
     * @param input 撤销版本和原因
     * @return 已办记录主键
     */
    @Transactional(rollbackFor = Exception.class)
    public String withdraw(String kind, ExternalRecordActionDTO input) {
        // 状态动作不可夹带明细变化。
        return receive(kind, new ExternalRecordChange(Action.WITHDRAW, input.getExternalId(),
                input.getSourceVersion(), null, null, null, null, null, input.getReason()), input.getVersion());
    }

    /**
     * 步骤一 -> 定位已撤回记录 -> 步骤二 -> 显式恢复，禁止用更正隐式恢复。
     * @param kind 业务模块
     * @param input 恢复版本和原因
     * @return 已办记录主键
     */
    @Transactional(rollbackFor = Exception.class)
    public String restore(String kind, ExternalRecordActionDTO input) {
        // 恢复只改变外部记录状态，不参与本地业务流转。
        return receive(kind, new ExternalRecordChange(Action.RESTORE, input.getExternalId(),
                input.getSourceVersion(), null, null, null, null, null, input.getReason()), input.getVersion());
    }

    /**
     * 步骤一 -> 识别可信应用并核实模块权限 -> 步骤二 -> 首次写入或按版本判重、迁移。
     * @param kind 业务模块
     * @param change 经过字段权限裁剪的动作
     * @param version 来源确认的本地已办版本
     * @return 首次受理时的主键，后续动作保持不变
     */
    private String receive(String kind, ExternalRecordChange change, Integer version) {
        // 网页管理员也不能冒充来源系统写入。账号永远来自网关，不随代办身份切换。
        Long account = RequestUtil.getOpenAccount();
        if (account == null) throw denied();
        var module = module(kind);
        change.validateReceipt(module);
        RequestUtil.verifyCurrentSession();
        if (change.action() == Action.ADD && super.count(visible(module)
                .eq(ExternalRecordEntity::getExternalId, change.externalId())) == 0) {
            // 已接收的来源键无需再次插入。并发首次接收仍由唯一约束兜底。
            var created = insert(module, account, change);
            if (created != null) return created;
        }
        return applySource(module, lockSource(module, change.externalId()), change, version);
    }

    /**
     * 核对可信应用及当前身份后，在该应用与业务范围中锁定原记录。
     * @param module 业务模块
     * @param key 当前应用的来源唯一键
     * @return 供当前事务核对的已办原值
     */
    private ExternalRecordEntity lockSource(ExternalRecordModule module, String key) {
        RequestUtil.verifyCurrentSession();
        var row = super.getOne(visible(module).eq(ExternalRecordEntity::getExternalId, key).last("FOR UPDATE"));
        if (row == null) throw denied();
        return row;
    }

    /**
     * 步骤一 -> 同版本核对内容并识别重放 -> 步骤二 -> 确认本地版本并写入。
     * @param module 业务模块
     * @param row 已锁定的原值
     * @param change 通过字段及内容校验的来源动作
     * @param version 调用方确认的本地版本
     * @return 受理的记录主键
     */
    private String applySource(ExternalRecordModule module, ExternalRecordEntity row, ExternalRecordChange change, Integer version) {
        if (change.replay(row)) {
            // 同版本同内容仅返回原主键，既不更新审计信息，也不重复通知订阅方。
            markReplay();
            return row.getId().toString();
        }
        // 原请求可重放，后续更正或撤回须先确认本地更正。
        ExternalRecordChange.checkVersion(row, version);
        saveChange(module, row, change.values());
        return row.getId().toString();
    }

    /**
     * 复用同一组条件更新，防止来源和管理端并发覆盖。
     * @param module 当前身份可访问的业务模块
     * @param row 经范围校验并锁定的原始记录
     * @param patch 本次有权更正的业务差异
     */
    private void saveChange(ExternalRecordModule module, ExternalRecordEntity row, ExternalRecordEntity patch) {
        // 核验应用、模块、原来源版本、原状态、数据范围以及本地乐观锁版本。
        var update = Wrappers.lambdaUpdate(ExternalRecordEntity.class)
                .eq(ExternalRecordEntity::getId, row.getId())
                .eq(ExternalRecordEntity::getAccountId, row.getAccountId())
                .eq(ExternalRecordEntity::getKind, module.name())
                .eq(ExternalRecordEntity::getSourceVersion, row.getSourceVersion())
                .eq(ExternalRecordEntity::getWithdrawn, row.getWithdrawn());
        if (module.scope() != null) {
            scopes.update(update, module.scope(), ExternalRecordEntity::getDepartmentId, ExternalRecordEntity::getCreateBy);
        }
        patch.setVersion(row.getVersion());
        RequestUtil.verifyCurrentSession();
        if (!super.update(patch, update)) throw denied();
    }

    /**
     * 步骤一 -> 解析来源单位与建档部门 -> 步骤二 -> 唯一键落库后再以同范围复查，否则回滚。
     * @param module 已认证业务模块
     * @param account 来源应用专属账号
     * @param change 首次接收内容
     * @return 新增主键，唯一键竞争时交由上层在原事务内判重
     */
    private String insert(ExternalRecordModule module, Long account, ExternalRecordChange change) {
        var row = change.values();
        row.setAppId(super.baseMapper.appId(account));
        row.setDepartmentId(RequestUtil.getRequestUser().getDepartmentId());
        if (row.getAppId() == null || row.getDepartmentId() == null) throw denied();
        row.setAccountId(account);
        row.setKind(module.name());
        row.setExternalId(change.externalId());
        row.setVersion(0);
        try {
            RequestUtil.verifyCurrentSession();
            if (!super.save(row)) throw denied();
        } catch (DuplicateKeyException conflict) {
            // 不回显数据库键值。只允许回到同应用、同模块、同来源键的授权记录。
            return null;
        }
        // 即使是创建人也必须有权访问当前业务模块下的新增记录。
        if (super.count(visible(module).eq(ExternalRecordEntity::getId, row.getId())) != 1) throw denied();
        return row.getId().toString();
    }

    /**
     * 步骤一 -> 获取当前应用边界 -> 步骤二 -> 应用业务模块的建档部门与本人权限。
     * @param module 已核验查询权的模块
     * @return 不能跨模块、跨应用检索的条件
     */
    private LambdaQueryWrapper<ExternalRecordEntity> visible(ExternalRecordModule module) {
        // 外部记录不具有本地单据的关联人，故只取原始范围，不借用本地单据关联扩权。
        Long account = RequestUtil.getOpenAccount();
        var query = Wrappers.lambdaQuery(ExternalRecordEntity.class)
                .eq(ExternalRecordEntity::getKind, module.name())
                .eq(account != null, ExternalRecordEntity::getAccountId, account);
        if (module.scope() == null) return query;
        return scopes.query(query, module.scope(), ExternalRecordEntity::getDepartmentId, ExternalRecordEntity::getCreateBy);
    }

    /**
     * @param kind 路径上的模块名
     * @return 业务白名单与实际查询授权交集
     */
    private ExternalRecordModule module(String kind) {
        // 页面授权和业务模块授权缺一不可。
        return ExternalRecordModule.values().stream().filter(value -> value.name().equals(kind))
                .filter(value -> value.queryPermissions().stream().allMatch(StpAdminUtil::hasPermission))
                .findFirst().orElseThrow(ExternalRecordService::denied);
    }

    /**
     * @param resource 本次新增或更正字段目录
     * @param lines 整组替换的来源项目
     */
    private void checkLines(String resource, List<ExternalRecordLine> lines) {
        if (lines == null) return;
        // 替换或清空整个集合都会影响旧行全部列，不能凭一列权限覆盖隐藏字段。
        for (String key : List.of("lines", "lineNo", "itemCode", "quantity", "unit", "referenceLineNo")) {
            fields.requireEdit(resource, key);
        }
    }

    /**
     * 步骤一 -> 在锁定版本内按原序号定位 -> 步骤二 -> 验证明细组和实际提交列的修改权
     * -> 步骤三 -> 复制后只更正这些列，复用原字段校验，不替换隐藏值。
     * @param original 当前已办原始明细，同一版本下顺序固定
     * @param replacement 同次请求中的整组替换，禁止混用两种写入方式
     * @param patches 已有行的更正项
     * @return 保留未修改位置和未提交列的完整明细
     */
    List<ExternalRecordLine> patchLines(List<ExternalRecordLine> original, List<ExternalRecordLine> replacement,
                                        List<ExternalRecordLinePatchDTO> patches) {
        fields.requireEdit("externalRecord", "lines");
        if (replacement != null || patches.isEmpty() || patches.size() > 100) {
            throw ExternalRecordChange.failure("明细按列更正须选择 1 至 100 行，不能同时替换整组明细");
        }
        var result = new ArrayList<ExternalRecordLine>(original == null ? List.of() : original);
        var changed = new HashSet<Integer>();
        for (var patch : patches) {
            var index = patch.getIndex();
            if (index == null || index < 0 || index >= result.size() || !changed.add(index)) {
                throw ExternalRecordChange.failure("明细更正位置不存在或重复，请按原详情顺序从零填写");
            }
            var line = BeanUtil.copy(result.get(index), ExternalRecordLine.class);
            if (patch.getLineNo() == null && patch.getItemCode() == null && patch.getUnit() == null
                    && patch.getQuantity() == null && patch.getReferenceLineNo() == null) {
                throw ExternalRecordChange.failure("请填写要更正的明细列");
            }
            if (patch.getLineNo() != null) {
                fields.requireEdit("externalRecord", "lineNo");
                line.setLineNo(patch.getLineNo());
            }
            if (patch.getItemCode() != null) {
                fields.requireEdit("externalRecord", "itemCode");
                line.setItemCode(patch.getItemCode());
            }
            if (patch.getQuantity() != null) {
                fields.requireEdit("externalRecord", "quantity");
                line.setQuantity(patch.getQuantity());
            }
            if (patch.getUnit() != null) {
                fields.requireEdit("externalRecord", "unit");
                line.setUnit(patch.getUnit());
            }
            if (patch.getReferenceLineNo() != null) {
                fields.requireEdit("externalRecord", "referenceLineNo");
                line.setReferenceLineNo(patch.getReferenceLineNo());
            }
            var errors = validator.validate(line);
            if (!errors.isEmpty()) throw ExternalRecordChange.failure(errors.iterator().next().getMessage());
            result.set(index, line);
        }
        return result;
    }

    /** 请求内的重放标记不持久化，通知出口据此忽略已发送过的动作。 */
    private static void markReplay() {
        var request = RequestContextHolder.getRequestAttributes();
        if (request != null) {
            request.setAttribute(WebhookOperationAdvice.REPLAYED, Boolean.TRUE, RequestAttributes.SCOPE_REQUEST);
        }
    }

    /** @return 对未授权、跨应用、记录不存在等情况统一拒绝，避免泄露来源键占用情况 */
    private static BusinessException denied() {
        log.error("外部已办记录不可访问或已发生变化，当前用户 {}", RequestUtil.getRequestUserId());
        return new BusinessException(UserErrorCode.NO_PERMISSION, "来源记录不存在、已变化或不可访问");
    }
}

package com.diluxue.diplus.boot.module.business.externalrecord.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.externalrecord.dao.ExternalRecordDao;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordActionDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordAddDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordEditDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.query.ExternalRecordQueryDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.entity.ExternalRecordEntity;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.model.ExternalRecordLine;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.vo.ExternalRecordLineVO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.vo.ExternalRecordModuleVO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.vo.ExternalRecordVO;
import com.diluxue.diplus.boot.module.business.externalrecord.service.ExternalRecordChange.Action;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.WebhookOperationAdvice;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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

    /** 复用业务模块已授权的本人和建档部门范围。 */
    private final DataScopeOperations scopes;
    /** 由统一权限注册表校验可写入字段。 */
    private final FieldAccess fields;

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
                Objects.requireNonNullElse(input.getLines(), List.of()), null));
    }

    /**
     * 步骤一 -> 校验明细权限 -> 步骤二 -> 对有效记录执行来源更正或重放。
     * @param kind 业务模块
     * @param input 最新办结内容
     * @return 已办记录主键
     */
    @Transactional(rollbackFor = Exception.class)
    public String edit(String kind, ExternalRecordEditDTO input) {
        // 可选关联号及明细未提交时保留，明确提交空串或空数组才清空。
        checkLines("externalRecord", input.getLines());
        return receive(kind, new ExternalRecordChange(Action.EDIT, input.getExternalId(), input.getSourceVersion(),
                input.getDocNo(), input.getTitle(), input.getCompletedAt(), input.getReferenceNo(), input.getLines(), null));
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
                input.getSourceVersion(), null, null, null, null, null, input.getReason()));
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
                input.getSourceVersion(), null, null, null, null, null, input.getReason()));
    }

    /**
     * 步骤一 -> 识别可信应用并核实模块权限 -> 步骤二 -> 首次写入或按版本判重、迁移。
     * @param kind 业务模块
     * @param change 经过字段权限裁剪的动作
     * @return 首次受理时的主键，后续动作保持不变
     */
    private String receive(String kind, ExternalRecordChange change) {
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
        var row = super.getOne(visible(module)
                .eq(ExternalRecordEntity::getExternalId, change.externalId()).last("FOR UPDATE"));
        if (row == null) throw denied();
        if (change.replay(row)) {
            // 同版本同内容仅返回原主键，既不更新审计信息，也不重复通知订阅方。
            markReplay();
            return row.getId().toString();
        }
        // 同步核验应用、模块、原来源版本、原状态、数据范围以及本地乐观锁版本。
        var update = Wrappers.lambdaUpdate(ExternalRecordEntity.class)
                .eq(ExternalRecordEntity::getId, row.getId())
                .eq(ExternalRecordEntity::getAccountId, account)
                .eq(ExternalRecordEntity::getKind, kind)
                .eq(ExternalRecordEntity::getSourceVersion, row.getSourceVersion())
                .eq(ExternalRecordEntity::getWithdrawn, row.getWithdrawn());
        if (module.scope() != null) {
            scopes.update(update, module.scope(), ExternalRecordEntity::getDepartmentId, ExternalRecordEntity::getCreateBy);
        }
        var patch = change.values();
        patch.setVersion(row.getVersion());
        RequestUtil.verifyCurrentSession();
        if (!super.update(patch, update)) throw denied();
        return row.getId().toString();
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

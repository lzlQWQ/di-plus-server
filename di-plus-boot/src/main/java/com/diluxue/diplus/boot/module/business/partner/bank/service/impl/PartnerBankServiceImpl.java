package com.diluxue.diplus.boot.module.business.partner.bank.service.impl;

import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.partner.bank.dao.PartnerBankDao;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.dto.PartnerBankAddDTO;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.dto.PartnerBankUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.dto.query.PartnerBankQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.entity.PartnerBankEntity;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.vo.PartnerBankVO;
import com.diluxue.diplus.boot.module.business.partner.bank.service.PartnerBankService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * 往来单位银行目录业务服务实现。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PartnerBankServiceImpl extends ServiceImpl<PartnerBankDao, PartnerBankEntity>
        implements PartnerBankService {

    /** 初始乐观锁版本号。 */
    private static final int INITIAL_VERSION = 0;

    /** 单条数据库更新语句期望影响的记录行数。 */
    private static final int EXPECTED_AFFECTED_ROWS = 1;

    private final FieldAccess fieldAccess;

    /**
     * 按名称、代码、行号及受控表头条件分页查询银行目录。
     *
     * <p>执行流程：步骤一 -> 记录分页查询日志并校核正数分页参数 ->
     * 步骤二 -> 清空旧版自由排序并调用父类分页查询 ->
     * 步骤三 -> 转换为受字段权限保护的 PartnerBankVO 分页结果返回。</p>
     *
     * @param query 分页与筛选参数
     * @return 银行目录分页结果
     */
    @Override
    public PageResult<PartnerBankVO> queryPage(PartnerBankQueryDTO query) {
        // 记录当前分页请求页码，不记录用户输入的银行筛选词
        log.info("往来单位银行目录 - 分页查询, pageNum: {}", query.getPageNum());
        if (query.getPageNum() < 1 || query.getPageSize() < 1) {
            throw businessError(UserErrorCode.PARAM_ERROR, "页码和每页数量必须为正数", "queryPage", String.valueOf(query.getPageNum()));
        }
        // 忽略客户端自由排序参数，仅允许经过字段查看权校验的表头排序生效
        query.setSortItemList(null);
        // 构造 MyBatis-Plus 分页对象并执行带表头条件和稳定默认排序的单表查询
        Page<PartnerBankEntity> page = super.page(PageUtil.convert2PageQuery(query), query.toWrapper());
        // 将持久化实体列表映射为已注册字段权限的展示视图列表
        List<PartnerBankVO> views = BeanUtil.copyList(page.getRecords(), PartnerBankVO.class);
        // 封装标准分页响应对象返回
        auditUsers.fillAuditNames(views, "partnerBank", false);
        return PageUtil.convert2PageResult(page, views);
    }

    /**
     * 新增银行目录项，代码与行号按文本原样保存并保留前导零。
     *
     * <p>执行流程：步骤一 -> 校验开户银行名称字段修改权并规范化文本 ->
     * 步骤二 -> 按各可选字段修改权决定是否写入银行代码与开户行行号 ->
     * 步骤三 -> 复核当前会话并通过父类持久化后返回新主键 ID。</p>
     *
     * @param input 新增银行目录参数
     * @return 新建银行目录主键 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerBankAddDTO input) {
        // 记录新建银行目录操作者 ID，不记录具体银行信息
        log.info("往来单位银行目录 - 新增目录项, userId: {}", RequestUtil.getRequestUserId());
        // 双重核验新增必填字段修改权，避免内部直接调用绕过请求过滤切面
        fieldAccess.requireEdit(RESOURCE_CODE, FIELD_BANK_NAME);

        // 规范化开户银行名称，去除首尾空白并确保非空
        String normalizedBankName = StringUtils.stripToNull(input.getBankName());
        if (normalizedBankName == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "开户银行名称不能为空", "create", "bankName");
        }
        // 仅在具备对应修改权时接收银行代码，保留前导零且纯空白归一为 null
        String normalizedBankCode = fieldAccess.canEdit(RESOURCE_CODE, FIELD_BANK_CODE)
                ? StringUtils.stripToNull(input.getBankCode())
                : null;
        // 仅在具备对应修改权时接收开户行行号，保留前导零且纯空白归一为 null
        String normalizedBankNumber = fieldAccess.canEdit(RESOURCE_CODE, FIELD_BANK_NUMBER)
                ? StringUtils.stripToNull(input.getBankNumber())
                : null;

        // 组装待持久化实体，交由全局 ASSIGN_ID 自动生成雪花主键
        PartnerBankEntity entity = new PartnerBankEntity();
        entity.setBankName(normalizedBankName);
        entity.setBankCode(normalizedBankCode);
        entity.setBankNumber(normalizedBankNumber);
        entity.setVersion(INITIAL_VERSION);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());

        // 写库前复核当前请求会话有效性，防止会话失效或权限变更后写入
        RequestUtil.verifyCurrentSession();
        // 执行持久化写入并校验结果
        boolean saved = super.save(entity);
        if (!saved) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "新增银行目录失败，请刷新后重试", "create", "save");
        }
        // 记录新增成功日志（仅输出主键 ID）
        log.info("往来单位银行目录 - 新增目录项成功, bankId: {}", entity.getId());
        return entity.getId();
    }

    /**
     * 锁定银行目录行、核对版本并检查全部有效收款账户引用后逻辑删除。
     *
     * <p>执行流程：步骤一 -> 锁定目标银行目录行并验证存在与乐观锁版本一致 ->
     * 步骤二 -> 调用 DAO 检查按 bank_id 绑定及未绑定遗留三项组合的有效账户引用 ->
     * 步骤三 -> 若无引用则复核会话并按旧版本号显式逻辑删除。</p>
     *
     * @param input 删除定位参数（主键与预期版本号）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(PartnerBankUpdateDTO input) {
        // 记录目标银行目录主键，便于追踪删除操作
        log.info("往来单位银行目录 - 删除目录项, bankId: {}", input.getId());
        // 锁定银行行，与收款账户开户/换选银行共用行锁避免并发新建引用漏检
        PartnerBankEntity locked = lockById(input.getId());
        if (!Objects.equals(input.getVersion(), locked.getVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "银行目录已变更，请刷新后重试",
                    "delete", String.valueOf(input.getId()));
        }
        // 核查所有有效收款账户（包含按 bank_id 关联与 bank_id 为空的遗留名称/代码/行号组合匹配）
        boolean referenced = super.baseMapper.hasReferences(locked);
        if (referenced) {
            throw businessError(UserErrorCode.PARAM_ERROR, "该银行已被收款账户引用，无法删除",
                    "delete", String.valueOf(input.getId()));
        }
        // 写入前复核当前请求会话有效性
        RequestUtil.verifyCurrentSession();
        // 按旧版本号显式执行逻辑删除并递增版本，防止并发修改
        int affected = super.baseMapper.logicDelete(
                locked.getId(),
                locked.getVersion(),
                RequestUtil.getRequestUserId(),
                DateUtil.now()
        );
        if (affected != EXPECTED_AFFECTED_ROWS) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "银行目录已变更，请刷新后重试",
                    "delete", String.valueOf(input.getId()));
        }
        // 记录删除成功结果日志
        log.info("往来单位银行目录 - 删除目录项成功, bankId: {}", locked.getId());
    }

    /**
     * 在当前事务中锁定有效银行目录行，不存在或已删除时快速失败。
     *
     * <p>执行流程：步骤一 -> 校验主键非空 ->
     * 步骤二 -> 调用 DAO selectForUpdate 锁定有效银行行 -> 缺失时抛出 DATA_NOT_EXIST，否则返回实体。</p>
     *
     * @param id 银行目录主键 ID
     * @return 已锁定的有效银行目录实体
     */
    @Override
    public PartnerBankEntity lockById(Long id) {
        if (id == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "银行目录主键 ID 不能为空", "lockById", "null");
        }
        // 通过行锁查询未删除银行记录，确保返回最新登记快照
        PartnerBankEntity locked = super.baseMapper.lockById(id);
        if (locked == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "所选银行目录不存在或已删除",
                    "lockById", String.valueOf(id));
        }
        return locked;
    }

    /**
     * 构造带统一错误日志的业务异常（日志仅输出安全定位键，不泄露敏感文本）。
     *
     * <p>执行流程：步骤一 -> 创建业务异常 -> 步骤二 -> 记录 error 日志并返回异常。</p>
     *
     * @param code      项目统一错误码
     * @param message   对外安全业务提示
     * @param action    当前操作标识
     * @param targetKey 单个安全定位参数值
     * @return 已记录错误日志的业务异常
     */
    private BusinessException businessError(UserErrorCode code, String message, String action, String targetKey) {
        // 组装面向调用方的标准业务异常对象
        BusinessException exception = new BusinessException(code, message);
        // 抛异常前按规范输出单参数 error 日志
        log.error("往来单位银行目录 - {}, target: {}", action, targetKey, exception);
        return exception;
    }
    /** 按业务字段授权批量装配审计姓名。 */
    private final UserService auditUsers;
}

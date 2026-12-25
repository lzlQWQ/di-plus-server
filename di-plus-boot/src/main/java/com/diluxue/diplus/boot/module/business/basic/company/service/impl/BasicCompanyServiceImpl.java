package com.diluxue.diplus.boot.module.business.basic.company.service.impl;

import com.diluxue.diplus.boot.module.business.basic.company.domain.vo.BasicCompanyExcelVO;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import java.util.HashSet;
import java.util.Set;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.company.dao.BasicCompanyDao;
import com.diluxue.diplus.boot.module.business.basic.company.domain.dto.BasicCompanyAddDTO;
import com.diluxue.diplus.boot.module.business.basic.company.domain.dto.BasicCompanyUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.company.domain.dto.query.BasicCompanyQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.company.domain.entity.BasicCompanyEntity;
import com.diluxue.diplus.boot.module.business.basic.company.domain.vo.BasicCompanyVO;
import com.diluxue.diplus.boot.module.business.basic.company.service.BasicCompanyService;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 公司档案服务，统一校验记录范围、字段授权和档案版本。
 *
 * @author Codex
 * @since 2026/12/23
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BasicCompanyServiceImpl extends ServiceImpl<BasicCompanyDao, BasicCompanyEntity> implements BasicCompanyService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;

    @Resource
    private UserService auditUsers;


    private final BasicWarehouseDao warehouseDao;
    private final FieldAccess fields;
    private final BizNoUtil numbers;
    private final BasicCurrencyService currencies;
    private final FileService files;
    /**
     * 分页查询公司档案。
     *
     * 执行流程：步骤一 -> 固定档案排序并附加行范围 -> 步骤二 -> 同条件统计并组装授权输出。
     *
     * @param query 业务筛选条件
     * @return 当前页及同范围总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public PageResult<BasicCompanyVO> queryPage(BasicCompanyQueryDTO query) {
        // 表头条件与总数统计复用同一数据范围。
        log.info("公司档案 - 分页查询, pageNum: {}", query.getPageNum());
        // 忽略旧版自由排序，表头排序仅接受授权列。禁止负数页大小关闭分页。
        if (query.getPageNum() < 1 || query.getPageSize() < 1) {
            throw failure(UserErrorCode.PARAM_ERROR, "页码和页大小必须为正数", null);
        }
        // 当前业务不支持自定义排序。
        query.setSortItemList(null);
        // 由统一工具构造分页，并对列表与总数应用同一范围。
        Page<BasicCompanyEntity> page = super.page(PageUtil.convert2PageQuery(query), pageFields.restrict(query.toWrapper(), "basicCompany", query.getExtensionFilter()));
        // 转为受字段权限保护的视图。
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /**
     * 查询公司档案详情。
     *
     * 执行流程：步骤一 -> 按主键和范围查询 -> 步骤二 -> 未命中统一拒绝，否则按列表相同规则转换。
     *
     * @param id 档案标识
     * @return 档案资料
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public BasicCompanyVO queryDetail(Long id) {
        // 详情和列表使用相同的范围来源。
        log.info("公司档案 - 查询详情, id: {}", id);
        // 范围外与不存在保持相同结果。
        BasicCompanyEntity row = super.lambdaQuery().eq(BasicCompanyEntity::getId, id).one();
        if (row == null) {
            throw failure(UserErrorCode.DATA_NOT_EXIST, "档案不存在或不可访问", id);
        }
        // 同一映射确保详情和列表遵守相同的字段限制。
        return views(List.of(row), true).get(0);
    }

    /**
     * 批量转换公司档案视图。
     *
     * 执行流程：步骤一 -> 从实体复制公开属性 -> 步骤二 -> 交由统一序列化做字段裁剪。
     *
     * @param rows 当前范围内的有效档案集合
     * @return 保持原顺序的展示集合
     */
    private List<BasicCompanyVO> views(List<BasicCompanyEntity> rows, boolean detail) {
        // 使用明确登记的输出类，避免实体中的内部字段透出。
        List<BasicCompanyVO> result = BeanUtil.copyList(rows, BasicCompanyVO.class);
        fillReferences(result, detail);
        auditUsers.fillAuditNames(result, "basicCompany", detail);
        return result;
    }


    /** 执行流程：在授权范围锁定版本 -> 检查调用端版本 -> 按实体类型处理器读取最新资料。 */
    private BasicCompanyEntity lock(Long id, Integer version) {
        // 锁定后事务中的首次一致性读取可见该行最新状态。
        Integer locked = super.baseMapper.lockVersion(id);
        if (locked == null) throw failure(UserErrorCode.DATA_NOT_EXIST, "记录不存在或不可访问", id);
        if (!version.equals(locked)) throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", id);
        // 锁定记录后继续限定同一范围。
        return super.getById(id);
    }

    /** 执行流程：整理用户文本 -> 使用业务默认值 -> 保留显式清空。 */
    private void normalize(BasicCompanyEntity row) {
        row.setCode(StringUtils.stripToNull(row.getCode()));
        row.setName(StringUtils.stripToNull(row.getName()));
        row.setShortName(StringUtils.stripToNull(row.getShortName()));
        row.setLinkName(StringUtils.stripToNull(row.getLinkName()));
        row.setLinkTel(StringUtils.stripToNull(row.getLinkTel()));
        row.setCompanyAddress(StringUtils.stripToNull(row.getCompanyAddress()));
        if (row.getMultipleVouchers() == null) row.setMultipleVouchers(false);
        row.setTaxNo(StringUtils.stripToNull(row.getTaxNo()));
        row.setBankName(StringUtils.stripToNull(row.getBankName()));
        row.setBankAccount(StringUtils.stripToNull(row.getBankAccount()));
        row.setBankAddress(StringUtils.stripToNull(row.getBankAddress()));
        row.setNameEn(StringUtils.stripToNull(row.getNameEn()));
        row.setNameTw(StringUtils.stripToNull(row.getNameTw()));
        row.setNameJa(StringUtils.stripToNull(row.getNameJa()));
        row.setNameVi(StringUtils.stripToNull(row.getNameVi()));
    }

    /** 执行流程：确定建档范围 -> 核对依赖 -> 校验会话并写入，重复键回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_COMPANY_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增公司档案")
    public String create(BasicCompanyAddDTO input) {
        // 仅复制入口授权通过的业务字段。
        log.info("公司档案 - 新建, userId: {}", RequestUtil.getRequestUserId());
        var row = BeanUtil.copy(input, BasicCompanyEntity.class);
        normalize(row);
        validate(row, null);
        // 事务中校验当前会话，失败同步回滚关联更新。
        RequestUtil.verifyCurrentSession();
        try {
            check(super.save(row), "未能保存记录");
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "公司编码或名称已存在", null);
        }
        var createdId = row.getId().toString();
        pageFields.save("basicCompany",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /** 执行流程：锁定原行 -> 仅合并有权修改的提交属性 -> 验证依赖 -> 仅写差异。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_COMPANY_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改公司档案")
    public void update(BasicCompanyUpdateDTO input) {
        // 不读取或覆盖未获授权的客户端值。
        log.info("公司档案 - 编辑, id: {}", input.getId());
        var old = lock(input.getId(), input.getVersion());
        var original = BeanUtil.copy(old, BasicCompanyUpdateDTO.class);
        var row = BeanUtil.copy(fields.merge(original, input), BasicCompanyEntity.class);
        normalize(row);
        validate(row, old);
        // 只更新改变的列，包括显式清空。
        var update = Wrappers.lambdaUpdate(BasicCompanyEntity.class).eq(BasicCompanyEntity::getId, old.getId());
        var patch = new BasicCompanyEntity();
        update.set(!Objects.equals(old.getCode(), row.getCode()), BasicCompanyEntity::getCode, row.getCode());
        update.set(!Objects.equals(old.getName(), row.getName()), BasicCompanyEntity::getName, row.getName());
        update.set(!Objects.equals(old.getShortName(), row.getShortName()), BasicCompanyEntity::getShortName, row.getShortName());
        update.set(!Objects.equals(old.getLinkName(), row.getLinkName()), BasicCompanyEntity::getLinkName, row.getLinkName());
        update.set(!Objects.equals(old.getLinkTel(), row.getLinkTel()), BasicCompanyEntity::getLinkTel, row.getLinkTel());
        update.set(!Objects.equals(old.getCompanyAddress(), row.getCompanyAddress()), BasicCompanyEntity::getCompanyAddress, row.getCompanyAddress());
        update.set(!Objects.equals(old.getCurrencyId(), row.getCurrencyId()), BasicCompanyEntity::getCurrencyId, row.getCurrencyId());
        update.set(!Objects.equals(old.getSettleCurrencyId(), row.getSettleCurrencyId()), BasicCompanyEntity::getSettleCurrencyId, row.getSettleCurrencyId());
        update.set(!Objects.equals(old.getMultipleVouchers(), row.getMultipleVouchers()), BasicCompanyEntity::getMultipleVouchers, row.getMultipleVouchers());
        update.set(!Objects.equals(old.getTaxNo(), row.getTaxNo()), BasicCompanyEntity::getTaxNo, row.getTaxNo());
        update.set(!Objects.equals(old.getBankName(), row.getBankName()), BasicCompanyEntity::getBankName, row.getBankName());
        update.set(!Objects.equals(old.getBankAccount(), row.getBankAccount()), BasicCompanyEntity::getBankAccount, row.getBankAccount());
        update.set(!Objects.equals(old.getBankAddress(), row.getBankAddress()), BasicCompanyEntity::getBankAddress, row.getBankAddress());
        update.set(!Objects.equals(old.getSealFileId(), row.getSealFileId()), BasicCompanyEntity::getSealFileId, row.getSealFileId());
        update.set(!Objects.equals(old.getNameEn(), row.getNameEn()), BasicCompanyEntity::getNameEn, row.getNameEn());
        update.set(!Objects.equals(old.getNameTw(), row.getNameTw()), BasicCompanyEntity::getNameTw, row.getNameTw());
        update.set(!Objects.equals(old.getNameJa(), row.getNameJa()), BasicCompanyEntity::getNameJa, row.getNameJa());
        update.set(!Objects.equals(old.getNameVi(), row.getNameVi()), BasicCompanyEntity::getNameVi, row.getNameVi());
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("basicCompany", input.getId(), input.getExtensions(), false);
        if (!extensionsChanged && StringUtils.isBlank(update.getSqlSet())) return;
        persist(old, patch, update);
    }

    /** 执行流程：核实修改权 -> 校验版本和原状态 -> 按原状态更新。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_COMPANY_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "启停公司档案")
    public void updateStatus(BasicCompanyUpdateDTO.Status input) {
        // 启停有独立操作和字段权限。
        log.info("公司档案 - 启停, id: {}", input.getId());
        fields.requireEdit("basicCompany", "disabledFlag");
        // 启停或删除会改变仓库选用资格，先锁固定根，再锁公司。
        warehouseDao.lockRoot();
        // 在根锁内复核公司版本。
        var row = lock(input.getId(), input.getVersion());
        if (row.getDisabledFlag().equals(input.getDisabledFlag())) return;
        // 在同一更新条件中核对旧状态和版本号。
        persist(row, new BasicCompanyEntity(), Wrappers.lambdaUpdate(BasicCompanyEntity.class).eq(BasicCompanyEntity::getId, row.getId())
                .eq(BasicCompanyEntity::getDisabledFlag, row.getDisabledFlag()).set(BasicCompanyEntity::getDisabledFlag, input.getDisabledFlag()));
    }

    /** 执行流程：锁定公司记录 -> 校验版本 -> 按版本逻辑删除。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_COMPANY_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除公司档案")
    public void delete(BasicCompanyUpdateDTO input) {
        // 记录删除对象，失败时仅提示引用类别。
        log.info("公司档案 - 删除, id: {}", input.getId());
        // 启停或删除会改变仓库选用资格，先锁固定根，再锁公司。
        warehouseDao.lockRoot();
        // 在根锁内复核公司版本。
        var row = lock(input.getId(), input.getVersion());
        check(!super.baseMapper.usedByOrder(row.getId()), "已有单据引用，不能删除");
        // 引用检查不限于操作者能查看的档案。
        check(!super.baseMapper.referenced(row.getId()), "已有往来单位或仓库引用，不能删除");
        persist(row, new BasicCompanyEntity(), Wrappers.lambdaUpdate(BasicCompanyEntity.class).eq(BasicCompanyEntity::getId, row.getId())
                .set(BasicCompanyEntity::getDeleted, true));
    }

    /** 执行流程：绑定旧版本 -> 复核会话和范围 -> 检查受影响行数及唯一约束。 */
    private void persist(BasicCompanyEntity current, BasicCompanyEntity patch, LambdaUpdateWrapper<BasicCompanyEntity> update) {
        // 带实体更新触发乐观锁和审计字段填充。
        patch.setVersion(current.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            if (!super.update(patch, update)) {
                throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", current.getId());
            }
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "公司编码或名称已存在", current.getId());
        }
    }

    /** 执行流程：验证跨字段条件 -> 不满足时返回业务错误并回滚。 */
    private static void check(boolean valid, String message) {
        if (!valid) throw failure(UserErrorCode.PARAM_ERROR, message, null);
    }

    /**
     * 统一记录并构造业务拒绝。
     *
     * 执行流程：步骤一 -> 按项目错误码构造异常 -> 步骤二 -> 仅记录定位主键后返回异常。
     *
     * @param code 业务错误类别
     * @param reason 可公开的提示
     * @param id 定位标识，未分配时为空
     * @return 供抛出的业务异常
     */
    private static BusinessException failure(UserErrorCode code, String reason, Long id) {
        // 消息中不包含用户提交的档案原值或越界记录信息。
        BusinessException error = new BusinessException(code, reason);
        // 调用点抛出此异常，触发整体回滚。
        log.error("公司档案 - 操作被拒绝, id: {}", id, error);
        return error;
    }


    /** 未改动的历史关联原样保留。新选择以及主动清空均须有来源权限。 */
    private void validate(BasicCompanyEntity row, BasicCompanyEntity old) {
        if (old == null) {
            row.setAutoCode(row.getCode() == null);
            if (row.getAutoCode()) row.setCode(numbers.generateOrderNo(BizOrderTypeEnum.BASIC_COMPANY));
        } else {
            check(row.getCode() != null, "公司编码不能为空");
            check(!Boolean.TRUE.equals(old.getAutoCode()) || old.getCode().equals(row.getCode()), "自动编码不可修改");
        }
        if (!Objects.equals(row.getCurrencyId(), old == null ? null : old.getCurrencyId())) {
            currencies.verifyReference(row.getCurrencyId());
        }
        if (!Objects.equals(row.getSettleCurrencyId(), old == null ? null : old.getSettleCurrencyId())) {
            currencies.verifyReference(row.getSettleCurrencyId());
        }
        if (row.getSealFileId() != null && (old == null || !Objects.equals(old.getSealFileId(), row.getSealFileId()))) {
            // 新印章只能绑定文件管理中本人上传或有管理权的图片。
            var access = RequestUtil.getUserPermission();
            if (access == null || access.getPermissionList() == null
                    || !access.getPermissionList().contains("support:file:upload")) {
                throw failure(UserErrorCode.NO_PERMISSION, "请先取得文件上传权限", null);
            }
            var images = files.getFileListByIds(List.of(row.getSealFileId()));
            check(images.size() == 1 && (access.getPermissionList().contains("support:file:query")
                    || Objects.equals(images.get(0).getCreateBy(), RequestUtil.getRequestUserId())), "印章图片不存在或不可用");
            check(images.size() == 1 && StringUtils.equalsAnyIgnoreCase(images.get(0).getFileType(), "jpg", "jpeg", "png", "webp"),
                    "请从文件管理选择有效的 JPG、PNG 或 WebP 印章");
        }
    }

    /** 先核对公司字段，再通过币种服务批量复核来源。不可见时不输出关联主键。 */
    private void fillReferences(List<BasicCompanyVO> result, boolean detail) {
        Set<Long> ids = new HashSet<>();
        boolean standard = fields.canView("basicCompany", "currencyId");
        boolean settle = fields.canView("basicCompany", "settleCurrencyId");
        for (var row : result) {
            if (standard && row.getCurrencyId() != null) ids.add(row.getCurrencyId());
            if (settle && row.getSettleCurrencyId() != null) ids.add(row.getSettleCurrencyId());
        }
        var labels = currencies.referenceLabels(ids);
        for (var row : result) {
            if (row.getCurrencyId() != null) {
                row.setCurrencyName(labels.get(row.getCurrencyId()));
                if (row.getCurrencyName() == null) row.setCurrencyId(null);
            }
            if (row.getSettleCurrencyId() != null) {
                row.setSettleCurrencyName(labels.get(row.getSettleCurrencyId()));
                if (row.getSettleCurrencyName() == null) row.setSettleCurrencyId(null);
            }
            if (detail && row.getSealFileId() != null && fields.canView("basicCompany", "sealFileId")) {
                // 仅交给预览控件必要的文件数据，不携带上传人员或关联业务身份。
                files.getFileListByIds(List.of(row.getSealFileId())).stream().findFirst().ifPresent(file -> {
                    file.setCreateBy(null);
                    file.setCreatorName(null);
                    file.setBusinessId(null);
                    row.setSeal(file);
                });
            }
        }
    }

    @Override
    public List<SelectOptionVO> queryOptions() {
        if (!fields.canView("basicCompany", "name")) return List.of();
        boolean code = fields.canView("basicCompany", "code");
        return super.lambdaQuery().eq(BasicCompanyEntity::getDisabledFlag, false)
                .orderByDesc(BasicCompanyEntity::getCreateTime, BasicCompanyEntity::getId).list().stream()
                .map(row -> new SelectOptionVO(row.getId(), code ? row.getCode() + " · " + row.getName() : row.getName())).toList();
    }

    /** 复用列表筛选和来源权限，最终列在 ExcelUtil 写流前再次裁剪。 */
    @Override
    public List<BasicCompanyExcelVO> exportRows(BasicCompanyQueryDTO query) {
        var rows = views(super.list(pageFields.restrict(query.toWrapper(), "basicCompany", query.getExtensionFilter())), false);
        return rows.stream().map(v -> {
            var row = new BasicCompanyExcelVO();
            row.setCode(v.getCode());
            row.setName(v.getName());
            row.setShortName(v.getShortName());
            row.setDisabledFlag(Boolean.TRUE.equals(v.getDisabledFlag()) ? "是" : "否");
            row.setLinkName(v.getLinkName());
            row.setLinkTel(v.getLinkTel());
            row.setCompanyAddress(v.getCompanyAddress());
            row.setCurrencyName(v.getCurrencyName());
            row.setSettleCurrencyName(v.getSettleCurrencyName());
            row.setMultipleVouchers(Boolean.TRUE.equals(v.getMultipleVouchers()) ? "是" : "否");
            row.setTaxNo(v.getTaxNo());
            row.setBankName(v.getBankName());
            row.setBankAccount(v.getBankAccount());
            row.setBankAddress(v.getBankAddress());
            row.setNameEn(v.getNameEn());
            row.setNameTw(v.getNameTw());
            row.setNameJa(v.getNameJa());
            row.setNameVi(v.getNameVi());
            return row;
        }).toList();
    }

    @Resource
    private org.springframework.beans.factory.ObjectProvider<BasicCompanyService> self;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveImported(List<BasicCompanyAddDTO> prepared) {
        prepared.forEach(self.getObject()::create);
    }
}

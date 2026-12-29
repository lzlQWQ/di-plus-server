package com.diluxue.diplus.boot.module.business.basic.deliveryaddress.service.impl;

import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.vo.BasicDeliveryAddressExcelVO;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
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
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.dao.BasicDeliveryAddressDao;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.dto.BasicDeliveryAddressAddDTO;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.dto.BasicDeliveryAddressUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.dto.query.BasicDeliveryAddressQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.entity.BasicDeliveryAddressEntity;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.vo.BasicDeliveryAddressVO;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.service.BasicDeliveryAddressService;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 送货地址档案服务，统一校验记录范围、字段授权和档案版本。
 *
 * @author Codex
 * @since 2026/12/24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BasicDeliveryAddressServiceImpl extends ServiceImpl<BasicDeliveryAddressDao, BasicDeliveryAddressEntity> implements BasicDeliveryAddressService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;

    @Resource
    private UserService auditUsers;

    private final FieldAccess fields;
    private final BizNoUtil numbers;

    /**
     * 分页查询送货地址档案。
     *
     * 执行流程：步骤一 -> 固定档案排序并附加行范围 -> 步骤二 -> 同条件统计并组装授权输出。
     *
     * @param query 业务筛选条件
     * @return 当前页及同范围总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public PageResult<BasicDeliveryAddressVO> queryPage(BasicDeliveryAddressQueryDTO query) {
        // 表头条件与总数统计复用同一数据范围。
        log.info("送货地址档案 - 分页查询, pageNum: {}", query.getPageNum());
        // 忽略旧版自由排序，表头排序仅接受授权列。禁止负数页大小关闭分页。
        if (query.getPageNum() < 1 || query.getPageSize() < 1) {
            throw failure(UserErrorCode.PARAM_ERROR, "页码和页大小必须为正数", null);
        }
        // 当前业务不支持自定义排序。
        query.setSortItemList(null);
        // 由统一工具构造分页，并对列表与总数应用同一范围。
        Page<BasicDeliveryAddressEntity> page = super.page(PageUtil.convert2PageQuery(query), pageFields.restrict(query.toWrapper(), "basicDeliveryAddress", query.getExtensionFilter()));
        // 转为受字段权限保护的视图。
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /**
     * 查询送货地址档案详情。
     *
     * 执行流程：步骤一 -> 按主键和范围查询 -> 步骤二 -> 未命中统一拒绝，否则按列表相同规则转换。
     *
     * @param id 档案标识
     * @return 档案资料
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public BasicDeliveryAddressVO queryDetail(Long id) {
        // 详情和列表使用相同的范围来源。
        log.info("送货地址档案 - 查询详情, id: {}", id);
        // 范围外与不存在保持相同结果。
        BasicDeliveryAddressEntity row = super.lambdaQuery().eq(BasicDeliveryAddressEntity::getId, id).one();
        if (row == null) {
            throw failure(UserErrorCode.DATA_NOT_EXIST, "档案不存在或不可访问", id);
        }
        // 同一映射确保详情和列表遵守相同的字段限制。
        return views(List.of(row), true).get(0);
    }

    /**
     * 批量转换送货地址档案视图。
     *
     * 执行流程：步骤一 -> 从实体复制公开属性 -> 步骤二 -> 交由统一序列化做字段裁剪。
     *
     * @param rows 当前范围内的有效档案集合
     * @return 保持原顺序的展示集合
     */
    private List<BasicDeliveryAddressVO> views(List<BasicDeliveryAddressEntity> rows, boolean detail) {
        // 使用明确登记的输出类，避免实体中的内部字段透出。
        List<BasicDeliveryAddressVO> result = BeanUtil.copyList(rows, BasicDeliveryAddressVO.class);
        auditUsers.fillAuditNames(result, "basicDeliveryAddress", detail);
        return result;
    }

    /** 执行流程：在授权范围锁定版本 -> 检查调用端版本 -> 按实体类型处理器读取最新资料。 */
    private BasicDeliveryAddressEntity lock(Long id, Integer version) {
        // 锁定后事务中的首次一致性读取可见该行最新状态。
        Integer locked = super.baseMapper.lockVersion(id);
        if (locked == null) throw failure(UserErrorCode.DATA_NOT_EXIST, "记录不存在或不可访问", id);
        if (!version.equals(locked)) throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", id);
        // 锁定记录后继续限定同一范围。
        return super.getById(id);
    }

    /** 执行流程：整理用户文本 -> 使用业务默认值 -> 保留显式清空。 */
    private void normalize(BasicDeliveryAddressEntity row) {
        row.setCode(StringUtils.stripToNull(row.getCode()));
        row.setName(StringUtils.stripToNull(row.getName()));
        row.setShortName(StringUtils.stripToNull(row.getShortName()));
        row.setAddress(StringUtils.stripToNull(row.getAddress()));
        row.setLinkName(StringUtils.stripToNull(row.getLinkName()));
        row.setLinkTel(StringUtils.stripToNull(row.getLinkTel()));
        row.setFax(StringUtils.stripToNull(row.getFax()));
        row.setPostalCode(StringUtils.stripToNull(row.getPostalCode()));
        if (row.getFactoryDeliveryAddress() == null) row.setFactoryDeliveryAddress(false);
        row.setNameEn(StringUtils.stripToNull(row.getNameEn()));
        row.setAddressEn(StringUtils.stripToNull(row.getAddressEn()));
        row.setNameJa(StringUtils.stripToNull(row.getNameJa()));
        row.setAddressJa(StringUtils.stripToNull(row.getAddressJa()));
        row.setRemark(StringUtils.stripToNull(row.getRemark()));
    }

    /** 执行流程：确定建档范围 -> 核对依赖 -> 校验会话并写入，重复键回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_DELIVERY_ADDRESS_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增送货地址档案")
    public String create(BasicDeliveryAddressAddDTO input) {
        // 仅复制入口授权通过的业务字段。
        log.info("送货地址档案 - 新建, userId: {}", RequestUtil.getRequestUserId());
        var row = BeanUtil.copy(input, BasicDeliveryAddressEntity.class);
        normalize(row);
        validate(row, null);
        // 事务中校验当前会话，失败同步回滚关联更新。
        RequestUtil.verifyCurrentSession();
        try {
            check(super.save(row), "未能保存记录");
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "编码或名称已存在", null);
        }
        var createdId = row.getId().toString();
        pageFields.save("basicDeliveryAddress",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /** 执行流程：锁定原行 -> 仅合并有权修改的提交属性 -> 验证依赖 -> 仅写差异。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_DELIVERY_ADDRESS_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改送货地址档案")
    public void update(BasicDeliveryAddressUpdateDTO input) {
        // 不读取或覆盖未获授权的客户端值。
        log.info("送货地址档案 - 编辑, id: {}", input.getId());
        var old = lock(input.getId(), input.getVersion());
        var original = BeanUtil.copy(old, BasicDeliveryAddressUpdateDTO.class);
        var row = BeanUtil.copy(fields.merge(original, input), BasicDeliveryAddressEntity.class);
        normalize(row);
        validate(row, old);
        // 只更新改变的列，包括显式清空。
        var update = Wrappers.lambdaUpdate(BasicDeliveryAddressEntity.class).eq(BasicDeliveryAddressEntity::getId, old.getId());
        var patch = new BasicDeliveryAddressEntity();
        if (fields.submitted(input, "code") && !Objects.equals(old.getCode(), row.getCode())) {
            update.set(BasicDeliveryAddressEntity::getCode, row.getCode()).set(BasicDeliveryAddressEntity::getAutoCode, false);
        }
        update.set(!Objects.equals(old.getName(), row.getName()), BasicDeliveryAddressEntity::getName, row.getName());
        update.set(!Objects.equals(old.getShortName(), row.getShortName()), BasicDeliveryAddressEntity::getShortName, row.getShortName());
        update.set(!Objects.equals(old.getAddress(), row.getAddress()), BasicDeliveryAddressEntity::getAddress, row.getAddress());
        update.set(!Objects.equals(old.getLinkName(), row.getLinkName()), BasicDeliveryAddressEntity::getLinkName, row.getLinkName());
        update.set(!Objects.equals(old.getLinkTel(), row.getLinkTel()), BasicDeliveryAddressEntity::getLinkTel, row.getLinkTel());
        update.set(!Objects.equals(old.getFax(), row.getFax()), BasicDeliveryAddressEntity::getFax, row.getFax());
        update.set(!Objects.equals(old.getPostalCode(), row.getPostalCode()), BasicDeliveryAddressEntity::getPostalCode, row.getPostalCode());
        update.set(!Objects.equals(old.getFactoryDeliveryAddress(), row.getFactoryDeliveryAddress()), BasicDeliveryAddressEntity::getFactoryDeliveryAddress, row.getFactoryDeliveryAddress());
        update.set(!Objects.equals(old.getNameEn(), row.getNameEn()), BasicDeliveryAddressEntity::getNameEn, row.getNameEn());
        update.set(!Objects.equals(old.getAddressEn(), row.getAddressEn()), BasicDeliveryAddressEntity::getAddressEn, row.getAddressEn());
        update.set(!Objects.equals(old.getNameJa(), row.getNameJa()), BasicDeliveryAddressEntity::getNameJa, row.getNameJa());
        update.set(!Objects.equals(old.getAddressJa(), row.getAddressJa()), BasicDeliveryAddressEntity::getAddressJa, row.getAddressJa());
        update.set(!Objects.equals(old.getRemark(), row.getRemark()), BasicDeliveryAddressEntity::getRemark, row.getRemark());
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("basicDeliveryAddress", input.getId(), input.getExtensions(), false);
        if (!extensionsChanged && StringUtils.isBlank(update.getSqlSet())) return;
        persist(old, patch, update);
    }

    /** 核实默认地址修改权及原版本，切换默认标记。唯一索引防止并发设置多个默认地址。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_DELIVERY_ADDRESS_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "切换默认送货地址")
    public void updateDefault(BasicDeliveryAddressUpdateDTO input) {
        log.info("送货地址档案 - 切换默认, id: {}", input.getId());
        fields.requireEdit("basicDeliveryAddress", "defaultFlag");
        var row = lock(input.getId(), input.getVersion());
        check(!row.getDisabledFlag(), "停用地址不能设为默认");
        if (!row.getDefaultFlag()) {
            check(super.lambdaQuery().eq(BasicDeliveryAddressEntity::getDefaultFlag, true).count() == 0, "请先取消原默认地址");
        }
        // 切换须同时匹配版本和原标记，重放不会反向切换。
        persist(row, new BasicDeliveryAddressEntity(), Wrappers.lambdaUpdate(BasicDeliveryAddressEntity.class)
                .eq(BasicDeliveryAddressEntity::getId, row.getId()).eq(BasicDeliveryAddressEntity::getDefaultFlag, row.getDefaultFlag())
                .set(BasicDeliveryAddressEntity::getDefaultFlag, !row.getDefaultFlag()));
    }

    /** 执行流程：核实修改权 -> 校验版本和原状态 -> 按原状态更新。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_DELIVERY_ADDRESS_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "启停送货地址档案")
    public void updateStatus(BasicDeliveryAddressUpdateDTO.Status input) {
        // 启停有独立操作和字段权限。
        log.info("送货地址档案 - 启停, id: {}", input.getId());
        fields.requireEdit("basicDeliveryAddress", "disabledFlag");
        var row = lock(input.getId(), input.getVersion());
        if (row.getDisabledFlag().equals(input.getDisabledFlag())) return;
        check(!row.getDefaultFlag(), "请先取消默认地址");
        // 在同一更新条件中核对旧状态和版本号。
        persist(row, new BasicDeliveryAddressEntity(), Wrappers.lambdaUpdate(BasicDeliveryAddressEntity.class).eq(BasicDeliveryAddressEntity::getId, row.getId())
                .eq(BasicDeliveryAddressEntity::getDisabledFlag, row.getDisabledFlag()).set(BasicDeliveryAddressEntity::getDisabledFlag, input.getDisabledFlag()));
    }

    /** 执行流程：锁定送货地址记录 -> 校验版本 -> 按版本逻辑删除。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.BASIC_DELIVERY_ADDRESS_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除送货地址档案")
    public void delete(BasicDeliveryAddressUpdateDTO input) {
        // 删除与停用复用相同的引用校验。
        log.info("送货地址档案 - 删除, id: {}", input.getId());
        var row = lock(input.getId(), input.getVersion());
        check(!row.getDefaultFlag(), "请先取消默认地址");
        check(!super.baseMapper.usedByOrder(row.getId()), "已有单据引用，不能删除");
        persist(row, new BasicDeliveryAddressEntity(), Wrappers.lambdaUpdate(BasicDeliveryAddressEntity.class).eq(BasicDeliveryAddressEntity::getId, row.getId())
                .set(BasicDeliveryAddressEntity::getDeleted, true));
    }

    /** 执行流程：绑定旧版本 -> 复核会话和范围 -> 检查受影响行数及唯一约束。 */
    private void persist(BasicDeliveryAddressEntity current, BasicDeliveryAddressEntity patch, LambdaUpdateWrapper<BasicDeliveryAddressEntity> update) {
        // 带实体更新触发乐观锁和审计字段填充。
        patch.setVersion(current.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            if (!super.update(patch, update)) {
                throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", current.getId());
            }
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "编码或名称已存在", current.getId());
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
        log.error("送货地址档案 - 操作被拒绝, id: {}", id, error);
        return error;
    }

    /** 未改动的历史关联原样保留。新选择以及主动清空均须有来源权限。 */
    private void validate(BasicDeliveryAddressEntity row, BasicDeliveryAddressEntity old) {
        if (old == null) {
            row.setAutoCode(row.getCode() == null);
            if (row.getAutoCode()) row.setCode(numbers.generateOrderNo(BizOrderTypeEnum.BASIC_DELIVERY_ADDRESS));
        } else {
            check(row.getCode() != null, "档案编码不能为空");
        }
    }

    @Override
    public List<SelectOptionVO> queryOptions() {
        if (!fields.canView("basicDeliveryAddress", "name")) return List.of();
        boolean code = fields.canView("basicDeliveryAddress", "code");
        // 只对具备默认标记查看权的账号置顶及标识默认项。
        boolean showDefault = fields.canView("basicDeliveryAddress", "defaultFlag");
        return super.lambdaQuery().eq(BasicDeliveryAddressEntity::getDisabledFlag, false)
                .orderByDesc(showDefault, BasicDeliveryAddressEntity::getDefaultFlag)
                .orderByDesc(BasicDeliveryAddressEntity::getCreateTime, BasicDeliveryAddressEntity::getId).list().stream()
                .map(row -> new SelectOptionVO(row.getId(), (showDefault && Boolean.TRUE.equals(row.getDefaultFlag()) ? "【默认】" : "")
                        + (code ? row.getCode() + " · " + row.getName() : row.getName()))).toList();
    }

    /** 复用列表筛选和来源权限，最终列在 ExcelUtil 写流前再次裁剪。 */
    @Override
    public List<BasicDeliveryAddressExcelVO> exportRows(BasicDeliveryAddressQueryDTO query) {
        var rows = views(super.list(pageFields.restrict(query.toWrapper(), "basicDeliveryAddress", query.getExtensionFilter())), false);
        return rows.stream().map(v -> {
            var row = new BasicDeliveryAddressExcelVO();
            row.setCode(v.getCode());
            row.setName(v.getName());
            row.setShortName(v.getShortName());
            row.setAddress(v.getAddress());
            row.setLinkName(v.getLinkName());
            row.setLinkTel(v.getLinkTel());
            row.setFax(v.getFax());
            row.setPostalCode(v.getPostalCode());
            row.setFactoryDeliveryAddress(Boolean.TRUE.equals(v.getFactoryDeliveryAddress()) ? "是" : "否");
            row.setNameEn(v.getNameEn());
            row.setAddressEn(v.getAddressEn());
            row.setNameJa(v.getNameJa());
            row.setAddressJa(v.getAddressJa());
            row.setRemark(v.getRemark());
            row.setDefaultFlag(Boolean.TRUE.equals(v.getDefaultFlag()) ? "是" : "否");
            row.setDisabledFlag(Boolean.TRUE.equals(v.getDisabledFlag()) ? "是" : "否");
            return row;
        }).toList();
    }

    @Resource
    private org.springframework.beans.factory.ObjectProvider<BasicDeliveryAddressService> self;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveImported(List<BasicDeliveryAddressAddDTO> prepared) {
        prepared.forEach(self.getObject()::create);
    }
}

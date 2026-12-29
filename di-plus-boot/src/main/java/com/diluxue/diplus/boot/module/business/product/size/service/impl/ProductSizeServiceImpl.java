package com.diluxue.diplus.boot.module.business.product.size.service.impl;

import com.diluxue.diplus.boot.module.business.product.common.domain.dto.ProductDispatchDTO;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.product.size.dao.ProductSizeDao;
import com.diluxue.diplus.boot.module.business.product.size.domain.dto.ProductSizeAddDTO;
import com.diluxue.diplus.boot.module.business.product.size.domain.dto.ProductSizeUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.size.domain.dto.query.ProductSizeQueryDTO;
import com.diluxue.diplus.boot.module.business.product.size.domain.entity.ProductSizeEntity;
import com.diluxue.diplus.boot.module.business.product.size.domain.vo.ProductSizeVO;
import com.diluxue.diplus.boot.module.business.product.size.service.ProductSizeService;
import com.diluxue.diplus.boot.module.business.product.sizegroup.dao.ProductSizeGroupDao;
import com.diluxue.diplus.boot.module.business.product.sizepart.dao.ProductSizePartCategoryDao;
import com.diluxue.diplus.boot.module.business.product.sizepart.dao.ProductSizePartValueDao;
import com.diluxue.diplus.boot.module.business.product.sizegroup.domain.entity.ProductSizeGroupEntity;
import com.diluxue.diplus.boot.module.business.product.sizegroup.service.ProductSizeGroupService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 尺码档案服务，统一校验记录范围、字段授权和档案版本。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductSizeServiceImpl extends ServiceImpl<ProductSizeDao, ProductSizeEntity> implements ProductSizeService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;

    @Resource
    private UserService auditUsers;


    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final ProductSizeGroupService parents;
    private final ProductSizeGroupDao parentDao;
    private final BizNoUtil numbers;
    private final ProductSizePartCategoryDao productSizePartCategoryDao;
    private final ProductSizePartValueDao productSizePartValueDao;

    /**
     * 分页查询尺码档案。
     *
     * 执行流程：步骤一 -> 固定档案排序并附加行范围 -> 步骤二 -> 同条件统计并组装授权输出。
     *
     * @param query 业务筛选条件
     * @return 当前页及同范围总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public PageResult<ProductSizeVO> queryPage(ProductSizeQueryDTO query) {
        // 表头条件与总数统计复用同一数据范围。
        log.info("尺码档案 - 分页查询, pageNum: {}", query.getPageNum());
        // 忽略旧版自由排序，表头排序仅接受授权列。禁止负数页大小关闭分页。
        if (query.getPageNum() < 1 || query.getPageSize() < 1) {
            throw failure(UserErrorCode.PARAM_ERROR, "页码和页大小必须为正数", null);
        }
        // 不能通过筛选条件猜测范围外档案的归属。
        checkFilter(query.getGroupId());
        // 当前业务不支持自定义排序。
        query.setSortItemList(null);
        // 由统一工具构造分页，并对列表与总数应用同一范围。
        Page<ProductSizeEntity> page = super.page(PageUtil.convert2PageQuery(query), scopes.read(pageFields.restrict(query.toWrapper(), "productSize", query.getExtensionFilter()), DataScopeTypeEnum.PRODUCT_SIZE, ProductSizeEntity::getDepartmentId));
        // 转为受字段权限保护的视图。
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /**
     * 按条件查询尺码档案。
     *
     * 执行流程：步骤一 -> 构造过滤及范围 -> 步骤二 -> 按档案顺序返回受控视图。
     *
     * @param query 业务筛选条件
     * @return 筛选后的有序列表
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public List<ProductSizeVO> queryList(ProductSizeQueryDTO query) {
        // 只记录调用者，避免记录业务搜索词。
        log.info("尺码档案 - 条件列表, userId: {}", RequestUtil.getRequestUserId());
        // 不能通过筛选条件猜测范围外档案的归属。
        checkFilter(query.getGroupId());
        // 完整列表用于树形导航或多行选取，不允许越过当前范围。
        return views(super.list(scopes.read(pageFields.restrict(query.toWrapper(), "productSize", query.getExtensionFilter()), DataScopeTypeEnum.PRODUCT_SIZE, ProductSizeEntity::getDepartmentId)), false);
    }

    /**
     * 查询尺码档案详情。
     *
     * 执行流程：步骤一 -> 按主键和范围查询 -> 步骤二 -> 未命中统一拒绝，否则按列表相同规则转换。
     *
     * @param id 档案标识
     * @return 档案资料
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public ProductSizeVO queryDetail(Long id) {
        // 详情和列表使用相同的范围来源。
        log.info("尺码档案 - 查询详情, id: {}", id);
        // 范围外与不存在保持相同结果。
        ProductSizeEntity row = scopes.read(super.lambdaQuery().eq(ProductSizeEntity::getId, id), DataScopeTypeEnum.PRODUCT_SIZE, ProductSizeEntity::getDepartmentId).one();
        if (row == null) {
            throw failure(UserErrorCode.DATA_NOT_EXIST, "档案不存在或不可访问", id);
        }
        // 同一映射确保详情和列表遵守相同的字段限制。
        return views(List.of(row), true).get(0);
    }

    /**
     * 限制按关联主键筛选的入口，防止通过总数反查无权访问的上级。
     *
     * 执行流程：步骤一 -> 未提供筛选时直接返回 -> 步骤二 -> 按上级自己的数据范围验证，不可见时拒绝。
     *
     * @param id 用户指定的上级档案主键
     * @throws BusinessException 上级不在可见范围
     */
    private void checkFilter(Long id) {
        // 完整导航不依赖客户端提供关联标识。
        if (id == null) {
            return;
        }
        // 仅核验可见性，不获取上级档案的任何展示资料。
        if (!scopes.query(parents.lambdaQuery().eq(ProductSizeGroupEntity::getId, id),
                DataScopeTypeEnum.PRODUCT_SIZE_GROUP, ProductSizeGroupEntity::getDepartmentId).exists()) {
            throw failure(UserErrorCode.DATA_NOT_EXIST, "关联档案不存在或不可访问", id);
        }
    }

    /**
     * 批量转换尺码档案视图。
     *
     * 执行流程：步骤一 -> 从实体复制公开属性 -> 步骤二 -> 过滤不可见关联并交由统一序列化做字段裁剪。
     *
     * @param rows 当前范围内的有效档案集合
     * @return 保持原顺序的展示集合
     */
    private List<ProductSizeVO> views(List<ProductSizeEntity> rows, boolean detail) {
        // 使用明确登记的输出类，避免实体中的内部字段透出。
        List<ProductSizeVO> result = BeanUtil.copyList(rows, ProductSizeVO.class);
        auditUsers.fillAuditNames(result, "productSize", detail);
        // 只用可信主记录上的关系主键收敛关联范围，不向前端暴露范围外的父节点。
        Set<Long> links = rows.stream().map(ProductSizeEntity::getGroupId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (!links.isEmpty()) {
            // 批量读取允许展示的关系主键，避免逐行查库。
            Set<Long> visible = scopes.query(parents.lambdaQuery().select(ProductSizeGroupEntity::getId)
                            .in(ProductSizeGroupEntity::getId, links), DataScopeTypeEnum.PRODUCT_SIZE_GROUP, ProductSizeGroupEntity::getDepartmentId)
                    .list().stream().map(ProductSizeGroupEntity::getId).collect(Collectors.toSet());
            // 不改变源实体或真实关联。
            result.stream().filter(row -> !visible.contains(row.getGroupId())).forEach(row -> row.setGroupId(null));
        }
        return result;
    }

    /**
     * 统一编码、名称及其他文本的入库语义。
     *
     * 执行流程：步骤一 -> 去除文字首尾空白 -> 步骤二 -> 将可选空串归一为空值。
     *
     * @param row 拟写入的独立副本
     * @param original 仅归一化相对原记录已变化的文字，新增时为空
     */
    private void normalize(ProductSizeEntity row, ProductSizeEntity original) {
        row.setCustomerCode(StringUtils.stripToNull(row.getCustomerCode()));
        row.setCustomerProductName(StringUtils.stripToNull(row.getCustomerProductName()));
        // 尺码编码去除首尾空白，空选填统一写空值。
        if (original == null || !Objects.equals(original.getCode(), row.getCode())) {
            row.setCode(StringUtils.stripToNull(row.getCode()));
        }
        // 尺码名称去除首尾空白，空选填统一写空值。
        if (original == null || !Objects.equals(original.getName(), row.getName())) {
            row.setName(StringUtils.stripToNull(row.getName()));
        }
        // 尺码别名去除首尾空白，空选填统一写空值。
        if (original == null || !Objects.equals(original.getAliasName(), row.getAliasName())) {
            row.setAliasName(StringUtils.stripToNull(row.getAliasName()));
        }
        // 号型去除首尾空白，空选填统一写空值。
        if (original == null || !Objects.equals(original.getSizeSpec(), row.getSizeSpec())) {
            row.setSizeSpec(StringUtils.stripToNull(row.getSizeSpec()));
        }
        // 杯型去除首尾空白，空选填统一写空值。
        if (original == null || !Objects.equals(original.getCupModel(), row.getCupModel())) {
            row.setCupModel(StringUtils.stripToNull(row.getCupModel()));
        }
        // 型号 1去除首尾空白，空选填统一写空值。
        if (original == null || !Objects.equals(original.getModel1(), row.getModel1())) {
            row.setModel1(StringUtils.stripToNull(row.getModel1()));
        }
        // 型号 2去除首尾空白，空选填统一写空值。
        if (original == null || !Objects.equals(original.getModel2(), row.getModel2())) {
            row.setModel2(StringUtils.stripToNull(row.getModel2()));
        }
        // 型号 3去除首尾空白，空选填统一写空值。
        if (original == null || !Objects.equals(original.getModel3(), row.getModel3())) {
            row.setModel3(StringUtils.stripToNull(row.getModel3()));
        }
        // 型号 4去除首尾空白，空选填统一写空值。
        if (original == null || !Objects.equals(original.getModel4(), row.getModel4())) {
            row.setModel4(StringUtils.stripToNull(row.getModel4()));
        }
    }

    /**
     * 锁定并验证关联档案。
     *
     * 执行流程：步骤一 -> 解析关联档案的独立范围 -> 步骤二 -> 锁定目标，越界或不存在则拒绝。
     *
     * @param id 关联主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    private void checkParent(Long id) {
        // 不能将当前档案的范围当作上级档案的范围。
        if (parentDao.lockTarget(id, resolver.resolve(DataScopeTypeEnum.PRODUCT_SIZE_GROUP)) == null) {
            throw failure(UserErrorCode.DATA_NOT_EXIST, "所属档案不存在或不可访问", id);
        }
    }

    /**
     * 检查原版本并锁定业务目标。
     *
     * 执行流程：步骤一 -> 按范围锁定最新行 -> 步骤二 -> 越界或版本不一致则中止，否则返回当前记录。
     *
     * @param id 目标主键
     * @param version 客户端持有的版本
     * @param scope 当前账号的业务范围
     * @return 已锁定的原值
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    private ProductSizeEntity lock(Long id, Integer version, ResolvedDataScope scope) {
        // 只依赖锁后读取的真实状态。
        ProductSizeEntity row = super.baseMapper.lockTarget(id, scope);
        if (row == null) {
            throw failure(UserErrorCode.DATA_NOT_EXIST, "档案不存在或不可访问", id);
        }
        if (!version.equals(row.getVersion())) {
            throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "档案已变更，请刷新后重试", id);
        }
        return row;
    }

    /**
     * 切换逻辑删除标记并保留业务唯一键。
     *
     * 执行流程：步骤一 -> 按当前操作者填充审计列 -> 步骤二 -> 再次验证会话后按范围、原状态及版本切换，未命中抛出冲突。
     *
     * @param row 已锁定记录
     * @param deleted 删除为真，恢复为假
     * @param scope 当前业务数据范围
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    private void changeDeletion(ProductSizeEntity row, boolean deleted, ResolvedDataScope scope) {
        // 自定义 SQL 与普通更新使用同一操作者和业务时区。
        row.setUpdateBy(RequestUtil.getRequestUserId());
        row.setUpdateTime(DateUtil.now());
        // 写入前最后一次复核，防止等待锁期间授权发生变化。
        RequestUtil.verifyCurrentSession();
        // 原状态和旧版本必须同时有效。
        if (super.baseMapper.changeDeletion(row, deleted, scope) != 1) {
            throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "档案状态已变更，请刷新后重试", row.getId());
        }
    }

    /**
     * 校验新增记录归属。
     *
     * 执行流程：步骤一 -> 由会话提取建档部门 -> 步骤二 -> 无有效部门或范围不含新记录时拒绝写入。
     *
     * @param scope 当前业务数据范围
     * @return 经过授权校验的创建部门
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    private Long creationDepartment(ResolvedDataScope scope) {
        // 建档归属固定来自会话，不能由前端代传。
        Long department = RequestUtil.getRequestUser().getDepartmentId();
        // 纯指定部门范围必须包含建档部门，含本人时由创建人归属保证可见。
        if (department == null || department <= 0 || scope.kind() == ResolvedDataScope.Kind.NONE
                || (scope.kind() == ResolvedDataScope.Kind.DEPARTMENTS && !scope.departmentIds().contains(department))) {
            throw failure(UserErrorCode.NO_PERMISSION, "当前部门不在可建档范围", department);
        }
        return department;
    }

    /**
     * 校验组合操作额外需要的功能权限。
     *
     * 执行流程：步骤一 -> 超管沿用系统规则 -> 步骤二 -> 其余账号按当前请求有效权限校验，拒绝未授权操作。
     *
     * @param permission 组合操作额外要求的操作码
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    private void requirePermission(String permission) {
        // 与认证拦截器保持相同的超级管理员豁免语义。
        if (Boolean.TRUE.equals(RequestUtil.getRequestUser().getAdministratorFlag())) {
            return;
        }
        // 只复用请求绑定的有效权限，不重新合并角色。
        var granted = RequestUtil.getUserPermission();
        if (granted == null || granted.getPermissionList() == null || !granted.getPermissionList().contains(permission)) {
            throw failure(UserErrorCode.NO_PERMISSION, "没有执行此操作的权限", RequestUtil.getRequestUserId());
        }
    }

    /**
     * 新建尺码档案或按原业务键恢复。
     *
     * 执行流程：步骤一 -> 校验建档范围和关联 -> 步骤二 -> 范围内已删除对象恢复并按编辑规则合并，其他情况新增 -> 步骤三 -> 唯一键冲突整笔回滚。
     *
     * @param input 字段过滤后的新增资料
     * @return 原始精度的主键字符串
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String create(ProductSizeAddDTO input) {
        return insertArchive(input);
    }

    /** 执行流程：复用单笔建档的锁、归属和审计写入。 */
    private String insertArchive(ProductSizeAddDTO input) {
        // 手填编码沿用原授权，未填写时由系统发号。
        log.info("尺码档案 - 新增档案, userId: {}", RequestUtil.getRequestUserId());
        // 解析建档、恢复和锁定共同使用的范围。
        ResolvedDataScope scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_SIZE);
        // 控制归属来源，规范化后再按真实唯一键查找。
        ProductSizeEntity row = BeanUtil.copy(input, ProductSizeEntity.class);
        row.setDepartmentId(creationDepartment(scope));
        // 兼容有权录入的旧编码。只在新建且编码为空时申请通用单号。
        row.setAutoCode(StringUtils.isBlank(row.getCode()));
        if (row.getAutoCode()) row.setCode(numbers.generateOrderNo(BizOrderTypeEnum.PRODUCT_SIZE));
        else row.setCode(row.getCode().strip());
        normalize(row, null);
        // 在同一事务持有上级记录锁，避免并发删除。
        checkParent(row.getGroupId());
        // 只允许恢复当前范围内的原行，其他重复统一通过唯一约束拒绝。
        ProductSizeEntity previous = row.getAutoCode() ? null : super.baseMapper.lockDeleted(row, scope);
        if (previous != null) {
            // 恢复将重新显露历史记录，同时需要编辑权限。
            requirePermission("product:sizeGroup:update");
            // 复用更新 DTO 的合并规则，不用空输入覆盖旧资料或绕过字段权限。
            ProductSizeUpdateDTO patch = BeanUtil.copy(input, ProductSizeUpdateDTO.class);
            RequestUtil.recordSubmittedProperties(patch, RequestUtil.getSubmittedProperties(input));
            // 原主键和创建信息保留，任何更新校验失败时一并回滚。
            changeDeletion(previous, false, scope);
            // 恢复已递增版本，必须重新锁读最新值。
            applyChanges(super.baseMapper.lockTarget(previous.getId(), scope), patch);
            return previous.getId().toString();
        }
        // 等待唯一键及关系校验完成后，再复核当前操作者。
        RequestUtil.verifyCurrentSession();
        try {
            // 保留 ASSIGN_ID、默认状态、版本和审计字段的框架写入行为。
            if (!super.save(row)) {
                throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "新增失败，请核对最新记录", null);
            }
        } catch (DuplicateKeyException duplicate) {
            // 不泄漏冲突行的内容及归属。
            throw failure(UserErrorCode.ALREADY_EXIST, "该组已占用此尺码编码", null);
        }
        pageFields.save("productSize",row.getId(),input.getExtensions(),true);
        return row.getId().toString();
    }

    /**
     * 按提交差异修改尺码档案。
     *
     * 执行流程：步骤一 -> 在业务范围内锁定最新记录 -> 步骤二 -> 权限合并并按变化列写入，冲突回滚。
     *
     * @param input 目标、原版本及本次合法输入
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(ProductSizeUpdateDTO input) {
        // 定位本次修改的唯一档案。
        log.info("尺码档案 - 修改档案, id: {}", input.getId());
        // 在进入锁等待之前固定业务范围。
        ResolvedDataScope scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_SIZE);
        // 版本比对成功才允许合并。
        applyChanges(lock(input.getId(), input.getVersion(), scope), input);
    }

    /**
     * 合并锁后原值与授权输入。
     *
     * 执行流程：步骤一 -> 逐项合并及校验 -> 步骤二 -> 检查业务变更约束 -> 步骤三 -> 无差异直接返回，有差异按版本和范围更新。
     *
     * @param current 锁后原行
     * @param input 绑定了提交字段的输入
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    private void applyChanges(ProductSizeEntity current, ProductSizeUpdateDTO input) {
        // 只覆盖请求绑定阶段已接受的属性，显式 null 可清空可选资料。
        ProductSizeUpdateDTO original = BeanUtil.copy(current, ProductSizeUpdateDTO.class);
        ProductSizeEntity next = BeanUtil.copy(fields.merge(original, input), ProductSizeEntity.class);
        // 与新增时使用同一文本规范，保留 false 和数值零。
        // 自动编码只读，来源以锁定的数据库记录为准。
        if (Boolean.TRUE.equals(current.getAutoCode()) && !Objects.equals(current.getCode(), next.getCode())) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "自动生成的编码不能修改");
        }
        normalize(next, current);
        // 变更归属还须核对移组或移类权限，并锁定来源和目标。
        if (!Objects.equals(current.getGroupId(), next.getGroupId())) {
            requirePermission("product:sizeGroup:move");
            // 禁止利用越界的来源或目标绕开独立的关联范围。
            checkParent(current.getGroupId());
            checkParent(next.getGroupId());
            // 已被尺寸部位分类基准尺码或尺寸明细引用的尺码禁止跨组移动，避免矩阵尺码与尺码组错位。
            if (productSizePartCategoryDao.existsByBaseSizeId(current.getId())
                    || productSizePartValueDao.existsBySizeId(current.getId())) {
                throw failure(UserErrorCode.PARAM_ERROR, "尺码已被尺寸部位档案引用，无法跨尺码组移动", current.getId());
            }
        }
        // 移入前预先检查目标组有效行和历史保留键。并发冲突最终仍由唯一索引兜底。
        if ((!Objects.equals(current.getGroupId(), next.getGroupId()) || !Objects.equals(current.getCode(), next.getCode()))
                && super.baseMapper.occupied(next.getGroupId(), next.getCode(), current.getId())) {
            throw failure(UserErrorCode.ALREADY_EXIST, "该组已占用此尺码编码", current.getId());
        }
        // 只收集改变的列，未提交属性保留锁后原值。
        LambdaUpdateWrapper<ProductSizeEntity> update = Wrappers.lambdaUpdate(ProductSizeEntity.class).eq(ProductSizeEntity::getId, current.getId());
        // 尺码组 ID仅在实际变化时写入。
        update.set(!Objects.equals(current.getGroupId(), next.getGroupId()), ProductSizeEntity::getGroupId, next.getGroupId());
        // 尺码编码仅在实际变化时写入。
        update.set(!Objects.equals(current.getCode(), next.getCode()), ProductSizeEntity::getCode, next.getCode());
        // 尺码名称仅在实际变化时写入。
        update.set(!Objects.equals(current.getName(), next.getName()), ProductSizeEntity::getName, next.getName());
        update.set(!Objects.equals(current.getCustomerCode(), next.getCustomerCode()), ProductSizeEntity::getCustomerCode, next.getCustomerCode());
        update.set(!Objects.equals(current.getCustomerProductName(), next.getCustomerProductName()), ProductSizeEntity::getCustomerProductName, next.getCustomerProductName());
        // 尺码别名仅在实际变化时写入。
        update.set(!Objects.equals(current.getAliasName(), next.getAliasName()), ProductSizeEntity::getAliasName, next.getAliasName());
        // 号型仅在实际变化时写入。
        update.set(!Objects.equals(current.getSizeSpec(), next.getSizeSpec()), ProductSizeEntity::getSizeSpec, next.getSizeSpec());
        // 杯型仅在实际变化时写入。
        update.set(!Objects.equals(current.getCupModel(), next.getCupModel()), ProductSizeEntity::getCupModel, next.getCupModel());
        // 型号 1仅在实际变化时写入。
        update.set(!Objects.equals(current.getModel1(), next.getModel1()), ProductSizeEntity::getModel1, next.getModel1());
        // 型号 2仅在实际变化时写入。
        update.set(!Objects.equals(current.getModel2(), next.getModel2()), ProductSizeEntity::getModel2, next.getModel2());
        // 型号 3仅在实际变化时写入。
        update.set(!Objects.equals(current.getModel3(), next.getModel3()), ProductSizeEntity::getModel3, next.getModel3());
        // 型号 4仅在实际变化时写入。
        update.set(!Objects.equals(current.getModel4(), next.getModel4()), ProductSizeEntity::getModel4, next.getModel4());
        // 排序号仅在实际变化时写入。
        update.set(!Objects.equals(current.getSortOrder(), next.getSortOrder()), ProductSizeEntity::getSortOrder, next.getSortOrder());
        // 纯空白或相同值不改版本和更新时间。
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("productSize", current.getId(), input.getExtensions(), false);
        if (!extensionsChanged && StringUtils.isBlank(update.getSqlSet())) {
            return;
        }
        try {
            // 交给统一乐观锁拦截器校验旧版本并递增。
            persist(current, update);
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.ALREADY_EXIST, "该组已占用此尺码编码", current.getId());
        }
    }

    /**
     * 按范围、旧版本和动作条件提交变化列。
     *
     * 执行流程：步骤一 -> 仅构造携带版本的实体 -> 步骤二 -> 复核会话并附加数据范围 -> 步骤三 -> 未命中一行即回滚。
     *
     * @param current 持有最新版本的原行
     * @param update 实际变化列和业务前提条件
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    private void persist(ProductSizeEntity current, LambdaUpdateWrapper<ProductSizeEntity> update) {
        // 保持主键为空以免出现在 SET 中，审计列和版本统一由框架处理。
        ProductSizeEntity patch = new ProductSizeEntity();
        patch.setVersion(current.getVersion());
        // 写操作前复核当前会话。
        RequestUtil.verifyCurrentSession();
        // 重复校验数据范围，防止只依赖预读。
        if (!super.update(patch, scopes.update(update, DataScopeTypeEnum.PRODUCT_SIZE, ProductSizeEntity::getDepartmentId))) {
            throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "档案已变更，请刷新后重试", current.getId());
        }
    }

    /**
     * 逻辑删除尺码档案。
     *
     * 执行流程：步骤一 -> 锁定范围内的档案并核对版本 -> 步骤二 -> 存在子项或引用则拒绝，否则保留唯一键并标记删除。
     *
     * @param input 目标主键和版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(ProductSizeUpdateDTO input) {
        // 删除不接受更新字段，仅使用主键和旧版本。
        log.info("尺码档案 - 删除档案, id: {}", input.getId());
        // 锁定档案使新增引用和删除串行执行。
        ResolvedDataScope scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_SIZE);
        ProductSizeEntity row = lock(input.getId(), input.getVersion(), scope);
        // 完整性约束覆盖范围外的引用，但不返回引用数据；同步锁检尺寸部位基准尺码与尺寸明细引用。
        if (super.baseMapper.hasReferences(row.getId())
                || productSizePartCategoryDao.existsByBaseSizeId(row.getId())
                || productSizePartValueDao.existsBySizeId(row.getId())) {
            throw failure(UserErrorCode.PARAM_ERROR, "档案已被引用，无法删除", row.getId());
        }
        // 逻辑删除保留原业务唯一键。
        changeDeletion(row, true, scope);
    }

    /**
     * 调整尺码档案启停状态。
     *
     * 执行流程：步骤一 -> 校验字段修改权并锁定原行 -> 步骤二 -> 检查允许的状态变化，重复请求不写入 -> 步骤三 -> 按旧版本和原状态更新。
     *
     * @param input 目标状态及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(ProductSizeUpdateDTO.Status input) {
        // 单独操作权和字段修改权均为必需条件。
        log.info("尺码档案 - 启停档案, id: {}", input.getId());
        fields.requireEdit("productSize", "disabledFlag");
        // 锁定可写行并检查旧版本，避免交叉变更。
        ProductSizeEntity row = lock(input.getId(), input.getVersion(), resolver.resolve(DataScopeTypeEnum.PRODUCT_SIZE));
        if (input.getDisabledFlag().equals(row.getDisabledFlag())) {
            return;
        }
        // 不隐式改变下游已有资料和规格的启停状态。
        persist(row, Wrappers.lambdaUpdate(ProductSizeEntity.class)
                .eq(ProductSizeEntity::getId, row.getId())
                .eq(ProductSizeEntity::getDisabledFlag, row.getDisabledFlag())
                .set(ProductSizeEntity::getDisabledFlag, input.getDisabledFlag()));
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
    private BusinessException failure(UserErrorCode code, String reason, Long id) {
        // 消息中不包含用户提交的档案原值或越界记录信息。
        BusinessException error = new BusinessException(code, reason);
        // 调用点抛出此异常，触发整体回滚。
        log.error("尺码档案 - 操作被拒绝, id: {}", id, error);
        return error;
    }

    /** 执行流程：整批事务复核会话和引用，复用建档持久化步骤。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveImported(java.util.List<ProductSizeAddDTO> rows) {
        for (var input : rows) {
            insertArchive(input);
        }
    }

    /** 执行流程：按详情范围重读 -> 核对字段、目标和版本 -> 只记模拟操作，不发送数据。 */
    @Override
    public int previewTransfer(ProductDispatchDTO input,boolean dispatch) {
        // 沿用原档案查询，拒绝只凭主键或隐藏名称发起预览。
        var row=queryDetail(input.getId());
        if (!fields.canView("productSize","name") || !input.getVersion().equals(row.getVersion())
                || (dispatch && (input.getTarget()==null || input.getTarget().isBlank()))) {
            // 日志不含用户填写的目标或业务内容。
            log.error("产品档案 - 模拟校验失败, id: {}",input.getId());
            throw new BusinessException(UserErrorCode.PARAM_ERROR,"请核对档案版本、名称权限和模拟接收方");
        }
        log.info("产品档案 - 模拟校验通过, id: {}",input.getId());
        return 1;
    }
}

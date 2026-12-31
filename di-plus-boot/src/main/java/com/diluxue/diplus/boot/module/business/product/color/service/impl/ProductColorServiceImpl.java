package com.diluxue.diplus.boot.module.business.product.color.service.impl;

import com.diluxue.diplus.boot.module.business.product.common.domain.dto.ProductDispatchDTO;
import jakarta.annotation.Resource;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.product.color.dao.ProductColorDao;
import com.diluxue.diplus.boot.module.business.product.color.domain.dto.ProductColorAddDTO;
import com.diluxue.diplus.boot.module.business.product.color.domain.dto.ProductColorUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.color.domain.dto.query.ProductColorQueryDTO;
import com.diluxue.diplus.boot.module.business.product.color.domain.entity.ProductColorEntity;
import com.diluxue.diplus.boot.module.business.product.color.domain.vo.ProductColorVO;
import com.diluxue.diplus.boot.module.business.product.color.service.ProductColorService;
import com.diluxue.diplus.boot.module.business.product.colorcategory.dao.ProductColorCategoryDao;
import com.diluxue.diplus.boot.module.business.product.colorcategory.domain.entity.ProductColorCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.colorcategory.service.ProductColorCategoryService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 颜色档案服务，统一校验记录范围、字段授权和档案版本。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductColorServiceImpl extends ServiceImpl<ProductColorDao, ProductColorEntity> implements ProductColorService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;

    @Resource
    private UserService auditUsers;


    /** 标准色仅引用已上传的常用栅格图片。 */
    private static final Set<String> IMAGE_TYPES = Set.of("png", "jpg", "jpeg", "gif", "webp", "bmp");

    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final ProductColorCategoryService parents;
    private final ProductColorCategoryDao parentDao;
    private final FileService files;
    private final UserService users;
    private final BizNoUtil numbers;

    /**
     * 分页查询颜色档案。
     *
     * 执行流程：步骤一 -> 固定档案排序并附加行范围 -> 步骤二 -> 同条件统计并组装授权输出。
     *
     * @param query 业务筛选条件
     * @return 当前页及同范围总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public PageResult<ProductColorVO> queryPage(ProductColorQueryDTO query) {
        // 表头条件与总数统计复用同一数据范围。
        log.info("颜色档案 - 分页查询, pageNum: {}", query.getPageNum());
        // 忽略旧版自由排序，表头排序仅接受授权列。禁止负数页大小关闭分页。
        if (query.getPageNum() < 1 || query.getPageSize() < 1) {
            throw failure(UserErrorCode.PARAM_ERROR, "页码和页大小必须为正数", null);
        }
        // 不能通过筛选条件猜测范围外档案的归属。
        checkFilter(query.getCategoryId());
        // 当前业务不支持自定义排序。
        query.setSortItemList(null);
        // 由统一工具构造分页，并对列表与总数应用同一范围。
        Page<ProductColorEntity> page = super.page(PageUtil.convert2PageQuery(query), scopes.read(pageFields.restrict(query.toWrapper(), "productColor", query.getExtensionFilter()), DataScopeTypeEnum.PRODUCT_COLOR, ProductColorEntity::getDepartmentId));
        // 转为受字段权限保护的视图。
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /**
     * 按条件查询颜色档案。
     *
     * 执行流程：步骤一 -> 构造过滤及范围 -> 步骤二 -> 按档案顺序返回受控视图。
     *
     * @param query 业务筛选条件
     * @return 筛选后的有序列表
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public List<ProductColorVO> queryList(ProductColorQueryDTO query) {
        // 只记录调用者，避免记录业务搜索词。
        log.info("颜色档案 - 条件列表, userId: {}", RequestUtil.getRequestUserId());
        // 不能通过筛选条件猜测范围外档案的归属。
        checkFilter(query.getCategoryId());
        // 完整列表用于树形导航或多行选取，不允许越过当前范围。
        return views(super.list(scopes.read(pageFields.restrict(query.toWrapper(), "productColor", query.getExtensionFilter()), DataScopeTypeEnum.PRODUCT_COLOR, ProductColorEntity::getDepartmentId)), false);
    }

    /**
     * 查询颜色档案详情。
     *
     * 执行流程：步骤一 -> 按主键和范围查询 -> 步骤二 -> 未命中统一拒绝，否则按列表相同规则转换。
     *
     * @param id 档案标识
     * @return 档案资料
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public ProductColorVO queryDetail(Long id) {
        // 详情和列表使用相同的范围来源。
        log.info("颜色档案 - 查询详情, id: {}", id);
        // 范围外与不存在保持相同结果。
        ProductColorEntity row = scopes.read(super.lambdaQuery().eq(ProductColorEntity::getId, id), DataScopeTypeEnum.PRODUCT_COLOR, ProductColorEntity::getDepartmentId).one();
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
        if (!scopes.query(parents.lambdaQuery().eq(ProductColorCategoryEntity::getId, id),
                DataScopeTypeEnum.PRODUCT_COLOR_CATEGORY, ProductColorCategoryEntity::getDepartmentId).exists()) {
            throw failure(UserErrorCode.DATA_NOT_EXIST, "关联档案不存在或不可访问", id);
        }
    }

    /**
     * 批量转换颜色档案视图。
     *
     * 执行流程：步骤一 -> 从实体复制公开属性 -> 步骤二 -> 过滤不可见关联并交由统一序列化做字段裁剪。
     *
     * @param rows 当前范围内的有效档案集合
     * @return 保持原顺序的展示集合
     */
    private List<ProductColorVO> views(List<ProductColorEntity> rows, boolean detail) {
        // 使用明确登记的输出类，避免实体中的内部字段透出。
        List<ProductColorVO> result = BeanUtil.copyList(rows, ProductColorVO.class);
        auditUsers.fillAuditNames(result, "productColor", detail);
        // 只用可信主记录上的关系主键收敛关联范围，不向前端暴露范围外的父节点。
        Set<Long> links = rows.stream().map(ProductColorEntity::getCategoryId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (!links.isEmpty()) {
            // 批量读取允许展示的关系主键，避免逐行查库。
            Set<Long> visible = scopes.query(parents.lambdaQuery().select(ProductColorCategoryEntity::getId)
                            .in(ProductColorCategoryEntity::getId, links), DataScopeTypeEnum.PRODUCT_COLOR_CATEGORY, ProductColorCategoryEntity::getDepartmentId)
                    .list().stream().map(ProductColorCategoryEntity::getId).collect(Collectors.toSet());
            // 不改变源实体或真实关联。
            result.stream().filter(row -> !visible.contains(row.getCategoryId())).forEach(row -> row.setCategoryId(null));
        }
        // 审核人同样使用员工本人和部门边界，不返回其他员工资料。
        Set<Long> reviewers = rows.stream().map(ProductColorEntity::getApprovedBy).filter(Objects::nonNull).collect(Collectors.toSet());
        if (!reviewers.isEmpty()) {
            // 只查员工主键并批量过滤。
            Set<Long> visible = scopes.query(users.lambdaQuery().select(UserEntity::getId).in(UserEntity::getId, reviewers),
                            DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId)
                    .list().stream().map(UserEntity::getId).collect(Collectors.toSet());
            // 在视图上清空不可见的关联。
            result.stream().filter(row -> !visible.contains(row.getApprovedBy())).forEach(row -> row.setApprovedBy(null));
        }
        // 没有图片查看权时不为其生成访问地址。
        if (fields.canView("productColor", "imageFileId")) {
            // 同一文件可供多行共用，只生成一次访问地址。
            List<Long> ids = rows.stream().map(ProductColorEntity::getImageFileId).filter(Objects::nonNull).distinct().toList();
            if (!ids.isEmpty()) {
                // 仅回传展示所需元数据，不附带上传人员和其他业务标识。
                Map<Long, FileVO> indexed = files.getFileListByIds(ids).stream().collect(Collectors.toMap(FileVO::getId, this::imageView));
                // 按原始顺序组装关联。
                result.forEach(row -> row.setImageFile(indexed.get(row.getImageFileId())));
            }
        }
        return result;
    }

    /**
     * 为色图裁剪元数据。
     *
     * 执行流程：步骤一 -> 复制文件标识与展示名称 -> 步骤二 -> 附加访问地址和预览存储键。
     *
     * @param file 授权可见的源图片
     * @return 回显文件
     */
    private FileVO imageView(FileVO file) {
        // 独立展示对象，严禁把上传人信息及其他业务资料带出。
        FileVO image = new FileVO();
        // 仅填入前端预览需要的最少字段。
        image.setId(file.getId());
        image.setFileName(file.getFileName());
        image.setFileUrl(file.getFileUrl());
        image.setFileKey(file.getFileKey());
        return image;
    }

    /**
     * 核验新引用的色图。
     *
     * 执行流程：步骤一 -> 按主键查有效文件 -> 步骤二 -> 不存在或不是图片则拒绝关联。
     *
     * @param id 新色图文件标识
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    private void checkImage(Long id) {
        // 文件引用只能来自上传服务，禁止客户端直接提交 URL。
        List<FileVO> matched = files.getFileListByIds(List.of(id));
        // 扩展名由上传服务根据原始文件名写入，统一使用小写比对。
        if (matched.isEmpty() || !IMAGE_TYPES.contains(StringUtils.defaultString(matched.get(0).getFileType()).toLowerCase(Locale.ROOT))) {
            throw failure(UserErrorCode.PARAM_ERROR, "请选择有效的色图文件", id);
        }
    }

    /**
     * 提供颜色档案选择项。
     *
     * 执行流程：步骤一 -> 按业务状态和范围取标识与展示字段 -> 步骤二 -> 分别核对字段查看权，无可见文字时仅显示标识。
     *
     * @return 有效选择项
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public List<SelectOptionVO> queryOptions() {
        // 不记录用户可选资料明细。
        log.info("颜色档案 - 查询选择项, userId: {}", RequestUtil.getRequestUserId());
        // 只投影轻量标签数据，排除不可选项。
        var query = super.lambdaQuery().select(ProductColorEntity::getId, ProductColorEntity::getName, ProductColorEntity::getCode)
                .eq(ProductColorEntity::getDisabledFlag, false)
                .eq(ProductColorEntity::getApprovedFlag, true)
                .orderByAsc(ProductColorEntity::getSortOrder)
                .orderByDesc(ProductColorEntity::getCreateTime, ProductColorEntity::getId);
        // 只有名称可见时才将它拼接至标签。
        boolean showName = fields.canView("productColor", "name");
        // 编码和名称各自服从原字段权限。
        boolean showCode = fields.canView("productColor", "code");
        // 提交前仍会锁定并复核，选择项本身不作为授权凭证。
        return scopes.query(query, DataScopeTypeEnum.PRODUCT_COLOR, ProductColorEntity::getDepartmentId).list().stream().map(row -> {
            // 至少保留标识，避免返回不可区分的空标签。
            String label = showName ? row.getName() : row.getId().toString();
            // 两项均可见时追加名称，仅有编码权时仍可单独选择。
            if (showCode) {
                label = showName ? row.getCode() + " · " + label : row.getCode();
            }
            return new SelectOptionVO(row.getId(), label);
        }).toList();
    }

    /**
     * 统一编码、名称及其他文本的入库语义。
     *
     * 执行流程：步骤一 -> 去除文字首尾空白 -> 步骤二 -> 将可选空串归一为空值。
     *
     * @param row 拟写入的独立副本
     * @param original 仅归一化相对原记录已变化的文字，新增时为空
     */
    private void normalize(ProductColorEntity row, ProductColorEntity original) {
        // 颜色编码去除首尾空白，空选填统一写空值。
        if (original == null || !Objects.equals(original.getCode(), row.getCode())) {
            row.setCode(StringUtils.stripToNull(row.getCode()));
        }
        // 颜色名称去除首尾空白，空选填统一写空值。
        if (original == null || !Objects.equals(original.getName(), row.getName())) {
            row.setName(StringUtils.stripToNull(row.getName()));
        }
        // 英文名去除首尾空白，空选填统一写空值。
        if (original == null || !Objects.equals(original.getNameEn(), row.getNameEn())) {
            row.setNameEn(StringUtils.stripToNull(row.getNameEn()));
        }
        // 繁体中文名去除首尾空白，空选填统一写空值。
        if (original == null || !Objects.equals(original.getNameTw(), row.getNameTw())) {
            row.setNameTw(StringUtils.stripToNull(row.getNameTw()));
        }
        // 越南语名去除首尾空白，空选填统一写空值。
        if (original == null || !Objects.equals(original.getNameVi(), row.getNameVi())) {
            row.setNameVi(StringUtils.stripToNull(row.getNameVi()));
        }
        // 日文名去除首尾空白，空选填统一写空值。
        if (original == null || !Objects.equals(original.getNameJa(), row.getNameJa())) {
            row.setNameJa(StringUtils.stripToNull(row.getNameJa()));
        }
        // 客户色号去除首尾空白，空选填统一写空值。
        if (original == null || !Objects.equals(original.getCustomerColorCode(), row.getCustomerColorCode())) {
            row.setCustomerColorCode(StringUtils.stripToNull(row.getCustomerColorCode()));
        }
        // 客户色名去除首尾空白，空选填统一写空值。
        if (original == null || !Objects.equals(original.getCustomerColorName(), row.getCustomerColorName())) {
            row.setCustomerColorName(StringUtils.stripToNull(row.getCustomerColorName()));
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
        if (parentDao.lockTarget(id, resolver.resolve(DataScopeTypeEnum.PRODUCT_COLOR_CATEGORY)) == null) {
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
    private ProductColorEntity lock(Long id, Integer version, ResolvedDataScope scope) {
        // 只依赖锁后读取的真实状态。
        ProductColorEntity row = super.baseMapper.lockTarget(id, scope);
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
    private void changeDeletion(ProductColorEntity row, boolean deleted, ResolvedDataScope scope) {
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
     * 新建颜色档案或按原业务键恢复。
     *
     * 执行流程：步骤一 -> 校验建档范围和关联 -> 步骤二 -> 范围内已删除对象恢复并按编辑规则合并，其他情况新增 -> 步骤三 -> 唯一键冲突整笔回滚。
     *
     * @param input 字段过滤后的新增资料
     * @return 原始精度的主键字符串
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String create(ProductColorAddDTO input) {
        return insertArchive(input);
    }

    /** 执行流程：复用单笔建档的锁、归属和审计写入。 */
    private String insertArchive(ProductColorAddDTO input) {
        // 手填编码沿用原授权，未填写时由系统发号。
        log.info("颜色档案 - 新增档案, userId: {}", RequestUtil.getRequestUserId());
        // 解析建档、恢复和锁定共同使用的范围。
        ResolvedDataScope scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_COLOR);
        // 控制归属来源，规范化后再按真实唯一键查找。
        ProductColorEntity row = BeanUtil.copy(input, ProductColorEntity.class);
        row.setDepartmentId(creationDepartment(scope));
        // 兼容有权录入的旧编码。只在新建且编码为空时申请通用单号。
        row.setAutoCode(StringUtils.isBlank(row.getCode()));
        if (row.getAutoCode()) row.setCode(numbers.generateOrderNo(BizOrderTypeEnum.PRODUCT_COLOR));
        else row.setCode(row.getCode().strip());
        normalize(row, null);
        // 在同一事务持有上级记录锁，避免并发删除。
        checkParent(row.getCategoryId());
        // 色图不是必填，引用时必须是实际存在的图片。
        if (row.getImageFileId() != null) {
            checkImage(row.getImageFileId());
        }
        // 只允许恢复当前范围内的原行，其他重复统一通过唯一约束拒绝。
        ProductColorEntity previous = row.getAutoCode() ? null : super.baseMapper.lockDeleted(row, scope);
        if (previous != null) {
            // 恢复将重新显露历史记录，同时需要编辑权限。
            requirePermission("product:color:update");
            // 复用更新 DTO 的合并规则，不用空输入覆盖旧资料或绕过字段权限。
            ProductColorUpdateDTO patch = BeanUtil.copy(input, ProductColorUpdateDTO.class);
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
            throw failure(UserErrorCode.ALREADY_EXIST, "档案编码已被占用", null);
        }
        pageFields.save("productColor",row.getId(),input.getExtensions(),true);
        return row.getId().toString();
    }

    /**
     * 按提交差异修改颜色档案。
     *
     * 执行流程：步骤一 -> 在业务范围内锁定最新记录 -> 步骤二 -> 权限合并并按变化列写入，冲突回滚。
     *
     * @param input 目标、原版本及本次合法输入
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(ProductColorUpdateDTO input) {
        // 定位本次修改的唯一档案。
        log.info("颜色档案 - 修改档案, id: {}", input.getId());
        // 在进入锁等待之前固定业务范围。
        ResolvedDataScope scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_COLOR);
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
    private void applyChanges(ProductColorEntity current, ProductColorUpdateDTO input) {
        // 只覆盖请求绑定阶段已接受的属性，显式 null 可清空可选资料。
        ProductColorUpdateDTO original = BeanUtil.copy(current, ProductColorUpdateDTO.class);
        ProductColorEntity next = BeanUtil.copy(fields.merge(original, input), ProductColorEntity.class);
        // 与新增时使用同一文本规范，保留 false 和数值零。
        normalize(next, current);
        // 已审核资料禁止绕开独立撤审动作修改。
        if (Boolean.TRUE.equals(current.getApprovedFlag())) {
            throw failure(UserErrorCode.PARAM_ERROR, "请先撤审再修改颜色", current.getId());
        }
        // 变更归属还须核对移组或移类权限，并锁定来源和目标。
        if (!Objects.equals(current.getCategoryId(), next.getCategoryId())) {
            requirePermission("product:color:move");
            // 禁止利用越界的来源或目标绕开独立的关联范围。
            checkParent(current.getCategoryId());
            checkParent(next.getCategoryId());
        }
        // 只有换图才需要重新查询文件，解除关系不删除共享文件。
        if (next.getImageFileId() != null && !Objects.equals(current.getImageFileId(), next.getImageFileId())) {
            checkImage(next.getImageFileId());
        }
        // 只收集改变的列，未提交属性保留锁后原值。
        LambdaUpdateWrapper<ProductColorEntity> update = Wrappers.lambdaUpdate(ProductColorEntity.class).eq(ProductColorEntity::getId, current.getId());
        update.eq(ProductColorEntity::getApprovedFlag, false);
        // 颜色分类 ID仅在实际变化时写入。
        update.set(!Objects.equals(current.getCategoryId(), next.getCategoryId()), ProductColorEntity::getCategoryId, next.getCategoryId());
        // 颜色编码仅在实际变化时写入。
        if (!Objects.equals(current.getCode(), next.getCode())) {
            update.set(ProductColorEntity::getCode, next.getCode()).set(ProductColorEntity::getAutoCode, false);
        }
        // 颜色名称仅在实际变化时写入。
        update.set(!Objects.equals(current.getName(), next.getName()), ProductColorEntity::getName, next.getName());
        // 英文名仅在实际变化时写入。
        update.set(!Objects.equals(current.getNameEn(), next.getNameEn()), ProductColorEntity::getNameEn, next.getNameEn());
        // 繁体中文名仅在实际变化时写入。
        update.set(!Objects.equals(current.getNameTw(), next.getNameTw()), ProductColorEntity::getNameTw, next.getNameTw());
        // 越南语名仅在实际变化时写入。
        update.set(!Objects.equals(current.getNameVi(), next.getNameVi()), ProductColorEntity::getNameVi, next.getNameVi());
        // 日文名仅在实际变化时写入。
        update.set(!Objects.equals(current.getNameJa(), next.getNameJa()), ProductColorEntity::getNameJa, next.getNameJa());
        // 客户色号仅在实际变化时写入。
        update.set(!Objects.equals(current.getCustomerColorCode(), next.getCustomerColorCode()), ProductColorEntity::getCustomerColorCode, next.getCustomerColorCode());
        // 客户色名仅在实际变化时写入。
        update.set(!Objects.equals(current.getCustomerColorName(), next.getCustomerColorName()), ProductColorEntity::getCustomerColorName, next.getCustomerColorName());
        // 色图文件 ID仅在实际变化时写入。
        update.set(!Objects.equals(current.getImageFileId(), next.getImageFileId()), ProductColorEntity::getImageFileId, next.getImageFileId());
        // 常用色标记仅在实际变化时写入。
        update.set(!Objects.equals(current.getCommonFlag(), next.getCommonFlag()), ProductColorEntity::getCommonFlag, next.getCommonFlag());
        // 排序号仅在实际变化时写入。
        update.set(!Objects.equals(current.getSortOrder(), next.getSortOrder()), ProductColorEntity::getSortOrder, next.getSortOrder());
        // 纯空白或相同值不改版本和更新时间。
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("productColor", current.getId(), input.getExtensions(), false);
        if (!extensionsChanged && StringUtils.isBlank(update.getSqlSet())) {
            return;
        }
        try {
            // 交给统一乐观锁拦截器校验旧版本并递增。
            persist(current, update);
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.ALREADY_EXIST, "档案编码已被占用", current.getId());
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
    private void persist(ProductColorEntity current, LambdaUpdateWrapper<ProductColorEntity> update) {
        // 保持主键为空以免出现在 SET 中，审计列和版本统一由框架处理。
        ProductColorEntity patch = new ProductColorEntity();
        patch.setVersion(current.getVersion());
        // 写操作前复核当前会话。
        RequestUtil.verifyCurrentSession();
        // 重复校验数据范围，防止只依赖预读。
        if (!super.update(patch, scopes.update(update, DataScopeTypeEnum.PRODUCT_COLOR, ProductColorEntity::getDepartmentId))) {
            throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "档案已变更，请刷新后重试", current.getId());
        }
    }

    /**
     * 逻辑删除颜色档案。
     *
     * 执行流程：步骤一 -> 锁定范围内的档案并核对版本 -> 步骤二 -> 存在子项或引用则拒绝，否则保留唯一键并标记删除。
     *
     * @param input 目标主键和版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(ProductColorUpdateDTO input) {
        // 删除不接受更新字段，仅使用主键和旧版本。
        log.info("颜色档案 - 删除档案, id: {}", input.getId());
        // 锁定档案使新增引用和删除串行执行。
        ResolvedDataScope scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_COLOR);
        ProductColorEntity row = lock(input.getId(), input.getVersion(), scope);
        // 已审核的档案必须先由具备权限的人员撤审。
        if (Boolean.TRUE.equals(row.getApprovedFlag())) {
            throw failure(UserErrorCode.PARAM_ERROR, "请先撤审再删除颜色", row.getId());
        }
        // 完整性约束覆盖范围外的引用，但不返回引用数据。
        if (super.baseMapper.hasReferences(row.getId())) {
            throw failure(UserErrorCode.PARAM_ERROR, "档案已被引用，无法删除", row.getId());
        }
        // 逻辑删除保留原业务唯一键。
        changeDeletion(row, true, scope);
    }

    /**
     * 调整颜色档案启停状态。
     *
     * 执行流程：步骤一 -> 校验字段修改权并锁定原行 -> 步骤二 -> 检查允许的状态变化，重复请求不写入 -> 步骤三 -> 按旧版本和原状态更新。
     *
     * @param input 目标状态及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(ProductColorUpdateDTO.Status input) {
        // 单独操作权和字段修改权均为必需条件。
        log.info("颜色档案 - 启停档案, id: {}", input.getId());
        fields.requireEdit("productColor", "disabledFlag");
        // 锁定可写行并检查旧版本，避免交叉变更。
        ProductColorEntity row = lock(input.getId(), input.getVersion(), resolver.resolve(DataScopeTypeEnum.PRODUCT_COLOR));
        if (input.getDisabledFlag().equals(row.getDisabledFlag())) {
            return;
        }
        // 不隐式改变下游已有资料和规格的启停状态。
        persist(row, Wrappers.lambdaUpdate(ProductColorEntity.class)
                .eq(ProductColorEntity::getId, row.getId())
                .eq(ProductColorEntity::getDisabledFlag, row.getDisabledFlag())
                .set(ProductColorEntity::getDisabledFlag, input.getDisabledFlag()));
    }

    /**
     * 审核或撤审标准色。
     *
     * 执行流程：步骤一 -> 核对独立审核权和原版本 -> 步骤二 -> 相同状态直接返回 -> 步骤三 -> 审核时登记当前人和时间，撤审时同时清空。
     *
     * @param input 目标审核状态及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateApproval(ProductColorUpdateDTO.Approval input) {
        updateSourceApproval(input, RequestUtil.getRequestUserId(), DateUtil.now());
    }

    /** 审核来源与当前操作人分开记录，所有动作沿用相同权限及前置状态。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateSourceApproval(ProductColorUpdateDTO.Approval input, Long reviewer, java.time.LocalDateTime time) {
        // 只允许具有颜色审核状态修改权的用户执行专用操作。
        log.info("颜色档案 - 调整审核状态, id: {}", input.getId());
        fields.requireEdit("productColor", "approvedFlag");
        // 读取最新状态，审核信息始终来自服务端。
        ProductColorEntity row = lock(input.getId(), input.getVersion(), resolver.resolve(DataScopeTypeEnum.PRODUCT_COLOR));
        // 同一状态不重复记审核时间。
        boolean approve = input.getApprovedFlag();
        if (row.getApprovedFlag() == approve) {
            return;
        }
        // 状态、人员和时间必须在同一条更新语句中满足一致性约束。
        persist(row, Wrappers.lambdaUpdate(ProductColorEntity.class)
                .eq(ProductColorEntity::getId, row.getId())
                .eq(ProductColorEntity::getApprovedFlag, row.getApprovedFlag())
                .set(ProductColorEntity::getApprovedFlag, approve)
                .set(ProductColorEntity::getApprovedBy, approve ? reviewer : null)
                .set(ProductColorEntity::getApprovedTime, approve ? time : null));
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
        log.error("颜色档案 - 操作被拒绝, id: {}", id, error);
        return error;
    }

    /** 执行流程：整批事务复核会话和引用，复用建档持久化步骤。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveImported(java.util.List<ProductColorAddDTO> rows) {
        for (var input : rows) {
            insertArchive(input);
        }
    }

    /** 执行流程：按详情范围重读 -> 核对字段、目标和版本 -> 只记模拟操作，不发送数据。 */
    @Override
    public int previewTransfer(ProductDispatchDTO input,boolean dispatch) {
        // 沿用原档案查询，拒绝只凭主键或隐藏名称发起预览。
        var row=queryDetail(input.getId());
        if (!fields.canView("productColor","name") || !input.getVersion().equals(row.getVersion())
                || (dispatch && (input.getTarget()==null || input.getTarget().isBlank()))) {
            // 日志不含用户填写的目标或业务内容。
            log.error("产品档案 - 模拟校验失败, id: {}",input.getId());
            throw new BusinessException(UserErrorCode.PARAM_ERROR,"请核对档案版本、名称权限和模拟接收方");
        }
        log.info("产品档案 - 模拟校验通过, id: {}",input.getId());
        return 1;
    }
}

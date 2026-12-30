package com.diluxue.diplus.boot.module.business.customer.service.impl;

import com.diluxue.diplus.boot.module.business.supply.service.SupplyReferences;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;

import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveImporter;

import com.diluxue.diplus.boot.module.business.basic.country.service.BasicCountryService;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
import com.diluxue.diplus.boot.module.business.basic.country.domain.entity.BasicCountryEntity;

import cn.hutool.core.util.StrUtil;
import cn.idev.excel.annotation.ExcelProperty;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.constant.StringConst;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.base.module.support.config.domain.ConfigVO;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerAuditStateEnum;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseTypeEnum;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.BasicWarehouseService;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerArchiveDao;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerBrandDao;
import com.diluxue.diplus.boot.module.business.customer.domain.bo.CustomerPreparedBO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerActionDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerArchiveAddDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerArchiveUpdateDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerOrderDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.query.CustomerArchiveQueryDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerBrandEntity;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerArchiveVO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerConfigurationVO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerExcelVO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerLogVO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerTranslationExcelVO;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.product.brand.dao.ProductBrandDao;
import com.diluxue.diplus.boot.module.business.product.brand.domain.entity.ProductBrandEntity;
import com.diluxue.diplus.boot.module.system.department.service.DepartmentService;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 客户档案核心业务服务实现。
 *
 * <p>内聚客户主档 CRUD、母公司两级防成环、业务员与品牌来源范围保护、启停/两级审核/上下移状态机、
 * 29 列普通导入与 6 列多语言导入事务保存、10,000 行上限受控导出、私有图片归属鉴权以及 B02/B22 跨模块协同。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerArchiveServiceImpl extends ServiceImpl<CustomerArchiveDao, CustomerArchiveEntity>
        implements CustomerArchiveService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;


    /** 业务名称日志前缀。 */
    private static final String BIZ_NAME = "客户档案";

    /** 自动发号碰撞时的最大重试次数。 */
    private static final int MAX_CODE_GENERATE_ATTEMPTS = 5;

    /** 系统配置开关开启值（数值形态）。 */
    private static final String CONFIG_SWITCH_ONE = "1";

    /** 系统配置开关开启值（布尔形态）。 */
    private static final String CONFIG_SWITCH_TRUE = "true";

    /** 普通 29 列导入模板版本号。 */
    private static final String IMPORT_TEMPLATE_VERSION = "customer-archive-v4-29";

    /** 多语言 6 列导入模板版本号。 */
    private static final String TRANSLATION_TEMPLATE_VERSION = "customer-translation-v1-6";

    /** 普通 29 列导入模板固定表头顺序。 */
    public static final List<String> IMPORT_COLUMNS = List.of(
            "客户编号", "客户简称", "业务员", "客户全称", "联系人",
            "交期延后（天）", "联系电话", "联系地址", "总公司", "授信额度",
            "品牌", "客户等级", "付款方式", "邮箱地址", "英文联系地址",
            "备注", "税率%", "面料损耗率%", "辅料损耗率%", "预收比例%",
            "预收天数", "按子款生成制单", "所属国家地区", "默认币种", "默认仓库", "凭证科目",
            "主营分类", "收货地址明细", "默认收货行号"
    );

    /** 普通 29 列导入模板必填列集合。 */
    public static final List<String> IMPORT_REQUIRED_COLUMNS = List.of("客户全称");

    /** 多语言 6 列导入模板固定表头顺序。 */
    public static final List<String> TRANSLATION_COLUMNS = List.of(
            "编码", "名称", "繁体中文", "英语", "越南语", "日语"
    );

    /** 多语言 6 列导入模板必填列集合。 */
    public static final List<String> TRANSLATION_REQUIRED_COLUMNS = List.of("编码", "名称");

    /** 客户私有目录子路径片段，用于路径穿越拦截。 */
    private static final String CUSTOMER_ARCHIVE_PATH_SEGMENT = "customer/archive";

    /** 导出中文二值文案：是。 */
    private static final String LABEL_YES = "是";

    /** 导出中文二值文案：否。 */
    private static final String LABEL_NO = "否";

    /** 导出品牌名称分隔符。 */
    private static final String BRAND_JOIN_DELIMITER = "、";

    /** 跨资源字段标识：员工姓名。 */
    private static final String FIELD_SYSTEM_USER_REAL_NAME = "realName";

    /** 跨资源字段标识：员工所属部门。 */
    private static final String FIELD_SYSTEM_USER_DEPARTMENT_ID = "departmentId";

    /** 跨资源字段标识：品牌名称。 */
    private static final String FIELD_PRODUCT_BRAND_NAME = "name";

    /** 跨资源字段标识：加工厂编码。 */
    private static final String FIELD_FACTORY_CODE = "code";

    /** 跨资源字段标识：加工厂名称。 */
    private static final String FIELD_FACTORY_NAME = "name";

    private final CustomerLinks links;
    private final CustomerBrandDao customerBrandDao;
    private final ProductBrandDao productBrandDao;
    private final PartnerArchiveDao partnerArchiveDao;
    private final UserDao userDao;
    private final UserService userService;
    private final DepartmentService departmentService;
    private final FileDao fileDao;
    private final ConfigService configService;
    private final DataChangeLogDao dataChangeLogDao;
    private final BizNoUtil bizNoUtil;
    private final FieldAccess fieldAccess;
    private final DataScopeResolver dataScopeResolver;
    private final DataScopeOperations dataScopeOperations;
    private final AuditEventPublisher auditEventPublisher;
    private final BasicWarehouseDao warehouseDao;
    private final BasicWarehouseService warehouseService;
    private final BasicCountryService countries;
    private final BasicCurrencyService currencies;
    private final SupplyReferences supply;

    /**
     * 查询客户档案页面生效配置（动态多语言开关与 29 列普通 / 6 列多语言模板元信息）。
     *
     * <p>执行流程：步骤一 -> 读取 {@code partner.use_intl} 系统配置判定多语言开关 ->
     * 步骤二 -> 构造客户配置视图并返回普通与多语言模板列契约。</p>
     *
     * @return 客户档案生效配置视图
     */
    @Override
    public CustomerConfigurationVO queryConfiguration() {
        // 读取动态多语言开关配置，未配置时默认关闭
        boolean useIntl = isUseIntlEnabled();
        CustomerConfigurationVO configuration = new CustomerConfigurationVO();
        configuration.setAutoCodeEnabled(Boolean.TRUE);
        configuration.setUseIntl(useIntl);
        configuration.setImportEnabled(Boolean.TRUE);
        configuration.setTranslationImportEnabled(useIntl);
        configuration.setImportTemplateVersion(IMPORT_TEMPLATE_VERSION);
        configuration.setImportColumns(IMPORT_COLUMNS);
        configuration.setImportRequiredColumns(IMPORT_REQUIRED_COLUMNS);
        if (useIntl) {
            configuration.setTranslationTemplateVersion(TRANSLATION_TEMPLATE_VERSION);
            configuration.setTranslationColumns(TRANSLATION_COLUMNS);
            configuration.setTranslationRequiredColumns(TRANSLATION_REQUIRED_COLUMNS);
        } else {
            configuration.setTranslationTemplateVersion(null);
            configuration.setTranslationColumns(List.of());
            configuration.setTranslationRequiredColumns(List.of());
        }
        return configuration;
    }

    /**
     * 分页查询客户档案列表。
     *
     * <p>执行流程：步骤一 -> 构造安全查询副本并转义 LIKE 通配符 ->
     * 步骤二 -> 调用 PageUtil 校验表头筛选与排序白名单及字段查看权 ->
     * 步骤三 -> 执行同源分页查询并批量补齐总公司、业务员、部门、品牌、加工厂、图片与审计人姓名。</p>
     *
     * @param query 分页、筛选与表头条件参数
     * @return 客户档案分页结果
     */
    @Override
    public PageResult<CustomerArchiveVO> queryPage(CustomerArchiveQueryDTO query) {
        log.info("{} - 分页查询, pageNum: {}", BIZ_NAME, query.getPageNum());
        // 构造安全查询副本并转义模糊匹配通配符
        CustomerArchiveQueryDTO safeQuery = prepareSafeQuery(query);
        // 校验表头筛选与排序字段白名单及字段查看权限
        Page<CustomerArchiveVO> page = PageUtil.convert2PageQuery(safeQuery);
        // 执行同源默认排序或表头排序分页查询
        safeQuery.prepareFilters(pageFields, "customer", query==null ? null : query.getExtensionFilter());
        List<CustomerArchiveVO> records = super.baseMapper.queryPage(page, safeQuery,
                dataScopeResolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY));
        if (!records.isEmpty()) {
            // 批量组装关联资料、受控图片及两级审计人姓名，避免 N+1 查询
            enrichVos(records, false);
        }
        return PageUtil.convert2PageResult(page, records);
    }

    /**
     * 按主键查询单个有效客户档案详情。
     *
     * <p>执行流程：步骤一 -> 校验主键合法性并复核当前登录会话 ->
     * 步骤二 -> 查询未删除客户主档，不存在抛出 DATA_NOT_EXIST ->
     * 步骤三 -> 转换为展示视图并按详情规则批量补齐关联资料、图片预览及审计人姓名。</p>
     *
     * @param id 客户档案主键 ID
     * @return 客户档案详情视图
     */
    @Override
    public CustomerArchiveVO queryDetail(Long id) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "客户主键 ID 不合法", "查询详情", String.valueOf(id));
        }
        log.info("{} - 查询详情, customerId: {}", BIZ_NAME, id);
        // 详情读取前复核当前登录会话有效性
        RequestUtil.verifyCurrentSession();
        // 同源左连接 partner_factory 读取未删除客户主档与派生加工厂绑定状态
        CustomerArchiveVO vo = super.baseMapper.queryDetail(id);
        if (vo == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "客户档案不存在或不可访问", "查询详情", String.valueOf(id));
        }
        // 详情场景完整补齐关联名称、图片预览与两级审计人姓名
        enrichVos(List.of(vo), true);
        pageFields.fill("customer", List.of(vo));
        return vo;
    }

    /**
     * 明细导入预检。读取客户详情 -> 验证开放应用的来源限制 -> 核对业务审核状态和地址修改权。
     * @param id 原客户主键
     * @return 可维护明细的客户
     * @throws BusinessException 来源、状态或字段权限不满足时拒绝导入
     */
    @Override
    public CustomerArchiveVO editableDetail(Long id) {
        // 来源标识取自服务端原档，不依赖调用人能否查看这两个字段。
        var detail = queryDetail(id);
        // 工作簿预览与实际保存都保留应用隔离，本地用户和普通客户共用权限。
        if (PartnerArchiveService.blocksOpenWrite(detail.getSourceTenantId(), detail.getSourceId())) {
            throw businessError(UserErrorCode.NO_PERMISSION, "开放应用不能导入外部客户明细", "客户明细导入", String.valueOf(id));
        }
        // 业务审核后仍需撤审方能变更收货明细。
        if (!Objects.equals(detail.getCheckState(), CustomerAuditStateEnum.UNCHECKED.getValue())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "已审核客户不能导入明细", "客户明细导入", String.valueOf(id));
        }
        // 主档的地址组授权与各动态字段权限独立。
        fieldAccess.requireEdit("customer", "addresses");
        return detail;
    }

    /** 关联对象已经被字段权或记录范围裁剪时，阻止投递，不能将裁剪后的空值当作业务值。 */
    @Override
    public CustomerArchiveVO queryWebhook(Long id, Set<String> paths) {
        var detail = queryDetail(id);
        var raw = super.baseMapper.queryDetail(id);
        if (raw == null || !Objects.equals(raw.getVersion(), detail.getVersion())) {
            throw new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "客户档案已变更，请刷新");
        }
        for (String path : paths) {
            boolean rejected = switch (path) {
                case "countryId", "countryName" -> raw.getCountryId() != null && detail.getCountryId() == null;
                case "defaultCurrencyId", "defaultCurrencyName" ->
                        raw.getDefaultCurrencyId() != null && detail.getDefaultCurrencyId() == null;
                case "voucherSubjectId", "voucherSubjectName" ->
                        raw.getVoucherSubjectId() != null && detail.getVoucherSubjectId() == null;
                case "warehouseId", "warehouseName", "warehouseCode", "warehouseEnabled" ->
                        raw.getWarehouseId() != null && (detail.getWarehouseId() == null
                        || path.equals("warehouseName") && detail.getWarehouseName() == null
                        || path.equals("warehouseCode") && detail.getWarehouseCode() == null
                        || path.equals("warehouseEnabled") && detail.getWarehouseEnabled() == null);
                case "salesmanUserId", "salesmanName" -> raw.getSalesmanUserId() != null && detail.getSalesmanName() == null;
                case "factoryId", "factoryCode", "factoryName" -> raw.getFactoryId() != null
                        && (path.equals("factoryName") ? detail.getFactoryName() == null : detail.getFactoryCode() == null);
                case "brandIds", "brandNames", "disabledBrandIds" -> detail.getBrandIds() == null
                        || !queryBrandIdsByCustomerId(id).equals(detail.getBrandIds())
                        || path.equals("brandNames") && detail.getBrandNames().size() != detail.getBrandIds().size();
                case "mainCategories" -> !fieldAccess.canView("customer", "mainCategories");
                default -> (path.equals("addresses") || path.startsWith("addresses."))
                        && (!fieldAccess.canView("customer", "addresses")
                        || path.equals("addresses.shippingAddress") && !fieldAccess.canView("customer", "shippingAddress")
                        || path.equals("addresses.preferred") && !fieldAccess.canView("customer", "shippingPreferred"));
            };
            if (rejected) throw new BusinessException(UserErrorCode.NO_PERMISSION, "客户关联资料不可见，无法投递");
        }
        return detail;
    }

    /** 客户档案不开放删除。防止调用继承的单行删除入口绕过引用保护。 */
    @Override
    public boolean removeById(java.io.Serializable id) {
        if (id instanceof Long customerId && super.baseMapper.hasBusinessLinks(customerId)) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "客户仍被业务资料引用，可停用");
        }
        throw new BusinessException(UserErrorCode.NO_PERMISSION, "客户不可删除，请使用停用");
    }

    /**
     * 查询客户下拉可选项（按当前用户对客户编码与名称的查看权拼接标签，均无权时退回客户 ID）。
     *
     * <p>执行流程：步骤一 -> 构造最小投影单表查询（按启停、母公司、排除主键与默认排序过滤） ->
     * 步骤二 -> 核对 customer.code 与 customer.name 查看权 ->
     * 步骤三 -> 按字段权组装选项标签并返回轻量选项列表。</p>
     *
     * @param parentCompanyOnly 是否仅返回母公司客户
     * @param includeDisabled   是否包含已停用客户
     * @param excludeId         需排除的客户主键 ID
     * @return 客户下拉选项列表
     */
    @Override
    public List<SelectOptionVO> queryOptions(Boolean parentCompanyOnly, Boolean includeDisabled, Long excludeId) {
        log.info("{} - 查询下拉选项, parentCompanyOnly: {}", BIZ_NAME, parentCompanyOnly);
        // 仅投影组装选项所需的最小列集合
        LambdaQueryWrapper<CustomerArchiveEntity> wrapper = Wrappers.lambdaQuery(CustomerArchiveEntity.class)
                .select(CustomerArchiveEntity::getId, CustomerArchiveEntity::getCode, CustomerArchiveEntity::getName);
        if (!Boolean.TRUE.equals(includeDisabled)) {
            wrapper.eq(CustomerArchiveEntity::getStatus, CustomerStatusEnum.ENABLED.getValue());
        }
        if (Boolean.TRUE.equals(parentCompanyOnly)) {
            wrapper.eq(CustomerArchiveEntity::getIsParentCompany, CustomerStatusEnum.FLAG_YES);
        }
        if (excludeId != null && excludeId > 0) {
            wrapper.ne(CustomerArchiveEntity::getId, excludeId);
        }
        wrapper.orderByAsc(CustomerArchiveEntity::getSortOrder)
                .orderByDesc(CustomerArchiveEntity::getCreateTime, CustomerArchiveEntity::getId);

        // 分别核对客户编码与名称查看权，遵循客户选项回退契约绝不泄露受限文本
        boolean showCode = fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "code");
        boolean showName = fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "name");
        List<CustomerArchiveEntity> rows = super.list(wrapper);
        List<SelectOptionVO> options = new ArrayList<>(rows.size());
        for (CustomerArchiveEntity row : rows) {
            String label = buildCustomerOptionLabel(row, showCode, showName);
            options.add(new SelectOptionVO(row.getId(), label));
        }
        return options;
    }

    /**
     * 受控解析指定启用业务员所属部门，供前端选业务员后回显只读业务部门。
     *
     * <p>执行流程：步骤一 -> 校验参数与当前登录会话 ->
     * 步骤二 -> 依次核验 system:user:query、systemUser.departmentId 与 customer.salesmanDepartmentId 查看权 ->
     * 步骤三 -> 按 USER 数据范围查询目标用户并校验未删除且启用态 ->
     * 步骤四 -> 查询并返回所属部门选项（无部门返回 null）。</p>
     *
     * @param userId 目标业务员用户主键 ID
     * @return 所属部门选项；员工未分配部门时返回 {@code null}
     */
    @Override
    public SelectOptionVO querySalesmanDepartment(Long userId) {
        if (userId == null || userId <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "业务员用户 ID 不合法", "查询业务员部门", String.valueOf(userId));
        }
        log.info("{} - 查询业务员所属部门, userId: {}", BIZ_NAME, userId);
        RequestUtil.verifyCurrentSession();
        // 严格依次执行来源模块查询权与跨资源部门字段查看权门禁
        if (!hasOperationPermission(CustomerStatusEnum.PERM_SYSTEM_USER_QUERY)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少系统用户查询权限", "查询业务员部门", String.valueOf(userId));
        }
        if (!fieldAccess.canView(CustomerStatusEnum.RESOURCE_SYSTEM_USER, FIELD_SYSTEM_USER_DEPARTMENT_ID)
                || !fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "salesmanDepartmentId")) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少业务部门字段查看权限", "查询业务员部门", String.valueOf(userId));
        }
        // 在 USER 数据范围内校验目标业务员存在且处于启用态
        UserEntity user = queryEnabledSalesmanInScope(userId);
        Long departmentId = user.getDepartmentId();
        if (departmentId == null) {
            return null;
        }
        Map<Long, String> deptNameMap = departmentService.getDepartmentNameMap(List.of(departmentId));
        String departmentName = deptNameMap.get(departmentId);
        return new SelectOptionVO(departmentId, departmentName == null ? String.valueOf(departmentId) : departmentName);
    }

    /**
     * 新增客户档案。
     *
     * <p>执行流程：步骤一 -> 规范化文本并校验利润率上下限、母公司规则、业务员/团队、品牌与图片绑定 ->
     * 步骤二 -> 涉及仓库时先锁根并核对新选仓，再锁定所选母公司复核资格 ->
     * 步骤三 -> 留空编码自动发号 CU 设 autoCode=1，手填编码去首尾空白设 autoCode=0，查重编码与名称 ->
     * 步骤四 -> 复核会话并保存客户及品牌，按勾选查重建仓后返回客户主键。</p>
     *
     * @param input 客户档案新增请求参数
     * @return 新建客户档案雪花主键 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.CUSTOMER_ARCHIVE_VALUE,
            action = DataChangeLogActionEnum.INSERT,
            targetDataId = "#result",
            operation = "新增客户档案"
    )
    public Long create(CustomerArchiveAddDTO input) {
        log.info("{} - 新增客户档案, hasManualCode: {}", BIZ_NAME, StringUtils.isNotBlank(input.getCode()));
        // 规范化客户名称并校验利润率跨字段关系
        String normalizedName = StringUtils.trimToNull(input.getName());
        if (normalizedName == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "客户名称不能为空", "新增客户", "blankName");
        }
        validateProfitBounds(input.getProfitDown(), input.getProfitUp());

        prepareWarehouse(input.getWarehouseId() != null, input.getCreateWarehouse());
        validateWarehouse(null, input.getWarehouseId());
        // 处理母公司与总公司两级结构，选总公司时必须先锁定母公司行复核资格
        int isParentCompany = defaultFlag(input.getIsParentCompany());
        Long parentCompanyId = input.getParentCompanyId();
        if (isParentCompany == CustomerStatusEnum.FLAG_YES && parentCompanyId != null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "母公司不允许再选择总公司", "新增客户", String.valueOf(parentCompanyId));
        }
        if (parentCompanyId != null) {
            lockAndValidateParentCompany(parentCompanyId, null);
        }

        // 校验业务员（需 system:user:query、USER 范围且启用态）并由服务端重算业务部门
        Long salesmanUserId = input.getSalesmanUserId();
        Long salesmanDepartmentId = null;
        if (salesmanUserId != null) {
            UserEntity salesman = requireSelectableSalesman(salesmanUserId);
            salesmanDepartmentId = salesman.getDepartmentId();
        }

        // 校验所属业务团队部门存在性
        if (input.getTeamDepartmentId() != null && !departmentService.existsDepartment(input.getTeamDepartmentId())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所属业务团队不存在", "新增客户", String.valueOf(input.getTeamDepartmentId()));
        }

        // 去重保序并锁定目标品牌行（遵循 product:brand:query、PRODUCT_BRAND 范围与启用态）
        List<Long> brandIds = deduplicateIds(input.getBrandIds());
        if (!brandIds.isEmpty()) {
            requireOperationPermission(CustomerStatusEnum.PERM_PRODUCT_BRAND_QUERY, "缺少品牌查询权限，无法关联品牌");
            lockAndValidateAddedBrands(brandIds);
        }

        // 校验图片 1、图片 2 禁止同文件双绑及私有临时文件归属
        if (input.getImageFileId1() != null && Objects.equals(input.getImageFileId1(), input.getImageFileId2())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "图片 1 与图片 2 不能绑定同一文件", "新增客户",
                    String.valueOf(input.getImageFileId1()));
        }
        if (input.getImageFileId1() != null) {
            verifyNewTemporaryFileBinding(input.getImageFileId1());
        }
        if (input.getImageFileId2() != null) {
            verifyNewTemporaryFileBinding(input.getImageFileId2());
        }

        // 编码留空由平台自动发号 CU 并标记 autoCode = 1；手填去除首尾空白并保留大小写与前导零
        String manualCode = StringUtils.trimToNull(input.getCode());
        String finalCode = manualCode != null ? manualCode : generateUniqueCustomerCode();
        int autoCode = manualCode != null ? CustomerStatusEnum.FLAG_NO : CustomerStatusEnum.FLAG_YES;

        // 查重编码与名称（企业内未删除记录全局唯一，停用记录仍占码占名）
        assertUniqueCodeAndName(finalCode, normalizedName, null);

        // 组装持久化实体并补齐新建默认值（历史全称等于初始名称）
        verifyCountry(input.getCountryId(), false);
        if (input.getDefaultCurrencyId() != null) currencies.verifyReference(input.getDefaultCurrencyId());
        if (input.getVoucherSubjectId() != null) supply.verify(SupplyKind.Subject, input.getVoucherSubjectId());
        CustomerArchiveEntity entity = buildNewEntity(input, finalCode, autoCode, normalizedName,
                isParentCompany, parentCompanyId, salesmanUserId, salesmanDepartmentId);
        // 写库前复核当前请求会话有效性
        RequestUtil.verifyCurrentSession();
        try {
            super.save(entity);
        } catch (DuplicateKeyException duplicateKeyException) {
            log.error("{} - 新增客户触发唯一键冲突, code: {}", BIZ_NAME, finalCode, duplicateKeyException);
            throw new BusinessException(UserErrorCode.ALREADY_EXIST, "客户编码或客户名称已存在");
        }

        // 按选择顺序从 1 起保存有序品牌关联
        insertCustomerBrands(entity.getId(), brandIds);
        links.save(entity.getId(), input.getAddresses(), true);
        createWarehouseIfNeeded(input.getCreateWarehouse(), entity);
        log.info("{} - 新增客户成功, customerId: {}", BIZ_NAME, entity.getId());
        var createdId = entity.getId();
        pageFields.save("customer",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /**
     * 编辑客户档案。
     *
     * <p>执行流程：步骤一 -> 涉及仓库时先锁根，再按主键升序锁定客户和候选母公司 ->
     * 步骤二 -> 核验版本一致、开放应用来源限制、未业务审核（checkState = 0） ->
     * 步骤三 -> 构造原值 DTO 并经 fieldAccess.merge 仅合并本次提交且有权修改的列 ->
     * 步骤四 -> 校验编码唯一性、加工厂生成锁、母子公司两级防成环、取消母公司无下属引用、新选业务员/团队/品牌/图片 ->
     * 步骤五 -> 仅有差异才更新主表和品牌，再独立处理自动建仓。</p>
     *
     * @param input 客户档案编辑请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(
            businessType = DataChangeLogBusinessTypeEnum.CUSTOMER_ARCHIVE_VALUE,
            action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#args[0].id",
            operation = "修改客户档案"
    )
    public void update(CustomerArchiveUpdateDTO input) {
        Long customerId = input.getId();
        log.info("{} - 编辑客户档案, customerId: {}", BIZ_NAME, customerId);

        // 按稳定主键升序一次性锁定目标客户行及（若有）新候选总公司行，杜绝并发成环与死锁
        prepareWarehouse(fieldAccess.submitted(input, "warehouseId"), input.getCreateWarehouse());
        Long candidateParentId = input.getParentCompanyId();
        Map<Long, CustomerArchiveEntity> lockedMap = lockTargetAndCandidateParent(customerId, candidateParentId);
        CustomerArchiveEntity before = lockedMap.get(customerId);
        if (before == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "客户档案不存在或不可访问", "编辑客户", String.valueOf(customerId));
        }
        if (!Objects.equals(input.getVersion(), before.getVersion())) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "客户档案已变更，请刷新后重试", "编辑客户", String.valueOf(customerId));
        }
        assertEditableState(before, "编辑客户");

        // 读取当前有效有序品牌 ID 列表，构造未脱敏原值 DTO 供 fieldAccess.merge 合并受控差异
        List<Long> beforeBrandIds = queryBrandIdsByCustomerId(customerId);
        CustomerArchiveUpdateDTO original = toUpdateDto(before, beforeBrandIds);
        CustomerArchiveUpdateDTO merged = fieldAccess.merge(original, input);
        validateWarehouse(before.getWarehouseId(), merged.getWarehouseId());
        if (fieldAccess.submitted(input, "countryId")) {
            verifyCountry(merged.getCountryId(), true);
        }
        if (fieldAccess.submitted(input, "defaultCurrencyId")) {
            currencies.verifyReference(merged.getDefaultCurrencyId());
        }
        if (fieldAccess.submitted(input, "voucherSubjectId")) {
            supply.verify(SupplyKind.Subject, merged.getVoucherSubjectId());
        }

        // 规范化合并后的编码、名称及利润率跨字段约束
        String nextCode = StringUtils.trimToNull(merged.getCode());
        String nextName = StringUtils.trimToNull(merged.getName());
        if (nextCode == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "客户编码不能为空", "编辑客户", String.valueOf(customerId));
        }
        if (nextName == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "客户名称不能为空", "编辑客户", String.valueOf(customerId));
        }
        validateProfitBounds(merged.getProfitDown(), merged.getProfitUp());

        boolean codeChanged = !Objects.equals(before.getCode(), nextCode);
        boolean nameChanged = !Objects.equals(before.getName(), nextName);
        // 仅在改码或改名时执行 FOR SHARE 当前读核验加工厂绑定保护，兼顾 ReadView 隔离与普通编辑无 Gap Lock 开销
        if (codeChanged || nameChanged) {
            if (super.baseMapper.selectActiveFactoryIdByCustomerIdForShare(customerId) != null) {
                throw businessError(UserErrorCode.PARAM_ERROR, "加工厂生成的客户不允许在客户档案修改编码或名称", "编辑客户", String.valueOf(customerId));
            }
            assertUniqueCodeAndName(nextCode, nextName, customerId);
        }

        // 校验母公司与总公司两级结构（含取消母公司引用检查与锁内复核母公司资格）
        int nextIsParent = defaultFlag(merged.getIsParentCompany());
        Long nextParentId = merged.getParentCompanyId();
        if (nextIsParent == CustomerStatusEnum.FLAG_YES && nextParentId != null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "母公司不允许选择总公司", "编辑客户", String.valueOf(customerId));
        }
        if (Objects.equals(before.getIsParentCompany(), CustomerStatusEnum.FLAG_YES)
                && nextIsParent == CustomerStatusEnum.FLAG_NO
                && super.baseMapper.existsChildCompany(customerId)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "该母公司已被其他客户引用为总公司，无法取消母公司标记", "编辑客户", String.valueOf(customerId));
        }
        if (nextParentId != null && !Objects.equals(before.getParentCompanyId(), nextParentId)) {
            if (Objects.equals(customerId, nextParentId)) {
                throw businessError(UserErrorCode.PARAM_ERROR, "总公司不能选择客户自身", "编辑客户", String.valueOf(customerId));
            }
            CustomerArchiveEntity lockedParent = lockedMap.get(nextParentId);
            validateLockedParentCompany(lockedParent, nextParentId);
        }

        // 业务员仅在实际提交且值变化时重新核验并重算业务部门，避免误清不可见或已停用的旧业务员
        Long nextSalesmanId = before.getSalesmanUserId();
        Long nextSalesmanDeptId = before.getSalesmanDepartmentId();
        if (fieldAccess.submitted(input, "salesmanUserId")
                && !Objects.equals(before.getSalesmanUserId(), merged.getSalesmanUserId())) {
            nextSalesmanId = merged.getSalesmanUserId();
            if (nextSalesmanId == null) {
                nextSalesmanDeptId = null;
            } else {
                UserEntity salesman = requireSelectableSalesman(nextSalesmanId);
                nextSalesmanDeptId = salesman.getDepartmentId();
            }
        }

        // 所属业务团队仅在实际变更且非空时校验部门存在
        Long nextTeamDeptId = merged.getTeamDepartmentId();
        if (nextTeamDeptId != null && !Objects.equals(before.getTeamDepartmentId(), nextTeamDeptId)
                && !departmentService.existsDepartment(nextTeamDeptId)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所属业务团队不存在", "编辑客户", String.valueOf(nextTeamDeptId));
        }

        // 图片 1、图片 2 统一校验最终合并后的两位绑定（支持同客户跨位移动/互换并校验来源位查权与目标位改权，禁同文件双绑）
        verifyImageBindings(before.getImageFileId1(), before.getImageFileId2(),
                merged.getImageFileId1(), merged.getImageFileId2());

        // 品牌关系仅在显式提交 brandIds 时同步：无 product:brand:query 禁改/禁清；不可见历史品牌保序原位保留，可见停用品牌可移除禁新增
        List<Long> targetBrandIds = null;
        List<CustomerBrandEntity> lockedBrands = null;
        boolean brandChanged = false;
        if (fieldAccess.submitted(input, "brandIds")) {
            requireOperationPermission(CustomerStatusEnum.PERM_PRODUCT_BRAND_QUERY, "缺少品牌查询权限，不允许修改或清空客户品牌");
            List<Long> submittedBrandIds = deduplicateIds(merged.getBrandIds());
            Set<Long> visibleBeforeSet = queryVisibleBrandIdsInScope(beforeBrandIds);
            List<Long> newlyAddedBrandIds = submittedBrandIds.stream()
                    .filter(brandId -> !visibleBeforeSet.contains(brandId))
                    .toList();
            if (!newlyAddedBrandIds.isEmpty()) {
                lockAndValidateAddedBrands(newlyAddedBrandIds);
            }
            targetBrandIds = mergeBrandsPreservingInvisiblePositions(beforeBrandIds, visibleBeforeSet, submittedBrandIds);
            lockedBrands = super.baseMapper.selectAllBrandsForUpdate(customerId);
            brandChanged = hasBrandChanges(lockedBrands, targetBrandIds);
        }

        // 构造目标实体并仅收集实际发生变化的列（historicalName 永不修改）
        CustomerArchiveEntity target = buildMergedEntity(before, merged, nextCode, nextName,
                nextIsParent, nextParentId, nextSalesmanId, nextSalesmanDeptId);
        CustomerArchiveEntity updateEntity = new CustomerArchiveEntity();
        LambdaUpdateWrapper<CustomerArchiveEntity> updateWrapper = Wrappers.lambdaUpdate(CustomerArchiveEntity.class)
                .eq(CustomerArchiveEntity::getId, customerId);
        boolean mainChanged = collectMainChanges(before, target, updateEntity, updateWrapper);

        // 仅勾选建仓时不推进客户版本号
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("customer", customerId, input.getExtensions(), false);
        boolean addressesChanged = fieldAccess.submitted(input, "addresses")
                && links.save(customerId, merged.getAddresses(), false);
        if (!mainChanged && !brandChanged && !extensionsChanged && !addressesChanged) {
            createWarehouseIfNeeded(input.getCreateWarehouse(), before);
            return;
        }

        RequestUtil.verifyCurrentSession();
        if (mainChanged) {
            // 带旧版本号执行带实体更新，交由 @Version 拦截器核对版本并自动 +1，同时清空 id 避免误写主键列
            updateEntity.setId(null);
            updateEntity.setVersion(before.getVersion());
            try {
                boolean updated = super.update(updateEntity, updateWrapper);
                if (!updated) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "客户档案已变更，请刷新后重试", "编辑客户", String.valueOf(customerId));
                }
            } catch (DuplicateKeyException duplicateKeyException) {
                log.error("{} - 编辑客户触发唯一键冲突, customerId: {}", BIZ_NAME, customerId, duplicateKeyException);
                throw new BusinessException(UserErrorCode.ALREADY_EXIST, "客户编码或客户名称已存在");
            }
        } else {
            // 仅品牌关联变化时推进主表版本，防止并发编辑丢失关系变更
            int affected = super.baseMapper.bumpVersion(customerId, before.getVersion(),
                    RequestUtil.getRequestUserId(), DateUtil.now());
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "客户档案已变更，请刷新后重试", "编辑客户", String.valueOf(customerId));
            }
        }

        if (brandChanged) {
            syncCustomerBrands(customerId, lockedBrands, targetBrandIds);
        }
        createWarehouseIfNeeded(input.getCreateWarehouse(), target);
        log.info("{} - 编辑客户成功, customerId: {}", BIZ_NAME, customerId);
    }

    /**
     * 批量启用或停用客户档案（启停互斥，单端点二次精确鉴权并校验 {@code customer.status} 修改权）。
     *
     * <p>执行流程：步骤一 -> 校验动作载荷白名单（仅允许 status，拒绝 approved）与精确启停操作权及 status 修改权 ->
     * 步骤二 -> 按主键升序批量锁定目标客户，核验版本、开放应用来源限制与对立前置状态 ->
     * 步骤三 -> 复核会话并逐条执行条件更新检查影响行数，投递提交后审计事件。</p>
     *
     * @param input 启停动作请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(CustomerActionDTO input) {
        // 校验启停专属载荷，拒绝无关字段夹带
        if (input.getApproved() != null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "启停接口不支持传递审核动作参数", "启停客户", "approved");
        }
        CustomerStatusEnum targetStatus = CustomerStatusEnum.fromValue(input.getStatus());
        if (targetStatus == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "目标启停状态取值不合法", "启停客户", String.valueOf(input.getStatus()));
        }
        boolean enable = targetStatus == CustomerStatusEnum.ENABLED;
        // 服务层按方向二次精确鉴权并要求 customer.status 修改权
        requireOperationPermission(
                enable ? CustomerStatusEnum.PERM_ENABLE : CustomerStatusEnum.PERM_DISABLE,
                enable ? "缺少客户启用操作权限" : "缺少客户停用操作权限");
        fieldAccess.requireEdit(CustomerStatusEnum.RESOURCE_CUSTOMER, "status");

        List<CustomerActionDTO.Target> sortedTargets = sortAndValidateTargets(input.getTargets(), "启停客户");
        List<CustomerArchiveEntity> lockedRows = lockTargetsInOrder(sortedTargets, "启停客户");
        int expectedStatus = enable ? CustomerStatusEnum.DISABLED.getValue() : CustomerStatusEnum.ENABLED.getValue();
        for (CustomerArchiveEntity row : lockedRows) {
            if (!Objects.equals(row.getStatus(), expectedStatus)) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        enable ? "存在已启用客户，不能重复启用" : "存在已停用客户，不能重复停用",
                        "启停客户", String.valueOf(row.getId()));
            }
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        String operation = enable ? "启用客户档案" : "停用客户档案";
        for (CustomerArchiveEntity row : lockedRows) {
            int affected = super.baseMapper.updateStatus(
                    row.getId(), targetStatus.getValue(), expectedStatus, row.getVersion(), operatorId, now);
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "客户状态已变更，请刷新后重试",
                        "启停客户", String.valueOf(row.getId()));
            }
            List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                    .field("status")
                    .label("启停状态")
                    .before(CustomerStatusEnum.describe(expectedStatus))
                    .after(CustomerStatusEnum.describe(targetStatus.getValue()))
                    .build());
            publishAuditEventAfterCommit(row.getId(), DataChangeLogActionEnum.UPDATE, operation, changes);
        }
        log.info("{} - 批量启停成功, count: {}", BIZ_NAME, lockedRows.size());
    }

    /**
     * 批量办理业务审核或撤销业务审核（0/0 ↔ 1/0，单端点二次精确鉴权）。
     *
     * <p>执行流程：步骤一 -> 校验审核专属载荷（拒绝 status）并按 approved 二次精确鉴权 ->
     * 步骤二 -> 按主键升序锁定目标行，核验版本、开放应用来源限制及前置两级审核状态 ->
     * 步骤三 -> 执行带前置状态与版本的条件更新，写/清审核人及时间，逐档投递提交后审计事件。</p>
     *
     * @param input 业务审核动作请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeApproval(CustomerActionDTO input) {
        changeApproval(input, null, null);
    }

    /**
     * 执行流程：检查客户及品牌权限 -> 锁定关联并按原品牌可见范围过滤 -> 保留业务顺序及历史行键。
     * @param customerId 本地客户键
     * @return 仅供同步事务核对的关联
     */
    @Override
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public List<CustomerBrandEntity> querySourceBrands(Long customerId) {
        requireOperationPermission(CustomerStatusEnum.PERM_QUERY, "缺少客户查询权限");
        requireOperationPermission(CustomerStatusEnum.PERM_PRODUCT_BRAND_QUERY, "缺少品牌查询权限");
        if (!fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "brandIds")) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        var relations = super.baseMapper.selectAllBrandsForUpdate(customerId);
        var visible = queryVisibleBrandIdsInScope(relations.stream().map(CustomerBrandEntity::getBrandId).toList());
        return relations.stream().filter(row -> visible.contains(row.getBrandId()))
                .sorted(java.util.Comparator.comparing(CustomerBrandEntity::getSortOrder)
                        .thenComparing(CustomerBrandEntity::getId)).toList();
    }

    /**
     * 执行流程：检查专用应用、编辑和停用授权 -> 按来源与版本删除 -> 登记操作审计。
     * 只允许在接收事务内调用，普通客户接口不开放删除行为。
     */
    @Override
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public void deleteSourceCustomer(String sourceKey, Long id, Integer version) {
        if (RequestUtil.getOpenAccount() == null || !RequestUtil.getOpenAccount().equals(RequestUtil.getRequestUserId())) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        RequestUtil.requireOpenRoute("POST /openapi/archive-sync/apply");
        RequestUtil.requireOpenRoute("PUT /openapi/customer");
        RequestUtil.requireOpenRoute("PUT /openapi/customer/status");
        requireOperationPermission(CustomerStatusEnum.PERM_DISABLE, "缺少停用客户权限");
        fieldAccess.requireEdit(CustomerStatusEnum.RESOURCE_CUSTOMER, "status");
        RequestUtil.verifyCurrentSession();
        if (super.baseMapper.deleteSourceCustomer(sourceKey, id, version, RequestUtil.getRequestUserId(), DateUtil.now()) != 1) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "客户来源或版本不匹配", "接收客户删除", String.valueOf(id));
        }
        publishAuditEventAfterCommit(id, DataChangeLogActionEnum.DELETE, "接收客户删除", List.of());
    }

    /**
     * 执行流程：验证开放入口及人员范围 -> 按原权限和状态校验执行审核。
     * 来源身份不通过普通客户接口开放，更新人和审计日志仍使用当前账号。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void applySourceApproval(CustomerActionDTO input, boolean finance, Long reviewer,
                                    LocalDateTime reviewedAt, String financeName) {
        if (RequestUtil.getOpenAccount() == null || !RequestUtil.getOpenAccount().equals(RequestUtil.getRequestUserId())) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        RequestUtil.requireOpenRoute("POST /openapi/archive-sync/apply");
        RequestUtil.requireOpenRoute(finance ? "PUT /openapi/customer/finance-approval" : "PUT /openapi/customer/approval");
        if (Boolean.TRUE.equals(input.getApproved())) {
            if (reviewer == null || reviewedAt == null) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "来源审核人和时间不能为空");
            }
            requireOperationPermission(CustomerStatusEnum.PERM_SYSTEM_USER_QUERY, "缺少审核人员查询权限");
            // 与客户业务员使用同一员工数据范围，不能引用无权限或已失效的人员。
            queryEnabledSalesmanInScope(reviewer);
        }
        if (finance) {
            changeFinanceApproval(input, reviewer, reviewedAt, financeName);
        } else {
            changeApproval(input, reviewer, reviewedAt);
        }
    }

    /** 本地审核保存当前操作人及时间，接收审核保存来源人员和时间。 */
    private void changeApproval(CustomerActionDTO input, Long reviewer, LocalDateTime reviewedAt) {
        if (input.getStatus() != null || input.getApproved() == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "业务审核参数不合法", "业务审核", String.valueOf(input.getApproved()));
        }
        boolean approve = Boolean.TRUE.equals(input.getApproved());
        requireOperationPermission(
                approve ? CustomerStatusEnum.PERM_APPROVE : CustomerStatusEnum.PERM_REVOKE,
                approve ? "缺少客户业务审核操作权限" : "缺少客户撤销业务审核操作权限");

        List<CustomerActionDTO.Target> sortedTargets = sortAndValidateTargets(input.getTargets(), "业务审核");
        List<CustomerArchiveEntity> lockedRows = lockTargetsInOrder(sortedTargets, "业务审核");
        int expectedCheck = approve ? CustomerAuditStateEnum.UNCHECKED.getValue() : CustomerAuditStateEnum.CHECKED.getValue();
        int targetCheck = approve ? CustomerAuditStateEnum.CHECKED.getValue() : CustomerAuditStateEnum.UNCHECKED.getValue();
        for (CustomerArchiveEntity row : lockedRows) {
            if (Objects.equals(row.getFinanceState(), CustomerAuditStateEnum.CHECKED.getValue())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "客户已财务审核，请先撤销财务审核", "业务审核", String.valueOf(row.getId()));
            }
            if (!Objects.equals(row.getCheckState(), expectedCheck)) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        approve ? "存在已业务审核客户，不能重复审核" : "存在未业务审核客户，不能撤销审核",
                        "业务审核", String.valueOf(row.getId()));
            }
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        String operation = approve ? "业务审核客户档案" : "撤销客户业务审核";
        for (CustomerArchiveEntity row : lockedRows) {
            CustomerArchiveEntity patch = new CustomerArchiveEntity();
            patch.setId(row.getId());
            patch.setCheckState(targetCheck);
            patch.setCheckBy(approve ? Objects.requireNonNullElse(reviewer, operatorId) : null);
            patch.setCheckTime(approve ? Objects.requireNonNullElse(reviewedAt, now) : null);
            patch.setUpdateBy(operatorId);
            patch.setUpdateTime(now);
            int affected = super.baseMapper.updateCheckState(
                    patch, expectedCheck, CustomerAuditStateEnum.UNCHECKED.getValue(), row.getVersion());
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "客户审核状态已变更，请刷新后重试",
                        "业务审核", String.valueOf(row.getId()));
            }
            List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                    .field("checkState")
                    .label("业务审核状态")
                    .before(CustomerAuditStateEnum.describeCheck(expectedCheck))
                    .after(CustomerAuditStateEnum.describeCheck(targetCheck))
                    .build());
            publishAuditEventAfterCommit(row.getId(), DataChangeLogActionEnum.UPDATE, operation, changes);
        }
        log.info("{} - 批量业务审核流转成功, count: {}", BIZ_NAME, lockedRows.size());
    }

    /**
     * 批量办理财务审核或撤销财务审核（1/0 ↔ 1/1，单端点二次精确鉴权）。
     *
     * <p>执行流程：步骤一 -> 校验财审专属载荷（拒绝 status）并按 approved 二次精确鉴权 ->
     * 步骤二 -> 按主键升序锁定目标行，核验版本、开放应用来源限制及前置状态（必须已业务审核） ->
     * 步骤三 -> 执行带前置状态与版本的条件更新，写/清财审人、财审姓名与时间，逐档投递提交后审计事件。</p>
     *
     * @param input 财务审核动作请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeFinanceApproval(CustomerActionDTO input) {
        changeFinanceApproval(input, null, null, null);
    }

    /** 财审人名称保存当时的快照，不能以接收应用的账号名称替代。 */
    private void changeFinanceApproval(CustomerActionDTO input, Long reviewer, LocalDateTime reviewedAt, String financeName) {
        if (input.getStatus() != null || input.getApproved() == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "财务审核参数不合法", "财务审核", String.valueOf(input.getApproved()));
        }
        boolean approve = Boolean.TRUE.equals(input.getApproved());
        requireOperationPermission(
                approve ? CustomerStatusEnum.PERM_FINANCE_APPROVE : CustomerStatusEnum.PERM_FINANCE_REVOKE,
                approve ? "缺少客户财务审核操作权限" : "缺少客户撤销财务审核操作权限");

        List<CustomerActionDTO.Target> sortedTargets = sortAndValidateTargets(input.getTargets(), "财务审核");
        List<CustomerArchiveEntity> lockedRows = lockTargetsInOrder(sortedTargets, "财务审核");
        int expectedFinance = approve ? CustomerAuditStateEnum.UNCHECKED.getValue() : CustomerAuditStateEnum.CHECKED.getValue();
        int targetFinance = approve ? CustomerAuditStateEnum.CHECKED.getValue() : CustomerAuditStateEnum.UNCHECKED.getValue();
        for (CustomerArchiveEntity row : lockedRows) {
            if (!Objects.equals(row.getCheckState(), CustomerAuditStateEnum.CHECKED.getValue())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "客户未通过业务审核，不允许财务审核", "财务审核", String.valueOf(row.getId()));
            }
            if (!Objects.equals(row.getFinanceState(), expectedFinance)) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        approve ? "存在已财务审核客户，不能重复财审" : "存在未财务审核客户，不能撤销财审",
                        "财务审核", String.valueOf(row.getId()));
            }
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        String operatorName = reviewer == null ? resolveOperatorDisplayName() : financeName;
        LocalDateTime now = DateUtil.now();
        String operation = approve ? "财务审核客户档案" : "撤销客户财务审核";
        for (CustomerArchiveEntity row : lockedRows) {
            CustomerArchiveEntity patch = new CustomerArchiveEntity();
            patch.setId(row.getId());
            patch.setFinanceState(targetFinance);
            patch.setFinanceBy(approve ? Objects.requireNonNullElse(reviewer, operatorId) : null);
            patch.setFinanceName(approve ? operatorName : null);
            patch.setFinanceTime(approve ? Objects.requireNonNullElse(reviewedAt, now) : null);
            patch.setUpdateBy(operatorId);
            patch.setUpdateTime(now);
            int affected = super.baseMapper.updateFinanceState(
                    patch, CustomerAuditStateEnum.CHECKED.getValue(), expectedFinance, row.getVersion());
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "客户财务审核状态已变更，请刷新后重试",
                        "财务审核", String.valueOf(row.getId()));
            }
            List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                    .field("financeState")
                    .label("财务审核状态")
                    .before(CustomerAuditStateEnum.describeFinance(expectedFinance))
                    .after(CustomerAuditStateEnum.describeFinance(targetFinance))
                    .build());
            publishAuditEventAfterCommit(row.getId(), DataChangeLogActionEnum.UPDATE, operation, changes);
        }
        log.info("{} - 批量财务审核流转成功, count: {}", BIZ_NAME, lockedRows.size());
    }

    /**
     * 列表上下移调整客户排序序号（仅默认排序下开放，锁后复核本页相邻性，保护已审核行，复核开放应用来源限制）。
     *
     * <p>执行流程：步骤一 -> 校验方向合法性、二次方向鉴权、sortOrder 修改权与禁止表头排序 ->
     * 步骤二 -> 核验两目标主键不同并按提交 query 重查本页验证相邻性 ->
     * 步骤三 -> 按主键升序锁定两行并核验版本/未审/开放应用来源限制，锁后再次复核本页相邻性 ->
     * 步骤四 -> 若两行序号不同且交换后不与周边同号撞车则直接互换；否则扩展并锁定最小连续行段，复核段内审核状态及开放应用来源限制后连续重排 ->
     * 步骤五 -> 带版本条件更新实际变动的行并逐档发布提交后审计事件。</p>
     *
     * @param input 调序请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeOrder(CustomerOrderDTO input) {
        String direction = StringUtils.trimToEmpty(input.getDirection());
        boolean moveUp = CustomerStatusEnum.DIRECTION_UP.equals(direction);
        boolean moveDown = CustomerStatusEnum.DIRECTION_DOWN.equals(direction);
        if (!moveUp && !moveDown) {
            throw businessError(UserErrorCode.PARAM_ERROR, "移动方向仅支持 UP 或 DOWN", "调整排序", direction);
        }
        // 按移动方向二次精确鉴权并要求 sortOrder 字段修改权
        requireOperationPermission(
                moveUp ? CustomerStatusEnum.PERM_UP : CustomerStatusEnum.PERM_DOWN,
                moveUp ? "缺少客户上移操作权限" : "缺少客户下移操作权限");
        fieldAccess.requireEdit(CustomerStatusEnum.RESOURCE_CUSTOMER, "sortOrder");

        // 仅默认业务排序下允许上下移，开启表头自定义排序直接拒绝
        CustomerArchiveQueryDTO query = input.getQuery();
        if (query.getHeaderSort() != null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "自定义表头排序状态下不支持上下移，请恢复默认排序后重试", "调整排序", direction);
        }
        CustomerActionDTO.Target currentTarget = input.getCurrentTarget();
        CustomerActionDTO.Target adjacentTarget = input.getAdjacentTarget();
        if (Objects.equals(currentTarget.getId(), adjacentTarget.getId())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "待交换的两条客户记录不能相同", "调整排序", String.valueOf(currentTarget.getId()));
        }

        // 重查当前页核验两行真实相邻性（同时通过 PageUtil 校验表头筛选白名单与权限）
        CustomerArchiveQueryDTO safeQuery = prepareSafeQuery(query);
        verifyPageAdjacency(safeQuery, currentTarget.getId(), adjacentTarget.getId(), moveUp);

        // 按主键升序先锁定两行核验版本、未业务审核与开放应用来源限制
        List<CustomerActionDTO.Target> pairTargets = sortAndValidateTargets(List.of(currentTarget, adjacentTarget), "调整排序");
        Map<Long, CustomerArchiveEntity> pairLocked = lockTargetsInOrder(pairTargets, "调整排序").stream()
                .collect(Collectors.toMap(CustomerArchiveEntity::getId, Function.identity()));
        CustomerArchiveEntity currentRow = pairLocked.get(currentTarget.getId());
        CustomerArchiveEntity adjacentRow = pairLocked.get(adjacentTarget.getId());
        assertEditableState(currentRow, "调整排序");
        assertEditableState(adjacentRow, "调整排序");

        // 持锁后再次复核本页真实相邻性，防止等锁前列表顺序已被并发改写
        verifyPageAdjacency(safeQuery, currentTarget.getId(), adjacentTarget.getId(), moveUp);

        // upper 为交换前排在前面的行，lower 为交换前排在后面的行
        CustomerArchiveEntity upper = moveUp ? adjacentRow : currentRow;
        CustomerArchiveEntity lower = moveUp ? currentRow : adjacentRow;
        int upperSort = upper.getSortOrder() == null ? 0 : upper.getSortOrder();
        int lowerSort = lower.getSortOrder() == null ? 0 : lower.getSortOrder();

        // 计算需要写入的新序号映射（按客户 ID 归集待变更行）
        List<CustomerArchiveEntity> rowsToUpdate;
        Map<Long, Integer> nextSortById = new LinkedHashMap<>();
        boolean directSwapSafe = upperSort < lowerSort
                && super.baseMapper.countOtherBySortOrder(upperSort, upper.getId()) == 0
                && super.baseMapper.countOtherBySortOrder(lowerSort, lower.getId()) == 0;
        if (directSwapSafe) {
            // 两行序号不同且目标序号无周边撞车，直接互换即可避免额外越位
            rowsToUpdate = List.of(upper, lower);
            nextSortById.put(upper.getId(), lowerSort);
            nextSortById.put(lower.getId(), upperSort);
        } else {
            // 同序号或交换后会产生撞号越位：计算并锁定消除撞号所需的最小连续行段
            rowsToUpdate = resolveAndLockMinimalSortSegment(upper, lower, upperSort, lowerSort, nextSortById);
        }

        RequestUtil.verifyCurrentSession();
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        String operation = moveUp ? "上移客户排序" : "下移客户排序";
        for (CustomerArchiveEntity row : rowsToUpdate) {
            Integer nextSort = nextSortById.get(row.getId());
            if (nextSort == null || Objects.equals(row.getSortOrder(), nextSort)) {
                continue;
            }
            int affected = super.baseMapper.updateSortOrder(row.getId(), nextSort, row.getVersion(), operatorId, now);
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "客户排序状态已变更，请刷新后重试",
                        "调整排序", String.valueOf(row.getId()));
            }
            List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                    .field("sortOrder")
                    .label("序号")
                    .before(String.valueOf(row.getSortOrder()))
                    .after(String.valueOf(nextSort))
                    .build());
            publishAuditEventAfterCommit(row.getId(), DataChangeLogActionEnum.UPDATE, operation, changes);
        }
        log.info("{} - 列表调序成功, customerId: {}", BIZ_NAME, currentTarget.getId());
    }

    /**
     * 按当前完整筛选条件跨页查询普通导出数据（上限 10,000 行，空数据或超限均抛业务异常）。
     *
     * <p>执行流程：步骤一 -> 构造安全查询副本并校验表头权限 ->
     * 步骤二 -> 多查 1 条（10,001）判界，空数据或超限立即拒绝 ->
     * 步骤三 -> 批量补齐关联名称与审计人姓名并转换为服务端可读导出行列表。</p>
     *
     * @param query 客户筛选与表头排序参数
     * @return 受控导出行列表
     */
    @Override
    public List<CustomerExcelVO> queryExport(CustomerArchiveQueryDTO query) {
        log.info("{} - 执行普通导出查询, pageNum: {}", BIZ_NAME, query == null ? 1 : query.getPageNum());
        CustomerArchiveQueryDTO safeQuery = prepareSafeQuery(query == null ? new CustomerArchiveQueryDTO() : query);
        PageUtil.validateHeaders(safeQuery);
        // 多查 1 条做 10,000 行上限判界，命中 10,001 条拒绝导出
        List<CustomerArchiveVO> rows = super.baseMapper.queryExportList(safeQuery, CustomerStatusEnum.MAX_EXPORT_ROWS + 1,
                dataScopeResolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY));
        if (rows == null || rows.isEmpty()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "暂无符合条件的客户数据可导出", "普通导出", "0");
        }
        if (rows.size() > CustomerStatusEnum.MAX_EXPORT_ROWS) {
            throw businessError(UserErrorCode.PARAM_ERROR, "导出数据超过 10,000 行上限，请缩小筛选范围后重试",
                    "普通导出", String.valueOf(rows.size()));
        }
        enrichVos(rows, false);
        var categoryLabels = links.labels();
        List<CustomerExcelVO> result = new ArrayList<>(rows.size());
        for (CustomerArchiveVO row : rows) {
            result.add(toExcelVo(row, categoryLabels));
        }
        return result;
    }

    /**
     * 按当前完整筛选条件跨页查询多语言 6 列导出数据（受 {@code partner.use_intl} 开关与 10,000 行上限约束）。
     *
     * <p>执行流程：步骤一 -> 校验多语言开关开启，关闭直接拒绝 ->
     * 步骤二 -> 构造安全查询并校验表头权限，查至多 10,001 条判界 ->
     * 步骤三 -> 映射为固定 6 列受控导出模型返回。</p>
     *
     * @param query 客户筛选与表头排序参数
     * @return 多语言 6 列受控导出行列表
     */
    @Override
    public List<CustomerTranslationExcelVO> queryTranslationExport(CustomerArchiveQueryDTO query) {
        if (!isUseIntlEnabled()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前企业未启用多语言功能", "多语言导出", CustomerStatusEnum.CONFIG_KEY_USE_INTL);
        }
        log.info("{} - 执行多语言导出查询, pageNum: {}", BIZ_NAME, query == null ? 1 : query.getPageNum());
        CustomerArchiveQueryDTO safeQuery = prepareSafeQuery(query == null ? new CustomerArchiveQueryDTO() : query);
        PageUtil.validateHeaders(safeQuery);
        List<CustomerArchiveVO> rows = super.baseMapper.queryExportList(safeQuery, CustomerStatusEnum.MAX_EXPORT_ROWS + 1,
                dataScopeResolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY));
        if (rows == null || rows.isEmpty()) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "暂无符合条件的客户多语言数据可导出", "多语言导出", "0");
        }
        if (rows.size() > CustomerStatusEnum.MAX_EXPORT_ROWS) {
            throw businessError(UserErrorCode.PARAM_ERROR, "多语言导出数据超过 10,000 行上限，请缩小筛选范围后重试",
                    "多语言导出", String.valueOf(rows.size()));
        }
        List<CustomerTranslationExcelVO> result = new ArrayList<>(rows.size());
        for (CustomerArchiveVO row : rows) {
            CustomerTranslationExcelVO item = new CustomerTranslationExcelVO();
            item.setCode(row.getCode());
            item.setName(row.getName());
            item.setNameTw(row.getNameTw());
            item.setNameEn(row.getNameEn());
            item.setNameVi(row.getNameVi());
            item.setNameJa(row.getNameJa());
            result.add(item);
        }
        return result;
    }

    /**
     * 分页查询指定客户档案的受控变更摘要日志（强制绑定业务类型 6 与路径主键）。
     *
     * <p>执行流程：步骤一 -> 校验客户主键并复核当前登录会话 ->
     * 步骤二 -> 确认目标有效客户存在 ->
     * 步骤三 -> 构造隔离查询条件固定覆盖 businessType = 6 与 targetDataId = id 并调用 queryByTarget ->
     * 步骤四 -> 分别裁剪历史仓库标签和操作人姓名，返回分页结果。</p>
     *
     * @param id    客户档案主键 ID
     * @param query 分页与日志筛选参数
     * @return 受控操作日志分页结果
     */
    @Override
    public PageResult<CustomerLogVO> queryLogs(Long id, DataChangeLogQueryDTO query) {
        if (id == null || id <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "客户主键 ID 不合法", "查询变更日志", String.valueOf(id));
        }
        RequestUtil.verifyCurrentSession();
        // 核验目标客户存在，防止探测不存在主键的日志记录
        boolean exists = super.lambdaQuery()
                .select(CustomerArchiveEntity::getId)
                .eq(CustomerArchiveEntity::getId, id)
                .exists();
        if (!exists) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "客户档案不存在或不可访问", "查询变更日志", String.valueOf(id));
        }

        // 强制绑定业务类型 6 与路径主键，阻断客户端篡改目标
        DataChangeLogQueryDTO safeQuery = new DataChangeLogQueryDTO();
        if (query != null) {
            safeQuery.setPageNum(query.getPageNum());
            safeQuery.setPageSize(query.getPageSize());
            safeQuery.setSearchCount(query.getSearchCount());
            safeQuery.setKeywords(query.getKeywords());
            safeQuery.setOperatorUserId(query.getOperatorUserId());
            safeQuery.setOperatorUserName(query.getOperatorUserName());
            safeQuery.setChangeAction(query.getChangeAction());
            safeQuery.setSourceType(query.getSourceType());
            safeQuery.setStartDate(query.getStartDate());
            safeQuery.setEndDate(query.getEndDate());
        }
        safeQuery.setBusinessType(DataChangeLogBusinessTypeEnum.CUSTOMER_ARCHIVE_VALUE);
        safeQuery.setTargetDataId(id);

        Page<?> page = PageUtil.convert2PageQuery(safeQuery);
        List<DataChangeLogVO> rawList = dataChangeLogDao.queryByTarget(page, safeQuery);
        boolean canViewOperatorName = fieldAccess.canView(CustomerStatusEnum.RESOURCE_SYSTEM_USER, FIELD_SYSTEM_USER_REAL_NAME);
        RequestUser currentUser = RequestUtil.getRequestUser();
        boolean includeOperatorId = canViewOperatorName
                && currentUser != null
                && Boolean.TRUE.equals(currentUser.getAdministratorFlag());
        List<CustomerLogVO> safeList = new ArrayList<>(rawList.size());
        for (DataChangeLogVO item : rawList) {
            CustomerLogVO vo = new CustomerLogVO();
            vo.setId(item.getId());
            vo.setTargetDataId(item.getTargetDataId());
            vo.setBusinessType(item.getBusinessType());
            vo.setChangeAction(item.getChangeAction());
            vo.setSourceType(item.getSourceType());
            vo.setOccurTime(item.getOccurTime() != null ? item.getOccurTime() : item.getCreateTime());
            vo.setCreateTime(item.getCreateTime());
            vo.setOperation(item.getOperation());
            vo.setChangeSummary(logSummary(item));
            vo.setOperatorUserId(includeOperatorId ? item.getOperatorUserId() : null);
            vo.setOperatorUserName(canViewOperatorName ? item.getOperatorUserName() : null);
            safeList.add(vo);
        }
        return PageUtil.convert2PageResult(page, safeList);
    }

    /**
     * 在单个本地事务中整批保存普通 29 列导入预检结果。
     *
     * <p>执行流程：步骤一 -> 复核会话、按行复核新增/更新操作权与全部非空列字段修改权 ->
     * 步骤二 -> 按稳定升序统一锁定全部更新目标客户行、目标母公司行与目标品牌行 ->
     * 步骤三 -> 为空编码新增行一次性批量调用 BizNoUtil.generateOrderNos 发号 ->
     * 步骤四 -> 逐行核验版本/状态/来源/唯一键冲突（拒绝新增冲突静默转更新与跨行名称互换），执行落库与品牌同步 ->
     * 步骤五 -> 逐档投递提交后审计事件，任一失败整批回滚。</p>
     *
     * @param prepared 预检通过后的内部准备对象列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveImported(List<CustomerPreparedBO> prepared) {
        if (prepared == null || prepared.isEmpty()) {
            return;
        }
        log.info("{} - 整批事务保存普通导入, count: {}", BIZ_NAME, prepared.size());
        RequestUtil.verifyCurrentSession();

        // 1. 事务内二次复核每行实际动作操作权与全部非空列字段修改权
        // 与手工保存一致，先锁仓库根，再锁客户；旧模板或空列不触及仓库。
        prepareWarehouse(prepared.stream().anyMatch(row -> row.getWarehouseId() != null), false);
        int blankCodeCreateCount = 0;
        Set<Long> customerIdsToLock = new LinkedHashSet<>();
        Set<Long> brandIdsToLock = new LinkedHashSet<>();
        for (CustomerPreparedBO row : prepared) {
            requireOperationPermission(
                    row.isUpdateMode() ? CustomerStatusEnum.PERM_UPDATE : CustomerStatusEnum.PERM_CREATE,
                    row.isUpdateMode() ? "缺少客户档案编辑权限，无法更新既有客户" : "缺少客户档案新建权限，无法新增客户");
            if (row.getTouchedFields() != null) {
                for (String fieldCode : row.getTouchedFields()) {
                    fieldAccess.requireEdit(CustomerArchiveImporter.writeResource(fieldCode, row.isUpdateMode()), fieldCode);
                }
            }
            verifyCountry(row.getCountryId(), false);
            if (row.getDefaultCurrencyId() != null) currencies.verifyReference(row.getDefaultCurrencyId());
            if (row.getVoucherSubjectId() != null) supply.verify(SupplyKind.Subject, row.getVoucherSubjectId());
            if (!row.isUpdateMode() && row.getCode() == null) {
                blankCodeCreateCount++;
            }
            if (row.isUpdateMode() && row.getTargetId() != null) {
                customerIdsToLock.add(row.getTargetId());
            }
            if (row.getParentCompanyId() != null) {
                customerIdsToLock.add(row.getParentCompanyId());
            }
            if (row.getBrandIds() != null && !row.getBrandIds().isEmpty()) {
                brandIdsToLock.addAll(row.getBrandIds());
            }
        }

        // 2. 按主键升序一次性锁定全部更新目标与总公司母公司行、以及品牌行，防止死锁
        Map<Long, CustomerArchiveEntity> lockedCustomers = new HashMap<>();
        if (!customerIdsToLock.isEmpty()) {
            List<Long> sortedCustomerIds = customerIdsToLock.stream().sorted().toList();
            for (CustomerArchiveEntity entity : super.baseMapper.selectByIdsForUpdate(sortedCustomerIds)) {
                lockedCustomers.put(entity.getId(), entity);
            }
        }
        if (!brandIdsToLock.isEmpty()) {
            requireOperationPermission(CustomerStatusEnum.PERM_PRODUCT_BRAND_QUERY, "缺少品牌查询权限，无法导入品牌");
            lockAndValidateAddedBrands(brandIdsToLock.stream().sorted().toList());
        }

        // 3. 在事务内一次性为空编码新增行批量发号 CU，并核验无编码碰撞
        Iterator<String> generatedCodeIterator = blankCodeCreateCount > 0
                ? generateBatchUniqueCustomerCodes(blankCodeCreateCount).iterator()
                : Collections.emptyIterator();

        // 4. 读取当前最大排序序号用于新增行连续排号
        int nextSortOrder = defaultSortBase() + 1;
        for (CustomerPreparedBO row : prepared) {
            // 事务内实时核验总公司资格与业务员范围/启用态
            if (row.getParentCompanyId() != null) {
                CustomerArchiveEntity parent = lockedCustomers.get(row.getParentCompanyId());
                validateLockedParentCompany(parent, row.getParentCompanyId());
            }
            Long latestSalesmanDeptId = row.getSalesmanDepartmentId();
            if (row.getSalesmanUserId() != null) {
                UserEntity salesman = requireSelectableSalesman(row.getSalesmanUserId());
                latestSalesmanDeptId = salesman.getDepartmentId();
            }

            if (row.isUpdateMode()) {
                CustomerArchiveEntity before = lockedCustomers.get(row.getTargetId());
                if (before == null) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT,
                            "第 " + row.getRowNumber() + " 行目标客户已不存在，导入已取消", "普通导入保存", String.valueOf(row.getTargetId()));
                }
                if (!Objects.equals(before.getVersion(), row.getExpectedVersion())) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT,
                            "第 " + row.getRowNumber() + " 行客户已被他人修改，请重新上传导入", "普通导入保存", String.valueOf(before.getId()));
                }
                if (!Objects.equals(before.getCode(), row.getCode())) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT,
                            "第 " + row.getRowNumber() + " 行客户编码已变更，请重新上传导入", "普通导入保存", String.valueOf(before.getId()));
                }
                assertEditableState(before, "普通导入保存");
                if (row.getWarehouseId() != null) {
                    validateWarehouse(before.getWarehouseId(), row.getWarehouseId());
                }
                // 仅在改名时执行 FOR SHARE 当前读核验加工厂绑定保护
                if (row.getName() != null && !Objects.equals(before.getName(), row.getName())
                        && super.baseMapper.selectActiveFactoryIdByCustomerIdForShare(before.getId()) != null) {
                    throw businessError(UserErrorCode.PARAM_ERROR,
                            "第 " + row.getRowNumber() + " 行加工厂生成的客户不允许导入改名", "普通导入保存", String.valueOf(before.getId()));
                }
                if (row.getParentCompanyId() != null) {
                    if (Objects.equals(before.getIsParentCompany(), CustomerStatusEnum.FLAG_YES)) {
                        throw businessError(UserErrorCode.PARAM_ERROR,
                                "第 " + row.getRowNumber() + " 行母公司不允许设置总公司", "普通导入保存", String.valueOf(before.getId()));
                    }
                    if (Objects.equals(before.getId(), row.getParentCompanyId())) {
                        throw businessError(UserErrorCode.PARAM_ERROR,
                                "第 " + row.getRowNumber() + " 行总公司不能选择自身", "普通导入保存", String.valueOf(before.getId()));
                    }
                }
                updateImportedCustomer(before, row, latestSalesmanDeptId);
            } else {
                validateWarehouse(null, row.getWarehouseId());
                String finalCode = row.getCode() != null ? row.getCode() : generatedCodeIterator.next();
                int autoCode = row.getCode() != null ? CustomerStatusEnum.FLAG_NO : CustomerStatusEnum.FLAG_YES;
                // 严格禁止新增冲突被静默转为更新
                assertUniqueCodeAndName(finalCode, row.getName(), null);
                insertImportedCustomer(row, finalCode, autoCode, latestSalesmanDeptId, nextSortOrder++);
            }
        }
        log.info("{} - 整批普通导入提交完成, count: {}", BIZ_NAME, prepared.size());
    }

    /**
     * 在单个本地事务中整批保存多语言 6 列导入预检结果。
     *
     * <p>执行流程：步骤一 -> 校验多语言开关与会话，按行核验更新操作权与非空译名字段修改权 ->
     * 步骤二 -> 按主键升序锁定全部目标客户行 ->
     * 步骤三 -> 逐行核验版本一致、编码与中文名称未变、未业务审核与开放应用来源限制 ->
     * 步骤四 -> 仅覆盖非空译名列带版本更新，并逐档投递提交后审计事件。</p>
     *
     * @param prepared 预检通过后的多语言准备对象列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveTranslationImported(List<CustomerPreparedBO> prepared) {
        if (prepared == null || prepared.isEmpty()) {
            return;
        }
        if (!isUseIntlEnabled()) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前企业未启用多语言功能", "多语言导入保存", CustomerStatusEnum.CONFIG_KEY_USE_INTL);
        }
        log.info("{} - 整批事务保存多语言导入, count: {}", BIZ_NAME, prepared.size());
        RequestUtil.verifyCurrentSession();

        Set<Long> targetIds = new LinkedHashSet<>();
        for (CustomerPreparedBO row : prepared) {
            if (row.getTouchedFields() != null && !row.getTouchedFields().isEmpty()) {
                requireOperationPermission(CustomerStatusEnum.PERM_UPDATE, "缺少客户编辑权限，无法导入多语言译名");
                for (String fieldCode : row.getTouchedFields()) {
                    fieldAccess.requireEdit(CustomerStatusEnum.RESOURCE_CUSTOMER, fieldCode);
                }
            }
            targetIds.add(row.getTargetId());
        }

        List<Long> sortedIds = targetIds.stream().sorted().toList();
        Map<Long, CustomerArchiveEntity> lockedMap = super.baseMapper.selectByIdsForUpdate(sortedIds).stream()
                .collect(Collectors.toMap(CustomerArchiveEntity::getId, Function.identity()));

        for (CustomerPreparedBO row : prepared) {
            CustomerArchiveEntity before = lockedMap.get(row.getTargetId());
            if (before == null) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT,
                        "第 " + row.getRowNumber() + " 行目标客户已不存在，导入已取消", "多语言导入保存", String.valueOf(row.getTargetId()));
            }
            if (!Objects.equals(before.getVersion(), row.getExpectedVersion())) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT,
                        "第 " + row.getRowNumber() + " 行客户已被他人修改，请重新上传导入", "多语言导入保存", String.valueOf(before.getId()));
            }
            if (!Objects.equals(before.getCode(), row.getCode()) || !Objects.equals(before.getName(), row.getName())) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT,
                        "第 " + row.getRowNumber() + " 行客户编码或中文名称已变更，请重新上传导入", "多语言导入保存", String.valueOf(before.getId()));
            }
            assertEditableState(before, "多语言导入保存");

            // 仅覆盖本次提交的非空译名列
            CustomerArchiveEntity patch = new CustomerArchiveEntity();
            List<AuditFieldChange> changes = new ArrayList<>();
            if (row.getNameTw() != null && !Objects.equals(before.getNameTw(), row.getNameTw())) {
                patch.setNameTw(row.getNameTw());
                changes.add(AuditFieldChange.builder().field("nameTw").label("繁体名称").before(before.getNameTw()).after(row.getNameTw()).build());
            }
            if (row.getNameEn() != null && !Objects.equals(before.getNameEn(), row.getNameEn())) {
                patch.setNameEn(row.getNameEn());
                changes.add(AuditFieldChange.builder().field("nameEn").label("英文名称").before(before.getNameEn()).after(row.getNameEn()).build());
            }
            if (row.getNameVi() != null && !Objects.equals(before.getNameVi(), row.getNameVi())) {
                patch.setNameVi(row.getNameVi());
                changes.add(AuditFieldChange.builder().field("nameVi").label("越南名称").before(before.getNameVi()).after(row.getNameVi()).build());
            }
            if (row.getNameJa() != null && !Objects.equals(before.getNameJa(), row.getNameJa())) {
                patch.setNameJa(row.getNameJa());
                changes.add(AuditFieldChange.builder().field("nameJa").label("日本名称").before(before.getNameJa()).after(row.getNameJa()).build());
            }
            if (changes.isEmpty()) {
                continue;
            }
            patch.setVersion(before.getVersion());
            LambdaUpdateWrapper<CustomerArchiveEntity> wrapper = Wrappers.lambdaUpdate(CustomerArchiveEntity.class)
                    .eq(CustomerArchiveEntity::getId, before.getId());
            if (!super.update(patch, wrapper)) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT,
                        "第 " + row.getRowNumber() + " 行客户已变更，请重新上传导入", "多语言导入保存", String.valueOf(before.getId()));
            }
            publishAuditEventAfterCommit(before.getId(), DataChangeLogActionEnum.UPDATE, "导入客户多语言译名", changes);
        }
        log.info("{} - 整批多语言导入提交完成, count: {}", BIZ_NAME, prepared.size());
    }

    /**
     * 校验客户档案私有目录（{@code private/customer/archive/}）文件访问权限；非本目录键直接放行。
     *
     * <p>执行流程：步骤一 -> 空白入参直接返回 ->
     * 步骤二 -> 按逗号拆分并规范化对象键，拦截指向客户私有目录的路径穿越 ->
     * 步骤三 -> 命中客户私有目录时复核会话，查文件记录并反查客户图片归属 ->
     * 步骤四 -> 未绑定临时文件仅限上传人本人；已绑定文件核验 customer:archive:query 及对应图片字段查看权。</p>
     *
     * @param fileKeys 单个文件对象键或逗号分隔的多个对象键
     */
    @Override
    public void checkFileAccess(String fileKeys) {
        if (StringUtils.isBlank(fileKeys)) {
            return;
        }
        List<String> rawKeys = StrUtil.split(fileKeys, StringConst.SEPARATOR);
        boolean sessionVerified = false;
        for (String rawKey : rawKeys) {
            if (StringUtils.isBlank(rawKey)) {
                continue;
            }
            String normalizedKey = normalizeFileKey(rawKey);
            if (normalizedKey.contains("..") && normalizedKey.contains(CUSTOMER_ARCHIVE_PATH_SEGMENT)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "无权访问该客户档案文件", "私有文件鉴权", normalizedKey);
            }
            if (!FileFolderTypeEnum.isCustomerArchiveKey(normalizedKey)) {
                continue;
            }
            if (!sessionVerified) {
                RequestUtil.verifyCurrentSession();
                sessionVerified = true;
            }
            checkSingleCustomerFileKey(normalizedKey);
        }
    }

    /**
     * B02 跨模块只读协同：按编码与名称无锁预查有效客户主键 ID，供加工厂端先确定目标客户并统一“先客后厂”锁序。
     *
     * <p>执行流程：步骤一 -> 规范化编码与名称，任一为空返回 null ->
     * 步骤二 -> 调用 selectActiveIdByCodeAndName 返回有效客户主键 ID。</p>
     *
     * @param code 加工厂编码
     * @param name 加工厂名称
     * @return 匹配的有效客户主键 ID；未命中返回 {@code null}
     */
    @Override
    public Long findActiveIdByCodeAndName(String code, String name) {
        String normalizedCode = StringUtils.trimToNull(code);
        String normalizedName = StringUtils.trimToNull(name);
        if (normalizedCode == null || normalizedName == null) {
            return null;
        }
        return super.baseMapper.selectActiveIdByCodeAndName(normalizedCode, normalizedName);
    }

    /**
     * B02 跨模块防漂移当前读协同：按编码与名称执行非阻塞当前读（{@code FOR SHARE NOWAIT}），
     * 供加工厂端锁厂后复核并发新建客户漂移，遇锁冲突转为并发冲突异常避免死锁。
     *
     * <p>执行流程：步骤一 -> 规范化编码与名称，任一为空返回 null ->
     * 步骤二 -> 调用 selectActiveIdByCodeAndNameForShareNowait，捕获锁争用异常转为 AUTHORIZATION_CONFLICT。</p>
     *
     * @param code 加工厂编码
     * @param name 加工厂名称
     * @return 匹配的有效客户主键 ID；未命中返回 {@code null}
     */
    @Override
    public Long findActiveIdByCodeAndNameCurrentRead(String code, String name) {
        String normalizedCode = StringUtils.trimToNull(code);
        String normalizedName = StringUtils.trimToNull(name);
        if (normalizedCode == null || normalizedName == null) {
            return null;
        }
        try {
            return super.baseMapper.selectActiveIdByCodeAndNameForShareNowait(normalizedCode, normalizedName);
        } catch (PessimisticLockingFailureException ex) {
            log.warn("{} - B02防漂移当前读发生锁冲突, code: {}", BIZ_NAME, normalizedCode, ex);
            throw new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "客户数据已发生并发变更，请刷新重试");
        }
    }

    /**
     * B02 跨模块协同：加工厂生成、同步或复用并绑定客户档案（在调用方同一本地事务内执行，绑定事实源归属 {@code partner_factory}）。
     *
     * <p>执行流程：步骤一 -> 校验参数非空并规范化编码与名称 ->
     * 步骤二 -> 若 oldCustomerId 非空（已有绑定）：锁定原客户核验未审/开放应用来源限制/未归属他厂/修改码名时核验客户编辑及相应字段权限，
     * 查重后更新编码名称（不动 historicalName），严禁静默换绑 ->
     * 步骤三 -> 若 oldCustomerId 为空（首次绑定）：按同码同名锁查客户，命中且未审/开放应用来源限制/未被他厂绑定则推进客户版本号并复用；
     * 未命中则校验编码与名称唯一后新建客户（autoCode=0, historicalName=name） ->
     * 步骤四 -> 均在提交后发布客户侧审计事件并返回客户主键 ID。</p>
     *
     * @param factoryId     当前加工厂主键 ID
     * @param code          加工厂最新编码
     * @param name          加工厂最新名称
     * @param oldCustomerId 加工厂当前已绑定的原客户主键 ID；首次绑定传 {@code null}
     * @return 绑定或新建后的客户档案主键 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long bindOrGenerateForFactory(Long factoryId, String code, String name, Long oldCustomerId) {
        String normalizedCode = StringUtils.trimToNull(code);
        String normalizedName = StringUtils.trimToNull(name);
        if (factoryId == null || factoryId <= 0 || normalizedCode == null || normalizedName == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "加工厂绑定客户参数不合法", "B02生成同步客户", String.valueOf(factoryId));
        }

        // 分支 1：已有绑定——优先锁定并同步原客户，严禁因新码名恰好命中另一客户而静默换绑
        if (oldCustomerId != null) {
            CustomerArchiveEntity locked = super.baseMapper.selectForUpdate(oldCustomerId);
            if (locked == null) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "加工厂原关联客户不存在", "B02同步原客户", String.valueOf(oldCustomerId));
            }
            assertEditableState(locked, "B02同步原客户");
            Long boundFactoryId = super.baseMapper.selectActiveFactoryIdByCustomerIdForShare(oldCustomerId);
            if (boundFactoryId != null && !Objects.equals(boundFactoryId, factoryId)) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "原关联客户归属关系异常，请刷新后重试",
                        "B02同步原客户", String.valueOf(oldCustomerId));
            }
            boolean codeChanged = !Objects.equals(locked.getCode(), normalizedCode);
            boolean nameChanged = !Objects.equals(locked.getName(), normalizedName);
            if (!codeChanged && !nameChanged) {
                return locked.getId();
            }
            // 更改加工厂名称也会同步已有客户，不能用工厂修改权代替客户修改权。
            requireOperationPermission(CustomerStatusEnum.PERM_UPDATE, "修改关联客户编码或名称需要客户档案编辑权限");
            // 仅对实际变化的字段鉴权，未变的客户名称或编码可以保留。
            if (codeChanged) {
                fieldAccess.requireEdit(CustomerStatusEnum.RESOURCE_CUSTOMER, "code");
            }
            if (nameChanged) {
                fieldAccess.requireEdit(CustomerStatusEnum.RESOURCE_CUSTOMER, "name");
            }
            assertUniqueCodeAndName(normalizedCode, normalizedName, oldCustomerId);

            CustomerArchiveEntity patch = new CustomerArchiveEntity();
            List<AuditFieldChange> changes = new ArrayList<>();
            if (codeChanged) {
                patch.setCode(normalizedCode);
                patch.setAutoCode(CustomerStatusEnum.FLAG_NO);
                changes.add(AuditFieldChange.builder().field("code").label("客户编码").before(locked.getCode()).after(normalizedCode).build());
            }
            if (nameChanged) {
                patch.setName(normalizedName);
                changes.add(AuditFieldChange.builder().field("name").label("客户名称").before(locked.getName()).after(normalizedName).build());
            }
            patch.setVersion(locked.getVersion());
            LambdaUpdateWrapper<CustomerArchiveEntity> wrapper = Wrappers.lambdaUpdate(CustomerArchiveEntity.class)
                    .eq(CustomerArchiveEntity::getId, locked.getId());
            try {
                if (!super.update(patch, wrapper)) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "关联客户已变更，请刷新后重试",
                            "B02同步原客户", String.valueOf(oldCustomerId));
                }
            } catch (DuplicateKeyException duplicateKeyException) {
                log.error("{} - B02同步客户触发唯一键冲突, customerId: {}", BIZ_NAME, oldCustomerId, duplicateKeyException);
                throw new BusinessException(UserErrorCode.ALREADY_EXIST, "加工厂新编码或名称与其他客户冲突");
            }
            publishAuditEventAfterCommit(locked.getId(), DataChangeLogActionEnum.UPDATE, "加工厂联动同步客户档案", changes);
            return locked.getId();
        }

        // 分支 2：无现有绑定——按本企业同编码且同名称执行 FOR UPDATE NOWAIT 锁查既有客户复用绑定，防持厂锁回头等客户锁形成死锁
        CustomerArchiveEntity matched;
        try {
            matched = super.baseMapper.selectByCodeAndNameForUpdate(normalizedCode, normalizedName);
        } catch (PessimisticLockingFailureException ex) {
            log.warn("{} - B02复用绑定锁定同码同名客户冲突, code: {}", BIZ_NAME, normalizedCode, ex);
            throw new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "客户数据已发生并发变更，请刷新重试");
        }
        if (matched != null) {
            assertEditableState(matched, "B02复用绑定客户");
            Long boundFactoryId = super.baseMapper.selectActiveFactoryIdByCustomerIdForShare(matched.getId());
            if (boundFactoryId != null && !Objects.equals(boundFactoryId, factoryId)) {
                throw businessError(UserErrorCode.ALREADY_EXIST, "同码同名客户已被其他加工厂绑定",
                        "B02复用绑定客户", String.valueOf(matched.getId()));
            }
            if (!Objects.equals(boundFactoryId, factoryId)) {
                // 推进客户版本号，确保客户侧并发编辑旧弹窗感知乐观锁冲突
                int affected = super.baseMapper.bumpVersion(matched.getId(), matched.getVersion(),
                        RequestUtil.getRequestUserId(), DateUtil.now());
                if (affected != 1) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "客户绑定状态已变更，请刷新后重试",
                            "B02复用绑定客户", String.valueOf(matched.getId()));
                }
                List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                        .field("factoryId")
                        .label("关联加工厂")
                        .before(boundFactoryId == null ? null : String.valueOf(boundFactoryId))
                        .after(String.valueOf(factoryId))
                        .build());
                publishAuditEventAfterCommit(matched.getId(), DataChangeLogActionEnum.UPDATE, "加工厂绑定既有客户档案", changes);
            }
            return matched.getId();
        }

        // 分支 3：无现有绑定且未命中同码同名——查重后新建客户（绑定事实源由加工厂表落库）
        assertUniqueCodeAndName(normalizedCode, normalizedName, null);
        CustomerArchiveEntity created = new CustomerArchiveEntity();
        created.setCode(normalizedCode);
        created.setAutoCode(CustomerStatusEnum.FLAG_NO);
        created.setName(normalizedName);
        created.setHistoricalName(normalizedName);
        created.setSortOrder(defaultSortBase() + 1);
        created.setIsParentCompany(CustomerStatusEnum.FLAG_NO);
        created.setDelayDays(0);
        created.setIsSingleCode(CustomerStatusEnum.FLAG_NO);
        created.setIsSubGenMps(CustomerStatusEnum.FLAG_NO);
        created.setIsFactoryAudit(CustomerStatusEnum.FLAG_NO);
        created.setIsUseRfid(CustomerStatusEnum.FLAG_NO);
        created.setIsSelfFactory(CustomerStatusEnum.FLAG_NO);
        created.setWorkshopOffline(CustomerStatusEnum.FLAG_NO);
        created.setFactoryCertificationRequire(List.of());
        created.setStatus(CustomerStatusEnum.ENABLED.getValue());
        created.setCheckState(CustomerAuditStateEnum.UNCHECKED.getValue());
        created.setFinanceState(CustomerAuditStateEnum.UNCHECKED.getValue());
        created.setVersion(0);
        created.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        try {
            super.save(created);
            pageFields.save("customer", created.getId(), null, true);
        } catch (DuplicateKeyException duplicateKeyException) {
            log.error("{} - B02新建客户触发唯一键冲突, factoryId: {}", BIZ_NAME, factoryId, duplicateKeyException);
            throw new BusinessException(UserErrorCode.ALREADY_EXIST, "目标客户编码或名称已存在");
        }
        List<AuditFieldChange> changes = List.of(
                AuditFieldChange.builder().field("code").label("客户编码").after(normalizedCode).build(),
                AuditFieldChange.builder().field("name").label("客户名称").after(normalizedName).build()
        );
        publishAuditEventAfterCommit(created.getId(), DataChangeLogActionEnum.INSERT, "加工厂生成客户档案", changes);
        return created.getId();
    }

    /**
     * B02 跨模块协同：加工厂取消绑定客户档案（校验客户未审及开放应用来源限制、推进客户版本号并留存审计，保留客户不删除）。
     *
     * <p>执行流程：步骤一 -> 校验参数非空并锁定原客户行 ->
     * 步骤二 -> 核验未审、开放应用来源限制且未异常归属他厂 ->
     * 步骤三 -> 推进客户乐观锁版本号并投递提交后客户审计事件。</p>
     *
     * @param factoryId  当前加工厂主键 ID
     * @param customerId 原绑定客户档案主键 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unbindFromFactory(Long factoryId, Long customerId) {
        if (factoryId == null || factoryId <= 0 || customerId == null || customerId <= 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "取消绑定客户参数不合法", "B02解绑客户", String.valueOf(customerId));
        }
        CustomerArchiveEntity locked = super.baseMapper.selectForUpdate(customerId);
        if (locked == null) {
            throw businessError(UserErrorCode.DATA_NOT_EXIST, "原关联客户不存在", "B02解绑客户", String.valueOf(customerId));
        }
        assertEditableState(locked, "B02解绑客户");
        Long boundFactoryId = super.baseMapper.selectActiveFactoryIdByCustomerIdForShare(customerId);
        if (boundFactoryId != null && !Objects.equals(boundFactoryId, factoryId)) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "客户与当前加工厂绑定关系不一致，无法解绑",
                    "B02解绑客户", String.valueOf(customerId));
        }
        int affected = super.baseMapper.bumpVersion(locked.getId(), locked.getVersion(),
                RequestUtil.getRequestUserId(), DateUtil.now());
        if (affected != 1) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "关联客户已变更，请刷新后重试", "B02解绑客户", String.valueOf(customerId));
        }
        List<AuditFieldChange> changes = List.of(AuditFieldChange.builder()
                .field("factoryId")
                .label("关联加工厂")
                .before(String.valueOf(factoryId))
                .after(null)
                .build());
        publishAuditEventAfterCommit(locked.getId(), DataChangeLogActionEnum.UPDATE, "加工厂取消绑定客户档案", changes);
    }

    /**
     * 跨模块只读协同：按主键集合批量查询有效客户最小基础列映射。
     *
     * <p>执行流程：步骤一 -> 集合为空直接返回空映射 ->
     * 步骤二 -> 去重投影核心只读字段执行单次 IN 查询并组装主键映射返回。</p>
     *
     * @param ids 客户主键集合
     * @return 客户主键到基础实体的映射
     */
    @Override
    public Map<Long, CustomerArchiveEntity> queryBasicMapByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyMap();
        }
        Set<Long> uniqueIds = ids.stream().filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
        if (uniqueIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<CustomerArchiveEntity> rows = super.lambdaQuery()
                .select(CustomerArchiveEntity::getId,
                        CustomerArchiveEntity::getCode,
                        CustomerArchiveEntity::getName,
                        CustomerArchiveEntity::getShortName,
                        CustomerArchiveEntity::getStatus,
                        CustomerArchiveEntity::getCheckState,
                        CustomerArchiveEntity::getSourceTenantId,
                        CustomerArchiveEntity::getSourceId,
                        CustomerArchiveEntity::getVersion)
                .in(CustomerArchiveEntity::getId, uniqueIds)
                .list();
        Map<Long, CustomerArchiveEntity> map = new LinkedHashMap<>(rows.size());
        for (CustomerArchiveEntity row : rows) {
            map.put(row.getId(), row);
        }
        return map;
    }

    /**
     * 跨模块并发协同：按主键升序批量锁定有效客户档案记录。
     *
     * <p>执行流程：步骤一 -> 集合为空返回空列表 ->
     * 步骤二 -> 去重并按主键升序排列后调用 selectByIdsForUpdate 返回锁定实体列表。</p>
     *
     * @param ids 待锁定的客户主键集合
     * @return 按主键升序锁定的有效客户实体列表
     */
    @Override
    public List<CustomerArchiveEntity> lockByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<Long> sortedIds = ids.stream()
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();
        if (sortedIds.isEmpty()) {
            return List.of();
        }
        return super.baseMapper.selectByIdsForUpdate(sortedIds);
    }

    /**
     * 批量补齐展示视图中的总公司、业务员、部门、品牌、加工厂、图片预览及两级审计人姓名。
     *
     * <p>执行流程：步骤一 -> 逐项检查字段查看权收集待反查外键集合 ->
     * 步骤二 -> 批量反查总公司、可见业务员、部门、有序品牌、加工厂及图片元数据 ->
     * 步骤三 -> 按字段权与来源范围逐条回填展示字段 ->
     * 步骤四 -> 填充创建/更新/业务审核/财务审核人姓名并按规则清理审计人 ID。</p>
     *
     * @param records 待补齐的客户档案视图列表
     * @param detail  是否为单条详情视图
     */
    private void enrichVos(List<CustomerArchiveVO> records, boolean detail) {
        enrichWarehouses(records);
        links.fill(records, detail);
        fillBasicReferences(records);
        boolean canViewParent = fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "parentCompanyId");
        boolean canViewCode = fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "code");
        boolean canViewName = fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "name");
        boolean canViewSalesmanName = fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "salesmanUserId")
                && hasOperationPermission(CustomerStatusEnum.PERM_SYSTEM_USER_QUERY)
                && fieldAccess.canView(CustomerStatusEnum.RESOURCE_SYSTEM_USER, FIELD_SYSTEM_USER_REAL_NAME);
        boolean canViewSalesmanDept = fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "salesmanDepartmentId");
        boolean canViewTeamDept = fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "teamDepartmentId");
        boolean canAccessBrands = fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "brandIds")
                && hasOperationPermission(CustomerStatusEnum.PERM_PRODUCT_BRAND_QUERY);
        boolean canViewBrandName = canAccessBrands
                && fieldAccess.canView(CustomerStatusEnum.RESOURCE_PRODUCT_BRAND, FIELD_PRODUCT_BRAND_NAME);
        boolean canViewFactory = fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "factoryId")
                && hasOperationPermission(CustomerStatusEnum.PERM_PARTNER_FACTORY_QUERY);
        boolean canViewFactoryCode = canViewFactory
                && fieldAccess.canView(CustomerStatusEnum.RESOURCE_PARTNER_FACTORY, FIELD_FACTORY_CODE);
        boolean canViewFactoryName = canViewFactory
                && fieldAccess.canView(CustomerStatusEnum.RESOURCE_PARTNER_FACTORY, FIELD_FACTORY_NAME);
        boolean canViewImg1 = fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, CustomerStatusEnum.FIELD_IMAGE_FILE_ID_1);
        boolean canViewImg2 = fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, CustomerStatusEnum.FIELD_IMAGE_FILE_ID_2);

        List<Long> customerIds = new ArrayList<>(records.size());
        Set<Long> parentIds = new LinkedHashSet<>();
        Set<Long> salesmanIds = new LinkedHashSet<>();
        Set<Long> departmentIds = new LinkedHashSet<>();
        Set<Long> factoryIds = new LinkedHashSet<>();
        Set<Long> fileIds = new LinkedHashSet<>();
        for (CustomerArchiveVO vo : records) {
            customerIds.add(vo.getId());
            if (canViewParent && vo.getParentCompanyId() != null) {
                parentIds.add(vo.getParentCompanyId());
            }
            if (canViewSalesmanName && vo.getSalesmanUserId() != null) {
                salesmanIds.add(vo.getSalesmanUserId());
            }
            if (canViewSalesmanDept && vo.getSalesmanDepartmentId() != null) {
                departmentIds.add(vo.getSalesmanDepartmentId());
            }
            if (canViewTeamDept && vo.getTeamDepartmentId() != null) {
                departmentIds.add(vo.getTeamDepartmentId());
            }
            if ((canViewFactoryCode || canViewFactoryName) && vo.getFactoryId() != null) {
                factoryIds.add(vo.getFactoryId());
            }
            if (canViewImg1 && vo.getImageFileId1() != null) {
                fileIds.add(vo.getImageFileId1());
            }
            if (canViewImg2 && vo.getImageFileId2() != null) {
                fileIds.add(vo.getImageFileId2());
            }
        }

        // 批量反查各类关联档案（严格遵循来源操作权、数据范围与字段查看权）
        Map<Long, CustomerArchiveEntity> parentMap = parentIds.isEmpty() ? Collections.emptyMap() : queryBasicMapByIds(parentIds);
        Map<Long, String> salesmanNameMap = salesmanIds.isEmpty() ? Collections.emptyMap() : userService.visibleNames(salesmanIds);
        Map<Long, String> deptNameMap = departmentIds.isEmpty() ? Collections.emptyMap() : departmentService.getDepartmentNameMap(departmentIds);
        Map<Long, List<Long>> rawBrandIdsMap = canAccessBrands ? queryBrandIdMapByCustomerIds(customerIds) : Collections.emptyMap();
        Map<Long, ProductBrandEntity> visibleBrandMap = canAccessBrands ? queryVisibleBrandsInScope(rawBrandIdsMap) : Collections.emptyMap();
        Map<Long, String> visibleBrandNameMap = canViewBrandName ? toBrandNameMap(visibleBrandMap) : Collections.emptyMap();
        Map<Long, PartnerArchiveEntity> factoryMap = factoryIds.isEmpty() ? Collections.emptyMap() : queryFactoryBasicMap(factoryIds);
        Map<Long, FileVO> fileVoMap = fileIds.isEmpty() ? Collections.emptyMap() : queryFileVoMapByIds(fileIds);

        for (CustomerArchiveVO vo : records) {
            if (canViewParent && vo.getParentCompanyId() != null) {
                CustomerArchiveEntity parent = parentMap.get(vo.getParentCompanyId());
                if (parent != null) {
                    vo.setParentCompanyCode(canViewCode ? parent.getCode() : null);
                    vo.setParentCompanyName(canViewName ? parent.getName() : null);
                }
            }
            if (canViewSalesmanName && vo.getSalesmanUserId() != null) {
                vo.setSalesmanName(salesmanNameMap.get(vo.getSalesmanUserId()));
            }
            if (canViewSalesmanDept && vo.getSalesmanDepartmentId() != null) {
                vo.setSalesmanDepartmentName(deptNameMap.get(vo.getSalesmanDepartmentId()));
            }
            if (canViewTeamDept && vo.getTeamDepartmentId() != null) {
                vo.setTeamDepartmentName(deptNameMap.get(vo.getTeamDepartmentId()));
            }
            if (canAccessBrands) {
                // 仅返回落入当前用户 PRODUCT_BRAND 范围内的有序品牌 ID（含可见已停用历史品牌），越界品牌绝不返回 ID 与名称
                List<Long> visibleIds = rawBrandIdsMap.getOrDefault(vo.getId(), List.of()).stream()
                        .filter(visibleBrandMap::containsKey)
                        .toList();
                List<Long> disabledIds = visibleIds.stream()
                        .filter(brandId -> Boolean.TRUE.equals(visibleBrandMap.get(brandId).getDisabledFlag()))
                        .toList();
                vo.setBrandIds(visibleIds);
                vo.setBrandNames(canViewBrandName ? resolveOrderedNames(visibleIds, visibleBrandNameMap) : List.of());
                vo.setDisabledBrandIds(disabledIds);
            } else {
                vo.setBrandIds(null);
                vo.setBrandNames(null);
                vo.setDisabledBrandIds(null);
            }
            if ((canViewFactoryCode || canViewFactoryName) && vo.getFactoryId() != null) {
                PartnerArchiveEntity factory = factoryMap.get(vo.getFactoryId());
                if (factory != null) {
                    vo.setFactoryCode(canViewFactoryCode ? factory.getCode() : null);
                    vo.setFactoryName(canViewFactoryName ? factory.getName() : null);
                }
            }
            if (canViewImg1 && vo.getImageFileId1() != null) {
                vo.setImageFile1(fileVoMap.get(vo.getImageFileId1()));
            }
            if (canViewImg2 && vo.getImageFileId2() != null) {
                vo.setImageFile2(fileVoMap.get(vo.getImageFileId2()));
            }
        }

        // 填充创建人、更新人姓名并按普通/管理员规则清理 ID
        userService.fillAuditNames(records, CustomerStatusEnum.RESOURCE_CUSTOMER, detail);
        // 填充业务审核人、财务审核人姓名并按同一规则清理审计人 ID
        fillApprovalAuditNames(records, detail);
    }

    /**
     * 批量填充业务审核人与财务审核人姓名，并按平台人员审计输出规则清理普通详情及列表中的审计人主键。
     *
     * <p>执行流程：步骤一 -> 校验 customer.checkBy 与 customer.financeBy 查看权 ->
     * 步骤二 -> 批量按 ID 查询审核人姓名（审计归属客户主档，不受独立员工范围限制） ->
     * 步骤三 -> 回填姓名（财审优先保留快照姓名，为空时补查用户姓名），非超级管理员或非详情置空审计人 ID。</p>
     *
     * @param records 待填充视图列表
     * @param detail  是否为详情视图
     */
    private void fillApprovalAuditNames(List<CustomerArchiveVO> records, boolean detail) {
        boolean canViewCheckBy = fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "checkBy");
        boolean canViewFinanceBy = fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "financeBy");
        Set<Long> auditUserIds = new LinkedHashSet<>();
        for (CustomerArchiveVO vo : records) {
            if (canViewCheckBy && vo.getCheckBy() != null && vo.getCheckBy() > 0) {
                auditUserIds.add(vo.getCheckBy());
            }
            if (canViewFinanceBy && StringUtils.isBlank(vo.getFinanceName())
                    && vo.getFinanceBy() != null && vo.getFinanceBy() > 0) {
                auditUserIds.add(vo.getFinanceBy());
            }
        }
        Map<Long, String> userNames = new HashMap<>();
        if (!auditUserIds.isEmpty()) {
            List<UserEntity> users = userDao.selectList(Wrappers.lambdaQuery(UserEntity.class)
                    .select(UserEntity::getId, UserEntity::getRealName)
                    .in(UserEntity::getId, auditUserIds)
                    .eq(UserEntity::getDeleted, DeletedEnum.NOT_DELETED.getValue()));
            for (UserEntity user : users) {
                userNames.put(user.getId(), user.getRealName());
            }
        }
        RequestUser actor = RequestUtil.getRequestUser();
        boolean showIds = detail && actor != null && Boolean.TRUE.equals(actor.getAdministratorFlag());
        for (CustomerArchiveVO vo : records) {
            vo.setCheckByName(canViewCheckBy ? userNames.get(vo.getCheckBy()) : null);
            if (!showIds || !canViewCheckBy) {
                vo.setCheckBy(null);
            }
            if (!canViewFinanceBy) {
                vo.setFinanceName(null);
            } else if (StringUtils.isBlank(vo.getFinanceName()) && vo.getFinanceBy() != null) {
                vo.setFinanceName(userNames.get(vo.getFinanceBy()));
            }
            if (!showIds || !canViewFinanceBy) {
                vo.setFinanceBy(null);
            }
        }
    }

    /**
     * 校验单个客户私有文件对象键的归属、操作权及对应图片字段查看权。
     *
     * <p>执行流程：步骤一 -> 查文件记录核对归属 CUSTOMER_ARCHIVE 目录 ->
     * 步骤二 -> 反查有效客户图片归属 -> 无有效归属时检查历史绑定记录，纯临时文件仅限上传人本人 ->
     * 步骤三 -> 有有效归属时校验 customer:archive:query 及命中图片位字段查看权。</p>
     *
     * @param normalizedKey 已规范化的对象键
     */
    private void checkSingleCustomerFileKey(String normalizedKey) {
        FileVO fileVO = fileDao.getByFileKey(normalizedKey);
        if (fileVO == null || !FileFolderTypeEnum.CUSTOMER_ARCHIVE.equalsValue(fileVO.getFolderType())) {
            throw businessError(UserErrorCode.NO_PERMISSION, "无权访问该客户档案文件", "私有文件鉴权", normalizedKey);
        }
        Long fileId = fileVO.getId();
        List<CustomerArchiveEntity> owners = super.baseMapper.findFileOwners(fileId);
        if (owners == null || owners.isEmpty()) {
            if (super.baseMapper.hasAnyFileBinding(fileId)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "无权访问该客户档案文件", "私有文件鉴权", String.valueOf(fileId));
            }
            FileEntity fileEntity = fileDao.selectById(fileId);
            Long currentUserId = RequestUtil.getRequestUserId();
            if (fileEntity == null || currentUserId == null || !Objects.equals(fileEntity.getCreateBy(), currentUserId)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "临时上传文件仅限本人访问", "私有文件鉴权", String.valueOf(fileId));
            }
            return;
        }
        if (!hasOperationPermission(CustomerStatusEnum.PERM_QUERY)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少客户档案查询权限", "私有文件鉴权", String.valueOf(fileId));
        }
        boolean canViewImg1 = fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, CustomerStatusEnum.FIELD_IMAGE_FILE_ID_1);
        boolean canViewImg2 = fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, CustomerStatusEnum.FIELD_IMAGE_FILE_ID_2);
        for (CustomerArchiveEntity owner : owners) {
            if (Objects.equals(owner.getImageFileId1(), fileId) && canViewImg1) {
                return;
            }
            if (Objects.equals(owner.getImageFileId2(), fileId) && canViewImg2) {
                return;
            }
        }
        throw businessError(UserErrorCode.NO_PERMISSION, "缺少对应客户图片字段查看权限", "私有文件鉴权", String.valueOf(fileId));
    }

    /**
     * 校验编辑合并后的图片 1 与图片 2 最终绑定状态（禁止两位绑定同一文件；支持同客户跨位移动/互换并双向鉴权）。
     *
     * <p>执行流程：步骤一 -> 若合并后两位指向同一非空文件 ID 直接拒绝 ->
     * 步骤二 -> 分别核验图片 1 与图片 2 相对原值的变化：若引用本客户另一图片位则校验来源位查看权、目标位修改权及文件有效；
     * 否则按全新临时文件规则校验归属与未曾绑定。</p>
     *
     * @param beforeImg1 原图片 1 文件 ID
     * @param beforeImg2 原图片 2 文件 ID
     * @param nextImg1   合并后图片 1 文件 ID
     * @param nextImg2   合并后图片 2 文件 ID
     */
    private void verifyImageBindings(Long beforeImg1, Long beforeImg2, Long nextImg1, Long nextImg2) {
        if (nextImg1 != null && Objects.equals(nextImg1, nextImg2)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "图片 1 与图片 2 不能绑定同一文件", "文件绑定校验", String.valueOf(nextImg1));
        }
        verifySingleTargetImageSlot(nextImg1, beforeImg1, beforeImg2,
                CustomerStatusEnum.FIELD_IMAGE_FILE_ID_2, CustomerStatusEnum.FIELD_IMAGE_FILE_ID_1);
        verifySingleTargetImageSlot(nextImg2, beforeImg2, beforeImg1,
                CustomerStatusEnum.FIELD_IMAGE_FILE_ID_1, CustomerStatusEnum.FIELD_IMAGE_FILE_ID_2);
    }

    /**
     * 校验单个图片位的目标绑定值（未变放行、本客户跨位移动校验来源查看权与目标修改权、全新文件校验临时归属）。
     *
     * <p>执行流程：步骤一 -> 目标为空或未变化直接返回 ->
     * 步骤二 -> 若目标等于本客户另一原图片位，校验来源位查看权与目标位修改权并锁定文件核对目录有效 ->
     * 步骤三 -> 否则执行全新临时文件归属校验。</p>
     *
     * @param nextFileId      目标图片位新文件 ID
     * @param beforeSelfId    目标图片位原文件 ID
     * @param beforeOtherId   本客户另一图片位原文件 ID
     * @param sourceFieldCode 跨位引用时的来源图片位字段标识
     * @param targetFieldCode 目标图片位字段标识
     */
    private void verifySingleTargetImageSlot(Long nextFileId,
                                             Long beforeSelfId,
                                             Long beforeOtherId,
                                             String sourceFieldCode,
                                             String targetFieldCode) {
        if (nextFileId == null || Objects.equals(nextFileId, beforeSelfId)) {
            return;
        }
        if (Objects.equals(nextFileId, beforeOtherId)) {
            if (!fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, sourceFieldCode)
                    || !fieldAccess.canEdit(CustomerStatusEnum.RESOURCE_CUSTOMER, targetFieldCode)) {
                throw businessError(UserErrorCode.NO_PERMISSION,
                        "缺少来源图片位查看权限或目标图片位修改权限，不允许跨位移动或互换图片",
                        "文件绑定校验", String.valueOf(nextFileId));
            }
            lockAndVerifyCustomerFileExists(nextFileId);
            return;
        }
        verifyNewTemporaryFileBinding(nextFileId);
    }

    /**
     * 校验待新绑定的临时图片文件属于客户私有目录、从未绑定任何客户记录且为当前登录用户上传。
     *
     * <p>执行流程：步骤一 -> 锁定文件行核对目录归属 CUSTOMER_ARCHIVE ->
     * 步骤二 -> 校验历史及当前从未绑定任何客户记录且上传人为当前用户本人。</p>
     *
     * @param fileId 文件主键 ID
     */
    private void verifyNewTemporaryFileBinding(Long fileId) {
        FileEntity file = lockAndVerifyCustomerFileExists(fileId);
        if (super.baseMapper.hasAnyFileBinding(fileId)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "该图片已绑定其他客户记录，不能重复使用", "文件绑定校验", String.valueOf(fileId));
        }
        Long currentUserId = RequestUtil.getRequestUserId();
        if (currentUserId == null || !Objects.equals(file.getCreateBy(), currentUserId)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "无权绑定他人上传的临时图片文件", "文件绑定校验", String.valueOf(fileId));
        }
    }

    /**
     * 锁定文件行并核验文件未删除且归属客户档案私有目录。
     *
     * <p>执行流程：步骤一 -> 调用 fileDao.selectByIdForUpdate 锁定记录 ->
     * 步骤二 -> 核验非空、未删除、目录类型为 CUSTOMER_ARCHIVE 且对象键合法。</p>
     *
     * @param fileId 文件主键 ID
     * @return 已核验有效的锁定文件实体
     */
    private FileEntity lockAndVerifyCustomerFileExists(Long fileId) {
        FileEntity file = fileDao.selectByIdForUpdate(fileId);
        if (file == null
                || DeletedEnum.DELETED.equalsValue(file.getDeleted())
                || !FileFolderTypeEnum.CUSTOMER_ARCHIVE.equalsValue(file.getFolderType())
                || !FileFolderTypeEnum.isCustomerArchiveKey(file.getFileKey())) {
            throw businessError(UserErrorCode.NO_PERMISSION, "目标文件不存在或不属于客户档案目录", "文件绑定校验", String.valueOf(fileId));
        }
        return file;
    }

    /**
     * 计算并锁定上下移同序号或撞号场景所需的最小连续行段，生成严格递增且零撞车的新序号映射。
     *
     * <p>执行流程：步骤一 -> 从 upperSort 起循环扩展闭区间 [minSort, upperBound] 直至容纳全部关联同号行且不与区间外撞号 ->
     * 步骤二 -> 按主键升序锁定该最小连续行段全部记录，逐行核对业务审核与开放应用来源限制 ->
     * 步骤三 -> 按当前默认序排列段内行并将 upper 与 lower 反转相对位置 ->
     * 步骤四 -> 从 minSort 起依次赋予连续整数序号并返回锁定行列表。</p>
     *
     * @param upper        交换前排在前面的客户行
     * @param lower        交换前排在后面的客户行
     * @param upperSort    upper 当前序号
     * @param lowerSort    lower 当前序号
     * @param nextSortById 输出参数：客户 ID 到目标新序号的映射
     * @return 已锁定并核验通过的最小连续行段实体列表
     */
    private List<CustomerArchiveEntity> resolveAndLockMinimalSortSegment(CustomerArchiveEntity upper,
                                                                         CustomerArchiveEntity lower,
                                                                         int upperSort,
                                                                         int lowerSort,
                                                                         Map<Long, Integer> nextSortById) {
        int minSort = Math.min(upperSort, lowerSort);
        int maxSort = Math.max(upperSort, lowerSort);
        // 迭代扩展最小连续行段，直至段内分配连续序号 [minSort, minSort + size - 1] 不会与任何段外行撞号
        List<CustomerArchiveEntity> segment = super.baseMapper.selectSortSegment(minSort, maxSort);
        while (true) {
            int requiredMax = Math.max(maxSort, minSort + segment.size() - 1);
            if (requiredMax <= maxSort) {
                break;
            }
            maxSort = requiredMax;
            List<CustomerArchiveEntity> expanded = super.baseMapper.selectSortSegment(minSort, maxSort);
            if (expanded.size() == segment.size()) {
                segment = expanded;
                break;
            }
            segment = expanded;
        }

        // 按主键升序锁定段内全部行，防止并发死锁
        List<Long> segmentIds = segment.stream()
                .map(CustomerArchiveEntity::getId)
                .distinct()
                .sorted()
                .toList();
        List<CustomerArchiveEntity> lockedSegment = super.baseMapper.selectByIdsForUpdate(segmentIds);
        if (lockedSegment.size() != segmentIds.size()) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "周边客户列表已变动，请刷新后重试", "调整排序", String.valueOf(upper.getId()));
        }

        // 重排还会涉及目标相邻行之外的客户，逐行按同一来源策略和审核规则检查。
        for (CustomerArchiveEntity row : lockedSegment) {
            // 防止开放应用借由移动本地客户间接改动外部档案。
            requireWriteOrigin(row, "调整排序");
            if (Objects.equals(row.getCheckState(), CustomerAuditStateEnum.CHECKED.getValue())) {
                throw businessError(UserErrorCode.PARAM_ERROR,
                        "相邻同序号范围内存在已审核客户，无法自动重排，请先撤审或手动调整序号",
                        "调整排序", String.valueOf(row.getId()));
            }
        }

        // 按默认展示序（sort_order ASC, create_time DESC, id DESC）排列段内行
        List<CustomerArchiveEntity> ordered = new ArrayList<>(lockedSegment);
        ordered.sort(Comparator
                .comparingInt((CustomerArchiveEntity e) -> e.getSortOrder() == null ? 0 : e.getSortOrder())
                .thenComparing(CustomerArchiveEntity::getCreateTime, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(CustomerArchiveEntity::getId, Comparator.reverseOrder()));

        int upperIdx = -1;
        int lowerIdx = -1;
        for (int i = 0; i < ordered.size(); i++) {
            Long id = ordered.get(i).getId();
            if (Objects.equals(id, upper.getId())) {
                upperIdx = i;
            } else if (Objects.equals(id, lower.getId())) {
                lowerIdx = i;
            }
        }
        if (upperIdx < 0 || lowerIdx < 0 || upperIdx >= lowerIdx) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "列表顺序已发生变化，请刷新后重试", "调整排序", String.valueOf(upper.getId()));
        }

        // 交换 upper 与 lower 在连续行段中的位置，其余行相对顺序完全保持
        Collections.swap(ordered, upperIdx, lowerIdx);
        int assignSort = minSort;
        for (CustomerArchiveEntity row : ordered) {
            nextSortById.put(row.getId(), assignSort++);
        }
        return ordered;
    }

    /**
     * 按当前筛选与分页条件重查本页并核验两目标确为相邻行且符合移动方向。
     *
     * <p>执行流程：步骤一 -> 经 PageUtil 校验查询并执行分页查询 ->
     * 步骤二 -> 定位 currentId 与 adjacentId 在本页中的下标 ->
     * 步骤三 -> 校验上移/下移边界及严格相邻关系，不符则拒绝。</p>
     *
     * @param safeQuery  已转义的安全查询条件
     * @param currentId  当前操作行 ID
     * @param adjacentId 目标相邻行 ID
     * @param moveUp     {@code true} 上移，{@code false} 下移
     */
    private void verifyPageAdjacency(CustomerArchiveQueryDTO safeQuery, Long currentId, Long adjacentId, boolean moveUp) {
        Page<CustomerArchiveVO> page = PageUtil.convert2PageQuery(safeQuery);
        List<CustomerArchiveVO> pageRows = super.baseMapper.queryPage(page, safeQuery,
                dataScopeResolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY));
        int currentIdx = -1;
        int adjacentIdx = -1;
        for (int i = 0; i < pageRows.size(); i++) {
            Long rowId = pageRows.get(i).getId();
            if (Objects.equals(rowId, currentId)) {
                currentIdx = i;
            } else if (Objects.equals(rowId, adjacentId)) {
                adjacentIdx = i;
            }
        }
        if (currentIdx < 0 || adjacentIdx < 0) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "当前页数据已变化，请刷新列表后重试", "调整排序", String.valueOf(currentId));
        }
        if (moveUp && currentIdx == 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前页首行不允许继续上移", "调整排序", String.valueOf(currentId));
        }
        if (!moveUp && currentIdx == pageRows.size() - 1) {
            throw businessError(UserErrorCode.PARAM_ERROR, "当前页末行不允许继续下移", "调整排序", String.valueOf(currentId));
        }
        boolean adjacentValid = moveUp ? (currentIdx == adjacentIdx + 1) : (currentIdx + 1 == adjacentIdx);
        if (!adjacentValid) {
            throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "目标客户在当前页不再相邻，请刷新后重试", "调整排序", String.valueOf(currentId));
        }
    }

    /**
     * 新增单条导入客户记录及其有序品牌关系，并投递提交后审计事件。
     *
     * <p>执行流程：步骤一 -> 组装客户主档实体并持久化（捕获唯一键冲突回滚） ->
     * 步骤二 -> 若包含品牌则按序写入 customer_brand ->
     * 步骤三 -> 投递提交后 INSERT 审计事件。</p>
     *
     * @param row                  单行准备对象
     * @param finalCode            最终客户编码
     * @param autoCode             是否系统自动编码标记
     * @param latestSalesmanDeptId 锁内重算的业务部门 ID
     * @param sortOrder            分配的排序序号
     */
    private void insertImportedCustomer(CustomerPreparedBO row,
                                        String finalCode,
                                        int autoCode,
                                        Long latestSalesmanDeptId,
                                        int sortOrder) {
        CustomerArchiveEntity entity = new CustomerArchiveEntity();
        entity.setCode(finalCode);
        entity.setAutoCode(autoCode);
        entity.setName(row.getName());
        entity.setHistoricalName(row.getName());
        entity.setShortName(row.getShortName());
        entity.setSortOrder(sortOrder);
        entity.setIsParentCompany(CustomerStatusEnum.FLAG_NO);
        entity.setParentCompanyId(row.getParentCompanyId());
        entity.setDefaultCurrencyId(row.getDefaultCurrencyId());
        entity.setWarehouseId(row.getWarehouseId());
        entity.setVoucherSubjectId(row.getVoucherSubjectId());
        entity.setCountryId(row.getCountryId());
        entity.setDelayDays(row.getDelayDays() == null ? 0 : row.getDelayDays());
        entity.setSalesmanUserId(row.getSalesmanUserId());
        entity.setSalesmanDepartmentId(latestSalesmanDeptId);
        entity.setCreditLimit(row.getCreditLimit());
        entity.setCustomerGrade(row.getCustomerGrade());
        entity.setPayType(row.getPayType());
        entity.setContactName(row.getContactName());
        entity.setContactPhone(row.getContactPhone());
        entity.setEmail(row.getEmail());
        entity.setAddress(row.getAddress());
        entity.setEnglishAddress(row.getEnglishAddress());
        entity.setRemark(row.getRemark());
        entity.setTaxRate(row.getTaxRate());
        entity.setFabricWasteRate(row.getFabricWasteRate());
        entity.setAccessoryWasteRate(row.getAccessoryWasteRate());
        entity.setReceivableRate(row.getReceivableRate());
        entity.setReceivableDays(row.getReceivableDays());
        entity.setIsSubGenMps(row.getIsSubGenMps() == null ? CustomerStatusEnum.FLAG_NO : row.getIsSubGenMps());
        entity.setIsSingleCode(CustomerStatusEnum.FLAG_NO);
        entity.setIsFactoryAudit(CustomerStatusEnum.FLAG_NO);
        entity.setIsUseRfid(CustomerStatusEnum.FLAG_NO);
        entity.setIsSelfFactory(CustomerStatusEnum.FLAG_NO);
        entity.setWorkshopOffline(CustomerStatusEnum.FLAG_NO);
        entity.setFactoryCertificationRequire(List.of());
        entity.setMainCategories(links.categories(row.getMainCategories(), null, true));
        entity.setStatus(CustomerStatusEnum.ENABLED.getValue());
        entity.setCheckState(CustomerAuditStateEnum.UNCHECKED.getValue());
        entity.setFinanceState(CustomerAuditStateEnum.UNCHECKED.getValue());
        entity.setVersion(0);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());

        try {
            super.save(entity);
            pageFields.save("customer", entity.getId(), null, true);
        } catch (DuplicateKeyException duplicateKeyException) {
            log.error("{} - 普通导入新增触发唯一键冲突, rowNumber: {}", BIZ_NAME, row.getRowNumber(), duplicateKeyException);
            throw new BusinessException(UserErrorCode.ALREADY_EXIST, "第 " + row.getRowNumber() + " 行客户编码或名称已存在");
        }
        links.importRows(entity.getId(), row, true);
        if (row.getBrandIds() != null && !row.getBrandIds().isEmpty()) {
            insertCustomerBrands(entity.getId(), row.getBrandIds());
        }
        List<AuditFieldChange> changes = List.of(
                AuditFieldChange.builder().field("code").label("客户编码").after(finalCode).build(),
                AuditFieldChange.builder().field("name").label("客户名称").after(row.getName()).build()
        );
        publishAuditEventAfterCommit(entity.getId(), DataChangeLogActionEnum.INSERT, "导入新增客户档案", changes);
    }

    /**
     * 更新单条既有导入客户记录（仅以非空列覆盖，空白列保留原值）并同步品牌关联与审计事件。
     *
     * <p>执行流程：步骤一 -> 收集本行非空且相对原值发生变化的列 ->
     * 步骤二 -> 若名称变化则查重拒绝冲突与跨行互换 ->
     * 步骤三 -> 带版本更新主表或推进版本号并同步品牌关联，提交后发布审计事件。</p>
     *
     * @param before               已锁定的最新原客户实体
     * @param row                  单行准备对象
     * @param latestSalesmanDeptId 锁内重算的业务部门 ID
     */
    private void updateImportedCustomer(CustomerArchiveEntity before,
                                        CustomerPreparedBO row,
                                        Long latestSalesmanDeptId) {
        CustomerArchiveEntity patch = new CustomerArchiveEntity();
        List<AuditFieldChange> changes = new ArrayList<>();
        if (row.getName() != null && !Objects.equals(before.getName(), row.getName())) {
            assertUniqueCodeAndName(before.getCode(), row.getName(), before.getId());
            patch.setName(row.getName());
            changes.add(AuditFieldChange.builder().field("name").label("客户名称").before(before.getName()).after(row.getName()).build());
        }
        if (row.getShortName() != null && !Objects.equals(before.getShortName(), row.getShortName())) {
            patch.setShortName(row.getShortName());
            changes.add(AuditFieldChange.builder().field("shortName").label("客户简称").before(before.getShortName()).after(row.getShortName()).build());
        }
        if (row.getSalesmanUserId() != null && !Objects.equals(before.getSalesmanUserId(), row.getSalesmanUserId())) {
            patch.setSalesmanUserId(row.getSalesmanUserId());
            patch.setSalesmanDepartmentId(latestSalesmanDeptId);
            changes.add(AuditFieldChange.builder().field("salesmanUserId").label("业务员").build());
        }
        if (row.getContactName() != null && !Objects.equals(before.getContactName(), row.getContactName())) {
            patch.setContactName(row.getContactName());
            changes.add(AuditFieldChange.builder().field("contactName").label("联系人").build());
        }
        if (row.getDelayDays() != null && !Objects.equals(before.getDelayDays(), row.getDelayDays())) {
            patch.setDelayDays(row.getDelayDays());
            changes.add(AuditFieldChange.builder().field("delayDays").label("交期延后（天）").build());
        }
        if (row.getContactPhone() != null && !Objects.equals(before.getContactPhone(), row.getContactPhone())) {
            patch.setContactPhone(row.getContactPhone());
            changes.add(AuditFieldChange.builder().field("contactPhone").label("联系电话").build());
        }
        if (row.getAddress() != null && !Objects.equals(before.getAddress(), row.getAddress())) {
            patch.setAddress(row.getAddress());
            changes.add(AuditFieldChange.builder().field("address").label("联系地址").build());
        }
        if (row.getCountryId() != null && !Objects.equals(before.getCountryId(), row.getCountryId())) {
            patch.setCountryId(row.getCountryId());
            changes.add(AuditFieldChange.builder().field("countryId").label("所属国家地区").build());
        }
        if (row.getDefaultCurrencyId() != null && !Objects.equals(before.getDefaultCurrencyId(), row.getDefaultCurrencyId())) {
            patch.setDefaultCurrencyId(row.getDefaultCurrencyId());
            changes.add(AuditFieldChange.builder().field("defaultCurrencyId").label("默认币种").build());
        }
        if (row.getWarehouseId() != null && !Objects.equals(before.getWarehouseId(), row.getWarehouseId())) {
            patch.setWarehouseId(row.getWarehouseId());
            changes.add(AuditFieldChange.builder().field("warehouseId").label("默认仓库").build());
        }
        if (row.getVoucherSubjectId() != null && !Objects.equals(before.getVoucherSubjectId(), row.getVoucherSubjectId())) {
            patch.setVoucherSubjectId(row.getVoucherSubjectId());
            changes.add(AuditFieldChange.builder().field("voucherSubjectId").label("凭证科目").build());
        }
        if (row.getParentCompanyId() != null && !Objects.equals(before.getParentCompanyId(), row.getParentCompanyId())) {
            patch.setParentCompanyId(row.getParentCompanyId());
            changes.add(AuditFieldChange.builder().field("parentCompanyId").label("总公司").build());
        }
        if (row.getCreditLimit() != null && !decimalEquals(before.getCreditLimit(), row.getCreditLimit())) {
            patch.setCreditLimit(row.getCreditLimit());
            changes.add(AuditFieldChange.builder().field("creditLimit").label("授信额度").build());
        }
        if (row.getCustomerGrade() != null && !Objects.equals(before.getCustomerGrade(), row.getCustomerGrade())) {
            patch.setCustomerGrade(row.getCustomerGrade());
            changes.add(AuditFieldChange.builder().field("customerGrade").label("客户等级").build());
        }
        if (row.getPayType() != null && !Objects.equals(before.getPayType(), row.getPayType())) {
            patch.setPayType(row.getPayType());
            changes.add(AuditFieldChange.builder().field("payType").label("付款方式").build());
        }
        if (row.getEmail() != null && !Objects.equals(before.getEmail(), row.getEmail())) {
            patch.setEmail(row.getEmail());
            changes.add(AuditFieldChange.builder().field("email").label("邮箱地址").build());
        }
        if (row.getEnglishAddress() != null && !Objects.equals(before.getEnglishAddress(), row.getEnglishAddress())) {
            patch.setEnglishAddress(row.getEnglishAddress());
            changes.add(AuditFieldChange.builder().field("englishAddress").label("英文联系地址").build());
        }
        if (row.getRemark() != null && !Objects.equals(before.getRemark(), row.getRemark())) {
            patch.setRemark(row.getRemark());
            changes.add(AuditFieldChange.builder().field("remark").label("备注").build());
        }
        if (row.getTaxRate() != null && !decimalEquals(before.getTaxRate(), row.getTaxRate())) {
            patch.setTaxRate(row.getTaxRate());
            changes.add(AuditFieldChange.builder().field("taxRate").label("税率").build());
        }
        if (row.getFabricWasteRate() != null && !decimalEquals(before.getFabricWasteRate(), row.getFabricWasteRate())) {
            patch.setFabricWasteRate(row.getFabricWasteRate());
            changes.add(AuditFieldChange.builder().field("fabricWasteRate").label("面料损耗率").build());
        }
        if (row.getAccessoryWasteRate() != null && !decimalEquals(before.getAccessoryWasteRate(), row.getAccessoryWasteRate())) {
            patch.setAccessoryWasteRate(row.getAccessoryWasteRate());
            changes.add(AuditFieldChange.builder().field("accessoryWasteRate").label("辅料损耗率").build());
        }
        if (row.getReceivableRate() != null && !decimalEquals(before.getReceivableRate(), row.getReceivableRate())) {
            patch.setReceivableRate(row.getReceivableRate());
            changes.add(AuditFieldChange.builder().field("receivableRate").label("预收比例").build());
        }
        if (row.getReceivableDays() != null && !Objects.equals(before.getReceivableDays(), row.getReceivableDays())) {
            patch.setReceivableDays(row.getReceivableDays());
            changes.add(AuditFieldChange.builder().field("receivableDays").label("预收天数").build());
        }
        if (row.getIsSubGenMps() != null && !Objects.equals(before.getIsSubGenMps(), row.getIsSubGenMps())) {
            patch.setIsSubGenMps(row.getIsSubGenMps());
            changes.add(AuditFieldChange.builder().field("isSubGenMps").label("按子款生成制单").build());
        }

        if (row.getMainCategories() != null && !Objects.equals(row.getMainCategories(), before.getMainCategories())) {
            patch.setMainCategories(links.categories(row.getMainCategories(), before.getMainCategories(), false));
            changes.add(AuditFieldChange.builder().field("mainCategories").label("主营分类").build());
        }
        boolean mainChanged = !changes.isEmpty();
        boolean addressesChanged = links.importRows(before.getId(), row, false);
        if (addressesChanged) {
            changes.add(AuditFieldChange.builder().field("addresses").label("收货地址明细").build());
        }
        boolean brandChanged = false;
        List<CustomerBrandEntity> lockedBrands = null;
        List<Long> targetBrandIds = null;
        if (row.getBrandIds() != null && !row.getBrandIds().isEmpty()) {
            lockedBrands = super.baseMapper.selectAllBrandsForUpdate(before.getId());
            List<Long> beforeBrandIds = extractActiveOrderedBrandIds(lockedBrands);
            Set<Long> visibleBeforeSet = queryVisibleBrandIdsInScope(beforeBrandIds);
            // 普通导入更新仅替换可见范围内的品牌，不可见历史品牌按原相对位置保序保留
            targetBrandIds = mergeBrandsPreservingInvisiblePositions(beforeBrandIds, visibleBeforeSet, row.getBrandIds());
            brandChanged = hasBrandChanges(lockedBrands, targetBrandIds);
            if (brandChanged) {
                changes.add(AuditFieldChange.builder().field("brandIds").label("品牌").build());
            }
        }
        if (!mainChanged && !brandChanged && !addressesChanged) {
            return;
        }
        if (mainChanged) {
            patch.setVersion(before.getVersion());
            LambdaUpdateWrapper<CustomerArchiveEntity> wrapper = Wrappers.lambdaUpdate(CustomerArchiveEntity.class)
                    .eq(CustomerArchiveEntity::getId, before.getId());
            if (row.getSalesmanUserId() != null && !Objects.equals(before.getSalesmanUserId(), row.getSalesmanUserId())
                    && latestSalesmanDeptId == null) {
                wrapper.set(CustomerArchiveEntity::getSalesmanDepartmentId, null);
            }
            try {
                if (!super.update(patch, wrapper)) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT,
                            "第 " + row.getRowNumber() + " 行客户已变更，导入已取消", "普通导入保存", String.valueOf(before.getId()));
                }
            } catch (DuplicateKeyException duplicateKeyException) {
                log.error("{} - 普通导入更新触发唯一键冲突, rowNumber: {}", BIZ_NAME, row.getRowNumber(), duplicateKeyException);
                throw new BusinessException(UserErrorCode.ALREADY_EXIST, "第 " + row.getRowNumber() + " 行客户名称与其他客户冲突");
            }
        } else {
            int affected = super.baseMapper.bumpVersion(before.getId(), before.getVersion(),
                    RequestUtil.getRequestUserId(), DateUtil.now());
            if (affected != 1) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT,
                        "第 " + row.getRowNumber() + " 行客户已变更，导入已取消", "普通导入保存", String.valueOf(before.getId()));
            }
        }
        if (brandChanged) {
            syncCustomerBrands(before.getId(), lockedBrands, targetBrandIds);
        }
        publishAuditEventAfterCommit(before.getId(), DataChangeLogActionEnum.UPDATE, "导入更新客户档案", changes);
    }

    /**
     * 按主键升序锁定目标客户与候选总公司行。
     *
     * <p>执行流程：步骤一 -> 收集去重排序主键 -> 步骤二 -> 调用 selectByIdsForUpdate 锁定并组装映射返回。</p>
     *
     * @param customerId        目标客户主键 ID
     * @param candidateParentId 候选总公司主键 ID，可为 {@code null}
     * @return 已锁定的客户实体映射
     */
    private Map<Long, CustomerArchiveEntity> lockTargetAndCandidateParent(Long customerId, Long candidateParentId) {
        if (candidateParentId == null || Objects.equals(customerId, candidateParentId)) {
            CustomerArchiveEntity locked = super.baseMapper.selectForUpdate(customerId);
            return locked == null ? Collections.emptyMap() : Map.of(locked.getId(), locked);
        }
        List<Long> sortedIds = customerId < candidateParentId
                ? List.of(customerId, candidateParentId)
                : List.of(candidateParentId, customerId);
        List<CustomerArchiveEntity> rows = super.baseMapper.selectByIdsForUpdate(sortedIds);
        Map<Long, CustomerArchiveEntity> map = new HashMap<>(rows.size());
        for (CustomerArchiveEntity row : rows) {
            map.put(row.getId(), row);
        }
        return map;
    }

    /**
     * 锁定并校验目标母公司行资格（有效、启用且标记为母公司）。
     *
     * <p>执行流程：步骤一 -> 校验不能自引用 -> 步骤二 -> 加行锁读取目标母公司 -> 步骤三 -> 校验资格。</p>
     *
     * @param parentCompanyId 目标母公司 ID
     * @param selfId          当前客户自身 ID（新建为 {@code null}）
     */
    private void lockAndValidateParentCompany(Long parentCompanyId, Long selfId) {
        if (selfId != null && Objects.equals(selfId, parentCompanyId)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "总公司不能选择客户自身", "校验母公司", String.valueOf(parentCompanyId));
        }
        CustomerArchiveEntity lockedParent = super.baseMapper.selectForUpdate(parentCompanyId);
        validateLockedParentCompany(lockedParent, parentCompanyId);
    }

    /**
     * 校验已锁定母公司行是否有效、启用且为母公司。
     *
     * <p>执行流程：步骤一 -> 检查存在性 -> 步骤二 -> 检查启用态与 isParentCompany = 1。</p>
     *
     * @param lockedParent    已锁定母公司实体
     * @param parentCompanyId 目标母公司主键 ID
     */
    private void validateLockedParentCompany(CustomerArchiveEntity lockedParent, Long parentCompanyId) {
        if (lockedParent == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所选总公司不存在", "校验母公司", String.valueOf(parentCompanyId));
        }
        if (!Objects.equals(lockedParent.getStatus(), CustomerStatusEnum.ENABLED.getValue())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所选总公司已停用，不可关联", "校验母公司", String.valueOf(parentCompanyId));
        }
        if (!Objects.equals(lockedParent.getIsParentCompany(), CustomerStatusEnum.FLAG_YES)) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所选总公司未标记为母公司，不可作为总公司", "校验母公司", String.valueOf(parentCompanyId));
        }
    }

    /**
     * 校验新选业务员具备来源查询权限、部门双字段查看权、位于 {@code USER} 数据范围且处于启用态。
     *
     * <p>执行流程：步骤一 -> 校验 system:user:query 操作权 ->
     * 步骤二 -> 校验 systemUser.departmentId 与 customer.salesmanDepartmentId 查看权 ->
     * 步骤三 -> 在 USER 数据范围内查有效且启用用户并返回。</p>
     *
     * @param userId 目标业务员主键 ID
     * @return 已核验有效的启用用户实体
     */
    private UserEntity requireSelectableSalesman(Long userId) {
        if (!hasOperationPermission(CustomerStatusEnum.PERM_SYSTEM_USER_QUERY)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少系统用户查询权限，无法选择业务员", "校验业务员", String.valueOf(userId));
        }
        if (!fieldAccess.canView(CustomerStatusEnum.RESOURCE_SYSTEM_USER, FIELD_SYSTEM_USER_DEPARTMENT_ID)
                || !fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "salesmanDepartmentId")) {
            throw businessError(UserErrorCode.NO_PERMISSION, "缺少业务部门字段查看权限，无法选择业务员", "校验业务员", String.valueOf(userId));
        }
        return queryEnabledSalesmanInScope(userId);
    }

    /**
     * 在当前用户的 {@code USER} 数据范围内查询指定用户并核验未删除且启用态。
     *
     * <p>执行流程：步骤一 -> 通过 dataScopeOperations 按 USER 范围查询目标用户 ->
     * 步骤二 -> 不存在/越界或已停用时抛出明确业务异常。</p>
     *
     * @param userId 目标用户主键 ID
     * @return 范围内有效启用用户实体
     */
    private UserEntity queryEnabledSalesmanInScope(Long userId) {
        LambdaQueryWrapper<UserEntity> wrapper = Wrappers.lambdaQuery(UserEntity.class)
                .select(UserEntity::getId, UserEntity::getDepartmentId, UserEntity::getDisabledFlag, UserEntity::getDeleted)
                .eq(UserEntity::getId, userId)
                .eq(UserEntity::getDeleted, DeletedEnum.NOT_DELETED.getValue());
        UserEntity user = userDao.selectOne(dataScopeOperations.query(
                wrapper, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId));
        if (user == null) {
            throw businessError(UserErrorCode.NO_PERMISSION, "所选业务员不存在或超出当前用户数据范围", "校验业务员", String.valueOf(userId));
        }
        if (Boolean.TRUE.equals(user.getDisabledFlag())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "所选业务员已停用，不可新选", "校验业务员", String.valueOf(userId));
        }
        return user;
    }

    /**
     * 按主键升序锁定新增关联的品牌行并核验在 {@code PRODUCT_BRAND} 范围内且启用态。
     *
     * <p>执行流程：步骤一 -> 解析 PRODUCT_BRAND 数据范围 ->
     * 步骤二 -> 按品牌主键升序调用 productBrandDao.lockTarget 逐行加锁并校验存在与启用态。</p>
     *
     * @param brandIds 待新增关联的品牌 ID 列表
     */
    private void lockAndValidateAddedBrands(List<Long> brandIds) {
        ResolvedDataScope brandScope = dataScopeResolver.resolve(DataScopeTypeEnum.PRODUCT_BRAND);
        List<Long> sortedIds = brandIds.stream().distinct().sorted().toList();
        for (Long brandId : sortedIds) {
            ProductBrandEntity locked = productBrandDao.lockTarget(brandId, brandScope);
            if (locked == null) {
                throw businessError(UserErrorCode.NO_PERMISSION, "所选品牌不存在或超出当前品牌数据范围", "校验品牌", String.valueOf(brandId));
            }
            if (Boolean.TRUE.equals(locked.getDisabledFlag())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "所选品牌已停用，不可新关联", "校验品牌", String.valueOf(brandId));
            }
        }
    }

    /**
     * 校验利润率下限不得大于上限。
     *
     * <p>执行流程：步骤一 -> 两者同时非空时比对大小，下限大于上限立即抛参数异常。</p>
     *
     * @param profitDown 利润率下限
     * @param profitUp   利润率上限
     */
    private void validateProfitBounds(BigDecimal profitDown, BigDecimal profitUp) {
        if (profitDown != null && profitUp != null && profitDown.compareTo(profitUp) > 0) {
            throw businessError(UserErrorCode.PARAM_ERROR, "利润率下限不能大于利润率上限", "校验利润率", profitDown + ">" + profitUp);
        }
    }

    /**
     * 校验客户编码与客户名称在企业未删除记录中各自全局唯一。
     *
     * <p>执行流程：步骤一 -> 查编码唯一性（排除自身 ID） -> 步骤二 -> 查名称唯一性（排除自身 ID）。</p>
     *
     * @param code      待检查编码
     * @param name      待检查名称
     * @param excludeId 需排除的客户主键 ID（新增为 {@code null}）
     */
    private void assertUniqueCodeAndName(String code, String name, Long excludeId) {
        if (code != null) {
            LambdaQueryWrapper<CustomerArchiveEntity> codeWrapper = Wrappers.lambdaQuery(CustomerArchiveEntity.class)
                    .eq(CustomerArchiveEntity::getCode, code);
            if (excludeId != null) {
                codeWrapper.ne(CustomerArchiveEntity::getId, excludeId);
            }
            if (super.count(codeWrapper) > 0) {
                throw businessError(UserErrorCode.ALREADY_EXIST, "客户编码已存在", "唯一性查重", code);
            }
        }
        if (name != null) {
            LambdaQueryWrapper<CustomerArchiveEntity> nameWrapper = Wrappers.lambdaQuery(CustomerArchiveEntity.class)
                    .eq(CustomerArchiveEntity::getName, name);
            if (excludeId != null) {
                nameWrapper.ne(CustomerArchiveEntity::getId, excludeId);
            }
            if (super.count(nameWrapper) > 0) {
                throw businessError(UserErrorCode.ALREADY_EXIST, "客户名称已存在", "唯一性查重", name);
            }
        }
    }

    /**
     * 断言目标客户处于允许编辑/调序/导入覆盖/B02 同步的状态。
     *
     * <p>执行流程：步骤一 -> 复核开放应用来源限制 -> 步骤二 -> 检查业务已审核则拒绝。</p>
     *
     * @param row    已锁定客户实体
     * @param action 当前操作中文描述
     */
    private void assertEditableState(CustomerArchiveEntity row, String action) {
        // 原档导入、直接编辑及跨档案联动都用锁定记录复核。
        requireWriteOrigin(row, action);
        if (Objects.equals(row.getCheckState(), CustomerAuditStateEnum.CHECKED.getValue())) {
            throw businessError(UserErrorCode.PARAM_ERROR, "客户已通过业务审核，已锁定不允许修改，请先撤销审核", action, String.valueOf(row.getId()));
        }
    }

    /**
     * 校验并按主键升序排序批量动作定位列表，拒绝批内重复主键。
     *
     * <p>执行流程：步骤一 -> 遍历检查主键重复 -> 步骤二 -> 按主键升序排序返回。</p>
     *
     * @param targets 原始定位列表
     * @param action  当前动作名称
     * @return 按主键升序排列的定位列表
     */
    private List<CustomerActionDTO.Target> sortAndValidateTargets(List<CustomerActionDTO.Target> targets, String action) {
        Set<Long> seenIds = new HashSet<>(targets.size());
        for (CustomerActionDTO.Target target : targets) {
            if (!seenIds.add(target.getId())) {
                throw businessError(UserErrorCode.PARAM_ERROR, "批量操作中存在重复的客户 ID", action, String.valueOf(target.getId()));
            }
        }
        return targets.stream()
                .sorted(Comparator.comparing(CustomerActionDTO.Target::getId))
                .toList();
    }

    /**
     * 按已排序目标列表批量锁定客户行并逐条校验来源写入范围、存在性与乐观锁版本号。
     *
     * <p>执行流程：步骤一 -> 批量 selectByIdsForUpdate 加行锁 ->
     * 步骤二 -> 按目标列表逐一核对存在性、版本及开放应用来源限制，任一行不满足则拒绝整批。</p>
     *
     * @param sortedTargets 已按主键升序排列的目标列表
     * @param action        当前动作名称
     * @return 按主键升序锁定并校验通过的实体列表
     */
    private List<CustomerArchiveEntity> lockTargetsInOrder(List<CustomerActionDTO.Target> sortedTargets, String action) {
        List<Long> ids = sortedTargets.stream().map(CustomerActionDTO.Target::getId).toList();
        Map<Long, CustomerArchiveEntity> lockedMap = super.baseMapper.selectByIdsForUpdate(ids).stream()
                .collect(Collectors.toMap(CustomerArchiveEntity::getId, Function.identity()));
        List<CustomerArchiveEntity> result = new ArrayList<>(sortedTargets.size());
        for (CustomerActionDTO.Target target : sortedTargets) {
            CustomerArchiveEntity locked = lockedMap.get(target.getId());
            if (locked == null) {
                throw businessError(UserErrorCode.DATA_NOT_EXIST, "目标客户不存在或已删除", action, String.valueOf(target.getId()));
            }
            if (!Objects.equals(locked.getVersion(), target.getVersion())) {
                throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "客户数据已变更，请刷新后重试", action, String.valueOf(target.getId()));
            }
            // 启停、两级审核和调序在写入任何一条记录前先完成整批核对。
            requireWriteOrigin(locked, action);
            result.add(locked);
        }
        return result;
    }

    /**
     * 生成单个全局唯一客户编码（前缀 CU），碰撞既有有效记录时重试。
     *
     * <p>执行流程：步骤一 -> 循环调用 BizNoUtil.generateOrderNo(CUSTOMER) ->
     * 步骤二 -> 检查未被有效客户占用即返回，超次抛异常。</p>
     *
     * @return 唯一客户编码
     */
    private String generateUniqueCustomerCode() {
        for (int attempt = 0; attempt < MAX_CODE_GENERATE_ATTEMPTS; attempt++) {
            String candidate = bizNoUtil.generateOrderNo(BizOrderTypeEnum.CUSTOMER);
            if (super.count(Wrappers.lambdaQuery(CustomerArchiveEntity.class).eq(CustomerArchiveEntity::getCode, candidate)) == 0) {
                return candidate;
            }
        }
        throw businessError(UserErrorCode.ALREADY_EXIST, "自动生成客户编码冲突，请重试", "自动发号", BizOrderTypeEnum.CUSTOMER.getPrefix());
    }

    /**
     * 批量生成指定数量的唯一客户编码（前缀 CU），供普通导入空编码新增行事务内使用。
     *
     * <p>执行流程：步骤一 -> 一次性调用 BizNoUtil.generateOrderNos(CUSTOMER, count) ->
     * 步骤二 -> 批量校验是否碰撞既有有效编码，若存在个别碰撞则按缺口补号。</p>
     *
     * @param count 需要的编码数量
     * @return 数量等于 count 的唯一编码有序列表
     */
    private List<String> generateBatchUniqueCustomerCodes(int count) {
        List<String> result = new ArrayList<>(count);
        Set<String> selected = new LinkedHashSet<>(count);
        int remaining = count;
        for (int attempt = 0; attempt < MAX_CODE_GENERATE_ATTEMPTS && remaining > 0; attempt++) {
            LinkedHashSet<String> generated = bizNoUtil.generateOrderNos(BizOrderTypeEnum.CUSTOMER, remaining);
            List<String> batch = new ArrayList<>(generated);
            Set<String> occupied = super.lambdaQuery()
                    .select(CustomerArchiveEntity::getCode)
                    .in(CustomerArchiveEntity::getCode, batch)
                    .list()
                    .stream()
                    .map(CustomerArchiveEntity::getCode)
                    .collect(Collectors.toSet());
            for (String code : batch) {
                if (!occupied.contains(code) && selected.add(code)) {
                    result.add(code);
                    remaining--;
                    if (remaining == 0) {
                        break;
                    }
                }
            }
        }
        if (result.size() != count) {
            throw businessError(UserErrorCode.ALREADY_EXIST, "批量生成客户编码冲突，请稍后重试", "批量发号", String.valueOf(count));
        }
        return result;
    }

    /**
     * 按选择顺序批量插入客户品牌关联行。
     *
     * <p>执行流程：步骤一 -> 遍历去重有序品牌列表，从 1 起赋 sortOrder 并逐条插入 customer_brand。</p>
     *
     * @param customerId 客户主键 ID
     * @param brandIds   有序品牌主键列表
     */
    private void insertCustomerBrands(Long customerId, List<Long> brandIds) {
        int sortOrder = 1;
        for (Long brandId : brandIds) {
            CustomerBrandEntity relation = new CustomerBrandEntity();
            relation.setCustomerId(customerId);
            relation.setBrandId(brandId);
            relation.setSortOrder(sortOrder++);
            relation.setVersion(0);
            relation.setDeleted(DeletedEnum.NOT_DELETED.getValue());
            customerBrandDao.insert(relation);
        }
    }

    /**
     * 同步客户品牌有序关联（支持历史软删原键恢复、顺序更新、新增及移除软删）。
     *
     * <p>执行流程：步骤一 -> 将已锁定的全部历史与有效关系按 brandId 建索引 ->
     * 步骤二 -> 软删不再保留的原有效关系行 ->
     * 步骤三 -> 按新顺序依次恢复已软删行、更新顺序变化的有效行或插入全新关联行。</p>
     *
     * @param customerId      客户主键 ID
     * @param lockedRelations 已锁定的全部历史与有效品牌关联行
     * @param targetBrandIds  目标有序品牌主键列表
     */
    private void syncCustomerBrands(Long customerId,
                                    List<CustomerBrandEntity> lockedRelations,
                                    List<Long> targetBrandIds) {
        Map<Long, CustomerBrandEntity> byBrandId = new HashMap<>(lockedRelations.size());
        for (CustomerBrandEntity rel : lockedRelations) {
            byBrandId.put(rel.getBrandId(), rel);
        }
        Set<Long> targetSet = new HashSet<>(targetBrandIds);
        // 逻辑删除被取消勾选的原有效品牌行
        for (CustomerBrandEntity rel : lockedRelations) {
            if (DeletedEnum.NOT_DELETED.equalsValue(rel.getDeleted()) && !targetSet.contains(rel.getBrandId())) {
                customerBrandDao.deleteById(rel.getId());
            }
        }
        Long operatorId = RequestUtil.getRequestUserId();
        LocalDateTime now = DateUtil.now();
        int sortOrder = 1;
        for (Long brandId : targetBrandIds) {
            int nextSort = sortOrder++;
            CustomerBrandEntity existing = byBrandId.get(brandId);
            if (existing == null) {
                CustomerBrandEntity created = new CustomerBrandEntity();
                created.setCustomerId(customerId);
                created.setBrandId(brandId);
                created.setSortOrder(nextSort);
                created.setVersion(0);
                created.setDeleted(DeletedEnum.NOT_DELETED.getValue());
                customerBrandDao.insert(created);
            } else if (DeletedEnum.DELETED.equalsValue(existing.getDeleted())) {
                // 恢复软删原键避免 uk_customer_brand 唯一键冲突
                int restored = super.baseMapper.restoreBrand(existing.getId(), nextSort, existing.getVersion(), operatorId, now);
                if (restored != 1) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "客户品牌关联已变更，请刷新后重试",
                            "同步客户品牌", String.valueOf(customerId));
                }
            } else if (!Objects.equals(existing.getSortOrder(), nextSort)) {
                CustomerBrandEntity patch = new CustomerBrandEntity();
                patch.setId(existing.getId());
                patch.setSortOrder(nextSort);
                patch.setVersion(existing.getVersion());
                if (customerBrandDao.updateById(patch) != 1) {
                    throw businessError(UserErrorCode.AUTHORIZATION_CONFLICT, "客户品牌关联已变更，请刷新后重试",
                            "同步客户品牌", String.valueOf(customerId));
                }
            }
        }
    }

    /**
     * 判断当前有效品牌有序列表是否与目标品牌列表存在差异。
     *
     * <p>执行流程：步骤一 -> 过滤有效关系并按 sortOrder 升序提取品牌 ID 列表 -> 步骤二 -> 比对有序列表是否相等。</p>
     *
     * @param lockedRelations 已锁定的全部关系行
     * @param targetBrandIds  目标有序品牌 ID 列表
     * @return 存在增删或顺序变化返回 {@code true}
     */
    private boolean hasBrandChanges(List<CustomerBrandEntity> lockedRelations, List<Long> targetBrandIds) {
        List<Long> currentIds = lockedRelations.stream()
                .filter(rel -> DeletedEnum.NOT_DELETED.equalsValue(rel.getDeleted()))
                .sorted(Comparator.comparing(CustomerBrandEntity::getSortOrder, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(CustomerBrandEntity::getId))
                .map(CustomerBrandEntity::getBrandId)
                .toList();
        return !currentIds.equals(targetBrandIds);
    }

    /**
     * 查询单个客户当前有效的有序品牌主键列表。
     *
     * <p>执行流程：步骤一 -> 按 sortOrder 升序、主键升序查询有效 customer_brand 记录并提取 brandId。</p>
     *
     * @param customerId 客户主键 ID
     * @return 有序品牌 ID 列表
     */
    private List<Long> queryBrandIdsByCustomerId(Long customerId) {
        return customerBrandDao.selectList(Wrappers.lambdaQuery(CustomerBrandEntity.class)
                        .select(CustomerBrandEntity::getBrandId)
                        .eq(CustomerBrandEntity::getCustomerId, customerId)
                        .orderByAsc(CustomerBrandEntity::getSortOrder, CustomerBrandEntity::getId))
                .stream()
                .map(CustomerBrandEntity::getBrandId)
                .toList();
    }

    /**
     * 批量查询多个客户的有序品牌主键列表映射。
     *
     * <p>执行流程：步骤一 -> 单次 IN 查询有效关联按顺序排列 -> 步骤二 -> 按 customerId 分组返回。</p>
     *
     * @param customerIds 客户主键列表
     * @return 客户主键到有序品牌主键列表的映射
     */
    private Map<Long, List<Long>> queryBrandIdMapByCustomerIds(List<Long> customerIds) {
        if (customerIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<CustomerBrandEntity> rows = customerBrandDao.selectList(Wrappers.lambdaQuery(CustomerBrandEntity.class)
                .select(CustomerBrandEntity::getCustomerId, CustomerBrandEntity::getBrandId)
                .in(CustomerBrandEntity::getCustomerId, customerIds)
                .orderByAsc(CustomerBrandEntity::getSortOrder, CustomerBrandEntity::getId));
        Map<Long, List<Long>> map = new HashMap<>();
        for (CustomerBrandEntity row : rows) {
            map.computeIfAbsent(row.getCustomerId(), ignored -> new ArrayList<>()).add(row.getBrandId());
        }
        return map;
    }

    /**
     * 从已锁定关系行中提取当前有效且按排序号排列的品牌主键列表。
     *
     * <p>执行流程：步骤一 -> 过滤未删除记录并按 sortOrder 升序、主键升序排列提取 brandId。</p>
     *
     * @param lockedRelations 已锁定的全部历史与有效品牌关系行
     * @return 当前有效的有序品牌主键列表
     */
    private List<Long> extractActiveOrderedBrandIds(List<CustomerBrandEntity> lockedRelations) {
        return lockedRelations.stream()
                .filter(rel -> DeletedEnum.NOT_DELETED.equalsValue(rel.getDeleted()))
                .sorted(Comparator.comparing(CustomerBrandEntity::getSortOrder, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(CustomerBrandEntity::getId))
                .map(CustomerBrandEntity::getBrandId)
                .toList();
    }

    /**
     * 合并用户提交的可见品牌有序序列与原历史品牌序列，确保不可见/越界历史品牌按原相对位置保序保留。
     *
     * <p>执行流程：步骤一 -> 顺序扫描原历史品牌列表，不可见项原位写入结果，原可见槽位依次填入用户新提交的可见品牌 ->
     * 步骤二 -> 将超出原可见槽位的新增可见品牌按提交顺序追加到末尾。</p>
     *
     * @param beforeBrandIds           数据库原完整有序品牌 ID 列表
     * @param visibleBeforeSet         原列表中落在当前操作者 {@code PRODUCT_BRAND} 范围内的可见品牌集合
     * @param submittedVisibleBrandIds 用户本次提交的新可见有序品牌列表
     * @return 保留不可见历史品牌相对位置后的最终目标有序品牌列表
     */
    private List<Long> mergeBrandsPreservingInvisiblePositions(List<Long> beforeBrandIds,
                                                               Set<Long> visibleBeforeSet,
                                                               List<Long> submittedVisibleBrandIds) {
        List<Long> result = new ArrayList<>(beforeBrandIds.size() + submittedVisibleBrandIds.size());
        Iterator<Long> visibleIterator = submittedVisibleBrandIds.iterator();
        for (Long oldId : beforeBrandIds) {
            if (!visibleBeforeSet.contains(oldId)) {
                result.add(oldId);
            } else if (visibleIterator.hasNext()) {
                result.add(visibleIterator.next());
            }
        }
        while (visibleIterator.hasNext()) {
            result.add(visibleIterator.next());
        }
        return result;
    }

    /**
     * 查询给定品牌 ID 列表中落在当前操作者 {@code PRODUCT_BRAND} 数据范围内的品牌主键集合（含可见已停用历史品牌）。
     *
     * <p>执行流程：步骤一 -> 输入为空返回空集合 ->
     * 步骤二 -> 按 PRODUCT_BRAND 数据范围批量查询品牌 ID 并组装集合返回。</p>
     *
     * @param brandIds 待判断的品牌主键列表
     * @return 落入当前品牌数据范围的可见品牌主键集合
     */
    private Set<Long> queryVisibleBrandIdsInScope(Collection<Long> brandIds) {
        if (brandIds == null || brandIds.isEmpty()) {
            return Collections.emptySet();
        }
        LambdaQueryWrapper<ProductBrandEntity> wrapper = Wrappers.lambdaQuery(ProductBrandEntity.class)
                .select(ProductBrandEntity::getId)
                .in(ProductBrandEntity::getId, brandIds);
        List<ProductBrandEntity> brands = productBrandDao.selectList(
                dataScopeOperations.query(wrapper, DataScopeTypeEnum.PRODUCT_BRAND, ProductBrandEntity::getDepartmentId));
        Set<Long> visibleIds = new HashSet<>(brands.size());
        for (ProductBrandEntity brand : brands) {
            visibleIds.add(brand.getId());
        }
        return visibleIds;
    }

    /**
     * 按 {@code PRODUCT_BRAND} 数据范围批量查询可见品牌基础信息映射（含可见但已停用的历史品牌，不返回越界品牌）。
     *
     * <p>执行流程：步骤一 -> 汇总所有待查品牌主键，空集直接返回空映射 ->
     * 步骤二 -> 通过 dataScopeOperations 按 PRODUCT_BRAND 范围查询品牌 ID、名称与启停标记并组装映射返回。</p>
     *
     * @param brandIdsMap 客户到原始品牌 ID 列表映射
     * @return 可见品牌主键到实体的映射
     */
    private Map<Long, ProductBrandEntity> queryVisibleBrandsInScope(Map<Long, List<Long>> brandIdsMap) {
        Set<Long> allBrandIds = new LinkedHashSet<>();
        for (List<Long> list : brandIdsMap.values()) {
            allBrandIds.addAll(list);
        }
        if (allBrandIds.isEmpty()) {
            return Collections.emptyMap();
        }
        LambdaQueryWrapper<ProductBrandEntity> wrapper = Wrappers.lambdaQuery(ProductBrandEntity.class)
                .select(ProductBrandEntity::getId, ProductBrandEntity::getName, ProductBrandEntity::getDisabledFlag)
                .in(ProductBrandEntity::getId, allBrandIds);
        List<ProductBrandEntity> brands = productBrandDao.selectList(
                dataScopeOperations.query(wrapper, DataScopeTypeEnum.PRODUCT_BRAND, ProductBrandEntity::getDepartmentId));
        Map<Long, ProductBrandEntity> map = new HashMap<>(brands.size());
        for (ProductBrandEntity brand : brands) {
            map.put(brand.getId(), brand);
        }
        return map;
    }

    /** 将可见品牌实体映射转换为品牌 ID 到名称的映射。 */
    private Map<Long, String> toBrandNameMap(Map<Long, ProductBrandEntity> visibleBrandMap) {
        Map<Long, String> nameMap = new HashMap<>(visibleBrandMap.size());
        for (Map.Entry<Long, ProductBrandEntity> entry : visibleBrandMap.entrySet()) {
            nameMap.put(entry.getKey(), entry.getValue().getName());
        }
        return nameMap;
    }

    /**
     * 批量查询关联加工厂的基础编码与名称映射。
     *
     * <p>执行流程：步骤一 -> 限定加工厂身份查询 partner_archive 编码与名称列并组装映射返回。</p>
     *
     * @param factoryIds 加工厂主键集合
     * @return 加工厂主键到基础实体的映射
     */
    private Map<Long, PartnerArchiveEntity> queryFactoryBasicMap(Set<Long> factoryIds) {
        List<PartnerArchiveEntity> rows = partnerArchiveDao.selectList(Wrappers.lambdaQuery(PartnerArchiveEntity.class)
                .select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getCode, PartnerArchiveEntity::getName)
                .eq(PartnerArchiveEntity::getArchiveType, PartnerArchiveEnum.FACTORY.getValue())
                .in(PartnerArchiveEntity::getId, factoryIds));
        Map<Long, PartnerArchiveEntity> map = new HashMap<>(rows.size());
        for (PartnerArchiveEntity row : rows) {
            map.put(row.getId(), row);
        }
        return map;
    }

    /**
     * 批量查询有效文件元数据并组装为 FileVO 映射，供图片 1 与图片 2 预览回显。
     *
     * <p>执行流程：步骤一 -> 单次 IN 查询最小文件元数据列并构造 FileVO 映射返回。</p>
     *
     * @param fileIds 文件主键集合
     * @return 文件 ID 到 FileVO 映射
     */
    private Map<Long, FileVO> queryFileVoMapByIds(Set<Long> fileIds) {
        List<FileEntity> rows = fileDao.selectList(Wrappers.lambdaQuery(FileEntity.class)
                .select(FileEntity::getId,
                        FileEntity::getFolderType,
                        FileEntity::getBusinessId,
                        FileEntity::getFileName,
                        FileEntity::getFileSize,
                        FileEntity::getFileType,
                        FileEntity::getFileKey)
                .in(FileEntity::getId, fileIds));
        Map<Long, FileVO> map = new HashMap<>(rows.size());
        for (FileEntity file : rows) {
            FileVO vo = new FileVO();
            vo.setId(file.getId());
            vo.setFolderType(file.getFolderType());
            vo.setBusinessId(file.getBusinessId());
            vo.setFileName(file.getFileName());
            vo.setFileSize(file.getFileSize() == null ? null : file.getFileSize().intValue());
            vo.setFileType(file.getFileType());
            vo.setFileKey(file.getFileKey());
            map.put(file.getId(), vo);
        }
        return map;
    }

    /**
     * 在当前活跃事务真正提交后异步投递单条客户数据变更审计事件（事务回滚绝不投递）。
     *
     * <p>执行流程：步骤一 -> 获取或构造当前请求审计上下文与安全变更摘要 ->
     * 步骤二 -> 构造 DataChangeAuditEventCommand（业务类型固定为 6） ->
     * 步骤三 -> 活跃事务内注册 afterCommit 回调，无事务时直接投递。</p>
     *
     * @param customerId 客户档案主键 ID
     * @param action     变更动作枚举
     * @param operation  中文操作名称
     * @param fields     安全字段变更列表
     */
    private void publishAuditEventAfterCommit(Long customerId,
                                              DataChangeLogActionEnum action,
                                              String operation,
                                              List<AuditFieldChange> fields) {
        AuditContext context = AuditContextHolder.get();
        if (context == null) {
            RequestUser user = RequestUtil.getRequestUser();
            context = AuditContext.builder()
                    .requestId(UUID.randomUUID().toString())
                    .userId(user == null ? null : user.getUserId())
                    .userType(user == null || user.getUserType() == null ? null : user.getUserType().getValue())
                    .userName(user == null ? null : user.getUserName())
                    .occurTime(DateUtil.now())
                    .clientIp(user == null ? null : user.getIp())
                    .userAgent(user == null ? null : user.getUserAgent())
                    .build();
        }
        List<AuditFieldChange> safeFields = fields == null ? List.of() : List.copyOf(fields);
        String summary = safeFields.isEmpty() ? operation : operation + "，变更字段 " + safeFields.size() + " 个";
        DataChangeAuditEventCommand event = new DataChangeAuditEventCommand(
                context,
                customerId,
                DataChangeLogBusinessTypeEnum.CUSTOMER_ARCHIVE_VALUE,
                action.getValue(),
                AuditChangeSourceTypeEnum.HUMAN.getValue(),
                null,
                operation,
                null,
                null,
                null,
                null,
                summary,
                safeFields
        );
        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    auditEventPublisher.publish(event);
                }
            });
            return;
        }
        auditEventPublisher.publish(event);
    }

    /**
     * 构造新建客户档案持久化实体。
     *
     * <p>执行流程：步骤一 -> 逐项写入规范化后的 74 项表内字段、默认值、历史全称及初始状态与版本。</p>
     *
     * @param input                新增请求参数
     * @param finalCode            最终客户编码
     * @param autoCode             是否自动编码标记
     * @param normalizedName       规范化后的客户名称
     * @param isParentCompany      是否母公司标记
     * @param parentCompanyId      总公司客户 ID
     * @param salesmanUserId       业务员用户 ID
     * @param salesmanDepartmentId 业务部门 ID
     * @return 待持久化客户主档实体
     */
    private CustomerArchiveEntity buildNewEntity(CustomerArchiveAddDTO input,
                                                 String finalCode,
                                                 int autoCode,
                                                 String normalizedName,
                                                 int isParentCompany,
                                                 Long parentCompanyId,
                                                 Long salesmanUserId,
                                                 Long salesmanDepartmentId) {
        CustomerArchiveEntity entity = new CustomerArchiveEntity();
        entity.setCode(finalCode);
        entity.setAutoCode(autoCode);
        entity.setName(normalizedName);
        entity.setHistoricalName(normalizedName);
        entity.setNameEn(StringUtils.trimToNull(input.getNameEn()));
        entity.setNameTw(StringUtils.trimToNull(input.getNameTw()));
        entity.setNameVi(StringUtils.trimToNull(input.getNameVi()));
        entity.setNameJa(StringUtils.trimToNull(input.getNameJa()));
        entity.setShortName(StringUtils.trimToNull(input.getShortName()));
        entity.setSortOrder(input.getSortOrder() != null ? input.getSortOrder() : defaultSortBase() + 1);
        entity.setIsParentCompany(isParentCompany);
        entity.setParentCompanyId(parentCompanyId);
        entity.setWarehouseId(input.getWarehouseId());
        entity.setDefaultCurrencyId(input.getDefaultCurrencyId());
        entity.setVoucherSubjectId(input.getVoucherSubjectId());
        entity.setCountryId(input.getCountryId());
        entity.setDelayDays(input.getDelayDays() != null ? input.getDelayDays() : 0);
        entity.setSalesmanUserId(salesmanUserId);
        entity.setSalesmanDepartmentId(salesmanDepartmentId);
        entity.setTeamDepartmentId(input.getTeamDepartmentId());
        entity.setCreditLimit(input.getCreditLimit());
        entity.setCustomerGrade(StringUtils.trimToNull(input.getCustomerGrade()));
        entity.setPayType(StringUtils.trimToNull(input.getPayType()));
        entity.setContactName(StringUtils.trimToNull(input.getContactName()));
        entity.setContactPhone(StringUtils.trimToNull(input.getContactPhone()));
        entity.setEmail(StringUtils.trimToNull(input.getEmail()));
        entity.setAddress(StringUtils.trimToNull(input.getAddress()));
        entity.setEnglishAddress(StringUtils.trimToNull(input.getEnglishAddress()));
        entity.setDeliveryAddress(StringUtils.trimToNull(input.getDeliveryAddress()));
        entity.setOrderColor(StringUtils.trimToNull(input.getOrderColor()));
        entity.setPreOrderColor(StringUtils.trimToNull(input.getPreOrderColor()));
        entity.setTaxRate(input.getTaxRate());
        entity.setFabricWasteRate(input.getFabricWasteRate());
        entity.setAccessoryWasteRate(input.getAccessoryWasteRate());
        entity.setReceivableRate(input.getReceivableRate());
        entity.setReceivableDays(input.getReceivableDays());
        entity.setDiscountRate(input.getDiscountRate());
        entity.setIsSingleCode(defaultFlag(input.getIsSingleCode()));
        entity.setBankCode(StringUtils.trimToNull(input.getBankCode()));
        entity.setBoxLength(input.getBoxLength());
        entity.setBoxWidth(input.getBoxWidth());
        entity.setBoxHeight(input.getBoxHeight());
        entity.setInvoiceName(StringUtils.trimToNull(input.getInvoiceName()));
        entity.setTaxpayerIdNo(StringUtils.trimToNull(input.getTaxpayerIdNo()));
        entity.setInvoiceBank(StringUtils.trimToNull(input.getInvoiceBank()));
        entity.setInvoiceAccount(StringUtils.trimToNull(input.getInvoiceAccount()));
        entity.setCustomerType(StringUtils.trimToNull(input.getCustomerType()));
        entity.setFreightPaymentType(StringUtils.trimToNull(input.getFreightPaymentType()));
        entity.setReceiveType(StringUtils.trimToNull(input.getReceiveType()));
        entity.setIsSubGenMps(defaultFlag(input.getIsSubGenMps()));
        entity.setPriceType(StringUtils.trimToNull(input.getPriceType()));
        entity.setTradeMode(StringUtils.trimToNull(input.getTradeMode()));
        entity.setOrderTypePreference(StringUtils.trimToNull(input.getOrderTypePreference()));
        entity.setEntCustomerCode(StringUtils.trimToNull(input.getEntCustomerCode()));
        entity.setTaxNumber(StringUtils.trimToNull(input.getTaxNumber()));
        entity.setRegistrationNumber(StringUtils.trimToNull(input.getRegistrationNumber()));
        entity.setIsFactoryAudit(defaultFlag(input.getIsFactoryAudit()));
        entity.setRegistrationAddress(StringUtils.trimToNull(input.getRegistrationAddress()));
        entity.setCreditInsuranceName(StringUtils.trimToNull(input.getCreditInsuranceName()));
        entity.setCreditRatingRemark(StringUtils.trimToNull(input.getCreditRatingRemark()));
        entity.setIsUseRfid(defaultFlag(input.getIsUseRfid()));
        entity.setIsSelfFactory(defaultFlag(input.getIsSelfFactory()));
        entity.setMainSalesChannels(StringUtils.trimToNull(input.getMainSalesChannels()));
        entity.setCustomsRegistrationNo(StringUtils.trimToNull(input.getCustomsRegistrationNo()));
        entity.setTestRequirements(StringUtils.trimToNull(input.getTestRequirements()));
        entity.setDeliveryType(StringUtils.trimToNull(input.getDeliveryType()));
        entity.setPriceTier(StringUtils.trimToNull(input.getPriceTier()));
        entity.setQuantityTier(StringUtils.trimToNull(input.getQuantityTier()));
        entity.setFactoryCertificationRequire(normalizeStringList(input.getFactoryCertificationRequire()));
        entity.setMainCategories(links.categories(input.getMainCategories(), null, true));
        entity.setCreditInsuranceStatus(StringUtils.trimToNull(input.getCreditInsuranceStatus()));
        entity.setIntlTradePayMethod(StringUtils.trimToNull(input.getIntlTradePayMethod()));
        entity.setInspectionRequirements(StringUtils.trimToNull(input.getInspectionRequirements()));
        entity.setProfitUp(input.getProfitUp());
        entity.setProfitDown(input.getProfitDown());
        entity.setWorkshopOffline(defaultFlag(input.getWorkshopOffline()));
        entity.setImageFileId1(input.getImageFileId1());
        entity.setImageFileId2(input.getImageFileId2());
        entity.setRemark(StringUtils.trimToNull(input.getRemark()));
        entity.setStatus(CustomerStatusEnum.ENABLED.getValue());
        entity.setCheckState(CustomerAuditStateEnum.UNCHECKED.getValue());
        entity.setFinanceState(CustomerAuditStateEnum.UNCHECKED.getValue());
        entity.setVersion(0);
        entity.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        return entity;
    }

    /**
     * 构造合并后的目标客户实体（供编辑差异对比使用，保留全部系统只读字段）。
     *
     * <p>执行流程：步骤一 -> 逐项写入合并后的规范化业务值，保留 historicalName 与系统只读列不变。</p>
     *
     * @param before             已锁定原值实体
     * @param merged             经 fieldAccess.merge 合并后的更新 DTO
     * @param nextCode           规范化后编码
     * @param nextName           规范化后名称
     * @param nextIsParent       合并后是否母公司标记
     * @param nextParentId       合并后总公司 ID
     * @param nextSalesmanId     合并后业务员 ID
     * @param nextSalesmanDeptId 合并后业务部门 ID
     * @return 目标对比实体
     */
    private CustomerArchiveEntity buildMergedEntity(CustomerArchiveEntity before,
                                                    CustomerArchiveUpdateDTO merged,
                                                    String nextCode,
                                                    String nextName,
                                                    int nextIsParent,
                                                    Long nextParentId,
                                                    Long nextSalesmanId,
                                                    Long nextSalesmanDeptId) {
        CustomerArchiveEntity target = new CustomerArchiveEntity();
        target.setId(before.getId());
        target.setCode(nextCode);
        target.setName(nextName);
        target.setHistoricalName(before.getHistoricalName());
        target.setNameEn(StringUtils.trimToNull(merged.getNameEn()));
        target.setNameTw(StringUtils.trimToNull(merged.getNameTw()));
        target.setNameVi(StringUtils.trimToNull(merged.getNameVi()));
        target.setNameJa(StringUtils.trimToNull(merged.getNameJa()));
        target.setShortName(StringUtils.trimToNull(merged.getShortName()));
        target.setSortOrder(merged.getSortOrder() != null ? merged.getSortOrder() : before.getSortOrder());
        target.setIsParentCompany(nextIsParent);
        target.setParentCompanyId(nextParentId);
        target.setWarehouseId(merged.getWarehouseId());
        target.setDefaultCurrencyId(merged.getDefaultCurrencyId());
        target.setVoucherSubjectId(merged.getVoucherSubjectId());
        target.setCountryId(merged.getCountryId());
        target.setDelayDays(merged.getDelayDays() != null ? merged.getDelayDays() : 0);
        target.setSalesmanUserId(nextSalesmanId);
        target.setSalesmanDepartmentId(nextSalesmanDeptId);
        target.setTeamDepartmentId(merged.getTeamDepartmentId());
        target.setCreditLimit(merged.getCreditLimit());
        target.setCustomerGrade(StringUtils.trimToNull(merged.getCustomerGrade()));
        target.setPayType(StringUtils.trimToNull(merged.getPayType()));
        target.setContactName(StringUtils.trimToNull(merged.getContactName()));
        target.setContactPhone(StringUtils.trimToNull(merged.getContactPhone()));
        target.setEmail(StringUtils.trimToNull(merged.getEmail()));
        target.setAddress(StringUtils.trimToNull(merged.getAddress()));
        target.setEnglishAddress(StringUtils.trimToNull(merged.getEnglishAddress()));
        target.setDeliveryAddress(StringUtils.trimToNull(merged.getDeliveryAddress()));
        target.setOrderColor(StringUtils.trimToNull(merged.getOrderColor()));
        target.setPreOrderColor(StringUtils.trimToNull(merged.getPreOrderColor()));
        target.setTaxRate(merged.getTaxRate());
        target.setFabricWasteRate(merged.getFabricWasteRate());
        target.setAccessoryWasteRate(merged.getAccessoryWasteRate());
        target.setReceivableRate(merged.getReceivableRate());
        target.setReceivableDays(merged.getReceivableDays());
        target.setDiscountRate(merged.getDiscountRate());
        target.setIsSingleCode(defaultFlag(merged.getIsSingleCode()));
        target.setBankCode(StringUtils.trimToNull(merged.getBankCode()));
        target.setBoxLength(merged.getBoxLength());
        target.setBoxWidth(merged.getBoxWidth());
        target.setBoxHeight(merged.getBoxHeight());
        target.setInvoiceName(StringUtils.trimToNull(merged.getInvoiceName()));
        target.setTaxpayerIdNo(StringUtils.trimToNull(merged.getTaxpayerIdNo()));
        target.setInvoiceBank(StringUtils.trimToNull(merged.getInvoiceBank()));
        target.setInvoiceAccount(StringUtils.trimToNull(merged.getInvoiceAccount()));
        target.setCustomerType(StringUtils.trimToNull(merged.getCustomerType()));
        target.setFreightPaymentType(StringUtils.trimToNull(merged.getFreightPaymentType()));
        target.setReceiveType(StringUtils.trimToNull(merged.getReceiveType()));
        target.setIsSubGenMps(defaultFlag(merged.getIsSubGenMps()));
        target.setPriceType(StringUtils.trimToNull(merged.getPriceType()));
        target.setTradeMode(StringUtils.trimToNull(merged.getTradeMode()));
        target.setOrderTypePreference(StringUtils.trimToNull(merged.getOrderTypePreference()));
        target.setEntCustomerCode(StringUtils.trimToNull(merged.getEntCustomerCode()));
        target.setTaxNumber(StringUtils.trimToNull(merged.getTaxNumber()));
        target.setRegistrationNumber(StringUtils.trimToNull(merged.getRegistrationNumber()));
        target.setIsFactoryAudit(defaultFlag(merged.getIsFactoryAudit()));
        target.setRegistrationAddress(StringUtils.trimToNull(merged.getRegistrationAddress()));
        target.setCreditInsuranceName(StringUtils.trimToNull(merged.getCreditInsuranceName()));
        target.setCreditRatingRemark(StringUtils.trimToNull(merged.getCreditRatingRemark()));
        target.setIsUseRfid(defaultFlag(merged.getIsUseRfid()));
        target.setIsSelfFactory(defaultFlag(merged.getIsSelfFactory()));
        target.setMainSalesChannels(StringUtils.trimToNull(merged.getMainSalesChannels()));
        target.setCustomsRegistrationNo(StringUtils.trimToNull(merged.getCustomsRegistrationNo()));
        target.setTestRequirements(StringUtils.trimToNull(merged.getTestRequirements()));
        target.setDeliveryType(StringUtils.trimToNull(merged.getDeliveryType()));
        target.setPriceTier(StringUtils.trimToNull(merged.getPriceTier()));
        target.setQuantityTier(StringUtils.trimToNull(merged.getQuantityTier()));
        target.setFactoryCertificationRequire(normalizeStringList(merged.getFactoryCertificationRequire()));
        target.setMainCategories(merged.getMainCategories());
        target.setCreditInsuranceStatus(StringUtils.trimToNull(merged.getCreditInsuranceStatus()));
        target.setIntlTradePayMethod(StringUtils.trimToNull(merged.getIntlTradePayMethod()));
        target.setInspectionRequirements(StringUtils.trimToNull(merged.getInspectionRequirements()));
        target.setProfitUp(merged.getProfitUp());
        target.setProfitDown(merged.getProfitDown());
        target.setWorkshopOffline(defaultFlag(merged.getWorkshopOffline()));
        target.setImageFileId1(merged.getImageFileId1());
        target.setImageFileId2(merged.getImageFileId2());
        target.setRemark(StringUtils.trimToNull(merged.getRemark()));
        return target;
    }

    /**
     * 对比原实体与目标实体，将有变化的非空列写入更新实体、将显式清空的可空列写入 Wrapper 的 NULL 赋值。
     *
     * <p>执行流程：步骤一 -> 逐列比对原值与目标值 ->
     * 步骤二 -> 目标值非空时写入 updateEntity，目标值为 null 时向 updateWrapper 追加显式 set NULL ->
     * 步骤三 -> 返回是否存在任意主表字段变化。</p>
     *
     * @param before        数据库原值实体
     * @param target        合并后目标实体
     * @param updateEntity  承载非空变更列的实体
     * @param updateWrapper 承载显式置 NULL 列的更新条件包装器
     * @return 主表存在任意变更返回 {@code true}
     */
    private boolean collectMainChanges(CustomerArchiveEntity before,
                                       CustomerArchiveEntity target,
                                       CustomerArchiveEntity updateEntity,
                                       LambdaUpdateWrapper<CustomerArchiveEntity> updateWrapper) {
        boolean changed = false;
        if (applyChange(before.getCode(), target.getCode(), updateEntity::setCode, updateWrapper, CustomerArchiveEntity::getCode)) {
            updateEntity.setAutoCode(CustomerStatusEnum.FLAG_NO);
            changed = true;
        }
        changed |= applyChange(before.getName(), target.getName(), updateEntity::setName, updateWrapper, CustomerArchiveEntity::getName);
        changed |= applyChange(before.getNameEn(), target.getNameEn(), updateEntity::setNameEn, updateWrapper, CustomerArchiveEntity::getNameEn);
        changed |= applyChange(before.getNameTw(), target.getNameTw(), updateEntity::setNameTw, updateWrapper, CustomerArchiveEntity::getNameTw);
        changed |= applyChange(before.getNameVi(), target.getNameVi(), updateEntity::setNameVi, updateWrapper, CustomerArchiveEntity::getNameVi);
        changed |= applyChange(before.getNameJa(), target.getNameJa(), updateEntity::setNameJa, updateWrapper, CustomerArchiveEntity::getNameJa);
        changed |= applyChange(before.getShortName(), target.getShortName(), updateEntity::setShortName, updateWrapper, CustomerArchiveEntity::getShortName);
        changed |= applyChange(before.getSortOrder(), target.getSortOrder(), updateEntity::setSortOrder, updateWrapper, CustomerArchiveEntity::getSortOrder);
        changed |= applyChange(before.getIsParentCompany(), target.getIsParentCompany(), updateEntity::setIsParentCompany, updateWrapper, CustomerArchiveEntity::getIsParentCompany);
        changed |= applyChange(before.getParentCompanyId(), target.getParentCompanyId(), updateEntity::setParentCompanyId, updateWrapper, CustomerArchiveEntity::getParentCompanyId);
        changed |= applyChange(before.getWarehouseId(), target.getWarehouseId(), updateEntity::setWarehouseId, updateWrapper, CustomerArchiveEntity::getWarehouseId);
        changed |= applyChange(before.getDefaultCurrencyId(), target.getDefaultCurrencyId(), updateEntity::setDefaultCurrencyId, updateWrapper, CustomerArchiveEntity::getDefaultCurrencyId);
        changed |= applyChange(before.getVoucherSubjectId(), target.getVoucherSubjectId(), updateEntity::setVoucherSubjectId, updateWrapper, CustomerArchiveEntity::getVoucherSubjectId);
        changed |= applyChange(before.getCountryId(), target.getCountryId(), updateEntity::setCountryId, updateWrapper, CustomerArchiveEntity::getCountryId);
        changed |= applyChange(before.getDelayDays(), target.getDelayDays(), updateEntity::setDelayDays, updateWrapper, CustomerArchiveEntity::getDelayDays);
        changed |= applyChange(before.getSalesmanUserId(), target.getSalesmanUserId(), updateEntity::setSalesmanUserId, updateWrapper, CustomerArchiveEntity::getSalesmanUserId);
        changed |= applyChange(before.getSalesmanDepartmentId(), target.getSalesmanDepartmentId(), updateEntity::setSalesmanDepartmentId, updateWrapper, CustomerArchiveEntity::getSalesmanDepartmentId);
        changed |= applyChange(before.getTeamDepartmentId(), target.getTeamDepartmentId(), updateEntity::setTeamDepartmentId, updateWrapper, CustomerArchiveEntity::getTeamDepartmentId);
        changed |= applyDecimalChange(before.getCreditLimit(), target.getCreditLimit(), updateEntity::setCreditLimit, updateWrapper, CustomerArchiveEntity::getCreditLimit);
        changed |= applyChange(before.getCustomerGrade(), target.getCustomerGrade(), updateEntity::setCustomerGrade, updateWrapper, CustomerArchiveEntity::getCustomerGrade);
        changed |= applyChange(before.getPayType(), target.getPayType(), updateEntity::setPayType, updateWrapper, CustomerArchiveEntity::getPayType);
        changed |= applyChange(before.getContactName(), target.getContactName(), updateEntity::setContactName, updateWrapper, CustomerArchiveEntity::getContactName);
        changed |= applyChange(before.getContactPhone(), target.getContactPhone(), updateEntity::setContactPhone, updateWrapper, CustomerArchiveEntity::getContactPhone);
        changed |= applyChange(before.getEmail(), target.getEmail(), updateEntity::setEmail, updateWrapper, CustomerArchiveEntity::getEmail);
        changed |= applyChange(before.getAddress(), target.getAddress(), updateEntity::setAddress, updateWrapper, CustomerArchiveEntity::getAddress);
        changed |= applyChange(before.getEnglishAddress(), target.getEnglishAddress(), updateEntity::setEnglishAddress, updateWrapper, CustomerArchiveEntity::getEnglishAddress);
        changed |= applyChange(before.getDeliveryAddress(), target.getDeliveryAddress(), updateEntity::setDeliveryAddress, updateWrapper, CustomerArchiveEntity::getDeliveryAddress);
        changed |= applyChange(before.getOrderColor(), target.getOrderColor(), updateEntity::setOrderColor, updateWrapper, CustomerArchiveEntity::getOrderColor);
        changed |= applyChange(before.getPreOrderColor(), target.getPreOrderColor(), updateEntity::setPreOrderColor, updateWrapper, CustomerArchiveEntity::getPreOrderColor);
        changed |= applyDecimalChange(before.getTaxRate(), target.getTaxRate(), updateEntity::setTaxRate, updateWrapper, CustomerArchiveEntity::getTaxRate);
        changed |= applyDecimalChange(before.getFabricWasteRate(), target.getFabricWasteRate(), updateEntity::setFabricWasteRate, updateWrapper, CustomerArchiveEntity::getFabricWasteRate);
        changed |= applyDecimalChange(before.getAccessoryWasteRate(), target.getAccessoryWasteRate(), updateEntity::setAccessoryWasteRate, updateWrapper, CustomerArchiveEntity::getAccessoryWasteRate);
        changed |= applyDecimalChange(before.getReceivableRate(), target.getReceivableRate(), updateEntity::setReceivableRate, updateWrapper, CustomerArchiveEntity::getReceivableRate);
        changed |= applyChange(before.getReceivableDays(), target.getReceivableDays(), updateEntity::setReceivableDays, updateWrapper, CustomerArchiveEntity::getReceivableDays);
        changed |= applyDecimalChange(before.getDiscountRate(), target.getDiscountRate(), updateEntity::setDiscountRate, updateWrapper, CustomerArchiveEntity::getDiscountRate);
        changed |= applyChange(before.getIsSingleCode(), target.getIsSingleCode(), updateEntity::setIsSingleCode, updateWrapper, CustomerArchiveEntity::getIsSingleCode);
        changed |= applyChange(before.getBankCode(), target.getBankCode(), updateEntity::setBankCode, updateWrapper, CustomerArchiveEntity::getBankCode);
        changed |= applyDecimalChange(before.getBoxLength(), target.getBoxLength(), updateEntity::setBoxLength, updateWrapper, CustomerArchiveEntity::getBoxLength);
        changed |= applyDecimalChange(before.getBoxWidth(), target.getBoxWidth(), updateEntity::setBoxWidth, updateWrapper, CustomerArchiveEntity::getBoxWidth);
        changed |= applyDecimalChange(before.getBoxHeight(), target.getBoxHeight(), updateEntity::setBoxHeight, updateWrapper, CustomerArchiveEntity::getBoxHeight);
        changed |= applyChange(before.getInvoiceName(), target.getInvoiceName(), updateEntity::setInvoiceName, updateWrapper, CustomerArchiveEntity::getInvoiceName);
        changed |= applyChange(before.getTaxpayerIdNo(), target.getTaxpayerIdNo(), updateEntity::setTaxpayerIdNo, updateWrapper, CustomerArchiveEntity::getTaxpayerIdNo);
        changed |= applyChange(before.getInvoiceBank(), target.getInvoiceBank(), updateEntity::setInvoiceBank, updateWrapper, CustomerArchiveEntity::getInvoiceBank);
        changed |= applyChange(before.getInvoiceAccount(), target.getInvoiceAccount(), updateEntity::setInvoiceAccount, updateWrapper, CustomerArchiveEntity::getInvoiceAccount);
        changed |= applyChange(before.getCustomerType(), target.getCustomerType(), updateEntity::setCustomerType, updateWrapper, CustomerArchiveEntity::getCustomerType);
        changed |= applyChange(before.getFreightPaymentType(), target.getFreightPaymentType(), updateEntity::setFreightPaymentType, updateWrapper, CustomerArchiveEntity::getFreightPaymentType);
        changed |= applyChange(before.getReceiveType(), target.getReceiveType(), updateEntity::setReceiveType, updateWrapper, CustomerArchiveEntity::getReceiveType);
        changed |= applyChange(before.getIsSubGenMps(), target.getIsSubGenMps(), updateEntity::setIsSubGenMps, updateWrapper, CustomerArchiveEntity::getIsSubGenMps);
        changed |= applyChange(before.getPriceType(), target.getPriceType(), updateEntity::setPriceType, updateWrapper, CustomerArchiveEntity::getPriceType);
        changed |= applyChange(before.getTradeMode(), target.getTradeMode(), updateEntity::setTradeMode, updateWrapper, CustomerArchiveEntity::getTradeMode);
        changed |= applyChange(before.getOrderTypePreference(), target.getOrderTypePreference(), updateEntity::setOrderTypePreference, updateWrapper, CustomerArchiveEntity::getOrderTypePreference);
        changed |= applyChange(before.getEntCustomerCode(), target.getEntCustomerCode(), updateEntity::setEntCustomerCode, updateWrapper, CustomerArchiveEntity::getEntCustomerCode);
        changed |= applyChange(before.getTaxNumber(), target.getTaxNumber(), updateEntity::setTaxNumber, updateWrapper, CustomerArchiveEntity::getTaxNumber);
        changed |= applyChange(before.getRegistrationNumber(), target.getRegistrationNumber(), updateEntity::setRegistrationNumber, updateWrapper, CustomerArchiveEntity::getRegistrationNumber);
        changed |= applyChange(before.getIsFactoryAudit(), target.getIsFactoryAudit(), updateEntity::setIsFactoryAudit, updateWrapper, CustomerArchiveEntity::getIsFactoryAudit);
        changed |= applyChange(before.getRegistrationAddress(), target.getRegistrationAddress(), updateEntity::setRegistrationAddress, updateWrapper, CustomerArchiveEntity::getRegistrationAddress);
        changed |= applyChange(before.getCreditInsuranceName(), target.getCreditInsuranceName(), updateEntity::setCreditInsuranceName, updateWrapper, CustomerArchiveEntity::getCreditInsuranceName);
        changed |= applyChange(before.getCreditRatingRemark(), target.getCreditRatingRemark(), updateEntity::setCreditRatingRemark, updateWrapper, CustomerArchiveEntity::getCreditRatingRemark);
        changed |= applyChange(before.getIsUseRfid(), target.getIsUseRfid(), updateEntity::setIsUseRfid, updateWrapper, CustomerArchiveEntity::getIsUseRfid);
        changed |= applyChange(before.getIsSelfFactory(), target.getIsSelfFactory(), updateEntity::setIsSelfFactory, updateWrapper, CustomerArchiveEntity::getIsSelfFactory);
        changed |= applyChange(before.getMainSalesChannels(), target.getMainSalesChannels(), updateEntity::setMainSalesChannels, updateWrapper, CustomerArchiveEntity::getMainSalesChannels);
        changed |= applyChange(before.getCustomsRegistrationNo(), target.getCustomsRegistrationNo(), updateEntity::setCustomsRegistrationNo, updateWrapper, CustomerArchiveEntity::getCustomsRegistrationNo);
        changed |= applyChange(before.getTestRequirements(), target.getTestRequirements(), updateEntity::setTestRequirements, updateWrapper, CustomerArchiveEntity::getTestRequirements);
        changed |= applyChange(before.getDeliveryType(), target.getDeliveryType(), updateEntity::setDeliveryType, updateWrapper, CustomerArchiveEntity::getDeliveryType);
        changed |= applyChange(before.getPriceTier(), target.getPriceTier(), updateEntity::setPriceTier, updateWrapper, CustomerArchiveEntity::getPriceTier);
        changed |= applyChange(before.getQuantityTier(), target.getQuantityTier(), updateEntity::setQuantityTier, updateWrapper, CustomerArchiveEntity::getQuantityTier);
        if (!Objects.equals(before.getMainCategories(), target.getMainCategories())) {
            updateEntity.setMainCategories(links.categories(target.getMainCategories(), before.getMainCategories(), false));
            changed = true;
        }
        List<String> beforeCerts = normalizeStringList(before.getFactoryCertificationRequire());
        List<String> targetCerts = normalizeStringList(target.getFactoryCertificationRequire());
        if (!Objects.equals(beforeCerts, targetCerts)) {
            updateEntity.setFactoryCertificationRequire(targetCerts);
            changed = true;
        }
        changed |= applyChange(before.getCreditInsuranceStatus(), target.getCreditInsuranceStatus(), updateEntity::setCreditInsuranceStatus, updateWrapper, CustomerArchiveEntity::getCreditInsuranceStatus);
        changed |= applyChange(before.getIntlTradePayMethod(), target.getIntlTradePayMethod(), updateEntity::setIntlTradePayMethod, updateWrapper, CustomerArchiveEntity::getIntlTradePayMethod);
        changed |= applyChange(before.getInspectionRequirements(), target.getInspectionRequirements(), updateEntity::setInspectionRequirements, updateWrapper, CustomerArchiveEntity::getInspectionRequirements);
        changed |= applyDecimalChange(before.getProfitUp(), target.getProfitUp(), updateEntity::setProfitUp, updateWrapper, CustomerArchiveEntity::getProfitUp);
        changed |= applyDecimalChange(before.getProfitDown(), target.getProfitDown(), updateEntity::setProfitDown, updateWrapper, CustomerArchiveEntity::getProfitDown);
        changed |= applyChange(before.getWorkshopOffline(), target.getWorkshopOffline(), updateEntity::setWorkshopOffline, updateWrapper, CustomerArchiveEntity::getWorkshopOffline);
        changed |= applyChange(before.getImageFileId1(), target.getImageFileId1(), updateEntity::setImageFileId1, updateWrapper, CustomerArchiveEntity::getImageFileId1);
        changed |= applyChange(before.getImageFileId2(), target.getImageFileId2(), updateEntity::setImageFileId2, updateWrapper, CustomerArchiveEntity::getImageFileId2);
        changed |= applyChange(before.getRemark(), target.getRemark(), updateEntity::setRemark, updateWrapper, CustomerArchiveEntity::getRemark);
        return changed;
    }

    /** 比对单个常规属性并写入更新实体或显式 NULL 条件。 */
    private <V> boolean applyChange(V beforeVal,
                                    V targetVal,
                                    Consumer<V> setter,
                                    LambdaUpdateWrapper<CustomerArchiveEntity> wrapper,
                                    SFunction<CustomerArchiveEntity, V> column) {
        if (Objects.equals(beforeVal, targetVal)) {
            return false;
        }
        if (targetVal != null) {
            setter.accept(targetVal);
        } else {
            wrapper.set(column, null);
        }
        return true;
    }

    /** 比对单个 BigDecimal 属性（按数值等值比较）并写入更新实体或显式 NULL 条件。 */
    private boolean applyDecimalChange(BigDecimal beforeVal,
                                       BigDecimal targetVal,
                                       Consumer<BigDecimal> setter,
                                       LambdaUpdateWrapper<CustomerArchiveEntity> wrapper,
                                       SFunction<CustomerArchiveEntity, BigDecimal> column) {
        if (decimalEquals(beforeVal, targetVal)) {
            return false;
        }
        if (targetVal != null) {
            setter.accept(targetVal);
        } else {
            wrapper.set(column, null);
        }
        return true;
    }

    /** 将持久化实体与当前品牌 ID 列表组装为原值更新 DTO 供 fieldAccess.merge 使用。 */
    private CustomerArchiveUpdateDTO toUpdateDto(CustomerArchiveEntity entity, List<Long> brandIds) {
        CustomerArchiveUpdateDTO dto = new CustomerArchiveUpdateDTO();
        dto.setId(entity.getId());
        dto.setVersion(entity.getVersion());
        dto.setCode(entity.getCode());
        dto.setName(entity.getName());
        dto.setNameEn(entity.getNameEn());
        dto.setNameTw(entity.getNameTw());
        dto.setNameVi(entity.getNameVi());
        dto.setNameJa(entity.getNameJa());
        dto.setShortName(entity.getShortName());
        dto.setSortOrder(entity.getSortOrder());
        dto.setIsParentCompany(entity.getIsParentCompany());
        dto.setParentCompanyId(entity.getParentCompanyId());
        dto.setWarehouseId(entity.getWarehouseId());
        dto.setDefaultCurrencyId(entity.getDefaultCurrencyId());
        dto.setVoucherSubjectId(entity.getVoucherSubjectId());
        dto.setCountryId(entity.getCountryId());
        dto.setDelayDays(entity.getDelayDays());
        dto.setSalesmanUserId(entity.getSalesmanUserId());
        dto.setTeamDepartmentId(entity.getTeamDepartmentId());
        dto.setCreditLimit(entity.getCreditLimit());
        dto.setCustomerGrade(entity.getCustomerGrade());
        dto.setPayType(entity.getPayType());
        dto.setContactName(entity.getContactName());
        dto.setContactPhone(entity.getContactPhone());
        dto.setEmail(entity.getEmail());
        dto.setAddress(entity.getAddress());
        dto.setEnglishAddress(entity.getEnglishAddress());
        dto.setDeliveryAddress(entity.getDeliveryAddress());
        dto.setOrderColor(entity.getOrderColor());
        dto.setPreOrderColor(entity.getPreOrderColor());
        dto.setTaxRate(entity.getTaxRate());
        dto.setFabricWasteRate(entity.getFabricWasteRate());
        dto.setAccessoryWasteRate(entity.getAccessoryWasteRate());
        dto.setReceivableRate(entity.getReceivableRate());
        dto.setReceivableDays(entity.getReceivableDays());
        dto.setDiscountRate(entity.getDiscountRate());
        dto.setIsSingleCode(entity.getIsSingleCode());
        dto.setBankCode(entity.getBankCode());
        dto.setBoxLength(entity.getBoxLength());
        dto.setBoxWidth(entity.getBoxWidth());
        dto.setBoxHeight(entity.getBoxHeight());
        dto.setInvoiceName(entity.getInvoiceName());
        dto.setTaxpayerIdNo(entity.getTaxpayerIdNo());
        dto.setInvoiceBank(entity.getInvoiceBank());
        dto.setInvoiceAccount(entity.getInvoiceAccount());
        dto.setCustomerType(entity.getCustomerType());
        dto.setFreightPaymentType(entity.getFreightPaymentType());
        dto.setReceiveType(entity.getReceiveType());
        dto.setIsSubGenMps(entity.getIsSubGenMps());
        dto.setPriceType(entity.getPriceType());
        dto.setTradeMode(entity.getTradeMode());
        dto.setOrderTypePreference(entity.getOrderTypePreference());
        dto.setEntCustomerCode(entity.getEntCustomerCode());
        dto.setTaxNumber(entity.getTaxNumber());
        dto.setRegistrationNumber(entity.getRegistrationNumber());
        dto.setIsFactoryAudit(entity.getIsFactoryAudit());
        dto.setRegistrationAddress(entity.getRegistrationAddress());
        dto.setCreditInsuranceName(entity.getCreditInsuranceName());
        dto.setCreditRatingRemark(entity.getCreditRatingRemark());
        dto.setIsUseRfid(entity.getIsUseRfid());
        dto.setIsSelfFactory(entity.getIsSelfFactory());
        dto.setMainSalesChannels(entity.getMainSalesChannels());
        dto.setCustomsRegistrationNo(entity.getCustomsRegistrationNo());
        dto.setTestRequirements(entity.getTestRequirements());
        dto.setDeliveryType(entity.getDeliveryType());
        dto.setPriceTier(entity.getPriceTier());
        dto.setQuantityTier(entity.getQuantityTier());
        dto.setFactoryCertificationRequire(normalizeStringList(entity.getFactoryCertificationRequire()));
        dto.setMainCategories(entity.getMainCategories());
        dto.setCreditInsuranceStatus(entity.getCreditInsuranceStatus());
        dto.setIntlTradePayMethod(entity.getIntlTradePayMethod());
        dto.setInspectionRequirements(entity.getInspectionRequirements());
        dto.setProfitUp(entity.getProfitUp());
        dto.setProfitDown(entity.getProfitDown());
        dto.setWorkshopOffline(entity.getWorkshopOffline());
        dto.setImageFileId1(entity.getImageFileId1());
        dto.setImageFileId2(entity.getImageFileId2());
        dto.setRemark(entity.getRemark());
        dto.setBrandIds(brandIds);
        return dto;
    }

    /** 将已补齐展示视图转换为服务端可读文字导出行对象。 */
    private CustomerExcelVO toExcelVo(CustomerArchiveVO row, Map<String, String> categoryLabels) {
        CustomerExcelVO excel = new CustomerExcelVO();
        excel.setCode(row.getCode());
        excel.setName(row.getName());
        excel.setHistoricalName(row.getHistoricalName());
        excel.setShortName(row.getShortName());
        excel.setSortOrder(formatInteger(row.getSortOrder()));
        excel.setIsParentCompany(formatFlag(row.getIsParentCompany()));
        excel.setParentCompanyName(row.getParentCompanyName());
        excel.setWarehouseCode(row.getWarehouseCode());
        excel.setWarehouseName(row.getWarehouseName());
        excel.setDefaultCurrencyName(row.getDefaultCurrencyName());
        excel.setVoucherSubjectName(row.getVoucherSubjectName());
        excel.setCountryName(row.getCountryName());
        excel.setSalesmanName(row.getSalesmanName());
        excel.setSalesmanDepartmentName(row.getSalesmanDepartmentName());
        excel.setTeamDepartmentName(row.getTeamDepartmentName());
        excel.setBrandNames(row.getBrandNames() == null || row.getBrandNames().isEmpty()
                ? "" : String.join(BRAND_JOIN_DELIMITER, row.getBrandNames()));
        excel.setCustomerGrade(row.getCustomerGrade());
        excel.setPayType(row.getPayType());
        excel.setCreditLimit(formatDecimal(row.getCreditLimit()));
        excel.setDelayDays(formatInteger(row.getDelayDays()));
        excel.setContactName(row.getContactName());
        excel.setContactPhone(row.getContactPhone());
        excel.setEmail(row.getEmail());
        excel.setAddress(row.getAddress());
        excel.setEnglishAddress(row.getEnglishAddress());
        excel.setDeliveryAddress(row.getDeliveryAddress());
        if (fieldAccess.canView("customer", "mainCategories") && row.getMainCategories() != null) {
            excel.setMainCategories(row.getMainCategories().stream()
                    .map(value -> categoryLabels.getOrDefault(value, value)).collect(Collectors.joining("；")));
        }
        var addresses = row.getAddresses();
        if (addresses != null && !addresses.isEmpty()) {
            if (addresses.get(0).getShippingAddress() != null) {
                excel.setShippingAddress(addresses.stream().map(a -> a.getShippingAddress()).collect(Collectors.joining("\n")));
            }
            for (int i = 0; i < addresses.size(); i++) {
                if (Boolean.TRUE.equals(addresses.get(i).getPreferred())) excel.setShippingPreferred(String.valueOf(i + 1));
            }
        }
        excel.setTaxRate(formatDecimal(row.getTaxRate()));
        excel.setFabricWasteRate(formatDecimal(row.getFabricWasteRate()));
        excel.setAccessoryWasteRate(formatDecimal(row.getAccessoryWasteRate()));
        excel.setReceivableRate(formatDecimal(row.getReceivableRate()));
        excel.setReceivableDays(formatInteger(row.getReceivableDays()));
        excel.setDiscountRate(formatDecimal(row.getDiscountRate()));
        excel.setIsSubGenMps(formatFlag(row.getIsSubGenMps()));
        excel.setCustomerType(row.getCustomerType());
        excel.setDeliveryType(row.getDeliveryType());
        excel.setTradeMode(row.getTradeMode());
        excel.setStatus(CustomerStatusEnum.describe(row.getStatus()));
        excel.setCheckState(CustomerAuditStateEnum.describeCheck(row.getCheckState()));
        excel.setCheckByName(row.getCheckByName());
        excel.setCheckTime(formatDateTime(row.getCheckTime()));
        excel.setFinanceState(CustomerAuditStateEnum.describeFinance(row.getFinanceState()));
        excel.setFinanceName(row.getFinanceName());
        excel.setFinanceTime(formatDateTime(row.getFinanceTime()));
        excel.setFactoryCode(row.getFactoryCode());
        excel.setFactoryName(row.getFactoryName());
        excel.setRemark(row.getRemark());
        excel.setCreateByName(row.getCreateByName());
        excel.setCreateTime(formatDateTime(row.getCreateTime()));
        excel.setUpdateByName(row.getUpdateByName());
        excel.setUpdateTime(formatDateTime(row.getUpdateTime()));
        return excel;
    }

    /** 构造转义 LIKE 通配符后的查询副本，避免污染入参对象。 */
    private CustomerArchiveQueryDTO prepareSafeQuery(CustomerArchiveQueryDTO source) {
        CustomerArchiveQueryDTO copy = new CustomerArchiveQueryDTO();
        copy.setPageNum(source.getPageNum());
        copy.setPageSize(source.getPageSize());
        copy.setSearchCount(source.getSearchCount());
        copy.setSortItemList(source.getSortItemList());
        if (source.getHeaderSort() != null) checkReferenceFilter(source.getHeaderSort().getField());
        copy.setHeaderSort(source.getHeaderSort());
        copy.setKeyword(escapeLikeTerm(source.getKeyword()));
        copy.setCode(escapeLikeTerm(source.getCode()));
        copy.setName(escapeLikeTerm(source.getName()));
        copy.setContactName(escapeLikeTerm(source.getContactName()));
        copy.setContactPhone(escapeLikeTerm(source.getContactPhone()));
        copy.setAddress(escapeLikeTerm(source.getAddress()));
        copy.setSalesmanUserId(source.getSalesmanUserId());
        copy.setCustomerGrade(StringUtils.trimToNull(source.getCustomerGrade()));
        copy.setStatus(source.getStatus());
        copy.setCheckState(source.getCheckState());
        copy.setFinanceState(source.getFinanceState());
        copy.setAuditState(source.getAuditState());
        if (source.getHeaderFilters() != null && !source.getHeaderFilters().isEmpty()) {
            List<PageParam.HeaderFilter> escapedFilters = new ArrayList<>(source.getHeaderFilters().size());
            for (PageParam.HeaderFilter filter : source.getHeaderFilters()) {
                PageParam.HeaderFilter cloned = new PageParam.HeaderFilter();
                checkReferenceFilter(filter.getField());
                cloned.setField(filter.getField());
                cloned.setValue(filter.getValue() == null ? null : escapeLikeRaw(filter.getValue()));
                escapedFilters.add(cloned);
            }
            copy.setHeaderFilters(escapedFilters);
        }
        return copy;
    }

    /** 读取企业多语言动态配置开关（复用 {@code partner.use_intl}，未配置时默认关闭）。 */
    private boolean isUseIntlEnabled() {
        ConfigVO config = configService.getConfig(CustomerStatusEnum.CONFIG_KEY_USE_INTL);
        if (config == null || StringUtils.isBlank(config.getConfigValue())) {
            return false;
        }
        String value = config.getConfigValue().trim();
        return CONFIG_SWITCH_ONE.equals(value) || CONFIG_SWITCH_TRUE.equalsIgnoreCase(value);
    }

    /** 按字段查看权组装客户下拉选项标签，均无权时退回客户 ID。 */
    private static String buildCustomerOptionLabel(CustomerArchiveEntity row, boolean showCode, boolean showName) {
        String label = showName ? row.getName() : String.valueOf(row.getId());
        if (showCode) {
            label = showName ? row.getCode() + " · " + label : row.getCode();
        }
        return label;
    }

    /** 读取当前有效客户最大排序序号，空表返回 0。 */
    private int defaultSortBase() {
        Integer max = super.baseMapper.selectMaxSortOrder();
        return max == null ? 0 : max;
    }

    /** 按顺序提取可见名称列表，跳过无查看权或不可见的项。 */
    private static List<String> resolveOrderedNames(List<Long> ids, Map<Long, String> nameMap) {
        if (ids.isEmpty() || nameMap.isEmpty()) {
            return List.of();
        }
        List<String> names = new ArrayList<>(ids.size());
        for (Long id : ids) {
            String name = nameMap.get(id);
            if (name != null) {
                names.add(name);
            }
        }
        return names;
    }

    /** 获取当前操作人展示姓名（优先真实姓名，退回用户名）。 */
    private String resolveOperatorDisplayName() {
        RequestUser user = RequestUtil.getRequestUser();
        if (user == null) {
            return null;
        }
        if (user.getUserId() != null) {
            UserEntity entity = userDao.selectOne(Wrappers.lambdaQuery(UserEntity.class)
                    .select(UserEntity::getRealName)
                    .eq(UserEntity::getId, user.getUserId())
                    .eq(UserEntity::getDeleted, DeletedEnum.NOT_DELETED.getValue()));
            if (entity != null && StringUtils.isNotBlank(entity.getRealName())) {
                return entity.getRealName();
            }
        }
        return StringUtils.trimToNull(user.getUserName());
    }

    /**
     * 校验来源写入边界。读取锁内来源 -> 开放应用禁止经通用入口覆盖外部记录，本地人员沿用原权限。
     * @param row 已锁定的客户
     * @param action 当前业务动作
     * @throws BusinessException 开放应用试图操作其他来源时拒绝
     */
    private static void requireWriteOrigin(CustomerArchiveEntity row, String action) {
        // 兼容只保存来源企业或来源客户其中一项的历史记录。
        if (PartnerArchiveService.blocksOpenWrite(row.getSourceTenantId(), row.getSourceId())) {
            throw businessError(UserErrorCode.NO_PERMISSION, "开放应用不能经普通入口修改外部客户", action, String.valueOf(row.getId()));
        }
    }

    /** 默认列序 -> 仓库来源授权 -> 由导出工具继续按客户权限裁剪。 */
    @Override
    public List<String> exportColumns() {
        boolean warehouse = canReadWarehouse();
        return Arrays.stream(CustomerExcelVO.class.getDeclaredFields())
                .filter(field -> field.isAnnotationPresent(ExcelProperty.class))
                .sorted(Comparator.comparingInt(field -> field.getAnnotation(ExcelProperty.class).index()))
                .map(field -> field.getName())
                .filter(key -> switch (key) {
                    case "shippingAddress", "shippingPreferred" -> fieldAccess.canView("customer", "addresses")
                            && fieldAccess.canView("customer", key);
                    case "warehouseCode" -> warehouse && fieldAccess.canView("basicWarehouse", "code");
                    case "warehouseName" -> warehouse && fieldAccess.canView("basicWarehouse", "name");
                    case "voucherSubjectName" -> fieldAccess.canView("customer", "voucherSubjectId")
                            && supply.readable(SupplyKind.Subject);
                    default -> true;
                }).toList();
    }

    /** 仅对仓库关系变动补充历史标签；不透传快照、未授权侧或主键。 */
    private String logSummary(DataChangeLogVO item) {
        String summary = StringUtils.defaultIfBlank(item.getChangeSummary(), item.getOperation());
        if (item.getChangeDetail() == null || !canReadWarehouse()) {
            return summary;
        }
        ResolvedDataScope scope = dataScopeResolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        String before = warehouseHistory(item, scope, true);
        String after = warehouseHistory(item, scope, false);
        if (!before.isEmpty()) summary += "；原仓库：" + before;
        if (!after.isEmpty()) summary += "；新仓库：" + after;
        return summary;
    }

    /** 对变更前后独立校验范围，并按当前授权组合当时的编码、名称。 */
    private String warehouseHistory(DataChangeLogVO item, ResolvedDataScope scope, boolean before) {
        Long id = null;
        List<String> labels = new ArrayList<>(2);
        for (var change : item.getChangeDetail().getFields()) {
            String value = before ? change.getBefore() : change.getAfter();
            if (change.isMasked() || StringUtils.isBlank(value)) continue;
            switch (change.getField()) {
                case "warehouseId" -> id = Long.valueOf(value);
                case "warehouseCode" -> {
                    if (fieldAccess.canView("basicWarehouse", "code")) labels.add(value);
                }
                case "warehouseName" -> {
                    if (fieldAccess.canView("basicWarehouse", "name")) labels.add(value);
                }
            }
        }
        return id != null && includesWarehouse(scope, id) ? String.join(" ", labels) : "";
    }

    /** 对仓库范围执行精确匹配，部门、本人等其他口径一律不能用于仓库。 */
    private static boolean includesWarehouse(ResolvedDataScope scope, Long id) {
        return scope.kind() == ResolvedDataScope.Kind.ALL
                || scope.kind() == ResolvedDataScope.Kind.WAREHOUSES && scope.warehouseIds().contains(id);
    }

    /** 默认仓的查看入口：客户字段 -> 仓库查询 -> 至少一个可读标签。 */
    private boolean canReadWarehouse() {
        return fieldAccess.canView("customer", "warehouseId") && hasOperationPermission("basic:warehouse:query")
                && (fieldAccess.canView("basicWarehouse", "code") || fieldAccess.canView("basicWarehouse", "name"));
    }

    /** 涉及仓库时先锁固定根，再锁客户；已有仓也必须具备本次建仓的全部权限。 */
    private void prepareWarehouse(boolean submitted, Boolean create) {
        if (!submitted && !Boolean.TRUE.equals(create)) {
            return;
        }
        Long root = warehouseDao.lockRoot();
        if (root == null) {
            throw businessError(UserErrorCode.PARAM_ERROR, "仓库根节点不存在", "保存客户", "warehouse");
        }
        if (Boolean.TRUE.equals(create)) {
            fieldAccess.requireEdit("customer", "createWarehouse");
            requireOperationPermission("basic:warehouse:add", "缺少新增仓库权限");
            fieldAccess.requireEdit("basicWarehouse", "name");
            fieldAccess.requireEdit("basicWarehouse", "parentId");
            fieldAccess.requireEdit("basicWarehouse", "customerId");
            if (!fieldAccess.canView("customer", "name")
                    || !includesWarehouse(dataScopeResolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE), root)) {
                throw businessError(UserErrorCode.NO_PERMISSION, "无权为客户创建仓库", "保存客户", "createWarehouse");
            }
        }
    }

    /** 仅变更默认仓时复核：可读范围 -> 当前读 -> 非根、启用、类型；清空不解除反向关联。 */
    private void validateWarehouse(Long oldId, Long newId) {
        if (Objects.equals(oldId, newId)) {
            return;
        }
        fieldAccess.requireEdit("customer", "warehouseId");
        ResolvedDataScope scope = dataScopeResolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        if (!canReadWarehouse() || oldId != null && !includesWarehouse(scope, oldId)
                || newId != null && !includesWarehouse(scope, newId)) {
            throw businessError(UserErrorCode.NO_PERMISSION, "无权修改默认仓库", "保存客户", "warehouseId");
        }
        if (newId != null) {
            List<BasicWarehouseEntity> rows = warehouseDao.lockByIds(List.of(newId));
            if (rows.isEmpty() || rows.getFirst().getParentId() == null || !rows.getFirst().getEnabled()
                    || !WarehouseTypeEnum.of(rows.getFirst().getType()).customerTarget()) {
                throw businessError(UserErrorCode.PARAM_ERROR, "所选仓库不可用", "保存客户", "warehouseId");
            }
        }
    }

    /** 客户已写入或已锁定，用全范围当前读排除所有已有仓，再按最终客户名称建仓。 */
    private void createWarehouseIfNeeded(Boolean create, CustomerArchiveEntity customer) {
        if (Boolean.TRUE.equals(create)) {
            RequestUtil.verifyCurrentSession();
            if (warehouseDao.findByCustomerForUpdate(customer.getId()).isEmpty()) {
                warehouseService.create(customer);
            }
        }
    }

    /** 批量回填默认仓：先裁剪范围，再查标签；保留可见的停用历史项。 */
    private void enrichWarehouses(List<CustomerArchiveVO> records) {
        Map<Long, BasicWarehouseEntity> visible = new HashMap<>();
        if (records.stream().noneMatch(row -> row.getWarehouseId() != null)) {
            return;
        }
        if (canReadWarehouse()) {
            ResolvedDataScope scope = dataScopeResolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
            List<Long> ids = records.stream().map(CustomerArchiveVO::getWarehouseId).filter(Objects::nonNull)
                    .filter(id -> includesWarehouse(scope, id)).distinct().toList();
            if (!ids.isEmpty()) {
                for (BasicWarehouseEntity warehouse : warehouseDao.selectByIds(ids)) {
                    if (warehouse.getParentId() != null) {
                        visible.put(warehouse.getId(), warehouse);
                    }
                }
            }
        }
        for (CustomerArchiveVO row : records) {
            BasicWarehouseEntity warehouse = visible.get(row.getWarehouseId());
            if (warehouse == null) {
                row.setWarehouseId(null);
                continue;
            }
            if (fieldAccess.canView("basicWarehouse", "name")) row.setWarehouseName(warehouse.getName());
            if (fieldAccess.canView("basicWarehouse", "code")) row.setWarehouseCode(warehouse.getCode());
            if (fieldAccess.canView("basicWarehouse", "enabled")) row.setWarehouseEnabled(warehouse.getEnabled());
        }
    }

    /** 校验当前登录用户具备指定操作权限码，无权抛出 NO_PERMISSION。 */
    private void requireOperationPermission(String permissionCode, String message) {
        if (!hasOperationPermission(permissionCode)) {
            throw businessError(UserErrorCode.NO_PERMISSION, message, "权限校验", permissionCode);
        }
    }

    /** 判断当前登录用户是否具备指定操作权限码（超级管理员放行）。 */
    private static boolean hasOperationPermission(String permissionCode) {
        RequestUser user = RequestUtil.getRequestUser();
        if (user != null && Boolean.TRUE.equals(user.getAdministratorFlag())) {
            return true;
        }
        UserPermission permission = RequestUtil.getUserPermission();
        return permission != null
                && permission.getPermissionList() != null
                && permission.getPermissionList().contains(permissionCode);
    }

    /** 规范化文件对象键（统一斜杠并去首尾空白与前导斜杠）。 */
    private static String normalizeFileKey(String rawKey) {
        String normalized = rawKey.trim().replace('\\', '/');
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        return normalized;
    }

    /** 去重并保留原选择顺序的 ID 列表归一化。 */
    private static List<Long> deduplicateIds(List<Long> rawIds) {
        if (rawIds == null || rawIds.isEmpty()) {
            return List.of();
        }
        Set<Long> unique = new LinkedHashSet<>(rawIds.size());
        for (Long id : rawIds) {
            if (id != null) {
                unique.add(id);
            }
        }
        return new ArrayList<>(unique);
    }

    /** 规范化去重字符串多选列表（过滤空白并保留顺序）。 */
    private static List<String> normalizeStringList(List<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        Set<String> unique = new LinkedHashSet<>(raw.size());
        for (String item : raw) {
            String trimmed = StringUtils.trimToNull(item);
            if (trimmed != null) {
                unique.add(trimmed);
            }
        }
        return new ArrayList<>(unique);
    }

    /** 二值标记空值默认归一化为 0（否）。 */
    private static int defaultFlag(Integer value) {
        return Objects.equals(value, CustomerStatusEnum.FLAG_YES)
                ? CustomerStatusEnum.FLAG_YES
                : CustomerStatusEnum.FLAG_NO;
    }

    /** 按数学数值比较两个可空 BigDecimal 是否相等。 */
    private static boolean decimalEquals(BigDecimal left, BigDecimal right) {
        if (left == null && right == null) {
            return true;
        }
        if (left == null || right == null) {
            return false;
        }
        return left.compareTo(right) == 0;
    }

    /** 转义 LIKE 筛选词中的通配符（反斜杠、百分号、下划线）。 */
    private static String escapeLikeTerm(String raw) {
        String trimmed = StringUtils.trimToNull(raw);
        return trimmed == null ? null : escapeLikeRaw(trimmed);
    }

    /** 转义原始字符串中的 SQL LIKE 通配符。 */
    private static String escapeLikeRaw(String raw) {
        return raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /** 格式化二值标记为中文是/否。 */
    private static String formatFlag(Integer flag) {
        return Objects.equals(flag, CustomerStatusEnum.FLAG_YES) ? LABEL_YES : LABEL_NO;
    }

    /** 格式化整数为字符串，空值返回空串。 */
    private static String formatInteger(Integer value) {
        return value == null ? "" : String.valueOf(value);
    }

    /** 格式化十进制数为无科学计数法字符串，空值返回空串。 */
    private static String formatDecimal(BigDecimal value) {
        return value == null ? "" : value.stripTrailingZeros().toPlainString();
    }

    /** 格式化日期时间为标准年月日时分秒字符串，空值返回空串。 */
    private static String formatDateTime(LocalDateTime value) {
        return value == null ? "" : DateUtil.format(value, DateFormatterEnum.YMD_HMS);
    }

    /** 构造业务异常并在抛出前按规范打印 error 日志。 */
    private static BusinessException businessError(UserErrorCode errorCode, String message, String action, String keyValue) {
        BusinessException exception = new BusinessException(errorCode, message);
        log.error("{} - {}, target: {}", BIZ_NAME, action, keyValue, exception);
        return exception;
    }

    /** 国家地区与币种均为全公司共用。按来源权限批量装配，禁止受限 ID 回退。 */
    private void fillBasicReferences(List<CustomerArchiveVO> rows) {
        if (rows.isEmpty()) return;
        Map<Long, String> regions = Map.of();
        if (fieldAccess.canView("customer", "countryId") && canReadCountry()) {
            Set<Long> ids = rows.stream().map(CustomerArchiveVO::getCountryId)
                    .filter(Objects::nonNull).filter(id -> id != 1L).collect(Collectors.toSet());
            if (!ids.isEmpty()) regions = countries.listByIds(ids).stream()
                    .collect(Collectors.toMap(BasicCountryEntity::getId, BasicCountryEntity::getName));
        }
        Map<Long, String> subjects = Map.of();
        if (fieldAccess.canView("customer", "voucherSubjectId")) {
            Set<Long> ids = rows.stream().map(CustomerArchiveVO::getVoucherSubjectId)
                    .filter(Objects::nonNull).collect(Collectors.toSet());
            if (!ids.isEmpty()) subjects = supply.labels(SupplyKind.Subject, ids);
        }
        Map<Long, String> money = Map.of();
        if (fieldAccess.canView("customer", "defaultCurrencyId")) {
            Set<Long> ids = rows.stream().map(CustomerArchiveVO::getDefaultCurrencyId)
                    .filter(Objects::nonNull).collect(Collectors.toSet());
            if (!ids.isEmpty()) money = currencies.referenceLabels(ids);
        }
        for (CustomerArchiveVO row : rows) {
            row.setCountryName(row.getCountryId() == null ? null : regions.get(row.getCountryId()));
            if (row.getCountryName() == null) row.setCountryId(null);
            row.setVoucherSubjectName(row.getVoucherSubjectId() == null ? null : subjects.get(row.getVoucherSubjectId()));
            if (row.getVoucherSubjectName() == null) row.setVoucherSubjectId(null);
            row.setDefaultCurrencyName(row.getDefaultCurrencyId() == null ? null : money.get(row.getDefaultCurrencyId()));
            if (row.getDefaultCurrencyName() == null) row.setDefaultCurrencyId(null);
        }
    }

    private boolean canReadCountry() {
        return hasOperationPermission("basic:country:query") && fieldAccess.canView("basicCountry", "name");
    }

    /** 新绑与清空均校验来源权限，排除虚拟根节点并防止并发删除。 */
    private void verifyCountry(Long id, boolean submitted) {
        if (!submitted && id == null) return;
        if (!canReadCountry()) throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权引用国家地区");
        if (id != null && (id == 1L || countries.lambdaQuery().eq(BasicCountryEntity::getId, id)
                .last("FOR SHARE").one() == null)) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "请选择有效的国家地区");
        }
    }

    /** 表头过滤和排序也需来源权，防止通过行数试探被隐藏的档案。 */
    private void checkReferenceFilter(String field) {
        if ("warehouseName".equals(field) && (!canReadWarehouse() || !fieldAccess.canView("basicWarehouse", "code")
                || !fieldAccess.canView("basicWarehouse", "name"))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权按默认仓库查询");
        }
        if ("voucherSubjectName".equals(field) && (!fieldAccess.canView("customer", "voucherSubjectId")
                || !supply.readable(SupplyKind.Subject))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权按凭证科目查询");
        }
        if ("countryName".equals(field) && (!fieldAccess.canView("customer", "countryId") || !canReadCountry())) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权按国家地区查询");
        }
        if ("defaultCurrencyName".equals(field) && (!fieldAccess.canView("customer", "defaultCurrencyId")
                || !hasOperationPermission("basic:currency:query") || !fieldAccess.canView("basicCurrency", "code")
                || !fieldAccess.canView("basicCurrency", "name"))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权按默认币种查询");
        }
    }
}

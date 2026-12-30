package com.diluxue.diplus.boot.module.business.customer.service;

import com.diluxue.diplus.boot.module.business.supply.service.SupplyReferences;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;

import com.diluxue.diplus.boot.module.business.basic.country.service.BasicCountryService;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.query.BasicWarehouseQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.BasicWarehouseService;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.dict.dao.DictDao;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictDataEntity;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictEntity;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerAuditStateEnum;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerArchiveDao;
import com.diluxue.diplus.boot.module.business.customer.domain.bo.CustomerPreparedBO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerImportDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.product.brand.dao.ProductBrandDao;
import com.diluxue.diplus.boot.module.business.product.brand.domain.entity.ProductBrandEntity;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 客户档案普通 29 列 Excel 导入编排器。
 *
 * <p>严格对齐固定 29 列表头顺序（兼容旧版 22、24、26 列）；预检期零写库并记录目标客户 ID、
 * 乐观锁版本与预期动作（新增或更新），按行校验实际动作操作权及非空列字段修改权，
 * 全部通过后委托外部代理 {@link CustomerArchiveService#saveImported(List)} 单事务保存。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Slf4j
@Component
public class CustomerArchiveImporter extends AbstractExcelImporter<CustomerImportDTO, CustomerPreparedBO> {

    /** 品牌与主营分类多值拆分正则（兼容中英文逗号与分号）。 */
    private static final String MULTI_VALUE_SPLIT_REGEX = "[,，;；]+";

    /** 每个客户可选择的主营分类数上限。 */
    private static final int CATEGORY_LIMIT = 100;

    /** 每个客户可维护的收货地址数上限。 */
    private static final int ADDRESS_LIMIT = 50;

    /** 每一行收货地址的文字长度上限。 */
    private static final int ADDRESS_LENGTH = 500;

    /** 全量导入地址需同时具备父组及全部明细列的写入权。 */
    private static final List<String> ADDRESS_FIELDS = List.of("addresses", "shippingAddress", "shippingPreferred");

    /** 邮箱基本格式校验正则。 */
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    /** 模板下载默认文件名。 */
    private static final String TEMPLATE_FILE_NAME = "客户档案导入模板.xlsx";

    /** 税率上限值（100%）。 */
    private static final BigDecimal MAX_TAX_RATE = new BigDecimal("100");

    /** 授信额度允许的最大整数位数。 */
    private static final int CREDIT_LIMIT_MAX_INT = 12;

    /** 授信额度允许的最大小数位数。 */
    private static final int CREDIT_LIMIT_MAX_FRACTION = 2;

    /** 百分数比例列允许的最大整数位数。 */
    private static final int RATE_MAX_INT = 6;

    /** 百分数比例列允许的最大小数位数。 */
    private static final int RATE_MAX_FRACTION = 4;

    /** 固定 29 列模板定义，历史模板的前缀顺序保持不变。 */
    private static final List<ExcelImportTemplateColumnBO> TEMPLATE_COLUMNS = List.of(
            ExcelImportTemplateColumnBO.builder().fieldName("code").title("客户编号")
                    .formatDescription("留空按新增自动生成 CU 编号；填写已存在编码时仅更新非空列").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("shortName").title("客户简称").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("salesmanName").title("业务员")
                    .formatDescription("填写当前可见范围内的启用员工姓名").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("name").title("客户全称").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("contactName").title("联系人").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("delayDays").title("交期延后（天）")
                    .formatDescription("填写非负整数").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("contactPhone").title("联系电话").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("address").title("联系地址").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("parentCompanyName").title("总公司")
                    .formatDescription("填写已启用且标记为母公司的客户全称或编码").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("creditLimit").title("授信额度")
                    .formatDescription("非负数字，最多 12 位整数、2 位小数").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("brandNames").title("品牌")
                    .formatDescription("填写当前可见范围内的启用品牌名称，多个用逗号或分号分隔").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("customerGrade").title("客户等级").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("payType").title("付款方式").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("email").title("邮箱地址").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("englishAddress").title("英文联系地址").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("remark").title("备注").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("taxRate").title("税率%")
                    .formatDescription("0~100 百分数数字，如 13，最多 4 位小数").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("fabricWasteRate").title("面料损耗率%")
                    .formatDescription("非负百分数数字，最多 4 位小数").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("accessoryWasteRate").title("辅料损耗率%")
                    .formatDescription("非负百分数数字，最多 4 位小数").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("receivableRate").title("预收比例%")
                    .formatDescription("非负百分数数字，最多 4 位小数").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("receivableDays").title("预收天数")
                    .formatDescription("整数，允许负整数表示提前天数").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("isSubGenMps").title("按子款生成制单")
                    .options(List.of("是", "否"))
                    .formatDescription("填写 是 或 否").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("countryName").title("所属国家地区")
                    .formatDescription("填写档案名称，留空保留原值").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("defaultCurrencyName").title("默认币种")
                    .formatDescription("填写当前有效的唯一编码、名称或编码 · 名称，留空保留原值").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("warehouseName").title("默认仓库")
                    .formatDescription("填写可选仓库的编码、名称或编码 · 名称，留空保留原值").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("voucherSubjectName").title("凭证科目")
                    .formatDescription("已审核的编号、名称或编号 · 名称，留空保留原值").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("mainCategories").title("主营分类")
                    .formatDescription("填写启用的系列名称或值，多个用逗号或分号分隔，最多 100 项").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("shippingAddress").title("收货地址明细")
                    .formatDescription("每行一个，最多 50 行，每行最多 500 字符。填写后整组替换，空白保留").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("shippingPreferred").title("默认收货行号")
                    .formatDescription("填写收货地址单元格内的行号，从 1 开始。须与地址一起填写").build()
    );

    private final CustomerArchiveService customerArchiveService;
    private final CustomerArchiveDao customerArchiveDao;
    private final UserDao userDao;
    private final ProductBrandDao productBrandDao;
    private final BasicCurrencyService currencies;
    private final BasicWarehouseService warehouseService;
    private final SupplyReferences supply;
    private final BasicCountryService countries;
    private final DictDao dictDao;
    private final DictDataDao dictDataDao;
    private final DataScopeOperations dataScopeOperations;
    private final FieldAccess fieldAccess;

    /**
     * 构造客户档案 29 列普通导入器。
     *
     * <p>执行流程：步骤一 -> 向父类传递 Jakarta Validator -> 步骤二 -> 保存服务、DAO、字典只读 DAO、数据范围与字段权限依赖。</p>
     *
     * @param validator              Jakarta 参数校验器
     * @param customerArchiveService 客户档案外部事务保存代理服务
     * @param customerArchiveDao     客户档案只读 DAO
     * @param userDao                系统用户只读 DAO
     * @param productBrandDao        品牌档案只读 DAO
     * @param dictDao                字典目录只读 DAO
     * @param dictDataDao            字典项只读 DAO
     * @param dataScopeOperations    数据权限查询增强器
     * @param fieldAccess            字段权限注册表
     * @param countries              国家地区来源
     * @param currencies             币种来源
     * @param warehouseService       默认仓库候选
     * @param supply                 凭证科目来源
     */
    public CustomerArchiveImporter(Validator validator,
                                   CustomerArchiveService customerArchiveService,
                                   CustomerArchiveDao customerArchiveDao,
                                   UserDao userDao,
                                   ProductBrandDao productBrandDao,
                                   DictDao dictDao,
                                   DictDataDao dictDataDao,
                                   DataScopeOperations dataScopeOperations,
                                   FieldAccess fieldAccess, BasicCountryService countries, BasicCurrencyService currencies,
                                   BasicWarehouseService warehouseService, SupplyReferences supply) {
        super(validator);
        this.customerArchiveService = customerArchiveService;
        this.customerArchiveDao = customerArchiveDao;
        this.userDao = userDao;
        this.productBrandDao = productBrandDao;
        this.dictDao = dictDao;
        this.dictDataDao = dictDataDao;
        this.dataScopeOperations = dataScopeOperations;
        this.fieldAccess = fieldAccess;
        this.currencies = currencies;
        this.warehouseService = warehouseService;
        this.supply = supply;
        this.countries = countries;
    }

    /**
     * 返回普通导入原始字符串 DTO 类型。
     *
     * <p>执行流程：步骤一 -> 返回 {@link CustomerImportDTO} 类字面量。</p>
     *
     * @return 导入输入 DTO 类
     */
    @Override
    protected Class<CustomerImportDTO> inputType() {
        return CustomerImportDTO.class;
    }

    /**
     * 返回固定 29 列模板定义。
     *
     * <p>执行流程：步骤一 -> 返回不可变 29 列模板元数据列表。</p>
     *
     * @return 有序列定义列表
     */
    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        return TEMPLATE_COLUMNS;
    }

    /**
     * 返回模板下载文件名。
     *
     * <p>执行流程：步骤一 -> 返回客户档案模板带后缀文件名。</p>
     *
     * @return 模板文件名
     */
    @Override
    protected String templateFileName() {
        return TEMPLATE_FILE_NAME;
    }

    /**
     * 返回客户档案导入专属填写说明。
     *
     * <p>执行流程：步骤一 -> 返回编码增改规则、空白不覆盖、范围与数值精度说明。</p>
     *
     * @return 填写说明列表
     */
    @Override
    protected List<String> templateInstructions() {
        return List.of(
                "「客户全称」为唯一必填项；「客户编号」留空时按新增在写入事务内自动生成 CU 编号，填写已存在编号时仅更新非空列，空白列保留原值。",
                "已业务审核客户禁止导入覆盖；加工厂生成的客户禁止通过导入修改客户全称；批内编码、名称均不得重复。",
                "「业务员」与「品牌」仅能匹配当前账号可见数据范围内的启用记录；「总公司」须匹配启用且已标记为母公司的客户。",
                "「收货地址明细」在同一单元格内换行，不允许空行或重复地址。有地址动态列数据时请在客户详情中逐行修改。",
                "金额与比例按精确十进制校验，超精度或负数直接报错；仅「预收天数」允许负整数。"
        );
    }

    /**
     * 每次下载模板、上传文件或修正重传前复核当前登录会话有效性。
     *
     * <p>执行流程：步骤一 -> 调用 RequestUtil.verifyCurrentSession 核验当前登录态未失效。</p>
     */
    @Override
    protected void checkAccess() {
        RequestUtil.verifyCurrentSession();
    }

    /**
     * 无写入地执行客户档案 29 列整批预检，返回与输入等长的准备对象列表。
     *
     * <p>执行流程：步骤一 -> 统计批内非空编码与名称并标出全部重复行 ->
     * 步骤二 -> 只读加载现有有效客户最小列、范围内启用业务员与范围内启用品牌 ->
     * 步骤三 -> 逐行判定新增/更新动作、校验对应操作权与非空列字段修改权（缺权直抛 30005） ->
     * 步骤四 -> 逐行校验唯一性（防跨行名称互换）、状态锁、母公司、业务员、品牌、主营分类、地址、数值精度与布尔列 ->
     * 步骤五 -> 组装 CustomerPreparedBO（含匹配 ID、预期版本与预期动作）并返回。</p>
     *
     * @param rows   全量原始输入行列表
     * @param errors 本轮字段级错误收集器
     * @return 与输入等长的准备对象列表
     */
    @Override
    protected List<CustomerPreparedBO> validateAndConvert(List<ExcelImportRowDTO<CustomerImportDTO>> rows,
                                                          ExcelImportErrors errors) {
        // 1. 收集批内非空编码、名称、业务员姓名、品牌名称及是否涉及字典列
        Map<String, List<Integer>> codeRows = new LinkedHashMap<>();
        Map<String, List<Integer>> nameRows = new LinkedHashMap<>();
        Set<String> salesmanNames = new LinkedHashSet<>();
        Set<String> brandNamesSet = new LinkedHashSet<>();
        boolean hasCustomerGradeInput = false;
        boolean hasPayTypeInput = false;
        for (ExcelImportRowDTO<CustomerImportDTO> row : rows) {
            CustomerImportDTO data = row.getData();
            String code = StringUtils.trimToNull(data.getCode());
            String name = StringUtils.trimToNull(data.getName());
            if (code != null) {
                codeRows.computeIfAbsent(code, ignored -> new ArrayList<>()).add(row.getRowNumber());
            }
            if (name != null) {
                nameRows.computeIfAbsent(name, ignored -> new ArrayList<>()).add(row.getRowNumber());
            }
            String salesman = StringUtils.trimToNull(data.getSalesmanName());
            if (salesman != null) {
                salesmanNames.add(salesman);
            }
            for (String brandToken : splitMultiValues(data.getBrandNames())) {
                brandNamesSet.add(brandToken);
            }
            if (StringUtils.isNotBlank(data.getCustomerGrade())) {
                hasCustomerGradeInput = true;
            }
            if (StringUtils.isNotBlank(data.getPayType())) {
                hasPayTypeInput = true;
            }
        }
        markBatchDuplicates(codeRows, "code", "客户编号在本次导入中重复", errors);
        markBatchDuplicates(nameRows, "name", "客户全称在本次导入中重复", errors);

        // 按需只读加载启用的客户等级与付款方式字典有效项（支持按项值或显示名匹配并归一为项值）
        Map<String, String> validCustomerGradeMap = hasCustomerGradeInput
                ? loadEnabledDictValueMap(CustomerStatusEnum.DICT_CUSTOMER_GRADE) : Map.of();
        Map<String, String> validPayTypeMap = hasPayTypeInput
                ? loadEnabledDictValueMap(CustomerStatusEnum.DICT_PAY_TYPE) : Map.of();

        // 2. 只读加载全部有效客户最小列与已绑定加工厂的客户集合，用于定位更新目标、名称查重与总公司匹配
        List<CustomerArchiveEntity> existingCustomers = customerArchiveDao.selectList(
                Wrappers.lambdaQuery(CustomerArchiveEntity.class)
                        .select(CustomerArchiveEntity::getId,
                                CustomerArchiveEntity::getCode,
                                CustomerArchiveEntity::getName,
                                CustomerArchiveEntity::getIsParentCompany,
                                CustomerArchiveEntity::getStatus,
                                CustomerArchiveEntity::getCheckState,
                                CustomerArchiveEntity::getSourceTenantId,
                                CustomerArchiveEntity::getSourceId,
                                CustomerArchiveEntity::getVersion));
        List<Long> boundIds = customerArchiveDao.selectAllBoundCustomerIds();
        Set<Long> boundCustomerIds = boundIds == null ? Set.of() : new HashSet<>(boundIds);
        Map<String, CustomerArchiveEntity> existingByCode = new HashMap<>(existingCustomers.size());
        Map<String, CustomerArchiveEntity> existingByName = new HashMap<>(existingCustomers.size());
        for (CustomerArchiveEntity entity : existingCustomers) {
            if (entity.getCode() != null) {
                existingByCode.put(entity.getCode(), entity);
            }
            if (entity.getName() != null) {
                existingByName.put(entity.getName(), entity);
            }
        }

        // 3. 按当前操作者操作权、数据范围与字段查看权预查启用业务员与启用品牌
        Map<String, UserEntity> uniqueSalesmanByName = new HashMap<>();
        Set<String> duplicateSalesmanNames = new LinkedHashSet<>();
        boolean hasSalesmanOpPerm = hasOperationPermission(CustomerStatusEnum.PERM_SYSTEM_USER_QUERY);
        boolean canResolveSalesman = !salesmanNames.isEmpty()
                && hasSalesmanOpPerm
                && fieldAccess.canView(CustomerStatusEnum.RESOURCE_SYSTEM_USER, "realName")
                && fieldAccess.canView(CustomerStatusEnum.RESOURCE_SYSTEM_USER, "departmentId")
                && fieldAccess.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, "salesmanDepartmentId");
        if (canResolveSalesman) {
            loadEnabledSalesmenInScope(salesmanNames, uniqueSalesmanByName, duplicateSalesmanNames);
        }

        Map<String, ProductBrandEntity> uniqueBrandByName = new HashMap<>();
        Set<String> duplicateBrandNames = new LinkedHashSet<>();
        boolean hasBrandOpPerm = hasOperationPermission(CustomerStatusEnum.PERM_PRODUCT_BRAND_QUERY);
        boolean canResolveBrand = !brandNamesSet.isEmpty()
                && hasBrandOpPerm
                && fieldAccess.canView(CustomerStatusEnum.RESOURCE_PRODUCT_BRAND, "name");
        if (canResolveBrand) {
            loadEnabledBrandsInScope(brandNamesSet, uniqueBrandByName, duplicateBrandNames);
        }

        // 4. 逐行校验权限、状态锁、唯一性、关联档案与数值精度
        Map<String, Long> regions = null;
        Map<String, Long> money = null;
        Map<String, Long> warehouses = null;
        Map<String, Long> subjects = null;
        // 首行具备权限的非空主营分类触发字典查询，后续整批复用。
        Map<String, String> categories = null;
        List<CustomerPreparedBO> prepared = new ArrayList<>(rows.size());
        for (ExcelImportRowDTO<CustomerImportDTO> row : rows) {
            Integer rowNumber = row.getRowNumber();
            CustomerImportDTO data = row.getData();
            String code = StringUtils.trimToNull(data.getCode());
            String name = StringUtils.trimToNull(data.getName());

            CustomerArchiveEntity existing = code != null ? existingByCode.get(code) : null;
            boolean updateMode = existing != null;

            // 按行实际动作校验新建或编辑操作权（缺权直接抛 30005）
            requireOperationPermission(
                    updateMode ? CustomerStatusEnum.PERM_UPDATE : CustomerStatusEnum.PERM_CREATE,
                    updateMode ? "缺少客户档案编辑操作权限，无法更新既有客户" : "缺少客户档案新建操作权限，无法新增客户");

            // 收集并校验本行实际非空写入列的字段修改权（缺权直接抛 30005）
            Set<String> touchedFields = collectAndRequireTouchedFieldPermissions(data, existing, updateMode);

            CustomerPreparedBO bo = new CustomerPreparedBO();
            bo.setRowNumber(rowNumber);
            bo.setUpdateMode(updateMode);
            if (StringUtils.isNotBlank(data.getCountryName())) {
                if (!hasOperationPermission("basic:country:query") || !fieldAccess.canView("basicCountry", "name")) {
                    throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权引用国家地区");
                }
                if (regions == null) regions = indexReferences(countries.queryOptions(), false);
                bo.setCountryId(resolveReference(regions, data.getCountryName(), "countryName", rowNumber, errors));
            }
            if (StringUtils.isNotBlank(data.getDefaultCurrencyName())) {
                if (!hasOperationPermission("basic:currency:query") || !fieldAccess.canView("basicCurrency", "code")
                        || !fieldAccess.canView("basicCurrency", "name")) {
                    throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权引用默认币种");
                }
                if (money == null) money = indexReferences(currencies.importOptions(), true);
                bo.setDefaultCurrencyId(resolveReference(money, data.getDefaultCurrencyName(), "defaultCurrencyName", rowNumber, errors));
            }
            if (StringUtils.isNotBlank(data.getWarehouseName())) {
                if (warehouses == null) warehouses = warehouseOptions();
                bo.setWarehouseId(resolveReference(warehouses, data.getWarehouseName(), "warehouseName", rowNumber, errors));
            }
            if (StringUtils.isNotBlank(data.getVoucherSubjectName())) {
                if (subjects == null) subjects = indexReferences(supply.options(SupplyKind.Subject), true);
                bo.setVoucherSubjectId(resolveReference(subjects, data.getVoucherSubjectName(), "voucherSubjectName", rowNumber, errors));
            }
            // 只有非空列才参与整组替换，旧模板和空白不会清空原档案。
            if (StringUtils.isNotBlank(data.getMainCategories())) {
                if (categories == null) {
                    // 仅从已启用的系列字典解析名称与值。
                    categories = loadEnabledDictValueMap(CustomerStatusEnum.DICT_MAIN_CATEGORY);
                }
                // 保持分类顺序，错误收集到本行的主营分类单元格。
                bo.setMainCategories(resolveCategories(data.getMainCategories(), categories, rowNumber, errors));
            }
            // 按同一单元格内的实际行号解释默认地址，避免默认项指向另一条地址。
            prepareAddresses(data, bo, errors);
            bo.setCode(code);
            bo.setName(name);
            bo.setTouchedFields(touchedFields);

            if (updateMode) {
                bo.setTargetId(existing.getId());
                bo.setExpectedVersion(existing.getVersion());
                // 本地人员按客户修改权限导入，开放应用不可借表格改写其他来源。
                if (PartnerArchiveService.blocksOpenWrite(existing.getSourceTenantId(), existing.getSourceId())) {
                    errors.add(rowNumber, "code", "开放应用不能对外部客户导入覆盖");
                }
                if (Objects.equals(existing.getCheckState(), CustomerAuditStateEnum.CHECKED.getValue())) {
                    errors.add(rowNumber, "code", "客户已通过业务审核，不允许导入覆盖");
                }
                if (boundCustomerIds.contains(existing.getId())
                        && name != null && !Objects.equals(existing.getName(), name)) {
                    errors.add(rowNumber, "name", "加工厂生成的客户不允许通过导入修改客户全称");
                }
            }

            // 名称唯一性校验（直接对照数据库现有名，自然拦截跨行名称互换冲突）
            if (name != null) {
                CustomerArchiveEntity nameOwner = existingByName.get(name);
                if (nameOwner != null && (!updateMode || !Objects.equals(nameOwner.getId(), existing.getId()))) {
                    errors.add(rowNumber, "name", "客户全称已被其他客户占用");
                }
            }

            // 普通文本列与字典列规范化（客户等级与付款方式严格校验启用字典项并归一为项值）
            bo.setShortName(StringUtils.trimToNull(data.getShortName()));
            bo.setContactName(StringUtils.trimToNull(data.getContactName()));
            bo.setContactPhone(StringUtils.trimToNull(data.getContactPhone()));
            bo.setAddress(StringUtils.trimToNull(data.getAddress()));
            bo.setCustomerGrade(resolveDictValue(data.getCustomerGrade(), validCustomerGradeMap,
                    rowNumber, "customerGrade", "客户等级", errors));
            bo.setPayType(resolveDictValue(data.getPayType(), validPayTypeMap,
                    rowNumber, "payType", "付款方式", errors));
            String email = StringUtils.trimToNull(data.getEmail());
            if (email != null && !EMAIL_PATTERN.matcher(email).matches()) {
                errors.add(rowNumber, "email", "邮箱地址格式不正确");
            }
            bo.setEmail(email);
            bo.setEnglishAddress(StringUtils.trimToNull(data.getEnglishAddress()));
            bo.setRemark(StringUtils.trimToNull(data.getRemark()));

            // 业务员解析（遵循 system:user:query、部门双字段权、USER 范围、启用态与姓名唯一）
            String salesmanRaw = StringUtils.trimToNull(data.getSalesmanName());
            if (salesmanRaw != null) {
                requireOperationPermission(CustomerStatusEnum.PERM_SYSTEM_USER_QUERY, "缺少系统用户查询权限，无法导入业务员");
                if (!canResolveSalesman) {
                    errors.add(rowNumber, "salesmanName", "缺少系统用户姓名或业务部门查看权限，无法解析业务员");
                } else if (duplicateSalesmanNames.contains(salesmanRaw)) {
                    errors.add(rowNumber, "salesmanName", "业务员姓名在当前范围内存在重名，无法唯一匹配");
                } else {
                    UserEntity user = uniqueSalesmanByName.get(salesmanRaw);
                    if (user == null) {
                        errors.add(rowNumber, "salesmanName", "业务员不存在、已停用或超出当前用户数据范围");
                    } else {
                        bo.setSalesmanUserId(user.getId());
                        bo.setSalesmanDepartmentId(user.getDepartmentId());
                    }
                }
            }

            // 总公司解析（优先精确匹配客户全称，其次精确匹配客户编码）
            String parentRaw = StringUtils.trimToNull(data.getParentCompanyName());
            if (parentRaw != null) {
                CustomerArchiveEntity parent = existingByName.get(parentRaw);
                if (parent == null) {
                    parent = existingByCode.get(parentRaw);
                }
                if (parent == null) {
                    errors.add(rowNumber, "parentCompanyName", "所填总公司不存在");
                } else if (!Objects.equals(parent.getStatus(), CustomerStatusEnum.ENABLED.getValue())) {
                    errors.add(rowNumber, "parentCompanyName", "所填总公司已停用，不可关联");
                } else if (!Objects.equals(parent.getIsParentCompany(), CustomerStatusEnum.FLAG_YES)) {
                    errors.add(rowNumber, "parentCompanyName", "所填客户未标记为母公司，不可作为总公司");
                } else if (updateMode && Objects.equals(parent.getId(), existing.getId())) {
                    errors.add(rowNumber, "parentCompanyName", "总公司不能选择客户自身");
                } else if (updateMode && Objects.equals(existing.getIsParentCompany(), CustomerStatusEnum.FLAG_YES)) {
                    errors.add(rowNumber, "parentCompanyName", "当前客户为母公司，不允许设置总公司");
                } else {
                    bo.setParentCompanyId(parent.getId());
                }
            }

            // 品牌解析（有序多选，遵循 product:brand:query、PRODUCT_BRAND 范围、启用态与品牌名称查看权）
            List<String> brandTokens = splitMultiValues(data.getBrandNames());
            if (!brandTokens.isEmpty()) {
                requireOperationPermission(CustomerStatusEnum.PERM_PRODUCT_BRAND_QUERY, "缺少品牌查询权限，无法导入品牌");
                if (!canResolveBrand) {
                    errors.add(rowNumber, "brandNames", "缺少品牌名称查看权限，无法解析品牌");
                } else {
                    List<Long> resolvedBrandIds = new ArrayList<>(brandTokens.size());
                    for (String token : brandTokens) {
                        if (duplicateBrandNames.contains(token)) {
                            errors.add(rowNumber, "brandNames", "品牌「" + token + "」在当前范围内存在重名，无法唯一匹配");
                        } else {
                            ProductBrandEntity brand = uniqueBrandByName.get(token);
                            if (brand == null) {
                                errors.add(rowNumber, "brandNames", "品牌「" + token + "」不存在、已停用或超出当前品牌数据范围");
                            } else {
                                resolvedBrandIds.add(brand.getId());
                            }
                        }
                    }
                    bo.setBrandIds(resolvedBrandIds);
                }
            }

            // 数值、比例与布尔列严格解析（不静默截断）
            bo.setDelayDays(parseNonNegativeInteger(data.getDelayDays(), rowNumber, "delayDays", "交期延后（天）", errors));
            bo.setCreditLimit(parseNonNegativeDecimal(data.getCreditLimit(), CREDIT_LIMIT_MAX_INT, CREDIT_LIMIT_MAX_FRACTION,
                    null, rowNumber, "creditLimit", "授信额度", errors));
            bo.setTaxRate(parseNonNegativeDecimal(data.getTaxRate(), RATE_MAX_INT, RATE_MAX_FRACTION,
                    MAX_TAX_RATE, rowNumber, "taxRate", "税率%", errors));
            bo.setFabricWasteRate(parseNonNegativeDecimal(data.getFabricWasteRate(), RATE_MAX_INT, RATE_MAX_FRACTION,
                    null, rowNumber, "fabricWasteRate", "面料损耗率%", errors));
            bo.setAccessoryWasteRate(parseNonNegativeDecimal(data.getAccessoryWasteRate(), RATE_MAX_INT, RATE_MAX_FRACTION,
                    null, rowNumber, "accessoryWasteRate", "辅料损耗率%", errors));
            bo.setReceivableRate(parseNonNegativeDecimal(data.getReceivableRate(), RATE_MAX_INT, RATE_MAX_FRACTION,
                    null, rowNumber, "receivableRate", "预收比例%", errors));
            bo.setReceivableDays(parseSignedInteger(data.getReceivableDays(), rowNumber, "receivableDays", "预收天数", errors));
            bo.setIsSubGenMps(parseYesNoFlag(data.getIsSubGenMps(), rowNumber, "isSubGenMps", "按子款生成制单", errors));

            prepared.add(bo);
        }
        return prepared;
    }

    /**
     * 委托客户档案服务在单个本地事务中整批提交导入结果。
     *
     * <p>执行流程：步骤一 -> 调用经 Spring 代理的 {@link CustomerArchiveService#saveImported(List)}。</p>
     *
     * @param prepared 已校验通过的全部准备对象
     */
    @Override
    protected void save(List<CustomerPreparedBO> prepared) {
        customerArchiveService.saveImported(prepared);
    }

    /**
     * 收集当前导入行实际非空写入的字段权限标识并逐项校验修改权（缺权直接抛出 30005）。
     *
     * <p>执行流程：步骤一 -> 逐列判断是否非空写入并加入集合（新增行非空编码验 code，更新行定位编码不改码不验 code，更新行仅改名验 name） ->
     * 步骤二 -> 逐项调用 fieldAccess.requireEdit 并返回集合。</p>
     *
     * @param data       原始导入行数据
     * @param existing   更新行命中的既有客户，新增行为 {@code null}
     * @param updateMode 是否为更新行
     * @return 本行实际触达的字段权限标识集合
     */
    private Set<String> collectAndRequireTouchedFieldPermissions(CustomerImportDTO data,
                                                                 CustomerArchiveEntity existing,
                                                                 boolean updateMode) {
        Set<String> touched = new LinkedHashSet<>();
        if (StringUtils.isNotBlank(data.getCountryName())) touched.add("countryId");
        if (StringUtils.isNotBlank(data.getDefaultCurrencyName())) touched.add("defaultCurrencyId");
        if (StringUtils.isNotBlank(data.getWarehouseName())) touched.add("warehouseId");
        if (StringUtils.isNotBlank(data.getVoucherSubjectName())) touched.add("voucherSubjectId");
        // 非空分类与地址必须在解析前完成整组权限校验，保存事务复用同一键集。
        if (StringUtils.isNotBlank(data.getMainCategories())) {
            touched.add("mainCategories");
        }
        if (StringUtils.isNotBlank(data.getShippingAddress()) || StringUtils.isNotBlank(data.getShippingPreferred())) {
            touched.addAll(ADDRESS_FIELDS);
        }
        if (!updateMode && StringUtils.isNotBlank(data.getCode())) {
            touched.add("code");
        }
        String normalizedName = StringUtils.trimToNull(data.getName());
        if (normalizedName != null && (!updateMode || !Objects.equals(existing.getName(), normalizedName))) {
            touched.add("name");
        }
        if (StringUtils.isNotBlank(data.getShortName())) {
            touched.add("shortName");
        }
        if (StringUtils.isNotBlank(data.getSalesmanName())) {
            touched.add("salesmanUserId");
        }
        if (StringUtils.isNotBlank(data.getContactName())) {
            touched.add("contactName");
        }
        if (StringUtils.isNotBlank(data.getDelayDays())) {
            touched.add("delayDays");
        }
        if (StringUtils.isNotBlank(data.getContactPhone())) {
            touched.add("contactPhone");
        }
        if (StringUtils.isNotBlank(data.getAddress())) {
            touched.add("address");
        }
        if (StringUtils.isNotBlank(data.getParentCompanyName())) {
            touched.add("parentCompanyId");
        }
        if (StringUtils.isNotBlank(data.getCreditLimit())) {
            touched.add("creditLimit");
        }
        if (StringUtils.isNotBlank(data.getBrandNames())) {
            touched.add("brandIds");
        }
        if (StringUtils.isNotBlank(data.getCustomerGrade())) {
            touched.add("customerGrade");
        }
        if (StringUtils.isNotBlank(data.getPayType())) {
            touched.add("payType");
        }
        if (StringUtils.isNotBlank(data.getEmail())) {
            touched.add("email");
        }
        if (StringUtils.isNotBlank(data.getEnglishAddress())) {
            touched.add("englishAddress");
        }
        if (StringUtils.isNotBlank(data.getRemark())) {
            touched.add("remark");
        }
        if (StringUtils.isNotBlank(data.getTaxRate())) {
            touched.add("taxRate");
        }
        if (StringUtils.isNotBlank(data.getFabricWasteRate())) {
            touched.add("fabricWasteRate");
        }
        if (StringUtils.isNotBlank(data.getAccessoryWasteRate())) {
            touched.add("accessoryWasteRate");
        }
        if (StringUtils.isNotBlank(data.getReceivableRate())) {
            touched.add("receivableRate");
        }
        if (StringUtils.isNotBlank(data.getReceivableDays())) {
            touched.add("receivableDays");
        }
        if (StringUtils.isNotBlank(data.getIsSubGenMps())) {
            touched.add("isSubGenMps");
        }
        for (String fieldCode : touched) {
            fieldAccess.requireEdit(writeResource(fieldCode, updateMode), fieldCode);
        }
        return touched;
    }

    /** 按 USER 数据范围加载当前导入涉及的启用态员工并识别重名。 */
    private void loadEnabledSalesmenInScope(Set<String> salesmanNames,
                                            Map<String, UserEntity> uniqueByName,
                                            Set<String> duplicateNames) {
        LambdaQueryWrapper<UserEntity> wrapper = Wrappers.lambdaQuery(UserEntity.class)
                .select(UserEntity::getId, UserEntity::getRealName, UserEntity::getDepartmentId)
                .in(UserEntity::getRealName, salesmanNames)
                .eq(UserEntity::getDisabledFlag, false)
                .eq(UserEntity::getDeleted, DeletedEnum.NOT_DELETED.getValue());
        List<UserEntity> users = userDao.selectList(dataScopeOperations.query(
                wrapper, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId));
        for (UserEntity user : users) {
            String realName = StringUtils.trimToNull(user.getRealName());
            if (realName == null) {
                continue;
            }
            if (uniqueByName.containsKey(realName)) {
                duplicateNames.add(realName);
            } else {
                uniqueByName.put(realName, user);
            }
        }
    }

    /** 按 PRODUCT_BRAND 数据范围加载当前导入涉及的启用态品牌并识别重名。 */
    private void loadEnabledBrandsInScope(Set<String> brandNames,
                                          Map<String, ProductBrandEntity> uniqueByName,
                                          Set<String> duplicateNames) {
        LambdaQueryWrapper<ProductBrandEntity> wrapper = Wrappers.lambdaQuery(ProductBrandEntity.class)
                .select(ProductBrandEntity::getId, ProductBrandEntity::getName)
                .in(ProductBrandEntity::getName, brandNames)
                .eq(ProductBrandEntity::getDisabledFlag, false);
        List<ProductBrandEntity> brands = productBrandDao.selectList(
                dataScopeOperations.query(wrapper, DataScopeTypeEnum.PRODUCT_BRAND, ProductBrandEntity::getDepartmentId));
        for (ProductBrandEntity brand : brands) {
            String name = StringUtils.trimToNull(brand.getName());
            if (name == null) {
                continue;
            }
            if (uniqueByName.containsKey(name)) {
                duplicateNames.add(name);
            } else {
                uniqueByName.put(name, brand);
            }
        }
    }

    /** 解析非负整数文本。 */
    private static Integer parseNonNegativeInteger(String raw, Integer rowNumber, String field, String label, ExcelImportErrors errors) {
        String trimmed = StringUtils.trimToNull(raw);
        if (trimmed == null) {
            return null;
        }
        try {
            int value = Integer.parseInt(trimmed);
            if (value < 0) {
                errors.add(rowNumber, field, label + "不能小于 0");
                return null;
            }
            return value;
        } catch (NumberFormatException ex) {
            errors.add(rowNumber, field, label + "必须为非负整数");
            return null;
        }
    }

    /** 解析允许负值的有符号整数文本。 */
    private static Integer parseSignedInteger(String raw, Integer rowNumber, String field, String label, ExcelImportErrors errors) {
        String trimmed = StringUtils.trimToNull(raw);
        if (trimmed == null) {
            return null;
        }
        try {
            return Integer.parseInt(trimmed);
        } catch (NumberFormatException ex) {
            errors.add(rowNumber, field, label + "必须为整数");
            return null;
        }
    }

    /** 严格解析非负十进制数并校验整数位数、小数位数及可选上限，超精度拒绝不截断。 */
    private static BigDecimal parseNonNegativeDecimal(String raw,
                                                      int maxIntDigits,
                                                      int maxFractionDigits,
                                                      BigDecimal maxValue,
                                                      Integer rowNumber,
                                                      String field,
                                                      String label,
                                                      ExcelImportErrors errors) {
        String trimmed = StringUtils.trimToNull(raw);
        if (trimmed == null) {
            return null;
        }
        try {
            BigDecimal value = new BigDecimal(trimmed);
            if (value.compareTo(BigDecimal.ZERO) < 0) {
                errors.add(rowNumber, field, label + "不能小于 0");
                return null;
            }
            if (maxValue != null && value.compareTo(maxValue) > 0) {
                errors.add(rowNumber, field, label + "不能大于 " + maxValue.toPlainString());
                return null;
            }
            BigDecimal stripped = value.stripTrailingZeros();
            int scale = Math.max(0, stripped.scale());
            int intDigits = stripped.precision() - stripped.scale();
            if (intDigits > maxIntDigits || scale > maxFractionDigits) {
                errors.add(rowNumber, field, label + "最多 " + maxIntDigits + " 位整数且 " + maxFractionDigits + " 位小数");
                return null;
            }
            return value;
        } catch (NumberFormatException ex) {
            errors.add(rowNumber, field, label + "必须为合法十进制数字");
            return null;
        }
    }

    /**
     * 只读加载指定启用字典目录下全部启用字典项映射（支持按 {@code dataValue} 或 {@code dataLabel} 匹配并归一为 {@code dataValue}）。
     *
     * <p>执行流程：步骤一 -> 按字典编码查目录，不存在或停用返回空映射 ->
     * 步骤二 -> 查询启用字典项，优先写入 dataValue 精确映射再补充 dataLabel 映射。</p>
     *
     * @param dictCode 字典编码
     * @return 文本输入到规范字典项值的映射
     */
    private Map<String, String> loadEnabledDictValueMap(String dictCode) {
        DictEntity dict = dictDao.selectByCode(dictCode);
        if (dict == null || Boolean.TRUE.equals(dict.getDisabledFlag())) {
            return Map.of();
        }
        List<DictDataEntity> items = dictDataDao.selectList(Wrappers.lambdaQuery(DictDataEntity.class)
                .select(DictDataEntity::getDataLabel, DictDataEntity::getDataValue)
                .eq(DictDataEntity::getDictId, dict.getId())
                .eq(DictDataEntity::getDisabledFlag, false));
        Map<String, String> valueMap = new HashMap<>(items.size() * 2);
        for (DictDataEntity item : items) {
            String value = StringUtils.trimToNull(item.getDataValue());
            String label = StringUtils.trimToNull(item.getDataLabel());
            if (value == null) {
                continue;
            }
            // 系列允许按值或名称选择；同名异值或名称与其他项值冲突时标记为歧义，拒绝任意选首项。
            if (CustomerStatusEnum.DICT_MAIN_CATEGORY.equals(dictCode)) {
                valueMap.merge(value, value, (left, right) -> left.equals(right) ? left : "");
                if (label != null) {
                    valueMap.merge(label, value, (left, right) -> left.equals(right) ? left : "");
                }
                continue;
            }
            valueMap.put(value, value);
            if (label != null) {
                valueMap.putIfAbsent(label, value);
            }
        }
        return valueMap;
    }

    /**
     * 解析主营分类，保留用户填写的系列顺序。
     * 执行流程：拆分名称或值 -> 缺失或歧义时登记字段错误，否则加入有序集合 -> 检查数量并返回。
     *
     * @param raw 原始分类单元格
     * @param categories 系列名称及值索引
     * @param rowNumber 工作表物理行号
     * @param errors 整批错误，存在错误时不保存
     * @return 去重后的字典值列表
     */
    private static List<String> resolveCategories(String raw, Map<String, String> categories,
                                                  Integer rowNumber, ExcelImportErrors errors) {
        // 同一分类以名称和值重复出现时只保存第一次的位置。
        Set<String> values = new LinkedHashSet<>();
        // 与品牌多选复用中英文分隔符。
        for (String token : splitMultiValues(raw)) {
            // 无匹配、名称歧义和停用项统一拒绝，不回显输入。
            String value = categories.get(token);
            if (StringUtils.isBlank(value)) {
                errors.add(rowNumber, "mainCategories", "主营分类不存在、已停用或名称不唯一，请核对系列字典");
                return List.of();
            }
            // 按实际字典值去重。
            values.add(value);
        }
        // 仅有分隔符的输入不能当作清空指令。
        if (values.isEmpty() || values.size() > CATEGORY_LIMIT) {
            errors.add(rowNumber, "mainCategories", "请填写 1 至 100 项主营分类");
        }
        // 交给业务事务在持久化前复核。
        return List.copyOf(values);
    }

    /**
     * 解析整组收货地址，文本保留原有逗号和分号。
     * 执行流程：空白保留原值 -> 孤立行号报错 -> 非空地址按换行拆分、核对数量与内容 ->
     * 检查默认行范围，错误归集到对应列，整批无错误时才会保存。
     *
     * @param data 原始客户输入
     * @param bo 本次准备对象
     * @param errors 整批校验错误
     */
    private static void prepareAddresses(CustomerImportDTO data, CustomerPreparedBO bo, ExcelImportErrors errors) {
        // 地址和默认行号作为整体输入，禁止脱离地址列表提交行号。
        if (StringUtils.isBlank(data.getShippingAddress())) {
            if (StringUtils.isNotBlank(data.getShippingPreferred())) {
                errors.add(bo.getRowNumber(), "shippingPreferred", "指定默认收货行号时请同时填写收货地址");
                errors.add(bo.getRowNumber(), "shippingAddress", "请补充收货地址或移除默认收货行号");
            }
            return;
        }
        // 按 Excel 换行保留实际行序，行中空白不可压缩以免默认行错位。
        List<String> addresses = data.getShippingAddress().lines().map(String::strip).toList();
        if (addresses.size() > ADDRESS_LIMIT) {
            errors.add(bo.getRowNumber(), "shippingAddress", "收货地址最多 50 行");
        } else if (addresses.stream().anyMatch(line -> line.isEmpty() || line.length() > ADDRESS_LENGTH)) {
            errors.add(bo.getRowNumber(), "shippingAddress", "收货地址不能有空行，每行最多 500 字符");
        } else if (new HashSet<>(addresses).size() != addresses.size()) {
            errors.add(bo.getRowNumber(), "shippingAddress", "收货地址不能重复");
        }
        // 默认地址按单元格内部从 1 开始的行号填写，不能超过本次地址数量。
        Integer preferred = parseNonNegativeInteger(data.getShippingPreferred(), bo.getRowNumber(),
                "shippingPreferred", "默认收货行号", errors);
        if (preferred != null && (preferred < 1 || preferred > addresses.size())) {
            errors.add(bo.getRowNumber(), "shippingPreferred", "默认收货行号从 1 开始且不能超过收货地址行数");
        }
        // 业务服务根据本次地址快照与原记录判定默认项。
        bo.setShippingAddress(addresses);
        bo.setShippingPreferred(preferred);
    }

    /** 校验非空字典输入项是否命中启用字典有效项并归一为项值。 */
    private static String resolveDictValue(String raw,
                                           Map<String, String> validMap,
                                           Integer rowNumber,
                                           String field,
                                           String label,
                                           ExcelImportErrors errors) {
        String trimmed = StringUtils.trimToNull(raw);
        if (trimmed == null) {
            return null;
        }
        String normalized = validMap.get(trimmed);
        if (normalized == null) {
            errors.add(rowNumber, field, label + "「" + trimmed + "」不在有效字典项中");
            return null;
        }
        return normalized;
    }

    /** 解析是/否布尔文本为 0 或 1（严格仅接受「是」或「否」）。 */
    private static Integer parseYesNoFlag(String raw, Integer rowNumber, String field, String label, ExcelImportErrors errors) {
        String trimmed = StringUtils.trimToNull(raw);
        if (trimmed == null) {
            return null;
        }
        if ("是".equals(trimmed)) {
            return CustomerStatusEnum.FLAG_YES;
        }
        if ("否".equals(trimmed)) {
            return CustomerStatusEnum.FLAG_NO;
        }
        errors.add(rowNumber, field, label + "仅支持填写「是」或「否」");
        return null;
    }

    /** 按逗号与分号拆分多值单元格并去重保序。 */
    private static List<String> splitMultiValues(String raw) {
        String trimmed = StringUtils.trimToNull(raw);
        if (trimmed == null) {
            return List.of();
        }
        Set<String> result = new LinkedHashSet<>();
        for (String part : trimmed.split(MULTI_VALUE_SPLIT_REGEX)) {
            String item = StringUtils.trimToNull(part);
            if (item != null) {
                result.add(item);
            }
        }
        return new ArrayList<>(result);
    }

    /** 标注批内重复出现的全部行。 */
    private static void markBatchDuplicates(Map<String, List<Integer>> bucket,
                                            String field,
                                            String reason,
                                            ExcelImportErrors errors) {
        for (List<Integer> rowNumbers : bucket.values()) {
            if (rowNumbers.size() > 1) {
                for (Integer rowNumber : rowNumbers) {
                    errors.add(rowNumber, field, reason);
                }
            }
        }
    }

    /** 校验当前登录用户具备指定操作权。 */
    private static void requireOperationPermission(String permissionCode, String message) {
        if (!hasOperationPermission(permissionCode)) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, message);
        }
    }

    /** 判断当前登录用户是否具备指定操作权限码。 */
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

    /** 接受历史固定表头。执行流程：返回完整的旧版列数集合 -> 交由公共解析器逐列核对前缀。 */
    @Override
    protected Set<Integer> legacyColumnCounts() {
        return Set.of(22, 24, 26);
    }

    /** 导入与正式提交共用写入权。执行流程：新建扩展字段使用独立新增权 -> 其余走原字段修改权。 */
    public static String writeResource(String key, boolean update) {
        // 主营分类、收货地址的父组与子列需逐项区分新增和编辑。
        return !update && ("countryId".equals(key) || "defaultCurrencyId".equals(key) || "voucherSubjectId".equals(key)
                || "mainCategories".equals(key) || ADDRESS_FIELDS.contains(key))
                ? "customerCreate" : CustomerStatusEnum.RESOURCE_CUSTOMER;
    }

    /** 与客户表单使用同一组可见、启用且类型适用的仓库，只按已授权的标签匹配。 */
    private Map<String, Long> warehouseOptions() {
        if (!fieldAccess.canView("basicWarehouse", "code") && !fieldAccess.canView("basicWarehouse", "name")) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权引用默认仓库");
        }
        BasicWarehouseQueryDTO query = new BasicWarehouseQueryDTO();
        query.setPurpose("customer");
        Map<String, Long> index = new HashMap<>();
        for (var row : warehouseService.queryTree(query)) {
            if (row.getCode() != null) indexReference(index, row.getCode(), row.getId());
            if (row.getName() != null) indexReference(index, row.getName(), row.getId());
            if (row.getCode() != null && row.getName() != null) {
                indexReference(index, row.getCode() + " · " + row.getName(), row.getId());
            }
        }
        return index;
    }

    /** 同一个标签对应多个主键时标记冲突，禁止取第一条。 */
    private static void indexReference(Map<String, Long> index, String text, Long id) {
        index.merge(text, id, (a, b) -> a.equals(b) ? a : -1L);
    }

    /** 国家地区按名称匹配，币种、科目还支持编号和组合标签。 */
    private static Map<String, Long> indexReferences(List<SelectOptionVO> rows, boolean composite) {
        Map<String, Long> index = new HashMap<>();
        for (SelectOptionVO row : rows) {
            String text = row.getLabel();
            indexReference(index, text, row.getValue());
            if (composite) {
                for (String key : text.split(" · ", 2)) {
                    indexReference(index, key, row.getValue());
                }
            }
        }
        return index;
    }

    private static Long resolveReference(Map<String, Long> index, String raw, String key,
                                         int line, ExcelImportErrors errors) {
        Long id = index.get(raw.strip());
        if (id != null && id > 0) return id;
        errors.add(line, key, "档案不存在、不在有效期或匹配到多条记录，请核对后重试");
        return null;
    }
}

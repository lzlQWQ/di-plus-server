package com.diluxue.diplus.boot.module.business.partner.supplier.service;

import com.diluxue.diplus.boot.module.business.supply.service.SupplyReferences;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerBasicReferences;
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
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictEntity;
import com.diluxue.diplus.base.module.support.dict.domain.vo.DictDataVO;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerConfigurationVO;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.category.domain.entity.PartnerCategoryEntity;
import com.diluxue.diplus.boot.module.business.partner.category.service.PartnerCategoryService;
import com.diluxue.diplus.boot.module.business.partner.supplier.constant.PartnerSupplierEnum;
import com.diluxue.diplus.boot.module.business.partner.supplier.dao.PartnerSupplierDao;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierImportDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity.PartnerSupplierEntity;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 供应商档案普通 31 列 Excel 导入器。
 *
 * <p>保留旧模板前 25 列顺序，扩展至 31 列；预检阶段只读核查字段格式、批内/库内唯一性、来源与审核锁、
 * 字典项、三级分类路径复用/新建权限冲突及目标字段修改权，无错时委托
 * {@link PartnerSupplierService#saveImported(List)} 经 Spring 代理单事务提交。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Slf4j
@Component
public class PartnerSupplierImporter extends AbstractExcelImporter<PartnerSupplierImportDTO, PartnerSupplierImportDTO> {
    @jakarta.annotation.Resource
    private PartnerBasicReferences basicReferences;

    /** 凭证科目按批次加载已审选项。 */
    @jakarta.annotation.Resource
    private SupplyReferences supply;


    /** 供应商普通 31 列导入模板文件名。 */
    private static final String TEMPLATE_FILE_NAME = "供应商档案导入模板.xlsx";

    /** 税率与票点最大整数位数（对齐 decimal(10,4)）。 */
    private static final int MAX_RATE_INTEGER_DIGITS = 6;

    /** 税率与票点最大小数位数（对齐 decimal(10,4)）。 */
    private static final int MAX_RATE_FRACTION_DIGITS = 4;

    /** 分类编码允许的最大字符长度。 */
    private static final int MAX_CATEGORY_CODE_LENGTH = 64;

    /** 供应商分类新建权限码（补建缺失路径节点时校验）。 */
    private static final String PERM_CATEGORY_CREATE = "partner:supplierCategory:create";

    /** 供应商分类字段权限资源标识。 */
    private static final String RESOURCE_CATEGORY = "partnerSupplierCategory";

    private final PartnerSupplierService partnerSupplierService;
    private final PartnerArchiveService partnerArchiveService;
    private final PartnerCategoryService partnerCategoryService;
    private final PartnerSupplierDao partnerSupplierDao;
    private final DictDao dictDao;
    private final DictDataDao dictDataDao;
    private final FieldAccess fieldAccess;

    /**
     * 构造供应商普通 31 列导入器。
     *
     * <p>执行流程：步骤一 -> 将校验器交给父类 -> 步骤二 -> 保存只读预检与事务保存所需协作服务。</p>
     *
     * @param validator              Jakarta 校验器
     * @param partnerSupplierService 供应商业务服务（事务保存委托代理）
     * @param partnerArchiveService  共用档案服务
     * @param partnerCategoryService 分类树服务
     * @param partnerSupplierDao     供应商扩展表 DAO
     * @param dictDao                字典目录 DAO
     * @param dictDataDao            字典项 DAO
     * @param fieldAccess            字段权限注册表
     */
    public PartnerSupplierImporter(Validator validator,
                                   PartnerSupplierService partnerSupplierService,
                                   PartnerArchiveService partnerArchiveService,
                                   PartnerCategoryService partnerCategoryService,
                                   PartnerSupplierDao partnerSupplierDao,
                                   DictDao dictDao,
                                   DictDataDao dictDataDao,
                                   FieldAccess fieldAccess) {
        super(validator);
        this.partnerSupplierService = partnerSupplierService;
        this.partnerArchiveService = partnerArchiveService;
        this.partnerCategoryService = partnerCategoryService;
        this.partnerSupplierDao = partnerSupplierDao;
        this.dictDao = dictDao;
        this.dictDataDao = dictDataDao;
        this.fieldAccess = fieldAccess;
    }

    /**
     * 返回原始 31 列导入输入 DTO 类型。
     *
     * <p>执行流程：步骤一 -> 返回 {@link PartnerSupplierImportDTO} 类对象。</p>
     *
     * @return 导入输入 DTO 类
     */
    @Override
    protected Class<PartnerSupplierImportDTO> inputType() {
        return PartnerSupplierImportDTO.class;
    }

    /**
     * 返回兼容旧模板的 31 列有序定义。
     *
     * <p>执行流程：步骤一 -> 依次构造 25 个列定义对象并返回不可变列表。</p>
     *
     * @return 31 列有序定义列表
     */
    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        return List.of(
                ExcelImportTemplateColumnBO.builder().fieldName("supplierType").title("类型")
                        .options(List.of("面料", "辅料", "全部"))
                        .formatDescription("必填；面料写1、辅料写2、其他非空写3").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("name").title("名称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("code").title("编码").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("shortName").title("简称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("bankName1").title("开户银行").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("bankAccount1").title("银行账号").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("payee").title("收款人").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("contactPhone").title("联系电话").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("address").title("联系地址").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("remark").title("备注").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("supplierCategory").title("供应商分类").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("firstCategoryName").title("一级分类").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("firstCategoryCode").title("一级分类编码").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("secondCategoryName").title("二级分类").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("secondCategoryCode").title("二级分类编码").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("thirdCategoryName").title("三级分类").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("thirdCategoryCode").title("三级分类编码").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("contactName").title("联系人").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("taxRate").title("税率")
                        .formatDescription("非负数字，百分数，如 13 表示 13%").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("payType").title("付款方式").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("invoiceTax").title("票点")
                        .formatDescription("非负数字，百分数，如 6 表示 6%").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("enterpriseTaxNumber").title("企业税号").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("invoiceType").title("发票类型").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("extendStr1").title("备用字段1").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("deliveryType").title("交货方式").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("exchangeRate").title("汇率").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("orderCompanies").title("接单公司").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("currency").title("币种").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("country").title("国家地区").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("covenantName").title("合同条款").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("voucherSubjectName").title("凭证科目")
                    .formatDescription("已审核科目的编码 · 名称，或唯一名称").build()
        );
    }

    /**
     * 校验当前请求会话有效性。
     *
     * <p>执行流程：步骤一 -> 调用 RequestUtil.verifyCurrentSession 核对登录态。</p>
     */
    @Override
    protected void checkAccess() {
        RequestUtil.verifyCurrentSession();
    }

    /**
     * 返回供应商普通导入模板文件名。
     *
     * <p>执行流程：步骤一 -> 返回固定模板文件名。</p>
     *
     * @return 模板文件名
     */
    @Override
    protected String templateFileName() {
        return TEMPLATE_FILE_NAME;
    }

    /**
     * 返回供应商普通导入模板专属填写说明。
     *
     * <p>执行流程：步骤一 -> 返回类型转换、空白保留与三级分类路径规则说明。</p>
     *
     * @return 补充说明列表
     */
    @Override
    protected List<String> templateInstructions() {
        return List.of(
                "按编码新增或更新既有供应商，新档默认启用，空白单元格不覆盖已有值。",
                "类型填写“面料”存 1、“辅料”存 2，其余非空值统一存 3。",
                "一级/二级/三级分类名称全部填写时按同级同名复用或补建节点并追加至所属分类末尾；任一级留空时不建节点也不改动原有分类。"
        );
    }

    /**
     * 无写入地执行整批 31 列供应商导入预检：权限校验、数值精度、批内/库内查重、来源与审核锁、字典及三级分类路径预检。
     *
     * <p>执行流程：步骤一 -> 读取生效配置、全量有效供应商、字典项与分类树只读快照 ->
     * 步骤二 -> 检查本次填写涉及的实际字段修改权（缺权直接抛出 30005） ->
     * 步骤三 -> 统计批内编码、名称、简称与企业税号重复并标注全部冲突行 ->
     * 步骤四 -> 逐行校验数值格式、更新态来源/审核锁/改名权、库内查重、发票类型字典及三级分类路径 ->
     * 步骤五 -> 返回与输入等量的准备列表（任一行存在错误时父类绝不调用保存）。</p>
     *
     * @param rows   全量原始输入行
     * @param errors 本轮可修正错误集合
     * @return 与输入等量的准备输入列表
     */
    @Override
    protected List<PartnerSupplierImportDTO> validateAndConvert(List<ExcelImportRowDTO<PartnerSupplierImportDTO>> rows,
                                                                ExcelImportErrors errors) {
        // 读取当前企业重名配置，确保导入与表单查重口径完全一致
        PartnerConfigurationVO config = partnerArchiveService.queryConfiguration(PartnerArchiveEnum.SUPPLIER, false);
        boolean allowDuplicateName = Boolean.TRUE.equals(config.getAllowDuplicateName());

        // 一次性只读查询有效供应商主档与扩展快照，避免逐行 N+1 查库
        List<PartnerArchiveEntity> existingArchives = partnerArchiveService.list(
                Wrappers.<PartnerArchiveEntity>lambdaQuery()
                        .eq(PartnerArchiveEntity::getArchiveType, PartnerArchiveEnum.SUPPLIER.getValue()));
        Map<String, PartnerArchiveEntity> archiveByCode = new HashMap<>(existingArchives.size());
        Map<Long, PartnerArchiveEntity> archiveById = new HashMap<>(existingArchives.size());
        for (PartnerArchiveEntity archive : existingArchives) {
            if (archive.getCode() != null) {
                archiveByCode.put(archive.getCode().trim(), archive);
            }
            archiveById.put(archive.getId(), archive);
        }

        List<PartnerSupplierEntity> existingExtensions = partnerSupplierDao.selectList(
                Wrappers.<PartnerSupplierEntity>lambdaQuery());
        Map<Long, PartnerSupplierEntity> extById = new HashMap<>(existingExtensions.size());
        Map<String, Long> taxNumberOwner = new HashMap<>();
        for (PartnerSupplierEntity ext : existingExtensions) {
            extById.put(ext.getId(), ext);
            String normalizedTax = StringUtils.trimToNull(ext.getEnterpriseTaxNumber());
            if (normalizedTax != null && archiveById.containsKey(ext.getId())) {
                taxNumberOwner.put(normalizedTax, ext.getId());
            }
        }

        // 加载启用中的发票类型字典，用于核对导入填写的发票类型
        Map<String, Long> invoiceTypeMap = loadEnabledDictLabelAndValueMap(PartnerSupplierService.DICT_INVOICE_TYPE);

        // 加载供应商分类树快照供三级路径只读预检（不在预检期写库）
        List<PartnerCategoryEntity> existingCategories = partnerCategoryService.list(
                Wrappers.<PartnerCategoryEntity>lambdaQuery()
                        .eq(PartnerCategoryEntity::getCategoryType, PartnerArchiveEnum.SUPPLIER.getValue()));

        // 1. 先检查本次导入实际写入的目标字段修改权，缺权属于授权异常直接抛 30005 阻断整批
        checkBatchFieldPermissions(rows, archiveByCode);

        // 2. 统计批内重复（编码、名称、简称、企业税号）
        Map<String, List<Integer>> codeRows = new HashMap<>();
        Map<String, List<Integer>> nameRows = new HashMap<>();
        Map<String, List<Integer>> shortNameRows = new HashMap<>();
        Map<String, List<Integer>> taxRows = new HashMap<>();

        for (ExcelImportRowDTO<PartnerSupplierImportDTO> row : rows) {
            PartnerSupplierImportDTO data = row.getData();
            String code = StringUtils.trimToNull(data.getCode());
            String name = StringUtils.trimToNull(data.getName());
            String shortName = StringUtils.trimToNull(data.getShortName());
            String taxNumber = StringUtils.trimToNull(data.getEnterpriseTaxNumber());
            if (code != null) {
                codeRows.computeIfAbsent(code, ignored -> new ArrayList<>()).add(row.getRowNumber());
            }
            if (name != null) {
                nameRows.computeIfAbsent(name, ignored -> new ArrayList<>()).add(row.getRowNumber());
            }
            if (shortName != null) {
                shortNameRows.computeIfAbsent(shortName, ignored -> new ArrayList<>()).add(row.getRowNumber());
            }
            if (taxNumber != null) {
                taxRows.computeIfAbsent(taxNumber, ignored -> new ArrayList<>()).add(row.getRowNumber());
            }
        }

        // 标记所有批内重复行
        markDuplicates(codeRows, "code", "编码在本次导入中重复", errors);
        if (!allowDuplicateName) {
            markDuplicates(nameRows, "name", "名称在本次导入中重复", errors);
            markDuplicates(shortNameRows, "shortName", "简称在本次导入中重复", errors);
        }
        markDuplicates(taxRows, "enterpriseTaxNumber", "企业税号在本次导入中重复", errors);

        // 构造三级分类模拟索引（支持校验同批多个新路径之间的重码冲突与同名歧义，且完全不写库）
        CategoryDryRunState categoryState = CategoryDryRunState.from(existingCategories);

        // 3. 逐行校验业务规则与关联状态
        List<PartnerSupplierImportDTO> prepared = new ArrayList<>(rows.size());
        Map<String, Long> subjects = rows.stream().anyMatch(r -> r.getData() != null
                && StringUtils.isNotBlank(r.getData().getVoucherSubjectName()))
                ? supply.subjectIndex(true) : Map.of();
        for (ExcelImportRowDTO<PartnerSupplierImportDTO> row : rows) {
            Integer rowNumber = row.getRowNumber();
            PartnerSupplierImportDTO data = row.getData();
            if (StringUtils.isNotBlank(data.getCurrency()) || StringUtils.isNotBlank(data.getExchangeRate())
                    || StringUtils.isNotBlank(data.getCountry()) || StringUtils.isNotBlank(data.getOrderCompanies())) {
                basicReferences.validateColumns(data, rowNumber, errors);
            }
            String code = StringUtils.trimToNull(data.getCode());
            String name = StringUtils.trimToNull(data.getName());
            String shortName = StringUtils.trimToNull(data.getShortName());
            String taxNumber = StringUtils.trimToNull(data.getEnterpriseTaxNumber());
            String bankAccount1 = StringUtils.trimToNull(data.getBankAccount1());

            PartnerArchiveEntity existingArchive = code == null ? null : archiveByCode.get(code);
            if (StringUtils.isNotBlank(data.getVoucherSubjectName())) {
                fieldAccess.requireEdit(existingArchive == null ? "partnerSupplierCreate" : "partnerSupplier", "voucherSubjectId");
                if (SupplyReferences.resolve(subjects, data.getVoucherSubjectName(), false) == null) {
                    errors.add(rowNumber, "voucherSubjectName", "请填写唯一已审科目，例如“编码 · 名称”");
                }
            }
            if (StringUtils.isNotBlank(data.getCovenantName())) {
                basicReferences.validateCovenant(data, existingArchive != null, rowNumber, errors);
            }
            PartnerSupplierEntity existingExt = existingArchive == null ? null : extById.get(existingArchive.getId());
            Long selfId = existingArchive == null ? null : existingArchive.getId();

            // 更新已有供应商时校验外来来源保护与审核锁
            if (existingArchive != null) {
                if (isExternalSource(existingArchive)) {
                    errors.add(rowNumber, "code", "外企业下发供应商不允许本地导入修改");
                }
                if (existingExt == null) {
                    errors.add(rowNumber, "code", "供应商扩展资料缺失，无法更新");
                } else if (Objects.equals(existingExt.getCheckState(), PartnerSupplierEnum.AUDIT_CHECKED)) {
                    errors.add(rowNumber, "code", "供应商已审核，不允许导入修改");
                }
            }

            // 未允许重名时校验与库中其他有效供应商名称、启用记录非空简称冲突
            if (!allowDuplicateName) {
                validateDbNameAndShortName(rowNumber, selfId, data, existingArchives, errors);
            }

            // 校验企业税号（含账号一组合及税号全局唯一，排除更新自身）
            if (taxNumber != null) {
                Long ownerId = taxNumberOwner.get(taxNumber);
                if (ownerId != null && !Objects.equals(ownerId, selfId)) {
                    PartnerArchiveEntity ownerArchive = archiveById.get(ownerId);
                    if (bankAccount1 != null
                            && ownerArchive != null
                            && bankAccount1.equals(StringUtils.trimToNull(ownerArchive.getBankAccount1()))) {
                        errors.add(rowNumber, "enterpriseTaxNumber", "企业税号与银行账号一组合已被其他供应商占用");
                    } else {
                        errors.add(rowNumber, "enterpriseTaxNumber", "企业税号已存在");
                    }
                }
            }

            // 校验税率与票点数字格式与精度
            validatePercentage(rowNumber, "taxRate", "税率", data.getTaxRate(), errors);
            validatePercentage(rowNumber, "invoiceTax", "票点", data.getInvoiceTax(), errors);

            // 若填写发票类型，需命中启用中的发票类型字典项
            String invoiceType = StringUtils.trimToNull(data.getInvoiceType());
            if (invoiceType != null && !invoiceTypeMap.containsKey(invoiceType)) {
                errors.add(rowNumber, "invoiceType", "发票类型不存在或已停用");
            }

            // 预检一/二/三级分类完整路径（路径不完整时跳过，不建节点不报错）
            validateCategoryPath(rowNumber, data, categoryState, errors);

            prepared.add(data);
        }

        return prepared;
    }

    /**
     * 委托供应商服务在单个可重复读事务中整批落库。
     *
     * <p>执行流程：步骤一 -> 调用经 Spring 代理的 {@link PartnerSupplierService#saveImported(List)}。</p>
     *
     * @param prepared 已校验通过的全部导入行
     */
    @Override
    protected void save(List<PartnerSupplierImportDTO> prepared) {
        partnerSupplierService.saveImported(prepared);
    }

    /**
     * 检查本批导入实际触达的所有目标字段修改权及改名操作权，任一缺失直接抛出 30005。
     *
     * <p>执行流程：步骤一 -> 收集本批存在非空白值的字段映射集合及涉及更新改名的行 ->
     * 步骤二 -> 逐项调用 fieldAccess.requireEdit，涉及改名/简称时另验 partner:supplier:rename。</p>
     *
     * @param rows          全量导入行
     * @param archiveByCode 库内已有供应商按编码索引
     */
    private void checkBatchFieldPermissions(List<ExcelImportRowDTO<PartnerSupplierImportDTO>> rows,
                                            Map<String, PartnerArchiveEntity> archiveByCode) {
        Set<String> touchedFields = new HashSet<>();
        boolean needRenamePermission = false;
        boolean hasNewRow = false;
        boolean hasUpdateRow = false;

        for (ExcelImportRowDTO<PartnerSupplierImportDTO> row : rows) {
            PartnerSupplierImportDTO data = row.getData();
            String code = StringUtils.trimToNull(data.getCode());
            PartnerArchiveEntity existing = code == null ? null : archiveByCode.get(code);
            if (existing == null) {
                hasNewRow = true;
            } else {
                hasUpdateRow = true;
                String incomingName = StringUtils.trimToNull(data.getName());
                if (incomingName != null && !incomingName.equals(StringUtils.trimToNull(existing.getName()))) {
                    needRenamePermission = true;
                }
                String incomingShort = StringUtils.trimToNull(data.getShortName());
                if (incomingShort != null && !incomingShort.equals(StringUtils.trimToNull(existing.getShortName()))) {
                    needRenamePermission = true;
                }
            }
            addIfNotBlank(touchedFields, "supplierType", data.getSupplierType());
            addIfNotBlank(touchedFields, "name", data.getName());
            addIfNotBlank(touchedFields, "code", data.getCode());
            addIfNotBlank(touchedFields, "shortName", data.getShortName());
            addIfNotBlank(touchedFields, "bankName1", data.getBankName1());
            addIfNotBlank(touchedFields, "bankAccount1", data.getBankAccount1());
            addIfNotBlank(touchedFields, "payee", data.getPayee());
            addIfNotBlank(touchedFields, "contactPhone", data.getContactPhone());
            addIfNotBlank(touchedFields, "address", data.getAddress());
            addIfNotBlank(touchedFields, "remark", data.getRemark());
            addIfNotBlank(touchedFields, "supplierCategory", data.getSupplierCategory());
            addIfNotBlank(touchedFields, "contactName", data.getContactName());
            addIfNotBlank(touchedFields, "taxRate", data.getTaxRate());
            addIfNotBlank(touchedFields, "payTypeId", data.getPayType());
            addIfNotBlank(touchedFields, "invoiceTax", data.getInvoiceTax());
            addIfNotBlank(touchedFields, "enterpriseTaxNumber", data.getEnterpriseTaxNumber());
            addIfNotBlank(touchedFields, "invoiceTypeId", data.getInvoiceType());
            addIfNotBlank(touchedFields, "extendStr1", data.getExtendStr1());
            addIfNotBlank(touchedFields, "deliveryType", data.getDeliveryType());
            if (isFullCategoryPath(data)) {
                touchedFields.add("categoryIds");
            }
        }

        // 新增行校验新建操作权与必填核心字段修改权；更新行校验编辑操作权
        if (hasNewRow) {
            if (!hasOperationPermission(PartnerSupplierService.PERM_CREATE)) {
                throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少供应商新建操作权限");
            }
            touchedFields.add("supplierType");
            touchedFields.add("name");
            touchedFields.add("code");
        }
        if (hasUpdateRow && !hasOperationPermission(PartnerSupplierService.PERM_UPDATE)) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少供应商编辑操作权限");
        }
        // 逐项强制核验本次导入触达的目标字段修改权，缺权抛 30005
        for (String fieldCode : touchedFields) {
            fieldAccess.requireEdit(PartnerSupplierService.RESOURCE_SUPPLIER, fieldCode);
        }
        // 更新既有供应商且实际变更名称或简称时另验改名操作权
        if (needRenamePermission && !hasOperationPermission(PartnerSupplierService.PERM_RENAME)) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少供应商改名操作权限");
        }
    }

    /**
     * 只读预检完整三级分类路径：校验同级歧义、同码异项、补建节点权限及编码合法性，绝不写库。
     *
     * <p>执行流程：步骤一 -> 任一级名称为空则直接跳过 ->
     * 步骤二 -> 逐级在模拟分类树中按同级名称匹配；命中多条报歧义，唯一命中核对不撞他项编码 ->
     * 步骤三 -> 未命中时核对供应商分类新建操作权与 code/name 字段修改权、编码长度及全树唯一性并记入模拟状态。</p>
     *
     * @param rowNumber     物理行号
     * @param data          导入行数据
     * @param categoryState 本批只读模拟分类状态
     * @param errors        错误收集器
     */
    private void validateCategoryPath(Integer rowNumber,
                                      PartnerSupplierImportDTO data,
                                      CategoryDryRunState categoryState,
                                      ExcelImportErrors errors) {
        if (!isFullCategoryPath(data)) {
            return;
        }
        String[] names = {
                data.getFirstCategoryName().trim(),
                data.getSecondCategoryName().trim(),
                data.getThirdCategoryName().trim()
        };
        String[] codes = {
                StringUtils.trimToNull(data.getFirstCategoryCode()),
                StringUtils.trimToNull(data.getSecondCategoryCode()),
                StringUtils.trimToNull(data.getThirdCategoryCode())
        };
        String[] nameFields = {"firstCategoryName", "secondCategoryName", "thirdCategoryName"};
        String[] codeFields = {"firstCategoryCode", "secondCategoryCode", "thirdCategoryCode"};

        String parentKey = "ROOT";
        for (int level = 0; level < 3; level++) {
            String levelName = names[level];
            String levelCode = codes[level];
            List<CategoryNode> matched = categoryState.findByParentAndName(parentKey, levelName);
            if (matched.size() > 1) {
                errors.add(rowNumber, nameFields[level], "同级存在多个同名分类，无法唯一匹配");
                return;
            }
            if (matched.size() == 1) {
                CategoryNode node = matched.get(0);
                if (levelCode != null) {
                    CategoryNode byCode = categoryState.findByCode(levelCode);
                    if (byCode != null && !byCode.key.equals(node.key)) {
                        errors.add(rowNumber, codeFields[level], "分类编码已被其他分类占用");
                        return;
                    }
                }
                parentKey = node.key;
                continue;
            }

            // 缺失分类节点需补建时，必须具备供应商分类新建操作权与编码、名称字段修改权；2/3 级节点另验上级分类修改权
            if (!hasOperationPermission(PERM_CATEGORY_CREATE)) {
                throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少供应商分类新建权限，无法自动补建导入分类");
            }
            fieldAccess.requireEdit(RESOURCE_CATEGORY, "code");
            fieldAccess.requireEdit(RESOURCE_CATEGORY, "name");
            if (level > 0) {
                fieldAccess.requireEdit(RESOURCE_CATEGORY, "parentId");
            }

            // 缺编码时按旧规则以本级名称作编码并照常校验长度与整树唯一性
            String effectiveCode = levelCode != null ? levelCode : levelName;
            if (effectiveCode.length() > MAX_CATEGORY_CODE_LENGTH) {
                errors.add(rowNumber, levelCode != null ? codeFields[level] : nameFields[level],
                        "新建分类编码长度不能超过 64 个字符");
                return;
            }
            if (categoryState.findByCode(effectiveCode) != null) {
                errors.add(rowNumber, levelCode != null ? codeFields[level] : nameFields[level],
                        "分类编码已被其他分类占用");
                return;
            }
            CategoryNode virtualNode = categoryState.addVirtual(parentKey, effectiveCode, levelName);
            parentKey = virtualNode.key;
        }
    }

    /**
     * 校验非空百分数字段（税率、票点）格式与精度合法性。
     *
     * <p>执行流程：步骤一 -> 空白跳过 ->
     * 步骤二 -> 解析为 BigDecimal，拒绝负数、非数字或超过 decimal(10,4) 精度的输入。</p>
     *
     * @param rowNumber 物理行号
     * @param field     字段名
     * @param label     中文名
     * @param rawValue  原始单元格文本
     * @param errors    错误收集器
     */
    private void validatePercentage(Integer rowNumber, String field, String label, String rawValue,
                                    ExcelImportErrors errors) {
        String trimmed = StringUtils.trimToNull(rawValue);
        if (trimmed == null) {
            return;
        }
        try {
            BigDecimal value = new BigDecimal(trimmed);
            if (value.compareTo(BigDecimal.ZERO) < 0) {
                errors.add(rowNumber, field, label + "不能小于 0");
                return;
            }
            BigDecimal stripped = value.stripTrailingZeros();
            int fractionDigits = Math.max(0, stripped.scale());
            int integerDigits = stripped.precision() - stripped.scale();
            if (integerDigits > MAX_RATE_INTEGER_DIGITS || fractionDigits > MAX_RATE_FRACTION_DIGITS) {
                errors.add(rowNumber, field, label + "最多 6 位整数和 4 位小数");
            }
        } catch (NumberFormatException ignored) {
            errors.add(rowNumber, field, label + "格式不规范，请填写正常数字格式");
        }
    }

    /**
     * 校验单行与库中其他有效供应商的名称与启用记录非空简称冲突。
     *
     * <p>执行流程：步骤一 -> 提取规范化名称与简称并遍历有效供应商主档跳过自身 ->
     * 步骤二 -> 命中重名或启用记录非空简称重复时登记行错误。</p>
     *
     * @param rowNumber        物理行号
     * @param selfId           更新已有档案时的自身 ID，新增为 null
     * @param data             待校验的导入行数据
     * @param existingArchives 数据库有效供应商主档列表
     * @param errors           错误收集器
     */
    private void validateDbNameAndShortName(Integer rowNumber,
                                            Long selfId,
                                            PartnerSupplierImportDTO data,
                                            List<PartnerArchiveEntity> existingArchives,
                                            ExcelImportErrors errors) {
        String name = StringUtils.trimToNull(data.getName());
        String shortName = StringUtils.trimToNull(data.getShortName());
        for (PartnerArchiveEntity existing : existingArchives) {
            if (Objects.equals(existing.getId(), selfId)) {
                continue;
            }
            if (name != null && name.equals(StringUtils.trimToNull(existing.getName()))) {
                errors.add(rowNumber, "name", "供应商名称已存在");
            }
            if (shortName != null
                    && Objects.equals(existing.getStatus(), PartnerArchiveEnum.STATUS_ENABLED)
                    && shortName.equals(StringUtils.trimToNull(existing.getShortName()))) {
                errors.add(rowNumber, "shortName", "供应商简称与已启用供应商重复");
            }
        }
    }

    /**
     * 将批内重复出现的值对应的全部行号登记到错误集合。
     *
     * <p>执行流程：步骤一 -> 遍历分组映射 -> 步骤二 -> 行数大于 1 时为每行登记重复原因。</p>
     *
     * @param groupedRows 按标准化键分组的行号列表
     * @param field       出错字段名
     * @param reason      错误原因文案
     * @param errors      错误收集器
     */
    private void markDuplicates(Map<String, List<Integer>> groupedRows, String field, String reason,
                                ExcelImportErrors errors) {
        for (List<Integer> rowNumbers : groupedRows.values()) {
            if (rowNumbers.size() > 1) {
                for (Integer rowNumber : rowNumbers) {
                    errors.add(rowNumber, field, reason);
                }
            }
        }
    }

    /**
     * 读取指定字典目录下全部启用中字典项的显示名与项值到主键的索引映射。
     *
     * <p>执行流程：步骤一 -> 按字典编码查有效且未禁用目录 ->
     * 步骤二 -> 查询其下未禁用字典项并按 label 与 value 建立查找索引。</p>
     *
     * @param dictCode 字典编码
     * @return 名称/项值到字典项 ID 的映射
     */
    private Map<String, Long> loadEnabledDictLabelAndValueMap(String dictCode) {
        DictEntity dict = dictDao.selectByCode(dictCode);
        if (dict == null || Boolean.TRUE.equals(dict.getDisabledFlag()) || DeletedEnum.DELETED.equalsValue(dict.getDeleted())) {
            return Map.of();
        }
        List<DictDataVO> items = dictDataDao.queryByDictId(dict.getId());
        if (items == null || items.isEmpty()) {
            return Map.of();
        }
        Map<String, Long> result = new LinkedHashMap<>();
        for (DictDataVO item : items) {
            if (item == null || Boolean.TRUE.equals(item.getDisabledFlag())) {
                continue;
            }
            if (StringUtils.isNotBlank(item.getDataLabel())) {
                result.putIfAbsent(item.getDataLabel().trim(), item.getId());
            }
            if (StringUtils.isNotBlank(item.getDataValue())) {
                result.putIfAbsent(item.getDataValue().trim(), item.getId());
            }
        }
        return result;
    }

    /** 判断导入行是否提供了完整的一/二/三级分类名称。 */
    private static boolean isFullCategoryPath(PartnerSupplierImportDTO data) {
        return StringUtils.isNotBlank(data.getFirstCategoryName())
                && StringUtils.isNotBlank(data.getSecondCategoryName())
                && StringUtils.isNotBlank(data.getThirdCategoryName());
    }

    /** 若文本非空则将字段标识记入已触达集合。 */
    private static void addIfNotBlank(Set<String> target, String fieldCode, String value) {
        if (StringUtils.isNotBlank(value)) {
            target.add(fieldCode);
        }
    }

    /** 判断主档是否来自外企业下发。 */
    private static boolean isExternalSource(PartnerArchiveEntity archive) {
        return StringUtils.isNotBlank(archive.getSourceTenantId()) || StringUtils.isNotBlank(archive.getSourceId());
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

    /** 预检阶段只读模拟分类节点。 */
    private record CategoryNode(String key, String parentKey, String code, String name) {
    }

    /** 预检阶段内存分类状态机，用于在不写库的前提下模拟同批三级路径复用与新建重码冲突。 */
    private static final class CategoryDryRunState {

        /** 按编码索引的全部已有与虚拟分类节点。 */
        private final Map<String, CategoryNode> byCode = new HashMap<>();

        /** 按父节点键索引的子节点列表。 */
        private final Map<String, List<CategoryNode>> byParent = new HashMap<>();

        /** 虚拟节点递增编号，确保模拟节点键唯一。 */
        private int virtualSeq = 1;

        /** 从数据库已有供应商分类构建模拟状态。 */
        private static CategoryDryRunState from(List<PartnerCategoryEntity> existing) {
            CategoryDryRunState state = new CategoryDryRunState();
            if (existing != null) {
                for (PartnerCategoryEntity entity : existing) {
                    String key = "DB:" + entity.getId();
                    String parentKey = entity.getParentId() == null ? "ROOT" : "DB:" + entity.getParentId();
                    CategoryNode node = new CategoryNode(key, parentKey, entity.getCode(), entity.getName());
                    state.byCode.put(entity.getCode(), node);
                    state.byParent.computeIfAbsent(parentKey, ignored -> new ArrayList<>()).add(node);
                }
            }
            return state;
        }

        /** 按上级键与精确名称查找同级匹配节点。 */
        private List<CategoryNode> findByParentAndName(String parentKey, String name) {
            List<CategoryNode> siblings = byParent.getOrDefault(parentKey, List.of());
            List<CategoryNode> matched = new ArrayList<>();
            for (CategoryNode sibling : siblings) {
                if (name.equals(sibling.name)) {
                    matched.add(sibling);
                }
            }
            return matched;
        }

        /** 按全树编码查找节点。 */
        private CategoryNode findByCode(String code) {
            return byCode.get(code);
        }

        /** 追加仅存在于内存预检态的新建分类节点。 */
        private CategoryNode addVirtual(String parentKey, String code, String name) {
            CategoryNode node = new CategoryNode("NEW:" + (virtualSeq++), parentKey, code, name);
            byCode.put(code, node);
            byParent.computeIfAbsent(parentKey, ignored -> new ArrayList<>()).add(node);
            return node;
        }
    }

    /** 旧版模板列序与前缀完全一致，缺少新增列时不清空已登记的关联。 */
    @Override
    protected java.util.Set<Integer> legacyColumnCounts() {
        return java.util.Set.of(25, 29, 30);
    }
}

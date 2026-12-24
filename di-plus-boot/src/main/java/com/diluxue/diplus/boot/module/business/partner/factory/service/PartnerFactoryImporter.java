package com.diluxue.diplus.boot.module.business.partner.factory.service;

import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerBasicReferences;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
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
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.constant.PartnerFactoryEnum;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryImportDTO;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 加工厂档案 26 列 Excel 导入编排器。
 *
 * <p>保留旧模板前 20 列顺序，扩展至 26 列（不含 6 个分类列）：名称、编码、简称、交接点、类型、
 * 开户银行、银行账号、开户银行2、银行账号2、收款人、联系电话、联系地址、联系人、税号、付款方式、
 * 税率、票点、发票类型、备用字段1、备用字段3。预检期零写库；权限缺失直接抛出 30005；
 * 全部通过后委托外部代理 {@link PartnerFactoryService#saveImported(List)} 单事务落库。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Slf4j
@Component
public class PartnerFactoryImporter extends AbstractExcelImporter<PartnerFactoryImportDTO, PartnerFactoryImportDTO> {
    @jakarta.annotation.Resource
    private PartnerBasicReferences basicReferences;


    /** 加工类型多值拆分正则（兼容中英文逗号与分号）。 */
    private static final String MULTI_VALUE_SPLIT_REGEX = "[,，;；]+";

    /** 导入模板默认下载文件名。 */
    private static final String TEMPLATE_FILE_NAME = "加工厂档案导入模板.xlsx";

    /** 固定 26 列模板顺序与字段元数据。 */
    private static final List<ExcelImportTemplateColumnBO> TEMPLATE_COLUMNS = List.of(
            ExcelImportTemplateColumnBO.builder().fieldName("name").title("名称").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("code").title("编码").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("shortName").title("简称").build(),
            ExcelImportTemplateColumnBO.builder()
                    .fieldName("handoverPoint")
                    .title("交接点")
                    .options(PartnerFactoryEnum.HandoverPoint.importTemplateOptions())
                    .formatDescription("裁床→1、裁片加工→2、车缝→3、外发加工→4、尾部→5；洗水/成衣外购及其他非空值→1")
                    .build(),
            ExcelImportTemplateColumnBO.builder()
                    .fieldName("factoryType")
                    .title("类型")
                    .formatDescription("填写已维护的加工类型名称，多个请用逗号或分号分隔")
                    .build(),
            ExcelImportTemplateColumnBO.builder().fieldName("bankName1").title("开户银行").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("bankAccount1").title("银行账号").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("bankName2").title("开户银行2").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("bankAccount2").title("银行账号2").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("payee").title("收款人").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("contactPhone").title("联系电话").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("address").title("联系地址").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("contactName").title("联系人").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("taxNumber").title("税号").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("payType").title("付款方式").build(),
            ExcelImportTemplateColumnBO.builder()
                    .fieldName("taxRate")
                    .title("税率")
                    .formatDescription("填写非负百分数数字，如 13，最多 4 位小数")
                    .build(),
            ExcelImportTemplateColumnBO.builder()
                    .fieldName("invoiceTax")
                    .title("票点")
                    .formatDescription("填写非负百分数数字，如 13，最多 4 位小数")
                    .build(),
            ExcelImportTemplateColumnBO.builder().fieldName("invoiceType").title("发票类型").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("extendStr1").title("备用字段1").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("extendStr3").title("备用字段3").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("payCompany").title("付款公司").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("exchangeRate").title("汇率").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("orderCompanies").title("接单公司").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("currency").title("币种").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("country").title("国家地区").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("covenantName").title("合同条款").build()
    );

    private final PartnerFactoryService partnerFactoryService;
    private final PartnerArchiveDao partnerArchiveDao;
    private final DictDao dictDao;
    private final DictDataDao dictDataDao;
    private final FieldAccess fieldAccess;

    /**
     * 构造加工厂 Excel 导入器并注入公共校验器与只读预检依赖。
     *
     * <p>执行流程：步骤一 -> 向父类传递 Jakarta Validator -> 步骤二 -> 保存服务、DAO 与字段权限引用。</p>
     *
     * @param validator             Jakarta 参数校验器
     * @param partnerFactoryService 加工厂外部事务代理服务
     * @param partnerArchiveDao     往来单位主档只读 DAO
     * @param dictDao               字典目录只读 DAO
     * @param dictDataDao           字典项只读 DAO
     * @param fieldAccess           字段权限注册表
     */
    public PartnerFactoryImporter(Validator validator,
                                  PartnerFactoryService partnerFactoryService,
                                  PartnerArchiveDao partnerArchiveDao,
                                  DictDao dictDao,
                                  DictDataDao dictDataDao,
                                  FieldAccess fieldAccess) {
        super(validator);
        this.partnerFactoryService = partnerFactoryService;
        this.partnerArchiveDao = partnerArchiveDao;
        this.dictDao = dictDao;
        this.dictDataDao = dictDataDao;
        this.fieldAccess = fieldAccess;
    }

    /**
     * 返回加工厂导入原始字符串 DTO 类型。
     *
     * <p>执行流程：步骤一 -> 返回 PartnerFactoryImportDTO 类字面量。</p>
     *
     * @return 导入输入类型
     */
    @Override
    protected Class<PartnerFactoryImportDTO> inputType() {
        return PartnerFactoryImportDTO.class;
    }

    /**
     * 返回加工厂导入固定 26 列定义（不含 6 个分类列）。
     *
     * <p>执行流程：步骤一 -> 返回不可变的 26 列模板元数据列表。</p>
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
     * <p>执行流程：步骤一 -> 返回加工厂模板带后缀文件名。</p>
     *
     * @return 模板文件名
     */
    @Override
    protected String templateFileName() {
        return TEMPLATE_FILE_NAME;
    }

    /**
     * 补充加工厂导入专属填写说明（显式声明 4a 交接点映射与空白不覆盖规则）。
     *
     * <p>执行流程：步骤一 -> 返回包含交接点映射、按编码增改及空白保留的说明列表。</p>
     *
     * @return 业务专属说明列表
     */
    @Override
    protected List<String> templateInstructions() {
        return List.of(
                "按「编码」匹配加工厂档案：编码不存在时新建并默认启用，编码已存在时仅更新本次填写的非空列，空白单元格不覆盖原有数据。",
                "仅「名称」与「编码」必填，导入允许缺少邮箱、联系人、联系电话和联系地址；批内编码、名称均不得重复。",
                "交接点转换规则：裁床→1、裁片加工→2、车缝→3、外发加工→4、尾部→5；填写「洗水」「成衣外购」或其他未识别非空文本时均统一转换为 1（裁床）。",
                "「类型」列填写已维护的加工类型名称（多项用逗号或分号分隔）；「发票类型」须匹配系统已启用的发票类型字典。"
        );
    }

    /**
     * 每次下载模板、上传文件或重传校验前复核当前登录会话有效性。
     *
     * <p>执行流程：步骤一 -> 调用 RequestUtil.verifyCurrentSession 校验当前会话未失效。</p>
     */
    @Override
    protected void checkAccess() {
        // 所有导入入口均须复核当前登录会话，防止撤销会话后下载模板或重传导入
        RequestUtil.verifyCurrentSession();
    }

    /**
     * 无写入地执行加工厂整批 26 列导入预检：校验权限、批内重复、跨行名称冲突、字典解析与数值格式。
     *
     * <p>执行流程：步骤一 -> 扫描批内全部编码与名称并标记批内重复行 ->
     * 步骤二 -> 加载数据库现有加工厂档案快照与加工类型、发票类型有效字典 ->
     * 步骤三 -> 逐行校验新增/编辑/改名操作权及实际写入列的字段修改权（缺权直接抛 30005） ->
     * 步骤四 -> 逐行校验数据库名称唯一性、交接点映射、加工类型存在性、税率/票点数字格式与发票类型存在性 ->
     * 步骤五 -> 返回与输入行数一致的原始 DTO 列表供单事务保存。</p>
     *
     * @param rows   含物理行号与原始文本数据的全部导入行
     * @param errors 本轮字段级错误收集器
     * @return 校验转换后的准备对象列表（直接沿用 PartnerFactoryImportDTO）
     */
    @Override
    protected List<PartnerFactoryImportDTO> validateAndConvert(List<ExcelImportRowDTO<PartnerFactoryImportDTO>> rows,
                                                               ExcelImportErrors errors) {
        // 统计批内编码与名称出现的全部物理行号，重复时标记涉及的全部行
        Map<String, List<Integer>> codeRows = new LinkedHashMap<>();
        Map<String, List<Integer>> nameRows = new LinkedHashMap<>();
        for (ExcelImportRowDTO<PartnerFactoryImportDTO> row : rows) {
            PartnerFactoryImportDTO data = row.getData();
            String code = StringUtils.trimToNull(data.getCode());
            String name = StringUtils.trimToNull(data.getName());
            if (code != null) {
                codeRows.computeIfAbsent(code, ignored -> new ArrayList<>()).add(row.getRowNumber());
            }
            if (name != null) {
                nameRows.computeIfAbsent(name, ignored -> new ArrayList<>()).add(row.getRowNumber());
            }
        }
        markBatchDuplicates(codeRows, "code", "编码在当前批次内重复", errors);
        markBatchDuplicates(nameRows, "name", "名称在当前批次内重复", errors);

        // 只读查询全部有效加工厂最小查重列，用于识别新增/更新及跨档案名称冲突
        List<PartnerArchiveEntity> existingFactories = partnerArchiveDao.selectList(
                Wrappers.<PartnerArchiveEntity>lambdaQuery()
                        .select(PartnerArchiveEntity::getId,
                                PartnerArchiveEntity::getCode,
                                PartnerArchiveEntity::getName,
                                PartnerArchiveEntity::getShortName)
                        .eq(PartnerArchiveEntity::getArchiveType, PartnerArchiveEnum.FACTORY.getValue()));
        Map<String, PartnerArchiveEntity> existingByCode = new HashMap<>(existingFactories.size());
        Map<String, Long> existingIdByName = new HashMap<>(existingFactories.size());
        for (PartnerArchiveEntity entity : existingFactories) {
            String existCode = StringUtils.trimToNull(entity.getCode());
            String existName = StringUtils.trimToNull(entity.getName());
            if (existCode != null) {
                existingByCode.put(existCode, entity);
            }
            if (existName != null) {
                existingIdByName.put(existName, entity.getId());
            }
        }

        // 记录本批次按编码将要被改名的已有档案 ID 集合，准确计算整批更新后的名称冲突
        Set<Long> updatedFactoryIds = new LinkedHashSet<>();
        for (String code : codeRows.keySet()) {
            PartnerArchiveEntity matched = existingByCode.get(code);
            if (matched != null) {
                updatedFactoryIds.add(matched.getId());
            }
        }

        // 预先只读加载加工类型专管字典与发票类型启用字典，避免循环内 N+1 查表
        Set<String> validFactoryTypes = loadEnabledDictLabels(PartnerFactoryEnum.DICT_FACTORY_TYPE);
        Set<String> validInvoiceTypes = loadEnabledDictLabelsAndValues(PartnerFactoryEnum.DICT_INVOICE_TYPE);

        List<PartnerFactoryImportDTO> prepared = new ArrayList<>(rows.size());
        for (ExcelImportRowDTO<PartnerFactoryImportDTO> row : rows) {
            PartnerFactoryImportDTO data = row.getData();
            int rowNumber = row.getRowNumber();
            if (StringUtils.isNotBlank(data.getCurrency()) || StringUtils.isNotBlank(data.getExchangeRate())
                    || StringUtils.isNotBlank(data.getCountry()) || StringUtils.isNotBlank(data.getOrderCompanies())
                    || StringUtils.isNotBlank(data.getPayCompany())) {
                basicReferences.validateColumns(data, rowNumber, errors);
            }
            String code = StringUtils.trimToNull(data.getCode());
            String name = StringUtils.trimToNull(data.getName());
            PartnerArchiveEntity existing = code == null ? null : existingByCode.get(code);
            if (StringUtils.isNotBlank(data.getCovenantName())) {
                basicReferences.validateCovenant(data, existing != null, rowNumber, errors);
            }

            // 权限失败属于统一授权异常（30005），不降级为可编辑行错误
            checkRowPermissions(data, existing);

            // 校验名称与数据库其他未在本批被覆盖的加工厂不重名
            if (name != null) {
                Long ownerId = existingIdByName.get(name);
                if (ownerId != null
                        && (existing == null || !Objects.equals(ownerId, existing.getId()))
                        && !updatedFactoryIds.contains(ownerId)) {
                    errors.add(rowNumber, "name", "加工厂名称已存在");
                }
            }

            // 校验非空加工类型均属于已启用的专管加工类型字典项
            validateFactoryTypeCell(rowNumber, data.getFactoryType(), validFactoryTypes, errors);
            // 校验非空税率与票点为合法非负数字（最多 6 位整数、4 位小数）
            validateRateCell(rowNumber, "taxRate", data.getTaxRate(), "税率", errors);
            validateRateCell(rowNumber, "invoiceTax", data.getInvoiceTax(), "票点", errors);
            // 校验非空发票类型匹配系统已启用发票类型字典
            validateInvoiceTypeCell(rowNumber, data.getInvoiceType(), validInvoiceTypes, errors);

            prepared.add(data);
        }
        return prepared;
    }

    /**
     * 全部校验通过后委托加工厂外部事务代理一次落库，确保 Spring 事务代理生效且任一失败全回滚。
     *
     * <p>执行流程：步骤一 -> 调用 partnerFactoryService.saveImported 执行单事务落库。</p>
     *
     * @param prepared 已校验的全部导入行
     */
    @Override
    protected void save(List<PartnerFactoryImportDTO> prepared) {
        // 必须经 Spring 注入的外部服务代理开启单事务保存，避免自调用绕过事务切面
        partnerFactoryService.saveImported(prepared);
    }

    /**
     * 标记批内重复键涉及的所有物理行号。
     *
     * <p>执行流程：步骤一 -> 遍历键到行号列表映射 ->
     * 步骤二 -> 行数大于 1 时为该键关联的全部行号登记字段错误。</p>
     *
     * @param valueToRows 归一化值到物理行号列表的映射
     * @param fieldName   模板字段属性名
     * @param reason      错误提示原因
     * @param errors      错误收集器
     */
    private void markBatchDuplicates(Map<String, List<Integer>> valueToRows,
                                     String fieldName,
                                     String reason,
                                     ExcelImportErrors errors) {
        for (List<Integer> duplicateRowNumbers : valueToRows.values()) {
            if (duplicateRowNumbers.size() > 1) {
                for (Integer rowNumber : duplicateRowNumbers) {
                    errors.add(rowNumber, fieldName, reason);
                }
            }
        }
    }

    /**
     * 校验单行导入涉及的新建/编辑/改名操作权限及所有非空写入列的字段修改权限，缺权直接抛出 30005。
     *
     * <p>执行流程：步骤一 -> 按是否为既有编码校验新建或编辑操作权，改已有名称或简称时另验改名权 ->
     * 步骤二 -> 逐列检查本次实际填写的非空字段修改权，任一缺失立即抛出 NO_PERMISSION。</p>
     *
     * @param data     当前导入行原始数据
     * @param existing 按编码匹配到的既有加工厂档案（新建时为 {@code null}）
     */
    private void checkRowPermissions(PartnerFactoryImportDTO data, PartnerArchiveEntity existing) {
        if (existing == null) {
            requireOperationPermission(PartnerFactoryEnum.PERM_CREATE, "缺少新增加工厂操作权限");
            fieldAccess.requireEdit(PartnerFactoryEnum.RESOURCE_FACTORY, "code");
            fieldAccess.requireEdit(PartnerFactoryEnum.RESOURCE_FACTORY, "name");
        } else {
            requireOperationPermission(PartnerFactoryEnum.PERM_UPDATE, "缺少编辑加工厂操作权限");
            String nextName = StringUtils.trimToNull(data.getName());
            String nextShortName = StringUtils.trimToNull(data.getShortName());
            boolean nameChanged = nextName != null && !Objects.equals(nextName, StringUtils.trimToNull(existing.getName()));
            boolean shortNameChanged = nextShortName != null
                    && !Objects.equals(nextShortName, StringUtils.trimToNull(existing.getShortName()));
            if (nameChanged || shortNameChanged) {
                requireOperationPermission(PartnerFactoryEnum.PERM_RENAME, "缺少加工厂改名权限");
            }
            if (nameChanged) {
                fieldAccess.requireEdit(PartnerFactoryEnum.RESOURCE_FACTORY, "name");
            }
        }
        requireFieldEditIfFilled(data.getShortName(), "shortName");
        requireFieldEditIfFilled(data.getHandoverPoint(), "handoverPoint");
        requireFieldEditIfFilled(data.getFactoryType(), "typeIds");
        requireFieldEditIfFilled(data.getBankName1(), "bankName1");
        requireFieldEditIfFilled(data.getBankAccount1(), "bankAccount1");
        requireFieldEditIfFilled(data.getBankName2(), "bankName2");
        requireFieldEditIfFilled(data.getBankAccount2(), "bankAccount2");
        requireFieldEditIfFilled(data.getPayee(), "payee");
        requireFieldEditIfFilled(data.getContactPhone(), "contactPhone");
        requireFieldEditIfFilled(data.getAddress(), "address");
        requireFieldEditIfFilled(data.getContactName(), "contactName");
        requireFieldEditIfFilled(data.getTaxNumber(), "taxNumber");
        requireFieldEditIfFilled(data.getPayType(), "payTypeId");
        requireFieldEditIfFilled(data.getTaxRate(), "taxRate");
        requireFieldEditIfFilled(data.getInvoiceTax(), "invoiceTax");
        requireFieldEditIfFilled(data.getInvoiceType(), "invoiceTypeId");
        requireFieldEditIfFilled(data.getExtendStr1(), "extendStr1");
        requireFieldEditIfFilled(data.getExtendStr3(), "extendStr3");
    }

    /**
     * 仅当单元格填写了非空白内容时校验对应受控字段修改权。
     *
     * <p>执行流程：步骤一 -> 单元格非空白时调用 fieldAccess.requireEdit 核验目标字段修改权。</p>
     *
     * @param cellValue 单元格原文
     * @param fieldCode 目标字段权限标识
     */
    private void requireFieldEditIfFilled(String cellValue, String fieldCode) {
        if (StringUtils.isNotBlank(cellValue)) {
            fieldAccess.requireEdit(PartnerFactoryEnum.RESOURCE_FACTORY, fieldCode);
        }
    }

    /**
     * 校验当前请求具备指定操作权限码（超级管理员默认通过）。
     *
     * <p>执行流程：步骤一 -> 检查超级管理员标记 ->
     * 步骤二 -> 普通用户检查当前请求权限快照是否包含目标权限码，缺失则记录日志并抛 30005。</p>
     *
     * @param permissionCode 操作权限码
     * @param message        缺权提示语
     */
    private void requireOperationPermission(String permissionCode, String message) {
        RequestUser currentUser = RequestUtil.getRequestUser();
        if (currentUser != null && Boolean.TRUE.equals(currentUser.getAdministratorFlag())) {
            return;
        }
        UserPermission permission = RequestUtil.getUserPermission();
        if (permission != null
                && permission.getPermissionList() != null
                && permission.getPermissionList().contains(permissionCode)) {
            return;
        }
        BusinessException exception = new BusinessException(UserErrorCode.NO_PERMISSION, message);
        log.error("加工厂导入 - 缺少操作权限, permission: {}", permissionCode, exception);
        throw exception;
    }

    /**
     * 校验加工类型单元格内容（支持逗号/分号分隔多项）全部命中专管字典启用项。
     *
     * <p>执行流程：步骤一 -> 空白单元格直接跳过 ->
     * 步骤二 -> 拆分并逐项检查是否存在于启用加工类型集合，任一项不存在记录行错。</p>
     *
     * @param rowNumber         物理行号
     * @param rawValue          单元格原文
     * @param validFactoryTypes 有效加工类型名称集合
     * @param errors            错误收集器
     */
    private void validateFactoryTypeCell(int rowNumber,
                                         String rawValue,
                                         Set<String> validFactoryTypes,
                                         ExcelImportErrors errors) {
        String trimmed = StringUtils.trimToNull(rawValue);
        if (trimmed == null) {
            return;
        }
        String[] parts = trimmed.split(MULTI_VALUE_SPLIT_REGEX);
        List<String> unknown = new ArrayList<>();
        for (String part : parts) {
            String token = StringUtils.trimToNull(part);
            if (token != null && !validFactoryTypes.contains(token)) {
                unknown.add(token);
            }
        }
        if (!unknown.isEmpty()) {
            errors.add(rowNumber, "factoryType", "加工类型不存在：" + String.join("、", unknown));
        }
    }

    /**
     * 校验税率或票点单元格为合法非负十进制数字，且符合 decimal(10,4) 精度约束。
     *
     * <p>执行流程：步骤一 -> 空白直接跳过 ->
     * 步骤二 -> 解析 BigDecimal 并校验非负、小数位不超过 4 位、整数位不超过 6 位，非法登记行错。</p>
     *
     * @param rowNumber 物理行号
     * @param fieldName 字段属性名
     * @param rawValue  单元格原文
     * @param label     字段中文名
     * @param errors    错误收集器
     */
    private void validateRateCell(int rowNumber,
                                  String fieldName,
                                  String rawValue,
                                  String label,
                                  ExcelImportErrors errors) {
        String trimmed = StringUtils.trimToNull(rawValue);
        if (trimmed == null) {
            return;
        }
        try {
            BigDecimal value = new BigDecimal(trimmed);
            BigDecimal normalized = value.stripTrailingZeros();
            int scale = Math.max(0, normalized.scale());
            int integerDigits = normalized.precision() - normalized.scale();
            if (value.compareTo(BigDecimal.ZERO) < 0
                    || scale > PartnerFactoryEnum.SCALE_FOUR
                    || integerDigits > PartnerFactoryEnum.MAX_RATE_INTEGER_DIGITS) {
                errors.add(rowNumber, fieldName, label + "必须为非负数字，最多 6 位整数和 4 位小数");
            }
        } catch (NumberFormatException ignored) {
            errors.add(rowNumber, fieldName, label + "格式不规范，请填写正常数字格式");
        }
    }

    /**
     * 校验非空发票类型单元格命中系统已启用的发票类型字典。
     *
     * <p>执行流程：步骤一 -> 空白直接跳过 ->
     * 步骤二 -> 核对是否在有效发票类型名称或编码集合中，未命中登记行错。</p>
     *
     * @param rowNumber         物理行号
     * @param rawValue          单元格原文
     * @param validInvoiceTypes 有效发票类型名称与值集合
     * @param errors            错误收集器
     */
    private void validateInvoiceTypeCell(int rowNumber,
                                         String rawValue,
                                         Set<String> validInvoiceTypes,
                                         ExcelImportErrors errors) {
        String trimmed = StringUtils.trimToNull(rawValue);
        if (trimmed == null) {
            return;
        }
        if (!validInvoiceTypes.contains(trimmed)) {
            errors.add(rowNumber, "invoiceType", "发票类型不存在：" + trimmed);
        }
    }

    /**
     * 只读加载指定字典目录下全部启用字典项的显示名称集合。
     *
     * <p>执行流程：步骤一 -> 查询字典目录，不存在或停用返回空集合 ->
     * 步骤二 -> 查询启用字典项并收集非空显示名称返回。</p>
     *
     * @param dictCode 字典编码
     * @return 启用字典项名称集合
     */
    private Set<String> loadEnabledDictLabels(String dictCode) {
        DictEntity dict = dictDao.selectByCode(dictCode);
        if (dict == null || Boolean.TRUE.equals(dict.getDisabledFlag())) {
            return Set.of();
        }
        List<DictDataEntity> items = dictDataDao.selectList(Wrappers.lambdaQuery(DictDataEntity.class)
                .select(DictDataEntity::getDataLabel)
                .eq(DictDataEntity::getDictId, dict.getId())
                .eq(DictDataEntity::getDisabledFlag, false));
        Set<String> labels = new LinkedHashSet<>();
        for (DictDataEntity item : items) {
            String label = StringUtils.trimToNull(item.getDataLabel());
            if (label != null) {
                labels.add(label);
            }
        }
        return labels;
    }

    /**
     * 只读加载指定字典目录下全部启用字典项的名称与项值集合。
     *
     * <p>执行流程：步骤一 -> 查询字典目录，不存在或停用返回空集合 ->
     * 步骤二 -> 查询启用字典项并收集非空显示名称与项值返回。</p>
     *
     * @param dictCode 字典编码
     * @return 启用字典项名称与项值集合
     */
    private Set<String> loadEnabledDictLabelsAndValues(String dictCode) {
        DictEntity dict = dictDao.selectByCode(dictCode);
        if (dict == null || Boolean.TRUE.equals(dict.getDisabledFlag())) {
            return Set.of();
        }
        List<DictDataEntity> items = dictDataDao.selectList(Wrappers.lambdaQuery(DictDataEntity.class)
                .select(DictDataEntity::getDataLabel, DictDataEntity::getDataValue)
                .eq(DictDataEntity::getDictId, dict.getId())
                .eq(DictDataEntity::getDisabledFlag, false));
        Set<String> values = new LinkedHashSet<>();
        for (DictDataEntity item : items) {
            String label = StringUtils.trimToNull(item.getDataLabel());
            String value = StringUtils.trimToNull(item.getDataValue());
            if (label != null) {
                values.add(label);
            }
            if (value != null) {
                values.add(value);
            }
        }
        return values;
    }

    /** 旧版模板列序与前缀完全一致，缺少新增列时不清空已登记的关联。 */
    @Override
    protected java.util.Set<Integer> legacyColumnCounts() {
        return java.util.Set.of(20, 25);
    }
}

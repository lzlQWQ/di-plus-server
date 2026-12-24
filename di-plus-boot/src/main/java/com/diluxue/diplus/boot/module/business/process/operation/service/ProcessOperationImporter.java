package com.diluxue.diplus.boot.module.business.process.operation.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.business.process.category.dao.ProcessCategoryDao;
import com.diluxue.diplus.boot.module.business.process.category.domain.entity.ProcessCategoryEntity;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.group.dao.ProcessGroupDao;
import com.diluxue.diplus.boot.module.business.process.group.domain.entity.ProcessGroupEntity;
import com.diluxue.diplus.boot.module.business.process.operation.dao.ProcessOperationDao;
import com.diluxue.diplus.boot.module.business.process.operation.domain.bo.ProcessOperationPreparedBO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationImportDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationEntity;
import com.diluxue.diplus.boot.module.business.process.part.dao.ProcessPartDao;
import com.diluxue.diplus.boot.module.business.process.part.domain.entity.ProcessPartEntity;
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

/**
 * 工序档案 19 列同步 Excel 导入编排器。
 *
 * <p>固定 19 列表头顺序：留空编码自动发 PO 码新增；填写既有编码则更新未审核记录（空白列不覆盖原值，已审核禁止覆盖）；
 * 预检阶段零写库并记录目标主键与乐观锁版本号，整批零错误后委托 {@link ProcessOperationService#saveImported(List)} 单事务保存。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Slf4j
@Component
public class ProcessOperationImporter extends AbstractExcelImporter<ProcessOperationImportDTO, ProcessOperationPreparedBO> {

    /** 模板下载文件名。 */
    private static final String TEMPLATE_FILE_NAME = "工序档案导入模板.xlsx";

    /** 多部位编码分隔正则（兼容中英文逗号与分号）。 */
    private static final String PART_SPLIT_REGEX = "[,，;；]+";

    /** 固定 19 列模板定义。 */
    private static final List<ExcelImportTemplateColumnBO> TEMPLATE_COLUMNS = List.of(
            ExcelImportTemplateColumnBO.builder().fieldName("categoryCode").title("所属分类编码")
                    .formatDescription("新增必填，填写未删除工序分类编码").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("groupCode").title("所属工序组编码")
                    .formatDescription("新增必填，填写未删除工序组编码").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("code").title("编码")
                    .formatDescription("留空按新增自动生成 PO 编号；填写既有编码时更新未审核记录且空白列不覆盖原值").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("name").title("名称")
                    .formatDescription("新增必填，最多 200 字符").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("nameEn").title("英文名称").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("nameTw").title("繁体名称").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("nameVi").title("越南名称").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("nameJa").title("日本名称").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("operationMark").title("工序代码").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("benchmarkPrice").title("基准单价")
                    .formatDescription("非负数字，最多 6 位整数、4 位小数").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("price").title("工价")
                    .formatDescription("非负数字，最多 6 位整数、4 位小数").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("dozenPrice").title("打单价")
                    .formatDescription("非负数字，最多 8 位整数、2 位小数").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("workHours").title("工时")
                    .formatDescription("非负数字，最多 8 位整数、6 位小数").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("partCodes").title("关联部位编码")
                    .formatDescription("填写已启用部位编码，多个用逗号或分号分隔").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("preOperationCode").title("前置工序编码")
                    .formatDescription("填写已存在或同批新增的工序编码，不能指向自身").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("craft").title("工艺指示").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("craftEn").title("工艺指示英文").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("processDesc").title("工艺描述").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("remark").title("备注").build()
    );

    private final FieldAccess fieldAccess;
    private final ProcessOperationService processOperationService;
    private final ProcessOperationDao processOperationDao;
    private final ProcessCategoryDao processCategoryDao;
    private final ProcessGroupDao processGroupDao;
    private final ProcessPartDao processPartDao;

    /**
     * 构造工序档案导入器并绑定 Jakarta Validator 与所需持久化访问协作对象。
     *
     * @param validator               Jakarta 校验器
     * @param fieldAccess             字段权限注册表
     * @param processOperationService 工序事务保存服务
     * @param processOperationDao     工序数据访问对象
     * @param processCategoryDao      工序分类数据访问对象
     * @param processGroupDao         工序组数据访问对象
     * @param processPartDao          部位数据访问对象
     */
    public ProcessOperationImporter(Validator validator,
                                    FieldAccess fieldAccess,
                                    ProcessOperationService processOperationService,
                                    ProcessOperationDao processOperationDao,
                                    ProcessCategoryDao processCategoryDao,
                                    ProcessGroupDao processGroupDao,
                                    ProcessPartDao processPartDao) {
        super(validator);
        this.fieldAccess = fieldAccess;
        this.processOperationService = processOperationService;
        this.processOperationDao = processOperationDao;
        this.processCategoryDao = processCategoryDao;
        this.processGroupDao = processGroupDao;
        this.processPartDao = processPartDao;
    }

    @Override
    protected Class<ProcessOperationImportDTO> inputType() {
        return ProcessOperationImportDTO.class;
    }

    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        return TEMPLATE_COLUMNS;
    }

    @Override
    protected String templateFileName() {
        return TEMPLATE_FILE_NAME;
    }

    @Override
    protected List<String> templateInstructions() {
        return List.of(
                "1. 单批支持 1–1,000 行，任一错误整批不写入，修正后全量重传。",
                "2. 编码留空时自动生成 PO 编号新增；填写已有编码时更新未审核记录（空白列不覆盖原值，已审核记录禁止覆盖）。",
                "3. 工序单价由服务端按 基准单价 × 工时 自动计算，无需在表格填写。"
        );
    }

    /**
     * 校验当前导入会话与基本写资格（需至少具备新增或编辑工序权限之一）。
     *
     * <p>执行流程：步骤一 -> 复核当前会话 -> 步骤二 -> 核验具备 process:operation:create 或 update 之一，否则抛 NO_PERMISSION。</p>
     */
    @Override
    protected void checkAccess() {
        RequestUtil.verifyCurrentSession();
        if (!hasPermission(ProcessEnums.PERM_OPERATION_CREATE)
                && !hasPermission(ProcessEnums.PERM_OPERATION_UPDATE)) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少工序档案新增或编辑权限，无法执行导入");
        }
    }

    /**
     * 零写库整批预检与对象转换。
     *
     * <p>执行流程：步骤一 -> 扫描全批收集编码与关联编码集合 ->
     * 步骤二 -> 批量查库加载分类/工序组/部位/既有工序及批内重复编码映射 ->
     * 步骤三 -> 逐行校验动作权限、非空列字段修改权、已审核拦截、关联引用、非负精度并组装准备对象列表返回。</p>
     *
     * @param rows   原始导入行列表
     * @param errors 行级错误收集器
     * @return 与输入行数一致的准备对象列表
     */
    @Override
    protected List<ProcessOperationPreparedBO> validateAndConvert(List<ExcelImportRowDTO<ProcessOperationImportDTO>> rows,
                                                                  ExcelImportErrors errors) {
        // 1. 收集全批涉及的查询键与批内编码计数
        Set<String> allCategoryCodes = new HashSet<>();
        Set<String> allGroupCodes = new HashSet<>();
        Set<String> allOpCodes = new HashSet<>();
        Set<String> allPreCodes = new HashSet<>();
        Set<String> allPartCodes = new HashSet<>();
        Map<String, Integer> batchCodeCount = new HashMap<>();

        for (ExcelImportRowDTO<ProcessOperationImportDTO> row : rows) {
            ProcessOperationImportDTO data = row.getData();
            String catCode = StringUtils.stripToNull(data.getCategoryCode());
            String grpCode = StringUtils.stripToNull(data.getGroupCode());
            String opCode = StringUtils.stripToNull(data.getCode());
            String preCode = StringUtils.stripToNull(data.getPreOperationCode());
            if (catCode != null) {
                allCategoryCodes.add(catCode);
            }
            if (grpCode != null) {
                allGroupCodes.add(grpCode);
            }
            if (opCode != null) {
                allOpCodes.add(opCode);
                batchCodeCount.merge(opCode, 1, Integer::sum);
            }
            if (preCode != null) {
                allPreCodes.add(preCode);
            }
            for (String pCode : splitPartCodes(data.getPartCodes())) {
                allPartCodes.add(pCode);
            }
        }

        // 2. 批量查询数据库现状（只读零写入）
        Map<String, ProcessCategoryEntity> categoryByCode = loadCategoriesByCode(allCategoryCodes);
        Map<String, ProcessGroupEntity> groupByCode = loadGroupsByCode(allGroupCodes);
        Set<String> queryOpCodes = new HashSet<>(allOpCodes);
        queryOpCodes.addAll(allPreCodes);
        Map<String, ProcessOperationEntity> existingOpByCode = loadOperationsByCode(queryOpCodes);
        Map<String, List<ProcessPartEntity>> partsByCode = loadPartsByCode(allPartCodes);

        // 批内拟新增的非空唯一编码集合（供前置工序引用同批新增工序）
        Set<String> batchNewUniqueCodes = new HashSet<>();
        for (Map.Entry<String, Integer> entry : batchCodeCount.entrySet()) {
            if (entry.getValue() == 1 && !existingOpByCode.containsKey(entry.getKey())) {
                batchNewUniqueCodes.add(entry.getKey());
            }
        }

        boolean canCreate = hasPermission(ProcessEnums.PERM_OPERATION_CREATE);
        boolean canUpdate = hasPermission(ProcessEnums.PERM_OPERATION_UPDATE);
        List<ProcessOperationPreparedBO> preparedList = new ArrayList<>(rows.size());

        // 3. 逐行校验与转换
        for (ExcelImportRowDTO<ProcessOperationImportDTO> row : rows) {
            int rowNum = row.getRowNumber();
            ProcessOperationImportDTO data = row.getData();
            ProcessOperationPreparedBO bo = new ProcessOperationPreparedBO();
            bo.setRowNumber(rowNum);
            Set<String> submittedFields = new LinkedHashSet<>();

            String categoryCode = StringUtils.stripToNull(data.getCategoryCode());
            String groupCode = StringUtils.stripToNull(data.getGroupCode());
            String code = StringUtils.stripToNull(data.getCode());
            String name = StringUtils.stripToNull(data.getName());

            // 批内重复编码报错
            if (code != null && batchCodeCount.getOrDefault(code, 0) > 1) {
                errors.add(rowNum, "code", "导入文件内存在重复的工序编码");
            }

            ProcessOperationEntity existing = code == null ? null : existingOpByCode.get(code);
            boolean isUpdate = existing != null;
            bo.setUpdateAction(isUpdate);

            if (isUpdate) {
                if (!canUpdate) {
                    errors.add(rowNum, "code", "缺少工序档案编辑权限，不能更新已有编码记录");
                }
                if (Objects.equals(existing.getCheckState(), ProcessEnums.CheckState.CHECKED.getValue())) {
                    errors.add(rowNum, "code", "该工序已审核锁定，禁止导入覆盖，请先撤销审核");
                }
                bo.setExistingId(existing.getId());
                bo.setExistingVersion(existing.getVersion());
                bo.setAutoCode(false);
                bo.setCode(existing.getCode());
            } else {
                if (!canCreate) {
                    errors.add(rowNum, "code", "缺少工序档案新建权限，不能导入新增记录");
                }
                if (code == null) {
                    bo.setAutoCode(true);
                } else {
                    bo.setAutoCode(false);
                    bo.setCode(code);
                    requireFieldEdit(rowNum, "code", "工序编码", submittedFields, errors);
                }
                if (categoryCode == null) {
                    errors.add(rowNum, "categoryCode", "新增工序时所属分类编码不能为空");
                }
                if (groupCode == null) {
                    errors.add(rowNum, "groupCode", "新增工序时所属工序组编码不能为空");
                }
                if (name == null) {
                    errors.add(rowNum, "name", "新增工序时名称不能为空");
                }
            }

            // 分类编码解析与权限校验
            if (categoryCode != null) {
                requireFieldEdit(rowNum, "categoryId", "categoryCode", "所属分类", submittedFields, errors);
                ProcessCategoryEntity cat = categoryByCode.get(categoryCode);
                if (cat == null) {
                    errors.add(rowNum, "categoryCode", "所属工序分类编码不存在");
                } else {
                    bo.setCategoryId(cat.getId());
                }
            }

            // 工序组编码解析与权限校验
            if (groupCode != null) {
                requireFieldEdit(rowNum, "groupId", "groupCode", "所属工序组", submittedFields, errors);
                ProcessGroupEntity grp = groupByCode.get(groupCode);
                if (grp == null) {
                    errors.add(rowNum, "groupCode", "所属工序组编码不存在");
                } else {
                    bo.setGroupId(grp.getId());
                }
            }

            // 文本类字段非空提交时校验字段修改权
            if (name != null) {
                requireFieldEdit(rowNum, "name", "工序名称", submittedFields, errors);
                bo.setName(name);
            }
            bo.setNameEn(parseOptionalText(rowNum, data.getNameEn(), "nameEn", "英文名称", submittedFields, errors));
            bo.setNameTw(parseOptionalText(rowNum, data.getNameTw(), "nameTw", "繁体名称", submittedFields, errors));
            bo.setNameVi(parseOptionalText(rowNum, data.getNameVi(), "nameVi", "越南名称", submittedFields, errors));
            bo.setNameJa(parseOptionalText(rowNum, data.getNameJa(), "nameJa", "日本名称", submittedFields, errors));
            bo.setOperationMark(parseOptionalText(rowNum, data.getOperationMark(), "operationMark", "工序代码", submittedFields, errors));
            bo.setCraft(parseOptionalText(rowNum, data.getCraft(), "craft", "工艺指示", submittedFields, errors));
            bo.setCraftEn(parseOptionalText(rowNum, data.getCraftEn(), "craftEn", "工艺指示(英文)", submittedFields, errors));
            bo.setProcessDesc(parseOptionalText(rowNum, data.getProcessDesc(), "processDesc", "工艺描述", submittedFields, errors));
            bo.setRemark(parseOptionalText(rowNum, data.getRemark(), "remark", "备注", submittedFields, errors));

            // 数值列非负与精度校验
            bo.setBenchmarkPrice(parseNonNegativeDecimal(rowNum, data.getBenchmarkPrice(), "benchmarkPrice", "基准单价", 6, 4, submittedFields, errors));
            bo.setPrice(parseNonNegativeDecimal(rowNum, data.getPrice(), "price", "工价", 6, 4, submittedFields, errors));
            bo.setDozenPrice(parseNonNegativeDecimal(rowNum, data.getDozenPrice(), "dozenPrice", "打单价", 8, 2, submittedFields, errors));
            bo.setWorkHours(parseNonNegativeDecimal(rowNum, data.getWorkHours(), "workHours", "工时", 8, 6, submittedFields, errors));

            // 关联部位编码解析（仅允许唯一匹配的启用部位）
            String rawPartCodes = StringUtils.stripToNull(data.getPartCodes());
            if (rawPartCodes != null) {
                requireFieldEdit(rowNum, "partIds", "partCodes", "关联部位", submittedFields, errors);
                List<String> partCodeList = splitPartCodes(rawPartCodes);
                LinkedHashSet<Long> resolvedPartIds = new LinkedHashSet<>();
                for (String pCode : partCodeList) {
                    List<ProcessPartEntity> matches = partsByCode.getOrDefault(pCode, List.of());
                    List<ProcessPartEntity> enabledMatches = matches.stream()
                            .filter(p -> Objects.equals(p.getStatus(), ProcessEnums.EnableStatus.ENABLED.getValue()))
                            .toList();
                    if (matches.isEmpty()) {
                        errors.add(rowNum, "partCodes", "关联部位编码不存在：" + pCode);
                    } else if (enabledMatches.isEmpty()) {
                        errors.add(rowNum, "partCodes", "关联部位已停用，禁止导入关联：" + pCode);
                    } else if (enabledMatches.size() > 1) {
                        errors.add(rowNum, "partCodes", "关联部位编码跨部位类型重名存在歧义：" + pCode);
                    } else {
                        resolvedPartIds.add(enabledMatches.get(0).getId());
                    }
                }
                bo.setPartIds(new ArrayList<>(resolvedPartIds));
            }

            // 前置工序编码解析（不能指向自身，可指向已有未删除或同批新增唯一编码）
            String preCode = StringUtils.stripToNull(data.getPreOperationCode());
            if (preCode != null) {
                requireFieldEdit(rowNum, "preOperationId", "preOperationCode", "前置工序", submittedFields, errors);
                if (code != null && code.equals(preCode)) {
                    errors.add(rowNum, "preOperationCode", "前置工序不能指向当前工序自身");
                } else {
                    ProcessOperationEntity preEntity = existingOpByCode.get(preCode);
                    if (preEntity != null) {
                        bo.setPreOperationId(preEntity.getId());
                        bo.setPreOperationCode(preCode);
                    } else if (batchNewUniqueCodes.contains(preCode)) {
                        bo.setPreOperationCode(preCode);
                    } else {
                        errors.add(rowNum, "preOperationCode", "前置工序编码不存在：" + preCode);
                    }
                }
            }

            bo.setSubmittedFields(submittedFields);
            preparedList.add(bo);
        }
        return preparedList;
    }

    /**
     * 委托外部事务代理一次性保存整批准备对象。
     *
     * <p>执行流程：步骤一 -> 调用 processOperationService.saveImported(prepared) 在单个事务内落库。</p>
     *
     * @param prepared 预检全部通过的准备对象列表
     */
    @Override
    protected void save(List<ProcessOperationPreparedBO> prepared) {
        processOperationService.saveImported(prepared);
    }

    /** 校验非空可选文本列并记录字段修改权。 */
    private String parseOptionalText(int rowNum, String raw, String field, String label,
                                     Set<String> submittedFields, ExcelImportErrors errors) {
        String value = StringUtils.stripToNull(raw);
        if (value == null) {
            return null;
        }
        requireFieldEdit(rowNum, field, label, submittedFields, errors);
        return value;
    }

    /** 解析并校验非负高精度十进制数字。 */
    private BigDecimal parseNonNegativeDecimal(int rowNum, String raw, String field, String label,
                                               int maxIntegerDigits, int maxFractionDigits,
                                               Set<String> submittedFields, ExcelImportErrors errors) {
        String value = StringUtils.stripToNull(raw);
        if (value == null) {
            return null;
        }
        requireFieldEdit(rowNum, field, label, submittedFields, errors);
        try {
            BigDecimal number = new BigDecimal(value);
            if (number.compareTo(BigDecimal.ZERO) < 0) {
                errors.add(rowNum, field, label + "不能小于 0");
                return null;
            }
            BigDecimal stripped = number.stripTrailingZeros();
            int fractionDigits = Math.max(0, stripped.scale());
            int integerDigits = stripped.precision() - stripped.scale();
            if (fractionDigits > maxFractionDigits || integerDigits > maxIntegerDigits) {
                errors.add(rowNum, field, label + "格式超出限制（最多 " + maxIntegerDigits + " 位整数、" + maxFractionDigits + " 位小数）");
                return null;
            }
            return number;
        } catch (NumberFormatException ex) {
            errors.add(rowNum, field, label + "必须为合法数字");
            return null;
        }
    }

    /** 校验同字段名受控修改权并登记到 submittedFields。 */
    private void requireFieldEdit(int rowNum, String fieldCode, String label,
                                  Set<String> submittedFields, ExcelImportErrors errors) {
        requireFieldEdit(rowNum, fieldCode, fieldCode, label, submittedFields, errors);
    }

    /** 校验指定受控字段修改权并按模板列名登记行错误。 */
    private void requireFieldEdit(int rowNum, String resourceField, String importColumn, String label,
                                  Set<String> submittedFields, ExcelImportErrors errors) {
        submittedFields.add(resourceField);
        if (!fieldAccess.canEdit(ProcessEnums.RESOURCE_PROCESS_OPERATION, resourceField)) {
            errors.add(rowNum, importColumn, "缺少「" + label + "」字段修改权限");
        }
    }

    /** 按分隔符拆解部位编码串并去空去重保序。 */
    private List<String> splitPartCodes(String raw) {
        if (StringUtils.isBlank(raw)) {
            return List.of();
        }
        String[] segments = raw.trim().split(PART_SPLIT_REGEX);
        LinkedHashSet<String> set = new LinkedHashSet<>();
        for (String seg : segments) {
            String trimmed = StringUtils.stripToNull(seg);
            if (trimmed != null) {
                set.add(trimmed);
            }
        }
        return new ArrayList<>(set);
    }

    /** 批量按编码查询未删除工序分类映射。 */
    private Map<String, ProcessCategoryEntity> loadCategoriesByCode(Set<String> codes) {
        if (codes.isEmpty()) {
            return Map.of();
        }
        List<ProcessCategoryEntity> rows = processCategoryDao.selectList(Wrappers.lambdaQuery(ProcessCategoryEntity.class)
                .select(ProcessCategoryEntity::getId, ProcessCategoryEntity::getCode)
                .in(ProcessCategoryEntity::getCode, codes));
        Map<String, ProcessCategoryEntity> map = new HashMap<>(rows.size());
        for (ProcessCategoryEntity row : rows) {
            map.put(row.getCode(), row);
        }
        return map;
    }

    /** 批量按编码查询未删除工序组映射。 */
    private Map<String, ProcessGroupEntity> loadGroupsByCode(Set<String> codes) {
        if (codes.isEmpty()) {
            return Map.of();
        }
        List<ProcessGroupEntity> rows = processGroupDao.selectList(Wrappers.lambdaQuery(ProcessGroupEntity.class)
                .select(ProcessGroupEntity::getId, ProcessGroupEntity::getCode)
                .in(ProcessGroupEntity::getCode, codes));
        Map<String, ProcessGroupEntity> map = new HashMap<>(rows.size());
        for (ProcessGroupEntity row : rows) {
            map.put(row.getCode(), row);
        }
        return map;
    }

    /** 批量按编码查询未删除既有工序映射。 */
    private Map<String, ProcessOperationEntity> loadOperationsByCode(Set<String> codes) {
        if (codes.isEmpty()) {
            return Map.of();
        }
        List<ProcessOperationEntity> rows = processOperationDao.selectList(Wrappers.lambdaQuery(ProcessOperationEntity.class)
                .select(ProcessOperationEntity::getId, ProcessOperationEntity::getCode,
                        ProcessOperationEntity::getCheckState, ProcessOperationEntity::getVersion)
                .in(ProcessOperationEntity::getCode, codes));
        Map<String, ProcessOperationEntity> map = new HashMap<>(rows.size());
        for (ProcessOperationEntity row : rows) {
            map.put(row.getCode(), row);
        }
        return map;
    }

    /** 批量按编码查询未删除部位列表映射（按编码分组，供跨类型歧义检测）。 */
    private Map<String, List<ProcessPartEntity>> loadPartsByCode(Set<String> codes) {
        if (codes.isEmpty()) {
            return Map.of();
        }
        List<ProcessPartEntity> rows = processPartDao.selectList(Wrappers.lambdaQuery(ProcessPartEntity.class)
                .select(ProcessPartEntity::getId, ProcessPartEntity::getCode,
                        ProcessPartEntity::getPartType, ProcessPartEntity::getStatus)
                .in(ProcessPartEntity::getCode, codes));
        Map<String, List<ProcessPartEntity>> map = new LinkedHashMap<>();
        for (ProcessPartEntity row : rows) {
            map.computeIfAbsent(row.getCode(), k -> new ArrayList<>()).add(row);
        }
        return map;
    }

    /** 判断当前登录用户是否具备指定操作权（超级管理员放行）。 */
    private boolean hasPermission(String permissionCode) {
        RequestUser user = RequestUtil.getRequestUser();
        if (user != null && Boolean.TRUE.equals(user.getAdministratorFlag())) {
            return true;
        }
        UserPermission permission = RequestUtil.getUserPermission();
        return permission != null
                && permission.getPermissionList() != null
                && permission.getPermissionList().contains(permissionCode);
    }
}

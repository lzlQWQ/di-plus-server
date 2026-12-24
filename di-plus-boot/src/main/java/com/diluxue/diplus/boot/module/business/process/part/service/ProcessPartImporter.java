package com.diluxue.diplus.boot.module.business.process.part.service;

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
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.part.dao.ProcessPartDao;
import com.diluxue.diplus.boot.module.business.process.part.domain.bo.ProcessPartPreparedBO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartImportDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.entity.ProcessPartEntity;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 部位档案 11 列同步 Excel 仅新增导入编排器。
 *
 * <p>固定 11 列表头顺序，仅允许新增导入；按 {@code (partType, code)} 与同类型同级 {@code name} 双重查重，
 * 支持批内先父后子任意行序引用并完整检测成环；整批零错误后委托 {@link ProcessPartService#saveImported(List)} 单事务保存。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Slf4j
@Component
public class ProcessPartImporter extends AbstractExcelImporter<ProcessPartImportDTO, ProcessPartPreparedBO> {

    /** 模板下载文件名。 */
    private static final String TEMPLATE_FILE_NAME = "部位档案导入模板.xlsx";

    /** 固定 11 列模板定义。 */
    private static final List<ExcelImportTemplateColumnBO> TEMPLATE_COLUMNS = List.of(
            ExcelImportTemplateColumnBO.builder().fieldName("partType").title("部位类型")
                    .options(Arrays.stream(ProcessEnums.PartType.values()).map(ProcessEnums.PartType::getDesc).toList())
                    .formatDescription("必填：裁床部位/工序部位/来料部位/整件部位").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("parentCode").title("上级部位编码")
                    .formatDescription("留空建顶级；填写同部位类型既有或同批新增部位编码").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("code").title("编码")
                    .formatDescription("留空自动生成 PT 编号；手填编码同部位类型下不可重复").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("shortCode").title("编码简称")
                    .formatDescription("最多 30 字符").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("name").title("名称")
                    .formatDescription("必填，同部位类型同上级下不可重复").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("nameEn").title("英文名称").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("nameTw").title("繁体名称").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("nameVi").title("越南名称").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("nameJa").title("日本名称").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("isAccessoryBomPart").title("是否辅料BOM默认部位")
                    .options(List.of("否", "是"))
                    .formatDescription("填写 是/否 或 1/0，留空默认否").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("remark").title("备注").build()
    );

    private final FieldAccess fieldAccess;
    private final ProcessPartService processPartService;
    private final ProcessPartDao processPartDao;

    /**
     * 构造部位档案导入器并注入校验器、字段权限、事务服务与部位 DAO。
     *
     * @param validator          Jakarta 校验器
     * @param fieldAccess        字段权限注册表
     * @param processPartService 部位事务保存服务
     * @param processPartDao     部位数据访问对象
     */
    public ProcessPartImporter(Validator validator,
                               FieldAccess fieldAccess,
                               ProcessPartService processPartService,
                               ProcessPartDao processPartDao) {
        super(validator);
        this.fieldAccess = fieldAccess;
        this.processPartService = processPartService;
        this.processPartDao = processPartDao;
    }

    @Override
    protected Class<ProcessPartImportDTO> inputType() {
        return ProcessPartImportDTO.class;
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
                "1. 单批支持 1–1,000 行，仅支持新增导入，同类型编码或同级名称重复直接报行错误。",
                "2. 支持同一文件内先父后子或任意行序引用上级部位编码，但不可构成循环引用。",
                "3. 编码留空时自动生成 PT 编号并锁定。"
        );
    }

    /**
     * 校验当前会话与部位新建权限。
     *
     * <p>执行流程：步骤一 -> 复核会话 -> 步骤二 -> 核验具备 process:part:create 新建权限，否则抛 NO_PERMISSION。</p>
     */
    @Override
    protected void checkAccess() {
        RequestUtil.verifyCurrentSession();
        if (!hasPermission(ProcessEnums.PERM_PART_CREATE)) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少部位档案新建权限，无法执行导入");
        }
    }

    /**
     * 零写库整批预检与对象转换（含同批任意行序父子引用解析与环路检测）。
     *
     * <p>执行流程：步骤一 -> 第一遍解析每行部位类型、编码与上级编码并统计批内重复键 ->
     * 步骤二 -> 批量查库加载同类型既有编码与已有同级名称 ->
     * 步骤三 -> 第二遍校验字段修改权、上级存在性、防成环及双重唯一性，组装准备对象列表返回。</p>
     *
     * @param rows   原始导入行列表
     * @param errors 行级错误收集器
     * @return 与输入等长的准备对象列表
     */
    @Override
    protected List<ProcessPartPreparedBO> validateAndConvert(List<ExcelImportRowDTO<ProcessPartImportDTO>> rows,
                                                             ExcelImportErrors errors) {
        // 1. 预解析类型并收集批内非空编码和上级编码
        Map<Integer, Integer> rowTypeMap = new HashMap<>(rows.size());
        Map<String, Integer> batchTypeCodeCount = new HashMap<>();
        Map<String, String> batchParentCodeByKey = new HashMap<>();
        Set<Integer> involvedTypes = new HashSet<>();

        for (ExcelImportRowDTO<ProcessPartImportDTO> row : rows) {
            int rowNum = row.getRowNumber();
            ProcessPartImportDTO data = row.getData();
            Integer partType = parsePartType(data.getPartType());
            if (partType != null) {
                rowTypeMap.put(rowNum, partType);
                involvedTypes.add(partType);
                String code = StringUtils.stripToNull(data.getCode());
                if (code != null) {
                    String key = typeCodeKey(partType, code);
                    batchTypeCodeCount.merge(key, 1, Integer::sum);
                    String parentCode = StringUtils.stripToNull(data.getParentCode());
                    if (parentCode != null) {
                        batchParentCodeByKey.putIfAbsent(key, parentCode);
                    }
                }
            }
        }

        // 2. 批量查库加载所涉部位类型的全部未删除记录（用于编码唯一、上级查找与同级重名校验）
        Map<String, ProcessPartEntity> dbByTypeCode = new HashMap<>();
        Set<String> dbTypeParentNameKeys = new HashSet<>();
        if (!involvedTypes.isEmpty()) {
            List<ProcessPartEntity> dbParts = processPartDao.selectList(Wrappers.lambdaQuery(ProcessPartEntity.class)
                    .select(ProcessPartEntity::getId, ProcessPartEntity::getPartType,
                            ProcessPartEntity::getParentId, ProcessPartEntity::getCode, ProcessPartEntity::getName)
                    .in(ProcessPartEntity::getPartType, involvedTypes));
            for (ProcessPartEntity entity : dbParts) {
                dbByTypeCode.put(typeCodeKey(entity.getPartType(), entity.getCode()), entity);
                dbTypeParentNameKeys.add(typeParentNameKey(entity.getPartType(),
                        "DB:" + entity.getParentId(), entity.getName()));
            }
        }

        // 统计批内同类型同上级名称重复次数（区分 DB 父节点与批内新父节点键）
        Map<String, Integer> batchSiblingNameCount = new HashMap<>();
        for (ExcelImportRowDTO<ProcessPartImportDTO> row : rows) {
            Integer partType = rowTypeMap.get(row.getRowNumber());
            String name = StringUtils.stripToNull(row.getData().getName());
            if (partType == null || name == null) {
                continue;
            }
            String parentKey = resolveLogicalParentKey(partType, StringUtils.stripToNull(row.getData().getParentCode()),
                    dbByTypeCode, batchTypeCodeCount);
            if (parentKey != null) {
                batchSiblingNameCount.merge(typeParentNameKey(partType, parentKey, name), 1, Integer::sum);
            }
        }

        // 3. 逐行校验并构造准备对象
        List<ProcessPartPreparedBO> preparedList = new ArrayList<>(rows.size());
        for (ExcelImportRowDTO<ProcessPartImportDTO> row : rows) {
            int rowNum = row.getRowNumber();
            ProcessPartImportDTO data = row.getData();
            ProcessPartPreparedBO bo = new ProcessPartPreparedBO();
            bo.setRowNumber(rowNum);
            Set<String> submittedFields = new LinkedHashSet<>();

            Integer partType = rowTypeMap.get(rowNum);
            requireFieldEdit(rowNum, "partType", "partType", "部位类型", submittedFields, errors);
            if (partType == null) {
                errors.add(rowNum, "partType", "部位类型不合法，仅支持裁床部位、工序部位、来料部位、整件部位");
            }
            bo.setPartType(partType);

            String name = StringUtils.stripToNull(data.getName());
            requireFieldEdit(rowNum, "name", "name", "部位名称", submittedFields, errors);
            if (name == null) {
                errors.add(rowNum, "name", "部位名称不能为空");
            }
            bo.setName(name);

            // 部位编码校验（留空自动发 PT 码，非空需编码修改权且同类型唯一）
            String code = StringUtils.stripToNull(data.getCode());
            if (code == null) {
                bo.setAutoCode(true);
            } else {
                bo.setAutoCode(false);
                bo.setCode(code);
                requireFieldEdit(rowNum, "code", "code", "部位编码", submittedFields, errors);
                if (partType != null) {
                    String tcKey = typeCodeKey(partType, code);
                    if (batchTypeCodeCount.getOrDefault(tcKey, 0) > 1) {
                        errors.add(rowNum, "code", "同部位类型下导入文件内存在重复编码");
                    }
                    if (dbByTypeCode.containsKey(tcKey)) {
                        errors.add(rowNum, "code", "同部位类型下部位编码已存在（仅支持新增导入）");
                    }
                }
            }

            // 上级部位编码解析与环路检测
            String parentCode = StringUtils.stripToNull(data.getParentCode());
            if (parentCode != null) {
                requireFieldEdit(rowNum, "parentId", "parentCode", "上级部位", submittedFields, errors);
                if (code != null && code.equals(parentCode)) {
                    errors.add(rowNum, "parentCode", "上级部位编码不能指向自身");
                } else if (partType != null) {
                    String parentTcKey = typeCodeKey(partType, parentCode);
                    ProcessPartEntity dbParent = dbByTypeCode.get(parentTcKey);
                    if (dbParent != null) {
                        bo.setExistingParentId(dbParent.getId());
                        bo.setParentCode(parentCode);
                    } else if (batchTypeCodeCount.getOrDefault(parentTcKey, 0) == 1) {
                        if (code != null && hasCycleInBatch(partType, code, parentCode, batchParentCodeByKey)) {
                            errors.add(rowNum, "parentCode", "同批上级部位引用构成循环");
                        } else {
                            bo.setParentCode(parentCode);
                        }
                    } else {
                        errors.add(rowNum, "parentCode", "同部位类型下上级部位编码不存在：" + parentCode);
                    }
                }
            }

            // 同类型同上级名称唯一性检查（批内与数据库）
            if (partType != null && name != null) {
                String parentKey = resolveLogicalParentKey(partType, parentCode, dbByTypeCode, batchTypeCodeCount);
                if (parentKey != null) {
                    String nameKey = typeParentNameKey(partType, parentKey, name);
                    if (dbTypeParentNameKeys.contains(nameKey)) {
                        errors.add(rowNum, "name", "同部位类型同上级下部位名称已存在");
                    } else if (batchSiblingNameCount.getOrDefault(nameKey, 0) > 1) {
                        errors.add(rowNum, "name", "同部位类型同上级下导入文件内存在重复名称");
                    }
                }
            }

            // 其余可选字段解析与权限校验
            bo.setShortCode(parseOptionalText(rowNum, data.getShortCode(), "shortCode", "编码简称", submittedFields, errors));
            bo.setNameEn(parseOptionalText(rowNum, data.getNameEn(), "nameEn", "英文名称", submittedFields, errors));
            bo.setNameTw(parseOptionalText(rowNum, data.getNameTw(), "nameTw", "繁体名称", submittedFields, errors));
            bo.setNameVi(parseOptionalText(rowNum, data.getNameVi(), "nameVi", "越南名称", submittedFields, errors));
            bo.setNameJa(parseOptionalText(rowNum, data.getNameJa(), "nameJa", "日本名称", submittedFields, errors));
            bo.setRemark(parseOptionalText(rowNum, data.getRemark(), "remark", "备注", submittedFields, errors));

            String rawBom = StringUtils.stripToNull(data.getIsAccessoryBomPart());
            if (rawBom == null) {
                bo.setIsAccessoryBomPart(ProcessEnums.FLAG_NO);
            } else {
                requireFieldEdit(rowNum, "isAccessoryBomPart", "isAccessoryBomPart", "是否辅料BOM默认部位", submittedFields, errors);
                Integer parsedFlag = parseYesNoFlag(rawBom);
                if (parsedFlag == null) {
                    errors.add(rowNum, "isAccessoryBomPart", "是否辅料BOM默认部位仅支持 是/否 或 1/0");
                } else {
                    bo.setIsAccessoryBomPart(parsedFlag);
                }
            }

            bo.setSubmittedFields(submittedFields);
            preparedList.add(bo);
        }
        return preparedList;
    }

    /**
     * 委托外部事务代理按拓扑顺序保存整批新增部位。
     *
     * <p>执行流程：步骤一 -> 调用 processPartService.saveImported(prepared) 在单事务内落库。</p>
     *
     * @param prepared 预检全部通过的准备对象列表
     */
    @Override
    protected void save(List<ProcessPartPreparedBO> prepared) {
        processPartService.saveImported(prepared);
    }

    /** 解析部位类型文本（支持中文名、整合部位别名及持久化编码 1/2/3/5）。 */
    private Integer parsePartType(String raw) {
        String text = StringUtils.stripToNull(raw);
        if (text == null) {
            return null;
        }
        ProcessEnums.PartType byDesc = ProcessEnums.PartType.fromDesc(text);
        if (byDesc != null) {
            return byDesc.getValue();
        }
        try {
            int code = Integer.parseInt(text);
            ProcessEnums.PartType byVal = ProcessEnums.PartType.fromValue(code);
            return byVal == null ? null : byVal.getValue();
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /** 解析是/否或 1/0 布尔标记。 */
    private Integer parseYesNoFlag(String raw) {
        if ("是".equals(raw) || "1".equals(raw) || "true".equalsIgnoreCase(raw)) {
            return ProcessEnums.FLAG_YES;
        }
        if ("否".equals(raw) || "0".equals(raw) || "false".equalsIgnoreCase(raw)) {
            return ProcessEnums.FLAG_NO;
        }
        return null;
    }

    /** 检测同批新增节点间的上级编码引用链是否存在环路。 */
    private boolean hasCycleInBatch(Integer partType, String startCode, String firstParentCode,
                                    Map<String, String> batchParentCodeByKey) {
        String cursor = firstParentCode;
        Set<String> visited = new HashSet<>();
        visited.add(startCode);
        while (cursor != null) {
            if (!visited.add(cursor)) {
                return true;
            }
            cursor = batchParentCodeByKey.get(typeCodeKey(partType, cursor));
        }
        return false;
    }

    /** 构造用于同级重名查重的逻辑父键（DB 父节点用 DB:{id}，批内新父节点用 BATCH:{code}）。 */
    private String resolveLogicalParentKey(Integer partType, String parentCode,
                                           Map<String, ProcessPartEntity> dbByTypeCode,
                                           Map<String, Integer> batchTypeCodeCount) {
        if (parentCode == null) {
            return "DB:" + ProcessEnums.ROOT_PARENT_ID;
        }
        String key = typeCodeKey(partType, parentCode);
        ProcessPartEntity dbParent = dbByTypeCode.get(key);
        if (dbParent != null) {
            return "DB:" + dbParent.getId();
        }
        if (batchTypeCodeCount.getOrDefault(key, 0) == 1) {
            return "BATCH:" + parentCode;
        }
        return null;
    }

    /** 解析非空可选文本列并校验字段修改权。 */
    private String parseOptionalText(int rowNum, String raw, String field, String label,
                                     Set<String> submittedFields, ExcelImportErrors errors) {
        String value = StringUtils.stripToNull(raw);
        if (value == null) {
            return null;
        }
        requireFieldEdit(rowNum, field, field, label, submittedFields, errors);
        return value;
    }

    /** 校验指定受控字段修改权并登记行错误。 */
    private void requireFieldEdit(int rowNum, String resourceField, String importColumn, String label,
                                  Set<String> submittedFields, ExcelImportErrors errors) {
        submittedFields.add(resourceField);
        if (!fieldAccess.canEdit(ProcessEnums.RESOURCE_PROCESS_PART, resourceField)) {
            errors.add(rowNum, importColumn, "缺少「" + label + "」字段修改权限");
        }
    }

    /** 构造 (partType, code) 唯一键。 */
    private String typeCodeKey(Integer partType, String code) {
        return partType + ":" + code;
    }

    /** 构造 (partType, logicalParent, name) 同级重名键。 */
    private String typeParentNameKey(Integer partType, String parentKey, String name) {
        return partType + ":" + parentKey + ":" + name;
    }

    /** 判断当前登录用户是否具备指定操作权。 */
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

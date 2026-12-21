package com.diluxue.diplus.base.module.support.codegenerator.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.StringUtil;
import com.diluxue.diplus.base.common.util.JsonUtil;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeGeneratorConstant;
import com.diluxue.diplus.base.module.support.codegenerator.dao.CodeGeneratorConfigDao;
import com.diluxue.diplus.base.module.support.codegenerator.dao.CodeGeneratorDao;
import com.diluxue.diplus.base.module.support.codegenerator.domain.entity.CodeGeneratorConfigEntity;
import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.CodeGeneratorConfigDTO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.CodeGeneratorPreviewDTO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.query.TableQueryDTO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.*;
import com.diluxue.diplus.base.module.support.codegenerator.domain.vo.TableColumnVO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.vo.TableConfigVO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.vo.TableVO;
import com.diluxue.diplus.base.module.support.codegenerator.service.type.CodeFieldTypeResolution;
import com.diluxue.diplus.base.module.support.codegenerator.service.type.CodeFieldTypeResolver;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 代码生成器 Service
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
@Service
public class CodeGeneratorService {

    private static final String COLUMN_NO_NULLABLE_IDENTIFY = "NO";

    private static final String COLUMN_PRIMARY_KEY = "PRI";

    private static final String COLUMN_AUTO_INCREASE = "auto_increment";

    @Resource
    private CodeGeneratorDao codeGeneratorDao;

    @Resource
    private CodeGeneratorConfigDao codeGeneratorConfigDao;

    @Resource
    private CodeGeneratorTemplateService codeGeneratorTemplateService;

    @Resource
    private JsonUtil jsonUtil;

    /** 统一解析 JSON 字段的跨语言声明、import 和模板标记。 */
    private final CodeFieldTypeResolver codeFieldTypeResolver = new CodeFieldTypeResolver();


    /**
     * 列信息
     *
     * @param tableName
     * @return
     */
    public List<TableColumnVO> getTableColumns(String tableName) {
        List<TableColumnVO> tableColumns = codeGeneratorDao.selectTableColumn(tableName);
        for (TableColumnVO tableColumn : tableColumns) {
            tableColumn.setNullableFlag(!COLUMN_NO_NULLABLE_IDENTIFY.equalsIgnoreCase(tableColumn.getIsNullable()));
            tableColumn.setPrimaryKeyFlag(COLUMN_PRIMARY_KEY.equalsIgnoreCase(tableColumn.getColumnKey()));
            tableColumn.setAutoIncreaseFlag(StringUtil.isNotEmpty(tableColumn.getExtra()) && COLUMN_AUTO_INCREASE.equalsIgnoreCase(tableColumn.getExtra()));
        }
        return tableColumns;
    }


    /**
     * 查询数据库表数据
     *
     * @param tableQueryDTO
     * @return
     */
    public PageResult<TableVO> queryTableList(TableQueryDTO tableQueryDTO) {
        Page<?> page = PageUtil.convert2PageQuery(tableQueryDTO);
        List<TableVO> tableVOList = codeGeneratorDao.queryTableList(page, tableQueryDTO);
        return PageUtil.convert2PageResult(page, tableVOList);
    }

    /**
     * 获取表的代码生成配置，并以实时列元数据补全字段类型。
     *
     * 执行流程：读取已保存配置 -> 反序列化各配置分区 -> 查询实时列元数据 -> 回填字段 dataType 与完整 JSON 派生类型 -> 返回配置。
     *
     * @param table 目标数据库表名
     * @return 已保存配置；配置不存在时返回空配置对象
     */
    public TableConfigVO getTableConfig(String table) {
        log.info("代码生成 - 查询表配置, tableName: {}", table);
        // 聚合各配置分区，配置不存在时仍保持控制器返回的对象结构稳定。
        TableConfigVO config = new TableConfigVO();

        // 按表主键读取已持久化的代码生成配置。
        CodeGeneratorConfigEntity codeGeneratorConfigEntity = codeGeneratorConfigDao.selectById(table);
        if (codeGeneratorConfigEntity == null) {
            return config;
        }

        if (StringUtil.isNotEmpty(codeGeneratorConfigEntity.getBasic())) {
            // 将基础命名 JSON 反序列化为强类型配置模型。
            CodeBasic basic = jsonUtil.fromJson(codeGeneratorConfigEntity.getBasic(), CodeBasic.class);
            config.setBasic(basic);
        }

        if (StringUtil.isNotEmpty(codeGeneratorConfigEntity.getFields())) {
            // 将字段 JSON 反序列化为强类型列表，供实时元数据回填。
            List<CodeField> fields = jsonUtil.fromJsonList(codeGeneratorConfigEntity.getFields(), CodeField.class);
            // 获取数据库当前列信息，尽量消除历史配置缺少 dataType 的情况。
            List<TableColumnVO> tableColumns = getTableColumns(table);
            // 仅对可安全解析的 JSON 配置覆盖派生类型，历史残缺配置保持原样供用户修正。
            enrichFieldsForQuery(fields, tableColumns);
            config.setFields(fields);
        }

        if (StringUtil.isNotEmpty(codeGeneratorConfigEntity.getInsertAndUpdate())) {
            // 将新增和修改配置 JSON 反序列化为强类型对象。
            CodeInsertAndUpdate insertAndUpdate = jsonUtil.fromJson(codeGeneratorConfigEntity.getInsertAndUpdate(), CodeInsertAndUpdate.class);
            config.setInsertAndUpdate(insertAndUpdate);
        }

        if (StringUtil.isNotEmpty(codeGeneratorConfigEntity.getDeleteInfo())) {
            // 将删除配置 JSON 反序列化为强类型对象。
            CodeDelete deleteInfo = jsonUtil.fromJson(codeGeneratorConfigEntity.getDeleteInfo(), CodeDelete.class);
            config.setDeleteInfo(deleteInfo);
        }

        if (StringUtil.isNotEmpty(codeGeneratorConfigEntity.getQueryFields())) {
            // 将查询字段 JSON 反序列化为强类型列表。
            List<CodeQueryField> queryFields = jsonUtil.fromJsonList(codeGeneratorConfigEntity.getQueryFields(), CodeQueryField.class);
            config.setQueryFields(queryFields);
        }

        if (StringUtil.isNotEmpty(codeGeneratorConfigEntity.getTableFields())) {
            // 将列表展示字段 JSON 反序列化为强类型列表。
            List<CodeTableField> tableFields = jsonUtil.fromJsonList(codeGeneratorConfigEntity.getTableFields(), CodeTableField.class);
            config.setTableFields(tableFields);
        }

        return config;
    }

    /**
     * 校验并保存代码生成器配置。
     *
     * 执行流程：确认目标表存在 -> 获取实时列元数据 -> 校验逻辑删除与主键 -> 回填字段 dataType 并严格解析 JSON 配置 ->
     * 拒绝 JSON 查询字段 -> 序列化各配置分区 -> 根据配置是否已存在执行新增或更新。
     *
     * @param form 目标表及各代码生成配置分区
     * @return 表结构或配置不符合要求时返回参数错误，否则返回保存成功
     */
    public synchronized ResponseDTO<String> updateConfig(CodeGeneratorConfigDTO form) {
        log.info("代码生成 - 保存表配置, tableName: {}", form.getTableName());
        // 目标表存在性是保存配置前的首个边界校验。
        long existCount = codeGeneratorDao.countByTableName(form.getTableName());
        if (existCount == 0) {
            return ResponseDTO.userErrorParam("表不存在，请联系后端查看下数据库");
        }

        // 读取已存在配置以确定后续使用更新还是新增持久化操作。
        CodeGeneratorConfigEntity codeGeneratorConfigEntity = codeGeneratorConfigDao.selectById(form.getTableName());
        // 新增配置默认使用 insert，读取到历史配置后切换为 update。
        boolean updateFlag = true;
        if (codeGeneratorConfigEntity == null) {
            codeGeneratorConfigEntity = new CodeGeneratorConfigEntity();
            updateFlag = false;
        }

        // 逻辑删除固定依赖 deleted 字段，配置保存前校验表结构是否满足生成条件
        List<TableColumnVO> tableColumns = getTableColumns(form.getTableName());
        if (null != form.getDeleteInfo() && form.getDeleteInfo().getIsSupportDelete() && !form.getDeleteInfo().getIsPhysicallyDeleted()) {
            // 精确匹配固定列名，避免将相似字段误判为逻辑删除字段
            boolean hasDeletedColumn = tableColumns.stream().anyMatch(e -> e.getColumnName().equals(CodeGeneratorConstant.DELETED));
            if (!hasDeletedColumn) {
                return ResponseDTO.userErrorParam("表结构中没有逻辑删除字段：" + CodeGeneratorConstant.DELETED + "，请仔细排查");
            }
        }

        // 校验表必须有主键
        if (tableColumns.stream().noneMatch(e -> COLUMN_PRIMARY_KEY.equalsIgnoreCase(e.getColumnKey()))) {
            return ResponseDTO.userErrorParam("表必须有主键，请联系后端查看下数据库表结构");
        }

        // 用数据库实时元数据覆盖客户端 dataType，并为 JSON 字段生成可信的双端声明类型。
        String fieldValidationMessage = enrichFieldsForSave(form.getFields(), tableColumns);
        if (fieldValidationMessage != null) {
            return ResponseDTO.userErrorParam(fieldValidationMessage);
        }
        // JSON 整体查询缺少稳定的字段语义，保存时拒绝将其加入查询条件。
        String queryValidationMessage = validateJsonQueryFields(form.getQueryFields(), tableColumns);
        if (queryValidationMessage != null) {
            return ResponseDTO.userErrorParam(queryValidationMessage);
        }

        // 将通过全部校验的表名写入待持久化配置实体。
        codeGeneratorConfigEntity.setTableName(form.getTableName());
        // 序列化基础命名配置以保持当前存储结构兼容。
        codeGeneratorConfigEntity.setBasic(jsonUtil.toJson(form.getBasic()));
        // 序列化已回填 dataType 且已覆盖 JSON 派生类型的字段列表。
        codeGeneratorConfigEntity.setFields(jsonUtil.toJson(form.getFields()));
        // 序列化新增和修改配置。
        codeGeneratorConfigEntity.setInsertAndUpdate(jsonUtil.toJson(form.getInsertAndUpdate()));
        // 序列化删除配置。
        codeGeneratorConfigEntity.setDeleteInfo(jsonUtil.toJson(form.getDeleteInfo()));
        // 序列化已排除 JSON 字段的查询配置。
        codeGeneratorConfigEntity.setQueryFields(jsonUtil.toJson(form.getQueryFields()));
        // 序列化列表展示配置。
        codeGeneratorConfigEntity.setTableFields(jsonUtil.toJson(form.getTableFields()));

        if (updateFlag) {
            // 按表名主键更新历史配置，保留既有持久化语义。
            codeGeneratorConfigDao.updateById(codeGeneratorConfigEntity);
        } else {
            // 首次配置按表名主键新增记录。
            codeGeneratorConfigDao.insert(codeGeneratorConfigEntity);
        }
        return ResponseDTO.ok();
    }

    /**
     * 保存前回填字段数据库类型并验证 JSON 配置。
     *
     * 执行流程：空字段列表兼容历史测试 -> 将实时列按列名索引 -> 逐字段校验列存在性并回填 dataType ->
     * JSON 字段拒绝字典枚举并覆盖派生类型 -> 校验重复 GENERATED 对象定义一致性 -> 返回首个具体字段错误。
     *
     * @param fields 客户端提交的字段配置
     * @param tableColumns 实时读取的数据库列元数据
     * @return 校验失败时返回用户可定位字段的提示；通过时返回空
     */
    private String enrichFieldsForSave(List<CodeField> fields, List<TableColumnVO> tableColumns) {
        // 历史调用或局部测试未提供字段分区时保持已有保存行为。
        if (CollectionUtils.isEmpty(fields)) {
            return null;
        }
        // 建立列名索引，避免每个字段重复遍历数据库元数据。
        Map<String, TableColumnVO> tableColumnMap = buildTableColumnMap(tableColumns);
        // 逐项处理提交的字段，保证每个 JSON 类型都来自实时列而非客户端输入。
        for (CodeField field : fields) {
            if (field == null || StringUtil.isBlank(field.getColumnName())) {
                return "字段列表存在缺少列名的配置";
            }
            // 根据字段列名定位真实数据库列，避免保存已删除或拼写错误的列配置。
            TableColumnVO tableColumn = tableColumnMap.get(field.getColumnName());
            if (tableColumn == null) {
                return "字段【" + field.getColumnName() + "】不存在于当前表结构";
            }
            // 服务端元数据是 dataType 的唯一可信来源，覆盖客户端可能过期的数据。
            field.setDataType(tableColumn.getDataType());
            // 字符最大长度同样以服务端元数据为唯一可信来源，供后续生成前后端长度校验。
            field.setMaxLength(tableColumn.getCharacterMaximumLength());
            if (!codeFieldTypeResolver.isJsonDataType(field.getDataType())) {
                // 普通字段仍要求客户端提交类型；JSON 字段则由服务端解析器统一派生，不能使用同一 Bean Validation 约束。
                if (StringUtil.isBlank(field.getJavaType())) {
                    return "非JSON字段【" + field.getColumnName() + "】Java类型不能为空";
                }
                if (StringUtil.isBlank(field.getJsType())) {
                    return "非JSON字段【" + field.getColumnName() + "】前端类型不能为空";
                }
                // 普通数据库列不能附带 JSON 专属分支，避免模板误生成 JSON TypeHandler 与对象模型。
                if (field.getJsonConfig() != null) {
                    return "非JSON字段【" + field.getColumnName() + "】不能配置 jsonConfig";
                }
                continue;
            }
            // JSON 字段无法稳定套用字典或枚举序列化语义，必须在保存边界拒绝。
            if (StringUtil.isNotBlank(field.getDict()) || StringUtil.isNotBlank(field.getEnumName())) {
                return "JSON字段【" + field.getColumnName() + "】不支持字典或枚举配置";
            }
            try {
                // 使用集中解析器校验分支并覆盖客户端提交的 Java、TypeScript 类型。
                codeFieldTypeResolver.applyJsonTypes(field);
            } catch (IllegalArgumentException exception) {
                return "JSON字段【" + field.getColumnName() + "】配置错误：" + exception.getMessage();
            }
        }
        // 同名 GENERATED 对象由模板去重输出，属性定义必须完全相同才能安全共用同一个类型。
        return validateGeneratedJsonTypeDefinitions(fields);
    }

    /**
     * 校验同名 GENERATED JSON 对象的属性定义一致。
     *
     * 执行流程：创建对象类型索引 -> 遍历已完成 JSON 校验的字段 -> 筛选 GENERATED 对象 ->
     * 首次记录属性定义 -> 同名时比较属性集合并在不一致时返回两个字段的冲突提示。
     *
     * @param fields 已回填实时 dataType 且已完成单字段校验的字段配置
     * @return 同名对象定义冲突时返回用户可定位字段的提示；通过时返回空
     */
    private String validateGeneratedJsonTypeDefinitions(List<CodeField> fields) {
        // 记录每个 GENERATED 对象类型首次出现的完整属性定义。
        Map<String, CodeJsonGeneratedType> generatedTypeMap = new HashMap<>();
        // 记录首次声明该对象类型的字段列名，用于冲突错误同时定位两处配置。
        Map<String, String> generatedTypeColumnMap = new HashMap<>();
        // 单字段保存校验已保证 fields 非空且 JSON 配置可解析，仍逐项防御空字段以保持方法独立安全。
        for (CodeField field : fields) {
            if (field == null || !codeFieldTypeResolver.isJsonDataType(field.getDataType())) {
                continue;
            }
            // 统一解析结果决定该 JSON 字段是否需要由模板生成对象 BO 与 TypeScript interface。
            CodeFieldTypeResolution resolution = codeFieldTypeResolver.resolve(field);
            if (!resolution.isGeneratedObject()) {
                continue;
            }
            // 同名对象的类型名称由集中解析器确认，作为跨字段定义一致性的唯一索引键。
            String typeName = resolution.getObjectTypeName();
            // 当前字段的 GENERATED 定义已在单字段校验中确认存在且完整。
            CodeJsonGeneratedType currentGeneratedType = field.getJsonConfig().getGeneratedType();
            // 首次出现的类型定义作为后续相同类型名字段的比较基准。
            CodeJsonGeneratedType existingGeneratedType = generatedTypeMap.putIfAbsent(typeName, currentGeneratedType);
            if (existingGeneratedType == null) {
                generatedTypeColumnMap.put(typeName, field.getColumnName());
                continue;
            }
            // 属性顺序、字段名、说明和标量类型都属于生成源码契约，任意差异均不得静默合并。
            if (!Objects.equals(existingGeneratedType.getProperties(), currentGeneratedType.getProperties())) {
                // 读取首次定义的字段列名，帮助用户同时修正当前与历史冲突配置。
                String existingColumnName = generatedTypeColumnMap.get(typeName);
                return "JSON生成对象类型【" + typeName + "】在字段【" + existingColumnName
                        + "】与【" + field.getColumnName() + "】中属性定义冲突";
            }
        }
        return null;
    }

    /**
     * 校验查询条件没有引用 JSON 列。
     *
     * 执行流程：空查询列表直接通过 -> 按实时列元数据索引 -> 遍历每个查询字段的列集合 -> 命中 JSON 列时返回具体列名错误。
     *
     * @param queryFields 客户端提交的查询字段配置
     * @param tableColumns 实时读取的数据库列元数据
     * @return 查询条件非法时返回用户可定位字段的提示；通过时返回空
     */
    private String validateJsonQueryFields(List<CodeQueryField> queryFields, List<TableColumnVO> tableColumns) {
        // 未配置查询条件时无需执行 JSON 查询限制。
        if (CollectionUtils.isEmpty(queryFields)) {
            return null;
        }
        // 建立列名索引，保证判断依据是实时数据库类型而非配置中的过期 dataType。
        Map<String, TableColumnVO> tableColumnMap = buildTableColumnMap(tableColumns);
        // 每个查询条件可包含一个或多个列，均不得指向 JSON 列。
        for (CodeQueryField queryField : queryFields) {
            if (queryField == null || CollectionUtils.isEmpty(queryField.getColumnNameList())) {
                continue;
            }
            // 遍历当前查询条件的所有列，发现 JSON 列立即阻止保存。
            for (String columnName : queryField.getColumnNameList()) {
                // 查询列可能由旧配置遗留，不存在时沿用既有配置校验行为而不在此扩展错误范围。
                TableColumnVO tableColumn = tableColumnMap.get(columnName);
                if (tableColumn != null && codeFieldTypeResolver.isJsonDataType(tableColumn.getDataType())) {
                    return "JSON字段【" + columnName + "】不支持配置为查询字段";
                }
            }
        }
        return null;
    }

    /**
     * 查询配置时尽量回填字段实时类型与 JSON 派生声明。
     *
     * 执行流程：空字段或列元数据直接返回 -> 按列名建立索引 -> 覆盖 fields.dataType -> 对完整 JSON 配置覆盖派生 Java 和 TypeScript 类型。
     *
     * @param fields 已保存并反序列化的字段配置
     * @param tableColumns 实时读取的数据库列元数据
     */
    private void enrichFieldsForQuery(List<CodeField> fields, List<TableColumnVO> tableColumns) {
        // 配置不存在、表列不可读取或字段为空时保留原始配置，符合“尽量回填”的兼容边界。
        if (CollectionUtils.isEmpty(fields) || CollectionUtils.isEmpty(tableColumns)) {
            return;
        }
        // 建立实时列索引，避免对每个保存字段重复扫描元数据。
        Map<String, TableColumnVO> tableColumnMap = buildTableColumnMap(tableColumns);
        // 逐个已保存字段补齐列类型，并仅解析完整 JSON 配置。
        for (CodeField field : fields) {
            if (field == null) {
                continue;
            }
            // 旧配置可能包含已删除列；缺少实时列时保留历史字段以便用户识别和修正。
            TableColumnVO tableColumn = tableColumnMap.get(field.getColumnName());
            if (tableColumn == null) {
                continue;
            }
            // 实时列元数据覆盖历史 JSON 中缺失或过期的 dataType。
            field.setDataType(tableColumn.getDataType());
            // 实时列元数据覆盖历史配置中过期的字符最大长度，保证回显与后续长度校验基于当前表结构。
            field.setMaxLength(tableColumn.getCharacterMaximumLength());
            // 完整 JSON 配置才覆盖派生类型，残缺历史 JSON 不影响查询配置的可读性。
            if (codeFieldTypeResolver.isJsonDataType(field.getDataType())
                    && codeFieldTypeResolver.isJsonConfigValid(field.getJsonConfig())) {
                codeFieldTypeResolver.applyJsonTypes(field);
            }
        }
    }

    /**
     * 将实时列元数据按列名建立索引。
     *
     * 执行流程：创建空索引 -> 空列集合直接返回 -> 过滤空列与空列名 -> 以列名写入索引供保存和查询共用。
     *
     * @param tableColumns 实时读取的数据库列元数据
     * @return 以列名为键的列元数据索引
     */
    private Map<String, TableColumnVO> buildTableColumnMap(List<TableColumnVO> tableColumns) {
        // 哈希索引用于以字段列名常数时间定位实时数据库元数据。
        Map<String, TableColumnVO> tableColumnMap = new HashMap<>();
        if (CollectionUtils.isEmpty(tableColumns)) {
            return tableColumnMap;
        }
        // 遍历数据库元数据，只收录可用于匹配配置的有效列名。
        for (TableColumnVO tableColumn : tableColumns) {
            if (tableColumn != null && StringUtil.isNotBlank(tableColumn.getColumnName())) {
                tableColumnMap.put(tableColumn.getColumnName(), tableColumn);
            }
        }
        return tableColumnMap;
    }

    /**
     * 预览
     *
     * @param form
     * @return
     */
    public ResponseDTO<String> preview(CodeGeneratorPreviewDTO form) {
        long existCount = codeGeneratorDao.countByTableName(form.getTableName());
        if (existCount == 0) {
            return ResponseDTO.userErrorParam("表不存在，请联系后端查看下数据库");
        }

        CodeGeneratorConfigEntity codeGeneratorConfigEntity = codeGeneratorConfigDao.selectById(form.getTableName());
        if (codeGeneratorConfigEntity == null) {
            return ResponseDTO.userErrorParam("配置信息不存在，请先进行配置");
        }

        List<TableColumnVO> columns = getTableColumns(form.getTableName());
        if (CollectionUtils.isEmpty(columns)) {
            return ResponseDTO.userErrorParam("表没有列信息无法生成");
        }

        // 预览直接使用实时列元数据覆盖字段类型与字符长度，避免历史配置未重新保存时长度校验不生效。
        refreshFieldsByColumns(codeGeneratorConfigEntity, columns);
        // 渲染指定模板，模板内部从实体字段分区读取已覆盖最新元数据的字段配置。
        String result = codeGeneratorTemplateService.generate(form.getTableName(), form.getTemplateFile(), codeGeneratorConfigEntity);
        return ResponseDTO.ok(result);

    }

    /**
     * 下载代码
     *
     * @param tableName
     * @return
     */
    public ResponseDTO<byte[]> download(String tableName) {
        if (StringUtil.isBlank(tableName)) {
            return ResponseDTO.userErrorParam("表名不能为空");
        }

        long existCount = codeGeneratorDao.countByTableName(tableName);
        if (existCount == 0) {
            return ResponseDTO.userErrorParam("表不存在，请联系后端查看下数据库");
        }

        CodeGeneratorConfigEntity codeGeneratorConfigEntity = codeGeneratorConfigDao.selectById(tableName);
        if (codeGeneratorConfigEntity == null) {
            return ResponseDTO.userErrorParam("配置信息不存在，请先进行配置");
        }

        List<TableColumnVO> columns = getTableColumns(tableName);
        if (CollectionUtils.isEmpty(columns)) {
            return ResponseDTO.userErrorParam("表没有列信息无法生成");
        }
        // 下载与预览保持同一实时覆盖规则，避免压缩包中的长度校验依赖历史配置是否重新保存。
        refreshFieldsByColumns(codeGeneratorConfigEntity, columns);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        codeGeneratorTemplateService.zipGeneratedFiles(out, tableName, codeGeneratorConfigEntity);
        return ResponseDTO.ok(out.toByteArray());
    }

    /**
     * 用实时列元数据刷新配置实体中的字段定义，仅作用于内存不持久化。
     *
     * 执行流程：反序列化字段分区 -> 空分区直接返回 -> 复用查询配置的回填逻辑覆盖 dataType 与 maxLength ->
     * 重新序列化回实体，供预览与下载模板读取最新字段元数据。
     *
     * @param codeGeneratorConfigEntity 当前表持久化配置
     * @param tableColumns 实时读取的数据库列元数据
     */
    private void refreshFieldsByColumns(CodeGeneratorConfigEntity codeGeneratorConfigEntity, List<TableColumnVO> tableColumns) {
        // 历史配置可能缺少字段分区，空分区无需刷新。
        List<CodeField> fields = jsonUtil.fromJsonList(codeGeneratorConfigEntity.getFields(), CodeField.class);
        if (CollectionUtils.isEmpty(fields)) {
            return;
        }
        // 复用查询配置的回填逻辑，保证预览、下载与配置回显使用同一套实时元数据覆盖规则。
        enrichFieldsForQuery(fields, tableColumns);
        // 仅回写内存中的配置实体，预览和下载不得触发配置持久化。
        codeGeneratorConfigEntity.setFields(jsonUtil.toJson(fields));
    }
}

package com.diluxue.diplus.base.module.support.codegenerator;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.JsonUtil;
import com.diluxue.diplus.base.config.LegacyJsonConfig;
import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.CodeGeneratorConfigDTO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.entity.CodeGeneratorConfigEntity;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeBasic;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeDelete;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeField;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeInsertAndUpdate;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeInsertAndUpdateField;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeJsonConfig;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeJsonGeneratedProperty;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeJsonGeneratedType;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeJsonReferencedType;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeQueryField;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeTableField;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeJsonObjectSourceEnum;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeJsonScalarTypeEnum;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeJsonShapeEnum;
import com.diluxue.diplus.base.module.support.codegenerator.service.CodeGeneratorTemplateService;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.backend.ServiceImplVariableService;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.backend.domain.AddDTOVariableService;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 代码生成器历史配置与模板输出契约测试。
 *
 * @author Codex
 * @since 2026-08-29
 */
class CodeGeneratorConfigurationContractTest {

    /** 用于验证历史宽松 JSON 兼容行为的现有工具。 */
    private final JsonUtil jsonUtil = new JsonUtil(new LegacyJsonConfig().legacyJsonMapper());

    /**
     * 验证表单组件取值与管理端公开名称一致。
     * 执行流程：建立生产校验器 -> 校验组件字段的新值 -> 拒绝提交非组件枚举值。
     */
    @Test
    void validatesEnumSelectComponentType() {
        // 只校验组件字段，避免其他必填字段影响枚举值契约。
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        // 当前发布批次只接受与组件导入名一致的取值。
        assertTrue(validator.validateValue(CodeInsertAndUpdateField.class, "frontComponent", "EnumSelect").isEmpty());
        // 来源值不能绕过组件值校验进入模板。
        assertFalse(validator.validateValue(CodeInsertAndUpdateField.class, "frontComponent", "NcrEnumSelect").isEmpty());
    }

    /**
     * 验证新增和修改表单宽度只接受 1～100 的整数百分比。
     *
     * 执行流程：创建 Jakarta Bean Validation 校验器 -> 分别校验三个有效边界值 ->
     * 分别校验空值、下界外值与上界外值。
     */
    @Test
    void validatesInsertAndUpdateWidthPercentageRange() {
        // 获取生产同源的 Jakarta Bean Validation 校验器，用于执行模型字段约束。
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

        // 有效宽度覆盖最小值、常用默认值和最大值，确保嵌套 DTO 的闭区间边界可保存。
        assertFalse(hasNestedWidthConstraintViolation(validator, 1));
        assertFalse(hasNestedWidthConstraintViolation(validator, 85));
        assertFalse(hasNestedWidthConstraintViolation(validator, 100));

        // 无效宽度覆盖缺失值、零值和超出最大值，确保请求在 DTO 边界被拒绝。
        assertTrue(hasNestedWidthConstraintViolation(validator, null));
        assertTrue(hasNestedWidthConstraintViolation(validator, 0));
        assertTrue(hasNestedWidthConstraintViolation(validator, 101));
    }

    /**
     * 验证历史版权属性可读取但不会再次序列化。
     *
     * 执行流程：读取包含 copyright 的历史基础配置 -> 校验有效字段 -> 重新序列化并确认版权属性消失。
     */
    @Test
    void ignoresHistoricalCopyrightWhenReadingAndReserializing() {
        // 历史基础配置保留已删除属性，并包含当前仍需使用的包名
        String historicalJson = "{moduleName:'BusinessOrder',javaPackageName:'custom.package',parentMenuId:138,copyright:'legacy'}";

        // 使用现有历史 JSON 工具反序列化，再按当前模型重新序列化
        CodeBasic basic = jsonUtil.fromJson(historicalJson, CodeBasic.class);
        String currentJson = jsonUtil.toJson(basic);

        // 自定义包名应保持，旧上级菜单 ID 不得转换为编号，已删除的版权属性不得重新进入持久化 JSON。
        assertEquals("custom.package", basic.getJavaPackageName());
        assertNull(basic.getParentMenuNo());
        assertFalse(currentJson.contains("parentMenuId"));
        assertFalse(currentJson.contains("copyright"));
    }

    /**
     * 验证未记录前端语言的历史基础配置默认迁移为 TypeScript。
     *
     * 执行流程：读取缺少 frontLanguage 的历史 JSON -> 校验模型回退的公开值 ->
     * 重新序列化并确认新配置显式保存 ts。
     */
    @Test
    void defaultsHistoricalFrontLanguageToTypeScript() {
        // 历史基础配置刻意省略前端语言，用于覆盖数据库中已保存的旧 JSON。
        String historicalJson = "{moduleName:'BusinessOrder',javaPackageName:'custom.package'}";

        // 使用生产兼容 JSON 工具读取历史配置，验证字段初始化值会保留到反序列化结果。
        CodeBasic basic = jsonUtil.fromJson(historicalJson, CodeBasic.class);
        // 将回退后的模型重新序列化，模拟历史配置下一次保存时的持久化内容。
        String currentJson = jsonUtil.toJson(basic);

        // 前端语言的公开传输值固定为 ts，后续保存必须将该值补回基础配置 JSON。
        assertEquals("ts", basic.getFrontLanguage());
        assertTrue(currentJson.contains("\"frontLanguage\":\"ts\""));
    }

    /**
     * 验证逻辑删除交由 MyBatis-Plus 处理，不生成显式删除 SQL。
     *
     * 执行流程：读取 Dao、Dao XML 与 Service 模板 -> 校验不存在显式逻辑删除方法和 SQL。
     *
     * @throws IOException 模板资源无法读取时抛出，直接暴露构建资源异常
     */
    @Test
    void delegatesLogicalDeleteToMybatisPlusTemplates() throws IOException {
        // 读取逻辑删除相关模板文本，验证生成前的稳定契约
        String daoTemplate = readTemplate("code-generator-template/java/dao/Dao.java.vm");
        String daoXmlTemplate = readTemplate("code-generator-template/java/dao/Dao.xml.vm");
        String serviceTemplate = readTemplate("code-generator-template/java/service/Service.java.vm");
        String serviceImplTemplate = readTemplate("code-generator-template/java/service/impl/ServiceImpl.java.vm");

        // DAO 与 XML 不得声明显式逻辑删除 SQL，ServiceImpl 应通过父类删除方法触发框架逻辑删除
        assertFalse(daoTemplate.contains("updateDeleted"));
        assertFalse(daoTemplate.contains("batchUpdateDeleted"));
        assertFalse(daoXmlTemplate.contains("updateDeleted"));
        assertFalse(daoXmlTemplate.contains("batchUpdateDeleted"));
        assertFalse(daoXmlTemplate.contains("set deleted"));
        assertTrue(serviceTemplate.contains("extends IService<${name.upperCamel}Entity>"));
        assertTrue(serviceImplTemplate.contains("super.removeById"));
        assertTrue(serviceImplTemplate.contains("super.removeByIds"));
    }

    /**
     * 验证未启用新增和更新时，分页结果转换仍会导入 Bean 工具类。
     *
     * 执行流程：构造关闭增改能力的最小配置 -> 获取 ServiceImpl import 变量 -> 校验分页所需 Bean 工具类仍被保留。
     */
    @Test
    @SuppressWarnings("unchecked")
    void keepsBeanUtilImportWhenInsertAndUpdateIsDisabled() {
        // 构造 ServiceImpl 变量服务需要的基础命名配置。
        CodeBasic basic = new CodeBasic();
        basic.setModuleName("business");
        basic.setJavaClassName("BusinessOrder");
        basic.setJavaPackageName("com.example.module");
        // 关闭增改能力，覆盖分页查询仍需复制实体为 VO 的分支。
        CodeInsertAndUpdate insertAndUpdate = new CodeInsertAndUpdate();
        insertAndUpdate.setIsSupportInsertAndUpdate(false);
        CodeGeneratorConfigDTO config = new CodeGeneratorConfigDTO();
        config.setBasic(basic);
        config.setInsertAndUpdate(insertAndUpdate);

        // 读取 ServiceImpl 模板的 import 变量，验证分页转换依赖未被错误移除。
        List<String> importPackageList = (List<String>) new ServiceImplVariableService()
                .getInjectVariablesMap(config).get("importPackageList");

        assertTrue(importPackageList.contains("import com.diluxue.diplus.base.common.util.BeanUtil;"));
        assertFalse(importPackageList.contains("import com.example.module.business.domain.dto.BusinessOrderAddDTO;"));
        assertFalse(importPackageList.contains("import com.example.module.business.domain.dto.BusinessOrderUpdateDTO;"));
    }

    /**
     * 验证 Long 字段与原有 Integer 标识字段的注解规则。
     *
     * 执行流程：构造 table_column 的 Long 和 Integer 字段 -> 生成新增 DTO 字段变量 ->
     * 校验 Long 不受表名和字段名限制，Integer 表格编号仍保持原有规则。
     */
    @Test
    void appliesLongAnnotationWithoutChangingIntegerIdentifierRule() {
        // table_column 的 tableId 原为特殊编号，Long 类型也必须按字符串传输。
        CodeField longField = entityField("table_id", "tableId", "Long");
        // 普通 Integer 不生成字符串注解。
        CodeField integerField = entityField("quantity", "quantity", "Integer");
        // 两个字段使用相同的新增表单配置以比较最终变量。
        CodeInsertAndUpdateField longFormField = new CodeInsertAndUpdateField();
        longFormField.setColumnName("table_id");
        longFormField.setRequiredFlag(false);
        CodeInsertAndUpdateField integerFormField = new CodeInsertAndUpdateField();
        integerFormField.setColumnName("quantity");
        integerFormField.setRequiredFlag(false);
        CodeGeneratorConfigDTO config = new CodeGeneratorConfigDTO();
        config.setTableName("table_column");
        config.setFields(List.of(longField, integerField));

        // 使用生产变量服务生成字段注解及依赖。
        AddDTOVariableService service = new AddDTOVariableService();
        ImmutablePair<List<String>, List<Map<String, Object>>> variables =
                service.getPackageListAndFields(List.of(longFormField, integerFormField), config);
        assertEquals("\n    @SerializeAsString", variables.getRight().get(0).get("serializeAsString"));
        assertNull(variables.getRight().get(1).get("serializeAsString"));
        assertTrue(variables.getLeft().contains("import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;"));

        // 同一表的 Integer tableId 保留原有数字契约和无注解导入。
        longField.setJavaType("Integer");
        variables = service.getPackageListAndFields(List.of(longFormField), config);
        assertNull(variables.getRight().get(0).get("serializeAsString"));
        assertFalse(variables.getLeft().contains("import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;"));
        // 其他表的 Integer 主键仍保留原有字符串契约。
        config.setTableName("business_order");
        longField.setFieldName("id");
        variables = service.getPackageListAndFields(List.of(longFormField), config);
        assertEquals("\n    @SerializeAsString", variables.getRight().get(0).get("serializeAsString"));
    }

    /**
     * 验证 TypeScript 配置生成的作者、RESTful 后端与前端接口契约及压缩包路径。
     *
     * 执行流程：组装包含增改、单批量删除和分页查询的 TypeScript 配置 -> 渲染后端和 TS 模板 ->
     * 校验前后端作者、HTTP 方法、路径与方法名一致及 JS 预览拒绝结果 -> 解压下载包并校验 Java、SQL 与 TS 输出目录 ->
     * 对比查询预览与下载内容 -> 验证标准表、非 id 主键表及无创建时间列表的默认排序边界。
     *
     * @throws IOException 读取生成压缩包失败时抛出
     */
    @Test
    void rendersRestfulTemplatesAndStableOutputPaths() throws IOException {
        // 创建可独立运行的模板服务，并注入历史 JSON Mapper 以复用生产反序列化规则
        CodeGeneratorTemplateService templateService = new CodeGeneratorTemplateService();
        ReflectionTestUtils.setField(templateService, "jsonUtil", jsonUtil);
        templateService.init();

        // 构造公共基础命名配置，作为所有模板的公共变量
        CodeBasic basic = new CodeBasic();
        basic.setModuleName("business");
        // 页面菜单应按业务目录菜单编号定位父节点，生成 SQL 不得再依赖固定菜单 ID。
        basic.setParentMenuNo("BUSINESS_ROOT");
        basic.setJavaClassName("BusinessOrder");
        basic.setJavaPackageName("com.example.module");
        basic.setDescription("业务订单");
        basic.setFrontAuthor("frontend-tester");
        basic.setBackendAuthor("backend-tester");
        basic.setFrontDate(LocalDateTime.of(2026, 8, 30, 0, 0));
        basic.setBackendDate(LocalDateTime.of(2026, 8, 30, 0, 0));
        // 显式选择 TypeScript，确保本测试验证已保存新配置的单一前端语言产物。
        basic.setFrontLanguage("ts");

        // 主键字段用于验证路径占位符及更新 DTO 保留 ID 的变量服务逻辑
        CodeField idField = new CodeField();
        idField.setColumnName("id");
        idField.setColumnComment("主键");
        idField.setLabel("编号");
        idField.setFieldName("id");
        idField.setJavaType("Long");
        idField.setJsType("string");
        idField.setPrimaryKeyFlag(true);
        idField.setAutoIncreaseFlag(false);

        // 普通字段用于验证表单和查询条件能够正常渲染
        CodeField nameField = new CodeField();
        nameField.setColumnName("name");
        nameField.setColumnComment("名称");
        nameField.setLabel("名称");
        nameField.setFieldName("name");
        nameField.setJavaType("String");
        nameField.setJsType("string");
        nameField.setPrimaryKeyFlag(false);
        nameField.setAutoIncreaseFlag(false);
        // 模拟 varchar(50) 列经服务端实时元数据回填后的结果，用于验证前后端长度校验生成。
        nameField.setDataType("varchar");
        nameField.setMaxLength(50L);

        // 多列模糊查询的第二个文本字段，用于验证 Lambda 条件按 OR 分组。
        CodeField aliasNameField = new CodeField();
        aliasNameField.setColumnName("alias_name");
        aliasNameField.setColumnComment("别名");
        aliasNameField.setLabel("别名");
        aliasNameField.setFieldName("aliasName");
        aliasNameField.setJavaType("String");
        aliasNameField.setJsType("string");
        aliasNameField.setPrimaryKeyFlag(false);
        aliasNameField.setAutoIncreaseFlag(false);
        // 等值查询字段使用 Long 类型，验证生成条件保持实体属性类型。
        CodeField ownerIdField = new CodeField();
        ownerIdField.setColumnName("owner_id");
        ownerIdField.setColumnComment("归属人标识");
        ownerIdField.setLabel("归属人");
        ownerIdField.setFieldName("ownerId");
        ownerIdField.setJavaType("Long");
        ownerIdField.setJsType("string");
        // Long 枚举值用于验证内部枚举保持原有声明。
        ownerIdField.setEnumName("OwnerEnum");
        ownerIdField.setPrimaryKeyFlag(false);
        ownerIdField.setAutoIncreaseFlag(false);
        // 普通 Long 数值同样需要字符串传输，且原有数字输入配置仍可使用。
        CodeField totalCountField = entityField("total_count", "totalCount", "Long");
        totalCountField.setJsType("number");
        // 指定日期查询字段验证 LocalDate 等值条件输出。
        CodeField businessDateField = new CodeField();
        businessDateField.setColumnName("business_date");
        businessDateField.setColumnComment("业务日期");
        businessDateField.setLabel("业务日期");
        businessDateField.setFieldName("businessDate");
        businessDateField.setJavaType("LocalDate");
        businessDateField.setJsType("string");
        businessDateField.setPrimaryKeyFlag(false);
        businessDateField.setAutoIncreaseFlag(false);
        // 日期范围字段验证开始和结束边界均转换为实体 Lambda 条件。
        CodeField createDateField = new CodeField();
        createDateField.setColumnName("create_date");
        createDateField.setColumnComment("创建日期");
        createDateField.setLabel("创建日期");
        createDateField.setFieldName("createDate");
        createDateField.setJavaType("LocalDate");
        createDateField.setJsType("string");
        createDateField.setPrimaryKeyFlag(false);
        createDateField.setAutoIncreaseFlag(false);
        // 枚举字段验证枚举校验注解与实体等值条件可共同生成。
        CodeField statusField = new CodeField();
        statusField.setColumnName("status");
        statusField.setColumnComment("状态");
        statusField.setLabel("状态");
        statusField.setFieldName("status");
        statusField.setJavaType("Integer");
        statusField.setJsType("number");
        statusField.setEnumName("BusinessOrderStatusEnum");
        statusField.setPrimaryKeyFlag(false);
        statusField.setAutoIncreaseFlag(false);
        // 字典字段验证保留原有 INSTR 匹配语义。
        CodeField categoryCodeField = new CodeField();
        categoryCodeField.setColumnName("category_code");
        categoryCodeField.setColumnComment("分类编码");
        categoryCodeField.setLabel("分类");
        categoryCodeField.setFieldName("categoryCode");
        categoryCodeField.setJavaType("String");
        categoryCodeField.setJsType("string");
        categoryCodeField.setDict("business_category");
        categoryCodeField.setPrimaryKeyFlag(false);
        categoryCodeField.setAutoIncreaseFlag(false);

        // 创建人字段用于验证实体模板改由 BaseEntity 统一承载公共审计属性。
        CodeField createByField = entityField("create_by", "createBy", "Long");
        // 创建时间字段用于验证实体模板不再重复输出自动填充属性。
        CodeField createTimeField = entityField("create_time", "createTime", "LocalDateTime");
        // 更新人字段用于验证四个公共审计属性均从生成实体中排除。
        CodeField updateByField = entityField("update_by", "updateBy", "Long");
        // 更新时间字段用于验证继承 BaseEntity 后不再生成重复时间属性。
        CodeField updateTimeField = entityField("update_time", "updateTime", "LocalDateTime");
        // 逻辑删除字段不属于 BaseEntity，用于验证过滤仅覆盖四个公共审计属性。
        CodeField deletedField = entityField("deleted", "deleted", "Integer");

        // 配置新增和更新字段，确保生成 AddDTO、UpdateDTO 及前端表单
        CodeInsertAndUpdateField formField = new CodeInsertAndUpdateField();
        formField.setColumnName("name");
        formField.setRequiredFlag(true);
        formField.setInsertFlag(true);
        formField.setUpdateFlag(true);
        formField.setFrontComponent("Input");
        CodeInsertAndUpdate insertAndUpdate = new CodeInsertAndUpdate();
        insertAndUpdate.setIsSupportInsertAndUpdate(true);
        // 模拟历史 JSON 缺少 pageType，反序列化后的服务端模型必须回退为抽屉。
        insertAndUpdate.setPageType(null);
        insertAndUpdate.setWidth(85);
        insertAndUpdate.setCountPerLine(1);
        // 枚举编辑字段与普通输入混合，覆盖组件导入和表单单列、多列渲染分支。
        CodeInsertAndUpdateField statusFormField = new CodeInsertAndUpdateField();
        // 使用查询与表格共用的枚举元数据，不另维护名称映射。
        statusFormField.setColumnName("status");
        statusFormField.setRequiredFlag(true);
        statusFormField.setInsertFlag(true);
        statusFormField.setUpdateFlag(true);
        statusFormField.setFrontComponent("EnumSelect");
        // 普通 Long 字段同时进入新增和更新模板。
        CodeInsertAndUpdateField totalCountFormField = new CodeInsertAndUpdateField();
        totalCountFormField.setColumnName("total_count");
        totalCountFormField.setRequiredFlag(false);
        totalCountFormField.setInsertFlag(true);
        totalCountFormField.setUpdateFlag(true);
        totalCountFormField.setFrontComponent("Input");
        insertAndUpdate.setFieldList(List.of(formField, statusFormField, totalCountFormField));

        // 开启单删与批删，覆盖两种 DELETE 路径和请求体契约
        CodeDelete delete = new CodeDelete();
        delete.setIsSupportDelete(true);
        delete.setIsPhysicallyDeleted(false);
        delete.setDeleteEnum("SingleAndBatch");

        // 配置六类查询条件，覆盖 DTO 到 Lambda Wrapper 的全部生成分支。
        CodeQueryField likeQueryField = new CodeQueryField();
        likeQueryField.setLabel("关键词");
        likeQueryField.setFieldName("keyword");
        likeQueryField.setQueryTypeEnum("Like");
        likeQueryField.setColumnNameList(List.of("name", "alias_name"));
        likeQueryField.setWidth("180px");
        CodeQueryField equalQueryField = new CodeQueryField();
        equalQueryField.setLabel("归属人");
        equalQueryField.setFieldName("ownerId");
        equalQueryField.setQueryTypeEnum("Equal");
        equalQueryField.setColumnNameList(List.of("owner_id"));
        equalQueryField.setWidth("180px");
        // 等值查询中的普通 Long 字段不依赖属性名识别。
        CodeQueryField totalCountQueryField = new CodeQueryField();
        totalCountQueryField.setLabel("总数");
        totalCountQueryField.setFieldName("totalCount");
        totalCountQueryField.setQueryTypeEnum("Equal");
        totalCountQueryField.setColumnNameList(List.of("total_count"));
        totalCountQueryField.setWidth("180px");
        CodeQueryField dateQueryField = new CodeQueryField();
        dateQueryField.setLabel("业务日期");
        dateQueryField.setFieldName("businessDate");
        dateQueryField.setQueryTypeEnum("Date");
        dateQueryField.setColumnNameList(List.of("business_date"));
        dateQueryField.setWidth("180px");
        CodeQueryField dateRangeQueryField = new CodeQueryField();
        dateRangeQueryField.setLabel("创建日期");
        dateRangeQueryField.setFieldName("createDate");
        dateRangeQueryField.setQueryTypeEnum("DateRange");
        dateRangeQueryField.setColumnNameList(List.of("create_date"));
        dateRangeQueryField.setWidth("180px");
        CodeQueryField enumQueryField = new CodeQueryField();
        enumQueryField.setLabel("状态");
        enumQueryField.setFieldName("status");
        enumQueryField.setQueryTypeEnum("Enum");
        enumQueryField.setColumnNameList(List.of("status"));
        enumQueryField.setWidth("180px");
        CodeQueryField dictQueryField = new CodeQueryField();
        dictQueryField.setLabel("分类");
        dictQueryField.setFieldName("categoryCode");
        dictQueryField.setQueryTypeEnum("Dict");
        dictQueryField.setColumnNameList(List.of("category_code"));
        dictQueryField.setWidth("180px");
        CodeTableField tableField = new CodeTableField();
        tableField.setColumnName("name");
        tableField.setLabel("名称");
        tableField.setFieldName("name");
        tableField.setShowFlag(true);
        tableField.setWidth(180);
        tableField.setEllipsisFlag(true);

        // 枚举展示列用于验证列表展示表达式与插件注册名一致。
        CodeTableField statusTableField = new CodeTableField();
        // 同一状态属性在查询、编辑和展示三个入口中保持一致。
        statusTableField.setColumnName("status");
        statusTableField.setLabel("状态");
        statusTableField.setFieldName("status");
        statusTableField.setShowFlag(true);
        statusTableField.setEllipsisFlag(false);
        // 列表返回值覆盖普通 Long 属性的注解和前端类型。
        CodeTableField totalCountTableField = new CodeTableField();
        totalCountTableField.setColumnName("total_count");
        totalCountTableField.setLabel("总数");
        totalCountTableField.setFieldName("totalCount");
        totalCountTableField.setShowFlag(true);
        totalCountTableField.setWidth(180);
        totalCountTableField.setEllipsisFlag(false);

        // 序列化完整配置实体，模拟生产环境中从数据库读取的 JSON 分区
        CodeGeneratorConfigEntity config = CodeGeneratorConfigEntity.builder()
                .tableName("business_order")
                .basic(jsonUtil.toJson(basic))
                .fields(jsonUtil.toJson(List.of(idField, nameField, aliasNameField, ownerIdField, totalCountField, businessDateField,
                        createDateField, statusField, categoryCodeField, createByField, createTimeField,
                        updateByField, updateTimeField, deletedField)))
                .insertAndUpdate(jsonUtil.toJson(insertAndUpdate))
                .deleteInfo(jsonUtil.toJson(delete))
                .queryFields(jsonUtil.toJson(List.of(likeQueryField, equalQueryField, totalCountQueryField, dateQueryField,
                        dateRangeQueryField, enumQueryField, dictQueryField)))
                .tableFields(jsonUtil.toJson(List.of(tableField, statusTableField, totalCountTableField)))
                .build();

        // 保存配置时宽度必须保留为 JSON number，供前端数值输入和服务端整数校验共享同一契约。
        assertTrue(config.getInsertAndUpdate().contains("\"width\":85"));
        assertFalse(config.getInsertAndUpdate().contains("\"width\":\"85\""));

        // 渲染后端 Controller 与 Service，验证路径和方法名保持一致
        String controller = templateService.generate("business_order", "java/controller/Controller.java", config);
        // 预览类名必须带管理端前缀，与下载归档中断言的文件名一致。
        assertTrue(controller.contains("public class AdminBusinessOrderController {"));
        String service = templateService.generate("business_order", "java/service/Service.java", config);
        String serviceImpl = templateService.generate("business_order", "java/service/impl/ServiceImpl.java", config);
        String queryDTO = templateService.generate("business_order", "java/domain/dto/query/QueryDTO.java", config);
        // 标准表必须按基类创建时间倒序，并以实际主键打破同一时间的并列顺序。
        assertTrue(queryDTO.contains(".orderByDesc(BusinessOrderEntity::getCreateTime, BusinessOrderEntity::getId)"));
        String dao = templateService.generate("business_order", "java/dao/Dao.java", config);
        String daoXml = templateService.generate("business_order", "java/dao/Dao.xml", config);
        String entity = templateService.generate("business_order", "java/domain/entity/Entity.java", config);
        // 直接读取实体模板，确保基础属性排除规则由模板自身显式表达而非只依赖变量服务预过滤。
        String entityTemplate = readTemplate("code-generator-template/java/domain/entity/Entity.java.vm");
        String updateDTO = templateService.generate("business_order", "java/domain/dto/UpdateDTO.java", config);
        // 同步渲染新增 DTO，验证长度校验在新增和更新入口的一致性。
        String addDTO = templateService.generate("business_order", "java/domain/dto/AddDTO.java", config);
        String vo = templateService.generate("business_order", "java/domain/vo/VO.java", config);
        String tsModel = templateService.generate("business_order", "ts/model.ts", config);
        // 对外传输类的普通 Long 字段使用相同注解，并导入实际使用的类型。
        for (String generated : List.of(addDTO, updateDTO, queryDTO, vo)) {
            assertTrue(generated.contains("import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;"));
            assertTrue(generated.replace("\r\n", "\n").contains("@SerializeAsString\n    private Long totalCount;"));
        }
        // 实体自有字段不生成字符串序列化注解，前端可接收字符串结果及原有数字输入。
        assertTrue(entity.contains("private Long totalCount;"));
        assertFalse(entity.contains("@SerializeAsString"));
        assertFalse(entity.contains("import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;"));
        assertTrue(tsModel.contains("totalCount: number | string;") || tsModel.contains("totalCount?: number | string;"));
        // 后端模板必须使用基础配置中的后端作者，禁止保留模板内硬编码作者。
        assertTrue(controller.contains("@author backend-tester"));
        // 前端模板必须使用基础配置中的前端作者，确保预览与下载尊重用户配置。
        assertTrue(tsModel.contains("@author frontend-tester"));
        assertTrue(controller.contains("package com.example.module.business.controller.admin;"));
        // 生成的 Controller 使用 Lombok 构造函数注入，依赖字段不可变且不再保留字段注入注解。
        assertTrue(controller.contains("import lombok.RequiredArgsConstructor;"));
        assertTrue(controller.contains("@RequiredArgsConstructor"));
        assertTrue(controller.contains("private final BusinessOrderService businessOrderService;"));
        assertFalse(controller.contains("@Resource"));
        assertTrue(controller.contains("@RequestMapping(\"/admin/business/business-order\")"));
        assertTrue(controller.contains("@GetMapping(\"/page\")"));
        assertTrue(controller.contains("queryPage(@ModelAttribute @Valid BusinessOrderQueryDTO queryDTO)"));
        assertTrue(controller.replace("\r\n", "\n").contains("@PostMapping\n"));
        assertTrue(controller.replace("\r\n", "\n").contains("@PutMapping\n"));
        assertTrue(controller.replace("\r\n", "\n").contains("@DeleteMapping\n"));
        assertTrue(controller.contains("@DeleteMapping(\"/{id}\")"));
        assertTrue(controller.contains("public ResponseDTO<Boolean> delete(@PathVariable Long id)"));
        // 只有新增返回主键字符串，保留修改和删除的行数判定。
        assertTrue(controller.contains("public ResponseDTO<String> add("));
        assertTrue(service.contains("String add("));
        assertTrue(serviceImpl.contains("public String add("));
        assertTrue(serviceImpl.contains("businessOrderEntity.getId()"));
        assertTrue(serviceImpl.contains("if (savedKey.isBlank())"));
        assertTrue(serviceImpl.contains("return savedKey;"));
        for (String method : List.of("update", "batchDelete", "delete")) {
            // 三层声明必须一致，确保生成后可以编译并传递真实布尔结果。
            assertTrue(controller.contains("public ResponseDTO<Boolean> " + method + "("));
            assertTrue(service.contains("boolean " + method + "("));
            assertTrue(serviceImpl.contains("public boolean " + method + "("));
        }
        // 新增未写入时抛出异常，不能返回一个尚未落库的主键。
        assertTrue(serviceImpl.contains("if (!super.save(businessOrderEntity))"));
        assertTrue(serviceImpl.contains("return super.updateById(businessOrderEntity);"));
        assertTrue(serviceImpl.contains("return super.removeByIds(idList);"));
        assertTrue(serviceImpl.contains("return super.removeById(id);"));
        // 空删除入参不访问数据库，返回明确的未写入结果。
        assertTrue(serviceImpl.replace("\r\n", "\n").contains("if (CollectionUtils.isEmpty(idList)) {\n            return false;"));
        assertTrue(serviceImpl.replace("\r\n", "\n").contains("if (null == id) {\n            return false;"));
        assertTrue(service.contains("interface BusinessOrderService extends IService<BusinessOrderEntity>"));
        assertTrue(serviceImpl.contains("class BusinessOrderServiceImpl extends ServiceImpl<BusinessOrderDao, BusinessOrderEntity>"));
        assertTrue(serviceImpl.contains("Page<BusinessOrderEntity> page = PageUtil.convert2PageQuery(queryDTO)"));
        assertTrue(serviceImpl.contains("super.list(page, queryDTO.toWrapper())"));
        assertTrue(serviceImpl.contains("BeanUtil.copyList(list, BusinessOrderVO.class)"));
        assertTrue(serviceImpl.contains("super.save(businessOrderEntity)"));
        assertTrue(serviceImpl.contains("super.updateById(businessOrderEntity)"));
        assertFalse(serviceImpl.contains("private BusinessOrderDao businessOrderDao"));
        assertTrue(queryDTO.contains("Wrapper<BusinessOrderEntity> toWrapper()"));
        // 只登记实际展示的列，匹配用实体 getter，表头排序先于已有的默认稳定排序。
        assertTrue(queryDTO.contains("@PageParam.Headers({\"name\", \"status\", \"totalCount\"})"));
        assertTrue(queryDTO.contains("Map.entry(\"totalCount\", BusinessOrderEntity::getTotalCount)"));
        assertFalse(queryDTO.contains("Map.entry(\"ownerId\""));
        assertTrue(queryDTO.contains("PageUtil.applyHeaders(this,"));
        assertTrue(queryDTO.indexOf("PageUtil.applyHeaders(this,") < queryDTO.indexOf(".orderByDesc("));
        // 主键未勾选为显示列时仍需随 VO 返回，防止勾选、编辑和删除失去行标识。
        assertTrue(vo.replace("\r\n", "\n").contains("@SerializeAsString\n    private Long id;"));
        assertTrue(tsModel.contains("id: string;"));
        assertTrue(tsModel.contains("BusinessOrderQueryDTO extends HeaderQuery"));
        assertTrue(tsModel.contains("savedRecordId?: string;"));
        assertTrue(queryDTO.contains("private Long savedRecordId;"));
        assertTrue(queryDTO.contains(".eq(savedRecordId != null, BusinessOrderEntity::getId, savedRecordId)"));
        // 多列检索采用查询别名，日期范围清空时允许空值。
        assertTrue(tsModel.contains("keyword?: string;"));
        assertTrue(tsModel.contains("createDate?: string[] | null;"));
        assertTrue(queryDTO.contains(".and("));
        assertTrue(queryDTO.contains("BusinessOrderEntity::getName"));
        assertTrue(queryDTO.contains("BusinessOrderEntity::getAliasName"));
        assertTrue(queryDTO.contains(".or()"));
        assertTrue(queryDTO.contains("StrUtil.isNotBlank(keyword)"));
        assertTrue(queryDTO.contains("BusinessOrderEntity::getOwnerId"));
        assertTrue(queryDTO.contains("BusinessOrderEntity::getBusinessDate"));
        assertTrue(queryDTO.contains("createDateBegin != null"));
        assertTrue(queryDTO.contains("createDateEnd != null"));
        assertTrue(queryDTO.contains("BusinessOrderEntity::getCreateDate"));
        assertTrue(queryDTO.contains("BusinessOrderEntity::getStatus"));
        assertTrue(queryDTO.contains(".ge("));
        assertTrue(queryDTO.contains(".le("));
        assertTrue(queryDTO.contains("INSTR(category_code, {0}) > 0"));
        assertFalse(dao.contains("queryPage"));
        assertFalse(dao.contains("Page"));
        assertFalse(daoXml.contains("updateDeleted"));
        assertTrue(daoXml.contains("namespace=\"com.example.module.business.dao.BusinessOrderDao\""));
        assertTrue(daoXml.contains("<sql id=\"base_columns\">"));
        assertFalse(daoXml.contains("<select"));
        assertFalse(daoXml.contains("<resultMap"));
        assertFalse(entity.contains("autoResultMap = true"));
        assertTrue(entityTemplate.contains("!$baseEntityColumnNames.contains($field.columnName)"));
        // 生成实体必须继承公共基类，并使用适配继承关系的 Lombok 注解。
        assertTrue(entity.contains("public class BusinessOrderEntity extends BaseEntity"));
        assertTrue(entity.contains("@EqualsAndHashCode(callSuper = true)"));
        assertTrue(entity.contains("@NoArgsConstructor"));
        assertTrue(entity.contains("@SuperBuilder"));
        // 主键注解跟随全局策略，生成结果不得附带不再使用的 IdType 导入。
        assertTrue(entity.replace("\r\n", "\n").contains("@TableId\n    private Long id;"));
        assertFalse(entity.contains("IdType"));
        // 四个公共审计属性只能由 BaseEntity 声明，实体模板不得重复输出。
        assertFalse(entity.contains("private Long createBy;"));
        assertFalse(entity.contains("private LocalDateTime createTime;"));
        assertFalse(entity.contains("private Long updateBy;"));
        assertFalse(entity.contains("private LocalDateTime updateTime;"));
        assertFalse(entity.contains("FieldFill"));
        assertTrue(entity.contains("private Integer deleted;"));
        assertTrue(updateDTO.contains("private Long id;"));
        // varchar(50) 字段必须在新增和更新 DTO 中生成 jakarta @Size 长度校验，前后端校验同源。
        assertTrue(addDTO.contains("@Size(max = 50, message = \"名称最多50字符\")"));
        assertTrue(addDTO.contains("import jakarta.validation.constraints.Size;"));
        assertTrue(updateDTO.contains("@Size(max = 50, message = \"名称最多50字符\")"));
        assertTrue(updateDTO.contains("import jakarta.validation.constraints.Size;"));
        assertTrue(tsModel.contains("export interface BusinessOrderVO"));

        // 渲染 TS API 及表单、列表模板，验证所选前端调用方使用同一组 RESTful 方法名。
        String tsApi = templateService.generate("business_order", "ts/api.ts", config);
        String tsList = templateService.generate("business_order", "ts/list.vue", config);
        String tsForm = templateService.generate("business_order", "ts/form.vue", config);
        // TypeScript 和 JavaScript 模板共用相同公共组件、插件与工具入口。
        for (String language : List.of("ts", "js")) {
            // 预览入口按持久化语言校验模板，当前轮次同步切换完整基础配置。
            basic.setFrontLanguage(language);
            config.setBasic(jsonUtil.toJson(basic));
            // 真实渲染列表，核对枚举筛选、展示和公共样式名称。
            String generatedList = templateService.generate("business_order", language + "/list.vue", config);
            // 真实渲染表单，核对编辑组件及导入路径。
            String generatedForm = templateService.generate("business_order", language + "/form.vue", config);
            // 查询与编辑必须能解析到同一个已发布组件。
            assertTrue(generatedList.contains("<EnumSelect "));
            assertTrue(generatedForm.contains("<EnumSelect "));
            assertTrue(generatedList.contains("import EnumSelect from '/@/components/framework/enum-select/index.vue'"));
            assertTrue(generatedForm.contains("import EnumSelect from '/@/components/framework/enum-select/index.vue'"));
            // 枚举展示、异步加载、异常记录和布局样式使用实际公共实现。
            assertTrue(generatedList.contains("$enumPlugin.getDescByValue('BUSINESS_ORDER_STATUS_ENUM', text)"));
            assertTrue(generatedList.contains("<RecordTable"));
            assertTrue(generatedList.contains(":query=\"queryForm\""));
            assertTrue(generatedList.contains("@query-change=\"onSearch\""));
            // 未绑定 model 时只有 submit 会触发。重置与查询的间距由查询栏统一控制。
            assertTrue(generatedList.contains("@submit=\"onSearch\""));
            assertFalse(generatedList.contains("@finish=\"onSearch\""));
            assertFalse(generatedList.contains("margin-left10"));
            assertTrue(generatedList.contains("headerFilters: []"));
            assertTrue(generatedList.contains("headerSort: undefined"));
            assertTrue(generatedList.contains("class=\"record-count\""));
            // 字典配置存放真实字典编码，列表不依赖已移除的前端字典编码常量。
            assertTrue(generatedList.contains("dict-code=\"business_category\""));
            assertFalse(generatedList.contains("DICT_CODE_ENUM"));
            assertTrue(generatedList.contains("class=\"table-setting-block\""));
            assertTrue(generatedForm.contains("import { errorReporter } from '/@/lib/error-reporter'"));
            assertTrue(generatedList.contains("class=\"table-btn-block\""));
            // 新建入口不传点击事件，重置范围包含主键，编辑只复制表单字段及独立的图片等数据。
            assertTrue(generatedList.contains("@click=\"showForm()\""));
            assertTrue(generatedForm.contains("id: undefined,"));
            assertEquals(1, generatedForm.split("id: undefined,", -1).length - 1);
            assertTrue(generatedForm.contains("_.cloneDeep(_.pick(rowData, Object.keys(formDefault)))"));
            // 两种前端都通过原分页查询按主键回读，不允许用保存回执或列表首行替代最新记录。
            assertTrue(generatedForm.contains("businessOrderApi.queryPage({ pageNum: 1, pageSize: 2, savedRecordId: id })"));
            assertTrue(generatedForm.contains("data?.list?.length === 1"));
            assertTrue(generatedForm.contains("String(key) !== id"));
            assertTrue(generatedForm.contains("fill(latest);"));
            assertTrue(generatedForm.contains("panel.value?.resetChanges?.()"));
            assertTrue(generatedForm.contains("concealed.value = true;"));
            assertFalse(generatedForm.substring(generatedForm.indexOf("async function onSubmit()")).contains("onClose()"));
            assertTrue(generatedList.contains("list.refreshAfterSave(() => queryData(), id)"));
        }
        // 后续归档继续检验本场景原有的 TypeScript 发布配置。
        basic.setFrontLanguage("ts");
        config.setBasic(jsonUtil.toJson(basic));
        // 后端生成产物必须继续引用本工程工具，不能绑定到第三方同名类。
        assertTrue(serviceImpl.contains("import com.diluxue.diplus.base.common.util.BeanUtil;"));
        assertTrue(serviceImpl.contains("import com.diluxue.diplus.base.common.util.PageUtil;"));
        String menuSql = templateService.generate("business_order", "sql/Menu.sql", config);
        assertTrue(tsApi.contains("getRequest('/admin/business/business-order/page', param)"));
        assertTrue(tsApi.contains("postRequest('/admin/business/business-order', param)"));
        assertTrue(tsApi.contains("putRequest('/admin/business/business-order', param)"));
        assertTrue(tsApi.contains("deleteRequest('/admin/business/business-order/' + id)"));
        assertTrue(tsApi.contains("deleteRequest('/admin/business/business-order', idList)"));
        assertTrue(tsList.contains("Api.queryPage(queryForm)"));
        assertTrue(tsForm.contains("Api.update(form as BusinessOrderUpdateDTO)"));
        // TypeScript 默认值允许清空更新主键，同时保留新增字段类型。
        assertTrue(tsForm.contains("const formDefault: Partial<BusinessOrderAddDTO & BusinessOrderUpdateDTO>"));
        // API 与页面必须分别使用同目录相对路径和跨目录绝对路径导入同一个模型文件。
        assertTrue(tsApi.contains("from './business-order-model'"));
        assertTrue(tsList.contains("from '/@/api/business/business/business-order/business-order-model'"));
        assertTrue(tsForm.contains("from '/@/api/business/business/business-order/business-order-model'"));
        // 前端表单同步生成组件 maxlength、字数统计以及提交时触发的 rules max 校验。
        assertTrue(tsForm.contains(":maxlength=\"50\""));
        assertTrue(tsForm.contains(":show-count=\"true\""));
        assertTrue(tsForm.contains("max: 50"));
        // 公共可调宽度侧栏接管表单布局，不能用历史固定百分比遮挡左侧列表。
        assertTrue(tsForm.contains("<RecordPanel"));
        assertFalse(tsForm.contains("width=\"85%\""));
        assertFalse(tsForm.contains("<a-drawer"));
        assertTrue(menuSql.contains("'/business/business/business-order/list.vue'"));
        // 菜单路由使用模块、功能、页面三级路径，父节点按未删除目录或菜单的编号解析。
        assertTrue(menuSql.contains("WHERE menu_no = 'BUSINESS_ROOT'"));
        assertTrue(menuSql.contains("AND menu_type IN (1, 2)"));
        assertTrue(menuSql.contains("AND deleted = 0"));
        assertTrue(menuSql.contains("`menu_no`, `menu_name`, `menu_type`"));
        assertTrue(menuSql.contains("'BUSINESS_ORDER', '业务订单', 2, @parent_menu_id, 1"));
        // 按钮功能点不写菜单编号，继续依赖数据库默认空字符串。
        String buttonPermissionSql = menuSql.substring(menuSql.indexOf("-- 按钮权限"));
        assertFalse(buttonPermissionSql.contains("`menu_no`"));
        // 所有 SQL 变量均使用 SET 包裹标量子查询，避免依赖 SELECT ... INTO 语法。
        assertTrue(menuSql.contains("SET @menu_id = (SELECT COALESCE(MAX(id), 0) FROM menu);"));
        assertTrue(menuSql.contains("SET @parent_menu_id = ("));
        assertTrue(menuSql.contains("SET @role_id = (SELECT id FROM role WHERE role_code = 'PLATFORM_ADMIN');"));
        assertTrue(menuSql.contains("SET @role_menu_id = (SELECT COALESCE(MAX(id), 0) FROM role_menu);"));
        assertFalse(menuSql.contains(" INTO @"));
        assertTrue(menuSql.contains("SET @menu_id = @menu_id + 1;"));
        assertTrue(menuSql.contains("SET @role_menu_id = @role_menu_id + 1;"));
        assertFalse(menuSql.contains("VALUES (@menu_id +"));

        // 请求未选中的 JS 模板必须在预览入口快速失败，避免界面语言与服务端预览结果不一致。
        BusinessException incompatiblePreviewException = assertThrows(BusinessException.class,
                () -> templateService.generate("business_order", "js/api.js", config));
        // 异常文本必须同时指明已选语言和被拒绝的模板路径，方便调用方定位配置冲突。
        assertTrue(incompatiblePreviewException.getMessage().contains("ts"));
        assertTrue(incompatiblePreviewException.getMessage().contains("js/api.js"));

        // 生成完整压缩包并读取条目，确认 TS 配置按 vue、java、sql 三类顶级目录归档。
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        templateService.zipGeneratedFiles(output, "business_order", config);
        List<String> entries = new ArrayList<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(output.toByteArray()), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                entries.add(entry.getName());
                // 控制器的下载内容必须与预览一致，避免仅目录迁移而包声明仍使用旧结构。
                if (entry.getName().endsWith("/AdminBusinessOrderController.java")) {
                    // 读取当前控制器条目并与已验证包名的预览源码比较。
                    assertEquals(controller, new String(zip.readAllBytes(), StandardCharsets.UTF_8));
                }
                // 下载中的查询 DTO 必须与预览完全一致，避免默认排序只在其中一个入口生效。
                if (entry.getName().endsWith("/BusinessOrderQueryDTO.java")) {
                    // 当前压缩条目的源码供预览与下载契约比对。
                    String archivedQueryDTO = new String(zip.readAllBytes(), StandardCharsets.UTF_8);
                    // 检查包含默认排序的完整生成内容，兼顾筛选条件和 import 不发生分叉。
                    assertEquals(queryDTO, archivedQueryDTO);
                }
                // 内部枚举保留 Long 声明，不生成对外序列化注解。
                if (entry.getName().endsWith("/OwnerEnum.java")) {
                    String enumSource = new String(zip.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
                    assertTrue(enumSource.contains("private final Long value;"));
                    assertFalse(enumSource.contains("@SerializeAsString"));
                    assertFalse(enumSource.contains("import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;"));
                }
            }
        }
        // 下载归档只保留 java、sql、vue，管理端工程目录及其文件不得输出。
        assertFalse(entries.stream().anyMatch(entryName -> entryName.startsWith("heying-health-boot/")));
        assertTrue(entries.contains("java/src/main/java/com/example/module/business/service/BusinessOrderService.java"));
        // 管理端控制器必须归档在与 service 同级的 controller/admin 包内。
        assertTrue(entries.contains("java/src/main/java/com/example/module/business/controller/admin/AdminBusinessOrderController.java"));
        // 必须实际生成查询 DTO，避免压缩包中缺文件时跳过内容一致性断言。
        assertTrue(entries.contains("java/src/main/java/com/example/module/business/domain/dto/query/BusinessOrderQueryDTO.java"));
        assertTrue(entries.contains("java/src/main/java/com/example/module/business/constant/OwnerEnum.java"));
        assertTrue(entries.contains("java/src/main/java/com/example/module/business/service/impl/BusinessOrderServiceImpl.java"));
        assertTrue(entries.contains("java/src/main/java/com/example/module/business/dao/BusinessOrderDao.java"));
        assertTrue(entries.contains("java/src/main/resources/mapper/business/BusinessOrderDao.xml"));
        assertTrue(entries.contains("sql/BusinessOrderMenu.sql"));
        assertTrue(entries.contains("vue/src/api/business/business/business-order/business-order-api.ts"));
        assertTrue(entries.contains("vue/src/api/business/business/business-order/business-order-model.ts"));
        assertTrue(entries.contains("vue/src/constants/business/business/business-order/business-order-const.ts"));
        // 前端页面保留在 views 目录，模型不再混入页面实现目录。
        assertTrue(entries.contains("vue/src/views/business/business/business-order/list.vue"));
        assertTrue(entries.contains("vue/src/views/business/business/business-order/form.vue"));
        assertFalse(entries.contains("vue/src/views/business/business/business-order/business-order-model.ts"));
        assertFalse(entries.stream().anyMatch(entryName -> entryName.startsWith("vue/js/")));

        // 旧配置中可能显式保存了 modal，仍沿用同一个可调侧栏。
        insertAndUpdate.setPageType("modal");
        config.setInsertAndUpdate(jsonUtil.toJson(insertAndUpdate));
        // 通过预览验证历史配置也接入统一侧栏。
        String modalTsForm = templateService.generate("business_order", "ts/form.vue", config);
        assertTrue(modalTsForm.contains("<RecordPanel"));
        assertFalse(modalTsForm.contains("<a-modal"));

        // 父菜单编号包含引号和反斜杠时，预览 SQL 必须转义以维持字面量边界。
        basic.setParentMenuNo("BUSINESS_ROOT'\\");
        config.setBasic(jsonUtil.toJson(basic));
        // 生成含特殊字符的菜单 SQL，用于验证父菜单编号的 SQL 转义。
        String escapedParentMenuSql = templateService.generate("business_order", "sql/Menu.sql", config);
        assertTrue(escapedParentMenuSql.contains("WHERE menu_no = 'BUSINESS_ROOT''\\\\'"));

        // 校验可选父菜单编码的请求边界，保留最多 50 字符限制。
        try (var validatorFactory = Validation.buildDefaultValidatorFactory()) {
            // 使用生产参数校验器验证 null、空串、纯空白及长度上限。
            Validator validator = validatorFactory.getValidator();
            // 每个值均应允许保存，并在预览与下载中生成顶级菜单。
            for (String parentMenuNo : new String[]{null, "", "   "}) {
                // 模拟客户端省略或清空上级菜单编码。
                basic.setParentMenuNo(parentMenuNo);
                // 验证可选字段不会被请求参数校验拦截。
                assertTrue(validator.validateProperty(basic, "parentMenuNo").isEmpty());
                // 保存当前基础配置供模板渲染与下载读取。
                config.setBasic(jsonUtil.toJson(basic));
                // 渲染菜单 SQL，验证顶级菜单无需查询空编码父节点。
                String rootMenuSql = templateService.generate("business_order", "sql/Menu.sql", config);
                // 顶级菜单遵循系统 parent_id 为 0 的约定。
                assertTrue(rootMenuSql.contains("SET @parent_menu_id = 0;"));
                // 空编码不能落入按编号查询父节点的分支。
                assertFalse(rootMenuSql.contains("WHERE menu_no ="));
                // 下载必须同样接受缺失和空白编码，且输出有效归档。
                ByteArrayOutputStream rootArchive = new ByteArrayOutputStream();
                // 通过生产下载入口验证空值不会阻断归档生成。
                templateService.zipGeneratedFiles(rootArchive, "business_order", config);
                // 归档应包含前面已验证的顶级菜单 SQL。
                try (ZipInputStream rootZip = new ZipInputStream(new ByteArrayInputStream(rootArchive.toByteArray()))) {
                    // 遍历归档项以定位菜单脚本。
                    ZipEntry rootEntry;
                    // 记录是否找到菜单脚本，防止空归档误通过。
                    boolean foundRootMenu = false;
                    while ((rootEntry = rootZip.getNextEntry()) != null) {
                        // 只检查当前业务菜单脚本的父节点定义。
                        if ("sql/BusinessOrderMenu.sql".equals(rootEntry.getName())) {
                            // 下载脚本必须与预览结果完全一致。
                            assertEquals(rootMenuSql, new String(rootZip.readAllBytes(), StandardCharsets.UTF_8));
                            foundRootMenu = true;
                        }
                    }
                    // 归档中必须存在菜单脚本。
                    assertTrue(foundRootMenu);
                }
            }
            // 正好 50 字符仍允许保存。
            basic.setParentMenuNo("A".repeat(50));
            // 验证长度上限为闭区间。
            assertTrue(validator.validateProperty(basic, "parentMenuNo").isEmpty());
            // 超过 50 字符必须继续被拒绝。
            basic.setParentMenuNo("A".repeat(51));
            // 必填限制移除后，长度约束仍然有效。
            assertFalse(validator.validateProperty(basic, "parentMenuNo").isEmpty());
        }

        // js 表单模板与 ts 模板共享同一长度校验片段，通过模板文本校验契约，无需切换前端语言渲染。
        String jsFormTemplate = readTemplate("code-generator-template/js/form.vue.vm");
        assertTrue(jsFormTemplate.contains("#if($field.maxLength) :maxlength=\"${field.maxLength}\" :show-count=\"true\"#end"));
        assertTrue(jsFormTemplate.contains("max: ${field.maxLength}"));

        // 从标准表配置派生非 id 主键，验证排序引用 Java 属性而非硬编码数据库列名。
        List<CodeField> nonIdFields = jsonUtil.fromJsonList(config.getFields(), CodeField.class);
        // 第一列是本测试已配置的主键，改为常见的业务主键命名。
        nonIdFields.get(0).setColumnName("order_id");
        // Java getter 必须跟随属性命名变化。
        nonIdFields.get(0).setFieldName("orderId");
        // 仅替换字段元数据，其他筛选配置保留原样。
        config.setFields(jsonUtil.toJson(nonIdFields));
        // 渲染非 id 主键配置，检查稳定排序列的实际 getter。
        String nonIdQueryDTO = templateService.generate("business_order", "java/domain/dto/query/QueryDTO.java", config);
        // 默认排序不得继续使用 getId。
        assertTrue(nonIdQueryDTO.contains(".orderByDesc(BusinessOrderEntity::getCreateTime, BusinessOrderEntity::getOrderId)"));

        // 删除创建时间元数据，模拟不含公共创建时间列的历史非标准表。
        nonIdFields.removeIf(field -> "create_time".equals(field.getColumnName()));
        // 将缺列场景交给同一生产渲染链路。
        config.setFields(jsonUtil.toJson(nonIdFields));
        // 无创建时间列时保持原默认排序行为，避免生成不可执行 SQL。
        String noCreateTimeQueryDTO = templateService.generate("business_order", "java/domain/dto/query/QueryDTO.java", config);
        // 不应生成任何默认排序方法调用。
        assertFalse(noCreateTimeQueryDTO.contains(".orderByDesc("));
    }

    /**
     * 验证 JSON 字段在实体、表单、VO、XML、TypeScript 模型、动态预览和按语言筛选压缩包中的强类型生成契约。
     *
     * 执行流程：构造 String、Long 基础数组、生成对象、对象数组与引用对象配置 -> 渲染 Java、TS 与动态文件 ->
     * 校验实体复用 Jackson、XML 精确 TypeHandler 与动态文件边界 -> 分别解压 TS、JS 下载包并确认语言筛选不影响动态 Java 文件。
     *
     * @throws IOException 读取生成压缩包失败时抛出
     */
    @Test
    void rendersStronglyTypedJsonFieldsAcrossTemplatesAndArchive() throws IOException {
        // 创建独立模板服务并注入测试 JSON 工具，保证动态预览和下载走生产同一渲染入口。
        CodeGeneratorTemplateService templateService = new CodeGeneratorTemplateService();
        ReflectionTestUtils.setField(templateService, "jsonUtil", jsonUtil);
        templateService.init();

        // 构造本模块的基础命名配置，所有 JSON BO、TypeHandler 和 TS 模型应写入该包路径。
        CodeBasic basic = new CodeBasic();
        basic.setModuleName("care");
        // 页面菜单按业务目录菜单编号定位父节点，供 TypeScript 与 JavaScript 两种生成链路共同验证。
        basic.setParentMenuNo("CARE_ROOT");
        basic.setJavaClassName("CarePlan");
        basic.setJavaPackageName("com.example.module");
        basic.setDescription("照护计划");
        basic.setFrontAuthor("tester");
        basic.setBackendAuthor("tester");
        basic.setFrontDate(LocalDateTime.of(2026, 9, 2, 0, 0));
        basic.setBackendDate(LocalDateTime.of(2026, 9, 2, 0, 0));
        // 显式选择 TypeScript，作为动态 JSON 文件与 TS 前端产物共同归档的基线配置。
        basic.setFrontLanguage("ts");

        // 构造主键字段，更新模型必须保留它作为定位条件。
        CodeField idField = new CodeField();
        idField.setColumnName("id");
        idField.setColumnComment("主键");
        idField.setLabel("编号");
        idField.setFieldName("id");
        idField.setJavaType("Long");
        idField.setJsType("string");
        idField.setDataType("bigint");
        idField.setPrimaryKeyFlag(true);
        idField.setAutoIncreaseFlag(false);

        // 构造普通字段，验证 JSON 结果映射开启后普通列仍通过 autoMapping 返回。
        CodeField nameField = new CodeField();
        nameField.setColumnName("plan_name");
        nameField.setColumnComment("计划名称");
        nameField.setLabel("计划名称");
        nameField.setFieldName("planName");
        nameField.setJavaType("String");
        nameField.setJsType("string");
        nameField.setDataType("varchar");
        nameField.setPrimaryKeyFlag(false);
        nameField.setAutoIncreaseFlag(false);

        // 构造 BASIC_ARRAY 字段，预期生成 List<String> 并在实体和 XML 中复用 JacksonTypeHandler。
        CodeField tagCodesField = new CodeField();
        tagCodesField.setColumnName("tag_codes");
        tagCodesField.setColumnComment("标签编码");
        tagCodesField.setLabel("标签编码");
        tagCodesField.setFieldName("tagCodes");
        tagCodesField.setJavaType("String");
        tagCodesField.setJsType("string");
        tagCodesField.setDataType("json");
        tagCodesField.setPrimaryKeyFlag(false);
        tagCodesField.setAutoIncreaseFlag(false);
        CodeJsonConfig tagCodesConfig = new CodeJsonConfig();
        tagCodesConfig.setShape(CodeJsonShapeEnum.BASIC_ARRAY.getValue());
        tagCodesConfig.setScalarType(CodeJsonScalarTypeEnum.STRING.getValue());
        tagCodesField.setJsonConfig(tagCodesConfig);

        // 构造 Long 基础数组字段，预期实体复用 Jackson，XML 复用 base 模块共享泛型处理器且不生成动态文件。
        CodeField visitDaysField = new CodeField();
        visitDaysField.setColumnName("visit_days");
        visitDaysField.setColumnComment("到访日期编号");
        visitDaysField.setLabel("到访日期编号");
        visitDaysField.setFieldName("visitDays");
        visitDaysField.setJavaType("String");
        visitDaysField.setJsType("string");
        visitDaysField.setDataType("json");
        visitDaysField.setPrimaryKeyFlag(false);
        visitDaysField.setAutoIncreaseFlag(false);
        CodeJsonConfig visitDaysConfig = new CodeJsonConfig();
        visitDaysConfig.setShape(CodeJsonShapeEnum.BASIC_ARRAY.getValue());
        visitDaysConfig.setScalarType(CodeJsonScalarTypeEnum.LONG.getValue());
        visitDaysField.setJsonConfig(visitDaysConfig);

        // 构造 GENERATED 单对象字段，预期生成独立 AddressInfo BO 并使用 JacksonTypeHandler。
        CodeField addressField = new CodeField();
        addressField.setColumnName("address");
        addressField.setColumnComment("服务地址");
        addressField.setLabel("服务地址");
        addressField.setFieldName("address");
        addressField.setJavaType("String");
        addressField.setJsType("string");
        addressField.setDataType("json");
        addressField.setPrimaryKeyFlag(false);
        addressField.setAutoIncreaseFlag(false);
        CodeJsonGeneratedProperty provinceProperty = new CodeJsonGeneratedProperty();
        provinceProperty.setFieldName("province");
        provinceProperty.setLabel("省份");
        provinceProperty.setScalarType(CodeJsonScalarTypeEnum.STRING.getValue());
        CodeJsonGeneratedProperty serviceDateProperty = new CodeJsonGeneratedProperty();
        serviceDateProperty.setFieldName("serviceDate");
        serviceDateProperty.setLabel("服务日期");
        serviceDateProperty.setScalarType(CodeJsonScalarTypeEnum.LOCAL_DATE.getValue());
        // 生成 JSON 对象内的普通 Long 属性也必须使用字符串序列化。
        CodeJsonGeneratedProperty distanceProperty = new CodeJsonGeneratedProperty();
        distanceProperty.setFieldName("distance");
        distanceProperty.setLabel("距离");
        distanceProperty.setScalarType(CodeJsonScalarTypeEnum.LONG.getValue());
        CodeJsonGeneratedType addressType = new CodeJsonGeneratedType();
        addressType.setTypeName("AddressInfo");
        addressType.setProperties(List.of(provinceProperty, serviceDateProperty, distanceProperty));
        CodeJsonConfig addressConfig = new CodeJsonConfig();
        addressConfig.setShape(CodeJsonShapeEnum.OBJECT.getValue());
        addressConfig.setObjectSource(CodeJsonObjectSourceEnum.GENERATED.getValue());
        addressConfig.setGeneratedType(addressType);
        addressField.setJsonConfig(addressConfig);

        // 构造 GENERATED 对象数组字段，预期生成 List<CareItem> 及字段专用 TypeHandler。
        CodeField careItemsField = new CodeField();
        careItemsField.setColumnName("care_items");
        careItemsField.setColumnComment("照护项目");
        careItemsField.setLabel("照护项目");
        careItemsField.setFieldName("careItems");
        careItemsField.setJavaType("String");
        careItemsField.setJsType("string");
        careItemsField.setDataType("json");
        careItemsField.setPrimaryKeyFlag(false);
        careItemsField.setAutoIncreaseFlag(false);
        CodeJsonGeneratedProperty itemNameProperty = new CodeJsonGeneratedProperty();
        itemNameProperty.setFieldName("itemName");
        itemNameProperty.setLabel("项目名称");
        itemNameProperty.setScalarType(CodeJsonScalarTypeEnum.STRING.getValue());
        CodeJsonGeneratedProperty countProperty = new CodeJsonGeneratedProperty();
        countProperty.setFieldName("count");
        countProperty.setLabel("数量");
        countProperty.setScalarType(CodeJsonScalarTypeEnum.INTEGER.getValue());
        CodeJsonGeneratedType careItemType = new CodeJsonGeneratedType();
        careItemType.setTypeName("CareItem");
        careItemType.setProperties(List.of(itemNameProperty, countProperty));
        CodeJsonConfig careItemsConfig = new CodeJsonConfig();
        careItemsConfig.setShape(CodeJsonShapeEnum.OBJECT_ARRAY.getValue());
        careItemsConfig.setObjectSource(CodeJsonObjectSourceEnum.GENERATED.getValue());
        careItemsConfig.setGeneratedType(careItemType);
        careItemsField.setJsonConfig(careItemsConfig);

        // 构造 REFERENCED 单对象字段，预期仅导入既有 Java/TypeScript 类型而不生成重复 BO。
        CodeField profileField = new CodeField();
        profileField.setColumnName("profile");
        profileField.setColumnComment("服务对象档案");
        profileField.setLabel("服务对象档案");
        profileField.setFieldName("profile");
        profileField.setJavaType("String");
        profileField.setJsType("string");
        profileField.setDataType("json");
        profileField.setPrimaryKeyFlag(false);
        profileField.setAutoIncreaseFlag(false);
        CodeJsonReferencedType profileType = new CodeJsonReferencedType();
        profileType.setJavaQualifiedName("com.example.shared.ProfilePayload");
        profileType.setTypescriptTypeName("ProfilePayload");
        profileType.setTypescriptImportPath("/@/types/profile-payload");
        CodeJsonConfig profileConfig = new CodeJsonConfig();
        profileConfig.setShape(CodeJsonShapeEnum.OBJECT.getValue());
        profileConfig.setObjectSource(CodeJsonObjectSourceEnum.REFERENCED.getValue());
        profileConfig.setReferencedType(profileType);
        profileField.setJsonConfig(profileConfig);

        // 配置新增、更新字段，覆盖 JSON 类型在 AddDTO 与 UpdateDTO 的 import 和声明。
        List<CodeInsertAndUpdateField> formFields = new ArrayList<>();
        for (CodeField field : List.of(nameField, tagCodesField, visitDaysField, addressField, careItemsField, profileField)) {
            // 为每个测试字段建立可新增、可更新的表单配置，确保各类 JSON 分支都会进入表单模板。
            CodeInsertAndUpdateField formField = new CodeInsertAndUpdateField();
            formField.setColumnName(field.getColumnName());
            formField.setRequiredFlag(false);
            formField.setInsertFlag(true);
            formField.setUpdateFlag(true);
            formField.setFrontComponent("Input");
            formFields.add(formField);
        }
        CodeInsertAndUpdate insertAndUpdate = new CodeInsertAndUpdate();
        insertAndUpdate.setIsSupportInsertAndUpdate(true);
        insertAndUpdate.setPageType("drawer");
        insertAndUpdate.setWidth(85);
        insertAndUpdate.setCountPerLine(1);
        insertAndUpdate.setFieldList(formFields);

        // 关闭删除能力，当前测试只关注 JSON 类型生成而不改变删除模板覆盖范围。
        CodeDelete delete = new CodeDelete();
        delete.setIsSupportDelete(false);
        delete.setIsPhysicallyDeleted(false);
        delete.setDeleteEnum("Single");

        // 配置普通字段查询，避免 JSON 字段参与无关的 SQL 查询条件断言。
        CodeQueryField queryField = new CodeQueryField();
        queryField.setLabel("计划名称");
        queryField.setFieldName("planName");
        queryField.setQueryTypeEnum("Like");
        queryField.setColumnNameList(List.of("plan_name"));
        queryField.setWidth("180px");

        // 配置所有字段展示，确保 VO 与 TS VO 都消费各类 JSON 解析结果。
        List<CodeTableField> tableFields = new ArrayList<>();
        for (CodeField field : List.of(nameField, tagCodesField, visitDaysField, addressField, careItemsField, profileField)) {
            // 构造可见列表列，保留字段名、标签、宽度与省略配置供现有列表模板使用。
            CodeTableField tableField = new CodeTableField();
            tableField.setColumnName(field.getColumnName());
            tableField.setLabel(field.getLabel());
            tableField.setFieldName(field.getFieldName());
            tableField.setShowFlag(true);
            tableField.setWidth(180);
            tableField.setEllipsisFlag(true);
            tableFields.add(tableField);
        }

        // 序列化完整 JSON 字段配置，模拟保存后预览和下载从数据库恢复配置的真实路径。
        CodeGeneratorConfigEntity config = CodeGeneratorConfigEntity.builder()
                .tableName("care_plan")
                .basic(jsonUtil.toJson(basic))
                .fields(jsonUtil.toJson(List.of(idField, nameField, tagCodesField, visitDaysField, addressField, careItemsField, profileField)))
                .insertAndUpdate(jsonUtil.toJson(insertAndUpdate))
                .deleteInfo(jsonUtil.toJson(delete))
                .queryFields(jsonUtil.toJson(List.of(queryField)))
                .tableFields(jsonUtil.toJson(tableFields))
                .build();

        // 渲染实体、表单、VO 和空 Mapper XML，验证实体 TypeHandler 与 autoResultMap 共同生效。
        String entity = templateService.generate("care_plan", "java/domain/entity/Entity.java", config);
        String addDTO = templateService.generate("care_plan", "java/domain/dto/AddDTO.java", config);
        String updateDTO = templateService.generate("care_plan", "java/domain/dto/UpdateDTO.java", config);
        String vo = templateService.generate("care_plan", "java/domain/vo/VO.java", config);
        String daoXml = templateService.generate("care_plan", "java/dao/Dao.xml", config);
        assertTrue(entity.contains("@TableName(value = \"care_plan\", autoResultMap = true)"));
        assertTrue(entity.contains("private List<String> tagCodes;"));
        assertTrue(entity.contains("private List<Long> visitDays;"));
        assertTrue(entity.contains("private AddressInfo address;"));
        assertTrue(entity.contains("private List<CareItem> careItems;"));
        assertTrue(entity.contains("private ProfilePayload profile;"));
        assertTrue(entity.contains("@TableField(value = \"tag_codes\", typeHandler = JacksonTypeHandler.class)"));
        assertTrue(entity.contains("@TableField(value = \"visit_days\", typeHandler = JacksonTypeHandler.class)"));
        assertTrue(entity.contains("@TableField(value = \"care_items\", typeHandler = JacksonTypeHandler.class)"));
        assertFalse(entity.contains("JsonTypeHandler.class"));
        assertTrue(entity.contains("import com.example.module.care.domain.bo.AddressInfo;"));
        assertTrue(entity.contains("import com.example.shared.ProfilePayload;"));
        assertTrue(addDTO.contains("private List<CareItem> careItems;"));
        // 未回填字符长度的字段不得生成 @Size，避免无元数据或 JSON 字段误输出长度校验注解。
        assertFalse(addDTO.contains("@Size("));
        assertTrue(updateDTO.contains("private ProfilePayload profile;"));
        assertTrue(vo.contains("private List<String> tagCodes;"));
        assertTrue(vo.contains("private List<Long> visitDays;"));
        assertTrue(daoXml.contains("namespace=\"com.example.module.care.dao.CarePlanDao\""));
        assertTrue(daoXml.contains("<sql id=\"base_columns\">"));
        assertFalse(daoXml.contains("<select"));
        assertFalse(daoXml.contains("<resultMap"));

        // 渲染动态 BO 与 TS 模型，验证实体 TypeHandler 映射不再生成数组 TypeHandler 文件。
        String addressBo = templateService.generate("care_plan", "java/domain/bo/AddressInfo.java", config);
        String careItemBo = templateService.generate("care_plan", "java/domain/bo/CareItem.java", config);
        String tagCodesTypeHandler = templateService.generate("care_plan", "java/dao/typehandler/TagCodesJsonTypeHandler.java", config);
        String visitDaysTypeHandler = templateService.generate("care_plan", "java/dao/typehandler/VisitDaysJsonTypeHandler.java", config);
        String careItemsTypeHandler = templateService.generate("care_plan", "java/dao/typehandler/CareItemsJsonTypeHandler.java", config);
        String tsModel = templateService.generate("care_plan", "ts/model.ts", config);
        String tsApi = templateService.generate("care_plan", "ts/api.ts", config);
        String tsList = templateService.generate("care_plan", "ts/list.vue", config);
        String tsForm = templateService.generate("care_plan", "ts/form.vue", config);
        assertTrue(addressBo.contains("class AddressInfo"));
        assertTrue(addressBo.contains("private LocalDate serviceDate;"));
        assertTrue(addressBo.contains("import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;"));
        assertTrue(addressBo.replace("\r\n", "\n").contains("@SerializeAsString\n    private Long distance;"));
        assertFalse(careItemBo.contains("import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;"));
        assertTrue(tsModel.contains("distance: number | string;"));
        assertTrue(careItemBo.contains("class CareItem"));
        assertTrue(careItemBo.contains("private Integer count;"));
        assertEquals("不存在此模板！", tagCodesTypeHandler);
        assertEquals("不存在此模板！", visitDaysTypeHandler);
        assertEquals("不存在此模板！", careItemsTypeHandler);
        assertTrue(tsModel.contains("export interface AddressInfo"));
        assertTrue(tsModel.contains("export interface CareItem"));
        assertTrue(tsModel.contains("careItems: CareItem[];"));
        assertTrue(tsModel.contains("import type { ProfilePayload } from '/@/types/profile-payload';"));
        // API 使用同目录模型，页面通过 API 业务目录的绝对路径共享同一接口契约。
        assertTrue(tsApi.contains("from './care-plan-model'"));
        assertTrue(tsList.contains("from '/@/api/business/care/care-plan/care-plan-model'"));
        assertTrue(tsForm.contains("from '/@/api/business/care/care-plan/care-plan-model'"));

        // 下载完整代码并读取条目，确认静态 TS 模型和动态 BO 进入归档而不生成数组 TypeHandler。
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        templateService.zipGeneratedFiles(output, "care_plan", config);
        List<String> entries = new ArrayList<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(output.toByteArray()), StandardCharsets.UTF_8)) {
            // 按 ZIP 条目顺序读取所有生成文件路径，用于验证下载链路。
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                entries.add(entry.getName());
            }
        }
        assertTrue(entries.contains("java/src/main/java/com/example/module/care/domain/bo/AddressInfo.java"));
        assertTrue(entries.contains("java/src/main/java/com/example/module/care/domain/bo/CareItem.java"));
        assertFalse(entries.stream().anyMatch(entryName -> entryName.contains("/dao/typehandler/")));
        // 下载归档只保留 java、sql、vue，管理端工程目录及其文件不得输出。
        assertFalse(entries.stream().anyMatch(entryName -> entryName.startsWith("heying-health-boot/")));
        assertTrue(entries.contains("sql/CarePlanMenu.sql"));
        // TS 配置同样保留管理端控制器，避免生成语言影响后端产物。
        assertTrue(entries.contains("java/src/main/java/com/example/module/care/controller/admin/AdminCarePlanController.java"));
        assertTrue(entries.contains("vue/src/api/business/care/care-plan/care-plan-api.ts"));
        assertTrue(entries.contains("vue/src/api/business/care/care-plan/care-plan-model.ts"));
        assertTrue(entries.contains("vue/src/constants/business/care/care-plan/care-plan-const.ts"));
        assertTrue(entries.contains("vue/src/views/business/care/care-plan/list.vue"));
        assertTrue(entries.contains("vue/src/views/business/care/care-plan/form.vue"));
        assertFalse(entries.contains("vue/src/views/business/care/care-plan/care-plan-model.ts"));
        assertFalse(entries.stream().anyMatch(entryName -> entryName.startsWith("vue/js/")));

        // 切换为 JavaScript 后重新持久化基础配置，模拟用户保存语言选择后再次预览和下载。
        basic.setFrontLanguage("js");
        config.setBasic(jsonUtil.toJson(basic));

        // 渲染已选 JS API，验证 JavaScript 配置的前端预览入口仍可正常使用。
        String jsApi = templateService.generate("care_plan", "js/api.js", config);
        // 渲染已选 JS 表单，验证 JavaScript 与 TypeScript 使用同一可调侧栏。
        String jsForm = templateService.generate("care_plan", "js/form.vue", config);
        // 渲染后端 Controller，验证前端语言切换不限制 Java 预览。
        String jsController = templateService.generate("care_plan", "java/controller/Controller.java", config);
        // JavaScript 配置同样生成带管理端前缀的控制器类名。
        assertTrue(jsController.contains("public class AdminCarePlanController {"));
        // 渲染菜单 SQL，验证前端语言切换不限制 SQL 预览。
        String jsMenuSql = templateService.generate("care_plan", "sql/Menu.sql", config);
        // 渲染动态 JSON BO，验证前端语言切换不限制动态 Java 文件预览。
        String jsAddressBo = templateService.generate("care_plan", "java/domain/bo/AddressInfo.java", config);
        // 汇总校验 JS 以及不受前端语言限制的 Java、SQL、动态 BO 预览内容。
        assertTrue(jsApi.contains("getRequest('/admin/care/care-plan/page', param)"));
        assertTrue(jsForm.contains("<RecordPanel"));
        assertFalse(jsForm.contains("width=\"85%\""));
        assertTrue(jsController.contains("@RequestMapping(\"/admin/care/care-plan\")"));
        // JS 配置下的控制器也使用 controller.admin 包声明。
        assertTrue(jsController.contains("package com.example.module.care.controller.admin;"));
        assertTrue(jsMenuSql.contains("'/business/care/care-plan/list.vue'"));
        assertTrue(jsAddressBo.contains("class AddressInfo"));
        assertEquals("不存在此模板！", templateService.generate("care_plan", "java/dao/typehandler/CareItemsJsonTypeHandler.java", config));

        // 请求未选中的 TS 模板必须抛出包含当前语言和模板路径的业务异常。
        BusinessException incompatibleTypeScriptPreviewException = assertThrows(BusinessException.class,
                () -> templateService.generate("care_plan", "ts/api.ts", config));
        assertTrue(incompatibleTypeScriptPreviewException.getMessage().contains("js"));
        assertTrue(incompatibleTypeScriptPreviewException.getMessage().contains("ts/api.ts"));

        // 使用 JavaScript 配置再次下载，确认 JS 前端与不受语言影响的 Java、SQL、动态 BO 文件同时存在。
        ByteArrayOutputStream jsOutput = new ByteArrayOutputStream();
        templateService.zipGeneratedFiles(jsOutput, "care_plan", config);
        // 读取 JavaScript 配置归档的全部条目，用于逐项验证前端语言筛选边界。
        List<String> jsEntries = new ArrayList<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(jsOutput.toByteArray()), StandardCharsets.UTF_8)) {
            // 按 ZIP 条目顺序读取 JavaScript 归档中的所有路径。
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                jsEntries.add(entry.getName());
            }
        }
        // 汇总校验 JS 归档只包含选中语言的前端产物，并继续保留全部后端与 SQL 产物。
        // 下载归档只保留 java、sql、vue，管理端工程目录及其文件不得输出。
        assertFalse(jsEntries.stream().anyMatch(entryName -> entryName.startsWith("heying-health-boot/")));
        assertTrue(jsEntries.contains("sql/CarePlanMenu.sql"));
        // JS 下载与 TS 下载使用相同的后端目录规则。
        assertTrue(jsEntries.contains("java/src/main/java/com/example/module/care/controller/admin/AdminCarePlanController.java"));
        assertTrue(jsEntries.contains("java/src/main/java/com/example/module/care/domain/bo/AddressInfo.java"));
        assertFalse(jsEntries.stream().anyMatch(entryName -> entryName.contains("/dao/typehandler/")));
        assertTrue(jsEntries.contains("vue/src/api/business/care/care-plan/care-plan-api.js"));
        assertTrue(jsEntries.contains("vue/src/constants/business/care/care-plan/care-plan-const.js"));
        assertTrue(jsEntries.contains("vue/js/care-plan/list.vue"));
        assertTrue(jsEntries.contains("vue/js/care-plan/form.vue"));
        assertFalse(jsEntries.stream().anyMatch(entryName -> entryName.startsWith("vue/ts/")));
        assertFalse(jsEntries.stream().anyMatch(entryName -> entryName.startsWith("vue/src/views/")));
    }

    /**
     * 创建代码生成契约测试使用的实体字段配置。
     *
     * 执行流程：创建字段配置 -> 写入数据库列、Java 属性与类型 ->
     * 标记为普通非自增字段 -> 返回供实体模板输出或过滤验证使用。
     *
     * @param columnName 数据库列名
     * @param fieldName Java 属性名
     * @param javaType Java 属性类型
     * @return 可加入代码生成字段集合的实体字段
     */
    private CodeField entityField(String columnName, String fieldName, String javaType) {
        // 创建独立字段对象，避免各个测试属性共享可变状态。
        CodeField field = new CodeField();
        // 写入数据库列名，供实体变量服务识别 BaseEntity 已承载的字段。
        field.setColumnName(columnName);
        // 使用属性名作为测试注释和标签，避免无关展示配置影响模板渲染。
        field.setColumnComment(fieldName);
        field.setLabel(fieldName);
        // 写入预期 Java 属性名与类型，用于检测生成实体是否错误重复声明。
        field.setFieldName(fieldName);
        field.setJavaType(javaType);
        // 公共审计字段不参与主键和自增分支，保持测试关注点单一。
        field.setPrimaryKeyFlag(false);
        field.setAutoIncreaseFlag(false);
        return field;
    }

    /**
     * 验证嵌套配置中的表单宽度是否出现 Bean Validation 约束错误。
     *
     * 执行流程：创建父层代码生成 DTO -> 注入待校验的新增和修改配置 ->
     * 触发 @Valid 级联校验 -> 按属性路径筛选宽度字段的约束结果。
     *
     * @param validator Jakarta Bean Validation 校验器
     * @param width 待校验的表单宽度百分比，可为空以验证必填约束
     * @return 嵌套宽度字段存在约束错误时返回 true
     */
    private boolean hasNestedWidthConstraintViolation(Validator validator, Integer width) {
        // 创建独立的新增和修改配置，避免复用测试之间的可变对象。
        CodeInsertAndUpdate insertAndUpdate = new CodeInsertAndUpdate();
        // 设置支持开关，满足模型的必填布尔值约束。
        insertAndUpdate.setIsSupportInsertAndUpdate(true);
        // 设置每行字段数量，满足模型的必填数量约束。
        insertAndUpdate.setCountPerLine(1);
        // 写入当前测试用例提供的宽度，以触发对应的百分比范围校验。
        insertAndUpdate.setWidth(width);
        // 创建父层配置 DTO，验证其 @Valid 注解会级联到新增和修改模型。
        CodeGeneratorConfigDTO config = new CodeGeneratorConfigDTO();
        // 注入待校验的新增和修改配置，形成真实接口请求中的嵌套对象路径。
        config.setInsertAndUpdate(insertAndUpdate);
        // 仅筛选嵌套宽度路径，忽略该最小 DTO 未填充的其他字段约束。
        return validator.validate(config).stream()
                .anyMatch(violation -> "insertAndUpdate.width".equals(violation.getPropertyPath().toString()));
    }

    /**
     * 读取类路径中的代码生成模板。
     *
     * 执行流程：定位类加载器资源 -> 读取全部字节 -> 按 UTF-8 转换为模板文本。
     *
     * @param path 模板类路径
     * @return 模板完整文本
     * @throws IOException 模板资源不存在或读取失败时抛出
     */
    private String readTemplate(String path) throws IOException {
        // 从测试类加载器定位生产模板，并一次性读取为 UTF-8 文本
        try (var inputStream = getClass().getClassLoader().getResourceAsStream(path)) {
            // 模板缺失时通过断言快速报告具体资源路径
            assertTrue(inputStream != null, "模板资源不存在：" + path);
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}

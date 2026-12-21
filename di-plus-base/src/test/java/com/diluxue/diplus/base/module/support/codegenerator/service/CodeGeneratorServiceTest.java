package com.diluxue.diplus.base.module.support.codegenerator.service;

import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.JsonUtil;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeDeleteEnum;
import com.diluxue.diplus.base.module.support.codegenerator.dao.CodeGeneratorConfigDao;
import com.diluxue.diplus.base.module.support.codegenerator.dao.CodeGeneratorDao;
import com.diluxue.diplus.base.module.support.codegenerator.domain.entity.CodeGeneratorConfigEntity;
import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.CodeGeneratorConfigDTO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeDelete;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeField;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeJsonConfig;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeJsonGeneratedProperty;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeJsonGeneratedType;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeQueryField;
import com.diluxue.diplus.base.module.support.codegenerator.domain.vo.TableColumnVO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.vo.TableConfigVO;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeJsonObjectSourceEnum;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeJsonScalarTypeEnum;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeJsonShapeEnum;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 代码生成器配置保存测试。
 *
 * @author Codex
 * @since 2026-08-29
 */
class CodeGeneratorServiceTest {

    /** 待验证的代码生成器业务服务。 */
    private CodeGeneratorService codeGeneratorService;

    /** 用于模拟数据库元数据查询的 Dao。 */
    private CodeGeneratorDao codeGeneratorDao;

    /** 用于验证配置持久化行为的 Dao。 */
    private CodeGeneratorConfigDao codeGeneratorConfigDao;

    /** 用于模拟代码生成配置 JSON 分区序列化与反序列化的工具。 */
    private JsonUtil jsonUtil;

    /**
     * 初始化隔离的服务依赖。
     *
     * 执行流程：创建服务和依赖替身 -> 注入服务字段 -> 为目标表配置默认存在状态。
     */
    @BeforeEach
    void setUp() {
        // 创建待测服务及其直接依赖替身，避免测试访问真实数据库
        codeGeneratorService = new CodeGeneratorService();
        codeGeneratorDao = mock(CodeGeneratorDao.class);
        codeGeneratorConfigDao = mock(CodeGeneratorConfigDao.class);

        // 将直接依赖注入待测服务，使配置校验和保存链路可独立执行
        ReflectionTestUtils.setField(codeGeneratorService, "codeGeneratorDao", codeGeneratorDao);
        ReflectionTestUtils.setField(codeGeneratorService, "codeGeneratorConfigDao", codeGeneratorConfigDao);
        jsonUtil = mock(JsonUtil.class);
        ReflectionTestUtils.setField(codeGeneratorService, "jsonUtil", jsonUtil);

        // 目标表默认存在，并按新增配置场景处理
        when(codeGeneratorDao.countByTableName("business_order")).thenReturn(1L);
        when(codeGeneratorConfigDao.selectById("business_order")).thenReturn(null);
    }

    /**
     * 验证逻辑删除缺少固定字段时拒绝保存。
     *
     * 执行流程：构造仅含主键的表结构 -> 提交逻辑删除配置 -> 校验失败结果及字段提示。
     */
    @Test
    void rejectsLogicalDeleteWhenDeletedColumnIsMissing() {
        // 仅返回主键字段，用于触发逻辑删除字段缺失分支
        when(codeGeneratorDao.selectTableColumn("business_order")).thenReturn(List.of(column("id", "PRI")));

        // 提交逻辑删除配置并获取服务校验结果
        ResponseDTO<String> response = codeGeneratorService.updateConfig(logicalDeleteForm());

        // 校验保存被拒绝，且提示固定逻辑删除字段 deleted
        assertFalse(response.getOk());
        assertEquals("表结构中没有逻辑删除字段：deleted，请仔细排查", response.getMsg());
    }

    /**
     * 验证存在固定逻辑删除字段时允许保存配置。
     *
     * 执行流程：构造主键和 deleted 字段 -> 提交逻辑删除配置 -> 校验成功并确认新增持久化。
     */
    @Test
    void savesLogicalDeleteWhenDeletedColumnExists() {
        // 返回主键及精确命名的 deleted 字段，使逻辑删除配置满足生成条件
        when(codeGeneratorDao.selectTableColumn("business_order")).thenReturn(List.of(column("id", "PRI"), column("deleted", "")));

        // 提交逻辑删除配置并获取服务保存结果
        ResponseDTO<String> response = codeGeneratorService.updateConfig(logicalDeleteForm());

        // 校验保存成功，且新增配置已交由现有 Dao 持久化
        assertTrue(response.getOk());
        verify(codeGeneratorConfigDao).insert(any(CodeGeneratorConfigEntity.class));
    }

    /**
     * 验证保存时以实时 JSON 列类型覆盖客户端提交的双端类型。
     *
     * 执行流程：构造 JSON 基础数组字段 -> 由 Dao 返回 JSON 实时列类型 -> 提交配置 -> 校验 dataType、Java 与 TypeScript 类型均由服务端派生。
     */
    @Test
    void overwritesJsonTypesAndBackfillsDataTypeFromLiveColumn() {
        // 数据库元数据声明 payload 为 JSON 列，id 继续作为表主键。
        when(codeGeneratorDao.selectTableColumn("business_order"))
                .thenReturn(List.of(column("id", "PRI", "bigint"), column("payload", "", "json")));
        // JSON 基础数组提交错误的旧类型，保存后应被统一解析器覆盖。
        CodeField payloadField = jsonBasicArrayField("payload", CodeJsonScalarTypeEnum.LONG.getValue());
        payloadField.setJavaType("String");
        payloadField.setJsType("string");
        // 仅组装当前字段回填校验需要的表单分区。
        CodeGeneratorConfigDTO form = CodeGeneratorConfigDTO.builder()
                .tableName("business_order")
                .fields(List.of(payloadField))
                .build();

        // 提交配置并读取服务端保存校验结果。
        ResponseDTO<String> response = codeGeneratorService.updateConfig(form);

        // JSON 元数据必须覆盖客户端 dataType 与双端声明类型。
        assertTrue(response.getOk());
        assertEquals("json", payloadField.getDataType());
        assertEquals("List<Long>", payloadField.getJavaType());
        assertEquals("(number | string)[]", payloadField.getJsType());
        verify(codeGeneratorConfigDao).insert(any(CodeGeneratorConfigEntity.class));
    }

    /**
     * 验证历史 JSON 字段缺少 jsonConfig 时携带具体列名拒绝保存。
     *
     * 执行流程：构造实时 JSON 列 -> 提交未配置 jsonConfig 的字段 -> 校验失败结果包含字段列名与配置缺失原因。
     */
    @Test
    void rejectsJsonFieldWithoutConfigUsingConcreteColumnName() {
        // 数据库元数据声明 payload 为 JSON 列，id 继续作为表主键。
        when(codeGeneratorDao.selectTableColumn("business_order"))
                .thenReturn(List.of(column("id", "PRI", "bigint"), column("payload", "", "json")));
        // 模拟历史配置仅保存普通类型，没有 JSON 专属配置分支。
        CodeField payloadField = codeField("payload");
        // 仅组装当前缺失配置校验需要的表单分区。
        CodeGeneratorConfigDTO form = CodeGeneratorConfigDTO.builder()
                .tableName("business_order")
                .fields(List.of(payloadField))
                .build();

        // 提交配置并读取服务端返回的字段级错误。
        ResponseDTO<String> response = codeGeneratorService.updateConfig(form);

        // 错误必须定位到 payload，方便用户修复历史 JSON 配置。
        assertFalse(response.getOk());
        assertTrue(response.getMsg().contains("JSON字段【payload】"));
        assertTrue(response.getMsg().contains("缺少 jsonConfig 配置"));
    }

    /**
     * 验证 JSON 列不能保存为查询条件。
     *
     * 执行流程：构造有效 JSON 字段配置 -> 将同一列放入查询条件 -> 提交配置 -> 校验服务拒绝 JSON 查询语义。
     */
    @Test
    void rejectsJsonFieldInQueryConfiguration() {
        // 数据库元数据声明 payload 为 JSON 列，id 继续作为表主键。
        when(codeGeneratorDao.selectTableColumn("business_order"))
                .thenReturn(List.of(column("id", "PRI", "bigint"), column("payload", "", "json")));
        // JSON 字段本身使用有效基础数组配置，确保失败原因只来自查询限制。
        CodeField payloadField = jsonBasicArrayField("payload", CodeJsonScalarTypeEnum.STRING.getValue());
        // 查询条件引用 payload，触发 JSON 查询字段的保存校验。
        CodeQueryField queryField = new CodeQueryField();
        queryField.setColumnNameList(List.of("payload"));
        // 仅组装当前查询限制校验需要的表单分区。
        CodeGeneratorConfigDTO form = CodeGeneratorConfigDTO.builder()
                .tableName("business_order")
                .fields(List.of(payloadField))
                .queryFields(List.of(queryField))
                .build();

        // 提交配置并读取服务端返回的字段级错误。
        ResponseDTO<String> response = codeGeneratorService.updateConfig(form);

        // 错误必须定位到 payload，并说明 JSON 不能作为查询字段。
        assertFalse(response.getOk());
        assertEquals("JSON字段【payload】不支持配置为查询字段", response.getMsg());
    }

    /**
     * 验证查询配置时回填历史字段缺少的 dataType 与 JSON 派生类型。
     *
     * 执行流程：模拟已保存 JSON 字段 -> 模拟实时 JSON 列元数据 -> 查询表配置 -> 校验返回字段已补齐类型且覆盖旧声明。
     */
    @Test
    void backfillsJsonDataTypeAndDerivedTypesWhenQueryingConfiguration() {
        // 构造历史字段配置，省略 dataType 并保留会被覆盖的旧类型。
        CodeField payloadField = jsonBasicArrayField("payload", CodeJsonScalarTypeEnum.LONG.getValue());
        payloadField.setDataType(null);
        payloadField.setJavaType("String");
        payloadField.setJsType("string");
        // 模拟数据库中存在仅包含字段分区的历史配置记录。
        CodeGeneratorConfigEntity configEntity = new CodeGeneratorConfigEntity();
        configEntity.setFields("historical-fields");
        when(codeGeneratorConfigDao.selectById("business_order")).thenReturn(configEntity);
        // 反序列化历史字段配置，并由实时列元数据声明 payload 为 JSON。
        when(jsonUtil.fromJsonList("historical-fields", CodeField.class)).thenReturn(List.of(payloadField));
        when(codeGeneratorDao.selectTableColumn("business_order"))
                .thenReturn(List.of(column("payload", "", "json")));

        // 查询配置并读取经过服务端回填后的字段。
        TableConfigVO tableConfig = codeGeneratorService.getTableConfig("business_order");

        // 返回配置必须使用实时 dataType 与 JSON 统一解析器派生的声明类型。
        CodeField resultField = tableConfig.getFields().get(0);
        assertEquals("json", resultField.getDataType());
        assertEquals("List<Long>", resultField.getJavaType());
        assertEquals("(number | string)[]", resultField.getJsType());
    }

    /**
     * 验证普通数据库列不能携带 JSON 专属配置。
     *
     * 执行流程：构造 varchar 实时列及有效 JSON 配置 -> 提交保存 -> 校验服务拒绝数据类型与 JSON 配置分支不一致。
     */
    @Test
    void rejectsJsonConfigOnNonJsonColumn() {
        // 数据库元数据声明 status 为普通 varchar 列，id 继续作为表主键。
        when(codeGeneratorDao.selectTableColumn("business_order"))
                .thenReturn(List.of(column("id", "PRI", "bigint"), column("status", "", "varchar")));
        // 客户端错误地为普通列携带完整 JSON 基础数组配置。
        CodeField statusField = jsonBasicArrayField("status", CodeJsonScalarTypeEnum.STRING.getValue());
        // 仅组装当前数据类型分支冲突校验需要的表单分区。
        CodeGeneratorConfigDTO form = CodeGeneratorConfigDTO.builder()
                .tableName("business_order")
                .fields(List.of(statusField))
                .build();

        // 提交配置并读取服务端返回的列级错误。
        ResponseDTO<String> response = codeGeneratorService.updateConfig(form);

        // 错误必须明确 status 的真实数据库类型不允许 jsonConfig。
        assertFalse(response.getOk());
        assertEquals("非JSON字段【status】不能配置 jsonConfig", response.getMsg());
    }

    /**
     * 验证移除统一 Bean Validation 非空约束后，普通列仍由服务边界校验声明类型。
     *
     * 执行流程：构造普通列 -> 清空 Java 类型 -> 提交保存 -> 校验错误定位到具体数据库列。
     */
    @Test
    void rejectsBlankJavaTypeOnNonJsonColumn() {
        // 数据库元数据声明 status 为普通 varchar 列，id 继续作为表主键。
        when(codeGeneratorDao.selectTableColumn("business_order"))
                .thenReturn(List.of(column("id", "PRI", "bigint"), column("status", "", "varchar")));
        // JSON 字段允许由服务端派生类型，但普通字段必须保留客户端选择的声明类型。
        CodeField statusField = codeField("status");
        statusField.setJavaType(null);
        CodeGeneratorConfigDTO form = CodeGeneratorConfigDTO.builder()
                .tableName("business_order")
                .fields(List.of(statusField))
                .build();

        // 提交配置并读取服务边界返回的列级错误。
        ResponseDTO<String> response = codeGeneratorService.updateConfig(form);

        // 错误必须说明具体列及缺失的类型，避免普通字段校验能力回退。
        assertFalse(response.getOk());
        assertEquals("非JSON字段【status】Java类型不能为空", response.getMsg());
    }

    /**
     * 验证同名 GENERATED JSON 对象的属性定义不一致时拒绝保存。
     *
     * 执行流程：构造两个 JSON 对象字段 -> 使用同一类型名但不同属性定义 -> 提交保存 -> 校验冲突提示包含对象和两个字段列名。
     */
    @Test
    void rejectsConflictingGeneratedJsonTypeDefinitions() {
        // 数据库元数据声明两个地址列均为 JSON，id 继续作为表主键。
        when(codeGeneratorDao.selectTableColumn("business_order")).thenReturn(List.of(
                column("id", "PRI", "bigint"),
                column("address_json", "", "json"),
                column("backup_address_json", "", "json")
        ));
        // 首个 JSON 字段定义 Address 的 postalCode 属性。
        CodeField addressField = generatedObjectField("address_json", "Address", "postalCode");
        // 第二个字段使用同一 Address 类型名，但定义 city 属性以触发安全冲突校验。
        CodeField backupAddressField = generatedObjectField("backup_address_json", "Address", "city");
        // 仅组装当前跨字段 GENERATED 类型一致性校验需要的表单分区。
        CodeGeneratorConfigDTO form = CodeGeneratorConfigDTO.builder()
                .tableName("business_order")
                .fields(List.of(addressField, backupAddressField))
                .build();

        // 提交配置并读取服务端返回的对象定义冲突。
        ResponseDTO<String> response = codeGeneratorService.updateConfig(form);

        // 冲突错误必须包含共享对象类型和两个来源列名，便于用户同时修正。
        assertFalse(response.getOk());
        assertTrue(response.getMsg().contains("JSON生成对象类型【Address】"));
        assertTrue(response.getMsg().contains("address_json"));
        assertTrue(response.getMsg().contains("backup_address_json"));
        assertTrue(response.getMsg().contains("属性定义冲突"));
    }

    /**
     * 构造逻辑删除配置表单。
     *
     * 执行流程：声明删除能力 -> 指定逻辑删除和单批量方式 -> 组装目标表配置。
     *
     * @return 用于测试配置保存的表单
     */
    private CodeGeneratorConfigDTO logicalDeleteForm() {
        // 删除配置明确支持删除，并以 false 表示逻辑删除
        CodeDelete deleteInfo = new CodeDelete();
        deleteInfo.setIsSupportDelete(true);
        deleteInfo.setIsPhysicallyDeleted(false);
        deleteInfo.setDeleteEnum(CodeDeleteEnum.SINGLE_AND_BATCH.getValue().toString());

        // 仅组装当前校验分支所需数据，其余配置由 JSON 依赖替身接收
        return CodeGeneratorConfigDTO.builder()
                .tableName("business_order")
                .deleteInfo(deleteInfo)
                .build();
    }

    /**
     * 构造有效的 JSON 基础数组字段。
     *
     * 执行流程：创建字段基础信息 -> 创建 BASIC_ARRAY 配置 -> 写入标量类型 -> 关联到字段并返回。
     *
     * @param columnName 数据库 JSON 列名
     * @param scalarType 基础数组元素的白名单标量类型
     * @return 可提交保存的 JSON 字段配置
     */
    private CodeField jsonBasicArrayField(String columnName, String scalarType) {
        // 创建完整字段基础信息，保证与普通字段配置具有相同定位属性。
        CodeField field = codeField(columnName);
        // 创建 JSON 基础数组分支，避免测试误进入对象配置校验。
        CodeJsonConfig jsonConfig = new CodeJsonConfig();
        jsonConfig.setShape(CodeJsonShapeEnum.BASIC_ARRAY.getValue());
        jsonConfig.setScalarType(scalarType);
        // 将 JSON 专属配置写入当前字段，供保存服务统一解析。
        field.setJsonConfig(jsonConfig);
        return field;
    }

    /**
     * 构造 GENERATED JSON 对象字段。
     *
     * 执行流程：创建字段基础信息 -> 创建 OBJECT GENERATED 配置 -> 创建指定 String 属性 -> 关联到字段并返回。
     *
     * @param columnName 数据库 JSON 列名
     * @param typeName 生成对象的 PascalCase 类型名
     * @param propertyName 生成对象的 lowerCamelCase 属性名
     * @return 可提交保存的 GENERATED JSON 对象字段
     */
    private CodeField generatedObjectField(String columnName, String typeName, String propertyName) {
        // 创建字段基础信息，供服务使用实时列元数据判断 JSON 分支。
        CodeField field = codeField(columnName);
        // 创建一个 String 标量属性，作为 GENERATED 对象完整且可比较的属性定义。
        CodeJsonGeneratedProperty property = new CodeJsonGeneratedProperty();
        property.setFieldName(propertyName);
        property.setLabel(propertyName + "说明");
        property.setScalarType(CodeJsonScalarTypeEnum.STRING.getValue());
        // 创建对象类型并保持属性列表顺序，服务会将其作为同名对象冲突比较的依据。
        CodeJsonGeneratedType generatedType = new CodeJsonGeneratedType();
        generatedType.setTypeName(typeName);
        generatedType.setProperties(List.of(property));
        // 创建 OBJECT GENERATED JSON 配置并关联对象类型定义。
        CodeJsonConfig jsonConfig = new CodeJsonConfig();
        jsonConfig.setShape(CodeJsonShapeEnum.OBJECT.getValue());
        jsonConfig.setObjectSource(CodeJsonObjectSourceEnum.GENERATED.getValue());
        jsonConfig.setGeneratedType(generatedType);
        // 将完整对象配置写入字段，供保存服务进行单字段和跨字段校验。
        field.setJsonConfig(jsonConfig);
        return field;
    }

    /**
     * 构造代码生成字段的最小完整基础信息。
     *
     * 执行流程：写入列名和显示名称 -> 写入字段命名 -> 写入可被 JSON 覆盖的旧类型 -> 写入主键与自增标记。
     *
     * @param columnName 数据库列名
     * @return 可用于配置保存的字段
     */
    private CodeField codeField(String columnName) {
        // 创建字段并写入列定位信息，供服务匹配实时表元数据。
        CodeField field = new CodeField();
        field.setColumnName(columnName);
        field.setColumnComment(columnName + "说明");
        field.setLabel(columnName + "名称");
        field.setFieldName(columnName);
        // 旧类型输入会由 JSON 解析器覆盖，保留以模拟现有客户端契约。
        field.setJavaType("String");
        field.setJsType("string");
        field.setPrimaryKeyFlag(false);
        field.setAutoIncreaseFlag(false);
        return field;
    }

    /**
     * 构造数据库列元数据。
     *
     * 执行流程：写入列名 -> 写入主键标识 -> 补齐可空和扩展属性供服务转换。
     *
     * @param columnName 数据库列名
     * @param columnKey 数据库主键标识
     * @return 可供代码生成器读取的列元数据
     */
    private TableColumnVO column(String columnName, String columnKey) {
        return column(columnName, columnKey, "varchar");
    }

    /**
     * 构造带实时数据类型的数据库列元数据。
     *
     * 执行流程：写入列名、主键、数据类型 -> 补齐可空和扩展属性 -> 返回可供服务转换的元数据。
     *
     * @param columnName 数据库列名
     * @param columnKey 数据库主键标识
     * @param dataType information_schema 返回的实时数据类型
     * @return 可供代码生成器读取的列元数据
     */
    private TableColumnVO column(String columnName, String columnKey, String dataType) {
        // 创建列元数据并补齐 getTableColumns 所需的原始属性
        TableColumnVO column = new TableColumnVO();
        column.setColumnName(columnName);
        column.setColumnKey(columnKey);
        column.setDataType(dataType);
        column.setIsNullable("NO");
        column.setExtra("");
        return column;
    }
}

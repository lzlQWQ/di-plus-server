package com.diluxue.diplus.base.module.support.codegenerator;

import com.diluxue.diplus.base.common.util.JsonUtil;
import com.diluxue.diplus.base.config.LegacyJsonConfig;
import com.diluxue.diplus.base.config.JsonConfig;
import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import com.diluxue.diplus.base.module.support.codegenerator.domain.entity.CodeGeneratorConfigEntity;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.*;
import com.diluxue.diplus.base.module.support.codegenerator.service.CodeGeneratorTemplateService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipInputStream;
import static org.junit.jupiter.api.Assertions.*;

/** 模板通用生成器样例的真实渲染与下载契约。 @author Codex @since 2026/10/21 */
class FrameworkGeneratorContractTest {
    /**
     * 使用生产模板核对独立通用生成器资源。
     * 执行流程：构造真实元数据配置 -> 渲染各类模板并断言 -> 下载归档并比较同源内容。
     * @throws Exception 模板或归档失败时终止验收
     */
    @Test
    void generatesRecordSampleThroughProductionTemplatesAndArchive() throws Exception {
        // 历史 JSON 配置与生产反序列化使用同一 Mapper。
        JsonUtil json = new JsonUtil(new LegacyJsonConfig().legacyJsonMapper());
        // 直接使用生产模板服务，避免以手写样例代替真实生成。
        CodeGeneratorTemplateService templates = new CodeGeneratorTemplateService();
        // 注入与初始化生产渲染依赖，不启动容器或数据库。
        ReflectionTestUtils.setField(templates, "jsonUtil", json);
        templates.init();
        // 独立资源放入独立示例模块，父菜单通过稳定编码绑定。
        CodeBasic basic = new CodeBasic();
        // 命名、作者、日期及语言共同确定本样例全部产物。
        basic.setModuleName("sample");
        basic.setParentMenuNo("SUPPORT_ROOT");
        basic.setJavaClassName("SampleRecord");
        basic.setJavaPackageName("com.diluxue.diplus.boot.module.business");
        basic.setDescription("通用生成器示例");
        basic.setBackendAuthor("Codex");
        basic.setFrontAuthor("Codex");
        basic.setBackendDate(LocalDateTime.of(2026, 10, 21, 0, 0));
        basic.setFrontDate(LocalDateTime.of(2026, 10, 21, 0, 0));
        basic.setFrontLanguage("ts");
        // 主键传输使用字符串，避免超过 JavaScript 安全整数范围。
        CodeField id = field("id", "Long", "bigint", true);
        // 文本列长度元数据参与前后端约束生成。
        CodeField name = field("record_name", "String", "varchar", false);
        // 持久列名与 Java 属性分别配置，验证下划线映射。
        name.setFieldName("recordName");
        name.setMaxLength(50L);
        // 记录名称同时参与新增和更新的必填表单。
        CodeInsertAndUpdateField input = new CodeInsertAndUpdateField();
        // 表单编辑配置使用生产公开组件枚举值。
        input.setColumnName("record_name");
        input.setRequiredFlag(true);
        input.setInsertFlag(true);
        input.setUpdateFlag(true);
        input.setFrontComponent("Input");
        // 85% 抽屉布局与当前生成器默认展示保持一致。
        CodeInsertAndUpdate form = new CodeInsertAndUpdate();
        // 启用真实新增更新模板，而非仅渲染静态实体。
        form.setIsSupportInsertAndUpdate(true);
        form.setWidth(85);
        form.setCountPerLine(1);
        form.setFieldList(List.of(input));
        // 删除输出同时覆盖单条和整批 REST 路由。
        CodeDelete deletion = new CodeDelete();
        // 逻辑删除交给现有 MyBatis-Plus 全局配置。
        deletion.setIsSupportDelete(true);
        deletion.setIsPhysicallyDeleted(false);
        deletion.setDeleteEnum("SingleAndBatch");
        // 一个可用的名称模糊条件供列表、查询 DTO 和 API 共享。
        CodeQueryField query = new CodeQueryField();
        // 关联真实列名，不把前端查询名误作数据库列。
        query.setLabel("记录名称");
        query.setFieldName("searchWord");
        query.setQueryTypeEnum("Like");
        query.setColumnNameList(List.of("record_name"));
        query.setWidth("180px");
        // 名称列在 Vue 表格及 VO 中可见。
        CodeTableField column = new CodeTableField();
        // 表头和展示元数据形成真实列表配置。
        column.setColumnName("record_name");
        column.setFieldName("recordName");
        column.setLabel("记录名称");
        column.setShowFlag(true);
        column.setWidth(180);
        column.setEllipsisFlag(true);
        // 与数据库存储形状一致的 JSON 分区实体，供预览与下载共同消费。
        CodeGeneratorConfigEntity config = CodeGeneratorConfigEntity.builder().tableName("sample_record")
                .basic(json.toJson(basic)).fields(json.toJson(List.of(id, name)))
                .insertAndUpdate(json.toJson(form)).deleteInfo(json.toJson(deletion))
                .queryFields(json.toJson(List.of(query))).tableFields(json.toJson(List.of(column))).build();
        // 真实控制器输出用于核对包路径、固定 ADMIN 路由及权限域。
        String controller = templates.generate("sample_record", "java/controller/Controller.java", config);
        // 管理域与具体资源不能由客户端或输出目录推断。
        assertTrue(controller.contains("package com.diluxue.diplus.boot.module.business.sample.controller.admin;"));
        assertTrue(controller.contains("@RequestMapping(\"/admin/sample/sample-record\")"));
        assertTrue(controller.contains("value = \"sample:sampleRecord:query\", type = \"admin\""));
        // 实体必须承载正式表映射并继承公共审计字段。
        String entity = templates.generate("sample_record", "java/domain/entity/Entity.java", config);
        // 表名与基类需同时正确，才能供新资源直接集成。
        assertTrue(entity.contains("extends BaseEntity"));
        assertTrue(entity.contains("sample_record"));
        // API 源码必须匹配控制器的固定管理入口。
        String api = templates.generate("sample_record", "ts/api.ts", config);
        // 分页 URL 不经过共享支撑或其他业务别名。
        assertTrue(api.contains("/admin/sample/sample-record/page"));
        // TypeScript 模型沿用配置中的长主键字符串语义。
        String model = templates.generate("sample_record", "ts/model.ts", config);
        // 更新模型始终含主键，防止传输精度丢失。
        assertTrue(model.contains("id: string"));
        // 菜单输出通过稳定编码解析父级和平台角色。
        String menu = templates.generate("sample_record", "sql/Menu.sql", config);
        // 独立递增变量同时约束页面、按钮和角色关系主键。
        assertTrue(menu.contains("WHERE menu_no = 'SUPPORT_ROOT'"));
        assertTrue(menu.contains("'/business/sample/sample-record/list.vue'"));
        assertTrue(menu.contains("role_code = 'PLATFORM_ADMIN'"));
        assertTrue(menu.contains("SET @menu_id = @menu_id + 1;"));
        assertTrue(menu.contains("SET @role_menu_id = @role_menu_id + 1;"));
        // 内存归档避免把样例源码写入正式模块。
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        // 生产归档入口完成模板渲染、目录组织和自身暂存目录清理。
        templates.zipGeneratedFiles(output, "sample_record", config);
        // 保留每个实际 ZIP 条目内容，比较预览与下载是否分叉。
        Map<String, String> archive = new LinkedHashMap<>();
        // 按 UTF-8 读取真实归档，只采集文件条目。
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(output.toByteArray()), StandardCharsets.UTF_8)) {
            // 条目迭代由 ZIP 自身结束条件控制，不忽略缺失目标文件。
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                // 目录条目不参与源码比较。
                if (!entry.isDirectory()) archive.put(entry.getName(), new String(zip.readAllBytes(), StandardCharsets.UTF_8));
            }
        }
        // 输出必须完整且每个关键下载文件与已断言的预览逐字一致。
        assertFalse(archive.isEmpty());
        assertTrue(archive.keySet().stream().allMatch(nameInZip -> nameInZip.startsWith("java/") || nameInZip.startsWith("vue/") || nameInZip.startsWith("sql/")));
        assertEquals(controller, content(archive, "/AdminSampleRecordController.java"));
        assertEquals(entity, content(archive, "/SampleRecordEntity.java"));
        assertEquals(api, content(archive, "/sample-record-api.ts"));
        assertEquals(menu, content(archive, "/SampleRecordMenu.sql"));
        assertTrue(archive.keySet().stream().anyMatch(nameInZip -> nameInZip.endsWith("/sample-record/list.vue")));
    }

    /**
     * 核对金额的HTTP类型、表单输入和真实模板。
     * 执行流程：生产HTTP读写金额样本 -> 渲染普通列/JSON对象/数组 -> 分别断言响应、输入、查询及原表单规则。
     * @throws Exception JSON读写或生产模板渲染失败
     */
    @Test
    void decimalModelsMatchProductionHttpAndInputValues() throws Exception {
        // HTTP使用生产定制器，不用生成配置专用的LegacyJsonConfig冒充HTTP契约。
        Jackson2ObjectMapperBuilder builder = Jackson2ObjectMapperBuilder.json();
        new JsonConfig().customizer().customize(builder);
        // 同一个生产Mapper检查响应字符串与BigDecimal输入。
        var mapper = builder.build();
        // 样本保留精度、小数位、负数和空值，不经JavaScript数值转换。
        Map<String, Object> amounts = new LinkedHashMap<>();
        amounts.put("positive", new BigDecimal("12345678901234567890.12"));
        amounts.put("negative", new BigDecimal("-2.97")); amounts.put("zero", new BigDecimal("0.00"));
        amounts.put("missing", null); amounts.put("money", Map.of("giftAmount", new BigDecimal("36.00")));
        // 树节点必须是文本，金额相等不足以证明HTTP类型正确。
        var response = mapper.readTree(mapper.writeValueAsString(amounts));
        assertTrue(response.get("positive").isTextual()); assertEquals("12345678901234567890.12", response.get("positive").textValue());
        assertEquals("-2.97", response.get("negative").textValue()); assertEquals("0.00", response.get("zero").textValue());
        assertTrue(response.get("missing").isNull()); assertEquals("36.00", response.get("money").get("giftAmount").textValue());
        // 数值输入和编辑回填的字符串均被精确接收；清空状态不替代后续required校验。
        Map<String, BigDecimal> inputs = mapper.readValue("{\"number\":2.97,\"string\":\"2.97\",\"cleared\":null}", new TypeReference<>() { });
        assertEquals(new BigDecimal("2.97"), inputs.get("number")); assertEquals(inputs.get("number"), inputs.get("string"));
        assertNull(inputs.get("cleared"));
        // 独立样例包含旧Number金额、普通计数、共用JSON对象和基础金额数组。
        CodeGeneratorConfigEntity config = CodeGeneratorConfigEntity.builder().tableName("sample_money")
                .basic("""
                        {"moduleName":"sample","parentMenuNo":"SUPPORT_ROOT","javaClassName":"SampleMoney",
                        "javaPackageName":"com.diluxue.diplus.boot.module.business","description":"金额样例",
                        "backendAuthor":"Codex","frontAuthor":"Codex","backendDate":"2026-11-18 00:00:00",
                        "frontDate":"2026-11-18 00:00:00","frontLanguage":"ts"}
                        """)
                .fields("""
                        [{"columnName":"id","fieldName":"id","label":"编号","columnComment":"编号","javaType":"Long","jsType":"string","dataType":"bigint","primaryKeyFlag":true,"autoIncreaseFlag":false},
                        {"columnName":"amount","fieldName":"amount","label":"金额","columnComment":"金额","javaType":"BigDecimal","jsType":"Number","dataType":"decimal","primaryKeyFlag":false,"autoIncreaseFlag":false},
                        {"columnName":"quantity","fieldName":"quantity","label":"数量","columnComment":"数量","javaType":"Integer","jsType":"Number","dataType":"int","primaryKeyFlag":false,"autoIncreaseFlag":false},
                        {"columnName":"money","fieldName":"money","label":"金额对象","columnComment":"金额对象","dataType":"json","primaryKeyFlag":false,"autoIncreaseFlag":false,"jsonConfig":{"shape":"OBJECT","objectSource":"GENERATED","generatedType":{"typeName":"SampleMoneyBO","properties":[{"fieldName":"giftAmount","label":"赠送金额","scalarType":"BigDecimal"}]}}},
                        {"columnName":"amounts","fieldName":"amounts","label":"金额列表","columnComment":"金额列表","dataType":"json","primaryKeyFlag":false,"autoIncreaseFlag":false,"jsonConfig":{"shape":"BASIC_ARRAY","scalarType":"BigDecimal"}}]
                        """)
                .insertAndUpdate("""
                        {"isSupportInsertAndUpdate":true,"width":85,"countPerLine":1,"fieldList":[
                        {"columnName":"amount","requiredFlag":true,"insertFlag":true,"updateFlag":true,"frontComponent":"InputNumber"},
                        {"columnName":"money","requiredFlag":false,"insertFlag":true,"updateFlag":true,"frontComponent":"Input"}]}
                        """)
                .deleteInfo("{\"isSupportDelete\":false}")
                .queryFields("""
                        [{"label":"金额","fieldName":"amount","queryTypeEnum":"Equal","columnNameList":["amount"],"width":"180px"}]
                        """)
                .tableFields("""
                        [{"columnName":"amount","fieldName":"amount","label":"金额","showFlag":true},
                        {"columnName":"quantity","fieldName":"quantity","label":"数量","showFlag":true},
                        {"columnName":"money","fieldName":"money","label":"金额对象","showFlag":true},
                        {"columnName":"amounts","fieldName":"amounts","label":"金额列表","showFlag":true}]
                        """).build();
        // 真实渲染使用既有生产入口，不手写模型充当生成结果。
        CodeGeneratorTemplateService templates = new CodeGeneratorTemplateService();
        ReflectionTestUtils.setField(templates, "jsonUtil", new JsonUtil(new LegacyJsonConfig().legacyJsonMapper()));
        templates.init();
        // 同一个模型中响应、表单、查询的金额类型应各自正确。
        String model = templates.generate("sample_money", "ts/model.ts", config);
        assertTrue(model.contains("amount: string | null;"));
        assertEquals(2, model.split("amount: number \\| string \\| null;", -1).length - 1);
        assertTrue(model.contains("amount?: number;")); assertTrue(model.contains("quantity: number;"));
        assertTrue(model.contains("giftAmount: string;")); assertTrue(model.contains("amounts: string[];"));
        assertTrue(model.contains("money?: SampleMoneyBO;"));
        // JSON BO保留BigDecimal，不能把HTTP响应类型反向写入持久结构。
        String bo = templates.generate("sample_money", "java/domain/bo/SampleMoneyBO.java", config);
        assertTrue(bo.contains("private BigDecimal giftAmount;"));
        // 原表单直接复制回填值，不增加Number转换；原required规则仍保留。
        String form = templates.generate("sample_money", "ts/form.vue", config);
        assertTrue(form.contains("_.cloneDeep(_.pick(rowData, Object.keys(formDefault)))"));
        assertTrue(form.contains("amount: [{ required: true"));
    }

    /**
     * 构造真实元数据形状。
     * 执行流程：建立字段 -> 填写列、属性和类型元数据 -> 返回；主键固定非自增。
     * @param column 数据库列名
     * @param type Java 类型
     * @param dataType SQL 类型
     * @param primary 是否主键
     * @return 可供生产模板解析的字段
     */
    private CodeField field(String column, String type, String dataType, boolean primary) {
        // 元数据只属于本样例，不引用实际数据库。
        CodeField field = new CodeField();
        // 各标量一并描述列与传输形状，避免模板获得部分配置。
        field.setColumnName(column);
        field.setColumnComment(primary ? "主键" : "记录名称");
        field.setLabel(primary ? "编号" : "记录名称");
        field.setFieldName(column);
        field.setJavaType(type);
        field.setJsType("string");
        field.setDataType(dataType);
        field.setPrimaryKeyFlag(primary);
        field.setAutoIncreaseFlag(false);
        return field;
    }

    /**
     * 读取唯一归档资源。
     * 执行流程：按后缀筛选 -> 断言恰好一项 -> 返回其内容；缺失和重名均失败。
     * @param archive 实际归档内容
     * @param suffix 期望文件后缀
     * @return 唯一生成内容
     */
    private String content(Map<String, String> archive, String suffix) {
        // 收集全部命中项，保证缺失或重复输出不会静默通过。
        var matches = archive.entrySet().stream().filter(entry -> entry.getKey().endsWith(suffix)).toList();
        // 文件存在且唯一是比较内容的前提。
        assertEquals(1, matches.size(), suffix);
        return matches.get(0).getValue();
    }
}

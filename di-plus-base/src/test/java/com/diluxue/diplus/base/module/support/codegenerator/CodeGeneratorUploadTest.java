package com.diluxue.diplus.base.module.support.codegenerator;

import com.diluxue.diplus.base.common.util.JsonUtil;
import com.diluxue.diplus.base.config.LegacyJsonConfig;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeFrontComponentEnum;
import com.diluxue.diplus.base.module.support.codegenerator.domain.entity.CodeGeneratorConfigEntity;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeBasic;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeDelete;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeField;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeInsertAndUpdate;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeInsertAndUpdateField;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.CodeTableField;
import com.diluxue.diplus.base.module.support.codegenerator.service.CodeGeneratorTemplateService;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 图片与文件上传的表单、模型和后端转换测试。
 *
 * @author Codex
 * @since 2026/11/04
 */
class CodeGeneratorUploadTest {

    /** 与生产环境相同的配置 JSON 读写工具。 */
    private final JsonUtil json = new JsonUtil(new LegacyJsonConfig().legacyJsonMapper());

    /**
     * 验证单列、多列表单均生成可上传、回显和保存的字段。
     *
     * 执行流程：验证组件编码 -> 建立上传配置 -> 渲染表单、模型、列表和 DTO/VO ->
     * 图片分支核对格式限制及卡片展示，文件分支核对文本展示 -> 核对共用的文件列表转换。
     *
     * @param component 图片上传或文件上传组件编码
     * @param countPerLine 每行字段数，用于覆盖模板的两种布局分支
     */
    @ParameterizedTest
    @CsvSource({"ImageUpload, 1", "ImageUpload, 2", "FileUpload, 1", "FileUpload, 2"})
    void generatesUploadContract(String component, int countPerLine) {
        // 使用真实字段校验，保证新选项能够通过保存接口的枚举检查。
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            // 限定到组件属性，避免其他配置项干扰本次枚举验证。
            assertTrue(factory.getValidator().validateValue(CodeInsertAndUpdateField.class, "frontComponent", component).isEmpty());
        }
        // 配置保持数据库存储形状，走生产反序列化和模板变量生成入口。
        CodeGeneratorConfigEntity config = config(component, countPerLine);
        // 模板服务不连接数据库，仅消费当前测试的配置。
        CodeGeneratorTemplateService templates = new CodeGeneratorTemplateService();
        // 注入生产 JSON 工具并注册正式模板。
        ReflectionTestUtils.setField(templates, "jsonUtil", json);
        templates.init();
        // 真实表单用于核对控件、回填和变化事件绑定。
        String form = templates.generate("sample_upload", "ts/form.vue", config);
        // 图片和文件均复用公共上传组件及其文件列表协议。
        assertTrue(form.contains("import FileUpload from '/@/components/support/file-upload/index.vue';"));
        assertTrue(form.contains(":default-file-list=\"form.attachment\""));
        assertTrue(form.contains("data-change-field=\"attachment\""));
        assertTrue(form.contains("<FileUpload :disabled=\"saving || !!blocked\""));
        assertTrue(form.contains("@change=\"e => form.attachment = e\""));
        assertTrue(form.contains("_.cloneDeep(_.pick(rowData, Object.keys(formDefault)))"));
        // 图片限制格式并展示缩略图；原有文件上传继续展示文本列表。
        if (CodeFrontComponentEnum.IMAGE_UPLOAD.equalsValue(component)) {
            // 检查图片分支的两个可见配置，不只检查组件名称。
            assertTrue(form.contains("list-type=\"picture-card\""));
            assertTrue(form.contains("accept=\".jpg,.jpeg,.png,.gif,.bmp,.webp\""));
        } else {
            // 文件分支保留原有格式选择范围。
            assertTrue(form.contains("list-type=\"text\""));
            assertTrue(!form.contains("accept="));
        }
        // TypeScript 模型必须接收数组，避免与公共上传组件的 prop 类型冲突。
        String model = templates.generate("sample_upload", "ts/model.ts", config);
        // VO、新增 DTO 和修改 DTO 三处均使用同一公共文件类型。
        assertTrue(model.contains("import type { UploadPreviewFile } from '/@/components/support/file-upload/file-preview';"));
        assertEquals(3, model.split("attachment\\??: UploadPreviewFile\\[\\];", -1).length - 1);
        // 列表使用公共预览组件，接收 VO 转换出的图片数组。
        String list = templates.generate("sample_upload", "ts/list.vue", config);
        // 同时核对导入和实际展示，避免只生成闲置依赖。
        assertTrue(list.contains("import FilePreview from '/@/components/support/file-preview/index.vue';"));
        assertTrue(list.contains("<FilePreview :file-list=\"text\" type=\"picture\" />"));
        // 上传字段同时出现在只读详情中，历史配置未设置省略标志时也应产生有效 Vue 源码。
        assertTrue(list.contains("Array.isArray(text) ? text : []"));
        assertTrue(list.contains("ellipsis: false,"));
        // 新增接口需要将上传对象转换为数据库中的文件标识。
        String add = templates.generate("sample_upload", "java/domain/dto/AddDTO.java", config);
        // 修改接口必须采用与新增一致的存储转换。
        String update = templates.generate("sample_upload", "java/domain/dto/UpdateDTO.java", config);
        // 列表返回时必须把持久化标识还原为上传组件可回填的文件列表。
        String vo = templates.generate("sample_upload", "java/domain/vo/VO.java", config);
        // 两个写入入口及读取入口分别检查实际注解。
        assertTrue(add.contains("@JsonDeserialize(using = FileKeyVoDeserializer.class)"));
        assertTrue(update.contains("@JsonDeserialize(using = FileKeyVoDeserializer.class)"));
        assertTrue(vo.contains("@JsonSerialize(using = FileKeyVoSerializer.class)"));
    }

    /**
     * 验证数据库列为 Long 类型（存储 file.id）的上传字段生成 FileIdVoDeserializer 与 FileIdVoSerializer，且不叠加标量 @SerializeAsString。
     *
     * 执行流程：步骤一 -> 构建 Long 类型图片上传字段配置并初始化模板服务 ->
     * 步骤二 -> 渲染新增 DTO、更新 DTO 与列表 VO ->
     * 步骤三 -> 校验生成代码使用 FileIdVoDeserializer 和 FileIdVoSerializer，且新增 DTO 不含冗余 @SerializeAsString。
     */
    @Test
    void generatesFileIdContractForLongUploadField() {
        // 创建 Long 类型上传字段的代码生成配置实体
        CodeGeneratorConfigEntity config = configWithJavaType(CodeFrontComponentEnum.IMAGE_UPLOAD.getValue(), 1, "Long");
        // 创建模板生成服务实例
        CodeGeneratorTemplateService templates = new CodeGeneratorTemplateService();
        // 注入 JSON 工具依赖以支持配置解析
        ReflectionTestUtils.setField(templates, "jsonUtil", json);
        // 初始化 Velocity 模板映射表
        templates.init();
        // 渲染新增 DTO 代码内容
        String add = templates.generate("sample_upload", "java/domain/dto/AddDTO.java", config);
        // 渲染更新 DTO 代码内容
        String update = templates.generate("sample_upload", "java/domain/dto/UpdateDTO.java", config);
        // 渲染列表 VO 代码内容
        String vo = templates.generate("sample_upload", "java/domain/vo/VO.java", config);
        // 校验新增 DTO 使用按文件主键反序列化的注解
        assertTrue(add.contains("@JsonDeserialize(using = FileIdVoDeserializer.class)"));
        // 校验新增 DTO 未对上传字段叠加标量 @SerializeAsString 注解
        assertFalse(add.contains("@SerializeAsString"));
        // 校验更新 DTO 使用按文件主键反序列化的注解
        assertTrue(update.contains("@JsonDeserialize(using = FileIdVoDeserializer.class)"));
        // 校验列表 VO 使用按文件主键序列化的注解
        assertTrue(vo.contains("@JsonSerialize(using = FileIdVoSerializer.class)"));
    }

    /**
     * 创建一个主键和一个上传字段的完整配置。
     *
     * 执行流程：委托带 Java 类型参数的配置构造方法 -> 返回生产模板可读取的实体。
     *
     * @param component 上传组件编码
     * @param countPerLine 表单每行字段数
     * @return 与持久化配置结构一致的测试配置
     */
    private CodeGeneratorConfigEntity config(String component, int countPerLine) {
        // 默认按字符串存储类型构造上传字段配置
        return configWithJavaType(component, countPerLine, "String");
    }

    /**
     * 创建一个主键和一个指定 Java 类型的上传字段配置。
     *
     * 执行流程：建立基础命名和字段 -> 配置增改及列表 -> 序列化各配置分区 -> 返回生产模板可读取的实体。
     *
     * @param component 上传组件编码
     * @param countPerLine 表单每行字段数
     * @param attachmentJavaType 上传字段的持久化 Java 类型
     * @return 与持久化配置结构一致的测试配置
     */
    private CodeGeneratorConfigEntity configWithJavaType(String component, int countPerLine, String attachmentJavaType) {
        // 基础信息决定生成类名、包名和页面路径。
        CodeBasic basic = new CodeBasic();
        // 固定测试命名和日期，保证每次渲染结果可重复。
        basic.setModuleName("sample");
        basic.setJavaClassName("SampleUpload");
        basic.setJavaPackageName("com.diluxue.diplus.boot.module.business");
        basic.setDescription("上传示例");
        basic.setFrontAuthor("Codex");
        basic.setBackendAuthor("Codex");
        basic.setFrontDate(LocalDateTime.of(2026, 11, 4, 0, 0));
        basic.setBackendDate(LocalDateTime.of(2026, 11, 4, 0, 0));
        // 主键供更新 DTO 自动补入，不作为上传字段。
        CodeField id = field("id", "Long", true);
        // 上传字段按指定 Java 类型（String 或 Long）保存文件标识，前端传输文件对象数组。
        CodeField attachment = field("attachment", attachmentJavaType, false);
        // 同一字段参与新增和修改，以核对两种请求的转换。
        CodeInsertAndUpdateField upload = new CodeInsertAndUpdateField();
        // 使用参数化编码对照图片上传和既有文件上传。
        upload.setColumnName("attachment");
        upload.setFrontComponent(component);
        upload.setInsertFlag(true);
        upload.setUpdateFlag(true);
        upload.setRequiredFlag(false);
        // 每行字段数覆盖单列和多列两段模板。
        CodeInsertAndUpdate form = new CodeInsertAndUpdate();
        // 使用现有抽屉形式和正常宽度，聚焦上传字段。
        form.setIsSupportInsertAndUpdate(true);
        form.setWidth(85);
        form.setCountPerLine(countPerLine);
        form.setFieldList(List.of(upload));
        // 关闭删除，不让删除配置影响上传生成测试。
        CodeDelete deletion = new CodeDelete();
        // 明确关闭删除能力供列表模板读取。
        deletion.setIsSupportDelete(false);
        // 上传列在列表中显示，用于核对 VO 序列化与预览控件。
        CodeTableField column = new CodeTableField();
        // 列名、属性名和标签共同确定预览绑定位置。
        column.setColumnName("attachment");
        column.setFieldName("attachment");
        column.setLabel("附件");
        column.setShowFlag(true);
        // 各分区序列化后由生产入口重新读取，避免测试跳过持久化契约。
        return CodeGeneratorConfigEntity.builder().tableName("sample_upload")
                .basic(json.toJson(basic)).fields(json.toJson(List.of(id, attachment)))
                .insertAndUpdate(json.toJson(form)).deleteInfo(json.toJson(deletion))
                .queryFields("[]").tableFields(json.toJson(List.of(column))).build();
    }

    /**
     * 建立模板所需的字段元数据。
     *
     * 执行流程：建立字段 -> 写入名称、类型和主键标记 -> 返回。
     *
     * @param name 列名与 Java 属性名
     * @param javaType Java 类型
     * @param primary 是否为主键
     * @return 完整的生成字段
     */
    private CodeField field(String name, String javaType, boolean primary) {
        // 字段仅属于内存中的测试配置。
        CodeField field = new CodeField();
        // 最小元数据覆盖模板的类型解析与主键定位。
        field.setColumnName(name);
        field.setColumnComment(name);
        field.setFieldName(name);
        field.setLabel(name);
        field.setJavaType(javaType);
        field.setJsType("string");
        field.setDataType(primary ? "bigint" : "varchar");
        field.setPrimaryKeyFlag(primary);
        field.setAutoIncreaseFlag(false);
        return field;
    }
}

package com.diluxue.diplus.base.module.support.codegenerator.service;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.io.IORuntimeException;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ZipUtil;
import com.google.common.base.CaseFormat;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import com.diluxue.diplus.base.common.util.StringUtil;
import com.diluxue.diplus.base.common.util.JsonUtil;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.codegenerator.domain.entity.CodeGeneratorConfigEntity;
import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.CodeGeneratorConfigDTO;
import com.diluxue.diplus.base.module.support.codegenerator.domain.model.*;
import com.diluxue.diplus.base.module.support.codegenerator.constant.CodeFrontLanguageEnum;
import com.diluxue.diplus.base.module.support.codegenerator.service.type.CodeFieldTypeResolution;
import com.diluxue.diplus.base.module.support.codegenerator.service.type.CodeFieldTypeResolver;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.CodeGenerateBaseVariableService;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.backend.*;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.backend.domain.*;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.front.ApiVariableService;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.front.ConstVariableService;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.front.FormVariableService;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.front.ListVariableService;
import com.diluxue.diplus.base.module.support.codegenerator.service.variable.front.ModelVariableService;
import com.diluxue.diplus.base.module.support.codegenerator.util.CodeGeneratorTool;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.velocity.Template;
import org.apache.velocity.app.Velocity;
import org.apache.velocity.app.VelocityEngine;
import org.apache.velocity.tools.ToolContext;
import org.apache.velocity.tools.ToolManager;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.OutputStream;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 代码生成器 模板 Service
 *
 * @author lzl
 * @date 2026-08-19
 */

@Service
@Slf4j
public class CodeGeneratorTemplateService {

    /**
     * JSON 字段配置错误的用户可定位消息前缀。
     */
    private static final String JSON_FIELD_CONFIGURATION_ERROR_PREFIX = "JSON字段配置错误，列名：";

    /**
     * 压缩包内前端代码的顶级目录，用于与 Java、SQL 代码分开存放。
     */
    private static final String VUE_ARCHIVE_ROOT = "vue/";

    /**
     * 压缩包内后端代码的顶级目录，用于与前端、SQL 代码分开存放。
     */
    private static final String JAVA_ARCHIVE_ROOT = "java/";

    /** Controller 模板注册路径，用于将管理端控制器归档到 controller/admin 包。 */
    private static final String CONTROLLER_TEMPLATE_FILE = "java/controller/Controller.java";

    /** 管理端控制器文件名前缀，与 Controller 模板中的类名前缀保持一致。 */
    private static final String ADMIN_CONTROLLER_NAME_PREFIX = "Admin";

    /** 管理端控制器在业务包内的相对目录，与 service 目录同级。 */
    private static final String ADMIN_CONTROLLER_RELATIVE_DIRECTORY = "/controller/admin/";

    @Resource
    private JsonUtil jsonUtil;

    /**
     * JSON 字段统一类型解析器，用于动态 BO 与模板路径共用 JSON 分支判断。
     */
    private final CodeFieldTypeResolver codeFieldTypeResolver = new CodeFieldTypeResolver();


    private Map<String, CodeGenerateBaseVariableService> map = new HashMap<>();

    @PostConstruct
    public void init() {
        // 后端
        map.put("java/domain/entity/Entity.java", new EntityVariableService());
        map.put("java/domain/dto/AddDTO.java", new AddDTOVariableService());
        map.put("java/domain/dto/UpdateDTO.java", new UpdateDTOVariableService());
        map.put("java/domain/dto/query/QueryDTO.java", new QueryDTOVariableService());
        map.put("java/domain/vo/VO.java", new VOVariableService());
        map.put("java/controller/Controller.java", new ControllerVariableService());
        map.put("java/service/Service.java", new ServiceVariableService());
        map.put("java/service/impl/ServiceImpl.java", new ServiceImplVariableService());
        map.put("java/dao/Dao.java", new DaoVariableService());
        map.put("java/dao/Dao.xml", new DaoXmlVariableService());
        // 菜单 SQL
        map.put("sql/Menu.sql", new MenuVariableService());
        // 前端
        map.put("js/api.js", new ApiVariableService());
        map.put("js/const.js", new ConstVariableService());
        map.put("js/list.vue", new ListVariableService());
        map.put("js/form.vue", new FormVariableService());
        // ts前端
        map.put("ts/api.ts", new ApiVariableService());
        map.put("ts/const.ts", new ConstVariableService());
        map.put("ts/model.ts", new ModelVariableService());
        map.put("ts/list.vue", new ListVariableService());
        map.put("ts/form.vue", new FormVariableService());
    }

    /**
     * 生成并压缩指定数据表的前后端代码。
     *
     * 执行流程：读取基础命名配置 -> 跳过未选中的前端语言模板 ->
     * 按其余模板生成 Java、SQL、前端及枚举文件（同名枚举只生成一次） -> 将生成目录压缩到输出流 -> 删除临时目录。
     *
     * @param outputStream 代码压缩包输出流
     * @param tableName 当前数据库表名
     * @param codeGeneratorConfigEntity 当前表的代码生成配置
     */
    public void zipGeneratedFiles(OutputStream outputStream, String tableName, CodeGeneratorConfigEntity codeGeneratorConfigEntity) {
        log.info("代码生成 - 生成下载归档, tableName: {}", tableName);
        String uuid = IdUtil.fastSimpleUUID();
        File dir = new File(uuid);

        // 1、生产文件
        CodeBasic basic = jsonUtil.fromJson(codeGeneratorConfigEntity.getBasic(), CodeBasic.class);
        // 统一解析持久化前端语言，非法历史值必须在生成压缩包前明确失败。
        CodeFrontLanguageEnum frontLanguage = resolveFrontLanguage(basic);
        // 读取字段配置后先校验 JSON 分支，防止下载流程在动态文件生成前输出残缺实体。
        List<CodeField> fields = jsonUtil.fromJsonList(codeGeneratorConfigEntity.getFields(), CodeField.class);
        // 组装完整配置表单，以复用预览入口同一套 JSON 列校验与可定位错误信息。
        CodeGeneratorConfigDTO validationDTO = buildConfigDTO(tableName, basic, fields, codeGeneratorConfigEntity);
        // JSON 配置不完整时直接终止下载，避免压缩包混入无类型字段或空白动态文件。
        validateJsonFieldConfigurations(validationDTO);
        // 新配置将模块名用于包路径、Java 类名用于文件名；旧配置通过回退逻辑继续使用 moduleName。
        String javaClassName = getJavaClassName(basic);

        for (Map.Entry<String, CodeGenerateBaseVariableService> entry : map.entrySet()) {
            try {
                String templateFile = entry.getKey();
                // 仅输出配置选中的前端语言；Java、SQL 与动态 Java 文件不属于此前端路径筛选。
                if (!isSelectedFrontLanguageTemplate(templateFile, frontLanguage)) {
                    continue;
                }
                String upperCamel = new CodeGeneratorTool().lowerCamel2UpperCamel(javaClassName);
                String lowerHyphen = new CodeGeneratorTool().lowerCamel2LowerHyphen(javaClassName);
                String[] templateSplit = templateFile.split("/");
                String lastSegment = templateSplit[templateSplit.length - 1];
                // Java 与 SQL 文件使用大驼峰业务类名前缀；页面文件名固定，api/const 文件保留模块前缀。
                String fileName = (templateFile.startsWith("java") || templateFile.startsWith("sql/")) ? upperCamel + lastSegment
                        : ("list.vue".equals(lastSegment) || "form.vue".equals(lastSegment) ? lastSegment : lowerHyphen + "-" + lastSegment);
                // 管理端控制器单独添加使用方前缀，确保下载文件名与模板声明的类名一致。
                if (CONTROLLER_TEMPLATE_FILE.equals(templateFile)) {
                    fileName = ADMIN_CONTROLLER_NAME_PREFIX + fileName;
                }
                String fullPathFileName = buildGeneratedPath(templateFile, basic, fileName, lowerHyphen);

                String fileContent = generate(tableName, templateFile, codeGeneratorConfigEntity);
                File file = new File(uuid + "/" + fullPathFileName);
                file.getParentFile().mkdirs();
                FileUtil.appendUtf8String(fileContent, file);
            } catch (IORuntimeException e) {
                log.error(e.getMessage(), e);
            }
        }

        // 2、后端的枚举文件
        if (CollectionUtils.isNotEmpty(fields)) {
            List<CodeField> enumFiledList = fields.stream().filter(e -> StringUtil.isNotBlank(e.getEnumName())).collect(Collectors.toList());
            // 多个字段可引用同一枚举，同一个最终类名只输出一次完整源码。
            Set<String> generatedEnums = new LinkedHashSet<>();
            for (CodeField codeField : enumFiledList) {
                Map<String, Object> variablesMap = new HashMap<>();

                String enumName = CaseFormat.LOWER_CAMEL.to(CaseFormat.UPPER_CAMEL, codeField.getEnumName());
                if (!enumName.endsWith("Enum")) {
                    enumName = enumName + "Enum";
                }
                // 使用归档实际类名去重，保留已有命名及目录规则。
                if (!generatedEnums.add(enumName)) {
                    continue;
                }
                variablesMap.put("enumName", enumName);
                variablesMap.put("enumDesc", codeField.getColumnComment());
                variablesMap.put("enumJavaType", codeField.getJavaType());
                variablesMap.put("basic", basic);
                variablesMap.put("packageName", getFullJavaPackageName(basic) + ".constant");

                String fileContent = render("code-generator-template/java/constant/enum.java.vm", variablesMap);
                File file = new File(uuid + "/" + JAVA_ARCHIVE_ROOT + "src/main/java/"
                        + toJavaPackagePath(getFullJavaPackageName(basic)) + "/constant/" + enumName + ".java");
                file.getParentFile().mkdirs();
                FileUtil.appendUtf8String(fileContent, file);
            }
        }

        // 3、JSON GENERATED 对象必须随压缩包输出，确保实体和前端类型引用完整可编译。
        generateJsonDynamicFiles(uuid, tableName, codeGeneratorConfigEntity, basic, fields);

        ZipUtil.zip(outputStream, StandardCharsets.UTF_8, false, null, dir);

        FileUtil.del(dir);

    }

    /**
     * 根据模板类别计算压缩包内的标准工程路径。
     *
     * 执行流程：Controller 写入 java 顶级目录下的业务包/controller/admin 目录 ->
     * TypeScript 页面写入 views 业务目录 -> API 与模型写入 api 业务目录 ->
     * 常量写入 constants 业务目录 -> 菜单 SQL 写入 sql/ 顶级目录 ->
     * Java 源码和 Mapper XML 写入 java/ 顶级目录下的标准工程路径。
     *
     * @param templateFile 模板注册路径
     * @param basic 基础命名配置
     * @param fileName 生成后的文件名
     * @param lowerHyphen 功能短横线名称
     * @return 压缩包内相对路径
     */
    private String buildGeneratedPath(String templateFile, CodeBasic basic, String fileName, String lowerHyphen) {
        // 控制器与 Service 共用 Java 源码根目录，并在 controller 下按管理端分包。
        if (CONTROLLER_TEMPLATE_FILE.equals(templateFile)) {
            // 将完整业务包转换为归档路径，确保目录与控制器 package 声明一致。
            return JAVA_ARCHIVE_ROOT + "src/main/java/" + toJavaPackagePath(getFullJavaPackageName(basic))
                    + ADMIN_CONTROLLER_RELATIVE_DIRECTORY + fileName;
        }
        // 模板父目录用于将 Java 模板相对目录映射到源码包路径。
        String templateDirectory = templateFile.substring(0, templateFile.lastIndexOf('/'));
        // TypeScript 列表和表单属于页面实现，统一写入对应业务功能的 views 目录。
        if ("ts/list.vue".equals(templateFile) || "ts/form.vue".equals(templateFile)) {
            // 模块名统一小写，保持与 Java 包目录及管理端业务目录的命名规则一致。
            String moduleName = basic.getModuleName().trim().toLowerCase(Locale.ROOT);
            return VUE_ARCHIVE_ROOT + "src/views/business/" + moduleName + "/" + lowerHyphen + "/" + fileName;
        }
        // 前端 API 与 TypeScript 接口模型按模块和功能归档，保证 API 的相对模型导入可解析。
        if ("js/api.js".equals(templateFile) || "ts/api.ts".equals(templateFile) || "ts/model.ts".equals(templateFile)) {
            // 模块名统一小写，保持与前端业务目录命名约定一致。
            String moduleName = basic.getModuleName().trim().toLowerCase(Locale.ROOT);
            return VUE_ARCHIVE_ROOT + "src/api/business/" + moduleName + "/" + lowerHyphen + "/" + fileName;
        }
        // 前端常量文件按模块和功能归档，保持与业务 API、页面目录的层级一致。
        if ("js/const.js".equals(templateFile) || "ts/const.ts".equals(templateFile)) {
            // 模块名统一小写，功能名沿用文件名计算时使用的短横线形式。
            String moduleName = basic.getModuleName().trim().toLowerCase(Locale.ROOT);
            return VUE_ARCHIVE_ROOT + "src/constants/business/" + moduleName + "/" + lowerHyphen + "/" + fileName;
        }
        if (templateFile.startsWith("js/")) {
            return VUE_ARCHIVE_ROOT + "js/" + lowerHyphen + "/" + fileName;
        }
        if (templateFile.startsWith("ts/")) {
            return VUE_ARCHIVE_ROOT + "ts/" + lowerHyphen + "/" + fileName;
        }
        if (templateFile.startsWith("sql/")) {
            return "sql/" + fileName;
        }
        if (templateFile.startsWith("java/dao/") && templateFile.endsWith("Dao.xml")) {
            return JAVA_ARCHIVE_ROOT + "src/main/resources/mapper/"
                    + toBusinessPackagePath(getFullJavaPackageName(basic)) + "/" + fileName;
        }
        // 去除模板中的 java 前缀，保留 controller/service/dao 等包内相对目录。
        String javaRelativeDirectory = templateDirectory.substring("java/".length());
        return JAVA_ARCHIVE_ROOT + "src/main/java/" + toJavaPackagePath(getFullJavaPackageName(basic))
                + "/" + javaRelativeDirectory + "/" + fileName;
    }

    /**
     * 生成 JSON 字段派生的动态 Java 文件。
     *
     * 执行流程：遍历字段并调用集中类型解析器 -> GENERATED 对象按类型名去重生成 BO -> 写入标准业务包路径。
     *
     * @param uuid 当前下载临时目录名
     * @param tableName 当前数据表名
     * @param codeGeneratorConfigEntity 当前表代码生成配置
     * @param basic 基础命名配置
     * @param fields 当前表字段配置
     */
    private void generateJsonDynamicFiles(String uuid, String tableName, CodeGeneratorConfigEntity codeGeneratorConfigEntity,
                                          CodeBasic basic, List<CodeField> fields) {
        // 记录已输出的 GENERATED 对象名，避免多个字段复用同一 JSON 结构时产生重复 Java 类。
        Set<String> generatedTypeNames = new LinkedHashSet<>();
        for (CodeField field : fields) {
            // 使用唯一解析入口判断 JSON 分支、对象来源和数组类型，禁止下载链路另行推导。
            CodeFieldTypeResolution resolution = codeFieldTypeResolver.resolve(field);
            if (!resolution.isJson()) {
                continue;
            }

            if (resolution.isGeneratedObject() && generatedTypeNames.add(resolution.getObjectTypeName())) {
                // GENERATED 对象使用动态 BO 路径，预览入口可用同一路径得到相同内容。
                String jsonBoTemplateFile = "java/domain/bo/" + resolution.getObjectTypeName() + ".java";
                String jsonBoPath = JAVA_ARCHIVE_ROOT + "src/main/java/" + toJavaPackagePath(getFullJavaPackageName(basic))
                        + "/domain/bo/" + resolution.getObjectTypeName() + ".java";
                // 渲染并写入对象 BO，供实体、表单和 VO 导入。
                writeGeneratedFile(uuid, jsonBoPath, generate(tableName, jsonBoTemplateFile, codeGeneratorConfigEntity));
            }
        }
    }

    /**
     * 将已渲染的代码写入下载临时目录。
     *
     * 执行流程：根据压缩包相对路径创建父目录 -> 使用 UTF-8 写入全部代码内容；写入失败时向上抛出避免产生残缺压缩包。
     *
     * @param uuid 当前下载临时目录名
     * @param relativePath 压缩包内 Java 文件相对路径
     * @param fileContent 已渲染的源代码
     */
    private void writeGeneratedFile(String uuid, String relativePath, String fileContent) {
        // 根据压缩包相对路径定位实际临时文件，保证下载目录结构与预览路径一致。
        File file = new File(uuid + "/" + relativePath);
        // 创建目标源码目录，避免动态 BO 因目录不存在而遗漏。
        file.getParentFile().mkdirs();
        // 以 UTF-8 写入完整模板内容；IO 失败由 Hutool 运行时异常上抛并阻止不完整下载。
        FileUtil.appendUtf8String(fileContent, file);
    }

    /**
     * 获取完整 Java 包名。
     *
     * 执行流程：读取基础包名 -> 识别新配置的 Java 类名 -> 将模块名规范化为小写并追加到基础包名；
     * 未提供 Java 类名时按历史配置返回原包名，避免存量配置目录迁移。
     *
     * @param basic 基础命名配置
     * @return 包含模块段的完整 Java 包名
     */
    private String getFullJavaPackageName(CodeBasic basic) {
        // 读取基础包名，作为历史配置和新配置的共同前缀。
        String javaPackageName = basic.getJavaPackageName();
        // 只有新配置同时提供 Java 类名时才追加模块段，兼容历史 moduleName 兼作类名的 JSON。
        if (StringUtil.isBlank(basic.getJavaClassName()) || StringUtil.isBlank(basic.getModuleName())) {
            return javaPackageName;
        }
        // Java 包段统一小写，避免生成不符合包名约定的目录和 package 声明。
        String modulePackageName = basic.getModuleName().trim().toLowerCase(Locale.ROOT);
        // 模块名跟在基础包名之后，形成如 com.hy.test 的完整包名。
        return javaPackageName + "." + modulePackageName;
    }

    /**
     * 获取 Java 类名。
     *
     * 执行流程：优先读取 javaClassName -> 缺失时回退到历史 moduleName，确保文件名和模板类名一致。
     *
     * @param basic 基础命名配置
     * @return Java 类名原始命名
     */
    private String getJavaClassName(CodeBasic basic) {
        // 新配置将 Java 类名与包模块名分离，历史配置仍将 moduleName 作为类名。
        return StringUtil.isNotBlank(basic.getJavaClassName()) ? basic.getJavaClassName() : basic.getModuleName();
    }

    /**
     * 将 Java 包名转换为源码目录路径。
     *
     * @param javaPackageName Java 包名
     * @return Java 源码目录相对路径
     */
    private String toJavaPackagePath(String javaPackageName) {
        return javaPackageName.replace('.', '/');
    }

    /**
     * 将 Java 包名转换为 DAO XML 业务目录路径。
     *
     * @param javaPackageName Java 包名
     * @return resources/mapper 下的业务目录路径
     */
    private String toBusinessPackagePath(String javaPackageName) {
        // 业务包标记用于剥离基础包前缀，仅保留 mapper 目录所需的领域路径。
        String marker = ".module.";
        // 标记下标用于区分带 module 约定的包名和兼容旧配置的完整包名。
        int markerIndex = javaPackageName.indexOf(marker);
        // 根据标记选择业务后缀或完整包名，保证历史配置仍可生成代码。
        String businessPackage = markerIndex >= 0
                ? javaPackageName.substring(markerIndex + marker.length())
                : javaPackageName;
        return businessPackage.replace('.', '/').toLowerCase(Locale.ROOT);
    }


    /**
     * 渲染指定模板文件。
     *
     * 执行流程：校验模板注册信息 -> 读取配置分区并组装通用变量 -> 合并模板专属变量 -> 渲染并返回文本；
     * 模板不存在或当前业务不支持时返回对应提示文本。
     *
     * @param tableName 当前数据库表名
     * @param file 模板相对路径或其后缀路径
     * @param codeGeneratorConfigEntity 当前表的代码生成配置
     * @return 渲染后的模板文本或业务提示
     */
    public String generate(String tableName, String file, CodeGeneratorConfigEntity codeGeneratorConfigEntity) {
        log.info("代码生成 - 渲染模板, templateFile: {}", file);

        // -------------------- 1 校验不支持的代码生成，比如增加、删除等 --------------------

        // 保留原始预览路径，用于在静态模板未命中时解析 JSON BO 动态路径。
        String requestedFile = file;
        // 静态模板继续保留原有的后缀匹配行为，兼容既有预览请求。
        Optional<String> optional = map.keySet().stream().filter(templateFile -> templateFile.contains(requestedFile)).findFirst();
        // 静态模板命中时直接取得模板路径及变量服务；动态模板会在配置反序列化后解析。
        String templateFile = optional.orElse(null);
        CodeGenerateBaseVariableService codeGenerateBaseVariableService = templateFile == null ? null : map.get(templateFile);

        CodeBasic basic = jsonUtil.fromJson(codeGeneratorConfigEntity.getBasic(), CodeBasic.class);
        // 预览与下载使用同一语言解析规则，避免非法持久化值在预览时被静默忽略。
        CodeFrontLanguageEnum frontLanguage = resolveFrontLanguage(basic);
        List<CodeField> fields = jsonUtil.fromJsonList(codeGeneratorConfigEntity.getFields(), CodeField.class);
        CodeInsertAndUpdate insertAndUpdate = jsonUtil.fromJson(codeGeneratorConfigEntity.getInsertAndUpdate(), CodeInsertAndUpdate.class);
        CodeDelete deleteInfo = jsonUtil.fromJson(codeGeneratorConfigEntity.getDeleteInfo(), CodeDelete.class);
        List<CodeQueryField> queryFields = jsonUtil.fromJsonList(codeGeneratorConfigEntity.getQueryFields(), CodeQueryField.class);
        List<CodeTableField> tableFields = jsonUtil.fromJsonList(codeGeneratorConfigEntity.getTableFields(), CodeTableField.class);
        tableFields.forEach(e -> e.setWidth(e.getWidth() == null ? 0 : e.getWidth()));

        CodeGeneratorConfigDTO configDTO = buildConfigDTO(tableName, basic, fields, codeGeneratorConfigEntity);

        // 在任何模板渲染前校验 JSON 配置，避免历史 JSON 列缺少结构配置时生成空类型或触发空指针。
        validateJsonFieldConfigurations(configDTO);

        if (codeGenerateBaseVariableService == null) {
            // 静态模板未命中时，按 JSON 配置解析允许预览的动态 BO 路径。
            DynamicTemplateDefinition dynamicTemplate = resolveDynamicTemplate(requestedFile, configDTO);
            if (dynamicTemplate == null) {
                return "不存在此模板！";
            }
            // 动态定义同时提供真实资源模板路径与绑定到字段或对象名的变量服务。
            templateFile = dynamicTemplate.templateFile();
            codeGenerateBaseVariableService = dynamicTemplate.variableService();
        }

        // 静态前端模板必须与当前配置的语言一致；Java、SQL 与动态 Java 模板保持可预览。
        validatePreviewFrontLanguage(templateFile, frontLanguage);

        if (!codeGenerateBaseVariableService.isSupport(configDTO)) {
            return "业务不需要此功能，故没有生成代码；";
        }

        // -------------------- 2 通用模板的变量 --------------------
        Map<String, Object> variablesMap = new HashMap<>();


        // 将基础模型复制为模板 Map，避免修改持久化配置对象本身。
        Map<String, Object> basicMap = BeanUtil.beanToMap(basic);
        // 模板中的 packageName 代表完整业务包，需覆盖为包含模块段的值。
        basicMap.put("javaPackageName", getFullJavaPackageName(basic));
        // 缺失父菜单编码时以空串生成顶级菜单；有值时规范空白并转义，保持 SQL 字面量边界。
        String escapedParentMenuNo = escapeSqlStringLiteralContent(basic.getParentMenuNo() == null ? "" : basic.getParentMenuNo().trim());
        // 将规范后的可选编码传给菜单模板，空串走顶级菜单分支。
        basicMap.put("parentMenuNo", escapedParentMenuNo);
        basicMap.put("frontDate", DateUtil.formatLocalDateTime(basic.getFrontDate()));
        basicMap.put("backendDate", DateUtil.formatLocalDateTime(basic.getBackendDate()));

        // 向所有模板注入包含完整包名的基础配置，覆盖直接引用 basic.javaPackageName 的模板。
        variablesMap.put("basic", basicMap);
        variablesMap.put("fields", fields);
        variablesMap.put("insertAndUpdate", insertAndUpdate);
        variablesMap.put("deleteInfo", deleteInfo);
        variablesMap.put("queryFields", queryFields);
        // 保存后经原分页接口精确回读，不覆盖已有的同名业务筛选项。
        Set<String> queryNames = new LinkedHashSet<>();
        if (queryFields != null) {
            for (CodeQueryField queryField : queryFields) {
                queryNames.add(queryField.getFieldName());
            }
        }
        String savedRecordKey = "savedRecordId";
        while (queryNames.contains(savedRecordKey)) {
            savedRecordKey += "Key";
        }
        variablesMap.put("savedRecordKey", savedRecordKey);
        variablesMap.put("tableFields", tableFields);
        variablesMap.put("tableName", tableName);

        //名词的大写开头和小写开头
        HashMap<String, String> names = new HashMap<>();
        names.put("lowerCamel", CaseFormat.UPPER_CAMEL.to(CaseFormat.LOWER_CAMEL, getJavaClassName(basic)));
        names.put("upperCamel", CaseFormat.UPPER_CAMEL.to(CaseFormat.UPPER_CAMEL, getJavaClassName(basic)));
        names.put("lowerHyphenCamel", CaseFormat.UPPER_CAMEL.to(CaseFormat.LOWER_HYPHEN, getJavaClassName(basic)));
        // 页面菜单编码使用解析后的 Java 类名，兼容历史 javaClassName 缺失时回退的 moduleName。
        names.put("upperUnderscore", CaseFormat.UPPER_CAMEL.to(CaseFormat.UPPER_UNDERSCORE, getJavaClassName(basic)));
        // 菜单组件路径复用下载目录的模块名规范，避免大小写输入导致路由组件无法加载。
        names.put("moduleName", basic.getModuleName().trim().toLowerCase(Locale.ROOT));
        variablesMap.put("name", names);

        //主键字段名称和java类型
        CodeField primaryKeycodeField = fields.stream().filter(e -> e.getPrimaryKeyFlag()).findFirst().get();
        if (primaryKeycodeField != null) {
            variablesMap.put("primaryKeyJavaType", primaryKeycodeField.getJavaType());
            variablesMap.put("primaryKeyFieldName", primaryKeycodeField.getFieldName());
            variablesMap.put("savedRecordGetter", "get" + new CodeGeneratorTool().lowerCamel2UpperCamel(primaryKeycodeField.getFieldName()));
            variablesMap.put("primaryKeyColumnName", primaryKeycodeField.getColumnName());
        }

        // -------------------- 3、针对此 模板 的特殊变量 --------------------

        Map<String, Object> specialVariables = codeGenerateBaseVariableService.getInjectVariablesMap(configDTO);
        variablesMap.putAll(specialVariables);

        // 菜单和前端按钮必须采用实际生成的后端权限，不能分别维护权限前缀或后缀。
        if (templateFile.startsWith("sql/") || templateFile.endsWith("/list.vue") || templateFile.endsWith("/form.vue")) {
            // 单独准备 Controller 变量，避免其导入和包名覆盖当前前端或 SQL 模板变量。
            Map<String, Object> controllerVariables = new HashMap<>(variablesMap);
            // 按同一配置补齐 Controller 所需变量，使功能开关的裁剪与正式后端产物完全一致。
            controllerVariables.putAll(map.get(CONTROLLER_TEMPLATE_FILE).getInjectVariablesMap(configDTO));
            // 使用正式 Controller 模板取得完整注解，不重新实现任何权限码拼接规则。
            String controller = render("code-generator-template/" + CONTROLLER_TEMPLATE_FILE + ".vm", controllerVariables);
            // 将后端方法权限与去重后的菜单按钮交给当前模板消费。
            variablesMap.putAll(((MenuVariableService) map.get("sql/Menu.sql")).resolvePermissions(controller));
        }

        // -------------------- 4、模板 生成代码 --------------------

        return render("code-generator-template/" + templateFile + ".vm", variablesMap);
    }

    /**
     * 转义 SQL 单引号字面量中的菜单编码内容。
     *
     * 执行流程：先将反斜杠转为双反斜杠 -> 再将单引号替换为两个单引号 ->
     * 返回可安全嵌入 MySQL 单引号字符串字面量的内容。
     *
     * @param value 原始上级菜单编码
     * @return 适用于 SQL 单引号字面量的转义内容
     */
    private String escapeSqlStringLiteralContent(String value) {
        return value.replace("\\", "\\\\").replace("'", "''");
    }

    /**
     * 解析当前配置选中的前端语言。
     *
     * 执行流程：读取基础配置语言值 -> 与前端语言枚举逐项匹配 -> 匹配时返回枚举项；
     * 未匹配时记录错误并抛出业务异常，阻止下载或预览静默遗漏前端文件。
     *
     * @param basic 已反序列化的基础命名配置
     * @return 当前配置对应的前端语言枚举
     * @throws BusinessException 前端语言为空或不属于 js、ts 时抛出
     */
    private CodeFrontLanguageEnum resolveFrontLanguage(CodeBasic basic) {
        // 读取 JSON 中的原始值，保留它用于异常日志定位历史持久化配置。
        String frontLanguageValue = basic.getFrontLanguage();
        for (CodeFrontLanguageEnum frontLanguage : CodeFrontLanguageEnum.values()) {
            // 命中公开小写语言值时返回，供下载和预览复用同一判断结果。
            if (frontLanguage.equalsValue(frontLanguageValue)) {
                return frontLanguage;
            }
        }

        // 构造明确的业务异常，禁止未知非空持久化值生成没有前端源码的压缩包。
        BusinessException exception = new BusinessException("代码生成前端语言配置错误，仅支持 js 或 ts");
        // 记录无法匹配的原始配置值，便于定位历史数据而不泄露敏感信息。
        log.error("代码生成 - 校验前端语言失败, frontLanguage: {}", frontLanguageValue, exception);
        throw exception;
    }

    /**
     * 判断模板是否属于当前选中的前端语言。
     *
     * 执行流程：解析模板路径中的前端语言目录 -> Java、SQL 与动态 Java 路径视为非前端模板直接通过；
     * 前端模板仅在目录语言与当前配置相同时通过。
     *
     * @param templateFile 已解析到的实际模板路径
     * @param frontLanguage 当前配置选中的前端语言
     * @return 当前模板可由选中语言下载或预览时返回 true
     */
    private boolean isSelectedFrontLanguageTemplate(String templateFile, CodeFrontLanguageEnum frontLanguage) {
        // 解析模板路径所属的前端语言；非前端路径为 null。
        CodeFrontLanguageEnum templateFrontLanguage = resolveTemplateFrontLanguage(templateFile);
        return templateFrontLanguage == null || templateFrontLanguage == frontLanguage;
    }

    /**
     * 校验前端静态模板预览语言与当前配置一致。
     *
     * 执行流程：复用下载筛选判断 -> 一致或非前端模板时继续渲染；
     * 请求另一前端语言时记录实际模板和配置语言并抛出业务异常。
     *
     * @param templateFile 已解析到的实际静态或动态模板路径
     * @param frontLanguage 当前配置选中的前端语言
     * @throws BusinessException 请求的前端模板语言与当前配置不一致时抛出
     */
    private void validatePreviewFrontLanguage(String templateFile, CodeFrontLanguageEnum frontLanguage) {
        // Java、SQL、动态 Java 或已选中语言模板可直接预览。
        if (isSelectedFrontLanguageTemplate(templateFile, frontLanguage)) {
            return;
        }

        // 读取请求实际命中的模板语言，用于向调用方说明冲突原因。
        CodeFrontLanguageEnum templateFrontLanguage = resolveTemplateFrontLanguage(templateFile);
        // 构造预览冲突异常，明确告知配置语言和请求语言。
        BusinessException exception = new BusinessException("当前前端语言为 " + frontLanguage.getValue()
                + "，不能预览 " + templateFrontLanguage.getValue() + " 模板：" + templateFile);
        // 记录预览请求的实际模板和配置语言，帮助定位前端调用传入的错误路径。
        log.error("代码生成 - 前端模板预览语言不匹配, templateFile: {}", templateFile, exception);
        throw exception;
    }

    /**
     * 从实际模板路径识别前端语言目录。
     *
     * 执行流程：遍历受支持前端语言枚举 -> 匹配语言目录前缀时返回枚举项 ->
     * 所有 Java、SQL 或动态 Java 路径均未匹配并返回 null。
     *
     * @param templateFile 已解析到的实际模板路径
     * @return 模板所属前端语言；非前端模板返回 null
     */
    private CodeFrontLanguageEnum resolveTemplateFrontLanguage(String templateFile) {
        for (CodeFrontLanguageEnum frontLanguage : CodeFrontLanguageEnum.values()) {
            // 使用枚举公开值组成路径前缀，避免下载和预览分别维护 js、ts 常量。
            if (templateFile.startsWith(frontLanguage.getValue() + "/")) {
                return frontLanguage;
            }
        }
        return null;
    }

    /**
     * 校验当前配置中所有数据库 JSON 字段的结构配置。
     *
     * 执行流程：遍历字段 -> 识别数据库 JSON 列 -> 调用集中解析器校验完整分支 ->
     * 失败时记录列名并抛出业务异常，阻止预览或下载生成残缺源码。
     *
     * @param form 已反序列化的代码生成配置
     */
    private void validateJsonFieldConfigurations(CodeGeneratorConfigDTO form) {
        for (CodeField field : form.getFields()) {
            // 非 JSON 列保持历史类型行为，不要求配置 jsonConfig。
            if (!codeFieldTypeResolver.isJsonDataType(field.getDataType())) {
                continue;
            }
            try {
                // 使用共享校验和解析入口，确保保存、预览、下载的 JSON 分支规则完全一致。
                codeFieldTypeResolver.resolve(field);
            } catch (IllegalArgumentException exception) {
                // 记录表和列定位信息，便于排查历史配置缺失或 JSON 分支字段混用。
                log.error("代码生成 - JSON字段配置校验失败, columnName: {}", field.getColumnName(), exception);
                throw new BusinessException(JSON_FIELD_CONFIGURATION_ERROR_PREFIX + field.getColumnName()
                        + "，原因：" + exception.getMessage());
            }
        }
    }

    /**
     * 将持久化配置实体反序列化为模板和 JSON 校验共用的表单对象。
     *
     * 执行流程：读取增改、删除、查询与列表分区 -> 规范列表宽度空值 -> 组装并返回带表名的完整配置表单。
     *
     * @param tableName 当前数据表名
     * @param basic 已反序列化的基础命名配置
     * @param fields 已反序列化的字段配置
     * @param codeGeneratorConfigEntity 当前表持久化配置
     * @return 模板、预览与下载可共用的完整配置表单
     */
    private CodeGeneratorConfigDTO buildConfigDTO(String tableName, CodeBasic basic, List<CodeField> fields,
                                                     CodeGeneratorConfigEntity codeGeneratorConfigEntity) {
        // 读取增改配置，决定 AddDTO、UpdateDTO 和前端表单是否应生成。
        CodeInsertAndUpdate insertAndUpdate = jsonUtil.fromJson(codeGeneratorConfigEntity.getInsertAndUpdate(), CodeInsertAndUpdate.class);
        // 读取删除配置，保持既有模板条件渲染行为。
        CodeDelete deleteInfo = jsonUtil.fromJson(codeGeneratorConfigEntity.getDeleteInfo(), CodeDelete.class);
        // 读取查询字段，供 QueryDTO、DAO XML 和 TS 列表模板共同使用。
        List<CodeQueryField> queryFields = jsonUtil.fromJsonList(codeGeneratorConfigEntity.getQueryFields(), CodeQueryField.class);
        // 读取列表字段，供 VO、DAO XML 和 TS 模型共同使用。
        List<CodeTableField> tableFields = jsonUtil.fromJsonList(codeGeneratorConfigEntity.getTableFields(), CodeTableField.class);
        // 规范历史列表字段中缺失的宽度，保持原有模板数值判断安全。
        tableFields.forEach(tableField -> tableField.setWidth(tableField.getWidth() == null ? 0 : tableField.getWidth()));
        // 返回各分区统一绑定的表单，供预览与下载一致地使用。
        return CodeGeneratorConfigDTO.builder()
                .basic(basic)
                .fields(fields)
                .insertAndUpdate(insertAndUpdate)
                .deleteInfo(deleteInfo)
                .queryFields(queryFields)
                .tableFields(tableFields)
                .tableName(tableName)
                .build();
    }

    /**
     * 解析 JSON 派生文件的动态预览定义。
     *
     * 执行流程：遍历字段并调用集中类型解析器 -> GENERATED 对象匹配 BO 路径 -> 返回真实模板资源及带参数变量服务。
     *
     * @param requestedFile 客户端请求的完整路径或路径后缀
     * @param form 已反序列化的代码生成配置
     * @return 动态模板定义；未匹配时返回 null
     */
    private DynamicTemplateDefinition resolveDynamicTemplate(String requestedFile, CodeGeneratorConfigDTO form) {
        for (CodeField field : form.getFields()) {
            // 统一解析 JSON 形态，避免预览路径与下载、实体、XML 对对象来源产生分叉。
            CodeFieldTypeResolution resolution = codeFieldTypeResolver.resolve(field);
            if (!resolution.isJson()) {
                continue;
            }

            if (resolution.isGeneratedObject()) {
                // GENERATED 对象的动态路径以对象类型名命名，支持完整路径和历史后缀预览请求。
                String jsonBoRequestedPath = "java/domain/bo/" + resolution.getObjectTypeName() + ".java";
                if (jsonBoRequestedPath.contains(requestedFile)) {
                    return new DynamicTemplateDefinition("java/domain/bo/JsonBO.java",
                            new JsonBOVariableService(resolution.getObjectTypeName()));
                }
            }
        }
        return null;
    }

    /**
     * 动态 JSON 文件预览所需的真实模板资源与变量服务。
     *
     * @param templateFile Classpath 下的 Velocity 模板路径
     * @param variableService 已绑定字段或对象类型的模板变量服务
     */
    private record DynamicTemplateDefinition(String templateFile, CodeGenerateBaseVariableService variableService) {
    }

    /**
     * 渲染
     *
     * @param templateFile
     * @param variablesMap
     * @return
     */
    private String render(String templateFile, Map<String, Object> variablesMap) {
        VelocityEngine engine = new VelocityEngine();
        engine.setProperty(Velocity.FILE_RESOURCE_LOADER_CACHE, true);
        engine.setProperty(Velocity.INPUT_ENCODING, "UTF-8");
        engine.setProperty("resource.loader.file.class", "org.apache.velocity.runtime.resource.loader.ClasspathResourceLoader");
        engine.init();
        Template template = engine.getTemplate(templateFile);

        //加载tools.xml配置文件
        ToolManager toolManager = new ToolManager();
        toolManager.configure("code-generator-template/tools.xml");

        //注入变量
        ToolContext context = toolManager.createContext();
        context.putAll(variablesMap);

        StringWriter sw = new StringWriter();
        template.merge(context, sw);
        return sw.toString();
    }

}

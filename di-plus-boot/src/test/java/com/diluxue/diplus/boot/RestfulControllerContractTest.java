package com.diluxue.diplus.boot;

import com.diluxue.diplus.boot.module.support.helpdoc.controller.admin.AdminHelpDocController;
import com.diluxue.diplus.boot.module.support.helpdoc.controller.admin.HelpDocController;
import com.diluxue.diplus.boot.module.system.department.controller.admin.DepartmentController;
import com.diluxue.diplus.boot.module.system.user.controller.admin.UserController;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Comparator;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Controller RESTful 路由契约测试。
 *
 * @author lzl
 * @since 2026/08/30
 */
class RestfulControllerContractTest {

    /**
     * Spring MVC 映射注解的源代码匹配器，覆盖普通写法和 value 命名参数写法。
     */
    private static final Pattern MAPPING_PATTERN = Pattern.compile(
            "@(Get|Post|Put|Delete|Patch)Mapping(?:\\s*\\(\\s*(?:value\\s*=\\s*)?\\\"([^\\\"]*)\\\")?");

    /**
     * Controller 类级路径映射匹配器，用于校验客户端和资源基础路径已下沉到类级注解。
     */
    private static final Pattern CLASS_MAPPING_PATTERN = Pattern.compile(
            "@RequestMapping\\s*\\(\\s*(?:value\\s*=\\s*)?\\\"([^\\\"]+)\\\"\\s*\\)");

    /**
     * Java Controller 方法声明匹配器，用于提取映射注解对应的处理器名称。
     */
    private static final Pattern METHOD_PATTERN = Pattern.compile(
            "public\\s+[\\w<>, ?\\[\\].]+\\s+(\\w+)\\s*\\(");

    /**
     * 资源路径中禁止重复出现的历史动作片段。
     */
    private static final Set<String> LEGACY_ACTION_SEGMENTS = Set.of(
            "query", "querypage", "get", "getdetail", "add", "update", "delete", "create", "remove", "login", "download", "reset");

    /**
     * Controller 处理器允许使用的动作前缀，用于阻止无动作语义的方法名进入接口层。
     */
    private static final Set<String> HANDLER_ACTION_PREFIXES = Set.of(
            "add", "batch", "create", "delete", "download", "execute", "export", "generate", "import",
            "login", "logout", "mark", "preview", "query", "receive", "remove", "reset", "send", "test", "update", "upload");

    /**
     * 校验全部 Controller 路由遵循 RESTful 方法、路径和处理器签名约束。
     *
     * 执行流程：定位 admin/base 两个源码目录 -> 读取 Controller 源文件并解析映射 ->
     * 校验路径不含历史动作片段、GET 不使用请求体、HTTP 方法与路径组合不冲突、处理器签名可解析。
     * 任一约束失败时立即抛出断言异常，阻止旧路由重新进入构建产物。
     *
     * @throws IOException 读取 Controller 源文件失败时向上抛出
     */
    @Test
    void allControllerMappingsFollowRestfulContract() throws IOException {
        // 收集当前 Maven 工作目录下可用的 admin 与 base Controller 源码根目录。
        Set<Path> sourceRoots = resolveSourceRoots();
        assertFalse(sourceRoots.isEmpty(), "未找到服务端 Controller 源码目录");

        // 记录全局 HTTP 方法与路径组合，防止不同 Controller 注册相同端点。
        Set<String> routeKeys = new HashSet<>();
        // 记录已发现的映射数量，确保扫描确实覆盖了服务端 Controller。
        int mappingCount = 0;
        for (Path sourceRoot : sourceRoots) {
            // 遍历当前源码根目录下全部 Controller 文件并逐个执行契约校验。
            try (Stream<Path> files = Files.walk(sourceRoot)) {
                for (Path file : files.filter(path -> path.getFileName().toString().endsWith("Controller.java")).toList()) {
                    // 使用 UTF-8 读取源文件，避免中文注释影响解析结果。
                    String source = Files.readString(file, StandardCharsets.UTF_8);
                    // 支撑路由基类不直接暴露端点，但必须继续提供统一 /admin/support 类级映射。
                    if ("SupportBaseController.java".equals(file.getFileName().toString())) {
                        assertTrue(source.contains("@RequestMapping(SwaggerTagConst.Support.URL_PREFIX)"),
                                () -> "SupportBaseController 缺少 /admin/support 类级映射: " + file);
                        continue;
                    }
                    // 提取当前 Controller 的类级资源基础路径，用于组合和校验最终路由。
                    int classDeclaration = source.indexOf("public class ");
                    assertTrue(classDeclaration >= 0, () -> "无法定位 Controller 类声明: " + file);
                    Matcher classMappingMatcher = CLASS_MAPPING_PATTERN.matcher(source.substring(0, classDeclaration));
                    assertTrue(classMappingMatcher.find(), () -> "Controller 缺少类级 @RequestMapping: " + file);
                    String classPrefix = classMappingMatcher.group(1);
                    // 规范化 Controller 文件路径，用于按包结构验证对应客户端前缀。
                    String normalizedFilePath = file.toString().replace('\\', '/');
                    String clientPrefix;
                    if (normalizedFilePath.contains("/controller/user/")) {
                        clientPrefix = "/user/";
                    } else if (normalizedFilePath.contains("/controller/worker/")) {
                        clientPrefix = "/worker/";
                    } else {
                        clientPrefix = "/admin/";
                    }
                    // 支撑 Controller 的具体类级映射必须显式包含 /admin/support，避免 Spring 忽略父类同类型映射。
                    if (source.contains("extends SupportBaseController")) {
                        assertTrue(classPrefix.startsWith("/admin/support/"),
                                () -> "Support Controller 必须显式声明 /admin/support 前缀: " + file + " -> " + classPrefix);
                    // 管理端 Controller 只能使用 /admin 前缀，避免继续注册旧根路径。
                    } else if (normalizedFilePath.contains("/controller/admin/")) {
                        assertTrue(classPrefix.startsWith("/admin/"), () -> "Admin Controller 前缀错误: " + file + " -> " + classPrefix);
                    } else if (normalizedFilePath.contains("/controller/user/")) {
                        assertTrue(classPrefix.startsWith("/user/"));
                    } else if (normalizedFilePath.contains("/controller/worker/")) {
                        assertTrue(classPrefix.startsWith("/worker/"), () -> "Worker Controller 前缀错误: " + file + " -> " + classPrefix);
                    } else {
                        throw new AssertionError("无法按 Controller 包结构识别客户端: " + file);
                    }
                    // 按映射注解顺序解析该 Controller 的全部端点。
                    Matcher mappingMatcher = MAPPING_PATTERN.matcher(source);
                    while (mappingMatcher.find()) {
                        mappingCount++;
                        // 读取映射使用的 HTTP 方法和资源路径。
                        String httpMethod = mappingMatcher.group(1).toUpperCase(Locale.ROOT);
                        String path = mappingMatcher.group(2) == null ? "" : mappingMatcher.group(2);
                        // 在映射注解后的方法声明区域提取处理器名称。
                        String afterMapping = source.substring(mappingMatcher.end(), Math.min(source.length(), mappingMatcher.end() + 600));
                        Matcher methodMatcher = METHOD_PATTERN.matcher(afterMapping);
                        assertTrue(methodMatcher.find(), () -> "无法解析映射处理器: " + file);
                        // 截取映射注解到当前方法参数结束的位置，避免误把后续方法的请求体当作 GET 参数。
                        int parameterEnd = afterMapping.indexOf(')', methodMatcher.start());
                        String declaration = afterMapping.substring(0, parameterEnd < 0 ? afterMapping.length() : parameterEnd + 1);
                        // 当前映射对应的 Java 处理器方法名。
                        String handlerName = methodMatcher.group(1);
                        assertFalse(handlerName.isBlank(), () -> "Controller 处理器方法名为空: " + file);
                        // 接口方法必须以动作动词开头，避免业务名词直接充当处理器名称。
                        String actionPrefix = HANDLER_ACTION_PREFIXES.stream().filter(handlerName::startsWith)
                                .max(Comparator.comparingInt(String::length)).orElse("");
                        assertFalse(actionPrefix.isBlank(),
                                () -> "Controller 处理器方法名缺少动作动词: " + file + " -> " + handlerName);

                        // 取类级路径中的首个业务资源段，用于校验方法名没有重复携带所属资源名词。
                        String primaryResource = Stream.of(classPrefix.split("/"))
                                .filter(segment -> !segment.isBlank() && !segment.startsWith("{"))
                                .filter(segment -> !Set.of("admin", "user", "worker", "support").contains(segment.toLowerCase(Locale.ROOT)))
                                .findFirst()
                                .orElse("");
                        // 只检查动作之后的业务名词；login 等动作本身不构成资源名重复。
                        String handlerResource = handlerName.substring(actionPrefix.length());
                        assertFalse(!primaryResource.isBlank()
                                        && handlerResource.toLowerCase(Locale.ROOT).contains(primaryResource.toLowerCase(Locale.ROOT)),
                                () -> "Controller 处理器方法名重复业务资源: " + file + " -> " + handlerName);

                        // 资源路径不得包含 query/add/update/delete 等历史动作片段。
                        for (String segment : path.split("/")) {
                            String normalizedSegment = segment.replaceAll("\\{[^}]+}", "").toLowerCase(Locale.ROOT);
                            assertFalse(LEGACY_ACTION_SEGMENTS.contains(normalizedSegment),
                                    () -> "RESTful 路径包含历史动作片段: " + file + " -> " + path);
                        }
                        // GET 查询参数必须通过 query params/ModelAttribute 传递，不得绑定请求体。
                        if ("GET".equals(httpMethod)) {
                            assertFalse(declaration.contains("@RequestBody"),
                                    () -> "GET 端点不得使用 @RequestBody: " + file + " -> " + path);
                        }
                        // 客户端由包结构及组合后的完整路径确定；user 等相对资源段不改变所属域。
                        String fullPath = classPrefix + path;
                        assertTrue(fullPath.startsWith(clientPrefix),
                                () -> "完整映射所属客户端错误: " + file + " -> " + fullPath);
                        assertFalse(path.startsWith(clientPrefix),
                                () -> "方法级映射重复所属客户端前缀: " + file + " -> " + fullPath);
                        assertTrue(path.isBlank() || path.startsWith("/"),
                                () -> "方法级映射必须使用相对资源路径: " + file + " -> " + path);
                        assertFalse(fullPath.contains("//"),
                                () -> "完整映射含重复分隔符: " + file + " -> " + fullPath);
                        // 方法级路径不能重新声明完整的类级资源基础路径。
                        assertFalse(!path.isBlank() && (path.equals(classPrefix) || path.startsWith(classPrefix + "/")),
                                () -> "方法级映射重复类级资源路径: " + file + " -> " + path);
                        // 同一 HTTP 方法与路径组合只能注册一次，避免 Spring 映射冲突。
                        // 对支撑 Controller 补齐由真实父类提供的 /admin/support 前缀，用于检查最终注册路由是否冲突。
                        // 支撑 Controller 已在类级映射声明完整 /admin/support 前缀，不能再次拼接父类路径。
                        String routeKey = httpMethod + " " + fullPath;
                        assertTrue(routeKeys.add(routeKey), () -> "HTTP 方法与路径冲突: " + routeKey);
                    }
                }
            }
        }
        // 当前工程必须至少扫描到一个端点；空扫描意味着源码根目录解析错误。
        assertTrue(mappingCount > 0, "未扫描到任何 Controller 映射");
    }

    

    /**
     * 验证真实 HelpDoc 与 User Controller 经 Spring MVC 映射解析后暴露约定路径。
     *
     * 执行流程：创建仅包含真实 Controller 单例的应用上下文 -> 初始化 Spring MVC
     * RequestMappingHandlerMapping -> 读取最终映射并断言关联查询路径包含 /admin/support 前缀、
     * 用户选择项路径为 /admin/user/options -> 同时断言旧的无前缀路径未被注册。
     *
     * @throws Exception Spring MVC 解析请求映射失败时抛出
     */
    @Test
    void helpDocRouteIsRegisteredWithSupportPrefix() throws Exception {
        // 使用真实 Controller 类型构造最小上下文，避免启动数据库、Redis 等外部依赖。
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("helpDocController", new HelpDocController());
        context.getBeanFactory().registerSingleton("adminHelpDocController", new AdminHelpDocController());
        // 注册真实用户 Controller，验证 options 端点使用类级 admin 前缀与方法级相对路径组合。
        context.getBeanFactory().registerSingleton("userController", new UserController());
        context.refresh();

        // 让 Spring MVC 按生产 RequestMappingHandlerMapping 规则解析类级与方法级注解。
        RequestMappingHandlerMapping mapping = new RequestMappingHandlerMapping();
        mapping.setApplicationContext(context);
        mapping.afterPropertiesSet();

        // 收集最终注册的路径模式，供正向与反向断言使用。
        Set<String> patterns = new HashSet<>();
        mapping.getHandlerMethods().keySet().forEach(info -> patterns.addAll(info.getPatternValues()));

        assertTrue(patterns.contains("/admin/support/helpDoc/list/{relationId}"),
                "HelpDoc 关联查询必须注册为 /admin/support/helpDoc/list/{relationId}");
        assertFalse(patterns.contains("/helpDoc/list/{relationId}"),
                "HelpDoc 不得注册丢失 /admin/support 前缀的旧路径");
        // 阅读人子资源仍属于 ADMIN 支撑域，不能仅凭方法级 /user 片段判为 USER 端点。
        assertTrue(patterns.containsAll(Set.of("/admin/support/helpDoc/user/{id}",
                        "/admin/support/helpDoc/user/list", "/admin/support/helpDoc/user/record")),
                "HelpDoc 阅读人子资源必须保留完整 ADMIN 支撑映射");
        // 断言员工选择项注册为公开的 GET /admin/user/options 路径。
        assertTrue(patterns.contains("/admin/user/options"),
                "员工选择项必须注册为 /admin/user/options");

        // 以用户实际请求路径执行一次 Spring 匹配，确认请求不会落入静态资源处理器。
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin/support/helpDoc/list/0");
        var handlerChain = mapping.getHandler(request);
        assertNotNull(handlerChain, "HelpDoc 关联查询请求必须命中 Controller");
        // 实际命中的处理器方法，用于确认路径没有被静态资源处理器接管。
        HandlerMethod handlerMethod = assertInstanceOf(HandlerMethod.class, handlerChain.getHandler());
        assertEquals("queryList", handlerMethod.getMethod().getName(),
                "HelpDoc 关联查询必须由 queryList 处理");

        // 以用户实际选择项请求路径执行 Spring 匹配，确认该请求命中 UserController 而非静态资源。
        MockHttpServletRequest optionsRequest = new MockHttpServletRequest("GET", "/admin/user/options");
        // 获取员工选择项请求的实际处理器链，验证 Spring MVC 映射注册结果。
        var optionsHandlerChain = mapping.getHandler(optionsRequest);
        // 断言员工选择项请求能够命中 Controller 处理器。
        assertNotNull(optionsHandlerChain, "员工选择项请求必须命中 Controller");
        // 读取实际命中的处理器方法，供后续断言处理器名称。
        HandlerMethod optionsHandlerMethod = assertInstanceOf(HandlerMethod.class, optionsHandlerChain.getHandler());
        // 断言 GET /admin/user/options 固定由 queryOptions 处理。
        assertEquals("queryOptions", optionsHandlerMethod.getMethod().getName(),
                "员工选择项必须由 queryOptions 处理");
    }

    @Test
    void departmentControllerExposesExpectedSpringMvcRoutes() throws Exception {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("departmentController", new DepartmentController());
        context.refresh();

        RequestMappingHandlerMapping mapping = new RequestMappingHandlerMapping();
        mapping.setApplicationContext(context);
        mapping.afterPropertiesSet();

        assertRoute(mapping, "GET", "/admin/department/tree", "queryTree");
        assertRoute(mapping, "GET", "/admin/department/list", "queryList");
        assertRoute(mapping, "GET", "/admin/department/options", "queryOptions");
        assertRoute(mapping, "GET", "/admin/department/1", "queryDetail");
        assertRoute(mapping, "POST", "/admin/department", "create");
        assertRoute(mapping, "PUT", "/admin/department/1", "update");
        assertRoute(mapping, "DELETE", "/admin/department/1", "delete");
    }

    private void assertRoute(RequestMappingHandlerMapping mapping, String httpMethod, String uri, String expectedMethod) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(httpMethod, uri);
        var handlerChain = mapping.getHandler(request);
        assertNotNull(handlerChain, () -> "路由未注册: " + httpMethod + " " + uri);
        HandlerMethod handlerMethod = assertInstanceOf(HandlerMethod.class, handlerChain.getHandler());
        assertEquals(expectedMethod, handlerMethod.getMethod().getName(),
                () -> "处理器不匹配: " + httpMethod + " " + uri);
    }

    private Set<Path> resolveSourceRoots() {
        Path workingDirectory = Path.of("").toAbsolutePath().normalize();
        Set<Path> candidates = Set.of(
                workingDirectory.resolve("src/main/java"),
                workingDirectory.resolve("di-plus-boot/src/main/java"),
                workingDirectory.resolve("di-plus-base/src/main/java"),
                workingDirectory.resolve("../di-plus-base/src/main/java").normalize());
        Set<Path> existingRoots = new HashSet<>();
        for (Path candidate : candidates) {
            if (Files.isDirectory(candidate)) {
                existingRoots.add(candidate);
            }
        }
        assertNotNull(existingRoots);
        return existingRoots;
    }
}

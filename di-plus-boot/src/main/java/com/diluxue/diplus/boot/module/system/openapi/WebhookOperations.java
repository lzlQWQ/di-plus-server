package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.externalrecord.service.ExternalRecordModule;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 管理端、开放端、Webhook 配置共同使用正式业务路由。只生成固定动作通知，不读取业务字段。
 * MVC 完成开放目录初始化后第一次访问才建立索引，动态类型与过账等动作沿用网关展开的明细。
 */
@Component
@RequiredArgsConstructor
public final class WebhookOperations {
    /** 与页面资源隔离，同库同索引保存。 */
    private static final String PREFIX = "operation.";
    /** 独立事件名，不构造写入路由，也不复用来源系统自己的 PUT 订阅。 */
    private static final String LOCAL_EDIT = "externalRecord.localEdited.";
    /** 资料更正允许修改的主表列。 */
    private static final Set<String> HEAD = Set.of("docNo", "title", "referenceNo", "completedAt");
    /** 收款账户只允许更正已办回执编号与办结时间。 */
    private static final Set<String> RECEIPT = Set.of("docNo", "completedAt");
    /** 明细列需要整组查看权和单列查看权。 */
    private static final Set<String> LINES = Set.of("lineNo", "itemCode", "quantity", "unit", "referenceLineNo");
    /** 只接受声明写语义的请求，GET 预览、查询和导出均不产生动作。 */
    private static final Set<String> WRITES = Set.of("POST", "PUT", "PATCH", "DELETE");
    private final OpenRoutes routes;
    /** 索引仅缓存已注册路由本身，不缓存任何用户的权限。 */
    private volatile Map<String, OpenRoutes.Route> index;
    /** 只缓存模块与已注册详情读取路由的静态关系。 */
    private volatile Map<String, Local> localIndex;

    /** 本地更正只引用来源应用可回查的正式详情路由。 */
    public record Local(String key, ExternalRecordModule module, OpenRoutes.Route detail) {}

    /**
     * 步骤一 -> 生成固定事件资源 -> 步骤二 -> 附加独立后缀，与存量动作资源严格分离。
     * @param kind 已登记的模块名
     * @return 恰好 64 字符的独立资源码
     */
    public static String localResource(String kind) {
        return resource(LOCAL_EDIT + kind) + ".local";
    }

    /**
     * 步骤一 -> 在实际开放目录查找各模块详情 -> 步骤二 -> 建立本地事件索引。
     * @return 本地事件专用目录，缺失详情路由时不登记，绝不写回开放网关
     */
    public Map<String, Local> localCatalog() {
        // 仅第一次在 MVC 目录初始化后调用时展开业务模块。
        if (localIndex != null) return localIndex;
        synchronized (this) {
            if (localIndex == null) {
                // 不把本地更正当作开放写操作，也不遍历所有模块与所有路由的笛卡尔积。
                var routesByKey = new LinkedHashMap<String, OpenRoutes.Route>();
                routes.catalog().forEach(route -> routesByKey.put(route.key(), route));
                var built = new LinkedHashMap<String, Local>();
                for (var module : ExternalRecordModule.values()) {
                    // 任何未注册的详情都不能被本地通知绕过。
                    var route = routesByKey.get("GET /openapi/external-record/" + module.name() + "/{id}");
                    if (route == null) continue;
                    var entry = new Local(LOCAL_EDIT + module.name(), module, route);
                    if (built.putIfAbsent(localResource(module.name()), entry) != null) {
                        throw new IllegalStateException("本地更正订阅标识冲突");
                    }
                }
                localIndex = Collections.unmodifiableMap(built);
            }
            return localIndex;
        }
    }

    /**
     * 步骤一 -> 复用正式详情权限和新旧接口字段交集 -> 步骤二 -> 核实本次更正是否有可见差异。
     * @param local 本地事件对应的正式详情
     * @param grants 来源应用专用账号的有效授权
     * @param rows 应用在该详情路由的当前和兼容授权
     * @param changes 实际更正列，配置阶段为 null
     * @return 至少一个实际差异字段可回查时为真，配置阶段至少能读一个可更正字段
     */
    public static boolean canReceive(Local local, UserPermission grants, List<OpenFields.Endpoint> rows,
                                     Set<String> changes) {
        // 不修改当前会话，不以本地管理员的字段授权代替应用授权。
        if (grants == null || !local.detail().allowed(grants.getPermissionList())
                || grants.getFieldPermissions() == null || rows == null || rows.isEmpty()) return false;
        var restrictions = OpenFields.restrictions(rows).get(local.detail().key());
        if (restrictions == null) return false;
        // 详情接口即使沿用角色授权，也不得回退到本地会话权限。
        var limit = restrictions.get("externalRecord");
        var visible = new java.util.HashSet<String>();
        for (var field : grants.getFieldPermissions()) {
            if ("externalRecord".equals(field.getResourceCode()) && Boolean.TRUE.equals(field.getCanView())
                    && (limit == null || limit.view().contains(field.getFieldCode()))) {
                visible.add(field.getFieldCode());
            }
        }
        // 账户回执固定标题和不可用明细无法触发合法差异，不能用于建立无效绑定。
        if (local.module().accountReceipt()) visible.retainAll(RECEIPT);
        return visible.stream().anyMatch(key -> (changes == null || changes.contains(key))
                && (HEAD.contains(key) || LINES.contains(key) && visible.contains("lines")));
    }

    /**
     * 区分订阅类型，未知标识不得回退到页面授权。
     * @param resource 服务端生成的资源码
     * @return 是否属于独立动作订阅命名空间
     */
    public static boolean operation(String resource) {
        return resource != null && resource.startsWith(PREFIX);
    }

    /**
     * 判断写动作是否可订阅。排除文件暂存、预览与独立按钮发送等非业务写入。
     * @param route 正式开放目录的操作
     * @param handler 该操作注册的控制器
     * @return 标准响应写动作可订阅，其他返回 false
     */
    public static boolean subscribable(OpenRoutes.Route route, HandlerMethod handler) {
        // 收款账户启停已改走申请审批，兼容路由只返回停用提示。
        if (route.key().matches("[A-Z]+ /openapi/partner/(supplier|factory)/accounts/status")) return false;
        // HTTP 动词和实际控制器缺一不可，不能以标题或路径片段判断写入。
        if (!WRITES.contains(route.key().split(" ", 2)[0]) || route.permissions().isEmpty()
                || !ResponseDTO.class.isAssignableFrom(handler.getMethod().getReturnType())) return false;
        // 此类入口同样使用 POST，但没有可同步的业务写入，或自身就是发送动作。
        String name = handler.getMethod().getName();
        // 记账凭证上传属于正式的凭证状态变更，其余上传只暂存附件。
        if (name.startsWith("upload")) return name.equals("uploadVoucher");
        return !name.startsWith("preview") && !name.endsWith("Preview") && !name.startsWith("query")
                && !name.startsWith("export") && !name.equals("sendEvents")
                && !name.equals("sendWebhookEvents") && !name.equals("sendNotification");
    }

    /**
     * 生成固定长度的资源主键，使用完整动作键而非中文标题，避免重命名导致历史订阅失效。
     * @param key 正式路由键
     * @return 适配 64 字符列的资源码
     * @throws IllegalStateException 实例缺少标准摘要算法时禁止退回弱标识
     */
    public static String resource(String key) {
        try {
            // 取 24 字节编码，构建索引时另外检测冲突。
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
            return PREFIX + HexFormat.of().formatHex(digest, 0, 24);
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("无法生成业务动作标识", unavailable);
        }
    }

    /**
     * 构建并复用只读目录，沿用开放目录的确定顺序。
     * @return 资源码到唯一已登记操作的映射
     * @throws IllegalStateException 发现重复资源，禁止把通知发送给错误订阅
     */
    public Map<String, OpenRoutes.Route> catalog() {
        // 正常请求直接使用已发布的不可变索引，不重复计算整个平台的路由。
        if (index != null) return index;
        synchronized (this) {
            if (index == null) {
                // 先在局部索引校验唯一性，验证通过后再一次性发布。
                var built = new LinkedHashMap<String, OpenRoutes.Route>();
                for (var route : routes.catalog()) {
                    if (subscribable(route, routes.binding(route.key()).handler())
                            && built.putIfAbsent(resource(route.key()), route) != null) {
                        throw new IllegalStateException("业务动作标识冲突");
                    }
                }
                index = Collections.unmodifiableMap(built);
            }
            return index;
        }
    }

    /**
     * 当前请求的权限必须满足接口原有的 AND 或 OR 规则，管理员走原有全权判断。
     * @param route 已注册路由
     * @return 业务操作是否授权
     */
    public static boolean permitted(OpenRoutes.Route route) {
        // 代办时读取网关计算过的应用和人员权限交集。
        if (RequestUtil.getRequestUser() == null) return false;
        if (Boolean.TRUE.equals(RequestUtil.getRequestUser().getAdministratorFlag())) return true;
        var rights = RequestUtil.getUserPermission();
        return rights != null && route.allowed(rights.getPermissionList());
    }

    /**
     * 用 MVC 实际处理器、匹配模板及已绑定的路径参数复核路由。只在适配器上替换管理端前缀。
     * @param request 成功业务请求
     * @param handler MVC 选择的控制器
     * @return 已登记的订阅动作，未识别或来源不符时为空
     */
    public OpenRoutes.Route resolve(HttpServletRequest request, HandlerMethod handler) {
        // 外部应用和管理端登录身份不得互相替代。
        if (!WRITES.contains(request.getMethod())
                || !(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE) instanceof String path)) return null;
        boolean open = RequestUtil.getOpenAccount() != null;
        if (!path.startsWith(open ? "/openapi/" : "/admin/")) return null;
        // 严禁直接修改请求上的 MVC 路径，否则会改变原始审计和后续过滤器的上下文。
        var route = routes.resolve(open ? request : new HttpServletRequestWrapper(request) {
            @Override
            public Object getAttribute(String name) {
                return HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE.equals(name)
                        ? "/openapi/" + path.substring("/admin/".length()) : super.getAttribute(name);
            }
        }, handler);
        // 再比对注册目录。绕过 MVC 的内部直调不产生额外联动。
        return route != null && route.equals(catalog().get(resource(route.key()))) ? route : null;
    }
}

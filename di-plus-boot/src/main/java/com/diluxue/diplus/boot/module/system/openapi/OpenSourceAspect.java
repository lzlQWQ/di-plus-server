package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.basic.location.service.BasicLocationService;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.BasicWarehouseService;
import com.diluxue.diplus.boot.module.business.material.development.service.DevelopmentService;
import com.diluxue.diplus.boot.module.business.mps.service.MpsSampleService;
import com.diluxue.diplus.boot.module.business.pieces.constant.PieceKind;
import com.diluxue.diplus.boot.module.system.openapi.dao.OpenSourceDao;
import com.diluxue.diplus.boot.module.system.openapi.dao.OpenSourceDao.Binding;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.beans.BeanUtils;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.ReflectionUtils;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.WebUtils;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 开放应用单条新增、编辑的外部来源绑定。仅包装已鉴权且显式携带来源的请求。
 * 原业务在同一数据源上以 REQUIRED 加入事务，异步作业、独立提交的审批动作不接入。
 *
 * @author Codex
 * @since 2026/12/30
 */
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 50)
public class OpenSourceAspect {
    static final int MAX_BYTES = 4 * 1024 * 1024;
    private static final String ATTRIBUTE = OpenSourceAspect.class.getName();
    private static final String SUPPLIER = "/openapi/partner/supplier/external";
    private static final String DEVELOPMENT = "/openapi/material/development";
    private static final String TEMPORARY = DEVELOPMENT + "/temporaries";
    private static final String PIECES = "/openapi/pieces/stock";
    // 多个独立新增入口共用同一个编辑入口时，回查仍须走原始新增路径。
    private static final Map<String, List<String>> CREATION_PATHS = Map.of(
            PIECES, Arrays.stream(PieceKind.values()).map(k -> PIECES + "/" + k.name()).toList(),
            "/openapi/stock/incoming", List.of("/openapi/stock/incoming", "/openapi/stock/incoming/direct-receipts"),
            "/openapi/order/production-order", List.of("/openapi/order/production-order", "/openapi/order/production-order/mps"),
            "/openapi/accounting/voucher", List.of("/openapi/accounting/voucher", "/openapi/accounting/voucher/external"));
    private static final String ID = "X-Source-Id";
    private static final String VERSION = "X-Source-Version";
    private static final String LOOKUP = "X-Source-Lookup";
    private final OpenSourceDao dao;
    private final SnowflakeIdGenerator ids;
    private final PlatformTransactionManager manager;
    // 外层事务必须沿用实际保存方法的隔离级别，避免锁前读取的旧版本在等锁后继续生效。
    private static final Set<String> READ_COMMITTED = Set.of(
            "BasicAgreementController", "BasicCapacityController", "BasicContractPartyController", "BasicContractTitleController",
            "CooperationController", "CostShareController", "CuttingController", "DevelopmentController", "DispatchController", "FinanceController",
            "TradeFeeController", "FinishedInspectionController", "MpsController", "MpsSampleController", "NoticeController", "AccessoryPurchaseController",
            "AccessoryRequisitionController", "FabricPurchaseController", "FabricRequisitionController", "ProductionOrderController",
            "CustomOrderController", "PerformanceAccountController", "PerformanceRuleController", "PieceController",
            "ProductBarcodeController", "ProductPriceController", "ProductCustomerPriceController", "ProductItemController",
            "ProductLabelController", "BidProjectController", "DesignTaskController", "QualityCriterionController",
            "PhysicalController", "WorkshopController", "SalesController", "SampleController", "StockController",
            "IncomingController", "PackingController", "TransportController", "SupplyController", "OrderTaskController",
            "WorkpayController", "VoucherController");
    private static final Set<String> REPEATABLE_READ = Set.of(
            "BasicCurrencyController", "PartnerSupplierController", "PartnerFactoryController");
    private final BasicWarehouseService warehouse;
    private final BasicLocationService location;
    private final DevelopmentService development;
    private final MpsSampleService samples;

    /** 独立配置事务模板，不改动普通请求或其他业务共用的事务设置。 */
    public OpenSourceAspect(OpenSourceDao dao, SnowflakeIdGenerator ids, PlatformTransactionManager manager,
                            @Lazy BasicWarehouseService warehouse, @Lazy BasicLocationService location,
                            @Lazy DevelopmentService development, @Lazy MpsSampleService samples) {
        this.dao = dao;
        this.ids = ids;
        this.warehouse = warehouse;
        this.location = location;
        this.development = development;
        this.samples = samples;
        this.manager = manager;
    }

    /** 应用及执行人均取自网关认证结果。版本零专用于回查，不允许作为写入版本。 */
    public record Source(long appId, long accountId, long actorId, String resourceKey, String externalId, long version) {}

    private record Entry(Method method, Source source) {}

    static boolean requested(HttpServletRequest request) {
        return request.getHeader(ID) != null || request.getHeader(VERSION) != null || request.getHeader(LOOKUP) != null;
    }

    /** 外部已准入供方必须从首次写入起持有可核验的来源。 */
    public static boolean required(String routeKey) {
        return ("POST " + SUPPLIER).equals(routeKey) || ("PUT " + SUPPLIER).equals(routeKey);
    }

    /**
     * 执行流程：按登记的实际方法、标准路径、单条入参和标量回执判断，目录与运行时使用同一规则。
     * @param handler 已登记的业务入口
     * @param routeKey 请求方法及展开业务类型后的规范路径
     * @return 是否能绑定单条记录并安全重放回执
     */
    public static boolean supports(HandlerMethod handler, String routeKey) {
        Method method = handler.getMethod();
        boolean create = routeKey.startsWith("POST ");
        if (!(create || routeKey.startsWith("PUT ")) || !routeKey.matches("(POST|PUT) /openapi/[A-Za-z0-9._/-]+")
                || routeKey.contains(" /openapi/external-record/") || Modifier.isFinal(method.getModifiers())
                || !method.getDeclaringClass().getPackageName().startsWith("com.diluxue.diplus.boot.module.business.")
                || !method.getDeclaringClass().getSimpleName().endsWith("Controller")
                || !method.isAnnotationPresent(create ? PostMapping.class : PutMapping.class)) return false;
        if (routeKey.equals("PUT /openapi/srm/profile") || routeKey.equals("PUT /openapi/srm/relation")) return false;
        boolean entity = switch (method.getDeclaringClass().getSimpleName()) {
            // 临时料和开发单分别绑定来源。审批、批量建档及工作簿不具备单一新增记录回执。
            case "DevelopmentController" -> switch (routeKey) {
                case "POST " + DEVELOPMENT -> "create".equals(method.getName());
                case "PUT " + DEVELOPMENT -> "update".equals(method.getName());
                case "POST " + TEMPORARY -> "createTemporary".equals(method.getName());
                case "PUT " + TEMPORARY -> "updateTemporary".equals(method.getName());
                default -> false;
            };
            case "VoucherController" -> (create ? Set.of("addBook", "addTemplate", "addVoucher", "createExternalVoucher")
                    : Set.of("updateBook", "updateTemplate", "updateVoucher")).contains(method.getName());
            case "FinanceController" -> (create ? Set.of("createRecord", "createMatch")
                    : Set.of("updateRecord", "updateMatch")).contains(method.getName());
            case "PieceController" -> create ? CREATION_PATHS.get(PIECES).contains(routeKey.substring(5)) && method.getName().startsWith("create")
                    : routeKey.equals("PUT " + PIECES) && "update".equals(method.getName());
            case "IncomingController" -> create ? Set.of("create", "createDirectReceipt").contains(method.getName())
                    : "update".equals(method.getName());
            case "ProductionOrderController" -> create ? Set.of("create", "createWithMps").contains(method.getName())
                    : "update".equals(method.getName());
            default -> (create ? Set.of("create", "createRecord") : Set.of("update", "updateRecord")).contains(method.getName());
        };
        if (!required(routeKey) && !entity) return false;
        if (!(method.getGenericReturnType() instanceof ParameterizedType type)
                || type.getRawType() != ResponseDTO.class) return false;
        var result = type.getActualTypeArguments()[0];
        if (result != String.class && result != Long.class && (create || result != Void.class)) return false;
        int bodies = 0;
        for (var parameter : method.getParameters()) {
            if (parameter.isAnnotationPresent(PathVariable.class)) continue;
            if (!parameter.isAnnotationPresent(RequestBody.class) || ++bodies > 1) return false;
            if (!create) {
                var getter = idGetter(parameter.getType());
                if (getter == null || !Set.of(Long.class, long.class, String.class).contains(getter.getReturnType())) return false;
            }
        }
        return bodies == 1;
    }

    /** 对重复头、非标准路径、空值、溢出或多余的查询参数一律拒绝，避免同一来源出现不同解释。 */
    static Source parse(HttpServletRequest request, String route, long appId, long account, long actor) {
        String path = route.substring(route.indexOf(' ') + 1);
        String external = single(request, ID);
        if (path.length() > 256 || !request.getRequestURI().equals(request.getContextPath() + path)
                || !route.equals(request.getMethod() + " " + path) || request.getQueryString() != null
                || !external.matches("[A-Za-z0-9._:-]{1,128}") || (required(route) && external.length() > 100)) return null;
        if (request.getHeader(LOOKUP) != null) {
            if (!"true".equals(single(request, LOOKUP)) || request.getHeader(VERSION) != null
                    || !"POST".equals(request.getMethod()) || request.getContentLengthLong() > 0
                    || request.getHeader("Transfer-Encoding") != null) return null;
            return new Source(appId, account, actor, path, external, 0);
        }
        Long version = decimal(single(request, VERSION));
        String mime = request.getContentType();
        if (version == null || mime == null || !mime.matches("(?i)application/json(\\s*;\\s*charset=\\s*\"?utf-8\"?)?")) return null;
        return new Source(appId, account, actor, path, external, version);
    }

    private static String single(HttpServletRequest request, String name) {
        var values = Collections.list(request.getHeaders(name));
        return values.size() == 1 ? values.getFirst() : "";
    }

    private static Long decimal(Object value) {
        if (value instanceof Long number) return number > 0 ? number : null;
        if (!(value instanceof String text) || !text.matches("[1-9][0-9]{0,18}")) return null;
        try {
            return Long.valueOf(text);
        } catch (NumberFormatException overflow) {
            return null;
        }
    }

    /** 仅由网关在认证和原接口授权通过后绑定，避免从业务入参推断调用人。 */
    static void bind(HttpServletRequest request, HandlerMethod handler, Source source) {
        request.setAttribute(ATTRIBUTE, new Entry(handler.getMethod(), source));
    }

    /** 返回本次实际认证的来源，业务入口不得在普通后台或未登记的请求中降级使用。 */
    public static Source current() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                && attributes.getRequest().getAttribute(ATTRIBUTE) instanceof Entry entry) {
            Source source = entry.source();
            if (Objects.equals(RequestUtil.getOpenAccount(), source.accountId())
                    && Objects.equals(RequestUtil.getRequestUserId(), source.actorId())) return source;
        }
        throw new BusinessException("请使用已授权的开放应用并提供有效的外部来源");
    }

    /** 按当前身份回查最近已提交的绑定，不查询或返回业务字段。 */
    Binding lookup(Source source) {
        var binding = dao.find(source, false);
        if (binding == null || !visible(source, binding.localId())) return null;
        RequestUtil.verifyCurrentSession();
        return binding;
    }

    /** 重放和回查按最新仓储、开发单、临时资料和制单样衣的原始来源范围重新判断。 */
    private boolean visible(Source source, Long id) {
        if (id == null) return false;
        return switch (source.resourceKey()) {
            case "/openapi/basic/warehouse" -> id.equals(warehouse.visibleId(id));
            case "/openapi/basic/location" -> id.equals(location.visibleId(id));
            case DEVELOPMENT, TEMPORARY -> development.visibleSource(id, TEMPORARY.equals(source.resourceKey()));
            case "/openapi/mps/sample" -> samples.visibleSource(id);
            default -> true;
        };
    }

    /**
     * 执行流程：读取网关认证上下文，计算原始正文摘要，在重复提交拦截和业务服务外层启动事务。
     * @param point 通过 MVC 参数绑定和字段校验的控制器调用
     * @return 原业务回执或本来源最近一次成功的回执
     * @throws Throwable 未接入来源的原调用异常
     */
    @Around("execution(public * com.diluxue.diplus.boot.module.business..*Controller.*(..)) && "
            + "(@annotation(org.springframework.web.bind.annotation.PostMapping) || "
            + "@annotation(org.springframework.web.bind.annotation.PutMapping))")
    public Object write(ProceedingJoinPoint point) throws Throwable {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)
                || !(attributes.getRequest().getAttribute(ATTRIBUTE) instanceof Entry entry)
                || !entry.method().equals(((MethodSignature) point.getSignature()).getMethod())) return point.proceed();
        Source source = current();
        var response = Objects.requireNonNull(attributes.getResponse());
        var cache = WebUtils.getNativeRequest(attributes.getRequest(), ContentCachingRequestWrapper.class);
        byte[] body = cache == null ? null : cache.getContentAsByteArray();
        if (body == null || body.length == 0) return error(response, 400, "SOURCE_INVALID");
        if (body.length > MAX_BYTES) return error(response, 413, "SOURCE_TOO_LARGE");
        // 不可将只读到 JSON 首部分的请求当成完全相同的重试。
        long length = cache.getContentLengthLong();
        if (length >= 0 ? length != body.length : cache.getInputStream().read() != -1) {
            return error(response, 400, "SOURCE_INVALID");
        }
        boolean create = "POST".equals(attributes.getRequest().getMethod());
        byte[] hash = digest((create ? "POST " : "PUT ") + source.resourceKey(), body);
        var transaction = new TransactionTemplate(manager);
        String controller = entry.method().getDeclaringClass().getSimpleName();
        if (REPEATABLE_READ.contains(controller)) {
            transaction.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        } else if (READ_COMMITTED.contains(controller) || (!create && "PalletController".equals(controller))) {
            transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        }
        return transaction.execute(status -> execute(point, entry, create, hash, status, response));
    }

    /** 在来源行排他锁内复核版本、真实目标和返回主键，原业务返回失败码时也必须回滚。 */
    private Object execute(ProceedingJoinPoint point, Entry entry, boolean create, byte[] hash,
                           TransactionStatus status, HttpServletResponse response) {
        Source source = entry.source();
        Object id = target(point, entry.method());
        Long target = decimal(id);
        // 首次定价按原业务必须指定未定价的规格，原服务校验归属和版本，回执只能绑定该规格。
        boolean firstPrice = create && "/openapi/product/price".equals(source.resourceKey());
        if (create && !firstPrice ? id != null : target == null) return conflict(status, response);
        // 仅从当前身份和该主键的既有绑定解析实际资源，不采纳调用方声明的来源路径。
        var paths = CREATION_PATHS.get(source.resourceKey());
        if (!create && paths != null) {
            String resource = dao.findResource(source, target, paths);
            if (resource == null) return conflict(status, response);
            source = new Source(source.appId(), source.accountId(), source.actorId(), resource, source.externalId(), source.version());
        }
        if (create) dao.reserve(ids.nextLongId(), source, hash, DateUtil.now());
        Binding binding = dao.find(source, true);
        RequestUtil.verifyCurrentSession();
        if (binding == null || source.version() < binding.sourceVersion()) return conflict(status, response);
        if ((!create || firstPrice && binding.localId() != null) && !target.equals(binding.localId())) {
            return conflict(status, response);
        }
        if (source.version() == binding.sourceVersion()) {
            // 部分单据更新无变化时回执为空。摘要域区分空回执，避免重放时伪造变更。
            boolean empty = !create && MessageDigest.isEqual(digest("EMPTY", hash), binding.sourceHash());
            if ((!empty && !MessageDigest.isEqual(hash, binding.sourceHash())) || !visible(source, binding.localId())) {
                return conflict(status, response);
            }
            response.setHeader("X-Source-Replayed", "true");
            var result = ((ParameterizedType) entry.method().getGenericReturnType()).getActualTypeArguments()[0];
            if (empty || result == Void.class) return ResponseDTO.ok();
            return result == String.class ? ResponseDTO.ok(binding.localId().toString()) : ResponseDTO.ok(binding.localId());
        }
        if (create && binding.localId() != null) return conflict(status, response);
        Object output;
        try {
            output = point.proceed();
        } catch (RuntimeException | Error failure) {
            throw failure;
        } catch (Throwable failure) {
            throw new IllegalStateException("来源业务执行失败", failure);
        }
        if (!(output instanceof ResponseDTO<?> result)) return conflict(status, response);
        if (!Boolean.TRUE.equals(result.getOk()) || !Objects.equals(ResponseDTO.OK_CODE, result.getCode())
                || response.getStatus() >= 400) {
            status.setRollbackOnly();
            return output;
        }
        Long localId = create ? decimal(result.getData()) : target;
        if (localId == null || firstPrice && !localId.equals(target)
                || (!create && result.getData() != null && !localId.equals(decimal(result.getData())))) {
            return conflict(status, response);
        }
        RequestUtil.verifyCurrentSession();
        try {
            byte[] receipt = result.getData() == null ? digest("EMPTY", hash) : hash;
            if (dao.complete(source, localId, receipt, DateUtil.now()) != 1) return conflict(status, response);
        } catch (DuplicateKeyException duplicate) {
            return conflict(status, response);
        }
        return output;
    }

    /** 使用业务实际接收的 DTO 读取主键，兼容 JavaBean 和 record。 */
    private Object target(ProceedingJoinPoint point, Method method) {
        var parameters = method.getParameters();
        for (int i = 0; i < parameters.length; i++) {
            if (!parameters[i].isAnnotationPresent(RequestBody.class)) continue;
            var getter = idGetter(parameters[i].getType());
            return getter == null ? null : ReflectionUtils.invokeMethod(getter, point.getArgs()[i]);
        }
        return null;
    }

    private static Method idGetter(Class<?> type) {
        if (type.isRecord()) {
            for (var component : type.getRecordComponents()) {
                if ("id".equals(component.getName())) return component.getAccessor();
            }
            return null;
        }
        var property = BeanUtils.getPropertyDescriptor(type, "id");
        return property == null ? null : property.getReadMethod();
    }

    private byte[] digest(String domain, byte[] body) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            digest.update((domain + "\n").getBytes(StandardCharsets.UTF_8));
            return digest.digest(body);
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException(failure);
        }
    }

    private ResponseDTO<Void> conflict(TransactionStatus status, HttpServletResponse response) {
        status.setRollbackOnly();
        return error(response, 409, "SOURCE_CONFLICT");
    }

    private ResponseDTO<Void> error(HttpServletResponse response, int status, String code) {
        response.setStatus(status);
        return new ResponseDTO<>(status, null, false, code);
    }
}

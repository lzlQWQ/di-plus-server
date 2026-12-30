package com.diluxue.diplus.boot.module.system.openapi;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.excelimport.enumeration.ExcelImportStatusEnum;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.boot.module.system.openapi.OpenFields.Endpoint;
import com.diluxue.diplus.boot.module.system.openapi.dao.OpenEndpointDao;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.util.ContentCachingRequestWrapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.*;

/** 请求经过真实 MVC 映射与原业务服务。失败尽早终止，不将密钥、参数或响应正文写入开放日志。 */
@Component
@Slf4j
@EnableScheduling
@Order(Ordered.HIGHEST_PRECEDENCE + 25)
@RequiredArgsConstructor
public class OpenGateway extends OncePerRequestFilter {
    private final JdbcTemplate db;
    private final TransactionTemplate tx;
    private final OpenRoutes routes;
    private final OpenIdentity identity;
    /** 按接口一次查询授权及字段白名单。 */
    private final OpenEndpointDao endpoints;
    /** 跨系统写入来源校验。 */
    private final OpenSourceAspect sources;
    // 仅显式绑定的同步应用可用，默认关闭。
    @org.springframework.beans.factory.annotation.Value("${archive-sync.app-id:}")
    private String archiveSyncAppId;
    private static final String CALL = OpenGateway.class.getName();
    private static final SecureRandom RANDOM = new SecureRandom();

    public static boolean api(HttpServletRequest r) {
        return r.getRequestURI().startsWith(r.getContextPath() + "/openapi/") || r.getHeader("X-App-Id") != null
                || r.getHeader("X-App-Key") != null || r.getHeader("X-Act-As") != null || OpenSourceAspect.requested(r);
    }

    static String secret() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static byte[] hash(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static class Call {
        long id = IdWorker.getId();
        long started = System.nanoTime();
        String result;
        boolean accepted;
    }

    private record App(long id,long account,byte[] hash,boolean active,int version,int rpm,String level) {}

    @Override
    protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain)
            throws ServletException,IOException {
        if (!api(req) || "OPTIONS".equals(req.getMethod())) {
            chain.doFilter(req,res);
            return;
        }
        Call call = new Call();
        req.setAttribute(CALL,call);
        String rid = req.getHeader("X-Request-Id");
        if (!validId(rid)) rid = null;
        db.update("INSERT INTO open_call(id,app_id,request_id,route,result_code,create_time) VALUES(?,0,?,?,'PENDING',?)",
                call.id,rid,req.getMethod(),DateUtil.now());
        try {
            // 仅对附来源头的请求限量留存原始字节供摘要校验，不记录到日志或数据库。
            chain.doFilter(OpenSourceAspect.requested(req)
                    ? new ContentCachingRequestWrapper(req, OpenSourceAspect.MAX_BYTES + 1) : req, res);
        } catch (Exception e) {
            call.result = "ERROR";
            throw e;
        } finally {
            var state = (AuditRequestState) req.getAttribute(AuditRequestState.ATTRIBUTE);
            String code = call.result;
            if (code == null && req.getAttribute(ExcelImportStatusEnum.class.getName()) == ExcelImportStatusEnum.VALIDATION_FAILED) {
                code = ExcelImportStatusEnum.VALIDATION_FAILED.name();
            }
            if (code == null && state != null) code = state.getResponseCode();
            if (code == null) code = call.accepted && res.getStatus() < 400 && res.isCommitted() ? "STREAM" : "UNKNOWN";
            boolean ok = call.accepted && res.getStatus() < 400 && ("0".equals(code) || "STREAM".equals(code));
            try {
                db.update("UPDATE open_call SET success=?,result_code=?,http_status=?,duration_ms=? WHERE id=?",
                        ok,code,res.getStatus(),(System.nanoTime()-call.started)/1000000,call.id);
            } catch (RuntimeException failure) {
                log.error("开放平台调用结果待核对，流水 {}",call.id);
            }
        }
    }

    static boolean validId(String rid) {
        return rid != null && rid.matches("[A-Za-z0-9._-]{1,64}");
    }

    private static String single(HttpServletRequest r,String header) {
        var values = Collections.list(r.getHeaders(header));
        return values.size() == 1 ? values.getFirst() : "";
    }

    /** 静态资源处理器兜底时同样以网关错误结束，避免透出框架错误。 */
    public boolean notFound(HttpServletRequest request,HttpServletResponse response) throws IOException {
        Call call = (Call) request.getAttribute(CALL);
        if (call == null) { response.setStatus(404); return false; }
        return reject(call,response,404,"ENDPOINT_NOT_FOUND");
    }

    private boolean reject(Call call,HttpServletResponse res,int status,String code) throws IOException {
        call.result = code;
        res.setStatus(status);
        res.setContentType("application/json;charset=UTF-8");
        res.getWriter().write("{\"ok\":false,\"code\":"+status+",\"msg\":\""+code+"\"}");
        return false;
    }

    public boolean authorize(HttpServletRequest req,HttpServletResponse res,HandlerMethod method) throws IOException {
        Call call = (Call) req.getAttribute(CALL);
        if (call == null) { res.sendError(403); return false; }
        if (!req.getRequestURI().startsWith(req.getContextPath() + "/openapi/"))
            return reject(call,res,403,"USE_OPENAPI_PATH");
        String id = single(req,"X-App-Id");
        String key = single(req,"X-App-Key");
        String rid = single(req,"X-Request-Id");
        var route = routes.resolve(req,method);
        if (route != null) db.update("UPDATE open_call SET route=? WHERE id=?",route.key(),call.id);
        if (!(req.isSecure() || Set.of("127.0.0.1","::1","0:0:0:0:0:0:0:1").contains(req.getRemoteAddr())))
            return reject(call,res,403,"HTTPS_REQUIRED");
        var list = db.query("SELECT id,account_id,key_hash,enabled,version,rpm,access_level FROM open_app WHERE app_id=?",
                (rs,i) -> new App(rs.getLong(1),rs.getLong(2),rs.getBytes(3),rs.getBoolean(4),
                        rs.getInt(5),rs.getInt(6),rs.getString(7)),id);
        App app = list.isEmpty() ? null : list.getFirst();
        if (app != null) db.update("UPDATE open_call SET app_id=? WHERE id=?",app.id,call.id);
        if (app == null || !app.active || app.hash == null || key.length()!=43 || !MessageDigest.isEqual(app.hash,hash(key)))
            return reject(call,res,401,"INVALID_APP");
        if (!validId(rid)) return reject(call,res,400,"REQUEST_ID_REQUIRED");
        if (req.getHeader("Authorization") != null) return reject(call,res,400,"MIXED_IDENTITY");
        if (!quota(app)) {
            res.setHeader("Retry-After","60");
            return reject(call,res,429,"RATE_LIMIT");
        }
        try {
            db.update("INSERT INTO open_request(app_id,request_id) VALUES(?,?)",app.id,rid);
        } catch (DuplicateKeyException duplicate) {
            return reject(call,res,409,"DUPLICATE_REQUEST");
        }
        var grants = grants(app, route);
        if (grants.isEmpty())
            return reject(call,res,403,"ENDPOINT_DENIED");
        // 档案同步不能借用代办人的权限，查回执也须校验应用绑定。
        if (route.isArchiveSync() && (id.isBlank() || !id.equals(archiveSyncAppId) || req.getHeader("X-Act-As") != null)) {
            return reject(call, res, 403, "ENDPOINT_DENIED");
        }
        long actor = app.account;
        if (req.getHeader("X-Act-As") != null) {
            String requested = single(req,"X-Act-As");
            if (!requested.matches("[1-9][0-9]{0,18}")) return reject(call,res,400,"INVALID_ACTOR");
            try {
                long user = Long.parseLong(requested);
                // 所有模块显式指定代办人时都必须命中名单，不得静默换成应用账号执行。
                if (user == app.account || !Integer.valueOf(1).equals(db.queryForObject(
                        "SELECT count(*) FROM open_delegate WHERE app_id=? AND user_id=?",
                        Integer.class,app.id,user))) return reject(call, res, 403, "DELEGATE_DENIED");
                actor = user;
            } catch (NumberFormatException invalid) {
                return reject(call,res,400,"INVALID_ACTOR");
            }
        }
        db.update("UPDATE open_call SET actor_id=?,delegated=? WHERE id=?",actor,actor!=app.account,call.id);
        try {
            // 来源写入在等锁后须按当前版本校验。共享锁与应用授权变更互斥，同一应用仍可并发写不同来源。
            String currentApp = OpenSourceAspect.requested(req)
                    ? "SELECT EXISTS(SELECT 1 FROM open_app WHERE id=? AND enabled=1 AND version=? FOR SHARE)"
                    : "SELECT count(*) FROM open_app WHERE id=? AND enabled=1 AND version=?";
            var user = identity.bind(app.account,actor,route,() -> {
                if (db.queryForObject(currentApp,
                        Integer.class,app.id,app.version)!=1) throw new BusinessException("应用授权已变化");
            });
            // 账号与代办权限已经求交，入口字段只能在此基础上进一步收窄。
            OpenIdentity.restrict(route.key(), grants);
            // 审核自动生成、审核或过账下游单据时，每个目标动作均需单独授权。
            RequestUtil.setOpenRouteVerifier(target -> {
                var operation = routes.binding(target).route();
                var rights = RequestUtil.getUserPermission();
                if (!Objects.equals(RequestUtil.getOpenAccount(), app.account) || rights == null
                        || !operation.allowed(rights.getPermissionList())) {
                    throw new BusinessException(UserErrorCode.NO_PERMISSION);
                }
                OpenIdentity.restrict(operation.key(), grants(app, operation));
            });
            var state = (AuditRequestState) req.getAttribute(AuditRequestState.ATTRIBUTE);
            if (state != null) {
                state.setRequestUser(user);
                AuditContextHolder.set(state.freezeContext());
            }
        } catch (BusinessException denied) {
            return reject(call,res,403,"IDENTITY_DENIED");
        }
        call.accepted = true;
        res.setHeader("X-Execution-Mode",actor == app.account ? "application" : "delegated");
        if (OpenSourceAspect.requested(req) || OpenSourceAspect.required(route.key())) {
            return source(req, res, method, route.key(), call, app, actor);
        }
        return true;
    }

    /**
     * 执行流程：完成原接口鉴权后校验来源头，回查仅输出该执行人写入的主键和版本。
     * 写入请求继续经过原有的参数、字段权限和业务校验。
     */
    private boolean source(HttpServletRequest req, HttpServletResponse res, HandlerMethod method, String route,
                           Call call, App app, long actor) throws IOException {
        if (!OpenSourceAspect.supports(method, route)) return reject(call, res, 400, "SOURCE_UNSUPPORTED");
        var source = OpenSourceAspect.parse(req, route, app.id, app.account, actor);
        if (source == null) return reject(call, res, 400, "SOURCE_INVALID");
        if (source.version() == 0) {
            var binding = sources.lookup(source);
            if (binding == null || binding.localId() == null) return reject(call, res, 404, "SOURCE_NOT_FOUND");
            call.result = "0";
            res.setContentType("application/json;charset=UTF-8");
            res.getWriter().write("{\"ok\":true,\"code\":0,\"data\":{\"id\":\"" + binding.localId()
                    + "\",\"version\":\"" + binding.sourceVersion() + "\"}}");
            return false;
        }
        if (req.getContentLengthLong() > OpenSourceAspect.MAX_BYTES) return reject(call, res, 413, "SOURCE_TOO_LARGE");
        OpenSourceAspect.bind(req, method, source);
        return true;
    }

    /**
     * 执行流程：按实际操作判读写级别，再核对当前键或历史兼容键。
     * @param app 当前请求已认证的应用
     * @param route 已登记的入口或下游动作
     * @return 应用该操作的授权及字段规则，空集合表示拒绝
     */
    private List<Endpoint> grants(App app, OpenRoutes.Route route) {
        if (route == null || (!route.key().startsWith("GET ") && !"WRITE".equals(app.level))) return List.of();
        return endpoints.findRoute(app.id, route.key(), route.key().replace(" /openapi/", " /admin/"));
    }

    /** 数据库分钟桶跨实例串行扣减，时间取数据库时钟。 */
    private boolean quota(App app) {
        return Boolean.TRUE.equals(tx.execute(status -> {
            db.update("INSERT INTO open_quota(app_id,bucket,used) VALUES(?,0,0) ON DUPLICATE KEY UPDATE app_id=app_id",app.id);
            return db.update("UPDATE open_quota SET used=IF(bucket=UNIX_TIMESTAMP() DIV 60,used+1,1),bucket=UNIX_TIMESTAMP() DIV 60 "
                    + "WHERE app_id=? AND (bucket<>UNIX_TIMESTAMP() DIV 60 OR used<?)",app.id,app.rpm)==1;
        }));
    }

    @Scheduled(fixedDelay = 3600000,initialDelay = 60000)
    public void prune() {
        db.update("DELETE FROM open_call WHERE id IN (SELECT id FROM (SELECT c.id FROM open_call c LEFT JOIN open_app a ON a.id=c.app_id "
                + "WHERE c.create_time < TIMESTAMPADD(DAY,-IF(c.success=1,COALESCE(a.success_days,7),COALESCE(a.failure_days,30)),?) "
                + "ORDER BY c.create_time LIMIT 10000) expired)",DateUtil.now());
    }
}

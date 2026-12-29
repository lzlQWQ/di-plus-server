package com.diluxue.diplus.boot.module.system.openapi;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.boot.module.system.openapi.OpenFields.Endpoint;
import com.diluxue.diplus.boot.module.system.openapi.OpenFields.FieldRules;
import com.diluxue.diplus.boot.module.system.openapi.OpenFields.OpenCall;
import com.diluxue.diplus.boot.module.system.openapi.OpenFields.Scope;
import com.diluxue.diplus.boot.module.system.openapi.dao.OpenCallDao;
import com.diluxue.diplus.boot.module.system.openapi.dao.OpenEndpointDao;
import com.diluxue.diplus.boot.module.system.openapi.domain.dto.query.OpenCallQueryDTO;
import lombok.extern.slf4j.Slf4j;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/** 应用、逐接口授权和密钥生命周期。应用创建时建立无任何角色的专属身份。 */
@Service
@Slf4j
@RequiredArgsConstructor
public class OpenAppService {
    /** 调用记录在高并发下增长较快，保持原有单次读取上限。 */
    private static final int CALL_PAGE_LIMIT = 100;
    private final OpenCallDao callDao;
    /** 接口授权和字段白名单共享同一复合键。 */
    private final OpenEndpointDao endpoints;
    private final ResolvedDataScope.EmployeeNames employeeNames;
    private final JdbcTemplate db;
    private final FieldAccess fields;
    private final UserService users;
    private final OpenRoutes routes;
    public record Config(Integer version,String name,Integer rpm,Integer successDays,Integer failureDays) {}
    public record Version(int version) {}
    /** 未提交 routeFields 时保留原授权中仍启用接口的限制，显式空数组表示移除全部限制。 */
    public record Grant(int version, String level, List<String> routes, List<Long> delegates,
                        List<RouteField> routeFields) {}
    /** 单个接口、单个资源的字段上限，修改是查看的子集。 */
    public record RouteField(String route, String resourceCode, List<String> view, List<String> edit) {}
    /** 授权面板的资源目录，按需加载单个资源的字段明细。 */
    public record Resource(String resourceCode, String resourceName, int count) {}
    public enum Level { READ, WRITE }

    private static void check(boolean good,String reason) {
        if (!good) throw new BusinessException(UserErrorCode.PARAM_ERROR,reason);
    }
    private static boolean allowed(String code) {
        return Boolean.TRUE.equals(RequestUtil.getRequestUser().getAdministratorFlag())
                || RequestUtil.getUserPermission().getPermissionList().contains(code);
    }
    private void field(String key) {
        if (!fields.canView("openApp",key)) throw new BusinessException(UserErrorCode.NO_PERMISSION);
    }
    private Map<String,Object> output(Map<String,Object> row,String resource) {
        Map<String,Object> result = new LinkedHashMap<>();
        row.forEach((k,v) -> {
            if (k.equals("id") || k.equals("version") || fields.canView(resource,k)) result.put(k,v);
        });
        return result;
    }

    public List<Map<String,Object>> list() {
        return db.queryForList("SELECT CAST(a.id AS CHAR) id,a.version,a.app_id appId,a.name,u.username account,a.enabled,"
                + "a.rpm,a.success_days successDays,a.failure_days failureDays,a.access_level level,"
                + "a.key_time keyTime,a.create_time created,a.update_time updated FROM open_app a "
                + "JOIN user u ON u.id=a.account_id ORDER BY a.create_time DESC,a.id DESC")
                .stream().map(r -> output(r,"openApp")).toList();
    }

    private static int checked(Integer value,int max) {
        check(value != null && value>=1 && value<=max,"限速或留存天数超出范围");
        return value;
    }

    @Transactional
    public String create(Config c) {
        fields.requireEdit("openAppCreate","name");
        check(c.name()!=null && !c.name().isBlank() && c.name().length()<=40 && c.name().chars().noneMatch(Character::isISOControl),
                "应用名称为 1 至 40 个字符");
        if (c.rpm()!=null) fields.requireEdit("openAppCreate","rpm");
        if (c.successDays()!=null) fields.requireEdit("openAppCreate","successDays");
        if (c.failureDays()!=null) fields.requireEdit("openAppCreate","failureDays");
        int rate = c.rpm()==null ? 60 : checked(c.rpm(),10000);
        int good = c.successDays()==null ? 7 : checked(c.successDays(),3650);
        int bad = c.failureDays()==null ? 30 : checked(c.failureDays(),3650);
        String name = c.name().strip();
        String app = "api" + UUID.randomUUID().toString().replace("-","");
        long id = IdWorker.getId();
        long account = IdWorker.getId();
        Long by = RequestUtil.getRequestUserId();
        Long department = RequestUtil.getRequestUser().getDepartmentId();
        check(department != null,"请先设置建档部门");
        RequestUtil.verifyCurrentSession();
        db.update("INSERT INTO user (id,user_uid,username,active_username,password,real_name,department_id,create_by,update_by,create_time,update_time) "
                + "VALUES(?,?,?,?,?,?,?,?,?,?,?)",account,"open:"+app,app,app,"!",name+"（API）",department,by,by,DateUtil.now(),DateUtil.now());
        db.update("INSERT INTO open_app(id,app_id,name,account_id,rpm,success_days,failure_days,create_by,update_by,create_time,update_time) "
                + "VALUES(?,?,?,?,?,?,?,?,?,?,?)",id,app,name,account,rate,good,bad,by,by,DateUtil.now(),DateUtil.now());
        return String.valueOf(id);
    }

    private Map<String,Object> lock(long id,Integer version) {
        var rows = db.queryForList("SELECT version,enabled,key_time,rpm,success_days,failure_days FROM open_app WHERE id=? FOR UPDATE",id);
        check(!rows.isEmpty() && Objects.equals(rows.getFirst().get("version"),version),"应用状态已变更，请刷新");
        RequestUtil.verifyCurrentSession();
        return rows.getFirst();
    }

    @Transactional
    public void update(long id,Config c) {
        var old = lock(id,c.version());
        check(c.name()==null,"应用名称与专属身份绑定，不支持修改");
        check(c.rpm()!=null || c.successDays()!=null || c.failureDays()!=null,"没有修改项");
        if (c.rpm()!=null) fields.requireEdit("openApp","rpm");
        if (c.successDays()!=null) fields.requireEdit("openApp","successDays");
        if (c.failureDays()!=null) fields.requireEdit("openApp","failureDays");
        db.update("UPDATE open_app SET rpm=?,success_days=?,failure_days=?,version=version+1,update_by=?,update_time=? WHERE id=?",
                c.rpm()==null ? old.get("rpm") : checked(c.rpm(),10000),
                c.successDays()==null ? old.get("success_days") : checked(c.successDays(),3650),
                c.failureDays()==null ? old.get("failure_days") : checked(c.failureDays(),3650),RequestUtil.getRequestUserId(),DateUtil.now(),id);
    }

    @Transactional
    public String key(long id,Version v,boolean rotation) {
        field("keyTime");
        var old = lock(id,v.version());
        check(rotation == (old.get("key_time") != null),"请核对密钥签发状态");
        String value = OpenGateway.secret();
        check(db.update("UPDATE open_app SET key_hash=?,key_time=?,version=version+1,update_by=?,update_time=? WHERE id=? AND version=?",
                OpenGateway.hash(value),DateUtil.now(),RequestUtil.getRequestUserId(),DateUtil.now(),id,v.version())==1,"密钥状态已变化");
        return value;
    }

    @Transactional
    public void state(long id,Version v,boolean enable) {
        field("enabled");
        var old = lock(id,v.version());
        check(!enable || old.get("key_time")!=null,"请先签发密钥");
        check(db.update("UPDATE open_app SET enabled=?,version=version+1,update_by=?,update_time=? WHERE id=? AND version=? AND enabled<>?",
                enable,RequestUtil.getRequestUserId(),DateUtil.now(),id,v.version(),enable)==1,"应用状态已变化");
    }

    private Map<Long,String> people() {
        if (!allowed("system:user:query") || !fields.canView("systemUser","realName")) return Map.of();
        Set<Long> eligible = new HashSet<>(db.queryForList("SELECT id FROM user WHERE deleted=0 AND disabled_flag=0 "
                + "AND administrator_flag=0 AND user_uid NOT LIKE 'open:%'",Long.class));
        return users.queryOptions().stream().filter(u -> eligible.contains(u.getValue()))
                .collect(Collectors.toMap(SelectOptionVO::getValue,SelectOptionVO::getLabel,(a,b)->a,LinkedHashMap::new));
    }

    /**
     * 先核验目录和授权字段查看权，再按资源分组，延迟展开具体字段。
     * @param resourceCode 资源编码，留空仅返回资源摘要
     * @param keyword 资源或字段的名称或编码片段
     * @return 当前字段注册表的资源摘要或字段定义，含动态字段
     */
    public List<?> fieldCatalog(String resourceCode, String keyword) {
        // 授权操作权在控制器校验，目录和查看权在服务层叠加。
        field("routes");
        if (!allowed("open:app:catalog")) throw new BusinessException(UserErrorCode.NO_PERMISSION);
        String search = keyword.strip().toLowerCase(Locale.ROOT);
        List<FieldAccess.Definition> all = fields.catalog();
        if (!resourceCode.isBlank()) {
            return all.stream().filter(d -> d.resourceCode().equals(resourceCode))
                    .filter(d -> matches(d.fieldCode(), d.fieldName(), search)).toList();
        }
        // 资源数量远小于字段数量，初次打开只传名称和字段数。
        return all.stream().collect(Collectors.groupingBy(FieldAccess.Definition::resourceCode,
                        LinkedHashMap::new, Collectors.toList()))
                .entrySet().stream().map(e -> new Resource(e.getKey(), e.getValue().getFirst().resourceName(),
                        e.getValue().size()))
                .filter(r -> matches(r.resourceCode(), r.resourceName(), search)).toList();
    }

    /** 按原始编码或名称检索，不解析表达式。 */
    private static boolean matches(String code, String name, String search) {
        return code.toLowerCase(Locale.ROOT).contains(search) || name.toLowerCase(Locale.ROOT).contains(search);
    }

    public Map<String,Object> grants(long id) {
        Map<String,Object> data = new HashMap<>();
        if (fields.canView("openApp","routes")) {
            // 同一次读取返回接口和白名单，避免两次读取之间版本变化。
            var saved = OpenFields.restrictions(endpoints.listByApp(id));
            data.put("routes", List.copyOf(saved.keySet()));
            if (allowed("open:app:catalog")) {
                List<RouteField> limits = new ArrayList<>();
                saved.forEach((route, resources) -> resources.values().forEach(rule -> limits.add(
                        new RouteField(route, rule.resourceCode(), rule.view(), rule.edit()))));
                data.put("routeFields", limits);
            }
        }
        if (fields.canView("openApp","delegates") && allowed("system:user:query") && fields.canView("systemUser","realName")) {
            var options = people();
            var saved = db.queryForList("SELECT user_id FROM open_delegate WHERE app_id=?",Long.class,id);
            data.put("people",options.entrySet().stream().map(e -> Map.of("label",e.getValue(),"value",e.getKey().toString())).toList());
            data.put("delegates",saved.stream().filter(options::containsKey).map(String::valueOf).toList());
        }
        return data;
    }

    @Transactional
    public void assign(long id,Grant g) {
        lock(id,g.version());
        check(g.level()!=null || g.routes()!=null || g.delegates()!=null || g.routeFields()!=null,"没有修改项");
        if (g.level()!=null) {
            fields.requireEdit("openApp","level");
            check(Arrays.stream(Level.values()).anyMatch(v -> v.name().equals(g.level())),"授权级别无效");
        }
        if (g.routes()!=null || g.routeFields()!=null) assignEndpoints(id, g);
        if (g.delegates()!=null) {
            fields.requireEdit("openApp","delegates");
            if (!allowed("system:user:query") || !fields.canView("systemUser","realName"))
                throw new BusinessException(UserErrorCode.NO_PERMISSION);
            var options = people();
            check(options.keySet().containsAll(g.delegates()),"只能选择可用且有权查看的普通人员");
            var saved = db.queryForList("SELECT user_id FROM open_delegate WHERE app_id=?",Long.class,id);
            for (Long user : saved) if (options.containsKey(user) && !g.delegates().contains(user))
                db.update("DELETE FROM open_delegate WHERE app_id=? AND user_id=?",id,user);
            for (Long user : new TreeSet<>(g.delegates())) if (!saved.contains(user))
                db.update("INSERT INTO open_delegate(app_id,user_id) VALUES(?,?)",id,user);
        }
        RequestUtil.verifyCurrentSession();
        db.update("UPDATE open_app SET access_level=COALESCE(?,access_level),version=version+1,update_by=?,update_time=? WHERE id=?",
                g.level(),RequestUtil.getRequestUserId(),DateUtil.now(),id);
    }

    /**
     * 已锁定应用版本后校验接口集合，组装白名单并在同一事务替换。
     * @param id 应用内部主键
     * @param grant 接口集合和字段上限，兼容旧客户端只提交接口集合
     */
    private void assignEndpoints(long id, Grant grant) {
        fields.requireEdit("openApp", "routes");
        field("routes");
        if (!allowed("open:app:catalog")) throw new BusinessException(UserErrorCode.NO_PERMISSION);
        // 未提交的部分从锁定版本读取。删除接口同时删除限制，保留的接口禁止无意恢复继承。
        var saved = grant.routes() == null || grant.routeFields() == null
                ? OpenFields.restrictions(endpoints.listByApp(id)) : Map.<String, Map<String, Scope>>of();
        Collection<String> selected = grant.routes() == null ? saved.keySet() : grant.routes();
        Set<String> known = routes.catalog().stream().map(OpenRoutes.Route::key).collect(Collectors.toSet());
        check(selected.size() <= known.size() && known.containsAll(selected), "包含未开放的接口");
        Set<String> active = new TreeSet<>(selected);
        check(active.size() == selected.size(), "授权接口不能重复");
        var limits = grant.routeFields() == null ? saved : validateRules(active, grant.routeFields());
        // 每个接口只存一个根对象，未配置任何资源时使用 SQL NULL。
        List<Endpoint> rows = new ArrayList<>();
        for (String route : active) {
            Endpoint row = new Endpoint();
            row.setRoute(route);
            Map<String, Scope> resources = limits.get(route);
            if (resources != null && !resources.isEmpty()) {
                row.setFieldRules(new FieldRules(List.copyOf(resources.values())));
            }
            rows.add(row);
        }
        endpoints.deleteByApp(id);
        if (!rows.isEmpty()) check(endpoints.insertAll(id, rows) == rows.size(), "接口授权未完整保存");
    }

    /**
     * 校验接口归属、资源和字段定义，再校验修改集合与查看集合的关系。
     * @param active 本次实际授权的接口
     * @param input 客户端显式提交的完整限制
     * @return 已校验的逐接口资源清单
     * @throws BusinessException 包含未知资源、重复项、只读字段修改或未授权接口时拒绝
     */
    private Map<String, Map<String, Scope>> validateRules(Set<String> active, List<RouteField> input) {
        Map<String, Map<String, Scope>> limits = new LinkedHashMap<>();
        if (input.isEmpty()) return limits;
        // 动态定义只加载一次，禁止逐字段查库。
        Map<String, Map<String, Boolean>> catalog = new HashMap<>();
        for (var field : fields.catalog()) {
            catalog.computeIfAbsent(field.resourceCode(), key -> new HashMap<>())
                    .put(field.fieldCode(), field.editable());
        }
        for (RouteField rule : input) {
            check(rule != null && rule.route() != null && active.contains(rule.route()), "字段限制必须属于已授权接口");
            var definitions = catalog.get(rule.resourceCode());
            check(definitions != null, "字段限制包含未知资源");
            check(rule.view() != null && rule.edit() != null, "请明确指定查看和修改字段清单");
            Set<String> view = new HashSet<>(rule.view());
            Set<String> edit = new HashSet<>(rule.edit());
            check(view.size() == rule.view().size() && edit.size() == rule.edit().size(), "字段清单不能重复");
            check(definitions.keySet().containsAll(view), "字段限制包含未登记字段");
            check(view.containsAll(edit) && edit.stream().allMatch(definitions::get), "修改字段须允许查看且业务支持修改");
            // 不合并客户端重复提交，避免相同资源出现两种不同授权意图。
            var resources = limits.computeIfAbsent(rule.route(), key -> new LinkedHashMap<>());
            check(resources.putIfAbsent(rule.resourceCode(),
                    new Scope(rule.resourceCode(), rule.view(), rule.edit())) == null, "同一接口不能重复配置相同资源");
        }
        return limits;
    }

    /**
     * 执行流程：复核分页边界 -> 按需复核应用、请求和结果筛选权，缺权时拒绝 ->
     * 仅接受已授权表头 -> 依据姓名权限限制员工关联 -> 统计并返回稳定排序的一页。
     *
     * @param query 已完成结构校验的后台查询
     * @return 当前条件下的总数和调用摘要
     * @throws BusinessException 页码越界、条件非法或缺少相应字段查看权时拒绝
     */
    public PageResult<OpenCall> logs(OpenCallQueryDTO query) {
        // 只记录页码，避免将表头中的个人信息和请求标识写入应用日志。
        log.info("开放平台 - 查询调用日志, pageNum: {}", query.getPageNum());
        // 保持旧接口的分页边界，阻止超大偏移量溢出。
        check(query.getPageNum() >= 1 && query.getPageNum() <= Integer.MAX_VALUE
                && query.getPageSize() >= 1 && query.getPageSize() <= CALL_PAGE_LIMIT, "分页参数错误");
        // 按应用内部键定位须有应用列表权。日志自己的公开应用 ID 列仍按日志字段权查询。
        check(query.getApp() == null || allowed("open:app:query"), "无权按应用筛选");
        // 完整请求号沿用网关校验，部分文本仅由表头筛选接受。
        check(query.getRequestId() == null || query.getRequestId().isBlank()
                || (fields.canView("openCall", "requestId") && OpenGateway.validId(query.getRequestId())), "无权筛选或请求 ID 无效");
        // 成功标志不依赖结果码查看权。
        check(query.getSuccess() == null || fields.canView("openCall", "success"), "无权筛选调用结果");
        // 排序只能通过表头白名单，旧版列名参数不传给分页插件。
        query.setSortItemList(null);
        // 统一检查表头授权、重复条件和方向，统计与页面使用相同的条件。
        Page<OpenCall> page = PageUtil.convert2PageQuery(query);
        // 员工姓名仅在同时拥有执行人字段和员工姓名权限时关联。
        ResolvedDataScope scope = fields.canView("openCall", "actor") ? employeeNames.employeeNameScope() : null;
        // 待确认是结果码派生标签，缺少该权限时与其他未成功调用合并。
        List<OpenCall> rows = callDao.queryPage(page, query, scope, fields.canView("openCall", "code"));
        // 输出模型由字段权限序列化器按当前用户裁剪。
        return PageUtil.convert2PageResult(page, rows);
    }
}

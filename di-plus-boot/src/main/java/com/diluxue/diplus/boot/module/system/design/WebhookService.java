package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.boot.module.business.sales.service.SalesService;
import com.diluxue.diplus.boot.module.business.externalrecord.service.ExternalRecordService.LocalEdit;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.audit.security.*;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.system.openapi.OpenRoutes;
import com.diluxue.diplus.boot.module.system.openapi.WebhookOperations;
import com.diluxue.diplus.boot.module.system.openapi.WebhookOperations.Local;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import java.time.Instant;
import java.util.*;
import static com.diluxue.diplus.boot.module.system.design.PageDesignService.*;
import static com.diluxue.diplus.boot.module.system.openapi.WebhookOperations.operation;

/** 内部配置按角色独立管理；按钮只引用配置 ID，发送时重新从业务服务取得数据。 */
@Service
@lombok.extern.slf4j.Slf4j
@RequiredArgsConstructor
public class WebhookService {
    private final com.diluxue.diplus.base.module.support.redis.RedisService redis;
    /** 开放通知在密封正文内保留应用版本，管理端发起的消息不关联应用。 */
    private record Snapshot(Long account,String accountGeneration,String actorGeneration,Integer appVersion,byte[] body){}
    @org.springframework.beans.factory.annotation.Autowired
    @org.springframework.context.annotation.Lazy
    private WebhookSources business;
    @Autowired
    private WebhookOperations operations;
    /** 仅本地已办更正需显式核验独立的接收身份。 */
    @Autowired
    @org.springframework.context.annotation.Lazy
    private WebhookLocal localAccess;
    private final WebhookDao dao;
    private final WebhookTransport transport;
    private final WebhookPayload payload;
    private final PageDesignDao layouts;
    private final PageDesignService design;
    private final PageNotifications notifications;
    private final ProductItemService products;
    private final MaterialItemService materials;
    private final FieldAccess access;
    private final SnowflakeIdGenerator ids;
    private static final ObjectMapper JSON=new ObjectMapper();
    private static final Map<String,String> FIELDS=Map.of("category","分类","name","名称","address","接收地址","headers","请求头","mapping","JSON 映射");
    private static final Set<String> RESERVED=Set.of("host","connection","content-length","transfer-encoding","te","trailer",
            "upgrade","expect","proxy-authorization","proxy-connection","content-type","x-request-id","cookie","forwarded","content-encoding");
    public record Header(String key,@AuditField(policy=AuditFieldPolicy.IGNORE) String value) {}
    public record Input(int version,String resource,String category,String name,
            @AuditField(policy=AuditFieldPolicy.IGNORE) String address,
            @AuditField(policy=AuditFieldPolicy.IGNORE) List<Header> headers,
            @AuditField(policy=AuditFieldPolicy.IGNORE) List<WebhookPayload.Node> mapping,
            @AuditField(policy=AuditFieldPolicy.IGNORE) Boolean allowOpen,
            @AuditField(policy=AuditFieldPolicy.IGNORE) String sourceAppId) {
        /** 兼容旧的页面与主动通知命令，原命令绝不自动获得本地更正通知。 */
        public Input(int version, String resource, String category, String name, String address, List<Header> headers,
                     List<WebhookPayload.Node> mapping, Boolean allowOpen) {
            this(version, resource, category, name, address, headers, mapping, allowOpen, null);
        }
    }
    /** 旧密封配置没有操作键和外部来源，读取后自然保持关闭。 */
    record Secret(String address,Map<String,String> headers,List<WebhookPayload.Node> mapping,
                  String operation,boolean allowOpen,String sourceAppId) {
        /** 已有业务动作的接收范围不随升级改变。 */
        Secret(String address, Map<String,String> headers, List<WebhookPayload.Node> mapping,
               String operation, boolean allowOpen) {
            this(address, headers, mapping, operation, allowOpen, null);
        }
        /** 原页面密封契约没有动作和开放来源授权。 */
        Secret(String address, Map<String,String> headers, List<WebhookPayload.Node> mapping) {
            this(address, headers, mapping, null, false);
        }
    }
    public record View(String id,String resource,String category,String name,boolean disabled,int version,
                       String origin,List<String> headers,List<WebhookPayload.Node> mapping,Boolean allowOpen,
                       @AuditField(policy=AuditFieldPolicy.IGNORE) String sourceAppId) {}
    /** 仅用于有权管理员在已授权详情路由下选择接收应用。 */
    public record Destination(String value, String label) {}
    /** 配置页按业务分组展示动作，资源码仅用于引用，不代表权限。 */
    public record Subscription(String resource, String key, String group, String title, boolean bind,
                               @AuditField(policy=AuditFieldPolicy.IGNORE) List<Destination> recipients) {}
    /** 独立订阅固定载荷，绝不附加操作者、请求头、输入或业务内容。 */
    record Notice(String requestId, String operation, String occurredAt, List<String> ids) {}
    /** 双重身份只用于内部复核，传输时只写出 notice。 */
    private record LocalEnvelope(Long hook, int version, WebhookLocal.Authority authority, Notice notice) {}
    public record Options(List<View> items,List<WebhookPayload.Source> sources,List<String> view,List<String> add,List<String> edit) {}
    public record Run(String button,int revision,List<Long> ids,WebhookPayload.Selection selection) {}
    public record Status(int version,boolean disabled) {}

    /** 同页面字段目录注册 -> 新增填写和修改各自授权。 */
    static void register(List<FieldAccess.Definition> fields){
        FIELDS.forEach((key,label)->{
            fields.add(new FieldAccess.Definition("systemWebhook","Webhook 管理","ext_"+key,label,true));
            fields.add(new FieldAccess.Definition("systemWebhook","Webhook 管理","ext_"+key+"_new",label+" · 新增填写",true));
        });
    }

    /** 检查独立操作权限。 */
    static void permit(String op){require(granted("system:webhook:"+op));}
    private boolean view(String key){return access.canView("systemWebhook","ext_"+key);}
    private boolean write(String key,boolean add){return view(key) && access.canEdit("systemWebhook","ext_"+key+(add?"_new":""));}
    private static void resource(String key){require(key!=null && allowed(key,"query") && !PageModule.valueOf(key).extensionOnly());}
    /**
     * 管理入口只识别正式业务操作或已有页面资源，独立订阅不参与页面按钮绑定。
     * @param key 配置所属资源
     * @return 当前用户能否查看，失效路由拒绝访问
     */
    private boolean visible(String key) {
        // 操作资源按原路由的权限交集检查，页面沿用原有查询规则。
        if (!operation(key)) return key != null && allowed(key,"query") && !PageModule.valueOf(key).extensionOnly();
        var route = operations.catalog().get(key);
        if (route != null) return WebhookOperations.permitted(route);
        var local = operations.localCatalog().get(key);
        return local != null && WebhookOperations.permitted(local.detail());
    }

    /**
     * 配置接收方会建立新的外发关系，必须能维护开放授权并查看原应用的接口清单。
     * @return 区分只读查看、停用和可以绑定或重新启用
     */
    private boolean localManager() {
        return granted("system:webhook:bind") && granted("system:externalRecord:edit")
                && granted("open:app:query") && granted("open:app:grant") && view("mapping")
                && access.canView("openApp", "appId") && access.canView("openApp", "enabled")
                && access.canView("openApp", "routes");
    }

    /**
     * 查询一次当前有权选择的应用并按回查路由分组。同一应用不能自动绑定到其他模块。
     * @return 路由对应的已授权接收方，名称无权限时只展示已授权的公开应用标识
     */
    private Map<String, List<Destination>> destinations() {
        // 候选不包含专用账号、密钥或不可见的名称。
        boolean names = access.canView("openApp", "name");
        var choices = new LinkedHashMap<String, List<Destination>>();
        for (var item : dao.receiverRoutes()) {
            var label = names ? item.name() + " · " + item.appId() : item.appId();
            choices.computeIfAbsent(item.route(), key -> new ArrayList<>()).add(new Destination(item.appId(), label));
        }
        return choices;
    }

    /**
     * 仅返回有操作权限的业务目录和绑定权，不能通过目录接口读取密封配置。
     * @param configured 是否仅列出已保存的订阅
     * @return 按正式开放目录排序的已授权项，无查询权限时拒绝
     */
    public List<Subscription> operations(boolean configured) {
        // 仅列表初始化时加载已保存的资源码，不解密任何配置。
        permit("query");
        var existing = new HashSet<String>();
        if (configured) dao.list(null).forEach(item -> existing.add(item.resource()));
        // 绑定能力按当前会话计算，后续保存及启用时重新检查。
        boolean bind = granted("system:webhook:bind") && view("mapping");
        var result = new ArrayList<Subscription>();
        operations.catalog().forEach((resource, route) -> {
            if ((!configured || existing.contains(resource)) && WebhookOperations.permitted(route)) {
                result.add(new Subscription(resource,route.key(),route.group(),route.title(),bind,null));
            }
        });
        // 本地事件与开放写动作分开登记。列表只查配置，不预取接收应用。
        boolean manage = bind && localManager();
        var options = manage && !configured ? destinations() : Map.<String, List<Destination>>of();
        operations.localCatalog().forEach((resource, local) -> {
            if ((!configured || existing.contains(resource)) && WebhookOperations.permitted(local.detail())) {
                result.add(new Subscription(resource, local.key(), local.detail().group(),
                        local.module().title() + " · 本地更正通知来源应用", manage,
                        options.getOrDefault(local.detail().key(), List.of())));
            }
        });
        return result;
    }
    private WebhookDao.Config read(long id){
        var config=dao.get(id);
        check(config!=null,"配置不可用");
        require(visible(config.resource()));
        return config;
    }

    /** 分类与列表共用同一可见集合，不向普通调用者泄露地址及头部。 */
    public Options list(String resource){
        permit("query");
        // 独立动作没有业务字段目录，禁止借此读取来源详情。
        if(resource!=null)require(visible(resource));
        var items=dao.list(resource).stream().filter(c->visible(c.resource())).map(c->model(c,null)).toList();
        var sources=resource!=null && !operation(resource) && view("mapping")?List.copyOf(payload.catalog(resource,design.schema(resource)).values()):List.<WebhookPayload.Source>of();
        return new Options(items,sources,FIELDS.keySet().stream().filter(this::view).toList(),
                FIELDS.keySet().stream().filter(k->write(k,true)).toList(),FIELDS.keySet().stream().filter(k->write(k,false)).toList());
    }

    /** 查询详情 -> 地址只显示主机，请求头只显示名称。 */
    public View detail(long id){
        permit("query");
        var config=read(id);
        return model(config,secret(config));
    }

    private View model(WebhookDao.Config c,Secret detail){
        return new View(c.id().toString(),c.resource(),view("category")?c.category():null,view("name")?c.name():null,
                c.disabled(),c.version(),detail!=null && view("address")?"https://"+java.net.URI.create(detail.address()).getRawAuthority():null,
                detail!=null && view("headers")?List.copyOf(detail.headers().keySet()):null,
                detail!=null && view("mapping")?detail.mapping():null,
                detail!=null && operation(c.resource()) && detail.sourceAppId()==null && view("mapping")?detail.allowOpen():null,
                detail!=null && detail.sourceAppId()!=null && view("mapping") && granted("open:app:query")
                        && access.canView("openApp","appId")?detail.sourceAppId():null);
    }

    private Secret secret(WebhookDao.Config config){
        try{return JSON.readValue(transport.open("config:"+config.id(),config.sealed()),Secret.class);}
        catch(Exception e){throw new IllegalStateException("无法读取配置，请核对实例密钥");}
    }

    /** 按字段合并 -> 复核来源和地址 -> 使用密封配置及版本条件落库。 */
    public String save(Long id,Input input){
        boolean add=id==null;
        permit("query");permit(add?"add":"update");
        // 独立订阅无需页面发布，保存本身就会改变绑定，新增及修改都需绑定权限。
        require(visible(input.resource()));
        var route = operation(input.resource()) ? operations.catalog().get(input.resource()) : null;
        var local = operation(input.resource()) ? operations.localCatalog().get(input.resource()) : null;
        if (route != null || local != null) require(granted("system:webhook:bind") && view("mapping"));
        var previous=add?null:read(id);
        String resource=input.resource();
        check(add || previous.version()==input.version() && previous.resource().equals(resource),"配置已更新，请刷新后重试");
        Secret old=add?null:secret(previous);
        // 只允许在新建专属订阅时选定来源。保留地址修改规则，禁止把已有凭据转给另一应用。
        String sourceAppId = localBinding(local, input, old);
        String category=field("category",input.category(),add?null:previous.category(),48,add);
        String name=field("name",input.name(),add?null:previous.name(),64,add);
        boolean replace=input.address()!=null && !input.address().isBlank();
        if(replace || add)require(write("address",add));
        String address=replace?input.address().trim():add?null:old.address();
        WebhookTransport.validate(address);
        boolean moved=!add && !address.equals(old.address());
        if(moved)require(granted("system:webhook:bind") && write("headers",false) && write("mapping",false) && view("mapping"));
        var headers=add?Map.<String,String>of():old.headers();
        if(input.headers()!=null){
            require(write("headers",add));
            headers=mergeHeaders(input.headers(),moved?Map.of():headers);
        }else check(!moved || headers.isEmpty(),"地址变更后必须重新填写或移除全部请求头");
        var mapping=input.mapping();
        if(mapping!=null || add)require(write("mapping",add) && view("mapping"));
        else mapping=old.mapping();
        // 开放来源属于映射策略，按映射的新增、编辑字段权控制。页面投递仍须校验原字段映射。
        if (input.allowOpen() != null) require(route != null && write("mapping", add));
        boolean allowOpen = input.allowOpen() != null ? input.allowOpen() : old != null && old.allowOpen();
        if (route != null || local != null) {
            check(mapping != null && mapping.isEmpty(), "业务订阅仅允许固定通知内容");
        } else {
            payload.validate(mapping,payload.catalog(resource,design.schema(resource)),"",0,new int[1]);
        }
        long key=add?ids.nextLongId():id;
        String sealed;
        // 操作键随目的地址密封，防止队列或配置被错误地跨业务引用。
        String action = local != null ? local.key() : route == null ? null : route.key();
        try{sealed=transport.seal("config:"+key,JSON.writeValueAsBytes(new Secret(address,headers,mapping,action,allowOpen,sourceAppId)));}
        catch(Exception ex){throw new IllegalStateException("配置密封失败");}
        var next=new WebhookDao.Config(key,resource,category,name,sealed,false,input.version());
        RequestUtil.verifyCurrentSession();
        try{
            int rows=add?dao.add(next,RequestUtil.getRequestUserId()):dao.update(next,RequestUtil.getRequestUserId());
            check(rows==1,"版本冲突，请刷新后重试");
        }catch(org.springframework.dao.DuplicateKeyException duplicate){check(false,"该分类下已有同名配置");}
        return Long.toString(key);
    }

    /**
     * 步骤一 -> 拒绝混用旧动作和新来源策略 -> 步骤二 -> 核验绑定、来源应用及详情查询授权。
     * @param local 已登记的本地事件，普通动作及页面为空
     * @param input 本次修改
     * @param old 原密封配置，新建时为空
     * @return 不可跨应用变更的公开标识，非本地更正配置为空
     */
    private String localBinding(Local local, Input input, Secret old) {
        // 原有订阅一律不可原地升级或转换为接收本地事件。
        if (local == null) {
            require(input.sourceAppId() == null && (old == null || old.sourceAppId() == null));
            return null;
        }
        require(localManager() && input.allowOpen() == null);
        if (old == null) require(write("mapping", true));
        else require(local.key().equals(old.operation()) && !old.allowOpen() && input.sourceAppId() == null);
        // 不能通过隐藏字段的默认值自动选中应用。
        var appId = old == null ? input.sourceAppId() : old.sourceAppId();
        check(appId != null && !appId.isBlank() && appId.length() <= 40, "请选择唯一的来源应用");
        check(localAccess.authorize(local, appId, null, null) != null, "来源应用不可用，请检查详情接口、业务权限和可见字段");
        return appId;
    }

    private String field(String key,String value,String old,int limit,boolean add){
        if(value==null && !add)return old;
        require(write(key,add));
        check(value!=null && !value.isBlank() && value.trim().length()<=limit,"请检查分类和名称");
        return value.trim();
    }

    /** 拦截协议控制头、重名和换行 -> 空值只沿用同名密钥。 */
    static Map<String,String> mergeHeaders(List<Header> list,Map<String,String> old){
        check(list.size()<=20,"最多 20 个请求头");
        var result=new TreeMap<String,String>(String.CASE_INSENSITIVE_ORDER);
        for(var item:list){
            check(item!=null && item.key()!=null && item.key().matches("[a-zA-Z][a-zA-Z0-9_-]{0,63}"),"请检查请求头名称");
            String name=item.key().toLowerCase(Locale.ROOT);
            check(!RESERVED.contains(name) && !name.startsWith("proxy-") && !name.startsWith("x-forwarded-") && !result.containsKey(name),"请求头重复或由系统管理");
            String value=item.value()==null || item.value().isBlank()?old.get(item.key()):item.value();
            check(value!=null && value.matches("[ -~]{1,2048}"),"请求头需填写有效值，更换地址或键名后须重新输入");
            result.put(item.key(),value);
        }
        return result;
    }

    public void status(long id,Status input){
        permit("query");permit("status");
        // 停用无需绑定权，重新生效等同于重新绑定。
        var config = read(id);
        if (!input.disabled() && operation(config.resource())) require(granted("system:webhook:bind") && view("mapping"));
        var local = operation(config.resource()) ? operations.localCatalog().get(config.resource()) : null;
        if (!input.disabled() && local != null) {
            // 重新启用必须重新验证密封绑定，停用不依赖原应用继续有效。
            require(localManager());
            var source = secret(config);
            require(local.key().equals(source.operation()) && !source.allowOpen()
                    && localAccess.authorize(local, source.sourceAppId(), null, null) != null);
        }
        RequestUtil.verifyCurrentSession();
        check(dao.status(id,input.version(),input.disabled(),RequestUtil.getRequestUserId())==1,"版本冲突，请刷新");
    }

    public List<WebhookDao.Summary> logs(Long id,String resource){
        permit("logs");
        require(view("name") && view("category"));
        if(id!=null)read(id);
        return dao.logs(id,resource).stream().filter(e->visible(e.resource())).toList();
    }

    /** 比较新旧快照 -> 逐个检查绑定和触发时机 -> 不允许跨资源绑定。 */
    void verifyBindings(String resource,Appearance old,Appearance next){
        permit("bind");permit("query");
        resource(resource);
        // 后续只使用已经核验的业务入口。
        var module=PageModule.valueOf(resource);
        // 外协按单据是否记账区分可用动作。
        var cooperation=module.cooperation();
        // 库存按原单支持的动作登记。
        var stock=module.stock();
        // 财务单据以业务枚举实际允许的流程动作作为绑定范围。
        var finance=module.finance();
        require(view("name") && view("category"));
        for(var entry:next.flows().entrySet()){
            var flow=entry.getValue();
            if(flow.equals(old.flows().get(entry.getKey())))continue;
            check(!entry.getKey().isBlank() && entry.getKey().length()<=100 && "WEBHOOK".equals(flow.kind())
                    && flow.hook()!=null && flow.hook().matches("[1-9][0-9]{0,18}") && flow.trigger()!=null &&
                    !"delete".equals(flow.trigger()) && (Set.of("click","saved","save","enable","disable","copy","create","manual","approve").contains(flow.trigger())
                    || cooperation!=null && cooperation.transitions().contains(flow.trigger())
                    || module==PageModule.cooperationProcess && "allocationBatch".equals(flow.trigger())
                    || (module==PageModule.fabricPurchase || module==PageModule.accessoryPurchase)
                            && BusinessWebhookAdvice.PURCHASE_ACTIONS.containsKey(flow.trigger())
                    || (module==PageModule.fabricRequisition || module==PageModule.accessoryRequisition)
                            && Set.of("submit","withdraw","finance","unfinance").contains(flow.trigger())
                    || (module==PageModule.cooperationProcess || module==PageModule.cooperationMaterial)
                        && BusinessWebhookAdvice.ADJUSTMENT_ACTIONS.containsKey(flow.trigger())
                    || stock!=null && stock.transitions().contains(flow.trigger())
                    || finance!=null && finance.transitions().contains(flow.trigger())
                    || module==PageModule.salesOrder && (SalesService.TRANSITIONS.contains(flow.trigger())
                            || BusinessWebhookAdvice.SALES_SELECTION.containsKey(flow.trigger()))
                    || BusinessWebhookAdvice.DOCUMENT_ACTIONS.getOrDefault(module,Map.of()).containsKey(flow.trigger())
                    || module==PageModule.mpsOrder && MpsService.TRANSITIONS.contains(flow.trigger())
                    || module==PageModule.supplySchedule && (BusinessWebhookAdvice.SCHEDULE_ACTIONS.containsKey(flow.trigger())
                            || Set.of("void","reverse").contains(flow.trigger()))
                    || module.notice()!=null && module.notice().transitions().contains(flow.trigger())
                    || module.supply()!=null && module.supply().delivery() && Set.of("void","reverse","deliveryBatch").contains(flow.trigger())
                    || module.supply()!=null && module.supply().inspection()
                            && Set.of("submit","unsubmit","void","reverse","inspectionBatch","inspectionApprovalBatch").contains(flow.trigger())
                    || (module==PageModule.supplyHold || module==PageModule.supplyTransit)
                            && (Set.of("void","reverse").contains(flow.trigger()) || BusinessWebhookAdvice.RESERVATION_BATCH.containsKey(flow.trigger()))
                    || "sample_document".equals(module.table) && com.diluxue.diplus.boot.module.business.sample.service.SampleKind
                            .valueOf(module.kind).transitions().contains(flow.trigger())
                    || resource.equals("productItem") && Set.of("skuEnable","skuDisable","approvePrice","revokePrice").contains(flow.trigger())
                    || "productItem".equals(resource) && allowed(resource,"techQuery") && switch (flow.trigger()) {
                        case "techPackApprove" -> allowed(resource,"packApprove");
                        case "techPackRevoke" -> allowed(resource,"packRevoke");
                        case "techPaperApprove" -> allowed(resource,"paperApprove");
                        case "techPaperRevoke" -> allowed(resource,"paperRevoke");
                        case "techCustomerApprove" -> allowed(resource,"customerApprove");
                        case "techCustomerRevoke" -> allowed(resource,"customerRevoke");
                        case "techFeeApprove" -> allowed(resource,"feeApprove");
                        case "techGradeApprove" -> allowed(resource,"gradeApprove");
                        case "techFillApprove" -> allowed(resource,"fillApprove");
                        case "techBoxApprove" -> allowed(resource,"boxApprove");
                        case "techFeeRevoke" -> allowed(resource,"feeRevoke");
                        case "techGradeRevoke" -> allowed(resource,"gradeRevoke");
                        case "techFillRevoke" -> allowed(resource,"fillRevoke");
                        case "techBoxRevoke" -> allowed(resource,"boxRevoke");
                        default -> DetailColumn.technicalGroup(resource,flow.trigger()) != null
                                && allowed(resource,"update") && allowed(resource,"techSave");
                    }
                    || notifications.supported(resource,flow.trigger())),
                    "不支持的按钮动作");
            String key=entry.getKey();
            // 日历按月补缺不产生新建按钮事件，制单从生产单下达不支持复制。
            if (module==PageModule.workday) require(Set.of("manual","save","click").contains(flow.trigger()));
            if (module==PageModule.mpsOrder) require(!"copy".equals(flow.trigger()));
            // 独立业务动作严格匹配本模块原按钮键，避免用通用启停或审核绕过限制。
            var actions=BusinessWebhookAdvice.DOCUMENT_ACTIONS.get(module);
            if (actions!=null) {
                if (actions.containsKey(flow.trigger())) require(actions.get(flow.trigger()).equals(key));
                else require(Set.of("create","save","click","manual","saved").contains(flow.trigger())
                        || module==PageModule.qualityPlan && "copy".equals(flow.trigger()));
            }
            String expected=switch(flow.trigger()){
                case "enable" -> "启用";
                case "void" -> "作废";
                case "return" -> "归还";
                case "revoke" -> "撤审";
                case "reconsider" -> "复议";
                case "sign" -> "报价签名";
                case "unsign" -> "撤销签名";
                case "sendFactory" -> "登记送厂";
                case "cancelFactory" -> "撤销送厂";
                case "submit" -> "提交";
                case "withdraw","unsubmit" -> "撤回";
                case "purchaseRecheck","unrecheck","factoryFinance","unfactoryFinance","reprice" ->
                        BusinessWebhookAdvice.PURCHASE_ACTIONS.get(flow.trigger());
                case "finance" -> "财审";
                case "unfinance" -> "撤销财审";
                case "approveStyle","unapproveStyle","financeStyle","unfinanceStyle","closeLine","reopenLine","produce" ->
                        BusinessWebhookAdvice.SALES_SELECTION.get(flow.trigger());
                case "inspectionBatch" -> "批量检验";
                case "inspectionApprovalBatch" -> "批量审核";
                case "reservationBatch","reservationApprove","reservationVoid","reservationReverse" ->
                        BusinessWebhookAdvice.RESERVATION_BATCH.get(flow.trigger());
                case "deliveryBatch" -> "批量送货";
                case "allocationBatch" -> "批量保存草稿";
                case "allocate" -> "配库";
                case "release" -> "取消配库";
                case "transfer" -> "转领料";
                case "settle" -> "结算";
                case "unsettle" -> "撤销结算";
                case "close" -> module==PageModule.sampleProgress ? "关闭" : "关闭余量";
                case "reopen" -> module==PageModule.sampleProgress ? "重开" : "恢复余量";
                case "approve" -> "审核";
                case "unapprove" -> "反审核";
                case "allowCut" -> "允许开裁";
                case "cancelCut" -> "取消开裁";
                case "post" -> "过账";
                case "reverse" -> "冲销";
                case "disable" -> "停用";
                case "updateCategory" -> "批量移动分类";
                case "updateReferences" -> "同步款号";
                case "generateSkus" -> "详情·生成规格";
                case "skuEnable" -> "详情·货品规格·启用";
                case "skuDisable" -> "详情·货品规格·停用";
                case "approvePrice" -> "详情·审核价格";
                case "revokePrice" -> "详情·撤审价格";
                case "updatePrices" -> "详情·更新未审核价格";
                case "updateMappings" -> "详情·套装对照";
                case "updatePictures" -> "批量导图";
                case "techConsumption","techPack","techWash","techFee","techGrade","techFitting","techFill","techBox",
                     "techStandard","techCustoms","techPaper","techPattern","techCustomer" -> "详情·"+DetailColumn.sections(resource).get(flow.trigger())+"·保存";
                case "techPaperApprove" -> "详情·纸样·审核";
                case "techPaperRevoke" -> "详情·纸样·撤审";
                case "techCustomerApprove" -> "详情·客户尺寸·审核";
                case "techCustomerRevoke" -> "详情·客户尺寸·撤审";
                case "techPackApprove" -> "详情·包装·审核";
                case "techPackRevoke" -> "详情·包装·撤审";
                case "techFeeApprove" -> "详情·其他费用·审核";
                case "techGradeApprove" -> "详情·尺寸推码·审核";
                case "techFillApprove" -> "详情·充绒·审核";
                case "techBoxApprove" -> "详情·箱规·审核";
                case "techFeeRevoke" -> "详情·其他费用·撤审";
                case "techGradeRevoke" -> "详情·尺寸推码·撤审";
                case "techFillRevoke" -> "详情·充绒·撤审";
                case "techBoxRevoke" -> "详情·箱规·撤审";
                case "update","updateSkuStatus","updatePriceApproval","updateStatus" -> "";
                case "adjust","approveAdjustment","rejectAdjustment" -> BusinessWebhookAdvice.ADJUSTMENT_ACTIONS.get(flow.trigger());
                default -> BusinessWebhookAdvice.SCHEDULE_ACTIONS.getOrDefault(flow.trigger(),key);
            };
            require(expected.equals(key));
            if(flow.trigger().equals("manual"))require(Set.of("列表·独立发送","详情·独立发送").contains(key) || key.startsWith("明细·"));
            if(flow.trigger().equals("click"))require(Set.of("详情","详情·查看款色","详情·查看款码","详情·译名与配色").contains(key));
            if(flow.trigger().equals("saved"))require(key.startsWith("详情·") && !key.equals("详情·保存"));
            if(flow.trigger().equals("save"))require(key.equals("详情·保存") ||
                    key.equals("保存") && Set.of("materialControl","productSizePart","workday").contains(resource));
            // 制单必须从生产订单下达，不能复用普通的新建按钮。
            if(flow.trigger().equals("create"))require(key.equals(module==PageModule.mpsOrder ? "从生产订单下达" : "新建"));
            if(flow.trigger().equals("copy"))require(key.equals(module==PageModule.qualityPlan ? "复制换版" : "复制新增"));
            var target=read(Long.parseLong(flow.hook()));
            if(entry.getKey().startsWith("明细·")){
                String section=entry.getKey().substring(3);
                require(flow.trigger().equals("manual") && sections(resource).stream().anyMatch(s->section.equals(s.get("value"))));
                check(containsArray(secret(target).mapping(),section),"请在正文中添加对应的明细数组");
            }
            check(!target.disabled() && resource.equals(target.resource()),"配置已停用或资源不匹配");
        }
    }

    private static boolean containsArray(List<WebhookPayload.Node> nodes,String section){
        return nodes.stream().anyMatch(n->"ARRAY".equals(n.kind()) && section.equals(n.path()) ||
                Set.of("OBJECT","ARRAY").contains(n.kind()) && containsArray(n.children(),section));
    }

    record SaveContext(int revision,boolean copy,List<String> buttons) {}
    private SaveContext saveContext(Publication page){
        var attrs=org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        if(!(attrs instanceof org.springframework.web.context.request.ServletRequestAttributes servlet))return null;
        String raw=servlet.getRequest().getParameter("pageActions");
        if(raw==null || raw.length()>6000)return null;
        try{
            var context=JSON.readValue(raw,SaveContext.class);
            if(context.revision()==page.revision() && context.buttons()!=null && context.buttons().size()<=100)return context;
        } catch(Exception invalid){log.warn("页面动作参数无效，忽略额外联动");}
        return null;
    }

    /** 原业务成功后通知 -> 仅处理当前已发布并且未隐藏的服务端动作。 */
    void afterSuccess(String resource,Publication page,String trigger,List<Long> records){
        if(!granted("system:webhook:send"))return;
        // 既有自动页面联动也不得再次广播由本系统通知触发的开放回写。
        if (RequestUtil.getOpenAccount() != null && RequestContextHolder.getRequestAttributes()
                instanceof ServletRequestAttributes context && returned(context.getRequest())) return;
        boolean saving=Set.of("create","update","inspectionBatch","deliveryBatch","recheck",
                "reservationBatch","allocationBatch","copyBatch").contains(trigger);
        var context=saving?saveContext(page):null;
        String action=context!=null && context.copy() && trigger.equals("create")?"copy":trigger;
        var seen=new HashSet<String>();
        for(var entry:page.appearance().flows().entrySet()){
            var node=entry.getValue();
            if(!action.equals(node.trigger()) && !(saving && "save".equals(node.trigger())) &&
                    !(context!=null && "saved".equals(node.trigger()) && context.buttons().contains(entry.getKey())))continue;
            if(page.appearance().buttons().contains(entry.getKey()) || !seen.add(node.hook()))continue;
            try{send(resource,new Run(entry.getKey(),page.revision(),records,null),node,trigger);}
            catch(RuntimeException rejected){log.warn("Webhook 未入队，资源 {}，动作 {}",resource,trigger);}
        }
    }

    /** 核对已保存主键 -> 按资源分派 -> 在来源服务中复核实际映射的字段范围。 */
    Object loaded(String resource,long id,Set<String> paths) {
        check(id>0,"请先保存记录");
        Object value=switch(resource) {
            case "productItem" -> business.withTechnicalRows(products.queryDetail(id,null),id,paths);
            case "materialItem","materialAccessory" -> {
                require(MaterialArchive.current().resource.equals(resource));
                yield materials.queryWebhook(id,paths);
            }
            default -> business.load(resource,id,paths);
        };
        check(value!=null,"记录不可用，请刷新后重试");
        return value;
    }

    /** 设计时仅返回有查看权且具有稳定行键的明细分组。 */
    public List<Map<String,String>> sections(String resource) {
        resource(resource);
        permit("query"); permit("bind");
        require(PageDesignRights.current(resource).buttons() && view("mapping"));
        return payload.selectable(payload.catalog(resource,design.schema(resource)));
    }

    /** 不提供任意的明细查询入口，只在已发布的独立选行动作上复核权限与可用状态。 */
    public List<Map<String,String>> rows(String resource,long id,String section) {
        resource(resource);
        permit("send");
        require(allowed(resource,"webhook"));
        var page=decode(layouts.current(resource));
        var key="明细·"+section;
        Flow flow=page.appearance().flows().get(key);
        require(flow!=null && "manual".equals(flow.trigger()) && !page.appearance().buttons().contains(key));
        var target=read(Long.parseLong(flow.hook()));
        require(resource.equals(target.resource()) && !target.disabled());
        var catalog=payload.catalog(resource,design.schema(resource));
        var mapping=secret(target).mapping();
        payload.validate(mapping,catalog,"",0,new int[1]);
        require(containsArray(mapping,section));
        return payload.choices(section,loaded(resource,id,WebhookPayload.mappedPaths(mapping)),catalog);
    }

    /** 入口绑定到具体业务 Controller，防止客户端切换面辅料上下文或指定任意接收方。 */
    public String run(String resource,Run input){
        resource(resource);
        permit("send");
        require(allowed(resource,"webhook"));
        var page=decode(layouts.current(resource));
        check(page.revision()==input.revision(),"页面已更新，请刷新");
        var flow=page.appearance().flows().get(input.button());
        require(flow!=null && Set.of("manual","click").contains(flow.trigger()) && !page.appearance().buttons().contains(input.button()));
        return send(resource,input,flow,flow.trigger());
    }

    /** 重查范围与字段 -> 将稳定快照一次入队 -> 失败仅记摘要，绝不部分投递。 */
    private String send(String resource,Run run,Flow flow,String action){
        require(allowed(resource,"query") && allowed(resource,"webhook") && granted("system:webhook:send"));
        var list=run.ids();
        check(list!=null && !list.isEmpty() && list.size()<=100 && list.stream().allMatch(i->i!=null && i>0),"请选择 1 至 100 条已保存记录");
        var unique=new LinkedHashSet<>(list);
        var target=read(Long.parseLong(flow.hook()));
        require(resource.equals(target.resource()));
        String requestId=UUID.randomUUID().toString();
        long event=ids.nextLongId();
        String envelope;
        try{
            // 自动事件与直接调用都必须单独取得当前模块的通知授权。
            RequestUtil.requireOpenRoute(PageModule.valueOf(resource).webhookRoute(false));
            check(!target.disabled(),"Webhook 已停用");
            var secret=secret(target);
            if(run.button().startsWith("明细·")){
                String section=run.button().substring(3);
                check(run.selection()!=null && section.equals(run.selection().section()) && containsArray(secret.mapping(),section),"请核对所选明细与 JSON 数组");
            }else require(run.selection()==null);
            var schema=design.schema(resource);
            check(schema.revision()==run.revision(),"页面版本不一致");
            payload.validate(secret.mapping(),payload.catalog(resource,schema),"",0,new int[1]);
            var rows=new ArrayList<Object>();
            // 整批共享同一套经目录验证的来源路径，任一记录被权限裁剪即拒绝整批。
            var paths=WebhookPayload.mappedPaths(secret.mapping());
            for(var id:unique) rows.add(loaded(resource,id,paths));
            byte[] body=payload.render(secret.mapping(),rows,schema,run.selection(),requestId,action);
            design.requireMappedPeople(resource,schema,paths,unique,run.selection());
            // 与独立业务订阅共用相同的身份及加密边界。
            envelope = envelope(event,body);
        }catch(Exception error){
            dao.enqueue(new WebhookDao.Event(event,requestId,target.id(),target.version(),resource,run.button(),unique.size(),
                    "REJECTED",null,transport.keyId(),run.revision(),RequestUtil.getRequestUserId()));
            if(error instanceof com.diluxue.diplus.base.common.exception.BusinessException business)throw business;
            throw new IllegalStateException("通知未入队，请检查数据和配置");
        }
        dao.enqueue(new WebhookDao.Event(event,requestId,target.id(),target.version(),resource,run.button(),unique.size(),
                "PENDING",envelope,transport.keyId(),run.revision(),RequestUtil.getRequestUserId()));
        return requestId;
    }

    /**
     * 在两次原请求会话复核之间读取版本，避免撤权后误用新版本投递旧请求。
     * @param event 发件箱主键
     * @param body 按授权裁剪后的正文
     * @return 包含身份代次与正文的密文
     * @throws Exception 授权或密封异常由调用者记为拒绝，不保存明文
     */
    private String envelope(long event, byte[] body) throws Exception {
        // 复核应用版本和专用账号，以便队列投递前再次比对。
        RequestUtil.verifyCurrentSession();
        Long account = RequestUtil.getOpenAccount();
        Integer appVersion = account == null ? null : dao.applicationVersion(account);
        require(account == null || appVersion != null);
        // 单独记录实际操作人员的权限代次，代办人也能单独撤权。
        var snapshot = new Snapshot(account, account == null ? null : redis.getOrInitLoginGeneration(account),
                redis.getOrInitLoginGeneration(RequestUtil.getRequestUserId()), appVersion, body);
        RequestUtil.verifyCurrentSession();
        return transport.seal("event:" + event, JSON.writeValueAsBytes(snapshot));
    }

    /**
     * 识别显式来源标记及直接复用事件号的开放回写。
     * @param request 已认证的开放请求
     * @return 已经完成一次投递链路时为真，禁止二次广播
     */
    private boolean returned(HttpServletRequest request) {
        // 回写可使用新的请求编号，但必须透传原通知来源标记。
        if (request.getHeader("X-Webhook-Origin") != null) return true;
        // 直接复用事件号的调用也要去重，非 UUID 编号不必访问队列表。
        String requestId = request.getHeader("X-Request-Id");
        return requestId != null && requestId.length() == 36 && dao.issued(requestId.toLowerCase(Locale.ROOT));
    }

    /**
     * 步骤一 -> 按实际更正的模块查找独立配置 -> 步骤二 -> 对原来源应用单独核验并密封入队。
     * @param edit 管理端事务提交后的一次性更正标记
     * @param request 本地 MVC 请求，仅用于防止回写循环
     */
    void localSuccess(LocalEdit edit, HttpServletRequest request) {
        // 本地操作人应有发送权，不能把应用主动调用或回传标记作为新的本地操作。
        if (RequestUtil.getOpenAccount() != null || !granted("system:webhook:send")
                || !granted("system:externalRecord:edit") || returned(request)) return;
        var resource = WebhookOperations.localResource(edit.kind());
        var local = operations.localCatalog().get(resource);
        if (local == null || !WebhookOperations.permitted(local.detail())) return;
        var targets = dao.subscriptions(resource);
        if (targets.isEmpty()) return;
        // 原单已提交。无接收应用、其他应用、撤权或异常均不会生成可投递事件。
        var occurred = Instant.now().toString();
        for (var target : targets) {
            try {
                if (target.disabled() || !resource.equals(target.resource())) continue;
                var source = secret(target);
                if (!local.key().equals(source.operation()) || source.allowOpen() || !source.mapping().isEmpty()
                        || !edit.appId().equals(source.sourceAppId())) continue;
                // 复核本地会话和来源应用的独立可见性，事件绑定原订阅及其版本。
                RequestUtil.verifyCurrentSession();
                var authority = localAccess.authorize(local, source.sourceAppId(), edit, RequestUtil.getRequestUserId());
                if (authority == null) continue;
                var notice = new Notice(UUID.randomUUID().toString(), local.key(), occurred, List.of(edit.id().toString()));
                long event = ids.nextLongId();
                var snapshot = new LocalEnvelope(target.id(), target.version(), authority, notice);
                var sealed = transport.seal("event:" + event, JSON.writeValueAsBytes(snapshot));
                RequestUtil.verifyCurrentSession();
                // 核验双方身份期间若订阅已停用或被编辑，不把旧配置放入发件箱。
                if (!target.equals(dao.get(target.id()))) continue;
                dao.enqueue(new WebhookDao.Event(event, notice.requestId(), target.id(), target.version(), resource,
                        "operation", 1, "PENDING", sealed, transport.keyId(), 0, authority.actor()));
            } catch (Exception unavailable) {
                // 不泄露应用、业务主键、地址、字段或异常原文。
                log.warn("本地更正通知入队失败，资源 {}", resource);
            }
        }
    }

    /**
     * 步骤一 -> 比对密封快照和发件箱 -> 步骤二 -> 再验双方实时授权及记录版本 -> 步骤三 -> 只传固定元数据。
     * @param event 原子领取的本地事件
     * @param config 当前启用的订阅
     * @param source 绑定来源应用的密封配置
     * @return 授权、版本或来源失效时取消，否则使用现有一次性 HTTPS 投递结果
     * @throws Exception 密封校验、解析和传输异常由投递器统一清理，无自动重试
     */
    private String deliverLocal(WebhookDao.Event event, WebhookDao.Config config, Secret source) throws Exception {
        // 与普通开放写入通知隔离，不能借用现存动作策略或其他接收地址。
        var local = operations.localCatalog().get(event.resource());
        if (local == null || event.revision() != 0 || event.count() != 1 || !"operation".equals(event.button())
                || !local.key().equals(source.operation()) || source.allowOpen() || !source.mapping().isEmpty()) return "CANCELLED";
        var snapshot = JSON.readValue(transport.open("event:" + event.id(), event.envelope()), LocalEnvelope.class);
        var authority = snapshot.authority();
        var notice = snapshot.notice();
        // 发件箱字段只是索引，不能替换已密封的订阅、操作人、事件号或记录。
        if (!event.hookId().equals(snapshot.hook()) || event.hookVersion() != snapshot.version()
                || !event.actor().equals(authority.actor()) || !event.requestId().equals(notice.requestId())
                || !local.key().equals(notice.operation()) || authority.edit() == null
                || !List.of(authority.edit().id().toString()).equals(notice.ids())) return "CANCELLED";
        var current = localAccess.authorize(local, source.sourceAppId(), authority.edit(), authority.actor());
        // 双方代次、应用版本及订阅均保持一致才交给原有 HTTPS 传输，不把校验依据传给接收方。
        if (!authority.equals(current) || !config.equals(dao.get(event.hookId()))) return "CANCELLED";
        return transport.post(source.address(), source.headers(), event.requestId(), JSON.writeValueAsBytes(notice));
    }

    /**
     * 在业务成功后分发独立订阅，按配置分别入队，发送失败不得回滚原单或阻断其他接收方。
     * @param route 服务端已解析的写动作
     * @param records 业务结果中的安全主键，无稳定标识时为空
     * @param request 当前请求，仅检查来源和防回环标记
     */
    void operationSuccess(OpenRoutes.Route route, List<String> records, HttpServletRequest request) {
        // 逐个动作复核权限。外部请求还需要唯一且明确的通知标记及原始接口的应用授权。
        if (!granted("system:webhook:send") || !WebhookOperations.permitted(route)) return;
        boolean open = RequestUtil.getOpenAccount() != null;
        if (open && (!Collections.list(request.getHeaders("X-Webhook-Notify")).equals(List.of("1"))
                || returned(request))) return;
        // 无订阅不触发密钥读取、远程验证或配置解密。
        String resource = WebhookOperations.resource(route.key());
        var targets = dao.subscriptions(resource);
        if (targets.isEmpty()) return;
        // 每个接收方分配不同事件号，以同一动作时间标记成功时刻。
        String occurredAt = Instant.now().toString();
        for (var target : targets) {
            try {
                // 地址与配置不写入日志，不向其他订阅泄露失败接收方。
                queue(target, route, new Notice(UUID.randomUUID().toString(), route.key(), occurredAt, records), open);
            } catch (RuntimeException unavailable) {
                log.warn("业务订阅入队失败，资源 {}", resource);
            }
        }
    }

    /**
     * 配置与动作绑定必须一致。未开启外部来源直接跳过，核验失败仅记拒绝摘要。
     * @param target 已启用的配置
     * @param route 当前写操作
     * @param notice 固定元数据
     * @param open 是否经开放网关执行
     */
    private void queue(WebhookDao.Config target, OpenRoutes.Route route, Notice notice, boolean open) {
        // 密封用途与主键绑定，未使用的编号不会形成事件记录。
        long id = ids.nextLongId();
        String encrypted = null;
        try {
            // 复核密封的操作键和应用路由，不能把一个模块的订阅指向另一模块。
            var config = secret(target);
            require(route.key().equals(config.operation()));
            if (open && !config.allowOpen()) return;
            RequestUtil.requireOpenRoute(route.key());
            encrypted = envelope(id, JSON.writeValueAsBytes(notice));
        } catch (Exception unavailable) {
            // 失败摘要不含原始异常、记录标识和密钥信息。
            log.warn("业务订阅核验失败，资源 {}", target.resource());
        }
        // 订阅不依赖页面版本，固定使用零。配置有任何变动仍按原版本条件取消。
        dao.enqueue(new WebhookDao.Event(id, notice.requestId(), target.id(), target.version(), target.resource(),
                "operation", notice.ids().size(), encrypted == null ? "REJECTED" : "PENDING", encrypted,
                transport.keyId(), 0, RequestUtil.getRequestUserId()));
    }

    /**
     * 领取后再次确认通知来源。页面检查发布版本，独立订阅检查当前路由及密封的来源策略。
     * @param event 已原子领取的事件
     * @param secret 当前版本的密封配置
     * @param snapshot 事件身份和密封正文
     * @return 来源和订阅均未失效时允许继续认证
     */
    private boolean current(WebhookDao.Event event, Secret secret, Snapshot snapshot) {
        // 页面沿用已有发布版本检查，禁止独立操作配置混入。
        if (!operation(event.resource())) return secret.operation() == null
                && decode(layouts.current(event.resource())).revision() == event.revision();
        // 下架、改名导致操作键变化或者撤销外部来源，都不再投递。
        var route = operations.catalog().get(event.resource());
        return event.revision() == 0 && route != null && route.key().equals(secret.operation())
                && (snapshot.account() == null || secret.allowOpen());
    }

    /** 原子领取 -> 核对配置和业务来源未撤销 -> 一次投递后清除正文，超时状态不自动重试。 */
    @Scheduled(fixedDelay=4000,initialDelay=12000)
    public void dispatch(){
        dao.expire();
        for(long id:dao.pending(transport.keyId())){
            if(dao.claim(id)!=1)continue;
            String result="CANCELLED";
            try{
                var event=dao.event(id);
                if(event==null)continue;
                var config=dao.get(event.hookId());
                if(config!=null && !config.disabled() && config.version()==event.hookVersion() && config.resource().equals(event.resource())){
                    var secret=secret(config);
                    if (secret.sourceAppId() != null) {
                        // 本地更正的接收者与操作者是不同的独立身份。
                        result = deliverLocal(event, config, secret);
                    } else {
                        var snapshot=JSON.readValue(transport.open("event:"+id,event.envelope()),Snapshot.class);
                        // 管理端只校验原操作者。开放请求还须复核应用账号和授权版本，旧消息缺少版本时取消。
                        if(current(event,secret,snapshot) && snapshot.actorGeneration().equals(redis.getOrInitLoginGeneration(event.actor())) &&
                                (snapshot.account()==null || snapshot.appVersion()!=null
                                        && snapshot.accountGeneration().equals(redis.getOrInitLoginGeneration(snapshot.account()))
                                        && snapshot.appVersion().equals(dao.applicationVersion(snapshot.account())))){
                            result=transport.post(secret.address(),secret.headers(),event.requestId(),snapshot.body());
                        }
                    }
                }
            }catch(java.net.SocketTimeoutException timeout){result="TIMEOUT";}
            catch(Exception error){result="FAILED";}
            dao.finish(id,result);
        }
    }
}

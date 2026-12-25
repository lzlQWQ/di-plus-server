package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.dict.manager.DictManager;
import com.diluxue.diplus.base.module.support.dict.service.DictService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static com.diluxue.diplus.boot.module.system.design.PageDesignDao.Choice;

/** 设计定义全公司共享。档案值只能经所属档案范围、操作和版本校验后读写。 */
@Service
@lombok.extern.slf4j.Slf4j
@RequiredArgsConstructor
public class PageDesignService implements DictService.ReferenceGuard {
    public enum Kind { SINGLE, MULTI, TEXT, NUMBER, DATE }
    public record Field(String code, String name, Kind kind, String dictionary, String anchor,
                        boolean searchable, boolean inList, boolean active) {
        boolean choice() { return kind == Kind.SINGLE || kind == Kind.MULTI; }
    }
    public record Action(String trigger, String label, String target) {}
    public record Layout(List<Field> fields, List<Action> actions, Appearance appearance) {}
    public record Publication(int revision, List<Field> fields, List<Action> actions, Appearance appearance) {}
    public record Visible(Field field, boolean create, boolean edit, List<Choice> options) {}
    public record Schema(int revision, List<Visible> fields, List<String> buttons, Appearance appearance) {}
    public record Designer(Publication page, List<Choice> dictionaries, Set<String> targets,
                           List<Map<String,Object>> events) {}
    public record Filter(String code, List<String> values, boolean partial) {}
    private static final Map<String,String> PREFIX = new LinkedHashMap<>();
    private static final Map<String,String> TITLES = new LinkedHashMap<>();
    static {
        for (var module : PageModule.values()) {
            if (module.projection()) continue;
            PREFIX.put(module.name(),module.prefix);
            TITLES.put(module.name(),module.title);
        }
    }
    public record Appearance(List<String> order,List<String> hidden,List<String> formHidden,List<String> buttons) {
        static Appearance safe(Appearance input) {
            if (input==null) return new Appearance(List.of(),List.of(),List.of(),List.of());
            for (var list : Arrays.asList(input.order,input.hidden,input.formHidden,input.buttons)) {
                check(list!=null && list.size()<=500 && list.stream().allMatch(s -> s!=null && !s.isBlank() && s.length()<=100)
                        && list.stream().distinct().count()==list.size(),"页面设置包含重复或无效项");
            }
            return input;
        }
    }
    private static final Set<String> PRODUCT_ANCHORS = Set.of(
            "code", "name", "categoryId", "styleId", "sizeGroupId",
            "unitId", "setFlag", "splitBrandFlag", "productYear", "seasonId",
            "seriesId", "waveId", "genderId", "theme", "sampleStageId",
            "tagPrice", "outPrice", "costPrice", "processingPrice", "developmentPrice",
            "bulkPrice", "designNo", "designer", "designDescription", "nameEn",
            "nameTw", "nameVi", "nameJa", "productionType", "productionMinutes",
            "technologistId", "markerMakerId", "patternMakerId", "draftsmanId", "fabricSeriesId",
            "composition1", "composition2", "composition3", "washing", "executionStandard",
            "safetyCategory", "referenceUrl", "description", "remark");
    private static final Set<String> MATERIAL_ANCHORS = Set.of(
            "code", "name", "categoryId", "composition", "gramWeight",
            "fabricWidth", "colors", "purchaseUnitId", "processUnitId", "shrinkWarp",
            "shrinkWeft", "lossRate", "supplierName", "supplierCode", "costPrice",
            "purchasePrice", "netPrice", "minOrder", "leadDays", "safetyStock",
            "imageIds", "attachmentIds", "remark");
    private static final String CACHE = PageDesignService.class.getName();
    private final PageDesignDao dao;
    private final FieldAccess access;
    private final SnowflakeIdGenerator ids;
    private final PageNotifications notifications;
    // 只编码服务端固定结构和字符串数组，不继承外部多态或权限序列化配置。
    private static final ObjectMapper JSON = new ObjectMapper();

    @PostConstruct
    void register() {
        access.setExtensionDefinitions(this::definitions);
    }

    static void require(boolean ok) {
        if (!ok) throw new BusinessException(UserErrorCode.NO_PERMISSION);
    }

    static void check(boolean ok, String message) {
        if (!ok) throw new BusinessException(UserErrorCode.PARAM_ERROR,message);
    }

    static boolean administrator() {
        var user = RequestUtil.getRequestUser();
        return user != null && Boolean.TRUE.equals(user.getAdministratorFlag());
    }

    static boolean allowed(String resource, String op) {
        if (!PREFIX.containsKey(resource)) return false;
        return granted(PREFIX.get(resource)+op);
    }

    static boolean granted(String permission) {
        if (administrator()) return true;
        var grants = RequestUtil.getUserPermission();
        return grants != null && grants.getPermissionList() != null
                && grants.getPermissionList().contains(permission);
    }

    private static Publication decode(PageDesignDao.Page row) {
        try {
            Layout value = JSON.readValue(row.layout(),Layout.class);
            return new Publication(row.revision(),value.fields(),value.actions(),Appearance.safe(value.appearance()));
        } catch (Exception ex) {
            throw new IllegalStateException("无法读取已发布页面",ex);
        }
    }

    /** 仅在一次请求内复用定义，避免逐字段查库或跨实例保留旧授权。 */
    @SuppressWarnings("unchecked")
    private Map<String,Publication> pages() {
        var ctx = RequestContextHolder.getRequestAttributes();
        if (ctx != null && ctx.getAttribute(CACHE,RequestAttributes.SCOPE_REQUEST) instanceof Map<?,?> cached) {
            return (Map<String,Publication>) cached;
        }
        Map<String,Publication> result = new LinkedHashMap<>();
        for (var row : dao.pages()) result.put(row.resource(),decode(row));
        if (ctx != null) ctx.setAttribute(CACHE,result,RequestAttributes.SCOPE_REQUEST);
        return result;
    }

    private List<FieldAccess.Definition> definitions() {
        List<FieldAccess.Definition> defs = new ArrayList<>();
        pages().forEach((resource,page) -> {
            for (var field : page.fields()) {
                // 沿用现有查看/修改矩阵。新增单独成项，避免授予修改时隐式放开新增。
                defs.add(new FieldAccess.Definition(resource,TITLES.get(resource),field.code(),field.name()+" · 动态",true));
                defs.add(new FieldAccess.Definition(resource,TITLES.get(resource),field.code()+"_new",field.name()+" · 新增填写",true));
            }
        });
        return defs;
    }

    public Designer design(String resource) {
        require(administrator() && PREFIX.containsKey(resource));
        return new Designer(pages().get(resource), dictionaries(), notifications.targets(), dao.recent(resource));
    }

    private List<Choice> dictionaries() {
        return dao.dictionaries().stream().filter(c -> !DictManager.isIsolatedDictCode(c.code())).toList();
    }

    /** 原子发布。已有类型、来源和永久键不可变，移除只能停用。 */
    @Transactional(rollbackFor = Exception.class)
    public void publish(String resource, Publication input) {
        require(administrator() && PREFIX.containsKey(resource));
        check(input != null && input.fields()!=null && input.fields().size()<=100 && input.actions()!=null
                && (PageModule.valueOf(resource).original() || input.actions().isEmpty()) && input.actions().size()<=24,"字段或动作数量不正确");
        var before = pages().get(resource);
        check(input.revision()==before.revision(),"页面已更新，请重新打开设计");
        var available = dictionaries().stream().map(Choice::code).toList();
        Map<String,Field> previous = new HashMap<>();
        before.fields().forEach(f -> previous.put(f.code(),f));
        var names = new HashSet<String>();
        List<Field> fields = new ArrayList<>();
        for (Field f : input.fields()) {
            check(f!=null && f.name()!=null && !f.name().isBlank() && f.name().length()<=32 && f.kind()!=null
                    && names.add(f.name().strip()) && f.anchor()!=null && ("productItem".equals(resource) ? PRODUCT_ANCHORS : PageModule.valueOf(resource).original() ? MATERIAL_ANCHORS : Set.of("record")).contains(f.anchor()),
                    "请检查字段名称、位置、类型及重名");
            if (f.active() || f.code()==null || f.code().isBlank()) {
                check(f.choice() ? f.dictionary()!=null && available.contains(f.dictionary()) : f.dictionary()==null,"请选择有效字典");
            }
            String code = f.code();
            if (code==null || code.isBlank()) {
                code = "ext_"+ids.nextLongId();
            } else {
                var old = previous.remove(code);
                check(old!=null && old.kind()==f.kind() && Objects.equals(old.dictionary(),f.dictionary()),"不可替换已有字段的类型或字典");
            }
            fields.add(new Field(code,f.name().strip(),f.kind(),f.dictionary(),f.anchor(),f.searchable(),f.inList(),f.active()));
        }
        check(previous.isEmpty(),"请停用不再使用的字段，不能删除历史定义");
        var triggers = new HashSet<String>();
        for (var action : input.actions()) {
            check(action!=null && action.trigger()!=null && triggers.add(action.trigger())
                    && notifications.supported(resource,action.trigger()) && action.target()!=null
                    && notifications.targets().contains(action.target()),"动作不可用、重复或目标未配置");
            check(action.label()!=null && !action.label().isBlank() && action.label().length()<=24,"请填写按钮名称");
        }
        RequestUtil.verifyCurrentSession();
        String layout;
        try {
            layout = JSON.writeValueAsString(new Layout(fields,input.actions(),input.appearance()==null ? before.appearance() : Appearance.safe(input.appearance())));
        } catch (Exception ex) {
            throw new IllegalStateException("页面配置序列化失败",ex);
        }
        check(dao.publish(resource,input.revision(),layout,RequestUtil.getRequestUserId())==1,"页面已被其他人更新，请重新打开");
    }

    /** 由原控制器在操作成功后调用，无外发授权时不产生事件。 */
    public void notifySuccess(String resource, String trigger, List<Long> records) {
        try {
            if (!allowed(resource,"webhook")) return;
            pages().get(resource).actions().stream().filter(a -> a.trigger().equals(trigger))
                    .findFirst().ifPresent(a -> notifications.enqueue(resource,a,records));
        } catch (RuntimeException error) {
            // 业务事务已提交，附加通知异常不得诱发用户重试新建等主操作。
            log.warn("页面通知未入队，资源 {} 动作 {} 原因 {}",resource,trigger,error.getClass().getSimpleName());
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void manual(String resource, Long id, int revision) {
        require(allowed(resource,"query") && allowed(resource,"webhook"));
        var page = decode(dao.current(resource));
        check(page.revision()==revision,"页面已变更，请刷新后重试");
        var action = page.actions().stream().filter(a -> a.trigger().equals("manual"))
                .findFirst().orElseThrow(() -> new BusinessException(UserErrorCode.NO_PERMISSION));
        RequestUtil.verifyCurrentSession();
        notifications.enqueue(resource,action,List.of(id));
    }

    public Schema schema(String resource) {
        require(allowed(resource,"query") || allowed(resource,"add") || allowed(resource,"create"));
        var page = pages().get(resource);
        var result = new ArrayList<Visible>();
        Map<String,List<Choice>> options = new HashMap<>();
        for (var f : page.fields()) {
            if (!visible(resource,f)) continue;
            var values = f.choice() ? options.computeIfAbsent(f.dictionary(),code -> dao.choices(code,false)) : List.<Choice>of();
            result.add(new Visible(f,access.canEdit(resource,f.code()+"_new"),access.canEdit(resource,f.code()),values));
        }
        return new Schema(page.revision(),result,allowed(resource,"webhook") && allowed(resource,"query")
                ? page.actions().stream().filter(a -> "manual".equals(a.trigger())).map(Action::label).toList() : List.of(),page.appearance());
    }

    private boolean visible(String resource, Field field) {
        return field.active() && access.canView(resource,field.code());
    }

    public interface Row {
        Long getId();
        void setExtensions(Map<String,List<String>> values);
    }

    /** 主档服务只传本页可见主键，无权字段不查询、不回传。 */
    public void fill(String resource, List<? extends Row> rows) {
        if (rows.isEmpty()) return;
        List<String> codes = pages().get(resource).fields().stream().filter(f -> visible(resource,f)).map(Field::code).toList();
        if (codes.isEmpty()) return;
        var data = read(resource,rows.stream().map(Row::getId).toList(),codes);
        rows.forEach(r -> r.setExtensions(data.getOrDefault(r.getId(),Map.of())));
    }

    private Map<Long,Map<String,List<String>>> read(String resource, List<Long> records, Collection<String> codes) {
        Map<Long,Map<String,List<String>>> result = new HashMap<>();
        for (var cell : dao.cells(resource,records,codes)) {
            result.computeIfAbsent(cell.recordId(),key -> new LinkedHashMap<>())
                    .computeIfAbsent(cell.fieldCode(),key -> new ArrayList<>()).add(cell.storedValue());
        }
        return result;
    }

    /** 主档事务内增量保存，缺键保留原值，空数组明确清空。 */
    public boolean save(String resource, Long record, Map<String,List<String>> patch, boolean create) {
        if (patch==null || patch.isEmpty()) return false;
        check(patch.size()<=100,"字段过多");
        var layout = decode(dao.current(resource));
        var old = read(resource,List.of(record),patch.keySet()).getOrDefault(record,Map.of());
        boolean changed = false;
        for (var entry : patch.entrySet()) {
            var f = field(resource,layout,entry.getKey());
            require(access.canEdit(resource,f.code()+(create ? "_new" : "")));
            var values = normalize(f,entry.getValue(),false);
            if (values.equals(old.getOrDefault(f.code(),List.of()))) continue;
            dao.clear(resource,record,f.code());
            for (int i=0; i<values.size(); i++) {
                dao.store(ids.nextLongId(),resource,record,f.code(),i,values.get(i),RequestUtil.getRequestUserId());
            }
            changed = true;
        }
        return changed;
    }

    private Field field(String resource, Publication layout, String code) {
        return layout.fields().stream().filter(f -> f.code().equals(code) && visible(resource,f))
                .findFirst().orElseThrow(() -> new BusinessException(UserErrorCode.NO_PERMISSION));
    }

    static String canonical(Kind kind, String text) {
        check(text!=null && !text.isBlank() && text.length()<=500,"动态字段值为空或长度超过 500");
        var value = text.strip();
        if (kind==Kind.NUMBER) {
            check(value.matches("-?[0-9]{1,20}([.][0-9]{1,12})?"),"数值最多 20 位整数和 12 位小数");
            return new BigDecimal(value).stripTrailingZeros().toPlainString();
        }
        if (kind==Kind.DATE) {
            try {
                check(value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"),"请填写有效日期");
                return LocalDate.parse(value).toString();
            } catch (java.time.DateTimeException ex) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR,"请填写有效日期");
            }
        }
        return value;
    }

    private List<String> normalize(Field f, List<String> raw, boolean filter) {
        check(raw!=null && raw.size()<=(f.kind()==Kind.MULTI || filter && f.choice() ? 100 : 1),"字段值数量不正确");
        var values = raw.stream().map(v -> canonical(f.kind(),v)).distinct().toList();
        if (f.choice() && !values.isEmpty()) {
            var valid = dao.choices(f.dictionary(),!filter).stream().map(Choice::id).toList();
            check(valid.containsAll(values),"字典选项已失效或不属于绑定字典");
        }
        return values;
    }

    public List<Filter> filters(String resource, String raw) {
        if (raw==null || raw.isBlank()) return List.of();
        check(raw.length()<=6000,"筛选条件过长");
        Map<String,List<String>> map;
        try {
            map = JSON.readValue(raw,new TypeReference<>() {});
        } catch (Exception ex) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR,"动态筛选格式错误");
        }
        check(map!=null && map.size()<=20,"最多同时筛选 20 个字段");
        List<Filter> filters = new ArrayList<>();
        for (var entry : map.entrySet()) {
            var f = field(resource,pages().get(resource),entry.getKey());
            require(f.searchable());
            var values = normalize(f,entry.getValue(),true);
            check(!values.isEmpty(),"请填写筛选值");
            filters.add(new Filter(f.code(),values,f.kind()==Kind.TEXT));
        }
        return filters;
    }

    @Override
    public void checkRemoval(String code, Long optionId) {
        pages().forEach((resource,page) -> page.fields().forEach(field -> {
            if (field.choice() && field.dictionary().equals(code)) {
                check(optionId!=null && !dao.used(resource,field.code(),optionId.toString()),"页面动态字段仍引用该字典或选项");
            }
        }));
    }
}

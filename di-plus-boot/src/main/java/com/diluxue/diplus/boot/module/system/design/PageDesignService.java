package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.boot.module.business.stock.incoming.domain.entity.IncomingEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.dict.manager.DictManager;
import com.diluxue.diplus.base.module.support.dict.service.DictService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationRegistry;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.personnel.service.EmployeeSkillAccess;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeKind;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemTechService;
import com.diluxue.diplus.boot.module.business.srm.bid.service.SrmBidService;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionSource;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionType;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import com.diluxue.diplus.boot.module.business.material.technique.constant.MaterialTechniqueKind;
import java.util.*;
import java.util.stream.Collectors;
import java.util.function.Function;
import java.util.function.Predicate;

import static com.diluxue.diplus.boot.module.system.design.PageDesignDao.Choice;

/** 设计定义全公司共享。档案值只能经所属档案范围、操作和版本校验后读写。 */
@Service
@lombok.extern.slf4j.Slf4j
@RequiredArgsConstructor
public class PageDesignService implements DictService.ReferenceGuard {
    /** 公司人员默认条件只保存这个占位符，实际筛选时再按执行身份解析。 */
    private static final String SELF_FILTER = "@me";

    /** 受控公司参数加入同一权限目录，不能由页面设计创建或变更执行逻辑。 */
    @Autowired
    private ObjectProvider<AutomationRegistry> automationRegistry;
    /** 绑定统一审计事件队列，不接收业务调用方传入的审计策略。 */
    @Autowired
    private PageExtensionAudit extensionAudit;
    public enum Kind { SINGLE, MULTI, TEXT, NUMBER, DATE, USER, USERS }
    public record Field(String code, String name, Kind kind, String dictionary, String anchor,
                        boolean searchable, boolean inList, boolean active, boolean required, Boolean serverValidate,
                        FieldRule rule) {
        public Field(String code, String name, Kind kind, String dictionary, String anchor,
                     boolean searchable, boolean inList, boolean active, boolean required, Boolean serverValidate) {
            this(code,name,kind,dictionary,anchor,searchable,inList,active,required,serverValidate,null);
        }
        public Field {
            // 兼容历史发布配置，缺少校验开关时默认同步在服务端校验。
            serverValidate = !Boolean.FALSE.equals(serverValidate);
        }
        public boolean detail() { return anchor != null && anchor.startsWith("rows."); }
        String section() { return detail() ? anchor.substring(5) : ""; }
        String title(String resource) {
            return detail() ? DetailColumn.sections(resource).get(section()) + " · " + name : name;
        }
        boolean person() { return kind == Kind.USER || kind == Kind.USERS; }
        boolean multiple() { return kind == Kind.MULTI || kind == Kind.USERS; }
        boolean choice() { return kind == Kind.SINGLE || kind == Kind.MULTI || person(); }
        boolean enforced() { return active && required && serverValidate; }
    }
    public record Action(String trigger, String label, String target) {}
    public record Layout(List<Field> fields, List<Action> actions, Appearance appearance) {}
    public record Publication(int revision, List<Field> fields, List<Action> actions, Appearance appearance, Set<String> removed) {
        public Publication(int revision, List<Field> fields, List<Action> actions, Appearance appearance) {
            this(revision, fields, actions, appearance, Set.of());
        }
        public Publication {
            if (removed == null) removed = Set.of();
        }
    }
    public record Visible(Field field, boolean create, boolean edit, List<Choice> options) {}
    public record Schema(int revision, List<Visible> fields, List<String> buttons, Appearance appearance,List<Visible> staffFilters) {
        public Schema(int revision,List<Visible> fields,List<String> buttons,Appearance appearance) {
            this(revision,fields,buttons,appearance,List.of());
        }
    }
    public record Candidate(String value, String label, Kind ruleKind) {}
    public record Designer(Publication page, List<Choice> dictionaries, Set<String> targets,
                           List<Map<String,Object>> events, List<Candidate> requiredCandidates, List<String> usedFields) {}
    /**
     * 已按字段权限、员工范围与选项有效性校验的动态筛选条件。
     *
     * @param code 服务端字段编码，客户端不能借别名指定未发布字段
     * @param values 已规范化且核对过可见选项或员工目录的筛选值
     * @param partial 是否按文本子串包含匹配，仅文本字段为 true
     * @param sameRow 必须落在同一条明细行上的追加条件，每项保留各自的员工姓名范围
     * @param setSection 套装子款或对照分组标识，仅按服务端已发布列位置计算
     * @param peopleScope 多人人员字段的员工姓名数据范围，仅服务端从员工目录解析写入，禁止经 JSON 外部传入或输出
     */
    public record Filter(String code, List<String> values, boolean partial, List<Filter> sameRow, String setSection,
                         @JsonIgnore ResolvedDataScope peopleScope) {
        /**
         * 构造带套装分组标识的单条筛选条件，非多人字段不附加员工范围。
         *
         * 执行流程：步骤一 -> 将员工姓名范围置空并委托规范构造器固定筛选值。
         *
         * @param code 字段编码
         * @param values 筛选值列表
         * @param partial 是否子串匹配
         * @param sameRow 同一明细行的追加条件
         * @param setSection 套装分组标识
         */
        public Filter(String code, List<String> values, boolean partial, List<Filter> sameRow, String setSection) {
            this(code,values,partial,sameRow,setSection,null);
        }

        /**
         * 构造同一明细行组合筛选条件，不设置套装分组标识。
         *
         * 执行流程：步骤一 -> 将套装分组标识置空并委托带分组的构造器。
         *
         * @param code 字段编码
         * @param values 筛选值列表
         * @param partial 是否子串匹配
         * @param sameRow 同一明细行的追加条件
         */
        public Filter(String code, List<String> values, boolean partial, List<Filter> sameRow) {
            this(code,values,partial,sameRow,null);
        }

        public boolean applyStaff(com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<?> wrapper) {
            if (!code.startsWith("person_")) return false;
            var slots=new StringJoiner(",");
            for(int i=0;i<values.size();i++) slots.add("{"+i+"}");
            String predicate=com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations
                    .personCondition(code.substring(7),slots.toString());
            wrapper.and(g->g.apply(predicate,values.toArray()));
            return true;
        }

        /**
         * 构造仅含主条件的筛选条件，不附加同行条件与套装分组。
         *
         * 执行流程：步骤一 -> 将同一明细行条件置为空列表并委托带同行条件的构造器。
         *
         * @param code 字段编码
         * @param values 筛选值列表
         * @param partial 是否子串匹配
         */
        public Filter(String code, List<String> values, boolean partial) {
            this(code, values, partial, List.of());
        }

        /**
         * 多人查询仍按任一选中人命中，但要求所命中的那一格内每个成员均在当前员工姓名范围内。与员工目录 readableStaff 保持同一口径。
         * 别名只用于固定的主条件和同一明细行条件，人员范围标识和部门标识全部通过占位符参数绑定，不拼接业务值。
         * CAST 显式声明 COLLATE utf8mb4_0900_as_cs，避免连接默认排序规则与表列排序规则不同导致比较报错。
         *
         * 执行流程：步骤一 -> 员工范围为空（非多人字段）时返回空串 -> 步骤二 -> 拼接按四元组定位同一格成员的员工反连接子查询
         * -> 步骤三 -> 按员工范围类型分支处理：ALL 不追加条件；SELF 绑定本人标识；DEPARTMENTS 绑定部门集合；
         * SELF_OR_DEPARTMENTS 先绑定本人标识再绑定部门集合；NONE 或 WAREHOUSES 返回整条件恒假片段使筛选不命中
         * -> 步骤四 -> 各可见性分支汇合拼接同资源、同记录、同行、同字段关联条件并返回片段。
         *
         * @param args 按占位符序号顺序接收绑定值的参数列表，本方法追加的参数位置与 args 当前长度一致
         * @param sameDetail 是否作为同一明细行的追加条件：true 关联 rv 别名，false 关联 pv 别名
         * @return 以 AND 开头的参数化可见性条件；无人员范围时返回空串，范围不可见人员时返回 AND 1=0
         */
        private String visiblePeopleCell(List<Object> args, boolean sameDetail) {
            // 非多人人员筛选没有员工范围，不追加任何子查询以保持原单选、字典和固定人员筛选 SQL 不变
            if (peopleScope == null) return "";
            // 反连接子查询外层关联别名，限定死为 pv 或 rv 两个固定内部标识，客户端无法指定
            String cell = sameDetail ? "rv" : "pv";
            // 累积同格成员反连接 SQL：员工须未删除、未停用、姓名非空白且非开放服务身份，deleted=0 等员工条件放在 LEFT JOIN 的 ON 中
            StringBuilder sql = new StringBuilder(" AND NOT EXISTS (SELECT 1 FROM support_page_value peer")
                    .append(" LEFT JOIN `user` staff ON staff.id=CAST(peer.stored_value AS UNSIGNED)")
                    .append(" AND CAST(staff.id AS CHAR) COLLATE utf8mb4_0900_as_cs=peer.stored_value AND staff.deleted=0 AND staff.disabled_flag=0")
                    .append(" AND TRIM(staff.real_name)!='' AND (staff.user_uid IS NULL OR staff.user_uid NOT LIKE 'open:%')");
            // 按员工姓名范围分支生成绑定条件，部门集合由 ResolvedDataScope 构造契约保证非空且去重
            switch (peopleScope.kind()) {
                case ALL -> { }
                case SELF -> {
                    // 仅本人姓名范围时只绑定当前员工标识，子查询中其他成员将无法关联到 staff 而触发整格排除
                    sql.append(" AND staff.id={").append(args.size()).append("}");
                    args.add(peopleScope.userId());
                }
                case DEPARTMENTS, SELF_OR_DEPARTMENTS -> {
                    sql.append(" AND (");
                    // 本人与部门并存范围额外绑定本人标识并做 OR 汇合，括号保证 OR 只作用于员工范围本身
                    if (peopleScope.kind()==ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS) {
                        sql.append("staff.id={").append(args.size()).append("} OR ");
                        args.add(peopleScope.userId());
                    }
                    // 部门标识占位符列表，数量与员工范围中的授权部门集合一一对应
                    var slots = new StringJoiner(",");
                    // 逐个部门标识生成连续序号占位符并同步追加到绑定列表，不拼接部门值本身
                    for (Long department : peopleScope.departmentIds()) {
                        slots.add("{" + args.size() + "}");
                        args.add(department);
                    }
                    sql.append("staff.department_id IN (").append(slots).append("))");
                }
                // NONE 或仓库范围不能作为员工姓名范围使用，直接令本筛选不命中任何记录
                default -> { return " AND 1=0"; }
            }
            // 汇合分支后补齐四元组关联条件与 staff.id IS NULL 反连接判定，确保只统计本格内的失权成员
            return sql.append(" WHERE peer.resource_code=").append(cell).append(".resource_code")
                    .append(" AND peer.record_id=").append(cell).append(".record_id")
                    .append(" AND peer.row_id=").append(cell).append(".row_id")
                    .append(" AND peer.field_code=").append(cell).append(".field_code AND staff.id IS NULL)").toString();
        }

        /**
         * 同表条件必须在同一条实际明细上成立，且每个多人人员条件所在格的所有成员均可见。只生成参数占位符序号，不拼接业务值。
         *
         * 执行流程：步骤一 -> 生成外层 pv 条件的整格人员可见片段并绑定其范围参数 -> 步骤二 -> 遍历同一明细行追加条件，
         * 先绑定字段编码与筛选值占位符，再追加该字段以 rv 关联的整格人员可见片段 -> 步骤三 -> 全部同行条件拼完后汇合返回。
         *
         * @param args 按顺序累积绑定值的参数列表，占位符序号等于追加前的列表长度
         * @return 以 AND 开头或空串的同行组合及人员整格可见性 SQL 片段
         */
        public String correlatedConditions(List<Object> args) {
            // 累积主条件 pv 的整格可见性片段及后续同行 rv 条件，主条件的人员范围参数先按序入列
            StringBuilder sql = new StringBuilder(visiblePeopleCell(args, false));
            // 逐项拼接同一明细行 EXISTS 子查询，保持各子查询共享 row_id 从而禁止跨明细行串配
            for (var f : sameRow) {
                // 固定 rv 关联 pv 的资源、记录和明细行键，字段编码先写入绑定列表获得当前序号占位符
                sql.append(" AND EXISTS (SELECT 1 FROM support_page_value rv WHERE rv.resource_code=pv.resource_code")
                        .append(" AND rv.record_id=pv.record_id AND rv.row_id=pv.row_id AND rv.field_code={")
                        .append(args.size()).append("} AND ");
                args.add(f.code());
                // 当前同行字段的筛选值占位符列表，与 values 顺序一致
                var slots = new StringJoiner(",");
                // 逐个筛选值分配占位符序号并追加绑定值，杜绝任何值直接拼入 SQL
                for (String value : f.values()) {
                    slots.add("{" + args.size() + "}");
                    args.add(value);
                }
                // 按字段类型选择子串或精确匹配，再拼接该同行字段自身的整格人员可见片段并闭合 EXISTS 括号
                sql.append(f.partial() ? "LOCATE("+slots+",rv.stored_value)>0" : "rv.stored_value IN ("+slots+")")
                        .append(f.visiblePeopleCell(args, true)).append(")");
            }
            // 返回完整的相关子查询后缀片段，由调用方接在主条件表达式之后
            return sql.toString();
        }
    }
    private static final Map<String,String> PREFIX = new LinkedHashMap<>();
    private static final Map<String,String> TITLES = new LinkedHashMap<>();
    static {
        for (var module : PageModule.values()) {
            if (module.projection()) continue;
            PREFIX.put(module.name(),module.prefix);
            TITLES.put(module.name(),module.title);
        }
    }
    /** 当前仅支持末端 Webhook 节点。条件和后续节点须另行声明、校验和授权。 */
    public record Flow(String kind, String hook, String trigger) {}
    /** 仅保存条件定义。人员的公司默认值只能为当前登录人，避免把某位员工的 ID 传播给所有人。 */
    public record FilterPreset(List<String> pins,Map<String,List<String>> values,Map<String,String> base) {
        public FilterPreset {
            base=base==null ? Map.of() : Map.copyOf(base);
            pins=pins==null ? List.of() : List.copyOf(pins);
            values=values==null ? Map.of() : Map.copyOf(values);
        }
        FilterPreset limited(java.util.function.Predicate<String> permitted) {
            var safe=new LinkedHashMap<String,List<String>>();
            values.forEach((key,v)->{ if(permitted.test(key)) safe.put(key,v); });
            var system=new LinkedHashMap<String,String>();
            base.forEach((key,v)->{ if(permitted.test("base:"+key)) system.put(key,v); });
            return new FilterPreset(pins.stream().filter(permitted).toList(),safe,system);
        }
    }
    public record Appearance(List<String> order,List<String> hidden,List<String> formHidden,List<String> buttons,
                             List<String> requiredFields, List<String> clientOnlyFields, Map<String,String> aliases, Map<String,Flow> flows,
                             Map<String,FieldRule> valueRules,FilterPreset preset) {
        public Appearance(List<String> order,List<String> hidden,List<String> formHidden,List<String> buttons,
                          List<String> requiredFields,List<String> clientOnlyFields,Map<String,String> aliases,Map<String,Flow> flows,
                          Map<String,FieldRule> valueRules) {
            this(order,hidden,formHidden,buttons,requiredFields,clientOnlyFields,aliases,flows,valueRules,null);
        }
        Appearance withPreset(FilterPreset value) {
            return new Appearance(order,hidden,formHidden,buttons,requiredFields,clientOnlyFields,aliases,flows,valueRules,value);
        }
        public Appearance(List<String> order,List<String> hidden,List<String> formHidden,List<String> buttons,
                          List<String> requiredFields,List<String> clientOnlyFields,Map<String,String> aliases,Map<String,Flow> flows) {
            this(order,hidden,formHidden,buttons,requiredFields,clientOnlyFields,aliases,flows,Map.of());
        }
        public Appearance(List<String> order,List<String> hidden,List<String> formHidden,List<String> buttons,
                          List<String> requiredFields,List<String> clientOnlyFields) {
            this(order,hidden,formHidden,buttons,requiredFields,clientOnlyFields,Map.of(),Map.of());
        }
        public Appearance {
            valueRules = valueRules == null ? Map.of() : Map.copyOf(valueRules);
            aliases = aliases == null ? Map.of() : Map.copyOf(aliases);
            flows = flows == null ? Map.of() : Map.copyOf(flows);
            // 旧版布局无附加规则，不影响原先的业务必填约束。
            if (requiredFields == null) requiredFields = List.of();
            if (clientOnlyFields == null) clientOnlyFields = List.of();
        }
        Appearance withFlows(Map<String,Flow> bindings) {
            return new Appearance(order,hidden,formHidden,buttons,requiredFields,clientOnlyFields,aliases,bindings,valueRules,preset);
        }
        /**
         * 按当前请求投影公司布局，保留有权字段原顺序及公司隐藏要求。
         *
         * <p>执行流程：步骤一 -> 按已过滤的动态列和固定字段查看权筛选布局，展示别名只用于列和表单显隐 ->
         * 步骤二 -> 按查询权过滤内置条件和员工默认值，已失效的字典项不回填 ->
         * 步骤三 -> 隐去流程绑定目标，裁剪公司追加的必填和规则，保留按钮原有语义。</p>
         *
         * @param visible 当前身份的固定业务字段查看权
         * @param mapped 同一业务资源的已登记展示列查看权
         * @param dynamic 已满足字段、启用状态、人员及明细组授权的动态列
         * @param staff 已授权的内置人员筛选列
         * @param allowedBase 允许使用的单据条件
         * @return 本次请求专用的只读布局，不变更公司发布稿
         */
        Appearance runtime(Predicate<String> visible, Predicate<String> mapped, List<Visible> dynamic,
                           List<Visible> staff, Set<String> allowedBase) {
            // 仅允许已进入本次输出的动态列，不能依据原字段授权补回停用、无姓名权或整组失权的列。
            var columns = dynamic.stream().map(item -> item.field().code()).collect(Collectors.toSet());
            // 单次布局内的可见性复用，换请求或再次读取同一份发布稿时都重新核对身份。
            var permissions = new HashMap<String, Boolean>();
            // 公司附加校验以固定业务字段为准，展示别名和动态字段的新增授权均不能替代查看权。
            Predicate<String> fixed = key -> !key.startsWith("ext_") && permissions.computeIfAbsent(key, visible::test);
            // 展示键只从注册表精确映射，不推断未知来源，也不生成任何显示值。
            Predicate<String> shown = key -> key.startsWith("ext_") ? columns.contains(key) : fixed.test(key) || mapped.test(key);
            // 固定栏按字段授权保留。
            var keys = new HashSet<String>();
            // 原模板不可变，仅收集能用于本次查询的默认值。
            var defaults = new LinkedHashMap<String, List<String>>();
            // 单据条件和动态列使用不同命名空间。
            allowedBase.forEach(k -> keys.add("base:" + k));
            // 主表、明细、内置人员共用同一份请求内员工目录。
            for (var group : List.of(dynamic, staff)) for (var item : group) {
                // 只有当前仍允许参与筛选的列可以保留原条件。
                var f = item.field();
                if (!f.searchable()) continue;
                // 原公司条件只读，字典出现失效选项时沿用原有整项裁剪规则。
                var selected = preset == null ? null : preset.values().get(f.code());
                if (selected != null && f.choice() && !f.person()
                        && !item.options().stream().map(Choice::id).toList().containsAll(selected)) continue;
                // 本人无权时仍可固定该列并选择其他已授权员工，不能回显历史人员主键。
                keys.add(f.code());
                if (selected != null && (!f.person() || selected.equals(List.of(SELF_FILTER)) && selfAvailable(item.options()))) {
                    defaults.put(f.code(), selected);
                }
            }
            // 过滤固定栏和单据默认值，保留原公司方案供其他执行身份读取。
            var current = preset == null ? null : new FilterPreset(preset.pins(), defaults, preset.base()).limited(keys::contains);
            // 运行时仅需流程类型及触发点，禁止将目标配置发给业务端。
            var result = new HashMap<String, Flow>();
            flows.forEach((name, flow) -> result.put(name, new Flow(flow.kind(), "", flow.trigger())));
            // 原业务校验规则同样按当前用户的字段查看权裁剪。
            var rules = new LinkedHashMap<String, FieldRule>();
            valueRules.forEach((key, rule) -> { if (fixed.test(key)) rules.put(key, rule); });
            // 同一固定项的必填和仅前端校验同步收窄，不能把已撤权的规则名称留在响应中。
            var required = requiredFields.stream().filter(fixed).toList();
            // 只保留本次仍为必填的例外，不改变任何系统强制校验。
            var client = clientOnlyFields.stream().filter(required::contains).toList();
            // 按钮开关与别名由按钮权限维护，不以字段名推断按钮权限。
            return new Appearance(order.stream().filter(shown).toList(), hidden.stream().filter(shown).toList(),
                    formHidden.stream().filter(shown).toList(), buttons, required, client, aliases, result, rules, current);
        }
        Appearance without(Set<String> removed) {
            return new Appearance(order.stream().filter(k -> !removed.contains(k)).toList(),
                    hidden.stream().filter(k -> !removed.contains(k)).toList(),
                    formHidden.stream().filter(k -> !removed.contains(k)).toList(), buttons, requiredFields, clientOnlyFields,aliases,flows,valueRules,preset==null?null:preset.limited(k->!removed.contains(k)));
        }
        static Appearance safe(Appearance input) {
            if (input==null) return new Appearance(List.of(),List.of(),List.of(),List.of(),List.of(),List.of());
            for (var list : Arrays.asList(input.order,input.hidden,input.formHidden,input.buttons,
                    input.requiredFields,input.clientOnlyFields)) {
                check(list!=null && list.size()<=500 && list.stream().allMatch(s -> s!=null && !s.isBlank() && s.length()<=100)
                        && list.stream().distinct().count()==list.size(),"页面设置包含重复或无效项");
            }
            check(input.requiredFields.containsAll(input.clientOnlyFields),"仅可关闭公司新增必填项的后端校验");
            check(Collections.disjoint(input.requiredFields,input.formHidden),"请先显示必填字段，或取消公司必填要求");
            check(input.aliases.size()<=200 && input.flows.size()<=100 && input.aliases.entrySet().stream().allMatch(e->
                    !e.getKey().isBlank() && e.getKey().length()<=100 && !e.getValue().isBlank() && e.getValue().length()<=24
                    && !e.getValue().matches(".*[\\p{Cntrl}<>].*")),"按钮名称需为 1 至 24 个字符");
            check(!input.buttons.contains("详情·保存"),"保存入口必须可见");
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
            "imageIds", "attachmentIds", "remark", "voucherSubjectId", "bindItemId", "clothingCategoryId", "customerIds");
    // 单据五个入口仅共用局部字段，排除单号、日期、状态及权限和来源联动产生的只读信息。
    private static final List<String> ORDER_COMMON = List.of(
            "companyId", "ownerId", "externalNo", "currencyId", "exchangeRate", "transportId", "deliveryCompanyId",
            "deliveryAddressId", "warehouse", "contactName", "phone", "deliveryAddress", "remark");
    // 物料单据的送货与税务设置，生产订单不适用。
    private static final List<String> DELIVERY = List.of("taxRate", "cutDate", "deliveryType", "purchaseSeason",
            "purchaseWave", "takeMan", "takePhone", "takeAddress", "shipPlace", "destination");
    // 供应商选采购单，工厂选外协单。不同往来类型不能强制填写另一类来源。
    private static final Set<String> EXPENSE_SOURCES = Set.of("fabricPurchaseId","accessoryPurchaseId","processId","processInId");

    /**
     * 按服务端模块白名单返回可配置字段，禁止由前端传入任意属性或取消原系统必填条件。
     * 读取单据目录 -> 对共表单据剔除固定项和条件项，其他档案取各自清单 -> 返回本页可设置的字段。
     * @param resource 已登记的业务模块
     * @return 可选主表属性，未接入主字段配置的模块返回空集合
     */
    static Set<String> configurable(String resource) {
        // 取本模块可编辑的单头或档案资料，排除系统必填和受内部状态控制的值。
        var keys = new LinkedHashSet<String>();
        var module = PageModule.valueOf(resource);
        // 财务明细列由明细组控制，额外要求只作用于可填写的单头。
        var finance = module.finance();
        if (finance != null) {
            // 保留应收预收款参考号和各单备注，固定字段由原单校验。
            keys.addAll(finance.headers);
            keys.removeAll(finance.required);
            if (finance == FinanceKind.payableexpense) keys.removeAll(EXPENSE_SOURCES);
            return keys;
        }
        // 排产只允许制单明细和备注追加必填，锁排与产能余量由独立操作维护。
        if (module==PageModule.supplySchedule) return Set.of("mpsLineId","remark");
        // 抵扣来源和用量由原单强制检查，额外规则只开放给备注。
        if (module==PageModule.supplyHold || module==PageModule.supplyTransit) return Set.of("remark");
        // 抽检量只在抽检时存在，不允许公司规则使全检也必须填写。
        if (module.supply() != null && (module.supply().inspection() || module.supply().delivery())) {
            // 排除系统必填和条件性数量，检验项目、不良说明、备注可追加规则。
            keys.addAll(module.supply().inputs);
            keys.removeAll(module.supply().required);
            // 抽样配置、卷匹和疵点取决于检验方式及来源，不能作为所有单据的固定要求。
            keys.removeAll(Set.of("sampleQuantity","samplingLevel","qualityLevel","rolls","flaws","tests"));
            // 送货需求由来源配码组合而成，原单存在无需求的采购，不能作为单头固定要求。
            if (module.supply().delivery()) keys.remove("demand");
            return keys;
        }
        var stock = module.stock();
        var document = module.cooperation();
        if (stock != null || document != null) {
            keys.addAll(stock != null ? stock.headers : document.headers);
            keys.removeAll(stock != null ? stock.required : document.required);
            return keys;
        }
        switch (module) {
            case productItem -> {
                keys.addAll(PRODUCT_ANCHORS);
                keys.removeAll(List.of("code","name","setFlag","splitBrandFlag"));
            }
            case materialItem, materialAccessory -> {
                keys.addAll(MATERIAL_ANCHORS);
                keys.removeAll(List.of("code","name","categoryId","purchaseUnitId","processUnitId"));
            }
            case annualPlan -> keys.addAll(List.of("brand", "remark"));
            case annualAllocation -> keys.add("remark");
            case salesOrder -> keys.addAll(List.of("shop","remark"));
            // 制单、日历的备注可配置。制单关联是通知上的条件项，不能强制填写。
            case mpsOrder,mpsSample,workday,orderTask,costShare -> keys.add("remark");
            case financeImportBill -> keys.addAll(List.of("etd","eta","customsNumber","declarationDate","remark"));
            case workstationPlan -> keys.add("remark");
            case workHours -> keys.add("remark");
            case workstationEquipment -> keys.addAll(List.of("specification", "stationNo", "remark"));
            case cuttingPlan -> keys.addAll(List.of("marker","markerLength","layers","ratio","bundleSize","actualQty","remark",
                    "loosenEmployeeIds","spreadEmployeeIds","cutEmployeeIds","bindEmployeeIds"));
            // 两类来源通用的检验阶段和缺陷数可由公司设为必填。
            case finishedInspection -> keys.addAll(List.of("inspectionStage","minorQty","majorQty","remark"));
            // 价格、损耗与供应商，以及客户方案与抽检档位均有互斥的条件项。
            // 来料专用工序档案只允许自定义备注约束；工序顺序只由做板和直收入口填写。
            case processIncoming -> keys.add("remark");
            case personnelGrade -> keys.addAll(List.of("complement", "remark"));
            case stockIncoming -> keys.add("incomingProcessIds");
            case materialPricing -> keys.addAll(List.of("spec","colorCode","validTo","remark"));
            // 类别与父级建档后不可更换，仅可选文本允许公司追加必填与值规则。
            case materialTechnique -> keys.addAll(List.of("nameEn", "commonName", "remark"));
            // 公司可追加备注或图片必填，分类编码在新增时可走系统编号。
            case materialGallery, materialGalleryCategory -> keys.addAll(List.of("picture", "remark"));
            case materialProcess -> keys.add("remark");
            case noticeFabric,noticeAccessory -> keys.addAll(List.of("dueDate","remark"));
            case sampleQuote -> keys.addAll(List.of("customerId","color","size","laborCost","otherCost","profitRate","remark"));
            case sampleOrder,sampleSchedule,sampleReview,sampleLoan,sampleProgress,sampleCapacity,sampleWage -> keys.add("remark");
            case productionOrder -> {
                keys.addAll(ORDER_COMMON);
                keys.addAll(List.of("orderType", "customerStyle", "exFactoryDate", "merchandiserId", "salesmanId",
                        "brandId", "factoryId", "standardId", "yearName", "season", "wave", "orderClass", "sizeUnit",
                        "periodName", "plannedOfflineDate", "cycleDays", "difficulty", "priority", "shipDate",
                        "extendedDate", "productionRemark", "packingRemark"));
            }
            case fabricRequisition, accessoryRequisition -> {
                keys.addAll(ORDER_COMMON);
                keys.addAll(DELIVERY);
                keys.addAll(List.of("partyId", "factoryId"));
            }
            case fabricPurchase, accessoryPurchase -> {
                keys.addAll(ORDER_COMMON);
                keys.addAll(DELIVERY);
                keys.addAll(List.of("orderType", "payType", "supplierAddressId", "bankAccountId", "actualTaxRate",
                        "invoiceType", "paymentStages", "payPeriod", "payDate", "onlineOrderNo", "covenantId",
                        "terms", "termsTw", "termsEn", "notice"));
            }
            // 排产节点仅开放与数据来源无关的通用主表列，避免条件字段被设为全局必填。
            case apsNode -> keys.addAll(List.of("shortName", "externalId", "nodeType", "orderType", "sortOrder",
                    "remark", "sourceType", "dateType", "termType", "materialSource", "reachRate",
                    "fullCapacityRate", "previousDayRate", "finishPercentType", "releaseStockType"));
            // 生产流程开放除名称和订单类型外的全部可选主表配置列。
            case apsWorkflow -> keys.addAll(List.of("reverseDateType", "startDateCalc", "orderClass", "billTag",
                    "reportType", "forwardDateType", "delayDayType"));
            // 生产周期开放四个天数阈值列，禁用状态仅限专用启禁用操作维护。
            case apsPeriod -> keys.addAll(List.of("flexibleDays", "fabricWarningDays", "accessoryWarningDays",
                    "expiryLeadDays"));
            default -> { }
        }
        return keys;
    }

    /** 取原单固定项 -> 共表单据移除明细列并保护单号及明细组，独立档案使用本页清单 -> 返回不可隐藏的字段。 */
    static Set<String> protectedFields(String resource) {
        var module = PageModule.valueOf(resource);
        // 财务单据的明细列不属于单头，保护整组入口。
        var finance = module.finance();
        if (finance != null) {
            // 业务强制项始终由原单写入校验。
            var fixed = new LinkedHashSet<>(finance.required);
            // 过滤掉只在明细出现的科目、金额及原因。
            fixed.retainAll(finance.headers);
            fixed.addAll(List.of("number", "lines"));
            return fixed;
        }
        // 排产、抵扣、送货与检验均按供应链原单保护单号和固定字段。
        if (module.supply() != null && (module.supply().inspection() || module.supply().delivery()
                || module==PageModule.supplySchedule || module==PageModule.supplyHold || module==PageModule.supplyTransit)) {
            // 使用原单必填集合副本，避免修改共享目录。
            var fixed = new LinkedHashSet<>(module.supply().required);
            // 自动生成的单号不能隐藏。
            fixed.add("number");
            return fixed;
        }
        var stock = module.stock();
        var document = module.cooperation();
        if (stock != null || document != null) {
            var fixed = new LinkedHashSet<>(stock != null ? stock.required : document.required);
            fixed.retainAll(stock != null ? stock.headers : document.headers);
            fixed.addAll(List.of("number", "lines"));
            return fixed;
        }
        return switch (module) {
            // SRM 系统必填项、单号及关键明细入口由原单约束，不允许通过公司布局隐藏。
            case srmDirectory -> Set.of("code", "mainName", "firstName", "name", "importance");
            case srmProfile -> Set.of("archiveType", "supplyType", "invoiceAbility");
            case srmProfileChange -> Set.of("number", "archiveType", "action", "reason");
            case srmRelation -> Set.of("archiveId", "categoryId");
            case srmRelationChange -> Set.of("number", "archiveId", "action", "reason");
            case srmRules -> Set.of("name", "scope", "effectiveDate", "devWeight", "supplyWeight", "minCoverage", "items", "grades");
            case srmScore -> Set.of("applicationNo", "relationId", "ruleId", "center", "items");
            case srmReview -> Set.of("reason");
            case srmBid -> Set.of("bidNo", "sampleId", "designerId", "teamName", "processNo", "needSample", "deadline", "lines", "quotes");
            case srmMigration -> Set.of("batchNo", "sourceSystem", "objectType", "templateVersion", "cutoffTime", "lines");
            case annualPlan -> Set.of("name", "productYear", "seasonId", "lines");
            case annualAllocation -> Set.of("planId", "lines");
            case productItem -> Set.of("code", "name");
            case basicWarehouseRule -> Set.of("name", "business", "warehouseId");
            case materialItem, materialAccessory -> Set.of("code", "name", "categoryId", "purchaseUnitId", "processUnitId");
            case salesOrder -> Set.of("number","date","customerId","dueDate","lines");
            case costShare -> Set.of("number","date","subject","expense","projects");
            case workstationPlan -> Set.of("mode", "mpsId", "lines");
            case workHours -> Set.of("employeeId", "workDate", "price", "taskName", "hours", "manualHours", "startTime", "endTime");
            case workstationEquipment -> Set.of("status", "name");
            case cuttingPlan -> Set.of("number","mpsLineId","cutDate","quantity");
            case orderTask -> Set.of("number","productionId","title","assigneeId","dueDate");
            // 制单和样单二选一，来源主键及配码由检验服务按实际来源成对校验。
            case finishedInspection -> Set.of("number","date","batchQty","inspectionQty","badQty","lines");
            case processIncoming -> Set.of("code", "name");
            case personnelGrade -> Set.of("code", "name");
            case materialPricing -> Set.of("materialId","unitName","minQty","validFrom");
            case materialTechnique -> Set.of("kind", "code", "name");
            case materialGallery -> Set.of("categoryId", "name");
            case materialGalleryCategory -> Set.of("name");
            case materialProcess -> Set.of("ownerKind", "ownerId");
            case qualityPlan -> Set.of("name","kind","effectiveDate");
            case mpsOrder -> Set.of("number","date","productionId","dueDate","lines");
            case mpsSample -> Set.of("number","kind","date","purpose","employeeId","warehouseId","lotId","quantity");
            case financeImportBill -> Set.of("number","billDate","voyage","departurePortId","arrivalPortId","lines");
            case noticeFabric,noticeAccessory -> Set.of("number","date","sourceType","sourceId","warehouseId","lines");
            case workday -> Set.of("day","kind");
            case sampleQuote -> Set.of("number","date","styleId","lines");
            case sampleOrder -> Set.of("number","date","styleId","customerId","dueDate","sampleType","lines");
            case sampleSchedule,sampleProgress,sampleCapacity -> Set.of("number","date","sourceId","lines");
            case sampleReview -> Set.of("number","date","sourceId","employeeId","result","lines");
            case sampleLoan -> Set.of("number","date","sourceId","employeeId","dueDate","lines");
            case sampleWage -> Set.of("number","date","employeeId","lines");
            case productionOrder, fabricPurchase, accessoryPurchase -> Set.of("partyId", "orderDate", "deliveryDate");
            case fabricRequisition, accessoryRequisition -> Set.of("requestType", "orderDate", "deliveryDate");
            case apsNode -> Set.of("name");
            case apsWorkflow -> Set.of("name", "orderType");
            case apsPeriod -> Set.of("name", "workflowId");
            default -> Set.of();
        };
    }
    private static final String CACHE = PageDesignService.class.getName();
    private final PageDesignDao dao;
    private final FieldAccess access;
    private final SnowflakeIdGenerator ids;
    private final PageNotifications notifications;
    @jakarta.annotation.Resource
    @org.springframework.context.annotation.Lazy
    private WebhookService webhooks;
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
        // 独立扩展页面没有通用回调来源，管理员也不可注册或执行。
        if ("webhook".equals(op) && PageModule.valueOf(resource).extensionOnly()) return false;
        return granted("webhook".equals(op) ? PageModule.valueOf(resource).webhookPermission() : PREFIX.get(resource)+op);
    }

    static boolean granted(String permission) {
        if (administrator()) return true;
        var grants = RequestUtil.getUserPermission();
        return grants != null && grants.getPermissionList() != null
                && grants.getPermissionList().contains(permission);
    }

    static Publication decode(PageDesignDao.Page row) {
        try {
            Layout value = JSON.readValue(row.layout(),Layout.class);
            var appearance=Appearance.safe(value.appearance());
            // 兼容旧版本误发布的全单来源必填，保留其余校验、字段位置与显隐设置。
            if (FinanceKind.payableexpense.resource.equals(row.resource())) {
                var rules=new LinkedHashMap<>(appearance.valueRules());
                rules.keySet().removeAll(EXPENSE_SOURCES);
                appearance = new Appearance(appearance.order(),appearance.hidden(),appearance.formHidden(),appearance.buttons(),
                        appearance.requiredFields().stream().filter(key -> !EXPENSE_SOURCES.contains(key)).toList(),
                        appearance.clientOnlyFields().stream().filter(key -> !EXPENSE_SOURCES.contains(key)).toList(),
                        appearance.aliases(),appearance.flows(),rules,appearance.preset());
            }
            return new Publication(row.revision(),value.fields(),value.actions(),appearance);
        } catch (Exception ex) {
            throw new IllegalStateException("无法读取已发布页面",ex);
        }
    }

    /**
     * 按当前请求范围读取并缓存本进程已登记模块的页面设计发布配置。
     *
     * 执行流程：步骤一 -> 命中当前请求缓存时直接复用 ->
     * 步骤二 -> 查询页面设计表记录，跳过未在当前版本 PageModule 白名单中登记的未知或非独立资源 ->
     * 步骤三 -> 仅解码本进程支持的资源配置并按需写入请求作用域缓存后返回。
     *
     * @return 当前版本已登记资源编码到已发布配置的有序映射
     */
    @SuppressWarnings("unchecked")
    private Map<String,Publication> pages() {
        // 读取当前请求上下文，避免同一请求内多次重复查库与反序列化页面布局
        var ctx = RequestContextHolder.getRequestAttributes();
        if (ctx != null && ctx.getAttribute(CACHE,RequestAttributes.SCOPE_REQUEST) instanceof Map<?,?> cached) {
            return (Map<String,Publication>) cached;
        }
        // 读取页面设计表当前全部持久化行，后续按本进程模块白名单收敛
        List<PageDesignDao.Page> rows = dao.pages();
        // 按数据库记录顺序收集当前版本可识别的已发布页面配置
        Map<String,Publication> result = new LinkedHashMap<>();
        // 仅解码当前版本已登记的非投影模块，兼容共享库或滚动发布时提前写入的新模块布局
        for (PageDesignDao.Page row : rows) {
            if (!PREFIX.containsKey(row.resource())) {
                continue;
            }
            // 将受支持资源的布局文本解码为运行态发布快照
            result.put(row.resource(),decode(row));
        }
        if (ctx != null) {
            // 将解析后的页面配置存入请求作用域缓存，供本请求内权限目录与动态字段链路复用
            ctx.setAttribute(CACHE,result,RequestAttributes.SCOPE_REQUEST);
        }
        return result;
    }

    /** 根据资源匹配实际员工主键 -> 仅登记可参与筛选与本人关联的字段，没有员工的页面返回空目录。 */
    static Map<String,String> staffFields(String resource) {
        return switch(resource) {
            case "orderTask" -> Map.of("assigneeId","责任人");
            case "productionOrder" -> Map.of("ownerId","经办人","merchandiserId","生产跟单","salesmanId","业务员");
            case "fabricPurchase","accessoryPurchase","fabricRequisition","accessoryRequisition" -> Map.of("ownerId","经办人");
            case "productItem" -> Map.of("technologistId","工艺师","markerMakerId","排版师","patternMakerId","打版师","draftsmanId","绘图师");
            case "cooperationBuy","cooperationProcess","cooperationMaterial" -> Map.of("employeeId","跟单员");
            case "supplyFabricQuality","supplyAccessoryQuality" -> Map.of("inspectorId","检验员");
            case "sampleReview","sampleLoan","sampleWage" -> Map.of("employeeId","员工");
            case "sampleSchedule","sampleProgress","sampleCapacity" -> Map.of("lineEmployee","明细员工");
            default -> Map.of();
        };
    }

    /** 关联范围只为已有独立归属的业务提供。款工艺路线和只读投影不单独扩权。 */
    private static boolean independent(PageModule module) {
        // 供方申请、询价和迁移只接受原部门、创建人及已分派任务范围，说明列中的人员不授予额外查看权。
        if (module.prefix.startsWith("srm:")) return false;
        // 任务已有明确的责任人办理范围。人员字段用于筛选，不额外授予跨部门查看。
        return !module.projection() && module!=PageModule.productItemRoute && module!=PageModule.orderTask && module.scope()!=null;
    }

    /** 取登录时明确授予的关联查看键，再与当前版本的有效人员列求交集。 */
    public com.diluxue.diplus.base.common.domain.ResolvedDataScope.ReadLinks readLinks(
            com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum type) {
        var permissions=RequestUtil.getUserPermission();
        if (permissions==null || permissions.getFieldPermissions()==null) return null;
        for (var module:PageModule.values()) {
            if (!independent(module) || module.scope()!=type) continue;
            String resource=module.name();
            var keys=new HashSet<String>();
            for (var grant:permissions.getFieldPermissions()) {
                if ((resource+"Related").equals(grant.getResourceCode()) && Boolean.TRUE.equals(grant.getCanView())) keys.add(grant.getFieldCode());
            }
            if (keys.isEmpty() || !granted(module.queryPermission())) return null;
            var fixed=staffFields(resource).keySet().stream().filter(keys::contains).toList();
            var layout=pages().get(resource);
            var dynamic=layout==null ? List.<String>of() : layout.fields().stream()
                    .filter(f->f.active() && f.person() && keys.contains(f.code())).map(Field::code).toList();
            if (fixed.isEmpty() && dynamic.isEmpty()) return null;
            return new com.diluxue.diplus.base.common.domain.ResolvedDataScope.ReadLinks(resource,fixed,dynamic);
        }
        return null;
    }

    /**
     * 步骤一 -> 请求内复用已发布字段的登记目录 -> 步骤二 -> 未命中时按当前版本构建。
     * 目录只有字段名称和动作能力，不存任何人员授权，查看和修改仍逐次由 FieldAccess 核验。
     * @return 当前请求的只读定义集合
     */
    @SuppressWarnings("unchecked")
    private List<FieldAccess.Definition> definitions() {
        // 动态列每次检查都需验证已登记，避免每列重复构建所有模块的定义。
        var context = RequestContextHolder.getRequestAttributes();
        String catalogKey = CACHE + ".definitions";
        if (context != null && context.getAttribute(catalogKey, RequestAttributes.SCOPE_REQUEST) instanceof List<?> saved) {
            return (List<FieldAccess.Definition>) saved;
        }
        List<FieldAccess.Definition> defs = new ArrayList<>();
        WebhookService.register(defs);
        if (automationRegistry != null) defs.addAll(automationRegistry.getObject().definitions());
        pages().forEach((resource,page) -> {
            var module=PageModule.valueOf(resource);
            if(independent(module)){
                String group="本人关联只读·"+module.title;
                staffFields(resource).forEach((key,label)->defs.add(new FieldAccess.Definition(resource+"Related",group,key,label,false)));
                for(var f:page.fields()) if(f.person())
                    defs.add(new FieldAccess.Definition(resource+"Related",group,f.code(),f.title(resource)+(f.active()?" · 动态":" · 已停用"),false));
            }
            for (var field : page.fields()) {
                // 沿用现有查看/修改矩阵。新增单独成项，避免授予修改时隐式放开新增。
                defs.add(new FieldAccess.Definition(resource,TITLES.get(resource),field.code(),field.title(resource)+" · 动态",
                        module.editableExtensions()));
                // 自动生成的供货组合和评估待办没有新建录入环节，不能授予无效新增权。
                if (!module.generatedByWorkflow()) {
                    defs.add(new FieldAccess.Definition(resource,TITLES.get(resource),field.code()+"_new",field.title(resource)+" · 新增填写",true));
                }
            }
        });
        // 只保存与请求级 pages() 同寿命的不可变定义，不跨会话复用。
        var published = List.copyOf(defs);
        if (context != null) context.setAttribute(catalogKey, published, RequestAttributes.SCOPE_REQUEST);
        return published;
    }

    public Designer design(String resource) {
        var rights = PageDesignRights.current(resource);
        var page = pages().get(resource);
        // 没有按钮管理权时不返回投递目标、绑定及历史，发布时由服务端保留。
        boolean hooks = rights.buttons() && PageModule.valueOf(resource).original();
        boolean bindings=rights.buttons() && granted("system:webhook:bind") && granted("system:webhook:query");
        var visible = new Publication(page.revision(),page.fields(),hooks?page.actions():List.of(),
                (bindings?page.appearance():page.appearance().withFlows(Map.of())).withPreset(null));
        return new Designer(visible, rights.fields() || rights.rows() ? dictionaries() : List.of(),
                hooks ? notifications.targets() : Set.of(), hooks ? dao.recent(resource) : List.of(),
                rights.required() ? candidates(resource) : List.of(),
                rights.remove() && (rights.rows() || rights.fields()) ? dao.usedFields(resource) : List.of());
    }

    /**
     * 从原字段权限目录取名称与可写性，不允许附加必填触及只读字段。
     * @param resource 本次设计的资源名
     * @return 标签按实际目录顺序展示
     */
    private List<Candidate> candidates(String resource) {
        // 使用固定目录的字段编号，标题仅作展示。
        var keys = configurable(resource);
        return access.catalog().stream().filter(d -> resource.equals(d.resourceCode()) && d.editable()
                        && keys.contains(d.fieldCode()))
                .map(d -> new Candidate(d.fieldCode(),d.fieldName().replaceFirst("\\s*ID$", ""),FieldRule.mainKind(d.fieldCode()))).toList();
    }

    private List<Choice> dictionaries() {
        return dao.dictionaries().stream().filter(c -> !DictManager.isIsolatedDictCode(c.code())).toList();
    }

    /**
     * 筛选设置按整份方案发布，不能把权限裁剪后的缺项当作主动清除。
     * 步骤一 -> 无旧方案时直接使用新方案，否则逐项识别原有人员列 ->
     * 步骤二 -> 无列权时还原旧固定位置，无本人候选时还原旧本人默认值 ->
     * 步骤三 -> 返回合并方案，停用、删除和关闭筛选的字段仍由发布末尾统一移除。
     *
     * @param resource 当前业务资源
     * @param before 已核对版本的原发布定义
     * @param submitted 当前操作者提交的公司方案
     * @return 保留当前操作者无法编辑的人员条件的新方案，不接受客户端补造被隐藏的值
     */
    private FilterPreset retainHiddenPeople(String resource, Publication before, FilterPreset submitted) {
        // 只从服务端已发布配置还原，首次发布无需合并。
        var saved = before.appearance().preset();
        if (saved == null) return submitted;
        // 保留本次提交中的固定栏顺序，隐藏项按原位置插回。
        var pins = new ArrayList<>(submitted.pins());
        // 不改动输入模板，以下仅补充未能下发的旧人员默认值。
        var values = new LinkedHashMap<>(submitted.values());
        // 固定栏与默认值允许分别设置，按原固定栏顺序处理被隐藏的项目。
        var keys = new LinkedHashSet<>(saved.pins());
        keys.addAll(saved.values().keySet());
        for (var code : keys) {
            // 仅识别服务端登记的内置人员列和原设计的人员类型，文本中的同名占位符按普通值处理。
            boolean readable;
            if (code.startsWith("person_")) {
                // 内置列的权限字段和父组与筛选入口完全相同。
                var name = code.substring("person_".length());
                if (!staffFields(resource).containsKey(name)) continue;
                readable = staffFilter(resource, name) != null;
            } else {
                // 动态人员列还须核对明细所属组的授权。
                var field = before.fields().stream().filter(f -> f.person() && f.code().equals(code)).findFirst();
                if (field.isEmpty()) continue;
                readable = visible(resource, field.get());
            }
            // 仅列本身不可见时才还原固定位置，能看列但看不到本人时仍允许调整固定栏。
            int position = saved.pins().indexOf(code);
            if (!readable && position >= 0 && !pins.contains(code)) pins.add(Math.min(position, pins.size()), code);
            // 无权默认值只从旧方案保留，已获权的账号可以主动清空。
            if (!values.containsKey(code) && List.of(SELF_FILTER).equals(saved.values().get(code))
                    && (!readable || !selfAvailable(staff()))) {
                values.put(code, saved.values().get(code));
            }
        }
        // 提交内容仍在发布入口逐项授权，恢复的项目也计入公司方案上限。
        return new FilterPreset(pins, values, submitted.base());
    }

    /**
     * 步骤一 -> 核对设计权、版本及字段归属 -> 步骤二 -> 未提交方案则保留原值，变更时逐项授权并合并不可见人员条件 ->
     * 步骤三 -> 复核动作和删除约束，原子发布并刷新本次请求的定义。
     * @param resource 已登记的页面资源
     * @param input 包含原版本及设计变动的发布内容
     * @throws BusinessException 权限、字段或版本不满足要求时拒绝整批发布
     */
    @Transactional(rollbackFor = Exception.class)
    public void publish(String resource, Publication input) {
        var rights = PageDesignRights.current(resource);
        require(rights.publish());
        check(input != null && input.fields()!=null && input.fields().size()<=100 && input.actions()!=null
                && (PageModule.valueOf(resource).original() || input.actions().isEmpty()) && input.actions().size()<=24,"字段或动作数量不正确");
        var before = pages().get(resource);
        check(input.revision()==before.revision(),"页面已更新，请重新打开设计");
        // 发布入口和表单校验共用白名单，后端校验可独立关闭，但仅限新增的公司规则。
        var appearance = input.appearance()==null ? before.appearance() : Appearance.safe(input.appearance());
        if(!rights.buttons() || !granted("system:webhook:bind") || !granted("system:webhook:query")){
            require(appearance.flows().isEmpty() || appearance.flows().equals(before.appearance().flows()));
            appearance=appearance.withFlows(before.appearance().flows());
        }
        check(Collections.disjoint(appearance.formHidden(),protectedFields(resource)), "不可隐藏系统必填字段或档案编码");
        var mainFields=candidates(resource);
        var keys=mainFields.stream().map(Candidate::value).toList();
        check(keys.containsAll(appearance.valueRules().keySet()),"主字段不支持附加校验");
        for (var candidate:mainFields) {
            var rule=appearance.valueRules().get(candidate.value());
            if (rule!=null) rule.verify(candidate.ruleKind(),candidate.label());
        }
        check(keys.containsAll(appearance.requiredFields()),
                "主字段不可设置必填，请重新打开页面设计");
        var available = dictionaries().stream().map(Choice::code).toList();
        Map<String,Field> previous = new HashMap<>();
        before.fields().forEach(f -> previous.put(f.code(),f));
        var names = new HashSet<String>();
        List<Field> fields = new ArrayList<>();
        for (Field f : input.fields()) {
            check(f!=null && f.name()!=null && !f.name().isBlank() && f.name().length()<=32 && f.kind()!=null && f.anchor()!=null
                    && names.add((f.detail() ? f.anchor() : "") + ":" + f.name().strip()) && (f.detail()
                        ? DetailColumn.sections(resource).containsKey(f.section()) : ("productItem".equals(resource) ? PRODUCT_ANCHORS : PageModule.valueOf(resource).original() ? MATERIAL_ANCHORS : Set.of("record")).contains(f.anchor())),
                    "请检查字段名称、位置、类型及重名");
            if (f.active() || f.code()==null || f.code().isBlank()) {
                check(f.choice() && !f.person() ? f.dictionary()!=null && available.contains(f.dictionary()) : f.dictionary()==null,"请选择有效字典");
            }
            String code = f.code();
            if (code==null || code.isBlank()) {
                code = "ext_"+ids.nextLongId();
            } else {
                var old = previous.remove(code);
                check(old!=null && old.kind()==f.kind() && old.section().equals(f.section()) && Objects.equals(old.dictionary(),f.dictionary()),"不可替换已有字段的所属明细、类型或字典");
            }
            check(!f.required() || !f.active() || !appearance.formHidden().contains(code),
                    "请先显示必填字段「"+f.name()+"」，或取消必填要求");
            // 自动建档不接收人工输入，不能让公司规则阻断审批生效、首评或补扫。
            check(!f.required() || !PageModule.valueOf(resource).generatedByWorkflow(), "系统生成的记录只能添加选填说明");
            if (f.rule()!=null) f.rule().verify(f.kind()==Kind.USERS ? Kind.MULTI : f.kind(),f.name(),500);
            // 归还流水只在有权进入的借单内读取，不能用主表筛选推断无权查看的历史。
            boolean returnEvent="sampleLoan".equals(resource) && "rows.returns".equals(f.anchor());
            fields.add(new Field(code,f.name().strip(),f.kind(),f.dictionary(),f.anchor(),!returnEvent && f.searchable(),f.inList(),f.active(),
                    f.required(),f.serverValidate(),f.rule()));
        }
        // 旧客户端漏传、分组编辑漏拼字段均不能触发删除。
        check(previous.keySet().equals(input.removed()), "请明确选择需要删除的字段，或刷新后重试");
        previous.values().forEach(rights::verifyRemoval);
        // 旧客户端或不具备布局权的设计师提交其他设置时保留原筛选方案。
        var preset=appearance.preset();
        var oldPreset=before.appearance().preset();
        if(preset==null) appearance=appearance.withPreset(oldPreset);
        else if(!preset.equals(oldPreset)) {
            require(rights.layout() && allowed(resource,"query"));
            // 原方案中的隐藏人员条件也占用限额，避免受限账号通过局部提交超过公司上限。
            var merged = retainHiddenPeople(resource, before, preset);
            check(merged.pins().size() <= 20 && new HashSet<>(merged.pins()).size() == merged.pins().size()
                    && merged.values().size() <= 20, "常用筛选和默认条件各限 20 项，不可重复");
            require(baseFilters(resource).containsAll(preset.base().keySet()));
            preset.base().forEach((key,value)->{
                check(!value.isBlank() && value.length()<=120,"单据默认值为空或超过 120 字");
                if(key.endsWith("Date") || Set.of("dueStart","dueEnd").contains(key)) canonical(Kind.DATE,value);
                if ("number".equals(key)) check(value.length()<=32,"任务单号过长");
                if ("finishedInspection".equals(resource) && "keyword".equals(key)) check(value.length()<=100,"检验单号过长");
                if ("qualityPlan".equals(resource) && "keyword".equals(key)) check(value.length()<=80,"方案名称过长");
                if ("published".equals(key)) check(Set.of("true","false").contains(value),"发布状态无效");
                if ("materialTechnique".equals(resource)) {
                    // 同名的 kind 只能使用目录五类，不接受来自检验或样衣单的值。
                    if ("kind".equals(key)) check(Arrays.stream(MaterialTechniqueKind.values())
                            .anyMatch(kind -> kind.equalsValue(value)), "工艺类别无效");
                    if ("keyword".equals(key)) check(value.length() <= 100, "工艺目录关键词过长");
                } else if ("materialGallery".equals(resource) || "materialGalleryCategory".equals(resource)) {
                    if ("keyword".equals(key)) check(value.length() <= 100, "材质关键词过长");
                } else if ("materialProcess".equals(resource)) {
                    // 原档及其主键属于用户选中的实际业务数据，不登记到公司的公共默认值。
                    if ("status".equals(key)) check(Set.of("DRAFT", "APPROVED").contains(value), "工序状态无效");
                    if ("keyword".equals(key)) check(value.length() <= 100, "工序关键词过长");
                } else if ("mpsSample".equals(resource)) {
                    if ("kind".equals(key)) check(Set.of("LOAN","RETURN").contains(value),"借还类型无效");
                    if ("keyword".equals(key)) check(value.length()<=100,"样衣单号过长");
                } else if ("kind".equals(key)) check(Set.of("FABRIC","ACCESSORY","FINISHED","AQL").contains(value),"方案类型无效");
                if("scheduleLocked".equals(key)) check(Set.of("true","false").contains(value),"锁排条件无效");
                if("requestType".equals(key)) check(Set.of("ORDER","SUPPLEMENT","INDEPENDENT").contains(value),"申购类型无效");
                if (Set.of("annualPlan", "annualAllocation").contains(resource) && "keyword".equals(key)) {
                    check(value.length() <= 100, "企划关键词过长");
                }
                if ("sourceType".equals(key)) {
                    // 通知单和检验单用同名参数，各自只接受业务枚举内的来源。
                    if (PageModule.valueOf(resource).notice()!=null)
                        check(Arrays.stream(NoticeKind.Source.values()).anyMatch(type -> type.name().equals(value)), "通知来源无效");
                    else check(Arrays.stream(InspectionSource.values()).anyMatch(type -> type.equalsValue(value)), "检验来源无效");
                }
                if ("inspectionType".equals(key))
                    check(Arrays.stream(InspectionType.values()).anyMatch(type -> type.equalsValue(value)), "检验方式无效");
                if ("workstationPlan".equals(resource) && "mode".equals(key)) {
                    check(Set.of("PERSON", "MACHINE").contains(value), "工位方案类型无效");
                }
                if ("workHours".equals(resource) && "keyword".equals(key)) {
                    check(value.length() <= 50, "计时单号过长");
                }
                if (Set.of("workstationPlan", "workstationEquipment").contains(resource) && "keyword".equals(key)) {
                    check(value.length() <= 100, "关键词过长");
                }
                if("status".equals(key)) {
                    var module=PageModule.valueOf(resource);
                    var stock=module.stock();
                    var cooperation=module.cooperation();
                    // 财务有独立的已冲销终态，检验单不允许套用库存的过账状态。
                    if (module.finance()!=null) {
                        // 以业务状态枚举为准，阻止保存当前页面无法识别的默认值。
                        check(Arrays.stream(FinanceKind.Status.values()).anyMatch(status -> status.name().equals(value)), "状态无效");
                    } else if (module == PageModule.workHours) {
                        check(Set.of("DRAFT", "APPROVED", "FINANCED", "VOID").contains(value), "计时状态无效");
                    } else if (module == PageModule.workstationEquipment) {
                        check(Set.of("ENABLED", "DISABLED").contains(value), "设备状态无效");
                    } else if (module == PageModule.workstationPlan) {
                        check(Set.of("DRAFT", "APPROVED", "VOID").contains(value), "方案状态无效");
                    } else if (module==PageModule.salesOrder) {
                        check(Set.of("DRAFT","SUBMITTED","APPROVED","CLOSED","VOID").contains(value),"状态无效");
                    } else if (module==PageModule.orderTask) {
                        check(Set.of("PENDING","ACCEPTED","COMPLETED","CANCELLED").contains(value),"任务状态无效");
                    } else if (module==PageModule.materialPricing) {
                        check(Set.of("DRAFT","APPROVED","DISABLED").contains(value),"定价状态无效");
                    } else if (module==PageModule.finishedInspection) {
                        check(Set.of("DRAFT","APPROVED","VOID").contains(value),"检验单状态无效");
                    } else if (module==PageModule.mpsSample) {
                        check(Set.of("DRAFT","APPROVED").contains(value),"样衣借还状态无效");
                    } else if (module == PageModule.annualPlan || module == PageModule.annualAllocation) {
                        check(Set.of("DRAFT", "APPROVED", "VOID").contains(value), "企划状态无效");
                    } else if (module==PageModule.mpsOrder) {
                        // 制单没有配库与转领料状态。
                        check(Set.of("DRAFT","APPROVED","VOID").contains(value),"制单状态无效");
                    } else if (module.notice()!=null) {
                        // 两类通知共用配库和转领料状态。
                        check(Arrays.stream(NoticeKind.Status.values()).anyMatch(status -> status.name().equals(value)), "通知状态无效");
                    } else if (module.supply()!=null && (module.supply().inspection() || module.supply().delivery() || module==PageModule.supplySchedule)) {
                        // 这些单据审核后可直接冲销，不使用库存过账状态。
                        check(Set.of("DRAFT","APPROVED","VOID","REVERSED").contains(value),"状态无效");
                    } else check(stock==null && cooperation==null ? value.matches("[A-Za-z0-9_]{1,32}")
                            : Set.of("DRAFT","APPROVED","VOID").contains(value)
                            || stock==StockKind.allocate && "CLOSED".equals(value)
                            || (stock!=null ? stock.posting : cooperation.posting) && "POSTED".equals(value),"状态无效");
                }
            });
            if (PageModule.valueOf(resource)==PageModule.orderTask) {
                String start=preset.base().get("dueStart"), end=preset.base().get("dueEnd");
                check(start==null || end==null || start.compareTo(end)<=0,"请指定有效的任务截止日期区间");
            }
            if (PageModule.valueOf(resource)==PageModule.mpsSample) {
                String start=preset.base().get("startDate"), end=preset.base().get("endDate");
                check(start==null || end==null || start.compareTo(end)<=0,"请指定有效的借还日期区间");
            }
            if (PageModule.valueOf(resource)==PageModule.finishedInspection) {
                String start=preset.base().get("startDate"), end=preset.base().get("endDate");
                check(start==null || end==null || start.compareTo(end)<=0,"请指定有效的送检日期区间");
            }
            if (PageModule.valueOf(resource)==PageModule.supplySchedule) {
                String start=preset.base().get("startDate"), end=preset.base().get("endDate");
                check(start==null && end==null || start!=null && end!=null && start.compareTo(end)<=0,"请指定有效的排产日期区间");
            }
            for(String code:preset.pins()) require(searchField(resource,before,code).searchable());
            for(var entry:preset.values().entrySet()){
                var f=searchField(resource,before,entry.getKey());
                var values=entry.getValue();
                require(f.searchable() && !values.isEmpty());
                // 公司人员筛选只能指定本人，发布人与普通查询共用可见员工目录。
                if (f.person()) {
                    check(values.equals(List.of(SELF_FILTER)), "全公司人员默认条件仅支持本人");
                    require(selfAvailable(staff()));
                } else normalize(f,values,true);
            }
            // 用最终保存的键和值核算长度，包含各项原有的 JSON 分隔符预算。
            int length = merged.values().entrySet().stream()
                    .mapToInt(entry -> entry.getKey().length() + entry.getValue().toString().length() + 8).sum();
            check(length <= 5000, "默认筛选条件过长");
            // 仅合并服务端旧值，不信任提交内容中夹带的无权字段。
            appearance = appearance.withPreset(merged);
        }
        rights.verify(before, fields, input.actions(), appearance);
        // 独立子资源不可从主档发布请求绕过查询权限。未改动的其他分组仍允许原样提交。
        if ("productItem".equals(resource)) {
            java.util.function.Predicate<Field> unavailable = field -> {
                var group = DetailColumn.technicalGroup(resource,field.section());
                return group != null && (!allowed(resource,"techQuery") || !ProductItemTechService.canViewGroup(access,group));
            };
            require(before.fields().stream().filter(unavailable).toList().equals(fields.stream().filter(unavailable).toList()));
        }
        if (!appearance.flows().equals(before.appearance().flows())) webhooks.verifyBindings(resource,before.appearance(),appearance);
        var actions = rights.buttons() ? input.actions() : before.actions();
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
            if (!previous.isEmpty()) appearance = appearance.without(previous.keySet());
            if(appearance.preset()!=null){
                var valid=new HashSet<String>();
                fields.stream().filter(f->f.active() && f.searchable()).forEach(f->valid.add(f.code()));
                staffFields(resource).keySet().forEach(k->valid.add("person_"+k));
                appearance=appearance.withPreset(appearance.preset().limited(k->k.startsWith("base:") || valid.contains(k)));
            }
            layout = JSON.writeValueAsString(new Layout(fields,actions,appearance));
        } catch (Exception ex) {
            throw new IllegalStateException("页面配置序列化失败",ex);
        }
        Long user = RequestUtil.getRequestUserId();
        check(dao.publish(resource,input.revision(),layout,user)==1,"页面已被其他人更新，请重新打开");
        if (!previous.isEmpty()) retireUnused(resource, previous, user);
        // 同一请求内后续读取也必须重新解析刚发布的定义，不能沿用旧目录。
        var context = RequestContextHolder.getRequestAttributes();
        if (context != null) {
            context.removeAttribute(CACHE, RequestAttributes.SCOPE_REQUEST);
            context.removeAttribute(CACHE + ".definitions", RequestAttributes.SCOPE_REQUEST);
        }
    }

    /** 业务写入先共享锁定设计行。发布取得独占锁之后再查值，有数据就回滚整个发布。 */
    void retireUnused(String resource, Map<String, Field> removed, Long user) {
        String used = dao.firstUsed(resource, removed.keySet());
        if (used != null) check(false, "「" + removed.get(used).name() + "」已有数据，只能停用");
        var codes = new HashSet<>(removed.keySet());
        removed.keySet().forEach(code -> codes.add(code + "_new"));
        if (removed.values().stream().anyMatch(Field::person)) {
            dao.retireRoleFields(resource+"Related", codes, user);
            dao.retireDirectFields(resource+"Related", codes, user);
        }
        dao.retireRoleFields(resource, codes, user);
        dao.retireDirectFields(resource, codes, user);
    }

    /**
     * 原业务提交成功后才尝试联动。检查调用权限 -> 读取当前发布的绑定 -> 有匹配动作时复核会话并入队。
     * 缺少权限或未绑定时不发送，复核或入队失败仅记录告警，避免重试已提交的业务。
     *
     * @param resource 原档案资源
     * @param trigger 控制器已成功执行的业务动作
     * @param records 经原操作校验的记录主键
     */
    public void notifySuccess(String resource, String trigger, List<Long> records) {
        notifySuccess(resource,trigger,records,trigger);
    }

    public void notifySuccess(String resource, String trigger, List<Long> records,String buttonAction) {
        try {
            // 独立按钮需要额外核对记录、查询权和页面版本，不能从业务成功联动进入。
            if (!allowed(resource, "webhook") || "manual".equals(trigger)) return;
            // 主操作可能已缓存旧布局，提交后重新核对绑定，避免继续使用已撤销的目标。
            var current=decode(dao.current(resource));
            if (!current.appearance().flows().isEmpty()) webhooks.afterSuccess(resource,current,buttonAction,records);
            current.actions().stream().filter(a -> a.trigger().equals(trigger))
                    .findFirst().ifPresent(action -> {
                        // 在业务事务期间撤销的会话不能触发额外外发。
                        RequestUtil.verifyCurrentSession();
                        // 仅按已发布的服务端别名入队，不传递表单内容。
                        notifications.enqueue(resource, action, records);
                    });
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

    /** 复核查询和字段权限 -> 依据单据实际参数名收集默认筛选项 -> 无权或未接入的模块返回空集合。 */
    private Set<String> baseFilters(String resource) {
        var allowed=new HashSet<String>();
        var module=PageModule.valueOf(resource);
        // 进口单的公司条件仅允许可见的单号、航次和状态。
        if (module==PageModule.financeImportBill) {
            if (allowed(resource,"query")) {
                for (var key : List.of("number","voyage","status")) if (access.canView(resource,key)) allowed.add(key);
            }
            return allowed;
        }
        // 不在公司筛选中保存责任人、客户、供应商等与当前账号来源范围绑定的主键。
        if (module == PageModule.materialTechnique) {
            // 选中的上级属于当前用户的记录范围，不放入公司默认值。
            if (!allowed(resource, "query")) return allowed;
            if (access.canView(resource, "kind")) allowed.add("kind");
            if (List.of("code", "name", "nameEn", "commonName", "remark").stream()
                    .anyMatch(key -> access.canView(resource, key))) allowed.add("keyword");
            return allowed;
        }
        if (module == PageModule.materialGallery || module == PageModule.materialGalleryCategory) {
            // 分类主键与受控原件不作为跨账号共享的默认筛选条件。
            var keys = module == PageModule.materialGallery ? List.of("name", "remark") : List.of("code", "name", "remark");
            if (allowed(resource, "query") && keys.stream().anyMatch(key -> access.canView(resource, key))) allowed.add("keyword");
            return allowed;
        }
        if (module == PageModule.materialProcess) {
            if (!allowed(resource, "query")) return allowed;
            if (access.canView(resource, "status")) allowed.add("status");
            if (access.canView(resource, "number") || access.canView(resource, "remark")) allowed.add("keyword");
            return allowed;
        }
        if (module == PageModule.workHours) {
            // 员工和月份由当前工资归属决定，不存为公司条件。
            if (!allowed(resource, "query")) return allowed;
            if (access.canView(resource, "status")) allowed.add("status");
            if (access.canView(resource, "number")) allowed.add("keyword");
            return allowed;
        }
        if (module == PageModule.workstationPlan || module == PageModule.workstationEquipment) {
            // 制单、班组和设备组仅可按当前使用者的可见范围选择，不能保存至公司默认条件。
            if (!allowed(resource, "query")) return allowed;
            if (access.canView(resource, "status")) allowed.add("status");
            if (module == PageModule.workstationPlan && access.canView(resource, "mode")) allowed.add("mode");
            List<String> searchable = module == PageModule.workstationPlan ? List.of("number", "remark")
                    : List.of("code", "name", "specification", "stationNo", "remark");
            if (searchable.stream().anyMatch(key -> access.canView(resource, key))) allowed.add("keyword");
            return allowed;
        }
        if (module==PageModule.orderTask || module==PageModule.qualityPlan || module==PageModule.materialPricing) {
            if (!allowed(resource,"query")) return allowed;
            if (module==PageModule.qualityPlan) {
                if (access.canView(resource,"name")) allowed.add("keyword");
                if (access.canView(resource,"kind")) allowed.add("kind");
                if (access.canView(resource,"published")) allowed.add("published");
            } else {
                if (access.canView(resource,"status")) allowed.add("status");
                if (module==PageModule.orderTask && access.canView(resource,"number")) allowed.add("number");
                if (module==PageModule.orderTask && access.canView(resource,"dueDate")) allowed.addAll(List.of("dueStart","dueEnd"));
            }
            return allowed;
        }
        if (module == PageModule.annualPlan || module == PageModule.annualAllocation) {
            if (!allowed(resource, "query")) return allowed;
            if (access.canView(resource, "status")) allowed.add("status");
            if (access.canView(resource, "number") || access.canView(resource, "remark")
                    || module == PageModule.annualPlan && access.canView(resource, "name")) allowed.add("keyword");
            return allowed;
        }
        // 新单据的日期参数名和销售单一致。
        boolean startDate = module==PageModule.finishedInspection || module.finance()!=null || module==PageModule.salesOrder || module==PageModule.mpsOrder || module==PageModule.mpsSample || module.notice()!=null;
        if (module.cooperation()!=null || module.stock()!=null || startDate || module==PageModule.supplySchedule
                || module.supply()!=null && (module.supply().inspection() || module.supply().delivery())) {
            if (!allowed(resource,"query")) return allowed;
            if (access.canView(resource,"status")) allowed.add("status");
            if (access.canView(resource,"number")) allowed.add("keyword");
            if (module==PageModule.supplySchedule) {
                if (access.canView(resource,"scheduleLocked")) allowed.add("scheduleLocked");
                if (access.canView(resource,"bizDate")) allowed.addAll(List.of("startDate","endDate"));
            }
            if (module==PageModule.mpsSample && access.canView(resource,"kind")) allowed.add("kind");
            if (module==PageModule.salesOrder && access.canView(resource,"shop")) allowed.add("shop");
            // 来源类型本身也受字段权保护，不把仓库和具体来源主键写入全公司默认值。
            if (module.notice()!=null && access.canView(resource,"sourceType")) allowed.add("sourceType");
            if (module.supply()!=null && module.supply().inspection()) {
                if (access.canView(resource,"sourceType")) allowed.add("sourceType");
                if (access.canView(resource,"inspectionType")) allowed.add("inspectionType");
            }
            // 检验列表无日期区间，财务区间起点与库存的请求参数不同。
            if (module.supply()==null && access.canView(resource,"date")) {
                // 使用各自分页接口的参数，不能将一个页面的筛选条件套给另一个页面。
                allowed.addAll(List.of(startDate ? "startDate" : "beginDate","endDate"));
            }
            return allowed;
        }
        if(!"trade_order".equals(module.table) || !allowed(resource,"query")) return allowed;
        if(access.canView(resource,"status")) allowed.add("status");
        if(resource.endsWith("Requisition") && access.canView(resource,"requestType")) allowed.add("requestType");
        if(access.canView(resource,"orderNo")) allowed.add("keyword");
        if(access.canView(resource,"lines") && access.canView(resource+"Line","po")) allowed.add("po");
        if(access.canView(resource,"orderDate")) allowed.addAll(List.of("beginDate","endDate"));
        return allowed;
    }

    private Field searchField(String resource,Publication page,String code) {
        if (!code.startsWith("person_")) {
            // 代录人只能看本人报价，不能通过筛选结果、命中数量和公司默认条件探测其他报价。
            var selected = field(resource, page, code);
            if ("srmBid".equals(resource) && "quotes".equals(selected.section())) require(SrmBidService.canFilterQuotes(access));
            return selected;
        }
        var f=staffFilter(resource,code.substring(7));
        require(f!=null);
        return f;
    }

    private Field staffFilter(String resource,String key) {
        String label=staffFields(resource).get(key);
        boolean detail="lineEmployee".equals(key);
        if(label==null || !allowed(resource,"query") || !canSelectStaff()
                || !access.canView(resource,detail?"employeeId":key) || detail && !access.canView(resource,"lines")) return null;
        return new Field("person_"+key,label,Kind.USER,null,"record",true,false,true,false,true);
    }

    /**
     * 步骤一 -> 限定原档查询权 -> 步骤二 -> 复用可见性规则，排除明细，不计算填写权限及整套选项。
     * @param resource 由工作簿枚举确定的真实来源
     * @return 仅供服务内选择显示列的只读定义
     */
    Schema referenceSchema(String resource) {
        // 新增入口不自动取得引用查看权。
        require(allowed(resource, "query"));
        var page = pages().get(resource);
        // 迁移尚未发布此布局时拒绝读取，不从关联页面补猜定义。
        require(page != null);
        // 与正式表单共用启用状态、字段授权和人员姓名权限。
        var fields = page.fields().stream().filter(field -> !field.detail() && visible(resource, field))
                .map(field -> new Visible(field, false, false, List.of())).toList();
        return new Schema(page.revision(), fields, List.of(), page.appearance());
    }

    /**
     * 步骤一 -> 按已经核验的主键、授权列批读 -> 步骤二 -> 仅解析本批使用的员工及选项
     * -> 步骤三 -> 对缺少任一授权名称的单元格整格隐藏，返回其余可展示文本。
     * @param resource 原档资源
     * @param ids 已经过业务范围校验的本地主键
     * @param columns 来自本次 referenceSchema 的可见主表列
     * @return 按来源主键定位的只读展示值，原始人员和字典键均留在服务内
     */
    Map<Long, Map<String, String>> referenceValues(String resource, List<Long> ids, List<Visible> columns) {
        // 空输入禁止触发无条件读取。
        if (ids.isEmpty() || columns.isEmpty()) return Map.of();
        // 使用工作簿同一主档读取，不读取隐藏列、明细和版本快照。
        var data = read(resource, ids, columns.stream().map(item -> item.field().code()).toList());
        // 选项按实际使用的主键去重，员工与字典分开，不能互相补值。
        var staff = referenceLabels(columns, data, true);
        var options = referenceLabels(columns, data, false);
        // 只遍历可见字段，文本保留前导井号，零和小数不经过浮点转换。
        Map<Long, Map<String, String>> output = new HashMap<>();
        for (var id : ids) {
            var current = data.getOrDefault(id, Map.of());
            Map<String, String> display = new LinkedHashMap<>();
            for (var column : columns) {
                var field = column.field();
                var raw = current.get(field.code());
                if (raw == null || raw.isEmpty()) continue;
                if (!field.choice()) {
                    display.put(field.code(), PageWorkbook.reportText(column, raw));
                    continue;
                }
                // 只在每一项都可见、未停用且属于指定字典时输出，不以失效提示回显内部主键。
                var choices = field.person() ? staff : options;
                var labels = raw.stream().map(choices::get).filter(Objects::nonNull)
                        .filter(choice -> field.person() || Objects.equals(field.dictionary(), choice.code()))
                        .map(Choice::label).toList();
                if (labels.size() == raw.size()) display.put(field.code(), String.join("、", labels));
            }
            // 整行没有可显示值时，不提供额外的档案存在性信号。
            if (!display.isEmpty()) output.put(id, display);
        }
        return output;
    }

    /**
     * 步骤一 -> 合并当前授权字段所用的同类选项 -> 步骤二 -> 分批解析并索引合法显示名。
     * @param columns 本请求通过可见性检查的列
     * @param data 主档当前可见列的原值
     * @param people 是否解析员工姓名
     * @return 仅在本次投影中使用的主键与选项对应关系
     */
    private Map<String, Choice> referenceLabels(List<Visible> columns, Map<Long, Map<String, List<String>>> data,
                                                boolean people) {
        // 本批共用同一员工姓名范围，不因来源不同而扩大。
        var keys = columns.stream().map(Visible::field).filter(field -> field.choice() && people == field.person())
                .flatMap(field -> data.values().stream().flatMap(row -> row.getOrDefault(field.code(), List.of()).stream()))
                .distinct().toList();
        if (keys.isEmpty()) return Map.of();
        // 只读授权范围内的员工，岗职或档案权限不能代替员工范围。
        var scope = people ? staffResolver.employeeNameScope() : null;
        Map<String, Choice> labels = new HashMap<>();
        // 多选字段总量可超过单次主键上限，按固定批量绑定参数，禁止逐行或逐字典查询。
        for (int start = 0; start < keys.size(); start += 1000) {
            var chunk = keys.subList(start, Math.min(start + 1000, keys.size()));
            var choices = people ? dao.referenceStaff(scope, chunk) : dao.referenceChoices(chunk);
            for (var choice : choices) {
                if (choice.label() != null && !choice.label().isBlank()) labels.put(choice.id(), choice);
            }
        }
        return labels;
    }

    /** 与工作簿和引用入口共用款类门禁，不能通过空主键绕过。 */
    static void requireProductStage() {
        require(granted("product:item:queryFormalItem") || granted("product:item:queryDesignItem"));
    }

    /** 独立款号表单的目录允许仅有新增权的用户使用，仍须获准进入至少一个款类。 */
    public Schema productItemSchema() {
        requireProductStage();
        return schema("productItem");
    }

    /** 验证查询或新建入口 -> 过滤不可见列及选项 -> 返回授权后的页面与默认条件。 */
    public Schema schema(String resource) {
        // 日历按月生成，新增填写受生成操作授权。
        require(allowed(resource,"query") || allowed(resource,"add") || allowed(resource,"create")
                || "workday".equals(resource) && allowed(resource,"generate"));
        var page = pages().get(resource);
        var result = new ArrayList<Visible>();
        Map<String,List<Choice>> options = new HashMap<>();
        for (var f : page.fields()) {
            if (!visible(resource,f)) continue;
            var values = f.person() ? staff() : f.choice() ? options.computeIfAbsent(f.dictionary(),code -> dao.choices(code,false)) : List.<Choice>of();
            boolean writable = !f.detail() || DetailColumn.technicalGroup(resource, f.section()) == null
                    || technicalWritable(resource,f.section());
            // 货品规格由发号和款号编辑共用，对照另有维护动作。无整组编辑权时不显示必填输入。
            if ("productItem".equals(resource) && f.detail()) {
                if ("skus".equals(f.section())) writable = access.canEdit(resource,"skus");
                if ("mappings".equals(f.section())) writable = access.canEdit(resource,"mappings") && allowed(resource,"mapping");
            }
            var partner = f.detail() ? PartnerRows.find(resource,f.section()) : null;
            if (partner != null) {
                result.add(new Visible(f,partner.create() && access.canEdit(resource,f.code()+"_new"),
                        partner.update() && access.canEdit(resource,f.code()),values));
                continue;
            }
            // 每次归还只追加新事件，历史动态值不允许修改。
            // 员工技能只在已保存的员工下维护，新增行用独立动作，不借用员工建档权限。
            if ("personnelEmployee".equals(resource) && "operationSkills".equals(f.section())) {
                result.add(new Visible(f, EmployeeSkillAccess.rowWritable(access, true) && access.canEdit(resource, f.code() + "_new"),
                        EmployeeSkillAccess.rowWritable(access, false) && access.canEdit(resource, f.code()), values));
                continue;
            }
            if ("sampleLoan".equals(resource) && f.detail() && "returns".equals(f.section())) {
                result.add(new Visible(f,allowed(resource,"partialReturn") && access.canEdit("sampleLoanCreate","returnQuantity")
                        && access.canEdit(resource,f.code()+"_new"),false,values));
                continue;
            }
            // 需求、报价和评分明细都是一次录入。新增权限和整组权限须同时满足，历史版本只读。
            if (f.detail() && ("srmBid".equals(resource) || "srmScore".equals(resource))) {
                // 报价只在比价授权下提供主表筛选，代录时保留行内输入和原始校验。
                boolean quote = "quotes".equals(f.section());
                // 同一设计按当前操作者裁剪，不改变其他账号的公司筛选配置。
                var column = quote && f.searchable() && !SrmBidService.canFilterQuotes(access)
                        ? new Field(f.code(), f.name(), f.kind(), f.dictionary(), f.anchor(), false, f.inList(),
                                f.active(), f.required(), f.serverValidate(), f.rule()) : f;
                // 业务操作和明细组新增权独立于单列新增权。
                boolean create = allowed(resource, quote ? "quote" : "srmScore".equals(resource) ? "submit" : "add")
                        && access.canEdit(resource + "Create", f.section()) && access.canEdit(resource, f.code() + "_new");
                // 原业务负责归属和版本，设计结构永远不给历史明细修改入口。
                result.add(new Visible(column, create, false, values));
                continue;
            }
            result.add(new Visible(f,writable && access.canEdit(resource,f.code()+"_new"),
                    writable && access.canEdit(resource,f.code()),values));
        }
        var staffFilters=staffFields(resource).keySet().stream().sorted().map(key->staffFilter(resource,key))
                .filter(Objects::nonNull).map(f->new Visible(f,false,false,staff())).toList();
        return new Schema(page.revision(),result,allowed(resource,"webhook") && allowed(resource,"query")
                // 目标下线后不再展示无法执行的按钮，配置仍保留在设计端，旧页面调用时还会再次检查。
                ? page.actions().stream().filter(a -> "manual".equals(a.trigger()) && notifications.targets().contains(a.target()))
                    .map(Action::label).toList() : List.of(),page.appearance().runtime(
                        key -> access.canView(resource, key), key -> access.canViewMappedColumn(resource, key),
                        result, staffFilters, baseFilters(resource)), staffFilters);
    }

    @jakarta.annotation.Resource
    @org.springframework.context.annotation.Lazy
    private com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver staffResolver;

    private boolean canSelectStaff() {
        return granted("system:user:query") && access.canView("systemUser","realName");
    }

    /**
     * 步骤一 -> 读取执行人主键，无有效身份时不启用本人 -> 步骤二 -> 在当前已授权且姓名有效的目录中按主键精确匹配。
     * @param people 按员工查询权、姓名权和员工数据范围裁剪的目录
     * @return 是否可以为当前身份使用本人筛选
     */
    private static boolean selfAvailable(List<Choice> people) {
        // 代办按实际执行身份匹配，同名、其他部门的员工不能代替本人。
        var user = RequestUtil.getRequestUserId();
        if (user == null || user <= 0) return false;
        // 保持长主键原文，不能按选项顺序或姓名判断身份。
        var id = user.toString();
        return people.stream().anyMatch(choice -> id.equals(choice.id()));
    }

    /**
     * 单次请求内共用的员工姓名范围与已授权姓名目录，确保筛选范围与展示裁剪使用同一份员工集合。
     *
     * @param scope 本次员工姓名目录对应的数据权限范围
     * @param people 该范围内未删除、未停用、姓名非空且非开放服务身份的员工业态选项
     * @author Codex
     * @since 2026/12/31
     */
    private record StaffDirectory(ResolvedDataScope scope, List<Choice> people) {}

    /**
     * 同一请求共用一次员工范围和姓名目录，筛选不可另行扩大授权。
     *
     * 执行流程：步骤一 -> 校验员工查询操作权与姓名查看权 -> 步骤二 -> 读取当前请求上下文与缓存键，
     * 命中已缓存的员工目录时直接返回 -> 步骤三 -> 未命中时先解析员工姓名范围，再按同一范围查询员工目录并组装目录对象
     * -> 步骤四 -> 请求上下文存在时写入请求级缓存，各分支汇合返回目录对象。
     *
     * @return 当前请求的员工姓名范围及对应姓名目录，范围与目录严格配套
     */
    private StaffDirectory staffDirectory() {
        // 每次读取前先复核员工查询与姓名查看权限，避免同一请求内撤权后命中旧缓存
        require(canSelectStaff());
        // 当前线程绑定的 Servlet 请求属性，非请求线程（如离线构造）可能为空
        var ctx=RequestContextHolder.getRequestAttributes();
        // 请求级缓存键，沿用原员工目录缓存键后缀，值类型固定为 StaffDirectory
        var key=CACHE+".staff";
        // 请求缓存已存在本类型目录时直接复用，避免同请求多次查询员工表和重复解析范围
        if(ctx!=null && ctx.getAttribute(key,RequestAttributes.SCOPE_REQUEST) instanceof StaffDirectory saved)
            return saved;
        // 从数据权限解析器读取当前操作者真实的员工姓名范围，不接收请求参数传入的范围
        var scope=staffResolver.employeeNameScope();
        // 旧数据可能仅含制表符或全角空格，和引用、工作簿一样，空白姓名不能作为人员候选或筛选依据。
        var people = dao.staff(scope).stream().filter(choice -> choice.label() != null && !choice.label().isBlank()).toList();
        // 本次请求的显示与筛选使用同一批有效姓名及员工范围。
        var directory = new StaffDirectory(scope, people);
        // 请求上下文可用时缓存本组合对象，供本请求后续回填、引用和筛选共享
        if(ctx!=null) ctx.setAttribute(key,directory,RequestAttributes.SCOPE_REQUEST);
        return directory;
    }

    /**
     * 返回当前请求共用的已授权员工姓名目录。
     *
     * 执行流程：步骤一 -> 读取共用员工目录（内部复核员工姓名权限与请求级缓存） -> 步骤二 -> 返回目录中的选项列表。
     *
     * @return 已授权且在职可用的员工选项列表，不含无姓名员工
     */
    private List<Choice> staff() {
        // 复用同一请求的员工目录组合对象，提取姓名选项供 schema、回填和筛选值校验使用
        return staffDirectory().people();
    }

    private Set<String> staffIds() {
        return staff().stream().map(Choice::id).collect(java.util.stream.Collectors.toSet());
    }

    /** 只有姓名可见且操作人在当前人员范围内时，才回显历史姓名。 */
    String auditOperator(Long operator, String name) {
        return operator != null && canSelectStaff() && staffIds().contains(operator.toString()) ? name : null;
    }

    /** 多选中含不可见员工时整格保留在库中，既不泄漏也不让表单回写部分名单。 */
    private void protectPeople(String resource, Map<Long,Map<String,List<String>>> data, List<String> codes) {
        var keys=pages().get(resource).fields().stream().filter(Field::person).map(Field::code).filter(codes::contains).toList();
        if(keys.isEmpty()) return;
        var visibleIds=staffIds();
        data.values().forEach(row->row.entrySet().removeIf(e->keys.contains(e.getKey()) && !visibleIds.containsAll(e.getValue())));
    }

    /**
     * 详情会将越权的人员值整格隐藏，Webhook 不能误作空值发送。确认映射与记录范围后仅核查实际外发的人员列。
     * @param resource 单据资源
     * @param schema 当前权限裁剪后的字段目录
     * @param paths 模板已核准的字段路径
     * @param ids 业务服务已回读的单头主键
     * @param selection 已核验归属的选行，无选行时核查全部明细；任一越权整批拒发
     */
    void requireMappedPeople(String resource,Schema schema,Set<String> paths,Collection<Long> ids,WebhookPayload.Selection selection) {
        var codes=new ArrayList<String>();
        var selected=new ArrayList<String>();
        for (var entry:schema.fields()) {
            var f=entry.field();
            if (!f.person()) continue;
            String group=f.detail() ? DetailColumn.group(f.section()) : "";
            if (!paths.contains((f.detail() ? group+".rowExtensions." : "extensions.")+f.code())) continue;
            codes.add(f.code());
            if (selection!=null && group.equals(selection.section())) selected.add(f.code());
        }
        if (codes.isEmpty()) return;
        var rows=selection==null ? List.<String>of() : selection.ids();
        require(staffIds().containsAll(dao.mappedPeople(resource,ids,codes,selected,rows)));
    }

    private boolean visible(String resource, Field field) {
        // 工序技能的明细筛选与读取均需通过员工、工序和具体操作的完整授权。
        if ("personnelEmployee".equals(resource) && "operationSkills".equals(field.section())
                && !EmployeeSkillAccess.visible(access)) return false;
        // 分项入口要求同时查看采购价和状态，筛选和导出也不可旁路。
        if ("materialPricing".equals(resource) && "parts".equals(field.section())
                && (!access.canView(resource,"price") || !access.canView(resource,"status"))) return false;
        if ("sampleLoan".equals(resource) && field.detail() && "returns".equals(field.section())
                && (!access.canView(resource,"lines") || !allowed(resource,"partialReturn") && !allowed(resource,"returnHistory"))) return false;
        // 混合单失去行类型查看权时，明细不可见，也不能用隐藏的动态列推断命中记录。
        if (field.detail() && ("cooperationProcess".equals(resource) || "cooperationMaterial".equals(resource))
                && !access.canView(resource,"lineType")) return false;
        if (field.detail() && DetailColumn.adjustment(field.section())
                && (!access.canView(resource,"lines") || !access.canView(resource,"quantity")
                || !access.canView(resource,"status") || !access.canView(resource,"adjustmentStatus"))) return false;
        if (!field.active() || !access.canView(resource,field.code()) || field.person() && !canSelectStaff()) return false;
        if (!field.detail() || "productItemRoute".equals(resource)) return true;
        var partner = PartnerRows.find(resource,field.section());
        if (partner != null) return partner.view();
        // 报价依附于询价需求行，需求不可见时不提供报价动态列。
        if ("srmBid".equals(resource) && "quotes".equals(field.section()) && !access.canView(resource, "lines"))
            return false;
        // 工序档案撤权后，动态筛选、导入导出和推送都不能反查制单工序。
        if ("mpsOrder".equals(resource) && "steps".equals(field.section()) && !MpsService.canViewSteps(access))
            return false;
        // 对照依赖组成和套装规格，缺任一查看权都不能通过筛选、工作簿或 Webhook 查询。
        if ("productItem".equals(resource) && "mappings".equals(field.section())
                && (!access.canView(resource,"parts") || !access.canView(resource,"skus"))) return false;
        String technical = DetailColumn.technicalGroup(resource,field.section());
        if (technical != null)
            return allowed(resource,"query") && allowed(resource,"techQuery") && ProductItemTechService.canViewGroup(access,technical);
        return access.canView(resource, DetailColumn.permission(field.section()));
    }

    /** 独立审核组必须先能查看审核锁。实际状态仍由业务服务持锁复核。 */
    private boolean technicalWritable(String resource, String section) {
        return allowed(resource,"query") && allowed(resource,"techQuery")
                && allowed(resource,"update") && allowed(resource,"techSave")
                && ProductItemTechService.canViewState(access,DetailColumn.technicalGroup(resource,section));
    }

    public interface Row {
        Long getId();
        void setExtensions(Map<String,List<String>> values);
    }

    /** 使用本页可见的主记录主键 -> 批量读取该主记录的动态值。 */
    public void fill(String resource, List<? extends Row> rows) {
        // 普通业务单据的展示主键就是动态字段归属键。
        fill(resource, rows, Row::getId);
    }

    /**
     * 读取可见主表字段 -> 按可信来源主键去重批量读取 -> 裁剪人员再按行回填，空页或无权时直接返回。
     * @param resource 持有动态值的业务资源
     * @param rows 已由业务查询核验权限的记录
     * @param owner 取业务服务已核验的归属主键，SKU 映射使用所属款号，历史版本使用各自的历史记录键
     */
    public <T extends Row> void fill(String resource, List<T> rows, Function<T, Long> owner) {
        // 未命中记录时不加载布局和值。
        if (rows.isEmpty()) return;
        // 排除明细、停用和当前身份不可见的列。
        List<String> codes = pages().get(resource).fields().stream().filter(f -> !f.detail() && visible(resource,f)).map(Field::code).toList();
        if (codes.isEmpty()) return;
        // 同款不同规格只查一份值，避免重复参数和重复读取。
        var data = read(resource, rows.stream().map(owner).distinct().toList(), codes);
        // 在回填前剔除不可见的人员值。
        protectPeople(resource,data,codes);
        // 保持业务行自身的主键不变，按来源取值。
        rows.forEach(r -> r.setExtensions(data.getOrDefault(owner.apply(r),Map.of())));
    }

    private Map<Long,Map<String,List<String>>> read(String resource, List<Long> records, Collection<String> codes) {
        Map<Long,Map<String,List<String>>> result = new HashMap<>();
        for (var cell : dao.cells(resource,records,codes)) {
            result.computeIfAbsent(cell.recordId(),key -> new LinkedHashMap<>())
                    .computeIfAbsent(cell.fieldCode(),key -> new ArrayList<>()).add(cell.storedValue());
        }
        return result;
    }

    /**
     * 校验公司对主字段追加的约束，不代替业务规则。仅处理本次有权填写的项目。
     * @param resource 业务入口确定的资源
     * @param row 已按权限合并及规范化的完整实体
     * @param old 锁定或按版本读取的原实体，新增时为空
     * @throws BusinessException 新建时缺值，或编辑时清空已填写的必填属性
     */
    public void validateRequired(String resource, Object row, Object old) {
        // 与当前业务写事务共用设计行的共享锁，防止校验期间切换配置。
        var appearance = decode(dao.current(resource)).appearance();
        if (appearance.requiredFields().isEmpty() && appearance.valueRules().isEmpty()) return;
        // 单据新增独立授权。历史三档与排产三档沿用原写权，已拆出新增权限的字段优先使用对应资源。
        var module = PageModule.valueOf(resource);
        java.util.function.Predicate<String> writable = key -> {
            // 按板收货、发退和结算的工序只能沿原单继承，不能让新配置倒逼历史单补档。
            if (module == PageModule.stockIncoming && "incomingProcessIds".equals(key)
                    && row instanceof IncomingEntity incoming && incoming.getSourceId() != null) return false;
            boolean separate = old == null && ((!module.original() && !module.aps())
                    || access.definition(resource + "Create", key) != null);
            return access.canView(resource, key) && access.canEdit(separate ? resource + "Create" : resource, key);
        };
        // 属性名只从固定白名单取值，不能通过页面配置读取嵌套字段。
        var allowed = configurable(resource);
        var current = new BeanWrapperImpl(row);
        var previous = old == null ? null : new BeanWrapperImpl(old);
        for (var entry : appearance.valueRules().entrySet()) {
            String key=entry.getKey();
            if (!allowed.contains(key) || !entry.getValue().serverValidate() || !writable.test(key)) continue;
            var value=current.getPropertyValue(key);
            if (blank(value)) continue;
            var prior=previous==null ? null : previous.getPropertyValue(key);
            if (Objects.equals(value,prior) || value instanceof BigDecimal n && prior instanceof BigDecimal p && n.compareTo(p)==0) continue;
            entry.getValue().validate(List.of(value.toString()),"「"+access.definition(resource,key).fieldName()+"」");
        }
        for (String key : appearance.requiredFields()) {
            if (!allowed.contains(key) || appearance.clientOnlyFields().contains(key) || !writable.test(key)) continue;
            // 历史空值允许原样保留，但填写后不可再清空。
            if (!blank(current.getPropertyValue(key)) || previous != null && blank(previous.getPropertyValue(key))) continue;
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "请填写必填字段「"
                    + access.definition(resource,key).fieldName().replaceFirst("\\s*ID$", "") + "」");
        }
    }

    /** 判断实体原值是否为空。数字零、布尔假都是有效的业务值。 */
    private static boolean blank(Object value) {
        return value == null || value instanceof CharSequence text && text.toString().isBlank()
                || value instanceof Collection<?> list && list.isEmpty();
    }

    /**
     * 共享锁定当前设计发布行并核对草稿版本，防止按过期布局提交动态值。
     *
     * 执行流程：步骤一 -> 以共享锁读取当前已发布页面记录 ->
     * 步骤二 -> 比对传入版本与当前生效版本，不匹配时抛出参数错误。
     *
     * @param resource 已登记的页面资源编码
     * @param revision 客户端草稿携带的页面发布版本
     */
    public void verifyRevision(String resource, Integer revision) {
        // 复用设计行共享锁，确保事务内后续动态校验与写入基于同一发布版本。
        var page = dao.current(resource);
        // 校验草稿发布版本与当前生效版本一致，不一致时拒绝提交。
        check(page != null && Objects.equals(page.revision(), revision), "页面设计已变更，请刷新后重试");
    }

    /**
     * 原业务生成主键 -> 复核当前身份及动态字段 -> 仅写入变化值，缺键保留原值，空数组明确清空。
     * @param resource 原业务指定的资源
     * @param record 主键
     * @param patch 本次修改
     * @param create 是否新增
     * @return 是否实际写入
     * @throws BusinessException 权限或校验失败时回滚原业务
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public boolean save(String resource, Long record, Map<String,List<String>> patch, boolean create) {
        // 保存成功的新增业务参与既有通知流程，草稿预检不参与。
        if(create) BusinessWebhookAdvice.inserted(resource,record);
        return !processPatch(resource, record, patch, create, true).isEmpty();
    }

    /**
     * 由准入申请人预检待审批资料。使用本人的字段授权 -> 规范化差异 -> 只返回申请值，不更新主档。
     * 审批生效仍须在原业务锁和当前权限下重新调用 save。
     * @param resource 实际变更的业务资源
     * @param record 已核验的主键，新档可为空
     * @param patch 申请填写的字段
     * @param create 是否新档
     * @return 通过校验的差异，不含未修改的旧值
     * @throws BusinessException 含越权、无效或必填缺失的字段时拒绝申请
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public Map<String,List<String>> validatePatch(String resource, Long record, Map<String,List<String>> patch, boolean create) {
        // 预检不得写入主档、发布通知或记录档案变更。
        return processPatch(resource, record, patch, create, false);
    }

    /**
     * 锁定已发布结构 -> 执行新增必填及逐键权限检查 -> 比较规范值，预检只返差异，保存同时写值和审计。
     * @param resource 已授权业务资源
     * @param record 记录主键，新建预检时可为空
     * @param patch 请求中的字段补丁
     * @param create 是否新增
     * @param persist 是否写入原单
     * @return 已规范化的差异
     * @throws BusinessException 动态字段不合法或无权填写时拒绝
     */
    private Map<String,List<String>> processPatch(String resource, Long record, Map<String,List<String>> patch,
                                                 boolean create, boolean persist) {
        // 新建即使没有扩展容器也必须检查，不可通过省略请求属性跳过必填。
        if (patch==null) patch=Map.of();
        if (!create && patch.isEmpty()) return Map.of();
        check(patch.size()<=100,"字段过多");
        // 单独校验动态字段的新建权限；编辑时允许未填写的旧数据继续为空。
        var layout = decode(dao.current(resource));
        if (create) {
            for (var f : layout.fields()) {
                if (f.detail() || !f.enforced() || !visible(resource,f) || !access.canEdit(resource,f.code()+"_new")) continue;
                check(patch.get(f.code())!=null && !patch.get(f.code()).isEmpty(),"请填写必填字段「"+f.name()+"」");
            }
        }
        if (patch.isEmpty()) return Map.of();
        // 新档申请尚无主键，不能用其他档案的标识试探已保存的动态值。
        Map<String,List<String>> old = !persist && create ? Map.of()
                : read(resource,List.of(record),patch.keySet()).getOrDefault(record,Map.of());
        // 仅记录按当前权限校验过的差异。
        var changes = new LinkedHashMap<String,List<String>>();
        for (var entry : patch.entrySet()) {
            // 由发布定义定位主表列，不能夹带明细值。
            var f = field(resource,layout,entry.getKey());
            require(!f.detail());
            require(access.canEdit(resource,f.code()+(create ? "_new" : "")));
            if(f.person()) require(staffIds().containsAll(old.getOrDefault(f.code(),List.of())));
            var values = normalize(f,entry.getValue(),false);
            if (values.equals(old.getOrDefault(f.code(),List.of()))) continue;
            check(!f.enforced() || !values.isEmpty(),"请填写必填字段「"+f.name()+"」");
            if (f.rule()!=null) f.rule().validate(values,"「"+f.name()+"」");
            if (persist) {
                // 主档生效时按字段替换，申请预检不触碰原值。
                dao.clear(resource,record,f.code());
                for (int i=0; i<values.size(); i++) {
                    // 保留申请中的选项顺序。
                    dao.store(ids.nextLongId(),resource,record,f.code(),i,values.get(i),RequestUtil.getRequestUserId());
                }
            }
            // 已验证的值允许进入待审批内容。
            changes.put(f.code(),values);
        }
        // 仅对真实变更投递审计。
        if (persist && !changes.isEmpty() && extensionAudit != null) extensionAudit.header(resource,record,create,old,changes);
        return changes;
    }

    /** 只将明细值附到业务服务已经授权返回的原行，不通过主档扩展、选择器或只读投影转发。 */
    public <T extends DetailColumn> void fillRows(String resource, Long parent, String group, List<T> rows,
                                                   java.util.function.Function<T,Long> key) {
        if (rows == null || rows.isEmpty()) return;
        var codes = pages().get(resource).fields().stream()
                .filter(f -> f.detail() && DetailColumn.group(f.section()).equals(group) && visible(resource,f))
                .map(Field::code).toList();
        if (codes.isEmpty()) return;
        var values = detailValues(resource,parent,codes);
        protectPeople(resource,values,codes);
        for (var row : rows) row.setRowExtensions(values.getOrDefault(key.apply(row), Map.of()));
    }

    /**
     * 同步工序是复制新行，不能借来源的隐藏列或已停用列在目标建立新值。
     * @param source 工序领域服务已持锁并核验范围的开发工序主键
     */
    public void checkProcessTransfer(Long source) {
        // 按当前持久化设计逐列校验，不能根据已被裁剪的返回对象反推原值是否存在。
        String resource = PageModule.materialProcess.name();
        var definitions = decode(dao.current(resource)).fields().stream().filter(Field::detail)
                .collect(Collectors.toMap(Field::code, Function.identity()));
        if (definitions.isEmpty()) return;
        var stored = detailValues(resource, source, List.copyOf(definitions.keySet()));
        for (var row : stored.values()) {
            for (var entry : row.entrySet()) {
                var column = definitions.get(entry.getKey());
                require(column != null && column.active() && visible(resource, column)
                        && access.canEdit(resource, column.code() + "_new"));
                if (column.person()) require(staffIds().containsAll(entry.getValue()));
            }
        }
    }

    private Map<Long,Map<String,List<String>>> detailValues(String resource, Long parent, List<String> codes) {
        Map<Long,Map<String,List<String>>> data = new LinkedHashMap<>();
        for (var cell : dao.detailCells(resource,parent,codes)) {
            data.computeIfAbsent(cell.rowId(), k -> new LinkedHashMap<>())
                    .computeIfAbsent(cell.fieldCode(), k -> new ArrayList<>()).add(cell.storedValue());
        }
        return data;
    }

    /**
     * 只接收原服务已校验归属且整组同步的表单。oldKeys 是原行身份，newKeys 是本次事务已分配的真实主键。
     * 重建式明细换键时也迁移隐藏和停用列，未提交的组不触碰。跨列授权与新增行、修改行分别校验。
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public boolean saveRows(String resource, Long parent, String group, List<? extends DetailColumn> rows,
                            List<Long> oldKeys, List<Long> newKeys, boolean creatingParent) {
        return saveRows(resource,parent,group,rows,oldKeys,newKeys,creatingParent,null,null);
    }

    /**
     * 已持有主档行锁的增量操作。执行流程：保留未涉及的兄弟行 -> 校验提交行及显式删除行 -> 同事务写回。
     * @param removed 业务层已复核归属并删除的旧主键，空集表示不删行
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public boolean saveRowChanges(String resource, Long parent, String group, List<? extends DetailColumn> rows,
                                  List<Long> oldKeys, List<Long> newKeys, Set<Long> removed) {
        return saveRows(resource,parent,group,rows,oldKeys,newKeys,false,Objects.requireNonNull(removed),null);
    }

    /**
     * 按已授权单据或历史申请及行主键批量回填动态值。PO 配码和分码明细共用物理行，一并读取。
     * @param resource 已通过业务权限校验的资源
     * @param group 实际存储行组，与单张单据的 fillRows 一致
     * @param snapshots 已按原单范围裁剪的主键及所属明细
     * @param key 已核实归属的明细行键
     */
    public <T extends DetailColumn> void fillSnapshots(String resource, String group, Map<Long,List<T>> snapshots,
                                                        Function<T,Long> key) {
        if (snapshots.isEmpty()) return;
        // 先按各自展示分组复核动态列和父组查看权，再合并共用行键的列。
        var codes = pages().get(resource).fields().stream()
                .filter(f -> f.detail() && group.equals(DetailColumn.group(f.section())) && visible(resource,f)).map(Field::code).toList();
        if (codes.isEmpty()) return;
        Map<Long,Map<Long,Map<String,List<String>>>> values = new HashMap<>();
        for (var cell : dao.snapshotCells(resource,snapshots.keySet(),codes)) {
            values.computeIfAbsent(cell.recordId(), k -> new HashMap<>())
                    .computeIfAbsent(cell.rowId(), k -> new LinkedHashMap<>())
                    .computeIfAbsent(cell.fieldCode(), k -> new ArrayList<>()).add(cell.storedValue());
        }
        values.forEach((id,data) -> {
            protectPeople(resource,data,codes);
            for (var row : snapshots.get(id)) row.setRowExtensions(data.getOrDefault(key.apply(row),Map.of()));
        });
    }

    /**
     * 锁定当前设计 -> 按已锁定的来源读取全部主表动态值 -> 无值时跳过，否则复核会话并按全新历史主键批量追加。
     * 冻结过程不向启用者输出数据，也不因其字段权限不全而截断历史。回读时仍按当前字段及人员权限裁剪。
     * @param resource 已通过业务授权的原档资源
     * @param parent 已校验版本、状态并持锁的原档主键
     * @param history 刚写入的独立历史主键，禁止使用客户端提供的键
     * @throws BusinessException 原档与历史键冲突或会话失效，随启用事务回滚
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void saveHeaderSnapshot(String resource, Long parent, Long history) {
        // 原档与历史必须隔离，历史记录绝不能覆盖原档扩展值。
        check(history != null && !history.equals(parent), "历史记录标识无效");
        // 主表字段与明细列共用设计目录，后者由各自的行键冻结。
        var codes = decode(dao.current(resource)).fields().stream().filter(field -> !field.detail()).map(Field::code).toList();
        if (codes.isEmpty()) return;
        // 保留原始精度和多选顺序，不用展示标签代替字典值或人员键。
        var values = read(resource, List.of(parent), codes).get(parent);
        if (values == null) return;
        // 写历史前再次校验会话，失败由上层事务撤销启用。
        RequestUtil.verifyCurrentSession();
        // 通用值表约定主表行键为零，复用同一批量写入过程，不清空任何已有值。
        insertDetails(resource, history, Map.of(0L, values));
    }

    private record Snapshot(Long id, Set<String> changed) {}

    /** 从原单生效值合并增量，在申请主键下冻结完整副本，不污染原单筛选。 */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public Set<String> saveRowSnapshot(String resource, Long parent, Long request, String group,
                                       List<? extends DetailColumn> rows, List<Long> oldKeys, List<Long> newKeys) {
        var snapshot = new Snapshot(request,new LinkedHashSet<>());
        saveRows(resource,parent,group,rows,oldKeys,newKeys,false,null,snapshot);
        return snapshot.changed();
    }

    /** 审批时再验实际变更列与人员范围，列被停用、移除或失权时禁止盲批。 */
    public boolean snapshotVisible(String resource, Long request, Long parent, Set<String> changed) {
        var columns = pages().get(resource).fields().stream().filter(f -> changed.contains(f.code()) && f.detail()
                && visible(resource,f)).toList();
        if (columns.size() != changed.size()) return false;
        var people = columns.stream().filter(Field::person).map(Field::code).toList();
        return people.isEmpty() || staffIds().containsAll(
                dao.mappedPeople(resource,List.of(request,parent),people,List.of(),List.of()));
    }

    /** 已通过业务审批和会话校验的快照才能写回，仅覆盖申请中实际变更的动态列。 */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void publishRowSnapshot(String resource, Long parent, Long request, Set<String> changed) {
        if (changed.isEmpty()) return;
        var codes = decode(dao.current(resource)).fields().stream()
                .filter(f -> f.detail() && changed.contains(f.code()) && visible(resource,f))
                .map(Field::code).toList();
        require(codes.size() == changed.size());
        var before = detailValues(resource,parent,codes);
        var after = detailValues(resource,request,codes);
        replaceDetails(resource,parent,codes,after);
        if (extensionAudit != null) extensionAudit.rows(resource,parent,"明细动态字段调整生效",before,after);
    }

    /** 整组保存以缺行表示移除，增量保存仅移除业务服务明确指定的行。 */
    private boolean saveRows(String resource, Long parent, String group, List<? extends DetailColumn> rows,
                             List<Long> oldKeys, List<Long> newKeys, boolean creatingParent, Set<Long> removed, Snapshot snapshot) {
        if (rows == null) return false;
        var columns = new LinkedHashMap<String,Field>();
        for (var f : decode(dao.current(resource)).fields()) {
            if (f.detail() && DetailColumn.group(f.section()).equals(group)) columns.put(f.code(), f);
        }
        boolean posted = rows.stream().anyMatch(r -> r.getRowExtensions()!=null && !r.getRowExtensions().isEmpty());
        if (columns.isEmpty()) {
            require(!posted);
            return false;
        }
        String permission = DetailColumn.permission(group);
        // 历史三档与排产三档的固定父组新增不设独立 Create 资源，沿用本资源写权。
        var module = PageModule.valueOf(resource);
        String editor = creatingParent && !module.original() && !module.aps() ? resource + "Create" : resource;
        // 款工艺路线没有整组字段，保存与复制由各入口分别校验操作权和审核锁。
        boolean editable = DetailColumn.technicalGroup(resource,group) != null
                ? technicalWritable(resource,group)
                : "productItemRoute".equals(resource) || access.canView(resource,permission) && access.canEdit(editor,permission);
        var partner = PartnerRows.find(resource,group);
        if (partner != null) {
            // 子表独立增改删，不使用主档的同名字段充当整组授权。原服务已核过父档、版本及归属。
            require(removed != null);
            editable = partner.view() && (removed.isEmpty() || partner.delete());
            for (int i = 0; i < rows.size(); i++) {
                var patch = rows.get(i).getRowExtensions();
                if (patch != null && !patch.isEmpty()) require(oldKeys.get(i) == null ? partner.create() : partner.update());
            }
        }
        // 分次归还在已审核的借单上追加新行，不能借用草稿明细修改权限覆盖历史值。
        if ("sampleLoan".equals(resource) && "returns".equals(group)) {
            require(removed!=null && removed.isEmpty() && oldKeys.stream().allMatch(Objects::isNull));
            editable=allowed(resource,"partialReturn") && access.canView(resource,"lines")
                    && access.canView(resource,permission) && access.canEdit("sampleLoanCreate",permission);
        }
        // 追加报价必须来自原业务授予的新行键，禁止整组替换、删除旧报价或借用需求新建权限。
        boolean appendQuote = "srmBid".equals(resource) && "quotes".equals(group);
        if (appendQuote) {
            // 只接收 saveRowChanges 的追加模式，整组授权使用报价新增列。
            require(removed != null && removed.isEmpty() && oldKeys.stream().allMatch(Objects::isNull)
                    && allowed(resource, "quote"));
            editable = access.canView(resource, permission) && access.canEdit("srmBidCreate", permission);
        }
        if (posted) require(editable);
        check(oldKeys.size()==rows.size() && newKeys.size()==rows.size(), "明细与动态列数量不一致，请刷新");
        var codes = List.copyOf(columns.keySet());
        var before = detailValues(resource,parent,codes);
        Map<Long,Map<String,List<String>>> after = new LinkedHashMap<>();
        Set<Long> seen = new HashSet<>(), assigned = new HashSet<>();
        if (removed != null) {
            // 新增及补录规格不允许换键，防止其他套装规格的对照值被覆盖。
            Set<Long> submitted = new HashSet<>(oldKeys);
            check(removed.stream().noneMatch(submitted::contains), "不能同时修改和删除同一明细");
            before.forEach((id,values) -> {
                if (!submitted.contains(id) && !removed.contains(id)) {
                    after.put(id,values);
                    seen.add(id);
                }
            });
        }
        for (int i=0;i<rows.size();i++) {
            Long old = oldKeys.get(i), id = newKeys.get(i);
            check((old==null || seen.add(old)) && id!=null && id>0 && assigned.add(id), "动态列明细主键重复或缺失");
            if (removed != null) check(old == null ? !before.containsKey(id) && !removed.contains(id) : old.equals(id),
                    "动态列明细主键已存在或被替换");
            boolean create = creatingParent || old==null;
            var values = new LinkedHashMap<String,List<String>>();
            if (!create) values.putAll(before.getOrDefault(old, Map.of()));
            var patch = rows.get(i).getRowExtensions();
            if (patch!=null) for (var entry : patch.entrySet()) {
                Field f = columns.get(entry.getKey());
                require(f!=null && visible(resource,f) && access.canEdit(resource,f.code()+(create ? "_new" : "")));
                if(f.person()) require(staffIds().containsAll(values.getOrDefault(f.code(),List.of())));
                var normalized = normalize(f,entry.getValue(),false);
                if(f.rule()!=null && !normalized.equals(values.get(f.code())))
                    f.rule().validate(normalized,"第 "+(i+1)+" 行「"+f.title(resource)+"」");
                if (normalized.isEmpty()) {
                    check(!f.enforced() || !values.containsKey(f.code()),"第 "+(i+1)+" 行不能清空「"+f.title(resource)+"」");
                    values.remove(f.code());
                } else values.put(f.code(),normalized);
            }
            if (editable && create) for (Field f : columns.values()) {
                if (f.enforced() && visible(resource,f) && access.canEdit(resource,f.code()+"_new"))
                    check(values.containsKey(f.code()),"第 "+(i+1)+" 行请填写「"+f.title(resource)+"」");
            }
            if (!values.isEmpty()) after.put(id,values);
        }
        // 删除整行也会清除其动态值，必须检查原行上每个已有值的权限。
        for (var entry : before.entrySet()) {
            if (seen.contains(entry.getKey())) continue;
            for (String code : entry.getValue().keySet()) {
                var column = columns.get(code);
                require(editable && visible(resource,column) && access.canEdit(resource,code));
                // 整组替换、单行移除和调整申请均会清除原值，不能借删行清空范围外人员。
                if (column.person()) require(staffIds().containsAll(entry.getValue().get(code)));
            }
        }
        if (snapshot != null) {
            // 新增、删除、显式清除都需在审批时对涉及列复核查看权，未动的隐藏值原样继承。
            var keys = new HashSet<>(before.keySet());
            keys.addAll(after.keySet());
            for (var id : keys) {
                var left = before.getOrDefault(id,Map.of());
                var right = after.getOrDefault(id,Map.of());
                for (var code : codes) {
                    if (!Objects.equals(left.get(code),right.get(code))) snapshot.changed().add(code);
                }
            }
            if (!after.isEmpty()) replaceDetails(resource,snapshot.id(),codes,after);
            if (extensionAudit != null) extensionAudit.rows(resource,parent,"申请调整明细动态字段",
                    PageExtensionAudit.align(before,oldKeys,newKeys),after);
            return !snapshot.changed().isEmpty();
        }
        if (after.equals(before)) return false;
        if (appendQuote) {
            // 仅写入本次追加的报价行，保留历史报价扩展值的主键、审计时间及创建人。
            after.keySet().retainAll(assigned);
            RequestUtil.verifyCurrentSession();
            insertDetails(resource, parent, after);
            // 变更审计仅描述新行，其他供方的报价不参与本次事件。
            if (extensionAudit != null) extensionAudit.rows(resource, parent, "新增明细动态字段", Map.of(), after);
            return true;
        }
        replaceDetails(resource,parent,codes,after);
        if (extensionAudit != null) extensionAudit.rows(resource,parent,
                creatingParent ? "新增明细动态字段" : "修改明细动态字段",
                PageExtensionAudit.align(before,oldKeys,newKeys),after);
        return true;
    }

    /** 单据或申请事务内按列组整体写入，避免清除其他组。 */
    private void replaceDetails(String resource, Long parent, List<String> codes, Map<Long,Map<String,List<String>>> after) {
        RequestUtil.verifyCurrentSession();
        dao.clearDetails(resource,parent,codes);
        // 本组旧值清空后按同一事务批量回写。
        insertDetails(resource, parent, after);
    }

    /**
     * 按行键和字段展开多选值 -> 分批写入 -> 写入不足一批的末尾值，任一步失败由原单事务回滚。
     * @param resource 已授权业务资源
     * @param parent 已由业务服务锁定的父记录
     * @param after 当前应写入的行和值，不包含追加模式下的历史行
     */
    private void insertDetails(String resource, Long parent, Map<Long,Map<String,List<String>>> after) {
        // 每次最多写入 250 个值，避免多选值扩展成过大的单次 SQL。
        var batch = new ArrayList<PageDesignDao.DetailInsert>();
        for (var row : after.entrySet()) for (var field : row.getValue().entrySet()) {
            for (int i=0;i<field.getValue().size();i++) {
                // 按原行键和选项位置落库，不能把行序号作为业务主键。
                batch.add(new PageDesignDao.DetailInsert(ids.nextLongId(),row.getKey(),field.getKey(),i,field.getValue().get(i)));
                if (batch.size()==250) {
                    // 当前批次均属于已校验的同一父单。
                    dao.insertDetails(resource,parent,batch,RequestUtil.getRequestUserId());
                    batch.clear();
                }
            }
        }
        // 末批可能不足 250 个值。
        if (!batch.isEmpty()) dao.insertDetails(resource,parent,batch,RequestUtil.getRequestUserId());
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

    /**
     * 步骤一 -> 检查数量，仅在人员查询时将本人解析为执行人主键 ->
     * 步骤二 -> 人员按授权目录整组核对，字典按绑定目录核对，其余类型仅规范化 -> 步骤三 -> 返回去重后的原序值。
     * @param f 已核权的字段定义
     * @param raw 输入的原始值
     * @param filter 是否为查询条件，写入不接受人员占位符
     * @return 可供查询或保存的规范值
     * @throws BusinessException 身份无效、人员越界或值不符合字段要求时拒绝
     */
    private List<String> normalize(Field f, List<String> raw, boolean filter) {
        // 筛选单选列时也可选多个候选，实际单选录入只允许一个值。
        check(raw!=null && raw.size()<=(f.multiple() || filter && f.choice() ? 100 : 1),"字段值数量不正确");
        // 未认证或失效的执行身份不能借占位符查询，其他业务类型的同名文本不作替换。
        boolean useSelf = filter && f.person() && raw.contains(SELF_FILTER);
        // 必须使用发起查询的执行身份，未登录时明确拒绝。
        var user = useSelf ? RequestUtil.getRequestUserId() : null;
        if (useSelf) require(user != null && user > 0);
        // 本人与显式主键合并去重后仍须通过下方整项授权，不能静默删掉其中一人。
        var values = raw.stream().map(v -> useSelf && SELF_FILTER.equals(v) ? user.toString() : canonical(f.kind(),v)).distinct().toList();
        if (f.person()) {
            require(canSelectStaff() && staffIds().containsAll(values));
        } else if (f.choice() && !values.isEmpty()) {
            var valid = dao.choices(f.dictionary(),!filter).stream().map(Choice::id).toList();
            check(valid.containsAll(values),"字典选项已失效或不属于绑定字典");
        }
        return values;
    }

    /** 清除筛选时可传空对象，其他非空输入均须先核来源权限再解析。 */
    public static boolean hasProjectionFilter(String raw) {
        return raw != null && !raw.isBlank() && !raw.matches("\\s*\\{\\s*}\\s*");
    }

    /** 将授权条件加入单表查询，分页、总数和导出使用同一条件。 */
    public <T> LambdaQueryWrapper<T> restrict(LambdaQueryWrapper<T> wrapper, String resource, String raw) {
        return applyFilters(wrapper, resource, filters(resource, raw));
    }

    /**
     * 计划和台账限定原档单头 -> 校验每个可筛选字段 -> 将授权条件加入原范围查询。
     * @param wrapper 已按业务单据类别和状态限定的查询
     * @param module 服务端固定的投影入口，规格查询由多表 Mapper 按归属款号处理
     * @param raw 原始筛选条件
     */
    public <T> void restrictProjection(LambdaQueryWrapper<T> wrapper, PageModule module, String raw) {
        require(module == PageModule.materialPlan || module == PageModule.supplyInventory);
        applyFilters(wrapper, module.source, filters(module.source, raw, true));
    }

    /** 单表查询统一绑定已校验的筛选条件，明细条件仍按原行关联。 */
    private <T> LambdaQueryWrapper<T> applyFilters(LambdaQueryWrapper<T> wrapper, String resource, List<Filter> filters) {
        for (Filter f : filters) {
            if(f.applyStaff(wrapper)) continue;
            var args = new java.util.ArrayList<Object>(List.of(resource, f.code()));
            var slots = new java.util.StringJoiner(",");
            for (String value : f.values()) {
                slots.add("{" + args.size() + "}");
                args.add(value);
            }
            String test = f.partial() ? "LOCATE({2},pv.stored_value)>0" : "pv.stored_value IN (" + slots + ")";
            var predicate = test + f.correlatedConditions(args);
            // 保持独立条件组，避免数据范围重组单个 apply 片段时生成空括号。
            wrapper.and(group -> group.apply("id IN (SELECT pv.record_id FROM support_page_value pv "
                    + "WHERE pv.resource_code={0} AND pv.field_code={1} AND " + predicate + ")", args.toArray()));
        }
        return wrapper;
    }


    public List<Filter> filters(String resource, String raw) {
        return filters(resource, raw, false);
    }

    /** 在校验选项和组合明细条件前排除只读投影没有发布的明细列。 */
    private List<Filter> filters(String resource, String raw, boolean headerOnly) {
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
        var groups = new LinkedHashMap<String,List<Filter>>();
        for (var entry : map.entrySet()) {
            var f = searchField(resource,pages().get(resource),entry.getKey());
            require(f.searchable() && (!headerOnly || !f.detail()));
            var values = normalize(f,entry.getValue(),true);
            check(!values.isEmpty(),"请填写筛选值");
            // 仅多人人员字段附加当前员工姓名范围；单选 USER、普通字典和固定人员字段保持空范围
            var peopleScope = f.kind()==Kind.USERS ? staffDirectory().scope() : null;
            // 多人字段必须具备已解析的员工姓名范围，禁止空范围退化为不校验成员可见性
            require(f.kind()!=Kind.USERS || peopleScope!=null);
            // 单字段筛选对象：同行追加列表先置空，若属于明细字段后续按明细组归并时再填充 other 条件
            var filter = new Filter(f.code(),values,f.kind()==Kind.TEXT,List.of(),null,peopleScope);
            if (f.detail()) groups.computeIfAbsent(DetailColumn.group(f.section()), k -> new ArrayList<>()).add(filter);
            else filters.add(filter);
        }
        for (var entry : groups.entrySet()) {
            var group = entry.getValue();
            var first = group.getFirst();
            // 仅根据后台已发布的列位置判断是否须复核子款范围，客户端不能指定查询关联。
            String setSection = "productItem".equals(resource) && Set.of("parts","mappings").contains(entry.getKey())
                    ? entry.getKey() : null;
            // 主条件沿用首项自身的员工范围，其余明细条件作为 sameRow 逐项保留各自独立的员工范围对象
            filters.add(new Filter(first.code(),first.values(),first.partial(),List.copyOf(group.subList(1,group.size())),
                    setSection,first.peopleScope()));
        }
        return filters;
    }

    @Override
    public void checkRemoval(String code, Long optionId) {
        pages().forEach((resource,page) -> page.fields().forEach(field -> {
            if (field.choice() && !field.person() && field.dictionary().equals(code)) {
                check(optionId!=null && !dao.used(resource,field.code(),optionId.toString()),"页面动态字段仍引用该字典或选项");
            }
        }));
    }
}

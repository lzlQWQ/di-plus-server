package com.diluxue.diplus.boot.module.system.design;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.diluxue.diplus.boot.module.system.design.PageDesignService.*;

/**
 * 公司设计的操作授权。资源名独立于业务菜单前缀，避免同页的主档和分类互相授权。
 * 发布完整快照时按服务端原版本比较，不能信任前端声明的修改类型。
 */
record PageDesignRights(boolean fields, boolean layout, boolean required, boolean buttons, boolean rows, boolean remove, boolean publish) {
    static PageDesignRights current(String resource) {
        String key = "design:" + resource + ":";
        require(allowed(resource, "query") && granted(key + "edit"));
        return new PageDesignRights(granted(key + "fields"), granted(key + "layout"), granted(key + "required"),
                granted(key + "buttons"), granted(key + "rows"), granted(key + "remove"), granted(key + "publish"));
    }

    void verifyRemoval(Field field) {
        require(remove && (field.detail() ? rows : fields) && (!field.required() && field.rule()==null || required));
    }

    /** 已有字段的键、分组、类型与字典由发布服务校验，明细与主表的相对次序互不影响。 */
    void verify(Publication before, List<Field> next, List<Action> actions, Appearance appearance) {
        require(publish);
        var old = before.appearance();
        require(buttons || actions.isEmpty() && old.buttons().equals(appearance.buttons())
                && old.aliases().equals(appearance.aliases()) && old.flows().equals(appearance.flows()));
        require(layout || old.order().equals(appearance.order()) && old.hidden().equals(appearance.hidden())
                && old.formHidden().equals(appearance.formHidden()));
        require(required || old.requiredFields().equals(appearance.requiredFields())
                && old.clientOnlyFields().equals(appearance.clientOnlyFields())
                && old.valueRules().equals(appearance.valueRules()));
        Map<String, Field> byCode = new HashMap<>();
        Map<String, Integer> positions = new HashMap<>();
        for (var field : before.fields()) {
            byCode.put(field.code(), field);
            positions.put(field.code(), positions.size());
        }
        Map<String, Integer> last = new HashMap<>();
        for (var field : next) {
            boolean manage = field.detail() ? rows : fields;
            var previous = byCode.get(field.code());
            if (previous == null) {
                require(manage && (required || !field.required() && field.serverValidate() && field.rule()==null));
                require(field.detail() || layout || !field.inList());
                continue;
            }
            require(manage || previous.name().equals(field.name()) && previous.active() == field.active()
                    && previous.searchable() == field.searchable());
            // 启停带必填或值校验的字段也须有规则管理权。
            require(required || previous.required() == field.required()
                    && Objects.equals(previous.serverValidate(), field.serverValidate())
                    && Objects.equals(previous.rule(),field.rule())
                    && (!previous.required() && previous.rule()==null || previous.active() == field.active()));
            int position = positions.get(field.code());
            boolean arrange = field.detail() ? rows : layout;
            require(arrange || previous.anchor().equals(field.anchor()) && previous.inList() == field.inList()
                    && position > last.getOrDefault(field.section(), -1));
            last.put(field.section(), position);
        }
    }
}

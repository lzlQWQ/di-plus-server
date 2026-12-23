package com.diluxue.diplus.migration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** 首次接管时逐段核对已经发过的 SQL。残缺、乱序或无法核实的库一律停止。
 * @author Codex
 * @since 2026/12/22
 */
final class LegacySchema {
    /** 字段权限升级之前的底座表，按表名核对以允许其他系统共库。 */
    private static final String BASE = """
            department business_message change_log code_generator_config config data_change_log dict dict_data
            error_log feedback file heart_beat_record help_doc help_doc_catalog help_doc_relation help_doc_view_record
            login_fail login_log mail_template menu operate_log password_log position reload_item reload_result role
            role_data_scope role_menu serial_number serial_number_record table_column user user_group user_group_member user_role
            """;
    /** 冻结建表脚本中的表名及表体。 */
    private static final Pattern TABLE = Pattern.compile("CREATE TABLE `(\\w+)` \\((.*?)\\) ENGINE=", Pattern.DOTALL);
    /** 字段名及基本类型，不推断列长和默认值。 */
    private static final Pattern COLUMN = Pattern.compile("(?m)^  `(\\w+)` (\\w+)");
    /** 普通与唯一索引名称。 */
    private static final Pattern KEY = Pattern.compile("(?m)^  (?:UNIQUE )?KEY `(\\w+)`");
    /** 角色、个人和产品操作权限码。 */
    private static final Pattern ACTION = Pattern.compile("'((?:system|product):[\\w:]+)'");
    /** 产品目录和页面编码。 */
    private static final Pattern PAGE = Pattern.compile("VALUES \\(@menu_id, '(PRODUCT_\\w+)'");
    /** 产品字典目录编码。 */
    private static final Pattern DICT = Pattern.compile("'(product_\\w+)'");

    /** 仅供迁移入口调用。执行流程：禁止外部实例化。 */
    private LegacySchema() {}

    /** 执行流程：核对底座 -> 识别五份脚本完成状态 -> 拒绝跳步并返回最高连续版本。 */
    static String detect(Connection db, Path root, List<String> files) throws Exception {
        // 获取主库实际表集合，排除视图。
        Set<String> tables = query(db, "SELECT table_name FROM information_schema.tables WHERE table_schema=DATABASE() AND table_type='BASE TABLE'");
        // 以旧底座完整性作为接管前提。
        for (String name : BASE.strip().split("\\s+")) {
            // 空库和其他系统不能登记为版本零。
            if (!tables.contains(name)) throw new IllegalStateException("缺少底座表 " + name + "，新库请先导入全量脚本");
        }
        // 以发布过的权限菜单脚本为准。
        String fields = Files.readString(root.resolve(files.get(1)));
        // 用原始产品菜单提取页面和操作码。
        String products = Files.readString(root.resolve(files.get(4)));
        // 各阶段按发布时间排列，不允许从高版本倒推低版本。
        String materials = Files.readString(root.resolve("migration/versions/V20261223.03__material_menu.sql"));
        // 物料页面和操作应与已发布菜单一一对应。
        // 从通用单号版本开始，新库不建旧编码规则表，升级库只保留归档。
        boolean biz = systemCodes(db);
        String schemaSql = Files.readString(root.resolve("migration/versions/V20261223.01__material_schema.sql"));
        if (biz) {
            schemaSql = schemaSql.substring(0, schemaSql.indexOf("CREATE TABLE `material_rule`"))
                    + schemaSql.substring(schemaSql.indexOf("CREATE TABLE `material_conversion`"));
            materials = materials.replace("MATERIAL_RULE", "").replace("material:rule:", "");
        }
        boolean[] steps = {
                schema(db, tables, Files.readString(root.resolve(files.get(0))), 2),
                actions(db, fields, false),
                schema(db, tables, Files.readString(root.resolve(files.get(2))), 17),
                complete("产品字典", matches(DICT, Files.readString(root.resolve(files.get(3)))), 7,
                        query(db, "SELECT dict_code FROM dict WHERE LEFT(dict_code,8)='product_'")),
                actions(db, products, true),
                // 有效键索引、主题分类及操作授权必须按发布顺序完整出现。
                !query(db, "SELECT INDEX_NAME FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() "
                        + "AND TABLE_NAME='dict_data' AND INDEX_NAME='uk_dict_active_value' AND NON_UNIQUE=0 "
                        + "AND SEQ_IN_INDEX=2 AND EXPRESSION LIKE '%deleted%data_value%'").isEmpty(),
                !query(db, "SELECT dict_code FROM dict WHERE dict_code='product_theme' AND deleted=0").isEmpty(),
                !query(db, "SELECT m.api_perms FROM menu m JOIN menu p ON p.id=m.parent_id WHERE p.menu_no='PRODUCT_ITEM' "
                        + "AND m.menu_type=3 AND m.deleted=0 AND m.api_perms=m.web_perms AND m.api_perms='product:item:option:add'").isEmpty(),
                schema(db, tables, schemaSql, biz ? 3 : 4),
                !query(db, "SELECT dict_code FROM dict WHERE dict_code='material_kind' AND deleted=0").isEmpty(),
                complete("物料菜单", matches(Pattern.compile("'(MATERIAL_\\w+|material:[a-z]+:[a-z]+)'"), materials), biz ? 19 : 25,
                        query(db, "SELECT menu_no FROM menu WHERE LEFT(menu_no,9)='MATERIAL_' AND deleted=0 "
                                + "UNION SELECT api_perms FROM menu WHERE LEFT(api_perms,9)='material:' AND api_perms NOT LIKE '%:import' AND api_perms=web_perms AND deleted=0")),
                biz,
                schema(db, tables, Files.readString(root.resolve("migration/versions/V20261223.05__material_item_details.sql")), 4),
                schema(db, tables, Files.readString(root.resolve("migration/versions/V20261223.06__material_variants_and_style_snapshots.sql")), 4),
                schema(db, tables, Files.readString(root.resolve("migration/versions/V20261223.07__material_archives_and_product_details.sql")), 1)
        };
        // 连续完成的阶段数对应基线下标。
        int version = 0;
        // 任一缺口之后出现已安装版本均需人工核实。
        for (int i = 0; i < steps.length; i++) {
            if (steps[i] && i != version) throw new IllegalStateException("旧增量顺序不完整，请核对 " + Migrate.VERSIONS.get(version + 1));
            if (steps[i]) version++;
        }
        // 只返回已确认落地的最后版本。
        return Migrate.VERSIONS.get(version);
    }

    /** 仅解析冻结脚本。执行流程：核对表集合 -> 比对每表字段和索引 -> 残缺时中断。 */
    private static boolean schema(Connection db, Set<String> tables, String sql, int count) throws SQLException {
        // 提取这一批版本必须同时存在的表。
        Set<String> names = matches(TABLE, sql);
        // 该批表全部不存在时保留为待执行。
        if (!complete("表结构", names, count, tables)) return false;
        // 取得每张表的建表片段，用于识别审阅稿旧表。
        var definitions = TABLE.matcher(sql);
        // 逐表核对字段和索引，任一不符均停止接管。
        while (definitions.find()) {
            // 仅使用冻结脚本中提取的表标识。
            String name = definitions.group(1);
            // 将字段和索引限定在当前表内。
            String body = definitions.group(2);
            // 取出列定义，排除注释和索引行。
            var columns = COLUMN.matcher(body);
            // 存放当前表需要核对的列名和基本类型。
            Set<String> expected = new HashSet<>();
            // 类型与列名成对匹配，避免只比较字段个数。
            while (columns.find()) expected.add(columns.group(1) + ":" + columns.group(2));
            // 表名只来自冻结 DDL 中的单词字符。
            var actual = query(db, "SELECT CONCAT(column_name, ':', data_type) FROM information_schema.columns "
                    + "WHERE table_schema=DATABASE() AND table_name='" + name + "'");
            // 按索引名去重，避免联合索引重复计数。
            var indexes = query(db, "SELECT DISTINCT index_name FROM information_schema.statistics "
                    + "WHERE table_schema=DATABASE() AND table_name='" + name + "'");
            // 缺少预期列、主键或命名索引时不允许跳过该版本。
            if (expected.isEmpty() || !actual.containsAll(expected) || !indexes.contains("PRIMARY")
                    || !indexes.containsAll(matches(KEY, body))) {
                throw new IllegalStateException("旧表字段、类型或索引不完整，请核对 " + name);
            }
        }
        return true;
    }

    /** 执行流程：核对自动编码来源、系统支撑入口与导入操作，拒绝接管不完整的库。 */
    private static boolean systemCodes(Connection db) throws SQLException {
        var columns = query(db, "SELECT table_name FROM information_schema.columns WHERE table_schema=DATABASE() AND "
                + "column_name='auto_code' AND table_name IN ('product_item','product_brand','product_category',"
                + "'product_color_category','product_color','product_size_group','product_size','material_category','material_item')");
        if (columns.isEmpty()) return false;
        var rights = query(db, "SELECT api_perms FROM menu WHERE deleted=0 AND api_perms=web_perms AND api_perms IN ("
                + "'support:bizNo:query','product:item:import','product:brand:import','product:category:import',"
                + "'product:color:import','product:sizeGroup:import','material:category:import','material:item:import')");
        if (columns.size() != 9 || rights.size() != 8) throw new IllegalStateException("通用单号升级不完整");
        return true;
    }

    /** 执行流程：按权限码筛选 -> 比对前后端权限码 -> 核实款号菜单或字段权限父节点。 */
    private static boolean actions(Connection db, String sql, boolean product) throws SQLException {
        // 分开核对产品操作和系统管理操作。
        String where = product ? "LEFT(api_perms,8)='product:' OR LEFT(web_perms,8)='product:'"
                : "api_perms IN ('system:user:permission:update','system:role:field:update') "
                + "OR web_perms IN ('system:user:permission:update','system:role:field:update')";
        // 同时查询前端和后端权限，防止单侧残缺被认作未安装。
        var entries = query(db, "SELECT CONCAT(COALESCE(api_perms,''),'|',COALESCE(web_perms,''),'|',deleted,'|',menu_type) FROM menu WHERE " + where);
        // 只收集有效且前后端一致的权限码。
        Set<String> actual = new HashSet<>();
        // 逐个核实历史权限项。
        for (String entry : entries) {
            // 依次取得 API、前端权限、删除标志和菜单类型。
            String[] fields = entry.split("[|]");
            // 基线操作应为未删除的按钮，且两侧权限相同。
            if (!fields[0].equals(fields[1]) || !"0".equals(fields[2]) || !"3".equals(fields[3])) {
                throw new IllegalStateException("菜单权限码或删除状态异常，请核对 " + fields[0]);
            }
            // 记录已校验的操作码。
            actual.add(fields[0]);
        }
        // 两项授权和三十六项产品操作分别成组检查。
        boolean done = complete("操作权限", matches(ACTION, sql), product ? 36 : 2, actual);
        // 产品操作必须与对应目录和页面同时存在。
        if (product) {
            // 限定在产品目录和页面，排除按钮。
            var pages = query(db, "SELECT menu_no FROM menu WHERE LEFT(menu_no,8)='PRODUCT_' AND deleted=0 AND menu_type IN (1,2)");
            // 一项目录与六个页面应完整登记。
            boolean hasPages = complete("款号管理目录和页面", matches(PAGE, sql), 7, pages);
            // 检查重复路径，包括已软删除的遗留目录。
            if (hasPages != done || (!done && !query(db, "SELECT id FROM menu WHERE LEFT(menu_no,8)='PRODUCT_' OR path='/business/product'").isEmpty())) {
                throw new IllegalStateException("款号管理页面或操作不完整");
            }
        // 未安装字段权限时先确认历史脚本使用的固定父节点。
        } else if (!done && query(db, "SELECT menu_no FROM menu WHERE deleted=0 AND menu_type=2 AND "
                + "((id=4 AND menu_no='USER') OR (id=7 AND menu_no='ROLE'))").size() != 2) {
            throw new IllegalStateException("字段权限的 USER、ROLE 父菜单与脚本基线不符");
        }
        return done;
    }

    /** 执行流程：按脚本格式提取首个捕获组 -> 去重得到预期标识集合。 */
    private static Set<String> matches(Pattern pattern, String sql) {
        // 收集预期标识，将权限项中重复的前后端编码合并。
        Set<String> values = new HashSet<>();
        // 仅接受与当前冻结文件约定相符的标识。
        var matcher = pattern.matcher(sql);
        // 首个捕获组为待核对的唯一名称。
        while (matcher.find()) values.add(matcher.group(1));
        return values;
    }

    /** 执行流程：确认冻结脚本条数 -> 比对命中数 -> 全有或全无时返回，部分命中时中断。 */
    private static boolean complete(String label, Set<String> expected, int size, Set<String> actual) {
        // 格式变化时拒绝凭空集合作出未安装的判断。
        if (expected.size() != size) throw new IllegalStateException("脚本格式或数量发生变化，请核实 " + label);
        // 按实际命中的预期项目计数，允许用户扩展其他项目。
        long found = expected.stream().filter(actual::contains).count();
        if (found > 0 && found != size) throw new IllegalStateException(label + " 仅完成 " + found + "/" + size + "，禁止重复执行");
        return found == size;
    }

    /** 执行流程：读取校验列 -> 拒绝重复记录 -> 返回唯一标识集合。 */
    private static Set<String> query(Connection db, String sql) throws SQLException {
        // 同一校验键只允许出现一次。
        Set<String> result = new HashSet<>();
        // 查询范围由固定的历史脚本决定。
        try (var statement = db.createStatement(); var rows = statement.executeQuery(sql)) {
            // 按结果行核对唯一性。
            while (rows.next()) {
                // 重复项会导致接管状态不明确。
                if (!result.add(rows.getString(1))) throw new IllegalStateException("出现重复的菜单或操作，请先核对");
            }
        }
        return result;
    }
}

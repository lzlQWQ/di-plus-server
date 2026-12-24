package com.diluxue.diplus.boot.module.system.user.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeViewTypeEnum;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apache.commons.lang3.StringUtils;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * 用户个人直接授权按项变更保存请求对象，仅承载目标员工主键与本次修改的菜单、数据范围或字段变更列表。
 *
 * @author lzl
 * @since 2026/12/21
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = false)
public class UserDirectPermissionUpdateDTO {

    /**
     * 被授权目标员工主键标识。
     */
    @Schema(description = "目标用户ID")
    @NotNull(message = "用户ID不能为空")
    @SerializeAsString
    private Long userId;

    /**
     * 本次待保存的个人授权按项变更列表，可混合菜单、数据范围与字段三类变更项。
     */
    @Schema(description = "个人授权变更项列表")
    @NotEmpty(message = "个人授权变更项不能为空")
    private List<@NotNull(message = "个人授权变更项不能为空") ChangeItem> changes;

    /**
     * 个人授权单项变更类型枚举，用于按定位属性区分菜单、数据范围与字段三类结构。
     *
     * @author lzl
     * @since 2026/12/21
     */
    public enum ChangeKind {
        /** 页面或操作菜单授权变更。 */
        MENU,
        /** 业务数据范围授权变更。 */
        DATA_SCOPE,
        /** 业务字段查看或修改授权变更。 */
        FIELD
    }

    /**
     * 数据范围单业务变更状态，用于表达个人直接授权在某业务下的变更前或变更后配置。
     *
     * @author lzl
     * @since 2026/12/21
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ScopeState {

        /**
         * 数据可见范围编码，详见 {@link DataScopeViewTypeEnum}。
         *
         * @see DataScopeViewTypeEnum
         */
        @Schema(description = "数据可见范围编码")
        private Integer viewType;

        /**
         * 指定部门范围下的部门主键集合，非指定部门范围统一为空列表。
         */
        @Schema(description = "指定部门ID集合")
        @SerializeElementsAsString
        private List<Long> departmentIds;

        /** 指定仓库主键，不与部门集合混用。 */
        @SerializeElementsAsString
        private List<Long> warehouseIds;

        /** 部门授权旧用法。执行流程：保留部门标识 -> 不携带仓库。 */
        public ScopeState(Integer viewType, List<Long> departmentIds) {
            this(viewType, departmentIds, List.of());
        }
    }

    /**
     * 字段动作变更状态，同时承载查看与修改两个布尔授权标记。
     *
     * @author lzl
     * @since 2026/12/21
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FieldState {

        /**
         * 是否授予该字段的查看权限。
         */
        @Schema(description = "是否可查看")
        private Boolean canView;

        /**
         * 是否授予该字段的修改权限。
         */
        @Schema(description = "是否可修改")
        private Boolean canEdit;
    }

    /**
     * 个人授权联合按项变更明细，严格区分显式传入 {@code null} 与缺失 {@code before}/{@code after} 键。
     *
     * @author lzl
     * @since 2026/12/21
     */
    @Data
    @NoArgsConstructor
    @JsonDeserialize(using = ChangeItemDeserializer.class)
    public static class ChangeItem {

        /**
         * 根据定位属性识别出的变更维度类型。
         */
        @JsonIgnore
        private ChangeKind kind;

        /**
         * 菜单授权定位属性：页面或操作主键。
         */
        @Schema(description = "菜单或操作ID")
        @SerializeAsString
        private Long menuId;

        /**
         * 菜单授权变更前的个人直接授予状态。
         */
        @JsonIgnore
        private Boolean beforeMenu;

        /**
         * 菜单授权变更后的目标个人直接授予状态。
         */
        @JsonIgnore
        private Boolean afterMenu;

        /**
         * 数据范围授权定位属性：业务类型编码，详见 {@link DataScopeTypeEnum}。
         *
         * @see DataScopeTypeEnum
         */
        @Schema(description = "数据范围业务类型编码")
        private Integer dataScopeType;

        /**
         * 数据范围变更前配置；显式为 {@code null} 表示原来未配置个人范围。
         */
        @JsonIgnore
        private ScopeState beforeScope;

        /**
         * 数据范围变更后目标配置；显式为 {@code null} 表示撤销个人范围。
         */
        @JsonIgnore
        private ScopeState afterScope;

        /**
         * 字段授权定位属性：字段所属业务资源标识。
         */
        @Schema(description = "业务资源标识")
        private String resourceCode;

        /**
         * 字段授权定位属性：业务字段稳定标识。
         */
        @Schema(description = "业务字段标识")
        private String fieldCode;

        /**
         * 字段授权变更前的个人查看与修改状态。
         */
        @JsonIgnore
        private FieldState beforeField;

        /**
         * 字段授权变更后的目标个人查看与修改状态。
         */
        @JsonIgnore
        private FieldState afterField;

        /**
         * 标记请求体中是否显式出现了 {@code before} 键，用于区分缺键与显式传 {@code null}。
         */
        @JsonIgnore
        private boolean beforePresent;

        /**
         * 标记请求体中是否显式出现了 {@code after} 键，用于区分缺键与显式传 {@code null}。
         */
        @JsonIgnore
        private boolean afterPresent;

        /**
         * 反序列化期间捕获的结构或类型错误原因，交由业务服务统一转为 30001 参数异常。
         */
        @JsonIgnore
        private String invalidReason;

        /**
         * 构造菜单个人授权按项变更实例。
         *
         * <p>执行流程：步骤一 -> 写入菜单定位、变更前后布尔值并标记 before 与 after 键均已出现。</p>
         *
         * @param menuId 目标页面或操作主键
         * @param before 变更前是否已授予
         * @param after  变更后是否授予
         * @return 菜单变更项对象
         */
        public static ChangeItem forMenu(Long menuId, Boolean before, Boolean after) {
            ChangeItem item = new ChangeItem();
            item.setKind(ChangeKind.MENU);
            item.setMenuId(menuId);
            item.setBeforeMenu(before);
            item.setAfterMenu(after);
            item.setBeforePresent(true);
            item.setAfterPresent(true);
            return item;
        }

        /**
         * 构造数据范围个人授权按项变更实例，允许显式传入 {@code null} 表示未设置或撤销。
         *
         * <p>执行流程：步骤一 -> 写入业务类型定位、变更前后范围状态并标记 before 与 after 键均已出现。</p>
         *
         * @param dataScopeType 业务类型编码
         * @param before        变更前个人范围配置，可为 {@code null}
         * @param after         变更后个人范围配置，{@code null} 表示撤销
         * @return 数据范围变更项对象
         */
        public static ChangeItem forScope(Integer dataScopeType, ScopeState before, ScopeState after) {
            ChangeItem item = new ChangeItem();
            item.setKind(ChangeKind.DATA_SCOPE);
            item.setDataScopeType(dataScopeType);
            item.setBeforeScope(before);
            item.setAfterScope(after);
            item.setBeforePresent(true);
            item.setAfterPresent(true);
            return item;
        }

        /**
         * 构造字段个人授权按项变更实例。
         *
         * <p>执行流程：步骤一 -> 写入资源与字段定位、变更前后动作状态并标记 before 与 after 键均已出现。</p>
         *
         * @param resourceCode 业务资源标识
         * @param fieldCode    业务字段标识
         * @param before       变更前查看与修改状态
         * @param after        变更后查看与修改状态
         * @return 字段变更项对象
         */
        public static ChangeItem forField(String resourceCode, String fieldCode, FieldState before, FieldState after) {
            ChangeItem item = new ChangeItem();
            item.setKind(ChangeKind.FIELD);
            item.setResourceCode(resourceCode);
            item.setFieldCode(fieldCode);
            item.setBeforeField(before);
            item.setAfterField(after);
            item.setBeforePresent(true);
            item.setAfterPresent(true);
            return item;
        }
    }

    /**
     * 个人授权联合变更项反序列化器，按定位属性绑定对应前后值并严格区分显式 {@code null} 与缺键。
     *
     * @author lzl
     * @since 2026/12/21
     */
    public static class ChangeItemDeserializer extends JsonDeserializer<ChangeItem> {

        /** 变更项顶层允许出现的全部合法属性名集合。 */
        private static final Set<String> ALLOWED_ITEM_KEYS = Set.of(
                "menuId", "dataScopeType", "resourceCode", "fieldCode", "before", "after");

        /** 数据范围状态对象允许出现的属性名集合。 */
        private static final Set<String> ALLOWED_SCOPE_KEYS = Set.of("viewType", "departmentIds", "warehouseIds");

        /** 字段动作状态对象允许出现的属性名集合。 */
        private static final Set<String> ALLOWED_FIELD_KEYS = Set.of("canView", "canEdit");

        /**
         * 解析单条个人授权变更 JSON 节点为强类型 {@link ChangeItem}。
         *
         * <p>执行流程：步骤一 -> 读取当前节点并校验为 JSON 对象且不含未知键 ->
         * 步骤二 -> 核验 before 与 after 键均显式出现 ->
         * 步骤三 -> 统计定位属性组数，确保恰有一组定位属性 ->
         * 步骤四 -> 按菜单、数据范围或字段分别解析并绑定强类型前后值；任一结构错误写入 invalidReason 交由服务层报 30001。</p>
         *
         * @param parser  Jackson 解析器
         * @param context 反序列化上下文
         * @return 强类型变更项对象
         * @throws IOException 读取 JSON 流失败时抛出
         */
        @Override
        public ChangeItem deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            // 读取当前变更项对应的 JSON 树节点
            JsonNode root = parser.getCodec().readTree(parser);
            ChangeItem item = new ChangeItem();
            if (!(root instanceof ObjectNode objectNode)) {
                item.setInvalidReason("变更项必须为JSON对象");
                return item;
            }
            // 检查顶层属性名，拦截未知字段防止静默丢弃非法定位或越权载荷
            Iterator<String> fieldNames = objectNode.fieldNames();
            while (fieldNames.hasNext()) {
                String key = fieldNames.next();
                if (!ALLOWED_ITEM_KEYS.contains(key)) {
                    item.setInvalidReason("变更项包含未识别属性：" + key);
                    return item;
                }
            }
            // 严格记录 before 与 after 键是否存在，将显式传 null 与缺键区分开
            boolean hasBefore = objectNode.has("before");
            boolean hasAfter = objectNode.has("after");
            item.setBeforePresent(hasBefore);
            item.setAfterPresent(hasAfter);
            if (!hasBefore || !hasAfter) {
                item.setInvalidReason("变更项必须同时提供before和after");
                return item;
            }

            // 统计本次变更项出现的三类定位属性组，要求必须且仅出现一组
            boolean hasMenuLocator = objectNode.has("menuId");
            boolean hasScopeLocator = objectNode.has("dataScopeType");
            boolean hasFieldLocator = objectNode.has("resourceCode") || objectNode.has("fieldCode");
            int locatorGroups = (hasMenuLocator ? 1 : 0) + (hasScopeLocator ? 1 : 0) + (hasFieldLocator ? 1 : 0);
            if (locatorGroups != 1) {
                item.setInvalidReason("变更项必须且仅能指定一组定位属性");
                return item;
            }

            JsonNode beforeNode = objectNode.get("before");
            JsonNode afterNode = objectNode.get("after");
            if (hasMenuLocator) {
                parseMenuChange(item, objectNode.get("menuId"), beforeNode, afterNode);
            } else if (hasScopeLocator) {
                parseScopeChange(item, objectNode.get("dataScopeType"), beforeNode, afterNode);
            } else {
                parseFieldChange(item, objectNode.get("resourceCode"), objectNode.get("fieldCode"), beforeNode, afterNode);
            }
            return item;
        }

        /**
         * 解析菜单类变更项的菜单主键与严格布尔前后值。
         *
         * <p>执行流程：步骤一 -> 解析正整数菜单主键 -> 步骤二 -> 校验 before 与 after 均为严格布尔值并绑定。</p>
         *
         * @param item       目标变更项
         * @param menuIdNode 菜单主键节点
         * @param beforeNode 变更前状态节点
         * @param afterNode  变更后状态节点
         */
        private void parseMenuChange(ChangeItem item, JsonNode menuIdNode, JsonNode beforeNode, JsonNode afterNode) {
            item.setKind(ChangeKind.MENU);
            Long menuId = parseLongId(menuIdNode);
            if (menuId == null) {
                item.setInvalidReason("菜单ID格式无效");
                return;
            }
            if (beforeNode == null || !beforeNode.isBoolean() || afterNode == null || !afterNode.isBoolean()) {
                item.setInvalidReason("菜单变更项的before和after必须为布尔值");
                return;
            }
            item.setMenuId(menuId);
            item.setBeforeMenu(beforeNode.booleanValue());
            item.setAfterMenu(afterNode.booleanValue());
        }

        /**
         * 解析数据范围类变更项的业务类型编码与前后范围对象（显式 {@code null} 表示未设或撤销）。
         *
         * <p>执行流程：步骤一 -> 解析整型业务类型编码 ->
         * 步骤二 -> 分别解析 before 与 after 范围状态对象，允许显式 JSON null。</p>
         *
         * @param item              目标变更项
         * @param dataScopeTypeNode 业务类型编码节点
         * @param beforeNode        变更前范围节点
         * @param afterNode         变更后范围节点
         */
        private void parseScopeChange(ChangeItem item, JsonNode dataScopeTypeNode, JsonNode beforeNode, JsonNode afterNode) {
            item.setKind(ChangeKind.DATA_SCOPE);
            Integer dataScopeType = parseInteger(dataScopeTypeNode);
            if (dataScopeType == null) {
                item.setInvalidReason("数据范围业务类型格式无效");
                return;
            }
            ScopeState beforeScope = parseScopeState(beforeNode, item, "before");
            if (item.getInvalidReason() != null) {
                return;
            }
            ScopeState afterScope = parseScopeState(afterNode, item, "after");
            if (item.getInvalidReason() != null) {
                return;
            }
            item.setDataScopeType(dataScopeType);
            item.setBeforeScope(beforeScope);
            item.setAfterScope(afterScope);
        }

        /**
         * 解析单个数据范围状态节点：JSON {@code null} 返回 {@code null}，对象节点校验属性与类型后返回强类型实例。
         *
         * <p>执行流程：步骤一 -> 节点为 JSON null 时返回 null ->
         * 步骤二 -> 校验节点为对象、无未知属性且 viewType 为合法整数 ->
         * 步骤三 -> 分别解析可选 departmentIds 和 warehouseIds 数组为 Long 列表并返回 ScopeState。</p>
         *
         * @param node  待解析节点
         * @param item  承载错误原因的变更项
         * @param label 字段标签名（before 或 after）
         * @return 范围状态对象或 {@code null}
         */
        private ScopeState parseScopeState(JsonNode node, ChangeItem item, String label) {
            if (node == null || node.isNull()) {
                return null;
            }
            if (!(node instanceof ObjectNode scopeObject)) {
                item.setInvalidReason("数据范围" + label + "必须为对象或null");
                return null;
            }
            Iterator<String> keys = scopeObject.fieldNames();
            while (keys.hasNext()) {
                String key = keys.next();
                if (!ALLOWED_SCOPE_KEYS.contains(key)) {
                    item.setInvalidReason("数据范围" + label + "包含未识别属性：" + key);
                    return null;
                }
            }
            Integer viewType = parseInteger(scopeObject.get("viewType"));
            if (viewType == null) {
                item.setInvalidReason("数据范围" + label + "缺少有效的viewType");
                return null;
            }
            List<Long> departmentIds = parseScopeIds(scopeObject.get("departmentIds"), item, label, "departmentIds");
            // 使用同一精度规则解析字符串主键，不能将仓库写入部门集合。
            List<Long> warehouseIds = parseScopeIds(scopeObject.get("warehouseIds"), item, label, "warehouseIds");
            return new ScopeState(viewType, departmentIds, warehouseIds);
        }

        /**
         * 解析授权主键。执行流程：缺失或空值视为空集合 -> 非数组或非法元素标记整项错误 -> 返回主键。
         * @param node 对应的数组节点
         * @param item 保存错误原因的授权项
         * @param label 原值或目标值
         * @param field 数组名
         * @return 精确长整型集合
         */
        private List<Long> parseScopeIds(JsonNode node, ChangeItem item, String label, String field) {
            if (node == null || node.isNull()) {
                return List.of();
            }
            if (!node.isArray()) {
                item.setInvalidReason("数据范围" + label + "的" + field + "必须为数组");
                return List.of();
            }
            // 保留输入标识，交由业务层去重排序。
            List<Long> ids = new ArrayList<>();
            for (JsonNode element : node) {
                // 复用文本和整型主键解析，拒绝溢出或小数。
                Long id = parseLongId(element);
                if (id == null) {
                    item.setInvalidReason("数据范围" + label + "包含无效的" + field);
                    return List.of();
                }
                ids.add(id);
            }
            return ids;
        }

        /**
         * 解析字段类变更项的资源标识、字段标识与前后查看修改状态对象。
         *
         * <p>执行流程：步骤一 -> 校验 resourceCode 与 fieldCode 均为非空白文本 ->
         * 步骤二 -> 分别校验并解析 before 与 after 字段状态对象。</p>
         *
         * @param item         目标变更项
         * @param resourceNode 资源标识节点
         * @param fieldNode    字段标识节点
         * @param beforeNode   变更前字段状态节点
         * @param afterNode    变更后字段状态节点
         */
        private void parseFieldChange(ChangeItem item,
                                      JsonNode resourceNode,
                                      JsonNode fieldNode,
                                      JsonNode beforeNode,
                                      JsonNode afterNode) {
            item.setKind(ChangeKind.FIELD);
            if (resourceNode == null || !resourceNode.isTextual() || StringUtils.isBlank(resourceNode.textValue())
                    || fieldNode == null || !fieldNode.isTextual() || StringUtils.isBlank(fieldNode.textValue())) {
                item.setInvalidReason("字段变更项必须同时提供非空的resourceCode和fieldCode");
                return;
            }
            FieldState beforeField = parseFieldState(beforeNode, item, "before");
            if (item.getInvalidReason() != null) {
                return;
            }
            FieldState afterField = parseFieldState(afterNode, item, "after");
            if (item.getInvalidReason() != null) {
                return;
            }
            item.setResourceCode(resourceNode.textValue());
            item.setFieldCode(fieldNode.textValue());
            item.setBeforeField(beforeField);
            item.setAfterField(afterField);
        }

        /**
         * 解析单个字段状态节点，要求必须为仅含严格布尔值 {@code canView} 与 {@code canEdit} 的 JSON 对象。
         *
         * <p>执行流程：步骤一 -> 校验节点为非空对象且不含未知键 ->
         * 步骤二 -> 校验 canView 与 canEdit 均存在且为严格布尔值 -> 步骤三 -> 构造返回 FieldState。</p>
         *
         * @param node  待解析字段状态节点
         * @param item  承载错误原因的变更项
         * @param label 字段标签名（before 或 after）
         * @return 字段状态对象，解析失败返回 {@code null}
         */
        private FieldState parseFieldState(JsonNode node, ChangeItem item, String label) {
            if (!(node instanceof ObjectNode fieldObject)) {
                item.setInvalidReason("字段变更项" + label + "必须为对象");
                return null;
            }
            Iterator<String> keys = fieldObject.fieldNames();
            while (keys.hasNext()) {
                String key = keys.next();
                if (!ALLOWED_FIELD_KEYS.contains(key)) {
                    item.setInvalidReason("字段变更项" + label + "包含未识别属性：" + key);
                    return null;
                }
            }
            JsonNode canViewNode = fieldObject.get("canView");
            JsonNode canEditNode = fieldObject.get("canEdit");
            if (canViewNode == null || !canViewNode.isBoolean() || canEditNode == null || !canEditNode.isBoolean()) {
                item.setInvalidReason("字段变更项" + label + "必须包含布尔值canView和canEdit");
                return null;
            }
            return new FieldState(canViewNode.booleanValue(), canEditNode.booleanValue());
        }

        /**
         * 解析 JSON 整型节点为 {@link Integer}，兼容严格整型或纯十进制整数文本，拒绝浮点与布尔值。
         *
         * <p>执行流程：步骤一 -> 节点为空或非整型/整数文本返回 null -> 步骤二 -> 解析并返回 Integer。</p>
         *
         * @param node 待解析节点
         * @return 解析得到的整数，非法时返回 {@code null}
         */
        private Integer parseInteger(JsonNode node) {
            if (node == null || node.isNull()) {
                return null;
            }
            if (node.isIntegralNumber() && node.canConvertToInt()) {
                return node.intValue();
            }
            if (node.isTextual()) {
                String text = node.textValue().trim();
                if (text.isEmpty()) {
                    return null;
                }
                try {
                    return Integer.valueOf(text);
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
            return null;
        }

        /**
         * 解析 JSON 标识节点为 {@link Long}，兼容跨端字符串 ID 与 JSON 长整型，拒绝小数与非数字文本。
         *
         * <p>执行流程：步骤一 -> 节点为空或非整数/数字字符串返回 null -> 步骤二 -> 解析并返回 Long。</p>
         *
         * @param node 待解析节点
         * @return 解析得到的长整型主键，非法时返回 {@code null}
         */
        private Long parseLongId(JsonNode node) {
            if (node == null || node.isNull()) {
                return null;
            }
            if (node.isIntegralNumber() && node.canConvertToLong()) {
                return node.longValue();
            }
            if (node.isTextual()) {
                String text = node.textValue().trim();
                if (text.isEmpty()) {
                    return null;
                }
                try {
                    return Long.valueOf(text);
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
            return null;
        }
    }
}

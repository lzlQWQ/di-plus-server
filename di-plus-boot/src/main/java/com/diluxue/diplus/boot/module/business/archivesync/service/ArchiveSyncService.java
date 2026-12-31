package com.diluxue.diplus.boot.module.business.archivesync.service;

import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.archivesync.dao.ArchiveSyncDao;
import com.diluxue.diplus.boot.module.business.archivesync.domain.dto.ArchiveSyncAddDTO;
import com.diluxue.diplus.boot.module.business.archivesync.domain.dto.ArchiveSyncAddDTO.Change;
import com.diluxue.diplus.boot.module.business.archivesync.domain.vo.ArchiveSyncVO;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerAddressDao;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerArchiveDao;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerActionDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerAddressUpdateDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerArchiveAddDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerArchiveUpdateDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerAddressEntity;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductSkuService;
import com.fasterxml.jackson.databind.JsonNode;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 一笔来源事务只提交一次。客户、明细、来源对照与回执同库提交。
 * @author lzl
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ArchiveSyncService {
    private static final String CUSTOMER = "customer_archive";
    private static final String ADDRESS = "customer_address";
    private static final String BRAND = "customer_brand";
    private static final String SKU = "product_sku";
    private static final Set<String> PRICE_COLUMNS = Set.of("tag_price", "out_price", "cost_price");
    private static final Set<String> CHECK = Set.of("check_state", "check_by", "check_time");
    private static final Set<String> FINANCE = Set.of("finance_state", "finance_by", "finance_time", "finance_name");
    // 主档只接收已确认的普通列；技术列和未知业务列不能交给属性绑定器。
    private static final Set<String> COLUMNS = Set.of(
            "code", "name", "name_en", "name_tw", "name_vi", "name_ja", "short_name", "sort_order",
            "is_parent_company", "delay_days", "credit_limit", "customer_grade", "pay_type", "contact_name",
            "contact_phone", "email", "address", "english_address", "delivery_address", "order_color",
            "pre_order_color", "tax_rate", "fabric_waste_rate", "accessory_waste_rate", "receivable_rate",
            "receivable_days", "discount_rate", "is_single_code", "bank_code", "box_length", "box_width",
            "box_height", "invoice_name", "taxpayer_id_no", "invoice_bank", "invoice_account", "customer_type",
            "freight_payment_type", "receive_type", "is_sub_gen_mps", "price_type", "trade_mode",
            "order_type_preference", "ent_customer_code", "tax_number", "registration_number", "is_factory_audit",
            "registration_address", "credit_insurance_name", "credit_rating_remark", "is_use_rfid", "is_self_factory",
            "main_sales_channels", "customs_registration_no", "test_requirements", "delivery_type", "price_tier",
            "quantity_tier", "credit_insurance_status", "intl_trade_pay_method", "inspection_requirements",
            "profit_up", "profit_down", "workshop_offline", "remark", "status");
    private static final Map<String, String> REFERENCES = Map.of(
            "parent_company_id", CUSTOMER, "salesman_user_id", "employee", "warehouse_id", "basic_warehouse",
            "team_department_id", "department", "country_id", "basic_country",
            "default_currency_id", "basic_currency", "voucher_subject_id", "finance_subject");

    private final ArchiveSyncDao sync;
    private final CustomerArchiveDao customers;
    private final CustomerAddressDao addresses;
    private final CustomerArchiveService service;
    private final ProductSkuService skuService;
    private final MaterialSyncService materials;
    private final ProductSyncService products;
    private final FieldAccess fields;
    private final SnowflakeIdGenerator ids;
    private final Validator validator;
    private final ObjectMapper json;
    private final DataScopeResolver resolver;

    /**
     * 执行流程：核验配对 -> 争用回执主键 -> 顺序应用 -> 复核权限后共同提交。
     * @param input 单笔来源事务
     * @return 已接收或已处理过的回执
     * @throws BusinessException 任一变化不能完整落地，回滚整笔事务
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public ArchiveSyncVO apply(ArchiveSyncAddDTO input) {
        requireApplication();
        String event = input.getEventKey();
        log.info("档案互通 - 接收变更, mode: {}, count: {}", input.getMode(), input.getChanges().size());
        // 只把回执主键冲突视为重送。并发事务回滚时，等待者可获取主键并正常处理。
        try {
            sync.insertReceipt(event);
        } catch (DuplicateKeyException duplicate) {
            LocalDateTime time = sync.findReceipt(event);
            if (time == null) {
                throw duplicate;
            }
            return new ArchiveSyncVO("ALREADY_APPLIED", event, time, null, null);
        }
        if (!input.getActions().isEmpty()) {
            throw rejected(event, null, "关联操作尚未接入，整笔未提交");
        }
        List<Change> changes = input.getChanges();
        List<Change> pendingStates = new ArrayList<>();
        for (int start = 0; start < changes.size() + pendingStates.size();) {
            boolean finishItem = start >= changes.size();
            Change first = finishItem ? pendingStates.get(start - changes.size()) : changes.get(start);
            try {
                if (finishItem) {
                    products.finishItem(first);
                    start++;
                    continue;
                }
                if (MaterialSyncService.supports(first.getKind())) {
                    start = materials.apply(changes, start);
                    continue;
                }
                if (SKU.equals(first.getKind()) && first.getAfter() != null
                        && first.getAfter().keySet().stream().allMatch(k -> "item_id".equals(k) || PRICE_COLUMNS.contains(k))
                        && "UPDATE".equals(first.getOperation())) {
                    applyPrice(first);
                    start++;
                    continue;
                }
                if (first.getKind().startsWith("product_") || first.getKind().startsWith("ba_item_")
                        || "ba_size_part_skip_list".equals(first.getKind())) {
                    start = products.apply(changes, start, pendingStates, "SNAPSHOT".equals(input.getMode()));
                    continue;
                }
                // 网关允许任一已接入档案的查询权限，每笔客户变更仍须单独具备客户查询权。
                var rights = RequestUtil.getUserPermission();
                check(rights != null && rights.getPermissionList() != null
                        && rights.getPermissionList().contains(CustomerStatusEnum.PERM_QUERY),
                        first.getSourceKey(), "客户查询未授权");
                // 同一客户连续的收货地址一次交给客户服务，允许同时切换默认行。
                boolean main = CUSTOMER.equals(first.getKind());
                String source = main ? first.getSourceKey() : owner(first);
                int end = start + 1;
                while (end < changes.size() && ADDRESS.equals(changes.get(end).getKind())
                        && source.equals(owner(changes.get(end)))) {
                    end++;
                }
                applyCustomer(source, main ? first : null, changes.subList(main ? start + 1 : start, end));
                start = end;
            } catch (BusinessException failure) {
                // 档案业务异常可能包含名称、账号等原文，仅透传接收服务生成的脱敏原因。
                if (failure.getData() instanceof ArchiveSyncVO result) {
                    throw rejected(event, result.getObjectKey(), result.getReason());
                }
                throw rejected(event, first.getSourceKey(), failure.getErrorCode() == UserErrorCode.NO_PERMISSION
                        ? "业务操作或字段未授权" : "档案业务校验不通过");
            } catch (DuplicateKeyException conflict) {
                throw rejected(event, first.getSourceKey(), "档案或来源对照重复");
            }
        }
        RequestUtil.verifyCurrentSession();
        return new ArchiveSyncVO("APPLIED", event, Objects.requireNonNull(sync.findReceipt(event)), null, null);
    }

    /**
     * 执行流程：核验应用身份和目标库 -> 读取当前配对下该事件的已提交回执。
     * @param eventKey 事件键
     * @return 接收时间或尚未查到
     */
    public ArchiveSyncVO receipt(String eventKey) {
        requireApplication();
        LocalDateTime time = sync.findReceipt(eventKey);
        return new ArchiveSyncVO(time == null ? "NOT_FOUND" : "APPLIED", eventKey, time, null, null);
    }

    /**
     * 执行流程：核对价格授权和款号归属 -> 解析两个来源键 -> 委托原业务服务校验范围、价格及原值。
     * @param change 同一规格的价格变化
     */
    private void applyPrice(Change change) {
        // 首次定价与改价的权限不同，价格服务锁定原记录后分别核验新增或修改授权。
        var rights = RequestUtil.getUserPermission();
        check(rights != null && rights.getPermissionList() != null
                && rights.getPermissionList().containsAll(List.of("product:item:query", "product:price:query")),
                change.getSourceKey(), "款号或价格查询未授权");
        String key = change.getSourceKey();
        Map<String, JsonNode> before = change.getBefore();
        Map<String, JsonNode> after = change.getAfter();
        check(key.matches("[1-9][0-9]{0,18}") && "UPDATE".equals(change.getOperation())
                && before != null && after != null && before.size() > 1 && before.keySet().equals(after.keySet()),
                key, "规格价格仅支持同列前后值修改");
        JsonNode item = before.get("item_id");
        check(item != null && item.isTextual() && item.textValue().matches("[1-9][0-9]{0,18}")
                && item.equals(after.get("item_id")), key, "来源款号缺失或已变化");
        Map<String, String> oldPrices = priceValues(key, before);
        Map<String, String> newPrices = priceValues(key, after);
        // 映射缺失、超出范围及跨款规格统一拒绝，不能借不同错误探测其他阶段的对照。
        check(fields.canView("productItem", "skus") && fields.canView("productItem", "code")
                && fields.canView("productPrice", "itemId") && fields.canView("productPrice", "priceApprovedFlag"),
                key, "款号或价格查询未授权");
        var scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
        Long itemId = sync.findProductKey(item.textValue(), scope);
        Long skuId = itemId == null || itemId <= 0 ? null : sync.findSkuKey(key, itemId, scope);
        check(skuId != null && skuId > 0, key, "缺少来源款号或规格对照或无权访问");
        skuService.applySourcePrice(itemId, skuId, oldPrices, newPrices);
    }

    /** 只传价格变化列，保留原始精度及显式清空。 */
    private Map<String, String> priceValues(String key, Map<String, JsonNode> row) {
        Map<String, String> prices = new HashMap<>();
        row.forEach((column, value) -> {
            if (!"item_id".equals(column)) {
                check(PRICE_COLUMNS.contains(column) && (value == null || value.isNull() || value.isTextual()),
                        key, "规格价格含未支持的列或数值类型");
                prices.put(column, value == null ? null : value.textValue());
            }
        });
        return prices;
    }

    /** 只允许同步应用以自身身份访问配对的测试库，按实际库名校验。 */
    private void requireApplication() {
        Long account = RequestUtil.getOpenAccount();
        if (account == null || !account.equals(RequestUtil.getRequestUserId()) || !"di_plus_coop_qa".equals(sync.currentDatabase())) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        RequestUtil.verifyCurrentSession();
    }

    /**
     * 执行流程：先查对照 -> 锁定客户并核对原值 -> 写入客户及明细 -> 核对最终值。
     * @param source 衣智客户主键
     * @param main 主档变化，仅变更地址时为空
     * @param rows 收货地址变化
     */
    private void applyCustomer(String source, Change main, List<Change> rows) {
        boolean create = main != null && "INSERT".equals(main.getOperation());
        check(source.matches("[1-9][0-9]{0,18}"), source, "客户来源键格式错误");
        // 删除仅限建档方明确提交的删除行，不能用列表查不到或状态停用推断。
        if (main != null && "DELETE".equals(main.getOperation())) {
            check(empty(main.getAfter()) && main.getBefore() != null
                    && main.getBefore().keySet().containsAll(Set.of("code", "name", "status"))
                    && rows.stream().allMatch(row -> "DELETE".equals(row.getOperation())),
                    source, "客户删除缺少原值或包含非删除的地址变化");
            if (!rows.isEmpty()) {
                applyCustomer(source, null, rows);
            }
            String local = sync.findLocalKey(CUSTOMER, source);
            check(local != null, source, "缺少客户来源对照");
            CustomerArchiveEntity original = customers.selectForUpdate(Long.valueOf(local));
            check(original != null, source, "客户已删除或不存在");
            requireSame(source, original, decode(source, main.getBefore(), false));
            service.deleteSourceCustomer(source, original.getId(), original.getVersion());
            return;
        }
        if (main != null) {
            check(main.getAfter() != null && !main.getAfter().isEmpty()
                    && (create ? empty(main.getBefore()) : "UPDATE".equals(main.getOperation())
                    && main.getBefore() != null && main.getBefore().keySet().equals(main.getAfter().keySet())),
                    source, "客户操作未支持或前后列不匹配");
        }
        Map<String, Object> values = main == null ? new HashMap<>() : decode(source, main.getAfter(), create);
        boolean changeStatus = values.containsKey("status");
        if (changeStatus) {
            RequestUtil.requireOpenRoute("PUT /openapi/customer/status");
            check(Set.of(0, 1).contains(Objects.requireNonNullElse(values.get("status"), -1)), source, "启停状态无效");
        }
        Map<String, Object> ordinary = new HashMap<>(values);
        ordinary.remove("status");
        ordinary.remove("historicalName");
        ordinary.remove("profileCode");
        CHECK.forEach(column -> ordinary.remove(StringUtils.underlineToCamel(column)));
        FINANCE.forEach(column -> ordinary.remove(StringUtils.underlineToCamel(column)));
        boolean brandsChanged = main != null && main.getAfter().containsKey("brand_ids");
        if (create || brandsChanged || !rows.isEmpty() || !ordinary.isEmpty()) {
            RequestUtil.requireOpenRoute(create ? "POST /openapi/customer" : "PUT /openapi/customer");
        }
        String mapped = sync.findLocalKey(CUSTOMER, source);
        check(create == (mapped == null), source, create ? "客户已有来源对照" : "缺少客户来源对照");
        Long id = create ? null : Long.valueOf(mapped);
        CustomerArchiveEntity current = create ? null : customers.selectForUpdate(id);
        if (!create) {
            check(current != null, source, "客户已删除或不存在");
            if (main != null) {
                requireSame(source, current, decode(source, main.getBefore(), false));
                // 修改已审核资料前须按财审、业务审核顺序撤审，后续操作使用最新版本。
                current = approval(current, values, true, false);
                current = approval(current, values, false, false);
            }
        }
        // 只记录实际提交的属性，客户服务按原字段权限合并，保留未提交的本地资料。
        Map<Long, String> brands = Map.of();
        if (brandsChanged) {
            fields.requireEdit(CustomerStatusEnum.RESOURCE_CUSTOMER, "brandIds");
            brands = sourceBrands(source, main.getAfter().get("brand_ids"));
            Map<Long, String> previous = create ? Map.of() : sourceBrands(source, main.getBefore().get("brand_ids"));
            ordinary.put("brandIds", mergeBrands(id, source, previous, brands));
        }
        if (values.get("factoryCertificationRequire") instanceof List<?> required && !required.isEmpty()) {
            var enabled = addresses.lockCategories(CustomerStatusEnum.DICT_FACTORY_CERT_REQUIRE,
                    required.stream().map(String.class::cast).toList());
            check(enabled.containsAll(required), source, "工厂认证要求已停用");
        }
        if (!rows.isEmpty()) {
            ordinary.put("addresses", mergeAddresses(id, source, rows));
        }
        if (create) {
            check(values.get("code") instanceof String code && !code.isBlank() && code.equals(code.strip()),
                    source, "编码不能为空或含首尾空格");
            CustomerArchiveAddDTO input = new CustomerArchiveAddDTO();
            fill(input, ordinary);
            check(validator.validate(input).isEmpty(), source, "客户新增字段不符合约束");
            id = service.create(input);
            sync.insertLink(ids.nextLongId(), CUSTOMER, source, id.toString());
        } else if (!ordinary.isEmpty()) {
            CustomerArchiveUpdateDTO input = new CustomerArchiveUpdateDTO();
            fill(input, ordinary);
            input.setId(id);
            input.setVersion(current.getVersion());
            service.update(input);
        }
        CustomerArchiveEntity saved = customers.selectForUpdate(id);
        if (changeStatus && !values.get("status").equals(saved.getStatus())) {
            CustomerActionDTO action = target(saved);
            action.setStatus((Integer) values.get("status"));
            service.changeStatus(action);
            saved = customers.selectForUpdate(id);
        }
        saved = approval(saved, values, false, true);
        saved = approval(saved, values, true, true);
        requireSame(source, saved, values);
        if (brandsChanged) {
            verifyBrands(id, source, brands);
        }
        if (!rows.isEmpty()) {
            verifyAddresses(id, rows);
        }
    }

    /** 同时变更两级审核时先业务审核后财审；只传真实变化，不能改写已审核人员。 */
    private CustomerArchiveEntity approval(CustomerArchiveEntity row, Map<String, Object> values,
                                           boolean finance, boolean approve) {
        String prefix = finance ? "finance" : "check";
        Integer state = finance ? row.getFinanceState() : row.getCheckState();
        Integer requested = (Integer) values.get(prefix + "State");
        if (requested == null || requested.equals(state) || approve != (requested == 1)) {
            return row;
        }
        CustomerActionDTO action = target(row);
        action.setApproved(approve);
        service.applySourceApproval(action, finance, (Long) values.get(prefix + "By"),
                (LocalDateTime) values.get(prefix + "Time"), (String) values.get("financeName"));
        return customers.selectForUpdate(row.getId());
    }

    /** 取刚锁定的版本号，启停及审核仍由客户服务判断状态和精确操作权限。 */
    private CustomerActionDTO target(CustomerArchiveEntity row) {
        CustomerActionDTO.Target target = new CustomerActionDTO.Target();
        target.setId(row.getId());
        target.setVersion(row.getVersion());
        CustomerActionDTO action = new CustomerActionDTO();
        action.setTargets(List.of(target));
        return action;
    }

    /** 对已授权的属性保留显式清空与未提交的区别。 */
    private void fill(Object input, Map<String, Object> values) {
        new BeanWrapperImpl(input).setPropertyValues(values);
        RequestUtil.recordSubmittedProperties(input, values.keySet());
    }

    /**
     * 执行流程：核对白名单和字段权限 -> 将来源外键换为本地键 -> 保持数值精度。
     * @param source 衣智主键
     * @param row 变化列
     * @param create 是否新建
     * @return 客户业务属性
     */
    private Map<String, Object> decode(String source, Map<String, JsonNode> row, boolean create) {
        Map<String, Object> values = new HashMap<>();
        var schema = new BeanWrapperImpl(CustomerArchiveEntity.class);
        // 审核资料由原审核操作权限控制，不能经普通客户编辑写入。
        decodeApproval(source, row, CHECK, "check", values);
        decodeApproval(source, row, FINANCE, "finance", values);
        row.forEach((column, node) -> {
            if (CHECK.contains(column) || FINANCE.contains(column) || "brand_ids".equals(column)) {
                return;
            }
            String property = StringUtils.underlineToCamel(column);
            // 只读资料只能核对接收方真实生成的结果，不允许绕过业务服务强行覆盖。
            if ("historical_name".equals(column) || "profile_code".equals(column)) {
                check(fields.canView("customer", property), source, "客户只读字段无查看权限");
                check(node == null || node.isNull() || node.isTextual(), source, "客户只读字段格式错误");
                values.put(property, node == null ? null : node.textValue());
                return;
            }
            boolean categories = "main_categories".equals(column);
            boolean certification = "factory_certification_require".equals(column);
            check(COLUMNS.contains(column) || REFERENCES.containsKey(column) || categories || certification,
                    source, "含未映射客户列");
            String resource = create && Set.of("countryId", "defaultCurrencyId", "voucherSubjectId", "mainCategories").contains(property)
                    ? "customerCreate" : CustomerStatusEnum.RESOURCE_CUSTOMER;
            fields.requireEdit(resource, property);
            if (node == null || node.isNull()) {
                values.put(property, null);
                return;
            }
            check(node.isTextual(), source, "列值必须为字符串或 null");
            Class<?> type = schema.getPropertyType(property);
            String value = node.textValue();
            try {
                if (categories || certification) {
                    values.put(property, listValues(source, value, categories));
                } else if (REFERENCES.containsKey(column)) {
                    check(value.matches("[1-9][0-9]{0,18}"), source, "关联键格式错误：" + column);
                    String local = sync.findLocalKey(REFERENCES.get(column), value);
                    check(local != null, source, "缺少关联对照：" + column);
                    values.put(property, Long.valueOf(local));
                } else if (type == Integer.class) {
                    values.put(property, Integer.valueOf(value));
                } else if (type == BigDecimal.class) {
                    values.put(property, new BigDecimal(value));
                } else {
                    values.put(property, value);
                }
            } catch (NumberFormatException invalid) {
                throw rejected(null, source, "数值格式错误：" + column);
            }
        });
        return values;
    }

    /** 多选列只接受有序的非空字符串项，禁止重复项被业务服务静默去重。 */
    private List<String> arrayValues(String source, String text) {
        JsonNode array;
        try {
            array = json.reader().with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .readTree(text);
        } catch (com.fasterxml.jackson.core.JsonProcessingException invalid) {
            throw rejected(null, source, "客户多选列不是合法数组");
        }
        check(array != null && array.isArray() && array.size() <= 100, source, "客户多选列应为不超过 100 项的数组");
        List<String> result = new ArrayList<>();
        for (var item : array) {
            check(item.isTextual() && !item.textValue().isBlank(), source, "客户多选项必须为非空文本");
            check(!result.contains(item.textValue()), source, "客户多选项重复");
            result.add(item.textValue());
        }
        return result;
    }

    /** 主营分类先查来源对照；工厂认证在固定字典内按唯一显示名匹配。 */
    private List<String> listValues(String source, String text, boolean categories) {
        var keys = arrayValues(source, text);
        if (keys.isEmpty()) {
            return List.of();
        }
        String dictionary = categories ? CustomerStatusEnum.DICT_MAIN_CATEGORY : CustomerStatusEnum.DICT_FACTORY_CERT_REQUIRE;
        var labels = addresses.categoryLabels(dictionary);
        List<String> result = new ArrayList<>();
        for (String key : keys) {
            String local = categories ? sync.findLocalKey(dictionary, key) : key;
            var matches = labels.stream().filter(item -> (categories ? item.getId().toString() : item.getDataLabel())
                    .equals(local)).toList();
            check(matches.size() == 1, source, "客户字典项缺少对照、不存在或重名：" + dictionary);
            result.add(matches.getFirst().getDataValue());
        }
        return result;
    }

    /** 按来源顺序将品牌原键换成本地品牌键，组合键稳定标识一条客户品牌关系。 */
    private Map<Long, String> sourceBrands(String source, JsonNode row) {
        check(row != null && row.isTextual(), source, "品牌列表必须为数组文本");
        Map<Long, String> result = new LinkedHashMap<>();
        for (String key : arrayValues(source, row.textValue())) {
            check(key.matches("[1-9][0-9]{0,18}"), source, "品牌来源键无效");
            String local = sync.findLocalKey("product_brand", key);
            check(local != null, source, "缺少品牌来源对照");
            result.put(Long.valueOf(local), source + ":" + key);
        }
        return result;
    }

    /** 原位替换来源品牌，保留无关本地品牌。不可见品牌仍由客户服务保留。 */
    private List<Long> mergeBrands(Long id, String source, Map<Long, String> previous, Map<Long, String> incoming) {
        List<Long> result = new ArrayList<>();
        var next = incoming.keySet().iterator();
        var old = previous.keySet().iterator();
        if (id != null) {
            for (var row : service.querySourceBrands(id)) {
                Long brand = row.getBrandId();
                String key = sync.findSourceKey(BRAND, row.getId().toString());
                if (row.getDeleted() == 1) {
                    check(!incoming.containsKey(brand) || incoming.get(brand).equals(key), source, "不能认领历史本地品牌关系");
                    continue;
                }
                check(Objects.equals(previous.get(brand), key), source, "品牌原关系与来源不符");
                if (previous.containsKey(brand)) {
                    check(old.hasNext() && old.next().equals(brand), source, "原品牌顺序不一致");
                    if (next.hasNext()) {
                        result.add(next.next());
                    }
                } else {
                    check(!incoming.containsKey(brand), source, "新增品牌关系已存在");
                    result.add(brand);
                }
            }
        }
        check(!old.hasNext(), source, "原品牌关系缺失或不在可见范围");
        next.forEachRemaining(result::add);
        return result;
    }

    /** 客户服务重新勾选历史关系时恢复原主键，首次出现的关系才登记新对照。 */
    private void verifyBrands(Long id, String source, Map<Long, String> incoming) {
        var expected = incoming.keySet().iterator();
        for (var row : service.querySourceBrands(id)) {
            String key = incoming.get(row.getBrandId());
            if (key == null && row.getDeleted() == 0) {
                check(sync.findSourceKey(BRAND, row.getId().toString()) == null, source, "已取消的品牌仍然有效");
            } else if (key != null && row.getDeleted() == 0) {
                check(expected.hasNext() && expected.next().equals(row.getBrandId()), source, "写入品牌顺序不符");
                String local = sync.findLocalKey(BRAND, key);
                if (local == null) {
                    sync.insertLink(ids.nextLongId(), BRAND, key, row.getId().toString());
                } else {
                    check(row.getId().toString().equals(local), source, "品牌关系未恢复原行");
                }
            }
        }
        check(!expected.hasNext(), source, "品牌关系未完整写入");
    }

    /** 核对完整的审核状态、原人员和时间，不可用当前同步账号代替来源审核人。 */
    private void decodeApproval(String source, Map<String, JsonNode> row, Set<String> group,
                                String prefix, Map<String, Object> values) {
        if (group.stream().noneMatch(row::containsKey)) {
            return;
        }
        check(row.keySet().containsAll(group), source, "审核资料不完整");
        for (String suffix : List.of("State", "By", "Time")) {
            check(fields.canView(CustomerStatusEnum.RESOURCE_CUSTOMER, prefix + suffix), source, "审核资料无查看权限");
        }
        JsonNode state = row.get(prefix + "_state");
        check(state != null && state.isTextual() && state.textValue().matches("[01]"), source, "审核状态无效");
        int approved = state.asInt();
        values.put(prefix + "State", approved);
        for (String column : group) {
            if (column.endsWith("_state")) {
                continue;
            }
            JsonNode node = row.get(column);
            String property = StringUtils.underlineToCamel(column);
            if (approved == 0) {
                check(node == null || node.isNull(), source, "撤审时须清空原审核资料");
                values.put(property, null);
            } else if (column.endsWith("_by")) {
                check(node != null && node.isTextual() && node.textValue().matches("[1-9][0-9]{0,18}"),
                        source, "审核人来源键无效");
                String reviewer = sync.findLocalKey("user", node.textValue());
                check(reviewer != null, source, "审核人缺少对应关系");
                values.put(property, Long.valueOf(reviewer));
            } else if (column.endsWith("_time")) {
                check(node != null && node.isTextual(), source, "缺少原审核时间");
                try {
                    values.put(property, LocalDateTime.parse(node.textValue().replace(' ', 'T')));
                } catch (DateTimeParseException invalid) {
                    throw rejected(null, source, "原审核时间格式不正确");
                }
            } else {
                check(node == null || node.isNull() || node.isTextual(), source, "财审人名称格式不正确");
                values.put(property, node == null ? null : node.textValue());
            }
        }
    }

    /** 仅比对本次变化的列，避免覆盖并发修改或接受截断后的值。 */
    private void requireSame(String source, CustomerArchiveEntity row, Map<String, Object> expected) {
        BeanWrapperImpl data = new BeanWrapperImpl(row);
        expected.forEach((property, value) -> {
            Object actual = data.getPropertyValue(property);
            check(actual instanceof BigDecimal number && value instanceof BigDecimal decimal
                    ? number.compareTo(decimal) == 0 : Objects.equals(actual, value),
                    source, "客户字段不一致：" + property);
        });
    }

    /** 先确认地址行属于哪个来源客户，防止跨客户改挂。 */
    private String owner(Change row) {
        String key = row.getSourceKey();
        check(ADDRESS.equals(row.getKind()) && key.matches("[1-9][0-9]{0,18}"), key, "未支持的档案种类或来源键错误");
        boolean insert = "INSERT".equals(row.getOperation());
        boolean delete = "DELETE".equals(row.getOperation());
        check(insert || delete || "UPDATE".equals(row.getOperation()), key, "未支持的地址操作");
        check(insert ? empty(row.getBefore()) : addressRow(row.getBefore()), key, "地址原值不完整");
        check(delete ? empty(row.getAfter()) : addressRow(row.getAfter()), key, "地址新值不完整");
        String source = (delete ? row.getBefore() : row.getAfter()).get("customer_id").textValue();
        check(insert || source.equals(row.getBefore().get("customer_id").textValue()), key, "不能更换地址所属客户");
        return source;
    }

    /** 衣智地址只有原文与默认标志，顺序是本地资料。 */
    private boolean addressRow(Map<String, JsonNode> row) {
        return row != null && row.keySet().equals(Set.of("customer_id", "address", "preferred"))
                && row.values().stream().allMatch(value -> value != null && value.isTextual())
                && row.get("preferred").textValue().matches("[01]");
    }

    /** 空对象和省略字段都表示该侧没有原行或新行。 */
    private boolean empty(Map<String, JsonNode> row) {
        return row == null || row.isEmpty();
    }

    /** 在主档行锁下按客户范围读取地址，顺序与原客户服务一致。 */
    private List<CustomerAddressEntity> lockedAddresses(Long id) {
        return addresses.selectList(Wrappers.lambdaQuery(CustomerAddressEntity.class)
                .eq(CustomerAddressEntity::getCustomerId, id)
                .orderByAsc(CustomerAddressEntity::getSortOrder)
                .orderByAsc(CustomerAddressEntity::getId).last("FOR UPDATE"));
    }

    /**
     * 执行流程：保留原地址 -> 按对照和原值核实变更 -> 按新顺序合并后一次交给客户服务。
     * @param id 本地客户键，新建时为空
     * @param source 来源客户键
     * @param rows 同一客户的连续地址变更
     * @return 客户服务所需全部地址，新行不携带本地键
     */
    private List<CustomerAddressUpdateDTO> mergeAddresses(Long id, String source, List<Change> rows) {
        String resource = id == null ? "customerCreate" : "customer";
        for (String field : List.of("addresses", "shippingAddress", "shippingPreferred")) {
            fields.requireEdit(resource, field);
            check(id == null || fields.canView(resource, field), source, "收货地址无查看权限");
        }
        List<CustomerAddressEntity> existing = id == null ? List.of() : lockedAddresses(id);
        Map<Long, CustomerAddressUpdateDTO> updates = new HashMap<>();
        Set<String> sources = new HashSet<>();
        List<CustomerAddressUpdateDTO> inserts = new ArrayList<>();
        for (Change row : rows) {
            String key = row.getSourceKey();
            check(sources.add(key), key, "地址来源行重复");
            String local = sync.findLocalKey(ADDRESS, key);
            check((local == null) == empty(row.getBefore()), key, "地址来源对照不匹配");
            Long addressId = local == null ? null : Long.valueOf(local);
            if (addressId != null) {
                check(existing.stream().anyMatch(item -> addressId.equals(item.getId())
                        && sameAddress(item, row.getBefore())), key, "地址原值或归属不符");
            }
            if (!empty(row.getAfter())) {
                CustomerAddressUpdateDTO target = new CustomerAddressUpdateDTO();
                target.setId(addressId);
                target.setShippingAddress(row.getAfter().get("address").textValue());
                target.setPreferred("1".equals(row.getAfter().get("preferred").textValue()));
                if (addressId == null) {
                    inserts.add(target);
                } else {
                    updates.put(addressId, target);
                }
            } else {
                updates.put(addressId, null);
            }
        }
        // 未参与变化的地址只传行键，原文、默认标记及动态列由客户服务保留。
        List<CustomerAddressUpdateDTO> result = new ArrayList<>();
        for (var old : existing) {
            if (updates.containsKey(old.getId())) {
                CustomerAddressUpdateDTO updated = updates.get(old.getId());
                if (updated != null) {
                    result.add(updated);
                }
            } else {
                var keep = new CustomerAddressUpdateDTO();
                keep.setId(old.getId());
                result.add(keep);
            }
        }
        result.addAll(inserts);
        return result;
    }

    /** 按客户服务追加行的实际顺序和完整值核对新键；更新和删除只能命中原地址。 */
    private void verifyAddresses(Long id, List<Change> rows) {
        List<CustomerAddressEntity> saved = lockedAddresses(id);
        int next = saved.size() - (int) rows.stream().filter(row -> empty(row.getBefore())).count();
        for (Change row : rows) {
            String key = row.getSourceKey();
            String local = sync.findLocalKey(ADDRESS, key);
            if (empty(row.getAfter())) {
                check(saved.stream().noneMatch(item -> item.getId().toString().equals(local)), key, "地址未删除");
                continue;
            }
            check(next >= 0, key, "地址未写入");
            CustomerAddressEntity item = local == null ? saved.get(next++) : saved.stream()
                    .filter(old -> old.getId().toString().equals(local)).findFirst().orElse(null);
            check(item != null && sameAddress(item, row.getAfter()), key, "地址写入值不符");
            if (local == null) {
                sync.insertLink(ids.nextLongId(), ADDRESS, key, item.getId().toString());
            }
        }
    }

    /** 同一客户内核对地址和默认标志。 */
    private boolean sameAddress(CustomerAddressEntity item, Map<String, JsonNode> row) {
        return row.get("address").textValue().equals(item.getAddress())
                && Boolean.valueOf("1".equals(row.get("preferred").textValue())).equals(item.getPreferred());
    }

    /** 仅携带经过校验的对象键和原因，不返回业务原文。 */
    static void check(boolean valid, String key, String reason) {
        if (!valid) {
            throw rejected(null, key, reason);
        }
    }

    /** 生成可定位的失败结果，异常由事务框架回滚。 */
    static BusinessException rejected(String event, String key, String reason) {
        if (event != null) {
            log.error("档案互通 - 拒绝接收, reason: {}", reason);
        }
        return new BusinessException(UserErrorCode.PARAM_ERROR, reason,
                new ArchiveSyncVO("REJECTED", event, null, key, reason));
    }
}

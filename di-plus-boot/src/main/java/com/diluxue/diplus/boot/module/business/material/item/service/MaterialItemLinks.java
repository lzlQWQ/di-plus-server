package com.diluxue.diplus.boot.module.business.material.item.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemCustomerDao;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialLinkSource;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.query.MaterialItemQueryDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemCustomerEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.vo.MaterialItemVO;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyReferences;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 面辅料的档案关联。主档范围由调用方校验，四种来源统一从这里检查查询、字段、记录范围和停用状态。
 * @author lzl
 */
@Service
@RequiredArgsConstructor
public class MaterialItemLinks {
    static final String SUBJECT = "voucherSubjectId";
    static final String ITEM = "bindItemId";
    static final String CATEGORY = "clothingCategoryId";
    static final String CUSTOMERS = "customerIds";
    public static final Set<String> KEYS = Set.of(SUBJECT, ITEM, CATEGORY, CUSTOMERS);

    private final MaterialItemDao items;
    private final MaterialItemCustomerDao relations;
    private final FieldAccess fields;
    private final DataScopeResolver resolver;
    private final SupplyReferences supply;

    /** 来源编码、名称和决定能否新选的状态同时鉴权。 */
    private boolean readable(String key) {
        return switch (key) {
            case SUBJECT -> supply.readable(SupplyKind.Subject);
            case ITEM -> canRead("product:item:query", "productItem") && fields.canView("productItem", "disabledFlag");
            case CATEGORY -> canRead("product:category:query", "productCategory");
            case CUSTOMERS -> canRead(CustomerStatusEnum.PERM_QUERY, "customer") && fields.canView("customer", "status");
            default -> false;
        };
    }

    private boolean canRead(String permission, String resource) {
        return StpAdminUtil.hasPermission(permission) && fields.canView(resource, "code") && fields.canView(resource, "name");
    }

    /** 只有客户、科目全公司共用。款号和分类取各自来源范围。 */
    private ResolvedDataScope scope(String key) {
        return switch (key) {
            case ITEM -> resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
            case CATEGORY -> resolver.resolve(DataScopeTypeEnum.PRODUCT_CATEGORY);
            default -> null;
        };
    }

    private static BusinessException denied() {
        return new BusinessException(UserErrorCode.NO_PERMISSION, "关联档案不存在或不可用，请检查来源和权限");
    }

    /** 仅传内部已确定的字段键和 ID，按批次控制参数个数。 */
    private Map<Long, MaterialLinkSource> sources(String key, Collection<Long> ids, boolean lock) {
        Map<Long, MaterialLinkSource> indexed = new HashMap<>();
        if (ids.isEmpty()) return indexed;
        var unique = ids.stream().filter(Objects::nonNull).distinct().sorted().toList();
        var range = scope(key);
        for (int offset = 0; offset < unique.size(); offset += 500) {
            var batch = unique.subList(offset, Math.min(offset + 500, unique.size()));
            for (var row : items.linkSources(key, batch, null, range, lock)) indexed.put(row.getId(), row);
        }
        return indexed;
    }

    /** 物料 ID 必须来自已授权的主档；任何来源不可读时不得以部分结果呈现客户集合。 */
    private List<MaterialItemCustomerEntity> customers(Collection<Long> ids) {
        if (ids.isEmpty()) return List.of();
        return relations.selectList(Wrappers.lambdaQuery(MaterialItemCustomerEntity.class)
                .in(MaterialItemCustomerEntity::getMaterialId, ids)
                .orderByAsc(MaterialItemCustomerEntity::getMaterialId, MaterialItemCustomerEntity::getSortOrder));
    }

    /** 读取原始关联，仅供主档版本锁内合并、每次保存后的审计快照使用。 */
    public List<String> customerIds(Long materialId) {
        return customers(List.of(materialId)).stream().map(row -> row.getCustomerId().toString()).toList();
    }

    /** 一次按来源批量回显；Excel 取纯编码，页面取编码与名称，均先过来源权限。 */
    public void fill(List<MaterialItemVO> rows, MaterialArchive archive, boolean codesOnly) {
        if (rows.isEmpty()) return;
        fillOne(rows, archive, SUBJECT, MaterialItemVO::getVoucherSubjectId, MaterialItemVO::setVoucherSubjectId,
                MaterialItemVO::setVoucherSubjectName, codesOnly);
        fillOne(rows, archive, ITEM, MaterialItemVO::getBindItemId, MaterialItemVO::setBindItemId,
                MaterialItemVO::setBindItemName, codesOnly);
        fillOne(rows, archive, CATEGORY, MaterialItemVO::getClothingCategoryId, MaterialItemVO::setClothingCategoryId,
                MaterialItemVO::setClothingCategoryName, codesOnly);
        rows.forEach(row -> { row.setCustomerIds(null); row.setCustomerNames(null); });
        if (!fields.canView(archive.resource, CUSTOMERS) || !readable(CUSTOMERS)) return;
        var links = customers(rows.stream().map(MaterialItemVO::getId).toList());
        var byMaterial = links.stream().collect(Collectors.groupingBy(MaterialItemCustomerEntity::getMaterialId,
                Collectors.mapping(MaterialItemCustomerEntity::getCustomerId, Collectors.toList())));
        var byId = sources(CUSTOMERS, links.stream().map(MaterialItemCustomerEntity::getCustomerId).toList(), false);
        for (var row : rows) {
            var ids = byMaterial.getOrDefault(row.getId(), List.of());
            if (!byId.keySet().containsAll(ids)) continue;
            row.setCustomerIds(ids.stream().map(String::valueOf).toList());
            row.setCustomerNames(ids.stream().map(byId::get).map(v -> codesOnly ? v.getCode() : v.label()).toList());
        }
    }

    private void fillOne(List<MaterialItemVO> rows, MaterialArchive archive, String key,
            Function<MaterialItemVO, Long> getter, java.util.function.BiConsumer<MaterialItemVO, Long> setId,
            java.util.function.BiConsumer<MaterialItemVO, String> setName, boolean codesOnly) {
        boolean allowed = fields.canView(archive.resource, key) && readable(key);
        var values = allowed ? sources(key, rows.stream().map(getter).filter(Objects::nonNull).toList(), false) : null;
        for (var row : rows) {
            Long id = getter.apply(row);
            var match = allowed ? values.get(id) : null;
            if (match != null) {
                setName.accept(row, codesOnly ? match.getCode() : match.label());
            } else {
                setId.accept(row, null);
                // 空字符串是明确未绑定，null 是不可读，编辑器不能拿 null 回写覆盖隐藏值。
                setName.accept(row, allowed && id == null && !codesOnly ? "" : null);
            }
        }
    }

    /** Webhook 不允许将越权来源伪装成空值。 */
    public void verifyWebhook(MaterialItemVO row, Set<String> paths) {
        for (var path : paths) {
            boolean unavailable = switch (path) {
                case SUBJECT, "voucherSubjectName" -> row.getVoucherSubjectName() == null;
                case ITEM, "bindItemName" -> row.getBindItemName() == null;
                case CATEGORY, "clothingCategoryName" -> row.getClothingCategoryName() == null;
                case CUSTOMERS, "customerNames" -> row.getCustomerNames() == null;
                default -> false;
            };
            if (unavailable) throw denied();
        }
    }

    /** 仅允许按可见来源筛选，避免利用命中条数反查越权数据。 */
    public void verifyFilters(MaterialItemQueryDTO query) {
        filter(SUBJECT, query.getVoucherSubjectId());
        filter(ITEM, query.getBindItemId());
        filter(CATEGORY, query.getClothingCategoryId());
        filter(CUSTOMERS, query.getCustomerId());
    }

    private void filter(String key, Long id) {
        if (id != null && (!fields.canView(MaterialArchive.current().resource, key) || !readable(key)
                || !sources(key, List.of(id), false).containsKey(id))) throw denied();
    }

    /** 提交字段才复核，禁止用空值覆盖失权的单选或多选。保留停用历史项，但不能新挂停用项。 */
    public void verify(MaterialItemEntity row, MaterialItemEntity old, MaterialItemUpdateDTO submitted, boolean lock) {
        verifyOne(SUBJECT, row.getVoucherSubjectId(), old == null ? null : old.getVoucherSubjectId(), submitted, lock);
        verifyOne(ITEM, row.getBindItemId(), old == null ? null : old.getBindItemId(), submitted, lock);
        verifyOne(CATEGORY, row.getClothingCategoryId(), old == null ? null : old.getClothingCategoryId(), submitted, lock);
        if (submitted == null ? row.getCustomerIds() != null : fields.submitted(submitted, CUSTOMERS)) {
            var before = old == null ? List.<Long>of() : ids(old.getCustomerIds());
            var after = ids(row.getCustomerIds());
            check(CUSTOMERS, before, after, old == null, lock);
            row.setCustomerIds(after.stream().map(String::valueOf).toList());
        }
    }

    private void verifyOne(String key, Long value, Long previous, MaterialItemUpdateDTO input, boolean lock) {
        if (input == null ? value == null : !fields.submitted(input, key)) return;
        check(key, previous == null ? List.of() : List.of(previous), value == null ? List.of() : List.of(value),
                input == null, lock);
    }

    private void check(String key, List<Long> before, List<Long> after, boolean create, boolean lock) {
        String resource = MaterialArchive.current().resource;
        fields.requireEdit(create ? resource + "Create" : resource, key);
        if (!readable(key) || (!create && !fields.canView(resource, key))) throw denied();
        var requested = new LinkedHashSet<>(before);
        requested.addAll(after);
        var visible = sources(key, requested, lock);
        if (!visible.keySet().containsAll(requested)) throw denied();
        for (var id : after) {
            if (!before.contains(id) && !Boolean.TRUE.equals(visible.get(id).getEnabled())) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "请选择启用的档案或已审核的凭证科目");
            }
        }
    }

    /** 保持 64 位主键精度，拒绝重复、空元素、负数和越界 ID。 */
    static List<Long> ids(List<String> values) {
        if (values == null) return List.of();
        var unique = new LinkedHashSet<Long>();
        try {
            if (values.size() > 200) throw new NumberFormatException();
            for (var value : values) {
                if (value == null || !value.matches("[1-9][0-9]{0,18}") || !unique.add(Long.valueOf(value))) {
                    throw new NumberFormatException();
                }
            }
        } catch (NumberFormatException ex) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "适用客户无效或重复，最多选择 200 个");
        }
        return List.copyOf(unique);
    }

    /** 仅变更差异关系，沿用主档行锁，校验子表乐观锁；调用方同时推进主档版本。 */
    public boolean save(Long materialId, List<String> values) {
        var after = ids(values);
        var existing = customers(List.of(materialId));
        var index = existing.stream().collect(Collectors.toMap(MaterialItemCustomerEntity::getCustomerId, Function.identity()));
        boolean changed = false;
        for (int i = 0; i < after.size(); i++) {
            var row = index.remove(after.get(i));
            if (row == null) {
                row = new MaterialItemCustomerEntity();
                row.setMaterialId(materialId);
                row.setCustomerId(after.get(i));
                row.setSortOrder(i);
                requireUpdated(relations.insert(row));
            } else if (!Objects.equals(row.getSortOrder(), i)) {
                row.setSortOrder(i);
                requireUpdated(relations.updateById(row));
            } else continue;
            changed = true;
        }
        for (var removed : index.values()) {
            removed.setDeleted(true);
            requireUpdated(relations.update(removed, Wrappers.lambdaUpdate(MaterialItemCustomerEntity.class)
                    .eq(MaterialItemCustomerEntity::getId, removed.getId()).set(MaterialItemCustomerEntity::getDeleted, true)));
            changed = true;
        }
        return changed;
    }

    private static void requireUpdated(int count) {
        if (count != 1) throw new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "适用客户已变更，请刷新");
    }

    /** 通过来源编码批量解析，存在同码冲突时不自动选第一条。保存事务仍会复核并锁定。 */
    Map<String, Long> importCodes(String key, Collection<String> codes) {
        if (codes.isEmpty()) return Map.of();
        fields.requireEdit(MaterialArchive.current().resource + "Create", key);
        if (!readable(key)) throw denied();
        var distinct = new ArrayList<>(new LinkedHashSet<>(codes));
        Map<String, Long> result = new LinkedHashMap<>();
        var range = scope(key);
        for (int i = 0; i < distinct.size(); i += 500) {
            var batch = distinct.subList(i, Math.min(i + 500, distinct.size()));
            for (var row : items.linkSources(key, null, batch, range, false)) {
                if (Boolean.TRUE.equals(row.getEnabled())) result.merge(row.getCode(), row.getId(), (a, b) -> -1L);
            }
        }
        return result;
    }

    /** 审计历史只对仍有来源查看权的读者按当前编码和名称展示，不输出原始 ID。 */
    public String history(String key, String raw) {
        if (raw == null || raw.isBlank() || !readable(key)) return null;
        try {
            var keys = ids(List.of(raw.split(",")));
            var index = sources(key, keys, false);
            if (!index.keySet().containsAll(keys)) return null;
            return keys.stream().map(index::get).map(MaterialLinkSource::label).collect(Collectors.joining("、"));
        } catch (BusinessException malformed) {
            return null;
        }
    }
}

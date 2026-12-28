package com.diluxue.diplus.boot.module.business.customer.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerAddressDao;
import com.diluxue.diplus.boot.module.business.customer.domain.bo.CustomerPreparedBO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerAddressUpdateDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerAddressEntity;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerAddressVO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerArchiveVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** 客户已授权且已锁定后，在原事务内维护地址、默认标识和分类。 */
@Component
@RequiredArgsConstructor
public class CustomerLinks {
    private static final String RESOURCE = "customer";
    private static final String GROUP = "addresses";
    private static final String ADDRESS = "shippingAddress";
    private static final String PREFERRED = "shippingPreferred";
    private final CustomerAddressDao dao;
    private final FieldAccess access;
    private final PageDesignService pages;

    private void requireWrite(boolean create, String field) {
        if (!access.canEdit(create ? "customerCreate" : RESOURCE, field)
                || (!create && !access.canView(RESOURCE, field))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少客户字段权限，请刷新或联系管理员");
        }
    }

    /** 只校验新选入的字典值，未移除的停用值仍可保留。 */
    List<String> categories(List<String> values, List<String> old, boolean creating) {
        if (values == null || values.isEmpty()) {
            if (old != null && !old.isEmpty()) requireWrite(creating, "mainCategories");
            return List.of();
        }
        requireWrite(creating, "mainCategories");
        check(values.size() <= 100, "主营分类最多选择 100 项");
        var seen = new HashSet<String>();
        for (String value : values) {
            check(value != null && !value.isBlank() && value.length() <= 255 && seen.add(value), "主营分类不能为空或重复");
        }
        var added = values.stream().filter(v -> old == null || !old.contains(v)).toList();
        if (!added.isEmpty()) {
            var enabled = dao.lockCategories(CustomerStatusEnum.DICT_MAIN_CATEGORY, added);
            check(enabled.containsAll(added), "主营分类不存在或已停用，请重新选择");
        }
        return List.copyOf(values);
    }

    /** 导出取当前系列名称，保留失效的历史字典原值。 */
    Map<String, String> labels() {
        if (!access.canView(RESOURCE, "mainCategories")) return Map.of();
        Map<String, String> result = new HashMap<>();
        for (var item : dao.categoryLabels(CustomerStatusEnum.DICT_MAIN_CATEGORY)) {
            if (item.getDataLabel() != null) result.putIfAbsent(item.getDataValue(), item.getDataLabel());
        }
        return result;
    }

    /** 批量回显。无子列权不查询具体内容，动态列仅在详情中装配。 */
    void fill(List<CustomerArchiveVO> records, boolean detail) {
        if (records.isEmpty() || !access.canView(RESOURCE, GROUP)) return;
        boolean address = access.canView(RESOURCE, ADDRESS);
        boolean preferred = access.canView(RESOURCE, PREFERRED);
        var query = Wrappers.lambdaQuery(CustomerAddressEntity.class)
                .select(CustomerAddressEntity::getCustomerId, CustomerAddressEntity::getId);
        var ids = records.stream().map(CustomerArchiveVO::getId).toList();
        if (address || preferred) {
            query.select(CustomerAddressEntity.class, f -> "customer_id".equals(f.getColumn())
                    || address && "address".equals(f.getColumn()) || preferred && "preferred".equals(f.getColumn()));
        }
        query.in(CustomerAddressEntity::getCustomerId, ids).orderByAsc(CustomerAddressEntity::getCustomerId)
                .orderByAsc(CustomerAddressEntity::getSortOrder).orderByAsc(CustomerAddressEntity::getId);
        Map<Long,List<CustomerAddressVO>> byCustomer = new HashMap<>();
        for (var row : dao.selectList(query)) {
            var item = new CustomerAddressVO();
            item.setId(row.getId());
            if (address) item.setShippingAddress(row.getAddress());
            if (preferred) item.setPreferred(row.getPreferred());
            byCustomer.computeIfAbsent(row.getCustomerId(), key -> new ArrayList<>()).add(item);
        }
        for (var record : records) {
            var rows = byCustomer.getOrDefault(record.getId(), List.of());
            record.setAddresses(rows);
            if (detail) pages.fillRows(RESOURCE, record.getId(), GROUP, rows, CustomerAddressVO::getId);
        }
    }

    private List<CustomerAddressEntity> locked(Long customerId) {
        return dao.selectList(Wrappers.lambdaQuery(CustomerAddressEntity.class)
                .eq(CustomerAddressEntity::getCustomerId, customerId)
                .orderByAsc(CustomerAddressEntity::getSortOrder)
                .orderByAsc(CustomerAddressEntity::getId).last("FOR UPDATE"));
    }

    /** 模板不带地址行号主键。按原文认领旧行，避免把动态列移植给不同地址。 */
    boolean importRows(Long customerId, CustomerPreparedBO input, boolean creating) {
        if (input.getShippingAddress() == null) return false;
        for (String key : List.of(GROUP, ADDRESS, PREFERRED)) requireWrite(creating, key);
        var existing = creating ? List.<CustomerAddressEntity>of() : locked(customerId);
        if (!existing.isEmpty() && dao.hasDynamicData(customerId)) {
            throw new BusinessException("已有收货地址明细动态值，请在客户详情逐行修改");
        }
        var original = existing.stream().collect(Collectors.toMap(CustomerAddressEntity::getAddress, a -> a));
        var rows = new ArrayList<CustomerAddressUpdateDTO>();
        var selected = input.getShippingPreferred();
        check(selected == null || selected > 0 && selected <= input.getShippingAddress().size(), "默认收货行号不正确");
        for (String address : input.getShippingAddress()) {
            var row = new CustomerAddressUpdateDTO();
            var old = original.get(address);
            if (old != null) row.setId(old.getId());
            row.setShippingAddress(address);
            if (selected != null) row.setPreferred(selected == rows.size() + 1);
            rows.add(row);
        }
        return sync(customerId, rows, creating, existing);
    }

    boolean save(Long customerId, List<CustomerAddressUpdateDTO> rows, boolean creating) {
        if (rows == null) return false;
        requireWrite(creating, GROUP);
        return sync(customerId, rows, creating, creating ? List.of() : locked(customerId));
    }

    private boolean sync(Long customerId, List<CustomerAddressUpdateDTO> rows, boolean creating,
                         List<CustomerAddressEntity> existing) {
        check(rows.size() <= 50, "最多填写 50 个收货地址");
        var remaining = existing.stream().collect(Collectors.toMap(CustomerAddressEntity::getId, a -> a));
        var seen = new HashSet<String>();
        var target = new ArrayList<CustomerAddressEntity>();
        var dirty = new ArrayList<CustomerAddressEntity>();
        int preferredCount = 0;
        for (var row : rows) {
            check(row != null, "请填写收货地址");
            var old = row.getId() == null ? null : remaining.remove(row.getId());
            check(row.getId() == null || old != null, "收货地址明细重复、不存在或不属于此客户");
            if (row.getShippingAddress() != null || old == null) requireWrite(creating, ADDRESS);
            if (row.getPreferred() != null) requireWrite(creating, PREFERRED);
            String value = row.getShippingAddress() == null && old != null ? old.getAddress() : row.getShippingAddress();
            check(value != null && !value.isBlank() && value.length() <= 500 && value.indexOf('\n') < 0 && value.indexOf('\r') < 0,
                    "每行请填写一个收货地址，最多 500 字符");
            value = value.strip();
            check(seen.add(value), "收货地址不能重复");
            boolean preferred = row.getPreferred() != null ? row.getPreferred()
                    : old != null && Boolean.TRUE.equals(old.getPreferred());
            if (preferred) check(++preferredCount <= 1, "只能选择一个默认收货地址");
            var item = new CustomerAddressEntity();
            item.setId(row.getId());
            item.setCustomerId(customerId);
            item.setAddress(value);
            item.setPreferred(preferred);
            item.setSortOrder(target.size() + 1);
            item.setVersion(old == null ? Integer.valueOf(0) : old.getVersion());
            item.setDeleted(0);
            target.add(item);
            if (old == null || !Objects.equals(item.getSortOrder(), old.getSortOrder())
                    || !value.equals(old.getAddress()) || !Objects.equals(item.getPreferred(), old.getPreferred())) {
                dirty.add(item);
            }
        }
        if (!remaining.isEmpty()) {
            requireWrite(false, ADDRESS);
            requireWrite(false, PREFERRED);
        }
        for (var old : remaining.values()) requireAffected(dao.deleteById(old));
        for (var row : dirty) requireAffected(row.getId() == null ? dao.insert(row) : dao.updateById(row));
        boolean extensions = pages.saveRows(RESOURCE, customerId, GROUP, rows,
                rows.stream().map(CustomerAddressUpdateDTO::getId).toList(),
                target.stream().map(CustomerAddressEntity::getId).toList(), creating);
        return extensions || !dirty.isEmpty() || !remaining.isEmpty();
    }

    private static void requireAffected(int count) {
        if (count != 1) throw new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "地址已变更，请刷新后重试");
    }

    private static void check(boolean valid, String message) {
        if (!valid) throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }
}

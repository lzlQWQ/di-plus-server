package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryLineVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierAttachmentVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierPayTypeVO;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 往来单位独立保存的子表。读取和工作簿均受同一组权限控制，增量维护保留未提交的兄弟行。 */
public enum PartnerRows {
    LINES("partnerFactory", "lines", "lineQuery", "lineCreate", "lineUpdate", "lineDelete"),
    PAY_TYPES("partnerSupplier", "payTypes", "payTypeQuery", "payTypeUpdate", "payTypeUpdate", "payTypeUpdate"),
    ATTACHMENTS("partnerSupplier", "attachments", "attachmentQuery", "attachmentUpdate", "attachmentUpdate", "attachmentUpdate");

    private final String resource;
    private final String group;
    private final String read;
    private final String add;
    private final String edit;
    private final String remove;

    PartnerRows(String resource, String group, String read, String add, String edit, String remove) {
        this.resource = resource;
        this.group = group;
        this.read = read;
        this.add = add;
        this.edit = edit;
        this.remove = remove;
    }

    static PartnerRows find(String resource, String group) {
        for (var rows : values()) {
            if (rows.resource.equals(resource) && rows.group.equals(group)) return rows;
        }
        return null;
    }

    boolean view() {
        return PageDesignService.allowed(resource, "query") && PageDesignService.allowed(resource, read)
                && (this != ATTACHMENTS || PageDesignService.allowed(resource, "attachmentList"));
    }

    boolean create() { return PageDesignService.allowed(resource, add); }
    boolean update() { return PageDesignService.allowed(resource, edit); }
    boolean delete() { return PageDesignService.allowed(resource, remove); }

    /** 在加载原档案和子表之前校验分组白名单和子操作权。 */
    public static PartnerRows authorize(PageModule module, String section, boolean writing) {
        var rows = find(module.name(), section);
        PageDesignService.require(rows != null && rows.view() && (!writing || rows.update()));
        return rows;
    }

    /** 只从本次实际插入的实体取新主键。混合提交中原行保留自身主键，与显示序号、名称无关。 */
    public void save(PageDesignService pages, Long parent, List<? extends DetailColumn> rows,
                     List<Long> original, List<Long> inserted) {
        var newIds = inserted.iterator();
        var keys = new ArrayList<Long>(rows.size());
        for (Long id : original) keys.add(id == null ? newIds.next() : id);
        pages.saveRowChanges(resource, parent, group, rows, original, keys, Set.of());
    }

    public void add(PageDesignService pages, Long parent, List<? extends DetailColumn> rows, List<Long> inserted) {
        save(pages, parent, rows, Collections.nCopies(rows.size(), null), inserted);
    }

    public void remove(PageDesignService pages, Long parent, Set<Long> removed) {
        pages.saveRowChanges(resource, parent, group, List.of(), List.of(), List.of(), removed);
    }

    public interface Item extends DetailColumn {
        Long getId();
        Integer getVersion();
    }

    /** 主档版本由通用工作簿校验。子表单独保存，因此固定键还需校验扩展档和明细版本。 */
    @Getter
    public static final class Sheet implements PageDesignService.Row {
        private final Long id;
        private final Integer version;
        private final List<Entry> entries;
        @Setter
        private Map<String, List<String>> extensions;

        public Sheet(Long id, Integer version, Integer extensionVersion, List<? extends Item> rows) {
            if (id == null || version == null || extensionVersion == null) throw new BusinessException("档案版本缺失");
            this.id = id;
            this.version = version;
            this.entries = rows.stream().map(row -> new Entry(extensionVersion, row)).toList();
        }

        public List<Entry> getLines() { return entries; }
        public List<Entry> getPayTypes() { return entries; }
        public List<Entry> getAttachments() { return entries; }

        /** 仅在工作簿已确认完整复合键后，转换为前端用于匹配的原始行主键。 */
        public Map<String, Map<String, List<String>>> patches(Map<String, Map<String, List<String>>> checked) {
            var result = new LinkedHashMap<String, Map<String, List<String>>>();
            for (var entry : entries) {
                var values = checked.get(entry.id);
                if (values != null) result.put(entry.rowId.toString(), values);
            }
            if (result.size() != checked.size()) throw new BusinessException("明细已变更，请重新导出");
            return result;
        }
    }

    @Getter
    public static final class Entry implements DetailColumn {
        @Getter(lombok.AccessLevel.NONE)
        private final Item source;
        private final Long rowId;
        private final String id;
        @Setter
        private Map<String, List<String>> rowExtensions;

        private Entry(Integer extensionVersion, Item item) {
            if (item.getId() == null || item.getVersion() == null) throw new BusinessException("明细主键或版本缺失");
            source = item;
            rowId = item.getId();
            id = rowId + ":" + item.getVersion() + ":" + extensionVersion;
            rowExtensions = item.getRowExtensions();
        }

        /** 识别信息按原子表字段授权裁剪，不回传附件路径或文件标识。 */
        void appendLabel(java.util.StringJoiner label, FieldAccess access) {
            if (source instanceof PartnerFactoryLineVO line) {
                if (access.canView("partnerFactoryLine", "factoryPremises") && line.getFactoryPremises() != null) {
                    label.add(line.getFactoryPremises());
                }
                if (access.canView("partnerFactoryLine", "groupName") && line.getGroupName() != null) label.add(line.getGroupName());
            } else if (source instanceof PartnerSupplierPayTypeVO payType
                    && access.canView("partnerSupplierPayType", "name") && payType.getName() != null) {
                label.add(payType.getName());
            } else if (source instanceof PartnerSupplierAttachmentVO file
                    && access.canView("partnerSupplierAttachment", "name") && file.getName() != null) {
                label.add(file.getName());
            }
        }
    }
}

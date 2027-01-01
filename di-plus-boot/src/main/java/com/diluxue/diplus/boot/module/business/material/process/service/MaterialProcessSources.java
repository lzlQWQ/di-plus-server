package com.diluxue.diplus.boot.module.business.material.process.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.material.development.domain.entity.DevelopmentStatus;
import com.diluxue.diplus.boot.module.business.material.development.service.DevelopmentService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessOwner;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessSource;
import com.diluxue.diplus.boot.module.business.material.process.domain.vo.MaterialProcessVO.Option;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.supplier.constant.ExternalSupplierMode;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.outsource.dao.ProcessOutsourceDao;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.entity.ProcessOutsourceEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 原档候选及锁内复核。枚举分流后分别使用开发单、面辅料、外发工序、款号和往来单位的原权限。
 * @author Codex
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MaterialProcessSources {
    /** 头表和三个可编辑明细组的共同资源。 */
    static final String RESOURCE = "materialProcess";
    private final DevelopmentService developments;
    private final MaterialItemDao materials;
    private final ProductItemDao styles;
    private final ProcessOutsourceDao operations;
    private final PartnerArchiveDao archives;
    private final PartnerArchiveService partners;
    private final DataScopeOperations scopes;
    private final FieldAccess fields;

    /** 使用实际身份和当前应用限制后的权限，不按角色名放行。 */
    static boolean allowed(String permission) {
        var user = RequestUtil.getRequestUser();
        var current = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag()) || current != null
                && current.getPermissionList() != null && current.getPermissionList().contains(permission));
    }

    /** 权限和来源缺失统一拒绝，不回显不可见主键。 */
    static void require(boolean permitted) {
        if (!permitted) {
            log.error("工序档案授权或来源不可用，操作人 {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对工序及原档的权限和范围");
        }
    }

    /** 只输出固定的业务失败原因，不记录字段原文。 */
    static void check(boolean valid, String reason) {
        if (!valid) {
            log.error("工序档案校验失败，原因 {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 请求不能覆盖目标原始业务类型。 */
    static MaterialProcessSource owner(String kind) {
        if (MaterialProcessOwner.DEVELOPMENT.equalsValue(kind)) return MaterialProcessSource.DEVELOPMENT;
        if (MaterialProcessOwner.FABRIC.equalsValue(kind)) return MaterialProcessSource.FABRIC;
        throw new BusinessException(UserErrorCode.PARAM_ERROR, "请选择面料开发单或正式面料");
    }

    /** 来源编码和名称分别核验，开放路径须独立授权。 */
    private void authorize(MaterialProcessSource type) {
        require(allowed(type.getPermission()));
        String resource = type.getResource();
        require(fields.canView(resource, type == MaterialProcessSource.DEVELOPMENT ? "number" : "code")
                && fields.canView(resource, "name"));
        RequestUtil.requireOpenRoute(type.getRoute());
        switch (type) {
            case DEVELOPMENT -> require(fields.canView(resource, "status"));
            case FABRIC, ACCESSORY, STYLE -> require(fields.canView(resource, "disabledFlag"));
            case OUTSOURCE -> require(fields.canView(resource, "outsourceType") && fields.canView(resource, "status"));
            case SUPPLIER, FACTORY -> {
                var archive = type == MaterialProcessSource.SUPPLIER ? PartnerArchiveEnum.SUPPLIER : PartnerArchiveEnum.FACTORY;
                require(allowed(archive.getDetailPermission()) && partners.canReference(archive) && fields.canView(resource, "status"));
            }
        }
    }

    /** 仅允许受控的字段和来源组合，避免借通用下拉访问其他业务。 */
    static boolean accepts(String field, MaterialProcessSource source) {
        return switch (field) {
            case "ownerId" -> source == MaterialProcessSource.DEVELOPMENT || source == MaterialProcessSource.FABRIC;
            case "operationId" -> source == MaterialProcessSource.OUTSOURCE;
            case "processingMaterialId" -> source == MaterialProcessSource.FABRIC;
            case "recipientId" -> source == MaterialProcessSource.SUPPLIER || source == MaterialProcessSource.FACTORY;
            case "materialId" -> source == MaterialProcessSource.FABRIC || source == MaterialProcessSource.ACCESSORY;
            case "styleId" -> source == MaterialProcessSource.STYLE;
            case "supplierId" -> source == MaterialProcessSource.SUPPLIER;
            default -> false;
        };
    }

    /** 精确查询按键集合过滤，模糊下拉最多取前一百条，排序稳定。 */
    private static <T> List<T> fetch(BaseMapper<T> dao, LambdaQueryWrapper<T> q, Set<Long> ids, boolean lock) {
        // 锁只用于写事务中的精确来源。
        if (lock) {
            require(ids != null && !ids.isEmpty());
            q.last("FOR UPDATE");
        }
        return ids == null ? dao.selectList(new Page<>(1, 100, false), q) : dao.selectList(q);
    }

    /** 同一业务类型只发起一次范围查询，已有关系保留停用标志，新增或审核时必须有效。 */
    Map<Long, Option> lookup(MaterialProcessSource source, Set<Long> ids, String keyword, boolean lock) {
        if (ids != null && ids.isEmpty()) return Map.of();
        authorize(source);
        String term = StringUtils.stripToNull(keyword);
        var result = new LinkedHashMap<Long, Option>();
        switch (source) {
            case DEVELOPMENT -> {
                for (var row : developments.processSources(ids, term, lock)) {
                    result.put(row.getId(), new Option(row.getId(), row.getNumber() + " · " + row.getName(), row.getVersion(),
                            !DevelopmentStatus.CLOSED.name().equals(row.getStatus())));
                }
            }
            case FABRIC, ACCESSORY -> {
                var archive = source == MaterialProcessSource.FABRIC ? MaterialArchive.FABRIC : MaterialArchive.ACCESSORY;
                var q = Wrappers.lambdaQuery(MaterialItemEntity.class)
                        .select(MaterialItemEntity::getId, MaterialItemEntity::getCode, MaterialItemEntity::getName,
                                MaterialItemEntity::getDisabledFlag, MaterialItemEntity::getVersion)
                        .eq(MaterialItemEntity::getAccessoryFlag, archive.accessory());
                if (ids != null) q.in(MaterialItemEntity::getId, ids);
                if (term != null) q.and(w -> w.like(MaterialItemEntity::getCode, term).or().like(MaterialItemEntity::getName, term));
                q.orderByAsc(MaterialItemEntity::getId);
                scopes.query(q, archive.scope, MaterialItemEntity::getDepartmentId);
                for (var row : fetch(materials, q, ids, lock)) {
                    result.put(row.getId(), new Option(row.getId(), row.getCode() + " · " + row.getName(), row.getVersion(),
                            Boolean.FALSE.equals(row.getDisabledFlag())));
                }
            }
            case OUTSOURCE -> {
                var q = Wrappers.lambdaQuery(ProcessOutsourceEntity.class)
                        .select(ProcessOutsourceEntity::getId, ProcessOutsourceEntity::getCode, ProcessOutsourceEntity::getName,
                                ProcessOutsourceEntity::getVersion, ProcessOutsourceEntity::getStatus)
                        .eq(ProcessOutsourceEntity::getOutsourceType, ProcessEnums.OutsourceType.FABRIC.getValue());
                if (ids != null) q.in(ProcessOutsourceEntity::getId, ids);
                else q.eq(ProcessOutsourceEntity::getStatus, ProcessEnums.EnableStatus.ENABLED.getValue());
                if (term != null) q.and(w -> w.like(ProcessOutsourceEntity::getCode, term).or().like(ProcessOutsourceEntity::getName, term));
                q.orderByAsc(ProcessOutsourceEntity::getId);
                for (var row : fetch(operations, q, ids, lock)) {
                    result.put(row.getId(), new Option(row.getId(), row.getCode() + " · " + row.getName(), row.getVersion(),
                            ProcessEnums.EnableStatus.ENABLED.equalsValue(row.getStatus())));
                }
            }
            case STYLE -> {
                var q = Wrappers.lambdaQuery(ProductItemEntity.class)
                        .select(ProductItemEntity::getId, ProductItemEntity::getName, ProductItemEntity::getCode,
                                ProductItemEntity::getVersion, ProductItemEntity::getDisabledFlag)
                        .isNull(ProductItemEntity::getOwnerSetId);
                if (ids != null) q.in(ProductItemEntity::getId, ids);
                else q.eq(ProductItemEntity::getDisabledFlag, false);
                if (term != null) q.and(w -> w.like(ProductItemEntity::getCode, term).or().like(ProductItemEntity::getName, term));
                scopes.query(q, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId);
                q.orderByAsc(ProductItemEntity::getId);
                for (var row : fetch(styles, q, ids, lock)) {
                    result.put(row.getId(), new Option(row.getId(), row.getCode() + " · " + row.getName(), row.getVersion(),
                            Boolean.FALSE.equals(row.getDisabledFlag())));
                }
            }
            case SUPPLIER, FACTORY -> {
                var type = source == MaterialProcessSource.SUPPLIER ? PartnerArchiveEnum.SUPPLIER : PartnerArchiveEnum.FACTORY;
                var q = Wrappers.lambdaQuery(PartnerArchiveEntity.class)
                        .select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getCode, PartnerArchiveEntity::getName,
                                PartnerArchiveEntity::getVersion, PartnerArchiveEntity::getStatus)
                        .eq(PartnerArchiveEntity::getArchiveType, type.getValue());
                if (ids != null) q.in(PartnerArchiveEntity::getId, ids);
                else q.eq(PartnerArchiveEntity::getStatus, PartnerArchiveEnum.STATUS_ENABLED);
                if (term != null) q.and(w -> w.like(PartnerArchiveEntity::getCode, term).or().like(PartnerArchiveEntity::getName, term));
                if (type == PartnerArchiveEnum.SUPPLIER) {
                    q.and(w -> w.isNull(PartnerArchiveEntity::getExternalMode).or().in(PartnerArchiveEntity::getExternalMode,
                            ExternalSupplierMode.MATERIAL.getValue(), ExternalSupplierMode.PURCHASE.getValue()));
                }
                q.orderByAsc(PartnerArchiveEntity::getId);
                for (var row : fetch(archives, q, ids, lock)) {
                    boolean active = Objects.equals(row.getStatus(), PartnerArchiveEnum.STATUS_ENABLED);
                    if (lock && active) {
                        // 供应商仍需核对物料级外部来源及其扩展记录。
                        if (type == PartnerArchiveEnum.SUPPLIER) partners.referenceMaterialSupplier(row.getId());
                        else partners.referenceName(type, row.getId());
                    }
                    result.put(row.getId(), new Option(row.getId(), row.getCode() + " · " + row.getName(), row.getVersion(), active));
                }
            }
        }
        return result;
    }

    /** 按操作分组核验来源类型和真实字段 -> 仅返回能选的原档标签。 */
    @Transactional(readOnly = true)
    public List<Option> options(String field, MaterialProcessSource source, String keyword) {
        require(allowed("material:process:query") && fields.canView(RESOURCE, field) && accepts(field, source));
        require(switch (field) {
            case "ownerId" -> fields.canView(RESOURCE, "ownerKind");
            case "operationId", "processingMaterialId" -> fields.canView(RESOURCE, "steps");
            case "recipientId" -> fields.canView(RESOURCE, "steps") && fields.canView(RESOURCE, "recipientKind");
            case "materialId" -> fields.canView(RESOURCE, "materials") && fields.canView(RESOURCE, "materialKind");
            default -> fields.canView(RESOURCE, "materials");
        });
        return lookup(source, null, keyword, false).values().stream()
                .filter(row -> "ownerId".equals(field) || Boolean.TRUE.equals(row.getActive())).toList();
    }

    /** 写入前按真实来源重读并锁定，不接受请求中的名称或范围快照。 */
    Option target(String kind, Long key, Integer version) {
        require(key != null && fields.canView(RESOURCE, "ownerKind") && fields.canView(RESOURCE, "ownerId"));
        var actual = lookup(owner(kind), Set.of(key), null, true).get(key);
        require(actual != null);
        check(Boolean.TRUE.equals(actual.getActive()) && Objects.equals(actual.getVersion(), version), "原档状态或版本已变化，请重新读取");
        return actual;
    }
}

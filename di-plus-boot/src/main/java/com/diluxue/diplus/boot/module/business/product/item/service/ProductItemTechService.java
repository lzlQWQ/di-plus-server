package com.diluxue.diplus.boot.module.business.product.item.service;

import static com.diluxue.diplus.boot.module.business.product.item.service.ProductItemTechRules.*;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemMaterialDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechLineDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechVersionDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemTechUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemMaterialEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechLineEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechVersionEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemTechVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.*;
import java.time.LocalDateTime;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import jakarta.annotation.Resource;
import org.apache.commons.lang3.math.NumberUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 款号独立明细。先授权款号，再复核用料来源、明细字段和动态列，按组保存。 */
@Service
@RequiredArgsConstructor
public class ProductItemTechService {
    private static final String ITEM = "productItem";
    private static final String CONFLICT = "技术资料已变化，请刷新后再保存";

    private final ProductItemDao styles;
    private final ProductItemTechLineDao lines;
    private final ProductItemTechVersionDao versions;
    private final ProductItemMaterialDao links;
    private final MaterialItemDao materials;
    private final DataScopeResolver resolver;
    private final DataScopeOperations scopes;
    private final FieldAccess fields;
    private final FileService files;
    private final PageDesignService pages;
    @Resource
    private ProductItemPolicyService policy;

    /**
     * 复核目标款的实际写入范围及来源查看范围 -> 检查已审核模板 -> 裁掉不可填写的列和旧行身份。
     * 只读返回，模板带入后按目标款现有版本和尺码再次校验，源款后续变更不追改目标。
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ProductItemTechVO queryTemplates(Long itemId, Long sourceItemId) {
        authorize(Group.BOX, true);
        permit(StpAdminUtil.hasPermission("product:item:boxCopy") && fields.canView(ITEM, "code")
                && fields.canView(ITEM, "name") && fields.canView(ITEM, "disabledFlag"));
        check(!itemId.equals(sourceItemId), "请选择其他款号的已审模板");
        // 尺码列必须可读并可写，防止复制时把看不到的指定尺码变成全码。
        permit(List.of("schemeName", "name", "styleSize", "pieces", "boxLength", "boxWidth", "boxHeight")
                .stream().allMatch(key -> writable(Group.BOX, key, null, true)));
        permit(activeStyle(itemId, true) && activeStyle(sourceItemId, false));
        // 目标分组已审核时不提供带入动作。
        var target = version(itemId, Group.BOX);
        check(target == null || !Boolean.TRUE.equals(target.getApprovedFlag()), "目标款号箱规已审核，请先撤审");
        // 仅复制原始业务列，不复制动态字段、文件、主键及任何审核信息。
        var source = version(sourceItemId, Group.BOX);
        check(source != null && Boolean.TRUE.equals(source.getApprovedFlag()), "请选择已审核箱规的来源款号");
        var output = new ProductItemTechVO();
        output.setVersion(target == null ? 0 : target.getVersion());
        output.setApprovedFlag(false);
        var rows = new ArrayList<ProductItemTechVO.Row>();
        for (var row : lines.rows(sourceItemId, Group.BOX.code)) {
            // 只带入目标新增时可写的值，不能凭复制获得额外权限。
            var copy = new ProductItemTechVO.Row();
            var from = new BeanWrapperImpl(row);
            var to = new BeanWrapperImpl(copy);
            for (var key : Group.BOX.keys) {
                if (writable(Group.BOX, key, null, true)) to.setPropertyValue(key, from.getPropertyValue(key));
            }
            rows.add(copy);
        }
        output.setRows(rows);
        return output;
    }

    /** 限定独立启用款号 -> 目标按写范围、来源按读范围 -> 只核对行数，不读取档案其他信息。 */
    private boolean activeStyle(Long id, boolean target) {
        // 内建套装子款无独立档案入口，不得充当选款来源。
        var query = Wrappers.lambdaQuery(ProductItemEntity.class).eq(ProductItemEntity::getId, id)
                .isNull(ProductItemEntity::getOwnerSetId).eq(ProductItemEntity::getDisabledFlag, false);
        return styles.selectCount(target
                ? scopes.query(query, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId)
                : scopes.read(query, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId)) == 1L;
    }

    /** 独立查询与 Webhook、Excel 共用款号及来源范围校验。 */
    @Transactional(readOnly = true)
    public ProductItemTechVO queryDetail(Long itemId, String group) {
        return read(itemId, Group.of(group), Set.of());
    }

    /** 映射中任一字段失权即拒发，不能把无权数据替换成空值后仍对外发送。 */
    @Transactional(readOnly = true)
    public ProductItemTechVO queryWebhook(Long itemId, String group, Set<String> paths) {
        return read(itemId, Group.of(group), paths);
    }

    private ProductItemTechVO read(Long id, Group group, Set<String> paths) {
        authorize(group, false);
        permit(styles.canCopyMaterial(id, resolver.read(DataScopeTypeEnum.PRODUCT_ITEM)));
        var version = version(id, group);
        var rows = lines.rows(id, group.code);
        var sources = sources(id, group, rows.stream().map(ProductItemTechLineEntity::getMaterialLineId).toList(), false);
        var output = project(id, group, rows, sources, version == null ? 0 : version.getVersion(), paths);
        if (canViewState(fields, group.code)) output.setApprovedFlag(version != null && Boolean.TRUE.equals(version.getApprovedFlag()));
        return output;
    }

    /** 至少有一个可见业务字段方能获取分组行标识。 */
    private void authorize(Group group, boolean write) {
        permit(StpAdminUtil.hasPermission("product:item:query") && StpAdminUtil.hasPermission("product:item:techQuery"));
        permit(canViewGroup(fields, group.code));
        if (write) permit(StpAdminUtil.hasPermission("product:item:update") && StpAdminUtil.hasPermission("product:item:techSave")
                && canViewState(fields, group.code));
    }

    /** 明细和页面设计共用的基本查看门槛，具体记录和用料另行复核。 */
    public static boolean canViewGroup(FieldAccess fields, String groupName) {
        var group = Group.of(groupName);
        return (group != Group.CONSUMPTION || fields.canView(ITEM, "materials"))
                && group.keys.stream().anyMatch(key -> visible(fields, group, key, null));
    }

    /** 动态列工作簿、审计与保存共用审核组清单。 */
    public static boolean reviewable(String groupName) {
        return Group.of(groupName).reviewable();
    }

    /** 审核状态单独只读授权，避免通过可编辑性推断审批状态。 */
    public static boolean canViewState(FieldAccess fields, String groupName) {
        var group = Group.of(groupName);
        return !group.reviewable() || fields.canView(group.resource, "approvedFlag");
    }

    private boolean visible(Group group, String key, MaterialArchive archive) {
        return visible(fields, group, key, archive);
    }

    private static boolean visible(FieldAccess fields, Group group, String key, MaterialArchive archive) {
        if (!group.keys.contains(key) || !fields.canView(group.resource, key)) return false;
        return switch (key) {
            case "styleColor" -> fields.canView(ITEM, "colors");
            case "styleSize" -> fields.canView(ITEM, "sizes");
            case "specName" -> archive == null || fields.canView(archive.resource, "specifications");
            case "colorNumber" -> archive == null || fields.canView(archive.resource, "colors");
            default -> true;
        };
    }

    private boolean writable(Group group, String key, MaterialArchive archive, boolean add) {
        return visible(group, key, archive) && fields.canEdit(group.resource + (add ? "Create" : ""), key);
    }

    private ProductItemTechVersionEntity version(Long itemId, Group group) {
        return versions.selectOne(Wrappers.lambdaQuery(ProductItemTechVersionEntity.class)
                .eq(ProductItemTechVersionEntity::getItemId, itemId)
                .eq(ProductItemTechVersionEntity::getGroupCode, group.code));
    }

    /** 占用一次版本。首存依赖已持有的款号行锁，此后用框架乐观锁自动递增版本。 */
    private int advance(Long itemId, Group group, Integer expected) {
        var current = version(itemId, group);
        check(Objects.equals(expected, current == null ? 0 : current.getVersion()), CONFLICT);
        if (current == null) {
            current = new ProductItemTechVersionEntity();
            current.setItemId(itemId);
            current.setGroupCode(group.code);
            current.setVersion(1);
            current.setApprovedFlag(false);
            check(versions.insert(current) == 1, CONFLICT);
        } else {
            check(!Boolean.TRUE.equals(current.getApprovedFlag()), "技术资料已审核，请先撤审");
            updateVersion(current);
        }
        return current.getVersion();
    }

    /** 在已授权且锁定的款号内，校验分组和旧版本，撤审时用实体策略清空审核人和时间。 */
    private void updateVersion(ProductItemTechVersionEntity current) {
        check(versions.update(current, Wrappers.lambdaUpdate(ProductItemTechVersionEntity.class)
                .eq(ProductItemTechVersionEntity::getItemId, current.getItemId())
                .eq(ProductItemTechVersionEntity::getGroupCode, current.getGroupCode())
                .eq(ProductItemTechVersionEntity::getId, current.getId())) == 1, CONFLICT);
    }

    /** 仅审核已保存且非空的整组明细，分组和审核方向独立授权。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0]", operation = "变更款号技术资料审核状态")
    public ProductItemTechVO review(Long itemId, String code, Integer expected, boolean approve) {
        var group = Group.of(code);
        check(group.reviewable(), "此分组不支持审核或撤审");
        authorize(group, false);
        permit(StpAdminUtil.hasPermission("product:item:" + code + (approve ? "Approve" : "Revoke")));
        permit(canViewState(fields, code) && group.keys.stream().allMatch(key -> visible(group, key, null)));
        var scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
        var locked = styles.lockItems(List.of(itemId), scope);
        permit(locked.size() == 1 && locked.get(0).getOwnerSetId() == null);
        check(!Boolean.TRUE.equals(locked.get(0).getDisabledFlag()), "款号已停用，不能变更技术资料审核状态");
        var current = version(itemId, group);
        check(current != null && Objects.equals(current.getVersion(), expected), CONFLICT);
        check(Boolean.TRUE.equals(current.getApprovedFlag()) != approve, "审核状态已变化，请刷新后重试");
        var rows = lines.rows(itemId, group.code);
        check(!rows.isEmpty(), "请先保存技术资料");
        if (approve && group.keys.contains("styleSize")) {
            var sizes = styles.readSizes(itemId, false, scope).stream()
                    .filter(size -> !Boolean.TRUE.equals(size.getDisabledFlag()))
                    .map(size -> size.getCode()).collect(Collectors.toSet());
            check(rows.stream().allMatch(row -> row.getStyleSize() == null || sizes.contains(row.getStyleSize())),
                    "款码已停用或变化，请先调整技术资料");
        }
        Long actor = RequestUtil.getRequestUserId();
        permit(actor != null && actor > 0);
        current.setApprovedFlag(approve);
        current.setApproverId(approve ? actor : null);
        current.setApproveTime(approve ? LocalDateTime.now() : null);
        updateVersion(current);
        var output = project(itemId, group, rows, Collections.emptyMap(), current.getVersion(), Set.of());
        output.setApprovedFlag(approve);
        return output;
    }

    /** 复核旧、新两端用料。任一来源越权时整组拒绝，避免隐藏行在整组保存时被遗漏删除。 */
    private Map<Long,ProductItemMaterialEntity> sources(Long itemId, Group group, List<Long> keys, boolean write) {
        if (group != Group.CONSUMPTION || keys.isEmpty()) return Collections.emptyMap();
        var ids = keys.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        check(!ids.isEmpty(), "请先选择款号用料");
        var selected = links.selectList(Wrappers.lambdaQuery(ProductItemMaterialEntity.class)
                .eq(ProductItemMaterialEntity::getItemId, itemId).in(ProductItemMaterialEntity::getId, ids));
        permit(selected.size() == ids.size() && selected.stream().allMatch(r -> r.getSnapshot() != null));
        var byArchive = selected.stream().collect(Collectors.groupingBy(ProductItemTechService::archiveOf));
        for (var entry : byArchive.entrySet()) {
            var archive = entry.getKey();
            permit(StpAdminUtil.hasPermission(archive.permission + "query") && fields.canView(archive.resource, "name"));
            var sourceIds = entry.getValue().stream().map(ProductItemMaterialEntity::getMaterialId).distinct().toList();
            var query = Wrappers.lambdaQuery(MaterialItemEntity.class).eq(MaterialItemEntity::getAccessoryFlag, archive.accessory())
                    .in(MaterialItemEntity::getId, sourceIds);
            var scoped = write ? scopes.query(query, archive.scope, MaterialItemEntity::getDepartmentId)
                    : scopes.read(query, archive.scope, MaterialItemEntity::getDepartmentId);
            permit(materials.selectCount(scoped) == sourceIds.size());
        }
        return selected.stream().collect(Collectors.toMap(ProductItemMaterialEntity::getId, row -> row));
    }

    private static MaterialArchive archiveOf(ProductItemMaterialEntity link) {
        return link == null ? null : MaterialArchive.of(link.getSnapshot().getAccessory());
    }

    /** 只投影可读字段。返回图片只带文件预览所需信息，不附带上传人或文件存储键。 */
    private ProductItemTechVO project(Long itemId, Group group, List<ProductItemTechLineEntity> rows,
            Map<Long,ProductItemMaterialEntity> sources, int version, Set<String> paths) {
        for (var key : paths) {
            boolean derived = group == Group.FILL && "fillWeight".equals(key)
                    && visible(group, "fillArea", null) && visible(group, "fillRate", null)
                    || group == Group.BOX && "volume".equals(key)
                    && visible(group, "boxLength", null) && visible(group, "boxWidth", null) && visible(group, "boxHeight", null);
            permit("id".equals(key) || visible(group, key, null) || derived && fields.canView(group.resource, key));
        }
        var output = new ProductItemTechVO();
        output.setVersion(version);
        if (canViewState(fields, group.code)) output.setApprovedFlag(false);
        var projected = new ArrayList<ProductItemTechVO.Row>();
        for (var row : rows) {
            var archive = archiveOf(sources.get(row.getMaterialLineId()));
            var data = new ProductItemTechVO.Row();
            data.setId(row.getId());
            var from = new BeanWrapperImpl(row);
            var to = new BeanWrapperImpl(data);
            for (var key : group.keys) {
                if (visible(group, key, archive)) to.setPropertyValue(key, from.getPropertyValue(key));
                else permit(!paths.contains(key));
            }
            // 只使用已授权的维度计算，缺少任一维度或体积查看权时不透露结果。
            if (group == Group.BOX && fields.canView(group.resource, "volume")
                    && data.getBoxLength() != null && data.getBoxWidth() != null && data.getBoxHeight() != null) {
                data.setVolume(data.getBoxLength().multiply(data.getBoxWidth()).multiply(data.getBoxHeight()).movePointLeft(6));
            }
            if (group == Group.FILL && fields.canView(group.resource, "fillWeight")
                    && data.getFillArea() != null && data.getFillRate() != null) {
                data.setFillWeight(data.getFillArea().multiply(data.getFillRate()));
            }
            projected.add(data);
        }
        var previews = pictures(projected.stream().map(ProductItemTechVO.Row::getPicture).toList(), false);
        projected.forEach(row -> row.setPictureFile(previews.get(row.getPicture())));
        pages.fillRows(ITEM, itemId, group.section, projected, ProductItemTechVO.Row::getId);
        output.setRows(projected);
        return output;
    }

    /** 新关联只开放通用文件夹和本人上传的图片，文件管理员可复用通用图片。 */
    static boolean usableImage(FileVO file, boolean added) {
        if (!FileFolderTypeEnum.COMMON.equalsValue(file.getFolderType()) || file.getFileType() == null
                || !Set.of("jpg", "jpeg", "png", "webp").contains(file.getFileType().toLowerCase(Locale.ROOT))) return false;
        return !added || StpAdminUtil.hasPermission("support:file:upload")
                && (StpAdminUtil.hasPermission("support:file:query")
                    || file.getCreateBy() != null && file.getCreateBy().equals(RequestUtil.getRequestUserId()));
    }

    private Map<String, FileVO> pictures(List<String> keys, boolean validate) {
        Map<String, FileVO> result = new HashMap<>();
        var ids = keys.stream().filter(Objects::nonNull).map(NumberUtils::toLong).distinct().toList();
        if (ids.isEmpty()) return result;
        check(ids.stream().allMatch(id -> id > 0), "图片文件编号无效");
        for (var file : files.getFileListByIds(ids)) {
            if (!usableImage(file, validate)) continue;
            var preview = new FileVO();
            preview.setId(file.getId());
            preview.setFileType(file.getFileType());
            preview.setFileName(file.getFileName());
            preview.setFileUrl(file.getFileUrl());
            result.put(file.getId().toString(), preview);
        }
        if (validate) check(ids.size() == result.size(), "请选择有权使用的 JPG、PNG 或 WebP 图片");
        return result;
    }

    /**
     * 款号已锁定，按新增用料与启用款码生成分码单耗。原行只携带主键，保留已保存的方案和扩展列。
     * 复用独立保存的目标权限、来源范围、字段写入、版本和动态列校验，随主档一起审计。
     */
    public void defaultConsumption(Long itemId, List<ProductItemMaterialEntity> additions) {
        RequestUtil.requireOpenRoute("PUT /openapi/product/item/{itemId}/tech/{group}");
        authorize(Group.CONSUMPTION, true);
        permit(fields.canView(ITEM, "sizes"));
        var sizes = styles.readSizes(itemId, false, resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).stream()
                .filter(size -> !Boolean.TRUE.equals(size.getDisabledFlag())).map(size -> size.getCode()).toList();
        if (sizes.isEmpty()) return;
        var current = version(itemId, Group.CONSUMPTION);
        var request = new ProductItemTechUpdateDTO();
        request.setVersion(current == null ? 0 : current.getVersion());
        var previous = lines.rows(itemId, Group.CONSUMPTION.code);
        var rows = buildDefaultRows(previous, additions, sizes);
        if (rows.size() == previous.size()) return;
        request.setRows(rows);
        update(itemId, Group.CONSUMPTION.code, request);
    }

    /** 已限定款码的用料仅带到对应的一码。既有方案只传行主键，避免混入无权读取的字段。 */
    static List<ProductItemTechUpdateDTO.Row> buildDefaultRows(List<ProductItemTechLineEntity> previous,
            List<ProductItemMaterialEntity> additions, List<String> sizes) {
        var rows = new ArrayList<ProductItemTechUpdateDTO.Row>();
        for (var line : previous) {
            var keep = new ProductItemTechUpdateDTO.Row();
            keep.setId(line.getId());
            rows.add(keep);
        }
        for (var line : additions) {
            for (var size : sizes) {
                if (line.getStyleSize() != null && !size.equals(line.getStyleSize())) continue;
                check(rows.size() < 200, "自动分码后超出 200 行，请调整用料或款码范围");
                var row = new ProductItemTechUpdateDTO.Row();
                row.setMaterialLineId(line.getId());
                row.setStyleColor(line.getStyleColor());
                row.setStyleSize(size);
                row.setQuantity(line.getQuantity());
                rows.add(row);
            }
        }
        return rows;
    }

    /** 主档串行化款号引用更改，明细各组仅校验自己的版本。读取最新已提交的款色和用料，避免等待锁期间使用旧快照。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0]", operation = "修改款号技术资料")
    public ProductItemTechVO update(Long itemId, String code, ProductItemTechUpdateDTO input) {
        var group = Group.of(code);
        authorize(group, true);
        var scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
        var locked = styles.lockItems(List.of(itemId), scope);
        permit(locked.size() == 1 && locked.get(0).getOwnerSetId() == null);
        check(!Boolean.TRUE.equals(locked.get(0).getDisabledFlag()), "款号已停用，不能维护技术资料");
        if (group == Group.CONSUMPTION) policy.checkMutable(itemId);
        var version = advance(itemId, group, input.getVersion());
        var previous = lines.rows(itemId, code);
        var original = new LinkedHashMap<Long,ProductItemTechLineEntity>();
        previous.forEach(row -> original.put(row.getId(), row));
        var keys = new ArrayList<>(previous.stream().map(ProductItemTechLineEntity::getMaterialLineId).toList());
        input.getRows().forEach(row -> keys.add(row.getMaterialLineId()));
        var sources = sources(itemId, group, keys, true);

        var colors = new HashSet<String>();
        var sizes = new HashSet<String>();
        if (group.keys.contains("styleSize") && !input.getRows().isEmpty()) {
            if (group == Group.CONSUMPTION) styles.readColors(itemId, false, scope).stream().filter(c -> !Boolean.TRUE.equals(c.getDisabledFlag()))
                    .forEach(c -> colors.add(c.getCode()));
            styles.readSizes(itemId, false, scope).stream().filter(s -> !Boolean.TRUE.equals(s.getDisabledFlag()))
                    .forEach(s -> sizes.add(s.getCode()));
        }

        var cells = new HashSet<Cell>();
        var additions = new ArrayList<String>();
        var result = new ArrayList<ProductItemTechLineEntity>();
        var changedRows = new ArrayList<ProductItemTechLineEntity>();
        int previousIndex = -1;
        boolean reordered = false;
        for (var row : input.getRows()) {
            var old = row.getId() == null ? null : original.remove(row.getId());
            check(row.getId() == null || old != null, "技术资料行重复或不属于当前款号与分组");
            var oldLine = old == null ? null : old.getMaterialLineId();
            var newLine = row.getMaterialLineId() == null ? oldLine : row.getMaterialLineId();
            var archive = archiveOf(sources.get(newLine));
            if (old != null && !Objects.equals(oldLine, newLine)) {
                // 不允许通过改挂另一档案绕过原有隐藏规格或色号的来源字段权限。
                for (var field : List.of("colorNumber", "specName")) {
                    permit(writable(group, field, archiveOf(sources.get(oldLine)), false) && writable(group, field, archive, false));
                }
            }
            if (old != null) {
                if (old.getSortOrder() < previousIndex) reordered = true;
                previousIndex = old.getSortOrder();
            }
            var oldColor = old == null ? null : old.getStyleColor();
            var oldSize = old == null ? null : old.getStyleSize();
            var oldPicture = old == null ? null : old.getPicture();
            var data = merge(group, row, old, key -> writable(group, key, archive, old == null));
            if (data.getPicture() != null && !data.getPicture().equals(oldPicture)) additions.add(data.getPicture());
            if (group == Group.CONSUMPTION) {
                // 停用后只允许保留原行上的原值，不能将其复制到新行。
                if (!Objects.equals(oldColor, data.getStyleColor())) check(data.getStyleColor() == null || colors.contains(data.getStyleColor()), "请选择本款启用的款色");
                checkSnapshot(data, sources.get(data.getMaterialLineId()).getSnapshot());
                check(cells.add(new Cell(data.getSchemeName(), data.getMaterialLineId(), data.getStyleColor(), data.getStyleSize())),
                        "同一方案、用料、款色和款码不能重复");
            }
            if (!Objects.equals(oldSize, data.getStyleSize())) check(data.getStyleSize() == null || sizes.contains(data.getStyleSize()), "请选择本款启用的款码");
            if (group == Group.GRADE || group == Group.FILL) {
                check(cells.add(new Cell(data.getName(), null, null, data.getStyleSize())), "同一部位和款码不能重复");
            }
            data.setItemId(itemId);
            data.setGroupCode(code);
            data.setSortOrder(result.size());
            result.add(data);
            if (changed(group, old, data)) {
                if (group == Group.CONSUMPTION) policy.checkLoss(archive.accessory(), data.getLossRate());
                changedRows.add(data);
            }
        }
        // 旧行改序会同时移动另一侧的明细，需校验整个分组，而非只校验后移的那一行。
        for (var affected : reordered ? previous : original.values()) {
            var archive = archiveOf(sources.get(affected.getMaterialLineId()));
            permit(group.keys.stream().allMatch(key -> writable(group, key, archive, false)));
        }
        if (group == Group.BOX) checkBoxes(result);
        pictures(additions, true);
        persist(itemId, group, changedRows, original.keySet());
        boolean extensionsChanged = pages.saveRows(ITEM, itemId, group.section, input.getRows(),
                input.getRows().stream().map(ProductItemTechUpdateDTO.Row::getId).toList(),
                result.stream().map(ProductItemTechLineEntity::getId).toList(), false);
        check(extensionsChanged || !changedRows.isEmpty() || !original.isEmpty(), "技术资料没有变化，无需保存");
        return project(itemId, group, result, sources, version, Set.of());
    }

    /** 在已持有的授权主档行锁内，变更仅限当前款号与分组的原主键。 */
    private void persist(Long id, Group group, List<ProductItemTechLineEntity> rows, Set<Long> deleted) {
        if (!deleted.isEmpty()) {
            check(lines.delete(Wrappers.lambdaQuery(ProductItemTechLineEntity.class)
                    .eq(ProductItemTechLineEntity::getItemId, id).eq(ProductItemTechLineEntity::getGroupCode, group.code)
                    .in(ProductItemTechLineEntity::getId, deleted)) == deleted.size(), CONFLICT);
        }
        for (var row : rows) {
            if (row.getId() == null) check(lines.insert(row) == 1, CONFLICT);
            else check(lines.update(row, Wrappers.lambdaUpdate(ProductItemTechLineEntity.class)
                    .eq(ProductItemTechLineEntity::getItemId, id).eq(ProductItemTechLineEntity::getGroupCode, group.code)
                    .eq(ProductItemTechLineEntity::getId, row.getId())) == 1, CONFLICT);
        }
    }
}

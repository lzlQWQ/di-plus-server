package com.diluxue.diplus.boot.module.business.product.item.service;

import static com.diluxue.diplus.boot.module.business.product.item.service.ProductItemTechRules.*;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.archivesync.dao.ArchiveSyncDao;
import com.diluxue.diplus.boot.module.business.archivesync.domain.dto.ArchiveSyncAddDTO.Change;
import com.fasterxml.jackson.databind.JsonNode;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.module.support.file.domain.dto.query.FileQueryDTO;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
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
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechLineDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechVersionDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemTechUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductTechDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechEntity;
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
import com.diluxue.diplus.base.common.util.DateUtil;
import lombok.extern.slf4j.Slf4j;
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
@Slf4j
@RequiredArgsConstructor
public class ProductItemTechService implements FileService.ProductFiles {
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
    @Resource
    private ProductItemTechDao measurements;

    @Resource
    private ArchiveSyncDao archiveLinks;
    @Resource
    private SnowflakeIdGenerator archiveIds;
    @Resource
    private jakarta.validation.Validator archiveValidator;

    /** 衣智同一款内的头行和尺码格共同构成迪加技术行，必须整组校验后保存。 */
    @Transactional(rollbackFor = Exception.class)
    public void syncArchiveRows(Long itemId, List<Change> rows, boolean snapshot) {
        var scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
        permit(styles.lockItems(List.of(itemId), scope).size() == 1);
        Map<Group,List<Change>> groups = new LinkedHashMap<>();
        for (Change row : rows) {
            Group group = switch (row.getKind()) {
                case "ba_item_pack" -> Group.PACK;
                case "ba_item_other_cost" -> Group.FEE;
                case "ba_item_std_pack" -> Group.STANDARD;
                case "ba_item_customs" -> Group.CUSTOMS;
                case "ba_item_wash_mark", "ba_item_wash_mark_list" -> Group.WASH;
                case "ba_item_box", "ba_item_box_list" -> Group.BOX;
                case "ba_item_part_fill", "ba_item_part_fill_list" -> Group.FILL;
                case "ba_item_customer_size", "ba_item_customer_size_list" -> Group.CUSTOMER;
                case "ba_item_mate_color", "ba_item_mate_size" -> Group.CONSUMPTION;
                case "ba_item_size_unit", "ba_item_part_size", "ba_item_part_size_list", "ba_item_part_size_skip_list",
                        "ba_item_part_size_original_list", "ba_item_part_size_customer_list",
                        "ba_item_part_size_wash_list" -> Group.GRADE;
                default -> throw new BusinessException(com.diluxue.diplus.base.common.code.UserErrorCode.PARAM_ERROR, "技术行用途未核实");
            };
            groups.computeIfAbsent(group, ignored -> new ArrayList<>()).add(row);
        }
        groups.forEach((group, changes) -> saveArchiveGroup(itemId, group, changes, scope, snapshot));
    }

    /** 只查明确登记的衣智原键，不能按同号或名称关联。 */
    private Long archiveId(String kind, String key) {
        check(key != null && key.matches("[1-9][0-9]{0,18}"), "缺少技术资料关联");
        String id = archiveLinks.findLocalKey(kind, key);
        check(id != null && id.matches("[1-9][0-9]{0,18}"), "缺少技术资料对照");
        return Long.valueOf(id);
    }

    private static String archiveText(Map<String, JsonNode> image, String field) {
        JsonNode value = image.get(field);
        if (value == null || value.isNull()) return null;
        check(value.isTextual(), "技术列必须为文本");
        return value.textValue();
    }

    private static Map<String,String> techFields(String kind) {
        return switch (kind) {
            case "ba_item_pack" -> Map.of("name","name","remarks","remark");
            case "ba_item_other_cost" -> Map.of("item","name","price","price","group_remark","remark");
            case "ba_item_std_pack" -> Map.of("scheme_name","schemeName","issue_qty","issueQty","price","price");
            case "ba_item_customs" -> Map.of("country_code","country","tariff_no","code","customs_product_name","name",
                    "customs_unit","customsUnit","tag_rate","tagRate","formula","formula","item_color_codes","styleColor",
                    "customs_product_name_en","englishName");
            case "ba_item_wash_mark" -> Map.of("code","code","name","name","country","country","remark","remark");
            case "ba_item_wash_mark_list" -> Map.of("name","washSymbol");
            case "ba_item_part_size" -> Map.of("part_name","name","size_unit","measureUnit","error","positiveError",
                    "neg_error","negativeError","pre_rule","stepBefore","next_rule","stepAfter","remark","remark");
            case "ba_item_part_size_list" -> Map.of("size","measureValue");
            case "ba_item_part_size_skip_list" -> Map.of("size","stepOverride");
            case "ba_item_part_size_original_list" -> Map.of("size","originalValue");
            case "ba_item_part_size_customer_list" -> Map.of("size","customerValue");
            case "ba_item_part_size_wash_list" -> Map.of("size","washValue");
            case "ba_item_part_fill" -> Map.of("part_name","name","rate","fillRate");
            case "ba_item_part_fill_list" -> Map.of("area","fillArea");
            case "ba_item_box" -> Map.of("box_name","schemeName","length","boxLength","width","boxWidth","height","boxHeight","nw","netWeight");
            case "ba_item_box_list" -> Map.of("box_number","pieces");
            case "ba_item_customer_size" -> Map.of("name","personName","employee_code","personCode","idx","internalCutNo",
                    "match_no","matchNo","dept_no","deptNo","cut_no","cutNo","sex","sex","deploy","deploy","remark","remark");
            case "ba_item_customer_size_list" -> Map.of("size_value","sizeText","part_name","name");
            case "ba_item_mate_color" -> Map.of("color_code","colorNumber","size_qty","quantity","wast_rate","lossRate","price","price","remark","remark");
            case "ba_item_mate_size" -> Map.of("model","specName","qty","quantity","wast","lossRate","price","price","remarks1","remark");
            default -> throw new IllegalStateException("未登记的技术资料列");
        };
    }

    private void saveArchiveGroup(Long itemId, Group group, List<Change> changes, ResolvedDataScope scope, boolean snapshot) {
        authorize(group, true);
        var original = lines.rows(itemId, group.code);
        var forms = new ArrayList<ProductItemTechUpdateDTO.Row>();
        Map<Long, ProductItemTechUpdateDTO.Row> existing = new LinkedHashMap<>();
        for (var line : original) {
            var form = new ProductItemTechUpdateDTO.Row();
            form.setId(line.getId());
            forms.add(form);
            existing.put(line.getId(), form);
        }
        String header = switch (group) {
            case GRADE -> "ba_item_part_size";
            case FILL -> "ba_item_part_fill";
            case BOX -> "ba_item_box";
            case CUSTOMER -> "ba_item_customer_size";
            case WASH -> "ba_item_wash_mark";
            default -> "";
        };
        String parent = switch (group) {
            case GRADE -> "part_size_id";
            case FILL -> "part_fill_id";
            case BOX -> "item_box_id";
            case CUSTOMER -> "customer_size_id";
            case WASH -> "item_wash_mark_id";
            default -> "";
        };
        var heads = new LinkedHashMap<String,Change>();
        for (Change row : changes) if (row.getKind().equals(header)) heads.put(row.getSourceKey(), row);
        Set<String> applied = new HashSet<>();
        Map<Change,ProductItemTechUpdateDTO.Row> additions = new LinkedHashMap<>();
        Map<String,ProductItemTechUpdateDTO.Row> cells = new HashMap<>();
        // 一条衣智表头可覆盖多个款码。用表头和尺码格的组合来源键反查，不靠部位名称合并。
        if (!header.isEmpty()) {
            for (var line : original) {
                String binding = archiveLinks.findSourceKey(header, line.getId().toString());
                if (binding == null) continue;
                String[] owner = binding.split(":", -1);
                check(owner.length == 2, "技术行缺少所属分组对照");
                var form = existing.get(line.getId());
                if (group == Group.GRADE) cells.put(binding, form);
                Change head = heads.get(owner[0]);
                if (head == null) continue;
                if (snapshot && "INSERT".equals(head.getOperation())) {
                    checkArchiveValues(group, line, head.getKind(), head.getAfter());
                    applied.add(owner[0]);
                    continue;
                }
                if ("DELETE".equals(head.getOperation())) forms.remove(form);
                else {
                    check("UPDATE".equals(head.getOperation()), "技术资料头行已存在");
                    checkArchiveValues(group, line, head.getKind(), head.getBefore());
                    fillArchive(form, head);
                }
                applied.add(owner[0]);
            }
        }
        for (Change row : changes) {
            String kind = row.getKind();
            if ("ba_item_size_unit".equals(kind)) {
                // 尺寸单位随整款变化，原有尺寸和误差必须在本次保存中一起换算。
                String unit = archiveText(row.getAfter(), "size_unit");
                check("UPDATE".equals(row.getOperation()) && ("cm".equals(unit) || "in".equals(unit)
                        || original.isEmpty()), "缺少有效尺寸单位");
                for (var line : original) {
                    check(Objects.equals(line.getMeasureUnit(), archiveText(row.getBefore(), "size_unit")), CONFLICT);
                    existing.get(line.getId()).setMeasureUnit(unit);
                }
                continue;
            }
            if (kind.equals(header)) continue;
            boolean create = "INSERT".equals(row.getOperation()), remove = "DELETE".equals(row.getOperation());
            var image = remove ? row.getBefore() : row.getAfter();
            String parentKey = archiveText(image, parent);
            String size = archiveText(image, "size_id");
            String cell = parentKey + ":" + size;
            boolean extra = group == Group.GRADE && !"ba_item_part_size_list".equals(kind);
            ProductItemTechUpdateDTO.Row form;
            if (create) {
                String mapped = archiveLinks.findLocalKey(kind, row.getSourceKey());
                if (snapshot && mapped != null) {
                    var local = original.stream().filter(line -> mapped.equals(line.getId().toString()))
                            .findFirst().orElse(null);
                    check(local != null, "技术行与款号分组不匹配");
                    if (!header.isEmpty()) {
                        String member = group == Group.GRADE ? size : row.getSourceKey();
                        check(mapped.equals(archiveLinks.findLocalKey(header, parentKey + ":" + member)), CONFLICT);
                    }
                    if (size != null) {
                        Long sizeId = archiveId("product_item_size", size);
                        check(styles.readSizes(itemId, false, scope).stream().anyMatch(v -> sizeId.equals(v.getId())
                                && Objects.equals(v.getCode(), local.getStyleSize())), CONFLICT);
                    }
                    if (group == Group.CONSUMPTION) {
                        check(archiveId("product_item_material", archiveText(image, "mate_id")).equals(local.getMaterialLineId()), CONFLICT);
                    }
                    checkArchiveValues(group, local, kind, image);
                    continue;
                }
                check(mapped == null, "技术行来源已对应");
                if (extra) {
                    form = cells.get(cell);
                    check(form != null, "缺少对应款码的尺寸值");
                } else {
                    form = new ProductItemTechUpdateDTO.Row();
                    forms.add(form);
                }
                additions.put(row, form);
            } else {
                form = existing.get(archiveId(kind, row.getSourceKey()));
                check(form != null, "技术行与款号分组不匹配");
                var local = original.stream().filter(line -> line.getId().equals(form.getId())).findFirst().orElseThrow();
                checkArchiveValues(group, local, kind, row.getBefore());
                if (remove && !extra) {
                    forms.remove(form);
                    if (parentKey != null) applied.add(parentKey);
                    continue;
                }
            }
            if (group == Group.GRADE && !extra) cells.put(cell, form);
            if (create && !extra && !header.isEmpty()) {
                Change head = heads.get(parentKey);
                check(head != null && !"DELETE".equals(head.getOperation()), "技术行缺少所属分组资料");
                fillArchive(form, head);
                applied.add(parentKey);
            }
            if (size != null) {
                Long id = archiveId("product_item_size", size);
                String code = styles.readSizes(itemId, false, scope).stream().filter(v -> id.equals(v.getId()))
                        .map(v -> v.getCode()).findFirst().orElse(null);
                check(code != null, "技术资料款码不属于当前款");
                form.setStyleSize(code);
            }
            if (group == Group.CONSUMPTION || group == Group.STANDARD) {
                if (group == Group.CONSUMPTION && image.containsKey("mate_id")) form.setMaterialLineId(archiveId("product_item_material", archiveText(image,"mate_id")));
                if (group == Group.STANDARD) {
                    String parentId = archiveText(image, "parent_id");
                    check(parentId == null || parentId.equals("0"), "标准包装子款需先核实组成");
                }
                if (image.containsKey("item_color_id")) {
                    Long id = archiveId("product_item_color", archiveText(image,"item_color_id"));
                    String color = styles.readColors(itemId, false, scope).stream().filter(v -> id.equals(v.getId()))
                            .map(v -> v.getCode()).findFirst().orElse(null);
                    check(color != null, "技术资料款色不属于当前款");
                    form.setStyleColor(color);
                }
            }
            fillArchive(form, row);
        }
        check(applied.containsAll(heads.keySet()), "技术分组缺少可核实的尺码行");
        if (snapshot && additions.isEmpty() && changes.stream().allMatch(row -> "INSERT".equals(row.getOperation()))) return;
        if (original.isEmpty() && forms.isEmpty() && changes.stream()
                .allMatch(row -> "ba_item_size_unit".equals(row.getKind()))) return;
        var input = new ProductItemTechUpdateDTO();
        var current = version(itemId, group);
        input.setVersion(current == null ? 0 : current.getVersion());
        input.setRows(forms);
        check(archiveValidator.validate(input).isEmpty(), "技术资料超出字段或精度范围");
        var result = update(itemId, group.code, input);
        for (var entry : additions.entrySet()) {
            int index = forms.indexOf(entry.getValue());
            check(index >= 0 && forms.lastIndexOf(entry.getValue()) == index, "技术行身份不唯一");
            Long local = result.getRows().get(index).getId();
            archiveLinks.insertLink(archiveIds.nextLongId(), entry.getKey().getKind(), entry.getKey().getSourceKey(), local.toString());
            if (!header.isEmpty() && (group != Group.GRADE || "ba_item_part_size_list".equals(entry.getKey().getKind()))) {
                var detail = entry.getKey().getAfter();
                String member = group == Group.GRADE ? archiveText(detail,"size_id") : entry.getKey().getSourceKey();
                archiveLinks.insertLink(archiveIds.nextLongId(), header,
                        archiveText(detail, parent) + ":" + member, local.toString());
            }
        }
    }

    private void checkArchiveValues(Group group, ProductItemTechLineEntity local, String kind, Map<String,JsonNode> image) {
        var stored = new BeanWrapperImpl(local);
        for (var column : techFields(kind).entrySet()) {
            if (!image.containsKey(column.getKey())) continue;
            permit(visible(group, column.getValue(), null));
            String value = archiveText(image, column.getKey());
            Object previous = stored.getPropertyValue(column.getValue());
            check(previous instanceof java.math.BigDecimal number && value != null
                    ? number.compareTo(new java.math.BigDecimal(value)) == 0
                    : Objects.equals(Objects.toString(previous, null), value), CONFLICT);
        }
    }

    private static void fillArchive(ProductItemTechUpdateDTO.Row form, Change row) {
        var target = new BeanWrapperImpl(form);
        var image = row.getAfter();
        boolean remove = "DELETE".equals(row.getOperation());
        check(remove || Objects.toString(archiveText(image, "picture_url"), "").isBlank(), "缺少已核实的技术原件");
        for (var column : techFields(row.getKind()).entrySet()) {
            if (!remove && !image.containsKey(column.getKey())) continue;
            String value = remove ? null : archiveText(image, column.getKey());
            if (value == null) {
                if (form.getClearFields() == null) form.setClearFields(new ArrayList<>());
                form.getClearFields().add(column.getValue());
            } else {
                target.setPropertyValue(column.getValue(), value);
            }
        }
    }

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
        // 只读查询可使用当前人员关联范围；不在写入路径复用。
        var scope = resolver.read(DataScopeTypeEnum.PRODUCT_ITEM);
        permit(styles.canCopyMaterial(id, scope));
        var version = version(id, group);
        var rows = lines.rows(id, group.code);
        // 拆分后的价格和配发数只对能查看当前组成及相应子款的用户开放，工作簿与通知共用。
        if (group == Group.STANDARD) checkPackParts(id, rows, List.of(), scope);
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
        // 客户尺寸依附于本款尺寸表部位，来源失权后不得通过明细、动态列或工作簿读取。
        if (group == Group.CUSTOMER && !fields.canView(ITEM, "measurements")) return false;
        if (!group.keys.contains(key) || !fields.canView(group.resource, key)) return false;
        return switch (key) {
            case "styleColor" -> fields.canView(ITEM, "colors");
            case "styleSize" -> fields.canView(ITEM, "sizes");
            // 子款选择器仅能使用授权的款号或款名，关联键本身不能充当名称。
            case "packPartId" -> fields.canView(ITEM, "parts") && (fields.canView(ITEM, "code") || fields.canView(ITEM, "name"));
            // 关联值使用纸样编号、名称和审核状态，撤权后同时撤回选择键。
            case "paperId" -> fields.canView(Group.PAPER.resource, "name") && fields.canView(Group.PAPER.resource, "code")
                    && fields.canView(Group.PAPER.resource, "approvedFlag");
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
            updateVersion(current, false);
        }
        return current.getVersion();
    }

    /** 在已授权且锁定的款号内，校验分组和旧版本，撤审时用实体策略清空审核人和时间。 */
    private void updateVersion(ProductItemTechVersionEntity current, boolean expectedApproval) {
        check(versions.update(current, Wrappers.lambdaUpdate(ProductItemTechVersionEntity.class)
                .eq(ProductItemTechVersionEntity::getApprovedFlag, expectedApproval)
                .eq(ProductItemTechVersionEntity::getItemId, current.getItemId())
                .eq(ProductItemTechVersionEntity::getGroupCode, current.getGroupCode())
                .eq(ProductItemTechVersionEntity::getId, current.getId())) == 1, CONFLICT);
    }

    /** 仅审核已保存且非空的整组明细，分组和审核方向独立授权。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0]", operation = "变更款号技术资料审核状态")
    public ProductItemTechVO review(Long itemId, String code, Integer expected, boolean approve) {
        return review(itemId, code, expected, approve, RequestUtil.getRequestUserId(), DateUtil.now());
    }

    /** 复用分组审核限制，保留来源审核人和时间，不能用执行账号代审。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0]", operation = "同步技术资料审核")
    public void syncArchiveReview(Long itemId, Change row, boolean snapshot) {
        var before = row.getBefore();
        var after = row.getAfter();
        String code = archiveText(after, "group_code");
        check("UPDATE".equals(row.getOperation()) && Set.of("pack","fee","grade","fill").contains(code)
                && code.equals(archiveText(before,"group_code")), "审核分组无效");
        boolean approve = "1".equals(archiveText(after, "approved_flag"));
        check((approve ? "0" : "1").equals(archiveText(before, "approved_flag"))
                && (approve ? "1" : "0").equals(archiveText(after, "approved_flag")), "分组审核状态不匹配");
        RequestUtil.requireOpenRoute("GET /openapi/product/item/{itemId}/tech/{group}");
        RequestUtil.requireOpenRoute("POST /openapi/product/item/{itemId}/tech/" + code + (approve ? "/approve" : "/revoke"));
        var active = approve ? after : before;
        Long person = archiveId("user", archiveText(active, "approver_id"));
        String time = archiveText(active, "approve_time");
        check(time != null, "缺少技术资料审核时间");
        var date = java.time.LocalDateTime.parse(time.replace(' ', 'T'));
        var current = version(itemId, Group.of(code));
        if (snapshot && approve && current != null && Boolean.TRUE.equals(current.getApprovedFlag())) {
            authorize(Group.of(code), false);
            permit(canViewState(fields, code));
            check(person.equals(current.getApproverId()) && date.equals(current.getApproveTime()), CONFLICT);
            return;
        }
        check(current != null && (approve || person.equals(current.getApproverId()) && date.equals(current.getApproveTime())), CONFLICT);
        review(itemId, code, current.getVersion(), approve, person, date);
    }

    private ProductItemTechVO review(Long itemId, String code, Integer expected, boolean approve,
                                    Long actor, java.time.LocalDateTime time) {
        // 按分组记录审批动作，具体状态由变更审计提供。
        log.info("款号技术资料 - 变更审核状态, group: {}", code);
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
        // 审核重新核对主档部位，撤审允许先解除锁以修正历史资料。
        if (approve && group == Group.CUSTOMER) checkCustomerSource(itemId, rows);
        if (approve && group.keys.contains("styleSize")) {
            var sizes = styles.readSizes(itemId, false, scope).stream()
                    .filter(size -> !Boolean.TRUE.equals(size.getDisabledFlag()))
                    .map(size -> size.getCode()).collect(Collectors.toSet());
            check(rows.stream().allMatch(row -> row.getStyleSize() == null || sizes.contains(row.getStyleSize())),
                    "款码已停用或变化，请先调整技术资料");
        }
        // 同款写操作共用款号行锁。图样仍引用已审纸样时，必须先在图样页解除关联。
        if (group == Group.PAPER) {
            if (approve) {
                // 文件删除后不能将失效资料转为已审。
                paperFiles(rows.stream().map(ProductItemTechLineEntity::getPaperFile).toList(), false, true);
                // 复核已上传的预览图，不要求审核人有上传权。
                var images = rows.stream().map(ProductItemTechLineEntity::getPicture).filter(Objects::nonNull).distinct().toList();
                check(pictures(images, false).size() == images.size(), "纸样图片已失效，请先调整纸样");
            } else {
                // 仅判断是否被引用，不输出图样编号或其他未授权内容。
                check(lines.rows(itemId, Group.PATTERN.code).stream().noneMatch(r -> r.getPaperId() != null),
                        "纸样正在使用，请先解除图样关联");
            }
        }
        permit(actor != null && actor > 0);
        current.setApprovedFlag(approve);
        current.setApproverId(approve ? actor : null);
        current.setApproveTime(approve ? time : null);
        // 以预期原状态和版本同时约束变更。
        updateVersion(current, !approve);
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
        if (group == Group.PAPER) {
            // 只查询已投影的文件，未授权行不接触文件对象。
            var documents = paperFiles(projected.stream().map(ProductItemTechVO.Row::getPaperFile).toList(), false, false);
            // 保留原文件显示，下载仍由公共文件组件处理。
            projected.stream().filter(row -> row.getPaperFile() != null)
                    .forEach(row -> row.setPaperFileInfo(documents.get(row.getPaperFile())));
        }
        pages.fillRows(ITEM, itemId, group.section, projected, ProductItemTechVO.Row::getId);
        output.setRows(projected);
        return output;
    }

    /** 未绑定请求身份的内部任务不取得任何款号授权，查询普通文件仍可正常工作。 */
    private ResolvedDataScope fileReadScope() {
        if (RequestUtil.getRequestUser() == null && RequestUtil.getOpenAccount() == null) return null;
        return StpAdminUtil.hasPermission("product:item:query") ? resolver.read(DataScopeTypeEnum.PRODUCT_ITEM) : null;
    }

    /** 只收集真实文件来源字段。内建款还须能查看套装组成。 */
    private Set<String> readableFileGroups(boolean query) {
        if (!query) return Set.of();
        // 所有键均来自固定的款号字段目录。
        var groups = new HashSet<String>();
        for (String group : List.of("images", "colors", "parts", "attachments")) {
            if (fields.canView(ITEM, group)) groups.add(group);
        }
        return groups;
    }

    /** 纸样原件和各组图片分别授权，不能通过其他组的可见权限读取。 */
    private Set<String> readableTechnicalFiles(boolean query) {
        // 未授予技术资料查询时保留空白名单，仍检查该文件是否存在历史归属。
        var allowed = new HashSet<String>();
        if (query && StpAdminUtil.hasPermission("product:item:techQuery")) {
            // 按技术组的实际列复用读投影规则，不允许用图片查看权下载纸样原件。
            for (var group : Group.values()) {
                if (visible(group, "picture", null)) allowed.add(group.code + ".picture");
            }
            if (visible(Group.PAPER, "paperFile", null)) allowed.add(Group.PAPER.code + ".paperFile");
        }
        return allowed;
    }

    /** 通用文件管理页按当前阶段及字段范围过滤，不能通过总数、文件名和业务键探查其他款号。 */
    @Override
    @Transactional(readOnly = true)
    public List<FileVO> queryFilePage(Page<?> page, FileQueryDTO query) {
        // 读取范围和两组字段必须使用同一请求的有效权限。
        var scope = fileReadScope();
        var result = lines.queryFilePage(page, query, scope, readableFileGroups(scope != null), readableTechnicalFiles(scope != null));
        if (scope != null) RequestUtil.verifyCurrentSession();
        return result;
    }

    /** 批量元数据、内部下载和签名前复核，已移除的关系不得退回普通文件权限。 */
    @Override
    @Transactional(readOnly = true)
    public Set<String> blockedFileKeys(Set<String> sourceKeys) {
        if (sourceKeys.isEmpty()) return Set.of();
        // 只扫描本批文件，不按文件逐条查询来源。
        var scope = fileReadScope();
        var result = lines.blockedFileKeys(sourceKeys, scope, readableFileGroups(scope != null), readableTechnicalFiles(scope != null));
        if (scope != null) RequestUtil.verifyCurrentSession();
        return result;
    }

    /**
     * 下载、签名及重新关联时复核技术文件归属。取得资料列查看权 -> 查询有效范围内的来源 -> 历史绑定或越权时拒绝。
     * @param fileKey 文件服务提供的对象键，禁止传文件展示地址
     * @throws BusinessException 没有可见来源
     */
    public void checkFileAccess(String fileKey) {
        // 单件签名与批量文件列表采用同一技术组和列白名单。
        var allowed = readableTechnicalFiles(StpAdminUtil.hasPermission("product:item:query"));
        // 查询时保留已移除绑定，退回普通文件权限只适用于从未绑定过的文件。
        int access = lines.fileAccess(fileKey, resolver.read(DataScopeTypeEnum.PRODUCT_ITEM), allowed);
        permit(access == 0 || access == 2);
        if (access == 2) RequestUtil.verifyCurrentSession();
    }

    /**
     * 复用旧文件之前核对来源。先验款图和技术附件 -> 再验技术组文件，任一来源类别拒绝即终止保存。
     * @param file 文件服务返回的原件或图片
     */
    private void checkNewBinding(FileVO file) {
        // 空对象键无法复核来源，拒绝关联。
        check(file.getFileKey() != null && !file.getFileKey().isBlank(), "文件缺少有效存储键");
        // 技术保存已要求款号查询，仍需逐列校验原图、款色、套装及附件授权。
        int access = styles.imageAccess(file.getFileKey(), resolver.read(DataScopeTypeEnum.PRODUCT_ITEM),
                fields.canView(ITEM, "images"), fields.canView(ITEM, "colors"),
                fields.canView(ITEM, "parts"), fields.canView(ITEM, "attachments"));
        permit(access == 0 || access == 2);
        // 防止通过已知主键从不可读的技术分组重新挂接文件。
        checkFileAccess(file.getFileKey());
    }

    /**
     * 更新技术资料文件归属。对有文件列的分组停用当前关系 -> 按最终行去重 -> 恢复仍在使用的各列绑定。
     * @param itemId 已锁定的款号
     * @param group 已校验分组
     * @param rows 整组最终内容，包含未经更改的隐藏字段
     */
    private void syncFiles(Long itemId, Group group, List<ProductItemTechLineEntity> rows) {
        // 只有含图片的组有文件绑定，纸样另有独立原件。
        if (!group.keys.contains("picture")) return;
        // 保留删除关系。当前组事务回滚时绑定与业务行一起恢复。
        lines.retireFiles(itemId, group.code);
        // 同组同字段内多个行复用同图时只存一份绑定。
        var images = rows.stream().map(ProductItemTechLineEntity::getPicture).filter(Objects::nonNull)
                .map(Long::valueOf).collect(Collectors.toSet());
        if (!images.isEmpty()) lines.bindFiles(itemId, group.code, "picture", images);
        if (group == Group.PAPER) {
            // 原件权限独立于预览图。
            var documents = rows.stream().map(ProductItemTechLineEntity::getPaperFile).filter(Objects::nonNull)
                    .map(Long::valueOf).collect(Collectors.toSet());
            if (!documents.isEmpty()) lines.bindFiles(itemId, group.code, "paperFile", documents);
        }
    }

    /** 新关联只开放通用文件夹和本人上传的图片，文件管理员可复用通用图片。 */
    static boolean usableImage(FileVO file, boolean added) {
        if (!FileFolderTypeEnum.COMMON.equalsValue(file.getFolderType()) || file.getFileType() == null
                || !Set.of("jpg", "jpeg", "png", "webp").contains(file.getFileType().toLowerCase(Locale.ROOT))) return false;
        return !added || StpAdminUtil.hasPermission("support:file:upload")
                && (StpAdminUtil.hasPermission("support:file:query")
                    || file.getCreateBy() != null && file.getCreateBy().equals(RequestUtil.getRequestUserId()));
    }

    /**
     * 纸样原件只返回文件展示字段。去重 -> 校验普通目录及新增文件的归属 -> 读时略过失效值，写入或审核时拒绝失效引用。
     * @param keys 由纸样授权行取得的文件编号
     * @param bind 是否正在新增绑定
     * @param required 完整性检查开关
     * @return 文件编号对应的展示数据
     */
    private Map<String, FileVO> paperFiles(List<String> keys, boolean bind, boolean required) {
        // 同一文件在组内只校验一次，避免逐行请求。
        var ids = keys.stream().filter(Objects::nonNull).map(NumberUtils::toLong).distinct().toList();
        if (ids.isEmpty()) return Map.of();
        // 拦截溢出和非法文件编号。
        check(ids.stream().allMatch(id -> id > 0), "纸样文件编号无效");
        // 新增绑定需要上传和文件归属校验，普通读取与审批按纸样字段权。
        if (bind) permit(StpAdminUtil.hasPermission("support:file:upload"));
        // 仅返回文件预览组件需要的内容。
        var result = new HashMap<String, FileVO>();
        // 文件服务负责排除已删除对象。
        for (var file : files.getFileListByIds(ids)) {
            // 普通目录仅允许本人上传或文件管理人员选择的原件。
            if (!FileFolderTypeEnum.COMMON.equalsValue(file.getFolderType())) continue;
            if (bind && !StpAdminUtil.hasPermission("support:file:query")
                    && (file.getCreateBy() == null || !file.getCreateBy().equals(RequestUtil.getRequestUserId()))) continue;
            // 仅在建立新关系时要求旧来源可读。
            if (bind) checkNewBinding(file);
            // 去掉上传人、存储路径等无关信息。
            var preview = new FileVO();
            preview.setId(file.getId());
            preview.setFileName(file.getFileName());
            preview.setFileType(file.getFileType());
            preview.setFileUrl(file.getFileUrl());
            result.put(file.getId().toString(), preview);
        }
        // 任一失效则整组回滚。
        if (required) check(result.size() == ids.size(), "纸样文件不存在或无权引用");
        return result;
    }

    /** 图片按组批量解析，原始文件另行处理。 */
    private Map<String, FileVO> pictures(List<String> keys, boolean validate) {
        Map<String, FileVO> result = new HashMap<>();
        var ids = keys.stream().filter(Objects::nonNull).map(NumberUtils::toLong).distinct().toList();
        if (ids.isEmpty()) return result;
        check(ids.stream().allMatch(id -> id > 0), "图片文件编号无效");
        for (var file : files.getFileListByIds(ids)) {
            if (!usableImage(file, validate)) continue;
            // 图片可来自历史上传，按绑定前的归属复核。
            if (validate) checkNewBinding(file);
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
        // 自动分码只接收同事务内已核权的新用料。建档时没有需要编辑的旧款。
        saveGroup(itemId, Group.CONSUMPTION.code, request, true);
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
        return saveGroup(itemId, code, input, false);
    }

    /** 专用保存重新锁定主档并核权，自动分码的主档正文已由建档或用料服务核验。 */
    private ProductItemTechVO saveGroup(Long itemId, String code, ProductItemTechUpdateDTO input, boolean defaultRows) {
        // 只记录分组，不打印技术资料、计价信息或文件内容。
        log.info("款号技术资料 - 保存分组, group: {}", code);
        var group = Group.of(code);
        authorize(group, true);
        var scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
        var locked = styles.lockItems(List.of(itemId), scope);
        permit(locked.size() == 1 && locked.get(0).getOwnerSetId() == null);
        if (!defaultRows) ProductItemService.requireFormalEdit(locked.getFirst().getDesignFlag());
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
        // 标准包装和报关资料同样只能引用本款启用的颜色。
        if (group.keys.contains("styleColor") && !input.getRows().isEmpty()) {
            styles.readColors(itemId, false, scope).stream().filter(c -> !Boolean.TRUE.equals(c.getDisabledFlag()))
                    .forEach(c -> colors.add(c.getCode()));
        }
        if (group.keys.contains("styleSize") && !input.getRows().isEmpty()) {
            styles.readSizes(itemId, false, scope).stream().filter(s -> !Boolean.TRUE.equals(s.getDisabledFlag()))
                    .forEach(s -> sizes.add(s.getCode()));
        }

        var cells = new HashSet<Cell>();
        var additions = new ArrayList<String>();
        // 只对新增或替换的原件检查上传人，避免无关编辑重新绑定历史资料。
        var documents = new ArrayList<String>();
        // 按本次实际变更的纸样行计数，单行同时绑原件和图不属于批量。
        int paperBindings = 0;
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
            // 在已授权合并值上校验，未提交的旧款色不被强行清空。
            if (!Objects.equals(oldColor, data.getStyleColor())) check(data.getStyleColor() == null || colors.contains(data.getStyleColor()), "请选择本款启用的款色");
            // 原件与预览图分开复核，不能用预览图写权替代原件写权。
            if (data.getPaperFile() != null && (old == null || !data.getPaperFile().equals(old.getPaperFile()))) documents.add(data.getPaperFile());
            // 普通整组保存也必须检查批量权限，不能通过逐行字段绕过。
            if (group == Group.PAPER && (data.getPaperFile() != null && (old == null || !data.getPaperFile().equals(old.getPaperFile()))
                    || data.getPicture() != null && !data.getPicture().equals(oldPicture))) paperBindings++;
            if (group == Group.CONSUMPTION) {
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
            // 历史主包装没有组成关联，原删除与调序权限不变。
            permit(group.keys.stream().allMatch(key -> ("packPartId".equals(key) && affected.getPackPartId() == null)
                    || writable(group, key, archive, false)));
        }
        if (group == Group.BOX) checkBoxes(result);
        // 按整组最终值校验，原有行与新增行不能重复占用一个部位。
        if (group == Group.CUSTOMER && !result.isEmpty()) checkCustomerSource(itemId, result);
        // 组内去重、关联有效性和原件检查均在落库前完成。
        // 整组替换会删除省略的行。旧行及新目标必须共同复核，避免借全量覆盖绕过子款授权。
        if (group == Group.STANDARD) checkPackParts(itemId, previous, result, scope);
        checkTechnicalKeys(group, result);
        if (group == Group.PATTERN && result.stream().anyMatch(r -> r.getPaperId() != null)) {
            // 原行省略关联时按数据库保留，修改关联则在 merge 中核对双方字段权限。
            var paper = version(itemId, Group.PAPER);
            check(paper != null && Boolean.TRUE.equals(paper.getApprovedFlag()), "请选择本款已审核的纸样");
            // 按本款和分组取所有有效纸样，拒绝跨款、伪造或失效主键。
            var ids = lines.rows(itemId, Group.PAPER.code).stream().map(ProductItemTechLineEntity::getId).collect(Collectors.toSet());
            check(result.stream().allMatch(r -> r.getPaperId() == null || ids.contains(r.getPaperId())), "请选择本款已审核的纸样");
        }
        // 验证批量上传文件及图片，失败时整单回滚。
        if (paperBindings > 1) permit(StpAdminUtil.hasPermission("product:item:paperBatch"));
        paperFiles(documents, true, true);
        pictures(additions, true);
        persist(itemId, group, changedRows, original.keySet());
        // 同事务维护归属，清空整组时保留已移除记录。
        if (!changedRows.isEmpty() || !original.isEmpty()) syncFiles(itemId, group, result);
        boolean extensionsChanged = pages.saveRows(ITEM, itemId, group.section, input.getRows(),
                input.getRows().stream().map(ProductItemTechUpdateDTO.Row::getId).toList(),
                result.stream().map(ProductItemTechLineEntity::getId).toList(), false);
        check(extensionsChanged || !changedRows.isEmpty() || !original.isEmpty(), "技术资料没有变化，无需保存");
        return project(itemId, group, result, sources, version, Set.of());
    }

    /**
     * 合并原行与目标引用 -> 按本套装读取组成 -> 按子款范围复核归属和新关联启用状态。
     * 无拆分时不追加要求。无权查看任一来源时拒绝整组，避免部分回显导致误删。
     * @param itemId 经授权的套装主款
     * @param previous 已保存的标准包装行
     * @param result 拟保存的整组，读取时为空
     * @param scope 读或写的主档记录范围，写入不含额外关联查看范围
     */
    private void checkPackParts(Long itemId, List<ProductItemTechLineEntity> previous, List<ProductItemTechLineEntity> result,
            ResolvedDataScope scope) {
        // 已保存的子包装可以保留或清除，新建的子行必须指向启用中的子款。
        var referenced = previous.stream().map(ProductItemTechLineEntity::getPackPartId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        // 行主键为空表示新增，旧行禁止更改组成键。
        var additions = result.stream().filter(row -> row.getId() == null).map(ProductItemTechLineEntity::getPackPartId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        // 没有子行时沿用原标准包装权限。
        referenced.addAll(additions);
        if (referenced.isEmpty()) return;
        // 复核当前授权，不能只凭已知关联主键查看子款价格及数量。
        permit(visible(Group.STANDARD, "packPartId", null));
        // 套装主档已在写入时加锁。只接受当前有效组成，不能把其他套装的行键挂入本款。
        var parts = styles.readParts(itemId, false, scope).stream()
                .filter(part -> referenced.contains(part.getId())).toList();
        // 失效、越界和不存在用同一无权限错误处理。
        permit(parts.size() == referenced.size());
        // 与款号明细使用同一子款可见范围，内建子款还须核对所属套装。
        var query = Wrappers.lambdaQuery(ProductItemEntity.class)
                .select(ProductItemEntity::getId, ProductItemEntity::getDisabledFlag)
                .in(ProductItemEntity::getId, parts.stream().map(part -> part.getChildItemId()).toList())
                .eq(ProductItemEntity::getSetFlag, false)
                .and(q -> q.isNull(ProductItemEntity::getOwnerSetId).or().eq(ProductItemEntity::getOwnerSetId, itemId));
        // 仅查主键和启停状态，避免读取档案其他敏感资料。
        var children = styles.selectList(scopes.query(query, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId))
                .stream().collect(Collectors.toMap(ProductItemEntity::getId, child -> child));
        for (var part : parts) {
            // 来源不可见时整组拒绝；历史停用的子款不阻碍移除。
            var child = children.get(part.getChildItemId());
            permit(child != null);
            // 只有新关联才需要来源仍处于启用状态。
            check(!additions.contains(part.getId()) || Boolean.FALSE.equals(child.getDisabledFlag()), "新建子包装请选择启用的子款");
        }
    }

    /**
     * 移除套装组成前按已锁主档限定范围 -> 检查有效标准包装引用 -> 存在关联则拒绝。
     * @param itemId 当前已授权且锁定的套装
     * @param removed 待移除的非空组成行集合
     */
    public void verifyPackParts(Long itemId, Set<Long> removed) {
        // 复用款号和分组索引，仅判断存在性，不暴露其他明细。
        check(!lines.exists(Wrappers.lambdaQuery(ProductItemTechLineEntity.class)
                .eq(ProductItemTechLineEntity::getItemId, itemId)
                .eq(ProductItemTechLineEntity::getGroupCode, Group.STANDARD.code)
                .in(ProductItemTechLineEntity::getPackPartId, removed)), "请先移除标准包装中关联的子款");
    }

    /**
     * 已锁定授权款号 -> 重读尺寸表 -> 校验每个客户尺寸格的来源和唯一性。
     * @param itemId 当前款号
     * @param rows 合并或待审的客户尺寸行
     */
    private void checkCustomerSource(Long itemId, List<ProductItemTechLineEntity> rows) {
        // 与主档共用同一款号锁，尺寸表存储于主档技术资料 JSON。
        var tech = measurements.selectOne(Wrappers.lambdaQuery(ProductItemTechEntity.class)
                .select(ProductItemTechEntity::getMeasurements)
                .eq(ProductItemTechEntity::getId, itemId));
        // 来源缺失时不允许用推码、量体或其他款号补齐。
        check(tech != null && tech.getMeasurements() != null, "请先保存本款尺寸表");
        // 同一部位可用于多个款码，客户尺寸按部位归并。
        checkCustomerRows(rows, positions(tech.getMeasurements()));
    }

    /**
     * 主档更新时检查客户尺寸反向引用。获取当前客户尺寸引用 -> 检查拟保留的部位 -> 拒绝悬挂引用。
     * @param itemId 已经通过记录范围检查并锁定的款号
     * @param next 更新后的本款尺寸表，移除最后一个被引用的部位时失败
     */
    public void checkCustomerPositions(Long itemId, List<ProductTechDTO.Measurement> next) {
        // 反查只需要部位名称，不返回任何客户人员或尺寸资料。
        var used = lines.selectList(Wrappers.lambdaQuery(ProductItemTechLineEntity.class)
                .select(ProductItemTechLineEntity::getName)
                .eq(ProductItemTechLineEntity::getItemId, itemId)
                .eq(ProductItemTechLineEntity::getGroupCode, Group.CUSTOMER.code));
        // 仅检查现存行，已移除的客户尺寸不再阻挡主档操作。
        var kept = positions(next);
        // 业务错误不带出无权查看的原文。
        check(used.stream().allMatch(row -> kept.contains(row.getName())), "存在被客户尺寸引用的部位，请先调整客户尺寸");
    }

    /** 取尺寸表部位 -> 消除首尾空格及跨款码重名 -> 返回客户尺寸选项集。 */
    private static Set<String> positions(List<ProductTechDTO.Measurement> rows) {
        // 聚合规则与页面部位选择器一致。
        return rows.stream().map(row -> row.getPosition().strip()).collect(Collectors.toSet());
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

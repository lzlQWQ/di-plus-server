package com.diluxue.diplus.boot.module.business.product.item.audit;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechVersionDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechVersionEntity;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemTechService;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import static com.diluxue.diplus.boot.module.business.product.item.constant.ProductItemDictionaries.DICTIONARIES;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.aop.ProductItemAuditAccess;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Component;

/** 款号变更快照及日志读取边界。字段权限以各次请求的有效授权为准。 */
@Component
@RequiredArgsConstructor
public class ProductItemSnapshotProvider implements DataChangeLogSnapshotProvider, ProductItemAuditAccess {
    private static final String ITEM = "productItem";
    private static final Set<String> RELATIONS = Set.of("colors", "sizes", "images", "brands", "factories", "customers", "parts", "materials", "measurements", "operations", "attachments", "crafts", "skus", "mappings");
    @jakarta.annotation.Resource
    private ProductItemTechDao techDao;
    @jakarta.annotation.Resource
    private ProductItemTechVersionDao techVersions;
    private final ProductItemDao dao;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess access;
    @jakarta.annotation.Resource
    private PartnerArchiveService partnerArchives;
    private final ObjectMapper mapper;

    /** 执行流程：仅匹配款号主档业务编码。 */
    @Override
    public boolean supports(int type) {
        return type == DataChangeLogBusinessTypeEnum.PRODUCT_ITEM_VALUE;
    }

    /** 执行流程：校验查询权 -> 解析当前用户角色与个人的款号范围。 */
    @Override
    public ResolvedDataScope readScope() {
        return StpAdminUtil.hasPermission("product:item:query")
                ? resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM) : null;
    }

    /** 执行流程：按行范围查询 -> 限定登记的业务属性 -> 明细只比较关联版本，不记录明细资料。 */
    @Override
    public Object snapshot(Long id) {
        var query = Wrappers.lambdaQuery(ProductItemEntity.class).eq(ProductItemEntity::getId, id);
        ProductItemEntity row = dao.selectOne(scopes.query(query, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId));
        if (row == null || row.getOwnerSetId() != null) {
            return null;
        }
        Map<String, String> result = new LinkedHashMap<>();
        BeanWrapperImpl bean = new BeanWrapperImpl(row);
        ResolvedDataScope scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
        for (FieldAccess.Definition field : access.catalog()) {
            String key = field.fieldCode();
            boolean review = Set.of("approvedFlag", "designFlag", "formalTime", "quoteSubmittedFlag", "orderAllowedFlag",
                    "orderAllowedTime", "partsApprovedFlag", "imagesApprovedFlag", "attachmentsApprovedFlag",
                    "measurementsApprovedFlag", "craftsApprovedFlag").contains(key);
            if (!ITEM.equals(field.resourceCode()) || (!field.editable() && !review) || !access.canView(ITEM, key)) {
                continue;
            }
            // 转正时间也属于阶段历史，不能绕过阶段查看权限。
            if ("formalTime".equals(key) && !access.canView(ITEM, "designFlag")) continue;
            // 无下单许可查看权时，不通过时间是否存在暴露当前状态。
            if ("orderAllowedTime".equals(key) && !access.canView(ITEM, "orderAllowedFlag")) {
                continue;
            }
            // 审计只比对送审与撤回，不记录客户身份。
            if ("quoteSubmittedFlag".equals(key)) {
                result.put(key, Boolean.toString(row.getQuoteCustomerId() != null));
                continue;
            }
            if (bean.isReadableProperty(key)) {
                Object value = bean.getPropertyValue(key);
                if (value != null) {
                    result.put(key, value.toString());
                }
                continue;
            }
            if (Set.of("measurements", "operations", "attachments", "crafts").contains(key)) {
                var tech = techDao.selectById(id);
                if (tech != null && new BeanWrapperImpl(tech).getPropertyValue(key) instanceof List<?> list && !list.isEmpty()) {
                    // 单独行审不改附件正文。只比较关系版本，日志详情仍只显示组内数量。
                    String versions = "attachments".equals(key) ? dao.readAttachments(id, scope).stream()
                            .map(link -> link.getVersion().toString()).collect(Collectors.joining(",", "#", "")) : "";
                    result.put(key, list.size() + " 条#" + list.hashCode() + versions);
                }
                continue;
            }
            if ("parts".equals(key)) {
                if (Boolean.TRUE.equals(row.getSetFlag())) {
                    var versions = dao.partRevisions(id, scope);
                    if (!versions.isEmpty()) result.put(key, versions.size() + " 条#" + String.join(",", versions));
                }
                continue;
            }
            List<?> details = switch (key) {
                case "materials" -> dao.materialRevisions(id, scope);
                // 规格明细仅保留版本摘要，避免条码或价格借用主档日志越权回显。
                case "skus" -> dao.skuRevisions(id, scope);
                case "mappings" -> Boolean.TRUE.equals(row.getSetFlag()) && canViewChange(key)
                        ? dao.mappingRevisions(id,scope) : List.of();
                case "colors" -> dao.readColors(id, false, scope);
                case "sizes" -> dao.readSizes(id, false, scope);
                case "images" -> dao.readImages(id, false, scope);
                case "factories" -> dao.factoryHistory(id, scope).stream().filter(link -> !link.getDeleted()).toList();
                case "customers" -> hasCustomerQueryPermission() ? dao.readCustomers(id, false, scope) : List.of();
                case "brands" -> dao.readBrands(id, false, scope);
                default -> List.of();
            };
            if (!details.isEmpty()) {
                String revisions = details.stream().map(BeanWrapperImpl::new)
                        .map(entry -> entry.getPropertyValue("id") + ":" + entry.getPropertyValue("version"))
                        .sorted().collect(Collectors.joining(","));
                result.put(key, details.size() + " 条#" + revisions);
            }
        }
        // 同时保存修改时的名称和键，避免管理员改名后历史记录随之改变。
        Set<String> codes = DICTIONARIES.entrySet().stream().filter(entry -> result.containsKey(entry.getKey()))
                .map(Map.Entry::getValue).collect(Collectors.toSet());
        if (!codes.isEmpty()) {
            for (var option : dao.optionRows(codes)) {
                DICTIONARIES.forEach((field, code) -> {
                    if (code.equals(option.getDictCode())) {
                        String key = "theme".equals(field) ? option.getDataValue() : option.getId().toString();
                        String label = option.getDataLabel();
                        result.replace(field, key, key.equals(label) ? label : label + "（" + key + "）");
                    }
                });
            }
        }
        // 技术资料仅比较分组版本和审核锁。行内容、人员、价格、动态值、图片和来源均不进入日志。
        if (StpAdminUtil.hasPermission("product:item:techQuery")) {
            for (var version : techVersions.selectList(Wrappers.lambdaQuery(ProductItemTechVersionEntity.class)
                    .eq(ProductItemTechVersionEntity::getItemId, id))) {
                String group = version.getGroupCode();
                if (!ProductItemTechService.canViewGroup(access, group) || !ProductItemTechService.canViewState(access, group)) continue;
                String key = "tech" + org.springframework.util.StringUtils.capitalize(group);
                String state = ProductItemTechService.reviewable(group)
                        ? Boolean.TRUE.equals(version.getApprovedFlag()) ? "已审核" : "未审核" : "已保存";
                result.put(key, state + "#" + version.getVersion());
            }
        }
        return result;
    }

    /** 执行流程：隐藏原始快照 -> 按读者当前查看权过滤 -> 补齐中文名称并移除明细版本信息。 */
    @Override
    public void filter(DataChangeLogVO row) {
        row.setTargetDataName(null);
        if (row.getAfterData() != null && access.canView(ITEM, "code")) {
            try {
                row.setTargetDataName(mapper.readTree(row.getAfterData()).path("code").asText(null));
            } catch (java.io.IOException ignored) {
                // 旧快照截断时仍可按 ID 定位，禁止将解析错误或原始 JSON 返回给查询者。
                row.setTargetDataName(null);
            }
        }
        row.setBeforeData(null);
        row.setAfterData(null);
        row.setExtensionData(null);
        if (!StpAdminUtil.hasPermission("support:dataChangeLog:detail")) {
            row.setChangeDetail(null);
            return;
        }
        var detail = row.getChangeDetail();
        if (detail != null && detail.getFields() != null) {
            var visible = detail.getFields().stream()
                    .filter(change -> !"factories".equals(change.getField()) || partnerArchives.canReference(PartnerArchiveEnum.FACTORY))
                    .filter(change -> !"customers".equals(change.getField()) || hasCustomerQueryPermission())
                    .filter(change -> canViewChange(change.getField()))
                    .toList();
            for (var change : visible) {
                String key = change.getField();
                if (DetailColumn.technicalGroup(ITEM, key) != null) {
                    change.setLabel(DetailColumn.sections(ITEM).get(key));
                    change.setBefore(techState(change.getBefore()));
                    change.setAfter(techState(change.getAfter()) + "（已更新）");
                    continue;
                }
                change.setLabel(access.definition(ITEM, key).fieldName().replace("字典项 ID", ""));
                // 历史时点的子款可见范围可能与当前不同，不向日志读者暴露对照数量和行标识。
                if ("mappings".equals(key) || "parts".equals(key)) {
                    change.setBefore(null);
                    change.setAfter("已更新");
                    continue;
                }
                if (RELATIONS.contains(key)) {
                    change.setBefore(count(change.getBefore()));
                    change.setAfter(count(change.getAfter()) + "（已更新）");
                }
            }
            detail.setFields(visible);
        }
    }

    /** 按当前读者的分组、来源和字段权限重新裁剪，拒绝曾有授权但现已撤销的技术明细摘要。 */
    private boolean canViewChange(String key) {
        if ("mappings".equals(key) && (!access.canView(ITEM,"parts") || !access.canView(ITEM,"skus"))) return false;
        // 读历史变更时按当前权限再核对一次，防止撤权后仍能借时间推断许可。
        if ("formalTime".equals(key) && !access.canView(ITEM, "designFlag")) return false;
        if ("orderAllowedTime".equals(key) && !access.canView(ITEM, "orderAllowedFlag")) return false;
        var group = DetailColumn.technicalGroup(ITEM, key);
        if (group == null) return access.definition(ITEM, key) != null && access.canView(ITEM, key);
        return StpAdminUtil.hasPermission("product:item:techQuery") && ProductItemTechService.canViewGroup(access, group)
                && ProductItemTechService.canViewState(access, group);
    }

    /** 仅接受服务端定义的状态，绝不原样回传历史版本或异常内容。 */
    private static String techState(String value) {
        if (value == null) return "未保存";
        if (value.startsWith("已审核#")) return "已审核";
        if (value.startsWith("未审核#")) return "未审核";
        return "已保存";
    }

    /** 执行流程：从关联摘要中取出行数，未识别的格式不回显。 */
    private static String count(String value) {
        if (value == null) {
            return "0 条";
        }
        int end = value.indexOf('#');
        return end > 0 ? value.substring(0, end) : "明细";
    }

    /**
     * 判断当前登录用户是否具备客户档案查询权限（超级管理员放行）。
     *
     * <p>执行流程：步骤一 -> 读取当前请求用户判断是否为超管 ->
     * 步骤二 -> 非超管时检查合并权限列表是否包含客户查询权限码。</p>
     *
     * @return 是否具备客户档案查询权限
     */
    private static boolean hasCustomerQueryPermission() {
        // 超级管理员免检菜单操作权
        RequestUser actor = RequestUtil.getRequestUser();
        if (actor != null && Boolean.TRUE.equals(actor.getAdministratorFlag())) {
            return true;
        }
        // 普通用户检查合并权限列表中的客户查询权限码
        UserPermission permission = RequestUtil.getUserPermission();
        return permission != null
                && permission.getPermissionList() != null
                && permission.getPermissionList().contains(CustomerStatusEnum.PERM_QUERY);
    }
}

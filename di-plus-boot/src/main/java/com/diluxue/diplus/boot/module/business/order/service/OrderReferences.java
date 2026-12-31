package com.diluxue.diplus.boot.module.business.order.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;

import java.util.function.Function;
import java.util.stream.Collectors;
import com.diluxue.diplus.boot.module.business.basic.company.domain.entity.BasicCompanyEntity;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.entity.BasicCurrencyEntity;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.entity.BasicDeliveryAddressEntity;
import com.diluxue.diplus.boot.module.business.basic.transport.domain.entity.BasicTransportEntity;
import com.diluxue.diplus.boot.module.business.basic.deliverycompany.domain.entity.BasicDeliveryCompanyEntity;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.entity.BasicBankAccountEntity;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.entity.BasicCovenantEntity;
import com.diluxue.diplus.boot.module.business.product.brand.domain.entity.ProductBrandEntity;
import com.diluxue.diplus.boot.module.business.product.standard.domain.entity.ProductStandardEntity;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.entity.PartnerSupplierAddressEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.entity.PartnerFactoryEntity;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity.PartnerSupplierEntity;
import com.diluxue.diplus.boot.module.business.partner.supplier.service.PartnerSupplierService;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderVO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.OrderLineVO;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.basic.company.service.BasicCompanyService;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.service.BasicDeliveryAddressService;
import com.diluxue.diplus.boot.module.business.basic.deliverycompany.service.BasicDeliveryCompanyService;
import com.diluxue.diplus.boot.module.business.basic.transport.service.BasicTransportService;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.service.PartnerSupplierAddressService;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.service.BasicBankAccountService;
import com.diluxue.diplus.boot.module.business.basic.contract.service.BasicContractTitleService;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicContractTitleEntity;
import com.diluxue.diplus.boot.module.business.basic.covenant.service.BasicCovenantService;
import com.diluxue.diplus.boot.module.business.partner.factory.service.PartnerFactoryService;
import com.diluxue.diplus.boot.module.business.product.brand.service.ProductBrandService;
import com.diluxue.diplus.boot.module.business.product.standard.service.ProductStandardService;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.dao.PartnerSupplierAddressDao;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSkuVO;
import com.diluxue.diplus.boot.module.business.sales.service.SalesService;
import com.diluxue.diplus.boot.module.business.stock.service.StockSkuCatalog;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.*;

/** 引用按来源权限重新读取。历史快照不随来源更名而被覆盖。 */
@Service
@RequiredArgsConstructor
public class OrderReferences {
    private final FieldAccess fields;
    private final TradeOrderDao orders;
    private final UserService users;
    private final CustomerArchiveService customer;
    private final BasicCompanyService basicCompany;
    private final BasicCurrencyService basicCurrency;
    private final BasicDeliveryAddressService basicDeliveryAddress;
    private final BasicDeliveryCompanyService basicDeliveryCompany;
    private final BasicTransportService basicTransport;
    private final PartnerSupplierAddressService partnerSupplierAddress;
    private final BasicBankAccountService basicBankAccount;
    @jakarta.annotation.Resource
    private BasicContractTitleService contractTitles;
    private final BasicCovenantService basicCovenant;
    private final PartnerFactoryService partnerFactory;
    private final PartnerSupplierService partnerSupplier;
    private final ProductBrandService productBrand;
    private final ProductStandardService productStandard;
    private final PartnerArchiveService partners;
    private final PartnerSupplierAddressDao supplierDao;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final ProductItemService productItem;
    @Resource
    private StockSkuCatalog skuCatalog;
    @Resource
    private SalesService salesService;
    private final MaterialItemService materialItem;

    public static void check(boolean valid, String message) {
        if (!valid) throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }

    private boolean visible(String resource, String key) {
        return fields.canView(resource, key);
    }

    private void require(String permission, String resource, String key) {
        if (!canRead(permission, resource, key)) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少来源查询或字段权限");
        }
    }

    /** 与档案模块保持相同的管理员与普通角色边界。 */
    private boolean canRead(String permission, String resource, String key) {
        if (!visible(resource, key)) return false;
        var user = RequestUtil.getRequestUser();
        if (user != null && Boolean.TRUE.equals(user.getAdministratorFlag())) return true;
        var grants = RequestUtil.getUserPermission();
        return grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(permission + ":query");
    }

    /** 采购选单必须同时拥有生产订单查询、单号及被带入的来源列查看权。 */
    public Set<String> productionSourceKeys() {
        return productionSourceKeys(false);
    }

    public Set<String> productionSourceKeys(boolean plan) {
        if ((!plan && !visible("fabricPurchaseLine", "productionNo"))
                || !canRead("order:productionorder", "productionOrder", "orderNo")) return Set.of();
        Set<String> keys = new HashSet<>();
        keys.add("productionNo");
        boolean styles = canRead("product:item", "productItem", "code") && visible("productItem", "name");
        if (styles && visible("productItem", "colors")) keys.add("styleColors");
        if (styles && visible("productItem", "sizes")) keys.add("styleSizes");
        if (styles && visible("productItem", "materials")) keys.add("styleBom");
        if (visible("productionOrder", "productionBom")) {
            keys.add("productionBom");
            for (String name : List.of("materialId", "itemId", "po", "quantity", "styleColor", "styleSize",
                    "lossRate", "unitName", "usageName", "mateSource", "spareFlag", "colorNumber", "specName", "remark"))
                if (visible("productionOrderBom", name)) keys.add("bom." + name);
        }
        if (visible("productionOrder", "season")) keys.add("lineSeason");
        if (visible("productionOrder", "wave")) keys.add("lineWave");
        if (visible("productionOrder", "lines")) {
            if (visible("productionOrderLine", "po")) keys.add("po");
            if (visible("productionOrderLine", "color")) keys.add("orderColor");
            if (visible("productionOrderLine", "colorCode")) keys.add("orderColorCode");
            if (visible("productionOrderLine", "sizeName")) keys.add("orderSize");
            if (visible("productionOrderLine", "quantity")) keys.add("orderQty");
            if (styles && visible("productionOrderLine", "itemId")) {
                keys.add("sourceStyle");
                if (visible("productionOrderLine", "itemCode")) keys.add("styleCode");
            }
        }
        return keys;
    }

    /** 采购读取来源生产款号时不能误用采购所属的物料范围。 */
    public Map<Long, String> sourceStyles(Set<Long> ids, boolean write) {
        Map<Long, String> result = new HashMap<>();
        if (ids.isEmpty() || !canRead("product:item", "productItem", "name") || !visible("productItem", "code"))
            return result;
        var keys = new ArrayList<>(ids);
        for (int start = 0; start < keys.size(); start += 1000) {
            var query = productItem.lambdaQuery().select(ProductItemEntity::getId, ProductItemEntity::getCode)
                    .in(ProductItemEntity::getId, keys.subList(start, Math.min(start + 1000, keys.size())))
                    .isNull(ProductItemEntity::getOwnerSetId)
                    .eq(write, ProductItemEntity::getDisabledFlag, false);
            scopes.query(query, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId).list()
                    .forEach(v -> result.put(v.getId(), v.getCode()));
        }
        return result;
    }

    /** 下发前按当前账号重新核对加工厂与客户的资料范围，禁用及不可见来源不允许下发。 */
    public void checkReleaseTarget(TradeOrderEntity row) {
        check(current() == PRODUCTION_ORDER && row.getFactoryId() != null, "请先选择生产订单加工厂");
        check(StringUtils.isNotBlank(label("factoryId", row.getFactoryId(), row.getPartyId())), "加工厂不可用");
        if (row.getPartyId() != null) requireParty(row.getPartyId());
    }

    /**
     * 写入新关联时取授权名称。
     * 执行流程：无主键直接返回空 -> 按来源校验查询及字段 -> 复核可用状态 -> 返回单据留存文字。
     * @param key 关联字段
     * @param id 来源记录标识
     * @param party 供应商地址须归属的往来单位
     * @return 来源名称，清除关联时为空
     * @throws BusinessException 来源不可用或权限不足
     */
    private String label(String key, Long id, Long party) {
        if (id == null) return null;
        var kind = current();
        if ("partyId".equals(key) && kind != PRODUCTION_ORDER) key = "supplier";
        String result = switch (key) {
            case "ownerId", "salesmanId", "merchandiserId" -> {
                require("system:user","systemUser","realName");
                check(users.queryOptions().stream().anyMatch(u -> id.equals(u.getValue())), "所选人员不可用");
                String name = users.visibleNames(Set.of(id)).get(id);
                check(StringUtils.isNotBlank(name), "所选人员不可用");
                yield name;
            }
            case "partyId" -> {
                require("customer:archive", "customer", "name");
                var v = customer.queryDetail(id);
                check(Objects.equals(v.getStatus(), 1), "关联档案已停用");
                yield v.getName();
            }
            case "companyId" -> {
                require("basic:company", "basicCompany", "name");
                var v = basicCompany.queryDetail(id);
                check(!Boolean.TRUE.equals(v.getDisabledFlag()), "关联档案已停用");
                yield v.getName();
            }
            case "currencyId" -> {
                require("basic:currency", "basicCurrency", "name");
                // 新选及复制必须与当期下拉一致，复用档案服务按上海业务日加共享锁核对有效期。
                basicCurrency.verifyReference(id);
                var v = basicCurrency.queryDetail(id);
                yield v.getName();
            }
            case "deliveryAddressId" -> {
                require("basic:deliveryaddress", "basicDeliveryAddress", "address");
                var v = basicDeliveryAddress.queryDetail(id);
                check(!Boolean.TRUE.equals(v.getDisabledFlag()), "关联档案已停用");
                yield v.getAddress();
            }
            case "deliveryCompanyId" -> {
                require("basic:deliverycompany", "basicDeliveryCompany", "name");
                var v = basicDeliveryCompany.queryDetail(id);
                check(!Boolean.TRUE.equals(v.getDisabledFlag()), "关联档案已停用");
                yield v.getName();
            }
            case "transportId" -> {
                require("basic:transport", "basicTransport", "name");
                var v = basicTransport.queryDetail(id);
                check(!Boolean.TRUE.equals(v.getDisabledFlag()), "关联档案已停用");
                yield v.getName();
            }
            case "supplierAddressId" -> {
                require("partner:supplieraddress", "partnerSupplierAddress", "linkAddress");
                var v = partnerSupplierAddress.queryDetail(id);
                check(visible("partnerSupplierAddress", "supplierId") && Objects.equals(v.getSupplierId(), party), "地址必须属于当前供应商");
                check(!Boolean.TRUE.equals(v.getDisabledFlag()), "关联档案已停用");
                yield v.getLinkAddress();
            }
            case "bankAccountId" -> {
                require("basic:bankaccount", "basicBankAccount", "name");
                // 在订单事务内锁定启用的账户，只取需要留存的名称，防止并发停用。
                var v = basicBankAccount.getOne(Wrappers.lambdaQuery(BasicBankAccountEntity.class)
                        .select(BasicBankAccountEntity::getName).eq(BasicBankAccountEntity::getId, id)
                        .eq(BasicBankAccountEntity::getDisabledFlag, false).last("FOR SHARE"));
                // 对删除与停用统一拒绝，避免推断已移除资料。
                check(v != null, "银行账号已停用或移除，请重新选择");
                yield v.getName();
            }
            case "covenantId" -> {
                require("basic:covenant", "basicCovenant", "name");
                // 不以采购权限推断条款的适用单据。
                require("basic:covenant", "basicCovenant", "covenantType");
                // 只锁当前采购类型可用的条款，正文及付款方式仍以订单明确填写的内容为准。
                var v = basicCovenant.getOne(Wrappers.lambdaQuery(BasicCovenantEntity.class)
                        .select(BasicCovenantEntity::getName).eq(BasicCovenantEntity::getId, id)
                        .eq(BasicCovenantEntity::getCovenantType, kind.title)
                        .eq(BasicCovenantEntity::getDisabledFlag, false).last("FOR SHARE"));
                // 避免跨单据挪用模板或引用并发停用的来源。
                check(v != null, "条款已停用、移除或不适用于当前单据");
                yield v.getName();
            }
            case "factoryId" -> {
                require("partner:factory", "partnerFactory", "name");
                require("partner:factory", "partnerFactory", "code");
                yield partners.referenceName(PartnerArchiveEnum.FACTORY, id);
            }
            case "brandId" -> {
                require("product:brand", "productBrand", "name");
                var v = productBrand.queryDetail(id);
                check(!Boolean.TRUE.equals(v.getDisabledFlag()), "关联档案已停用");
                yield v.getName();
            }
            case "standardId" -> {
                require("product:standard", "productStandard", "standard");
                var v = productStandard.queryDetail(id);
                check(!Boolean.TRUE.equals(v.getDisabledFlag()), "关联档案已停用");
                yield v.getStandard();
            }
            case "supplier" -> {
                require("partner:supplier", "partnerSupplier", "name");
                yield partners.referenceName(PartnerArchiveEnum.SUPPLIER, id);
            }
            default -> throw new IllegalArgumentException(key);
        };
        // 客户、供应商与工厂走各自的可见性和启停契约。
        switch (key) {
            case "partyId", "supplier", "factoryId" -> { }
            default -> check(Objects.equals(orders.lockArchive(key, id), id), "来源档案已移除，请重新选择");
        }
        return result;
    }

    /** 读取历史快照也要复核来源字段及范围，记录缺失视为不可见。 */
    private boolean allowed(Map<String, Boolean> access, String key, Long id, Long party) {
        if (id == null || !visible("fabricPurchase", key)) return false;
        String suffix = "supplierAddressId".equals(key) ? ":" + party : "";
        return Boolean.TRUE.equals(access.get(key + ":" + id + suffix));
    }

    /** 仅取当前单据可见且非空的关联标识。 */
    private Set<Long> identifiers(List<TradeOrderVO> rows, String key, Function<TradeOrderVO,Long> read) {
        if (!visible("fabricPurchase", key)) return Set.of();
        return rows.stream().map(read).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    /** 按本次单头范围预取往来单位与人员可见性，避免列表逐条查询用户及供应商详情。 */
    public Map<String,Boolean> accessFor(List<TradeOrderVO> rows) {
        Map<String,Boolean> access = new HashMap<>();
        var partyIds = new HashSet<Long>();
        var owners = new HashSet<Long>();
        for (var row : rows) {
            if (row.getPartyId() != null) partyIds.add(row.getPartyId());
        }
        owners.addAll(identifiers(rows, "ownerId", TradeOrderVO::getOwnerId));
        if (current() == PRODUCTION_ORDER) {
            owners.addAll(identifiers(rows, "salesmanId", TradeOrderVO::getSalesmanId));
            owners.addAll(identifiers(rows, "merchandiserId", TradeOrderVO::getMerchandiserId));
        }
        if (!owners.isEmpty() && canRead("system:user", "systemUser", "realName")) {
            users.visibleNames(owners).keySet().forEach(id -> {
                access.put("ownerId:" + id, true);
                access.put("salesmanId:" + id, true);
                access.put("merchandiserId:" + id, true);
            });
        }
        if (!partyIds.isEmpty() && visible("fabricPurchase","partyId")) {
            if (current() == PRODUCTION_ORDER) {
                if (canRead("customer:archive","customer","name")) {
                    customer.lambdaQuery().select(CustomerArchiveEntity::getId).in(CustomerArchiveEntity::getId, partyIds)
                            .list().forEach(v -> access.put("partyId:" + v.getId(), true));
                }
            } else if (canRead("partner:supplier","partnerSupplier","name")) {
                supplierDao.suppliers(false, false, partyIds).forEach(v -> access.put("partyId:" + v.getValue(), true));
            }
        }
        var companyIds = identifiers(rows, "companyId", TradeOrderVO::getCompanyId);
        if (!companyIds.isEmpty() && canRead("basic:company", "basicCompany", "name")) {
            basicCompany.lambdaQuery().select(BasicCompanyEntity::getId)
                    .in(BasicCompanyEntity::getId, companyIds).list()
                    .forEach(v -> access.put("companyId:" + v.getId(), true));
        }
        var currencyIds = identifiers(rows, "currencyId", TradeOrderVO::getCurrencyId);
        if (!currencyIds.isEmpty() && canRead("basic:currency", "basicCurrency", "name")) {
            basicCurrency.lambdaQuery().select(BasicCurrencyEntity::getId)
                    .in(BasicCurrencyEntity::getId, currencyIds).list()
                    .forEach(v -> access.put("currencyId:" + v.getId(), true));
        }
        var deliveryAddressIds = identifiers(rows, "deliveryAddressId", TradeOrderVO::getDeliveryAddressId);
        if (!deliveryAddressIds.isEmpty() && canRead("basic:deliveryaddress", "basicDeliveryAddress", "address")) {
            basicDeliveryAddress.lambdaQuery().select(BasicDeliveryAddressEntity::getId)
                    .in(BasicDeliveryAddressEntity::getId, deliveryAddressIds).list()
                    .forEach(v -> access.put("deliveryAddressId:" + v.getId(), true));
        }
        var transportIds = identifiers(rows, "transportId", TradeOrderVO::getTransportId);
        if (!transportIds.isEmpty() && canRead("basic:transport", "basicTransport", "name")) {
            basicTransport.lambdaQuery().select(BasicTransportEntity::getId)
                    .in(BasicTransportEntity::getId, transportIds).list()
                    .forEach(v -> access.put("transportId:" + v.getId(), true));
        }
        var deliveryCompanyIds = identifiers(rows, "deliveryCompanyId", TradeOrderVO::getDeliveryCompanyId);
        if (!deliveryCompanyIds.isEmpty() && canRead("basic:deliverycompany", "basicDeliveryCompany", "name")) {
            basicDeliveryCompany.lambdaQuery().select(BasicDeliveryCompanyEntity::getId)
                    .in(BasicDeliveryCompanyEntity::getId, deliveryCompanyIds).list()
                    .forEach(v -> access.put("deliveryCompanyId:" + v.getId(), true));
        }
        // 采购抬头快照受本单及来源名称双重控制，批量复查来源存在性。
        if (rows.stream().anyMatch(v -> v.getContractTitleId() != null)) {
            var titleIds = identifiers(rows, "contractTitleId", TradeOrderVO::getContractTitleId);
            if (!titleIds.isEmpty() && canRead("basic:contractTitle", "basicContractTitle", "name")) {
                contractTitles.lambdaQuery().select(BasicContractTitleEntity::getId)
                        .in(BasicContractTitleEntity::getId, titleIds).list()
                        .forEach(v -> access.put("contractTitleId:" + v.getId(), true));
            }
        }
        var bankAccountIds = identifiers(rows, "bankAccountId", TradeOrderVO::getBankAccountId);
        if (!bankAccountIds.isEmpty() && canRead("basic:bankaccount", "basicBankAccount", "name")) {
            basicBankAccount.lambdaQuery().select(BasicBankAccountEntity::getId)
                    .in(BasicBankAccountEntity::getId, bankAccountIds).list()
                    .forEach(v -> access.put("bankAccountId:" + v.getId(), true));
        }
        var covenantIds = identifiers(rows, "covenantId", TradeOrderVO::getCovenantId);
        if (!covenantIds.isEmpty() && canRead("basic:covenant", "basicCovenant", "name") && visible("basicCovenant","covenantType")) {
            basicCovenant.lambdaQuery().select(BasicCovenantEntity::getId)
                    .in(BasicCovenantEntity::getId, covenantIds)
                    .eq(BasicCovenantEntity::getCovenantType, current().title).list()
                    .forEach(v -> access.put("covenantId:" + v.getId(), true));
        }
        var brandIds = identifiers(rows, "brandId", TradeOrderVO::getBrandId);
        if (!brandIds.isEmpty() && canRead("product:brand", "productBrand", "name")) {
            var query = productBrand.lambdaQuery().select(ProductBrandEntity::getId)
                    .in(ProductBrandEntity::getId, brandIds);
            scopes.query(query, DataScopeTypeEnum.PRODUCT_BRAND, ProductBrandEntity::getDepartmentId).list()
                    .forEach(v -> access.put("brandId:" + v.getId(), true));
        }
        var standardIds = identifiers(rows, "standardId", TradeOrderVO::getStandardId);
        if (!standardIds.isEmpty() && canRead("product:standard", "productStandard", "standard")) {
            productStandard.lambdaQuery().select(ProductStandardEntity::getId)
                    .in(ProductStandardEntity::getId, standardIds).list()
                    .forEach(v -> access.put("standardId:" + v.getId(), true));
        }
        var supplierAddressIds = identifiers(rows, "supplierAddressId", TradeOrderVO::getSupplierAddressId);
        if (!supplierAddressIds.isEmpty() && canRead("partner:supplieraddress", "partnerSupplierAddress", "linkAddress") && visible("partnerSupplierAddress","supplierId")) {
            partnerSupplierAddress.lambdaQuery().select(PartnerSupplierAddressEntity::getId, PartnerSupplierAddressEntity::getSupplierId)
                    .in(PartnerSupplierAddressEntity::getId, supplierAddressIds).list()
                    .forEach(v -> access.put("supplierAddressId:" + v.getId() + ":" + v.getSupplierId(), true));
        }
        var factoryIds = identifiers(rows, "factoryId", TradeOrderVO::getFactoryId);
        if (!factoryIds.isEmpty() && partners.canReference(PartnerArchiveEnum.FACTORY)) {
            var valid = partners.lambdaQuery().select(PartnerArchiveEntity::getId).in(PartnerArchiveEntity::getId, factoryIds)
                    .eq(PartnerArchiveEntity::getArchiveType, PartnerArchiveEnum.FACTORY_VALUE)
                    .list().stream().map(PartnerArchiveEntity::getId).collect(Collectors.toSet());
            partnerSupplier.lambdaQuery().select(PartnerSupplierEntity::getId).in(PartnerSupplierEntity::getId, factoryIds)
                    .list().forEach(v -> valid.remove(v.getId()));
            partnerFactory.lambdaQuery().select(PartnerFactoryEntity::getId).in(PartnerFactoryEntity::getId, factoryIds)
                    .list().stream().filter(v -> valid.contains(v.getId()))
                    .forEach(v -> access.put("factoryId:" + v.getId(), true));
        }
        return access;
    }

    /** 使用本次请求的可见性映射保护历史引用。 */
    public void protect(TradeOrderVO row, Map<String, Boolean> access) {
        if (!allowed(access, "partyId", row.getPartyId(), row.getPartyId())) {
            row.setPartyId(null);
            row.setPartyName(null);
        }
        if (!allowed(access, "companyId", row.getCompanyId(), row.getPartyId())) {
            row.setCompanyId(null);
            row.setCompanyName(null);
        }
        if (!allowed(access, "ownerId", row.getOwnerId(), row.getPartyId())) {
            row.setOwnerId(null);
            row.setOwnerName(null);
        }
        if (current() != PRODUCTION_ORDER || !allowed(access, "salesmanId", row.getSalesmanId(), row.getPartyId())) {
            row.setSalesmanId(null);
            row.setSalesmanName(null);
        }
        if (current() != PRODUCTION_ORDER || !allowed(access, "merchandiserId", row.getMerchandiserId(), row.getPartyId())) {
            row.setMerchandiserId(null);
            row.setMerchandiserName(null);
        }
        if (!allowed(access, "currencyId", row.getCurrencyId(), row.getPartyId())) {
            row.setCurrencyId(null);
            row.setCurrencyName(null);
        }
        if (!allowed(access, "deliveryAddressId", row.getDeliveryAddressId(), row.getPartyId())) {
            if (row.getDeliveryAddressId() != null) row.setDeliveryAddress(null);
            row.setDeliveryAddressId(null);
            row.setDeliveryAddressName(null);
        }
        if (!allowed(access, "transportId", row.getTransportId(), row.getPartyId())) {
            row.setTransportId(null);
            row.setTransportName(null);
        }
        if (!allowed(access, "deliveryCompanyId", row.getDeliveryCompanyId(), row.getPartyId())) {
            row.setDeliveryCompanyId(null);
            row.setDeliveryCompanyName(null);
        }
        if (!allowed(access, "supplierAddressId", row.getSupplierAddressId(), row.getPartyId())) {
            row.setSupplierAddressId(null);
            row.setSupplierAddressName(null);
        }
        if (!allowed(access, "contractTitleId", row.getContractTitleId(), row.getPartyId())) {
            row.setContractTitleId(null);
            row.setContractTitleName(null);
        }
        if (!allowed(access, "bankAccountId", row.getBankAccountId(), row.getPartyId())) {
            row.setBankAccountId(null);
            row.setBankAccountName(null);
        }
        if (row.getCovenantId() != null) {
            boolean readable = allowed(access, "covenantId", row.getCovenantId(), row.getPartyId());
            if (!readable || !visible("basicCovenant", "covenant")) row.setTerms(null);
            if (!readable || !visible("basicCovenant", "covenantTw")) row.setTermsTw(null);
            if (!readable || !visible("basicCovenant", "covenantEn")) row.setTermsEn(null);
        }
        if (!allowed(access, "covenantId", row.getCovenantId(), row.getPartyId())) {
            row.setCovenantId(null);
            row.setCovenantName(null);
        }
        if (!allowed(access, "factoryId", row.getFactoryId(), row.getPartyId())) {
            row.setFactoryId(null);
            row.setFactoryName(null);
        }
        if (!allowed(access, "brandId", row.getBrandId(), row.getPartyId())) {
            row.setBrandId(null);
            row.setBrandName(null);
        }
        if (!allowed(access, "standardId", row.getStandardId(), row.getPartyId())) {
            row.setStandardId(null);
            row.setStandardName(null);
        }
    }

    public void resolve(TradeOrderEntity row, TradeOrderEntity old) {
        if (current() == PRODUCTION_ORDER) {
            check(row.getSupplierAddressId() == null && row.getCovenantId() == null, "生产订单不使用采购条款或供应商地址");
        }
        if (old != null && !Objects.equals(old.getPartyId(), row.getPartyId()) && row.getSupplierAddressId() != null)
            label("supplierAddressId", row.getSupplierAddressId(), row.getPartyId());
        if (old == null || !Objects.equals(row.getPartyId(), old.getPartyId())) {
            row.setPartyName(label("partyId", row.getPartyId(), row.getPartyId()));
        } else row.setPartyName(old.getPartyName());
        if (old == null || !Objects.equals(row.getCompanyId(), old.getCompanyId())) {
            row.setCompanyName(label("companyId", row.getCompanyId(), row.getPartyId()));
        } else row.setCompanyName(old.getCompanyName());
        if (old == null || !Objects.equals(row.getOwnerId(), old.getOwnerId())) {
            row.setOwnerName(label("ownerId", row.getOwnerId(), row.getPartyId()));
        } else row.setOwnerName(old.getOwnerName());
        if (old == null || !Objects.equals(row.getSalesmanId(), old.getSalesmanId())) {
            row.setSalesmanName(label("salesmanId", row.getSalesmanId(), row.getPartyId()));
        } else row.setSalesmanName(old.getSalesmanName());
        if (old == null || !Objects.equals(row.getMerchandiserId(), old.getMerchandiserId())) {
            row.setMerchandiserName(label("merchandiserId", row.getMerchandiserId(), row.getPartyId()));
        } else row.setMerchandiserName(old.getMerchandiserName());
        if (old == null || !Objects.equals(row.getCurrencyId(), old.getCurrencyId())) {
            row.setCurrencyName(label("currencyId", row.getCurrencyId(), row.getPartyId()));
        } else row.setCurrencyName(old.getCurrencyName());
        if (old == null || !Objects.equals(row.getDeliveryAddressId(), old.getDeliveryAddressId())) {
            row.setDeliveryAddressName(label("deliveryAddressId", row.getDeliveryAddressId(), row.getPartyId()));
        } else row.setDeliveryAddressName(old.getDeliveryAddressName());
        if (old == null || !Objects.equals(row.getTransportId(), old.getTransportId())) {
            row.setTransportName(label("transportId", row.getTransportId(), row.getPartyId()));
        } else row.setTransportName(old.getTransportName());
        if (old == null || !Objects.equals(row.getDeliveryCompanyId(), old.getDeliveryCompanyId())) {
            row.setDeliveryCompanyName(label("deliveryCompanyId", row.getDeliveryCompanyId(), row.getPartyId()));
        } else row.setDeliveryCompanyName(old.getDeliveryCompanyName());
        if (old == null || !Objects.equals(row.getSupplierAddressId(), old.getSupplierAddressId())) {
            row.setSupplierAddressName(label("supplierAddressId", row.getSupplierAddressId(), row.getPartyId()));
        } else row.setSupplierAddressName(old.getSupplierAddressName());
        // 抬头只适用于采购。选择、换公司时冻结名称，历史快照不随档案改名。
        if (row.getContractTitleId() == null) row.setContractTitleName(null);
        else if (old == null || !Objects.equals(old.getContractTitleId(), row.getContractTitleId())
                || !Objects.equals(old.getCompanyId(), row.getCompanyId())) {
            check((OrderKind.current() == OrderKind.FABRIC_PURCHASE || OrderKind.current() == OrderKind.ACCESSORY_PURCHASE)
                    && visible("fabricPurchase", "contractTitleId") && visible("fabricPurchase", "companyId"), "无采购合同抬头引用权");
            row.setContractTitleName(contractTitles.forOrder(row.getContractTitleId(), row.getCompanyId()).getName());
        } else row.setContractTitleName(old.getContractTitleName());
        if (old == null || !Objects.equals(row.getBankAccountId(), old.getBankAccountId())) {
            row.setBankAccountName(label("bankAccountId", row.getBankAccountId(), row.getPartyId()));
        } else row.setBankAccountName(old.getBankAccountName());
        // 取消或更换引用时，不能将原本不可见的条款快照转为普通可读文本。
        if (old != null && old.getCovenantId() != null && !Objects.equals(row.getCovenantId(), old.getCovenantId())) {
            boolean keep = row.getTerms() != null && Objects.equals(row.getTerms(), old.getTerms());
            boolean keepTw = row.getTermsTw() != null && Objects.equals(row.getTermsTw(), old.getTermsTw());
            boolean keepEn = row.getTermsEn() != null && Objects.equals(row.getTermsEn(), old.getTermsEn());
            if (keep || keepTw || keepEn) {
                var previous = new TradeOrderVO();
                previous.setCovenantId(old.getCovenantId());
                check(allowed(accessFor(List.of(previous)), "covenantId", old.getCovenantId(), old.getPartyId()),
                        "原合同条款不可见，不能保留其正文");
                if (keep) require("basic:covenant", "basicCovenant", "covenant");
                if (keepTw) require("basic:covenant", "basicCovenant", "covenantTw");
                if (keepEn) require("basic:covenant", "basicCovenant", "covenantEn");
            }
        }
        if (row.getCovenantId() != null && row.getTerms() != null && (old == null
                || !Objects.equals(row.getCovenantId(), old.getCovenantId()) || !Objects.equals(old.getTerms(), row.getTerms()))) {
            require("basic:covenant", "basicCovenant", "covenant");
        }
        if (row.getCovenantId() != null) {
            boolean changed = old == null || !Objects.equals(row.getCovenantId(), old.getCovenantId());
            if (row.getTermsTw() != null && (changed || !Objects.equals(old.getTermsTw(), row.getTermsTw())))
                require("basic:covenant", "basicCovenant", "covenantTw");
            if (row.getTermsEn() != null && (changed || !Objects.equals(old.getTermsEn(), row.getTermsEn())))
                require("basic:covenant", "basicCovenant", "covenantEn");
        }
        if (old == null || !Objects.equals(row.getCovenantId(), old.getCovenantId())) {
            row.setCovenantName(label("covenantId", row.getCovenantId(), row.getPartyId()));
        } else row.setCovenantName(old.getCovenantName());
        if (old == null || !Objects.equals(row.getFactoryId(), old.getFactoryId())) {
            row.setFactoryName(label("factoryId", row.getFactoryId(), row.getPartyId()));
        } else row.setFactoryName(old.getFactoryName());
        if (old == null || !Objects.equals(row.getBrandId(), old.getBrandId())) {
            row.setBrandName(label("brandId", row.getBrandId(), row.getPartyId()));
        } else row.setBrandName(old.getBrandName());
        if (old == null || !Objects.equals(row.getStandardId(), old.getStandardId())) {
            row.setStandardName(label("standardId", row.getStandardId(), row.getPartyId()));
        } else row.setStandardName(old.getStandardName());
    }

    /** 订单、进度明细共用同一套规格与条码来源查看权。 */
    public boolean canReadOrderSku() {
        return visible("productionOrderLine", "skuId") && visible("productionOrderLine", "itemId")
                && visible("productionOrderLine", "color") && visible("productionOrderLine", "sizeName")
                && canRead("product:barcode", "productBarcode", "barcode") && skuCatalog.allowed();
    }

    /** 来源销售规格还需销售单、明细规格、条码及目标状态查看权。 */
    public boolean canReadSalesSku() {
        return canReadOrderSku() && visible("productionOrder", "status") && salesService.canReadProductionSource();
    }

    /** 只读回显销售来源当前已审条码。不得据此替换生产订单显式选定的规格。 */
    public Map<Long, String> salesSkuBarcodes(Collection<OrderLineEntity> rows) {
        return canReadSalesSku() ? salesService.productionSourceBarcodes(rows) : Map.of();
    }

    /**
     * 仅按订单已存主键批量复核款号、品牌和子款范围，不读取当前条码替换原单条码。
     *
     * @param rows 原单明细
     * @return 授权查看的规格及其所属款号
     */
    public Map<Long, Long> visibleOrderSkus(Collection<OrderLineEntity> rows) {
        var ids = rows.stream().map(OrderLineEntity::getSkuId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty() || !canReadOrderSku()) return Map.of();
        return skuCatalog.labels(ids).values().stream().collect(Collectors.toMap(
                StockSkuCatalog.Entry::id, StockSkuCatalog.Entry::styleId));
    }

    /**
     * 已通过单据、主款及规格列查看授权后区分未选、可核对和不可见的记录。
     *
     * @param line 原单明细
     * @param visible 已按范围校验的规格
     * @return true 为有记录，false 为未记录，null 不可显示
     */
    public static Boolean skuRecorded(OrderLineEntity line, Map<Long, Long> visible) {
        if (line.getSkuId() == null) {
            return line.getSkuVersion() == null && line.getSkuBarcode() == null ? Boolean.FALSE : null;
        }
        if (line.getItemId() == null || !line.getItemId().equals(visible.get(line.getSkuId()))
                || line.getSkuVersion() == null || StringUtils.isBlank(line.getSkuBarcode())) return null;
        return Boolean.TRUE;
    }

    /** 仅录入色码的原调用仍按原规则核对。 */
    public void checkProductionSelection(Long itemId, Integer itemVersion, List<OrderLineEntity> selected) {
        checkProductionSelection(itemId, itemVersion, selected, null);
    }

    /**
     * 复核生产配码实际引用的档案。调用者已通过 items 对该款号执行范围校验和共享锁定。
     * 执行流程：按当前权限重读锁内主款 -> 比对选款版本 -> 匹配启用色码 -> 核验已生成的规格组合。
     *
     * @param itemId 唯一主款主键
     * @param itemVersion 页面选款时的档案版本，旧调用可省略
     * @param selected 新增、换款、换色码或重新选规格的行，保留未变历史行
     * @param brandId 实际订单品牌，分品牌规格必须与之相符
     */
    public void checkProductionSelection(Long itemId, Integer itemVersion, List<OrderLineEntity> selected, Long brandId) {
        // 共用真实款号的来源权限和详情范围，不采信请求里的名称、审核或许可状态。
        require("product:item", "productItem", "code");
        require("product:item", "productItem", "name");
        if (!selected.isEmpty() && !(visible("productItem", "colors") && visible("productItem", "sizes")
                && visible("productItem", "skus") && visible("productItemColor", "disabledFlag")
                && visible("productItemSize", "disabledFlag") && visible("productSku", "disabledFlag"))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对款色、款码、规格及启停状态的查看权限");
        }
        // 先按真实主键锁住候选及其颜色、尺码、品牌，再读当前版本和条码。未选行不要求条码权限。
        var requested = selected.stream().map(OrderLineEntity::getSkuId).filter(Objects::nonNull)
                .collect(Collectors.toCollection(TreeSet::new));
        if (!requested.isEmpty()) {
            if (!canReadOrderSku()) throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对订单规格与条码查看权限");
            var locked = skuCatalog.lock(requested, true);
            check(requested.stream().allMatch(id -> locked.containsKey(id) && itemId.equals(locked.get(id).styleId())),
                    "所选规格不可用或不属于本款，请重新选择");
        }
        // 共用主档详情的范围复核。锁定后读取最新版本，避免列表选款与提交之间的并发变化。
        var style = productItem.queryDetail(itemId, null);
        check(style != null && itemId.equals(style.getId()) && style.getOwnerSetId() == null
                && Boolean.FALSE.equals(style.getDisabledFlag()), "款号不可用，请重新选择");
        if (itemVersion != null && !itemVersion.equals(style.getVersion())) {
            throw new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "款号已变更，请重新选择后保存");
        }
        if (selected.isEmpty()) return;
        check(style.getColors() != null && style.getSizes() != null && style.getSkus() != null,
                "未能读取款号的有效配码，请核对授权");
        // 启用色码只说明可以下单。指定规格须再按主键核对，不能从同码、唯一项或首项推断。
        Map<Long, ProductSkuVO> requestedSkus = new HashMap<>();
        Map<Long, Set<Long>> active = new HashMap<>();
        for (var sku : style.getSkus()) {
            if (itemId.equals(sku.getItemId()) && Boolean.FALSE.equals(sku.getDisabledFlag())
                    && sku.getItemColorId() != null && sku.getItemSizeId() != null) {
                active.computeIfAbsent(sku.getItemColorId(), key -> new HashSet<>()).add(sku.getItemSizeId());
                if (sku.getId() != null && requested.contains(sku.getId())) requestedSkus.put(sku.getId(), sku);
            }
        }
        for (var line : selected) {
            // 色号能区分同名颜色；色号和颜色同时提交时须指向同一行。旧单据可用编码或名称。
            check(itemId.equals(line.getItemId()) && StringUtils.isNotBlank(line.getColor())
                    && StringUtils.isNotBlank(line.getSizeName()), "请为选定款号填写有效颜色和尺码");
            var colors = style.getColors().stream().filter(color -> itemId.equals(color.getItemId())
                    && Boolean.FALSE.equals(color.getDisabledFlag())
                    && (StringUtils.isBlank(line.getColorCode()) || line.getColorCode().equals(color.getCode()))
                    && (line.getColor().equals(color.getName()) || line.getColor().equals(color.getCode()))).limit(2).toList();
            var sizes = style.getSizes().stream().filter(size -> itemId.equals(size.getItemId())
                    && Boolean.FALSE.equals(size.getDisabledFlag())
                    && (line.getSizeName().equals(size.getName()) || line.getSizeName().equals(size.getCode()))).limit(2).toList();
            check(colors.size() == 1 && sizes.size() == 1, "颜色或尺码不属于该款、不可用或不唯一，请重新选择");
            // 尚未生成规格时沿用已启用的款色和款码，不能强制旧款先发条码。
            check(style.getSkus().isEmpty() || active.getOrDefault(colors.getFirst().getId(), Set.of())
                    .contains(sizes.getFirst().getId()), "款号没有该颜色和尺码的启用规格，请重新选择");
            if (line.getSkuId() != null) {
                var sku = requestedSkus.get(line.getSkuId());
                check(sku != null && sku.getItemColorId().equals(colors.getFirst().getId())
                        && sku.getItemSizeId().equals(sizes.getFirst().getId()) && StringUtils.isNotBlank(sku.getBarcode()),
                        "订单规格与所选款色码不匹配，请重新选择");
                if (line.getSkuVersion() == null || !line.getSkuVersion().equals(sku.getVersion())) {
                    throw new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "订单规格已变更，请刷新款号后重选");
                }
                if (sku.getItemBrandId() != null) {
                    check(visible("productionOrder", "brandId") && brandId != null && style.getBrands() != null
                            && style.getBrands().stream().anyMatch(link -> sku.getItemBrandId().equals(link.getId())
                            && brandId.equals(link.getBrandId()) && StringUtils.isNotBlank(link.getBrandName())),
                            "分品牌规格须匹配当前订单品牌，请重新选择");
                }
                line.setSkuBarcode(sku.getBarcode());
            }
            // 新关联使用锁定后的码名。原行换色码时仍保留建单时的历史款名。
            if (line.getItemName() == null) {
                line.setItemCode(style.getCode());
                line.setItemName(style.getName());
            }
        }
    }

    /** 仅查询需要的物料或款号字段。新关联要求启用，历史快照保留停用来源的可见性。 */
    public Map<Long,OrderLineEntity> items(Set<Long> ids, boolean write) {
        return items(ids, write, current());
    }

    /** 计划同页可包含两类物料，分别核验各自档案。 */
    public Map<Long,OrderLineEntity> items(Set<Long> ids, boolean write, OrderKind kind) {
        Map<Long,OrderLineEntity> result = new HashMap<>();
        if (ids.isEmpty()) return result;
        boolean production = kind == PRODUCTION_ORDER;
        var source = MaterialArchive.of(kind.accessory());
        String permission = production ? "product:item" : source.permission.substring(0, source.permission.length() - 1);
        String resource = production ? "productItem" : source.resource;
        if (!canRead(permission, resource, "name") || !visible(resource, "code")) {
            if (write) throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少来源的查询、编码或名称权限");
            return result;
        }
        if (production) {
            var query = productItem.lambdaQuery().select(ProductItemEntity::getId, ProductItemEntity::getCode, ProductItemEntity::getName)
                    .in(ProductItemEntity::getId, ids).isNull(ProductItemEntity::getOwnerSetId)
                    .eq(write, ProductItemEntity::getDisabledFlag, false);
            scopes.query(query, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId).list()
                    .forEach(v -> result.put(v.getId(), snapshot(v.getCode(),v.getName())));
        } else {
            var query = materialItem.lambdaQuery().select(MaterialItemEntity::getId, MaterialItemEntity::getCode, MaterialItemEntity::getName)
                    .in(MaterialItemEntity::getId, ids).eq(MaterialItemEntity::getAccessoryFlag, source.accessory())
                    .eq(write, MaterialItemEntity::getDisabledFlag, false);
            scopes.query(query, source.scope, MaterialItemEntity::getDepartmentId).list()
                    .forEach(v -> result.put(v.getId(), snapshot(v.getCode(),v.getName())));
        }
        if (write) {
            check(result.size() == ids.size(), "物料或款号已停用、不存在或超出范围");
            lockItems(ids, production);
        }
        return result;
    }

    /** 不从客户端接收编码与名称快照。 */
    private OrderLineEntity snapshot(String code, String name) {
        var line = new OrderLineEntity();
        line.setItemCode(code);
        line.setItemName(name);
        return line;
    }

    /** 按档案全名匹配。供应商复用身份扩展查询，避免依赖供应商地址额外授权。 */
    public Map<String,Long> importParties() {
        Map<String,Long> result = new HashMap<>();
        if (current() == PRODUCTION_ORDER) {
            require("customer:archive", "customer", "name");
            customer.lambdaQuery().select(CustomerArchiveEntity::getId, CustomerArchiveEntity::getName)
                    .eq(CustomerArchiveEntity::getStatus, 1).list()
                    .forEach(v -> result.merge(v.getName(), v.getId(), (a,b) -> 0L));
        } else {
            require("partner:supplier", "partnerSupplier", "name");
            supplierDao.suppliers(false, true, null)
                    .forEach(v -> result.merge(v.getLabel(), v.getValue(), (a,b) -> 0L));
        }
        return result;
    }

    /**
     * 明细显示先检查行字段与供应商名称权限，再一次性按主键加载可见档案。
     * @param groups 已经按申购单范围读取的明细集合
     */
    public void decorateSuggestedSuppliers(Collection<List<OrderLineVO>> groups) {
        var rows = groups.stream().flatMap(List::stream).filter(row -> row.getSuggestedSupplierId() != null).toList();
        if (rows.isEmpty()) return;
        var names = new HashMap<Long, String>();
        if (visible("fabricPurchaseLine", "suggestedSupplierId") && canRead("partner:supplier", "partnerSupplier", "name")) {
            var ids = rows.stream().map(OrderLineVO::getSuggestedSupplierId).collect(Collectors.toSet());
            supplierDao.suppliers(false, false, ids).forEach(v -> names.put(v.getValue(), v.getLabel()));
        }
        for (var row : rows) {
            row.setSuggestedSupplierName(names.get(row.getSuggestedSupplierId()));
            if (row.getSuggestedSupplierName() == null) row.setSuggestedSupplierId(null);
        }
    }

    /**
     * 新建、修改建议供应商及送审时按供应商档案规则复核所有新引用，普通编辑保留原有不可见字段。
     * @param rows 本次申购明细
     * @param existing 原明细，提交及审批时传空以强制复核
     */
    public void checkSuggestedSuppliers(List<OrderLineEntity> rows, List<OrderLineEntity> existing) {
        var before = new HashMap<Long, Long>();
        existing.forEach(line -> before.put(line.getId(), line.getSuggestedSupplierId()));
        var ids = new TreeSet<Long>();
        var removed = new TreeSet<Long>();
        for (var line : rows) {
            if (Objects.equals(before.get(line.getId()), line.getSuggestedSupplierId())) continue;
            check(visible("fabricPurchaseLine", "suggestedSupplierId"), "缺少申购行建议供应商查看权限");
            if (line.getSuggestedSupplierId() != null) ids.add(line.getSuggestedSupplierId());
            if (before.get(line.getId()) != null) removed.add(before.get(line.getId()));
        }
        if (ids.isEmpty() && removed.isEmpty()) return;
        require("partner:supplier", "partnerSupplier", "name");
        // 允许有权人员清除或替换已停用的旧建议，但新引用必须有效。
        if (!removed.isEmpty()) check(supplierDao.suppliers(false, false, removed).size() == removed.size(), "原申购行建议供应商不可访问");
        if (!ids.isEmpty()) check(supplierDao.suppliers(false, true, ids).size() == ids.size(), "申购行建议供应商无效或不可访问");
    }

    /** 供应商与客户筛选沿用回显的身份、查询和来源字段权限。 */
    public void requireParty(Long id) {
        var row = new TradeOrderVO();
        row.setPartyId(id);
        if (!allowed(accessFor(List.of(row)), "partyId", id, id)) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "往来单位不存在或不可访问");
        }
    }

    /** 先按来源档案类型、范围与双侧字段权筛选，再将结果交给单据的同一行查询。 */
    public List<Long> matchingItems(String term) {
        boolean production = current() == PRODUCTION_ORDER;
        var source = MaterialArchive.of(current().accessory());
        String permission = production ? "product:item" : source.permission.substring(0, source.permission.length() - 1);
        String resource = production ? "productItem" : source.resource;
        boolean code = visible("fabricPurchaseLine", "itemCode");
        boolean name = visible("fabricPurchaseLine", "itemName");
        if (!visible("fabricPurchase", "lines") || !visible("fabricPurchaseLine","itemId")
                || !(code || name) || !canRead(permission, resource, "name") || !visible(resource, "code")) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "无物料或款号筛选权限");
        }
        List<Long> matches;
        if (production) {
            var query = productItem.lambdaQuery().select(ProductItemEntity::getId)
                    .isNull(ProductItemEntity::getOwnerSetId)
                    .and(w -> w.like(code, ProductItemEntity::getCode, term)
                            .or(code && name).like(name, ProductItemEntity::getName, term));
            matches = scopes.query(query, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId)
                    .list().stream().map(ProductItemEntity::getId).toList();
        } else {
            var query = materialItem.lambdaQuery().select(MaterialItemEntity::getId)
                    .eq(MaterialItemEntity::getAccessoryFlag, source.accessory())
                    .and(w -> w.like(code, MaterialItemEntity::getCode, term)
                            .or(code && name).like(name, MaterialItemEntity::getName, term));
            matches = scopes.query(query, source.scope, MaterialItemEntity::getDepartmentId)
                    .list().stream().map(MaterialItemEntity::getId).toList();
        }
        check(matches.size() <= 5000, "匹配档案过多，请缩小物料或款号搜索范围");
        return matches;
    }

    /** 单次按编码批量反查，先按来源数据范围和档案类型过滤，重名不自动认领。 */
    public Map<String,Long> importItems(Set<String> codes) {
        Map<String,Long> result = new HashMap<>();
        if (codes.isEmpty()) return result;
        if (current() == PRODUCTION_ORDER) {
            require("product:item", "productItem", "code");
            require("product:item", "productItem", "name");
            var query = productItem.lambdaQuery().select(ProductItemEntity::getId, ProductItemEntity::getCode)
                    .in(ProductItemEntity::getCode, codes).isNull(ProductItemEntity::getOwnerSetId)
                    .eq(ProductItemEntity::getDisabledFlag, false);
            scopes.query(query, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId).list()
                    .forEach(v -> result.merge(v.getCode(), v.getId(), (a,b) -> 0L));
        } else {
            var source = MaterialArchive.of(current().accessory());
            String permission = source.permission.substring(0, source.permission.length() - 1);
            require(permission, source.resource, "name");
            require(permission, source.resource, "code");
            var query = materialItem.lambdaQuery().select(MaterialItemEntity::getId, MaterialItemEntity::getCode)
                    .in(MaterialItemEntity::getCode, codes).eq(MaterialItemEntity::getAccessoryFlag, source.accessory())
                    .eq(MaterialItemEntity::getDisabledFlag, false);
            scopes.query(query, source.scope, MaterialItemEntity::getDepartmentId).list()
                    .forEach(v -> result.merge(v.getCode(), v.getId(), (a,b) -> 0L));
        }
        return result;
    }

    /**
     * 重新校验新引用的真实档案，禁止使用只读关联扩大写权限。
     * 执行流程：空集合直接返回 -> 款号解析实时操作范围，物料沿用原判断 -> 按主键锁定并核对总数。
     * @param ids 经原业务校验的来源主键
     * @param product 是否为生产款号或套装子款
     * @throws BusinessException 来源已不可用时整批拒绝
     */
    public void lockItems(Set<Long> ids, boolean product) {
        if (ids.isEmpty()) return;
        // 行锁命中前再次求交本人、部门和款类，阻止在预览后转款或更换归属。
        var itemScope = product ? resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM) : null;
        // 数量不完整时不得以仍可见的部分记录继续保存。
        check(orders.lockItems(ids, product, itemScope).size() == ids.size(), "来源不可用或超出权限范围，请重新选择");
    }
}

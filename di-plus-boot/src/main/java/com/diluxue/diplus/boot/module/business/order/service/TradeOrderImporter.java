package com.diluxue.diplus.boot.module.business.order.service;

import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderLineAddDTO;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.DateTimeException;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Collections;
import java.util.IdentityHashMap;
import com.diluxue.diplus.boot.module.business.aps.period.domain.entity.ApsPeriodEntity;
import com.diluxue.diplus.boot.module.business.aps.period.service.ApsPeriodService;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.business.basic.company.domain.entity.BasicCompanyEntity;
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
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.boot.module.business.basic.company.service.BasicCompanyService;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.service.BasicDeliveryAddressService;
import com.diluxue.diplus.boot.module.business.basic.deliverycompany.service.BasicDeliveryCompanyService;
import com.diluxue.diplus.boot.module.business.basic.transport.service.BasicTransportService;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.service.PartnerSupplierAddressService;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.service.BasicBankAccountService;
import com.diluxue.diplus.boot.module.business.basic.covenant.service.BasicCovenantService;
import com.diluxue.diplus.boot.module.business.partner.factory.service.PartnerFactoryService;
import com.diluxue.diplus.boot.module.business.product.brand.service.ProductBrandService;
import com.diluxue.diplus.boot.module.business.product.standard.service.ProductStandardService;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.base.common.util.RequestUtil;
import jakarta.annotation.Resource;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.Set;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderImportDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderAddDTO;
import jakarta.validation.Validator;
import java.util.List;
import java.util.ArrayList;
import org.springframework.stereotype.Component;
import org.apache.commons.lang3.StringUtils;

/** 只新增，重复和歧义均返回原行修正。不覆盖原档案，不接受外部文件地址。 */
@Component
public class TradeOrderImporter extends AbstractExcelImporter<TradeOrderImportDTO, TradeOrderAddDTO> {
    private final TradeOrderService service;
    private final FieldAccess fields;
    private final OrderReferences refs;
    @Resource private UserService users;
    @Resource private BasicCompanyService basicCompany;
    @Resource private BasicCurrencyService basicCurrency;
    @Resource private BasicDeliveryAddressService basicDeliveryAddress;
    @Resource private BasicDeliveryCompanyService basicDeliveryCompany;
    @Resource private BasicTransportService basicTransport;
    @Resource private PartnerSupplierAddressService partnerSupplierAddress;
    @Resource private BasicBankAccountService basicBankAccount;
    @Resource private BasicCovenantService basicCovenant;
    @Resource private PartnerFactoryService partnerFactory;
    @Resource private PartnerSupplierService partnerSupplier;
    @Resource private ProductBrandService productBrand;
    @Resource private ProductStandardService productStandard;
    @Resource private PartnerArchiveService partners;
    @Resource private DataScopeOperations scopes;
    @Resource private ApsPeriodService apsPeriod;


    public TradeOrderImporter(Validator validator, TradeOrderService service, FieldAccess fields, OrderReferences refs) {
        super(validator);
        this.service = service;
        this.fields = fields;
        this.refs = refs;
    }

    /**
     * 供单元测试绑定生产周期服务依赖，保持既有 4 参构造签名向后兼容。
     *
     * 执行流程：步骤一 -> 赋值生产周期服务引用。
     *
     * @param apsPeriod 生产周期业务服务
     */
    public void bindApsPeriodService(ApsPeriodService apsPeriod) {
        this.apsPeriod = apsPeriod;
    }

    /** 左侧 13 列是原版模板，后续各列按当前单据与新增授权追加。 */
    private record Column(String key, String title, boolean line, Function<TradeOrderImportDTO, String> read) {}

    private static final Set<String> PURCHASE = Set.of(
            "paymentStages", "orderColorCode", "orderColor", "orderSize", "orderQty",
            "singleQty", "usageUnit", "lineSeason", "lineWave", "supplierColor",
            "purpose", "minQty", "priceType", "mateSource",
            "onlineOrderNo", "purchaseSeason", "purchaseWave",
            "notice", "actualTaxRate", "cutDate",
            "bankAccountId", "batchNo", "covenantId", "deliveryType", "destination", "invoiceType",
            "lossRate", "metersPerKg", "netPrice", "overRate", "paperWeight", "part",
            "payDate", "payPeriod", "payType", "plannedDueDate", "productionNo", "rollWeight",
            "rolls", "shipPlace", "styleCode", "supplierAddressId", "supplierColorCode", "supplierItemCode",
            "supplierPrice", "supplierQty", "supplierUnit", "takeAddress", "takeMan", "takePhone",
            "tareWeight", "taxRate", "terms", "termsEn", "termsTw", "unitRate",
            "weight", "width");
    private static final Set<String> PRODUCTION = Set.of(
            "orderClass", "plannedOfflineDate", "sizeUnit", "periodName", "colorNameEn",
            "exFactoryDate", "shipDate", "extendedDate", "cycleDays", "difficulty",
            "priority", "wave", "salesmanId", "merchandiserId",
            "arrivalPort", "brandId", "channel", "costPrice", "countryName", "customerColor",
            "customerColorCode", "customerStyle", "customsPrice", "factoryDueDate", "factoryId", "loadPort",
            "mainMark", "originalDueDate", "packingRemark", "processingPrice", "productionRemark",
            "ratio", "ratioQty", "season", "sideMark", "standardId", "transportName",
            "yearName");
    /** 申购不涉及采购结算、合同及网购单号，纠错提交沿用相同白名单。 */
    private static final Set<String> EXCLUDED_ON_REQUEST = Set.of(
            "orderType", "payType", "paymentStages", "supplierAddressId", "bankAccountId", "actualTaxRate",
            "invoiceType", "payPeriod", "payDate", "onlineOrderNo", "terms", "termsEn", "termsTw", "notice", "covenantId");
    private static final List<Column> COLUMNS = List.of(
            new Column("groupKey", "分组号", false, TradeOrderImportDTO::getGroupKey),
            new Column("requestType", "申购类型", false, TradeOrderImportDTO::getRequestType),
            new Column("orderDate", "开单日期", false, TradeOrderImportDTO::getOrderDate),
            new Column("deliveryDate", "交货日期", false, TradeOrderImportDTO::getDeliveryDate),
            new Column("partyId", "供应商或客户名称", false, TradeOrderImportDTO::getPartyId),
            new Column("externalNo", "外部单号", false, TradeOrderImportDTO::getExternalNo),
            new Column("itemId", "物料编码或款号", true, TradeOrderImportDTO::getItemId),
            new Column("spec", "规格", true, TradeOrderImportDTO::getSpec),
            new Column("color", "颜色", true, TradeOrderImportDTO::getColor),
            new Column("sizeName", "尺码", true, TradeOrderImportDTO::getSizeName),
            new Column("unitName", "单位", true, TradeOrderImportDTO::getUnitName),
            new Column("quantity", "数量", true, TradeOrderImportDTO::getQuantity),
            new Column("price", "单价", true, TradeOrderImportDTO::getPrice),
            new Column("note", "明细备注", true, TradeOrderImportDTO::getNote),
            new Column("companyId", "公司名称", false, TradeOrderImportDTO::getCompanyId),
            new Column("ownerId", "经办人姓名", false, TradeOrderImportDTO::getOwnerId),
            new Column("currencyId", "币种名称", false, TradeOrderImportDTO::getCurrencyId),
            new Column("exchangeRate", "汇率", false, TradeOrderImportDTO::getExchangeRate),
            new Column("contactName", "联系人", false, TradeOrderImportDTO::getContactName),
            new Column("phone", "联系电话", false, TradeOrderImportDTO::getPhone),
            new Column("warehouse", "仓库", false, TradeOrderImportDTO::getWarehouse),
            new Column("orderType", "单据类型", false, TradeOrderImportDTO::getOrderType),
            new Column("deliveryAddressId", "送货地址档案", false, TradeOrderImportDTO::getDeliveryAddressId),
            new Column("deliveryAddress", "收货地址", false, TradeOrderImportDTO::getDeliveryAddress),
            new Column("transportId", "运输方式", false, TradeOrderImportDTO::getTransportId),
            new Column("deliveryCompanyId", "送货公司", false, TradeOrderImportDTO::getDeliveryCompanyId),
            new Column("remark", "备注", false, TradeOrderImportDTO::getRemark),
            new Column("dueDate", "明细交期", true, TradeOrderImportDTO::getDueDate),
            new Column("rolls", "匹数", true, TradeOrderImportDTO::getRolls),
            new Column("supplierAddressId", "供应商地址", false, TradeOrderImportDTO::getSupplierAddressId),
            new Column("payType", "付款方式", false, TradeOrderImportDTO::getPayType),
            new Column("bankAccountId", "本方账户简称", false, TradeOrderImportDTO::getBankAccountId),
            new Column("covenantId", "合同条款", false, TradeOrderImportDTO::getCovenantId),
            new Column("terms", "条款正文", false, TradeOrderImportDTO::getTerms),
            new Column("taxRate", "税率（%）", false, TradeOrderImportDTO::getTaxRate),
            new Column("factoryId", "指定加工厂", false, TradeOrderImportDTO::getFactoryId),
            new Column("brandId", "品牌", false, TradeOrderImportDTO::getBrandId),
            new Column("standardId", "执行标准", false, TradeOrderImportDTO::getStandardId),
            new Column("customerStyle", "客户款号", false, TradeOrderImportDTO::getCustomerStyle),
            new Column("po", "PO", true, TradeOrderImportDTO::getPo),
            new Column("customerColorCode", "客户色号", true, TradeOrderImportDTO::getCustomerColorCode),
            new Column("customerColor", "客户颜色", true, TradeOrderImportDTO::getCustomerColor),
            new Column("colorCode", "色号", true, TradeOrderImportDTO::getColorCode),
            new Column("countryName", "国家地区", true, TradeOrderImportDTO::getCountryName),
            new Column("loadPort", "装运港", true, TradeOrderImportDTO::getLoadPort),
            new Column("arrivalPort", "目的港", true, TradeOrderImportDTO::getArrivalPort),
            new Column("transportName", "明细运输方式", true, TradeOrderImportDTO::getTransportName),
            new Column("originalDueDate", "原交期", true, TradeOrderImportDTO::getOriginalDueDate),
            new Column("factoryDueDate", "工厂交期", true, TradeOrderImportDTO::getFactoryDueDate),
            new Column("channel", "渠道", true, TradeOrderImportDTO::getChannel),
            new Column("mainMark", "正唛", true, TradeOrderImportDTO::getMainMark),
            new Column("sideMark", "侧唛", true, TradeOrderImportDTO::getSideMark),
            new Column("costPrice", "成本价", true, TradeOrderImportDTO::getCostPrice),
            new Column("processingPrice", "加工单价", true, TradeOrderImportDTO::getProcessingPrice),
            new Column("customsPrice", "报关单价", true, TradeOrderImportDTO::getCustomsPrice),
            new Column("ratio", "配比", true, TradeOrderImportDTO::getRatio),
            new Column("ratioQty", "配比数量", true, TradeOrderImportDTO::getRatioQty),
            new Column("supplierColorCode", "供应商色号", true, TradeOrderImportDTO::getSupplierColorCode),
            new Column("supplierItemCode", "供应商料号", true, TradeOrderImportDTO::getSupplierItemCode),
            new Column("batchNo", "批号", true, TradeOrderImportDTO::getBatchNo),
            new Column("weight", "克重", true, TradeOrderImportDTO::getWeight),
            new Column("width", "幅宽", true, TradeOrderImportDTO::getWidth),
            new Column("lossRate", "损耗率（%）", true, TradeOrderImportDTO::getLossRate),
            new Column("overRate", "超交比例（%）", true, TradeOrderImportDTO::getOverRate),
            new Column("supplierUnit", "供应商单位", true, TradeOrderImportDTO::getSupplierUnit),
            new Column("unitRate", "换算率", true, TradeOrderImportDTO::getUnitRate),
            new Column("supplierQty", "供应商数量", true, TradeOrderImportDTO::getSupplierQty),
            new Column("supplierPrice", "供应商单价", true, TradeOrderImportDTO::getSupplierPrice),
            new Column("plannedDueDate", "计划交期", true, TradeOrderImportDTO::getPlannedDueDate),
            new Column("part", "使用部位", true, TradeOrderImportDTO::getPart),
            new Column("paperWeight", "纸筒", true, TradeOrderImportDTO::getPaperWeight),
            new Column("tareWeight", "空差", true, TradeOrderImportDTO::getTareWeight),
            new Column("rollWeight", "整布重量", true, TradeOrderImportDTO::getRollWeight),
            new Column("metersPerKg", "每公斤米数", true, TradeOrderImportDTO::getMetersPerKg),
            new Column("netPrice", "净价", true, TradeOrderImportDTO::getNetPrice),
            new Column("productionNo", "生产单号", true, TradeOrderImportDTO::getProductionNo),
            new Column("styleCode", "款号", true, TradeOrderImportDTO::getStyleCode),
            new Column("deliveryType", "交货方式", false, TradeOrderImportDTO::getDeliveryType),
            new Column("invoiceType", "发票类型", false, TradeOrderImportDTO::getInvoiceType),
            new Column("payDate", "付款日期", false, TradeOrderImportDTO::getPayDate),
            new Column("payPeriod", "账期", false, TradeOrderImportDTO::getPayPeriod),
            new Column("takeMan", "收货人", false, TradeOrderImportDTO::getTakeMan),
            new Column("takePhone", "收货电话", false, TradeOrderImportDTO::getTakePhone),
            new Column("takeAddress", "收货地点", false, TradeOrderImportDTO::getTakeAddress),
            new Column("shipPlace", "发运地", false, TradeOrderImportDTO::getShipPlace),
            new Column("destination", "目的地", false, TradeOrderImportDTO::getDestination),
            new Column("termsTw", "繁体条款", false, TradeOrderImportDTO::getTermsTw),
            new Column("termsEn", "英文条款", false, TradeOrderImportDTO::getTermsEn),
            new Column("season", "季节", false, TradeOrderImportDTO::getSeason),
            new Column("yearName", "年份", false, TradeOrderImportDTO::getYearName),
            new Column("productionRemark", "生产要求", false, TradeOrderImportDTO::getProductionRemark),
            new Column("packingRemark", "包装要求", false, TradeOrderImportDTO::getPackingRemark),
            new Column("notice", "注意事项", false, TradeOrderImportDTO::getNotice),
            new Column("actualTaxRate", "实收税点（%）", false, TradeOrderImportDTO::getActualTaxRate),
            new Column("cutDate", "开裁日期", false, TradeOrderImportDTO::getCutDate),
            new Column("exFactoryDate", "出厂日期", false, TradeOrderImportDTO::getExFactoryDate),
            new Column("shipDate", "发货日期", false, TradeOrderImportDTO::getShipDate),
            new Column("extendedDate", "延期交货日期", false, TradeOrderImportDTO::getExtendedDate),
            new Column("cycleDays", "生产周期", false, TradeOrderImportDTO::getCycleDays),
            new Column("difficulty", "生产难度", false, TradeOrderImportDTO::getDifficulty),
            new Column("priority", "优先级", false, TradeOrderImportDTO::getPriority),
            new Column("wave", "波段", false, TradeOrderImportDTO::getWave),
            new Column("salesmanId", "业务员", false, TradeOrderImportDTO::getSalesmanId),
            new Column("merchandiserId", "生产跟单", false, TradeOrderImportDTO::getMerchandiserId),
            new Column("onlineOrderNo", "网购订单号", false, TradeOrderImportDTO::getOnlineOrderNo),
            new Column("purchaseSeason", "采购季节", false, TradeOrderImportDTO::getPurchaseSeason),
            new Column("purchaseWave", "采购波段", false, TradeOrderImportDTO::getPurchaseWave),
            new Column("orderClass", "订单类别", false, TradeOrderImportDTO::getOrderClass),
            new Column("plannedOfflineDate", "最晚下线日期", false, TradeOrderImportDTO::getPlannedOfflineDate),
            new Column("sizeUnit", "尺寸单位", false, TradeOrderImportDTO::getSizeUnit),
            new Column("periodName", "生产周期方案", false, TradeOrderImportDTO::getPeriodName),
            // 追加在原生产模板末尾，兼容启用英文颜色前的列顺序。
            new Column("colorNameEn", "英文颜色", true, TradeOrderImportDTO::getColorNameEn),
            new Column("paymentStages", "付款期数", false, TradeOrderImportDTO::getPaymentStages),
            new Column("orderColorCode", "成衣色号", true, TradeOrderImportDTO::getOrderColorCode),
            new Column("orderColor", "成衣颜色", true, TradeOrderImportDTO::getOrderColor),
            new Column("orderSize", "成衣尺码", true, TradeOrderImportDTO::getOrderSize),
            new Column("orderQty", "订单数", true, TradeOrderImportDTO::getOrderQty),
            new Column("singleQty", "单耗", true, TradeOrderImportDTO::getSingleQty),
            new Column("usageUnit", "用量单位", true, TradeOrderImportDTO::getUsageUnit),
            new Column("lineSeason", "明细季节", true, TradeOrderImportDTO::getLineSeason),
            new Column("lineWave", "明细波段", true, TradeOrderImportDTO::getLineWave),
            new Column("supplierColor", "供应商颜色", true, TradeOrderImportDTO::getSupplierColor),
            new Column("purpose", "用途", true, TradeOrderImportDTO::getPurpose),
            new Column("minQty", "起订量", true, TradeOrderImportDTO::getMinQty),
            new Column("priceType", "价格类型", true, TradeOrderImportDTO::getPriceType),
            new Column("mateSource", "物料来源", true, TradeOrderImportDTO::getMateSource),
            new Column("suggestedSupplierId", "建议供应商", true, TradeOrderImportDTO::getSuggestedSupplierId));

    @Override
    protected void checkAccess() {
        var keys = allowedKeys();
        // 申购必填类型，供应商可在采购时决定。
        boolean requisition = OrderKind.current() != null && OrderKind.current().requisition();
        if (!keys.containsAll(List.of("orderDate", "deliveryDate", requisition ? "requestType" : "partyId", "itemId", "quantity"))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少导入必填字段的查看或新增权限");
        }
    }

    private Set<String> allowedKeys() {
        boolean production = OrderKind.current() == OrderKind.PRODUCTION_ORDER;
        // 旧模板不包含申购类型，按实际入口决定是否纳入。
        boolean requisition = OrderKind.current() != null && OrderKind.current().requisition();
        var keys = new HashSet<String>();
        keys.add("groupKey");
        boolean lines = fields.canView("fabricPurchase", "lines") && fields.canEdit("fabricPurchaseCreate", "lines");
        for (var column : COLUMNS) {
            // 生产单位在申购时可选，采购合同和付款信息留待正式转单。
            if (column.line() && !lines) continue;
            if (!requisition && Set.of("requestType", "suggestedSupplierId").contains(column.key())) continue;
            if (requisition && EXCLUDED_ON_REQUEST.contains(column.key())) continue;
            if ((production ? PURCHASE : PRODUCTION).contains(column.key())
                    && !(requisition && "factoryId".equals(column.key()))) continue;
            String resource = column.line() ? "fabricPurchaseLine" : "fabricPurchase";
            if (fields.canView(resource, column.key()) && fields.canEdit(resource + "Create", column.key())) {
                keys.add(column.key());
            }
        }
        return keys;
    }

    @Override
    protected Class<TradeOrderImportDTO> inputType() {
        return TradeOrderImportDTO.class;
    }

    @Override
    protected String templateFileName() {
        return OrderKind.current().title + "导入.xlsx";
    }

    @Override
    protected List<String> templateInstructions() {
        // 文本导入不根据单号或 PO 猜测明细归属，避免漏占或错占正式需求。
        if (OrderKind.current() != null && OrderKind.current().requisition()) {
            return List.of("一行一条明细。同组号的单头信息须一致。日期格式 yyyy-MM-dd。",
                    "申购类型填独立申购或补料申购。订单申购请通过物料计划选择生产明细。",
                    "建议供应商可空。档案按唯一可见名称或物料编码匹配。生产单号及 PO 仅保留原文，不分摊订单需求。",
                    "附件请在保存后使用申购单详情上传。");
        }
        return List.of("每行一条明细。同一分组号必须重复填写相同的单头信息，分组号留空逐行建单。",
                "日期格式 yyyy-MM-dd。关联填唯一可见名称、档案编码或款号，不填系统主键。送货地址及供应商地址填地址原文。",
                "明细交期可与单头交期不同。相同颜色或尺码可分多行填写，不自动合并。",
                OrderKind.current() == OrderKind.PRODUCTION_ORDER ? "单个 PO 最多 120 字。"
                        : "组合 PO 最多 500 字。付款期数填单期或多期。计划采购量自动计算，生产单号按历史文字导入。",
                "附件请在保存后使用单据详情上传。");
    }

    @Override
    protected Set<Integer> legacyColumnCounts() {
        var keys = allowedKeys();
        // 旧申购模板只缺少末尾的行建议供应商，仍须完整匹配其余列与原顺序。
        if (OrderKind.current() != null && OrderKind.current().requisition()) {
            return keys.contains("suggestedSupplierId") ? Set.of(keys.size() - 1) : Set.of();
        }
        // 既有生产模板含 PO，采购模板的 PO 与选单新增列一起追加，不能改变原列位置。
        boolean production = OrderKind.current() == OrderKind.PRODUCTION_ORDER;
        var counts = new HashSet<Integer>();
        // 旧模板只允许缺少末列，已有列仍由公共导入器按标题和顺序逐项核验。
        if (production && keys.contains("colorNameEn")) counts.add(keys.size() - 1);
        counts.add((int) COLUMNS.stream().filter(column -> !"requestType".equals(column.key()))
                .limit(13).filter(column -> keys.contains(column.key())).count());
        counts.add((int) COLUMNS.stream().takeWhile(column -> !"orderClass".equals(column.key()))
                .filter(column -> production || !"po".equals(column.key()))
                .filter(column -> keys.contains(column.key())).count());
        return counts;
    }

    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        var keys = allowedKeys();
        boolean production = OrderKind.current() == OrderKind.PRODUCTION_ORDER;
        return COLUMNS.stream().filter(column -> keys.contains(column.key()))
                .sorted(java.util.Comparator.comparingInt(column -> "suggestedSupplierId".equals(column.key()) ? 2
                        : !production && "po".equals(column.key()) ? 1 : 0))
                .map(column -> ExcelImportTemplateColumnBO.builder().fieldName(column.key()).title(column.title()).build()).toList();
    }

    @Override
    protected List<TradeOrderAddDTO> validateAndConvert(List<ExcelImportRowDTO<TradeOrderImportDTO>> rows, ExcelImportErrors errors) {
        // 错误行重传与文件采用同一套白名单，不允许跨业务或无授权字段绕过模板。
        var keys = allowedKeys();
        var lookups = new HashMap<String, Set<String>>();
        for (var source : rows) {
            for (var column : COLUMNS) {
                var raw = column.read().apply(source.getData());
                if (StringUtils.isEmpty(raw)) continue;
                if (!keys.contains(column.key())) throw new BusinessException(UserErrorCode.NO_PERMISSION, "存在不可导入字段，请重新下载模板");
                if (column.key().endsWith("Id") && StringUtils.isNotBlank(raw)) {
                    lookups.computeIfAbsent(column.key(), k -> new LinkedHashSet<>()).add(raw.strip());
                } else if (OrderKind.current() == OrderKind.PRODUCTION_ORDER
                        && "periodName".equals(column.key()) && StringUtils.isNotBlank(raw)) {
                    // 生产订单导入按去首尾空白的方案名称批量匹配当前用户有权且启用的大货周期
                    lookups.computeIfAbsent("periodName", k -> new LinkedHashSet<>()).add(raw.strip());
                }
            }
        }
        var sources = resolve(lookups);
        var groups = new LinkedHashMap<String, TradeOrderAddDTO>();
        var originals = new HashMap<String, TradeOrderImportDTO>();
        var prepared = new ArrayList<TradeOrderAddDTO>();
        for (var source : rows) {
            int n = source.getRowNumber();
            var v = source.getData();
            String key = StringUtils.isBlank(v.getGroupKey()) ? "row:" + n : "group:" + v.getGroupKey().strip();
            var header = new TradeOrderAddDTO();
            var child = new OrderLineAddDTO();
            // 仅识别独立申请和补料。订单申购必须选择可信来源，不能以文本替代。
            if (keys.contains("requestType")) {
                switch (StringUtils.trimToEmpty(v.getRequestType())) {
                    case "独立申购", "INDEPENDENT" -> header.setRequestType("INDEPENDENT");
                    case "补料申购", "SUPPLEMENT" -> header.setRequestType("SUPPLEMENT");
                    default -> errors.add(n, "requestType", "请填独立申购或补料申购。订单申购请从物料计划选单");
                }
            } else if (StringUtils.isBlank(v.getPartyId())) {
                errors.add(n, "partyId", "请填写往来单位");
            }
            header.setOrderDate(date(v.getOrderDate(), "orderDate", n, errors));
            header.setDeliveryDate(date(v.getDeliveryDate(), "deliveryDate", n, errors));
            header.setPartyId(match(sources, "partyId", v.getPartyId(), null, n, errors));
            header.setExternalNo(StringUtils.stripToNull(v.getExternalNo()));
            child.setItemId(match(sources, "itemId", v.getItemId(), null, n, errors));
            if (OrderKind.current() != null && OrderKind.current().requisition()) {
                child.setSuggestedSupplierId(match(sources, "suggestedSupplierId", v.getSuggestedSupplierId(), null, n, errors));
            }
            child.setSpec(StringUtils.stripToNull(v.getSpec()));
            child.setColor(StringUtils.stripToNull(v.getColor()));
            child.setSizeName(StringUtils.stripToNull(v.getSizeName()));
            child.setUnitName(StringUtils.stripToNull(v.getUnitName()));
            child.setQuantity(number(v.getQuantity(), "quantity", n, errors));
            child.setPrice(number(v.getPrice(), "price", n, errors));
            child.setNote(StringUtils.stripToNull(v.getNote()));
            header.setCompanyId(match(sources, "companyId", v.getCompanyId(), null, n, errors));
            header.setOwnerId(match(sources, "ownerId", v.getOwnerId(), null, n, errors));
            header.setCurrencyId(match(sources, "currencyId", v.getCurrencyId(), null, n, errors));
            header.setExchangeRate(number(v.getExchangeRate(), "exchangeRate", n, errors));
            if (header.getCurrencyId() != null && StringUtils.isBlank(v.getExchangeRate())) {
                if (keys.contains("exchangeRate")) errors.add(n, "exchangeRate", "选择币种后请填写汇率");
                else errors.add(n, "currencyId", "无汇率录入权限，请清空币种或联系管理员");
            }
            header.setContactName(StringUtils.stripToNull(v.getContactName()));
            header.setPhone(StringUtils.stripToNull(v.getPhone()));
            header.setWarehouse(StringUtils.stripToNull(v.getWarehouse()));
            header.setOrderType(StringUtils.stripToNull(v.getOrderType()));
            header.setDeliveryAddressId(match(sources, "deliveryAddressId", v.getDeliveryAddressId(), null, n, errors));
            header.setDeliveryAddress(StringUtils.stripToNull(v.getDeliveryAddress()));
            header.setTransportId(match(sources, "transportId", v.getTransportId(), null, n, errors));
            header.setDeliveryCompanyId(match(sources, "deliveryCompanyId", v.getDeliveryCompanyId(), null, n, errors));
            header.setRemark(StringUtils.stripToNull(v.getRemark()));
            child.setDueDate(date(v.getDueDate(), "dueDate", n, errors));
            child.setRolls(integer(v.getRolls(), "rolls", n, errors));
            header.setSupplierAddressId(match(sources, "supplierAddressId", v.getSupplierAddressId(), header.getPartyId(), n, errors));
            header.setPayType(StringUtils.stripToNull(v.getPayType()));
            header.setBankAccountId(match(sources, "bankAccountId", v.getBankAccountId(), null, n, errors));
            header.setCovenantId(match(sources, "covenantId", v.getCovenantId(), null, n, errors));
            header.setTerms(StringUtils.stripToNull(v.getTerms()));
            header.setTaxRate(number(v.getTaxRate(), "taxRate", n, errors));
            header.setFactoryId(match(sources, "factoryId", v.getFactoryId(), null, n, errors));
            header.setBrandId(match(sources, "brandId", v.getBrandId(), null, n, errors));
            header.setStandardId(match(sources, "standardId", v.getStandardId(), null, n, errors));
            header.setCustomerStyle(StringUtils.stripToNull(v.getCustomerStyle()));
            child.setPo(StringUtils.stripToNull(v.getPo()));
            child.setCustomerColorCode(StringUtils.stripToNull(v.getCustomerColorCode()));
            child.setCustomerColor(StringUtils.stripToNull(v.getCustomerColor()));
            // 每个尺码各自保留英文颜色，不以客户色或本地颜色兜底。
            child.setColorNameEn(StringUtils.stripToNull(v.getColorNameEn()));
            child.setColorCode(StringUtils.stripToNull(v.getColorCode()));
            child.setCountryName(StringUtils.stripToNull(v.getCountryName()));
            child.setLoadPort(StringUtils.stripToNull(v.getLoadPort()));
            child.setArrivalPort(StringUtils.stripToNull(v.getArrivalPort()));
            child.setTransportName(StringUtils.stripToNull(v.getTransportName()));
            child.setOriginalDueDate(date(v.getOriginalDueDate(), "originalDueDate", n, errors));
            child.setFactoryDueDate(date(v.getFactoryDueDate(), "factoryDueDate", n, errors));
            child.setChannel(StringUtils.stripToNull(v.getChannel()));
            child.setMainMark(StringUtils.stripToNull(v.getMainMark()));
            child.setSideMark(StringUtils.stripToNull(v.getSideMark()));
            child.setCostPrice(number(v.getCostPrice(), "costPrice", n, errors));
            child.setProcessingPrice(number(v.getProcessingPrice(), "processingPrice", n, errors));
            child.setCustomsPrice(number(v.getCustomsPrice(), "customsPrice", n, errors));
            child.setRatio(number(v.getRatio(), "ratio", n, errors));
            child.setRatioQty(integer(v.getRatioQty(), "ratioQty", n, errors));
            child.setSupplierColorCode(StringUtils.stripToNull(v.getSupplierColorCode()));
            child.setSupplierItemCode(StringUtils.stripToNull(v.getSupplierItemCode()));
            child.setBatchNo(StringUtils.stripToNull(v.getBatchNo()));
            child.setWeight(number(v.getWeight(), "weight", n, errors));
            child.setWidth(number(v.getWidth(), "width", n, errors));
            child.setLossRate(number(v.getLossRate(), "lossRate", n, errors));
            child.setOverRate(number(v.getOverRate(), "overRate", n, errors));
            child.setSupplierUnit(StringUtils.stripToNull(v.getSupplierUnit()));
            child.setUnitRate(number(v.getUnitRate(), "unitRate", n, errors));
            child.setSupplierQty(number(v.getSupplierQty(), "supplierQty", n, errors));
            child.setSupplierPrice(number(v.getSupplierPrice(), "supplierPrice", n, errors));
            child.setPlannedDueDate(date(v.getPlannedDueDate(), "plannedDueDate", n, errors));
            child.setPart(StringUtils.stripToNull(v.getPart()));
            child.setPaperWeight(number(v.getPaperWeight(), "paperWeight", n, errors));
            child.setTareWeight(number(v.getTareWeight(), "tareWeight", n, errors));
            child.setRollWeight(number(v.getRollWeight(), "rollWeight", n, errors));
            child.setMetersPerKg(number(v.getMetersPerKg(), "metersPerKg", n, errors));
            child.setNetPrice(number(v.getNetPrice(), "netPrice", n, errors));
            child.setProductionNo(StringUtils.stripToNull(v.getProductionNo()));
            child.setStyleCode(StringUtils.stripToNull(v.getStyleCode()));
            header.setDeliveryType(StringUtils.stripToNull(v.getDeliveryType()));
            header.setInvoiceType(StringUtils.stripToNull(v.getInvoiceType()));
            header.setPayDate(date(v.getPayDate(), "payDate", n, errors));
            header.setPayPeriod(StringUtils.stripToNull(v.getPayPeriod()));
            header.setTakeMan(StringUtils.stripToNull(v.getTakeMan()));
            header.setTakePhone(StringUtils.stripToNull(v.getTakePhone()));
            header.setTakeAddress(StringUtils.stripToNull(v.getTakeAddress()));
            header.setShipPlace(StringUtils.stripToNull(v.getShipPlace()));
            header.setDestination(StringUtils.stripToNull(v.getDestination()));
            header.setTermsTw(StringUtils.stripToNull(v.getTermsTw()));
            header.setTermsEn(StringUtils.stripToNull(v.getTermsEn()));
            header.setSeason(StringUtils.stripToNull(v.getSeason()));
            header.setYearName(StringUtils.stripToNull(v.getYearName()));
            header.setProductionRemark(StringUtils.stripToNull(v.getProductionRemark()));
            header.setPackingRemark(StringUtils.stripToNull(v.getPackingRemark()));
            header.setNotice(StringUtils.stripToNull(v.getNotice()));
            header.setActualTaxRate(number(v.getActualTaxRate(), "actualTaxRate", n, errors));
            header.setCutDate(date(v.getCutDate(), "cutDate", n, errors));
            header.setExFactoryDate(date(v.getExFactoryDate(), "exFactoryDate", n, errors));
            header.setShipDate(date(v.getShipDate(), "shipDate", n, errors));
            header.setExtendedDate(date(v.getExtendedDate(), "extendedDate", n, errors));
            header.setCycleDays(integer(v.getCycleDays(), "cycleDays", n, errors));
            header.setDifficulty(StringUtils.stripToNull(v.getDifficulty()));
            header.setPriority(StringUtils.stripToNull(v.getPriority()));
            header.setWave(StringUtils.stripToNull(v.getWave()));
            header.setSalesmanId(match(sources, "salesmanId", v.getSalesmanId(), null, n, errors));
            header.setMerchandiserId(match(sources, "merchandiserId", v.getMerchandiserId(), null, n, errors));
            header.setOnlineOrderNo(StringUtils.stripToNull(v.getOnlineOrderNo()));
            header.setPurchaseSeason(StringUtils.stripToNull(v.getPurchaseSeason()));
            header.setPurchaseWave(StringUtils.stripToNull(v.getPurchaseWave()));
            header.setOrderClass(StringUtils.stripToNull(v.getOrderClass()));
            header.setPlannedOfflineDate(date(v.getPlannedOfflineDate(), "plannedOfflineDate", n, errors));
            header.setSizeUnit(StringUtils.stripToNull(v.getSizeUnit()));
            // 周期方案留空不绑定；非空时按批量匹配结果绑定真实周期主键与去空白名称，未命中记录原行错误
            String periodName = StringUtils.stripToNull(v.getPeriodName());
            if (periodName != null) {
                Long matchedPeriodId = match(sources, "periodName", periodName, null, n, errors);
                if (matchedPeriodId != null) {
                    header.setPeriodId(matchedPeriodId);
                    header.setPeriodName(periodName);
                }
            }
            header.setPaymentStages(StringUtils.stripToNull(v.getPaymentStages()));
            child.setOrderColorCode(StringUtils.stripToNull(v.getOrderColorCode()));
            child.setOrderColor(StringUtils.stripToNull(v.getOrderColor()));
            child.setOrderSize(StringUtils.stripToNull(v.getOrderSize()));
            child.setOrderQty(number(v.getOrderQty(), "orderQty", n, errors));
            child.setSingleQty(number(v.getSingleQty(), "singleQty", n, errors));
            child.setUsageUnit(StringUtils.stripToNull(v.getUsageUnit()));
            child.setLineSeason(StringUtils.stripToNull(v.getLineSeason()));
            child.setLineWave(StringUtils.stripToNull(v.getLineWave()));
            child.setSupplierColor(StringUtils.stripToNull(v.getSupplierColor()));
            child.setPurpose(StringUtils.stripToNull(v.getPurpose()));
            child.setMinQty(number(v.getMinQty(), "minQty", n, errors));
            child.setPriceType(StringUtils.stripToNull(v.getPriceType()));
            child.setMateSource(StringUtils.stripToNull(v.getMateSource()));
            if (header.getPaymentStages() != null && !Set.of("单期", "多期").contains(header.getPaymentStages())) {
                errors.add(n, "paymentStages", "付款期数需为单期或多期");
            }
            if (OrderKind.current() == OrderKind.PRODUCTION_ORDER && StringUtils.length(child.getPo()) > 120) {
                errors.add(n, "po", "生产 PO 不能超过 120 字");
            }
            var planned = OrderRules.plannedQuantity(child.getOrderQty(), child.getSingleQty(), child.getLossRate());
            if (planned != null && planned.precision() - planned.scale() > 12) {
                errors.add(n, "singleQty", "计划采购量过大，请检查订单数、单耗与损耗率");
            }
            if (child.getDueDate() != null && header.getOrderDate() != null && child.getDueDate().isBefore(header.getOrderDate())) {
                errors.add(n, "dueDate", "明细交期不能早于开单日期");
            }
            if (header.getOrderDate() != null && header.getDeliveryDate() != null && header.getOrderDate().isAfter(header.getDeliveryDate())) {
                errors.add(n, "deliveryDate", "交货日期不能早于开单日期");
            }
            if (OrderKind.current() == OrderKind.PRODUCTION_ORDER && child.getQuantity() != null
                    && child.getQuantity().stripTrailingZeros().scale() > 0) {
                errors.add(n, "quantity", "生产件数必须为整数");
            }
            var first = groups.putIfAbsent(key, header);
            if (first == null) {
                originals.put(key, v);
                header.setLines(new ArrayList<>());
                first = header;
            } else {
                var original = originals.get(key);
                for (Column column : COLUMNS) {
                    if (column.line() || "groupKey".equals(column.key())) continue;
                    if (!StringUtils.equals(StringUtils.stripToNull(column.read().apply(original)), StringUtils.stripToNull(column.read().apply(v)))) {
                        errors.add(n, column.key(), column.title() + "与组内首行不同");
                        errors.add(n, "groupKey", "请统一单头资料或修改分组号拆单");
                    }
                }
            }
            first.getLines().add(child);
            if (first.getLines().size() > 500) errors.add(n, "groupKey", "同组最多 500 行，请拆分");
            prepared.add(first);
        }
        return prepared;
    }

    private LocalDate date(String text, String key, int row, ExcelImportErrors errors) {
        if (StringUtils.isBlank(text)) return null;
        try {
            var value = LocalDate.parse(text.strip());
            if (value.getYear() >= 1000 && value.getYear() <= 9999) return value;
        } catch (DateTimeException invalid) {
            // 按原行原列返回校验错误。
        }
        errors.add(row, key, "请填写 yyyy-MM-dd 格式的有效日期");
        return null;
    }

    private Integer integer(String text, String key, int row, ExcelImportErrors errors) {
        if (StringUtils.isBlank(text)) return null;
        try {
            int value = Integer.parseInt(text.strip());
            if (value >= 0) return value;
        } catch (NumberFormatException invalid) {
            // 超出整型范围与非法文本均返回原列。
        }
        errors.add(row, key, "请填写 0 至 2147483647 的整数");
        return null;
    }

    /** 金额、比例和数量直接以文本解析，不经浮点转换和舍入。 */
    private BigDecimal number(String text, String key, int row, ExcelImportErrors errors) {
        if (StringUtils.isBlank(text)) return null;
        boolean rate = "exchangeRate".equals(key);
        boolean tax = "taxRate".equals(key);
        boolean positive = rate || "quantity".equals(key);
        int digits = rate ? 14 : tax ? 3 : 12;
        int scale = rate ? 10 : tax ? 6 : 8;
        try {
            if (text.strip().matches("[+]?[0-9]+([.][0-9]+)?")) {
                BigDecimal value = new BigDecimal(text.strip());
                if (value.scale() <= scale && value.precision() - value.scale() <= digits
                        && (!positive || value.signum() > 0) && (!(tax || "actualTaxRate".equals(key)) || value.compareTo(BigDecimal.valueOf(100)) <= 0)) return value;
            }
        } catch (NumberFormatException invalid) {
            // 保留用户输入，等待纠错。
        }
        errors.add(row, key, "actualTaxRate".equals(key) ? "请输入 0 至 100 的实收税点，最多 8 位小数" : tax ? "请输入 0 至 100 的税率，最多 6 位小数" :
                "请填写不超过 " + digits + " 位整数、" + scale + " 位小数的" + (positive ? "正数" : "非负数"));
        return null;
    }

    private Long match(Map<String, Map<String, Long>> sources, String key, String raw, Long partyId, int n, ExcelImportErrors errors) {
        if (StringUtils.isBlank(raw)) return null;
        String label = ("supplierAddressId".equals(key) ? partyId + ":" : "") + raw.strip();
        Long id = sources.getOrDefault(key, Map.of()).get(label);
        if (id == null || id <= 0) {
            errors.add(n, key, "档案不可用、重名或不在可见范围，请填写唯一可用值");
            return null;
        }
        return id;
    }

    private void requireSource(String permission, String resource, String... keys) {
        var user = RequestUtil.getRequestUser();
        var grants = RequestUtil.getUserPermission();
        boolean admin = user != null && Boolean.TRUE.equals(user.getAdministratorFlag());
        if (!admin && (grants == null || grants.getPermissionList() == null || !grants.getPermissionList().contains(permission + ":query"))
                || !java.util.Arrays.stream(keys).allMatch(key -> fields.canView(resource, key))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少来源查询或字段权限");
        }
    }

    private static void add(Map<String, Long> result, String text, Long id) {
        if (StringUtils.isNotBlank(text)) result.merge(text.strip(), id, (a, b) -> a.equals(b) ? a : 0L);
    }

    /** 每类档案按本批需要的名称一次加载，写入时仍由单据服务复核启用状态、范围与真实归属。 */
    private Map<String, Map<String, Long>> resolve(Map<String, Set<String>> lookups) {
        var sources = new HashMap<String, Map<String, Long>>();
        // 申购未指定建议供应商时，无需供应商档案权限。
        if (lookups.containsKey("partyId")) sources.put("partyId", refs.importParties());
        if (OrderKind.current() != null && OrderKind.current().requisition() && lookups.containsKey("suggestedSupplierId")) {
            sources.computeIfAbsent("suggestedSupplierId", key -> sources.containsKey("partyId")
                    ? sources.get("partyId") : refs.importParties());
        }
        sources.put("itemId", refs.importItems(lookups.getOrDefault("itemId", Set.of())));
        if (lookups.containsKey("companyId")) {
            requireSource("basic:company", "basicCompany", "name");
            var result = new HashMap<String, Long>();
            var query = basicCompany.lambdaQuery()
                    .select(BasicCompanyEntity::getId, BasicCompanyEntity::getName)
                    .in(BasicCompanyEntity::getName, lookups.get("companyId"))
                    .eq(BasicCompanyEntity::getDisabledFlag, false);
            query.list()
                    .forEach(v -> add(result, v.getName(), v.getId()));
            sources.put("companyId", result);
        }
        if (lookups.containsKey("deliveryAddressId")) {
            requireSource("basic:deliveryaddress", "basicDeliveryAddress", "address");
            var result = new HashMap<String, Long>();
            var query = basicDeliveryAddress.lambdaQuery()
                    .select(BasicDeliveryAddressEntity::getId, BasicDeliveryAddressEntity::getAddress)
                    .in(BasicDeliveryAddressEntity::getAddress, lookups.get("deliveryAddressId"))
                    .eq(BasicDeliveryAddressEntity::getDisabledFlag, false);
            query.list()
                    .forEach(v -> add(result, v.getAddress(), v.getId()));
            sources.put("deliveryAddressId", result);
        }
        if (lookups.containsKey("transportId")) {
            requireSource("basic:transport", "basicTransport", "name");
            var result = new HashMap<String, Long>();
            var query = basicTransport.lambdaQuery()
                    .select(BasicTransportEntity::getId, BasicTransportEntity::getName)
                    .in(BasicTransportEntity::getName, lookups.get("transportId"))
                    .eq(BasicTransportEntity::getDisabledFlag, false);
            query.list()
                    .forEach(v -> add(result, v.getName(), v.getId()));
            sources.put("transportId", result);
        }
        if (lookups.containsKey("deliveryCompanyId")) {
            requireSource("basic:deliverycompany", "basicDeliveryCompany", "name");
            var result = new HashMap<String, Long>();
            var query = basicDeliveryCompany.lambdaQuery()
                    .select(BasicDeliveryCompanyEntity::getId, BasicDeliveryCompanyEntity::getName)
                    .in(BasicDeliveryCompanyEntity::getName, lookups.get("deliveryCompanyId"))
                    .eq(BasicDeliveryCompanyEntity::getDisabledFlag, false);
            query.list()
                    .forEach(v -> add(result, v.getName(), v.getId()));
            sources.put("deliveryCompanyId", result);
        }
        if (lookups.containsKey("covenantId")) {
            requireSource("basic:covenant", "basicCovenant", "name", "covenantType");
            var result = new HashMap<String, Long>();
            var query = basicCovenant.lambdaQuery()
                    .select(BasicCovenantEntity::getId, BasicCovenantEntity::getName)
                    .in(BasicCovenantEntity::getName, lookups.get("covenantId"))
                    .eq(BasicCovenantEntity::getCovenantType, OrderKind.current().title)
                    .eq(BasicCovenantEntity::getDisabledFlag, false);
            query.list()
                    .forEach(v -> add(result, v.getName(), v.getId()));
            sources.put("covenantId", result);
        }
        if (lookups.containsKey("bankAccountId")) {
            requireSource("basic:bankaccount", "basicBankAccount", "name");
            var result = new HashMap<String, Long>();
            var query = basicBankAccount.lambdaQuery()
                    .select(BasicBankAccountEntity::getId, BasicBankAccountEntity::getName)
                    .in(BasicBankAccountEntity::getName, lookups.get("bankAccountId"))
                    .eq(BasicBankAccountEntity::getDisabledFlag, false);
            query.list()
                    .forEach(v -> add(result, v.getName(), v.getId()));
            sources.put("bankAccountId", result);
        }
        if (lookups.containsKey("standardId")) {
            requireSource("product:standard", "productStandard", "standard");
            var result = new HashMap<String, Long>();
            var query = productStandard.lambdaQuery()
                    .select(ProductStandardEntity::getId, ProductStandardEntity::getStandard)
                    .in(ProductStandardEntity::getStandard, lookups.get("standardId"))
                    .eq(ProductStandardEntity::getDisabledFlag, false);
            query.list()
                    .forEach(v -> add(result, v.getStandard(), v.getId()));
            sources.put("standardId", result);
        }
        if (lookups.containsKey("supplierAddressId") && lookups.containsKey("partyId")) {
            requireSource("partner:supplieraddress", "partnerSupplierAddress", "linkAddress", "supplierId");
            var result = new HashMap<String, Long>();
            var parties = sources.get("partyId");
            var owners = lookups.get("partyId").stream().map(parties::get).filter(id -> id != null && id > 0).collect(Collectors.toSet());
            if (owners.isEmpty()) owners = Set.of(-1L);
            var query = partnerSupplierAddress.lambdaQuery()
                    .select(PartnerSupplierAddressEntity::getId, PartnerSupplierAddressEntity::getLinkAddress, PartnerSupplierAddressEntity::getSupplierId)
                    .in(PartnerSupplierAddressEntity::getLinkAddress, lookups.get("supplierAddressId"))
                    .in(PartnerSupplierAddressEntity::getSupplierId, owners)
                    .eq(PartnerSupplierAddressEntity::getDisabledFlag, false);
            query.list()
                    .forEach(v -> add(result, v.getSupplierId() + ":" + v.getLinkAddress(), v.getId()));
            sources.put("supplierAddressId", result);
        }
        if (lookups.containsKey("brandId")) {
            requireSource("product:brand", "productBrand", "name");
            var result = new HashMap<String, Long>();
            var query = productBrand.lambdaQuery()
                    .select(ProductBrandEntity::getId, ProductBrandEntity::getName)
                    .in(ProductBrandEntity::getName, lookups.get("brandId"))
                    .eq(ProductBrandEntity::getDisabledFlag, false);
            scopes.query(query, DataScopeTypeEnum.PRODUCT_BRAND, ProductBrandEntity::getDepartmentId).list()
                    .forEach(v -> add(result, v.getName(), v.getId()));
            sources.put("brandId", result);
        }
        if (lookups.containsKey("currencyId")) {
            requireSource("basic:currency", "basicCurrency", "name", "code");
            var result = new HashMap<String, Long>();
            basicCurrency.importOptions().forEach(v -> {
                add(result, v.getLabel(), v.getValue());
                add(result, StringUtils.substringAfter(v.getLabel(), " · "), v.getValue());
                add(result, StringUtils.substringBefore(v.getLabel(), " · "), v.getValue());
            });
            sources.put("currencyId", result);
        }
        if (lookups.containsKey("ownerId") || lookups.containsKey("salesmanId") || lookups.containsKey("merchandiserId")) {
            requireSource("system:user", "systemUser", "realName");
            var result = new HashMap<String, Long>();
            var usersInScope = users.queryOptions().stream().map(v -> v.getValue()).collect(Collectors.toSet());
            if (!usersInScope.isEmpty()) users.visibleNames(usersInScope).forEach((id, name) -> add(result, name, id));
            sources.put("ownerId", result);
            sources.put("salesmanId", result);
            sources.put("merchandiserId", result);
        }
        if (lookups.containsKey("factoryId")) {
            requireSource("partner:factory", "partnerFactory", "name", "code");
            var result = new HashMap<String, Long>();
            var matches = partners.lambdaQuery().select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getName)
                    .eq(PartnerArchiveEntity::getArchiveType, PartnerArchiveEnum.FACTORY_VALUE)
                    .eq(PartnerArchiveEntity::getStatus, PartnerArchiveEnum.STATUS_ENABLED)
                    .in(PartnerArchiveEntity::getName, lookups.get("factoryId")).list();
            if (!matches.isEmpty()) {
                var candidate = matches.stream().map(PartnerArchiveEntity::getId).collect(Collectors.toSet());
                var factories = partnerFactory.lambdaQuery().select(PartnerFactoryEntity::getId)
                        .in(PartnerFactoryEntity::getId, candidate).list().stream().map(PartnerFactoryEntity::getId).collect(Collectors.toSet());
                partnerSupplier.lambdaQuery().select(PartnerSupplierEntity::getId).in(PartnerSupplierEntity::getId, candidate).list()
                        .forEach(v -> factories.remove(v.getId()));
                matches.stream().filter(v -> factories.contains(v.getId())).forEach(v -> add(result, v.getName(), v.getId()));
            }
            sources.put("factoryId", result);
        }
        if (lookups.containsKey("periodName")) {
            // 授权不足或会话失效立即抛出无权异常终止导入，不降级为可编辑行错误
            RequestUtil.verifyCurrentSession();
            requireSource("aps:period", ApsPeriodEntity.RESOURCE, "name", "disabledFlag");
            requireSource("aps:workflow", ApsWorkflowEntity.RESOURCE, "orderType");
            if (apsPeriod == null) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "生产周期服务未就绪");
            }
            // 批量匹配当前用户有权、在数据范围内且已启用的大货周期（导入不触发按交期试算）
            Map<String, Long> matchedPeriods = apsPeriod.matchNames(lookups.get("periodName"));
            sources.put("periodName", matchedPeriods == null ? Map.of() : matchedPeriods);
        }
        return sources;
    }

    @Override
    protected void save(List<TradeOrderAddDTO> prepared) {
        Set<TradeOrderAddDTO> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        service.saveImported(prepared.stream().filter(seen::add).toList());
    }
}

package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeVO;
import com.diluxue.diplus.boot.module.business.aps.node.service.ApsNodeService;
import com.diluxue.diplus.boot.module.business.aps.period.domain.entity.ApsPeriodEntity;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodRowVO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodVO;
import com.diluxue.diplus.boot.module.business.aps.period.service.ApsPeriodService;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowRowVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.service.ApsWorkflowService;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.vo.BasicBankAccountVO;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.service.BasicBankAccountService;
import com.diluxue.diplus.boot.module.business.basic.company.domain.vo.BasicCompanyVO;
import com.diluxue.diplus.boot.module.business.basic.company.service.BasicCompanyService;
import com.diluxue.diplus.boot.module.business.basic.country.domain.vo.BasicCountryVO;
import com.diluxue.diplus.boot.module.business.basic.country.service.BasicCountryService;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.vo.BasicCovenantVO;
import com.diluxue.diplus.boot.module.business.basic.covenant.service.BasicCovenantService;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.vo.BasicCurrencyVO;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.vo.BasicDeliveryAddressVO;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.service.BasicDeliveryAddressService;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.vo.BasicDeliveryCategoryVO;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.service.BasicDeliveryCategoryService;
import com.diluxue.diplus.boot.module.business.basic.deliverycompany.domain.vo.BasicDeliveryCompanyVO;
import com.diluxue.diplus.boot.module.business.basic.deliverycompany.service.BasicDeliveryCompanyService;
import com.diluxue.diplus.boot.module.business.basic.location.domain.vo.BasicLocationVO;
import com.diluxue.diplus.boot.module.business.basic.location.service.BasicLocationService;
import com.diluxue.diplus.boot.module.business.basic.transport.domain.vo.BasicTransportVO;
import com.diluxue.diplus.boot.module.business.basic.transport.service.BasicTransportService;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo.BasicWarehouseVO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.BasicWarehouseService;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo.BasicWarehouseRuleVO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.BasicWarehouseRuleService;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerArchiveVO;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.material.category.domain.vo.MaterialCategoryVO;
import com.diluxue.diplus.boot.module.business.material.category.service.MaterialCategoryService;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlVO;
import com.diluxue.diplus.boot.module.business.material.control.service.MaterialOverageControlService;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.vo.MaterialConversionVO;
import com.diluxue.diplus.boot.module.business.material.conversion.service.MaterialConversionService;
import com.diluxue.diplus.boot.module.business.material.item.domain.vo.MaterialItemVO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderVO;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.TradeOrderService;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.category.domain.vo.PartnerFactoryCategoryVO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.vo.PartnerSupplierCategoryVO;
import com.diluxue.diplus.boot.module.business.partner.category.service.PartnerCategoryService;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryLineVO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryVO;
import com.diluxue.diplus.boot.module.business.partner.factory.service.PartnerFactoryService;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierAttachmentVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierPayTypeVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.service.PartnerSupplierService;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.vo.PartnerSupplierAddressVO;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.service.PartnerSupplierAddressService;
import com.diluxue.diplus.boot.module.business.process.category.domain.vo.ProcessCategoryVO;
import com.diluxue.diplus.boot.module.business.process.category.service.ProcessCategoryService;
import com.diluxue.diplus.boot.module.business.process.group.domain.vo.ProcessGroupVO;
import com.diluxue.diplus.boot.module.business.process.group.service.ProcessGroupService;
import com.diluxue.diplus.boot.module.business.process.operation.domain.vo.ProcessOperationVO;
import com.diluxue.diplus.boot.module.business.process.operation.service.ProcessOperationService;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceVO;
import com.diluxue.diplus.boot.module.business.process.outsource.service.ProcessOutsourceService;
import com.diluxue.diplus.boot.module.business.process.part.domain.vo.ProcessPartVO;
import com.diluxue.diplus.boot.module.business.process.part.service.ProcessPartService;
import com.diluxue.diplus.boot.module.business.product.brand.domain.vo.ProductBrandVO;
import com.diluxue.diplus.boot.module.business.product.brand.service.ProductBrandService;
import com.diluxue.diplus.boot.module.business.product.category.domain.vo.ProductCategoryVO;
import com.diluxue.diplus.boot.module.business.product.category.service.ProductCategoryService;
import com.diluxue.diplus.boot.module.business.product.color.domain.vo.ProductColorVO;
import com.diluxue.diplus.boot.module.business.product.color.service.ProductColorService;
import com.diluxue.diplus.boot.module.business.product.colorcategory.domain.vo.ProductColorCategoryVO;
import com.diluxue.diplus.boot.module.business.product.colorcategory.service.ProductColorCategoryService;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftCategoryVO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftVO;
import com.diluxue.diplus.boot.module.business.product.craft.service.ProductCraftCategoryService;
import com.diluxue.diplus.boot.module.business.product.craft.service.ProductCraftService;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemTechFields;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemTechService;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteDetailVO;
import com.diluxue.diplus.boot.module.business.product.route.service.ProductItemRouteService;
import com.diluxue.diplus.boot.module.business.product.size.domain.vo.ProductSizeVO;
import com.diluxue.diplus.boot.module.business.product.size.service.ProductSizeService;
import com.diluxue.diplus.boot.module.business.product.sizegroup.domain.vo.ProductSizeGroupVO;
import com.diluxue.diplus.boot.module.business.product.sizegroup.service.ProductSizeGroupService;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartCategoryVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.service.ProductSizePartCategoryService;
import com.diluxue.diplus.boot.module.business.product.sizepart.service.ProductSizePartService;
import com.diluxue.diplus.boot.module.business.product.standard.domain.vo.ProductStandardVO;
import com.diluxue.diplus.boot.module.business.product.standard.service.ProductStandardService;
import com.diluxue.diplus.boot.module.business.product.style.domain.vo.ProductStyleVO;
import com.diluxue.diplus.boot.module.business.product.style.service.ProductStyleService;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.vo.ProductSuitPartVO;
import com.diluxue.diplus.boot.module.business.product.suitpart.service.ProductSuitPartService;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.SupplyFields;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.business.product.size.domain.dto.query.ProductSizeQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.dto.query.PartnerSupplierAddressQueryDTO;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationFields;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceFields;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceService;
import com.diluxue.diplus.boot.module.business.task.service.OrderTaskService;
import com.diluxue.diplus.boot.module.business.finished.service.FinishedInspectionService;
import com.diluxue.diplus.boot.module.business.material.pricing.service.MaterialPricingService;
import com.diluxue.diplus.boot.module.business.quality.service.QualityPlanService;
import com.diluxue.diplus.boot.module.business.quality.service.QualityCriterionService;
import com.diluxue.diplus.boot.module.business.quality.constant.CriterionKind;
import com.diluxue.diplus.boot.module.business.quality.constant.PhysicalType;
import com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityCriterionVO;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.vo.TradeFeeVO;
import com.diluxue.diplus.boot.module.business.task.domain.vo.OrderTaskVO;
import com.diluxue.diplus.boot.module.business.finished.domain.vo.FinishedInspectionFields;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.vo.MaterialPricingVO;
import com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityPlanVO;
import com.diluxue.diplus.boot.module.business.mps.domain.vo.MpsFields;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.notice.domain.vo.NoticeFields;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeService;
import com.diluxue.diplus.boot.module.business.workday.domain.vo.WorkdayVO;
import com.diluxue.diplus.boot.module.business.workday.service.WorkdayService;
import com.diluxue.diplus.boot.module.business.sales.service.SalesService;
import com.diluxue.diplus.boot.module.business.sales.domain.vo.SalesFields;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockFields;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationAdjustmentService;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.sample.service.SampleKind;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService;
import com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleFields;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static com.diluxue.diplus.boot.module.system.design.PageDesignService.*;

/** 业务详情白名单。只复用原服务及其权限语义，禁止通过外部类名、表名或表达式读取数据。 */
@Component
@RequiredArgsConstructor
public class WebhookSources {
    private final BeanFactory beans;
    private final ObjectMapper json;
    private final FieldAccess access;

    /** 确定业务模块 -> 共表按资源匹配独立输出模型，单表匹配固定类型 -> 未登记的来源拒绝。 */
    static Class<?> model(PageModule module) {
        if (module==PageModule.salesOrder) return SalesFields.Edit.class;
        if (module==PageModule.orderTask) return OrderTaskVO.class;
        if (module==PageModule.finishedInspection) return FinishedInspectionFields.Edit.class;
        if (module==PageModule.materialPricing) return MaterialPricingVO.class;
        if (module==PageModule.qualityPlan) return QualityPlanVO.class;
        if (module==PageModule.qualityCriterion) return QualityCriterionVO.class;
        // 登记本地打印的授权显示模型。独立业务的通知目录和通用读取仍关闭。
        if (module==PageModule.financeTradeFee) return TradeFeeVO.class;
        if (module==PageModule.mpsOrder) return MpsFields.Edit.class;
        if (module==PageModule.noticeFabric) return NoticeFields.Fabric.class;
        if (module==PageModule.noticeAccessory) return NoticeFields.Accessory.class;
        if (module==PageModule.workday) return WorkdayVO.class;
        if (module.stock() != null || module.cooperation() != null || module.finance() != null) {
            // 共表单据的字段模型按授权资源精确对应，不能复用相邻单据的字段清单。
            Class<?> fields = module.finance() != null ? FinanceFields.class
                    : module.stock() != null ? StockFields.class : CooperationFields.class;
            for (Class<?> type : fields.getDeclaredClasses()) {
                var registration = type.getAnnotation(com.diluxue.diplus.base.common.permission.FieldResource.class);
                if (registration != null && module.name().equals(registration.value())) return type;
            }
        }
        if ("sample_document".equals(module.table)) {
            for (Class<?> type : SampleFields.class.getDeclaredClasses()) {
                if (type.getSimpleName().equalsIgnoreCase(module.kind)) return type;
            }
        }
        if (module.supply() != null && !module.projection()) {
            // 供应链原详情是 Map，目录取业务已注册的对应投影类。
            for (Class<?> type : SupplyFields.class.getDeclaredClasses()) {
                if (type.getSimpleName().equals(module.kind)) return type;
            }
        }
        return switch (module) {
            case productItem -> ProductItemVO.class;
            case materialItem, materialAccessory -> MaterialItemVO.class;
            case partnerSupplierCategory -> PartnerSupplierCategoryVO.class;
            case partnerFactoryCategory -> PartnerFactoryCategoryVO.class;
            case productionOrder, fabricPurchase, accessoryPurchase, fabricRequisition, accessoryRequisition -> TradeOrderVO.class;
            case basicBankAccount -> BasicBankAccountVO.class;
            case basicCompany -> BasicCompanyVO.class;
            case basicCountry -> BasicCountryVO.class;
            case basicCovenant -> BasicCovenantVO.class;
            case basicCurrency -> BasicCurrencyVO.class;
            case basicDeliveryAddress -> BasicDeliveryAddressVO.class;
            case basicDeliveryCategory -> BasicDeliveryCategoryVO.class;
            case basicDeliveryCompany -> BasicDeliveryCompanyVO.class;
            case basicLocation -> BasicLocationVO.class;
            case basicTransport -> BasicTransportVO.class;
            case basicWarehouseRule -> BasicWarehouseRuleVO.class;
            case basicWarehouse -> BasicWarehouseVO.class;
            case customer -> CustomerArchiveVO.class;
            case materialCategory -> MaterialCategoryVO.class;
            case materialControl -> MaterialOverageControlVO.class;
            case materialConversion -> MaterialConversionVO.class;
            case partnerFactory -> PartnerFactoryVO.class;
            case partnerSupplier -> PartnerSupplierVO.class;
            case partnerSupplierAddress -> PartnerSupplierAddressVO.class;
            case processCategory -> ProcessCategoryVO.class;
            case processGroup -> ProcessGroupVO.class;
            case processOperation -> ProcessOperationVO.class;
            case processOutsource -> ProcessOutsourceVO.class;
            case processPart -> ProcessPartVO.class;
            case productBrand -> ProductBrandVO.class;
            case productCategory -> ProductCategoryVO.class;
            case productColor -> ProductColorVO.class;
            case productColorCategory -> ProductColorCategoryVO.class;
            case productCraftCategory -> ProductCraftCategoryVO.class;
            case productCraft -> ProductCraftVO.class;
            case productItemRoute -> ProductItemRouteDetailVO.class;
            case productSize -> ProductSizeVO.class;
            case productSizeGroup -> ProductSizeGroupVO.class;
            case productSizePartCategory -> ProductSizePartCategoryVO.class;
            case productSizePart -> ProductSizePartVO.class;
            case productStandard -> ProductStandardVO.class;
            case productStyle -> ProductStyleVO.class;
            case productSuitPart -> ProductSuitPartVO.class;
            case apsNode -> ApsNodeVO.class;
            case apsWorkflow -> ApsWorkflowVO.class;
            case apsPeriod -> ApsPeriodVO.class;
            default -> throw new IllegalArgumentException("未注册的 Webhook 来源");
        };
    }

    /** 独立操作控制的明细，同时约束配置目录与真实快照。 */
    static Map<String, Class<?>> additional(PageModule module,FieldAccess access) {
        if (module == PageModule.productItem && allowed("productItem","query") && allowed("productItem","techQuery")) {
            Map<String,Class<?>> groups = new java.util.LinkedHashMap<>();
            groups.put("techConsumption", ProductItemTechFields.Consumption.class);
            groups.put("techPack", ProductItemTechFields.Pack.class);
            groups.put("techStandard", ProductItemTechFields.Standard.class);
            groups.put("techCustoms", ProductItemTechFields.Customs.class);
            groups.put("techPaper", ProductItemTechFields.Paper.class);
            groups.put("techPattern", ProductItemTechFields.Pattern.class);
            groups.put("techCustomer", ProductItemTechFields.Customer.class);
            groups.put("techWash", ProductItemTechFields.Wash.class);
            groups.put("techFee", ProductItemTechFields.Fee.class);
            groups.put("techGrade", ProductItemTechFields.Grade.class);
            groups.put("techFitting", ProductItemTechFields.Fitting.class);
            groups.put("techFill", ProductItemTechFields.Fill.class);
            groups.put("techBox", ProductItemTechFields.Box.class);
            groups.keySet().removeIf(section -> !ProductItemTechService.canViewGroup(access,
                    DetailColumn.technicalGroup(module.name(),section)));
            return groups;
        }
        if (module == PageModule.productSizeGroup && allowed("productSize","query") && access.canView("productSize","groupId")) {
            return Map.of("sizes", ProductSizeVO.class);
        }
        if (module == PageModule.partnerFactory && granted("partner:factory:lineQuery")) {
            return Map.of("lines", PartnerFactoryLineVO.class);
        }
        // 排产流程与周期子节点复用独立明细父组授权，绕过树形档案通用 children 私有键屏蔽。
        if (module == PageModule.apsWorkflow && access.canView(ApsWorkflowEntity.RESOURCE, "children")) {
            return Map.of("children", ApsWorkflowRowVO.Child.class);
        }
        if (module == PageModule.apsPeriod && access.canView(ApsPeriodEntity.RESOURCE, "children")) {
            return Map.of("children", ApsPeriodRowVO.Child.class);
        }
        if (module != PageModule.partnerSupplier) return Map.of();
        // 附件列表仅暴露已授权业务元数据，不读取存储键。
        Map<String, Class<?>> child = new java.util.LinkedHashMap<>();
        if (allowed("partnerSupplierAddress","query") && allowed("partnerSupplier","query")
                && access.canView("partnerSupplierAddress","supplierId") && access.canView("partnerSupplier","name")) {
            child.put("addresses",PartnerSupplierAddressVO.class);
        }
        if (granted("partner:supplier:payTypeQuery")) child.put("payTypes", PartnerSupplierPayTypeVO.class);
        if (granted("partner:supplier:attachmentQuery") && granted("partner:supplier:attachmentList")) {
            child.put("attachments", PartnerSupplierAttachmentVO.class);
        }
        return child;
    }

    /** 只读映射涉及的技术分组。技术服务重查款号及用料权限，明细动态列仍由页面授权目录校验。 */
    Object withTechnicalRows(ProductItemVO product, Long id, Set<String> paths) {
        if (product == null) return null;
        ObjectNode output = null;
        for (String section : DetailColumn.sections("productItem").keySet()) {
            String group = DetailColumn.technicalGroup("productItem",section);
            String status = section + "ApprovedFlag";
            if (group == null || !paths.contains(section) && !paths.contains(status)) continue;
            require(allowed("productItem","query") && allowed("productItem","techQuery"));
            if (output == null) output = json.valueToTree(product);
            String prefix = section + ".";
            Set<String> attributes = paths.stream().filter(path -> path.startsWith(prefix))
                    .map(path -> path.substring(prefix.length())).filter(key -> !key.startsWith("rowExtensions."))
                    .map(key -> "pictureFile".equals(key) ? "picture" : key).collect(java.util.stream.Collectors.toSet());
            var detail = beans.getBean(ProductItemTechService.class).queryWebhook(id,group,attributes);
            require(detail != null && detail.getRows() != null);
            if (paths.contains(status)) {
                require(detail.getApprovedFlag()!=null);
                output.put(status,detail.getApprovedFlag());
            }
            if (paths.contains(prefix+"pictureFile")) {
                for (var row : detail.getRows()) require(row.getPicture()==null || row.getPicture().isBlank()
                        || row.getPictureFile()!=null);
            }
            output.set(section,json.valueToTree(detail.getRows()));
        }
        return output == null ? product : output;
    }

    /** 核对模块权限 -> 原服务重读主记录及明细 -> 在请求上下文中裁剪后拼接可见的扩展值。 */
    public Object load(String resource, Long id, Set<String> paths) {
        // 按枚举固定来源，禁止通过其他控制器的订单身份读取共享业务表。
        PageModule module = PageModule.valueOf(resource);
        require(!module.projection() && !module.original() && granted(module.queryPermission()));
        // 业务服务同样依赖页面设计，按请求延迟获取以避免启动时循环注入。
        Object detail = read(module, id, paths);
        require(detail != null);
        ObjectNode output = json.valueToTree(detail);
        if (module == PageModule.productItemRoute) {
            // 款工艺路线的详情会为空白款生成临时表头，只有已落库且可见的表头允许投递。
            var persisted=beans.getBean(PageRecords.class).list(module,null,null,1,1,List.of(id));
            require(persisted.rows().size()==1 && id.equals(persisted.rows().getFirst().getId()));
            require(output.hasNonNull("header") && output.path("itemId").asText().equals(id.toString()));
            output.put("id",id.toString());
        }
        require(id.toString().equals(output.path("id").asText()));
        // 使用动态字段服务校验可见列；绝不接受浏览器回传的扩展值。
        if (!(detail instanceof PageDesignService.Row) && !output.has("extensions")) {
            PageRecords.Entry entry = new PageRecords.Entry();
            entry.setId(id);
            beans.getBean(PageDesignService.class).fill(resource,List.of(entry));
            output.set("extensions",json.valueToTree(entry.getExtensions()));
        }
        for (String section : additional(module,access).keySet()) {
            Object rows = switch (section) {
                case "sizes" -> {
                    // 组内尺码仍由原查询同时核对组与子行的范围。
                    ProductSizeQueryDTO filter = new ProductSizeQueryDTO();
                    filter.setGroupId(id);
                    yield beans.getBean(ProductSizeService.class).queryList(filter);
                }
                case "addresses" -> addresses(id);
                case "lines" -> beans.getBean(PartnerFactoryService.class).queryLines(id);
                case "payTypes" -> beans.getBean(PartnerSupplierService.class).queryPayTypes(id);
                case "attachments" -> beans.getBean(PartnerSupplierService.class).queryAttachments(id);
                case "children" -> detail instanceof ApsWorkflowVO wf
                        ? (wf.getChildren() == null ? List.of() : wf.getChildren())
                        : detail instanceof ApsPeriodVO period
                        ? (period.getChildren() == null ? List.of() : period.getChildren())
                        : List.of();
                default -> throw new IllegalArgumentException("未注册的明细");
            };
            output.set(section,json.valueToTree(rows));
        }
        return output;
    }

    /** 按原供应商地址筛选读取可见地址，拒绝分页期间发生归属变化的结果。 */
    private List<PartnerSupplierAddressVO> addresses(Long supplierId) {
        PartnerSupplierAddressQueryDTO query = new PartnerSupplierAddressQueryDTO();
        query.setSupplierId(supplierId);
        query.setPageSize(200L);
        List<PartnerSupplierAddressVO> result = new ArrayList<>();
        for (long page=1; ; page++) {
            query.setPageNum(page);
            var batch = beans.getBean(PartnerSupplierAddressService.class).queryPage(query);
            for (var row : batch.getList()) {
                require(supplierId.equals(row.getSupplierId()));
                result.add(row);
            }
            if (page >= batch.getPages()) {
                check(result.size()==batch.getTotal() && result.stream().map(PartnerSupplierAddressVO::getId)
                        .distinct().count()==result.size(),"供应商地址已变动，请重新选择");
                return result;
            }
        }
    }

    /** 历史读取只复用原单授权检查，不触发外发，不返回来源数据。 */
    void verifyHistory(PageModule module, Long id, Set<String> sections) {
        if (module.stock() != null || module.cooperation() != null || module.finance() != null
                || module.notice() != null || module.supply() != null || "sample_document".equals(module.table)
                || "trade_order".equals(module.table) || module == PageModule.salesOrder
                || module == PageModule.finishedInspection || module == PageModule.mpsOrder
                || module == PageModule.partnerSupplierAddress || module == PageModule.basicWarehouseRule) {
            require(read(module, id, sections) != null);
        }
    }

    /** 按白名单分派原业务服务 -> 共表按单据类型复核权限及来源，其他页面按原服务读取 -> 返回授权详情。 */
    private Object read(PageModule module, Long id, Set<String> paths) {
        // 销售单按当前身份复核来源，禁止使用客户端提供的行内容。
        if (module==PageModule.salesOrder) return beans.getBean(SalesService.class).snapshot(id);
        // 责任人可办理本人的任务，不扩大对外发送范围。
        if (module==PageModule.orderTask) {
            var tasks=beans.getBean(OrderTaskService.class);
            require(tasks.extensionIds(List.of(id)).contains(id));
            var task=tasks.detail(id);
            if (paths.contains("assigneeId") || paths.contains("assigneeName")) require(task.getAssigneeId()!=null);
            return task;
        }
        if (module==PageModule.finishedInspection) return beans.getBean(FinishedInspectionService.class).webhook(id,paths);
        if (module==PageModule.materialPricing) {
            var pricing=beans.getBean(MaterialPricingService.class);
            // 仅按已映射分组加载报价分项，普通定价单不要求分项权限。
            return paths.stream().anyMatch(key -> key.equals("parts") || key.startsWith("parts."))
                    ? pricing.partDocument(id,"parts",false) : pricing.queryDetail(id);
        }
        if (module==PageModule.qualityPlan) return beans.getBean(QualityPlanService.class).detail(id);
        // 检验项目仅用于本地打印。字段与关联名称由详情服务投影，不额外查询其他上级。
        if (module==PageModule.qualityCriterion) {
            require(granted(module.prefix+"print"));
            var criterion=beans.getBean(QualityCriterionService.class).detail(id);
            if (criterion.getKind()!=null) criterion.setKind(CriterionKind.valueOf(criterion.getKind()).getDesc());
            if (criterion.getPhysicalType()!=null) criterion.setPhysicalType(PhysicalType.valueOf(criterion.getPhysicalType()).getDesc());
            return criterion;
        }
        // 使用授权裁剪的真实业务详情，禁止凭客户端来源键拼装外发内容。
        if (module==PageModule.mpsOrder) return beans.getBean(MpsService.class).webhook(id,paths);
        if (module.notice()!=null) return beans.getBean(NoticeService.class).webhook(module.notice(),id);
        if (module==PageModule.workday) return beans.getBean(WorkdayService.class).webhook(id);
        if (module.finance() != null) {
            // 会计科目、往来单位、币种和资金账户须重新按当前身份核验。
            return beans.getBean(FinanceService.class).snapshot(module.finance(), id);
        }
        if (module.stock() != null) {
            // 逐单复核部门、调出和调入仓库、批次来源；明细仅取已保存的授权行。
            return beans.getBean(StockService.class).webhook(module.stock(), id, paths);
        }
        if (module.cooperation() != null) {
            // 使用业务授权快照，复核来源、仓库及关联记录，禁止直接发送前端传值。
            var data = beans.getBean(CooperationService.class).webhook(module.cooperation(), id);
            if (module.cooperation().bom() && paths.stream().anyMatch(key ->
                    DetailColumn.adjustment(key.contains(".") ? key.substring(0,key.indexOf('.')) : key))) {
                var output = new java.util.LinkedHashMap<>(data);
                output.putAll(beans.getBean(CooperationAdjustmentService.class).webhook(module.cooperation(), id, paths));
                return output;
            }
            return data;
        }
        if ("sample_document".equals(module.table)) {
            // 样衣对工资、行金额、来源范围另有约束，必须使用严格投影。
            SampleKind kind = SampleKind.valueOf(module.kind);
            require(kind.resource.equals(module.name()));
            var samples=beans.getBean(SampleService.class);
            if (kind==SampleKind.loan && paths.stream().anyMatch(key -> key.equals("returns") || key.startsWith("returns."))) {
                return samples.returnSnapshot(id);
            }
            return samples.snapshot(kind,id);
        }
        if (module.supply() != null) return beans.getBean(SupplyService.class).webhookSnapshot(module.supply(), id, paths);
        return switch (module) {
            case partnerSupplierCategory, partnerFactoryCategory -> beans.getBean(PartnerCategoryService.class)
                    .queryTree(module == PageModule.partnerSupplierCategory ? PartnerArchiveEnum.SUPPLIER : PartnerArchiveEnum.FACTORY)
                    .stream().filter(row -> id.equals(row.getId())).findFirst().orElse(null);
            case productionOrder, fabricPurchase, accessoryPurchase, fabricRequisition, accessoryRequisition -> {
                require(OrderKind.current() == OrderKind.valueOf(module.kind));
                yield beans.getBean(TradeOrderService.class).queryDetail(id);
            }
            case basicBankAccount -> beans.getBean(BasicBankAccountService.class).queryDetail(id);
            case basicCompany -> beans.getBean(BasicCompanyService.class).queryDetail(id);
            case basicCountry -> beans.getBean(BasicCountryService.class).queryDetail(id);
            case basicCovenant -> beans.getBean(BasicCovenantService.class).queryDetail(id);
            case basicCurrency -> beans.getBean(BasicCurrencyService.class).queryDetail(id);
            case basicDeliveryAddress -> beans.getBean(BasicDeliveryAddressService.class).queryDetail(id);
            case basicDeliveryCategory -> beans.getBean(BasicDeliveryCategoryService.class).queryDetail(id);
            case basicDeliveryCompany -> beans.getBean(BasicDeliveryCompanyService.class).queryDetail(id);
            case basicLocation -> beans.getBean(BasicLocationService.class).queryDetail(id);
            case basicTransport -> beans.getBean(BasicTransportService.class).queryDetail(id);
            case basicWarehouseRule -> beans.getBean(BasicWarehouseRuleService.class).webhook(id, paths);
            case basicWarehouse -> beans.getBean(BasicWarehouseService.class).queryDetail(id);
            case customer -> beans.getBean(CustomerArchiveService.class).queryWebhook(id,paths);
            case materialCategory -> beans.getBean(MaterialCategoryService.class).queryDetail(id);
            case materialControl -> beans.getBean(MaterialOverageControlService.class).queryDetail(id);
            case materialConversion -> beans.getBean(MaterialConversionService.class).queryDetail(id);
            case partnerFactory -> beans.getBean(PartnerFactoryService.class).queryDetail(id);
            case partnerSupplier -> beans.getBean(PartnerSupplierService.class).queryDetail(id);
            case partnerSupplierAddress -> beans.getBean(PartnerSupplierAddressService.class).queryDetail(id);
            case processCategory -> beans.getBean(ProcessCategoryService.class).queryDetail(id);
            case processGroup -> beans.getBean(ProcessGroupService.class).queryDetail(id);
            case processOperation -> beans.getBean(ProcessOperationService.class).queryDetail(id);
            case processOutsource -> beans.getBean(ProcessOutsourceService.class).queryDetail(id);
            case processPart -> beans.getBean(ProcessPartService.class).queryDetail(id);
            case productBrand -> beans.getBean(ProductBrandService.class).queryDetail(id);
            case productCategory -> beans.getBean(ProductCategoryService.class).queryDetail(id);
            case productColor -> beans.getBean(ProductColorService.class).queryDetail(id);
            case productColorCategory -> beans.getBean(ProductColorCategoryService.class).queryDetail(id);
            case productCraftCategory -> beans.getBean(ProductCraftCategoryService.class).queryDetail(id);
            case productCraft -> beans.getBean(ProductCraftService.class).queryDetail(id);
            case productItemRoute -> beans.getBean(ProductItemRouteService.class).queryDetail(id);
            case productSize -> beans.getBean(ProductSizeService.class).queryDetail(id);
            case productSizeGroup -> beans.getBean(ProductSizeGroupService.class).queryDetail(id);
            case productSizePartCategory -> beans.getBean(ProductSizePartCategoryService.class).queryDetail(id);
            case productSizePart -> beans.getBean(ProductSizePartService.class).queryDetail(id);
            case productStandard -> beans.getBean(ProductStandardService.class).queryDetail(id);
            case productStyle -> beans.getBean(ProductStyleService.class).queryDetail(id);
            case productSuitPart -> beans.getBean(ProductSuitPartService.class).queryDetail(id);
            case apsNode -> beans.getBean(ApsNodeService.class).queryDetail(id);
            case apsWorkflow -> readApsWorkflow(id, paths);
            case apsPeriod -> readApsPeriod(id, paths);
            default -> throw new IllegalArgumentException("未注册的 Webhook 来源");
        };
    }

    /**
     * 按映射路径读取生产流程已保存主档及明细；映射触及推算或子节点时按同版本补齐持久化工作簿明细。
     *
     * @param id    生产流程主键 ID
     * @param paths 本次 Webhook 模板实际映射的数据路径集合
     * @return 当前用户授权可见的生产流程视图
     */
    private ApsWorkflowVO readApsWorkflow(Long id, Set<String> paths) {
        ApsWorkflowService service = beans.getBean(ApsWorkflowService.class);
        ApsWorkflowVO detail = service.queryDetail(id);
        if (detail != null && matchesAnySection(paths, "calculations", "terms", "children")) {
            // 推算目标、参与项与独立子节点分组统一从持久化工作簿读取，并核对父版本防并发漂移。
            ApsWorkflowVO workbook = service.queryWorkbookDetail(id);
            check(workbook != null && Objects.equals(detail.getVersion(), workbook.getVersion()),
                    "生产流程已变更，请刷新后重试");
            detail.setRows(workbook.getRows());
            detail.setChildren(workbook.getChildren());
            detail.setCalculations(workbook.getCalculations());
            detail.setTerms(workbook.getTerms());
        }
        return detail;
    }

    /**
     * 按映射路径读取生产周期已保存主档及明细；映射触及周期行或子节点时仅取已落库持久化记录并核对版本。
     *
     * @param id    生产周期主键 ID
     * @param paths 本次 Webhook 模板实际映射的数据路径集合
     * @return 当前用户授权可见的生产周期视图
     */
    private ApsPeriodVO readApsPeriod(Long id, Set<String> paths) {
        ApsPeriodService service = beans.getBean(ApsPeriodService.class);
        ApsPeriodVO detail = service.queryDetail(id);
        if (detail != null && matchesAnySection(paths, "rows", "children")) {
            // 仅投递已落库且具备稳定行键的周期明细与子节点，过滤尚未保存的待填写行。
            ApsPeriodVO workbook = service.queryWorkbookDetail(id);
            check(workbook != null && Objects.equals(detail.getVersion(), workbook.getVersion()),
                    "生产周期已变更，请刷新后重试");
            detail.setWorkflowVersion(workbook.getWorkflowVersion());
            detail.setRows(workbook.getRows());
            detail.setChildren(workbook.getChildren());
        }
        return detail;
    }

    /** 判断本次映射路径是否触及任一目标明细分组。 */
    private static boolean matchesAnySection(Set<String> paths, String... sections) {
        if (paths == null) {
            return true;
        }
        for (String path : paths) {
            for (String section : sections) {
                if (section.equals(path) || path.startsWith(section + ".")) {
                    return true;
                }
            }
        }
        return false;
    }
}

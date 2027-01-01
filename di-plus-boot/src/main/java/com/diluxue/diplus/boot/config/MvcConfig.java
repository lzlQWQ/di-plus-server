package com.diluxue.diplus.boot.config;

import com.diluxue.diplus.boot.module.business.personnel.domain.dto.EmployeeGradeDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.EmployeeGradeVO;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.EmployeeGradeExcelVO;
import com.diluxue.diplus.boot.module.business.personnel.grade.domain.dto.PersonnelGradeAddDTO;
import com.diluxue.diplus.boot.module.business.personnel.grade.domain.dto.PersonnelGradeUpdateDTO;
import com.diluxue.diplus.boot.module.business.personnel.grade.domain.vo.PersonnelGradeVO;
import com.diluxue.diplus.boot.module.business.personnel.grade.domain.vo.PersonnelGradeExcelVO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.EmployeeSkillDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.EmployeeSkillExcelVO;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.EmployeeSkillVO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordActionDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordAddDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordEditDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordUpdateDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.vo.ExternalRecordCreation;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.vo.ExternalRecordLineVO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.vo.ExternalRecordVO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.dto.ApsNodeAddDTO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.dto.ApsNodeUpdateDTO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeExcelVO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeVO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.ApsPeriodAddDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.ApsPeriodUpdateDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodExcelVO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodRowVO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.ApsWorkflowAddDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.ApsWorkflowUpdateDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowCalculationVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowExcelVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowRowVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowVO;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationFields;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.OutsideVO;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.OutsideExcelVO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseRuleAddDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseRuleUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo.BasicWarehouseRuleVO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo.BasicWarehouseRuleExcelVO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.SupplyFields;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockFields;
import com.diluxue.diplus.boot.module.business.sales.domain.vo.SalesFields;
import com.diluxue.diplus.boot.module.business.cost.domain.dto.MpsCostClosureDTO;
import com.diluxue.diplus.boot.module.business.cost.domain.vo.MpsCostClosureVO;
import com.diluxue.diplus.boot.module.business.cost.domain.vo.MpsCostExcelVO;
import com.diluxue.diplus.boot.module.business.cost.domain.vo.MpsCostLineVO;
import com.diluxue.diplus.boot.module.business.cost.domain.vo.MpsCostVO;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceFields;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceLedgerExcelVO;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceLedgerVO;
import com.diluxue.diplus.boot.module.business.finished.domain.vo.FinishedInspectionFields;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.dto.MaterialPricingAddDTO;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.dto.MaterialPricingUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.vo.MaterialPricingVO;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.vo.MaterialPricingExcelVO;
import com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityPlanVO;
import com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityPlanExcelVO;
import com.diluxue.diplus.boot.module.business.task.domain.dto.OrderTaskAddDTO;
import com.diluxue.diplus.boot.module.business.task.domain.dto.OrderTaskUpdateDTO;
import com.diluxue.diplus.boot.module.business.task.domain.vo.OrderTaskVO;
import com.diluxue.diplus.boot.module.business.task.domain.vo.OrderTaskExcelVO;
import com.diluxue.diplus.boot.module.business.mps.domain.vo.MpsFields;
import com.diluxue.diplus.boot.module.business.mps.domain.vo.MpsVO;
import com.diluxue.diplus.boot.module.business.notice.domain.vo.NoticeFields;
import com.diluxue.diplus.boot.module.business.progress.domain.vo.PurchaseProgressExcelVO;
import com.diluxue.diplus.boot.module.business.progress.domain.vo.PurchaseProgressVO;
import com.diluxue.diplus.boot.module.business.progress.domain.vo.PurchaseTraceVO;
import com.diluxue.diplus.boot.module.business.schedule.domain.vo.ScheduleCapacityVO;
import com.diluxue.diplus.boot.module.business.schedule.domain.vo.ScheduleExcelVO;
import com.diluxue.diplus.boot.module.business.srm.review.domain.dto.SrmReviewRetryDTO;
import com.diluxue.diplus.boot.module.business.stock.incoming.domain.dto.IncomingAddDTO;
import java.util.Map;
import java.util.Set;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackExcelVO;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackMaterialVO;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMaterialMonthExcelVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMaterialMonthVO;
import com.diluxue.diplus.boot.module.business.workday.domain.vo.WorkdayExcelVO;
import com.diluxue.diplus.boot.module.business.workday.domain.vo.WorkdayVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMonthVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMonthExcelVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductBarcodeVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductBarcodeExcelVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBarcodeAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBarcodeUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductPriceVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductPriceExcelVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductPriceAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductPriceUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductCustomerPriceAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductCustomerPriceUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceExcelVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemTechFields;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportFields;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.vo.BasicCovenantExcelVO;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.vo.BasicBankAccountExcelVO;
import com.diluxue.diplus.boot.module.business.product.standard.domain.vo.ProductStandardExcelVO;
import com.diluxue.diplus.boot.module.business.basic.transport.domain.vo.BasicTransportExcelVO;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.vo.BasicDeliveryAddressExcelVO;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.vo.BasicDeliveryCategoryExcelVO;
import com.diluxue.diplus.boot.module.business.basic.deliverycompany.domain.vo.BasicDeliveryCompanyExcelVO;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.vo.PartnerSupplierAddressExcelVO;
import com.diluxue.diplus.boot.module.business.basic.company.domain.vo.BasicCompanyExcelVO;
import com.diluxue.diplus.boot.module.business.basic.country.domain.vo.BasicCountryExcelVO;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.vo.BasicCurrencyExcelVO;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialItemParts;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemExcelVO;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.domain.vo.MaterialItemExcelVO;
import com.diluxue.diplus.boot.module.support.bizno.domain.vo.BizNoVO;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.config.SwaggerConfig;
import com.diluxue.diplus.boot.interceptor.AuthInterceptor;
import com.diluxue.diplus.boot.interceptor.PageSizeInterceptor;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerArchiveAddDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerArchiveUpdateDTO;
import com.diluxue.diplus.boot.module.system.openapi.OpenFields;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerArchiveVO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerAddressVO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerExcelVO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerLogVO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerTranslationExcelVO;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.vo.ProcessCategoryLogVO;
import com.diluxue.diplus.boot.module.business.process.category.domain.vo.ProcessCategoryVO;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.ProcessGroupAddDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.ProcessGroupUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.vo.ProcessGroupExcelVO;
import com.diluxue.diplus.boot.module.business.process.group.domain.vo.ProcessGroupLogVO;
import com.diluxue.diplus.boot.module.business.process.group.domain.vo.ProcessGroupVO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationAddDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.vo.ProcessOperationExcelVO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.vo.ProcessOperationLogVO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.vo.ProcessOperationPartItemVO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.vo.ProcessOperationVO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.ProcessOutsourceAddDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.ProcessOutsourceUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceExcelVO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceLogVO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceVO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartAddDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.vo.ProcessPartExcelVO;
import com.diluxue.diplus.boot.module.business.process.part.domain.vo.ProcessPartLogVO;
import com.diluxue.diplus.boot.module.business.process.part.domain.vo.ProcessPartVO;
import com.diluxue.diplus.boot.module.business.material.category.domain.dto.MaterialCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.dto.BasicCurrencyAddDTO;
import com.diluxue.diplus.boot.module.business.basic.country.domain.dto.BasicCountryAddDTO;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.dto.BasicCovenantAddDTO;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.dto.BasicBankAccountAddDTO;
import com.diluxue.diplus.boot.module.business.product.standard.domain.dto.ProductStandardAddDTO;
import com.diluxue.diplus.boot.module.business.basic.transport.domain.dto.BasicTransportAddDTO;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.dto.BasicDeliveryAddressAddDTO;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.dto.BasicDeliveryCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.basic.deliverycompany.domain.dto.BasicDeliveryCompanyAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.dto.PartnerSupplierAddressAddDTO;
import com.diluxue.diplus.boot.module.business.basic.company.domain.dto.BasicCompanyAddDTO;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.dto.MaterialConversionAddDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemAddDTO;
import com.diluxue.diplus.boot.module.business.partner.account.domain.dto.PartnerAccountAddDTO;
import com.diluxue.diplus.boot.module.business.partner.account.domain.dto.PartnerAccountUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.account.domain.vo.PartnerAccountVO;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerLogVO;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.dto.PartnerBankAddDTO;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.dto.PartnerBankUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.vo.PartnerBankVO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerFactoryCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerFactoryCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerSupplierCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.dto.PartnerSupplierCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.vo.PartnerFactoryCategoryVO;
import com.diluxue.diplus.boot.module.business.partner.category.domain.vo.PartnerSupplierCategoryVO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryAddDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryLineAddDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryLineUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryTypeAddDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryTypeUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryExcelVO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryLineVO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryTypeVO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierExternalAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierExternalUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierAttachmentAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierAttachmentUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierPayTypeAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierPayTypeUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.PartnerSupplierUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierAttachmentVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierExcelVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierPayTypeVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierVO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerTranslationExcelVO;
import com.diluxue.diplus.boot.module.business.product.brand.domain.dto.ProductBrandAddDTO;
import com.diluxue.diplus.boot.module.business.material.category.domain.dto.MaterialCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.dto.BasicCurrencyUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.country.domain.dto.BasicCountryUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.dto.BasicCovenantUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.dto.BasicBankAccountUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.standard.domain.dto.ProductStandardUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.transport.domain.dto.BasicTransportUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.dto.BasicDeliveryAddressUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.dto.BasicDeliveryCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.deliverycompany.domain.dto.BasicDeliveryCompanyUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.dto.PartnerSupplierAddressUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.company.domain.dto.BasicCompanyUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.dto.MaterialConversionUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.brand.domain.dto.ProductBrandUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.category.domain.vo.MaterialCategoryVO;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.vo.BasicCurrencyVO;
import com.diluxue.diplus.boot.module.business.basic.country.domain.vo.BasicCountryVO;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.vo.BasicCovenantVO;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.vo.BasicBankAccountVO;
import com.diluxue.diplus.boot.module.business.product.standard.domain.vo.ProductStandardVO;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.basic.transport.domain.vo.BasicTransportVO;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.vo.BasicDeliveryAddressVO;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.vo.BasicDeliveryCategoryVO;
import com.diluxue.diplus.boot.module.business.basic.deliverycompany.domain.vo.BasicDeliveryCompanyVO;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.vo.PartnerSupplierAddressVO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo.BasicWarehouseVO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo.BasicWarehouseExcelVO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseAddDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.location.domain.vo.BasicLocationVO;
import com.diluxue.diplus.boot.module.business.basic.location.domain.vo.BasicLocationExcelVO;
import com.diluxue.diplus.boot.module.business.basic.location.domain.dto.BasicLocationAddDTO;
import com.diluxue.diplus.boot.module.business.basic.location.domain.dto.BasicLocationUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.company.domain.vo.BasicCompanyVO;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.vo.MaterialConversionVO;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlExcelVO;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlLogVO;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlSupplierVO;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlVO;
import com.diluxue.diplus.boot.module.business.material.item.domain.vo.MaterialItemVO;
import com.diluxue.diplus.boot.module.business.product.brand.domain.vo.ProductBrandVO;
import com.diluxue.diplus.boot.module.business.product.category.domain.dto.ProductCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.product.category.domain.dto.ProductCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.category.domain.vo.ProductCategoryVO;
import com.diluxue.diplus.boot.module.business.product.color.domain.dto.ProductColorAddDTO;
import com.diluxue.diplus.boot.module.business.product.color.domain.dto.ProductColorUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.color.domain.vo.ProductColorVO;
import com.diluxue.diplus.boot.module.business.product.colorcategory.domain.dto.ProductColorCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.product.colorcategory.domain.dto.ProductColorCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.colorcategory.domain.vo.ProductColorCategoryVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemBrandVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemColorVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemCustomerVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemFactoryVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemAttachmentVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemImageVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemSizeVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductMaterialConfirmationVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetPartVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetSkuVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSkuVO;
import com.diluxue.diplus.boot.module.business.product.size.domain.dto.ProductSizeAddDTO;
import com.diluxue.diplus.boot.module.business.product.size.domain.dto.ProductSizeUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.size.domain.vo.ProductSizeVO;
import com.diluxue.diplus.boot.module.business.product.sizegroup.domain.dto.ProductSizeGroupAddDTO;
import com.diluxue.diplus.boot.module.business.product.sizegroup.domain.dto.ProductSizeGroupUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.sizegroup.domain.vo.ProductSizeGroupVO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftAddDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftCategoryLogVO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftCategoryVO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftExcelVO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftLogVO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartCategoryLogVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartCategoryVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartExcelVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartLogVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartMatrixVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartVO;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteDetailVO;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteHeaderVO;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteItemSummaryVO;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteLogVO;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteVO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto.ProductSuitPartAddDTO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto.ProductSuitPartUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.vo.ProductSuitPartExcelVO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.vo.ProductSuitPartLogVO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.vo.ProductSuitPartVO;
import com.diluxue.diplus.boot.module.business.product.style.domain.dto.ProductStyleAddDTO;
import com.diluxue.diplus.boot.module.business.product.style.domain.dto.ProductStyleUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.style.domain.vo.ProductStyleVO;
import com.diluxue.diplus.boot.module.system.department.domain.vo.DepartmentTreeVO;
import com.diluxue.diplus.boot.module.system.department.domain.vo.DepartmentVO;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleSelectedVO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserAddDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserUpdateDTO;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.vo.UserGroupMemberVO;
import jakarta.annotation.Resource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * web相关配置
 *
 * @author lzl
 * @date 2026-08-19
 */
@Configuration
public class MvcConfig implements WebMvcConfigurer {

    @Resource
    private AuthInterceptor authInterceptor;

    @Resource
    private PageSizeInterceptor pageSizeInterceptor;

    /**
     * 注册并启动校验全部接入字段级权限的业务模型类型，建立只读字段映射注册表。
     *
     * <p>执行流程：步骤一 -> 传入员工、产品与往来单位的展示、新增/编辑输入、关联展示及导出模型构造 FieldAccess（启动校验不通过立即阻断启动） ->
     * 步骤二 -> 将注册表绑定为静态默认实例供 ExcelUtil 与无参 JsonConfig 共享 -> 步骤三 -> 返回容器单例。</p>
     *
     * @return 启动校验通过的只读字段权限注册表
     */
    @Bean
    public static FieldAccess fieldAccess() {
        // 加工明细是采购专有来源，不随共用的明细模型复制到其他业务入口。
        var purchaseOnly = java.util.Set.of("processingLineId");
        // 建议供应商及超裁来源只跟随申购，生产订单也不得继承加工采购来源。
        var requisitionOnly = java.util.Set.of("suggestedSupplierId", "cuttingPlanId");
        var productionExcluded = java.util.Set.of("processingLineId", "suggestedSupplierId", "cuttingPlanId");
        // 复审和工厂财审时间只读，新增目录不存在这两列。申购和生产订单也不使用尾数自动结案及执行供方确认。
        var purchaseHeaderOnly = java.util.Set.of("autoCloseOddments", "recheckedAt", "factoryFinancedAt", "contractTitleId", "selectionConfirmed", "selectionReason");
        var purchaseCreateOnly = java.util.Set.of("autoCloseOddments", "contractTitleId", "selectionConfirmed", "selectionReason");
        // 统一登记用户、产品和往来单位领域主视图、输入契约、关联展示及受控导出模型，任何漏分类、别名冲突或只读写入均阻止启动。
        FieldAccess access = new FieldAccess(
                java.util.List.of(new FieldAccess.Variant("fabricPurchase", "accessoryPurchase", "辅料采购单",
                        () -> OrderKind.current() == OrderKind.ACCESSORY_PURCHASE),
                        new FieldAccess.Variant("fabricPurchaseCreate", "accessoryPurchaseCreate", "辅料采购单·新增",
                        () -> OrderKind.current() == OrderKind.ACCESSORY_PURCHASE),
                        new FieldAccess.Variant("fabricPurchaseLine", "accessoryPurchaseLine", "辅料采购单明细",
                        () -> OrderKind.current() == OrderKind.ACCESSORY_PURCHASE, requisitionOnly),
                        new FieldAccess.Variant("fabricPurchaseLineCreate", "accessoryPurchaseLineCreate", "辅料采购单明细·新增",
                        () -> OrderKind.current() == OrderKind.ACCESSORY_PURCHASE, requisitionOnly),
                        new FieldAccess.Variant("fabricPurchaseInstallment", "accessoryPurchaseInstallment", "辅料采购分期付款",
                        () -> OrderKind.current() == OrderKind.ACCESSORY_PURCHASE),
                        new FieldAccess.Variant("fabricPurchaseInstallmentCreate", "accessoryPurchaseInstallmentCreate", "辅料采购分期付款·新增",
                        () -> OrderKind.current() == OrderKind.ACCESSORY_PURCHASE),
                        new FieldAccess.Variant("fabricPurchaseExpense", "accessoryPurchaseExpense", "辅料采购其它费用",
                        () -> OrderKind.current() == OrderKind.ACCESSORY_PURCHASE),
                        new FieldAccess.Variant("fabricPurchaseExpenseCreate", "accessoryPurchaseExpenseCreate", "辅料采购其它费用·新增",
                        () -> OrderKind.current() == OrderKind.ACCESSORY_PURCHASE),
                        new FieldAccess.Variant("fabricPurchase", "fabricRequisition", "面料申购单",
                        () -> OrderKind.current() == OrderKind.FABRIC_REQUISITION, purchaseHeaderOnly),
                        new FieldAccess.Variant("fabricPurchaseCreate", "fabricRequisitionCreate", "面料申购单·新增",
                        () -> OrderKind.current() == OrderKind.FABRIC_REQUISITION, purchaseCreateOnly),
                        new FieldAccess.Variant("fabricPurchaseLine", "fabricRequisitionLine", "面料申购单明细",
                        () -> OrderKind.current() == OrderKind.FABRIC_REQUISITION, purchaseOnly),
                        new FieldAccess.Variant("fabricPurchaseLineCreate", "fabricRequisitionLineCreate", "面料申购单明细·新增",
                        () -> OrderKind.current() == OrderKind.FABRIC_REQUISITION, purchaseOnly),
                        new FieldAccess.Variant("fabricPurchase", "accessoryRequisition", "辅料申购单",
                        () -> OrderKind.current() == OrderKind.ACCESSORY_REQUISITION, purchaseHeaderOnly),
                        new FieldAccess.Variant("fabricPurchaseCreate", "accessoryRequisitionCreate", "辅料申购单·新增",
                        () -> OrderKind.current() == OrderKind.ACCESSORY_REQUISITION, purchaseCreateOnly),
                        new FieldAccess.Variant("fabricPurchaseLine", "accessoryRequisitionLine", "辅料申购单明细",
                        () -> OrderKind.current() == OrderKind.ACCESSORY_REQUISITION, purchaseOnly),
                        new FieldAccess.Variant("fabricPurchaseLineCreate", "accessoryRequisitionLineCreate", "辅料申购单明细·新增",
                        () -> OrderKind.current() == OrderKind.ACCESSORY_REQUISITION, purchaseOnly),
                        new FieldAccess.Variant("fabricPurchase", "productionOrder", "生产订单",
                        () -> OrderKind.current() == OrderKind.PRODUCTION_ORDER, purchaseHeaderOnly),
                        new FieldAccess.Variant("fabricPurchaseCreate", "productionOrderCreate", "生产订单·新增",
                        () -> OrderKind.current() == OrderKind.PRODUCTION_ORDER, purchaseCreateOnly),
                        new FieldAccess.Variant("fabricPurchaseLine", "productionOrderLine", "生产订单明细",
                        () -> OrderKind.current() == OrderKind.PRODUCTION_ORDER, productionExcluded),
                        new FieldAccess.Variant("fabricPurchaseLineCreate", "productionOrderLineCreate", "生产订单明细·新增",
                        () -> OrderKind.current() == OrderKind.PRODUCTION_ORDER, productionExcluded),
                        new FieldAccess.Variant("materialItem", "materialAccessory", "辅料档案",
                        () -> MaterialArchive.current().accessory()),
                        new FieldAccess.Variant("materialItemCreate", "materialAccessoryCreate", "辅料档案·新增",
                        () -> MaterialArchive.current().accessory())),
                // 英文颜色与订单规格仅由生产订单使用，不得随共用明细模型向采购或申购开放。
                Map.of("productionOrderLine", Set.of("colorNameEn", "skuId"), "productionOrderLineCreate", Set.of("colorNameEn", "skuId")),
                SupplyFields.Subject.class,
                SupplyFields.SubjectCreate.class,
                SupplyFields.FabricDelivery.class,
                SupplyFields.FabricDeliveryCreate.class,
                SupplyFields.AccessoryDelivery.class,
                SupplyFields.AccessoryDeliveryCreate.class,
                SupplyFields.Receipt.class,
                SupplyFields.ReceiptCreate.class,
                SupplyFields.Quality.class,
                SupplyFields.QualityCreate.class,
                SupplyFields.FabricQuality.class,
                SupplyFields.FabricQualityCreate.class,
                SupplyFields.AccessoryQuality.class,
                SupplyFields.AccessoryQualityCreate.class,
                SupplyFields.Inbound.class,
                SupplyFields.InboundCreate.class,
                SupplyFields.Reject.class,
                SupplyFields.RejectCreate.class,
                SupplyFields.Return.class,
                SupplyFields.ReturnCreate.class,
                SupplyFields.Hold.class,
                SupplyFields.HoldCreate.class,
                SupplyFields.Transit.class,
                SupplyFields.TransitCreate.class,
                SupplyFields.Issue.class,
                SupplyFields.IssueCreate.class,
                SupplyFields.Extra.class,
                SupplyFields.ExtraCreate.class,
                SupplyFields.Refund.class,
                SupplyFields.RefundCreate.class,
                SupplyFields.Bom.class,
                SupplyFields.BomLine.class,
                SupplyFields.BomCreate.class,
                SupplyFields.Substitute.class,
                SupplyFields.SubstituteCreate.class,
                SupplyFields.Rate.class,
                SupplyFields.RateCreate.class,
                StockReportFields.Finished.class, StockReportFields.Summary.class,
                StockReportFields.Report.class, StockReportFields.Warning.class,
                StockFields.Transfer.class, StockFields.TransferCreate.class,
                SalesFields.Edit.class, SalesFields.Create.class,
                // 分批制单和两种领料通知独立授予新增填写与已有记录修改权。
                MpsFields.Edit.class, MpsFields.Create.class,
                com.diluxue.diplus.boot.module.business.mps.domain.vo.MpsSampleVO.class,
                com.diluxue.diplus.boot.module.business.mps.domain.vo.MpsSampleVO.Create.class,
                com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsSampleAddDTO.class,
                com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsSampleUpdateDTO.class,
                OrderTaskVO.class, OrderTaskVO.Create.class, OrderTaskAddDTO.class, OrderTaskUpdateDTO.class,
                OrderTaskExcelVO.class,
                FinishedInspectionFields.Edit.class, FinishedInspectionFields.Create.class,
                MaterialPricingVO.class, MaterialPricingVO.Create.class, MaterialPricingExcelVO.class,
                MaterialPricingAddDTO.class, MaterialPricingUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.attendance.domain.dto.AttendanceRecordAddDTO.class,
                com.diluxue.diplus.boot.module.business.attendance.domain.dto.AttendanceRecordUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.attendance.domain.dto.AttendanceRuleAddDTO.class,
                com.diluxue.diplus.boot.module.business.attendance.domain.dto.AttendanceRuleUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.attendance.domain.vo.AttendanceRecordVO.class,
                com.diluxue.diplus.boot.module.business.attendance.domain.vo.AttendanceRecordVO.Creation.class,
                com.diluxue.diplus.boot.module.business.attendance.domain.vo.AttendanceRuleVO.class,
                com.diluxue.diplus.boot.module.business.attendance.domain.vo.AttendanceRuleVO.Creation.class,
                com.diluxue.diplus.boot.module.business.attendance.domain.vo.AttendanceSummaryVO.class,
                com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicAgreementAddDTO.class,
                com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicAgreementUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicCapacityAddDTO.class,
                com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicCapacityUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicContractPartyAddDTO.class,
                com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicContractPartyUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicContractTitleAddDTO.class,
                com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicContractTitleUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.basic.contract.domain.vo.BasicAgreementVO.class,
                com.diluxue.diplus.boot.module.business.basic.contract.domain.vo.BasicAgreementVO.Creation.class,
                com.diluxue.diplus.boot.module.business.basic.contract.domain.vo.BasicCapacityVO.class,
                com.diluxue.diplus.boot.module.business.basic.contract.domain.vo.BasicCapacityVO.Creation.class,
                com.diluxue.diplus.boot.module.business.basic.contract.domain.vo.BasicContractPartyVO.class,
                com.diluxue.diplus.boot.module.business.basic.contract.domain.vo.BasicContractPartyVO.Creation.class,
                com.diluxue.diplus.boot.module.business.basic.contract.domain.vo.BasicContractTitleVO.class,
                com.diluxue.diplus.boot.module.business.basic.contract.domain.vo.BasicContractTitleVO.Creation.class,
                com.diluxue.diplus.boot.module.business.basic.freight.domain.dto.BasicFreightAddDTO.class,
                com.diluxue.diplus.boot.module.business.basic.freight.domain.dto.BasicFreightUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.basic.freight.domain.vo.BasicFreightExcelVO.class,
                com.diluxue.diplus.boot.module.business.basic.freight.domain.vo.BasicFreightVO.class,
                com.diluxue.diplus.boot.module.business.basic.freight.domain.vo.BasicFreightVO.Creation.class,
                com.diluxue.diplus.boot.module.business.basic.paymethod.domain.dto.BasicPayMethodAddDTO.class,
                com.diluxue.diplus.boot.module.business.basic.paymethod.domain.dto.BasicPayMethodUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.basic.paymethod.domain.vo.BasicPayMethodVO.class,
                com.diluxue.diplus.boot.module.business.basic.paymethod.domain.vo.BasicPayMethodVO.Creation.class,
                com.diluxue.diplus.boot.module.business.basic.purpose.domain.dto.BasicPurposeAddDTO.class,
                com.diluxue.diplus.boot.module.business.basic.purpose.domain.dto.BasicPurposeUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.basic.purpose.domain.vo.BasicPurposeVO.class,
                com.diluxue.diplus.boot.module.business.basic.purpose.domain.vo.BasicPurposeVO.Creation.class,
                com.diluxue.diplus.boot.module.business.basic.trade.domain.dto.BasicTradeAddDTO.class,
                com.diluxue.diplus.boot.module.business.basic.trade.domain.dto.BasicTradeUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.basic.trade.domain.vo.BasicTradeExcelVO.class,
                com.diluxue.diplus.boot.module.business.basic.trade.domain.vo.BasicTradeVO.class,
                com.diluxue.diplus.boot.module.business.basic.trade.domain.vo.BasicTradeVO.Creation.class,
                // 年度企划和分配分别登记字段模型及主、从导出模型。
                com.diluxue.diplus.boot.module.business.annual.domain.vo.AnnualPlanVO.View.class,
                com.diluxue.diplus.boot.module.business.annual.domain.vo.AnnualPlanVO.Create.class,
                com.diluxue.diplus.boot.module.business.annual.domain.vo.AnnualPlanExcelVO.class,
                com.diluxue.diplus.boot.module.business.annual.domain.vo.AnnualPlanExcelVO.Line.class,
                com.diluxue.diplus.boot.module.business.annual.domain.vo.AnnualAllocationVO.View.class,
                com.diluxue.diplus.boot.module.business.annual.domain.vo.AnnualAllocationVO.Create.class,
                com.diluxue.diplus.boot.module.business.annual.domain.vo.AnnualAllocationExcelVO.class,
                com.diluxue.diplus.boot.module.business.annual.domain.vo.AnnualAllocationExcelVO.Line.class,
                com.diluxue.diplus.boot.module.business.cost.share.domain.vo.CostShareVO.class,
                com.diluxue.diplus.boot.module.business.cost.share.domain.vo.CostShareVO.Create.class,
                com.diluxue.diplus.boot.module.business.cost.share.domain.vo.CostShareVO.Project.class,
                com.diluxue.diplus.boot.module.business.cost.share.domain.vo.CostShareVO.ProjectCreate.class,
                com.diluxue.diplus.boot.module.business.cutting.domain.vo.CuttingVO.class,
                com.diluxue.diplus.boot.module.business.cutting.domain.vo.CuttingVO.Bundle.class,
                com.diluxue.diplus.boot.module.business.cutting.domain.vo.CuttingVO.Create.class,
                com.diluxue.diplus.boot.module.business.cutting.domain.vo.CuttingVO.Source.class,
                // 独立计时工单和工资单分别授予字段权限。
                com.diluxue.diplus.boot.module.business.workpay.hours.domain.vo.WorkHoursVO.class,
                com.diluxue.diplus.boot.module.business.workpay.hours.domain.vo.WorkHoursVO.Create.class,
                com.diluxue.diplus.boot.module.business.workpay.hours.domain.dto.WorkHoursAddDTO.class,
                com.diluxue.diplus.boot.module.business.workpay.hours.domain.dto.WorkHoursUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.workpay.hours.domain.vo.WorkHoursExcelVO.class,
                // 工位方案与设备分开授权。受控模型和导出目录随主应用统一校验。
                com.diluxue.diplus.boot.module.business.workstation.equipment.domain.vo.WorkstationEquipmentVO.class,
                com.diluxue.diplus.boot.module.business.workstation.equipment.domain.vo.WorkstationEquipmentVO.Create.class,
                com.diluxue.diplus.boot.module.business.workstation.equipment.domain.dto.WorkstationEquipmentAddDTO.class,
                com.diluxue.diplus.boot.module.business.workstation.equipment.domain.dto.WorkstationEquipmentUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.workstation.equipment.domain.vo.WorkstationEquipmentExcelVO.class,
                com.diluxue.diplus.boot.module.business.workstation.plan.domain.vo.WorkstationPlanVO.View.class,
                com.diluxue.diplus.boot.module.business.workstation.plan.domain.vo.WorkstationPlanVO.Create.class,
                com.diluxue.diplus.boot.module.business.workstation.plan.domain.vo.WorkstationPlanExcelVO.class,
                com.diluxue.diplus.boot.module.business.workstation.plan.domain.vo.WorkstationPlanExcelVO.Line.class,
                com.diluxue.diplus.boot.module.business.dispatch.domain.dto.DispatchActionDTO.class,
                com.diluxue.diplus.boot.module.business.dispatch.domain.dto.DispatchAddDTO.class,
                com.diluxue.diplus.boot.module.business.dispatch.domain.dto.DispatchUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.dispatch.domain.vo.DispatchVO.class,
                com.diluxue.diplus.boot.module.business.dispatch.domain.vo.DispatchVO.Create.class,
                com.diluxue.diplus.boot.module.business.dispatch.domain.vo.DispatchVO.TicketProcess.class,
                com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceFields.Receivableexpense.class,
                com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceFields.ReceivableexpenseCreate.class,
                com.diluxue.diplus.boot.module.business.finance.monthcost.domain.vo.MonthCostVO.class,
                com.diluxue.diplus.boot.module.business.finance.monthcost.domain.vo.MonthCostVO.Creation.class,
                com.diluxue.diplus.boot.module.business.finance.monthcost.domain.vo.MonthCostVO.Period.class,
                com.diluxue.diplus.boot.module.business.finance.tradefee.domain.vo.TradeFeeVO.class,
                com.diluxue.diplus.boot.module.business.finance.tradefee.domain.vo.TradeFeeVO.Create.class,
                com.diluxue.diplus.boot.module.business.finance.importbill.domain.vo.ImportBillVO.class,
                com.diluxue.diplus.boot.module.business.finance.importbill.domain.vo.ImportBillVO.Create.class,
                com.diluxue.diplus.boot.module.business.finance.importbill.domain.vo.ImportBillVO.Line.class,
                com.diluxue.diplus.boot.module.business.finance.importbill.domain.vo.ImportBillVO.LineCreate.class,
                com.diluxue.diplus.boot.module.business.finance.importbill.domain.vo.ImportBillVO.Packing.class,
                com.diluxue.diplus.boot.module.business.finance.importbill.domain.vo.ImportBillVO.PackingCreate.class,
                com.diluxue.diplus.boot.module.business.finance.voucher.domain.vo.VoucherVO.Book.class,
                com.diluxue.diplus.boot.module.business.finance.voucher.domain.vo.VoucherVO.BookCreate.class,
                com.diluxue.diplus.boot.module.business.finance.voucher.domain.vo.VoucherVO.Template.class,
                com.diluxue.diplus.boot.module.business.finance.voucher.domain.vo.VoucherVO.TemplateCreate.class,
                com.diluxue.diplus.boot.module.business.finance.voucher.domain.vo.VoucherVO.Voucher.class,
                com.diluxue.diplus.boot.module.business.finance.voucher.domain.vo.VoucherVO.VoucherCreate.class,
                com.diluxue.diplus.boot.module.business.material.development.domain.dto.DevelopmentAddDTO.class,
                com.diluxue.diplus.boot.module.business.material.development.domain.dto.DevelopmentTemporaryAddDTO.class,
                com.diluxue.diplus.boot.module.business.material.development.domain.dto.DevelopmentTemporaryUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.material.development.domain.dto.DevelopmentLineAddDTO.class,
                com.diluxue.diplus.boot.module.business.material.development.domain.dto.DevelopmentLineUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.material.development.domain.dto.DevelopmentUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.material.development.domain.vo.DevelopmentExcelVO.class,
                com.diluxue.diplus.boot.module.business.material.development.domain.vo.DevelopmentVO.class,
                com.diluxue.diplus.boot.module.business.material.development.domain.vo.DevelopmentVO.Source.class,
                com.diluxue.diplus.boot.module.business.material.development.domain.vo.DevelopmentLineVO.class,
                com.diluxue.diplus.boot.module.business.material.development.domain.vo.DevelopmentVO.Create.class,
                com.diluxue.diplus.boot.module.business.material.process.domain.dto.MaterialProcessAddDTO.class,
                com.diluxue.diplus.boot.module.business.material.process.domain.dto.MaterialProcessUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.material.process.domain.vo.MaterialProcessVO.class,
                com.diluxue.diplus.boot.module.business.material.process.domain.vo.MaterialProcessVO.Create.class,
                com.diluxue.diplus.boot.module.business.material.process.domain.vo.MaterialProcessExcelVO.class,
                com.diluxue.diplus.boot.module.business.material.process.domain.dto.MaterialProcessAddDTO.Step.class,
                com.diluxue.diplus.boot.module.business.material.process.domain.dto.MaterialProcessAddDTO.Line.class,
                com.diluxue.diplus.boot.module.business.material.process.domain.dto.MaterialProcessAddDTO.Craft.class,
                com.diluxue.diplus.boot.module.business.material.process.domain.dto.MaterialProcessUpdateDTO.Step.class,
                com.diluxue.diplus.boot.module.business.material.process.domain.dto.MaterialProcessUpdateDTO.Line.class,
                com.diluxue.diplus.boot.module.business.material.process.domain.dto.MaterialProcessUpdateDTO.Craft.class,
                com.diluxue.diplus.boot.module.business.material.process.domain.vo.MaterialProcessVO.Step.class,
                com.diluxue.diplus.boot.module.business.material.process.domain.vo.MaterialProcessVO.Line.class,
                com.diluxue.diplus.boot.module.business.material.process.domain.vo.MaterialProcessVO.Craft.class,
                com.diluxue.diplus.boot.module.business.order.custom.domain.vo.CustomOrderVO.Create.class,
                com.diluxue.diplus.boot.module.business.order.custom.domain.vo.CustomOrderVO.Edit.class,
                com.diluxue.diplus.boot.module.business.srm.bid.domain.dto.SrmBidAddDTO.class,
                com.diluxue.diplus.boot.module.business.srm.bid.domain.dto.SrmBidAssignmentAddDTO.class,
                com.diluxue.diplus.boot.module.business.srm.bid.domain.dto.SrmBidClosureDTO.class,
                com.diluxue.diplus.boot.module.business.srm.bid.domain.dto.SrmBidDecisionDTO.class,
                com.diluxue.diplus.boot.module.business.srm.bid.domain.dto.SrmBidLineAddDTO.class,
                com.diluxue.diplus.boot.module.business.srm.bid.domain.dto.SrmBidQuoteAddDTO.class,
                com.diluxue.diplus.boot.module.business.srm.bid.domain.dto.SrmBidReopenDTO.class,
                com.diluxue.diplus.boot.module.business.srm.bid.domain.dto.SrmBidRequestDTO.class,
                com.diluxue.diplus.boot.module.business.srm.bid.domain.dto.SrmBidWithdrawalDTO.class,
                com.diluxue.diplus.boot.module.business.srm.bid.domain.vo.SrmBidAssignmentVO.class,
                com.diluxue.diplus.boot.module.business.srm.bid.domain.vo.SrmBidEventVO.class,
                com.diluxue.diplus.boot.module.business.srm.bid.domain.vo.SrmBidLineVO.class,
                com.diluxue.diplus.boot.module.business.srm.bid.domain.vo.SrmBidQuoteVO.class,
                com.diluxue.diplus.boot.module.business.srm.bid.domain.vo.SrmBidVO.class,
                com.diluxue.diplus.boot.module.business.srm.bid.domain.vo.SrmBidVO.Create.class,
                com.diluxue.diplus.boot.module.business.srm.directory.domain.dto.SrmDirectoryAddDTO.class,
                com.diluxue.diplus.boot.module.business.srm.directory.domain.dto.SrmDirectoryUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.srm.directory.domain.vo.SrmDirectoryVO.class,
                com.diluxue.diplus.boot.module.business.srm.directory.domain.vo.SrmDirectoryVO.CreateFields.class,
                com.diluxue.diplus.boot.module.business.srm.evidence.domain.vo.EvidenceRowVO.class,
                com.diluxue.diplus.boot.module.business.srm.evidence.domain.vo.EvidenceVO.class,
                com.diluxue.diplus.boot.module.business.srm.migration.domain.dto.SrmMigrationAddDTO.class,
                com.diluxue.diplus.boot.module.business.srm.migration.domain.dto.SrmMigrationLineAddDTO.class,
                com.diluxue.diplus.boot.module.business.srm.migration.domain.dto.SrmMigrationUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.srm.migration.domain.vo.SrmMigrationLineVO.class,
                com.diluxue.diplus.boot.module.business.srm.migration.domain.vo.SrmMigrationSourceVO.class,
                com.diluxue.diplus.boot.module.business.srm.migration.domain.vo.SrmMigrationVO.class,
                com.diluxue.diplus.boot.module.business.srm.migration.domain.vo.SrmMigrationVO.Creation.class,
                com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileAddDTO.class,
                com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileAdmissionDTO.class,
                com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.srm.profile.domain.vo.ProfileChangeVO.class,
                com.diluxue.diplus.boot.module.business.srm.profile.domain.vo.ProfileChangeVO.CreateFields.class,
                com.diluxue.diplus.boot.module.business.srm.profile.domain.vo.ProfileVO.class,
                com.diluxue.diplus.boot.module.business.srm.profile.domain.vo.ProfileVO.CreateFields.class,
                com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.RelationChangeAddDTO.class,
                com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.RelationChangeUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.RelationUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.srm.relation.domain.vo.RelationChangeVO.class,
                com.diluxue.diplus.boot.module.business.srm.relation.domain.vo.RelationChangeVO.Creation.class,
                com.diluxue.diplus.boot.module.business.srm.relation.domain.vo.RelationVO.class,
                SrmReviewRetryDTO.class,
                com.diluxue.diplus.boot.module.business.srm.review.domain.dto.SrmReviewUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.srm.review.domain.vo.SrmReviewVO.class,
                com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmRuleGradeBO.class,
                com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmRuleGradeBO.Creation.class,
                com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmRuleItemBO.class,
                com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmRuleItemBO.Creation.class,
                com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmRuleActionDTO.class,
                com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmRuleAddDTO.class,
                com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmSettingsUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmSwitchUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.srm.rules.domain.vo.SrmRuleVO.class,
                com.diluxue.diplus.boot.module.business.srm.rules.domain.vo.SrmRuleVO.Creation.class,
                com.diluxue.diplus.boot.module.business.srm.rules.domain.vo.SrmSettingsVO.class,
                com.diluxue.diplus.boot.module.business.srm.score.domain.dto.SrmScoreAddDTO.class,
                com.diluxue.diplus.boot.module.business.srm.score.domain.dto.SrmScoreItemAddDTO.class,
                com.diluxue.diplus.boot.module.business.srm.score.domain.dto.SrmScoreUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.srm.score.domain.vo.SrmScoreApplicationVO.class,
                com.diluxue.diplus.boot.module.business.srm.score.domain.vo.SrmScoreItemVO.class,
                com.diluxue.diplus.boot.module.business.srm.score.domain.vo.SrmScoreVO.class,
                com.diluxue.diplus.boot.module.business.srm.score.domain.vo.SrmScoreVO.Creation.class,
                com.diluxue.diplus.boot.module.business.srm.selection.domain.vo.SrmSelectionExcelVO.class,
                com.diluxue.diplus.boot.module.business.srm.selection.domain.vo.SrmSelectionVO.class,
                com.diluxue.diplus.boot.module.business.partner.accountchange.domain.dto.PartnerAccountChangeAddDTO.class,
                com.diluxue.diplus.boot.module.business.partner.accountchange.domain.dto.PartnerAccountChangeUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.partner.accountchange.domain.vo.PartnerAccountChangeVO.class,
                com.diluxue.diplus.boot.module.business.partner.accountchange.domain.vo.PartnerAccountChangeVO.Creation.class,
                com.diluxue.diplus.boot.module.business.performance.domain.vo.PerformanceAccountExcelVO.class,
                com.diluxue.diplus.boot.module.business.performance.domain.vo.PerformanceAccountVO.class,
                com.diluxue.diplus.boot.module.business.performance.domain.vo.PerformanceAccountVO.Create.class,
                com.diluxue.diplus.boot.module.business.performance.domain.vo.PerformanceRuleExcelVO.class,
                com.diluxue.diplus.boot.module.business.performance.domain.vo.PerformanceRuleVO.class,
                com.diluxue.diplus.boot.module.business.performance.domain.vo.PerformanceRuleVO.Create.class,
                com.diluxue.diplus.boot.module.business.personnel.domain.dto.CapacityAddDTO.class,
                com.diluxue.diplus.boot.module.business.personnel.domain.dto.CapacityUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.personnel.domain.dto.EmployeeAddDTO.class,
                com.diluxue.diplus.boot.module.business.personnel.domain.dto.EmployeeUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.personnel.domain.dto.TeamAddDTO.class,
                com.diluxue.diplus.boot.module.business.personnel.domain.dto.TeamUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.personnel.domain.vo.CapacityVO.class,
                com.diluxue.diplus.boot.module.business.personnel.domain.vo.CapacityPlanVO.class,
                com.diluxue.diplus.boot.module.business.personnel.domain.vo.EmployeeVO.class,
                EmployeeSkillVO.class,
                EmployeeSkillVO.Line.class,
                EmployeeGradeDTO.class,
                EmployeeGradeVO.class,
                EmployeeGradeExcelVO.class,
                PersonnelGradeAddDTO.class,
                PersonnelGradeUpdateDTO.class,
                PersonnelGradeVO.class,
                PersonnelGradeExcelVO.class,
                EmployeeGradeVO.Entry.class,
                PersonnelGradeVO.Create.class,
                PersonnelGradeVO.Salary.class,
                EmployeeSkillDTO.class,
                EmployeeSkillDTO.Line.class,
                EmployeeSkillExcelVO.class,
                com.diluxue.diplus.boot.module.business.personnel.domain.vo.TeamVO.class,
                com.diluxue.diplus.boot.module.business.pieces.domain.vo.PieceVO.class,
                com.diluxue.diplus.boot.module.business.pieces.domain.vo.PieceVO.Create.class,
                com.diluxue.diplus.boot.module.business.product.application.domain.dto.ProductApplicationAddDTO.class,
                com.diluxue.diplus.boot.module.business.product.application.domain.dto.ProductApplicationUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.product.application.domain.vo.ProductApplicationVO.class,
                com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO.Previous.class,
                com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemTechFields.Customer.class,
                com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemTechFields.CustomerCreate.class,
                com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemTechFields.Customs.class,
                com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemTechFields.CustomsCreate.class,
                com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemTechFields.Paper.class,
                com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemTechFields.PaperCreate.class,
                com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemTechFields.Pattern.class,
                com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemTechFields.PatternCreate.class,
                com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemTechFields.Standard.class,
                com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemTechFields.StandardCreate.class,
                com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductPriceVO.Previous.class,
                com.diluxue.diplus.boot.module.business.project.domain.vo.ProjectExcelVO.Bid.class,
                com.diluxue.diplus.boot.module.business.project.domain.vo.ProjectExcelVO.Design.class,
                com.diluxue.diplus.boot.module.business.project.domain.vo.ProjectVO.Bid.class,
                com.diluxue.diplus.boot.module.business.project.domain.vo.ProjectVO.BidCreate.class,
                com.diluxue.diplus.boot.module.business.project.domain.vo.ProjectVO.Design.class,
                com.diluxue.diplus.boot.module.business.project.domain.vo.ProjectVO.DesignCreate.class,
                com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityCriterionExcelVO.class,
                com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityCriterionVO.class,
                com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityCriterionVO.Create.class,
                com.diluxue.diplus.boot.module.business.quality.physical.domain.vo.PhysicalExcelVO.class,
                com.diluxue.diplus.boot.module.business.quality.physical.domain.vo.PhysicalVO.class,
                com.diluxue.diplus.boot.module.business.quality.physical.domain.vo.PhysicalVO.Create.class,
                com.diluxue.diplus.boot.module.business.quality.workshop.domain.vo.WorkshopVO.Create.class,
                com.diluxue.diplus.boot.module.business.quality.workshop.domain.vo.WorkshopVO.Fields.class,
                com.diluxue.diplus.boot.module.business.sales.packaging.domain.dto.PackagingAddDTO.class,
                com.diluxue.diplus.boot.module.business.sales.packaging.domain.dto.PackagingUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.sales.packaging.domain.vo.PackagingVO.class,
                com.diluxue.diplus.boot.module.business.sales.packaging.domain.vo.PackagingVO.Create.class,
                com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMovementVO.Fields.class,
                IncomingAddDTO.class, IncomingAddDTO.DirectReceipt.class, IncomingAddDTO.Transfer.class,
                com.diluxue.diplus.boot.module.business.stock.incoming.domain.dto.IncomingUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.stock.incoming.domain.vo.IncomingExcelVO.class,
                com.diluxue.diplus.boot.module.business.stock.incoming.domain.vo.IncomingVO.class,
                com.diluxue.diplus.boot.module.business.stock.incoming.domain.vo.IncomingVO.Create.class,
                com.diluxue.diplus.boot.module.business.stock.transport.domain.vo.TransportVO.class,
                com.diluxue.diplus.boot.module.business.stock.transport.domain.vo.TransportVO.Create.class,
                com.diluxue.diplus.boot.module.business.task.domain.vo.OrderApprovalVO.class,
                com.diluxue.diplus.boot.module.business.workpay.domain.vo.WorkpayVO.class,
                com.diluxue.diplus.boot.module.business.workpay.domain.vo.WorkpayVO.Create.class,
                com.diluxue.diplus.boot.module.business.basic.pallet.domain.dto.PalletAddDTO.class,
                com.diluxue.diplus.boot.module.business.basic.pallet.domain.dto.PalletUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.basic.pallet.domain.dto.PalletUpdateDTO.Key.class,
                com.diluxue.diplus.boot.module.business.basic.pallet.domain.vo.PalletExcelVO.class,
                com.diluxue.diplus.boot.module.business.basic.pallet.domain.vo.PalletVO.class,
                com.diluxue.diplus.boot.module.business.basic.pallet.domain.vo.PalletVO.Create.class,
                com.diluxue.diplus.boot.module.business.basic.pallet.domain.vo.PalletVO.Line.class,
                com.diluxue.diplus.boot.module.business.basic.pallet.domain.vo.PalletVO.LineCreate.class,
                com.diluxue.diplus.boot.module.business.basic.pallet.domain.vo.PalletVO.Report.class,
                com.diluxue.diplus.boot.module.business.cutting.service.CuttingService.Ticket.class,
                com.diluxue.diplus.boot.module.business.material.pricing.domain.vo.MaterialPricingPartVO.class,
                com.diluxue.diplus.boot.module.business.material.pricing.domain.vo.MaterialPricingPartVO.Create.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.ProductionReviewVO.class,
                com.diluxue.diplus.boot.module.business.personnel.domain.vo.CapacityVO.Creation.class,
                com.diluxue.diplus.boot.module.business.personnel.domain.vo.EmployeeVO.Creation.class,
                com.diluxue.diplus.boot.module.business.personnel.domain.vo.TeamVO.Creation.class,
                com.diluxue.diplus.boot.module.business.pieces.domain.vo.PieceExcelVO.class,
                com.diluxue.diplus.boot.module.business.product.pattern.domain.vo.ProductCraftBankExcelVO.class,
                com.diluxue.diplus.boot.module.business.product.pattern.domain.vo.ProductCraftBankVO.class,
                com.diluxue.diplus.boot.module.business.product.pattern.domain.vo.ProductCraftBankVO.Create.class,
                com.diluxue.diplus.boot.module.business.product.pattern.domain.vo.ProductPatternExcelVO.class,
                com.diluxue.diplus.boot.module.business.product.pattern.domain.vo.ProductPatternVO.class,
                com.diluxue.diplus.boot.module.business.product.pattern.domain.vo.ProductPatternVO.Create.class,
                com.diluxue.diplus.boot.module.business.stock.domain.vo.StockDeliveryMonthVO.class,
                com.diluxue.diplus.boot.module.business.stock.domain.vo.StockFields.Consumecount.class,
                com.diluxue.diplus.boot.module.business.stock.domain.vo.StockFields.ConsumecountCreate.class,
                com.diluxue.diplus.boot.module.business.stock.domain.vo.StockFields.Consumein.class,
                com.diluxue.diplus.boot.module.business.stock.domain.vo.StockFields.ConsumeinCreate.class,
                com.diluxue.diplus.boot.module.business.stock.domain.vo.StockFields.Consumeout.class,
                com.diluxue.diplus.boot.module.business.stock.domain.vo.StockFields.ConsumeoutCreate.class,
                com.diluxue.diplus.boot.module.business.stock.domain.vo.StockFields.Consumetransfer.class,
                com.diluxue.diplus.boot.module.business.stock.domain.vo.StockFields.ConsumetransferCreate.class,
                com.diluxue.diplus.boot.module.business.stock.domain.vo.StockFields.Frame.class,
                com.diluxue.diplus.boot.module.business.stock.domain.vo.StockFields.FrameCreate.class,
                com.diluxue.diplus.boot.module.business.stock.domain.vo.StockFields.Toolcount.class,
                com.diluxue.diplus.boot.module.business.stock.domain.vo.StockFields.ToolcountCreate.class,
                com.diluxue.diplus.boot.module.business.stock.domain.vo.StockFields.Toolin.class,
                com.diluxue.diplus.boot.module.business.stock.domain.vo.StockFields.ToolinCreate.class,
                com.diluxue.diplus.boot.module.business.stock.domain.vo.StockFields.Toolout.class,
                com.diluxue.diplus.boot.module.business.stock.domain.vo.StockFields.TooloutCreate.class,
                com.diluxue.diplus.boot.module.business.stock.domain.vo.StockFields.Tooltransfer.class,
                com.diluxue.diplus.boot.module.business.stock.domain.vo.StockFields.TooltransferCreate.class,
                com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportFields.Consume.class,
                com.diluxue.diplus.boot.module.business.stock.domain.vo.StockReportFields.Tool.class,
                com.diluxue.diplus.boot.module.business.stock.packing.domain.vo.PackingVO.class,
                com.diluxue.diplus.boot.module.business.stock.packing.domain.vo.PackingVO.Box.class,
                com.diluxue.diplus.boot.module.business.stock.packing.domain.vo.PackingVO.Create.class,
                com.diluxue.diplus.boot.module.business.stock.packing.domain.vo.PackingVO.Piece.class,
                com.diluxue.diplus.boot.module.business.cutting.service.CuttingService.Excess.class,
                com.diluxue.diplus.boot.module.business.finance.monthcost.domain.vo.MonthCostExcelVO.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.FinishedHoldVO.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.FinishedHoldVO.Create.class,
                com.diluxue.diplus.boot.module.business.product.application.domain.vo.ProductApplicationVO.Create.class,
                com.diluxue.diplus.boot.module.business.product.label.domain.vo.ProductLabelVO.class,
                com.diluxue.diplus.boot.module.business.product.label.domain.vo.ProductLabelVO.Create.class,
                com.diluxue.diplus.boot.module.business.product.label.domain.vo.ProductLabelVO.Line.class,
                com.diluxue.diplus.boot.module.business.product.label.domain.vo.ProductLabelVO.LineCreate.class,
                com.diluxue.diplus.boot.module.business.product.priceratio.domain.dto.ProductPriceRatioAddDTO.class,
                com.diluxue.diplus.boot.module.business.product.priceratio.domain.dto.ProductPriceRatioUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.product.priceratio.domain.vo.ProductPriceRatioExcelVO.class,
                com.diluxue.diplus.boot.module.business.product.priceratio.domain.vo.ProductPriceRatioVO.class,
                com.diluxue.diplus.boot.module.business.product.priceratio.domain.vo.ProductPriceRatioVO.Create.class,
                com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.dto.ProductSizeTranslateAddDTO.class,
                com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.dto.ProductSizeTranslateUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.vo.ProductSizeTranslateExcelVO.class,
                com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.vo.ProductSizeTranslateVO.class,
                com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.vo.ProductSizeTranslateVO.Create.class,
                com.diluxue.diplus.boot.module.business.sales.packaging.domain.vo.PackagingVO.Line.class,
                QualityPlanVO.class, QualityPlanVO.Create.class, QualityPlanExcelVO.class,
                // 配码行与选单头分别按制单字段裁剪，不能通过下游的选择器获得额外查看权。
                MpsVO.Execution.class, MpsVO.ExecutionLine.class,
                // 套装拆单预览沿用制单款号、款名及数量的查看权限。
                MpsVO.SuitOption.class,
                NoticeFields.Fabric.class, NoticeFields.FabricCreate.class,
                NoticeFields.Accessory.class, NoticeFields.AccessoryCreate.class,
                // 报表追溯、导出和工作日历统一使用字段目录，禁止通过 Excel 绕过查看权。
                PurchaseProgressVO.class, PurchaseTraceVO.class, PurchaseProgressExcelVO.class,
                // 订单进度、分色分码和齐料明细均按当前操作人可见列输出。
                OrderTrackVO.class, OrderTrackMaterialVO.class, OrderTrackExcelVO.class,
                // 往来与制单成本独立授予只读字段，导出模型映射到各自报表。
                FinanceLedgerVO.class, FinanceLedgerExcelVO.class,
                MpsCostVO.class, MpsCostLineVO.class, MpsCostExcelVO.class,
                MpsCostClosureVO.class, MpsCostClosureVO.Source.class, MpsCostClosureDTO.Close.class,
                WorkdayVO.class, WorkdayVO.Create.class, WorkdayExcelVO.class,
                StockFields.Count.class, StockFields.CountCreate.class,
                StockFields.Adjust.class, StockFields.AdjustCreate.class,
                StockFields.Otherin.class, StockFields.OtherinCreate.class,
                StockFields.Otherout.class, StockFields.OtheroutCreate.class,
                StockFields.Sale.class, StockFields.SaleCreate.class,
                StockFields.Roll.class, StockFields.RollCreate.class,
                StockFields.Safety.class, StockFields.SafetyCreate.class,
                StockFields.Selfin.class, StockFields.SelfinCreate.class,
                StockFields.Factoryreject.class, StockFields.FactoryrejectCreate.class,
                StockFields.Allocate.class, StockFields.AllocateCreate.class,
                StockFields.Salereturn.class, StockFields.SalereturnCreate.class,
                FinanceFields.Payableopening.class, FinanceFields.PayableopeningCreate.class,
                FinanceFields.Payableadjust.class, FinanceFields.PayableadjustCreate.class,
                FinanceFields.Payableexpense.class, FinanceFields.PayableexpenseCreate.class,
                FinanceFields.Receivableopening.class, FinanceFields.ReceivableopeningCreate.class,
                FinanceFields.Advance.class, FinanceFields.AdvanceCreate.class,
                FinanceFields.Receivableadjust.class, FinanceFields.ReceivableadjustCreate.class,
                FinanceFields.Receivablestatement.class, FinanceFields.ReceivablestatementCreate.class,
                FinanceFields.Payablestatement.class, FinanceFields.PayablestatementCreate.class,
                FinanceFields.Receipt.class, FinanceFields.ReceiptCreate.class,
                FinanceFields.Payout.class, FinanceFields.PayoutCreate.class,
                FinanceFields.Prepayment.class, FinanceFields.PrepaymentCreate.class,
                StockMonthVO.class, StockMonthVO.Page.class, StockMonthExcelVO.class,
                StockMaterialMonthVO.class, StockMaterialMonthVO.Page.class, StockMaterialMonthExcelVO.class,
                ProductBarcodeVO.class, ProductBarcodeVO.Create.class, ProductBarcodeExcelVO.class,
                ProductBarcodeAddDTO.class, ProductBarcodeUpdateDTO.class,
                ProductPriceVO.class, ProductPriceVO.Create.class, ProductPriceExcelVO.class,
                ProductPriceAddDTO.class, ProductPriceUpdateDTO.class,
                ProductCustomerPriceVO.class, ProductCustomerPriceVO.Create.class, ProductCustomerPriceExcelVO.class,
                ProductCustomerPriceAddDTO.class, ProductCustomerPriceUpdateDTO.class,
                ProductItemTechFields.Consumption.class, ProductItemTechFields.ConsumptionCreate.class,
                ProductItemTechFields.Pack.class, ProductItemTechFields.PackCreate.class,
                ProductItemTechFields.Wash.class, ProductItemTechFields.WashCreate.class,
                ProductItemTechFields.Fee.class, ProductItemTechFields.FeeCreate.class,
                ProductItemTechFields.Grade.class, ProductItemTechFields.GradeCreate.class,
                ProductItemTechFields.Fitting.class, ProductItemTechFields.FittingCreate.class,
                ProductItemTechFields.Fill.class, ProductItemTechFields.FillCreate.class,
                ProductItemTechFields.Box.class, ProductItemTechFields.BoxCreate.class,
                CooperationFields.Buy.class, CooperationFields.BuyCreate.class,
                CooperationFields.Buyin.class, CooperationFields.BuyinCreate.class,
                CooperationFields.Buyreturn.class, CooperationFields.BuyreturnCreate.class,
                CooperationFields.Process.class, CooperationFields.ProcessCreate.class,
                CooperationFields.Fabricpick.class, CooperationFields.FabricpickCreate.class,
                CooperationFields.Accessorypick.class, CooperationFields.AccessorypickCreate.class,
                CooperationFields.Processin.class, CooperationFields.ProcessinCreate.class,
                CooperationFields.Processreturn.class, CooperationFields.ProcessreturnCreate.class,
                CooperationFields.Settle.class, CooperationFields.SettleCreate.class,
                CooperationFields.Material.class, CooperationFields.MaterialCreate.class,
                CooperationFields.Fabricissue.class, CooperationFields.FabricissueCreate.class,
                CooperationFields.Accessoryissue.class, CooperationFields.AccessoryissueCreate.class,
                CooperationFields.Fabricin.class, CooperationFields.FabricinCreate.class,
                CooperationFields.Accessoryin.class, CooperationFields.AccessoryinCreate.class,
                CooperationFields.Refund.class, CooperationFields.RefundCreate.class,
                CooperationFields.Consume.class, CooperationFields.ConsumeCreate.class,
                OutsideVO.class, OutsideVO.Event.class, OutsideExcelVO.class,
                BasicWarehouseRuleVO.class, BasicWarehouseRuleVO.Creation.class, BasicWarehouseRuleExcelVO.class,
                BasicWarehouseRuleAddDTO.class, BasicWarehouseRuleUpdateDTO.class, BasicWarehouseRuleUpdateDTO.Status.class,
                com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleFields.Quote.class,
                com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleFields.QuoteCreate.class,
                com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleFields.Order.class,
                com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleFields.OrderCreate.class,
                com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleFields.Schedule.class,
                com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleFields.ScheduleCreate.class,
                com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleFields.Review.class,
                com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleFields.ReviewCreate.class,
                com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleFields.Loan.class,
                com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleFields.LoanCreate.class,
                com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleFields.Progress.class,
                com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleFields.ProgressCreate.class,
                com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleFields.Capacity.class,
                com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleFields.CapacityCreate.class,
                com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleFields.Wage.class,
                com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleFields.WageCreate.class,
                SupplyFields.Schedule.class,
                SupplyFields.ScheduleCreate.class,
                // 产能及排期导出复用排产字段授权，工作日属性沿用日历查看权。
                ScheduleCapacityVO.class, ScheduleCapacityVO.Macro.class, ScheduleCapacityVO.Plan.class,
                ScheduleCapacityVO.Hours.class,
                com.diluxue.diplus.boot.module.business.schedule.domain.vo.ScheduleTeamVO.class,
                ScheduleExcelVO.class,
                SupplyFields.Progress.class,
                SupplyFields.ProgressCreate.class,
                SupplyFields.Outsource.class,
                SupplyFields.OutsourceCreate.class,
                SupplyFields.Accept.class,
                SupplyFields.AcceptCreate.class,
                SupplyFields.Settlement.class,
                SupplyFields.SettlementCreate.class,
                SupplyFields.Payment.class,
                SupplyFields.PaymentCreate.class,
                UserVO.class,
                UserAddDTO.class,
                UserUpdateDTO.class,
                UserGroupMemberVO.class,
                RoleSelectedVO.class,
                DepartmentVO.class,
                DepartmentTreeVO.class,
                ProductCategoryVO.class,
                ProductCategoryAddDTO.class,
                ProductCategoryUpdateDTO.class,
                ProductStyleVO.class,
                ProductStyleAddDTO.class,
                ProductStyleUpdateDTO.class,
                BizNoVO.class,
                MaterialCategoryVO.class,
                com.diluxue.diplus.boot.module.business.material.technique.domain.dto.MaterialTechniqueAddDTO.class,
                com.diluxue.diplus.boot.module.business.material.technique.domain.dto.MaterialTechniqueUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.material.technique.domain.vo.MaterialTechniqueVO.class,
                com.diluxue.diplus.boot.module.business.material.technique.domain.vo.MaterialTechniqueVO.Create.class,
                com.diluxue.diplus.boot.module.business.material.technique.domain.vo.MaterialTechniqueExcelVO.class,
                com.diluxue.diplus.boot.module.business.material.gallery.category.domain.dto.MaterialGalleryCategoryAddDTO.class,
                com.diluxue.diplus.boot.module.business.material.gallery.category.domain.dto.MaterialGalleryCategoryUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.material.gallery.category.domain.vo.MaterialGalleryCategoryVO.class,
                com.diluxue.diplus.boot.module.business.material.gallery.category.domain.vo.MaterialGalleryCategoryVO.Create.class,
                com.diluxue.diplus.boot.module.business.material.gallery.category.domain.vo.MaterialGalleryCategoryExcelVO.class,
                com.diluxue.diplus.boot.module.business.material.gallery.domain.dto.MaterialGalleryAddDTO.class,
                com.diluxue.diplus.boot.module.business.material.gallery.domain.dto.MaterialGalleryUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.material.gallery.domain.vo.MaterialGalleryVO.class,
                com.diluxue.diplus.boot.module.business.material.gallery.domain.vo.MaterialGalleryVO.Create.class,
                com.diluxue.diplus.boot.module.business.material.gallery.domain.vo.MaterialGalleryExcelVO.class,
                BasicCurrencyVO.class,
                BasicCurrencyExcelVO.class,
                BasicCountryVO.class,
                BasicCountryExcelVO.class,
                BasicCovenantVO.class,
                BasicBankAccountVO.class,
                ProductStandardVO.class,
                // 单据图片、图片备注、图片顺序沿用单头及 Creation 的三单变体，文件预览映射至图片字段。
                com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanVO.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanLineVO.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderVO.class,
                // BOM 子款候选按主款与子款分别裁剪。
                com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderVO.SuitChoice.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.ProductionBomVO.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.ProductionBomVO.Creation.class,
                com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionBomAddDTO.class,
                com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionBomUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.ProductionMeasurementVO.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.ProductionMeasurementVO.Creation.class,
                com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionMeasurementAddDTO.class,
                com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionMeasurementUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.ProductionRatioPlanVO.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.ProductionRatioPlanVO.Creation.class,
                com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionRatioPlanAddDTO.class,
                com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionRatioPlanUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.ProductionMilestoneVO.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.ProductionMilestoneVO.Creation.class,
                com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionMilestoneAddDTO.class,
                com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionMilestoneUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionMilestonePreviewDTO.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.ProductionMilestonePreviewVO.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.ProductionMilestonePreviewVO.Row.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.AdjustmentHistoryVO.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderVO.Creation.class,
                com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderAddDTO.class,
                com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.OrderLineVO.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.OrderLineVO.Creation.class,
                com.diluxue.diplus.boot.module.business.order.domain.dto.OrderLineAddDTO.class,
                com.diluxue.diplus.boot.module.business.order.domain.dto.OrderLineUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.OrderInstallmentVO.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.OrderInstallmentVO.Creation.class,
                com.diluxue.diplus.boot.module.business.order.domain.dto.OrderInstallmentAddDTO.class,
                com.diluxue.diplus.boot.module.business.order.domain.dto.OrderInstallmentUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.OrderExpenseVO.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.OrderExpenseVO.Creation.class,
                com.diluxue.diplus.boot.module.business.order.domain.dto.OrderExpenseAddDTO.class,
                com.diluxue.diplus.boot.module.business.order.domain.dto.OrderExpenseUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderExcelVO.class,
                BasicTransportVO.class,
                BasicCovenantVO.Creation.class,
                BasicBankAccountVO.Creation.class,
                ProductStandardVO.Creation.class,
                BasicTransportVO.Creation.class,
                BasicDeliveryAddressVO.class,
                BasicDeliveryAddressVO.Creation.class,
                BasicDeliveryCategoryVO.class,
                BasicDeliveryCategoryVO.Creation.class,
                BasicDeliveryCompanyVO.class,
                BasicDeliveryCompanyVO.Creation.class,
                PartnerSupplierAddressVO.class,
                PartnerSupplierAddressVO.Creation.class,
                BasicWarehouseVO.class,
                BasicWarehouseExcelVO.class,
                BasicWarehouseAddDTO.class,
                BasicWarehouseUpdateDTO.class,
                BasicLocationVO.class,
                BasicLocationExcelVO.class,
                BasicLocationAddDTO.class,
                BasicLocationUpdateDTO.class,
                BasicCompanyVO.class,
                BasicCovenantExcelVO.class,
                BasicBankAccountExcelVO.class,
                ProductStandardExcelVO.class,
                BasicTransportExcelVO.class,
                BasicDeliveryAddressExcelVO.class,
                BasicDeliveryCategoryExcelVO.class,
                BasicDeliveryCompanyExcelVO.class,
                PartnerSupplierAddressExcelVO.class,
                BasicCompanyExcelVO.class,
                MaterialConversionVO.class,
                MaterialItemVO.class,
                MaterialItemVO.CreateFields.class,
                MaterialItemParts.SpecView.class,
                MaterialItemParts.LocationView.class,
                MaterialItemParts.UnitView.class,
                MaterialItemExcelVO.class,
                ProductBrandVO.class,
                MaterialCategoryAddDTO.class,
                BasicCurrencyAddDTO.class,
                BasicCountryAddDTO.class,
                BasicCovenantAddDTO.class,
                BasicBankAccountAddDTO.class,
                ProductStandardAddDTO.class,
                BasicTransportAddDTO.class,
                BasicDeliveryAddressAddDTO.class,
                BasicDeliveryCategoryAddDTO.class,
                BasicDeliveryCompanyAddDTO.class,
                PartnerSupplierAddressAddDTO.class,
                BasicCompanyAddDTO.class,
                MaterialConversionAddDTO.class,
                MaterialItemAddDTO.class,
                ProductBrandAddDTO.class,
                MaterialCategoryUpdateDTO.class,
                BasicCurrencyUpdateDTO.class,
                BasicCountryUpdateDTO.class,
                BasicCovenantUpdateDTO.class,
                BasicBankAccountUpdateDTO.class,
                ProductStandardUpdateDTO.class,
                BasicTransportUpdateDTO.class,
                BasicDeliveryAddressUpdateDTO.class,
                BasicDeliveryCategoryUpdateDTO.class,
                BasicDeliveryCompanyUpdateDTO.class,
                PartnerSupplierAddressUpdateDTO.class,
                BasicCompanyUpdateDTO.class,
                MaterialConversionUpdateDTO.class,
                MaterialItemUpdateDTO.class,
                ProductBrandUpdateDTO.class,
                ProductColorCategoryVO.class,
                ProductColorCategoryAddDTO.class,
                ProductColorCategoryUpdateDTO.class,
                ProductColorVO.class,
                ProductColorAddDTO.class,
                ProductColorUpdateDTO.class,
                ProductSizeGroupVO.class,
                ProductSizeGroupAddDTO.class,
                ProductSizeGroupUpdateDTO.class,
                ProductSizeVO.class,
                ProductSizeAddDTO.class,
                ProductSizeUpdateDTO.class,
                ProductItemVO.class,
                ProductItemExcelVO.class,
                ProductItemColorVO.class,
                ProductItemSizeVO.class,
                ProductItemBrandVO.class,
                ProductItemCustomerVO.class,
                // 指定加工厂明细由款号明细组和档案引用权限共同控制。
                ProductItemFactoryVO.class,
                // 用料确认人、确认时间与状态独立只读，普通编辑不接收。
                ProductMaterialConfirmationVO.class,
                ProductItemImageVO.class,
                ProductItemAttachmentVO.class,
                ProductSetPartVO.class,
                ProductSetSkuVO.class,
                ProductSkuVO.class,
                ProductItemAddDTO.class,
                ProductItemUpdateDTO.class,
                // 往来单位公共日志、双树分类、加工类型、银行与收款账户、加工厂与生产线、供应商与子项及导出模型（34 个受控模型）
                PartnerLogVO.class,
                PartnerFactoryCategoryVO.class,
                PartnerFactoryCategoryAddDTO.class,
                PartnerFactoryCategoryUpdateDTO.class,
                PartnerSupplierCategoryVO.class,
                PartnerSupplierCategoryAddDTO.class,
                PartnerSupplierCategoryUpdateDTO.class,
                PartnerFactoryTypeVO.class,
                PartnerFactoryTypeAddDTO.class,
                PartnerFactoryTypeUpdateDTO.class,
                PartnerBankVO.class,
                PartnerBankAddDTO.class,
                PartnerBankUpdateDTO.class,
                PartnerAccountVO.class,
                PartnerAccountAddDTO.class,
                PartnerAccountUpdateDTO.class,
                PartnerFactoryVO.class,
                PartnerFactoryVO.CreateFields.class,
                PartnerFactoryAddDTO.class,
                PartnerFactoryUpdateDTO.class,
                PartnerFactoryExcelVO.class,
                PartnerFactoryLineVO.class,
                PartnerFactoryLineAddDTO.class,
                PartnerFactoryLineUpdateDTO.class,
                PartnerSupplierVO.class,
                PartnerSupplierVO.CreateFields.class,
                PartnerSupplierAddDTO.class,
                PartnerSupplierExternalAddDTO.class,
                PartnerSupplierExternalUpdateDTO.class,
                PartnerSupplierUpdateDTO.class,
                PartnerSupplierExcelVO.class,
                PartnerTranslationExcelVO.class,
                PartnerSupplierPayTypeVO.class,
                PartnerSupplierPayTypeAddDTO.class,
                PartnerSupplierPayTypeUpdateDTO.class,
                PartnerSupplierAttachmentVO.class,
                PartnerSupplierAttachmentAddDTO.class,
                PartnerSupplierAttachmentUpdateDTO.class,
                // 客户档案主视图、新增/编辑输入、普通与多语言受控导出及操作日志视图（6 个受控模型）
                OpenFields.OpenApp.class, OpenFields.OpenAppCreate.class, OpenFields.OpenCall.class,
                CustomerArchiveVO.class,
                CustomerAddressVO.class,
                CustomerArchiveVO.CreateFields.class,
                CustomerArchiveAddDTO.class,
                CustomerArchiveUpdateDTO.class,
                CustomerExcelVO.class,
                CustomerTranslationExcelVO.class,
                CustomerLogVO.class,
                // 工序档案领域：工序组、工序分类、工序主档与部位档案全部受控模型（20 个受控模型）
                ProcessGroupVO.class,
                ProcessGroupAddDTO.class,
                ProcessGroupUpdateDTO.class,
                ProcessGroupExcelVO.class,
                ProcessGroupLogVO.class,
                ProcessCategoryVO.class,
                ProcessCategoryAddDTO.class,
                ProcessCategoryUpdateDTO.class,
                ProcessCategoryLogVO.class,
                ProcessOperationVO.class,
                ProcessOperationPartItemVO.class,
                ProcessOperationAddDTO.class,
                ProcessOperationUpdateDTO.class,
                ProcessOperationExcelVO.class,
                ProcessOperationLogVO.class,
                ProcessPartVO.class,
                ProcessPartAddDTO.class,
                ProcessPartUpdateDTO.class,
                ProcessPartExcelVO.class,
                ProcessPartLogVO.class,
                com.diluxue.diplus.boot.module.business.process.incoming.domain.dto.ProcessIncomingAddDTO.class,
                com.diluxue.diplus.boot.module.business.process.incoming.domain.dto.ProcessIncomingUpdateDTO.class,
                com.diluxue.diplus.boot.module.business.process.incoming.domain.vo.ProcessIncomingVO.class,
                com.diluxue.diplus.boot.module.business.process.incoming.domain.vo.ProcessIncomingVO.Create.class,
                com.diluxue.diplus.boot.module.business.process.incoming.domain.vo.ProcessIncomingExcelVO.class,
                // 外发工序主视图、新增/编辑输入、全量导出及受控变更日志视图（5 个受控模型）
                ProcessOutsourceVO.class,
                ProcessOutsourceAddDTO.class,
                ProcessOutsourceUpdateDTO.class,
                ProcessOutsourceExcelVO.class,
                ProcessOutsourceLogVO.class,
                // 产品基础 3 档案（套装部位、工艺说明及分类、尺寸部位及分类）全部受控模型（22 个受控模型）
                ProductSuitPartVO.class,
                ProductSuitPartAddDTO.class,
                ProductSuitPartUpdateDTO.class,
                ProductSuitPartExcelVO.class,
                ProductSuitPartLogVO.class,
                ProductCraftCategoryVO.class,
                ProductCraftCategoryAddDTO.class,
                ProductCraftCategoryUpdateDTO.class,
                ProductCraftCategoryLogVO.class,
                ProductCraftVO.class,
                ProductCraftAddDTO.class,
                ProductCraftUpdateDTO.class,
                ProductCraftExcelVO.class,
                ProductCraftLogVO.class,
                ProductSizePartCategoryVO.class,
                ProductSizePartCategoryAddDTO.class,
                ProductSizePartCategoryUpdateDTO.class,
                ProductSizePartCategoryLogVO.class,
                ProductSizePartVO.class,
                ProductSizePartMatrixVO.SizeColumnVO.class,
                ProductSizePartExcelVO.class,
                ProductSizePartLogVO.class,
                // 款工艺路线（第 2 阶段注册）：明细行主模型、聚合审核头、整款详情及子款候选、左侧款号摘要、变更日志（6 个受控模型）
                ProductItemRouteVO.class,
                ProductItemRouteHeaderVO.class,
                ProductItemRouteDetailVO.class,
                ProductItemRouteDetailVO.SubItemOptionVO.class,
                ProductItemRouteItemSummaryVO.class,
                ProductItemRouteLogVO.class,
                // 物料超数控制（第 3 阶段注册）：左侧供应商摘要、规则主输出、全量导出与变更日志（4 个受控模型）
                MaterialOverageControlSupplierVO.class,
                MaterialOverageControlVO.class,
                MaterialOverageControlExcelVO.class,
                MaterialOverageControlLogVO.class,
                // 只读工作台与外部来源入口共用展示目录，首次接收单独授权。
                ExternalRecordVO.class, ExternalRecordLineVO.class, ExternalRecordCreation.class,
                ExternalRecordAddDTO.class, ExternalRecordEditDTO.class, ExternalRecordActionDTO.class, ExternalRecordUpdateDTO.class,
                // 排产档案三档（生产节点、生产流程、生产周期）全部主从受控模型与导出模型（18 个受控模型）
                ApsNodeVO.class,
                ApsNodeAddDTO.class,
                ApsNodeUpdateDTO.class,
                ApsNodeExcelVO.class,
                ApsWorkflowVO.class,
                ApsWorkflowAddDTO.class,
                ApsWorkflowUpdateDTO.class,
                ApsWorkflowRowVO.class,
                ApsWorkflowRowVO.Child.class,
                ApsWorkflowCalculationVO.class,
                ApsWorkflowCalculationVO.Term.class,
                ApsWorkflowExcelVO.class,
                ApsPeriodVO.class,
                ApsPeriodAddDTO.class,
                ApsPeriodUpdateDTO.class,
                ApsPeriodRowVO.class,
                ApsPeriodRowVO.Child.class,
                ApsPeriodExcelVO.class
        );
        // 同步绑定静态默认注册表，使静态导出入口与主 JSON 配置复用同一份只读映射。
        FieldAccess.setDefault(access);
        return access;
    }



    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                .excludePathPatterns(SwaggerConfig.SWAGGER_WHITELIST)
                .addPathPatterns("/**");
        registry.addInterceptor(pageSizeInterceptor).addPathPatterns("/**");
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("doc.html").addResourceLocations("classpath:/META-INF/resources/");
        registry.addResourceHandler("/webjars/**").addResourceLocations("classpath:/META-INF/resources/webjars/");
    }

}

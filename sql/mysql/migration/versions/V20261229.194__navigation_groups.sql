-- V20261229.194 导航分组。依赖 .130、.131、.134 以及本批新增菜单。仅调整目录、名称及顺序。
-- 先备份并暂停菜单和授权写入；同一连接使用严格模式。遇错立即停止并 ROLLBACK，禁止强制继续。
-- 现有页面主键、路由、组件、功能点和授权不变。目录只用于导航，不向任何账号自动授权。
START TRANSACTION;
-- 依次为菜单编码、类型、原父编码/顺序/名称、新父编码/顺序/名称、原路径，顶级的父编码为空。
SET @nav_map = '[
  ["MESSAGE",2,"SUPPORT_ROOT",30,"消息管理","SUPPORT_ROOT",40,"消息管理","/support/message/list"],
  ["SUPPORT_CHANGE_LOG",2,"SUPPORT_ROOT",60,"更新日志","SUPPORT_ROOT",70,"更新日志","/support/change-log/list"],
  ["SUPPORT_CODE_GENERATOR",2,"SUPPORT_ROOT",170,"代码生成","SUPPORT_MAINTENANCE_ROOT",40,"代码生成","/support/code-generator/list"],
  ["SUPPORT_CONFIG",2,"SUPPORT_ROOT",110,"参数配置","SUPPORT_SETTINGS_ROOT",10,"参数配置","/support/config/list"],
  ["SUPPORT_DATA_CHANGE_LOG",2,"SUPPORT_ROOT",90,"数据变更","LOG_ROOT",30,"数据变更","/support/data-change-log/list"],
  ["SUPPORT_ERROR_LOG",2,"SUPPORT_ROOT",100,"错误日志","LOG_ROOT",40,"错误日志","/support/error-log/list"],
  ["SUPPORT_FEEDBACK",2,"SUPPORT_ROOT",50,"意见反馈","SUPPORT_ROOT",60,"意见反馈","/support/feedback/list"],
  ["SUPPORT_FILE",2,"SUPPORT_ROOT",20,"文件管理","SUPPORT_ROOT",30,"文件管理","/support/file/list"],
  ["SUPPORT_HEART_BEAT",2,"SUPPORT_ROOT",140,"服务心跳","SUPPORT_MAINTENANCE_ROOT",10,"服务心跳","/support/heart-beat/list"],
  ["SUPPORT_HELP_DOC_MANAGEMENT",2,"SUPPORT_ROOT",40,"帮助中心","SUPPORT_ROOT",50,"帮助中心","/support/help-doc/management/list"],
  ["SUPPORT_LOGIN_LOG",2,"SUPPORT_ROOT",70,"登录日志","LOG_ROOT",10,"登录日志","/support/login-log/list"],
  ["SUPPORT_OPERATE_LOG",2,"SUPPORT_ROOT",80,"操作日志","LOG_ROOT",20,"操作日志","/support/operate-log/list"],
  ["SUPPORT_RELOAD",2,"SUPPORT_ROOT",160,"热加载","SUPPORT_MAINTENANCE_ROOT",30,"热加载","/support/reload/list"],
  ["SUPPORT_CACHE",2,"SUPPORT_ROOT",150,"缓存管理","SUPPORT_MAINTENANCE_ROOT",20,"缓存管理","/support/cache/list"],
  ["SUPPORT_LEVEL3PROTECT_CONFIG",2,"SUPPORT_ROOT",120,"安全配置","SUPPORT_SETTINGS_ROOT",40,"安全配置","/support/level3protect/config/index"],
  ["SUPPORT_API_ENCRYPT",2,"SUPPORT_ROOT",130,"接口加密","SUPPORT_SETTINGS_ROOT",50,"接口加密","/support/api-encrypt/api-encrypt-index"],
  ["LOG_ROOT",1,"",300,"日志管理","SUPPORT_ROOT",80,"日志管理","/log"],
  ["PRODUCT_ROOT",1,"ARCHIVE_ROOT",100,"产品档案","ARCHIVE_ROOT",80,"产品档案","/business/product"],
  ["PRODUCT_CATEGORY",2,"BASIC_ROOT",20,"款号分类","PRODUCT_ROOT",10,"款号分类","/business/product/category/list"],
  ["PRODUCT_STYLE",2,"PRODUCT_ROOT",40,"款式风格","PRODUCT_ROOT",30,"款式风格","/business/product/style/list"],
  ["PRODUCT_BRAND",2,"PRODUCT_ROOT",30,"品牌档案","PRODUCT_ROOT",20,"品牌档案","/business/product/brand/list"],
  ["PRODUCT_COLOR",2,"PRODUCT_ROOT",10,"颜色档案","PRODUCT_ROOT",40,"颜色档案","/business/product/color/list"],
  ["PRODUCT_SIZE_GROUP",2,"PRODUCT_ROOT",20,"尺码组档案","PRODUCT_ROOT",50,"尺码组档案","/business/product/size-group/list"],
  ["PARTNER_FACTORY",2,"ARCHIVE_ROOT",50,"加工厂档案","ARCHIVE_ROOT",40,"加工厂档案","/business/partner/factory/list"],
  ["PARTNER_SUPPLIER",2,"ARCHIVE_ROOT",70,"供应商档案","ARCHIVE_ROOT",60,"供应商档案","/business/partner/supplier/list"],
  ["CUSTOMER_ARCHIVE",2,"ARCHIVE_ROOT",60,"客户档案","ARCHIVE_ROOT",50,"客户档案","/business/customer/list"],
  ["ARCHIVE_PROCESS_ROOT",1,"ARCHIVE_ROOT",110,"工序档案","ARCHIVE_ROOT",100,"工序与部位","/business/archive/process"],
  ["BASIC_WAREHOUSE",2,"BASIC_ROOT",40,"仓库档案","SUPPLY_WAREHOUSE_ROOT",10,"仓库档案","/business/basic/warehouse/list"],
  ["BASIC_ROOT",1,"ARCHIVE_ROOT",90,"基础档案","ARCHIVE_ROOT",150,"基础档案","/business/basic"],
  ["BASIC_TRANSPORT",2,"BASIC_ROOT",80,"运输方式档案","ARCHIVE_LOGISTICS_ROOT",10,"运输方式档案","/business/basic/transport/list"],
  ["BASIC_CURRENCY",2,"BASIC_ROOT",110,"币种档案","BASIC_ROOT",40,"币种档案","/business/basic/currency/list"],
  ["BASIC_DELIVERY_ADDRESS",2,"BASIC_ROOT",140,"送货地址档案","ARCHIVE_LOGISTICS_ROOT",40,"送货地址档案","/business/basic/delivery-address/list"],
  ["BASIC_COUNTRY",2,"BASIC_ROOT",70,"国家地区档案","BASIC_ROOT",30,"国家地区档案","/business/basic/country/list"],
  ["BASIC_DELIVERY_CATEGORY",2,"BASIC_ROOT",150,"送货公司分类","ARCHIVE_LOGISTICS_ROOT",20,"送货公司分类","/business/basic/delivery-category/list"],
  ["BASIC_COMPANY",2,"BASIC_ROOT",100,"公司档案","BASIC_ROOT",20,"公司档案","/business/basic/company/list"],
  ["SUPPLY_SUBJECT",2,"SUPPLY_SETTLEMENT_ROOT",40,"凭证科目","FINANCE_ACCOUNTING_ROOT",20,"凭证科目","/business/supply/subject/list"],
  ["SUPPLY_RECEIPT_ROOT",1,"MATERIAL_ROOT",30,"收货与入库","MATERIAL_ROOT",40,"收货与入库","/business/supply/receipt"],
  ["SUPPLY_HOLD",2,"MATERIAL_STOCK_ROOT",60,"库存抵扣","MATERIAL_ISSUE_ROOT",10,"库存抵扣","/business/supply/hold/list"],
  ["SUPPLY_TRANSIT",2,"MATERIAL_STOCK_ROOT",70,"在途抵扣","MATERIAL_ISSUE_ROOT",20,"在途抵扣","/business/supply/transit/list"],
  ["SUPPLY_ISSUE",2,"MATERIAL_STOCK_ROOT",80,"生产领料","MATERIAL_ISSUE_ROOT",30,"生产领料","/business/supply/issue/list"],
  ["SUPPLY_EXTRA",2,"MATERIAL_STOCK_ROOT",90,"生产补料","MATERIAL_ISSUE_ROOT",40,"生产补料","/business/supply/extra/list"],
  ["SUPPLY_REFUND",2,"MATERIAL_STOCK_ROOT",100,"生产退料","MATERIAL_ISSUE_ROOT",50,"生产退料","/business/supply/refund/list"],
  ["SUPPLY_BOM",2,"ORDER_PRODUCTION_ROOT",30,"BOM 版本","ORDER_PRODUCTION_ROOT",50,"BOM 版本","/business/supply/bom/list"],
  ["SUPPLY_SUBSTITUTE",2,"ORDER_PRODUCTION_ROOT",40,"替代料审批","ORDER_PRODUCTION_ROOT",60,"替代料审批","/business/supply/substitute/list"],
  ["SUPPLY_RATE",2,"SUPPLY_BOM_ROOT",10,"工价审批","SUPPLY_BOM_ROOT",40,"工价审批","/business/supply/rate/list"],
  ["SUPPLY_SCHEDULE",2,"SUPPLY_BOM_ROOT",20,"生产排产","SUPPLY_BOM_ROOT",30,"生产排产","/business/supply/schedule/list"],
  ["SUPPLY_PROGRESS",2,"SUPPLY_BOM_ROOT",30,"生产报工","SUPPLY_BOM_ROOT",70,"生产报工","/business/supply/progress/list"],
  ["SUPPLY_OUTSOURCE",2,"SUPPLY_BOM_ROOT",40,"外发加工","SUPPLY_BOM_ROOT",80,"外发加工","/business/supply/outsource/list"],
  ["SUPPLY_ACCEPT",2,"SUPPLY_BOM_ROOT",50,"外发验收","SUPPLY_BOM_ROOT",90,"外发验收","/business/supply/accept/list"],
  ["MATERIAL_CATEGORY",2,"BASIC_ROOT",30,"物料分类","ARCHIVE_MATERIAL_ROOT",10,"物料分类","/business/material/category/list"],
  ["MATERIAL_CONVERSION",2,"BASIC_ROOT",120,"单位换算","ARCHIVE_MATERIAL_ROOT",20,"单位换算","/business/material/conversion/list"],
  ["SUPPORT_BIZ_NO",2,"SUPPORT_ROOT",10,"通用单号","SUPPORT_ROOT",20,"通用单号","/support/biz-no/list"],
  ["PRODUCT_SUIT_PART",2,"PRODUCT_ROOT",50,"套装部位档案","PRODUCT_ROOT",70,"套装部位档案","/business/product/suit-part/list"],
  ["PRODUCT_SIZE_PART",2,"PRODUCT_ROOT",60,"尺寸部位档案","PRODUCT_ROOT",80,"尺寸部位档案","/business/product/size-part/list"],
  ["PRODUCT_CRAFT",2,"PRODUCT_ROOT",80,"工艺说明","PRODUCT_ROOT",100,"工艺说明","/business/product/craft/list"],
  ["PRODUCT_ITEM_ROUTE",2,"BASIC_ROOT",60,"款工艺路线","PRODUCT_ROOT",120,"款工艺路线","/business/product/item-route/list"],
  ["MATERIAL_OVERAGE_CONTROL",2,"ARCHIVE_ROOT",40,"物料超数控制","ARCHIVE_MATERIAL_ROOT",30,"物料超数控制","/business/material/overage-control/list"],
  ["MATERIAL_FABRIC_ROOT",1,"MATERIAL_ROOT",10,"面料管理","MATERIAL_ROOT",20,"面料管理",null],
  ["MATERIAL_ACCESSORY_ROOT",1,"MATERIAL_ROOT",20,"辅料管理","MATERIAL_ROOT",30,"辅料管理",null],
  ["MATERIAL_STOCK_ROOT",1,"MATERIAL_ROOT",40,"库存管理","MATERIAL_ROOT",60,"库存查询与预警",null],
  ["PARTNER_ROOT",1,"ARCHIVE_ROOT",80,"往来单位","ARCHIVE_ROOT",70,"往来单位","/business/partner"],
  ["BASIC_DELIVERY_COMPANY",2,"BASIC_ROOT",160,"送货公司档案","ARCHIVE_LOGISTICS_ROOT",30,"送货公司档案","/business/basic/delivery-company/list"],
  ["BASIC_COVENANT",2,"BASIC_ROOT",130,"合同条款档案","ARCHIVE_CONTRACT_ROOT",30,"合同条款档案","/business/basic/covenant/list"],
  ["BASIC_BANK_ACCOUNT",2,"BASIC_ROOT",90,"银行账号档案","ARCHIVE_CONTRACT_ROOT",50,"银行账号档案","/business/basic/bank-account/list"],
  ["PRODUCT_STANDARD",2,"PRODUCT_ROOT",70,"执行标准档案","PRODUCT_ROOT",90,"执行标准档案","/business/product/standard/list"],
  ["PRODUCTION_ORDER",2,"ORDER_PRODUCTION_ROOT",10,"生产订单","ORDER_PRODUCTION_ROOT",20,"生产订单","/business/order/production-order/list"],
  ["MATERIAL_PLAN",2,"ORDER_PRODUCTION_ROOT",20,"订单物料计划","ORDER_PRODUCTION_ROOT",40,"订单物料计划","/business/order/material-plan/list"],
  ["SAMPLE_QUOTE",2,"DEVELOPMENT_ROOT",10,"报价单","DEVELOPMENT_ROOT",60,"报价单","/business/sample/quote/list"],
  ["STOCK_TRANSFER",2,"MATERIAL_STOCK_ROOT",110,"库存调拨单","MATERIAL_CONTROL_ROOT",10,"库存调拨单","/business/stock/transfer/list"],
  ["STOCK_COUNT",2,"MATERIAL_STOCK_ROOT",120,"库存盘点单","MATERIAL_CONTROL_ROOT",20,"库存盘点单","/business/stock/count/list"],
  ["STOCK_ADJUST",2,"MATERIAL_STOCK_ROOT",130,"库存调整单","MATERIAL_CONTROL_ROOT",30,"库存调整单","/business/stock/adjust/list"],
  ["STOCK_OTHERIN",2,"MATERIAL_STOCK_ROOT",140,"其他入库单","MATERIAL_CONTROL_ROOT",40,"其他入库单","/business/stock/otherin/list"],
  ["STOCK_OTHEROUT",2,"MATERIAL_STOCK_ROOT",150,"其他出库单","MATERIAL_CONTROL_ROOT",50,"其他出库单","/business/stock/otherout/list"],
  ["STOCK_SALE",2,"FINISHED_OUT_ROOT",20,"成品销售出库单","FINISHED_OUT_ROOT",40,"成品销售出库单","/business/stock/sale/list"],
  ["BASIC_WAREHOUSE_RULE",2,"BASIC_ROOT",50,"默认仓库规则","SUPPLY_WAREHOUSE_ROOT",20,"默认仓库规则","/business/basic/warehouse-rule/list"],
  ["STOCK_SALERETURN",2,"FINISHED_OUT_ROOT",30,"客户退货单","FINISHED_OUT_ROOT",50,"客户退货单","/business/stock/salereturn/list"],
  ["SALES_ORDER",2,"ORDER_ROOT",10,"销售订单","ORDER_ROOT",20,"销售订单","/business/sales/order/list"],
  ["FINANCE_RECEIVABLESTATEMENT",2,"FINANCE_RECEIVABLE_ROOT",40,"应收对账单","FINANCE_RECEIVABLE_ROOT",50,"应收对账单","/business/finance/receivablestatement/list"],
  ["FINANCE_RECEIPT",2,"FINANCE_RECEIVABLE_ROOT",50,"收款单","FINANCE_RECEIVABLE_ROOT",60,"收款单","/business/finance/receipt/list"],
  ["SAMPLE_ROOT",1,"DEVELOPMENT_ROOT",20,"样品管理","DEVELOPMENT_ROOT",50,"样品管理",null],
  ["ORDER_PRODUCTION_ROOT",1,"ORDER_ROOT",20,"生产订单","ORDER_ROOT",40,"生产订单与计划",null],
  ["QUALITY_INSPECTION_ROOT",1,"QUALITY_ROOT",10,"检验管理","QUALITY_ROOT",30,"检验管理",null],
  ["MPS_ORDER",2,"SUPPLY_BOM_ROOT",5,"生产制单","SUPPLY_BOM_ROOT",10,"生产制单","/business/mps/order/list"],
  ["BASIC_WORKDAY",2,"BASIC_ROOT",170,"年月周工作日历","BASIC_ROOT",50,"年月周工作日历","/business/workday/list"],
  ["MPS_COST",2,"SUPPLY_SETTLEMENT_ROOT",15,"制单成本核算","FINANCE_COST_ROOT",10,"制单成本核算","/business/cost/list"],
  ["ORDER_TASK",2,"ORDER_PRODUCTION_ROOT",15,"订单任务与审批待办","ORDER_PRODUCTION_ROOT",30,"订单任务与审批待办","/business/tasks/list"],
  ["FINISHED_INSPECTION",2,"QUALITY_INSPECTION_ROOT",40,"成品检验单","QUALITY_INSPECTION_ROOT",60,"成品检验单","/business/quality/finished/list"],
  ["MATERIAL_PRICING",2,"MATERIAL_ROOT",50,"阶梯损耗与采购价","MATERIAL_ROOT",10,"阶梯损耗与采购价","/business/material/pricing/list"],
  ["ARCHIVE_APS_ROOT",1,"ARCHIVE_ROOT",65,"排产档案","ARCHIVE_ROOT",110,"排产档案","/business/archive/aps"],
  ["BUSINESS_AUTOMATION",2,"BASIC_ROOT",105,"公司自动化配置","SUPPORT_SETTINGS_ROOT",20,"公司自动化配置","/business/automation/list"],
  ["FINANCE_VOUCHER",2,"SUPPLY_SETTLEMENT_ROOT",200,"记账凭证","FINANCE_ACCOUNTING_ROOT",40,"记账凭证","/business/finance/voucher/list"],
  ["FINANCE_BOOK",2,"SUPPLY_SETTLEMENT_ROOT",210,"财务账套","FINANCE_ACCOUNTING_ROOT",10,"财务账套","/business/finance/book/list"],
  ["FINANCE_TEMPLATE",2,"SUPPLY_SETTLEMENT_ROOT",220,"制证模板","FINANCE_ACCOUNTING_ROOT",30,"制证模板","/business/finance/template/list"],
  ["ATTENDANCE_RULE",2,"BASIC_ROOT",200,"考勤规则","PERSONNEL_ROOT",40,"考勤规则","/business/attendance/rule/list"],
  ["ATTENDANCE_RECORD",2,"BASIC_ROOT",210,"考勤与人事","PERSONNEL_ROOT",50,"考勤与人事","/business/attendance/record/list"],
  ["ATTENDANCE_SUMMARY",2,"BASIC_ROOT",220,"日月考勤","PERSONNEL_ROOT",60,"日月考勤","/business/attendance/summary/list"],
  ["STOCK_FRAME",2,"MATERIAL_STOCK_ROOT",200,"辅料唯一码与装框","MATERIAL_ACCESSORY_ROOT",35,"辅料唯一码与装框","/business/stock/frame/list"],
  ["BASIC_CONTRACT_PARTY",2,"BASIC_ROOT",230,"合同主体","ARCHIVE_CONTRACT_ROOT",10,"合同主体","/business/basic/contract-party/list"],
  ["BASIC_CONTRACT_TITLE",2,"BASIC_ROOT",240,"合同抬头","ARCHIVE_CONTRACT_ROOT",20,"合同抬头","/business/basic/contract-title/list"],
  ["BASIC_AGREEMENT",2,"BASIC_ROOT",250,"往来框架协议","ARCHIVE_CONTRACT_ROOT",40,"往来框架协议","/business/basic/agreement/list"],
  ["BASIC_CAPACITY",2,"BASIC_ROOT",260,"工厂产能计划","SUPPLY_BOM_ROOT",20,"工厂产能计划","/business/basic/capacity/list"],
  ["COST_SHARE",2,"SUPPLY_SETTLEMENT_ROOT",230,"成本分摊","FINANCE_COST_ROOT",20,"成本分摊","/business/cost/share/list"],
  ["ORDER_CUSTOM",2,"ORDER_PRODUCTION_ROOT",200,"定制单与生产通知","ORDER_PRODUCTION_ROOT",10,"定制单与生产通知","/business/order/custom/list"],
  ["BASIC_FREIGHT",2,"BASIC_ROOT",270,"分段运价","ARCHIVE_LOGISTICS_ROOT",50,"分段运价","/business/basic/freight/list"],
  ["BASIC_TRADE",2,"BASIC_ROOT",280,"港口与进出口费用","ARCHIVE_LOGISTICS_ROOT",60,"港口与进出口费用","/business/basic/trade/list"],
  ["CUTTING_PLAN",2,"SUPPLY_BOM_ROOT",200,"裁剪计划与工票","SUPPLY_BOM_ROOT",50,"裁剪计划与工票","/business/cutting/plan/list"],
  ["DISPATCH_JOB",2,"SUPPLY_BOM_ROOT",210,"工序派工","SUPPLY_BOM_ROOT",60,"工序派工","/business/dispatch/list"],
  ["PRODUCT_IMAGE_SEARCH",2,"PRODUCT_ROOT",200,"以图检索","DEVELOPMENT_ROOT",30,"以图检索","/business/product/image-search/list"],
  ["STOCK_INCOMING",2,"MATERIAL_STOCK_ROOT",210,"客供来料加工","COOPERATION_ROOT",40,"客供来料加工","/business/stock/incoming/list"],
  ["STOCK_DELIVERY_MONTH",2,"MATERIAL_STOCK_ROOT",220,"送货月结","SUPPLY_RECEIPT_ROOT",50,"送货月结","/business/stock/delivery-month/list"],
  ["PRODUCT_PATTERN",2,"PRODUCT_ROOT",210,"版单与版型","DEVELOPMENT_ROOT",40,"版单与版型","/business/product/pattern/list"],
  ["PRODUCT_CRAFT_BANK",2,"PRODUCT_ROOT",220,"工艺库","PRODUCT_ROOT",110,"工艺库","/business/product/craft-bank/list"],
  ["FINANCE_MONTH_COST",2,"SUPPLY_SETTLEMENT_ROOT",240,"成本盘点与金额月结","FINANCE_COST_ROOT",30,"成本盘点与金额月结","/business/finance/month-cost/list"],
  ["SALES_PACKAGING",2,"ORDER_ROOT",200,"客户包装与短溢","ORDER_ROOT",30,"客户包装与短溢","/business/sales/packaging/list"],
  ["STOCK_PACKING",2,"FINISHED_BARCODE_ROOT",210,"成品装箱与稽查","FINISHED_OUT_ROOT",20,"成品装箱与稽查","/business/stock/packing/list"],
  ["BASIC_PALLET",2,"BASIC_ROOT",290,"托盘档案","SUPPLY_WAREHOUSE_ROOT",30,"托盘档案","/business/basic/pallet/list"],
  ["BASIC_PURPOSE",2,"BASIC_ROOT",300,"结算用途","ARCHIVE_CONTRACT_ROOT",70,"结算用途","/business/basic/purpose/list"],
  ["BASIC_PAY_METHOD",2,"BASIC_ROOT",310,"付款方式","ARCHIVE_CONTRACT_ROOT",60,"付款方式","/business/basic/pay-method/list"],
  ["PARTNER_ACCOUNT_CHANGE",2,"PARTNER_ROOT",200,"收款账户变更","SRM_ROOT",50,"收款账户变更","/business/partner/account-change/list"],
  ["PERFORMANCE_ACCOUNT",2,"SUPPLY_SETTLEMENT_ROOT",250,"绩效与额外奖励","PERSONNEL_ROOT",80,"绩效与额外奖励","/business/performance/account/list"],
  ["PERFORMANCE_RULE",2,"BASIC_ROOT",320,"岗位绩效与工龄奖","PERSONNEL_ROOT",70,"岗位绩效与工龄奖","/business/performance/rule/list"],
  ["PERSONNEL_EMPLOYEE",2,"BASIC_ROOT",330,"业务员工","PERSONNEL_ROOT",10,"业务员工","/business/personnel/employee/list"],
  ["PERSONNEL_TEAM",2,"BASIC_ROOT",340,"生产班组","PERSONNEL_ROOT",20,"生产班组","/business/personnel/team/list"],
  ["PERSONNEL_CAPACITY",2,"BASIC_ROOT",350,"班组日人力","PERSONNEL_ROOT",30,"班组日人力","/business/personnel/capacity/list"],
  ["QUALITY_PHYSICAL",2,"QUALITY_INSPECTION_ROOT",200,"理化待转与物测单","QUALITY_INSPECTION_ROOT",40,"理化待转与物测单","/business/quality/physical/list"],
  ["PIECE_STOCK",2,"FINISHED_STOCK_ROOT",200,"裁片与半成品专账","SUPPLY_BOM_ROOT",100,"裁片与半成品专账","/business/pieces/stock/list"],
  ["QUALITY_CRITERION",2,"QUALITY_ROOT",200,"检验项目与工艺不良","QUALITY_ROOT",10,"检验项目与工艺不良","/business/quality/criterion/list"],
  ["FINANCE_RECEIVABLEEXPENSE",2,"FINANCE_RECEIVABLE_ROOT",200,"应收异常费用单","FINANCE_RECEIVABLE_ROOT",40,"应收异常费用单","/business/finance/receivableexpense/list"],
  ["STOCK_CONSUMECOUNT",2,"MATERIAL_STOCK_ROOT",300,"易耗品盘点单","CONSUMABLE_STOCK_ROOT",50,"易耗品盘点单","/business/stock/consumecount/list"],
  ["STOCK_CONSUMEIN",2,"MATERIAL_STOCK_ROOT",270,"易耗品入库单","CONSUMABLE_STOCK_ROOT",20,"易耗品入库单","/business/stock/consumein/list"],
  ["STOCK_CONSUMEOUT",2,"MATERIAL_STOCK_ROOT",280,"易耗品出库单","CONSUMABLE_STOCK_ROOT",30,"易耗品出库单","/business/stock/consumeout/list"],
  ["STOCK_CONSUMETRANSFER",2,"MATERIAL_STOCK_ROOT",290,"易耗品调拨单","CONSUMABLE_STOCK_ROOT",40,"易耗品调拨单","/business/stock/consumetransfer/list"],
  ["STOCK_TOOLCOUNT",2,"MATERIAL_STOCK_ROOT",260,"工具盘点单","TOOL_STOCK_ROOT",50,"工具盘点单","/business/stock/toolcount/list"],
  ["STOCK_TOOLIN",2,"MATERIAL_STOCK_ROOT",230,"工具入库单","TOOL_STOCK_ROOT",20,"工具入库单","/business/stock/toolin/list"],
  ["STOCK_TOOLOUT",2,"MATERIAL_STOCK_ROOT",240,"工具出库单","TOOL_STOCK_ROOT",30,"工具出库单","/business/stock/toolout/list"],
  ["STOCK_TOOLTRANSFER",2,"MATERIAL_STOCK_ROOT",250,"工具调拨单","TOOL_STOCK_ROOT",40,"工具调拨单","/business/stock/tooltransfer/list"],
  ["DESIGN_TASK",2,"DEVELOPMENT_ROOT",200,"设计师任务","DEVELOPMENT_ROOT",10,"设计师任务","/business/project/design/list"],
  ["BID_PROJECT",2,"DEVELOPMENT_ROOT",210,"招投标项目","ORDER_ROOT",10,"招投标项目","/business/project/bid/list"],
  ["STOCK_MOVEMENT",2,"FINISHED_STOCK_ROOT",210,"收发单据分析","DATA_MATERIAL_REPORT_ROOT",20,"收发单据分析","/business/stock/movement/list"],
  ["PRODUCT_PRICE_RATIO",2,"PRODUCT_ROOT",230,"价格系数","DEVELOPMENT_ROOT",70,"价格系数","/business/product/price-ratio/list"],
  ["PRODUCT_SIZE_TRANSLATE",2,"PRODUCT_ROOT",240,"码制翻译","PRODUCT_ROOT",60,"码制翻译","/business/product/size-translate/list"],
  ["PRODUCT_APPLICATION",2,"ARCHIVE_ROOT",200,"款号申请","DEVELOPMENT_ROOT",20,"款号申请","/business/product/application/list"],
  ["MATERIAL_DEVELOPMENT",2,"MATERIAL_FABRIC_ROOT",200,"面料开发单","MATERIAL_FABRIC_ROOT",5,"面料开发单","/business/material/development/list"],
  ["STOCK_TOOL",2,"MATERIAL_STOCK_ROOT",310,"工具库存台账","TOOL_STOCK_ROOT",10,"工具库存台账","/business/stock/tool/list"],
  ["STOCK_CONSUME",2,"MATERIAL_STOCK_ROOT",320,"易耗品库存台账","CONSUMABLE_STOCK_ROOT",10,"易耗品库存台账","/business/stock/consume/list"],
  ["FINANCE_TRADE_FEE",2,"SUPPLY_SETTLEMENT_ROOT",260,"进出口发票与费用申请","SUPPLY_SETTLEMENT_ROOT",40,"进出口发票与费用申请","/business/finance/tradefee/list"],
  ["STOCK_TRANSPORT",2,"FINISHED_OUT_ROOT",200,"预约与装运","FINISHED_OUT_ROOT",30,"预约与装运","/business/stock/transport/list"],
  ["WORKPAY_SHEET",2,"SUPPLY_BOM_ROOT",220,"工票计件与工资月结","SUPPLY_BOM_ROOT",110,"工票计件与工资月结","/business/workpay/sheet/list"],
  ["QUALITY_WORKSHOP",2,"QUALITY_INSPECTION_ROOT",210,"车间质检任务","QUALITY_INSPECTION_ROOT",50,"车间质检任务","/business/quality/workshop/list"],
  ["SRM_DIRECTORY",2,"PARTNER_ROOT",210,"供货分类","SRM_ROOT",20,"供货分类","/business/srm/directory/list"],
  ["SRM_PROFILE",2,"PARTNER_ROOT",220,"供方准入与变更","SRM_ROOT",30,"供方准入与变更","/business/srm/profile/list"],
  ["SRM_RELATION",2,"PARTNER_ROOT",230,"供货组合与交接","SRM_ROOT",40,"供货组合与交接","/business/srm/relation/list"],
  ["SRM_SCORE",2,"PARTNER_ROOT",240,"分类评分档案","SRM_ROOT",60,"分类评分档案","/business/srm/score/list"],
  ["SRM_REVIEW",2,"PARTNER_ROOT",250,"我的待办","SRM_ROOT",10,"供应商待办","/business/srm/review/list"],
  ["SRM_BID",2,"PARTNER_ROOT",260,"内部询价与定标","SRM_ROOT",80,"内部询价与定标","/business/srm/bid/list"],
  ["SRM_SELECTION",2,"PARTNER_ROOT",270,"选商监控与等级分布","SRM_ROOT",90,"选商监控与等级分布","/business/srm/selection/list"],
  ["SRM_RULES",2,"PARTNER_ROOT",280,"评分规则","SRM_ROOT",70,"评分规则","/business/srm/rules/list"],
  ["SRM_MIGRATION",2,"PARTNER_ROOT",290,"供应商迁移及异常","SRM_ROOT",110,"供应商迁移与对账","/business/srm/migration/list"],
  ["SRM_SETTINGS",2,"SUPPORT_ROOT",115,"供应商配置","SUPPORT_SETTINGS_ROOT",30,"供应商配置","/support/srm-settings/list"],
  ["SRM_INCIDENT",2,"PARTNER_ROOT",300,"供应商异常中心","SRM_ROOT",100,"供应商异常中心","/business/srm/incident/list"]
]';
-- 新目录的编码、名称、父目录编码、顺序和图标。
SET @nav_dirs = '[
  ["ARCHIVE_MATERIAL_ROOT","物料基础","ARCHIVE_ROOT",90,"TagsOutlined"],
  ["ARCHIVE_CONTRACT_ROOT","合同与结算","ARCHIVE_ROOT",140,"FileDoneOutlined"],
  ["ARCHIVE_LOGISTICS_ROOT","物流与运价","ARCHIVE_ROOT",130,"CarOutlined"],
  ["SRM_ROOT","供应商管理","",25,"TeamOutlined"],
  ["MATERIAL_ISSUE_ROOT","备料与领退","MATERIAL_ROOT",50,"ExportOutlined"],
  ["MATERIAL_CONTROL_ROOT","库存作业","MATERIAL_ROOT",70,"SwapOutlined"],
  ["TOOL_STOCK_ROOT","工具管理","MATERIAL_ROOT",80,"ToolOutlined"],
  ["CONSUMABLE_STOCK_ROOT","易耗品管理","MATERIAL_ROOT",90,"InboxOutlined"],
  ["PERSONNEL_ROOT","人事考勤","",48,"ScheduleOutlined"],
  ["FINANCE_ACCOUNTING_ROOT","账套与凭证","SUPPLY_SETTLEMENT_ROOT",60,"AccountBookOutlined"],
  ["FINANCE_COST_ROOT","成本与月结","SUPPLY_SETTLEMENT_ROOT",50,"CalculatorOutlined"],
  ["SUPPORT_SETTINGS_ROOT","系统配置","SUPPORT_ROOT",10,"SettingOutlined"],
  ["SUPPORT_MAINTENANCE_ROOT","运维工具","SUPPORT_ROOT",90,"ToolOutlined"]
]';

-- 与菜单排序、授权维护互斥。按主键锁定现有目录和页面，再复核原位置。
SELECT id FROM menu WHERE menu_type IN (1,2) ORDER BY id FOR UPDATE;
SET @nav_last=(SELECT COALESCE(MAX(id),0) FROM menu);
SET @nav_ok=(
    (SELECT COUNT(*)=160 AND COUNT(DISTINCT a.id)=160 AND COUNT(DISTINCT x.code)=160
     FROM JSON_TABLE(@nav_map, '$[*]' COLUMNS (
        code VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[0]',
        kind INT PATH '$[1]',
        old_parent VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[2]',
        old_sort INT PATH '$[3]',
        old_name VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[4]',
        new_parent VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[5]',
        new_sort INT PATH '$[6]',
        new_name VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[7]',
        page_path VARCHAR(255) COLLATE utf8mb4_0900_as_cs PATH '$[8]'
    )) x
     JOIN menu a ON a.menu_no=x.code AND a.menu_type=x.kind AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1
     LEFT JOIN menu p ON p.id=a.parent_id AND p.menu_type=1 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
     WHERE a.sort=x.old_sort AND a.menu_name=x.old_name AND (a.path <=> x.page_path)
       AND ((x.old_parent='' AND a.parent_id=0) OR (x.old_parent<>'' AND p.menu_no=x.old_parent)))
    AND (SELECT COUNT(*)=38 AND COUNT(DISTINCT d.menu_no)=38
        FROM menu d LEFT JOIN menu p ON p.id=d.parent_id AND p.menu_type=1 AND p.deleted=0
        WHERE d.menu_type=1 AND d.deleted=0 AND d.visible_flag=1 AND d.disabled_flag=0
          AND (d.menu_no,IF(d.parent_id=0,'',p.menu_no)) IN (
          ('ARCHIVE_APS_ROOT','ARCHIVE_ROOT'),
          ('ARCHIVE_PROCESS_ROOT','ARCHIVE_ROOT'),
          ('ARCHIVE_ROOT',''),
          ('BASIC_ROOT','ARCHIVE_ROOT'),
          ('COOPERATION_BUY_ROOT','COOPERATION_ROOT'),
          ('COOPERATION_MATERIAL_ROOT','COOPERATION_ROOT'),
          ('COOPERATION_PROCESS_ROOT','COOPERATION_ROOT'),
          ('COOPERATION_ROOT',''),
          ('DATA_CENTER_ROOT',''),
          ('DATA_FINANCE_REPORT_ROOT','DATA_CENTER_ROOT'),
          ('DATA_MATERIAL_REPORT_ROOT','DATA_CENTER_ROOT'),
          ('DATA_ORDER_REPORT_ROOT','DATA_CENTER_ROOT'),
          ('DEVELOPMENT_ROOT',''),
          ('FINANCE_PAYABLE_ROOT','SUPPLY_SETTLEMENT_ROOT'),
          ('FINANCE_RECEIVABLE_ROOT','SUPPLY_SETTLEMENT_ROOT'),
          ('FINISHED_BARCODE_ROOT','FINISHED_ROOT'),
          ('FINISHED_IN_ROOT','FINISHED_ROOT'),
          ('FINISHED_OUT_ROOT','FINISHED_ROOT'),
          ('FINISHED_ROOT',''),
          ('FINISHED_STOCK_ROOT','FINISHED_ROOT'),
          ('LOG_ROOT',''),
          ('MATERIAL_ACCESSORY_ROOT','MATERIAL_ROOT'),
          ('MATERIAL_FABRIC_ROOT','MATERIAL_ROOT'),
          ('MATERIAL_ROOT',''),
          ('MATERIAL_STOCK_ROOT','MATERIAL_ROOT'),
          ('ORDER_PRODUCTION_ROOT','ORDER_ROOT'),
          ('ORDER_ROOT',''),
          ('PARTNER_ROOT','ARCHIVE_ROOT'),
          ('PRODUCT_ROOT','ARCHIVE_ROOT'),
          ('QUALITY_INSPECTION_ROOT','QUALITY_ROOT'),
          ('QUALITY_ROOT',''),
          ('SAMPLE_ROOT','DEVELOPMENT_ROOT'),
          ('SUPPLY_BOM_ROOT',''),
          ('SUPPLY_RECEIPT_ROOT','MATERIAL_ROOT'),
          ('SUPPLY_SETTLEMENT_ROOT',''),
          ('SUPPLY_WAREHOUSE_ROOT','ARCHIVE_ROOT'),
          ('SUPPORT_ROOT',''),
          ('SYSTEM_ROOT','')))
    AND (SELECT COUNT(*)=2 FROM menu WHERE menu_no IN ('MATERIAL_FABRIC_LIBRARY','MATERIAL_ACCESSORY_LIBRARY')
         AND menu_type=2 AND visible_flag=0 AND disabled_flag=0 AND deleted=0)
    AND NOT EXISTS (SELECT 1 FROM menu WHERE menu_no IN ('ARCHIVE_MATERIAL_ROOT','ARCHIVE_CONTRACT_ROOT','ARCHIVE_LOGISTICS_ROOT','SRM_ROOT','MATERIAL_ISSUE_ROOT','MATERIAL_CONTROL_ROOT','TOOL_STOCK_ROOT','CONSUMABLE_STOCK_ROOT','PERSONNEL_ROOT','FINANCE_ACCOUNTING_ROOT','FINANCE_COST_ROOT','SUPPORT_SETTINGS_ROOT','SUPPORT_MAINTENANCE_ROOT'))
    AND NOT EXISTS (SELECT 1 FROM menu WHERE parent_id BETWEEN @nav_last+1 AND @nav_last+13
                    OR context_menu_id BETWEEN @nav_last+1 AND @nav_last+13)
    AND NOT EXISTS (SELECT 1 FROM role_menu WHERE menu_id BETWEEN @nav_last+1 AND @nav_last+13)
    AND NOT EXISTS (SELECT 1 FROM user_direct_permission WHERE menu_id BETWEEN @nav_last+1 AND @nav_last+13)
);
-- 位置有变、依赖缺失或重放均在第一条写入前报错。
SET @nav_gate=(SELECT 1 UNION ALL SELECT 0 WHERE NOT (@nav_ok <=> 1));
SET @menu_id=IF(@nav_ok=1,@nav_last,NULL);
SET @nav_archive_root=(SELECT id FROM menu WHERE menu_no='ARCHIVE_ROOT' AND menu_type=1 AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'ARCHIVE_MATERIAL_ROOT','物料基础',1,@nav_archive_root,90,'TagsOutlined',1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'ARCHIVE_CONTRACT_ROOT','合同与结算',1,@nav_archive_root,140,'FileDoneOutlined',1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'ARCHIVE_LOGISTICS_ROOT','物流与运价',1,@nav_archive_root,130,'CarOutlined',1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'SRM_ROOT','供应商管理',1,0,25,'TeamOutlined',1,1,1);
SET @nav_material_root=(SELECT id FROM menu WHERE menu_no='MATERIAL_ROOT' AND menu_type=1 AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'MATERIAL_ISSUE_ROOT','备料与领退',1,@nav_material_root,50,'ExportOutlined',1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'MATERIAL_CONTROL_ROOT','库存作业',1,@nav_material_root,70,'SwapOutlined',1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'TOOL_STOCK_ROOT','工具管理',1,@nav_material_root,80,'ToolOutlined',1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'CONSUMABLE_STOCK_ROOT','易耗品管理',1,@nav_material_root,90,'InboxOutlined',1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'PERSONNEL_ROOT','人事考勤',1,0,48,'ScheduleOutlined',1,1,1);
SET @nav_supply_settlement_root=(SELECT id FROM menu WHERE menu_no='SUPPLY_SETTLEMENT_ROOT' AND menu_type=1 AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINANCE_ACCOUNTING_ROOT','账套与凭证',1,@nav_supply_settlement_root,60,'AccountBookOutlined',1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINANCE_COST_ROOT','成本与月结',1,@nav_supply_settlement_root,50,'CalculatorOutlined',1,1,1);
SET @nav_support_root=(SELECT id FROM menu WHERE menu_no='SUPPORT_ROOT' AND menu_type=1 AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'SUPPORT_SETTINGS_ROOT','系统配置',1,@nav_support_root,10,'SettingOutlined',1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'SUPPORT_MAINTENANCE_ROOT','运维工具',1,@nav_support_root,90,'ToolOutlined',1,1,1);

UPDATE menu a
JOIN JSON_TABLE(@nav_map, '$[*]' COLUMNS (
        code VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[0]',
        kind INT PATH '$[1]',
        old_parent VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[2]',
        old_sort INT PATH '$[3]',
        old_name VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[4]',
        new_parent VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[5]',
        new_sort INT PATH '$[6]',
        new_name VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[7]',
        page_path VARCHAR(255) COLLATE utf8mb4_0900_as_cs PATH '$[8]'
    )) x ON x.code=a.menu_no AND x.kind=a.menu_type
LEFT JOIN menu p ON p.menu_no=x.new_parent AND p.menu_type=1 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
SET a.parent_id=IF(x.new_parent='',0,p.id),a.sort=x.new_sort,a.menu_name=x.new_name
WHERE @nav_ok=1 AND a.deleted=0 AND (x.new_parent='' OR p.id IS NOT NULL);
SET @nav_moved=ROW_COUNT();

-- 复核目标父子关系，禁止同级页面和目录重名或重序。
SET @nav_verified=(SELECT 1 UNION ALL SELECT 0 WHERE
    @nav_moved<>160 OR NOT (SELECT COUNT(*)=160 AND COUNT(DISTINCT a.id)=160 AND COUNT(DISTINCT x.code)=160
     FROM JSON_TABLE(@nav_map, '$[*]' COLUMNS (
        code VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[0]',
        kind INT PATH '$[1]',
        old_parent VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[2]',
        old_sort INT PATH '$[3]',
        old_name VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[4]',
        new_parent VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[5]',
        new_sort INT PATH '$[6]',
        new_name VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[7]',
        page_path VARCHAR(255) COLLATE utf8mb4_0900_as_cs PATH '$[8]'
    )) x
     JOIN menu a ON a.menu_no=x.code AND a.menu_type=x.kind AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1
     LEFT JOIN menu p ON p.id=a.parent_id AND p.menu_type=1 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
     WHERE a.sort=x.new_sort AND a.menu_name=x.new_name AND (a.path <=> x.page_path)
       AND ((x.new_parent='' AND a.parent_id=0) OR (x.new_parent<>'' AND p.menu_no=x.new_parent)))
    OR NOT (SELECT COUNT(*)=13 AND COUNT(DISTINCT d.id)=13 AND COUNT(DISTINCT x.code)=13
     FROM JSON_TABLE(@nav_dirs, '$[*]' COLUMNS (
        code VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[0]',
        label_name VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[1]',
        parent_code VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[2]',
        target_sort INT PATH '$[3]',
        icon_name VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[4]'
    )) x
     JOIN menu d ON d.menu_no=x.code AND d.menu_type=1 AND d.deleted=0 AND d.disabled_flag=0 AND d.visible_flag=1
     LEFT JOIN menu p ON p.id=d.parent_id AND p.menu_type=1 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
     WHERE d.sort=x.target_sort AND d.menu_name=x.label_name AND d.icon=x.icon_name
       AND ((x.parent_code='' AND d.parent_id=0) OR (x.parent_code<>'' AND p.menu_no=x.parent_code)))
    OR NOT NOT EXISTS (SELECT 1 FROM menu a
        LEFT JOIN menu p ON p.id=a.parent_id AND p.menu_type=1 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
        LEFT JOIN menu g ON g.id=p.parent_id AND g.menu_type=1 AND g.deleted=0 AND g.disabled_flag=0 AND g.visible_flag=1
        WHERE a.deleted=0 AND a.menu_type IN (1,2) AND a.visible_flag=1 AND a.disabled_flag=0
          AND a.parent_id<>0 AND (p.id IS NULL OR (p.parent_id<>0 AND (g.id IS NULL OR g.parent_id<>0)))
          AND a.menu_no IN ('ARCHIVE_MATERIAL_ROOT','ARCHIVE_CONTRACT_ROOT','ARCHIVE_LOGISTICS_ROOT','SRM_ROOT','MATERIAL_ISSUE_ROOT','MATERIAL_CONTROL_ROOT','TOOL_STOCK_ROOT','CONSUMABLE_STOCK_ROOT','PERSONNEL_ROOT','FINANCE_ACCOUNTING_ROOT','FINANCE_COST_ROOT','SUPPORT_SETTINGS_ROOT','SUPPORT_MAINTENANCE_ROOT','MESSAGE','SUPPORT_CHANGE_LOG','SUPPORT_CODE_GENERATOR','SUPPORT_CONFIG','SUPPORT_DATA_CHANGE_LOG','SUPPORT_ERROR_LOG','SUPPORT_FEEDBACK','SUPPORT_FILE','SUPPORT_HEART_BEAT','SUPPORT_HELP_DOC_MANAGEMENT','SUPPORT_LOGIN_LOG','SUPPORT_OPERATE_LOG','SUPPORT_RELOAD','SUPPORT_CACHE','SUPPORT_LEVEL3PROTECT_CONFIG','SUPPORT_API_ENCRYPT','LOG_ROOT','PRODUCT_ROOT','PRODUCT_CATEGORY','PRODUCT_STYLE','PRODUCT_BRAND','PRODUCT_COLOR','PRODUCT_SIZE_GROUP','PARTNER_FACTORY','PARTNER_SUPPLIER','CUSTOMER_ARCHIVE','ARCHIVE_PROCESS_ROOT','BASIC_WAREHOUSE','BASIC_ROOT','BASIC_TRANSPORT','BASIC_CURRENCY','BASIC_DELIVERY_ADDRESS','BASIC_COUNTRY','BASIC_DELIVERY_CATEGORY','BASIC_COMPANY','SUPPLY_SUBJECT','SUPPLY_RECEIPT_ROOT','SUPPLY_HOLD','SUPPLY_TRANSIT','SUPPLY_ISSUE','SUPPLY_EXTRA','SUPPLY_REFUND','SUPPLY_BOM','SUPPLY_SUBSTITUTE','SUPPLY_RATE','SUPPLY_SCHEDULE','SUPPLY_PROGRESS','SUPPLY_OUTSOURCE','SUPPLY_ACCEPT','MATERIAL_CATEGORY','MATERIAL_CONVERSION','SUPPORT_BIZ_NO','PRODUCT_SUIT_PART','PRODUCT_SIZE_PART','PRODUCT_CRAFT','PRODUCT_ITEM_ROUTE','MATERIAL_OVERAGE_CONTROL','MATERIAL_FABRIC_ROOT','MATERIAL_ACCESSORY_ROOT','MATERIAL_STOCK_ROOT','PARTNER_ROOT','BASIC_DELIVERY_COMPANY','BASIC_COVENANT','BASIC_BANK_ACCOUNT','PRODUCT_STANDARD','PRODUCTION_ORDER','MATERIAL_PLAN','SAMPLE_QUOTE','STOCK_TRANSFER','STOCK_COUNT','STOCK_ADJUST','STOCK_OTHERIN','STOCK_OTHEROUT','STOCK_SALE','BASIC_WAREHOUSE_RULE','STOCK_SALERETURN','SALES_ORDER','FINANCE_RECEIVABLESTATEMENT','FINANCE_RECEIPT','SAMPLE_ROOT','ORDER_PRODUCTION_ROOT','QUALITY_INSPECTION_ROOT','MPS_ORDER','BASIC_WORKDAY','MPS_COST','ORDER_TASK','FINISHED_INSPECTION','MATERIAL_PRICING','ARCHIVE_APS_ROOT','BUSINESS_AUTOMATION','FINANCE_VOUCHER','FINANCE_BOOK','FINANCE_TEMPLATE','ATTENDANCE_RULE','ATTENDANCE_RECORD','ATTENDANCE_SUMMARY','STOCK_FRAME','BASIC_CONTRACT_PARTY','BASIC_CONTRACT_TITLE','BASIC_AGREEMENT','BASIC_CAPACITY','COST_SHARE','ORDER_CUSTOM','BASIC_FREIGHT','BASIC_TRADE','CUTTING_PLAN','DISPATCH_JOB','PRODUCT_IMAGE_SEARCH','STOCK_INCOMING','STOCK_DELIVERY_MONTH','PRODUCT_PATTERN','PRODUCT_CRAFT_BANK','FINANCE_MONTH_COST','SALES_PACKAGING','STOCK_PACKING','BASIC_PALLET','BASIC_PURPOSE','BASIC_PAY_METHOD','PARTNER_ACCOUNT_CHANGE','PERFORMANCE_ACCOUNT','PERFORMANCE_RULE','PERSONNEL_EMPLOYEE','PERSONNEL_TEAM','PERSONNEL_CAPACITY','QUALITY_PHYSICAL','PIECE_STOCK','QUALITY_CRITERION','FINANCE_RECEIVABLEEXPENSE','STOCK_CONSUMECOUNT','STOCK_CONSUMEIN','STOCK_CONSUMEOUT','STOCK_CONSUMETRANSFER','STOCK_TOOLCOUNT','STOCK_TOOLIN','STOCK_TOOLOUT','STOCK_TOOLTRANSFER','DESIGN_TASK','BID_PROJECT','STOCK_MOVEMENT','PRODUCT_PRICE_RATIO','PRODUCT_SIZE_TRANSLATE','PRODUCT_APPLICATION','MATERIAL_DEVELOPMENT','STOCK_TOOL','STOCK_CONSUME','FINANCE_TRADE_FEE','STOCK_TRANSPORT','WORKPAY_SHEET','QUALITY_WORKSHOP','SRM_DIRECTORY','SRM_PROFILE','SRM_RELATION','SRM_SCORE','SRM_REVIEW','SRM_BID','SRM_SELECTION','SRM_RULES','SRM_MIGRATION','SRM_SETTINGS','SRM_INCIDENT'))
    OR EXISTS (SELECT 1 FROM menu a JOIN menu b ON a.id<>b.id AND a.parent_id=b.parent_id
            AND (a.sort=b.sort OR a.menu_name=b.menu_name)
            WHERE a.deleted=0 AND b.deleted=0 AND a.menu_type IN (1,2) AND b.menu_type IN (1,2)
              AND (a.menu_no IN ('ARCHIVE_MATERIAL_ROOT','ARCHIVE_CONTRACT_ROOT','ARCHIVE_LOGISTICS_ROOT','SRM_ROOT','MATERIAL_ISSUE_ROOT','MATERIAL_CONTROL_ROOT','TOOL_STOCK_ROOT','CONSUMABLE_STOCK_ROOT','PERSONNEL_ROOT','FINANCE_ACCOUNTING_ROOT','FINANCE_COST_ROOT','SUPPORT_SETTINGS_ROOT','SUPPORT_MAINTENANCE_ROOT') OR a.menu_no IN (SELECT code FROM JSON_TABLE(@nav_map, '$[*]' COLUMNS (
        code VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[0]',
        kind INT PATH '$[1]',
        old_parent VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[2]',
        old_sort INT PATH '$[3]',
        old_name VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[4]',
        new_parent VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[5]',
        new_sort INT PATH '$[6]',
        new_name VARCHAR(100) COLLATE utf8mb4_0900_as_cs PATH '$[7]',
        page_path VARCHAR(255) COLLATE utf8mb4_0900_as_cs PATH '$[8]'
    )) x))));
SELECT @nav_moved AS moved_nodes,13 AS new_directories;
COMMIT;

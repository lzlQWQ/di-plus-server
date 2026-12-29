package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.WarehouseUsage;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationExcelVO;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceExcelVO;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.diluxue.diplus.boot.module.business.notice.domain.vo.NoticeExcelVO;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeKind;
import com.diluxue.diplus.boot.module.business.sales.domain.vo.SalesExcelVO;
import com.diluxue.diplus.boot.module.business.sales.service.SalesService;
import com.diluxue.diplus.boot.module.business.sample.service.SampleKind;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockReportController;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockExcelVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportKind;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionSource;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionType;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.core.util.Json;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.project.service.ProjectKind;
import java.lang.reflect.Parameter;
import java.lang.reflect.Type;
import java.util.*;
import java.util.stream.Collectors;

/** 每次只解析选中的处理方法，按真实的参数绑定位置、DTO 和返回泛型生成可独立导入的文档。 */
@Service
@RequiredArgsConstructor
public class OpenSpecification {
    private final OpenRoutes routes;
    private final ConfigService config;

    public Map<String,Object> document(String key) {
        return new Operation(routes.binding(key)).build();
    }

    /** 各接口独立解析引用，防止不同业务中同名 DTO 相互覆盖。 */
    private final class Operation {
        private final OpenRoutes.Binding binding;
        private final String path;
        private final String verb;
        private final SampleKind sampleKind;
        /** 外协专属文档按业务枚举声明字段，动态字段接口仍复用通用契约。 */
        private final CooperationKind cooperation;
        /** 财务单据共享通用处理方法，按入口限定账户、往来类型和行字段。 */
        private final FinanceKind finance;
        /** 销售订单沿用业务单据头行结构，独立声明可写列与状态。 */
        private final boolean sales;
        private static final List<String> SALES_REQUIRED = List.of("date", "customerId", "dueDate", "skuId", "quantity");
        /** 异常费用的图片接口与单据选项共用 field 占位符，但不共享取值。 */
        private final boolean evidence;
        /** 月结包含独立的结账和反结账操作，不属于库存只读报表。 */
        private final boolean month;
        /** 物料按原批次实存数量封账，不能借用成品仓权限。 */
        private final boolean materialMonth;
        /** 通知单按材料类型隔离，页面动态字段使用单独的资源键。 */
        private final NoticeKind notice;
        /** 生产制单必须由生产订单行派生。 */
        private final boolean mps;
        /** 制单下达必须提交来源版本，款色码与生产资料从来源生成。 */
        private static final List<String> MPS_REQUIRED = List.of("date", "dueDate", "productionId", "productionVersion", "productionLineId", "quantity");
        /** 采购进度沿用采购行键及单独的跟进修订号。 */
        private final boolean progress;
        /** 订单任务的流转按责任人和任务版本校验。 */
        private final boolean task;
        /** 损耗与采购价共用按日期和数量匹配的规则。 */
        private final boolean pricing;
        /** 方案发布与检验写入分别授权。 */
        private final boolean plan;
        private final boolean finished;
        /** 预警测算和采购草稿采用单独的返回模型。 */
        private final boolean warningPreview;
        private final boolean warningPurchase;
        /** 生产订单逐行调整历史按单头、明细及操作信息组合授权。 */
        private final boolean adjustmentHistory;
        /** 面辅料采购共用行模型，只有采购能从物料加工转入。 */
        private final boolean purchase;
        /** 生产订单进度的汇总键与分码明细键不可互换。 */
        private final boolean track;
        /** 产线排期复用排产单，但独立校验各排期动作。 */
        private final boolean schedule;
        /** 往来账表仅查询来源流水，不属于可写财务单据。 */
        private final boolean ledger;
        /** 制单成本试算与确认使用制单版本、核算修订号和来源指纹。 */
        private final boolean cost;
        /** 自然日历允许未生成日期只读展示。 */
        private final boolean workday;
        /** 条码与价格共用规格定位，页面设计仅投影来源款号。 */
        private final boolean sku;
        /** 客户及等级价使用独立价格记录，不能套用规格版本。 */
        private final boolean customerPrice;
        /** 在外台账按原领料行投影，不能将 outside 当作可写单据。 */
        private final boolean outside;
        /** 基础档案的规则维护和业务端取得推荐仓库使用不同授权。 */
        private final boolean warehouseRule;
        /** 只读账表和库存单据共用仓储路径，分别按各自枚举生成模型。 */
        private final StockKind stock;
        private final StockReportKind report;
        private final SupplyKind kind;
        private final Map<String,JsonNode> models = new TreeMap<>();
        private final List<Map<String,Object>> parameters = new ArrayList<>();
        private final Map<String,Object> op = new LinkedHashMap<>();
        private final Map<String,Object> query = new LinkedHashMap<>();
        private final Map<String,Object> request = new LinkedHashMap<>();
        /** 仅当前操作的脱敏样例，用来补充模型不能表达的来源、状态和组合约束。 */
        private final Map<String, Object> examples;
        private String url;

        Operation(OpenRoutes.Binding binding) {
            this.binding = binding;
            this.examples = OpenExamples.select(binding.route().key());
            String[] key = binding.route().key().split(" ",2);
            verb = key[0];
            path = key[1];
            url = path;
            // 同一业务前缀中还存在独立控制器。仅使用统一单据处理器时才套用其枚举和扁平模型。
            Class<?> handler = binding.handler().getBeanType();
            sampleKind = path.startsWith("/openapi/sample/") && !path.endsWith("/wage/batches") && !path.contains("/order/stock/")
                    ? Arrays.stream(SampleKind.values()).filter(k -> k.name().equals(path.split("/")[3])).findFirst().orElse(null) : null;
            // 此处仅接收目录内已按类别展开的固定路径。
            outside = path.startsWith("/openapi/cooperation/outside/");
            warehouseRule = path.equals("/openapi/basic/warehouse-rule") || path.startsWith("/openapi/basic/warehouse-rule/");
            // 排除只读台账，其他路径均已按可操作单据白名单展开。
            cooperation = OpenRoutes.cooperationController(handler) || path.equals("/openapi/cooperation/material/{id}/progress")
                    ? CooperationKind.valueOf(path.split("/")[3]) : null;
            // 以固定业务前缀识别财务、规格与月结，通用页面字段接口仍按页面资源解析。
            sales = path.startsWith("/openapi/sales/order");
            // 固定的台账前缀绝不能当作共享财务单据控制器的 kind。
            ledger = path.startsWith("/openapi/finance/ledger/");
            evidence = path.matches("/openapi/finance/(payableexpense|payablestatement|prepayment|receipt|receivableexpense)/"
                    + "(?:\\{field\\}|imageFileId[12])/(?:uploads|files/\\{fileId\\})");
            finance = OpenRoutes.financeController(handler) || evidence ? FinanceKind.valueOf(path.split("/")[3]) : null;
            track = path.startsWith("/openapi/order/track/");
            schedule = path.startsWith("/openapi/production/schedule/");
            cost = path.startsWith("/openapi/mps/cost/");
            sku = path.matches("/openapi/product/(barcode|price)(/.*)?");
            customerPrice = path.startsWith("/openapi/product/customer-price");
            // 月结沿用同一输入和数量模型，按路径区分整仓来源，排除通用报表枚举。
            materialMonth = path.startsWith("/openapi/stock/material-month/");
            month = materialMonth || path.startsWith("/openapi/stock/month/");
            // 以下前缀均已由开放目录校验，动态字段接口单独处理。
            notice = path.startsWith("/openapi/notice/") ? NoticeKind.valueOf(path.split("/")[3]) : null;
            mps = path.startsWith("/openapi/mps/order");
            progress = path.startsWith("/openapi/order/purchase-progress/");
            task = path.startsWith("/openapi/order/task") && !path.contains("/task/approvals/");
            pricing = path.startsWith("/openapi/material/pricing");
            plan = path.startsWith("/openapi/quality/plan");
            finished = path.startsWith("/openapi/quality/finished");
            warningPreview = path.startsWith("/openapi/stock/warning/purchases/");
            purchase = path.matches("/openapi/order/(fabric|accessory)-purchase(/.*)?");
            warningPurchase = purchase && path.endsWith("/warnings/{id}");
            adjustmentHistory = path.equals("/openapi/order/production-order/{id}/adjustments/history")
                    || purchase && path.endsWith("/{id}/adjustments/history");
            workday = path.startsWith("/openapi/workday");
            // 不根据路径后缀猜测权限类型，单据与报表均有 page 和 exports。
            stock = OpenRoutes.stockController(handler) ? StockKind.valueOf(path.split("/")[3]) : null;
            report = handler == StockReportController.class ? StockReportKind.valueOf(path.split("/")[3]) : null;
            kind = path.startsWith("/openapi/supply/") ? SupplyKind.valueOf(path.split("/")[3]) : null;
        }

        Map<String,Object> build() {
            var route = binding.route();
            var method = binding.handler().getMethod();
            String title = route.group() + " · " + route.title();
            op.put("summary",title);
            op.put("tags",List.of(route.group()));
            op.put("description",("GET".equals(verb) ? "允许只读或读写应用。" : "仅允许读写应用。")
                    + "需单独授权该接口，账号仍受字段及记录范围限制。"
                    + "业务权限为 " + String.join(route.any() ? " 或 " : " 和 ",route.permissions()));
            // 同一业务的提交、审批和动态字段使用独立授权，按入口补充状态、数据来源和代办要求。
            if (route.requiresListedDelegate()) {
                op.put("description", op.get("description") + "。指定代办人须已获应用授权，否则返回 403 DELEGATE_DENIED。"
                        + supplierNotes());
            }
            // 物料和采购保留原入口，只有开启选商后才需同时复核选商事实。
            if (path.matches("/openapi/material/(item|accessory)/(page|exports)")) {
                op.put("description", op.get("description") + "。normalized 区分规范库和待整理。supplierId 为当前主供方，"
                        + "formerSupplierId 查转供历史，另验 supplierHistory。supplierArchiveCode 是供方档案编码。");
            }
            if (Set.of("POST", "PUT").contains(verb) && path.matches("/openapi/(material/(item|accessory)|order/(fabric|accessory)-"
                    + "(purchase(/warnings/\\{id})?|requisition/purchases))")) {
                op.put("description", op.get("description") + "。启用选商后，另授 GET /openapi/srm/selection/candidates。"
                        + "将候选 stamp 填入 selectionStamp，按提示提交 selectionConfirmed 和 selectionReason。"
                        + "申购转单在各行传入。暂停、淘汰或无供货关系不得新选。");
            }
            // 已有账户的普通资料只允许修改备注，敏感变更改走单独的申请和审核。
            if (path.matches("/openapi/partner/(supplier|factory)/accounts(/status)?")) {
                op.put("description", op.get("description") + "。新户仅允许停用登记，普通编辑已有账户只改备注。"
                        + "启停、户名、账号、银行及票税等变更须提交 POST /openapi/partner/account-change 并经财务复核。");
                // 保留原授权键供升级和回收时核对，旧请求仅返回拒绝原因。
                if (path.endsWith("/status")) op.put("deprecated", true);
            }
            if (path.equals("/openapi/product/item") && verb.equals("POST")) {
                op.put("description", op.get("description") + "。仅公司启用自动款名时允许留空 name，仍需款名新增权。");
            }
            if (path.equals("/openapi/product/item/sku")) {
                op.put("description", op.get("description") + "。按款号和当前版本补齐缺失规格，rowExtensions 只给本次新建的规格赋初值。"
                        + "分品牌时可用 itemBrandIds 选本款的品牌关系主键，省略按全部有效品牌生成，不接受空数组或重复键。");
            }
            if (path.equals("/openapi/product/item/sku/mapping")) {
                op.put("description", op.get("description") + "。按当前套装规格 skuId 提交全部保留的 mappings，已有行传行键和版本，动态列增量写入各行 rowExtensions。");
            }
            if (path.equals("/openapi/product/item/material/sample")) {
                op.put("description", op.get("description") + "。从同款已审样单回拷 1 至 200 个用料行。传双方主键、版本和 lineIds，另需样品订单详情入口授权。");
            } else if (path.startsWith("/openapi/product/item/material/")) {
                op.put("description", op.get("description") + "。传款号主键、最新版本和 1 至 500 个不同用料行主键 lineIds。确认人、时间与确认状态只读。");
            }
            if (path.equals("/openapi/material/overage-control/suppliers/page")) {
                op.put("description", op.get("description") + "。表头筛选和排序仅限供应商 code、name 且须有相应字段查看权。");
            }
            if (path.matches("/openapi/material/(item|accessory)/conversion-result")) {
                op.put("description", op.get("description") + "。可选 rollMode 仅接受 NET_METRE 或 NET_YARD，试算复核辅助单位及物料字段查看权。");
            }
            if (path.equals("/openapi/basic/warehouse/tree") || path.equals("/openapi/basic/warehouse/exports")) {
                op.put("description", op.get("description") + "。仓库档案树可按授权列筛选和排序。identity 表示仓库编码或名称，关联选仓和授权用途沿用原树顺序。");
            }
            if (path.equals("/openapi/basic/location/page") || path.equals("/openapi/basic/location/exports")) {
                op.put("description", op.get("description") + "。只查 warehouseId 指定仓库的直属库位。使用 headerSort 排序，不接收 sortItemList。客户及辅料标签另验对应查看权。");
            }
            if (path.equals("/openapi/order/material-plan/page")) {
                op.put("description", op.get("description") + "。默认按生产订单分页，表头限 orderNo 和 deliveryDate。加工用料选择器传 processingMode=LINES 按明细展开，"
                        + "或传 BOM 按同一生产单的 BOM 行汇总。两种模式均不可同时传 headersOnly=true。"
                        + "此时 total 为用料结果数，每项 lines 仅含一行，按可见列筛选和排序。");
            }
            if (path.equals("/openapi/process/operation/page")) {
                op.put("description", op.get("description") + "。指定 partId 还需部位查询和工序部位查看权。工序组 groupName 筛选或排序另验组名查看权。");
            }
            if (sampleKind == SampleKind.quote && path.endsWith("/quote") && verb.equals("POST")) {
                op.put("description", op.get("description") + "。引用生产订单时同时传 productionOrderId 和 productionOrderVersion，来源订单和款号均需有效且可见。");
            }
            if (cooperation != null && !path.contains("/row-fields/") && !path.endsWith("/approval-plan")) {
                // 文档明确条件转单授权，避免手工开单被错误要求来源权限。
                op.put("description", op.get("description") + "。" + cooperationNotes()
                        + (cooperation.columns.contains("skuId") ? "新入库成品须以 skuId 指定与款色码一致的规格，历史批次不自动填充。" : ""));
            }
            if (cooperation != null && (path.endsWith("/approval-plan") || path.endsWith("/transitions/approve"))
                    && Set.of(CooperationKind.material, CooperationKind.fabricin, CooperationKind.accessoryin).contains(cooperation)) {
                op.put("description", op.get("description") + "。先按单据主键查询自动收发方案，未启用时仅按 id 和 version 审核。"
                        + "按方案指定 rawPicks 中的原料行、仓库、库存批次和实发量，有可领原料且需要领料时至少选择一项，可少领，每个来源行分批合计不得超过剩余额度。"
                        + (cooperation == CooperationKind.material ? "生成加工入库时以 inWarehouseId 指定入库仓。免入库则改传 noNeedIn=true，另验该字段查看与修改权。rawFromIn=true 且免入库时无需传 rawPicks。" : "")
                        + "每项下游操作分别授权，任一步失败整笔回滚。");
            }
            if (path.startsWith("/openapi/order/material-plan/") && verb.equals("PUT")) {
                op.put("description", op.get("description") + "。传生产订单主键和最新版本。省略 rows 处理整单，指定时传 1 至 500 组 sourceBomId 和 sourceLineId。"
                        + "需备料确认时先确认再审核。确认、审核和采购关闭状态只读。");
            }
            if (task && path.contains("/batch/")) {
                op.put("description", op.get("description") + "。tasks 按行传 1 至 50 个不同的任务主键及最新版本。"
                        + (path.endsWith("/completions") ? "仅可完成同节点任务，可附 500 字内的 result。" : "")
                        + "逐单复核权限与状态，任一步失败全部回滚。成功按提交顺序返回任务主键。");
            } else if (task) {
                op.put("description", op.get("description") + "。选择已审核且无待审调整的生产订单，可关联该订单已有周期节点。"
                        + "保存与流转均读取最新任务版本。指派后由本人接收、完成，改派重置接收状态。催办仅发站内提醒。修改未发生变化时返回空值。");
            }
            if (path.matches("/openapi/order/(production-order|(fabric|accessory)-(requisition|purchase))/(page|exports)")) {
                op.put("description", op.get("description") + "。approvalOnly=true 仅查询本人可审核的草稿，另验对应单据审核权、单号和状态查看权及写入范围。");
            }
            if (path.endsWith("-requisition/purchases")) {
                op.put("description", op.get("description") + "。传已审申购单 id、version 和 1 至 500 个不同申购行。逐行传行键、供应商、采购量及已转量快照。"
                        + "另验申购详情、采购新增接口授权及仓库范围。按供应商首次出现顺序返回采购草稿主键，任一行失效整批回滚。");
            }
            if (path.startsWith("/openapi/order/production-order/bom/")) {
                op.put("description", op.get("description") + "。按生产订单单号和版本定位唯一草稿，按已建档的编码核对款号和物料。禁止覆盖已执行量。");
            }
            if (path.equals("/openapi/order/production-order/{id}/print")) {
                op.put("description", op.get("description") + "。返回有权查看的单头和明细数据，打印端按可见单号显示二维码。");
            }
            if ((track || progress || outside || ledger || cost) && (path.endsWith("/page") || path.endsWith("/exports"))) {
                op.put("description", op.get("description") + "。来源动态列按已授权且可查的发布字段编码 sourceSort 和升序标志 sourceAsc 成对排序，不与 headerSort 混用。"
                        + (progress ? "指定 accessoryFlag 区分面料或辅料。" : outside ? "指定单一领料类型。" : ledger ? "限 DETAIL 明细及单一原单类型。" : ""));
            }
            if (purchase && adjustmentHistory) {
                op.put("description", op.get("description") + "。采购审后调价按原单范围和字段权限查看。支持 operation、positionNo、adjustmentReason、time、operatorName，"
                        + "可查看明细单价时可查排 oldPrice、newPrice。");
            } else if (adjustmentHistory) {
                op.put("description", op.get("description") + "。需明细和调整状态查看权。表头可用 operation、positionNo，"
                        + "time、operatorName、adjustmentReason、reply 分别复核更新时间、更新人、调整原因和回复查看权。"
                        + "原值和申请值均可见时才可查排对应的 oldPo、newPo 或 oldQuantity、newQuantity。"
                        + "同值按版本降序、行号升序、主键升序分页。");
            }
            if (path.equals("/openapi/order/production-order/snapshots/same-style")) {
                op.put("description", op.get("description") + "。orderNo 传来源生产单号，itemId 传款号主键。仅返回授权的同款用料及尺寸。");
            }
            if (purchase && path.endsWith("/prices")) {
                op.put("description", op.get("description") + "。传采购单主键、版本、调价原因及 1 至 500 条不同明细的主键和非负单价。逐行复核执行、预付、分期、复审和工厂财审状态。");
            }
            if (plan && path.endsWith("/copies")) {
                op.put("description", op.get("description") + "。rows 列出各来源主键及当前版本，按 customerId 和 effectiveDate 生成新草稿。复核来源可见范围和目标新增权。");
            } else if (plan) {
                op.put("description", op.get("description") + "。FABRIC、ACCESSORY、FINISHED 填检验要求。仅 FINISHED 可指定品牌 brandId 和款号分类 categoryId，复核关联档案。按送检日匹配已发布版本。"
                        + "AQL 按抽样水平、接收质量限和批量区间覆盖基准档位。发布后不可改，换版请使用新的生效日。");
            }
            if (finished && !path.contains("/row-fields/")) {
                op.put("description", op.get("description") + "。复核制单或样品及其上游范围。初检预览选择 mpsId 与 mpsLineId 或 sampleId 与 sampleLineId，复检只指定 parentId。"
                        + "按 sourceKey 回传实测值或合格标志，送检日锁定方案。按预览回传 mpsVersion 或 sampleVersion 及 gradeVersion。有方案查看权时可附 expectedPlanId，未匹配方案填 0。"
                        + "阶段 inspectionStage 取 EARLY、MIDDLE 或 FINAL。轻微与严重缺陷总数 minorQty、majorQty 不得低于各行 minorDefects、majorDefects 之和。水洗实测填 washActual。"
                        + "复检需要已审不合格原单及最新版本。缺陷图片传逗号分隔的文件主键。检验结果不拦截入库，复检不增加入库额度。");
            }
            if (pricing && path.endsWith("/refresh-colors")) {
                op.put("description", op.get("description") + "。rows 提交待刷新颜色记录的主键及最新版本，复核修改和刷新颜色的独立权限。");
            } else if (pricing && path.contains("/reviews/")) {
                op.put("description", op.get("description") + "。每个动作单独授权。rows 提交 1 至 100 条记录的主键和最新版本，按当前状态及公司启用的流程执行。");
            } else if (pricing && path.endsWith("/purchase-imports")) {
                op.put("description", op.get("description") + "。kind 指定已审生产订单、申购或采购，orderNos 传 1 至 20 个单号，合计最多 100 行。另验来源权限及范围，采购还需历史价查询。返回新增数量。");
            } else if (pricing) {
                op.put("description", op.get("description") + "。不传供应商时匹配损耗，启用区间损耗后可按分类 categoryId 和上下限匹配，试算固定损耗可传单耗 singleQty。传供应商时按单位及币种匹配采购价。"
                        + "按规格、色号、数量门槛及生效日选择已审规则。历史价取实际已审采购，规则换版不回写旧单。修改未发生变化时返回空值。");
            }
            if (warningPreview || warningPurchase) {
                op.put("description", op.get("description") + "。id 是库存预警行键。按可用量、在途及采购草稿占用核算建议量。"
                        + "转单须有对应采购及仓库权限，按测算的仓库、物料、颜色、规格、单位和建议量提交草稿，禁止混入其他来源。"
                        + (warningPurchase ? "同仓同类同供应商时可用 additionalIds 追加最多 49 行，明细顺序须与路径 id、追加行键逐一对应。" : ""));
            } else if (purchase && path.endsWith("-purchase") && !verb.equals("DELETE")) {
                op.put("description", op.get("description") + "。加工转入仅在新增时传 BOM 行键 processingLineId、原规格和物料档案采购单位 unitName，另验加工进度与转采购权限，不混用申购或订单来源。"
                        + "新行按开单日取适用价，已存行不回刷。偏离适用价或修改已填单价另需 material:pricing:adjust。");
            }
            if ((stock != null || report != null) && !path.contains("/row-fields/")) {
                // 按库存业务说明字段来源、仓库范围和账本约束。
                op.put("description", op.get("description") + "。" + stockNotes()
                        + (stock != null && stock.derived.contains("mpsLineId") && (path.endsWith("/page") || path.endsWith("/exports") || path.endsWith("/{id}"))
                        ? "制单行和制单号沿报工或库存批次只读追溯。具备来源和字段权限时可按制单号检索。" : "")
                        + (stock == StockKind.otherin || stock == StockKind.selfin ? "新入库成品行传 skuId，旧批次保留原维度。" : "")
                        + (stock == StockKind.allocate || stock == StockKind.sale ? "直接承接销售订单行用 salesLineId，销售出库承接配货用 sourceLineId，勿重复占用。" : ""));
            }
            if (sales && path.endsWith("/adjust")) {
                op.put("description", op.get("description") + "。已审核订单按单行调整。传 id、version、lineId 和 quantity 或 price，二者只可填一项。"
                        + "调量另需 sales:order:adjust，不能低于已占用量。调价另需 sales:order:reprice。"
                        + "启用同步且已有生产订单时，另验转产、目标查询及相应修改、调整、审批权限和接口授权。");
            } else if (sales && path.endsWith("/production")) {
                op.put("description", op.get("description") + "。id 传销售订单主键。只返回双方可见的关联生产订单主键、单号和状态，另核对目标详情接口授权。");
            } else if (sales && selection()) {
                op.put("description", op.get("description") + "。传同单的 1 至 500 个明细主键 lineIds 和单头最新版本。按款审撤与关闭恢复明细分别复核对应整单权限。");
            } else if (sales && !path.contains("/row-fields/")) {
                // 销售订单只控制可配额度，库存仍由配货、销售出库处理。
                op.put("description", op.get("description") + "。店铺 shop 为可选文本。"
                        + (path.endsWith("/quotas") ? "取已审销售行 id 作为 salesLineId，按 available 限额转单。"
                        : path.contains("/import") ? "按 groupKey 分单，客户和规格填模板标签。"
                        : path.contains("/transitions/") ? "传单据 id 和最新 version，审核与结案独立授权。"
                        : "客户与货品规格按来源权限复核，金额、占用与剩余量只读。"));
            }
            if (finance != null && !path.contains("/row-fields/")) {
                // 财务单据分别说明可选对象、金额方向和状态要求。
                op.put("description", op.get("description") + "。" + financeNotes());
            }
            if (path.equals("/openapi/product/customer-price/batch")) {
                op.put("description", op.get("description") + "。targets 传 1 至 100 行，每行填原价记录主键、版本和本次非负价格。");
            }
            if (path.equals("/openapi/product/price/batch")) {
                op.put("description", op.get("description") + "。targets 传同一款号 1 至 100 个规格的主键、版本和款号主键。tagPrice、outPrice、costPrice 至少传一个非负数，省略表示保持原值。");
            } else if (sku) {
                // 规格状态动作不得夹带普通编辑字段。
                op.put("description", op.get("description") + "。另验来源款号范围和规格字段权限。"
                        + (path.endsWith("/candidates") ? "仅返回可用于本入口新增的候选。"
                        : path.endsWith("/barcode") && verb.equals("POST") ? "使用候选款号的 itemVersion、款色和尺码主键，条码按文本传递。"
                        : verb.equals("GET") ? "动态字段按款号来源只读展示。"
                        : "id、version 取当前规格，itemId 取所属款号。"
                        + (path.endsWith("/barcode") ? "改码前先停用条码并撤销条码和价格审核。"
                        : path.endsWith("/price") ? "至少填写一项非负价格。仅未审核的已有价格可修改。"
                        : "启停、审核与反审核分别调用专用接口。")));
            }
            if (path.equals("/openapi/product/item/sku/status") || path.equals("/openapi/product/item/sku/approval")) {
                // 原款号入口以主档版本定位，审批的参数值决定额外的独立操作权。
                op.put("description", op.get("description") + "。id、version 取所属款号，skuId 取规格。"
                        + (path.endsWith("/approval") ? "priceApprovedFlag 为 true 时另需 product:price:approve，为 false 时另需 product:price:revoke。"
                        : "disabledFlag 为 true 表示停用，false 表示启用。"));
            }
            if (customerPrice) {
                op.put("description", op.get("description") + "。仅客户专价可选 po，按销售订单明细 PO 查看权复核，未指定 PO 时不命中 PO 专价。");
                // 客户和等级各有独立定价范围，目标价格仅供人工选取。
                op.put("description", op.get("description") + "。另验款号、客户和价格来源权限。"
                        + (path.endsWith("/quote") ? "按客户、规格及版本、业务日期查询可用报价。取价不改原单。"
                        : path.endsWith("/sku/page") ? "候选规格表头仅支持 itemCode、itemName、colorName、sizeName、brandName、subItemCode、barcode。"
                        : verb.equals("GET") ? "列表和导出传 kind=customer 查客户价，kind=tier 查等级价。除规格列外，客户价可查 customerName，等级价可查 priceType。价格、审核状态、有效期、备注和时间列按查看权筛选和排序。"
                        : verb.equals("POST") ? "skuId、skuVersion 取已有规格及版本，customerId、priceType 二选一。"
                        : "使用价格记录自身的 id、version，审核及撤审不可携带改价内容。"));
            }
            if (sampleKind != null && path.endsWith("/{id}") &&
                    sampleTransfer()) {
                // 普通详情读取与可写来源的适用范围不同。
                op.put("description", op.get("description") + "。forTransfer=true 仅取有操作权限的已审核来源。"
                        + (sampleKind == SampleKind.order ? "另验评审、排期、借样或报价至少一项查询及新增权。"
                        : sampleKind == SampleKind.schedule ? "另验进度或产能至少一项查询及新增权。" : "工资候选排除已占用行。"));
            }
            if (sampleKind == SampleKind.review && path.endsWith("/evidence-export")) {
                op.put("description", op.get("description") + "。version 传当前评审版本。核对已审样品、款色尺码、逐件码和数量，仅导出有权查看的意见和图片。");
            }
            if (sampleKind != null && path.endsWith("/history")) {
                op.put("description", op.get("description") + "。另验单据状态查看权，按时间倒序返回最近 100 条操作摘要。");
            }
            if (sampleKind != null && path.endsWith("/transitions/revoke")) {
                op.put("description", op.get("description") + "。按最新单据版本撤审，复核后续关联、借还及计薪占用，保留草稿预占。");
            }
            if (path.equals("/openapi/customer")) {
                op.put("description", op.get("description") + "。mainCategories 使用系列字典值数组。addresses 传收货地址行，"
                        + "shippingAddress 为地址，preferred 为默认标记，已保存行传 id，动态列使用 rowExtensions。");
            }
            if (path.endsWith("/usage")) {
                // 使用记录只返回当前用户在关联双方可查的列。
                op.put("description", op.get("description") + "。target 每次指定一种关联资源，按双方范围复核。仅可按 columns 中的可见摘要列筛选和排序，使用摘要键，不传原单字段名。");
            }
            if (path.contains("/tech/") && !path.contains("/row-fields/")) {
                // Excel 仅允许录入尺寸类分组，箱规只从已审模板复制。
                if (measureWorkbook()) {
                    op.put("description", op.get("description") + "。grade 分码、customer 客户尺寸、fitting 量体、fill 充绒。导入时 version 取目标分组版本，纠错按模板原行重新提交。");
                } else if (path.endsWith("/box/templates")) {
                    op.put("description", op.get("description") + "。sourceItemId 取已审来源款号，返回模板供核对，另用目标分组版本保存。");
                } else {
                    op.put("description", op.get("description") + (verb.equals("POST")
                        ? "。提交分组最新 version，审核与撤审按组分别授权，不提交明细。"
                        : "。consumption 配色分码、pack 包装、standard 标准包装、customs 报关资料、paper 纸样、pattern 图样、wash 洗唛、fee 其他费用、grade 分码、customer 客户尺寸、fitting 量体、fill 充绒、box 箱规。按组先读后写，提交最新版本与全部保留行，已有行携带 id。"));
                }
            }
            if (path.endsWith("/transfer-preview")) {
                // 预览只读，实际转单仍经目标单接口校验。
                op.put("description", op.get("description") + "。仅预览正常授权范围内已审核的生产单。另验目标查询、新增及适用的转单权。");
            }
            if (sampleKind == SampleKind.quote && path.endsWith("/{id}")) {
                op.put("description", op.get("description") + "。回写规格价前单独传 forPriceTransfer=true 复核已审来源与字段权限，只返回所需单头。");
            }
            if (sampleKind == SampleKind.quote && path.endsWith("/batches")) {
                op.put("description", op.get("description") + "。按款号传 1 至 20 份报价，styleVersion 取款号最新版本，customerId 必填。款色、款码须与款号一致。");
            }
            if (sampleKind == SampleKind.quote && path.endsWith("/price-transfers")) {
                op.put("description", op.get("description") + "。提交 1 至 100 个不同规格。覆盖已有价格须明确 replace=true，另验价格新增或修改权。");
            }
            if (sampleKind == SampleKind.schedule && path.endsWith("/plans")) {
                op.put("description", op.get("description") + "。按工序、人员和天数试算，不保存。返修传 repairReviewId 和对应任务的 repairLineId。"
                        + "可选 useWorkday=true 按工作日历计算，另需日历查询、日期和类型查看权。");
            }
            if (sampleKind == SampleKind.review && path.endsWith("/{id}")) {
                op.put("description", op.get("description") + "。返修派工传 forTransfer=true，另验评审派工、排期查询及新增。");
            }
            if (sampleKind == SampleKind.loan && path.endsWith("/pieces")) {
                op.put("description", op.get("description") + "。sourceId 传样品订单主键，code 按完整逐件码匹配。"
                        + "表头支持 pieceCode、color、size，默认第一页 20 条。");
            } else if (sampleKind == SampleKind.loan && !path.contains("/transitions/") && !path.contains("/row-fields/")) {
                op.put("description", op.get("description") + "。逐件借还另验扫码权，使用样品单来源的 pieceCode，每行数量为 1，归还原码。");
            }
            if (sampleKind == SampleKind.loan && path.endsWith("/returns")) {
                // 分次归还与全部归还分权。
                op.put("description", op.get("description") + "。使用借样单 id。" + (verb.equals("GET")
                        ? "归还历史表头支持 variant、pieceCode、returnDate、returnQuantity。variant 为原行号、颜色与尺码的组合，默认第一页 20 条。"
                        : "分次归还传最新 version、原借样行 lineId 和本次正整数量。归还行的动态字段放在 rowExtensions 中。"));
            }
            if (sampleKind == SampleKind.wage && !path.contains("/row-fields/")) {
                op.put("description", op.get("description") + "。工资来源行 workLineId 取已审进度或产能明细。关联时另验转单和来源权限。");
            }
            if ((report != null || month) && (path.endsWith("/page") || path.endsWith("/exports"))) {
                op.put("description", op.get("description") + "。按分页响应 extensionColumns 的 key 读取每行 extensions 显示值。动态列可按键排序，筛选另需 searchable=true。批次流水不投影当前档案。");
            }
            if (month) {
                // 月结以仓库和月份定位，不能使用库存单据的 id 和 version。
                op.put("description", op.get("description") + (materialMonth
                        ? "。按仓库、库存及来源面辅料档案权限核验。只结数量，不计金额。" : "。按仓库和来源款号权限核验。")
                        + (path.endsWith("/options/warehouseId") ? "选项 value 用作 warehouseId。"
                        : "month 使用 YYYY-MM。" + (verb.equals("GET") ? "查询" + (materialMonth ? "物料" : "成品") + "月度期初、出入库与期末。"
                        : "先查最新整仓 version。须能操作本仓并查看整仓" + (materialMonth ? "物料" : "成品") + "，只允许已结束的自然月。"
                        + (path.endsWith("/closures") ? "按待结月份顺序结账，补结时传 catchUp=true。" : "仅反结最后已结月，不传 catchUp。"))));
            }
            if (cost && path.endsWith("/history")) {
                op.put("description", op.get("description") + " collected=true 且 confirmed=false 表示结案归集，尚未确认。");
            }
            if (path.equals("/openapi/cooperation/process/allocations")) {
                op.put("description", op.get("description") + "。drafts 传 1 至 30 份外协草稿。逐单指定生产单、工厂及工序，按来源锁定和复核可用量，失败整批回滚。");
            }
            if (mps && path.endsWith("/batches")) {
                op.put("description", op.get("description") + "。orders 传 1 至 100 张生产订单的主键和版本。byColor、autoApprove 必填，另验按色下达和自动审核的操作及接口授权。仅单张分色可指定 lineIds。");
            } else if (mps && path.contains("/suit")) {
                op.put("description", op.get("description") + "。productionId 传生产订单主键。每个子款按每套用量和配码独立占用，不能再按整套重复下达。"
                        + (path.endsWith("/candidates") ? "occupied 为 true 的组成已占用。partId 是套装组成键。"
                        : "productionVersion 传生产订单当前版本。partIds 选组成键，省略时尝试全部组成。billGenType 为 1 编码、2 名称、3 序号。"
                        + "autoApprove 为 true 时另验审核权限和审核接口授权。返回生成的制单主键数组。"));
            } else if (mps && (path.endsWith("/transitions/close") || path.endsWith("/transitions/reopen"))) {
                op.put("description", op.get("description") + "。传制单主键和最新版本。启用结案归集时另验成本试算接口及归集权限，归集不等于确认成本。");
            } else if (mps && !path.contains("/row-fields/")) {
                // 预览用于新建和编辑时，按实际业务行为区分上游授权。
                op.put("description", op.get("description") + "。一张制单对应一个生产订单和一个款号。"
                        + (path.endsWith("/sources/{id}") ? "id 传生产订单主键。新建需制单新增及双方转单权，编辑传本单 excludeId 并复核修改权。"
                        : path.endsWith("/executions") ? "仅列可用的已审制单。按生产订单 productionId 或生产行 productionLineId 查找。lines[].id 是制单行键，quantity 是下达量，剩余额度由下游复核。"
                        : path.endsWith("/operations") ? "须能新增或编辑制单，并有工序查询及关联字段查看权。工价与工时按授权返回。"
                        : path.contains("/transitions/") ? "传制单 id、最新 version。撤审不释放数量，草稿作废或删除释放。"
                        : "productionVersion 取生产订单版本，按 productionLineId 分次下达，不得超过 available。"
                        + "工序按 operationId 选用。配码和工序的动态列分别传 lines[].rowExtensions、steps[].rowExtensions，工作簿分组为 lines 和 steps。"
                        + "仅草稿可改，带回 id、version 和保留行主键。"));
            }
            if (notice != null && path.endsWith("/transitions/autoAllot")) {
                op.put("description", op.get("description") + "。传通知单主键和最新版本，返回原通知单主键。按公司设置生成调拨单，逐仓复核操作权。生成、审核及过账须分别授权。");
            } else if (notice != null && !path.contains("/row-fields/")) {
                // 配库和生成下游领料不能按通知重复记库存。
                op.put("description", op.get("description") + "。按品类、来源和仓库逐项授权。"
                        + (path.endsWith("/options") ? "先确定 sourceType，按 sourceId 取 demand。选批时传已审核通知 id 及本单明细 demand，另验配库权限。"
                        : path.contains("/import") ? "按 groupKey 分单。来源类型用中文，关联列填完整可见标签。仅导入草稿。"
                        : path.contains("/transitions/") ? "传通知 id 和最新 version。配库未传 allocations 时自动分配，取消配库释放占用。"
                        + "转领料需目标新增及转单权限，转单后由下游接管占用。通知不直接过账。"
                        : "按 sourceType 区分生产订单 plan、外协加工 process 和物料加工 material。"
                        + "demand 原样带回选项 value，切勿自行拼接。仅生产订单可限定 mpsId。"));
            }
            if (notice != null && path.endsWith("/transitions/transfer")) {
                op.put("description", op.get("description") + "。生产订单须授权 POST /openapi/supply/Issue，外协加工须授权 POST /openapi/cooperation/"
                        + notice.name() + "pick，物料加工须授权 POST /openapi/cooperation/" + notice.name() + "issue。");
            }
            if (batchTransition()) {
                op.put("description", op.get("description") + "。rows 传 1 至 50 组不同单据的 id 和 version，禁止携带 values 或 extensions。逐单校验，失败整批回滚，成功按原顺序返回主键。");
            } else if ((kind == SupplyKind.Hold || kind == SupplyKind.Transit) && path.endsWith("/batches")) {
                op.put("description", op.get("description") + "。rows 传 1 至 50 份独立抵扣草稿，逐行复核计划、仓库、来源和可用量，失败整批回滚。");
            }
            if (kind == SupplyKind.Hold && (path.equals("/openapi/supply/Hold") || path.endsWith("/batches")) && verb.equals("POST")) {
                op.put("description", op.get("description") + "。按已审库存或在途抵扣转同仓调拨时填 values.reservationId。另验来源调拨权和目标调拨查询、新增及接口授权。");
            }
            if (track) {
                // 汇总与下钻使用相同的生产订单范围。
                op.put("description", op.get("description") + "。split=true 按生产款色码行展示，详情 id 始终传 orderId。按净入库跟踪完工。已排数量与末次排产日只统计已审排产。"
                        + "材料需求、齐料及报工只统计获授权来源，缺失的指标不能视为零。");
            }
            if (ledger) {
                // 不同币种分开汇总，核销不增加业务流水。
                op.put("description", op.get("description") + "。按记账时间筛选，含起止日。view 可选 ACTIVITY 发生额、BALANCE 余额、DETAIL 台账、QUARTER 季度对账。"
                        + "各往来对象和币种分别汇总，只取授权来源。partnerId 需同时传 partnerType。动态字段仅限 DETAIL 指定 kind 后筛选。"
                        + (path.endsWith("/exports") ? "导出另需所涉来源单据的导出权。" : ""));
            }
            if (schedule) {
                // 锁排作用于拆分后的草稿，不能替代原排产单审核。
                op.put("description", op.get("description") + "。" + scheduleNotes());
            }
            if (cost) {
                // 制单修改及下游成本变化均可能使试算失效。
                op.put("description", op.get("description") + "。id 为制单主键。详情实时试算，列表和历史按核算记录展示。"
                        + "确认须用最新试算的 version、revision 及 fingerprint。存在缺价、缺费等问题不能确认，核算及撤销均不产生财务流水。");
            }
            if (report == StockReportKind.finished && (path.endsWith("/page") || path.endsWith("/exports"))) {
                // 多批次合并后没有唯一制单，只有成品批次台账提供制单号筛选。
                op.put("description", op.get("description") + "。有权查看制单来源时，keyword 可按制单号检索批次。");
            }
            if (kind == SupplyKind.Schedule || kind == SupplyKind.Outsource) {
                // 区分两种来源行，禁止把单头键放到行内。
                op.put("description", op.get("description") + "。productionId 是生产订单行键，values.mpsLineId 可选同一生产行的已审制单行。");
            } else if (kind == SupplyKind.Progress || kind == SupplyKind.Accept) {
                op.put("description", op.get("description") + "。制单行由来源单继承，不能另传。");
            } else if (kind == SupplyKind.Issue || kind == SupplyKind.Extra) {
                op.put("description", op.get("description") + "。values.mpsId 可选制单头。查询 mpsId 选项时 parent 传生产行键。"
                        + (kind == SupplyKind.Issue ? "另传需求对应的 bomId，通知转单沿用原占用。" : "生产补料不重复占正常用量。"));
            } else if (kind == SupplyKind.Refund) {
                op.put("description", op.get("description") + "。制单由原领料或补料继承，按原批次退回。");
            }
            if (progress) {
                // 采购进度的两个版本不可互用。
                op.put("description", op.get("description") + "。id 为采购明细主键，version 取采购单，revision 取进度行，无记录时为 0。"
                        + (verb.equals("GET") ? "仅统计可见且已生效的来源。按面辅料动态字段筛选须指定 accessoryFlag。"
                        : "一次提交 1 至 100 行。复核与撤销复核仅传三个定位字段。已复核不能改备注，传空串清空对应列。"));
            }
            if (workday) {
                // 日期生成和修改使用不同的定位字段，试算无写入。
                op.put("description", op.get("description") + "。日历全公司共用。"
                        + (path.endsWith("/estimates") ? "含起始日计算 1 至 365 个工作日，未配置日期按可工作处理。"
                        : path.endsWith("/generations") ? "按 YYYY-MM 创建缺失日期，weekdays 中周一为 1，周日为 7。保留已有安排。"
                        : verb.equals("PUT") ? "仅提交已生成的日期，每次 1 至 31 条，逐条带 id 和 version。kind 为 WORK、REST、HOLIDAY 或 EXTRA。"
                        : "yearMonth 使用 YYYY-MM。未生成的日期没有业务主键，应先生成再编辑。"));
            }
            if (kind != null && kind.delivery()) {
                // 送货和收货的数量分别由采购行、送货单控制。
                op.put("description", op.get("description") + "。送货不记库存，purchaseId 取对应品类的采购行。"
                        + (path.endsWith("/deliveries") ? "rows 按送货单顺序传 1 至 100 条，依次返回主键。"
                        : path.contains("/import") ? "模板以采购单号 purchaseNo 和行号 lineNo 识别来源。" : ""));
            }
            if (kind == SupplyKind.Receipt) {
                op.put("description", op.get("description") + "。可选送货单 sourceId，候选的 parent 传采购行 purchaseId，核对 batch 与 remaining。");
            }
            if (kind != null && path.endsWith("/links")) {
                // 关联单据只返回双向复核后的内容，不把不可见的额度当成零。
                op.put("description", op.get("description") + "。按来源、目标范围及字段授权查询关联单据，数量与剩余额度可能省略。");
            } else if (kind != null && kind.inspection() && !batchTransition() && !path.contains("/transitions/") && !path.contains("/row-fields/")) {
                // 前置检验和入库复检与库存记账隔离。
                op.put("description", op.get("description") + "。" + inspectionNotes());
            }
            if ((kind == SupplyKind.Inbound || kind == SupplyKind.Reject) && !path.contains("/transitions/")) {
                // 保留通用质检历史来源，新增两个分档来源均受对应记录和字段范围限制。
                op.put("description", op.get("description") + "。可选来源包括来料质检、面料检验单和辅料检验单，按来源权限和剩余额度筛选。");
            }
            if (kind != null && kind.required.contains("demand")) {
                // 库存抵扣、在途抵扣和领料的需求占用与生产单调整互斥。
                op.put("description", op.get("description") + "。选择需求、新建、更换来源或扩大占用另验订单物料计划查询及转单权。"
                        + "生产订单有待批调整时禁止新建、编辑、审核和过账，历史仍可查看和释放。");
            }
            if (outside) {
                // 业务行键和库存批次键分别用于追踪在外余额和仓内实存。
                op.put("description", op.get("description") + "。按原发料仓、领料及加工来源权限核查。"
                        + (path.endsWith("/events")
                        ? "lineId 传台账行 id。delta 为有符号在外变动，runningBalance 为该次变动后在外数量。"
                        : "按领料行统计。余额为已发减已退、实耗和损耗，另扣待过账占用得到可用数。筛选领料动态字段时须指定 kind。"));
            }
            if (warehouseRule) {
                // 规则操作权不能替代对目标单据及来源档案的鉴权。
                op.put("description", op.get("description") + "。" + warehouseRuleNotes());
            }
            if (documentFields() && !verb.equals("GET")) {
                // 配置、预览与实际发送各自核权，不把动态列的允许操作理解为单据写权限。
                op.put("description", op.get("description") + (path.endsWith("/webhook-events")
                        ? "。只能发送已保存记录，按当前按钮绑定和映射字段逐项校验。"
                        : warehouseRuleFields() ? "。仅更新规则档案的动态字段，需核对记录版本和页面版本。"
                        : path.startsWith("/openapi/pageFields/workday/") ? "。仅更新已生成日期，需核对记录版本和页面版本。"
                        : path.startsWith("/openapi/pageFields/orderTask/") ? "。核对任务状态、记录版本和页面版本。"
                        : inspectionFields() ? "。只允许变更已保存草稿，检验单修改和转单授权须同时满足。"
                        : path.startsWith("/openapi/pageFields/qualityPlan/") || path.startsWith("/openapi/pageFields/materialPricing/")
                                || path.startsWith("/openapi/pageFields/finishedInspection/") ? "。仅草稿可改，核对记录版本和页面版本。"
                        : path.startsWith("/openapi/pageFields/mpsOrder/") || path.startsWith("/openapi/pageFields/notice")
                                ? "。仅草稿可改，需核对记录版本和页面版本。"
                        : path.startsWith("/openapi/pageFields/finance") ? "。财务单据仅草稿可改，需核对记录版本和页面版本。"
                        : "。仅草稿可改，需核对记录版本和页面版本。" + (path.startsWith("/openapi/pageFields/stock")
                                ? "操作仓库必须在授权范围内。" : "关联生产来源时另需转单权限。")));
            }
            if (path.contains("/row-fields/")) {
                op.put("description",op.get("description") + "。section 指定当前详情分组，使用已保存明细的行键和版本。"
                        + (pricing ? "报价分项传 parts。" : sales ? "销售物料和费用传 costs。" : "")
                        + (sampleKind != null && !sampleKind.sections().isEmpty() ? "附加分组可传 "
                        + String.join("、", sampleKind.sections().keySet().stream().sorted().toList()) + "。" : "")
                        + (kind != null && kind.inspection() ? "理化项目传 tests，缺陷传 flaws，面料卷匹传 rolls。合并行动态列后将对应分组序列化为 JSON 字符串。" : "")
                        + (mps ? "配码传 lines，工序传 steps。" : "")
                        + (cooperation == CooperationKind.process || cooperation == CooperationKind.material
                        ? "调整工序计价传 adjustmentCrafts，付款分期传 adjustmentTerms，合同费用传 adjustmentFees。" : "")
                        + (path.startsWith("/openapi/partner/factory/") ? "生产线传 lines，另验生产线权限。" : "")
                        + (path.startsWith("/openapi/partner/supplier/") ? "附件传 attachments，付款方式传 payTypes，另验分组权限。" : "")
                        + ("GET".equals(verb) ? "导出当前有权查看的动态列。"
                        : "仅返回按行键分组的草稿补丁，不写库。请合并到原明细的 rowExtensions 后按原单保存。空白保留，#清空 删除值。")
                        + (path.startsWith("/openapi/product/item/") ? "套装组成传 parts，货品规格传 skus，套装规格对照传 mappings 并指定套装 skuId。导入对照前须停用此规格。内建子款传 ownerSetId。"
                        + "技术资料分别传 techConsumption、techPack、techWash、techFee、techGrade、techFitting、techFill、techBox、techStandard、techCustoms、techPaper、techPattern 或 techCustomer，合并后按分组版本保存。"
                        : path.startsWith("/openapi/customer/") ? "客户收货地址传 addresses。" : ""));
            }
            if (path.endsWith("/notes") && verb.equals("PUT")) {
                op.put("description", op.get("description") + "。只保存报表独立备注，不改原单。version=0 另验 noteAdd，后续携最新备注版本另验 noteUpdate。"
                        + "extensions 使用该报表专属备注资源的可写列，逐项传字符串数组。");
            }
            if (path.endsWith("/print-preview")) {
                op.put("description", op.get("description") + "。ids 传 1 至 20 个不同的已保存记录主键。仅返回有权查看的打印列，任一越权整批拒绝。");
            }
            if (path.equals("/openapi/order/production-order/reviews/release")) {
                op.put("description", op.get("description") + "。可在 others 追加至多 49 张不重复的生产订单。每张单独提交 id 和 version，任一失败整批回滚。");
            }
            if (path.equals("/openapi/stock/finished/merges")) {
                op.put("description", op.get("description") + "。另需批准调用 POST /openapi/stock/adjust。");
            }
            if (path.equals("/openapi/finance/prepayment/origins")) {
                op.put("description", op.get("description") + "。面辅料采购候选在授权范围内返回只读分期日期 installmentDates。");
            }
            if (path.equals("/openapi/stock/finished/notes")) {
                op.put("description", op.get("description") + "。可在 additional 追加 1 至 99 个批次，逐项传 lotId、version、extensions，任一失败整批回滚。");
            }
            if (path.endsWith("/tech/{group}") && verb.equals("PUT")) {
                op.put("description", op.get("description") + "。paper 分组一次绑定多行图档另需 product:item:paperBatch。customer 分组需姓名、内部裁剪号、部位及客户尺寸文本。");
            }
            if (path.contains("/approval-plan") || cooperation != null && path.endsWith("/transitions/approve")
                    && Set.of(CooperationKind.material, CooperationKind.fabricin, CooperationKind.accessoryin).contains(cooperation)) {
                op.put("description", op.get("description") + "。预览有 inKind 或非空 raws 时，审核原样回传 planFingerprint。指纹缺失或过期返回 30038，须重新预览。");
            }
            op.put("x-open-grants",List.of(route));
            op.put("parameters",parameters);
            parameters.add(Map.of("in","header","name","X-Request-Id","required",true,"description","每次调用生成新值，应用内唯一",
                    "schema",Map.of("type","string","pattern","^[A-Za-z0-9._-]{1,64}$"),"example","demo-0001"));
            // 代办身份不在名单时的处理方式与当前操作的网关判定保持一致。
            parameters.add(Map.of("in","header","name","X-Act-As","required",false,"description",
                    route.requiresListedDelegate() ? "代办用户主键，名单外返回 403 DELEGATE_DENIED" : "代办用户主键，名单外按应用执行",
                    "schema",Map.of("type","string")));
            request.put("method",verb);
            request.put("headers",Map.of("X-App-Id","<APP_ID>","X-App-Key","<APP_KEY>","X-Request-Id","<UNIQUE_REQUEST_ID>"));
            for (Parameter p : method.getParameters()) bind(p);
            if (examples.get("query") instanceof Map<?, ?> values) {
                // 分页大小须来自当前公司的分页设置，不能由脱敏示例覆盖。
                values.forEach((name, value) -> {
                    if (!"pageSize".equals(name)) query.put(name.toString(), value);
                });
            }
            request.put("url",url);
            if (!query.isEmpty()) request.put("query",query);
            op.put("x-request-example",request);
            response(method.getGenericReturnType());
            return Map.of("openapi","3.0.3","info",Map.of("title",title,"version","1.0"),
                    "paths",Map.of(path,Map.of(verb.toLowerCase(Locale.ROOT),op)),
                    "components",Map.of("schemas",models,"securitySchemes",Map.of(
                            "AppId",header("X-App-Id"),"AppKey",header("X-App-Key"))),
                    "security",List.of(Map.of("AppId",List.of(),"AppKey",List.of())));
        }

        private Object header(String name) {
            return Map.of("type","apiKey","in","header","name",name);
        }

        private JsonNode schema(Type type) {
            var resolved = ModelConverters.getInstance().resolveAsResolvedSchema(new AnnotatedType(type).resolveAsRef(true));
            resolved.referencedSchemas.forEach((name,s) -> {
                // 订单共用 DTO，只在支持该来源或审批条件的业务入口公开相应字段。
                JsonNode model = Json.mapper().valueToTree(s);
                if (model.path("properties") instanceof ObjectNode properties) {
                    if (!purchase && (name.equals("OrderLineVO") || name.equals("OrderLineAddDTO"))) {
                        properties.remove(List.of("processingLineId", "processingNo"));
                    }
                    if (!purchase && name.startsWith("TradeOrder")) properties.remove(List.of("autoCloseOddments", "recheckedAt", "factoryFinancedAt"));
                    // 生产订单和申购原单共用模型，只有采购单能在原单填写选商依据，申购转单另用独立行模型。
                    if (!purchase && (name.startsWith("TradeOrder") || name.equals("OrderLineAddDTO"))) {
                        properties.remove(List.of("selectionConfirmed", "selectionReason", "selectionStamp"));
                    }
                    if (path.startsWith("/openapi/stock/") && path.endsWith("/notes")
                            && !path.endsWith("/finished/notes") && name.equals("Note")) properties.remove("additional");
                    if (progress && name.equals("Row") && verb.equals("POST")) {
                        if (!path.endsWith("/reply")) properties.remove(List.of("replyOverDays", "replyPoints", "replyReason"));
                        if (!path.endsWith("/remark")) properties.remove(List.of("remark1", "remark2", "remark3", "remark4", "remark5"));
                        if (!path.endsWith("/closeLine")) properties.remove("lineCloseReason");
                    }
                    if (finished && path.endsWith("/paper") && name.equals("DynamicColumn")) {
                        // 打印明细值为已净化的文本、数值或布尔量，不返回业务实体。
                        properties.putObject("values").put("type", "array").set("items", Json.mapper().valueToTree(
                                Map.of("oneOf", List.of(Map.of("type", "string"), Map.of("type", "number"), Map.of("type", "boolean")))));
                    }
                    if (name.equals("AdjustmentHistoryVO")) {
                        if (purchase) properties.remove(List.of("oldPo", "newPo", "oldQuantity", "newQuantity", "reply"));
                        else properties.remove(List.of("oldPrice", "newPrice"));
                    }
                    if (!path.contains("-requisition") && (name.startsWith("OrderLine") || name.equals("TradeOrderImportDTO"))) {
                        properties.remove(List.of("requisitionClosed", "suggestedSupplierId", "suggestedSupplierName",
                                "cuttingPlanId", "cuttingPlanNo", "cuttingPlanVersion"));
                    }
                }
                models.put(name, model);
            });
            return Json.mapper().valueToTree(resolved.schema);
        }

        private JsonNode deref(JsonNode schema) {
            String ref = schema.path("$ref").asText();
            return ref.isEmpty() ? schema : models.get(ref.substring(ref.lastIndexOf('/')+1));
        }

        private void bind(Parameter p) {
            if (p.getType().getName().startsWith("jakarta.servlet.")) return;
            var body = p.getAnnotation(RequestBody.class);
            var variable = p.getAnnotation(PathVariable.class);
            var param = p.getAnnotation(RequestParam.class);
            String name = p.getName();
            if (variable != null) name = alias(variable.name(),variable.value(),name);
            if (param != null) name = alias(param.name(),param.value(),name);
            if (variable != null && !path.contains("{"+name+"}")) return;
            if (MultipartFile.class.isAssignableFrom(p.getType())) {
                payload("multipart/form-data",Map.of("type","object","required",List.of(name),
                        "properties",Map.of(name,Map.of("type","string","format","binary"))),Map.of(name,evidence ? "@receipt.png" : "@demo.xlsx"),true);
                return;
            }
            if (body != null && sampleKind == SampleKind.quote && path.endsWith("/batches")) {
                // 报价为扁平授权对象，批量内层与普通新增共享结构，单独强制客户。
                var quote = Map.of("allOf", List.of(documentContract(false), Map.of("required", List.of("customerId"))));
                var entry = Map.of("type", "object", "required", List.of("quote", "styleVersion"), "properties",
                        Map.of("quote", quote, "styleVersion", Map.of("type", "integer", "minimum", 0)));
                var entries = Map.of("type", "array", "minItems", 1, "maxItems", 20, "items", entry);
                payload("application/json", Map.of("type", "object", "required", List.of("entries"),
                        "properties", Map.of("entries", entries)), Map.of("entries", List.of(
                        Map.of("styleVersion", 1, "quote", sampleDocument(false)))), true);
                return;
            }
            if (body != null && path.equals("/openapi/cooperation/process/allocations")) {
                // 外协批量分配沿用新增模型，补足按厂和工序分组需要的三个单头字段。
                var fields = List.of("productionId", "processId", "factoryId");
                var draft = Map.of("allOf", List.of(documentContract(false), Map.of("required", fields)));
                var items = Map.of("type", "array", "items", draft, "minItems", 1, "maxItems", 30);
                var example = businessDocument(false);
                fields.forEach(key -> example.putIfAbsent(key, documentValue(key)));
                payload("application/json", Map.of("type", "object", "properties", Map.of("drafts", items),
                        "required", List.of("drafts")), Map.of("drafts", List.of(example)), true);
                return;
            }
            if (body != null && (sampleKind != null || sales || mps || notice != null || cooperation != null || stock != null || finance != null)
                    && path.matches("/openapi/[^/]+/[^/]+")) {
                // 扁平单头和明细按各自枚举声明，纠错行另走导入契约。
                payload("application/json", documentContract(false), sampleKind != null ? sampleDocument(false) : businessDocument(false), true);
                return;
            }
            JsonNode type = schema(p.getParameterizedType());
            if (body != null && deref(type) instanceof ObjectNode model) {
                if (verb.equals("PUT") || verb.equals("DELETE")) describePatch(p.getType(), model);
                if (examples.containsKey("body")) describeFlatInput(model);
            }
            if (body != null) {
                if (sales && path.endsWith("/adjust")) {
                    // 每次只允许调整数量或价格，动作由实际提交的字段决定。
                    ((ObjectNode) deref(type)).set("oneOf", Json.mapper().valueToTree(List.of(
                            Map.of("required", List.of("quantity")), Map.of("required", List.of("price")))));
                }
                if (type.path("$ref").asText().endsWith("/ProductItemActionDTO")) {
                    // 款号动作共用 DTO，生成规格的品牌范围和行初值不能应用于其他动作。
                    var model = (ObjectNode) deref(type);
                    var fields = (ObjectNode) model.path("properties");
                    var required = new ArrayList<>(List.of("id", "version"));
                    switch (path) {
                        case "/openapi/product/item/status" -> required.add("disabledFlag");
                        case "/openapi/product/item/sku/status" -> required.addAll(List.of("skuId", "disabledFlag"));
                        case "/openapi/product/item/sku/approval" -> required.addAll(List.of("skuId", "priceApprovedFlag"));
                        case "/openapi/product/item/sku/mapping" -> required.addAll(List.of("skuId", "mappings"));
                    }
                    model.set("required", Json.mapper().valueToTree(required));
                    var allowed = new HashSet<>(required);
                    if (!path.endsWith("/mapping")) allowed.add("ownerSetId");
                    if (path.endsWith("/sku")) {
                        allowed.addAll(List.of("rowExtensions", "barcodes", "itemBrandIds"));
                        fields.set("itemBrandIds", Json.mapper().valueToTree(Map.of("type", "array", "minItems", 1,
                                "uniqueItems", true, "items", Map.of("type", "string"))));
                    }
                    fields.retain(allowed);
                }
                // 加工入库沿用当前入库仓，其余单据和非审核操作不能捎带原料出库分配。
                if (cooperation != null && path.contains("/transitions/")) {
                    var fields = (ObjectNode) deref(type).path("properties");
                    if (cooperation != CooperationKind.material || !path.endsWith("/approve")) fields.remove(List.of("inWarehouseId", "noNeedIn"));
                    if (!path.endsWith("/approve") || !Set.of(CooperationKind.material, CooperationKind.fabricin,
                            CooperationKind.accessoryin).contains(cooperation)) fields.remove(List.of("rawPicks", "planFingerprint"));
                }
                if (selection()) {
                    // 选择行统一使用字符串主键，避免接入方丢失长整型精度。
                    var fields = (ObjectNode) deref(type).path("properties");
                    var id = Map.of("type", "string", "pattern", "^[1-9][0-9]{0,18}$");
                    fields.set("id", Json.mapper().valueToTree(id));
                    fields.set("lineIds", Json.mapper().valueToTree(Map.of("type", "array", "minItems", 1,
                            "maxItems", 500, "uniqueItems", true, "items", id)));
                }
                if (mps && path.endsWith("/batches")) {
                    // 参照整单和按色来源主键均使用十进制字符串。
                    var fields = (ObjectNode) deref(type).path("properties");
                    var id = Map.of("type", "string", "pattern", "^[1-9][0-9]{0,18}$");
                    var order = Map.of("type", "object", "required", List.of("id", "version"), "properties",
                            Map.of("id", id, "version", Map.of("type", "integer", "minimum", 0)));
                    fields.set("orders", Json.mapper().valueToTree(Map.of("type", "array", "minItems", 1, "maxItems", 100, "items", order)));
                    fields.set("lineIds", Json.mapper().valueToTree(Map.of("type", "array", "minItems", 1, "maxItems", 500, "items", id)));
                }
                if (mps && path.endsWith("/suit")) {
                    // 与候选接口保持主键字符串约定，避免接入方将长整型解析为浮点数。
                    var fields = (ObjectNode) deref(type).path("properties");
                    var id = Map.of("type", "string", "pattern", "^[1-9][0-9]{0,18}$");
                    fields.set("productionId", Json.mapper().valueToTree(id));
                    fields.set("partIds", Json.mapper().valueToTree(Map.of("type", "array", "minItems", 1,
                            "maxItems", 500, "uniqueItems", true, "items", id)));
                    fields.set("billGenType", Json.mapper().valueToTree(Map.of("type", "integer", "enum", List.of(1, 2, 3))));
                }
                // 共享 DTO 中的互斥来源和日期必须按入口精确展示。
                if (finished && (path.endsWith("/finished") || path.endsWith("/rechecks"))
                        || plan && path.endsWith("/plan") || warningPurchase) {
                    describeWrite((ObjectNode) deref(type));
                }
                if ((schedule && path.endsWith("/splits")) || (cost && path.endsWith("/confirm"))) {
                    // DTO 由多个动作复用。只对正式拆分和确认核算追加该操作特有的必填项。
                    var mandatory = ((ObjectNode) deref(type)).withArray("required");
                    // 已声明的必填项直接沿用，兼容业务模型将来独立声明约束。
                    String key = schedule ? "days" : "fingerprint";
                    if (!required(deref(type), key)) mandatory.add(key);
                }
                // 送货纠错按 Excel 行传递，不能套用单据的 values 契约。
                boolean command = kind != null && !path.endsWith("/imports") && !path.contains("/delivery-");
                Object example = command ? supplyBody() : inputExample(type);
                payload("application/json", command ? supplySchema() : type, example, body.required());
            } else if (variable != null || param != null) {
                parameter(name,type,variable != null,variable != null || param.required() && ValueConstants.DEFAULT_NONE.equals(param.defaultValue()), null);
            } else {
                JsonNode dto = deref(type);
                // 直接读取控制器参数的表头声明，避免新增分页、日志、矩阵和导出漏掉 Spring 索引参数。
                var headers = p.getType().getAnnotation(PageParam.Headers.class);
                dto.path("properties").fields().forEachRemaining(e -> {
                    // 矩阵分类同时由显式请求参数和查询 DTO 绑定，保留显式必填声明。
                    if (parameters.stream().anyMatch(arg -> "query".equals(arg.get("in")) && e.getKey().equals(arg.get("name")))) return;
                    parameter(e.getKey(), e.getValue(),false,required(dto,e.getKey()), headers);
                });
            }
        }

        /**
         * 执行流程：细化当前动作的来源键 -> 移除互斥字段 -> 标明必填项与行数。
         * @param model 当前单接口独立的请求模型
         */
        private void describeWrite(ObjectNode model) {
            // 调整文档中的属性，不改变控制器共享 DTO。
            var fields = (ObjectNode) model.path("properties");
            if (warningPurchase) {
                // 转单不能复用申购、加工、生产订单等明细来源。
                var lines = (ObjectNode) fields.path("lines");
                lines.put("minItems", 1).put("maxItems", 50);
                var item = (ObjectNode) deref(lines.path("items"));
                ((ObjectNode) item.path("properties")).remove(List.of("requisitionLineId", "processingLineId",
                        "sourceOrderId", "sourceOrderVersion", "sourceBomId", "sourceLineIds"));
                for (String name : List.of("itemId", "quantity", "unitName")) {
                    if (!required(item, name)) item.withArray("required").add(name);
                }
                for (String name : List.of("warehouse", "partyId")) {
                    if (!required(model, name)) model.withArray("required").add(name);
                }
                return;
            }
            if (verb.equals("PUT")) {
                // 草稿保留原单来源及送检日，修改方案保留未传属性。
                if (finished) fields.remove(List.of("date", "mpsId", "mpsLineId", "parentId", "parentVersion", "mpsVersion",
                        "sampleId", "sampleLineId", "sampleVersion", "gradeVersion", "expectedPlanId"));
                model.set("required", Json.mapper().valueToTree(List.of("id", "version")));
                return;
            }
            fields.remove(List.of("id", "version"));
            if (plan) {
                model.set("required", Json.mapper().valueToTree(List.of("name", "kind", "effectiveDate")));
                return;
            }
            // 初检在制单与样单间二选一，复检按原单派生，不能通过换来源增加检验额度。
            boolean recheck = path.endsWith("/rechecks");
            fields.remove(recheck ? List.of("mpsId", "mpsLineId", "sampleId", "sampleLineId") : List.of("parentId", "parentVersion"));
            var required = new ArrayList<>(List.of("date", "batchQty", "inspectionQty", "badQty"));
            if (recheck) {
                required.addAll(List.of("parentId", "parentVersion"));
            } else {
                model.set("oneOf", Json.mapper().valueToTree(List.of(
                        Map.of("required", List.of("mpsId", "mpsLineId"), "not", Map.of("anyOf", List.of(
                                Map.of("required", List.of("sampleId")), Map.of("required", List.of("sampleLineId"))))),
                        Map.of("required", List.of("sampleId", "sampleLineId"), "not", Map.of("anyOf", List.of(
                                Map.of("required", List.of("mpsId")), Map.of("required", List.of("mpsLineId"))))))));
            }
            model.set("required", Json.mapper().valueToTree(required));
        }

        /** 默认仓库规则仅有档案字段，无单据状态和明细行。 */
        private boolean warehouseRuleFields() {
            return path.startsWith("/openapi/pageFields/basicWarehouseRule/");
        }

        /** 仅面料、辅料分档检验使用理化项目行键。 */
        private boolean inspectionFields() {
            return path.startsWith("/openapi/pageFields/supplyFabricQuality/") || path.startsWith("/openapi/pageFields/supplyAccessoryQuality/");
        }

        /** 款号用料确认和销售按行操作均只接收单头主键、版本和所选行。 */
        private boolean selection() {
            return path.startsWith("/openapi/product/item/material/") && !path.endsWith("/sample")
                    || path.matches("/openapi/sales/order/(approveStyle|unapproveStyle|financeStyle|unfinanceStyle|closeLine|reopenLine)");
        }

        /** 仅在支持作为后续单据来源的样衣详情开放参照查询。 */
        private boolean sampleTransfer() {
            return Set.of(SampleKind.quote, SampleKind.progress, SampleKind.capacity, SampleKind.review,
                    SampleKind.order, SampleKind.schedule).contains(sampleKind);
        }

        /** 执行流程：识别外协、库存、财务与仓库规则的页面资源 -> 复用记录字段示例。 */
        private boolean documentFields() {
            // 财务的单头、明细与其他业务单据共用页面发布和记录版本契约。
            return warehouseRuleFields() || inspectionFields() || path.startsWith("/openapi/pageFields/cooperation")
                    || path.startsWith("/openapi/pageFields/sample")
                    || path.startsWith("/openapi/pageFields/orderTask/") || path.startsWith("/openapi/pageFields/qualityPlan/")
                    || path.startsWith("/openapi/pageFields/finishedInspection/") || path.startsWith("/openapi/pageFields/materialPricing/")
                    || path.startsWith("/openapi/pageFields/workday/") || path.startsWith("/openapi/pageFields/mpsOrder/")
                    || path.startsWith("/openapi/pageFields/notice")
                    || path.startsWith("/openapi/pageFields/salesOrder/") || path.startsWith("/openapi/pageFields/stock") || path.startsWith("/openapi/pageFields/finance");
        }

        /**
         * 产线排期按真实操作说明各自的并发和权限条件。
         * 执行流程：识别产能维护或查询 -> 区分拆分、顺延与锁排 -> 导出沿用排产筛选。
         * @return 当前排期操作的输入约束与生效边界
         */
        private String scheduleNotes() {
            // 每一条路由只说明自身可接受的值，防止对试排结果直接发起审核。
            if (path.endsWith("/capacities")) return verb.equals("GET")
                    ? "按工厂、产线和日期区间查共享产能，最多 93 天。occupied 为已排总量，不返回其他部门明细。"
                    : "按工厂和产线维护每日产能。新日期需要新增产能权，已有日期需修改权和该日 id、version。0 表示停产。";
            if (path.endsWith("/splits") || path.endsWith("/preview")) {
                return "productionId 传生产订单行键，mpsLineId 可选对应制单行。自 bizDate 起按工作日和可用日产能拆分。"
                        + (path.endsWith("/preview") ? "只试排，无草稿写入。" : "原样带回试排 days，计划变化后须重新试排。一日一张排产草稿。");
            }
            if (path.endsWith("/shifts")) return "bizDate 晚于当前排产日。寻找容纳整张草稿的最早工作日。锁排后须先解锁。";
            if (path.endsWith("/exports")) return "沿用生产排产筛选范围，另验导出权。";
            return "传生产排产草稿 id 和最新 version。锁排及解锁分别授权，已锁排草稿不能编辑或顺延。";
        }

        /**
         * 执行流程：定位任务、采购价或品质方案 -> 区分新增和草稿修改 -> 补充已保存记录的状态。
         * @param saved 是否作为读取结果展示
         * @return 同一业务在写入和读取时的示例字段
         */
        private Map<String, Object> recordExample(boolean saved) {
            // 版本仅用于更新或已持久化的记录。
            var row = new LinkedHashMap<String, Object>();
            if (saved || verb.equals("PUT")) row.putAll(Map.of("id", "10001", "version", 1));
            if (task) {
                // 变更责任人只能使用指派动作。
                if (saved || verb.equals("POST")) row.putAll(Map.of("productionId", "10003", "assigneeId", "10004"));
                row.putAll(Map.of("title", "核对首件", "dueDate", "2027-01-04"));
                if (saved) row.putAll(Map.of("number", "DEMO-RW-01", "status", "PENDING", "productionNo", "DEMO-MO-01"));
            } else if (pricing) {
                // 供应商价没有损耗率。
                row.putAll(Map.of("materialId", "10005", "supplierId", "10002", "unitName", "米",
                        "minQty", "10", "price", "22.8", "validFrom", "2026-01-01"));
                if (saved) row.put("status", "APPROVED");
            } else {
                // 通用辅料方案不绑定客户，不传 AQL 批量区间。
                row.putAll(Map.of("name", "辅料外观检查", "kind", "ACCESSORY", "effectiveDate", "2026-01-01",
                        "requirement", "核对色号和外观", "samplingLevel", "II", "qualityLevel", "2.5"));
                if (saved) row.put("published", true);
            }
            return row;
        }

        /**
         * 执行流程：定位配码或复检原单 -> 填写实测结果 -> 详情展示只读判定。
         * @param saved 是否返回已经登记的检验单
         * @return 与预览行键和复检数量一致的示例
         */
        private Map<String, Object> finishedExample(boolean saved) {
            // 原单复检仅携带原单版本，不允许指定另一制单。
            boolean recheck = path.endsWith("/rechecks");
            var row = new LinkedHashMap<String, Object>();
            if (saved || verb.equals("PUT")) row.putAll(Map.of("id", "10001", "version", 1));
            if (recheck) row.putAll(Map.of("parentId", "10001", "parentVersion", 1, "date", "2026-12-29"));
            else if (saved || verb.equals("POST") || path.endsWith("/preview")) {
                row.putAll(Map.of("mpsId", "10003", "mpsLineId", "10002", "date", "2026-12-28"));
            }
            if (path.endsWith("/preview")) {
                // 预览不伪造实测值。
                row.put("mpsVersion", 3);
                row.put("gradeVersion", 2);
                row.put("planId", "10009");
                row.put("availableQty", 10);
                row.put("batchQty", 10);
                row.put("lines", List.of(Map.of("sourceKey", "SIZE-1", "kind", "SIZE", "label", "衣长", "standard", "70")));
                return row;
            }
            // 方案主键仅校验预览是否失效，服务端独立按送检日匹配。
            if (verb.equals("POST")) row.putAll(Map.of("mpsVersion", 3, "gradeVersion", 2, "expectedPlanId", "10009"));
            row.putAll(Map.of("batchQty", recheck ? 1 : 10, "inspectionQty", recheck ? 1 : 8, "badQty", recheck ? 0 : 1));
            if (!recheck) row.putAll(Map.of("defect", "破洞", "defectImages", "10007"));
            if (!path.endsWith("/page")) row.put("lines", List.of(Map.of("sourceKey", "SIZE-1", "actual", "70")));
            if (saved) row.putAll(Map.of("number", "DEMO-QC-01", "status", "APPROVED", "planId", "10009", "passed", false, "goodQty", 7));
            return row;
        }

        /** 同一订单 DTO 复用于采购、申购和生产，示例只填对应类型的业务字段。 */
        private Object inputExample(JsonNode type) {
            if (examples.containsKey("body")) return examples.get("body");
            // 版本为零代表新增独立备注。来源主键始终由已授权的报表行给出。
            if (path.endsWith("/notes") && verb.equals("PUT")) {
                var note = new LinkedHashMap<String, Object>();
                note.put("version", 0);
                note.put("extensions", Map.of("ext_10003", List.of("已核实")));
                if (report != null || month) note.put("lotId", "10001");
                else note.put("id", "10001");
                if (track || progress) note.put("orderId", "10002");
                if (month) note.putAll(Map.of("warehouseId", "10005", "month", "2026-11"));
                return note;
            }
            if (path.equals("/openapi/product/item/material/sample")) {
                return Map.of("id", "10001", "version", 1, "sampleId", "10002", "sampleVersion", 2, "lineIds", List.of("10003"));
            }
            if (path.equals("/openapi/product/customer-price/batch")) {
                return Map.of("targets", List.of(Map.of("id", "10001", "version", 1, "price", "36.5")));
            }
            if (path.equals("/openapi/material/category/position")) return Map.of("id", "10001", "version", 1, "direction", "UP");
            if (path.matches("/openapi/material/(item|accessory)/(barcodes|changes/approval)")) return Map.of("id", "10001", "version", 1);
            if (path.matches("/openapi/material/(item|accessory)/changes")) {
                return Map.of("id", "10001", "version", 1, "changeName", "拉链", "changeReason", "统一物料名称");
            }
            if (path.matches("/openapi/material/(item|accessory)/merger")) {
                return Map.of("id", "10001", "version", 1, "targetId", "10002", "targetVersion", 2);
            }
            if (path.contains("/task/approvals/")) {
                var approval = new LinkedHashMap<String, Object>(Map.of("id", "10001", "version", 1, "revision", 0));
                if (path.endsWith("/copies")) approval.put("copyUserId", "10002");
                if (path.endsWith("/rejections")) approval.put("opinion", "请核实数量");
                return approval;
            }
            if (path.endsWith("/task/batch/warehouses")) {
                return Map.of("tasks", List.of(Map.of("id", "10001", "version", 1)), "warehouseId", "10005");
            }
            if (path.startsWith("/openapi/sample/order/stock/")) {
                var movement = new LinkedHashMap<String, Object>(Map.of("sourceId", "10001", "version", 1,
                        "warehouseId", "10005", "pieceCode", "YY2612290000000001-1-1"));
                if (path.endsWith("/reversals")) movement.put("eventId", "10006");
                return movement;
            }
            if (path.endsWith("/quote/craft-copies")) return Map.of("id", "10001", "version", 1, "sourceId", "10002", "sourceVersion", 2);
            if (path.endsWith("/quote/material-repricing") || path.endsWith("/sales/order/produce")) return Map.of("id", "10001", "version", 1);
            if (kind != null && kind.delivery() && path.contains("/delivery-")) {
                var delivery = new LinkedHashMap<String, Object>(Map.of("id", "10001", "version", 1));
                if (path.endsWith("/delivery-splits")) delivery.putAll(Map.of("quantity", "1.5", "batch", "A2", "rollNumber", "02"));
                if (path.endsWith("/delivery-signatures")) delivery.putAll(Map.of("inboundId", "10002", "targetWarehouseId", "10003", "targetBinId", "10004"));
                return delivery;
            }
            if (path.startsWith("/openapi/stock/sale/reviews/") || path.matches("/openapi/stock/allocate/(shipments|packages|transfers)")) {
                var dispatch = new LinkedHashMap<String, Object>();
                dispatch.put("documents", List.of(Map.of("id", "10001", "version", 1)));
                if (path.endsWith("/packages")) dispatch.put("capacity", 12);
                if (path.endsWith("/transfers")) dispatch.put("targetWarehouseId", "10005");
                return dispatch;
            }
            if (path.equals("/openapi/product/item/volumes")) {
                return Map.of("rows", List.of(Map.of("id", "10001", "version", 1, "volume", "2.35")));
            }
            if (path.equals("/openapi/material/pricing/parts")) {
                return Map.of("id", "10001", "version", 1,
                        "rows", List.of(Map.of("kind", "OTHER", "name", "包装费", "price", "0.3")));
            }
            if (path.equals("/openapi/product/price/batch")) {
                return Map.of("itemId", "10001", "targets", List.of(Map.of("itemId", "10001", "id", "10002", "version", 1)), "tagPrice", 120);
            }
            if (mps && path.endsWith("/batches")) {
                return Map.of("orders", List.of(Map.of("id", "10003", "version", 2)), "byColor", false, "autoApprove", false);
            }
            if (pricing && (path.contains("/reviews/") || path.endsWith("/refresh-colors"))) {
                return Map.of("rows", List.of(Map.of("id", "10001", "version", 1)));
            }
            if (pricing && path.endsWith("/purchase-imports")) {
                return Map.of("kind", "FABRIC_PURCHASE", "orderNos", List.of("DEMO-CG-01"), "supplierId", "10002", "validFrom", "2026-12-29");
            }
            if (plan && path.endsWith("/copies")) {
                return Map.of("rows", List.of(Map.of("id", "10001", "version", 1)), "customerId", "10002", "effectiveDate", "2027-01-01");
            }
            if (purchase && path.endsWith("/prices")) {
                return Map.of("id", "10001", "version", 1, "reason", "供应商修订", "changes", List.of(Map.of("id", "10003", "price", "3.10")));
            }
            if (purchase && path.matches(".*/(submit|withdraw|recheck|unrecheck|factoryFinance|unfactoryFinance)$")) {
                return Map.of("id", "10001", "version", 1);
            }
            if (task && path.contains("/batch/")) {
                // 批量流转使用各行独立的版本，完成结果由同一节点的任务共享。
                var tasks = List.of(Map.of("id", "10001", "version", 2), Map.of("id", "10002", "version", 1));
                return path.endsWith("/completions") ? Map.of("tasks", tasks, "result", "首件通过") : Map.of("tasks", tasks);
            }
            if (path.startsWith("/openapi/order/material-plan/") && verb.equals("PUT")) {
                return Map.of("id", "10001", "version", 1, "rows", List.of(Map.of("sourceBomId", "10003", "sourceLineId", "10004")));
            }
            if (path.endsWith("-requisition/purchases")) {
                // 申购转单携带已转量快照，不能传入客户端自定价格。
                return Map.of("id", "10001", "version", 1, "lines", List.of(Map.of("id", "10003",
                        "partyId", "10002", "quantity", "1.25", "purchasedQuantity", "0")));
            }
            if (selection()) {
                return Map.of("id", "10001", "version", 1, "lineIds", List.of("10002", "10003"));
            }
            if (task || plan || pricing || finished) {
                // 专项操作只允许自己的定位和业务字段，不能把来源和结果带入审批。
                return switch (path) {
                    case "/openapi/order/task", "/openapi/quality/plan", "/openapi/material/pricing" -> recordExample(false);
                    case "/openapi/order/task/assignments" -> Map.of("id", "10001", "version", 1, "assigneeId", "10006");
                    case "/openapi/order/task/completions" -> Map.of("id", "10001", "version", 2, "result", "首件通过");
                    case "/openapi/order/task/cancellations" -> Map.of("id", "10001", "version", 1, "cancelReason", "计划取消");
                    case "/openapi/quality/finished", "/openapi/quality/finished/rechecks" -> finishedExample(false);
                    default -> Map.of("id", "10001", "version", 1);
                };
            }
            if (cooperation != null && path.contains("/adjustments")) {
                // 工序合价等于产出单价，本示例单行的分期总额等于调整后合同额。
                if (path.endsWith("/adjustments")) return Map.of("id", "10001", "version", 1, "reason", "追加产出",
                        "lines", List.of(Map.of("lineId", "10002", "quantity", "12",
                                "crafts", List.of(Map.of("name", "加工", "price", "5")))),
                        "installments", List.of(Map.of("date", "2027-01-15", "amount", "60")));
                return Map.of("id", "10001", "version", 2, "adjustmentId", "10008");
            }
            if (warningPurchase) {
                // 原样带回单个预警行的测算结果。
                boolean fabric = path.contains("/fabric-purchase/");
                return Map.of("orderDate", "2026-12-28", "deliveryDate", "2027-01-15", "partyId", "10002",
                        "warehouse", "01 · 原料仓", "lines", List.of(Map.of("itemId", fabric ? "10005" : "10009",
                                "quantity", "13", "unitName", fabric ? "米" : "个")));
            }
            if (cost) {
                // 只确认最新明细的指纹，撤销则引用已确认的修订号。
                return path.endsWith("/confirm")
                        ? Map.of("id", "10001", "version", 2, "revision", 0, "fingerprint", "a".repeat(64))
                        : Map.of("id", "10001", "version", 2, "revision", 1);
            }
            if (schedule) {
                // 示例中的生产行和制单行与 executions 返回相同，草稿主键来自正式拆分。
                if (path.endsWith("/capacities")) return Map.of("factoryId", "10005", "lineId", "10006",
                        "days", List.of(Map.of("bizDate", "2027-01-04", "capacity", "6")));
                if (path.endsWith("/shifts")) return Map.of("id", "10007", "version", 1, "bizDate", "2027-01-06");
                if (path.endsWith("/locks") || path.endsWith("/unlocks")) return Map.of("id", "10007", "version", 1);
                // 正式拆分必须带回试排明细，试排自身不接受客户端指定余量。
                var plan = new LinkedHashMap<String, Object>(Map.of("productionId", "10004", "mpsLineId", "10002",
                        "factoryId", "10005", "lineId", "10006", "bizDate", "2027-01-04", "quantity", "10", "capacity", "6"));
                if (path.endsWith("/splits")) plan.put("days", scheduleDays());
                return plan;
            }
            if (sales && path.endsWith("/adjust")) {
                return Map.of("id", "10001", "version", 2, "lineId", "10002", "quantity", "12");
            }
            if (mps && path.endsWith("/suit")) {
                return Map.of("productionId", "10003", "productionVersion", 2, "billGenType", 1,
                        "partIds", List.of("10007"), "autoApprove", false);
            }
            if ((notice != null || mps) && path.contains("/transitions/")) {
                // 配库可显式指定多个批次，其他动作仅按目标主键和版本执行。
                if (path.endsWith("/allocate")) return Map.of("id", "10001", "version", 1,
                        "allocations", List.of(Map.of("lineId", "10002", "lotId", "10007", "quantity", 10)));
                if (path.endsWith("/split")) return Map.of("id", "10001", "version", 1, "splitLineId", "10002", "splitQuantity", "1.2", "planDate", "2026-12-30");
                if (path.endsWith("/forceOut")) return Map.of("id", "10001", "version", 1, "forceReason", "加急");
                if (path.endsWith("/countResidue")) return Map.of("id", "10001", "version", 1,
                        "residues", List.of(Map.of("lotId", "10007", "quantity", "2")));
                return Map.of("id", "10001", "version", 1);
            }
            // 已生成日历只允许通过原主键批改，不可在修改时移动到另一日期。
            if (workday) return verb.equals("PUT")
                    ? Map.of("days", List.of(Map.of("id", "10001", "version", 1, "kind", "HOLIDAY", "remark", "元旦")))
                    : Map.of("yearMonth", "2027-01", "weekdays", List.of(1, 2, 3, 4, 5));
            if (progress) {
                // 操作只提交变化的列，复核不能捎带写备注。
                var row = new LinkedHashMap<String, Object>(Map.of("id", "10001", "version", 2, "revision", 0));
                if (path.endsWith("/remark")) row.put("remark2", "已联系供应商提前交货");
                if (path.endsWith("/reply")) row.putAll(Map.of("replyOverDays", 2, "replyPoints", "1.5", "replyReason", "回复逾期"));
                if (path.endsWith("/closeLine")) row.put("lineCloseReason", "已完成本次采购");
                return Map.of("rows", List.of(row));
            }
            if (sampleKind == SampleKind.quote && path.endsWith("/price-transfers")) {
                return Map.of("entries", List.of(Map.of("quoteId", "10001", "quoteVersion", 1,
                        "skuId", "10002", "skuVersion", 1, "replace", false)));
            }
            if (sampleKind == SampleKind.schedule && path.endsWith("/plans")) {
                return Map.of("sourceId", "10001", "startDate", "2026-12-28",
                        "tasks", List.of(Map.of("nodeId", "10002", "employeeId", "10003", "days", 1)));
            }
            if (sampleKind == SampleKind.loan && path.endsWith("/returns")) {
                // 行主键来自本借样单，未提交行保持不变。
                return Map.of("version", 1, "lines", List.of(Map.of("lineId", "10002", "quantity", "1",
                        "rowExtensions", Map.of("ext_10005", List.of("完好")))));
            }
            if (path.contains("/tech/") && !measureWorkbook()) return verb.equals("POST") ? Map.of("version", 1)
                    : Map.of("version", 1, "rows", List.of(Map.of("name", "套袋包装", "remark", "每袋一件")));
            if (customerPrice) {
                // 示例按客户新增，已发布的记录沿用原适用对象。
                if (verb.equals("POST")) return Map.of("skuId", "10002", "skuVersion", 1, "customerId", "10003", "price", 120, "effectiveFrom", "2026-12-01");
                if (path.endsWith("/customer-price")) return Map.of("id", "10001", "version", 1, "price", 122);
                return Map.of("id", "10001", "version", 1);
            }
            if (finance != null && path.endsWith("/matches")) {
                // 对账单与双方原单有三个版本，修改仅额外提交核销草稿的主键和版本。
                var input = new LinkedHashMap<String, Object>(Map.of("sourceId", "10001", "sourceVersion", 3,
                        "targetId", "10002", "targetVersion", 2, "amount", 25));
                if (verb.equals("PUT")) input.putAll(Map.of("id", "10003", "version", 1));
                return input;
            }
            if (finance != null && path.contains("/matches/transitions/")) {
                // 确认、撤回和作废定位的是核销记录。
                return Map.of("id", "10003", "version", 1);
            }
            if (warehouseRule && !path.endsWith("/imports")) {
                // 仅新增和编辑传业务资料，删除和启停必须带原版本。
                if (verb.equals("DELETE") || path.endsWith("/enable") || path.endsWith("/disable")) {
                    return Map.of("id", "10001", "version", 1);
                }
                // 使用与推荐仓库一致的业务类型，不发送服务端维护的启停状态。
                return warehouseRuleExample(verb.equals("PUT"));
            }
            if (documentFields() && path.endsWith("/values")) {
                // 当前业务版本与页面发布版本独立校验，值以已发布并授权的字段键提交。
                return Map.of("id", "10001", "version", 1, "revision", 5, "values", Map.of("ext_10003", List.of("样例")));
            }
            if (month) {
                // version 从本仓所选月份的列表获得，反结不可使用补结开关。
                return Map.of("warehouseId", "10005", "month", "2026-11", "version", 1);
            }
            if (sku) {
                // 建码依据款号版本，价格录入和后续操作均依据已有规格版本。
                if (path.endsWith("/barcode") && verb.equals("POST")) {
                    return Map.of("itemId", "10006", "itemVersion", 2, "itemColorId", "10007", "itemSizeId", "10008",
                            "subItemCode", "DEMO-SUB-01", "barcode", "DEMO-001");
                }
                // 专用动作只接收定位参数和目标状态。
                var input = new LinkedHashMap<String, Object>(Map.of("id", "10001", "version", 1, "itemId", "10006"));
                if (path.endsWith("/status")) input.put("disabledFlag", true);
                if (path.endsWith("/barcode")) input.put("barcode", "DEMO-002");
                if (path.endsWith("/price")) input.putAll(Map.of("tagPrice", 120, "outPrice", 90, "costPrice", 60));
                return input;
            }
            if ((sales || cooperation != null || stock != null || finance != null) && path.contains("/transitions/")) {
                // 专用动作不接收其他单据内容。
                return Map.of("id", "10001", "version", 1);
            }
            if(path.endsWith("/webhook-events")) {
                return Map.of("button","列表·独立发送","revision",5,"ids",List.of("10001","10002"));
            }
            if ((path.matches("/openapi/order/[^/]+") || path.equals("/openapi/order/production-order/mps")) && !verb.equals("DELETE") && deref(type).path("properties").has("lines")) {
                Map<String,Object> body = new LinkedHashMap<>();
                if (verb.equals("PUT")) {
                    body.put("id","10001");
                    body.put("version",1);
                }
                body.put("orderDate","2026-12-25");
                body.put("deliveryDate","2027-01-15");
                if (path.contains("requisition")) body.put("requestType","INDEPENDENT");
                else body.put("partyId","10002");
                Map<String,Object> line = new LinkedHashMap<>();
                if (verb.equals("PUT")) line.put("id","10003");
                line.put("itemId","10004");
                line.put("quantity",10);
                if (path.endsWith("/production-order") || path.endsWith("/production-order/mps")) {
                    if (path.endsWith("/mps")) body.put("externalNo", "DEMO-EXT-01");
                    line.put("color","藏青");
                    line.put("sizeName","M");
                    line.put("po","海外");
                }
                body.put("lines",List.of(line));
                return body;
            }
            if (path.endsWith("/imports")) {
                var row = importExample();
                if (!row.isEmpty()) return Map.of("rows",List.of(Map.of("rowNumber",2,"data",row)));
            }
            // 同一个命令模型可承载多种操作，只展示当前入口接受的字段。
            if (path.endsWith("/customer/order")) {
                return Map.of("currentTarget",Map.of("id","10001","version",1),
                        "adjacentTarget",Map.of("id","10002","version",1),"direction","UP",
                        "query",Map.of("pageNum",1,"pageSize",config.pageSettings().defaultSize()));
            }
            if (path.matches("/openapi/customer/(approval|finance-approval|status)")) {
                var targets = List.of(Map.of("id","10001","version",1));
                return path.endsWith("/status") ? Map.of("targets",targets,"status",1)
                        : Map.of("targets",targets,"approved",true);
            }
            if (verb.equals("DELETE") && path.matches("/openapi/partner/(factory/lines|supplier/(pay-types|attachments))")) {
                return Map.of("archiveId","10001","version",1,"extensionVersion",1,
                        "rows",List.of(Map.of("id","10002","version",1)));
            }
            if (path.endsWith("/partner/factory/types") || path.endsWith("/partner/factory/gen-customer")) {
                var targets = List.of(Map.of("id","10001","version",1,"extensionVersion",1));
                return path.endsWith("/types") ? Map.of("targets",targets,"typeId","10002") : Map.of("targets",targets);
            }
            if (path.endsWith("/material/conversion") && verb.equals("POST")) {
                return Map.of("name","米与厘米","purchaseUnitId","10001","processUnitId","10002",
                        "byWeight",false,"purchaseQty",1,"processQty",100);
            }
            if (path.endsWith("/product/item/options")) {
                return Map.of("field","seasonId","dataValue","S1","dataLabel","春季");
            }
            if (path.endsWith("/product/item/category")) {
                return Map.of("categoryId","10002","rows",List.of(Map.of("id","10001","version",1)));
            }
            if (path.endsWith("/product/item/sku/mapping")) {
                return Map.of("id","10001","version",1,"skuId","10005","mappings",List.of(
                        Map.of("id","10002","partId","10003","childSkuId","10004","version",1)));
            }
            if (path.equals("/openapi/product/item") && verb.equals("DELETE")) return Map.of("id", "10001", "version", 1);
            if (path.equals("/openapi/product/item/status")) return Map.of("id", "10001", "version", 1, "disabledFlag", true);
            if (path.endsWith("/product/item/pictures")) {
                return Map.of("rows",List.of(Map.of("id","10001","version",1,"fileId","10002","imageType",3)));
            }
            if (path.endsWith("/product/item/sku/status") || path.endsWith("/product/item/sku/approval")) {
                return Map.of("id","10001","version",1,"skuId","10002",
                        path.endsWith("/status") ? "disabledFlag" : "priceApprovedFlag",true);
            }
            if (path.endsWith("/product/item/sku") || path.endsWith("/product/item/sku/price")) {
                return Map.of("id","10001","version",1);
            }
            if (path.endsWith("/partner/supplier/order")) {
                return Map.of("id","10001","version",1,"extensionVersion",1,"adjacentId","10002",
                        "adjacentVersion",1,"adjacentExtensionVersion",1,"direction","up",
                        "query",Map.of("pageNum",1,"pageSize",config.pageSettings().defaultSize()));
            }
            if (path.matches("/openapi/partner/(factory|supplier)/category(/order|/parent)?")) {
                if (path.endsWith("/order")) return Map.of("id","10001","version",1,
                        "adjacentId","10002","adjacentVersion",1,"direction","up");
                if (path.endsWith("/parent")) return Map.of("id","10001","version",1,"parentId","10002");
                if (verb.equals("DELETE")) return Map.of("id","10001","version",1);
            }
            if (verb.equals("DELETE") && path.endsWith("/partner/factory/type")) {
                return Map.of("id","10001","originalName","示例","originalSortOrder",1,"originalRemark","示例");
            }
            if (path.matches("/openapi/partner/(factory|supplier)/accounts(/status)?")) {
                Map<String,Object> command = new LinkedHashMap<>();
                command.put("archiveId","10001");
                command.put("version",1);
                command.put("extensionVersion",1);
                if (path.endsWith("/status")) command.put("status",1);
                Map<String,Object> row = new LinkedHashMap<>();
                if (!verb.equals("POST")) {
                    row.put("id","10002");
                    row.put("version",1);
                }
                // 原有账户不允许以普通编辑直接覆盖结算资料。
                if (verb.equals("PUT") && !path.endsWith("/status")) row.put("remark", "待复核");
                if (verb.equals("POST")) {
                    row.put("payee","示例公司");
                    row.put("bankName","示例银行");
                    row.put("bankAccount","10000001");
                    row.put("accountType",2);
                    row.put("status",0);
                }
                command.put("rows",List.of(row));
                return command;
            }
            if (path.matches("/openapi/partner/(supplier|factory)/(approval|finance-approval|attachment-approval|extension|status)")) {
                String action = path.substring(path.lastIndexOf('/')+1);
                var target = Map.of("id","10001","version",1,"extensionVersion",1);
                return switch (action) {
                    case "extension" -> Map.of("targets",List.of(target),"extendStr1","示例");
                    case "status" -> Map.of("targets",List.of(target),"status",1);
                    default -> Map.of("targets",List.of(target),"approved",true);
                };
            }
            if (path.endsWith("/process/operation/move-category") || path.endsWith("/process/operation/generate-pre")) {
                return Map.of(path.endsWith("/move-category") ? "targetCategoryId" : "categoryId","10002",
                        "items",List.of(Map.of("id","10001","version",1),Map.of("id","10003","version",1)));
            }
            if (path.endsWith("/process/outsource") && verb.equals("POST")) {
                return Map.of("outsourceType",2,"name","示例","code","DEMO-01");
            }
            if (path.endsWith("/process/outsource/switch")) {
                return Map.of("id","10001","version",1,"field","isOutsourceCut","value",1);
            }
            return sample(type,"body",0,false);
        }

        /** 同一个分组参数按接口区分工作簿与在线维护的有效值。 */
        private boolean measureWorkbook() {
            return path.contains("/tech/") && (path.contains("/import") || path.endsWith("/exports"));
        }

        /** 整档导入复用行 DTO 时按入口选取实际列，避免携带其他单据的专用字段。 */
        private Map<String,String> importExample() {
            if (mps) return Map.of("productionNo", "DEMO-MO-WMS", "date", "2026-12-29", "dueDate", "2027-01-10",
                    "lines", "DEMO-KH-01|DEMO-PO|藏青|M|2|明细说明", "steps", "DEMO-OP-01|3.5|工序说明", "remark", "演示");
            // 导入只用来源选项的显示标签，避免在模板中填写业务键。
            if (notice != null) return Map.of("groupKey", "A1", "date", documentValue("date"), "sourceType", NoticeKind.Source.plan.title,
                    "sourceId", "DEMO-MO-01", "warehouseId", "DEMO-WH-01 · 示例物料仓",
                    "demand", "示例来源行完整标签", "quantity", documentValue("quantity"));
            if (sales) return Map.of("groupKey", "A1", "date", documentValue("date"), "dueDate", documentValue("dueDate"),
                    "customerId", "示例客户", "skuId", "DEMO-BARCODE-01", "quantity", "10", "price", "15.5");
            if (measureWorkbook()) return Map.of("itemId", "10001", "group", "grade", "version", "1",
                    "name", "胸围", "styleSize", "M", "measureUnit", "cm", "measureValue", "102");
            if (kind != null && kind.delivery()) return Map.of("bizDate", "2026-12-25", "purchaseNo", "DEMO-PUR-01",
                    "lineNo", "1", "batch", "LOT-01", "quantity", "10");
            if (finance != null) {
                // 财务模板用往来类型中文名称和关联选项标签，按该入口的必填项生成纠错行。
                var row = new LinkedHashMap<String,String>();
                row.put("groupKey", "A1");
                for (String key : finance.required) {
                    // 使用与接口一致的金额和汇率，关联字段按模板替换为有权读取的文字。
                    row.put(key, switch (key) {
                        case "partnerType" -> finance.payable ? FinanceKind.Partner.SUPPLIER.title : FinanceKind.Partner.CUSTOMER.title;
                        case "partnerId" -> finance.payable ? "示例供应商" : "示例客户";
                        case "currencyId" -> "CNY";
                        case "accountId" -> "示例公司账户";
                        case "sourceId" -> finance == FinanceKind.receivablestatement || finance == FinanceKind.payablestatement
                                ? "DEMO-001#1" : "DEMO-001";
                        case "subjectId" -> "示例凭证科目";
                        default -> documentValue(key);
                    });
                }
                return row;
            }
            if (stock != null) {
                // Excel 纠错行与模板一样使用关联标签或唯一首段编码，不接收业务主键和盘点版本。
                var row = new LinkedHashMap<String,String>();
                row.put("groupKey", "A1");
                for (String key : stock.required) {
                    row.put(key, switch (key) {
                        case "warehouseId" -> "DEMO-WH-01";
                        case "targetWarehouseId" -> "DEMO-WH-02";
                        case "lotId" -> "示例批次标签";
                        case "progressId" -> "DEMO-PROGRESS-01";
                        case "customerId" -> "DEMO-CU-01";
                        case "factoryId" -> "DEMO-FACTORY-01";
                        case "sourceLineId" -> "DEMO-SALE-01#1";
                        default -> documentValue(key);
                    });
                }
                // 其他入库和安全库存按商品二选一，本例使用面料。
                if (stock == StockKind.otherin || stock == StockKind.safety) row.put("materialId", "DEMO-ML-01");
                // 库位取自单头选择的仓库，模板填可见编码。
                if (stock == StockKind.selfin) row.putAll(Map.of("binId", "DEMO-BIN-01", "skuId", "示例规格标签"));
                return row;
            }
            if (cooperation != null) {
                // 同组单头重复填写，关联列填写选项标签。纠错请求中的业务值与 Excel 一致。
                var row = new LinkedHashMap<String,String>();
                row.put("groupKey", "A1");
                // 按当前入口必填列准备最小可用行，混合加工的首行需要成品款号。
                for (String key : cooperation.required) {
                    row.put(key, switch (key) {
                        case "sourceId" -> "DEMO-001";
                        case "sourceLineId" -> "示例来源行标签";
                        case "factoryId" -> "DEMO-PF-01";
                        case "supplierId" -> "DEMO-SUP-01";
                        case "styleId" -> "DEMO-KH-01";
                        case "materialId" -> "accessory".equals(cooperation.materialType()) ? "DEMO-FL-01" : "DEMO-ML-01";
                        case "stockId" -> "示例库存批次标签";
                        case "warehouseId" -> "DEMO-WH-01";
                        default -> documentValue(key);
                    });
                }
                if (cooperation == CooperationKind.process) row.put("styleId", "DEMO-KH-01");
                // 入库与核销分别展示库位编码和可选损耗，不混用两类业务字段。
                if (cooperation.columns.contains("binId")) row.put("binId", "DEMO-BIN-01");
                if (cooperation.columns.contains("skuId")) row.put("skuId", "示例规格标签");
                if (cooperation == CooperationKind.consume) row.put("lossQuantity", documentValue("lossQuantity"));
                return row;
            }
            if (path.equals("/openapi/order/production-order/bom/imports")) {
                return Map.of("orderNo", "DEMO-SC-01", "version", "1", "itemCode", "DEMO-KH-01",
                        "kind", "面料", "materialCode", "DEMO-ML-01", "quantity", "1.25");
            }
            if (path.startsWith("/openapi/order/")) {
                var row = new LinkedHashMap<String,String>();
                row.put("groupKey","A1");
                row.put("orderDate","2026-12-25");
                row.put("deliveryDate","2027-01-15");
                if (path.contains("requisition")) row.put("requestType","独立申购");
                else row.put("partyId",path.contains("production-order") ? "示例客户" : "示例供应商");
                row.put("itemId","DEMO-01");
                row.put("quantity","10");
                return row;
            }
            return switch (path) {
                case "/openapi/product/brand/imports", "/openapi/product/size-group/imports",
                     "/openapi/product/category/imports", "/openapi/product/color-category/imports" ->
                        Map.of("code","DEMO-01","name","示例");
                case "/openapi/product/size/imports", "/openapi/product/color/imports" ->
                        Map.of("code","DEMO-01","name","示例","parentCode","GROUP-01");
                case "/openapi/basic/transport/imports" -> Map.of("name","专车","arrivalDays","3");
                case "/openapi/basic/warehouse-rule/imports" -> Map.of("name","自制入库默认仓","business","selfin",
                        "warehouseCode","DEMO-WH-01","priority","100");
                case "/openapi/partner/supplier/imports" -> Map.of("code","DEMO-01","name","示例供应商","supplierType","1");
                default -> Map.of();
            };
        }

        private String alias(String name,String value,String fallback) {
            return !name.isEmpty() ? name : value.isEmpty() ? fallback : value;
        }

        /**
         * 执行流程：去除权限别名 -> 优先选可读编码或名称 -> 避免把数据库字段和权限键用作页面字段。
         * @param headers 当前查询 DTO 的表头白名单，复用专用表头服务时可为空
         * @return 页面的示例列名
         */
        private String headerExample(PageParam.Headers headers) {
            // 专用单据服务自行校验表头，单号沿用原示例。
            if (headers == null) return "number";
            var columns = Arrays.stream(headers.value()).map(key -> key.split(":", 2)[0]).toList();
            return List.of("orderNo", "number", "code", "itemCode", "name", "operatorUserName",
                            "providerCode", "bankName", "unitName").stream()
                    .filter(columns::contains).findFirst().orElseGet(columns::getFirst);
        }

        /**
         * 执行流程：识别局部修改模型 -> 排除只在单个字段被提交时才生效的校验组。
         * @param dto 当前入口接收的类型
         * @param model 当前请求模型
         */
        private void describePatch(Class<?> dto, ObjectNode model) {
            if (!model.has("required")) return;
            var mandatory = new LinkedHashSet<String>();
            model.get("required").forEach(field -> mandatory.add(field.asText()));
            for (Class<?> current = dto; current != null && current != Object.class; current = current.getSuperclass()) {
                for (var field : current.getDeclaredFields()) {
                    // 默认校验组中的主键、版本与整单必填项保持不变。
                    var blank = field.getAnnotation(jakarta.validation.constraints.NotBlank.class);
                    var present = field.getAnnotation(jakarta.validation.constraints.NotNull.class);
                    var nonEmpty = field.getAnnotation(jakarta.validation.constraints.NotEmpty.class);
                    if (blank != null && conditional(blank.groups()) || present != null && conditional(present.groups())
                            || nonEmpty != null && conditional(nonEmpty.groups())) mandatory.remove(field.getName());
                }
            }
            if (mandatory.isEmpty()) model.remove("required");
            else model.set("required", Json.mapper().valueToTree(mandatory));
        }

        /** 仅在字段被显式提交时才触发的更新校验，不要求调用方附送其余未改字段。 */
        private boolean conditional(Class<?>[] groups) {
            return groups.length == 1 && groups[0] == FieldAccess.Update.class;
        }

        /**
         * 执行流程：按操作展开扁平录入字段 -> 保留原 DTO 的行主键、版本和动态列。
         * @param model 单个入口独立的请求模型
         */
        private void describeFlatInput(ObjectNode model) {
            // 仅 JsonAnySetter 接收的业务键需要补足，动作 DTO 沿用原有声明。
            List<String> header;
            List<String> line = List.of();
            switch (path) {
                case "/openapi/finance/tradefee" -> {
                    header = new ArrayList<>(List.of("declarePrice", "feeId", "feeAmount", "voucher", "remark"));
                    if (verb.equals("POST")) header.addAll(List.of("kind", "sourceId", "sourceLineId"));
                }
                case "/openapi/project/bid", "/openapi/project/design" -> {
                    var project = ProjectKind.valueOf(path.split("/")[3]);
                    header = project.headers;
                    line = project.columns;
                }
                case "/openapi/stock/transport" -> {
                    header = List.of("kind", "date", "warehouseId", "destination", "reference", "crew", "fileId", "remark");
                    line = List.of("sourceType", "sourceId", "quantity", "capacity", "lineRemark");
                }
                case "/openapi/finance/payablestatement/reviews/group", "/openapi/finance/receivablestatement/reviews/group",
                        "/openapi/finance/prepayment/reviews/factoryBatch" -> {
                    var source = FinanceKind.valueOf(path.split("/")[3]);
                    header = source.headers;
                    line = new ArrayList<>(source.columns);
                    line.add("sourceVersion");
                }
                default -> { return; }
            }
            var fields = (ObjectNode) model.path("properties");
            for (String key : header) fields.putObject(key).put("type", "string");
            if (!line.isEmpty()) {
                var row = (ObjectNode) deref(fields.path("lines").path("items")).path("properties");
                for (String key : line) row.putObject(key).put("type", key.equals("sourceVersion") ? "integer" : "string");
            }
        }

        /**
         * 按实际业务入口说明组合校验和审批限制。
         * 执行流程：区分账户明文与动态定义 -> 按业务模块列出来源、状态及版本约束，未知模块不追加说明。
         * @return 当前操作的补充说明
         */
        private String supplierNotes() {
            // 同一账号分别申请原文路径与查看权限，普通查询继续脱敏。
            if (path.endsWith("/plaintext")) return "按单条记录核验账户或变更单归属、字段查看权并留痕。不要记录响应正文。";
            // 说明字段须按原单状态和发布版本保存，不能借用通用写入绕过审批。
            if (path.startsWith("/openapi/pageFields/")) return "仅查询已发布的有权字段定义，填值随原业务提交。";
            // 路径已在目录中登记，按业务前缀选择当前操作需要的约束。
            return switch (path.split("/")[3]) {
                case "directory" -> "按完整分类路径和规范编码判重。原物料节点与规范分类主键不可混用，修改传最新版本，预检不落库。";
                case "profile" -> "archiveType 为 1 表示供应商，2 表示加工厂。已有档案申请须带档案和扩展版本，审批使用申请版本。"
                        + "准入指定唯一主要分类。总监与财务分开授权。";
                case "relation" -> "供货范围按档案和规范分类唯一。变更时使用组合版本，办理申请使用申请版本，交接由接手人确认。";
                case "rules" -> "公司共享。新增完整十项和六档门槛，示例权重及覆盖率仅供试算。发布使用草稿最新版本，重算仅限生效版本。";
                case "score" -> "按组合与中心授权。提交使用当前评分版本和规则主键。审批用申请版本，复核新试算后用 currentVersion 确认 confirmVersion。";
                case "review" -> "只处理有权任务。首评不能保持原分。批量保持逐行核对主键和版本，分别检查 success。";
                case "evidence" -> "按组合查询，日期含首尾，最多 366 天。来源权限单独校验，未返回样本数不能推断为零。";
                case "selection" -> "候选按物料、采购或询价场景核对，采购取全部行的交集。报表另验 report 对应权限，导出为 XLSX。";
                case "bid" -> "按需求行和报价轮次复核，操作传询价单最新版本。代录报价须在截止前。转采购价草稿另需 POST /openapi/material/pricing。"
                        + (path.endsWith("/approve") ? "审批联动转价还须启用公司开关、另授 POST /openapi/srm/bid/transfer，"
                        + "并在 transfer 对象传本单、原版本及同一需求行的转价参数。" : "");
                case "migration" -> "只接收受控来源批次，使用 SRM-1，每批 1 至 500 行。预检后按批次版本办理，开放接口不允许确认评分免审导入。";
                default -> "";
            };
        }

        private void parameter(String name,JsonNode type,boolean pathValue,boolean required, PageParam.Headers headers) {
            // 选商数据导出按完整授权范围执行；分页接口的页号和条数由公司策略控制。
            if (path.startsWith("/openapi/srm/") && Set.of("pageNum", "pageSize").contains(name)) {
                if (!path.endsWith("/page")) return;
                required = true;
            }
            if ("transferableOnly".equals(name) && path.startsWith("/openapi/order/") && !path.contains("-requisition/")) return;
            if ("requestType".equals(name) && path.startsWith("/openapi/order/") && !path.contains("-requisition/")) return;
            if (finance != null && Set.of("pendingOnly", "dueOnly").contains(name)
                    && !Set.of("prepayment", "payout").contains(finance.name())) return;
            if (kind != null && name.equals("inboundMode") && kind != SupplyKind.Inbound) return;
            if ((task || plan || finished) && Set.of("pageNum", "pageSize").contains(name)) required = path.endsWith("/page");
            Object example;
            if (!pathValue && "pageSize".equals(name)) {
                // 分页策略可以调整，DTO 注解中的静态示例不能覆盖当前可用条数。
                var settings = config.pageSettings();
                var page = Json.mapper().createObjectNode();
                page.setAll((com.fasterxml.jackson.databind.node.ObjectNode) type);
                page.put("example",settings.defaultSize());
                page.set("enum",Json.mapper().valueToTree(settings.options()));
                type = page;
                example = settings.defaultSize();
            } else {
                example = sample(type,name,0,false);
            }
            if (path.startsWith("/openapi/product/item/") && path.contains("/row-fields/") && name.equals("skuId")) {
                type = Json.mapper().valueToTree(Map.of("type", "string", "description", "仅套装规格对照 mappings 必填，传当前套装规格主键"));
            }
            if (name.equals("section") && path.contains("/row-fields/")) {
                example = path.contains("/production-order/") ? "poRows"
                        : pricing ? "parts" : path.contains("/workpay/") ? "items"
                        : kind != null && kind.inspection() ? "tests"
                        : path.startsWith("/openapi/partner/supplier/") ? "attachments"
                        : finished || sampleKind != null || path.startsWith("/openapi/partner/") ? "lines"
                        : path.contains("/order/") || sales || notice != null || cooperation != null || stock != null || finance != null ? "lines"
                        : path.contains("/product/item-route/") ? "routes"
                        : path.contains("/product/item/") ? "colors" : path.startsWith("/openapi/customer/") ? "addresses" : "specs";
                // 动态列工作簿复用各模块已登记的可写分组。归还历史只能在归还时提交。
                String resource = mps ? "mpsOrder" : sales ? "salesOrder" : pricing ? "materialPricing" : kind != null ? kind.resource
                        : cooperation != null ? cooperation.resource : path.startsWith("/openapi/product/item/") ? "productItem"
                        : path.startsWith("/openapi/partner/factory/") ? "partnerFactory"
                        : path.startsWith("/openapi/partner/supplier/") ? "partnerSupplier" : "";
                var groups = sampleKind == null ? DetailColumn.sections(resource).keySet().stream().sorted().toList()
                        : java.util.stream.Stream.concat(java.util.stream.Stream.of("lines"), sampleKind.sections().keySet().stream().sorted()).toList();
                if (!groups.isEmpty()) type = Json.mapper().valueToTree(Map.of("type", "string", "enum", groups));
            }
            if (path.endsWith("/usage")) {
                // 使用记录要求具体目标，不提交任意资源名。
                if (Set.of("searchCount", "sortItemList").contains(name)) return;
                if (name.equals("target")) {
                    type = Json.mapper().valueToTree(Map.of("type", "string", "enum", usageTargets()));
                    example = "productionOrder";
                }
                if (Set.of("pageNum", "pageSize", "target").contains(name)) required = true;
            }
            if (name.equals("target") && path.endsWith("/transfer-preview")) {
                // 控制器根据准确的大小写分别校验目标权限。
                type = Json.mapper().valueToTree(Map.of("type", "string", "enum",
                        List.of("quote", "order", "cooperation", "Schedule", "Outsource", "Extra")));
                example = "quote";
            }
            if (name.equals("group") && path.contains("/tech/")) {
                var groups = measureWorkbook() ? List.of("grade", "customer", "fitting", "fill")
                        : List.of("consumption", "pack", "standard", "customs", "paper", "pattern", "wash", "fee", "grade", "customer", "fitting", "fill", "box");
                type = Json.mapper().valueToTree(Map.of("type", "string", "enum", groups));
                example = measureWorkbook() ? "grade" : "pack";
            }
            if (path.contains("/tech/")) {
                if (name.equals("sourceItemId")) example = "10002";
                if (name.equals("version")) example = 1;
            }
            if (customerPrice && name.equals("kind")) {
                type = Json.mapper().valueToTree(Map.of("type", "string", "enum", List.of("customer", "tier")));
                required = path.endsWith("/customer-price/page") || path.endsWith("/exports");
                example = "customer";
            }
            if (customerPrice && path.endsWith("/quote")) {
                // 报价和建价示例共用一对规格和客户。
                if (name.equals("skuId")) example = "10002";
                if (name.equals("skuVersion")) example = 1;
                if (name.equals("customerId")) example = "10003";
            }
            if (kind != null && (path.endsWith("/page") || path.endsWith("/inventory")
                    || path.endsWith("/statistics") || path.endsWith("/exports"))) {
                // 库存仅接受批次、仓库、关键字、动态条件和表头。统计、导出由服务端覆盖分页。
                boolean inventory = path.endsWith("/inventory");
                if (Set.of("searchCount", "sortItemList").contains(name)) return;
                if (Set.of("pageNum", "pageSize").contains(name)) {
                    required = inventory || path.endsWith("/page");
                }
                if (inventory && name.equals("status")) return;
                if (Set.of("startDate", "endDate").contains(name) && !kind.inspection() && kind != SupplyKind.Schedule) return;
                if (Set.of("orderId", "scheduleLocked").contains(name) && kind != SupplyKind.Schedule) return;
            }
            // 非分页的仓库树和库位导出只保留实际筛选参数，库位只查传入的所属仓。
            boolean warehouse = path.equals("/openapi/basic/warehouse/tree") || path.equals("/openapi/basic/warehouse/exports");
            boolean location = path.equals("/openapi/basic/location/page") || path.equals("/openapi/basic/location/exports");
            boolean pieces = sampleKind == SampleKind.loan && path.endsWith("/pieces");
            boolean returns = sampleKind == SampleKind.loan && path.endsWith("/returns") && verb.equals("GET");
            boolean materials = path.equals("/openapi/order/material-plan/page");
            if ((warehouse || location && path.endsWith("/exports")) && Set.of("pageNum", "pageSize").contains(name)) return;
            if (location && name.equals("warehouseId")) {
                required = true;
                example = "10005";
            }
            if ((pieces || returns || location || materials || customerPrice) && Set.of("pageNum", "pageSize").contains(name))
                required = !pieces && !returns && !path.endsWith("/exports");
            if (materials && name.equals("processingMode")) {
                type = Json.mapper().valueToTree(Map.of("type", "string", "enum", List.of("LINES", "BOM")));
                example = "LINES";
            }
            if ((sales || mps || sampleKind != null || notice != null || month || warehouse || location || materials || customerPrice || adjustmentHistory)
                    && Set.of("searchCount", "sortItemList").contains(name)) return;
            // GET 使用 Spring 索引属性绑定，不把复杂参数误示例为 JSON 字符串。
            if (name.equals("headerFilters") || name.equals("headerSort")) {
                boolean filters = name.equals("headerFilters");
                String field = adjustmentHistory ? (filters ? "operation" : "positionNo")
                        : outside ? (filters ? "factoryName" : "available") : path.endsWith("/inventory") ? "batch"
                        : warehouse ? "identity" : pieces ? "pieceCode" : materials ? "orderNo"
                        : returns ? "variant" : report != null || month || customerPrice ? "itemCode"
                        : location || path.endsWith("/usage") || path.endsWith("/suppliers/page") || path.endsWith("/process/operation/page") ? "code" : headerExample(headers);
                String prefix = filters ? "headerFilters[0]." : "headerSort.";
                // 调整历史示例只使用两种变更都可见的操作和行号，避免依赖敏感列。
                Object value = filters ? (adjustmentHistory ? (purchase ? "调价" : "申请调整") : outside ? "加工厂" : "DEMO") : !outside;
                if (adjustmentHistory) {
                    query.put(prefix + "field", field);
                    query.put(prefix + (filters ? "value" : "asc"), value);
                }
                parameters.add(Map.of("in", "query", "name", prefix + "field", "required", false, "example", field,
                        "schema", Map.of("type", "string", "maxLength", 64),
                        "description", filters ? "按序递增下标，最多 64 个可见列，字段不可重复" : "可见列，同值保留默认次序"));
                parameters.add(Map.of("in", "query", "name", prefix + (filters ? "value" : "asc"), "required", false,
                        "example", value, "schema", filters ? Map.of("type", "string", "maxLength", 120)
                                : Map.of("type", "boolean"), "description", filters ? "字面包含，关联字段使用可见标签" : "升序为 true，降序为 false"));
                return;
            }
            if (kind != null && Set.of("sourceType", "inspectionType").contains(name)) {
                // 通用质检和其他供应链单据没有分档检验筛选。
                if (!kind.inspection()) return;
                var modes = name.equals("sourceType") ? Arrays.stream(InspectionSource.values()).map(Enum::name).toList()
                        : Arrays.stream(InspectionType.values()).map(Enum::name).toList();
                type = Json.mapper().valueToTree(Map.of("type", "string", "enum", modes));
                example = modes.getFirst();
            }
            if (kind != null && name.equals("print")) {
                if (!kind.inspection() || !path.endsWith("/{id}")) return;
                example = false;
                op.put("description", op.get("description") + "。打印时传 print=true，另验本类检验单导出权。");
            }
            if (sampleKind != null) {
                if (name.equals("taskCode") && (sampleKind != SampleKind.schedule || !path.endsWith("/page"))) return;
                // 仅公开实际可筛选的人员与转单来源，避免拿普通历史详情当可用候选。
                if (Set.of("employeeId", "styleId", "sourceId").contains(name)
                        && !sampleKind.headers.contains(name) && !sampleKind.columns.contains(name)) return;
                if (name.equals("forPriceTransfer")) {
                    if (sampleKind != SampleKind.quote) return;
                    example = false;
                }
                if (name.equals("forTransfer")) {
                    if (!sampleTransfer()) return;
                    example = true;
                }
            }
            if (pathValue && sampleKind!=null && name.equals("field")) {
                example=sampleKind.headers.stream().filter(f->f.endsWith("Id")).findFirst().orElse("employeeId");
            }
            if (outside) {
                // 分页和领料行两个参数组须与台账查询、流水下钻一致。
                if (name.equals("pageNum") || name.equals("pageSize")) required = true;
                if (name.equals("lineId")) {
                    example = "10004";
                    required = true;
                }
                if (name.equals("kind")) {
                    // 可查询的在外来源来自领料业务白名单，不能传入外协入库或退货。
                    type = Json.mapper().valueToTree(Map.of("type", "string", "enum",
                            CooperationKind.refund.sources().stream().map(Enum::name).toList()));
                    example = CooperationKind.fabricpick.name();
                }
                if (name.equals("dateStart")) example = "2026-12-01";
                if (name.equals("dateEnd")) example = "2026-12-31";
            }
            if (warehouseRule) {
                // 规则、选项和推荐共用业务枚举。仅当前业务支持的字段可作为选项来源。
                if (name.equals("business")) {
                    // 将公开配置项与实际业务枚举同步，避免允许旧仓库名称或自由文本。
                    type = Json.mapper().valueToTree(Map.of("type", "string", "enum",
                            Arrays.stream(WarehouseUsage.values()).map(Enum::name).toList()));
                    example = StockKind.selfin.name();
                    if (path.endsWith("/options") || path.endsWith("/subject")) query.put(name, example);
                    if (path.endsWith("/recommendation")) required = true;
                }
                if (name.equals("field")) {
                    // 下拉候选只提供授权范围中的部门、分类和仓库。
                    type = Json.mapper().valueToTree(Map.of("type", "string", "enum",
                            List.of("warehouseId", "departmentId", "categoryId")));
                    example = "warehouseId";
                    required = true;
                }
                if (name.equals("goods")) {
                    // 无具体商品时可传用途范围。传采购行或物料后以实际来源为准。
                    type = Json.mapper().valueToTree(Map.of("type", "string", "enum",
                            List.of("fabric", "accessory", "finished")));
                    example = "finished";
                }
            }
            if (notice != null) {
                // 面辅料选项仅接受允许的关联键，示例按生产订单取来源。
                if (name.equals("field")) {
                    type = Json.mapper().valueToTree(Map.of("type", "string", "enum", List.of("sourceId", "mpsId", "warehouseId", "demand", "lotId")));
                    example = "sourceId";
                    required = true;
                }
                if (name.equals("sourceType") || name.equals("status")) type = Json.mapper().valueToTree(documentProperty(name));
                if (name.equals("sourceType")) {
                    example = NoticeKind.Source.plan.name();
                    if (path.endsWith("/options")) query.put(name, example);
                }
            }
            if (mps && (path.endsWith("/sources/{id}") && name.equals("id")
                    || path.endsWith("/suit/candidates") && name.equals("productionId"))) example = "10003";
            if (sales) {
                if (name.equals("pageNum") || name.equals("pageSize")) required = false;
                if (name.equals("status")) type = Json.mapper().valueToTree(documentProperty(name));
                if (pathValue && name.equals("field")) {
                    type = Json.mapper().valueToTree(Map.of("type", "string", "enum", List.of("customerId", "skuId", "costMaterialId")));
                    example = "customerId";
                }
            }
            if (finance != null) {
                // 关联选项按单据实际接受的关联字段生成，往来对象必须同传方向内的对象类型。
                if (pathValue && name.equals("field")) {
                    // 预收和收付款均须选择公司自有账户。
                    var selectors = new ArrayList<>(List.of("partnerId", "currencyId", "subjectId"));
                    if (finance.hasAccount()) selectors.add("accountId");
                    if (finance == FinanceKind.payableexpense) {
                        // 关联候选与私有凭据分开授权。
                        selectors.addAll(List.of("fabricPurchaseId", "accessoryPurchaseId", "processId", "processInId"));
                    }
                    if (evidence) selectors = new ArrayList<>(List.of("imageFileId1", "imageFileId2"));
                    type = Json.mapper().valueToTree(Map.of("type", "string", "enum", selectors));
                    example = selectors.getFirst();
                }
                if (evidence && name.equals("fileId")) example = "10008";
                if (evidence && name.equals("documentId")) {
                    // 展示修改草稿和已绑定预览的关联方式。
                    example = "10001";
                    query.put(name, example);
                }
                if (evidence && name.equals("download")) example = false;
                if (path.endsWith("/options") && finance != FinanceKind.payableexpense
                        && Set.of("partnerId", "processId").contains(name)) return;
                if (name.equals("partnerType")) {
                    // 其他关联选项不要求对象类别，示例只演示往来对象。
                    type = Json.mapper().valueToTree(documentProperty(name));
                    example = documentValue(name);
                    if (path.endsWith("/options")) query.put(name, example);
                }
                if (path.endsWith("/origins") && !name.equals("keyword")) {
                    // 仅展示当前入口可核销的同方向来源。
                    required = true;
                    type = Json.mapper().valueToTree(documentProperty(name));
                    example = documentValue(name);
                }
                if (name.equals("status")) type = Json.mapper().valueToTree(documentProperty(name));
            }
            if (month) {
                // 表格查询与导出均按仓库、月份定位，日期不能传完整日。
                if (name.equals("month")) example = "2026-11";
                if (name.equals("warehouseId")) example = "10005";
                if (Set.of("month", "warehouseId", "pageNum", "pageSize").contains(name)) required = true;
            }
            if (workday) {
                // 月份与试算起始日分别使用两种不同的格式。
                if (name.equals("yearMonth")) example = "2027-01";
                if (name.equals("startDate")) example = "2027-01-04";
                if (name.equals("days")) example = path.endsWith("/estimates") ? 2 : List.of("2027-01-04");
                if (name.equals("yearMonth") || path.endsWith("/estimates") && Set.of("startDate", "days").contains(name)) required = true;
            }
            if (ledger || track || cost) {
                // 详情参数对应示例生产订单，不能传分色分码行的主键。
                if (track && pathValue && name.equals("id")) example = "10003";
                // 三个报表的导出与分页使用不同的校验组，台账另需明确视图和入账区间。
                if (name.equals("pageNum") || name.equals("pageSize")) required = path.endsWith("/page");
                if (ledger && Set.of("view", "startDate", "endDate").contains(name)) {
                    required = true;
                    example = switch (name) {
                        case "view" -> "QUARTER";
                        case "startDate" -> "2026-10-01";
                        default -> "2026-12-31";
                    };
                }
            }
            if (kind != null && kind.inspection() && path.endsWith("/statistics")) {
                // 统计仅覆盖已审核单据，按送检日筛选，不能附加排产条件或状态。
                if (Set.of("status", "scheduleLocked", "orderId").contains(name)) return;
                if (Set.of("startDate", "endDate").contains(name)) {
                    example = name.equals("startDate") ? "2026-12-01" : "2026-12-31";
                    query.put(name, example);
                }
            }
            if (kind != null && kind != SupplyKind.Schedule && (path.endsWith("/page") || path.endsWith("/exports"))
                    && Set.of("startDate", "endDate", "scheduleLocked", "orderId").contains(name)) {
                // 送检日期也用于面辅料检验，其余排产筛选条件不能跨单据使用。
                if (!kind.inspection() || !Set.of("startDate", "endDate").contains(name)) return;
            }
            if (schedule && path.endsWith("/exports")) {
                // 排期导出不接受收货检验专用筛选项，分页参数按导出校验组处理。
                if (name.equals("sourceType") || name.equals("inspectionType")) return;
                if (name.equals("pageNum") || name.equals("pageSize")) required = false;
            }
            if (schedule && path.endsWith("/capacities")) {
                // 查询、维护与拆分使用同一条示例产线。
                if (Set.of("factoryId", "lineId", "startDate", "endDate").contains(name)) required = true;
                example = switch (name) {
                    case "factoryId" -> "10005";
                    case "lineId" -> "10006";
                    case "startDate" -> "2027-01-04";
                    case "endDate" -> "2027-01-05";
                    default -> example;
                };
            }
            if ((progress || mps || notice != null) && Set.of("pageNum", "pageSize").contains(name)) {
                // 领料通知按基本类型绑定。制单缺省为第一页 20 条，采购导出用非分页校验组。
                required = notice != null || progress && path.endsWith("/page");
            }
            if (stock != null || report != null) {
                // 批次与仓位只接受有权仓库。示例同时提供盘点选择所需的事件版本。
                if (pathValue && name.equals("field") && stock != null) {
                    // 限定到本单支持的上游选择器，仓库列表筛选与实际开单分别提供选项。
                    var selectors = new ArrayList<>(List.of("warehouseFilter"));
                    stock.headers.stream().filter(k -> k.endsWith("Id")).forEach(selectors::add);
                    stock.columns.stream().filter(k -> k.endsWith("Id") || Set.of("color", "size").contains(k)).forEach(selectors::add);
                    type = Json.mapper().valueToTree(Map.of("type", "string", "enum", selectors));
                    example = stock == StockKind.salereturn ? "sourceLineId" : stock.lot() ? "lotId"
                            : stock == StockKind.selfin ? "progressId" : "warehouseId";
                }
                if (name.equals("warehouseId") && path.contains("/options/") && stock != null && stock.lot()) {
                    query.put(name, "10005");
                    example = "10005";
                }
                if (name.equals("parent") && stock != StockKind.otherin && stock != StockKind.selfin) {
                    // 退厂批次按工厂、退货行按客户选取。销售仅承接配货时传客户。
                    if (stock != StockKind.factoryreject && stock != StockKind.salereturn && stock != StockKind.sale && stock != StockKind.allocate) return;
                    example = "10003";
                    if (stock == StockKind.factoryreject || stock == StockKind.salereturn) query.put(name, example);
                }
                if (path.contains("/options/") && name.equals("skuId") && stock != StockKind.sale && stock != StockKind.allocate) return;
                if (name.equals("documentId") && stock != StockKind.sale && stock != StockKind.salereturn) return;
                if (name.equals("sourceDocumentIds")) {
                    // 批选原单仅用于可承接销售和配货的来源行。
                    if (stock == null || stock.source() == null) return;
                    example = List.of("10004", "10008");
                }
                if (name.equals("barcode")) {
                    // 只有按成品批次选货才可扫描条码，不能给原销售行附加此条件。
                    if (stock == null || !stock.columns.contains("lotId") || !stock.derived.contains("styleId")) return;
                    example = "DEMO-001";
                }
                if (name.equals("print")) {
                    if (stock != StockKind.roll) return;
                    example = false;
                }
                // 分页参数由基本类型绑定，缺省零值不可用。
                if (name.equals("pageNum") || name.equals("pageSize")) required = true;
                if (name.equals("dateStart")) example = "2026-12-01";
                if (name.equals("dateEnd")) example = "2026-12-31";
                if (path.endsWith("/events") && name.equals("lotId")) {
                    example = "10007";
                    required = true;
                }
                if (report != null && !path.endsWith("/events")) {
                    // 只展示当前报表支持的筛选条件，避免将不可用的选项复制到请求。
                    if (Set.of("dateStart", "dateEnd").contains(name) && report != StockReportKind.report) return;
                    if (name.equals("warningStatus") && report != StockReportKind.warning) return;
                    if (name.equals("groupKey") && report == StockReportKind.finished) return;
                    if (report == StockReportKind.warning && Set.of("color", "size", "spec", "po", "hideZero").contains(name)) return;
                    if (name.equals("warningStatus")) example = "低于下限";
                    if (name.equals("category")) example = "成品";
                    if (name.equals("groupKey")) example = "10006";
                }
            }
            if (cooperation != null) {
                // 只有外协加工单按制单号筛选，其他外协单据由加工产出行间接追溯。
                if (name.equals("mpsNo") && cooperation != CooperationKind.process) return;
                // 主档选项不需要 parent 参数，适合作为可直接替换的调用示例。
                if (pathValue && name.equals("field")) {
                    example = cooperation.headers.stream().filter(f -> f.endsWith("Id")).findFirst().orElseThrow();
                }
                // 通用查询 DTO 中其余单据的筛选项不会通过本单字段复核。
                if ((path.endsWith("/page") || path.endsWith("/exports")) && name.endsWith("Id")
                        && !cooperation.headers.contains(name)) return;
                // 领料批次、入库库位和外协生产行有不同来源条件。
                if (path.contains("/options/")) {
                    if ("warehouseId".equals(name) && !cooperation.pick() && !cooperation.columns.contains("binId")) return;
                    if ("materialId".equals(name) && !cooperation.pick()) return;
                    if ((name.equals("processId") || name.equals("mpsId")) && cooperation != CooperationKind.process) return;
                    if (name.equals("editingId") && cooperation != CooperationKind.processin) return;
                }
                // Query 使用带下限约束的原生 int，不传时会绑定为零。
                if (name.equals("pageNum") || name.equals("pageSize")) required = true;
            }
            if (kind != null && kind.inspection() && path.endsWith("/inspections") && name.equals("materialId")) {
                // 物料与采购明细至少传一项，示例从物料档案出发。
                query.put(name, example);
            }
            if (kind == SupplyKind.AccessoryQuality && path.endsWith("/aql")) {
                // 示例按同一档位计算，不使用 schema 的默认数字。
                required = !name.equals("bizDate");
                example = switch (name) {
                    case "quantity" -> 100;
                    case "samplingLevel" -> "II";
                    case "qualityLevel" -> "2.5";
                    case "bizDate" -> "2026-12-28";
                    default -> example;
                };
                if (name.equals("bizDate")) query.put(name, example);
            }
            if (plan || pricing || finished) {
                if (pricing && path.endsWith("/history")) {
                    // 历史成交价按供应商追溯，不接受阶梯量或试算日期。
                    if (Set.of("date", "quantity", "singleQty").contains(name)) return;
                    if (name.equals("supplierId")) required = true;
                }
                if (pricing && path.endsWith("/matches") && Set.of("quantity", "date").contains(name)) required = true;
                if (plan && path.endsWith("/baselines")) required = true;
                if (plan && path.endsWith("/matches") && Set.of("kind", "inspectionDate").contains(name)) required = true;
                // 预览按初检配码，匹配采购价时同时给出供应商及其计价单位。
                example = switch (name) {
                    case "kind" -> "ACCESSORY";
                    case "samplingLevel" -> "II";
                    case "qualityLevel" -> "2.5";
                    case "date", "inspectionDate" -> "2026-12-28";
                    case "mpsLineId", "supplierId", "sampleLineId" -> "10002";
                    case "sampleId" -> "10008";
                    case "singleQty" -> "1.25";
                    case "mpsId" -> "10003";
                    case "materialId" -> "10005";
                    case "quantity" -> "13";
                    case "unitName" -> "米";
                    default -> example;
                };
                if (finished && path.endsWith("/preview") && Set.of("mpsId", "mpsLineId").contains(name)
                        || pricing && path.endsWith("/matches") && name.equals("supplierId")) query.put(name, example);
            }
            if ((warningPreview || warningPurchase) && pathValue) example = path.contains("accessory-purchase") ? "10010" : "10006";
            if (name.equals("rollMode") && path.endsWith("/conversion-result")) {
                type = Json.mapper().valueToTree(Map.of("type", "string", "enum", List.of("NET_METRE", "NET_YARD")));
                example = "NET_METRE";
            }
            if (name.equals("ids") && path.endsWith("/print-preview")) {
                var ids = Map.of("type", "array", "minItems", 1, "maxItems", 20, "uniqueItems", true,
                        "items", Map.of("type", "string", "pattern", "^[1-9][0-9]{0,18}$"));
                parameters.add(Map.of("in", "query", "name", name, "required", true, "schema", ids,
                        "style", "form", "explode", false, "example", List.of("10001", "10002")));
                query.put(name, "10001,10002");
                return;
            }
            if (warningPurchase && name.equals("additionalIds")) {
                // 可选的合并采购行键以 CSV 传入，不与单行示例的正文一起提交。
                var ids = Map.of("type", "array", "minItems", 1, "maxItems", 49, "uniqueItems", true,
                        "items", Map.of("type", "string", "pattern", "^[1-9][0-9]{0,18}$"));
                parameters.add(Map.of("in", "query", "name", name, "required", false, "schema", ids,
                        "style", "form", "explode", false, "example", List.of("10013", "10014"),
                        "description", "用逗号分隔其余预警行主键，不能重复或包含路径中的主键"));
                return;
            }
            // 只有生产领料的制单选择器按用料行限制可见制单。
            if (kind != null && name.equals("bomId") && path.contains("/options/") && kind != SupplyKind.Issue) return;
            if (pathValue && kind != null && name.equals("field")) {
                example = kind.inputs.stream().filter(f -> f.endsWith("Id") || f.equals("demand")).findFirst().orElse("name");
                // 分档检验仅开放收货批次及授权人员选项。
                if (kind.inspection()) type = Json.mapper().valueToTree(Map.of("type", "string", "enum", List.of("sourceId", "inspectorId")));
            }
            if (!pathValue && !name.equals("pageSize") && examples.get("query") instanceof Map<?, ?> values
                    && values.containsKey(name)) example = values.get(name);
            // 账户示例路径分别绑定档案和子行，保证与示例响应中的两个主键一致。
            if (pathValue && name.equals("accountId") && path.endsWith("/plaintext")) example = "22";
            if (path.startsWith("/openapi/product/image-search/")) {
                if (name.equals("source")) {
                    type = Json.mapper().valueToTree(Map.of("type", "string",
                            "enum", List.of("style", "color", "pattern", "paper", "fabric", "accessory")));
                    example = "style";
                } else if (pathValue && name.equals("id")) example = "21";
                else if (pathValue && name.equals("fileId")) example = "33";
            }
            parameters.add(Map.of("in",pathValue ? "path" : "query","name",name,
                    "schema",type,"required",required,"example",example));
            if (pathValue) url = url.replace("{"+name+"}",example.toString());
            else if (required || name.equals("pageNum") || name.equals("pageSize")) query.put(name,example);
        }

        /**
         * 执行流程：识别档案来源 -> 限定款号或对应物料类型可选的反查目标。
         * @return 该档案支持的目标键
         */
        private List<String> usageTargets() {
            if (path.startsWith("/openapi/product/")) {
                return List.of("productionOrder", "supplyBom", "cooperationProcess", "stockFinished", "salesOrder", "stockAllocate",
                        "stockSale", "stockSalereturn", "productBarcode", "productPrice");
            }
            // 面辅料采购、申购和检验入口各自授权。
            boolean fabric = path.startsWith("/openapi/material/item/");
            return List.of("productItem", "productionOrder", "materialPlan", fabric ? "fabricRequisition" : "accessoryRequisition",
                    fabric ? "fabricPurchase" : "accessoryPurchase", fabric ? "supplyFabricQuality" : "supplyAccessoryQuality");
        }

        private void payload(String contentType,Object type,Object example,boolean required) {
            if (contentType.equals("application/json")) example = examples.getOrDefault("body", example);
            op.put("requestBody",Map.of("required",required,"content",Map.of(contentType,Map.of("schema",type,"example",example))));
            request.put("contentType",contentType);
            request.put("body",example);
        }

        /**
         * 执行流程：识别检验来源与反查 -> 区分单张和批量 -> 说明独立权限及额度限制。
         * @return 当前分档检验操作的字段口径
         */
        private String inspectionNotes() {
            if (path.endsWith("/aql")) return "按整件批量 quantity、抽样水平 samplingLevel 和接收质量限 qualityLevel 查询样本量与接收、拒收界限。可传送检日 bizDate 匹配已发布档位。";
            if (path.endsWith("/statistics")) return "按送检日降序统计已审核检验单，最多覆盖 2000 单。缸数在单内去重，理化项目及不合格数按字段权限返回。";
            if (path.endsWith("/inspections")) return "materialId 和 purchaseId 至少传一个。purchaseId 为采购明细主键。";
            if (path.endsWith("/inspection-sources")) return "sourceType 默认 RECEIPT。按物料或采购明细筛选，value 用于 sourceId。"
                    + "PURCHASE 对应采购行，MATERIAL 对应物料，DELIVERY 对应送货，INBOUND 对应入库复检。仅收货批次涉及可检余额。";
            // 命令仅在创建与编辑时允许携带可写字段。
            return (path.endsWith("/batches") ? "rows 传 1 至 50 张新检验单，每张单独填 values，按提交顺序返回主键。" : "")
                    + "sourceType 和 sourceId 对应检验来源，只有收货检验生成入退额度。inspectorId 取可选检验员。"
                    + "FULL 为全检，SAMPLE 为抽检，EXEMPT 仅收货可用且要求分类允许并另验免检权限。抽检时 rejected ≤ sampleQuantity ≤ quantity。"
                    + "免检不填抽检数且 rejected 为 0。不合格时填写 defect，缺陷图片 defectImages 传逗号分隔的文件主键。accepted 和 result 只读。"
                    + "flaws 为缺陷行 JSON 字符串，flawImages 仅用 defectImages 内的文件主键。各明细组的 rowExtensions 以字段编码为键，传字符串数组，省略保留，空数组清空。"
                    + "qualityCustomerId 选择客户方案，按送检日匹配版本。tests 为理化项目 JSON 字符串，项目名唯一，免检不可填。数值项目至少给出一侧限值及实测值。"
                    + "级别项目改传 levelValues、levelAccepted 和 levelActual，完整级别和合格级别分别用英文逗号分隔，testResult 只读。新增行不带 id，原行保留 id，动态列增量放入 rowExtensions。"
                    + (kind == SupplyKind.FabricQuality ? "rolls 为卷匹行 JSON 字符串，色组 shade 与色差 deltaE 需要缸号 dyeLot。"
                    + "双单位成组传 supplierUnit、rollRate、rateMode、inputUnit 和 supplierMeasured，inputUnit 取 MATERIAL 或 SUPPLIER。供应商量按照 rateMode 为 0 乘、为 1 除，折成物料实检量后四舍五入保留四位小数。"
                    + "卷匹可填 inspectionLevel、colorLight、edgeDifference、endDifference、skew 和 handFeel。"
                    : "辅料抽检可同时指定 samplingLevel 和 qualityLevel，aqlSample、aqlAc、aqlRe 和 aqlResult 只读。");
        }

        /** 批量抵扣和批量检验状态操作只传主键与版本，独立于批量新增。 */
        private boolean batchTransition() {
            return kind != null && (path.endsWith("/inspection-approvals") || path.contains("/reservation-transitions/"));
        }

        /** 动态业务单据按枚举白名单细化 values，状态动作只携带定位和并发控制参数。 */
        private Map<String,Object> supplySchema() {
            if (batchTransition()) {
                // 共享控制器的新增 DTO 范围更宽，状态操作只接受两个定位字段。
                var row = Map.of("type", "object", "additionalProperties", false, "required", List.of("id", "version"),
                        "properties", Map.of("id", Map.of("type", "string", "pattern", "^[1-9][0-9]{0,18}$"),
                                "version", Map.of("type", "integer", "minimum", 0)));
                return Map.of("type", "object", "required", List.of("rows"), "properties",
                        Map.of("rows", Map.of("type", "array", "minItems", 1, "maxItems", 50, "items", row)));
            }
            Map<String,Object> fields = new LinkedHashMap<>();
            boolean transition = path.contains("/transitions/");
            if (!verb.equals("POST") || transition) {
                fields.put("id",Map.of("type","string","description","业务主键"));
                fields.put("version",Map.of("type","integer","description","详情返回的当前版本"));
            }
            if (!transition) {
                Map<String,Object> props = new LinkedHashMap<>();
                // 分档检验为固定选项，抽检实检数与缺陷说明由条件控制。
                for (String input : kind.inputs) props.put(input, switch (input) {
                    case "sourceType" -> Map.of("type", "string", "enum", Arrays.stream(InspectionSource.values()).map(Enum::name).toList());
                    case "rolls" -> Map.of("type", "string", "example", Json.mapper().valueToTree(List.of(
                            Map.of("rollNo", "R01", "rollQuantity", "10", "rollRejected", "0",
                                    "dyeLot", "D01", "shade", "A", "deltaE", "0.4"))).toString());
                    case "tests" -> Map.of("type", "string", "example", Json.mapper().valueToTree(List.of(
                            Map.of("testName", "缩水率", "testUnit", "%", "testMin", "-3", "testMax", "3", "testValue", "1.2"))).toString());
                    case "flaws" -> Map.of("type", "string", "example", Json.mapper().valueToTree(List.of(
                            Map.of("flawName", "色差", "flawPosition", "边缘", "flawQuantity", "1", "flawPoints", "1"))).toString());
                    case "defectImages" -> Map.of("type", "string", "description", "缺陷图片文件主键，多个用逗号分隔");
                    case "inspectionType" -> Map.of("type", "string", "enum", Arrays.stream(InspectionType.values()).map(Enum::name).toList());
                    case "sampleQuantity" -> Map.of("type", "string", "description", "抽检必填，不得超过本批覆盖量");
                    case "inspectionItems" -> Map.of("type", "string", "maxLength", 2000);
                    default -> Map.of("type", "string");
                });
                // 编辑补丁可以只带部分已授权列，合并后由服务检查必填。
                fields.put("values", kind.verifyExtensions() && verb.equals("PUT")
                        ? Map.of("type", "object", "properties", props)
                        : Map.of("type","object","properties",props,"required",kind.required));
            }
            if (kind.verifyExtensions() && !transition) {
                if (kind.inspection()) fields.put("expectedPlanId", Map.of("type", "string",
                        "description", "已预览时回传当时的方案主键，无方案传 0。"));
                // 动态字段与 values 同级，修改可只提交扩展字段。
                fields.put("extensions", Map.of("type", "object", "additionalProperties",
                        Map.of("type", "array", "items", Map.of("type", "string"))));
                // 批量接口嵌套相同的新增契约，不允许出现业务主键或版本。
                Map<String, Object> command = Map.of("type", "object", "properties", fields,
                        "required", verb.equals("POST") ? List.of("values") : List.of("id", "version"));
                if (path.endsWith("/batches") || path.endsWith("/deliveries")) {
                    var batch = new LinkedHashMap<String, Object>();
                    batch.put("rows", Map.of("type", "array", "minItems", 1, "maxItems", kind.delivery() ? 100 : 50, "items", command));
                    if (kind.delivery()) batch.put("allocation", Map.of("type", "string",
                            "description", "可选总量，按各行 quantity 比例重新分配，另验分配权。"));
                    return Map.of("type", "object", "required", List.of("rows"), "properties", batch);
                }
                return command;
            }
            return Map.of("type","object","properties",fields,"required",List.copyOf(fields.keySet()));
        }

        /**
         * 执行流程：选择单据白名单 -> 区分新建、整单编辑与只读投影 -> 写入行和单头的独立字段定义。
         * @param output 列表或详情返回模型，禁止将只读列复制到请求
         * @return 入口专用单据契约
         */
        private Object documentContract(boolean output) {
            // 同一处理类按入口裁剪，不合并不同模块的字段。
            var headers = documentHeaders();
            // 子行列独立于单头，避免混入上游专属字段。
            var columns = mps ? List.of("productionLineId", "quantity", "lineRemark") : notice != null ? notice.columns
                    : sales ? SalesService.LINE.stream().sorted().toList() : finance != null ? finance.columns : stock != null ? stock.columns : cooperation == null ? sampleKind.columns : cooperation.columns;
            // 单据枚举登记的创建必填列，编辑仅强制 ID 与并发版本。
            var mandatory = documentRequired();
            var props=new LinkedHashMap<String,Object>();
            var line=new LinkedHashMap<String,Object>();
            var str=Map.of("type","string");
            boolean add=verb.equals("POST");
            if(!add) {
                props.put("id",str);
                props.put("version",Map.of("type","integer"));
                line.put("id",str);
            }
            var extra=Map.of("type","object","additionalProperties",Map.of("type","array","items",str));
            if (add && sampleKind == SampleKind.quote && path.endsWith("/quote")) {
                props.put("productionOrderId", str);
                props.put("productionOrderVersion", Map.of("type", "integer", "minimum", 0));
            }
            // 关联键和精确数值使用字符串，状态及只读计算列只出现在响应。
            headers.forEach(k->props.put(k,sampleKind != null ? str : documentProperty(k)));
            columns.forEach(k->line.put(k,sampleKind != null ? str : documentProperty(k)));
            if (sampleKind != null && !path.endsWith("/page")) {
                // 每种附加明细只接受该类单据自身的字段，报价金额由服务器重算。
                sampleKind.sections().forEach((section, keys) -> {
                    var fields = new LinkedHashMap<String, Object>();
                    if (!add) fields.put("id", str);
                    keys.forEach(key -> fields.put(key, str));
                    fields.put("rowExtensions", extra);
                    if (output && section.equals("schemes")) {
                        fields.put("schemePrice", str);
                        fields.put("schemeTotal", str);
                    }
                    var items = new LinkedHashMap<String, Object>();
                    items.put("type", "object");
                    items.put("properties", fields);
                    if (!output && !sampleKind.requiredIn(section).isEmpty()) items.put("required", sampleKind.requiredIn(section));
                    props.put(section, Map.of("type", "array", "items", items));
                });
            }
            if (sales && !path.endsWith("/page")) {
                var costs = new LinkedHashMap<String, Object>();
                if (!add) costs.put("id", str);
                for (String key : List.of("costMaterialId", "costItem", "costQuantity", "costPrice", "costRemark")) costs.put(key, str);
                costs.put("rowExtensions", extra);
                if (output) {
                    costs.putAll(Map.of("costMaterialName", str, "costAmount", str));
                    props.putAll(Map.of("costTotal", str, "estimatedProfit", str));
                    props.put("subItems", stringRows("id", "salesLineId", "parent", "child", "quantity"));
                }
                props.put("costs", Map.of("type", "array", "items", Map.of("type", "object", "properties", costs)));
            }
            if (cooperation == CooperationKind.material && path.endsWith("/progress")) {
                // 只有加工进度读模型可见实际执行数，普通草稿不允许提交。
                for (String key : List.of("issuedQty", "reservedQty", "returnedQty", "receivedQty", "purchasedQty", "availablePurchaseQty")) line.put(key, str);
                line.put("accessoryFlag", Map.of("type", "boolean"));
            }
            if (mps && !path.endsWith("/page")) {
                // 工序与配码是两套独立明细。新工序通过 operationId 定位，已保存工序保留行键。
                var step = new LinkedHashMap<String, Object>();
                if (!add) step.put("id", str);
                step.putAll(Map.of("operationId", str, "price", str, "stepRemark", str));
                step.put("rowExtensions", extra);
                if (output) {
                    step.putAll(Map.of("operationName", str, "operationCode", str, "workHours", str));
                    // 技术资料属于来源快照，绝不将其中任何字段放入请求。
                    props.put("materials", stringRows("bomId", "materialCode", "materialName", "specName", "unitName", "usageName",
                            "colorNumber", "styleColor", "styleSize", "po", "singleQty", "lossRate", "requiredQty"));
                    props.put("measurements", stringRows("position", "method", "sizeCode", "value", "tolerance"));
                    props.put("crafts", stringRows("position", "instruction"));
                    props.put("routes", stringRows("patternCode", "patternName", "craftRemark", "routePrice"));
                    props.put("packs", stringRows("packName", "pieces", "boxLength", "boxWidth", "boxHeight", "boxWeight"));
                    props.putAll(Map.of("productionRemark", str, "packingRemark", str));
                }
                props.put("steps", Map.of("type", "array", "maxItems", 500, "items", add
                        ? Map.of("type", "object", "properties", step, "required", List.of("operationId"))
                        : Map.of("type", "object", "properties", step)));
            }
            if (finance != null && finance.linked()) {
                // 来源版本随候选行传入，用户不能将其作为金额列编辑。
                line.put("sourceVersion", Map.of("type", "integer", "minimum", 0, "description", "来源候选版本"));
                if (output) {
                    for (var key : List.of("sourceLabel", "sourceAmount", "sourceRemaining")) {
                        line.put(key, Map.of("type", "string", "readOnly", true));
                    }
                    if (finance.statement()) props.put("settled", Map.of("type", "string", "readOnly", true));
                }
            }
            if (!output && stock == StockKind.frame) {
                props.put("generateCodes", Map.of("type", "boolean", "description", "为缺少唯一码的行生成编码，另验发码权。"));
            }
            if (!output && stock != null && stock.stocktake()) {
                // 只有盘点接受事件版本作为并发条件，绝不提供账面数或盘盈亏写入口。
                line.put("eventMark", Map.of("type","string","pattern","^[0-9]{1,19}$",
                        "description","新行或换批次时原样传入对应 lotId 候选项的 eventMark"));
            }
            if (output) {
                if (sampleKind == SampleKind.review && path.endsWith("/{id}")) {
                    for (String field : List.of("reviewImage", "reviewImage2", "reviewImage3", "reviewImage4")) {
                        line.put(field, evidenceMetadata());
                    }
                }
                if (stock == StockKind.sale) {
                    for (String field : List.of("priceApproved", "financeApproved", "received")) {
                        props.put(field, Map.of("type", "boolean", "readOnly", true));
                    }
                }
                if (sampleKind == SampleKind.loan) {
                    // 归还数量由登记历史计算，不能作为借样单的录入参数。
                    props.put("returnDate", str);
                    line.put("returnedQuantity", Map.of("type", "string", "readOnly", true));
                    line.put("remainingQuantity", Map.of("type", "string", "readOnly", true));
                }
                if (sampleKind == SampleKind.quote || sampleKind == SampleKind.wage) {
                    props.put("amount", Map.of("type", "string", "readOnly", true));
                    line.put("lineAmount", Map.of("type", "string", "readOnly", true));
                }
                if (sales) {
                    // 款色码与占用按授权返回，无权字段不出现在响应。
                    props.put("financeApproved", Map.of("type", "string", "readOnly", true));
                    for (String key : List.of("styleApproved", "styleFinanceApproved", "lineClosed")) {
                        line.put(key, Map.of("type", "string", "readOnly", true));
                    }
                    for (var key : List.of("skuLabel", "styleCode", "styleName", "brandName", "subItemCode", "barcode",
                            "color", "size", "amount", "used", "available")) line.put(key, documentProperty(key));
                }
                if (stock != null) {
                    // 实时库存仅属于候选项，单据只展示保存的商品维度和计算结果。
                    if (stock == StockKind.transfer) props.put("manualEditLocked", Map.of("type", "boolean", "readOnly", true,
                            "description", "智能调拨单据禁止手工修改或反审核"));
                    if (stock == StockKind.selfin && path.endsWith("/{id}")) line.put("skuPinned", Map.of("type", "boolean", "readOnly", true));
                    stock.derived.stream().filter(k -> !Set.of("balance", "available").contains(k))
                            .forEach(k -> line.put(k, documentProperty(k)));
                }
                // 在外业务只回显已授权的原批次，不能由客户端改写。
                if (cooperation != null && cooperation.outside()) line.put("stockId", documentProperty("stockId"));
                // 返回时标签需要关联数据可见，不能将标签设为必填字段。
                if (mps) {
                    props.put("productionNo", str);
                    props.put("splitItemId", Map.of("type", "string", "readOnly", true, "description", "拆单子款主键"));
                    for (String key : List.of("itemId", "itemCode", "itemName", "po", "color", "sizeName", "orderQuantity", "used", "available")) line.put(key, str);
                } else if (notice != null) {
                    // 选项名称和配库结果只按实际权限回显。
                    if (path.endsWith("/{id}")) props.put("allotNumbers", Map.of("type", "array", "items", str,
                            "readOnly", true, "description", "授权范围内的有效调拨单号"));
                    for (String key : List.of("sourceIdLabel", "mpsIdLabel", "warehouseIdLabel")) props.put(key, str);
                    for (String key : List.of("demandLabel", "materialId", "materialIdLabel", "spec", "color", "unit", "remaining")) line.put(key, str);
                    if (!path.endsWith("/page")) props.put("allocations", stringRows("lineId", "lotId", "lotIdLabel",
                            "allocatedQuantity", "targetId", "targetIdLabel", "targetKind"));
                } else headers.stream().filter(k -> k.endsWith("Id")).forEach(k -> props.put(k.substring(0, k.length()-2) + "Name", str));
                if (finance != null && Set.of("payableexpense", "payablestatement", "prepayment", "receipt", "receivableexpense").contains(finance.name())) {
                    // 列表只带文件名，详情可带受控元数据。
                    for (int slot = 1; slot <= 2; slot++) {
                        props.put("imageFileName" + slot, str);
                        if (path.endsWith("/{id}")) props.put("imageFile" + slot, evidenceMetadata());
                    }
                }
                line.keySet().stream().filter(k -> k.endsWith("Id") && !sales && !mps && notice == null && !(finance != null && k.equals("sourceId"))).toList()
                        .forEach(k -> line.put(k.substring(0, k.length()-2) + "Name", str));
                // 计算和审计信息依查看权返回。
                var summary = sampleKind != null ? List.of("number", "status", "createTime", "updateTime")
                        : sales || mps ? List.of("number", "status", "totalQuantity", "createTime", "updateTime") : finance == null
                        ? List.of("number", "status", "totalQuantity", "createByName", "updateByName", "createTime", "updateTime")
                        : List.of("number", "status", "baseAmount", "balance", "createTime", "updateTime", "approveTime", "postTime", "reverseTime");
                // 财务合计区分原币和本币，不提供库存数量或人员字段。
                summary.forEach(k -> props.put(k, sampleKind == null ? documentProperty(k) : str));
                if (cooperation != null && !cooperation.outside() || line.containsKey("amount")) {
                    props.put("totalAmount", documentProperty("totalAmount"));
                    line.put("amount", documentProperty("amount"));
                }
            }
            line.put("rowExtensions",extra);
            props.put("extensions",extra);
            var required=new ArrayList<String>();
            if(add) {
                headers.stream().filter(mandatory::contains).forEach(required::add);
                required.add("lines");
            } else required.addAll(List.of("id","version"));
            Map<String,Object> item=new LinkedHashMap<>(Map.of("type","object","properties",line));
            if (add) {
                // 盘点的事件标识不是业务字段，独立登记为请求条件。
                var lineRequired = new ArrayList<>(columns.stream().filter(mandatory::contains).toList());
                if (stock != null && stock.stocktake()) lineRequired.add("eventMark");
                if (stock == StockKind.selfin || cooperation != null && cooperation.columns.contains("skuId")) lineRequired.add("skuId");
                if (finance != null && finance.linked()) lineRequired.add("sourceVersion");
                item.put("required", lineRequired);
                if (stock == StockKind.otherin || stock == StockKind.safety) {
                    // 有且只有一类商品主键，不能将两个来源合并为同一商品。
                    item.put("oneOf", List.of(Map.of("required", List.of("materialId")), Map.of("required", stock == StockKind.otherin ? List.of("styleId", "skuId") : List.of("styleId"))));
                }
            }
            if (!output || !path.endsWith("/page")) {
                // 列表不包含详情明细。编辑提交时按稳定行键合并。
                var lines = new LinkedHashMap<String,Object>();
                lines.put("type","array");
                lines.put("items",item);
                lines.put("description",output ? "可见的单据明细" : "编辑时省略保留，提交时须带齐保留行的 id，新增行省略 id。");
                if ((sales || mps || notice != null || stock != null || finance != null) && !output) {
                    lines.put("minItems",1);
                    lines.put("maxItems",500);
                }
                props.put("lines",lines);
            }
            return Map.of("type","object","properties",props,"required",required);
        }

        /**
         * 执行流程：读取单据中文列名 -> 按实际接口协议解释关联主键 -> 为枚举和日期声明允许值或格式。
         * @param key 属于当前单据的字段键
         * @return 字符串业务列的 OpenAPI 描述
         */
        private Map<String,Object> documentProperty(String key) {
            // Excel 以文字识别来源，业务接口接收主键。两类协议共享列名，输入形态单独标明。
            String label = notice != null || mps ? NoticeExcelVO.TITLES.getOrDefault(key, key)
                    : sales ? SalesExcelVO.TITLES.getOrDefault(key, key) : finance != null ? FinanceExcelVO.TITLES.getOrDefault(key, key)
                    : stock == null ? CooperationExcelVO.TITLES.getOrDefault(key, key) : Objects.requireNonNullElse(StockExcelVO.title(stock, key), key);
            if (mps && key.equals("productionVersion")) return Map.of("type", "integer", "minimum", 0, "description", "生产订单版本");
            if (mps && key.equals("productionLineId")) label = "生产订单行";
            if (mps && key.equals("productionId")) label = "生产订单";
            if (mps && key.equals("quantity")) label = "下达数量";
            if (mps && key.equals("number")) label = "制单号";
            if (mps && key.equals("status")) return Map.of("type", "string", "enum", List.of("DRAFT", "APPROVED", "CLOSED", "VOID"));
            if (notice != null && key.equals("status")) {
                // 通知在已配库与已转领料之间切换，不能拿库存过账状态查询。
                return Map.of("type", "string", "enum", Arrays.stream(NoticeKind.Status.values()).map(Enum::name).toList());
            }
            if (notice != null && key.equals("sourceType")) {
                // 来源类别决定可用的需求选项。
                return Map.of("type", "string", "enum", Arrays.stream(NoticeKind.Source.values()).map(Enum::name).toList());
            }
            if (sales && key.equals("status")) {
                return Map.of("type", "string", "description", label, "enum", List.of("DRAFT", "SUBMITTED", "APPROVED", "CLOSED", "VOID"));
            }
            if (finance != null && key.equals("partnerType")) {
                // 应付可以使用供应商或加工厂，应收仅限客户。
                return Map.of("type", "string", "description", label, "enum", finance.payable
                        ? List.of(FinanceKind.Partner.SUPPLIER.name(), FinanceKind.Partner.FACTORY.name())
                        : List.of(FinanceKind.Partner.CUSTOMER.name()));
            }
            if (finance != null && key.equals("sourceType")) {
                return Map.of("type", "string", "enum", finance.sourceTypes(), "description", label);
            }
            if (finance != null && key.equals("status")) {
                // 财务冲销后保留独立的终态。
                return Map.of("type", "string", "description", label, "enum", Arrays.stream(FinanceKind.Status.values()).map(Enum::name).toList());
            }
            // 核销数量不包含损耗，合计包含损耗，两个概念在契约中分开。
            if (cooperation == CooperationKind.consume && "quantity".equals(key)) label = "实耗数量，可为零";
            if (cooperation == CooperationKind.consume && "totalQuantity".equals(key)) label = "实耗和损耗合计";
            if (key.endsWith("Id") || key.startsWith("imageFileId")) label += "（传关联主键字符串）";
            return switch (key) {
                case "date", "dueDate" -> Map.of("type", "string", "description", label, "format", "date");
                case "lineType" -> Map.of("type", "string", "description", label,
                        "enum", cooperation.bom() ? List.of("OUTPUT", "BOM") : List.of("OUTPUT"));
                case "status" -> Map.of("type", "string", "description", label,
                        "enum", (stock == null ? cooperation.posting : stock.posting)
                                ? List.of("DRAFT", "APPROVED", "POSTED", "VOID") : List.of("DRAFT", "APPROVED", "VOID"));
                default -> Map.of("type", "string", "description", label);
            };
        }

        /**
         * 执行流程：按各明细组的键构造只读行属性 -> 包装成可省略的数组。
         * @param keys 来源快照或配库结果中可授权的文本及精确数值键
         * @return 详情中只读的数组模型
         */
        private Map<String,Object> stringRows(String... keys) {
            // 属性随权限裁剪，列表中没有强制回显的业务列。
            var properties = new LinkedHashMap<String,Object>();
            for (String key : keys) properties.put(key, Map.of("type", "string"));
            return Map.of("type", "array", "readOnly", true, "items", Map.of("type", "object", "properties", properties));
        }

        /**
         * 执行流程：区分状态、选项、工作簿与普通单据 -> 按往来方向补充金额及单头必填规则。
         * @return 当前财务入口的接入说明
         */
        private String financeNotes() {
            if (evidence) {
                return path.endsWith("/uploads")
                        ? "上传小于 10 MiB 的 PNG、JPEG 或 WebP 图片。新建省略 documentId，修改传草稿主键，另验新增或修改权、状态及图片字段权限。保存时把返回的 data.id 写入同一图片字段。"
                        : "绑定后需传 documentId，并校验单据范围与图片字段。未绑定限原上传人且仍有写权。默认内联预览，download=true 下载，不提供直链。";
            }
            if (path.endsWith("/subject")) return "id 是往来单位主键。partnerType 须与所选对象一致，另验来源档案、科目及关联字段。";
            if (path.contains("/matches")) {
                // 核销与原单动作分别授权、分别校验版本。
                if (path.endsWith("/exports")) return "按财务单据 id 导出核销记录，按双方查询、核销查询和导出权复核。";
                if (path.contains("/transitions/")) return "使用核销记录 id、version。草稿可确认或作废，已确认可撤回。作废或撤回释放额度。";
                if (verb.equals("GET") && path.endsWith("/matches")) return "按原单 id 双向查核销记录，关联双方范围、字段与操作权限分别复核。";
                return (finance == FinanceKind.prepayment ? "预付款抵扣同方向应付，目标为期初、正额调账或对账单。"
                        : finance == FinanceKind.advance ? "预收款抵扣应收。" : "应付异常费用转单。")
                        + "仅同对象同币种，草稿占额度。按候选返回的双方主键和版本提交，修改另需核销草稿 id、version，不换关联。";
            }
            if (path.endsWith("/origins")) return "按同一往来对象、币种与来源类型查可用记录，提交时带回 sourceId 和 sourceVersion。"
                    + (finance == FinanceKind.prepayment ? "供应商选面辅料采购或成品外购，加工厂选外协加工或物料加工。"
                    : finance == FinanceKind.payout ? "应付异常费用只可选未转单且可用的正额部分。" : "");
            if (path.endsWith("/settle") || path.endsWith("/unsettle")) return "以最新 id、version 操作已过账对账单。结清与取消结清单独授权。";
            // 专用动作只能按原单状态及版本执行，不能借此修改金额。
            if (path.contains("/transitions/")) return "传最新 id、version。仅草稿可审核或作废，已审核可过账或反审核，已过账可冲销。";
            // 类型和往来对象必须配套，不允许以另一类单位的同名标签代替。
            String partners = finance.payable ? "应付对象限 SUPPLIER 或 FACTORY。" : "应收对象限 CUSTOMER。";
            if (path.endsWith("/options")) return partners + "查询 partnerId 需传 partnerType，selectedId 用于回显。只选有权引用的来源。"
                    + (finance == FinanceKind.payableexpense ? "来源候选必传 partnerType 和 partnerId。SUPPLIER 选 fabricPurchaseId 或 accessoryPurchaseId，FACTORY 选 processId 或 processInId。收货可传 processId 限定外协单。" : "");
            if (path.contains("/import")) return partners + "导入按 groupKey 分单，关联档案使用模板可见标签，纠错需重传全部行。";
            if (path.endsWith("/exports")) return "按列表筛选和字段权限导出可见明细，无数据时返回 JSON 提示。";
            if (path.endsWith("/history")) return "按原单可见范围查询操作摘要，不返回金额和操作者主键。";
            if (verb.equals("GET")) return partners + "金额和汇率为十进制字符串，余额按可见往来记录计算。";
            // 收付款不直接发起外部资金交易。
            return partners + "仅编辑草稿，修改需传原 id、version。汇率为正数。"
                    + (finance.positiveOnly()
                    ? "每行金额须为正。" : "每行金额与总金额均非零，负数表示减少。")
                    + (finance.hasAccount() ? "公司账户 accountId 必填。" : "")
                    + (finance.linked() ? "逐行提交来源及版本，同对象同币种。草稿预占，冲销恢复，仅记内部账。" : "")
                    + (finance.statement() ? "按来源全额对账，销售退货按负数入账。" : "")
                    + (finance.required.contains("reason") ? "逐行填写原因 reason。" : "");
        }

        /**
         * 执行流程：判断调用场景 -> 列出对应的来源、状态或参数限制 -> 补充加工单的条件授权。
         * @return 接入方可直接查阅的约束说明
         */
        private String cooperationNotes() {
            if (path.contains("/adjustments")) {
                return "按原单 id 和 version 操作，调整申请 id 用作 adjustmentId。仅调整已审原单未执行部分，目标数不得低于 minimum。"
                        + "有占用的行不能调价。工序合价为产出单价，工价与费用另需调价权限。分期按日期升序，合计须等于新合同额。";
            }
            if (path.endsWith("/progress")) {
                return "按加工原单读取 BOM 行和执行数量，采购行 processingLineId 取该行 id。转采购前校验可采购余量、单据状态与双方权限。";
            }
            if (path.contains("/transitions/")) {
                // 每次独立操作重新读取版本，不沿用审核前的旧版本。
                return (path.endsWith("/approve") && Set.of(CooperationKind.material, CooperationKind.fabricin, CooperationKind.accessoryin).contains(cooperation)
                        ? "传 id 和最新 version，需有状态查看权。" : "仅传 id 和最新 version，需有状态查看权。")
                        + (cooperation == CooperationKind.settle && Set.of("approve", "post", "reverse").contains(path.substring(path.lastIndexOf('/') + 1))
                        ? "另需总金额及其计算依据的查看权。" : "") + switch (path.substring(path.lastIndexOf('/') + 1)) {
                    case "approve" -> "仅审核草稿。";
                    case "unapprove" -> "已审单无有效下游方可退回草稿，已过账请先冲销。";
                    case "post" -> switch (cooperation) {
                        case settle -> "仅对已审单登记内部结算台账，不实际付款。";
                        case refund -> "已审单按原领料行减少在外余额，并回补原仓原批次。";
                        case consume -> "已审单按实耗和损耗扣减在外余额，仓内实存不变。";
                        default -> "仅已审单可过账，复核仓库权限和可用数量。";
                    };
                    case "reverse" -> "仅已过账且无有效下游的单据可冲销，不得产生负库存。";
                    case "delete" -> "只可删除草稿或已作废单据。";
                    default -> "仅草稿或已审单可作废，不允许有有效下游。";
                };
            }
            if (path.contains("/options/")) {
                // 候选字段来自入口白名单，关联项还要检查可见范围。
                return "field 取本单可选关联字段。"
                        + (cooperation.posting ? "查询来源需转单权，sourceLineId 的 parent 为来源单 ID。" : "")
                        + (cooperation == CooperationKind.processin ? "sourceLineId 可传 editingId 排除有权编辑的本入库草稿。可用量取加工行与关联生产行剩余额度的较小值，已扣自制入库。新建和复制不传。" : "")
                        + (cooperation == CooperationKind.process ? "查询生产来源需转单权。mpsId 与 productionLineId 的 parent 为生产单 ID。生产行可按 mpsId 和 processId 筛选。" : "")
                        + (cooperation.columns.contains("styleId") ? "color、size 的 parent 为款号 ID。" : "")
                        + (cooperation.columns.contains("binId") ? "binId 需同传 warehouseId，库位须属于入库仓。" : "")
                        + (cooperation.pick() ? "stockId 同传 warehouseId 与 materialId。" : "");
            }
            if (path.endsWith("/page") || path.endsWith("/exports")) {
                // 导出和列表共享筛选权限。
                return "开单日期按 yyyy-MM-dd 传入，动态条件 extensionFilter 仅可使用已发布并有权筛选的字段。";
            }
            if (path.endsWith("/{id}")) return "按权限返回单头、明细和扩展值。修改或流转时带上当前 version。";
            if (path.endsWith("/history")) return "查看最近 100 条操作摘要，须有本单查看范围和状态查看权。";
            if (path.endsWith("/import-columns")) return "按当前执行人列出可用模板列。纠错时仅提交本单有权填写的键。";
            // 来源行与 BOM 分别受上游资格及输出物类型限制。
            String notes = cooperation.posting
                    ? "来源为" + cooperation.sources().stream().map(source -> source.title).collect(Collectors.joining("、"))
                    + "。传 sourceId 和每行 sourceLineId，草稿占用可转数量。"
                    : "开单日期与交期按 yyyy-MM-dd 传入。";
            if (cooperation.bom()) {
                notes += "至少一条 OUTPUT 成品行，可附 BOM 用料行。";
            }
            if (cooperation == CooperationKind.process) {
                notes += "成品行填 styleId，用料行填 materialId。引用生产单时另需 cooperation:process:transfer，成品行须带 productionLineId。"
                        + "可在单头指定 mpsId，制单行由服务端按生产行匹配。";
            }
            if (cooperation.pick()) notes += "领料行还需提供对应仓库与物料的库存批次 stockId。";
            if (cooperation.columns.contains("binId")) notes += "明细 binId 可选，仅限本仓启用库位。";
            if (cooperation.outside()) {
                // 四类领料可分别选用，同一张单限一个来源。退料与核销共同消耗在外可用量。
                notes += "选择同一张已过账领料单，warehouseId 取原仓，原批次由来源行确定。"
                        + (cooperation == CooperationKind.consume
                        ? "quantity 为实耗，lossQuantity 为可选损耗，两者非负且合计须大于零。核销不再扣仓内实存。"
                        : "数量必须为正，过账后回原批次。");
            }
            if (path.contains("/import")) return notes + "按模板填写可见的关联选项标签，同一 groupKey 重复填写一致的单头。";
            return notes + "主键、数量和金额用字符串。单头 extensions 与明细 rowExtensions 使用已授权字段键和字符串数组。";
        }

        /**
         * 执行流程：识别业务推荐或选项查询 -> 其余入口区分档案创建、导入与版本控制要求。
         * @return 匹配当前接口的仓库规则及使用条件
         */
        private String warehouseRuleNotes() {
            if (path.endsWith("/recommendation")) {
                return "按目标单据、部门及物料分类匹配，仅返回有权操作的启用仓库，未命中返回空数组。"
                        + "还需目标单据查询权及对应仓库字段查看权。采购收货可传采购行 purchaseId，不能同时传 materialId。"
                        + "具体来源决定货物类型，尚未选商品时可传 goods。推荐值不覆盖已选仓库。";
            }
            if (path.endsWith("/options")) {
                return "field 指定 warehouseId、departmentId 或 categoryId。选仓时用 business 限定业务用途，"
                        + "可按需传入已选物料分类 categoryId 收窄可选仓库。";
            }
            if (path.contains("/import")) return "按模板填写业务类型和仓库编码，部门及分类可选，不使用系统主键。";
            if (!verb.equals("GET") && !verb.equals("POST")) return "携带原记录 id、version。删除和启停操作只提交这两个字段。";
            return "公司共享规则，priority 数字越小越优先。按授权查看仓库、部门与物料分类。";
        }

        /**
         * 执行流程：按是否已保存决定主键和版本 -> 使用自制成品入库的业务键与合成目标仓。
         * @param saved 已保存的规则，适用编辑请求和查询响应
         * @return 跨操作保持一致的默认规则示例
         */
        private Map<String, Object> warehouseRuleExample(boolean saved) {
            // 命中类型与选项、推荐及业务单头的仓库主键一致，不混入真实档案。
            var rule = new LinkedHashMap<String, Object>();
            if (saved) rule.putAll(Map.of("id", "10001", "version", 1));
            // 允许编辑的最小业务资料和规则优先级。
            rule.putAll(Map.of("name", "自制入库默认仓", "business", StockKind.selfin.name(), "warehouseId", "10005", "priority", 100));
            return rule;
        }

        /**
         * 执行流程：识别报表与单据场景 -> 解释批次来源和库存数量含义 -> 补充操作条件。
         * @return 当前库存入口的调用说明
         */
        private String stockNotes() {
            if (stock == StockKind.transfer && (path.endsWith("/page") || path.endsWith("/{id}") || path.endsWith("/transitions/unapprove"))) {
                return "按单据及调出、调入仓范围查询。manualEditLocked=true 表示智能调拨，不可手工修改和反审核，已过账单须先冲销再作废。";
            }
            // 报表使用汇总行定位下钻范围，流水只接受真实批次主键。
            if (report != null) {
                if (path.endsWith("/events")) return "lotId 取批次行 id，不能用汇总行 id。按过账日筛选，delta 有符号，runningBalance 为变动后实存。";
                if (path.endsWith("/options/warehouseId")) return "仅返回授权范围内可查看的仓库，value 用于 warehouseId。";
                String drill = "传汇总行 id 作为 groupKey 并保留原业务筛选，可查该组批次。表头按当前层级授权列筛选，导出单批次流水时不传 headerFilters 或 headerSort。";
                return switch (report) {
                    case finished -> "按成品批次查看实存、占用、可用与库龄，批次 id 可用于查流水。导出单批次流水时不传 headerFilters 或 headerSort。";
                    case summary -> "按仓库、商品、单位及 PO、颜色、尺码、规格汇总。可用等于实存减占用。" + drill;
                    case report -> "dateStart 和 dateEnd 为过账日期，含首尾。期末等于期初加入库减出库。" + drill;
                    case warning -> "按仓库、商品对比可用量与已生效上下限。有预警状态查看权时默认仅看异常，warningStatus 传全部可含正常项。" + drill;
                    default -> "按仓库和物料查看实存、占用及可用数量。" + drill;
                };
            }
            // 区分库存状态与账务状态，安全线没有过账动作。
            if (path.contains("/transitions/")) {
                // 配货不直接出库，避免将占用误读为库存扣减。
                if (stock == StockKind.allocate) return "传最新 id、version。配货过账确认预占，实际出库由销售单办理。"
                        + "关闭释放未承接的余量，重开须重新核验可用量。冲销前先处理承接该行的销售单。";
                return "请先读取单据最新 id 和 version。" + switch (path.substring(path.lastIndexOf('/') + 1)) {
                    case "approve" -> stock.posting ? "草稿审核不记流水，过账后才改变实存。" : "审核后生效，同仓商品不能重复生效。";
                    case "unapprove" -> "已审核单据退回草稿。";
                    case "post" -> "已审核单过账，复核仓库操作范围、批次及可用量，禁止负库存。";
                    case "reverse" -> "冲销已过账单，保留原流水并反向记账。下游占用不允许超量冲销。";
                    case "void" -> "草稿或已审单作废，释放对应占用。";
                    default -> "仅草稿或已作废单可删除。";
                };
            }
            if (path.contains("/options/")) {
                return "field 取本单支持的关联字段键，保存时传 value。warehouseFilter 查询筛选仓（含停用），warehouseId 查询开单仓。"
                        + (stock.columns.contains("lotId") ? "lotId 需同传 warehouseId，按仓库和来源权限筛选。" : "")
                        + (stock.columns.contains("lotId") && stock.derived.contains("styleId")
                        ? "barcode 可精确筛选成品批次，另验款号、条码及其审核状态权限。" : "")
                        + (stock.source() != null ? "批选时 sourceDocumentIds 可传至多 50 个逗号分隔的原单主键。" : "")
                        + (stock == StockKind.allocate || stock == StockKind.sale ? "salesLineId 的 parent 传客户主键，skuId 可限定规格，需转单权。" : "")
                        + (stock == StockKind.otherin || stock == StockKind.selfin ? "skuId 的 parent 传款号主键。" : "")
                        + (stock == StockKind.factoryreject ? "lotId 的 parent 传加工厂主键，只选原厂批次。" : "")
                        + (stock.source() != null ? "sourceLineId 需转单权，parent 传客户主键，同时传 warehouseId。keyword 可填单号或单号#行号，编辑时可传 documentId 排除本单占用。" : "")
                        + (stock != null && stock.stocktake() ? "盘点新行或换批次时带回 eventMark，即该批次的非零流水条数字符串快照。" : "")
                        + (stock == StockKind.transfer ? "targetBinId 的 warehouseId 取目标仓库。" : "")
                        + (stock == StockKind.selfin ? "progressId 需转单权和来源查询权。仅修改原草稿时可用 parent 传本单 id，排除自身占用。binId 需同传 warehouseId。" : "")
                        + (stock == StockKind.otherin ? "binId 需同传 warehouseId，color、size 的 parent 为款号主键。" : "");
            }
            if (path.contains("/import")) return "同一 groupKey 的单头须一致，关联列传可见的完整标签或唯一首段编码。"
                    + (stock.source() != null ? "来源行填单号#行号，承接来源时需要转单权限。" : "")
                    + (stock != null && stock.stocktake() ? "盘点版本按导入时匹配的批次取得。" : "");
            if (path.endsWith("/exports")) return "按当前筛选及仓库范围导出有权查询的单据和明细。无可导出数据时返回 JSON 提示。";
            if (path.endsWith("/history")) return "要求单据和状态可见。返回操作名称和时间，不返回人员主键。";
            if (path.endsWith("/page")) return "按单据范围与仓库权限查询，调拨另校验目标仓库。明细使用详情接口读取。";
            if (path.endsWith("/{id}")) return "按字段及来源权限返回单头和明细。"
                    + (stock == StockKind.roll ? "传 print=true 仅用于已过账卷匹登记单的卷标数据。" : "");
            // 保存时明细按业务类型分别解释 quantity，避免混用盘点数和差异数。
            return "仅草稿可编辑。仓库另验操作范围，主键和精确数量用字符串。单头 extensions、明细 rowExtensions 按应用及字段授权。" + switch (stock) {
                case transfer -> "跨仓调拨选目标仓，同仓变更须满足颜色、规格、批次或跟单条件。lotId 取来源批次，targetBinId 取目标库位。";
                case tooltransfer, consumetransfer -> "选择同类来源批次、目标仓与目标库位。";
                case count, toolcount, consumecount -> "quantity 是实盘数，可为零。新增行或换批次须原样回传对应 lotId 的 eventMark，期间有变动需重新盘点。";
                case adjust -> "填写调整原因，quantity 为有符号的非零差额。";
                case otherin -> "每行 materialId、styleId 二选一，分别表示面辅料和成品。";
                case selfin -> "progressId 选择已审核生产报工，按合格数和生产行剩余量限额。款号、PO、颜色、尺码由来源带入。子款报工按配码锁定 skuId，详情 skuPinned 为 true 时不可修改该规格。";
                case otherout -> "按批次出库，草稿预占可用量。";
                case factoryreject -> "按原加工厂 factoryId 和已过账入库的成品批次 lotId 退厂，数量须为正。";
                case allocate -> "按客户与成品批次配货，保存即预占，过账后可由销售出库承接。";
                case sale -> "选择客户和成品批次，草稿预占库存，不产生收款。承接配货时传 sourceLineId，另需 stock:sale:transfer。";
                case salereturn -> "按客户和原销售行 sourceLineId 退货，继承原批次与价格，累计退货不得超过销售数量。";
                case roll -> "按面料批次逐卷登记，一行一卷，barcode 不得重复。";
                case safety -> "每行 materialId、styleId 二选一。quantity 为下限，可为零，upperQuantity 为可选上限。";
                case frame -> "按仓库和框码装框或拆框，行条码须唯一。";
                default -> "按当前类别选择物料，校验仓库范围与库存批次。";
            };
        }

        /**
         * 执行流程：日期与行类型按专用格式取值 -> 数量、标识和文本使用合成值，不查询真实档案。
         * @param key 当前单据枚举声明的业务键
         * @return 可展示的示例值
         */
        private String documentValue(String key) {
            return switch (key) {
                case "date" -> "2026-12-25";
                case "dueDate" -> "2027-01-15";
                case "lineType" -> "OUTPUT";
                case "quantity" -> stock == StockKind.adjust ? "-2" : "10";
                case "lossQuantity" -> "0.5";
                case "binId" -> "10008";
                case "reason" -> finance == null ? "盘后复核调整" : "往来核对差额";
                case "partnerType" -> finance.payable ? FinanceKind.Partner.SUPPLIER.name() : FinanceKind.Partner.CUSTOMER.name();
                case "exchangeRate" -> "1";
                case "amount" -> "100.50";
                case "barcode" -> "DEMO-ROLL-001";
                case "price" -> "15.5";
                case "sourceLineId" -> "10004";
                case "sourceType" -> notice != null ? NoticeKind.Source.plan.name() : finance.sourceTypes().getFirst();
                case "productionLineId" -> "10004";
                case "demand" -> "10003/10008/10004";
                case "warehouseId" -> "10005";
                case "materialId", "styleId" -> "10006";
                case "stockId", "lotId" -> "10007";
                default -> key.endsWith("Id") ? "10003" : text(key);
            };
        }

        /** 执行流程：优先选择生产与物料单头 -> 其余从原领域定义读取 -> 同时供模型与示例使用。 */
        private List<String> documentHeaders() {
            if (mps) return List.of("productionId", "productionVersion", "date", "dueDate", "remark");
            if (notice != null) return notice.headers;
            if (sales) return SalesService.HEAD.stream().sorted().toList();
            if (finance != null) return finance.headers;
            if (stock != null) return stock.headers;
            return cooperation == null ? sampleKind.headers : cooperation.headers;
        }

        /** 执行流程：识别单据类型 -> 读取该单据创建时的必填键 -> 由调用方区分单头和明细。 */
        private List<String> documentRequired() {
            if (mps) return MPS_REQUIRED;
            if (notice != null) return notice.required;
            if (sales) return SALES_REQUIRED;
            if (finance != null) return finance.required;
            if (stock != null) return stock.required;
            return cooperation == null ? sampleKind.required : cooperation.required;
        }

        /**
         * 执行流程：确定是否包含已保存主键 -> 填充当前单据必填字段和成品行 -> 列表省略明细。
         * @param output 返回示例含状态、单号和计算列，写入示例排除只读字段
         * @return 对应外协、库存或财务入口的单头与行示例
         */
        private Map<String,Object> businessDocument(boolean output) {
            // 示例只展示当前单据拥有的键。
            var head = new LinkedHashMap<String,Object>();
            // 主键与来源行主键互不混用。
            var line = new LinkedHashMap<String,Object>();
            if (output || verb.equals("PUT")) {
                // 修改时带回原行 ID，新增时由服务端生成。
                head.put("id", "10001");
                head.put("version", 1);
                line.put("id", "10002");
            }
            if (output) {
                // 不发真实单号，不占用业务额度。
                head.put("number", "DEMO-001");
                head.put("status", "DRAFT");
                // 单行财务示例以汇率 1 计算本币，其他单据仍展示实物数量。
                if (finance != null) head.putAll(Map.of("totalAmount", documentValue("amount"), "baseAmount", documentValue("amount")));
                else head.put("totalQuantity", cooperation == CooperationKind.consume ? "10.5" : documentValue("quantity"));
                // 与动态字段定义、工作簿预览及修改示例使用同一套虚构字段。
                head.put("extensions", Map.of("ext_10003", List.of("样例")));
                line.put("rowExtensions", Map.of("ext_10004", List.of("一组")));
                if (cooperation == CooperationKind.settle) {
                    // 结算示例按十件、每件 15.5 元展示全量可见金额。
                    head.put("totalAmount", "155");
                    line.put("amount", "155");
                }
            }
            // 当前入口的创建必填字段按所属层级放置，BOM 混合单首行演示成品。
            var required = documentRequired();
            // 所有未在单头登记的必填项均来自明细组。
            var headers = documentHeaders();
            for (String key : required) {
                // 明细集合和订单版本使用自身数据类型，不能作为行内文本。
                if (key.equals("lines") || key.equals("productionVersion")) continue;
                // 使用与导入示例相同的原币、数量及日期。
                (headers.contains(key) ? head : line).put(key, documentValue(key));
            }
            if (mps) {
                // 上游版本与制单版本互相独立，主键与下达预览中的行键保持一致。
                head.put("productionVersion", 2);
                if (output) {
                    head.put("productionNo", "DEMO-MO-01");
                    line.putAll(Map.of("itemCode", "DEMO-KH-01", "po", "海外", "color", "藏青", "sizeName", "M"));
                }
                // 修改示例仅更新配码，不重新传入或删除已保存工序。
                if (verb.equals("POST")) head.put("steps", List.of(Map.of("operationId", "10009", "price", "1.5")));
                if (output && !path.endsWith("/page")) head.put("steps", List.of(Map.of("id", "10010", "operationId", "10009",
                        "operationName", "车缝", "price", "1.5")));
            }
            if (sales) {
                head.put("shop", "示例店铺");
                line.put("price", documentValue("price"));
                if (output) {
                    head.put("totalAmount", "155");
                    head.put("financeApproved", "false");
                    line.putAll(Map.of("styleApproved", "false", "styleFinanceApproved", "false", "lineClosed", "false"));
                    line.putAll(Map.of("amount", "155", "used", "0", "available", "0", "color", "藏青", "size", "M"));
                }
            }
            if (finance != null && finance.linked()) {
                line.put("sourceVersion", 2);
                if (output) {
                    line.putAll(Map.of("sourceLabel", finance.statement() ? "DEMO-001#1" : "DEMO-001", "sourceAmount", "100.50", "sourceRemaining", "0"));
                    if (finance.statement()) head.put("settled", "false");
                }
            }
            if (stock == StockKind.salereturn && output) {
                // 退货按销售行的原价计算，写入时不得提交原批次和单价。
                line.putAll(Map.of("lotId", "10007", "price", "15.5", "amount", "155"));
                head.put("totalAmount", "155");
            }
            if (cooperation == CooperationKind.process) line.put("styleId", documentValue("styleId"));
            if (stock == StockKind.otherin || stock == StockKind.safety) line.put("materialId", documentValue("materialId"));
            // 入库可指定本仓库位，自制成品维度和外协退核的原批次仅在响应中出现。
            if (stock == StockKind.selfin || cooperation != null && cooperation.columns.contains("binId")) {
                line.put("binId", documentValue("binId"));
            }
            if (stock == StockKind.selfin || cooperation != null && cooperation.columns.contains("skuId")) {
                // 新成品批次必须携带授权规格，历史未分规格批次不反写。
                line.put("skuId", "10009");
            }
            if (stock == StockKind.selfin && output) {
                // 与报工候选示例使用相同款色尺码，避免误认为可主动覆盖。
                line.putAll(Map.of("styleId", "10006", "po", "海外", "color", "藏青", "size", "M", "unit", "件"));
            }
            if (cooperation != null && cooperation.outside() && output) line.put("stockId", documentValue("stockId"));
            if (cooperation == CooperationKind.consume) line.put("lossQuantity", documentValue("lossQuantity"));
            if (stock != null && stock.stocktake()) {
                // 新行提交事件标识，原行修改不切换批次时沿用原标识。
                if (output) {
                    line.put("bookQuantity", "12");
                    line.put("difference", "-2");
                } else if (verb.equals("POST")) line.put("eventMark", "3");
            }
            if (!output || !path.endsWith("/page")) head.put("lines", List.of(line));
            return head;
        }

        private Object sampleDocument(boolean result) {
            Map<String,Object> body=new LinkedHashMap<>();
            Map<String,Object> row=new LinkedHashMap<>();
            if(result || verb.equals("PUT")){
                body.put("id","10001");
                body.put("version",1);
                row.put("id","10002");
            }
            if(result) {
                body.put("number","DEMO-001");
                body.put("status","DRAFT");
            }
            for(String k:sampleKind.required) {
                String value=switch(k) {
                    case "date","startDate" -> "2026-12-25";
                    case "dueDate","endDate" -> "2026-12-30";
                    case "result" -> "通过";
                    case "sampleType" -> "初样";
                    case "color" -> "藏青";
                    case "size" -> "M";
                    case "quantity","price","hours","progress" -> "2";
                    default -> k.endsWith("Id")?"10003":"样例";
                };
                (sampleKind.headers.contains(k)?body:row).put(k,value);
            }
            if (sampleKind == SampleKind.quote && path.endsWith("/batches")) {
                body.putAll(Map.of("customerId", "10004", "color", "藏青", "size", "M"));
            }
            if(!result || !path.endsWith("/page"))body.put("lines",List.of(row));
            return body;
        }

        private Object supplyBody() {
            if (batchTransition()) return Map.of("rows", List.of(Map.of("id", "10001", "version", 1)));
            Map<String,Object> input = new LinkedHashMap<>();
            if (verb.equals("PUT") || path.contains("/transitions/")) {
                input.put("id","10001");
                input.put("version",1);
            }
            if (!path.contains("/transitions/")) {
                Map<String,String> values = new LinkedHashMap<>();
                for (String key : kind.required) values.put(key,text(key));
                if (kind.inspection()) values.put("sourceType", InspectionSource.RECEIPT.name());
                input.put("values",values);
            }
            if (path.endsWith("/batches") || path.endsWith("/deliveries")) return Map.of("rows", List.of(input));
            return input;
        }

        /**
         * 试排输出和正式拆分输入使用同一计划。
         * 执行流程：首日安排六件 -> 次日安排余下四件 -> 按日期返回明细。
         * @return 两天的合成计划
         */
        private List<Map<String, String>> scheduleDays() {
            // 两日合计十件，和制单示例下达量一致。
            return List.of(Map.of("bizDate", "2027-01-04", "capacity", "6", "quantity", "6"),
                    Map.of("bizDate", "2027-01-05", "capacity", "6", "quantity", "4"));
        }

        /**
         * 执行流程：识别共享产能读写 -> 生成试排和拆分的配对响应 -> 顺延及锁排返回实际日期或草稿主键。
         * @return 当前排期操作在成功时返回的业务数据
         */
        private Object scheduleResponse() {
            // 各操作由独立权限控制，产能查询只返回用量合计。
            if (path.endsWith("/capacities")) return verb.equals("PUT") ? 1 : List.of(
                    Map.of("id", "10009", "version", 1, "bizDate", "2027-01-04", "working", true,
                            "capacity", "6", "occupied", "0", "available", "6"),
                    Map.of("bizDate", "2027-01-05", "working", true, "occupied", "0"));
            if (path.endsWith("/preview")) return scheduleDays();
            if (path.endsWith("/splits")) return List.of("10007", "10008");
            if (path.endsWith("/shifts")) return "2027-01-06";
            return "10007";
        }

        /**
         * 执行流程：构造制单来源和费用合计 -> 列表返回已确认值 -> 历史附带明细，实时试算提供待确认指纹。
         * @return 制单成本按当前入口投影的示例
         */
        private Object costResponse() {
            // 示例十件共计十五元。实时试算和尚未核算的 revision=0 成对使用。
            boolean trial = path.endsWith("/{id}");
            // 无缺项时才展示完整总额和单价。
            var row = new LinkedHashMap<String, Object>(Map.of("id", "10001", "version", 2, "revision", trial ? 0 : 1,
                    "number", "DEMO-MPS-01", "totalQuantity", "10", "laborAmount", "15", "totalAmount", "15",
                    "unitCost", "1.5", "confirmed", !trial));
            if (path.endsWith("/page")) return Map.of("total", 1, "list", List.of(row));
            // 历史与详情给出成本来源行，指纹只能使用服务实际返回的值。
            if (path.endsWith("/history")) row.putAll(Map.of("confirmed", false, "collected", true));
            row.put("lines", List.of(Map.of("kind", "报工", "sourceNo", "DEMO-PG-01", "name", "车缝",
                    "quantity", "10", "price", "1.5", "amount", "15")));
            if (!trial) return List.of(row);
            // 固定占位串仅用于文档，不参与真实核算。
            row.put("fingerprint", "a".repeat(64));
            return row;
        }

        /**
         * 执行流程：展开成品检验的扁平 Map -> 列表区分详情明细 -> 补齐只读判定和附件。
         * @return 按业务字段权限裁剪的返回模型
         */
        private Object finishedContract() {
            // 精确数值和来源主键采用字符串，布尔判定和记录版本保留原类型。
            var text = Map.of("type", "string");
            var fields = new LinkedHashMap<String, Object>();
            for (var key : List.of("id", "number", "status", "date", "mpsId", "mpsLineId", "mpsNo", "productionNo",
                    "itemCode", "itemName", "po", "color", "sizeName", "lineQuantity", "sampleId", "sampleLineId", "sampleNo",
                    "inspectionStage", "approvedName", "approvedAt",
                    "parentId", "parentNo", "planId", "planName", "requirement", "defect", "defectImages",
                    "remark", "createTime", "updateTime")) fields.put(key, text);
            for (var key : List.of("version", "batchQty", "inspectionQty", "badQty", "goodQty", "minorQty", "majorQty")) fields.put(key, Map.of("type", "integer"));
            if (!path.endsWith("/page")) fields.put("availableQty", Map.of("type", "integer", "readOnly", true));
            if (path.endsWith("/preview")) {
                for (var key : List.of("mpsVersion", "sampleVersion", "gradeVersion")) fields.put(key, Map.of("type", "integer", "readOnly", true));
            }
            fields.put("passed", Map.of("type", "boolean"));
            fields.put("hasPrenatal", Map.of("type", "boolean", "readOnly", true));
            if (path.endsWith("/{id}")) fields.put("prenatalImages", text);
            var extensions = Map.of("type", "object", "additionalProperties", Map.of("type", "array", "items", text));
            fields.put("extensions", extensions);
            var row = Map.of("type", "object", "properties", fields);
            if (path.endsWith("/page")) {
                // 分页沿用 PageResult，列表本身不提供技术项目。
                var count = Map.of("type", "integer");
                return Map.of("type", "object", "properties", Map.of("pageNum", count, "pageSize", count, "pages", count,
                        "emptyFlag", Map.of("type", "boolean"), "total", count, "list", Map.of("type", "array", "items", row)));
            }
            // 预览返回技术资料行键，详情带回已保存行主键。
            var line = new LinkedHashMap<String, Object>();
            for (var key : List.of("id", "sourceKey", "kind", "label", "standard", "tolerance", "actual", "note",
                    "washActual", "washStandard", "negativeTolerance")) line.put(key, text);
            for (var key : List.of("minorDefects", "majorDefects")) line.put(key, Map.of("type", "integer"));
            line.put("qualified", Map.of("type", "boolean"));
            line.put("craftPosition", text);
            line.put("craftImages", text);
            line.put("criterionId", text);
            line.put("criterionVersion", Map.of("type", "integer"));
            line.put("resultStatus", Map.of("type", "string", "enum", List.of("PASS", "FAIL", "PENDING", "NA")));
            line.put("resultImages", text);
            line.put("bomInspected", Map.of("type", "boolean", "readOnly", true));
            line.put("rowExtensions", extensions);
            fields.put("lines", Map.of("type", "array", "items", Map.of("type", "object", "properties", line)));
            if (path.endsWith("/{id}")) fields.put("defectFiles", stringRows("id", "fileName", "fileType", "fileUrl"));
            return row;
        }

        /**
         * 根据接口返回类型生成授权文档里的响应模型和示例。
         * 执行流程：识别图片或下载并写入文件响应，普通接口按业务构造示例并绑定模型 -> 登记操作响应。
         * @param result 控制器的返回类型
         */
        private void response(Type result) {
            Map<String,Object> responses = new LinkedHashMap<>();
            // 申请附件按私有文件实际格式返回，不能作为通用 Excel 导出。
            if (result == void.class && path.equals("/openapi/srm/relation/changes/{id}/attachment")) {
                // 只按申请键读取已绑定文件，不向外公开存储地址。
                var attachment = Map.of("schema", Map.of("type", "string", "format", "binary"));
                responses.put("200", Map.of("description", "有权预览的申请附件，禁止缓存",
                        "content", Map.of("application/pdf", attachment, "image/png", attachment, "image/jpeg", attachment)));
                op.put("x-response-example", "HTTP 200 · Content-Type: application/pdf · Cache-Control: private, no-store · 二进制文件");
            } else if (evidence && result == void.class) {
                // 预览使用实际图片类型，另存为时响应二进制附件。
                var image = Map.of("schema", Map.of("type", "string", "format", "binary"));
                responses.put("200", Map.of("description", "凭据图片流，download=true 时为附件",
                        "content", Map.of("image/png", image, "image/jpeg", image, "image/webp", image, "application/octet-stream", image)));
                op.put("x-response-example", "HTTP 200 · Content-Type: image/png · Content-Disposition: inline; filename*=UTF-8''receipt.png · 二进制图片");
            } else if (result == void.class && path.startsWith("/openapi/product/image-search/")) {
                responses.put("200", Map.of("description", "已授权档案关联的图片",
                        "content", Map.of("application/octet-stream", Map.of("schema", Map.of("type", "string", "format", "binary")))));
                op.put("x-response-example", "HTTP 200 · Content-Type: application/octet-stream · 二进制图片");
            } else if (result == void.class) {
                responses.put("200",Map.of("description","Excel 文件流，按 Content-Disposition 保存",
                        "content",Map.of("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        Map.of("schema",Map.of("type","string","format","binary")))));
                op.put("x-response-example","HTTP 200 · Content-Disposition: attachment; filename=demo.xlsx · 二进制文件");
            } else {
                JsonNode type = schema(result);
                Object data = sample(deref(type).path("properties").path("data"),"data",0,true);
                if (sales || mps || notice != null || cooperation != null || stock != null || finance != null) {
                    if (path.equals("/openapi/cooperation/process/allocations") || mps && path.endsWith("/batches")) {
                        data = List.of("10001");
                    } else if (cooperation != null && path.contains("/adjustments")) {
                        // 申请号独立于原单。审核和驳回必须同时核对原单版本与申请号。
                        data = verb.equals("GET") ? Map.of("version", 2, "limits", List.of(Map.of("lineId", "10002", "minimum", "0")),
                                "history", List.of(Map.of("id", "10008", "status", "PENDING", "reason", "追加产出", "canApprove", true)))
                                : "10008";
                    } else if (cooperation == CooperationKind.material && path.endsWith("/progress")) {
                        ((ObjectNode) deref(type).path("properties")).set("data", Json.mapper().valueToTree(documentContract(true)));
                        data = Map.of("id", "10001", "version", 1, "status", "APPROVED", "lines", List.of(
                                Map.of("id", "10002", "lineType", "BOM", "materialId", "10005", "quantity", "28",
                                        "accessoryFlag", false, "issuedQty", "6", "reservedQty", "1", "returnedQty", "1", "purchasedQty", "2", "availablePurchaseQty", "20")));
                    } else if (cooperation != null && path.endsWith("/approval-plan")) {
                        boolean fabric = cooperation != CooperationKind.accessoryin;
                        var plan = new LinkedHashMap<String, Object>(Map.of("approveIn", false, "postIn", false, "rawFromIn", false,
                                "approveOut", false, "postOut", false, "raws", List.of(Map.of("sourceLineId", "10002",
                                "kind", fabric ? "fabricissue" : "accessoryissue", "materialId", "10005",
                                "materialLabel", fabric ? "示例面料" : "示例辅料", "quantity", "5"))));
                        if (cooperation == CooperationKind.material) plan.put("inKind", "fabricin");
                        plan.put("planFingerprint", "a".repeat(64));
                        data = plan;
                    } else if (mps && path.endsWith("/suit/candidates")) {
                        data = List.of(Map.of("partId", "10007", "setItemCode", "DEMO-SET-01", "itemCode", "DEMO-KH-01",
                                "itemName", "示例上衣", "quantity", "10", "occupied", false));
                    } else if (mps && path.endsWith("/suit")) {
                        data = List.of("10001");
                    } else if (mps && (path.endsWith("/sources/{id}") || path.endsWith("/options"))) {
                        // 可下达数取原订单行数量扣减既有制单占用，预览时不可回写。
                        var source = new LinkedHashMap<String, Object>(Map.of("id", "10003", "orderNo", "DEMO-MO-01",
                                "version", 2, "deliveryDate", "2027-01-15"));
                        if (path.endsWith("/options")) data = List.of(source);
                        else {
                            source.put("lines", List.of(Map.of("productionLineId", "10004", "itemId", "10006",
                                    "itemCode", "DEMO-KH-01", "color", "藏青", "po", "海外", "sizeName", "M",
                                    "orderQuantity", "15", "used", "5", "available", "10")));
                            data = source;
                        }
                    } else if (mps && path.endsWith("/executions")) {
                        // 分别给出单头和行键，上游生产行 10004 对应下游需要传递的制单行 10002。
                        data = List.of(Map.of("id", "10001", "number", "DEMO-MPS-01", "productionId", "10003",
                                "productionNo", "DEMO-MO-01", "lines", List.of(Map.of("id", "10002", "productionLineId", "10004",
                                        "itemId", "10006", "itemCode", "DEMO-KH-01", "color", "藏青", "sizeName", "M", "quantity", "10"))));
                    } else if (mps && path.endsWith("/operations")) {
                        data = List.of(Map.of("id", "10009", "operationName", "车缝", "price", "1.5"));
                    } else if (notice != null && path.endsWith("/options")) {
                        data = List.of(Map.of("value", "10003", "label", "DEMO-MO-01"));
                    } else if (path.endsWith("/page") || path.endsWith("/{id}")) {
                        // @JsonValue 的扁平业务模型不能从 Map 推断字段，用当前入口的授权目录补充返回结构。
                        var properties = (ObjectNode) deref(type).path("properties");
                        if (path.endsWith("/page")) {
                            // 保留分页总数与统计项的原始契约，仅展开单据列表项。
                            var list = (ObjectNode) deref(properties.path("data")).path("properties").path("list");
                            list.set("items", Json.mapper().valueToTree(documentContract(true)));
                            data = Map.of("total", 1, "list", List.of(businessDocument(true)));
                        } else {
                            // 详情只展示本单的明细列。
                            properties.set("data", Json.mapper().valueToTree(documentContract(true)));
                            data = businessDocument(true);
                        }
                    } else if (evidence) {
                        // 上传只返回受控元数据，通用存储键和下载地址不能出现在字段模型中。
                        ((ObjectNode) deref(type).path("properties")).set("data", Json.mapper().valueToTree(evidenceMetadata()));
                        models.remove("FileVO");
                        data = Map.of("id", "10008", "fileName", "receipt.png", "fileSize", 2048, "fileType", "png");
                    } else if (finance != null && path.contains("/matches")) {
                        // 单据状态与核销记录状态独立。
                        data = financeMatchExample();
                    } else if (sales && path.endsWith("/production")) {
                        data = List.of(Map.of("id", "10003", "orderNo", "DEMO-MO-01", "status", "APPROVED"));
                    } else if (sales && path.endsWith("/delivery")) {
                        var rows = stringRows("id", "documentId", "kind", "salesLineId", "quantity", "number", "status", "warehouseName", "date");
                        ((ObjectNode) deref(type).path("properties")).set("data", Json.mapper().valueToTree(rows));
                        data = List.of(Map.of("id", "10005", "documentId", "10004", "kind", "allocate",
                                "salesLineId", "10003", "quantity", "10", "number", "DEMO-PH-01", "status", "POSTED"));
                    } else if (sales && path.endsWith("/quotas")) {
                        data = List.of(Map.of("id", "10002", "skuId", "10003", "quantity", "10", "used", "2", "available", "8"));
                    } else if (sales && path.endsWith("/options")) {
                        data = List.of(Map.of("id", "10003", "label", "示例客户"));
                    } else if (finance != null && path.endsWith("/origins")) {
                        data = List.of(Map.of("sourceType", documentValue("sourceType"), "sourceId", documentValue("sourceId"),
                                "sourceLabel", finance.statement() ? "DEMO-001#1" : "DEMO-001", "sourceVersion", 2, "sourceAmount", "100.50", "sourceRemaining", "100.50"));
                    } else if (finance != null && path.endsWith("/subject")) {
                        data = Map.of("subjectId", "10005", "subjectName", "示例科目");
                    } else if (path.contains("/options/") || path.endsWith("/options")) {
                        if (stock == StockKind.salereturn) {
                            // 返回的是原销售行的定位键，不能将批次键当作来源行提交。
                            data = List.of(Map.of("value", "10004", "label", "DEMO-SALE-01#1 · 示例款 · 示例批次", "available", "10",
                                    "sourceLineName", "DEMO-SALE-01#1", "lotId", "10007", "price", "15.5"));
                        } else if (stock != null && stock.lot()) {
                            // 候选项的技术条件与盘点创建示例一致。
                            var option = new LinkedHashMap<String,Object>();
                            option.put("value", "10007");
                            option.put("label", "示例批次标签");
                            option.put("balance", "12");
                            option.put("available", "10");
                            if (stock.stocktake()) option.put("eventMark", "3");
                            data = List.of(option);
                        } else if (stock == StockKind.selfin) {
                            // 选项返回可见的生产维度，写入只接受报工主键和可录入列。
                            data = List.of(Map.of("value", "10003", "label", "DEMO-PROGRESS-01", "styleId", "10006",
                                    "styleName", "示例款", "po", "海外", "color", "藏青", "size", "M", "unit", "件", "available", "10"));
                        } else data = List.of(Map.of("value", "10003", "label", "示例档案"));
                    } else if (path.endsWith("/history")) {
                        data = List.of(Map.of("occurTime", "2026-12-25 10:00:00", "operation", "新建"));
                    } else if (path.endsWith("/import-columns")) {
                        data = List.of(Map.of("field", "groupKey", "title", "分组号"), Map.of("field", "date", "title", "开单日期"));
                    } else {
                        // 写入和状态动作返回单据主键，Excel 导入由下方统一覆盖为校验结果。
                        data = "10001";
                    }
                }
                if (schedule) data = scheduleResponse();
                if (cost && verb.equals("GET")) data = costResponse();
                if (track && verb.equals("GET")) {
                    // 列表与详情展示同一个订单。分行查询结果的 id 不用作详情主键。
                    var order = new LinkedHashMap<String, Object>(Map.of("id", "10003", "orderId", "10003", "orderNo", "DEMO-MO-01",
                            "quantity", "10", "issuedQty", "10", "stockInQty", "6", "pendingQty", "4", "completionRate", "60",
                            "completed", false, "ready", false));
                    // 排期草稿未审核时不进入进度汇总。
                    order.putAll(Map.of("scheduledQty", "10", "lastScheduledDate", "2027-01-05"));
                    if (path.endsWith("/page")) data = Map.of("total", 1, "list", List.of(order));
                    else {
                        // 款色码尚余四件，所需面料十二米尚缺两米。
                        order.put("lines", List.of(Map.of("id", "10004", "orderId", "10003", "itemCode", "DEMO-KH-01",
                                "color", "藏青", "size", "M", "quantity", "10", "pendingQty", "4", "stockInQty", "6",
                                "scheduledQty", "10", "lastScheduledDate", "2027-01-05")));
                        // 用料通过生产行主键关联上面的配码行，保留独立的用料行标识。
                        order.put("materials", List.of(Map.of("id", "10011", "productionLineId", "10004",
                                "itemCode", "DEMO-ML-01", "unitName", "米",
                                "plannedQty", "12", "suppliedQty", "10", "shortageQty", "2", "ready", false,
                                "usageName", "大身", "singleQty", "3")));
                        data = order;
                    }
                }
                if (ledger) {
                    // 季度应付余额按 100 + 50 - 20 计算。只展示当前授权对象与币种的汇总。
                    data = Map.of("total", 1, "list", List.of(Map.of("id", "10001", "quarter", "2026-Q4",
                            "partnerName", "示例供应商", "currencyCode", "CNY", "payable", true, "opening", "100",
                            "increase", "50", "decrease", "20", "net", "30", "closing", "130")));
                }
                if (progress && verb.equals("GET")) {
                    // 采购进度按单行展示，还欠 6，只有详情提供单据轨迹。
                    var row = new LinkedHashMap<String, Object>(Map.of("id", "10001", "orderId", "10002", "version", 2,
                            "revision", 0, "orderNo", "DEMO-PUR-01", "quantity", "10", "netQty", "4", "pendingQty", "6", "reviewed", false));
                    if (path.endsWith("/page")) data = Map.of("total", 1, "list", List.of(row));
                    else if (path.endsWith("/history")) data = List.of(Map.of("revision", 1, "action", "NOTE",
                            "remark2", "已联系供应商提前交货", "operationTime", "2026-12-25 10:00:00", "reviewed", false));
                    else {
                        row.put("traces", List.of(Map.of("id", "10003", "kind", "Inbound", "quantity", "4", "status", "POSTED")));
                        data = row;
                    }
                }
                if (workday) {
                    // 生成与更新返回影响行数，试算返回区间，日历查询按日期列出。
                    if (verb.equals("PUT")) data = 1;
                    else if (path.endsWith("/generations")) data = 31;
                    else if (path.endsWith("/estimates")) data = Map.of("startDate", "2027-01-04", "endDate", "2027-01-05");
                    else data = List.of(Map.of("id", "10001", "version", 1, "day", "2027-01-01", "kind", "WORK", "weekYear", 2026, "weekNo", 53));
                }
                if (report != null && verb.equals("GET")) data = reportExample(type);
                if (warningPreview) {
                    // 可用 2、在途 4、草稿 1，触及下限后补足至上限 20。
                    var preview = new LinkedHashMap<String, Object>(Map.of("id", "10006", "category", "面料", "itemId", "10005",
                            "itemCode", "DEMO-ML-01", "itemName", "示例面料", "warehouseName", "01 · 原料仓", "unit", "米"));
                    preview.putAll(Map.of("balance", "3", "reserved", "1", "available", "2", "lowerQuantity", "10", "upperQuantity", "20",
                            "draftQuantity", "1", "transitQuantity", "4", "suggestedQuantity", "13", "purchaseHistory", List.of(
                                    Map.of("id", "10008", "orderNo", "DEMO-CG-01", "status", "DRAFT", "quantity", "1"))));
                    data = preview;
                }
                if (path.equals("/openapi/order/material-plan/page")) {
                    // 示例保留生产单、配码行、BOM 三类来源，避免空行或将物料主键误作来源。
                    var line = Map.of("sourceOrderId", "10001", "sourceOrderNo", "DEMO-SC-01", "sourceOrderVersion", 1,
                            "sourceBomId", "10003", "sourceLineIds", List.of("10004"), "itemId", "10005",
                            "itemCode", "DEMO-ML-01", "unitName", "米", "plannedQty", "12", "purchaseClosed", false);
                    data = Map.of("pageNum", 1, "pageSize", 20, "total", 1, "pages", 1, "emptyFlag", false, "list", List.of(
                            Map.of("id", "10001", "orderNo", "DEMO-SC-01", "deliveryDate", "2027-01-15", "version", 1,
                                    "approvalRequired", true, "approved", false, "lines", List.of(line))));
                }
                if (warningPurchase) data = "10011";
                if (path.endsWith("-requisition/purchases")) data = List.of("10011");
                if (path.startsWith("/openapi/order/material-plan/") && verb.equals("PUT")) data = "10001";
                if (purchase && !warningPurchase && path.endsWith("/{id}")) {
                    // 物料加工和申购来源互斥，避免共享行模型生成同时携带两类来源的详情。
                    boolean fabric = path.contains("/fabric-purchase/");
                    data = Map.of("id", "10011", "version", 1, "orderNo", "DEMO-CG-02", "orderDate", "2026-12-28",
                            "deliveryDate", "2027-01-15", "partyId", "10002", "status", "DRAFT", "lines", List.of(Map.of(
                                    "id", "10012", "processingLineId", "10002", "processingNo", "DEMO-JG-01",
                                    "itemId", fabric ? "10005" : "10009", "unitName", fabric ? "米" : "个", "quantity", "2")));
                }
                if (task || pricing || plan || finished) {
                    if (pricing && (path.contains("/reviews/") || path.endsWith("/refresh-colors"))) {
                        data = null;
                    } else if (pricing && path.endsWith("/purchase-imports")) {
                        data = 1;
                    } else if (plan && path.endsWith("/copies")) {
                        data = List.of("10002");
                    } else if ((task || finished) && path.endsWith("/history")) {
                        data = List.of(Map.of("occurTime", "2026-12-28 10:00:00", "operation", "新建"));
                    } else if (plan && path.endsWith("/history")) {
                        data = List.of(Map.of("time", "2026-12-28 10:00:00", "action", "发布"));
                    } else if (task && path.contains("/batch/")) {
                        data = List.of("10001", "10002");
                    } else if (task && path.endsWith("/options")) {
                        data = List.of(Map.of("id", "10003", "orderNo", "DEMO-MO-01"));
                    } else if (pricing && path.endsWith("/parts") && verb.equals("GET")) {
                        data = List.of(Map.of("id", "10003", "kind", "OTHER", "name", "包装费", "price", "0.3"));
                    } else if (finished && path.endsWith("/paper")) {
                        data = List.of(Map.of("title", "检验单号", "values", List.of("DEMO-QA-01")));
                    } else if (pricing && path.endsWith("/history")) {
                        data = List.of(Map.of("materialId", "10005", "supplierId", "10002", "orderNo", "DEMO-CG-01",
                                "unitName", "米", "orderDate", "2026-12-28", "quantity", "13", "price", "22.8"));
                    } else if (plan && path.endsWith("/baselines")) {
                        data = List.of(Map.of("samplingLevel", "II", "qualityLevel", "2.5", "firstQty", 91,
                                "lastQty", 150, "sampleQty", 20, "acceptLimit", 1, "rejectLimit", 2));
                    } else if (verb.equals("GET")) {
                        // 主表和分页共享同一份授权后的示例。成品检验使用扁平 Map，单独展开。
                        if (finished) ((ObjectNode) deref(type).path("properties")).set("data", Json.mapper().valueToTree(finishedContract()));
                        var row = finished ? finishedExample(!path.endsWith("/preview")) : recordExample(true);
                        data = path.endsWith("/page") ? Map.of("pageNum", 1, "pageSize", config.pageSettings().defaultSize(),
                                "total", 1, "pages", 1, "emptyFlag", false, "list", List.of(row)) : row;
                    } else if (!path.contains("/row-fields/")) {
                        data = path.endsWith("/rechecks") ? "10008" : "10001";
                    }
                }
                if (month && path.endsWith("/options/warehouseId")) {
                    // 选仓示例的主键与查询和封账保持一致。
                    data = List.of(Map.of("value", "10005", "label", materialMonth ? "DEMO-WH-01 · 示例物料仓" : "DEMO-WH-01 · 示例成品仓"));
                }
                if (month && path.endsWith("/page")) {
                    // 月结复用库存台账的十进制字符串序列化，不能把数量声明为浮点数。
                    var page = deref(deref(type).path("properties").path("data"));
                    var fields = (ObjectNode) deref(page.path("properties").path("list").path("items")).path("properties");
                    for (String key : List.of("opening", "inbound", "outbound", "closing")) {
                        fields.set(key, Json.mapper().valueToTree(Map.of("type", "string")));
                    }
                    // version 为整仓版本。示例批次期末等于期初加入库减出库。
                    data = Map.of("version", 1, "month", "2026-11", "closed", false, "total", 1,
                            "list", List.of(Map.of("id", "10007", "batch", "LOT-01", "opening", "10",
                                    "inbound", "5", "outbound", "2", "closing", "13")));
                }
                if (sku && verb.equals("GET")) {
                    // 未建码的候选只有款号版本，已建码的规格才有自己的主键和版本。
                    var row = new LinkedHashMap<String, Object>(Map.of("itemId", "10006", "itemVersion", 2,
                            "itemColorId", "10007", "itemSizeId", "10008", "itemCode", "DEMO-KH-01", "colorName", "藏青", "sizeName", "M"));
                    row.put("subItemCode", "DEMO-SUB-01");
                    if (!path.endsWith("/barcode/candidates")) {
                        row.putAll(Map.of("id", "10001", "version", 1, "barcode", "DEMO-001", "disabledFlag", false));
                        if (path.contains("/barcode/")) row.put("barcodeApprovedFlag", false);
                    }
                    if (path.contains("/price/") && !path.endsWith("/candidates")) {
                        // 价格字段不出现在条码和待定价候选中。
                        row.putAll(Map.of("tagPrice", 120, "outPrice", 90, "costPrice", 60, "priceApprovedFlag", false));
                    }
                    // 详情返回单条，候选和列表均返回分页结果。
                    data = path.endsWith("/{id}") ? row : Map.of("pageNum", 1, "pageSize", config.pageSettings().defaultSize(),
                            "pages", 1, "total", 1, "emptyFlag", false, "list", List.of(row));
                }
                // 在外统计与仓内实存不可混用，按领料行演示退核后的结余。
                if (outside) data = outsideExample();
                if (warehouseRule && verb.equals("GET")) {
                    // 使用规则业务端的最小推荐返回示例，不泄露匹配到的规则信息。
                    if (path.endsWith("/recommendation") || path.endsWith("/options")) {
                        data = List.of(Map.of("value", "10005", "label", "DEMO-WH-01 · 示例成品仓"));
                    } else {
                        // 列表和详情使用同一档案字段组。
                        var rule = warehouseRuleExample(true);
                        rule.putAll(Map.of("disabledFlag", false, "warehouseName", "示例成品仓"));
                        data = path.endsWith("/page") ? Map.of("total", 1, "list", List.of(rule)) : rule;
                    }
                }
                if (customerPrice && verb.equals("GET")) data = customerPriceExample();
                if (path.endsWith("/transfer-preview")) {
                    // 预览按已审生产单许可字段返回，不生成下游单据。
                    data = Map.of("id", "10001", "version", 1, "orderNo", "DEMO-MO-01", "status", "APPROVED", "lines",
                            List.of(Map.of("id", "10002", "itemId", "10006", "itemName", "示例款", "po", "海外",
                                    "color", "藏青", "sizeName", "M", "quantity", 10)));
                }
                if (path.endsWith("/usage")) {
                    // 列名示例与展示字段一致，未获授权的数量、金额均不推算。
                    data = Map.of("total", 1, "columns", List.of("code", "date"), "list",
                            List.of(Map.of("id", "10002", "code", "DEMO-MO-01", "date", "2026-12-25")));
                }
                if (path.contains("/tech/") && !measureWorkbook() && !path.contains("/row-fields/")) {
                    // 审核和撤审均回传当前分组状态，费用示例与包装使用不同明细。
                    var row = path.contains("/fee/") ? Map.of("id", "10002", "name", "打样费", "price", 50)
                            : path.contains("/grade/") ? Map.of("id", "10002", "name", "胸围", "styleSize", "M", "measureUnit", "cm", "measureValue", "102")
                            : path.contains("/fill/") ? Map.of("id", "10002", "name", "前片", "styleSize", "M", "fillArea", "0.25", "fillRate", "80")
                            : path.contains("/box/") ? Map.of("name", "标准箱", "schemeName", "常规", "pieces", 10,
                                    "boxLength", "50", "boxWidth", "40", "boxHeight", "30")
                            : Map.of("id", "10002", "name", "套袋包装", "remark", "每袋一件");
                    data = Map.of("version", verb.equals("GET") ? 1 : 2, "approvedFlag", path.endsWith("/approve"), "rows", List.of(row));
                }
                if (sampleKind == SampleKind.loan && path.endsWith("/pieces")) {
                    data = Map.of("total", 1, "list", List.of(Map.of("pieceCode", "YO2612270000000001-1-1", "color", "藏青", "size", "M")));
                } else if (sampleKind == SampleKind.quote && (path.endsWith("/batches") || path.endsWith("/price-transfers"))) {
                    data = List.of("10001");
                } else if (sampleKind == SampleKind.schedule && path.endsWith("/plans")) {
                    data = List.of(Map.of("startDate", "2026-12-28", "endDate", "2026-12-28"));
                } else if (sampleKind == SampleKind.loan && path.endsWith("/returns") && verb.equals("GET")) {
                    // 返回归还记录，原单号和人员按借样单授权读取。
                    data = Map.of("total", 1, "list", List.of(Map.of("id", "10003", "lineId", "10002",
                            "returnQuantity", "1", "returnDate", "2026-12-25 10:00:00",
                            "rowExtensions", Map.of("ext_10005", List.of("完好")))));
                } else if (sampleKind != null && path.endsWith("/history")) {
                    data = List.of(Map.of("occurTime", "2026-12-29 10:00:00", "operation", "审核"));
                } else if(sampleKind!=null) {
                    if (path.endsWith("/page") || path.endsWith("/{id}")) {
                        // 按样衣单据白名单展开扁平响应用到的字段，不把 map 当成无结构对象。
                        var responseFields = (ObjectNode) deref(type).path("properties");
                        if (path.endsWith("/page")) {
                            var list = (ObjectNode) deref(responseFields.path("data")).path("properties").path("list");
                            list.set("items", Json.mapper().valueToTree(documentContract(true)));
                            data = Map.of("list", List.of(sampleDocument(true)), "total", 1);
                        } else {
                            responseFields.set("data", Json.mapper().valueToTree(documentContract(true)));
                            data = sampleDocument(true);
                        }
                    } else if(path.contains("/options/"))data=List.of(Map.of("id","10003","label","示例档案"));
                    else data="10001";
                }
                if(path.endsWith("/webhook-events"))data="ff3ab671-41af-4833-81c0-5a801c9c3332";
                if (path.endsWith("/row-fields/import")) {
                    boolean archive = path.startsWith("/openapi/customer/") || path.startsWith("/openapi/material/")
                            || path.startsWith("/openapi/product/item-route/");
                    data = Map.of("10002", Map.of(archive ? "ext_10003" : "ext_10004", List.of("A01")));
                }
                if (path.endsWith("/extensions") && (documentFields() || path.matches("/openapi/pageFields/(productItem|partnerSupplier|partnerFactory)/extensions"))) {
                    // 避免通用递归示例在深度限制下丢失 field，导致调用方无法区分单头和明细键。
                    var fields = new ArrayList<Map<String, Object>>();
                    fields.add(Map.of("create", true, "edit", true, "field", Map.of("code", "ext_10003",
                            "name", warehouseRuleFields() ? "规则标记" : "客户标记", "kind", "TEXT",
                            "anchor", "record", "searchable", true, "active", true)));
                    // 只演示当前模块已登记的分组，首组与本单工作簿的示例行使用相同字段键。
                    var sections = DetailColumn.sections(path.split("/")[3]);
                    String first = inspectionFields() ? "tests" : path.contains("/productItem/") ? "colors" : "lines";
                    var order = Comparator.comparing((String key) -> !key.equals(first)).thenComparing(Comparator.naturalOrder());
                    for (String key : sections.keySet().stream().sorted(order).toList()) {
                        String code = "ext_" + (10003 + fields.size());
                        String name = key.equals("lines") ? "车间标记" : key.equals("tests") ? "复测记录" : sections.get(key) + "标记";
                        fields.add(Map.of("create", true, "edit", true, "field", Map.of(
                                "code", code, "name", name, "kind", "TEXT",
                                "anchor", "rows." + key, "searchable", true, "active", true)));
                    }
                    data = Map.of("revision", 5, "buttons", List.of("列表·独立发送"), "fields", fields);
                }
                if (documentFields() && path.endsWith("/page")) {
                    // 预览界面的版本可以直接作为后续修改示例的并发控制值。
                    data = Map.of("total", 1, "rows", List.of(Map.of("id", "10001", "version", 1, "editable", true,
                            warehouseRuleFields() ? "label" : "code", warehouseRuleFields() ? "自制入库默认仓" : "DEMO-001", "extensions",
                            Map.of("ext_10003", List.of("样例")))));
                }
                boolean importing = result.getTypeName().contains("ExcelImportResultVO");
                if (importing) {
                    data = Map.of("status","SUCCESS","totalCount",1,"validCount",1,"invalidCount",0,"savedCount",1,
                            "rows",List.of(Map.of("rowNumber",2,"valid",true)));
                }
                if (result.getTypeName().endsWith("<java.lang.Void>")) data = null;
                if (kind != null && path.endsWith("/snapshot")) data = List.of(Map.of("materialId","10001","quantity","1.2","accessoryFlag","false"));
                if (kind != null && path.endsWith("/page")) data = Map.of("list", List.of(supplyRow()), "total", 1,
                        "pageNum", 1, "pageSize", config.pageSettings().defaultSize(), "pages", 1, "emptyFlag", false);
                if (kind != null && path.endsWith("/{id}")) data = supplyRow();
                if (kind != null && (path.endsWith("/batches") || path.endsWith("/deliveries") || batchTransition())) data = List.of("10001");
                if (kind == SupplyKind.AccessoryQuality && path.endsWith("/aql")) {
                    data = Map.of("aqlSample", 20, "aqlAc", 1, "aqlRe", 2);
                }
                if (kind != null && kind.inspection() && path.endsWith("/statistics")) {
                    // 辅料没有缸统计，不能将不可见字段补成零值。
                    var counts = new LinkedHashMap<String, Object>(Map.of("bizDate", "2026-12-28", "batches", 1,
                            "failedBatches", 0, "exemptBatches", 0, "testedItems", 1, "failedItems", 0));
                    if (kind == SupplyKind.FabricQuality) counts.put("dyeLots", 2);
                    data = List.of(counts);
                }
                if (kind != null && kind.delivery() && path.endsWith("/delivery-lots")) {
                    data = List.of(Map.of("value", "10002", "label", "示例到货批次", "batch", "A1", "remaining", "10"));
                }
                if (kind != null && path.endsWith("/inspection-sources")) {
                    data = List.of(Map.of("value", "10001", "label", "示例收货批次", "remaining", "10", "exempt", false));
                }
                if (kind != null && (path.endsWith("/inspections") || path.endsWith("/links"))) {
                    // 反查展示检验结果，已选检验单的关联查询展示原收货单。
                    String linked = path.endsWith("/inspections") ? kind.name() : kind.quality() ? "Receipt" : "FabricQuality";
                    data = List.of(Map.of("id", "10002", "kind", linked, "number", "DEMO-001", "status", "APPROVED", "quantity", "10"));
                }
                if (kind != null && (kind.verifyExtensions() || kind == SupplyKind.Subject)
                        && (path.endsWith("/{id}") || path.endsWith("/page"))) {
                    // 供应链单据使用 Map 按权限裁剪。仅当前响应展开可选业务键，派生字段不能进入输入模型。
                    var fields = new LinkedHashMap<String, Object>();
                    kind.inputs.forEach(key -> fields.put(key, Map.of("type", "string")));
                    // 来源标签、审计信息和计算结果均须视授权返回。
                    var derived = new ArrayList<>(List.of("id", "number", "status", "createTime", "updateTime"));
                    if (kind.inspection() || kind.delivery()) derived.add("purchaseIdLabel");
                    // 报工和验收继承制单行，退料继承制单头。键和标签均由后端按来源授权裁剪。
                    if (kind.mpsExecution()) derived.addAll(List.of("mpsLineId", "mpsLineIdLabel"));
                    if (kind == SupplyKind.Issue || kind == SupplyKind.Extra || kind == SupplyKind.Refund) {
                        derived.addAll(List.of("mpsId", "mpsIdLabel"));
                    }
                    if (kind == SupplyKind.FabricQuality) derived.add("countNumber");
                    if (kind == SupplyKind.Schedule) fields.put("scheduleLocked", Map.of("type", "boolean", "readOnly", true));
                    if (kind.inspection()) derived.addAll(List.of("sourceIdLabel", "inspectorIdLabel", "qualityCustomerIdLabel",
                            "qualityPlanId", "qualityPlanName", "qualityRequirement", "qualityTolerance", "qualityDate",
                            "purchaseId", "unit", "spec", "color", "batch", "accepted", "result"));
                    if (kind == SupplyKind.AccessoryQuality) derived.addAll(List.of("aqlSample", "aqlAc", "aqlRe", "aqlResult"));
                    for (var key : derived) {
                        fields.put(key, Map.of("type", "string", "readOnly", true));
                    }
                    fields.put("version", Map.of("type", "integer"));
                    if (kind.inspection() && path.endsWith("/{id}")) {
                        // 文件管理仅返回预览所需的文件标识、名称、类型及短时 URL。
                        fields.put("defectFiles", Map.of("type", "array", "readOnly", true,
                                "items", Map.of("type", "object", "properties", Map.of(
                                        "id", Map.of("type", "string"), "fileName", Map.of("type", "string"),
                                        "fileType", Map.of("type", "string"), "fileUrl", Map.of("type", "string")))));
                    }
                    // 列表和详情保留一致的业务结构，分页另含总数。
                    var item = Map.of("type", "object", "properties", fields);
                    var responseFields = (ObjectNode) deref(type).path("properties");
                    responseFields.set("data", Json.mapper().valueToTree(path.endsWith("/{id}") ? item : supplyPage(item)));
                }
                if (kind != null && path.endsWith("/inventory")) {
                    // 库存只公开允许的台账字段，不沿用入库单的采购来源和状态。
                    var fields = new LinkedHashMap<String,Object>();
                    for (var key : List.of("id", "materialId", "materialIdLabel", "batch", "spec", "color", "unit",
                            "warehouseId", "warehouseIdLabel", "binId", "binIdLabel", "balance", "available")) {
                        fields.put(key, Map.of("type", "string", "readOnly", true));
                    }
                    fields.put("movements", Map.of("type", "array", "items", Map.of("type", "object"), "readOnly", true));
                    var responseFields = (ObjectNode) deref(type).path("properties");
                    responseFields.set("data", Json.mapper().valueToTree(supplyPage(Map.of("type", "object", "properties", fields))));
                    data = Map.of("list", List.of(), "total", 0, "pageNum", 1,
                            "pageSize", config.pageSettings().defaultSize(), "pages", 0, "emptyFlag", true);
                }
                Map<String,Object> response = new LinkedHashMap<>();
                response.put("code",0);
                response.put("ok",true);
                response.put("msg","操作成功");
                if (path.endsWith("/print-preview")) {
                    var cell = Map.of("label", "编号", "value", "DEMO-01");
                    data = Map.of("title", binding.route().group(), "documents", List.of(
                            Map.of("fields", List.of(cell), "sections", List.of())));
                }
                if (examples.containsKey("data") && !result.getTypeName().endsWith("<java.lang.Void>")) {
                    // 分页示例沿用当前公司的可用条数。
                    data = examples.get("data");
                    if (data instanceof Map<?, ?> item && item.containsKey("pageSize")) {
                        var page = new LinkedHashMap<Object, Object>(item);
                        page.put("pageSize", config.pageSettings().defaultSize());
                        data = page;
                    }
                }
                // 空响应操作不得复用同路径查询示例。
                response.put("data", result.getTypeName().endsWith("<java.lang.Void>") ? null : data);
                response.put("dataType",1);
                // 停用直接启停后，按实际业务响应说明如何迁移，不能告诉应用该入口仍能改状态。
                if (Boolean.TRUE.equals(op.get("deprecated"))) {
                    response.put("ok", false);
                    response.put("code", UserErrorCode.PARAM_ERROR.getCode());
                    response.put("msg", "启停须通过收款账户变更复核");
                }
                op.put("x-response-example",response);
                responses.put("200",Map.of("description",Boolean.TRUE.equals(op.get("deprecated"))
                        ? "原启停入口只返回业务错误，须改用收款账户变更。" : importing
                        ? "导入成功需同时满足 ok=true、code=0 和 data.status=SUCCESS。VALIDATION_FAILED 表示整批未保存，请修正后使用新请求号。"
                        : "业务成功需同时满足 ok=true、code=0。字段按实际权限返回。",
                        "content",Map.of("application/json",Map.of("schema",type,"example",response))));
            }
            Map.of("400","REQUEST_ID_REQUIRED","401","INVALID_APP","403","ENDPOINT_DENIED",
                    "409","DUPLICATE_REQUEST","429","RATE_LIMIT").forEach((status,msg) ->
                    responses.put(status,Map.of("description",msg,"content",Map.of("application/json",
                            Map.of("example",Map.of("ok",false,"code",Integer.parseInt(status),"msg",msg))))));
            op.put("responses",responses);
        }

        /**
         * 执行流程：流水查询展示同一领料行的逐笔变动 -> 列表查询返回一致的累计余额及可用量。
         * @return 合成领料与退核结果示例，不读取真实账本
         */
        private Object outsideExample() {
            if (path.endsWith("/events")) {
                // 领出 20 米、退回 2 米、核销 10.5 米（含损耗），在外剩余 7.5 米。
                return Map.of("total", 3, "list", List.of(
                        Map.of("id", "10013", "eventTime", "2026-12-25 11:00:00", "actionName", "核销过账",
                                "number", "DEMO-CONSUME-01", "delta", "-10.5", "lossQuantity", "0.5", "runningBalance", "7.5"),
                        Map.of("id", "10012", "eventTime", "2026-12-25 10:00:00", "actionName", "退料过账",
                                "number", "DEMO-REFUND-01", "delta", "-2", "runningBalance", "18"),
                        Map.of("id", "10011", "eventTime", "2026-12-25 09:00:00", "actionName", "领料过账",
                                "number", "DEMO-PICK-01", "delta", "20", "runningBalance", "20")));
            }
            // 暂存的退核单另占 1 米，仅影响可用量，不计入流水。
            var row = new LinkedHashMap<String, Object>();
            row.putAll(Map.of("id", "10004", "documentId", "10003", "number", "DEMO-PICK-01", "kind", "fabricpick",
                    "date", "2026-12-25", "factoryName", "示例工厂", "warehouseName", "示例面料仓", "materialName", "DEMO-ML-01 · 示例面料"));
            // 核销的损耗单列，余额已经扣除，不可再次扣除。
            row.putAll(Map.of("unit", "米", "quantity", "20", "returned", "2", "consumed", "10", "lossQuantity", "0.5",
                    "balance", "7.5", "reserved", "1", "available", "6.5"));
            return Map.of("total", 1, "list", List.of(row));
        }

        /**
         * 执行流程：按报表限定字段 -> 为实际字符串序列化的数量声明类型 -> 生成可核算的分页示例。
         * @param type 接口响应结构，模型限当前文档使用
         * @return 仓库选项、报表或流水
         */
        private Object reportExample(JsonNode type) {
            if (path.endsWith("/options/warehouseId")) return List.of(Map.of("value", "10005", "label", "DEMO-WH-01 · 示例仓"));
            // 多种报表共用 VO，按当前报表字段白名单覆盖该文档内的列表项。
            boolean events = path.endsWith("/events");
            var fields = new LinkedHashMap<String,Object>();
            fields.put("id", Map.of("type", "string", "description", events ? "流水主键" : "批次主键或汇总行键"));
            for (String name : events ? report.eventFields : report.columns) fields.put(name, Map.of("type", "string"));
            if (!events) fields.put("extensions", Map.of("type", "object", "additionalProperties", Map.of("type", "string")));
            var data = deref(deref(type).path("properties").path("data"));
            var list = (ObjectNode) data.path("properties").path("list");
            var item = (ObjectNode) deref(list.path("items"));
            item.set("properties", Json.mapper().valueToTree(fields));
            if (events) {
                return Map.of("total", 1, "list", List.of(Map.of("id", "10008", "eventTime", "2026-12-25 10:00:00",
                        "actionName", "库存出库", "delta", "-2", "runningBalance", "12")));
            }
            // 汇总与批次 id 刻意使用不同示例，避免把分组标识直接拿去请求流水。
            var row = new LinkedHashMap<String,Object>();
            row.put("id", report == StockReportKind.finished ? "10007" : "10006");
            row.put("warehouseName", "示例仓");
            row.put("category", "成品");
            row.put("itemCode", "DEMO-KH-01");
            row.put("itemName", "示例款");
            row.put("unit", "件");
            if (report == StockReportKind.report) {
                row.putAll(Map.of("opening", "4", "inbound", "10", "outbound", "2", "closing", "12"));
            } else {
                row.putAll(Map.of("balance", "12", "reserved", "2", "available", "10"));
                if (report == StockReportKind.finished) row.putAll(Map.of("batch", "LOT-01", "ageDays", "3"));
                if (report == StockReportKind.warning) row.putAll(Map.of("lowerQuantity", "15", "upperQuantity", "60", "warningStatus", "低于下限"));
            }
            return Map.of("total", 1, "list", List.of(row));
        }

        /**
         * 执行流程：区分客户、规格和单价来源 -> 按当前查询返回单价或价格记录。
         * @return 对应接口的实际响应字段示例
         */
        private Object customerPriceExample() {
            if (path.endsWith("/options")) return List.of(Map.of("customerId", "10003", "customerName", "示例客户"));
            if (path.endsWith("/quote")) return Map.of("skuId", "10002", "skuVersion", 1, "price", 120, "source", "customer");
            // 选择规格时不返回不存在的价格版本。
            var row = new LinkedHashMap<String, Object>(Map.of("skuId", "10002", "skuVersion", 1, "itemId", "10006", "itemCode", "DEMO-KH-01",
                    "colorName", "藏青", "sizeName", "M"));
            if (!path.endsWith("/sku/page")) {
                row.putAll(Map.of("id", "10001", "version", 1, "customerId", "10003", "customerName", "示例客户",
                        "price", 120, "effectiveFrom", "2026-12-01", "approvedFlag", true));
            }
            return path.endsWith("/{id}") ? row : Map.of("pageNum", 1, "pageSize", config.pageSettings().defaultSize(),
                    "total", 1, "pages", 1, "emptyFlag", false, "list", List.of(row));
        }

        /**
         * 执行流程：区分候选和双向历史 -> 按应收或应付方向选对端 -> 展示双方版本与独立核销状态。
         * @return 当前财务操作的 data 示例
         */
        private Object financeMatchExample() {
            if (!verb.equals("GET")) return "10003";
            // 以当前单据为一端，另一端选择同方向的有效对账单。
            var source = finance.matchSource() ? finance : finance.payable ? FinanceKind.payableexpense : FinanceKind.advance;
            var target = finance.matchSource() ? finance.payable ? FinanceKind.payableadjust : FinanceKind.receivableadjust : finance;
            // 核销记录主键和版本仅在记录实际生成后可用。
            var row = new LinkedHashMap<String, Object>(Map.of(
                    "sourceId", finance.matchSource() ? "10001" : "10002", "sourceKind", source.name(), "sourceVersion", 3,
                    "targetId", finance.matchSource() ? "10002" : "10001", "targetKind", target.name(), "targetVersion", 2,
                    "sourceRemaining", "75.00", "remaining", "75.00"));
            if (path.endsWith("/candidates")) return List.of(row);
            row.putAll(Map.of("id", "10003", "version", 1, "status", "DRAFT", "amount", "25.00"));
            return Map.of("version", finance.matchSource() ? 3 : 2, "remaining", "75.00", "list", List.of(row));
        }

        /** @return 异常费用凭据上传及单据详情共用的四项安全元数据 */
        private Map<String, Object> evidenceMetadata() {
            var text = Map.of("type", "string");
            return Map.of("type", "object", "properties", Map.of("id", text, "fileName", text,
                    "fileSize", Map.of("type", "integer", "format", "int32"), "fileType", text));
        }

        /** 将业务行模型嵌入统一分页响应，列表与库存使用相同计数和空页语义。 */
        private Object supplyPage(Object row) {
            var count = Map.of("type", "integer");
            return Map.of("type", "object", "properties", Map.of("pageNum", count, "pageSize", count, "pages", count,
                    "emptyFlag", Map.of("type", "boolean"), "total", count, "list", Map.of("type", "array", "items", row)));
        }

        private Object supplyRow() {
            Map<String,Object> row = new LinkedHashMap<>();
            row.put("id","10001");
            row.put("version",1);
            row.put("status","DRAFT");
            for (String key : kind.required) row.put(key,text(key));
            // 制单仅作为可选来源，返回键与制单执行选项示例相同。
            if (kind.mpsExecution()) row.putAll(Map.of("mpsLineId", "10002", "mpsLineIdLabel", "DEMO-MPS-01"));
            if (kind == SupplyKind.Schedule) row.put("scheduleLocked", false);
            if (kind == SupplyKind.Issue || kind == SupplyKind.Extra || kind == SupplyKind.Refund) {
                row.putAll(Map.of("mpsId", "10001", "mpsIdLabel", "DEMO-MPS-01"));
            }
            // 与写入示例对应，全检十件均合格，合格数和结果只出现在响应。
            if (kind.inspection()) {
                row.putAll(Map.of("accepted", "10", "result", "合格", "sourceType", InspectionSource.RECEIPT.name()));
                if (path.endsWith("/{id}")) {
                    // 理化明细的既有行键与动态列工作簿使用同一个示例主键。
                    var test = Json.mapper().createObjectNode().put("id", "10002").put("testName", "缩水率").put("testUnit", "%")
                            .put("testMin", "-3").put("testMax", "3").put("testValue", "1.2").put("testResult", "合格");
                    row.put("tests", Json.mapper().createArrayNode().add(test).toString());
                }
            }
            return row;
        }

        private boolean required(JsonNode model,String key) {
            for (JsonNode item : model.path("required")) if (key.equals(item.asText())) return true;
            return false;
        }

        /** 仅使用模型信息和合成值，限制循环引用和可选子表深度，完整字段在 schemas 中保留。 */
        private Object sample(JsonNode ref,String name,int depth,boolean output) {
            JsonNode node = deref(ref);
            if (depth > 7) return Map.of();
            if ("pageSize".equals(name)) return config.pageSettings().defaultSize();
            if (node.has("enum") && !node.get("enum").isEmpty()) return node.get("enum").get(0);
            if (node.has("example") && node.get("example").isValueNode()) return node.get("example");
            return switch (node.path("type").asText()) {
                case "array" -> List.of(sample(node.path("items"),name.replaceFirst("s$",""),depth+1,output));
                case "object" -> {
                    Map<String,Object> value = new LinkedHashMap<>();
                    var properties = node.path("properties");
                    properties.fields().forEachRemaining(e -> {
                        String key = e.getKey();
                        boolean essential = required(node,key) || Set.of("id","name","code","version","list","total","lines","items","rows","data","rowNumber").contains(key);
                        if (!essential && (value.size() >= (output ? 6 : 4) || depth > 3 || e.getValue().has("$ref"))) return;
                        if (!output && !essential && (e.getValue().path("type").asText().equals("array") || key.endsWith("Id"))) return;
                        value.put(key,sample(e.getValue(),key,depth+1,output));
                    });
                    yield value;
                }
                case "integer","number" -> {
                    if ("rowNumber".equals(name)) yield 2;
                    if (name.equals("id") || name.endsWith("Id")) yield "10001";
                    yield Math.max(1,node.path("minimum").asInt(1));
                }
                case "boolean" -> !name.equals("baseFlag") && !name.equals("emptyFlag") && !name.equals("autoCode");
                default -> text(name);
            };
        }

        private String text(String key) {
            if (key.equals("id") || key.endsWith("Id") || key.equals("data")) return "10001";
            if (key.endsWith("Date") || key.equals("date")) return "2026-12-25";
            if (key.endsWith("Time")) return "2026-12-25 09:00:00";
            if (key.toLowerCase(Locale.ROOT).contains("code")) return "DEMO-01";
            return switch (key) {
                case "amount","price","capacity","quantity","ratio","rate" -> "10";
                case "rejected" -> "0";
                case "inspectionType" -> InspectionType.FULL.name();
                case "status" -> "DRAFT";
                case "direction" -> path.endsWith("/position") || path.contains("/category/order") ? "up" : "UP";
                case "covenantType" -> "面料采购单";
                case "batch" -> "LOT-01";
                case "demand" -> "<需求选项值>";
                default -> "示例";
            };
        }
    }
}

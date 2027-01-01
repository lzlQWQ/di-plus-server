package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.WarehouseUsage;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationExcelVO;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.externalrecord.service.ExternalRecordModule;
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
import com.diluxue.diplus.boot.module.business.supply.constant.InboundMode;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionSource;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionType;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.boot.module.system.design.PageModule;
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
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** 每次只解析选中的处理方法，按真实的参数绑定位置、DTO 和返回泛型生成可独立导入的文档。 */
@Service
@RequiredArgsConstructor
public class OpenSpecification {
    private static final Pattern REPEATED_PERIODS = Pattern.compile("。{2,}");

    /** 四种入库共用 StockSkuCatalog，只有明细可选规格才发布此说明。 */
    private static final String RECEIPT_SKU_OPTIONS = "skuId 的 parent 传款号主键，缺少款号时返回空列表。"
            + "需有本单明细、款号、颜色、尺码及规格查看权、product:item:query 和 product:barcode:query，并可查看款号、款名、款色、款码、货品规格及条码档案的款号和色码关联字段。"
            + "在授权款号及品牌范围内只查同款启用组合。keyword 支持完整款号或可见标签中的文字，主条码和外部码分别按 productBarcode.barcode 和 productBarcode.externalBarcode 查看权参与检索和展示。"
            + "完整编码优先匹配，保留前导零，筛选后最多返回 100 条。value 是规格主键字符串，label 含可见编码，skuName 为原规格名，color、size 为颜色和尺码。";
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
        /** 开发单、临时面料及其按行办理，共用控制器但不共用写入模型。 */
        private final boolean development;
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
        /** 外部已办资源独立于原生页面字段，账户回执还限定标题及说明。 */
        private final ExternalRecordModule externalRecord;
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
            externalRecord = path.startsWith("/openapi/external-record/") ? OpenRoutes.externalModule(path.split("/")[3]) : null;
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
            development = path.equals("/openapi/material/development") || path.startsWith("/openapi/material/development/");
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
            op.put("description", op.get("description") + (route.isArchiveSync()
                    ? "。仅限应用自己的账号调用，禁止代办。写入另验每项业务操作的接口与字段授权。"
                    : "。指定代办人须已获应用授权，否则返回 403 DELEGATE_DENIED。"));
            if (path.startsWith("/openapi/annual/") || path.startsWith("/openapi/pageFields/annual")) {
                op.put("description", op.get("description")
                        + "。年度企划和企划分配分别按建档人、部门控制。年度与系列等选项另验 GET /openapi/product/item/options，"
                        + "中小类另验 GET /openapi/product/category/list。分配必须授权 GET /openapi/annual/plan/{id}，"
                        + "每行一个款式，选择 quotaId、designerId 并填写 itemName，新增须携带已审企划的 planVersion。"
                        + "设计师受 system:user:query、systemUser.realName 和员工范围约束。每批一至五十行。"
                        + "已有行以 id 保留，明确删除用 removedIds，清空可选数值用 clearKeys。"
                        + "审核和生成须重新核对来源。生成以整批 lineIds 为准，另验 POST /openapi/product/item、"
                        + "GET /openapi/product/item/{id}、设计款及实际写入字段权限。");
                // 仅保存已有单据且提交工作簿变动时增加导入授权，普通修改沿用原权限。
                if (verb.equals("PUT") && (path.equals("/openapi/annual/plan") || path.equals("/openapi/annual/allocation"))) {
                    op.put("description", op.get("description") + "工作簿更新示例假定原单只有一行。提交完整保留行清单，"
                            + "有导入变动的旧行携带 id 和 rowExtensions，单头传确认时工作簿的页面版本 rowImportRevision。"
                            + "另验 POST " + path + "/{id}/row-fields/import 的应用和执行人权限。"
                            + "纯手工修改省略该标记。记录或页面换版后重新读取并导入。");
                }
                // 预览返回的是行补丁，不从回执猜测页面版本。
                if (verb.equals("POST") && path.endsWith("/row-fields/import")) {
                    op.put("description", op.get("description") + "确认时用同一文件再次预览，行键、列值和清空指令一致后再合并。"
                            + "保存实际导入变动时，rowImportRevision 取自确认工作簿的“页面版本”，version 取自“记录版本”。");
                }
            }
            if (path.startsWith("/openapi/srm/") || path.startsWith("/openapi/pageFields/srm")
                    || path.startsWith("/openapi/partner/") && path.endsWith("/plaintext")) {
                op.put("description", op.get("description") + supplierNotes());
            }
            if (path.equals("/openapi/material/technique") || path.startsWith("/openapi/material/technique/")
                    || path.startsWith("/openapi/pageFields/materialTechnique/")) {
                // 同一目录分层返回，应用通过原档接口校验所选主级。
                op.put("description", op.get("description")
                        + "。面料工艺目录的 kind 取 TYPE、EFFECT、INGREDIENT、ELASTIC 或 CUSTOM。"
                        + "不传 parentId 时分页和导出仅返回主级，传主级真实键时仅返回其二级。"
                        + "二级操作、查询及扩展来源须另有 GET /openapi/material/technique/{id}、上级目录、类别和名称查看权，两级均须在范围内。"
                        + "新增二级同时传 parentId、parentVersion 和与上级相同的 kind。编码按类别及上级唯一。"
                        + "修改和删除须传 id 与原 version，不能更换类别或上级，有明细不能删除主级。");
            }
            if (path.equals("/openapi/material/gallery") || path.startsWith("/openapi/material/gallery/")
                    || path.equals("/openapi/material/gallery-category") || path.startsWith("/openapi/material/gallery-category/")
                    || path.startsWith("/openapi/pageFields/materialGallery/") || path.startsWith("/openapi/pageFields/materialGalleryCategory/")) {
                // 公开说明所有原件、状态和分类来源约束，文档本身不授予操作权。
                op.put("description", op.get("description")
                        + "。材质分类与材质图册独立授权。分类用 parentId、parentVersion 关联上级，编码缺省由系统生成。"
                        + "材质用 categoryId、categoryVersion 选择分类。名称可重复，必须按真实主键与版本办理。"
                        + "分类来源需 GET /openapi/material/gallery-category/{id}、分类编码、名称和记录范围。"
                        + "修改和删除传 id、原 version。更换分类另核移类操作。草稿 DRAFT 可编辑，审核后 APPROVED 需先撤销审核。"
                        + "上传 JPG、PNG 或 XLS、XLSX 需 support:file:upload、图片字段查看和对应新增或编辑权。picture 输入本人同一应用、同用途的暂存键，"
                        + "查询仅返回是否有原件及 pictureType，读取原件另核原档详情与版本。替换需先按原档和版本上传。"
                        + "未绑定附件可按上传目标丢弃。Excel 静态文字预览还需同一应用的原档 detail 和原件 picture 路径。"
                        + "预览不求值，truncated=true 时请按权限另行下载原件。");
            }
            if (path.equals("/openapi/material/process") || path.startsWith("/openapi/material/process/")
                    || path.startsWith("/openapi/pageFields/materialProcess/")) {
                op.put("description", op.get("description")
                        + " 面料加工工序按 ownerKind 区分 DEVELOPMENT 开发单与 FABRIC 正式面料。"
                        + "每种原档最多一个有效工序档案，原档与工序分别核实版本、查询权限及范围。"
                        + "来源工序、面辅料、款号、供应商和加工厂分别需要来源详情路径和实际业务权限。"
                        + "先保存头表，再以 newSteps 新增工序，回读工序行主键后在 newMaterials 或 newCrafts 给出 stepId。"
                        + "原行只按 id 提交修改项，删除项分别使用 deletedSteps、deletedMaterials、deletedCrafts。"
                        + "各组扩展通过 rowExtensions 提交。按比例录入的每道工序有原料时合计须为 100%。"
                        + "同步仅接受已审核开发工序，目标新建需新增权，替换需修改权、replace=true、目标草稿主键和版本。"
                        + "需另有 GET /openapi/material/process/{id}，不会改写受限列或已审核档案。");
            }
            if (List.of("/openapi/dispatch/jobs/page", "/openapi/dispatch/jobs/{id}", "/openapi/dispatch/jobs/handover",
                    "/openapi/dispatch/jobs/receipt", "/openapi/dispatch/jobs/reversal").contains(path)) {
                // 未登记来源的旧单按原权限读取。调用附加资料时按真实来源路径约束字段。
                op.put("description", op.get("description")
                        + " 交接送出可登记 sendTeamId、receiveTeamId，须分别匹配送出和接收员工的在用生产班组。"
                        + "warehouseId 可在送出或首次签收且未登记仓位时填写，locationId 必须属于该仓库。"
                        + "只记录交接地点，不增减库存。后续签收不可更换，冲销送出才释放。"
                        + "班组需 GET /openapi/business/personnel/employees/{id} 和 GET /openapi/business/personnel/teams/{id}。"
                        + "仓库需 GET /openapi/basic/warehouse/tree，库位另需 GET /openapi/basic/location/page。"
                        + "读取列表和详情可传 handoverDetails=true 并授予以上四个查询路径。省略时不附带交接关联。"
                        + "签收与冲销复核已登记来源的实际授权及范围，普通无班组无仓位交接沿用原路径。");
            }
            if (path.startsWith("/openapi/workpay/hours") || path.startsWith("/openapi/pageFields/workHours")) {
                op.put("description", op.get("description")
                        + " 计时工单的 employeeId 必须是实际业务员工。必需 GET /openapi/business/personnel/employees/options。"
                        + "提交计时日期 workDate 和单价 price，任选同日的 startTime、endTime 两项或 manualHours。"
                        + "正班 regularHours 与加班 overtimeHours 可同时省略。录入时两项均须非负且相加等于总小时，最多八位小数。"
                        + "编辑分项时同时提交两项，以双空值清除。历史无分项不推算。计价仍为总小时乘单价。"
                        + "独立事项填写 taskName。生产计时另填 quantity，选择 planId 加 operationId 或已签收的 dispatchId。"
                        + "关联需 GET /openapi/cutting/plan/{id}、GET /openapi/mps/order/{id} 和 GET /openapi/process/operation/options，"
                        + "派工另需 GET /openapi/dispatch/jobs/{id} 和 GET /openapi/cutting/plan/tickets。"
                        + "DRAFT 草稿审核为 APPROVED，经财核变为 FINANCED。逆向先释放工资，再撤销财核、撤审，草稿可作废为 VOID。"
                        + "payable 必传 employeeId 和 month，另验工资查询权和工单转入权，仅返回未占用财核单。");
            }
            if (path.startsWith("/openapi/workpay/sheet")) {
                op.put("description", op.get("description")
                        + " 工资来源 TIMED 表示独立计时工单，须另授权 GET /openapi/workpay/hours/{id} 和 workpay:hours:pay。"
                        + "新行传 kind=TIMED、sourceId 和 sourceVersion，工时、单价、金额均由财核工单带入。"
                        + "同一员工同一月份不能混用手填 HOURS 和 TIMED，作废后释放占用，月结前应处理全部当月有效工单。");
            }
            if (path.startsWith("/openapi/workstation/") || path.startsWith("/openapi/pageFields/workstation")) {
                // 同一接口的人员和机台来源不同，按实际单据分别校验授权。
                op.put("description", op.get("description")
                        + "。设备组及机台的 status 取 ENABLED 或 DISABLED，改状态另验启停权。机台须传 parentId 和 parentVersion。"
                        + "设备组详情须授权 GET /openapi/workstation/equipment/{id}。"
                        + "方案按 PERSON 人员或 MACHINE 机台建档，绑定 teamId 或 groupId。"
                        + "新增或修改传制单版本 mpsVersion，stepId 始终是制单工序行主键。保留行仅传 id 和可改内容，撤行另传 removedIds。"
                        + "需对应制单、工序、班组、员工或设备的接口、字段和范围，借调另验借调权。"
                        + "复制须先核对已审来源和另一制单，按唯一工序匹配。派工须同工票制单、同工序行、同人员并另授 POST /openapi/dispatch/jobs。"
                        + "选项 source 取 ORDER、GROUP、TEAM、MACHINE 或 EMPLOYEE，后两者需传 ownerId。"
                        + "预览 append=true 需修改权，同归属目标草稿仅追加新分配，PUT copies 要保留目标全部原行。"
                        + "新建复制需新增权。skipBorrowed=true 排除原借调行。追溯需另授 GET /openapi/dispatch/jobs/{id}。");
            }
            if (path.equals("/openapi/personnel/grade") || path.startsWith("/openapi/personnel/grade/")
                || path.startsWith("/openapi/pageFields/personnelGrade/")) {
            // 最低薪资总要检查独立操作、字段与应用路由。候选不携带金额。
            op.put("description", op.get("description")
                    + "。职务等级按建档部门和创建人范围控制。编码唯一，名称必填。编制只记录人数，不扣减名额。"
                    + "新增默认启用，更新、启停与删除提交原 id 和 version。启停另核 enabled 修改权。有关联历史不可删除。"
                    + "最低薪资非负，最多两位小数。读取、筛选、排序、写入及导出金额须有 personnel:grade:salary、"
                    + "字段 salary 查看和 GET /openapi/personnel/grade/{id}/salary 授权。新增与修改另核对应字段编辑权。"
                    + "选项仅返回启用档案的主键与编码、名称。动态字段随主档按版本提交，示例金额仅供有权调用者参考。");
        }
        if (path.startsWith("/openapi/business/personnel/employees/") && path.contains("/grades")) {
            // 查询和变更均要求两类来源可访问，历史失权不允许漏行或推断。
            op.put("description", op.get("description")
                    + "。先授 GET /openapi/business/personnel/employees/{id}、GET /openapi/business/personnel/employees/{id}/grades"
                    + " 及 GET /openapi/personnel/grade/{id}。须能查看员工姓名、gradeAssignments、gradeId、gradeDate，"
                    + "并核等级编码、名称、启用状态与双方记录范围。关联另授 GET /openapi/personnel/grade/options。"
                    + "写入核对员工版本、入离职日、关联分组、职务等级和生效日修改权。关联使用当前启用档版本，解除使用当前关联的快照版本。"
                    + "生效日不能早于上次变更或晚于今天。变更历史按员工版本倒序，首行 assigned 为真时才有有效关联。"
                    + "查看最低薪资还须 gradeSalary、personnelGrade.salary 查看权、personnel:grade:salary 和"
                    + " GET /openapi/personnel/grade/{id}/salary。原等级文字、工资和部门不变，解除动作保留原历史。");
        }
        if (path.equals("/openapi/process/incoming") || path.startsWith("/openapi/process/incoming/")
                    || path.startsWith("/openapi/pageFields/processIncoming/")) {
                // 原档、来料单和本厂外发工序分别授权，独立履行状态和版本校验。
                op.put("description", op.get("description")
                        + "。来料加工工序独立建档，编码唯一。新增默认启用，修改、启停与删除必须传原 id、version。"
                        + "启停另授 process:incoming:availability，停用不改变原单。有效来料仍有引用时不能删除。"
                        + "可选项仅返回当前范围内的启用档案，须能查看编码、名称与启用状态。");
            }
            if (path.equals("/openapi/stock/incoming") || path.startsWith("/openapi/stock/incoming/")) {
                // 按板下游和结算只允许沿用原工序，旧单无关联时不补写。
                op.put("description", op.get("description")
                        + "。做板或直收可传 incomingProcessIds，按顺序填写至多 50 个不重复的专用工序主键字符串。"
                        + "本厂 processId 与客户 processRemark 仍分开填写。公司可对根单启用专用工序必填。"
                        + "选用、继承和查看专用工序须有来料字段及工序档案授权，并授 GET /openapi/process/incoming/{id}。"
                        + "收发、退货与结算沿原单继承，不接收替代工序。");
            }
            if (development) {
                op.put("description", op.get("description") + developmentNotes());
                if (path.equals("/openapi/material/development") && verb.equals("POST")) {
                    // 没有上游正式料时可直接开单，两种单头方式与批量选料不能混传。
                    op.put("x-independent-example", Map.of("fillDate", "2026-12-30", "name", "独立试样"));
                    op.put("x-material-reference-example", Map.of("fillDate", "2026-12-30", "name", "斜纹布",
                            "materialId", "13001", "materialVersion", 2, "composition", "纯棉", "spec", "常规"));
                }
            }
            // 外部已办不替代本地业务单，单独说明其来源、状态和关联规则。
            if (externalRecord != null) {
                op.put("description", op.get("description") + "独立保存外部已办记录，不生成本地审批、库存、资金或其他业务单据。"
                        + "写入使用正文中的 externalId 和递增 sourceVersion，同版本同内容同操作返回原记录，旧版本或同版冲突拒绝。"
                        + "更正时，回传详情 version 可只传有权修改的列。未传 version 须填写单号、标题和办结时间。localEdited 为 true 时，更正或撤销须先核对详情并回传 version，否则返回 30038。"
                        + (externalRecord.accountReceipt() ? "仅登记办结回执，标题固定为「" + externalRecord.title()
                        + "」。externalId 和 docNo 须以英文字母开头，仅含英文字母、数字及连字符，数字合计各不超过八个。"
                        + "禁止提交账户资料、关联号或明细。撤销原因固定为「来源撤销」，恢复原因固定为「来源恢复」。"
                        : "referenceNo 和 referenceLineNo 用于对照。referenceNo 与 lines 省略则保留，分别用空字符串与空数组清空。"
                        + "lines 最多 100 行，quantity 为十进制字符串。"
                        + ("PUT".equals(verb) ? "更正已有明细的单列时传 version 和 linePatches，每项包含原详情的零基 index 和要改的列，不可与 lines 同传。"
                        + "version 和 index 只接受整数或十进制整数文本，不接受小数或指数形式。" : "")));
            }
            if (path.equals("/openapi/partner/supplier/external")) {
                op.put("description", op.get("description") + "承接外部准入结果。externalMode 为 DISPLAY（展示）、MATERIAL（物料）、"
                        + "PURCHASE（采购）、SUSPENDED（暂停）或 REVOKED（撤销）。MATERIAL、PURCHASE 分别要求启用和供方准入两项权限，"
                        + "PURCHASE 另验审核权。仅这两种状态可传 categoryIds、primaryCategoryId 和 ownerId 初始化首批供货组合。"
                        + "其余状态要求停用权。更正前读取最新档案版本和扩展版本，改名另验改名权，选填文本省略保留、空串清除。"
                        + "本地人员可按原有权限维护资料。已审核档案更改业务资料前须撤审，来源重新核准不能解除本地停用或清退。");
            }
            // 同一 DTO 在不同动作下有不同的必填条件和来源授权。
            String usage = actionNotes(route.key());
            if (!usage.isEmpty()) op.put("description", op.get("description") + "。" + usage);
            // 物料和采购保留原入口，只有开启选商后才需同时复核选商事实。
            if (path.matches("/openapi/material/(item|accessory)/(page|exports)")) {
                op.put("description", op.get("description") + "。normalized 在同一档案内筛选已匹配供货分类和待整理的物料。supplierId 为当前主供方，"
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
                if (createsPartnerAccounts()) {
                    op.put("description", op.get("description") + "整批写入成功后，data 按 rows 提交顺序返回账户主键字符串数组。"
                            + "单行也返回数组，任一行失败整批回滚。回执不含银行账户资料。");
                }
                // 保留原授权键供升级和回收时核对，旧请求仅返回拒绝原因。
                if (path.endsWith("/status")) op.put("deprecated", true);
            }
            if (path.equals("/openapi/product/item") && verb.equals("POST")) {
                op.put("description", op.get("description") + "。仅公司启用自动款名时允许留空 name，仍需款名新增权。");
            }
            // 编辑和强改共用款号字段授权，不允许客户端回写编号来源。
            if (verb.equals("PUT") && (path.equals("/openapi/product/item") || path.equals("/openapi/product/item/corrections"))) {
                op.put("description", op.get("description") + "。更正款号须有 productItem.code 修改权。原款号由系统发放或已生成规格时也可更正，保留原条码及历史快照。勿传 autoCode。");
            }
            if (path.equals("/openapi/product/item/sku")) {
                op.put("description", op.get("description") + "。按款号和当前版本补齐缺失规格，rowExtensions 只给本次新建的规格赋初值。"
                        + "skuCombinations 可按本款的款色、款码关系主键逐行指定，分品牌时每行还要填品牌关系主键 itemBrandId。"
                        + "省略组合时按款补齐，itemBrandIds 可进一步限定品牌范围，省略品牌范围按全部有效品牌。"
                        + "各范围都拒绝显式 null、空数组和重复项，外码 barcodes 必须在所选组合内。");
            }
            if (path.equals("/openapi/product/item/sku/price")) {
                op.put("description", op.get("description") + "。按款号默认价更新规格。priceTargets 传规格主键和各自的版本，"
                        + "省略时按整款更新。显式 null、空数组、重复项及版本过期均拒绝。默认价缺失的字段保留原值。");
            }
            if (path.equals("/openapi/product/item/sku/mapping")) {
                op.put("description", op.get("description") + "。按当前套装规格 skuId 提交全部保留的 mappings，已有行传行键和版本，动态列增量写入各行 rowExtensions。");
            }
            if (path.equals("/openapi/product/item/material/sample")) {
                op.put("description", op.get("description") + "。从同款已审样单回拷 1 至 200 个用料行。传双方主键、版本和 lineIds，另需样品订单详情入口授权。"
                        + "designToItem=true 可同时按原码转正，另需两类款号查询权、转正权限及开放 PUT /openapi/product/item/formalizations。"
                        + "只有同时转正才可另传 generateSkus=true，须另有生成规格及条码权限并开放 POST /openapi/product/item/sku。"
                        + "两项均默认关闭，任一失败整笔回滚，成功后重读原款号版本。");
            } else if (path.startsWith("/openapi/product/item/material/")) {
                op.put("description", op.get("description") + "。传款号主键、最新版本和 1 至 500 个不同用料行主键 lineIds。"
                        + "内建子款另传所属套装的 ownerSetId，复核套装范围及状态。确认人、时间与确认状态只读。");
            }
            if (path.equals("/openapi/material/overage-control/suppliers/page")) {
                op.put("description", op.get("description") + "。表头筛选和排序仅限供应商 code、name 且须有相应字段查看权。");
            }
            if (path.matches("/openapi/material/(item|accessory)/conversion-result")) {
                op.put("description", op.get("description") + "。rollMode 可选 NET_METRE、NET_YARD、YARD_FACTOR、YARD_PERCENT、"
                        + "METRE_FACTOR、GRAM_PER_YARD、INCH_ALLOWANCE 或 INCH_YARD_KG。"
                        + "INCH_YARD_KG 适用于采购公斤、辅助码，按已授权的克重和厘米幅宽双向换算。");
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
                        + "此时 total 为用料结果数，每项 lines 仅含一行，按可见列筛选和排序。"
                        + "普通明细的 deliveryGiftQty 仅在开启赠量回写且有来源和字段查看权时提供。已审送货赠量不改变采购量或金额。");
            }
            if (path.equals("/openapi/process/operation/page")) {
                op.put("description", op.get("description") + "。指定 partId 还需部位查询和工序部位查看权。工序组 groupName 筛选或排序另验组名查看权。");
            }
            if (sampleKind == SampleKind.quote && path.endsWith("/quote") && verb.equals("POST")) {
                op.put("description", op.get("description") + "。引用生产订单时同时传 productionOrderId 和 productionOrderVersion，来源订单和款号均需有效且可见。");
            }
            if (cooperation == CooperationKind.process && path.endsWith("/{id}")) {
                op.put("description", op.get("description") + "。样单转入的加工单按来源权限提供只读 sampleOrderId 和 sampleOrderName，"
                        + "需另授 GET /openapi/sample/order/{id}。来源字段禁止写入，产出配码和数量不可改挂。");
            }
            if (cooperation != null && path.endsWith("/material-receipt-trace")) {
                // 只读核对加工产出。加工领料的退料与入库额度分别计算。
                op.put("description", op.get("description") + "。传当前单据主键和 version。须同时有物料加工查询及进度、两类加工入库查询、仓库查询和来源字段权限。"
                        + "按加工产出原行列出入库单、行序、业务日期、仓库、当前状态和数量。已收只含已过账入库，待过账含草稿和已审未过账。"
                        + "授权不完整时整份拒绝。余量不含退料抵减，不代表库存或应付。");
            } else if (cooperation != null && path.endsWith("/buy-receipt-trace")) {
                op.put("description", op.get("description") + "。传入口单据主键及当前 version，按已审核外购单的原始行序核对入库、退货和预占。"
                        + "须同时具备三类单据查询权及完整的字段、来源和数据范围。已财审可核数量扣除有效退货及预占，不代表应付对账结果。");
            } else if (cooperation != null && !path.contains("/row-fields/") && !path.endsWith("/approval-plan")) {
                // 文档明确条件转单授权，避免手工开单被错误要求来源权限。
                op.put("description", op.get("description") + "。" + cooperationNotes()
                        + (cooperation == CooperationKind.fabricissue || cooperation == CooperationKind.accessoryissue
                        ? "领料批次不能来自本单或形成多级加工循环。选料后须在提交和过账时复核。" : "")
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
            } else if (pricing && (path.endsWith("/purchase-imports") || path.endsWith("/purchase-imports/preview"))) {
                op.put("description", op.get("description") + "。kind 指定已审生产订单、申购或采购，orderNos 传 1 至 20 个单号。"
                        + "rows 传 1 至 100 条原单主键、明细主键与原单版本。单号和明细不能重复，显式 null 或空数组拒绝。"
                        + "须同时授权对应原单详情、POST /openapi/material/pricing，并校验来源权限和数据范围，采购另需历史价查询。"
                        + (path.endsWith("/preview")
                        ? "预览必传 rows，另需 POST /openapi/material/pricing/purchase-imports。按输入顺序返回 ADD 新增、MERGE 合并、"
                          + "EXISTS 已有、CONFLICT 冲突、UNAVAILABLE 不可用或 INVALID 无效。预览不写入，提交时重新核对。"
                        : "省略 rows 时按整单引价，合计最多 100 行。返回新增数量。"));
            } else if (pricing) {
                op.put("description", op.get("description") + "。不传供应商时匹配损耗，启用区间损耗后可按分类 categoryId 和上下限匹配，试算固定损耗可传单耗 singleQty。传供应商时按单位及币种匹配采购价。"
                        + "按规格、色号、数量门槛及生效日选择已审规则。历史价取实际已审采购，规则换版不回写旧单。修改未发生变化时返回空值。");
            }
            if (pricing && (path.endsWith("/disables") || verb.equals("GET")
                    && (path.endsWith("/page") || path.endsWith("/{id}") || path.endsWith("/matches")))) {
                // 查询结果用于展示当前行的停用条件，不代表应用已获得写入授权。
                op.put("description", op.get("description") + "。disableAllowed 为状态查看权下的只读提示，缺失或为 false 时禁用。"
                        + "为 true 仍需读写应用单独授权 PUT /openapi/material/pricing/disables 和 material:pricing:disable。"
                        + "传 id 与最新 version，办理时再核验来源、状态、范围与可见字段。");
            }
            if (warningPreview || warningPurchase) {
                op.put("description", op.get("description") + "。id 是库存预警行键。按可用量、在途及采购草稿占用核算建议量。"
                        + "转单须有对应采购及仓库权限，按测算的仓库、物料、颜色、规格、单位和建议量提交草稿，禁止混入其他来源。"
                        + (warningPurchase ? "同仓同类同供应商时可用 additionalIds 追加最多 49 行，明细顺序须与路径 id、追加行键逐一对应。" : ""));
            } else if (purchase && path.endsWith("/approve")) {
                // 引价使用独立应用授权，审核权限不能直接创建报价。
                op.put("description", op.get("description") + "。开启采购审核生成报价草稿时，另授本采购单详情、"
                        + "POST /openapi/material/pricing/purchase-imports 和 POST /openapi/material/pricing。缺价或档位冲突整批回滚。");
            } else if (purchase && (path.endsWith("/unapprove") || path.endsWith("/reject"))) {
                // 关闭开关后仍须检查已有下游。
                op.put("description", op.get("description") + "。撤销已审采购时若有关联报价草稿，另授 PUT /openapi/material/pricing/disables。"
                        + "已修改或已审核的报价须先停用。");
            } else if (purchase && path.endsWith("-purchase") && !verb.equals("DELETE")) {
                op.put("description", op.get("description") + "。加工转入仅在新增时传 BOM 行键 processingLineId、原规格和物料档案采购单位 unitName，另验加工进度与转采购权限，不混用申购或订单来源。"
                        + "新行按开单日取适用价，已存行不回刷。偏离适用价或修改已填单价另需 material:pricing:adjust。"
                        + "开启供方补色后，匹配报价须另授 GET /openapi/material/pricing/matches 和报价查询权，仅补新行空白的供方颜色与色号。");
            }
            // 独立业务控制器不经过库存单据枚举，按固定入口补齐批次、版本及联动限制。
            if (path.startsWith("/openapi/stock/") || path.startsWith("/openapi/pieces/stock/")
                    || path.startsWith("/openapi/dispatch/jobs/") || path.equals("/openapi/cutting/plan/batches")
                    || path.equals("/openapi/cutting/plan/{id}/ticket-labels")) {
                // 未涉及批量和分次办理的入口保持原说明。
                String constraints = warehouseActionNotes();
                if (!constraints.isEmpty()) op.put("description", op.get("description") + "。" + constraints);
            }
            if (List.of("/openapi/cutting/plan/page", "/openapi/cutting/plan/{id}", "/openapi/cutting/plan",
                    "/openapi/cutting/plan/batches", "/openapi/cutting/plan/approve").contains(path)) {
                // 裁剪责任人按岗位独立授权，不能通过工票标签或自动转单路径绕过人员权限。
                op.put("description", op.get("description")
                        + "。松布、拉布、裁剪、绑菲责任人分别为 loosenEmployeeIds、spreadEmployeeIds、cutEmployeeIds、bindEmployeeIds。"
                        + "可选的有序业务员工主键数组，同岗不重复。新建和草稿修改按岗提交，省略保留，空数组清空。"
                        + "登记、变更裁剪日或审核已登记的岗位，另授 GET /openapi/business/personnel/employees/options，"
                        + "按裁剪日在职及员工范围核对。列表及详情需传 crewDetails=true 并授权上述来源才附带人员主键和姓名。"
                        + "不从责任人推定工序工资。");
            }
            // 许可只限制选单和新建，不连带改变已生成计划或工票。
            if (path.equals("/openapi/cutting/plan/sources") || path.equals("/openapi/cutting/plan/batches")
                    || path.equals("/openapi/cutting/plan") && verb.equals("POST")) {
                op.put("description", op.get("description") + "。公司启用 mpsToCut 时须有 mpsOrder.cutAllowedFlag 查看权，"
                        + "仅可选已允许开裁的已审制单。单笔、批量及排产自动转入均在新建时复核，失败整笔回滚。");
            }
            if ((stock != null || report != null) && !path.contains("/row-fields/")) {
                // 按库存业务说明字段来源、仓库范围和账本约束。
                op.put("description", op.get("description") + "。" + stockNotes()
                        + (stock != null && stock.derived.contains("mpsLineId") && (path.endsWith("/page") || path.endsWith("/exports") || path.endsWith("/{id}"))
                        ? "制单行和制单号沿报工或库存批次只读追溯。具备来源和字段权限时可按制单号检索。" : "")
                        + (stock == StockKind.otherin || stock == StockKind.otherout
                                ? "样衣账联动的库存单由原样衣账审核与反审核，不能直接指定制单行或独立变更该库存单。" : "")
                        + (stock == StockKind.otherin || stock == StockKind.selfin ? "新入库成品行传 skuId，旧批次保留原维度。" : "")
                        + (stock == StockKind.allocate || stock == StockKind.sale ? "直接承接销售订单行用 salesLineId，销售出库承接配货用 sourceLineId，勿重复占用。" : ""));
            }
            if (stock == StockKind.sale && (path.equals("/openapi/stock/sale") || path.endsWith("/{id}")
                    || path.endsWith("/transitions/approve") || path.endsWith("/transitions/forceapprove"))) {
                // 整组替换仅供业务写入口，不增加扩展字段写入或文件上传授权。
                op.put("description", op.get("description") + "。receiptImage 为兼容首图，receiptImages 为完整有序文件主键数组，提交时只能二选一。"
                        + "整组替换和多图审核须授权 GET /openapi/stock/sale/{id} 以及原凭图字段。"
                        + "新增绑定须有 support:file:upload，开放应用只可使用当前操作人已上传的有效通用图片。"
                        + "附图审核或强审均须 stock:sale:proofApprove，并逐张复核实际文件。入库联动销售不能改图。");
            }
            if (sales && path.endsWith("/adjust")) {
                op.put("description", op.get("description") + "。已审核订单按单行调整。传 id、version、lineId 和 quantity 或 price，二者只可填一项。"
                        + "调量另需 sales:order:adjust，不能低于已占用量。调价另需 sales:order:reprice。"
                        + "启用同步且已有生产订单时，另验转产、目标查询及相应修改、调整、审批权限和接口授权。"
                        + "调量同步到唯一整量的未执行普通制单草稿时，还需制单查询、修改、配码和件数编辑权限，并单独授权 PUT /openapi/mps/order。调价不修改制单。");
            } else if (sales && path.endsWith("/production")) {
                op.put("description", op.get("description") + "。id 传销售订单主键。只返回双方可见的关联生产订单主键、单号和状态，另核对目标详情接口授权。");
            } else if (sales && path.endsWith("-codes")) {
                op.put("description", op.get("description") + "。预发件码按已审核且未使用的订单整单办理，写入传最新版本。另验装箱查询、件码及规格字段。");
            } else if (sales && path.endsWith("/closing-transfers")) {
                op.put("description", op.get("description") + "。只读查询当前销售明细结案产生的调拨。另授 GET /openapi/sales/order/{id}、"
                        + "GET /openapi/stock/allocate/{id} 和 GET /openapi/stock/transfer/{id}。按销售行、配货与调拨双向键和双仓范围复核整组。"
                        + "orderVersion 为销售版本，allocationVersion 为配货版本，transferVersion 为调拨版本。lineIds 是同张配货对应的销售行键。"
                        + "仅返回有权查看且来源完整的记录，空数组不能证明无占用。查询不会作废、冲销、恢复或审批。");
            } else if (sales && path.endsWith("/style-productions")) {
                op.put("description", op.get("description") + "。按款转产默认关闭，须独立授予当前接口，原整单转产权不自动开通本接口。"
                        + "传同单 1 至 500 个不同明细主键 lineIds 和单头最新版本。已提交时只允许已审核款，整单已审核也可指定款。"
                        + "同款全部颜色、尺码和 PO 一起生成生产草稿。含已关闭、已转产明细或原单被定制或生产通知占用时整批拒绝。"
                        + "另授生产订单查询、新增及 POST /openapi/order/production-order 和 GET /openapi/order/production-order/snapshots。"
                        + "成功返回销售订单主键，请回读销售版本。");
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
            // 专用操作的请求体不同于整单保存，说明各自的来源、版本及额度限制。
            if (path.startsWith("/openapi/finance/") || path.startsWith("/openapi/accounting/") || path.startsWith("/openapi/cost/")) {
                // 指定方法和路径，避免只读操作沿用写入要求。
                String note = accountingNotes();
                if (!note.isEmpty()) op.put("description", op.get("description")
                        + (op.get("description").toString().endsWith("。") ? "" : "。") + note);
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
                        + (sampleKind == SampleKind.order ? "另验评审、排期、借样、报价的查询及新增权或样单转产权限。"
                        + "转产预览中的 sampleTechnical 仅返回能完整带入的 productionBom、measurements。"
                        + "应用另须获准样单转产和生产订单新增，用料按实际类型核验面辅料详情，尺寸核验款号详情。"
                        : sampleKind == SampleKind.schedule ? "另验进度或产能至少一项查询及新增权。" : "工资候选排除已占用行。"));
            }
            if (sampleKind == SampleKind.review && path.endsWith("/evidence-export")) {
                op.put("description", op.get("description") + "。version 传当前评审版本。allReviews 默认 false，传 true 时汇总同一来源样品订单下可见的非作废评审，"
                        + "含草稿，须有单号和状态查看权。仅导出有权查看的意见和图片，最多 5000 件、5000 条意见、16 MB 图片。");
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
            if (sampleKind == SampleKind.schedule && !path.endsWith("/plans")) {
                op.put("description", op.get("description") + "。新增派工行须传 orderLineId，选项用 options/orderLineId?parent=样品订单主键。"
                        + "按同一已审样单、配码行及节点合计有效排期，含草稿，返修按原评审另计。"
                        + "已绑定任务转进度或产能时同时带入 orderLineId、scheduleLineId，不按工作号猜测关联。"
                        + "配码需要样品订单详情授权，有逐件码的返修另核评审详情授权。");
            }
            if (sampleKind == SampleKind.progress || sampleKind == SampleKind.capacity) {
                op.put("description", op.get("description") + "。手工记录可不带任务关联。引用已绑定排期须同时传 orderLineId、scheduleLineId，"
                        + "另授样品订单、排期详情。按原员工和节点核对，进度、产能在各自入口累计有效件数，不能超过任务计划。"
                        + "已有绑定不可直接换挂，工作号只用作计件归属。");
            }
            if (sampleKind == SampleKind.schedule && path.endsWith("/plans")) {
                op.put("description", op.get("description") + "。按工序、人员和天数试算，不保存。返修传 repairReviewId 和对应任务的 repairLineId。"
                        + "可选 useWorkday=true 按工作日历计算，另需日历查询、日期和类型查看权。");
            }
            if (sampleKind == SampleKind.review && path.endsWith("/{id}")) {
                op.put("description", op.get("description") + "。返修派工传 forTransfer=true，另验评审派工、排期查询及新增。"
                        + "可见的原样单逐件码能精确定位时，问题行同时带出 orderLineId、orderLineName。");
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
            if (path.startsWith("/openapi/mps/sample")) {
                op.put("description", op.get("description") + "。制单样衣借还，仅限有制单来源、实际成品规格和色码的批次。"
                        + "人员、仓库、制单、生产订单、库存、款号和规格按各自权限筛选。"
                        + "单据和批次另授 GET /openapi/stock/otherout/options/{field} 与 GET /openapi/mps/order/{id}。"
                        + "借出为 LOAN，归还为 RETURN，草稿 DRAFT，审核过账后 APPROVED。整件正数最多十二位。"
                        + "送检 INSPECTION 可指定 INTERNAL、EXTERNAL 或 HQ，拍照 PHOTO 不传送检类型。"
                        + "批量传 records，含一至五张不重复的 id 和 version。归还每行省略 quantity 表示归还当前剩余。"
                        + "自动审核另授 PUT /openapi/mps/sample/approvals。借出、归还分别联动 otherout、otherin，"
                        + "另授对应库存创建、审核及过账接口，反审核另授冲销及作废接口。整批成功后按输入顺序返回主键。");
            }
            if (mps && path.endsWith("/batches")) {
                op.put("description", op.get("description") + "。orders 传 1 至 100 张生产订单的主键和版本。byColor、autoApprove 必填，另验按色下达和自动审核的操作及接口授权。仅单张分色可指定 lineIds。");
            } else if (mps && path.contains("/suit")) {
                op.put("description", op.get("description") + "。productionId 传生产订单主键。每个子款按每套用量和配码独立占用，不能再按整套重复下达。"
                        + (path.endsWith("/candidates") ? "occupied 为 true 的组成已占用。partId 是套装组成键。"
                        : "productionVersion 传生产订单当前版本。partIds 选组成键，省略时尝试全部组成。billGenType 为 1 编码、2 名称、3 序号。"
                        + "autoApprove 为 true 时另验审核权限和审核接口授权。返回生成的制单主键数组。"));
            } else if (mps && (path.endsWith("/transitions/allowCut") || path.endsWith("/transitions/cancelCut"))) {
                op.put("description", op.get("description") + "。只传制单 id 和最新 version。须有独立动作权限，并能查看状态与 cutAllowedFlag。"
                        + "仅限已审核制单，变更后状态仍为 APPROVED，版本递增，成功返回原制单主键。"
                        + (path.endsWith("/allowCut")
                        ? "公司启用 mpsToCut 后可允许开裁，须能查看正件数并复核生产订单有效。"
                        : "有未作废裁剪计划时不能取消开裁。公司关闭开关后仍可取消此前的许可。"));
            } else if (mps && (path.endsWith("/transitions/close") || path.endsWith("/transitions/reopen"))) {
                op.put("description", op.get("description") + "。传制单主键和最新版本。启用结案归集时另验成本试算接口及归集权限，归集不等于确认成本。");
            } else if (mps && !path.contains("/row-fields/")) {
                if (path.endsWith("/page")) {
                    op.put("description", op.get("description") + "。有独立制单及相关业务和字段权限时，reverseOrderEnabled 表示公司是否允许反向生成订单。"
                            + "未返回时不可据此发起独立制单，提交须另授目标接口并重新核验开关。");
                }
                // 预览用于新建和编辑时，按实际业务行为区分上游授权。
                op.put("description", op.get("description") + "。一张制单对应一个生产订单和一个款号。"
                        + (path.endsWith("/sources/{id}") ? "id 传生产订单主键。新建需制单新增及双方转单权，编辑传本单 excludeId 并复核修改权。"
                        + "新建预览有批量和按色下达权且可查看款号、颜色及来源色号时返回 lines[].colorCode，无色号为空串，按 itemId、colorCode、color 组合分单。"
                        : path.endsWith("/executions") ? "仅列可用的已审制单。按生产订单 productionId 或生产行 productionLineId 查找。lines[].id 是制单行键，quantity 是下达量，剩余额度由下游复核。"
                        : path.endsWith("/operations") ? "须能新增或编辑制单，并有工序查询及关联字段查看权。工价与工时按授权返回。"
                        : path.contains("/transitions/") ? "传制单 id、最新 version。反审核前须先取消已有开裁许可。撤审不释放数量，草稿作废或删除释放。"
                        : "productionVersion 取生产订单版本，按 productionLineId 分次下达，不得超过 available。"
                        + "工序按 operationId 选用。配码和工序的动态列分别传 lines[].rowExtensions、steps[].rowExtensions，工作簿分组为 lines 和 steps。"
                        + "仅草稿可改，带回 id、version 和保留行主键。"));
            }
            if (notice != null && path.endsWith("/transitions/autoAllot")) {
                op.put("description", op.get("description") + "。传通知单主键和最新版本，返回原通知单主键。按公司设置生成调拨单，逐仓复核操作权。生成、审核及过账须分别授权。");
            } else if (notice != null && !path.contains("/row-fields/")) {
                // 配库和生成下游领料不能按通知重复记库存。
                op.put("description", op.get("description") + "。按品类、来源和仓库逐项授权。"
                        + (path.endsWith("/options") ? "先确定 sourceType，按 sourceId 取 demand。库存 stock 和款号 BOM style 另传 warehouseId，库存的 sourceId 须等于该仓。选批时传已审核通知 id 及本单明细 demand，另验配库权限。"
                        : path.contains("/import") ? "按 groupKey 分单。来源类型用中文，关联列填完整可见标签。仅导入草稿。"
                        : path.contains("/transitions/") ? "传通知 id 和最新 version。配库未传 allocations 时自动分配，取消配库释放占用。"
                        + "生产和加工领料需目标新增及转单权限。库存和款号 BOM 按配库行生成其他出库草稿，须有目标查询及新增权限。转单后由下游接管占用，通知不直接过账。"
                        : "按 sourceType 区分生产订单 plan、外协加工 process、物料加工 material、库存物料 stock 和款号 BOM style。"
                        + "demand 原样带回选项 value，切勿自行拼接。仅生产订单可限定 mpsId。"));
            }
            if (notice != null && path.endsWith("/transitions/transfer")) {
                op.put("description", op.get("description") + "。生产订单须授权 POST /openapi/supply/Issue，外协加工须授权 POST /openapi/cooperation/"
                        + notice.name() + "pick，物料加工须授权 POST /openapi/cooperation/" + notice.name() + "issue。"
                        + "库存和款号 BOM 须授权 POST /openapi/stock/otherout，不能自动审核或过账。");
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
                // 逐笔核对仅适用于单张生产订单详情，不改变列表及导出字段。
                if (path.equals("/openapi/order/track/{id}")) {
                    op.put("description", op.get("description") + "。selfReceipts 默认关闭。显式传 true 时另验生产订单、排产、报工及成品入库详情授权，"
                            + "关联制单时另验制单详情。仅在来源完整可见时返回 selfReceipts，按 productionLineId 关联配码行。"
                            + "只列已过账自制整件，排除套装子件与外协入库，不能作为对账、结案或全部完工数量。");
                }
            }
            if (ledger) {
                // 不同币种分开汇总，核销不增加业务流水。
                op.put("description", op.get("description") + "。按记账时间筛选，含起止日。view 可选 ACTIVITY 发生额、BALANCE 余额、DETAIL 台账、QUARTER 季度对账、DOCUMENT 单据分组、SEASON 季节对账、OPEN 未结构成。"
                        + "仅 OPEN 可指定 openAsOf，按上海时间 yyyy-MM-dd HH:mm:ss 取未结额，不能早于起始日零时或晚于当前。不传则计算当前未结额。"
                        + "各往来对象和币种分别汇总，只取授权来源。partnerId 需同时传 partnerType。动态字段仅限 DETAIL 指定 kind 后筛选。"
                        + (path.endsWith("/exports") ? "导出另需所涉来源单据的导出权。" : ""));
            }
            if (schedule) {
                // 锁排作用于拆分后的草稿，不能替代原排产单审核。
                op.put("description", op.get("description") + "。" + scheduleNotes());
            }
            if (cost && (path.endsWith("/allocations") || path.endsWith("/closures") || path.endsWith("/reopenings"))) {
                // 核算结案有独立顺序，不复用生产制单结案或原确认动作。
                op.put("description", op.get("description") + "。id 是制单主键，取已确认修订的已审及已结转分摊。"
                        + "另授 GET /openapi/mps/cost/{id} 和 GET /openapi/cost/share/{id}，涉及工资另授工资及实际来源。"
                        + "GET /{id}/allocations 读取本版，GET /{id}/closures 回放历史并另授 GET /openapi/mps/cost/{id}/history。"
                        + "写入带回最新 version、revision、seq、fingerprint。先采集，current=true 时才可填写 reason 结案。"
                        + "解结后重新采集。每次写入都重新查询，未完整授权不返回部分金额。");
            } else if (cost) {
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
            // 任何状态的面料开发单仍须保留可追溯的来源档案。
            if (path.equals("/openapi/material/item") && verb.equals("DELETE")
                    || path.equals("/openapi/material/item/merger") && verb.equals("PUT")) {
                op.put("description", op.get("description") + "。面料开发单仍引用该档案时，不可删除或作为合并来源，不按开发单状态豁免。");
            }
            // 订单色行和采购行的来源版本属于单头，不能从物料或制单版本推算。
            if (path.equals("/openapi/quality/physical/sources") || path.equals("/openapi/quality/physical") && verb.equals("POST")) {
                op.put("description", op.get("description") + "。OrderColor 按已审生产订单色行送检，不要求制单。"
                        + "FabricPurchase、AccessoryPurchase 选择已审或已财审采购单的未结明细。"
                        + "从 sources 取得 sourceId 和单头 sourceVersion，另验来源、档案和仓库权限。");
            } else if (path.equals("/openapi/quality/physical/order-color-prints")) {
                // 打印权限与单张报告一致。同一订单的各色行只按报告顺序汇集，不合并检测结果。
                op.put("description", op.get("description") + "。另授 GET /openapi/quality/physical/{id}/print，"
                        + "须有理化查询、打印及来源类型、来源、状态、检测项目、项目名称查看权，并可访问原生产订单和款号。"
                        + "仅限同一已审生产订单不同色行的 2 至 50 份 OrderColor 报告，须有检测项目且处于待检测、已提交或已审核状态。"
                        + "示例 ids=7101&ids=7102&versions=2&versions=3，每个键分别重复传参。按位置核对报告版本，"
                        + "原订单版本、色行归属和权限同时复核，任一不符则整批拒绝。按请求顺序返回独立报告，不签发临时图片地址。");
            } else if (path.equals("/openapi/quality/physical/generate")) {
                // 默认生成需同时有参数读取和报告写入授权。
                op.put("description", op.get("description") + "。启用默认物测项目时，另授 GET /openapi/quality/criterion/page。"
                        + "有匹配模板时须授权 PUT /openapi/quality/physical 和物测明细新增权限。");
            } else if (path.equals("/openapi/quality/criterion") && !verb.equals("GET")) {
                op.put("description", op.get("description") + "。仅 ITEM 项目可设默认物测类别 physicalType，"
                        + "可选 FABRIC、ACCESSORY、FINISHED，须同时设置 physicalMin、physicalMax 中至少一项。"
                        + "CONTENT 和 BAD 可用 extraParentIds 指定最多 50 个额外上级，不含 parentId，省略保留，空数组清除。");
                if (verb.equals("POST")) {
                    op.put("description", op.get("description") + "整树复制只提交新根名称 name 和 copyTree。"
                            + "首项为原根节点，随后列出全部可达下级和各自版本，共 1 至 200 项，共享节点只列一次。"
                            + "不复制默认物测类别和上下限。");
                }
            }
            if (kind == SupplyKind.Rate && path.contains("/transitions/")) {
                // 关闭开关后，原已提交草稿仍可撤回、驳回或审核。
                op.put("description", op.get("description") + "。传工价单 id 和最新 version。启用工价提交流程后先提交再审核。"
                        + "撤回和驳回仅限已提交的草稿，提交人不得审核或驳回自己的申请。已审工价可财审，冲销前须先撤销财审。");
            }
            if (kind == SupplyKind.Inbound && path.endsWith("/frame-receipts")) {
                // 每框在原仓核验，不能以一次扫码代替审核或过账。
                op.put("description", op.get("description") + "。rows 传 1 至 30 个辅料整框，inboundMode 必须为 FRAME。"
                        + "框码和检验来源均不可重复，逐框指定库位及全检合格量。失败整批回滚，成功按扫码顺序返回入库草稿主键。");
            }
            if (kind == SupplyKind.FabricQuality && path.endsWith("/transitions/approve")) {
                // 短码联动各步骤均使用真实目标路径，原审核不能代替库存盘点授权。
                op.put("description", op.get("description") + "。启用入库全检短码联动时，另授短码转盘点及盘点新增，"
                        + "自动提审、审核和过账分别复核对应盘点操作。失败时审核与盘点一并回滚。");
            }
            if (kind != null && kind.delivery()) {
                // 送货和收货的数量分别由采购行、送货单控制。
                op.put("description", op.get("description") + "。送货不记库存，purchaseId 取对应品类的采购行。"
                        + (path.endsWith("/deliveries") ? "rows 按送货单顺序传 1 至 100 条，依次返回主键。"
                        : path.endsWith("/delivery-lots") ? "仅列本单尚未签收的已过账入库批次，value 为签收用的 inboundId。"
                        : path.endsWith("/delivery-signatures") && verb.equals("GET") ? "仅列有权撤签的已签收批次，value 为撤签用的 inboundId。"
                        : path.endsWith("/delivery-signatures") ? "按入库单 inboundId 逐批签收，每批传送货单最新 version。调拨与代工领料草稿分别核验目标权限。"
                        : path.endsWith("/delivery-cancellations") ? "传送货单 id、最新 version 和待撤签的 inboundId。多批已签收时不可省略 inboundId，另验下游作废权。"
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
            if (path.startsWith("/openapi/business/personnel/employees/")
                    && (path.contains("/operation-skills") || path.contains("/row-fields/"))) {
                op.put("description", op.get("description")
                        + "。仅处理当前公司的单名业务员工，按部门或本人范围核验。应用和执行身份另需"
                        + " GET /openapi/business/personnel/employees/{id}、GET /openapi/process/operation/options 和"
                        + " GET /openapi/business/personnel/employees/{id}/operation-skills。"
                        + "须可看 personnelEmployee.name、operationSkills、skillOperationId、operationLevel 及 processOperation.name。"
                        + "新增与修改限在职员工、已审启用工序，并核对工序状态和审核状态字段。"
                        + "每人每道工序只保留一项评定。operationLevel 依次为 A+ 100、A 88、B 63、C 38、D 13、E 0，零分不是移除。"
                        + "提交员工当前 version、页面 revision。新增不传明细主键和版本，修改逐行传原 id、version、skillOperationId，"
                        + "未传的行保持原状。清除评定单独 DELETE，传 employeeId、version、revision、rowId 和 rowVersion。"
                        + "修改不会重算综合分、工资或派工。保存后重新读取员工及技能明细版本。"
                        + (path.contains("/row-fields/") ? "动态工作簿的 section 固定为 operationSkills，"
                        + "上传字段名为 file，使用本员工 row-fields/export 取得的工作簿。" : ""));
            }
            if (path.contains("/row-fields/")) {
                op.put("description",op.get("description") + "。section 指定当前详情分组，使用已保存明细的行键和版本。"
                        + (development ? "开发面料明细只传 lines。" : pricing ? "报价分项传 parts。" : sales ? "销售物料和费用传 costs。" : "")
                        + (sampleKind != null && !sampleKind.sections().isEmpty() ? "附加分组可传 "
                        + String.join("、", sampleKind.sections().keySet().stream().sorted().toList()) + "。" : "")
                        + (kind != null && kind.inspection() ? "理化项目传 tests，缺陷传 flaws，面料卷匹传 rolls。合并行动态列后将对应分组序列化为 JSON 字符串。" : "")
                        + (mps ? "配码传 lines，工序传 steps。" : "")
                        + (path.startsWith("/openapi/annual/") || path.startsWith("/openapi/workstation/plan/")
                        ? "明细分组固定传 lines。导入须具备本单的查询、导入和修改权、明细组及列权限，且原单仍为草稿。"
                        + "上传字段名为 file，工作簿来自同一笔原单的 row-fields/export，普通明细报表不能用作模板。" : "")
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
            if (path.startsWith("/openapi/pageFields/") && path.endsWith("/references")) {
                op.put("description", op.get("description") + "引用读取与字段定义查询 /extensions 各自独立授权。按原档案操作、数据范围、字段权限和应用字段白名单的交集返回只读文本。"
                        + "省略 ids 仅取列。填入时，含重复项最多 100 个正整数主键，按首次出现的顺序去重。无可见值或不在原业务可见范围的记录不返回行。"
                        + "view 默认 list，按来源列表及公司隐藏列筛选。detail 使用来源详情布局。均仅返回有查看权的主表字段。"
                        + "用 columns[].code 从 rows[].values 读取对应文本。显示文本不可作为扩展值或原始选项回写。"
                        + "人员列需 system:user:query 与 systemUser.realName 查看权。多选人员或字典值中有任一项不可见或已失效时隐藏整格。"
                        + referenceKeyNote() + referenceAccessNote());
            }
            if (path.endsWith("/print-preview")) {
                op.put("description", op.get("description") + "。ids 传 1 至 20 个不同的已保存记录主键。仅返回有权查看的打印列，任一越权整批拒绝。");
                if (path.equals("/openapi/pageFields/financeTradeFee/print-preview")) {
                    op.put("description", op.get("description") + "须另授 GET /openapi/finance/tradefee/{id}，依单据内容复核原始业务范围和来源详情。"
                            + "出口发票逐行复核销售出库，分行计价还核对出库日的本位币。进口费用复核采购入库，费用申请按关联关系复核检验或派工。"
                            + "已冲销、任一行失效或无权读取原来源时整批拒绝。预览不修改单据状态或打印次数。");
                }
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
            describeProductStage();
            op.put("x-open-grants",List.of(route));
            op.put("parameters",parameters);
            parameters.add(Map.of("in","header","name","X-Request-Id","required",true,"description","每次调用生成新值，应用内唯一",
                    "schema",Map.of("type","string","pattern","^[A-Za-z0-9._-]{1,64}$"),"example","demo-0001"));
            if (!route.isArchiveSync()) {
                // 显式指定代办账号必须先授权，未传时使用应用专属账号。
                parameters.add(Map.of("in","header","name","X-Act-As","required",false,"description",
                        "代办用户主键，名单外返回 403 DELEGATE_DENIED",
                        "schema",Map.of("type","string")));
            }
            request.put("method",verb);
            // 仅对网关实际允许的操作提供来源绑定、回查与订阅示例。
            var headers = new LinkedHashMap<>(Map.of("X-App-Id","<APP_ID>","X-App-Key","<APP_KEY>","X-Request-Id","<UNIQUE_REQUEST_ID>"));
            request.put("headers", headers);
            if (OpenSourceAspect.supports(binding.handler(), route.key())) sourceHeaders(headers);
            if (WebhookOperations.subscribable(route, binding.handler())) webhookHeaders();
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
            // 通用授权、业务约束和参数说明可能各带句号。只整理最终操作说明，保留示例和协议字段原文。
            op.put("description", REPEATED_PERIODS.matcher(op.get("description").toString()).replaceAll("。"));
            return Map.of("openapi","3.0.3","info",Map.of("title",title,"version","1.0"),
                    "paths",Map.of(path,Map.of(verb.toLowerCase(Locale.ROOT),op)),
                    "components",Map.of("schemas",models,"securitySchemes",Map.of(
                            "AppId",header("X-App-Id"),"AppKey",header("X-App-Key"))),
                    "security",List.of(Map.of("AppId",List.of(),"AppKey",List.of())));
        }

        /** 只有访问真实款号时才按授权阶段收窄。两个查询权不能改成所有接口共同的必填权限。 */
        private void describeProductStage() {
            if (path.equals("/openapi/archive-sync/apply")) {
                op.put("description", op.get("description") + "规格调价或传入物料绑定款号时，应用账号须具备 product:item:query 及对应款类查询权。"
                        + "正式款使用 product:item:queryFormalItem，设计款使用 product:item:queryDesignItem。"
                        + "按来源对照、记录范围及原字段授权核验，跨款规格、映射缺失或越权时整笔拒绝。");
                return;
            }
            if (!path.startsWith("/openapi/product/") || !Set.of("item", "barcode", "price", "customer-price",
                    "label", "image-search", "item-route", "pattern", "application").contains(path.split("/")[3])) return;
            if (path.equals("/openapi/product/item/options") || path.endsWith("/webhook-events")) return;
            String note = "。访问实时款号时，正式款须有 product:item:queryFormalItem，设计款须有 product:item:queryDesignItem。"
                    + "仅在原操作、字段和记录范围内生效，代办取应用与经办人共同的款类。";
            if (path.equals("/openapi/product/item") && verb.equals("POST")) {
                note += "initialDesignFlag 仅用于建档，指定时须有 product:item:query 和 productItem.designFlag 查看权。"
                        + "省略时仅有设计款权限则建设计款，有正式款权限则建正式款。同码恢复保留原阶段，恢复正式款另需 product:item:editFormalItem。";
            } else if (path.equals("/openapi/product/item/page") || path.equals("/openapi/product/item/exports")) {
                note += "筛选 designFlag 需有该字段查看权，传 false 查正式款，true 查设计款，省略时仍按授权款类限制。";
            } else if (path.equals("/openapi/product/item/designs") || path.equals("/openapi/product/item/formalizations")) {
                note += "转款同时要求来源和目标款类查看权及对应转款操作权。";
            } else if (verb.equals("PUT") && Set.of("/openapi/product/item", "/openapi/product/item/corrections",
                    "/openapi/product/item/material/sample", "/openapi/product/item/category", "/openapi/product/item/volumes",
                    "/openapi/product/item/pictures", "/openapi/product/item/peers", "/openapi/product/item/generated-colors",
                    "/openapi/product/item/{itemId}/tech/{group}").contains(path)) {
                note += "修改正式款资料另需 product:item:editFormalItem。包含多款时逐款核验。";
            }
            op.put("description", op.get("description") + note);
        }

        /**
         * 说明可用的本地主键。投影视图接收该视图的键，不接受外部编号或业务行号。
         * @return 当前路径的引用主键口径
         */
        private String referenceKeyNote() {
            return switch (path.split("/")[3]) {
                case "productBarcode", "productPrice" -> "传货品规格主键，按所属款号读取，响应保留原规格主键。";
                case "materialPlan" -> "传有权查看且已审核的生产订单主键。";
                case "supplyInventory" -> "传在当前库存范围内的采购入库单主键。";
                default -> "传原档案或单据的本地主键，不可按名称、外部编号或明细主键替代。";
            };
        }

        /**
         * 说明额外字段和应用路径。只有满足条件的行才需要的授权不放入整条路径的必选操作。
         * 执行流程：按注册路径读取来源模块 -> 库存单据复用仓库检查说明 -> 其他来源按对应业务服务补充条件。
         * @return 当前来源的附加读取条件
         */
        private String referenceAccessNote() {
            // 路径已经由开放目录展开，不能接收调用者自行提交的业务模块名。
            var module = PageModule.valueOf(path.split("/")[3]);
            // 标准库存单据复用仓库与记录范围，其他独立来源需按自身入口检查。
            if (module.stock() != null) return "须能查看 basicWarehouse.code、basicWarehouse.name，并受仓库范围约束。";
            return switch (module) {
                case workday -> "须能查看 workday.day。";
                case basicLocation -> "须有 basic:warehouse:query，且货位所属仓库在本次可查询范围内。";
                case partnerSupplierAddress -> "须有 partner:supplier:query，并可查看 partnerSupplier.name、partnerSupplierAddress.supplierId。"
                        + "历史地址按原供应商身份核验，停用供应商不作为新选候选。";
                case partnerFactory, partnerSupplier -> "仅返回主档与所属身份扩展均有效且不含冲突身份的记录。";
                case productBarcode, productPrice -> "须能查看 " + module.name() + ".itemId、productItem.code 和 productItem.skus。";
                case productItemRoute, supplyBom, supplySubstitute -> "须能查看 productItem.code、productItem.name。";
                case productPattern -> "须能查看 productItem.code、productPattern.itemId。";
                case productPriceRatio -> "须能查看 basicWarehouse.name、productCategory.name，应用还须获授权 GET /openapi/basic/warehouse/tree 和 GET /openapi/product/category/list。";
                case materialPlan -> "须能查看 materialPlan.orderNo、productionOrder.orderNo、productionOrder.status。";
                case supplyInventory -> "须能查看 supplyInbound.warehouseId、supplyInbound.materialId、basicWarehouse.code 和 basicWarehouse.name。"
                        + "仅返回已过账、符合采购入库单创建人或部门范围、仓库可查且对应面料或辅料在用可见的入库单。";
                case annualPlan -> "选项及引用要求 GET /openapi/product/item/options、GET /openapi/product/category/list 与对应字段权限。";
                case annualAllocation -> "另验 GET /openapi/annual/plan/{id}、可见的企划单号及分配范围。";
                case attendanceRecord -> "须能查看 personnelEmployee.name，应用还须获授权 GET /openapi/business/personnel/employees/{id}。";
                case personnelCapacity -> "须能查看 personnelCapacity.teamId、personnelTeam.name，按班组与日人力范围取交集。";
            case workHours -> "须能查看 workHours.employeeId、personnelEmployee.name 并获授权 GET /openapi/business/personnel/employees/options。"
                    + "关联生产来源另核裁剪、制单、工序和派工的操作、字段及记录范围。";
                case workpaySheet -> "须能查看 workpaySheet.employeeId 和 personnelEmployee.name。可见记录包含奖励且可看 reward 或 amount 时，应用还须获授权 GET /openapi/performance/account/page。";
                case performanceAccount -> "不含作废记录。按实际关联核验任务 GET /openapi/order/task/{id}、生产订单 GET /openapi/order/production-order/{id}、员工 GET /openapi/business/personnel/employees/{id}、款号 GET /openapi/product/item/{id}、绩效规则 GET /openapi/performance/rule/{id} 及相应字段。";
                case financeBook, financeTemplate, financeVoucher -> "应用还须获授权 GET /openapi/accounting/" + module.kind + "/{id}。";
                case financeTradeFee -> "应用还须获授权 GET /openapi/finance/tradefee/{id}。";
                case mpsSample -> "应用须获授权 GET /openapi/mps/sample/{id}、GET /openapi/mps/order/{id} 和 "
                        + "GET /openapi/stock/otherout/options/{field}，取值还需通过成品批次、仓库、款号及制单范围校验。";
                case costShare -> "应用还须获授权 GET /openapi/cost/share/{id}。";
                case cuttingPlan -> "须能查看 cuttingPlan.mpsLineId、制单编号、状态、生产订单及明细、数量、关联订单的单号与审核和调整状态、明细款号与数量、款号编码。关联排程另核验 supply:schedule:query 及排程字段。";
                case workstationEquipment -> "机台须另有 GET /openapi/workstation/equipment/{id}、设备组、状态、名称查看权和两级可见范围。";
                case workstationPlan -> "须另有 GET /openapi/mps/order/{id}。"
                        + "人员方案另验 GET /openapi/business/personnel/teams/options，含人员明细时还需 GET /openapi/business/personnel/employees/options。"
                        + "机台方案另验 GET /openapi/workstation/equipment/{id} 及设备组和机台范围。";
                case dispatchJob -> "须能查看 cuttingPlan.ticketNo、personnelEmployee.name、processOperation.name。应用还须获授权 GET /openapi/cutting/plan/tickets、GET /openapi/process/operation/options 和 GET /openapi/business/personnel/employees/options。";
                case pieceStock -> "须能查看 basicWarehouse 的 code、name、type，应用还须获授权 GET /openapi/basic/warehouse/tree 和 GET /openapi/cutting/plan/tickets。可见候选含加工厂且 factoryId 可见时还须 GET /openapi/partner/factory/page。";
                case stockIncoming -> "须能查看 basicWarehouse.name、customer.name，有查询范围内的仓库。关联外协工序时另核验 process:outsource:query 与 processOutsource.name。";
                case basicPallet, stockTransport -> "关联仓库的记录还受仓库查询权限及可见范围约束。";
                case stockPacking -> "按原库存单据类型和可见范围逐批核验装箱来源。";
                case qualityPhysical -> "须能查看 qualityPhysical.sourceId 和 qualityPhysical.sourceType，按实际来源核验可见性。";
                case qualityWorkshop -> "按派工或项目来源核验。具备派工来源查询条件时，应用还须获授权 GET /openapi/mps/order/{id}。";
                case srmProfile, srmProfileChange -> "须能查看 srmProfile.archiveType，并有供应商或加工厂同一身份的原档查询及详情权。"
                        + (module == PageModule.srmProfile ? "供方档案还须能查看 srmProfile.admitted。" : "");
                case srmRelation, srmRelationChange, srmScore, partnerAccountChange -> "至少能查询一种往来单位并查看名称，加工厂还须能查看编码。对每种满足条件的身份，应用须获授权 GET /openapi/partner/supplier/page 或 GET /openapi/partner/factory/page。"
                        + (module == PageModule.partnerAccountChange
                        ? "收款账户变更仅核验有账户查询权的身份，并须对应 GET /openapi/partner/supplier/{id}/accounts 或 GET /openapi/partner/factory/{id}/accounts。" : "");
                case srmMigration -> "对账记录另须 srm:migration:reconcile。";
                case srmReview -> "按当前身份的评估中心和任务可见范围读取。";
                case materialDevelopment -> "已关联正式面料或暂存明细时另核验对应资料的可见范围。";
                case materialTechnique -> "二级须另有 GET /openapi/material/technique/{id}、上级目录、名称、类别查看权及上级可见范围。";
                case materialGallery, materialGalleryCategory -> "需有原档详情路径及本人的记录范围。关联分类另核来源详情、编码及名称查看权。";
                case materialProcess -> "开发单、正式面料与工序档案分别核来源范围和操作权限，原记录均需详情路径。";
                case materialPricing -> "取值须能查看 materialPricing.materialId。面料和辅料分别核验档案查询、编码、名称及数据范围。"
                        + "已指定供应商或币种的规则另需相应关联字段、档案查询和名称查看权。";
                case orderTask -> "取值须有 order:productionorder:query 并能查看 orderTask.productionId、productionOrder 的 orderNo、status、adjustmentStatus。"
                        + "任务和生产订单均须在原始范围内，仅为办理人不能取得记录。";
                case mpsOrder -> "取值须有 order:productionorder:query、product:item:query 并能查看 mpsOrder.productionId、mpsOrder.lines、"
                        + "productionOrder 的 orderNo、status、adjustmentStatus、lines、productionOrderLine.itemId 和 productItem.code。";
                case finishedInspection -> "取值须有 product:item:query、productItem.code 及制单或样单来源权限。"
                        + "制单来源核验 mps:order:query、mpsId、mpsLineId、制单编号与明细，核对制单范围时另验生产订单及款号权限。"
                        + "样单来源核验 sample:order:query、sampleId、sampleLineId、样单编号、状态、明细、数量、款号及 productItem.name。";
                case qualityPlan -> "已关联品牌或分类时，分别核验 qualityPlan.brandId 或 qualityPlan.categoryId、对应档案的查询、名称及数据范围。";
                case noticeFabric, noticeAccessory -> "取值须能查看 sourceType、sourceId。生产来源须同时核验订单物料计划与生产订单，指定制单时还须能查看对应制单。"
                        + "外协加工和物料加工分别核验对应来源单的查询、编号、状态及数据范围。"
                        + "库存和款号 BOM 须有其他出库选批、原仓、物料及库存查询权，款号还须核验阶段、款号查询及其用料字段。";
                case supplyFabricDelivery, supplyAccessoryDelivery -> "取值须能查询对应采购单及物料档案，并能查看采购单号、状态、明细中的物料、名称与数量，以及物料编码和名称。";
                case supplyFabricQuality, supplyAccessoryQuality -> "取值核验对应物料档案的查询、编码、名称及数据范围。独立物料检验不要求采购来源，关联采购、送货、收货或入库的检验按实际来源继续核验。";
                case cooperationMaterial -> "关联生产订单的加工单另按原生产订单范围核验。";
                case cooperationFabricissue, cooperationAccessoryissue -> "入库触发的领料单须核验实际触发单据与仓库范围。";
                default -> "";
            };
        }

        /**
         * 按网关实际支持的请求标注来源绑定及回查方式。
         * 执行流程：确认是否强制绑定 -> 区分写入和回查 -> 生成请求头与独立的回查样例。
         * @param headers 本次写入请求示例中的请求头
         */
        private void sourceHeaders(Map<String, String> headers) {
            // 外部供方同步不能省略来源。回查复用新建路由，不提交业务正文。
            boolean required = OpenSourceAspect.required(binding.route().key());
            boolean create = "POST".equals(verb);
            int limit = required ? 100 : 128;
            String id = "OA-2026-001";
            parameters.add(Map.of("in", "header", "name", "X-Source-Id", "required", required, "example", id,
                    "description", "来源记录唯一标识。更正和回查使用首次绑定的原值",
                    "schema", Map.of("type", "string", "pattern", "^[A-Za-z0-9._:-]{1," + limit + "}$")));
            parameters.add(Map.of("in", "header", "name", "X-Source-Version", "required", required && !create,
                    "description", "按来源写入时必填，回查时省略", "example", create ? "1" : "2",
                    "schema", Map.of("type", "string", "pattern", "^[1-9][0-9]{0,18}$")));
            // 两个来源头在写入时必须成对出现，避免文档生成器误用为乐观锁版本。
            headers.put("X-Source-Id", id);
            headers.put("X-Source-Version", create ? "1" : "2");
            op.put("description", op.get("description") + (required ? "写入必须" : "绑定来源时须")
                    + "同时传 X-Source-Id 和 X-Source-Version（递增正整数），正文不超过 4 MiB。"
                    + "限同应用、账号、执行人和已绑定的业务记录。最新版本同方法同原文重试仍须使用新的 X-Request-Id，"
                    + "命中重放时返回 X-Source-Replayed: true。旧版本、内容冲突或更正目标不符返回 409 SOURCE_CONFLICT。"
                    + "回查须使用首次创建时的 POST 路径，更正另验修改权、原单状态和本地主键及版本。");
            // 这些独立创建入口在更正时复用原业务单据，来源回查不能改用原生单头的 POST。
            String updatePath = switch (path) {
                case "/openapi/order/production-order/mps" -> "/openapi/order/production-order";
                case "/openapi/stock/incoming/direct-receipts" -> "/openapi/stock/incoming";
                case "/openapi/accounting/voucher/external" -> "/openapi/accounting/voucher";
                default -> path.startsWith("/openapi/pieces/stock/") ? "/openapi/pieces/stock" : null;
            };
            if (create && updatePath != null) op.put("description", op.get("description") + "可修改时使用 PUT " + updatePath + "。");
            if (!create) return;
            // 回查与创建使用相同的权限，但不能携带正文或来源版本。
            parameters.add(Map.of("in", "header", "name", "X-Source-Lookup", "required", false, "example", "true",
                    "description", "仅按来源回查时传 true，省略正文和 X-Source-Version",
                    "schema", Map.of("type", "string", "enum", List.of("true"))));
            var lookup = new LinkedHashMap<>(headers);
            lookup.remove("X-Source-Version");
            lookup.put("X-Source-Lookup", "true");
            op.put("x-source-lookup-example", Map.of("request", Map.of("method", verb, "url", path, "headers", lookup),
                    "response", Map.of("ok", true, "code", 0, "data", Map.of("id", developmentReceiptId(), "version", "2"))));
            op.put("description", op.get("description") + "创建时必须提交正文。仅回查时传 X-Source-Id 和 X-Source-Lookup: true，"
                    + "不传正文或来源版本。返回本地主键和最新来源版本，无匹配返回 404 SOURCE_NOT_FOUND。");
        }

        /**
         * 执行流程：展示显式触发条件 -> 区分主动写入和回写 -> 提供只含元数据的回调样例。
         */
        private void webhookHeaders() {
            // 默认示例不主动要求外发，接收方回写时标注原始事件。
            parameters.add(Map.of("in", "header", "name", "X-Webhook-Notify", "required", false,
                    "description", "已订阅的业务操作需要通知时传 1，回写时省略",
                    "schema", Map.of("type", "string", "enum", List.of("1"))));
            parameters.add(Map.of("in", "header", "name", "X-Webhook-Origin", "required", false,
                    "description", "接收方回写时传原通知的 requestId，避免重复触发",
                    "schema", Map.of("type", "string")));
            op.put("description", op.get("description") + "需在 Webhook 中订阅本操作并允许开放调用，"
                    + "另授 system:webhook:send，显式传 X-Webhook-Notify: 1 才可入队。接收方按独立授权回查，"
                    + "ids 可能为空。回写时不传 Notify，使用 X-Webhook-Origin 传原事件 requestId。");
            op.put("x-webhook-example", Map.of("requestId", "demo-event-01", "operation", binding.route().key(),
                    "occurredAt", "2026-12-30T00:00:00Z", "ids", createsPartnerAccounts() ? List.of() : List.of(developmentReceiptId())));
        }

        /** 临时料示例的回执与操作事件使用同一临时主键，其他示例保留原业务记录号。 */
        private String developmentReceiptId() {
            return development && path.endsWith("/temporaries") ? "11001" : "10001";
        }

        // 收款账户的主键回执只提供给本次请求方。通知沿用原有空主键列表。
        private boolean createsPartnerAccounts() {
            return "POST".equals(verb) && ("/openapi/partner/supplier/accounts".equals(path)
                    || "/openapi/partner/factory/accounts".equals(path));
        }

        private Object header(String name) {
            return Map.of("type","apiKey","in","header","name",name);
        }

        /**
         * 执行流程：按业务入口选中本次金额模型 -> 对齐 JsonConfig 的十进制文本及单据主键字符串。
         * @param name Swagger 解析出的模型名
         * @param properties 当前模型字段，保留已有的长度、项目数和说明
         */
        private void accountingTypes(String name, ObjectNode properties) {
            // 只处理这些财务单据，避免同名的来源、明细和批次模型影响其他资源。
            if (!(path.startsWith("/openapi/finance/month-cost/") && Set.of("Price", "Adjustment", "Query", "MonthCostVO", "Period").contains(name)
                    || path.startsWith("/openapi/finance/tradefee") && Set.of("TradeFeeUpdateDTO", "TradeFeeVO", "Allocation", "InvoiceItem", "Source").contains(name)
                    || path.startsWith("/openapi/accounting/voucher") && name.equals("Line")
                    || path.startsWith("/openapi/finance/settlement/") && name.equals("SettlementUpdateDTO")
                    || path.startsWith("/openapi/finance/") && path.endsWith("/invoice") && Set.of("Invoice", "InvoicePart").contains(name)
                    || path.startsWith("/openapi/finance/") && verb.equals("PUT") && name.equals("Transition")
                    || path.equals("/openapi/cost/share/{id}/allocations") && name.equals("Project"))) return;
            // 上述模型中的小数均为 BigDecimal，版本与分页等整数仍使用原类型。
            properties.fields().forEachRemaining(entry -> {
                if (!(entry.getValue() instanceof ObjectNode field)) return;
                if ("number".equals(field.path("type").asText()) || "int64".equals(field.path("format").asText())
                        && (entry.getKey().equals("id") || entry.getKey().endsWith("Id"))) {
                    field.put("type", "string");
                    field.remove("format");
                }
                // 列表项使用字符串主键，避免客户端将其按 64 位整型转为浮点数。
                if (name.equals("TradeFeeUpdateDTO") && Set.of("sourceLineIds", "attachments").contains(entry.getKey())
                        || name.equals("SettlementUpdateDTO") && entry.getKey().equals("lineIds")) {
                    field.putObject("items").put("type", "string");
                }
            });
        }

        /**
         * 按当前操作识别业务模型，再按 JsonConfig 输出的精度修正字段。相同短类名不能跨资源复用。
         *
         * @param name Swagger 模型名称
         * @param properties 本操作的字段，修改时保留字段说明和必填集合
         */
        private void businessNumberTypes(String name, ObjectNode properties) {
            // 明细行、箱重和工艺数据中的小数使用 BigDecimal，原生整数如版本、次数仍保持数字。
            boolean decimals = switch (name) {
                case "AttendanceSummaryVO", "BasicFreightVO", "BasicFreightAddDTO", "MaterialPricingVO",
                        "MaterialPlanLineVO", "StockReportVO", "PackagingVO" -> true;
                case "OrderLineVO" -> purchase;
                case "Line" -> path.startsWith("/openapi/product/craft-bank/") || path.startsWith("/openapi/product/pattern/")
                        || path.startsWith("/openapi/quality/physical/") || path.startsWith("/openapi/sales/packaging/");
                case "Row" -> path.startsWith("/openapi/product/item/{itemId}/tech/");
                case "Box" -> path.equals("/openapi/stock/packing/{id}/labels");
                default -> false;
            };
            if (decimals) {
                for (JsonNode value : properties) {
                    if (value instanceof ObjectNode field && "number".equals(field.path("type").asText())
                            && !field.has("format")) {
                        field.put("type", "string");
                    }
                }
            }
            // 业务主键按十进制文本提交，行版本号仍使用整数。
            if (name.equals("Transition") && (path.startsWith("/openapi/cooperation/accessoryissue/transitions/")
                    || path.startsWith("/openapi/cooperation/fabricissue/transitions/")
                    || path.startsWith("/openapi/sales/order/transitions/"))) {
                properties.putObject("id").put("type", "string").put("pattern", "^[1-9][0-9]{0,18}$");
            }
            if (name.equals("Note") && path.equals("/openapi/stock/report/notes")) {
                properties.putObject("lotId").put("type", "string").put("pattern", "^[1-9][0-9]{0,18}$");
            }
            // 这些单笔操作返回 Long。LongJsonSerializer 只把超过安全整数范围的值转成字符串。
            if (name.equals("ResponseDTOLong") && (path.startsWith("/openapi/attendance/") || path.equals("/openapi/partner/supplier/external")
                    || path.startsWith("/openapi/performance/account") || path.startsWith("/openapi/pieces/stock/")
                    || path.equals("/openapi/quality/criterion"))) {
                var data = properties.putObject("data").put("description", "主键在安全整数范围内返回数字，超出时返回十进制字符串");
                var alternatives = data.putArray("oneOf");
                alternatives.addObject().put("type", "integer").put("format", "int64")
                        .put("minimum", 1).put("maximum", 9007199254740991L);
                alternatives.addObject().put("type", "string").put("pattern", "^[1-9][0-9]{15,18}$");
            }
        }

        /**
         * 在单接口本地模型中区分临时资料、开发行、审批及建档。复用 DTO 只列当前操作实际接收的字段。
         * @param name 当前解析到的模型名
         * @param model 可调整必填项的当前模型
         * @param properties 字段集合
         */
        private void developmentSchema(String name, ObjectNode model, ObjectNode properties) {
            // 金额、克重和幅宽沿用全局十进制文本格式，所有主键按字符串传输。
            for (String field : List.of("id", "materialId", "temporaryId", "categoryId", "purchaseUnitId", "processUnitId",
                    "createBy", "updateBy")) {
                if (properties.has(field)) properties.putObject(field).put("type", "string").put("pattern", "^[1-9][0-9]{0,18}$");
            }
            for (String field : List.of("gramWeight", "fabricWidth", "costPrice")) {
                if (properties.has(field)) properties.putObject(field).put("type", "string")
                        .put("pattern", "^[0-9]{1,14}([.][0-9]{1,8})?$").put("description", "非负十进制文本，最多八位小数");
            }
            if (properties.has("status")) {
                properties.putObject("status").put("type", "string").putArray("enum").add("DRAFT").add("APPROVED").add("CLOSED");
            }
            if (name.equals("DevelopmentVO") && path.endsWith("/page")) properties.remove("lines");
            if (name.equals("DevelopmentLineVO")) {
                if (path.contains("/temporaries/")) {
                    // 返回临时主键和版本，不能借临时记录接口获得开发单的审批及正式档案。
                    properties.retain("id", "version", "temporaryCode", "temporaryEditable", "name", "categoryId",
                            "purchaseUnitId", "processUnitId", "spec", "composition", "gramWeight", "fabricWidth", "colors", "costPrice");
                } else {
                    properties.remove("temporaryEditable");
                    for (String field : List.of("qualityState", "colorState", "priceState")) {
                        properties.putObject(field).put("type", "string").putArray("enum").add("PENDING").add("APPROVED").add("REJECTED");
                    }
                }
            }
            if (name.equals("Color")) {
                // 临时记录没有正式颜色主键。组合是否重复及空白字符在服务端校验。
                properties.retain("code", "name", "sortOrder");
                for (String field : List.of("code", "name")) properties.putObject(field).put("type", "string").put("maxLength", 100);
                model.set("anyOf", Json.mapper().valueToTree(List.of(Map.of("required", List.of("code")), Map.of("required", List.of("name")))));
            }
            if (name.equals("DevelopmentLineActionDTO")) {
                var required = new ArrayList<>(List.of("id", "version", "lines"));
                ((ObjectNode) properties.path("lines")).put("minItems", 1).put("maxItems", 100);
                if (path.endsWith("/archives")) properties.remove("dimensions");
                else {
                    required.add("dimensions");
                    properties.putObject("dimensions").put("type", "array").put("minItems", 1).put("maxItems", 3)
                            .put("uniqueItems", true).putObject("items").put("type", "string")
                            .putArray("enum").add("QUALITY").add("COLOR").add("PRICE");
                }
                if (path.endsWith("/rejections")) {
                    required.add("reason");
                    properties.putObject("reason").put("type", "string").put("minLength", 1).put("maxLength", 500);
                } else properties.remove("reason");
                model.set("required", Json.mapper().valueToTree(required));
            }
            if (name.equals("Target") && !path.endsWith("/archives")) properties.remove("extensions");
        }

        private JsonNode schema(Type type) {
            var resolved = ModelConverters.getInstance().resolveAsResolvedSchema(new AnnotatedType(type).resolveAsRef(true));
            resolved.referencedSchemas.forEach((name,s) -> {
                // 订单共用 DTO，只在支持该来源或审批条件的业务入口公开相应字段。
                JsonNode model = Json.mapper().valueToTree(s);
                if (model.path("properties") instanceof ObjectNode properties) {
                    // 两种原单各自共用新建和更新 DTO，新建尚无可导入的已保存行。
                    if (name.equals("AnnualPlanUpdateDTO") || name.equals("AnnualAllocationUpdateDTO")) {
                        if (verb.equals("POST")) {
                            properties.remove("rowImportRevision");
                        } else if (verb.equals("PUT") && properties.get("rowImportRevision") instanceof ObjectNode revision) {
                            revision.put("minimum", 0).put("description", "已保存行实际提交导入列时填写确认工作簿的页面版本，含明确清空");
                        }
                    }
                    if (development) developmentSchema(name, (ObjectNode) model, properties);
                    // 允许下单时间按 JsonConfig 的上海本地时间输出，取消后可空，沿用 VO 声明的只读属性。
                    if (name.equals("ProductItemVO") && properties.get("orderAllowedTime") instanceof ObjectNode allowedTime) {
                        // 移除通用 RFC 3339 标记，避免接入方把本地日期时间当成带时区的时间戳。
                        allowedTime.remove("format");
                        // 使用与脱敏详情相同的时间格式，字段无查看权时整个键省略。
                        allowedTime.put("type", "string").put("nullable", true)
                                .put("description", "允许下单时间，上海时间 yyyy-MM-dd HH:mm:ss，取消后为空");
                    }
                    // 直接新建的正式款和历史款不推断转正时间，退回设计保留最近一次时间。
                    if (name.equals("ProductItemVO") && properties.get("formalTime") instanceof ObjectNode formalTime) {
                        formalTime.remove("format");
                        formalTime.put("type", "string").put("nullable", true).put("readOnly", true)
                                .put("description", "最近一次实际转正的上海时间 yyyy-MM-dd HH:mm:ss，须同时查看设计阶段和转正时间");
                    }
                    // Source、Target 等名称由局部请求模型生成，不得影响同名的其他业务模型。
                    if ((path.startsWith("/openapi/business/personnel/capacities")
                            || path.equals("/openapi/production/schedule/workloads/personnel")
                            || path.equals("/openapi/production/schedule/workloads")
                            || path.equals("/openapi/production/schedule/capacities") && verb.equals("GET"))
                            && model instanceof ObjectNode contract) {
                        capacityPlanSchema(name, contract, properties);
                    }
                    // 上传结果只包含允许对外传递的四个展示字段，不提供存储位置或签名链接。
                    if (name.equals("FileVO") && (path.equals("/openapi/srm/bid/artworks") || path.equals("/openapi/srm/bid/proofs"))) {
                        properties.retain("id", "fileName", "fileType", "fileSize");
                        properties.putObject("id").put("type", "string");
                    }
                    // 下拉主键以字符串返回，示例值也要能按主键传回。
                    if (name.equals("SelectOptionVO") && properties.get("value") instanceof ObjectNode optionId) {
                        optionId.put("example", "10001");
                    }
                    // 来源版本按十进制文本收发，避免外部系统丢失大整数精度。
                    if (externalRecord != null && properties.has("sourceVersion")) {
                        properties.putObject("sourceVersion").put("type", "string").put("pattern", "^[1-9][0-9]{0,18}$");
                        if (name.equals("ExternalRecordVO")) properties.putObject("id").put("type", "string");
                        // 账户回执只允许固定标题和固定理由，不提供任意文本或行的写入位置。
                        if (externalRecord.accountReceipt()) {
                            properties.remove(List.of("referenceNo", "lines", "linePatches"));
                            if (properties.path("title") instanceof ObjectNode title) title.putArray("enum").add(externalRecord.title());
                            if (!"GET".equals(verb) && properties.path("reason") instanceof ObjectNode reason) {
                                reason.putArray("enum").add(path.endsWith("/withdrawal") ? "来源撤销" : "来源恢复");
                            }
                        }
                    }
                    if (path.equals("/openapi/partner/supplier/external") && name.startsWith("PartnerSupplierExternal")) {
                        // ID 以字符串传输，审核与扩展版本保留整数。
                        for (String id : List.of("id", "primaryCategoryId", "ownerId")) {
                            if (properties.has(id)) properties.putObject(id).put("type", "string");
                        }
                        if (properties.path("categoryIds") instanceof ObjectNode categories) categories.putObject("items").put("type", "string");
                    }
                    // 投标结算按十进制字符串提交，服务端按合同单价和保证金各自的小数位校验。
                    if (path.equals("/openapi/project/bid/contract") && name.equals("ContractLine")) {
                        properties.putObject("orderPrice").put("type", "string").put("description", "中标合同正单价，最多六位小数");
                    }
                    if (path.equals("/openapi/project/bid/deposit-returns") && name.equals("Deposit")) {
                        properties.putObject("amount").put("type", "string").put("description", "本次退回金额，正数，最多两位小数");
                    }
                    // 进度计价明确区分已核准的手填单价与按指定版单版本取价，产能来源仅接受手填单价。
                    if (path.equals("/openapi/sample/wage/batches") && name.equals("Source") && model instanceof ObjectNode source) {
                        properties.set("id", Json.mapper().valueToTree(Map.of("type", "string")));
                        properties.set("patternId", Json.mapper().valueToTree(Map.of("type", "string")));
                        properties.set("price", Json.mapper().valueToTree(Map.of("type", "string", "description", "已核准的正单价，最多八位小数")));
                        properties.set("kind", Json.mapper().valueToTree(Map.of("type", "string", "enum", List.of("progress", "capacity"))));
                        source.set("oneOf", Json.mapper().valueToTree(List.of(
                                Map.of("required", List.of("price"), "not", Map.of("anyOf", List.of(
                                        Map.of("required", List.of("patternId")), Map.of("required", List.of("patternVersion"))))),
                                Map.of("required", List.of("patternId", "patternVersion"),
                                        "properties", Map.of("kind", Map.of("enum", List.of("progress"))),
                                        "not", Map.of("required", List.of("price"))))));
                    }
                    accountingTypes(name, properties);
                    businessNumberTypes(name, properties);
                    // 版单工时以稳定行键选择，主键和两组行键均按字符串传递，版本仍用整数。
                    if (path.equals("/openapi/product/pattern/ie-copies") && name.equals("IeCopy")) {
                        for (String key : List.of("id", "sourceId")) {
                            properties.putObject(key).put("type", "string").put("pattern", "^[1-9][0-9]{0,18}$");
                        }
                        for (String key : List.of("lineIds", "targetLineIds")) {
                            var ids = properties.putObject(key).put("type", "array").put("uniqueItems", true)
                                    .put("minItems", "lineIds".equals(key) ? 1 : 0).put("maxItems", 200);
                            ids.putObject("items").put("type", "string").put("pattern", "^[1-9][0-9]{0,18}$");
                        }
                        ((ObjectNode) model).set("required", Json.mapper().valueToTree(List.of("id", "version", "sourceId",
                                "sourceVersion", "lineIds", "replace", "targetLineIds")));
                    }
                    // 出口分行票只在新建时接收来源快照键，编辑时只能按原票行号改价、填写事由。
                    if (path.equals("/openapi/finance/tradefee") && name.equals("InvoiceItem")) {
                        boolean create = verb.equals("POST");
                        var item = (ObjectNode) model;
                        item.put("additionalProperties", false);
                        item.set("required", Json.mapper().valueToTree(create
                                ? List.of("sourceId", "sourceLineId", "sourceVersion", "currencyCode") : List.of("sourceLineId")));
                        if (!create) {
                            properties.remove(List.of("sourceId", "sourceVersion", "currencyCode"));
                            item.set("anyOf", Json.mapper().valueToTree(List.of(Map.of("required", List.of("declarePrice")),
                                    Map.of("required", List.of("remark")))));
                        }
                        properties.putObject("declarePrice").put("type", "string")
                                .put("description", "正数，整数最多 12 位、小数最多 6 位。省略时新建沿用原价，修改保留原申报价");
                    }
                    if (path.equals("/openapi/finance/tradefee") && name.equals("TradeFeeUpdateDTO")) {
                        var items = (ObjectNode) properties.path("invoiceItems");
                        items.put("minItems", verb.equals("POST") ? 2 : 1).put("maxItems", 50);
                        items.set("example", Json.mapper().valueToTree(OpenExamples.invoiceItems(verb.equals("POST"))));
                    }
                    // 复制沿用新增权限，但只能指定新名称和整树主键、版本，编辑不支持复制。
                    if (path.equals("/openapi/quality/criterion") && name.equals("QualityCriterionDTO")) {
                        if (verb.equals("POST")) {
                            var copy = (ObjectNode) properties.path("copyTree");
                            copy.set("example", Json.mapper().valueToTree(List.of(Map.of("id", "10001", "version", 1),
                                    Map.of("id", "10002", "version", 0))));
                            ((ObjectNode) model).set("oneOf", Json.mapper().valueToTree(List.of(
                                    Map.of("not", Map.of("required", List.of("copyTree"))),
                                    Map.of("required", List.of("name", "copyTree"), "maxProperties", 2))));
                        } else {
                            properties.remove("copyTree");
                        }
                    }
                    // 同一个凭证模型承载多个动作，来源列表和差额科目仅出现在各自的入口。
                    if (name.equals("VoucherUpdateDTO")) {
                        if (path.equals("/openapi/accounting/voucher/generate")) {
                            // 账套、日期和分录由模板及原单确定，调用方不能指定。
                            properties.retain("templateId", "templateVersion", "sourceId", "sourceVersion", "sources", "remark", "extensions");
                        } else {
                            properties.remove(List.of("templateId", "templateVersion", "sourceId", "sourceVersion", "sources"));
                        }
                        if (!path.equals("/openapi/accounting/template")) properties.remove("adjustmentId");
                        if (!path.equals("/openapi/accounting/voucher/external")) properties.remove("externalNo");
                    }
                    // 月成本允许只录单价、只录入库金额或同时录入。
                    if (path.equals("/openapi/finance/month-cost/prices") && name.equals("Price") && model instanceof ObjectNode price) {
                        price.set("anyOf", Json.mapper().valueToTree(List.of(Map.of("required", List.of("price")),
                                Map.of("required", List.of("inboundAmount")))));
                    }
                    // 分票只能用于登记发票，撤票与其他批量操作禁止携带票面明细。
                    if (name.equals("ReceivableUpdateDTO") && !path.endsWith("/invoice")) properties.remove("invoiceParts");
                    if (path.endsWith("/invoice") && properties.has("invoiceParts") && model instanceof ObjectNode invoice) {
                        // 不传分票时沿用原单票或撤销逻辑，传分票时只能操作一张单据。
                        var split = Map.of("required", List.of("invoiceParts"),
                                "not", Map.of("anyOf", List.of(Map.of("required", List.of("invoiceNo")),
                                        Map.of("required", List.of("invoiceAmount")))),
                                "properties", name.equals("ReceivableUpdateDTO")
                                        ? Map.of("documents", Map.of("maxItems", 1)) : Map.of());
                        invoice.set("oneOf", Json.mapper().valueToTree(List.of(
                                Map.of("not", Map.of("required", List.of("invoiceParts"))), split)));
                    }
                    // 费用凭据不返回对象存储路径，沿用与应付异常费用相同的四项元数据。
                    if (path.startsWith("/openapi/finance/tradefee/") && name.equals("FileVO")) {
                        properties.removeAll().setAll((ObjectNode) Json.mapper().valueToTree(evidenceMetadata().get("properties")));
                    }
                    // 合票货品随列表和详情返回，费用凭据按详情主键单独复核。
                    if (path.equals("/openapi/finance/tradefee/page") && name.equals("TradeFeeVO")) {
                        properties.remove("attachments");
                    }
                    // 累计分摊只在按月查询中计算，普通项目详情不提供这些值。
                    if (path.startsWith("/openapi/cost/share") && !path.endsWith("/allocations") && name.equals("Project")) {
                        properties.remove(List.of("monthAllocated", "cumulativeAllocated", "cumulativeUnitCost"));
                    }
                    if (!purchase && (name.equals("OrderLineVO") || name.equals("OrderLineAddDTO"))) {
                        properties.remove(List.of("processingLineId", "processingNo"));
                    }
                    if (!purchase && name.startsWith("TradeOrder")) properties.remove(List.of("autoCloseOddments", "recheckedAt", "factoryFinancedAt"));
                    // 管理端独有的销售条码追溯与按组转产参数，不随原有开放权限扩展。
                    if (name.equals("OrderLineVO") || name.equals("OrderTrackVO")) properties.remove("salesSkuBarcode");
                    // 分页和导出从不附带逐笔入库单号或报工来源。
                    if (name.equals("OrderTrackVO") && !path.equals("/openapi/order/track/{id}")) properties.remove("selfReceipts");
                    if ((path.equals("/openapi/order/custom/produce") || path.equals("/openapi/order/custom/reverse"))
                            && properties.has("targetVersion") && properties.has("rows")) {
                        properties.retain("id", "version");
                    }
                    // 只有手工生产订单可以显式选规格。转产、导入和采购入口不接收订单行规格。
                    if (!path.equals("/openapi/order/production-order")
                            && (name.equals("OrderLineAddDTO") || name.equals("OrderLineUpdateDTO"))) {
                        properties.remove(List.of("skuId", "skuVersion"));
                    }
                    // 共用单据 VO 时按入口裁去非生产单专属字段。
                    if (!path.startsWith("/openapi/order/production-order/")) {
                        if (name.equals("OrderLineVO")) properties.remove(List.of("skuId", "skuVersion", "skuBarcode", "skuRecorded"));
                        if (name.equals("TradeOrderVO")) properties.remove("skuSelectionLocked");
                    }
                    // 选款版本仅供生产订单直接建单、换款或重新配码，其他来源使用自己的版本。
                    if (!path.equals("/openapi/order/production-order")
                            && (name.equals("TradeOrderAddDTO") || name.equals("TradeOrderUpdateDTO"))) {
                        properties.remove("itemVersion");
                    }
                    // 生产订单和申购原单共用模型，只有采购单能在原单填写选商依据，申购转单另用独立行模型。
                    if (!purchase && (name.startsWith("TradeOrder") || name.equals("OrderLineAddDTO"))) {
                        properties.remove(List.of("selectionConfirmed", "selectionReason", "selectionStamp"));
                    }
                    if (path.startsWith("/openapi/stock/") && path.endsWith("/notes")
                            && !path.endsWith("/finished/notes") && name.equals("Note")) properties.remove("additional");
                    // 分箱和调拨共用 Dispatch。仅在对应动作公开箱容、合箱或调入仓位。
                    if (name.equals("Dispatch") && path.startsWith("/openapi/stock/")) {
                        if (!path.endsWith("/packages")) properties.remove(List.of("capacity", "combineAllocations"));
                        if (!path.endsWith("/transfers")) properties.remove(List.of("targetWarehouseId", "targetBinId"));
                        if (path.endsWith("/packages")) ((ObjectNode) model).withArray("required").add("capacity");
                        if (path.endsWith("/transfers")) ((ObjectNode) model).withArray("required").add("targetWarehouseId");
                    }
                    // 只有入库可设置箱码，按箱收货时箱码必填。
                    if (name.equals("PieceAddDTO") && path.startsWith("/openapi/pieces/stock/")) {
                        if (path.endsWith("/batches")) ((ObjectNode) model).withArray("required").add("boxCode");
                        else if (!path.endsWith("/cutIn") && !path.endsWith("/semiIn")) properties.remove("boxCode");
                    }
                    // 工票标签复用裁剪视图，但不读取或公布主单责任人。
                    if (name.equals("CuttingVO") && path.equals("/openapi/cutting/plan/{id}/ticket-labels")) {
                        for (String role : List.of("loosen", "spread", "cut", "bind")) {
                            properties.remove(List.of(role + "EmployeeIds", role + "EmployeeNames"));
                        }
                    }
                    if (name.equals("CuttingDTO")) {
                        for (String role : List.of("loosen", "spread", "cut", "bind")) {
                            var ids = properties.putObject(role + "EmployeeIds");
                            ids.put("type", "array").put("uniqueItems", true)
                                    .put("description", "按选择顺序提交员工主键，更新省略保留，空数组清空");
                            ids.putObject("items").put("type", "string").put("pattern", "^[1-9][0-9]{0,18}$");
                        }
                    }
                    // 批量计划只接受新建项，不能带已有计划主键或版本。
                    if (name.equals("CuttingDTO") && path.equals("/openapi/cutting/plan/batches")) {
                        properties.remove(List.of("id", "version"));
                        ((ObjectNode) model).set("required", Json.mapper().valueToTree(
                                List.of("mpsLineId", "sourceVersion", "remaining", "quantity", "cutDate")));
                        properties.putObject("mpsLineId").put("type", "string").put("description", "制单配码行主键");
                        properties.putObject("scheduleId").put("type", "string").put("description", "指定排产主键");
                    }
                    // 冲销一次只核对同一外箱，不能传拆出后各内箱的箱码。
                    if (name.equals("Bundle") && path.equals("/openapi/stock/packing/actions/uncombine")) {
                        ((ObjectNode) properties.path("codes")).put("maxItems", 1);
                    }
                    // 框码比普通条码更短；同一预览 DTO 按入口公布可执行的上限。
                    if (name.equals("ScanBatch") && path.endsWith("/frame-previews")) {
                        // 该模型的 codes 固定为字符串数组。
                        var codes = (ObjectNode) properties.path("codes");
                        codes.put("maxItems", 50);
                        ((ObjectNode) codes.path("items")).put("maxLength", 100);
                    }
                    // 直接收货沿用来料单精度，十进制字符串与接入示例一致。
                    if (name.equals("DirectReceipt") && path.equals("/openapi/stock/incoming/direct-receipts")) {
                        properties.putObject("quantity").put("type", "string").put("description", "正数，整数最多 12 位，小数最多 6 位");
                        properties.putObject("price").put("type", "string").put("description", "非负单价，整数最多 12 位，小数最多 6 位");
                    }
                    // 分次签收和返工不能互传数量，其他流程不开放这两个字段。
                    if (name.equals("DispatchActionDTO") && path.startsWith("/openapi/dispatch/jobs/")) {
                        // 班组仅送出时确认。首次签收可补仓位，其他动作不能携带关联。
                        if (!path.endsWith("/handover")) properties.remove(List.of("sendTeamId", "receiveTeamId"));
                        if (!path.endsWith("/handover") && !path.endsWith("/receipt")) properties.remove(List.of("warehouseId", "locationId"));
                        properties.remove(List.of("receiptQuantity", "repairQuantity"));
                        if (path.endsWith("/receipt")) properties.putObject("receiptQuantity").put("type", "string").put("description", "本次签收的正整件数");
                        if (path.endsWith("/repair")) properties.putObject("repairQuantity").put("type", "string").put("description", "本次修复的正整件数");
                    }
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

        /**
         * 将日人力来源、目标配置及其各自的版本约束写入当前操作的模型。
         * @param name 当前接口内的模型名
         * @param model 当前模型
         * @param properties 当前模型的字段
         */
        private void capacityPlanSchema(String name, ObjectNode model, ObjectNode properties) {
            // 排程只读当日保存值，不能将未获授权的班组标准列为响应字段。
            if (schedule && name.equals("CapacityPlanVO")) properties.remove("teamHours");
            boolean target = name.equals("Target") || name.equals("ScheduleCapacityVO") || name.equals("Labor");
            boolean manual = path.endsWith("/workloads");
            for (var key : List.of("teamId", "factoryId", "lineId", "id")) {
                if (!properties.has(key)) continue;
                var label = switch (key) {
                    case "teamId" -> "启用的班组主键";
                    case "factoryId" -> "加工厂主键";
                    case "lineId" -> "所选加工厂的生产线主键";
                    default -> target ? "该生产线同日配置的主键，首次设置时省略" : "日人力主键";
                };
                properties.putObject(key).put("type", "string").put("pattern", "^[1-9][0-9]{0,18}$")
                        .put("description", label);
            }
            if (properties.path("version") instanceof ObjectNode version) {
                version.put("minimum", target ? 0 : 1).put("description",
                        target ? "同日产能配置版本，允许 0，与目标主键一起传入" : "日人力版本，以本次预览为准");
            }
            if (properties.path("teamVersion") instanceof ObjectNode version) {
                version.put("minimum", 1).put("description", "同一批预览中的班组版本");
            }
            if (properties.path("days") instanceof ObjectNode days) {
                days.put("description", manual ? "同一产线连续 93 个自然日范围内的工时设置，日期不能重复"
                        : "同一班组连续 31 个自然日范围内勾选的日人力，主键不能重复");
            }
            switch (name) {
                case "CapacityAddDTO", "CapacityUpdateDTO" -> {
                    // 与 @Digits、@DecimalMax 保持一致。显式清空用于重新继承，省略表示保持原值。
                    for (var key : List.of("hours", "extraHours")) {
                        properties.putObject(key).put("type", "string").put("nullable", true)
                                .put("pattern", "^(?:(?:[01]?[0-9]|2[0-3])(?:[.][0-9]{1,2})?|24(?:[.]0{1,2})?)$")
                                .put("description", key.equals("hours") ? "每人工时，显式传 null 使用班组标准" : "每人加时，与每人工时合计不超过 24 小时");
                    }
                }
                case "Target", "Labor" -> {
                    // 首建时省略目标键与版本，更新时两者必须同时传入。
                    if (!manual) model.put("description", "source 取日人力主键及版本。仅 linked 为 true 的已有产能可刷新。");
                    model.set("oneOf", Json.mapper().valueToTree(List.of(
                            Map.of("required", List.of("id", "version")),
                            Map.of("not", Map.of("anyOf", List.of(Map.of("required", List.of("id")),
                                    Map.of("required", List.of("version"))))))));
                }
                case "Refresh" -> properties.putObject("minutesPerPiece").put("type", "string")
                        .put("pattern", "^(?!0+(?:[.]0+)?$)[0-9]{1,6}(?:[.][0-9]{1,4})?$")
                        .put("description", "每件标准分钟，正数，最多 6 位整数和 4 位小数");
                case "ScheduleTeamVO" -> model.put("description", "source 为已保存的日人力，target 为同日产能。"
                        + "linked 仅表示已绑定本行来源，仍须检查排产占用和授权。");
                case "CapacityVO", "CapacityPlanVO" -> {
                    properties.putObject("hours").put("type", "string").put("description", "当日已保存的每人工时");
                    properties.putObject("extraHours").put("type", "string").put("description", "每人加时");
                    properties.putObject("inheritHours").put("type", "boolean")
                            .put("description", "随 hours 授权。true 表示允许应用班组标准，false 表示已手工指定");
                    properties.putObject("personHours").put("type", "string")
                            .put("description", "合计人时，等于 (people + extraPeople) × (hours + extraHours)");
                    if (properties.path("teamHours") instanceof ObjectNode standard) {
                        standard.put("description", "当前班组标准工时，仅用于对比，由服务端重读");
                    }
                }
                case "ResponseDTOInteger" -> properties.putObject("data").put("type", "integer").put("format", "int32")
                        .put("minimum", 0).put("maximum", manual ? 93 : 31).put("description", "实际变更的天数，未变化的日期不计入");
                default -> { }
            }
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
                        "properties",Map.of(name,Map.of("type","string","format","binary"))),
                        examples.getOrDefault("body", Map.of(name, evidence || path.equals("/openapi/finance/tradefee/attachments/uploads")
                                ? "@receipt.png" : "@demo.xlsx")),true);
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
            if (body != null && path.equals("/openapi/sample/order/processing-drafts")) {
                // 外层为样单配码引用，内层为真实加工表单，二者不能使用同一套可写列。
                var id = Map.of("type","string","pattern","^[1-9][0-9]{0,18}$");
                var version = Map.of("type","integer","format","int32","minimum",0);
                var link = Map.of("type","object","required",List.of("id","version"),
                        "properties",Map.of("id",id,"version",version));
                var refs = Map.of("type","array","items",link,"minItems",1,"maxItems",500,
                        "description","仅与 draft.lines 的 OUTPUT 行一一对应，不合并重复配码");
                var header = new LinkedHashMap<String,Object>();
                var line = new LinkedHashMap<String,Object>();
                CooperationKind.process.headers.stream().filter(key -> !Set.of("productionId","mpsId").contains(key))
                        .forEach(key -> header.put(key, documentProperty(key, CooperationKind.process)));
                CooperationKind.process.columns.stream().filter(key -> !"productionLineId".equals(key))
                        .forEach(key -> line.put(key, documentProperty(key, CooperationKind.process)));
                var extensions = Map.of("type","object","additionalProperties",
                        Map.of("type","array","items",Map.of("type","string")));
                line.put("rowExtensions",extensions);
                header.put("extensions",extensions);
                var output = Map.of("required",List.of("styleId","color","size"),
                        "properties",Map.of("lineType",Map.of("enum",List.of("OUTPUT"))));
                var material = Map.of("required",List.of("materialId"),
                        "properties",Map.of("lineType",Map.of("enum",List.of("BOM"))));
                var item = Map.of("type","object","properties",line,"required",List.of("lineType","quantity"),
                        "oneOf",List.of(output,material));
                header.put("lines",Map.of("type","array","items",item,"minItems",1,"maxItems",500));
                var draft = Map.of("type","object","properties",header,
                        "required",List.of("date","dueDate","factoryId","processId","lines"));
                var properties = Map.of("id",id,"version",version,"lines",refs,"draft",draft);
                payload("application/json",Map.of("type","object","properties",properties,
                        "required",List.of("id","version","lines","draft")),examples.get("body"),true);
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
                // 下单许可和转正共用选中行模型，改号及补规格只适用于转正入口。
                boolean formalization = path.equals("/openapi/product/item/formalizations");
                if (formalization || path.equals("/openapi/product/item/order-allowances")
                        || path.equals("/openapi/product/item/order-cancellations")) {
                    // 共享批量 DTO 不得在本操作中暴露来源、客户、分类或颜色等参数。
                    var fields = (ObjectNode) model.path("properties");
                    // 服务端计算的许可、款类和时间都不能当作可写字段。
                    if (formalization) {
                        fields.retain("rows", "itemCode", "autoGenerateItemCode", "generateSkus");
                        fields.putObject("itemCode").put("type", "string").put("minLength", 1).put("maxLength", 64)
                                .put("description", "仅一个目标时可指定正式号，不得与自动发号一起使用");
                        fields.putObject("autoGenerateItemCode").put("type", "boolean").put("default", false)
                                .put("description", "按款号编号规则逐款申请新号，默认保留原码");
                        fields.putObject("generateSkus").put("type", "boolean").put("default", false)
                                .put("description", "连同转正补齐缺失原款规格，不重发已有条码");
                    } else {
                        fields.retain("rows");
                    }
                    model.put("additionalProperties", false).putArray("required").add("rows");
                    // 选中行数沿用 ProductBatchDTO 的校验上限，主键不得重复。
                    var rows = (ObjectNode) fields.path("rows");
                    // 明确省略或留空均不代表全选。
                    rows.put("minItems", 1).put("maxItems", 500).put("uniqueItems", true)
                            .put("description", "逐款传入不同的款号主键和对应的最新版本");
                    // 解析当前操作的行模型，保留原引用，避免改动其他模块的同名行。
                    var row = (ObjectNode) deref(rows.path("items"));
                    // 版本与主键成对提交，批量绑定图片的行参数不适用于此动作。
                    row.put("additionalProperties", false).putArray("required").add("id").add("version");
                    // 仅在上述请求体的行内限定字段及其传输格式。
                    var columns = (ObjectNode) row.path("properties");
                    // 去除图片相关参数，保留选中行的定位信息。
                    columns.retain("id", "version");
                    // 长整型主键表示为十进制字符串，版本零有效。
                    columns.putObject("id").put("type", "string").put("pattern", "^[1-9][0-9]{0,18}$")
                            .put("description", "款号档案主键");
                    columns.putObject("version").put("type", "integer").put("format", "int32").put("minimum", 0)
                            .put("description", "该款号的最新版本");
                }
                if (path.equals("/openapi/srm/selection/editions")) {
                    // 封存按筛选组检查，查询页码、排序和旧版主键不能指定封存内容。
                    model.set("required", Json.mapper().valueToTree(List.of("report")));
                    ((ObjectNode) model.path("properties")).remove(List.of("pageNum", "pageSize", "searchCount", "headerSort", "sortItemList", "editionId"));
                }
                if (path.equals("/openapi/sample/quote/production-materials")) {
                    // 报价刷新仅接收双版本、行主键、来源行版本和明确的替换确认。
                    var columns = (ObjectNode) model.path("properties");
                    columns.retain(List.of("id", "version", "productionOrderId", "productionOrderVersion", "rows"));
                    for (var field : List.of("id", "productionOrderId"))
                        columns.putObject(field).put("type", "string").put("pattern", "^[1-9][0-9]{0,18}$");
                    var rows = columns.putObject("rows").put("type", "array").put("minItems", 1).put("maxItems", 500);
                    var item = rows.putObject("items").put("type", "object");
                    var props = item.putObject("properties");
                    for (var field : List.of("bomId", "lineId"))
                        props.putObject(field).put("type", "string").put("pattern", "^[1-9][0-9]{0,18}$");
                    props.putObject("bomVersion").put("type", "integer").put("format", "int32").put("minimum", 0);
                    props.putObject("lineVersion").put("type", "integer").put("format", "int32").put("minimum", 0);
                    props.putObject("replace").put("type", "boolean").put("description", "补缺为假，更新原行须为真并传原报价行主键和版本");
                    item.set("required", Json.mapper().valueToTree(List.of("bomId", "bomVersion", "replace")));
                    model.set("required", Json.mapper().valueToTree(List.of("id", "version", "productionOrderId", "productionOrderVersion", "rows")));
                }
                if (path.equals("/openapi/sample/quote/labor-cost") || path.equals("/openapi/order/custom/technical-snapshot")
                        || path.equals("/openapi/sales/order/issue-codes") || path.equals("/openapi/sales/order/discard-codes")) {
                    // 只读取已保存的原始行重新计算，客户端不提交金额、技术资料或审核参数。
                    ((ObjectNode) model.path("properties")).retain(List.of("id", "version"));
                    ((ObjectNode) model.path("properties")).putObject("id").put("type", "string");
                    model.set("required", Json.mapper().valueToTree(List.of("id", "version")));
                }
                if (path.equals("/openapi/order/material-plan/reservations")) {
                    // 与允许整单审批的原动作区分，匹配余料必须勾选本次需求行。
                    ((ObjectNode) model.path("properties")).retain(List.of("id", "version", "rows"));
                    model.set("required", Json.mapper().valueToTree(List.of("id", "version", "rows")));
                }
                if (path.equals("/openapi/project/bid/special-approval")) {
                    // 特批直接通过，不提交普通审核的选择值。
                    ((ObjectNode) model.path("properties")).retain(List.of("id", "version", "opinion"));
                    model.set("required", Json.mapper().valueToTree(List.of("id", "version", "opinion")));
                }
                if (path.equals("/openapi/project/bid/award")) {
                    // 整单和逐标段的结果互斥，不能同时给出。
                    model.set("oneOf", Json.mapper().valueToTree(List.of(
                            Map.of("required", List.of("passed")), Map.of("required", List.of("awards")))));
                }
            }
            if (body != null) {
                if (sales && path.endsWith("/adjust")) {
                    // 每次只允许调整数量或价格，动作由实际提交的字段决定。
                    ((ObjectNode) deref(type)).set("oneOf", Json.mapper().valueToTree(List.of(
                            Map.of("required", List.of("quantity")), Map.of("required", List.of("price")))));
                }
                if (type.path("$ref").asText().endsWith("/ProductItemFileReviewDTO")) {
                    // 图片行还需图片关系主键。附件直接以本款文件键定位，不接受图片关系主键。
                    boolean images = path.startsWith("/openapi/product/item/images/rows/");
                    var model = (ObjectNode) deref(type);
                    model.put("additionalProperties", false).set("required", Json.mapper().valueToTree(List.of("id", "version", "rows")));
                    var rows = (ObjectNode) model.path("properties").path("rows");
                    rows.put("minItems", 1).put("uniqueItems", true);
                    var row = (ObjectNode) deref(rows.path("items"));
                    var required = images ? List.of("imageId", "fileId", "version") : List.of("fileId", "version");
                    row.put("additionalProperties", false).set("required", Json.mapper().valueToTree(required));
                    ((ObjectNode) row.path("properties")).retain(required);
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
                        allowed.addAll(List.of("rowExtensions", "barcodes", "itemBrandIds", "skuCombinations"));
                        fields.set("itemBrandIds", Json.mapper().valueToTree(Map.of("type", "array", "minItems", 1,
                                "uniqueItems", true, "items", Map.of("type", "string"))));
                        var key = Map.of("type", "string");
                        fields.set("skuCombinations", Json.mapper().valueToTree(Map.of("type", "array", "minItems", 1,
                                "uniqueItems", true, "items", Map.of("type", "object",
                                        "required", List.of("itemColorId", "itemSizeId"),
                                        "properties", Map.of("itemColorId", key, "itemSizeId", key, "itemBrandId", key)))));
                    } else if (path.endsWith("/sku/price")) {
                        allowed.add("priceTargets");
                        fields.set("priceTargets", Json.mapper().valueToTree(Map.of("type", "array", "minItems", 1,
                                "uniqueItems", true, "items", Map.of("type", "object", "required", List.of("id", "version"),
                                        "properties", Map.of("id", Map.of("type", "string"),
                                                "version", Map.of("type", "integer", "minimum", 0))))));
                    }
                    fields.retain(allowed);
                    if (path.startsWith("/openapi/product/item/measurements/") || path.startsWith("/openapi/product/item/crafts/")) {
                        model.put("additionalProperties", false);
                    }
                }
                if (pricing && (path.endsWith("/purchase-imports") || path.endsWith("/purchase-imports/preview"))) {
                    // 两个入口共用 DTO，只有提交可省略选行，预览必须精确对应展示顺序。
                    var model = (ObjectNode) deref(type);
                    var required = new ArrayList<>(List.of("kind", "orderNos", "supplierId", "validFrom"));
                    if (path.endsWith("/preview")) required.add("rows");
                    model.set("required", Json.mapper().valueToTree(required));
                    var fields = (ObjectNode) model.path("properties");
                    var key = Map.of("type", "string");
                    var source = Map.of("type", "object", "required", List.of("orderId", "lineId", "version"),
                            "properties", Map.of("orderId", key, "lineId", key, "version", Map.of("type", "integer", "minimum", 0)));
                    fields.set("rows", Json.mapper().valueToTree(Map.of("type", "array", "minItems", 1, "maxItems", 100,
                            "uniqueItems", true, "items", source)));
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
                    || path.matches("/openapi/sales/order/(approveStyle|unapproveStyle|financeStyle|unfinanceStyle|closeLine|reopenLine|style-productions)");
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
                    || path.startsWith("/openapi/pageFields/materialDevelopment/")
                    || path.startsWith("/openapi/pageFields/workday/") || path.startsWith("/openapi/pageFields/mpsOrder/")
                    || path.startsWith("/openapi/pageFields/notice")
                    || path.startsWith("/openapi/pageFields/salesOrder/") || path.startsWith("/openapi/pageFields/stock") || path.startsWith("/openapi/pageFields/finance");
        }

        /**
         * 说明人力预览和写入时分别复核的上游接口、字段权限及来源版本。
         * @return 当前接口的授权和提交规则
         */
        private String capacityPlanNotes() {
            String source = "另授 GET /openapi/business/personnel/teams/{id} 和 GET /openapi/business/personnel/capacities/page。"
                    + "班组须启用并可查看 personnelTeam 的 name、disabled。日人力按记录范围读取，"
                    + "须可查看 personnelCapacity 的 teamId、workDate、people、hours、extraPeople、extraHours、personHours。";
            String range = verb.equals("GET")
                    ? "startDate 到 endDate 含首尾最多 31 个自然日，按日期升序仅返回已建档记录，预览不写入。"
                    : "仅提交同一班组 31 个自然日内勾选的 1 至 31 条记录。teamVersion 和各来源 id、version 取自最新预览。"
                    + "重复、越权或版本过期整批回滚。成功返回实际变更天数，未变化的行不推进版本。";
            if (!schedule) {
                return source + "须可查看 personnelTeam.hours 并可修改 personnelCapacity.hours。" + range
                        + (verb.equals("GET")
                        ? "逐日比较 hours 和 teamHours。仅 inheritHours 为 true 的日期可勾选。"
                        : "另授 PUT /openapi/business/personnel/capacities。days 只传日人力 id、version。"
                        + "只应用当前班组标准并重算人时，保留当日人数、增员和加时。包含手工工时或每人合计超过 24 小时则整批失败。");
            }
            String target = "班组须参与排程且可查看 personnelTeam.scheduled。另授 GET /openapi/production/schedule/capacities。"
                    + "需 partner:factory:query、partner:factory:lineQuery、basic:workday:query，"
                    + "可查看 partnerFactory 的 code、name，partnerFactoryLine.groupName 和 workday 的 day、kind。"
                    + "需 supply:schedule:capacityAdd 或 supply:schedule:capacityUpdate，"
                    + "可查看 supplySchedule 的 factoryId、lineId、bizDate、capacity、occupied、available、workers、shiftHours、minutesPerPiece。";
            return source + target + range + (verb.equals("GET")
                    ? "显式选择 factoryId 和所属 lineId。source 取已保存的工时，含手工日。target 为同日产能。"
                    + "未设置时无目标主键，已有目标仅 linked 为 true 且无排产时可刷新。休息日可维护配置，可用量仍为零。"
                    : "另授 PUT /openapi/production/schedule/workloads。days 每行的 source 只传日人力 id、version。"
                    + "首次配置省略行级 id、version，须有新增权并可编辑 supplyScheduleCreate 的 factoryId、lineId、bizDate、"
                    + "capacity、workers、shiftHours、minutesPerPiece。已有配置按原值同时传行级 id、version（允许 0），"
                    + "须有修改权并可编辑 supplySchedule 的 capacity、workers、shiftHours、minutesPerPiece。"
                    + "同一日人力只可绑定一条产线，已有排产、独立配置或绑定其他来源均不可覆盖。"
                    + "按当日保存值计算，人数含增员最多 99999，每人工时含加时最多 24 小时。"
                    + "日产能为 personHours × 60 ÷ minutesPerPiece 向下取整，不改排产单。");
        }

        /**
         * 产线排期按真实操作说明各自的并发和权限条件。
         * 执行流程：识别产能维护或查询 -> 区分拆分、顺延与锁排 -> 导出沿用排产筛选。
         * @return 当前排期操作的输入约束与生效边界
         */
        private String scheduleNotes() {
            if (path.endsWith("/workloads/personnel")) return capacityPlanNotes();
            if (path.endsWith("/workloads")) return "按所选加工厂、生产线逐日设置工时，1 至 93 天。"
                    + "新增省略 id 和 version，修改同时传入已有配置的 id 和 version。按当日 workers × shiftHours × 60 ÷ minutesPerPiece 向下取整。"
                    + "已有排产的日期不能调整，手工修改实际生效后解除该日与班组日人力的绑定。成功返回实际变更的天数。";
            if (path.endsWith("/macro-plans")) return "按工厂、产线和起止日查询。period 为 DAY、WEEK 或 MONTH。"
                    + "产能和占用按产线统计，plans 仅列通过排产、订单和款号授权的明细。";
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
                // 采购衍生标识只读，手工报价不关联采购来源。
                if (saved) row.putAll(Map.of("status", "APPROVED", "purchaseDraft", false, "disableAllowed", true));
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
            if (path.startsWith("/openapi/mps/sample")) {
                if (path.endsWith("/returns")) return Map.of("date", "2026-12-31", "employeeId", "10002",
                        "autoApprove", false, "records", List.of(Map.of("id", "10011", "version", 1, "quantity", "1")));
                if (path.equals("/openapi/mps/sample") && verb.equals("POST")) {
                    return Map.of("date", "2026-12-31", "employeeId", "10002", "warehouseId", "10005", "lotId", "10007",
                            "quantity", "2", "purpose", "INSPECTION", "inspection", "INTERNAL");
                }
                if (path.equals("/openapi/mps/sample") && verb.equals("PUT")) {
                    return Map.of("id", "10011", "version", 0, "remark", "拍摄后当日归还");
                }
                return Map.of("records", List.of(Map.of("id", "10011", "version", path.endsWith("/revocations") ? 1 : 0)));
            }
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
                return Map.of("id", "10001", "version", 1, "sampleId", "10002", "sampleVersion", 2, "lineIds", List.of("10003"),
                        "designToItem", false, "generateSkus", false);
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
                // 多批签收后定位单次签收，版本取签收后的送货单。
                if (path.endsWith("/delivery-cancellations")) delivery.putAll(Map.of("inboundId", "10002", "version", 2));
                return delivery;
            }
            if (path.startsWith("/openapi/stock/sale/reviews/") || path.matches("/openapi/stock/allocate/(shipments|transfers)")) {
                var dispatch = new LinkedHashMap<String, Object>();
                dispatch.put("documents", List.of(Map.of("id", "10001", "version", 1)));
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
            if (pricing && (path.endsWith("/purchase-imports") || path.endsWith("/purchase-imports/preview"))) {
                return Map.of("kind", "FABRIC_PURCHASE", "orderNos", List.of("DEMO-CG-01"), "supplierId", "10002", "validFrom", "2026-12-29",
                        "rows", List.of(Map.of("orderId", "10003", "lineId", "10004", "version", 1)));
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
                                "quantity", 13, "unitName", fabric ? "米" : "个")));
            }
            if (cost) {
                // 写入只提交预览的并发条件，结案另填说明，任何请求都不接受来源或金额。
                if (path.endsWith("/allocations") || path.endsWith("/closures") || path.endsWith("/reopenings")) {
                    var body = new LinkedHashMap<String, Object>(Map.of("id", "10001", "version", 2, "revision", 1,
                            "seq", path.endsWith("/allocations") ? 0 : path.endsWith("/closures") ? 1 : 2,
                            "fingerprint", "c".repeat(64)));
                    if (path.endsWith("/closures")) body.put("reason", "已核对当期分摊");
                    return body;
                }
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
            if ((path.matches("/openapi/order/[^/]+") || path.equals("/openapi/order/production-order/mps")
                    || path.equals("/openapi/order/production-order/sample-transfers"))
                    && !verb.equals("DELETE") && deref(type).path("properties").has("lines")) {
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
                if (path.endsWith("/production-order") || path.endsWith("/production-order/mps") || path.endsWith("/production-order/sample-transfers")) {
                    if (path.endsWith("/mps")) body.put("externalNo", "DEMO-EXT-01");
                    if (path.endsWith("/production-order")) {
                        // 与款号详情中的当前许可、选款版本和实际配码保持一致。
                        body.put("itemVersion", 1);
                        line.put("itemId", "10001");
                    }
                    line.put("color","藏青");
                    line.put("colorNameEn", "Navy");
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
            if (path.endsWith("/product/item/sku")) {
                return Map.of("id", "10001", "version", 1, "skuCombinations", List.of(Map.of("itemColorId", "10002", "itemSizeId", "10003")));
            }
            if (path.endsWith("/product/item/sku/price")) {
                return Map.of("id", "10001", "version", 1, "priceTargets", List.of(Map.of("id", "10004", "version", 1)));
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
                case "/openapi/basic/warehouse-rule/imports" -> Map.of("name","成品入库默认仓","business","selfin",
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
            // 生成凭证必须选择模板，并且只能使用完整的单一来源或一组来源。
            if (path.equals("/openapi/accounting/voucher/generate")) {
                // 来源与版本成对提交，不允许只传其一再混入合并来源。
                model.set("required", Json.mapper().valueToTree(List.of("templateId", "templateVersion")));
                model.set("oneOf", Json.mapper().valueToTree(List.of(
                        Map.of("required", List.of("sourceId", "sourceVersion"), "not", Map.of("required", List.of("sources"))),
                        Map.of("required", List.of("sources"), "not", Map.of("anyOf", List.of(
                                Map.of("required", List.of("sourceId")), Map.of("required", List.of("sourceVersion"))))))));
                return;
            }
            // 仅 JsonAnySetter 接收的业务键需要补足，动作 DTO 沿用原有声明。
            List<String> header;
            List<String> line = List.of();
            switch (path) {
                case "/openapi/finance/tradefee" -> {
                    header = new ArrayList<>(List.of("declarePrice", "feeId", "feeAmount", "voucher", "remark"));
                    if (verb.equals("POST")) {
                        // 船次与港口只在按方数分摊时填写，单批来源仍使用原契约。
                        header.addAll(List.of("kind", "sourceId", "sourceLineId", "voyage", "departurePortId", "arrivalPortId"));
                    } else {
                        // 已保存的申请不能改绑来源或再次拆分。
                        ((ObjectNode) model.path("properties")).remove(List.of("allocations", "sourceVersion", "sourceLineIds"));
                    }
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
            if (path.equals("/openapi/project/bid")) {
                // 结算和保证金由投标业务单独校验，不进入设计企划的录入白名单。
                fields.putObject("closingRequired").put("type", "boolean");
                fields.putObject("depositAmount").put("type", "string");
            }
            if (!line.isEmpty()) {
                var row = (ObjectNode) deref(fields.path("lines").path("items")).path("properties");
                for (String key : line) row.putObject(key).put("type", key.equals("sourceVersion") ? "integer" : "string");
            }
        }

        /**
         * 执行流程：建立详情主从模型 -> 定制单声明技术资料 -> 企划与投标分别限定独有的分配、合同和退回记录。
         * @param data 当前单据详情的开放接口数据模型
         */
        private void describeTechnicalAndProject(ObjectNode data) {
            // 保留映射可扩展性，订单和项目有共同的单据主键、客户、交期及版本字段。
            var header = data.putObject("properties");
            for (String key : List.of("id", "name", "customerId", "dueDate")) header.putObject(key).put("type", "string");
            header.putObject("version").put("type", "integer");
            // 主键及业务数值以字符串展示，未授予的明细字段可整键省略。
            var line = header.putObject("lines").put("type", "array").putObject("items").put("type", "object").putObject("properties");
            for (String key : List.of("id", "quantity", "lineRemark")) line.putObject(key).put("type", "string");
            if (path.startsWith("/openapi/order/custom/")) {
                header.putObject("kind").put("type", "string");
                line.putObject("skuId").put("type", "string");
                line.putObject("productionVersion").put("type", "integer");
                line.putObject("productionLineId").put("type", "string");
                // 技术资料对应保存时的款号版本，各组复查来源字段和附件授权。
                var section = header.putObject("technicalData").put("type", "array")
                        .putObject("items").put("type", "object").putObject("properties");
                section.putObject("itemCode").put("type", "string");
                section.putObject("version").put("type", "integer");
                for (String key : List.of("measurements", "crafts", "operations", "attachmentFiles")) {
                    section.putObject(key).put("type", "array").putObject("items").put("type", "object");
                }
                return;
            }
            // 仅企划有分配设计师的动作，投标行另含分标结果和结算单价。
            boolean design = path.startsWith("/openapi/project/design/");
            for (String key : (design ? ProjectKind.design : ProjectKind.bid).columns) line.putObject(key).put("type", "string");
            header.putObject("employeeId").put("type", "string");
            if (design) {
                for (String key : List.of("series", "designerId", "designerIdLabel")) line.putObject(key).put("type", "string");
                return;
            }
            for (String key : List.of("specialReason", "contractNo", "deliveryDate", "depositAmount", "contractAmount", "returnedAmount")) {
                header.putObject(key).put("type", "string");
            }
            header.putObject("closingRequired").put("type", "boolean");
            line.putObject("passed").put("type", "boolean");
            for (String key : List.of("orderPrice", "orderAmount", "opinion")) line.putObject(key).put("type", "string");
            // position 为按原始追加顺序确定的撤销定位值，撤销不改变后续记录顺序。
            var refund = header.putObject("depositReturns").put("type", "array")
                    .putObject("items").put("type", "object").putObject("properties");
            refund.putObject("position").put("type", "integer");
            refund.putObject("returnDate").put("type", "string");
            refund.putObject("amount").put("type", "string");
            refund.putObject("reversed").put("type", "boolean");
            refund.putObject("attachment").put("type", "object");
        }

        /**
         * 执行流程：匹配实际授权键 -> 补充跨档案来源、批量上限和版本要求，未定制的动作保留通用说明。
         * @param key 目录已注册的请求方法及路径
         * @return 该动作在基础字段模型之外的业务条件
         */
        private String actionNotes(String key) {
            return switch (key) {
                case "GET /openapi/basic/freight/matches" -> "currencyId 指定有效币种，已设币种的报价必须匹配。未标币种时需经办人复核。";
                case "PUT /openapi/basic/pallet" -> "改绑库位复核原仓、目标仓和占用。非空托盘仅限同仓，另验装箱权限与箱件。";
                case "GET /openapi/sales/packaging/{id}/snapshots", "PUT /openapi/sales/packaging/status" ->
                        "启用时保存当期主表扩展值，回看历史版本时按当前权限裁剪。";
                case "GET /openapi/business/personnel/capacities/standards",
                        "PUT /openapi/business/personnel/capacities/standards" -> capacityPlanNotes();
                case "GET /openapi/business/personnel/capacities/page", "GET /openapi/business/personnel/capacities/{id}" ->
                        "inheritHours 跟随 hours 查看权，表示该日是否允许应用班组标准。personHours 为人数含增员乘以每人工时含加时。";
                case "POST /openapi/business/personnel/capacities" -> "endDate 可选。起止日均计入，最多 31 天。"
                        + "weekdays 可按周一至周日（1 至 7）筛选。重复日期整批回滚，返回首个命中日期的主键。"
                        + "省略 hours 则继承班组标准，显式填写则固定当日工时。";
                case "PUT /openapi/business/personnel/capacities" -> "省略 hours 保留原工时和继承状态。"
                        + "有权修改时传入数值即固定当日工时，和班组标准相同时也生效。传 null 恢复继承，需可查看班组标准。";
                case "POST /openapi/attendance/record/batch" -> "另授 POST /openapi/attendance/record。items 每批 2 至 100 名不同员工，每人一单。逐单验权，失败整批回滚。";
                case "PUT /openapi/attendance/summary/freeze", "PUT /openapi/attendance/summary/release" ->
                        "period 传 yyyy-MM 或 yyyy-MM-dd。读取同一员工及期间的最新汇总，原样传 version 和 revision，日与月分别办理。";
                case "POST /openapi/performance/account" -> "额外奖励允许指定正整数 bonusTerm。省略按第一期登记，保存后不可更改。";
                case "POST /openapi/performance/account/bonus-batches", "POST /openapi/performance/account/generation-batches",
                        "PUT /openapi/performance/account/approval-batches" -> "rows 为 1 至 100 条单笔请求。另授权对应单笔路径。"
                        + "逐行核对来源和版本，失败整批回滚，成功按提交顺序返回字符串主键。";
                case "GET /openapi/product/item/{id}" ->
                        "orderAllowedFlag 为只读下单许可，独立于审核和设计状态。orderAllowedTime 需同时能查看许可及时间，取消后为空。";
                case "GET /openapi/product/item/page", "GET /openapi/product/item/exports" ->
                        "按布尔值 orderAllowedFlag 筛选下单许可，省略时不限制。筛选或排序许可须能查看许可，按 orderAllowedTime 筛选或排序还须能查看时间。"
                        + "按 formalTime 筛选或排序须同时能查看设计阶段和转正时间。";
                case "PUT /openapi/product/item/images/rows/approve", "PUT /openapi/product/item/images/rows/revoke",
                        "PUT /openapi/product/item/attachments/rows/approve", "PUT /openapi/product/item/attachments/rows/revoke" ->
                        (key.contains("/images/") ? "须查看 productItem.images、imagesApprovedFlag 和 productItemImage.approvedFlag。"
                                + "从 images 取图片行 id 作为 imageId，同时传 fileId。"
                                : "须查看 productItem.attachments、attachmentsApprovedFlag 和 productItemAttachment.approvedFlag。"
                                + "从 attachmentReviews 取 fileId，不传 imageId。")
                        + "传款号 id、主档 version、非空 rows，内建款加 ownerSetId。每行带原关系版本 version，所有主键用字符串。"
                        + "同款同组不重复选择。款号须启用且整组未审，任一行冲突整批回滚。成功后重读主档和行版本。";
                case "PUT /openapi/product/item/measurements/approve", "PUT /openapi/product/item/measurements/revoke",
                        "PUT /openapi/product/item/crafts/approve", "PUT /openapi/product/item/crafts/revoke" ->
                        (key.contains("/measurements/") ? "须能查看 productItem.measurements 和 productItem.measurementsApprovedFlag。"
                                : "须能查看 productItem.crafts 和 productItem.craftsApprovedFlag。二次工艺独立维护。")
                        + "只传款号字符串主键 id 和最新整数版本 version，内建子款另传 ownerSetId。须在原操作范围内且款号启用。"
                        + "审核前先保存非空资料，审核后固定及动态列均锁定。撤审只解锁本组。成功时 data 为空，下次操作先刷新主档版本。";
                case "PUT /openapi/product/item/formalizations" ->
                        "按 rows 传入 1 至 500 款启用、未审且未送审的独立设计款 id 和最新 version。"
                        + "默认保留原号，按原主键转正并记 formalTime。单款可填 itemCode，或传 autoGenerateItemCode=true 逐款发号。"
                        + "改号另需开放 PUT /openapi/product/item、修改权限及款号读写、设计号查看权。空设计号以原码补入，另需该列编辑权。"
                        + "已允许下单、已有规格或单据占用须保留原号。generateSkus=true 另需开放 POST /openapi/product/item/sku"
                        + " 及原规格生成和条码权限，按新号和启用的色码、品牌补齐原款规格。任一项失败整批回滚，成功后重读版本。";
                case "PUT /openapi/product/item/designs" ->
                        "已占用或已投产的正式款不能退回设计。未使用的规格按原主键、条码和状态保留，不改号，不清除最近转正时间。";
                case "PUT /openapi/product/item/order-allowances", "PUT /openapi/product/item/order-cancellations" ->
                        "须有 productItem.orderAllowedFlag 查看权。rows 只传 1 至 500 个不同款号的字符串主键 id 与最新整数版本 version。"
                        + "仅限操作范围内已启用、未送审报价的非内建款号。与审核和设计状态独立，不生成或撤销订单。"
                        + (key.endsWith("/order-allowances") ? "仅限尚未允许下单的款号，成功后记录允许下单时间。"
                        : "仅限已允许下单的款号，成功后清空允许下单时间。")
                        + "任一项不符整批回滚。成功时 data 为空，下一次操作前重新查询款号版本。";
                case "PUT /openapi/product/item", "PUT /openapi/product/item/category", "PUT /openapi/product/item/pictures",
                        "PUT /openapi/product/item/volumes", "PUT /openapi/product/item/generated-colors",
                        "PUT /openapi/product/item/material/sample" -> "已允许下单的款号须先取消下单，再取最新版本编辑。";
                case "PUT /openapi/material/item/merger", "PUT /openapi/material/item/references",
                        "PUT /openapi/material/accessory/merger", "PUT /openapi/material/accessory/references" ->
                        "若操作会改动款号用料，已允许下单的目标款号须先取消下单。";
                case "PUT /openapi/product/item/corrections" -> "下单许可不赋予强改资格，仍限已审核、启用、未送审报价的非内建款号。";
                case "PUT /openapi/product/item/peers" -> "仅同步同分类款号。已允许下单的目标须先取消下单。peerFields 省略时只同步 designDescription。"
                        + "所选字段必须有值且可查看和修改，目标逐个传最新版本。";
                case "GET /openapi/product/item/{itemId}/tech/{group}", "PUT /openapi/product/item/{itemId}/tech/{group}" ->
                        "standard 行的 packPartId 引用已保存的套装组成行。主包装留空，子包装须有同分类、同款色主行。";
                case "GET /openapi/product/pattern/{id}/size-ratios" ->
                        "按当前版单主键读取本款尺码及单独保存的系数。另授 GET /openapi/product/pattern/{id} 和 GET /openapi/product/item/{id}。"
                        + "version 为版单版本，itemVersion 为款号版本。itemSizeId 为本款尺码行主键，itemSizeVersion 为对应行版本。"
                        + "总数 total 另受合计权限约束。未填写的系数为空，零为已录入值。";
                case "PUT /openapi/product/pattern/{id}/size-ratios" ->
                        "只修改未审版单。另授 GET /openapi/product/pattern/{id}/size-ratios 及其两个原单详情权限。"
                        + "传版单 version、款号 itemVersion 和 1 至 1000 条变更。每行传 itemSizeId、itemSizeVersion。"
                        + "设置时 coefficient 为非负十进制文本，整数最多十二位、小数最多四位。清除时传 remove=true 且不传 coefficient。"
                        + "遗漏行保留。整批一次提交，成功返回版单主键，请回读版本。";
                case "GET /openapi/product/pattern/{id}/size-ratios/import-template",
                        "POST /openapi/product/pattern/{id}/size-ratios/imports/excel",
                        "POST /openapi/product/pattern/{id}/size-ratios/imports" ->
                        "仅处理指定未审版单。查询参数 version 和 itemVersion 为版单和款号当前版本。"
                        + "另授 GET /openapi/product/pattern/{id}/size-ratios 及其两个原单详情权限。"
                        + "导入列依次为款号编码、版号、版次、本款尺码编码、尺码系数、导入系数合计。编码须精确匹配当前款号的可用尺码。"
                        + "可选合计只计算本次文件内系数。未列尺码保持不变。整批通过后自动保存，纠错需重传全部行。";
                case "POST /openapi/product/pattern/ie-copies" -> "只改未审且未引用工艺库的目标版单。id、version 标识目标，"
                        + "sourceId、sourceVersion 标识不同来源。lineIds 必填 1 至 200 个来源动作主键，按来源顺序复制，"
                        + "targetLineIds 按原顺序传目标全部动作主键，空目标传空数组。replace=false 追加，true 覆盖非空目标，"
                        + "已审组及有动态值的原行禁止覆盖。新动作按当前公司精度计价，不带入动态值及审批。"
                        + "另授 GET /openapi/product/pattern/{id} 和 GET /openapi/product/item/{id}，"
                        + "来源引用工艺库时再授 GET /openapi/product/craft-bank/{id}。成功返回目标主键，须重读目标版本。";
                case "PUT /openapi/product/craft-bank/approveNode", "PUT /openapi/product/craft-bank/unapproveNode",
                        "PUT /openapi/product/pattern/approveNode", "PUT /openapi/product/pattern/unapproveNode" ->
                        "传档案主键、最新版本和已保存动作行 lineId，对该行所在节点整组生效。";
                case "PUT /openapi/product/item/quotations", "PUT /openapi/product/item/quotation-withdrawals" ->
                        "公司启用申请转报价时，复核申请与款号并按客户和用料生成报价草稿。撤回前须先作废关联报价。";
                case "POST /openapi/sample/wage/batches" -> "同一样品订单、员工和工作号不得重复计薪。"
                        + "进度来源可按公司配置传已审同款 patternId 和 patternVersion 取价，此时不再传 price。";
                case "GET /openapi/sample/schedule/orders/{id}/progress" -> "id 为已审样品订单主键。另授样品订单、样板排期和进度详情。"
                        + "从生产订单转入时另授生产订单详情。按可见节点和人员汇总已审来源，"
                        + "双方有权的配码任务另按原行分组并显示 orderLineName、scheduleLineName。无键历史保留原汇总。"
                        + "默认不返回 reports。details=true 时另验进度单号查看权，按业务日降序附上同组逐次报工。"
                        + "每行含字符串主键 id、业务日 date、单号 number、原行序 seq 和字符串件数 quantity。历史缺日期时排末。";
                case "GET /openapi/sample/order/{id}/processing-source" -> "仅已审且尚无有效外协加工单的样单可预览。"
                        + "逐行保留主键和版本。另授 GET /openapi/sample/order/{id}。";
                case "POST /openapi/sample/order/processing-drafts" -> "提交样单及原配码版本和一张真实加工草稿。"
                        + "须保留样单指定的工厂和所有配码、件数，显式选择启用的外发工序。另授 GET /openapi/sample/order/{id}、"
                        + "GET /openapi/sample/order/{id}/processing-source、POST /openapi/cooperation/process 和 GET /openapi/cooperation/process/{id}。"
                        + "不自动审核或通知。草稿、已审占用，作废或删除后可重转。";
                case "GET /openapi/sample/quote/{id}/production-materials" -> "传报价当前 version。已绑定报价限其原生产单，"
                        + "未绑定时首次可省略生产单，另选时同时传 productionOrderId、productionOrderVersion。"
                        + "另授报价、生产单、款号和实际使用的面辅料详情。只列出已授权且客户、款号、色码、PO、物料及单位可核实的行。"
                        + "ADD 可新增，UPDATE 可显式覆盖，SAME 无变化，CONFLICT 须人工核对。";
                case "PUT /openapi/sample/quote/production-materials" -> "仅限当前报价草稿和同客户同款已审且无待批调整的生产订单。"
                        + "另授本项预览、报价、生产单、款号和相应面辅料详情。选择 1 至 500 行，只传各单与 BOM 原行主键、版本。"
                        + "更新传原报价 lineId、lineVersion 和 replace=true，新增不传报价行标识或版本且 replace=false。"
                        + "不改未选内容，不删除旧行，不绑定新来源。原单耗、损耗率与单价按同单位核算，重新计算报价及利润。";
                case "PUT /openapi/sample/quote/labor-cost" -> "仅限已保存的报价草稿。工序用量必须为正、工价非负，"
                        + "各行相乘四舍五入至八位小数再汇总，覆盖工费并重算利润及币种。";
                case "POST /openapi/order/production-order", "PUT /openapi/order/production-order" ->
                        "直接新建或复制时先选一个真实款号，全部 lines 共用同一 itemId。可另授 GET /openapi/product/item/{id} 选款。"
                        + "传选款时的 itemVersion，版本变化返回 30038。旧调用省略该值仍在锁内核对来源。编辑另传原单 id 和 version。"
                        + "新增、换款、换色码时须有款号、款色、款码、规格及其启停查看权。color、sizeName 使用本款有效编码或名称，"
                        + "同名颜色另传 colorCode。已有规格时只能使用启用的组合。相同色码可按不同 PO 或交期分行，数量为正整数。"
                        + "有订单规格与条码授权时，可在行内传当前 skuId 和 skuVersion，服务端按真实主键核对款色码、品牌和版本。"
                        + "不传保留原记录，新行不自动匹配。原行清空须两项同时传 null。订单行的 skuBarcode 和 skuRecorded 仅供读取。"
                        + "公司启用 itemOrders 后，新建、新增行、换款或重新配码会检查下单许可。历史多款及来源转单沿用原有规则。";
                case "POST /openapi/order/production-order/imports", "POST /openapi/order/production-order/imports/excel",
                        "POST /openapi/order/production-order/mps", "POST /openapi/sales/order/produce",
                        "POST /openapi/sales/order/style-productions", "PUT /openapi/order/custom/produce" ->
                        "公司启用 itemOrders 时，新建生产订单、新增行或原行换款须逐款检查下单许可。样品和销售的免查设置不适用于生产订单。";
                case "POST /openapi/sample/order", "PUT /openapi/sample/order", "PUT /openapi/project/design/transfer" ->
                        "启用 itemOrders 且未启用 apsOrders 时，新建样品订单或更换单头款号须检查下单许可。同款增删色码不重新检查。";
                case "POST /openapi/sales/order", "PUT /openapi/sales/order",
                        "POST /openapi/sales/order/imports", "POST /openapi/sales/order/imports/excel" ->
                        "启用 itemOrders 且未启用 imsOrders 时，新建销售订单、新增行或原行换款须检查下单许可。同款换色码不重新检查。";
                case "POST /openapi/order/production-order/sample-transfers" -> "启用 itemOrders 时，样品订单即使免查，转生产仍须检查款号下单许可。"
                        + "查询参数传已审样品订单主键及最新版本。可选的 sampleSections 指定 productionBom、measurements 或二者用英文逗号分隔。"
                        + "从 forTransfer=true 的 sampleTechnical 预览取对应整组，去掉只读 materialLabel 后按原序写入正文。"
                        + "尺寸须另填 sizeUnit，用料 quantity 为每件单耗，命中生产阶梯时以生效损耗率复算整单用量。"
                        + "正文与新增生产订单一致，保留原客户、款号和全部配码，数量可放大。另授 GET /openapi/sample/order/{id} 和 POST /openapi/order/production-order。";
                case "GET /openapi/order/production-order/snapshots" -> "套装传 childItemId 时复核当前套装组成及子款范围，仅返回子款用料，不带尺寸。";
                case "POST /openapi/order/material-plan/reservations" -> "传生产订单主键、版本及 1 至 500 个不重复的物料计划行。"
                        + "另授 GET /openapi/order/material-plan/page。按启用的自动化另授 Hold 或 Transit 新增及实际触发的审核操作。";
                case "PUT /openapi/order/custom/technical-snapshot" -> "传已保存的草稿主键及版本。另授 GET /openapi/product/item/{id}，"
                        + "复核客户、规格及销售来源。按款号版本带入有权资料，详情读取 technicalData。";
                case "GET /openapi/order/track/page", "GET /openapi/order/track/exports", "GET /openapi/order/track/{id}" ->
                        "milestoneName 精确匹配生产单节点快照，省略取首个未完成节点。"
                        + (path.endsWith("/{id}") ? "" : "milestoneLate 筛选是否逾期未完成，指定后排除无节点的记录。"
                        + "split=true 且 skuDetail=true 时按真实订单行展示已选规格，不可同时按厂汇总。"
                        + "需原单规格、款号、条码和进度明细查看权。skuRecorded=false 表示未记录，无权或来源受限时不提供条码。");
                case "PUT /openapi/project/bid/special-approval" -> "仅限待审批项目，要求最新版本及特批意见。";
                case "PUT /openapi/project/design/allocations" -> "仅限企划草稿。提交全部现有明细的行主键、系列和已授权的设计师主键。";
                case "PUT /openapi/project/bid/award" -> "整单传 passed，逐标段传 awards，二选一。逐标段须提交所有行主键和结果，任一中标即为中标。";
                case "PUT /openapi/project/bid/contract" -> "仅登记已中标的全部标段，逐行传主键与合同单价，合同金额由服务器计算。";
                case "POST /openapi/project/bid/deposit-returns" -> "使用最新项目版本登记退回金额、日期和已上传凭据的文件主键。";
                case "PUT /openapi/project/bid/deposit-returns/reversal" -> "按项目主键、当前版本和退回记录的 position 办理撤销。";
                case "POST /openapi/sales/order/transitions/approve", "POST /openapi/sales/order/transitions/reopen",
                        "POST /openapi/sales/order/approveStyle", "PUT /openapi/sales/order/adjust" ->
                        "公司启用客户授信控制时按本位币复核授权额度，超限整单拒绝。"
                        + (key.endsWith("/approve") || key.endsWith("/approveStyle")
                        ? "审核联动生成生产订单时，启用 itemOrders 后仍须检查下单许可，销售免查设置不适用于生产订单。" : "");
                case "POST /openapi/sales/order/closeLine", "POST /openapi/sales/order/reopenLine" ->
                        "公司启用结案转调拨时另授配货结案、转仓及调拨新增。恢复时另授配货恢复和未处理调拨草稿作废。已处理调拨须先冲销并作废。";
                default -> "";
            };
        }

        /**
         * 按实际业务入口说明组合校验和审批限制。
         * 执行流程：区分账户明文与动态定义 -> 按业务模块列出来源、状态及版本约束，未知模块不追加说明。
         * @return 当前操作的补充说明
         */
        private String supplierNotes() {
            if (path.endsWith("/references")) return "供方引用沿用原业务的档案和办理范围。";
            // 同一账号分别申请原文路径与查看权限，普通查询继续脱敏。
            if (path.endsWith("/plaintext")) return "按单条记录核验账户或变更单归属、字段查看权并留痕。不要记录响应正文。";
            // 说明字段须按原单状态和发布版本保存，不能借用通用写入绕过审批。
            if (path.startsWith("/openapi/pageFields/")) return "仅查询已发布的有权字段定义，填值随原业务提交。";
            // 路径已在目录中登记，按业务前缀选择当前操作需要的约束。
            return switch (path.split("/")[3]) {
                case "directory" -> "按完整分类路径和规范编码判重。原物料节点与规范分类主键不可混用，修改传最新版本，预检不落库。"
                        + "联查物料和工艺分别需 GET /openapi/material/category/page、GET /openapi/product/craft/page。"
                        + "统计家数另需 GET /openapi/srm/relation/page 及相应的 GET /openapi/partner/supplier/page 或 GET /openapi/partner/factory/page。"
                        + "查询可选家数另需 GET /openapi/srm/profile/page。";
                case "profile" -> "archiveType 为 1 表示供应商，2 表示加工厂。已有档案申请须带档案和扩展版本，审批使用申请版本。"
                        + switch (path) {
                    case "/openapi/srm/profile/admissions" -> "准入指定唯一主要分类。校验通过直接归档生效，返回申请主键，不另送总监或财务。";
                    case "/openapi/srm/profile/changes" -> "变更校验通过直接归档生效。供应商调整分类时同时传完整的 categoryIds、primaryCategoryId"
                            + " 和原详情的 categoryVersions，含已解除项。另授 GET /openapi/srm/relation/archive/{archiveId} 及实际涉及的组合操作。"
                            + "未调整分类或加工厂资料变更时省略这三项。";
                    case "/openapi/srm/profile/statuses", "/openapi/srm/profile/decision" ->
                            "启停清退按单家申请，由供应链总监岗位全员会签后交设计总监。无该岗位时使用指定的供应链总监。每次办理前重读申请版本。";
                    case "/openapi/srm/profile/finance" -> "仅办理历史申请已分派的财务节点。新准入和资料变更无需另行财务复核。";
                    case "/openapi/srm/profile/{id}" -> "另授 GET /openapi/srm/relation/archive/{archiveId} 及关联查询后，"
                            + "有权查看分类及主次时，categoryVersions 按分类主键返回当前组合版本，含已解除项。"
                            + "没有读取组合的权限时仍可查询原档，未返回版本不能当成空组合。";
                    default -> "准入和资料变更新申请直接归档，历史在审申请按原分派办理。";
                };
                case "relation" -> "供货范围按档案和规范分类唯一。变更时使用组合版本，办理申请使用申请版本。"
                        + "外部供方的组合维护、审批和交接仅由原应用按授权办理，代办不改变应用归属。"
                        + "MATERIAL 和 PURCHASE 供方均可维护组合，采购引用另验采购资格。"
                        + switch (path) {
                    case "/openapi/srm/relation/changes/state" -> "由当前维护人发起。两中心指定评分审批人发起时由本人审批，其他申请由所在部门负责人审批。"
                            + "同时设为主要分类时，replacementId 传本次 relationId，另授 POST /openapi/srm/relation/changes/primary，targetState 可传原状态。";
                    case "/openapi/srm/relation/changes/transfer", "/openapi/srm/relation/acceptance" ->
                            "交接由新维护人本人确认，只移交当前组合及其未完成的评估任务。";
                    default -> "新增、切主、解除、恢复校验通过直接生效。交接由接手人确认。";
                };
                case "rules" -> path.endsWith("/settings")
                        ? "公司共享。按中心部门和是否含下级匹配评分人，devApproverId、supplyApproverId 分别指定审批人。"
                        + "开发中心审批人还办理非最低价定标、换标和重报。adminTrial 为只读标志，开放平台不启用管理员演练。"
                        : "公司共享。新增完整十项和六档门槛，示例权重及覆盖率仅供试算。发布使用草稿最新版本，重算仅限生效版本。";
                case "score" -> "按组合与中心授权。按部门范围匹配评分中心，管理员可在已配置的中心间选择。每个中心独立提交并交本中心指定审批人。"
                        + "提交使用当前评分版本和规则主键。审批用申请版本，复核新试算后用 currentVersion 确认 confirmVersion。"
                        + "申请详情分别返回批准能力 canApprove 和退回或驳回能力 canReturnOrReject。后者不授予批准权。";
                case "review" -> switch (path) {
                    case "/openapi/srm/review/incidents/page" -> "仅返回有权查看且补扫失败的供货组合，重试使用组合主键和版本。";
                    case "/openapi/srm/review/scan-retries" -> "传补扫失败的组合主键及最新版本。只重试该组合，核对 processed 和 failed。";
                    case "/openapi/srm/review/retries" -> "传评估任务主键及最新版本。复核提醒阶段和公司开关后重试，实际发送数见 sent。";
                    default -> "只处理有权任务。评估沿用分类评分审批，首评不能保持原分。批量保持逐行核对主键和版本，分别检查 success。";
                };
                case "evidence" -> "按组合查询，日期含首尾，最多 366 天。来源权限单独校验，未返回样本数不能推断为零。";
                case "selection" -> switch (path) {
                    case "/openapi/srm/selection/editions" -> "另授 GET /openapi/srm/selection/page，复核原报表和发生时间查看权。"
                            + (verb.equals("GET") ? "按 report 和可选 scene 查本人最近 100 个版本。"
                            : "按当前筛选封存物料或采购明细 DETAIL、未选比例 RATIO 或等级分布 DISTRIBUTION。返回版本主键。");
                    case "/openapi/srm/selection/page", "/openapi/srm/selection/exports" -> "按 report 验权。categoryName 精确匹配历史分类名。回看时另授 GET /openapi/srm/selection/editions，"
                            + "传 editionId，使用封存时的报表、场景和分组。比例可下钻 DETAIL，分布可下钻 PARTNERS。导出为 XLSX。";
                    case "/openapi/srm/selection/status" -> "scene 为 BID_REMINDER 时还需询价查询和截止日期查看权。";
                    default -> "候选按物料、采购或询价场景核对，采购取全部行的交集。";
                };
                case "bid" -> "按需求行和报价轮次复核，操作传询价单最新版本。代录报价须在截止前。转采购价草稿另需 POST /openapi/material/pricing。"
                        + switch (path) {
                    case "/openapi/srm/bid/artworks" -> "另授 POST /openapi/srm/bid。用样品与分类上传绣花图稿，仅限小于 10 MiB 的 JPG、JPEG、PNG 或 WebP，"
                            + "媒体类型须与扩展名一致。返回的 id 填入 EMBROIDERY 行的 artworkId。";
                    case "/openapi/srm/bid/proofs" -> "另授 POST /openapi/srm/bid/quote。用询价与分派主键上传报价凭证，仅限小于 10 MiB 的 JPG、JPEG、PNG、WebP 或 PDF，"
                            + "媒体类型须与扩展名一致。返回的 id 填入报价的 proofId。";
                    case "/openapi/srm/bid/{id}/files/{fileId}" -> "另授 GET /openapi/srm/bid/{id}。仅下载当前可见且已绑定的文件。";
                    // 转价资格按报价授权，换标审批的拟中标供方可以不同于原供方。
                    case "/openapi/srm/bid/{id}" -> "仅 quotes[].canTransferPricing 为 true 的供应商报价可作为采购价来源，"
                            + "换标审批核对拟中标报价。仍须核实定标状态及应用授权。加工厂中标只可关联同厂已审外协单，绣花需求仅限绣花工序。";
                    case "/openapi/srm/bid/files/{fileId}" -> "仅回收本应用当前执行人上传且未绑定的文件，须保留相应业务权限。";
                    case "/openapi/srm/bid" -> "绣花图稿使用 POST /openapi/srm/bid/artworks 上传，返回的 id 填入 lines[].artworkId。";
                    case "/openapi/srm/bid/quote" -> "凭证使用 POST /openapi/srm/bid/proofs 上传，返回的 id 填入 proofId。"
                            + "金属件 price 为单价，quantity 为单套用量。绣花和压条 price 为整行报价，moldFee 传 0，allocated 传 false。税费和开模费单列。";
                    case "/openapi/srm/bid/award" -> "按总价、开模费依次升序比较，均取两位小数。全部有效报价可比且选中排名第一的报价记录时首次定标直接归档。"
                            + "其他定标须填原因并提交开发中心指定审批人。";
                    case "/openapi/srm/bid/change", "/openapi/srm/bid/reopen" -> "换标、重报均由开发中心指定审批人审核，换标选最低价也要审批。";
                    default -> "";
                }
                        + (path.endsWith("/page") ? "urgent=true 需要提醒已开启且有提醒和截止日期查看权。" : "")
                        + (path.endsWith("/approve") ? "审批联动转价还须启用公司开关、另授 POST /openapi/srm/bid/transfer，"
                        + "并在 transfer 对象传本单、原版本及同一需求行的转价参数。" : "");
                case "migration" -> "只接收受控来源批次，使用 SRM-1，每批 1 至 500 行。预检后按批次版本办理，开放接口不允许确认评分免审导入。"
                        + (path.endsWith("/page") ? "failedOnly=true 筛选执行失败的批次。" : "");
                default -> "";
            };
        }

        /**
         * 说明独立开单、临时资料和正式档案的授权交集，以及选中行专用动作的版本约束。
         * @return 当前开发操作的额外说明
         */
        private String developmentNotes() {
            // 同一开发范围按创建人和部门检查，来源被收回时不能从列表或重放回执枚举原单。
            String scope = "按开发单创建人和部门范围核验，关联临时料、正式料另验来源范围。主键传字符串，本地版本传非负整数。";
            if (path.contains("/temporaries")) {
                String source = "临时资料使用独立 LM 编码，按 materialItem 同名字段授权，spec 对应 specifications。"
                        + "colors 最多 100 行，code 和 name 至少一项非空，各最多 100 字，组合不能重复。按数组顺序保存，禁止传颜色行 id。";
                if (path.endsWith("/page")) return scope + source
                        + "默认只查未转单资料。需 material:development:add 及新增明细权限，或 material:development:temporaryEdit。"
                        + "仅维护人员可传 includeTransferred=true 查看已转单原件。";
                if (verb.equals("GET")) return scope + source
                        + "按临时主键回读。只有新建临时料权限时限本人，另有选料或维护权按开发范围。temporaryEditable 为 true 才可维护。";
                return scope + source + (verb.equals("POST")
                        ? "必填品名、面料分类、采购和工艺单位。返回临时主键，按此键回读原件。"
                        : "仅可修改未转单临时料。传 id、version 和实际变动字段，可选项显式 null 清空，不传保留。更换分类另验 material:category:query。");
            }
            if (path.contains("/sources/")) return scope
                    + "按正式面料主键预览，另授 GET /openapi/material/item/{id}。editing=false 用 material:development:add 和新增填写权，"
                    + "true 用 material:development:update 和修改权。只提供来源可见、目标可填的建议，选择后仅填空栏。"
                    + "无默认规格时从 specifications 自选。保存随 materialId 传 materialVersion，来源变更后须重新预览。";
            if (path.contains("/lines/")) {
                String action = "限 DRAFT。需 material:item:query 及明细、临时码与品名查看权。传单头 id、version 和 1 至 100 个同单不同明细的 id、version。"
                        + "使用已保存的开发行键，不得传临时主键替代。任一行冲突整批回滚，成功后重读版本。";
                if (path.endsWith("/archives")) return scope + action
                        + "另授 POST /openapi/material/item、material:category:query 及实际写入字段。仅未建档行可办理。"
                        + "每行可传正式面料 extensions。按原档案服务新建，不覆盖同名面料。只读提示 archiveAvailable 不替代正式建档校验。";
                return scope + action + "dimensions 选择 QUALITY、COLOR、PRICE 中一至三项，不可重复。"
                        + "对应状态须可读可写，质量另核规格、成分、克重和幅宽，颜色和价格分别核实 colors 和 costPrice。"
                        + "已通过维度不可改，驳回可再审，已建档行仍可继续未通过的维度。"
                        + (path.endsWith("/rejections") ? "reason 必填，最多 500 字。" : "通过时不能传 reason。");
            }
            if (path.endsWith("/development")) return scope + (verb.equals("POST")
                    ? "必填 name 和 fillDate。可独立开单、关联现有面料或用 lines 勾选 1 至 100 条临时料。"
                    + "逐行传 temporaryId、temporaryVersion 和可选 rowExtensions，禁止混传 materialId。需 materialDevelopment.lines 可见、"
                    + "materialDevelopmentCreate.lines 可写、临时码与品名可见及 material:item:query。"
                    : "仅 DRAFT 可改。普通单头可关联现有面料。修改明细动态值时 lines 按原顺序传齐 id、version 及 rowExtensions。"
                    + "不得通过此操作替换临时料、改变审批结果或正式建档。");
            if (path.endsWith("/revocations")) return scope + "仅 APPROVED 且无正式建档明细时允许撤审。单头手工关联现成面料仍可按权限撤审。";
            if (path.endsWith("/approvals")) return scope + "单头审核与各行审批独立。DRAFT 审核后冻结，核实所有关联正式档案仍启用。";
            if (path.endsWith("/closures")) return scope + "仅 APPROVED 可结案，结案后如需办理撤审先重开。";
            if (path.endsWith("/reopenings")) return scope + "仅 CLOSED 可重开，重开后为 APPROVED。";
            if (path.endsWith("/{id}")) return scope + "lines 为已保存开发明细，含有权查看的原资料和逐维审批状态。"
                    + "qualityAvailable、archiveAvailable、revokeAllowed 仅提示可用性，办理时再次核验权限、状态和版本。";
            if (path.endsWith("/history")) return scope + "最多返回最近 100 条动作和时间，须有独立历史查看权。";
            return scope;
        }

        private void parameter(String name,JsonNode type,boolean pathValue,boolean required, PageParam.Headers headers) {
            // 影响预览必须使用本次选单的实际版本。允许初始版本 0。
            if (!pathValue && path.equals("/openapi/stock/transfer/{id}/reverse-impact") && name.equals("version")) {
                type = Json.mapper().valueToTree(Map.of("type", "integer", "minimum", 0));
                required = true;
            }
            // 明细属于显式授权的附加信息，省略开关时保持原汇总响应。
            if (!pathValue && path.equals("/openapi/sample/schedule/orders/{id}/progress") && name.equals("details")) {
                type = Json.mapper().valueToTree(Map.of("type", "boolean", "default", false));
            }
            if (development) {
                // 单头导出使用同一筛选条件，不要求发送分页参数。
                if (path.endsWith("/exports") && Set.of("pageNum", "pageSize", "searchCount", "sortItemList").contains(name)) return;
                if (path.endsWith("/page") && Set.of("pageNum", "pageSize").contains(name)) required = true;
                if (Set.of("editing", "includeTransferred").contains(name)) {
                    type = Json.mapper().valueToTree(Map.of("type", "boolean", "default", false));
                }
            }
            // 送检候选不按报告分页，来源类型必填；只按关键字过滤最多一百条可送检记录。
            if (path.equals("/openapi/quality/physical/sources")) {
                if (!name.equals("sourceType") && !name.equals("keyword")) return;
                required = name.equals("sourceType");
            }
            // 版本清单仅接收报表与明细场景，不接受封存快照的二次筛选。
            if (path.equals("/openapi/srm/selection/editions") && !Set.of("report", "scene").contains(name)) return;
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
            // 款色窗口使用独立控制器，共用台账 DTO，但不接收预警或期间筛选。只有批次明细必须带分组键。
            boolean skc = path.equals("/openapi/stock/finished/skc") || path.equals("/openapi/stock/finished/skc/lots");
            if (skc) {
                if (Set.of("dateStart", "dateEnd", "endTime", "warningStatus").contains(name)) return;
                if (name.equals("groupKey") && !path.endsWith("/lots")) return;
                if (Set.of("pageNum", "pageSize", "groupKey").contains(name)) required = true;
            }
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
            if (path.startsWith("/openapi/mps/sample/")) {
                switch (name) {
                    case "field" -> {
                        type = Json.mapper().valueToTree(Map.of("type", "string", "enum", List.of("employeeId", "warehouseId")));
                        example = "employeeId";
                    }
                    case "kind" -> example = "LOAN";
                    case "status" -> example = "DRAFT";
                    case "warehouseId" -> example = "10005";
                    case "keyword" -> example = "ZY";
                }
            }
            if (path.startsWith("/openapi/product/item/") && path.contains("/row-fields/") && name.equals("skuId")) {
                type = Json.mapper().valueToTree(Map.of("type", "string", "description", "仅套装规格对照 mappings 必填，传当前套装规格主键"));
            }
            if (name.equals("section") && path.contains("/row-fields/")) {
                example = path.startsWith("/openapi/business/personnel/employees/") ? "operationSkills"
                        : path.startsWith("/openapi/material/process/") ? "steps"
                        : path.startsWith("/openapi/annual/") || path.startsWith("/openapi/workstation/plan/") ? "lines"
                        : path.contains("/production-order/") ? "poRows"
                        : development ? "lines" : pricing ? "parts" : path.contains("/workpay/") ? "items"
                        : kind != null && kind.inspection() ? "tests"
                        : path.startsWith("/openapi/partner/supplier/") ? "attachments"
                        : finished || sampleKind != null || path.startsWith("/openapi/partner/") ? "lines"
                        : path.contains("/order/") || sales || notice != null || cooperation != null || stock != null || finance != null ? "lines"
                        : path.contains("/product/item-route/") ? "routes"
                        : path.contains("/product/item/") ? "colors" : path.startsWith("/openapi/customer/") ? "addresses" : "specs";
                // 动态列工作簿复用各模块已登记的可写分组。归还历史只能在归还时提交。
                String resource = mps ? "mpsOrder" : sales ? "salesOrder" : pricing ? "materialPricing" : kind != null ? kind.resource
                        : development ? "materialDevelopment"
                        : path.startsWith("/openapi/material/process/") ? "materialProcess"
                        : path.startsWith("/openapi/annual/plan/") ? "annualPlan"
                        : path.startsWith("/openapi/annual/allocation/") ? "annualAllocation"
                        : path.startsWith("/openapi/workstation/plan/") ? "workstationPlan"
                        : path.startsWith("/openapi/business/personnel/employees/") ? "personnelEmployee"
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
            boolean layer = skc && (name.equals("viewFilters") || name.equals("viewSort"));
            if (layer || name.equals("headerFilters") || name.equals("headerSort")) {
                boolean filters = name.equals("headerFilters") || name.equals("viewFilters");
                String field = layer ? (filters ? "itemCode" : "balance")
                        : adjustmentHistory ? (filters ? "operation" : "positionNo")
                        : outside ? (filters ? "factoryName" : "available") : path.endsWith("/inventory") ? "batch"
                        : warehouse ? "identity" : pieces ? "pieceCode" : materials ? "orderNo"
                        : returns ? "variant" : report != null || month || customerPrice || skc ? "itemCode"
                        : location || path.endsWith("/usage") || path.endsWith("/suppliers/page") || path.endsWith("/process/operation/page") ? "code" : headerExample(headers);
                String prefix = name + (filters ? "[0]." : ".");
                // 调整历史示例只使用两种变更都可见的操作和行号，避免依赖敏感列。
                Object value = filters ? (adjustmentHistory ? (purchase ? "调价" : "申请调整") : outside ? "加工厂" : skc ? "K001" : "DEMO") : !outside;
                if (adjustmentHistory || layer) {
                    query.put(prefix + "field", field);
                    query.put(prefix + (filters ? "value" : "asc"), value);
                }
                parameters.add(Map.of("in", "query", "name", prefix + "field", "required", false, "example", field,
                        "schema", Map.of("type", "string", "maxLength", 64),
                        "description", (layer ? "台账查询后仅作用于当前窗口。" : "")
                                + (filters ? "按序递增下标，最多 64 个可见列，字段不可重复" : "可见列，同值保留默认次序")));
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
            if (path.equals("/openapi/order/production-order/sample-transfers") && name.equals("sampleSections")) {
                // 参数示例独立展示。正文示例未填技术资料时不将可选组拼入请求地址。
                type = Json.mapper().valueToTree(Map.of("type", "string", "enum", List.of("productionBom", "measurements",
                        "productionBom,measurements", "measurements,productionBom")));
                example = "productionBom,measurements";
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
                // 日期和时分秒之间使用空格，不能按带时区的时间戳传入。
                if (ledger && name.equals("openAsOf")) {
                    example = "2026-12-28 23:59:59";
                    type = Json.mapper().valueToTree(Map.of("type", "string", "description", "仅 OPEN，上海时间 yyyy-MM-dd HH:mm:ss"));
                }
                // 省略时只返回原进度详情，不申请成品入库行级信息。
                if (track && !pathValue && path.equals("/openapi/order/track/{id}") && name.equals("selfReceipts")) {
                    type = Json.mapper().valueToTree(Map.of("type", "boolean", "default", false));
                }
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
            if (schedule && (path.endsWith("/capacities") || path.endsWith("/macro-plans"))) {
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
                    // 工具和耗材行的颜色为自由文本，只有款号下的色码可独立查询。
                    stock.columns.stream().filter(k -> k.endsWith("Id")
                            || stock.columns.contains("styleId") && Set.of("color", "size").contains(k)).forEach(selectors::add);
                    type = Json.mapper().valueToTree(Map.of("type", "string", "enum", selectors));
                    example = stock == StockKind.salereturn ? "sourceLineId" : stock.lot() ? "lotId"
                            : stock == StockKind.selfin ? "progressId" : "warehouseId";
                }
                if (name.equals("warehouseId") && path.contains("/options/") && stock != null && stock.lot()) {
                    query.put(name, "10005");
                    example = "10005";
                }
                if (name.equals("parent") && stock != StockKind.otherin && stock != StockKind.selfin && stock != StockKind.safety) {
                    // 退厂批次按工厂、退货行按客户选取。销售仅承接配货时传客户。
                    if (stock != StockKind.factoryreject && stock != StockKind.salereturn && stock != StockKind.sale && stock != StockKind.allocate) return;
                    example = "10003";
                    if (stock == StockKind.factoryreject || stock == StockKind.salereturn) query.put(name, example);
                }
                if (path.contains("/options/") && name.equals("skuId") && stock != StockKind.sale && stock != StockKind.allocate) return;
                // 物料扫码专用于调拨选批，不与普通关键词、成品扫码或父级条件拼成示例。
                if (path.contains("/options/") && name.equals("materialCode")) {
                    if (stock != StockKind.transfer) return;
                    example = "框#DEMO-001";
                }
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
                // 秒级截止只供收发存使用，其他报表的批次流水仍按日期查询。
                if (name.equals("endTime") && report != StockReportKind.report) return;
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
                // 按工序过滤须能查看原工序，绣花条件还需要工序业务类型权限。
                if (name.equals("requiredProcess")) {
                    if (cooperation != CooperationKind.process) return;
                    type = Json.mapper().valueToTree(Map.of("type", "string", "enum", List.of("ANY", "EMBROIDERY"),
                            "description", "ANY 仅选已设置有效工序的加工单，EMBROIDERY 仅选绣花工序，另需查看工序业务类型。"));
                    example = "ANY";
                }
                // 主档选项不需要 parent。用料行通过物料计划带入，不能作为独立选项。
                if (pathValue && name.equals("field")) {
                    var selectors = new ArrayList<String>();
                    cooperation.headers.stream().filter(k -> k.endsWith("Id")).forEach(selectors::add);
                    cooperation.columns.stream().filter(k -> k.endsWith("Id") && !"sourceBomId".equals(k)
                            || Set.of("color", "size").contains(k)).forEach(selectors::add);
                    type = Json.mapper().valueToTree(Map.of("type", "string", "enum", selectors));
                    example = selectors.getFirst();
                }
                // 通用查询 DTO 中其余单据的筛选项不会通过本单字段复核。
                if ((path.endsWith("/page") || path.endsWith("/exports")) && name.endsWith("Id")
                        && !cooperation.headers.contains(name)) return;
                // 领料批次、入库库位和外协生产行有不同来源条件。
                if (path.contains("/options/")) {
                    if ("warehouseId".equals(name) && !cooperation.pick() && !cooperation.columns.contains("binId")) return;
                    if ("materialId".equals(name) && !cooperation.pick()) return;
                    if ((name.equals("processId") || name.equals("mpsId")) && cooperation != CooperationKind.process) return;
                    // 仅加工选生产行、外协入库选加工行支持排除当前草稿的数量。
                    if (name.equals("editingId") && cooperation != CooperationKind.process && cooperation != CooperationKind.processin) return;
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
                    case "quantity" -> pricing && path.endsWith("/matches") ? 13 : "13";
                    case "unitName" -> "米";
                    default -> example;
                };
                if (finished && path.endsWith("/preview") && Set.of("mpsId", "mpsLineId").contains(name)
                        || pricing && path.endsWith("/matches") && name.equals("supplierId")) query.put(name, example);
            }
            if ((warningPreview || warningPurchase) && pathValue) example = path.contains("accessory-purchase") ? "10010" : "10006";
            if (name.equals("rollMode") && path.endsWith("/conversion-result")) {
                type = Json.mapper().valueToTree(Map.of("type", "string", "enum", List.of("NET_METRE", "NET_YARD", "YARD_FACTOR",
                        "YARD_PERCENT", "METRE_FACTOR", "GRAM_PER_YARD", "INCH_ALLOWANCE", "INCH_YARD_KG")));
                example = "NET_METRE";
            }
            if (path.equals("/openapi/quality/physical/order-color-prints") && Set.of("ids", "versions").contains(name)) {
                // 报告版本可重复。两个数组各自保持勾选顺序，禁止按值去重版本。
                boolean ids = name.equals("ids");
                var array = Map.of("type", "array", "minItems", 2, "maxItems", 50, "uniqueItems", ids, "items",
                        ids ? Map.of("type", "string", "pattern", "^[1-9][0-9]{0,18}$")
                                : Map.of("type", "integer", "format", "int32", "minimum", 0));
                var values = ids ? List.of("7101", "7102") : List.of(2, 3);
                parameters.add(Map.of("in", "query", "name", name, "required", true, "schema", array,
                        "style", "form", "explode", true, "example", values, "description",
                        ids ? "按打印顺序传理化报告主键，不可重复" : "与 ids 等长的报告版本，版本相同时也须逐项传入"));
                query.put(name, values);
                return;
            }
            if (path.startsWith("/openapi/pageFields/") && path.endsWith("/references")) {
                if (name.equals("ids")) {
                    var ids = Map.of("type", "array", "minItems", 1, "maxItems", 100,
                            "items", Map.of("type", "string", "pattern", "^[1-9][0-9]{0,18}$"));
                    parameters.add(Map.of("in", "query", "name", name, "required", false, "schema", ids,
                            "style", "form", "explode", false, "example", List.of("10001", "10002"),
                            "description", referenceKeyNote() + "十进制字符串，按逗号分隔，原始数量含重复项。"));
                    query.put(name, "10001,10002");
                    return;
                }
                if (name.equals("view")) {
                    parameters.add(Map.of("in", "query", "name", name, "required", false, "example", "list",
                            "schema", Map.of("type", "string", "enum", List.of("list", "detail"), "default", "list"),
                            "description", "list 使用来源列表可见列，detail 使用来源详情可见字段。两者均不含明细行独有字段。"));
                    query.put(name, "list");
                    return;
                }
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
            // 整框扫码示例与批量入库的框码、来源选项保持一致。
            if (kind == SupplyKind.Inbound && path.endsWith("/options/{field}") && !pathValue
                    && (name.equals("inboundMode") || name.equals("keyword"))) {
                example = name.equals("inboundMode") ? InboundMode.FRAME.getValue() : "00178";
                query.put(name, example);
            }
            if (!pathValue && !name.equals("pageSize") && examples.get("query") instanceof Map<?, ?> values
                    && values.containsKey(name)) example = values.get(name);
            // 账户示例路径分别绑定档案和子行，保证与示例响应中的两个主键一致。
            if (pathValue && name.equals("accountId") && path.endsWith("/plaintext")) example = "22";
            // 与报价上传示例保持一致，不能用询价单号代替凭证主键。
            if (pathValue && examples.get("path") instanceof Map<?, ?> values && values.containsKey(name)) example = values.get(name);
            // 与进出口费用详情的受控凭据主键保持一致。
            if (pathValue && name.equals("fileId") && path.startsWith("/openapi/finance/tradefee/attachments/")) example = "10008";
            if (path.startsWith("/openapi/product/image-search/")) {
                if (name.equals("source")) {
                    type = Json.mapper().valueToTree(Map.of("type", "string",
                            "enum", List.of("style", "color", "pattern", "paper", "fabric", "accessory")));
                    example = "style";
                } else if (pathValue && name.equals("id")) example = "21";
                else if (pathValue && name.equals("fileId")) example = "33";
            }
            // 款色看板仅以成品批次作为来源。仓库和分组键均按十进制主键示例，避免前端丢失精度。
            if (skc && name.equals("category")) example = "成品";
            if (path.equals("/openapi/dispatch/jobs/tickets/{id}/processes") && name.equals("id")) example = "103";
            if ((path.equals("/openapi/sample/schedule/orders/{id}/progress") && name.equals("id"))
                    || (path.equals("/openapi/dispatch/jobs/tickets/{id}/processes") && name.equals("id"))
                    || (path.startsWith("/openapi/order/production-order/snapshots") && name.equals("itemId"))
                    || (path.startsWith("/openapi/pieces/stock/") && name.equals("ticketId"))
                    || (path.startsWith("/openapi/product/item/{itemId}/tech/") && name.equals("sourceItemId"))
                    || (skc && (name.equals("groupKey") || name.equals("warehouseId")))
                    || (path.equals("/openapi/stock/report/events") && name.equals("lotId"))
                    || (path.equals("/openapi/order/production-order/sample-transfers") && name.equals("sampleOrderId"))
                    || (path.startsWith("/openapi/finance/tradefee/attachments/") && Set.of("fileId", "documentId").contains(name))
                    || (path.startsWith("/openapi/srm/bid/") && Set.of("fileId", "id", "sampleId", "categoryId", "assignmentId").contains(name))
                    || (development && Set.of("id", "materialId").contains(name))
                    || (path.startsWith("/openapi/external-record/") && name.equals("id"))
                    || (path.equals("/openapi/business/personnel/capacities/{id}") && name.equals("id"))
                    || (path.equals("/openapi/sales/order/{id}/piece-codes") && name.equals("id"))) {
                // 业务主键的查询和路径参数按十进制字符串发送。
                type = Json.mapper().valueToTree(Map.of("type", "string", "pattern", "^[1-9][0-9]{0,18}$"));
                example = example.toString();
            }
            // 来源复核按重复的查询参数逐行传主键，不允许 JavaScript 数值截断长主键。
            if (path.equals("/openapi/finance/tradefee/sources") && name.equals("sourceLineIds")) {
                type = Json.mapper().valueToTree(Map.of("type", "array", "minItems", 1, "maxItems", 50, "uniqueItems", true,
                        "items", Map.of("type", "string", "pattern", "^[1-9][0-9]{0,18}$")));
                example = List.of("52", "54");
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
                return List.of("productionOrder", "supplyBom", "cooperationProcess", "stockFinished", "salesOrder", "stockSelfin", "stockAllocate",
                        "stockSale", "stockSalereturn", "productBarcode", "productPrice");
            }
            // 面辅料采购、申购和检验入口各自授权。
            boolean fabric = path.startsWith("/openapi/material/item/");
            return List.of("productItem", "productionOrder", "materialPlan", fabric ? "fabricRequisition" : "accessoryRequisition",
                    fabric ? "fabricPurchase" : "accessoryPurchase", fabric ? "supplyFabricQuality" : "supplyAccessoryQuality");
        }

        private void payload(String contentType,Object type,Object example,boolean required) {
            if (contentType.equals("application/json")) example = examples.getOrDefault("body", example);
            // 只有显式回查可省略 POST 正文。普通写入仍按 DTO 必填字段校验。
            op.put("requestBody",Map.of("required",required && !op.containsKey("x-source-lookup-example"),
                    "content",Map.of(contentType,Map.of("schema",type,"example",example))));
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
                    + "引用检验项目时成对传字符串 criterionId、criterionVersion，名称和级别值须与有效版本一致。"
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
                            Map.of("criterionId", "10001", "criterionVersion", "0", "testName", "缩水率",
                                    "testUnit", "%", "testMin", "-3", "testMax", "3", "testValue", "1.2"))).toString());
                    case "flaws" -> Map.of("type", "string", "example", Json.mapper().valueToTree(List.of(
                            Map.of("flawName", "色差", "flawPosition", "边缘", "flawQuantity", "1", "flawPoints", "1"))).toString());
                    case "defectImages" -> Map.of("type", "string", "description", "缺陷图片文件主键，多个用逗号分隔");
                    case "inspectionType" -> Map.of("type", "string", "enum", Arrays.stream(InspectionType.values()).map(Enum::name).toList());
                    case "sampleQuantity" -> Map.of("type", "string", "description", "抽检必填，不得超过本批覆盖量");
                    case "inspectionItems" -> Map.of("type", "string", "maxLength", 2000);
                    default -> Map.of("type", "string");
                });
                // 多框扫码必须显式指定整框模式、真实框码及每框来源和库位。
                if (path.endsWith("/frame-receipts")) {
                    props.put("inboundMode", Map.of("type", "string", "enum", List.of(InboundMode.FRAME.getValue())));
                    props.put("materialBarcode", Map.of("type", "string", "minLength", 1, "maxLength", 100));
                    fields.put("values", Map.of("type", "object", "properties", props, "required",
                            List.of("bizDate", "inboundMode", "sourceId", "binId", "materialBarcode", "quantity")));
                } else {
                    // 编辑补丁可以只带部分已授权列，合并后由服务检查必填。
                    fields.put("values", kind.verifyExtensions() && verb.equals("PUT")
                            ? Map.of("type", "object", "properties", props)
                            : Map.of("type","object","properties",props,"required",kind.required));
                }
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
                if (path.endsWith("/batches") || path.endsWith("/deliveries") || path.endsWith("/frame-receipts")) {
                    var batch = new LinkedHashMap<String, Object>();
                    batch.put("rows", Map.of("type", "array", "minItems", 1, "maxItems",
                            kind.delivery() ? 100 : kind == SupplyKind.Inbound ? 30 : 50, "items", command));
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
                // 样品订单转单前返回占用状态，排期转进度时提供可追溯的工作标识。
                if (output && sampleKind == SampleKind.order) {
                    props.put("productionBlocked", Map.of("type", "boolean", "readOnly", true));
                    if (path.endsWith("/{id}")) {
                        props.put("sampleTechnical", Map.of("type", "object", "readOnly", true,
                                "description", "仅转产预览。未授权、为空或无法完整映射的组省略，materialLabel 仅供展示。",
                                "properties", Map.of(
                                "productionBom", stringRows("itemId", "materialId", "materialLabel", "quantity", "usageName",
                                        "specName", "lossRate", "remark"),
                                "measurements", stringRows("itemId", "position", "sizeCode", "value", "tolerance", "remark"))));
                    }
                }
                if (output && sampleKind == SampleKind.schedule) {
                    line.put("taskCode", Map.of("type", "string", "readOnly", true));
                    line.put("scheduleLineId", Map.of("type", "string", "readOnly", true, "description", "仅已绑定任务转报工时返回"));
                    line.put("scheduleLineName", Map.of("type", "string", "readOnly", true));
                }
                if (output && sampleKind == SampleKind.review && path.endsWith("/{id}")) {
                    line.put("orderLineId", Map.of("type", "string", "readOnly", true, "description", "返修派工按逐件码精确匹配的样单配码行"));
                    line.put("orderLineName", Map.of("type", "string", "readOnly", true));
                }
                // 每种附加明细只接受该类单据自身的字段，报价金额由服务器重算。
                sampleKind.sections().forEach((section, keys) -> {
                    var fields = new LinkedHashMap<String, Object>();
                    if (!add) fields.put("id", str);
                    keys.forEach(key -> fields.put(key, str));
                    fields.put("rowExtensions", extra);
                    if (output && sampleKind == SampleKind.quote && section.equals("crafts")) fields.put("lineAmount", str);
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
            if (finance == FinanceKind.advance && (output || path.equals("/openapi/finance/advance"))) {
                // 预收款可从销售来源生成多期，修改既有预收单时不允许重新指定来源。
                props.put("contractNo", Map.of("type", "string", "maxLength", 80));
                if (add || output) props.put("advanceSalesId", str);
                if (output) props.put("advanceSalesName", str);
                if (add) {
                    // 销售单版本与待预收额度版本独立。
                    props.put("advanceSalesVersion", Map.of("type", "integer", "minimum", 0));
                    props.put("advancePoolVersion", Map.of("type", "integer", "minimum", 0, "description", "续期时取待预收池 poolVersion"));
                }
            }
            if (output && finance != null && (finance.statement() || finance == FinanceKind.prepayment
                    || finance == FinanceKind.payout || finance == FinanceKind.advance)) {
                // 整单查询只读回显分票，登记必须使用独立开票动作。
                props.put("invoiceNo", str);
                props.put("invoiceAmount", str);
                props.put("invoiceSplit", Map.of("type", "boolean", "readOnly", true, "description", "票号可见时标明已分票"));
                props.put("invoiceParts", Map.of("type", "array", "readOnly", true, "maxItems", 20, "items",
                        Map.of("type", "object", "properties", Map.of("invoiceNo", str, "invoiceAmount", str))));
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
            if (stock == StockKind.sale && props.containsKey("receiptImage")
                    && (!output && path.equals("/openapi/stock/sale") || output && path.endsWith("/{id}"))) {
                // 完整主键数组与原首图别名共享同一字段权限，临时链接不作为入参。
                props.put("receiptImages", Map.of("type", "array", "maxItems", 10, "uniqueItems", true,
                        "items", Map.of("type", "string", "pattern", "^[1-9][0-9]{0,18}$"),
                        "description", output ? "依原单顺序，含原首图。不返回附图存储位置。"
                                : "提交完整主键数组，省略保留，空数组清空。不能与 receiptImage 同传。"));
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
                    if (stock == StockKind.otherout) props.put("manualEditLocked", Map.of("type", "boolean", "readOnly", true,
                            "description", "领料通知转出的其他出库单禁止改写和删除"));
                    if (stock == StockKind.transfer) props.put("manualEditLocked", Map.of("type", "boolean", "readOnly", true,
                            "description", "智能调拨单据禁止手工修改或反审核"));
                    if (stock == StockKind.selfin && path.endsWith("/{id}")) line.put("skuPinned", Map.of("type", "boolean", "readOnly", true));
                    // 临时预览仅限有权详情读取，列表和提交均不接收临时地址。
                    if (stock.headers.contains("receiptImage") && path.endsWith("/{id}")) {
                        props.put("receiptPreview", Map.of("type", "string", "readOnly", true, "description", "凭图临时预览地址，禁止持久保存"));
                    }
                    stock.derived.stream().filter(k -> !Set.of("balance", "available").contains(k))
                            .forEach(k -> line.put(k, documentProperty(k)));
                }
                // 在外业务只回显已授权的原批次，不能由客户端改写。
                if (cooperation != null && cooperation.outside()) line.put("stockId", documentProperty("stockId"));
                // 返回时标签需要关联数据可见，不能将标签设为必填字段。
                if (mps) {
                    props.put("productionNo", str);
                    props.put("cutAllowedFlag", Map.of("type", "boolean", "readOnly", true,
                            "description", "允许开裁。按字段权限返回，仅由允许开裁或取消开裁动作变更"));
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
                if (cooperation == CooperationKind.process && path.endsWith("/{id}")) {
                    props.put("sampleOrderId",str);
                    props.put("sampleOrderName",str);
                }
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
                if (sampleKind == SampleKind.schedule) lineRequired.add("orderLineId");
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
            return documentProperty(key, cooperation);
        }

        /**
         * 执行流程：按实际表单所属的单据类型解释字段，样单转外协的嵌套草稿使用加工单约束。
         * @param key 表单字段键
         * @param kind 外协表单类型，非外协表单为空
         * @return 单据属性及允许值
         */
        private Map<String,Object> documentProperty(String key, CooperationKind kind) {
            // Excel 以文字识别来源，业务接口接收主键。两类协议共享列名，输入形态单独标明。
            String label = notice != null || mps ? NoticeExcelVO.TITLES.getOrDefault(key, key)
                    : sales ? SalesExcelVO.TITLES.getOrDefault(key, key) : finance != null ? FinanceExcelVO.TITLES.getOrDefault(key, key)
                    : stock == null ? CooperationExcelVO.TITLES.getOrDefault(key, key) : Objects.requireNonNullElse(StockExcelVO.title(stock, key), key);
            if (mps && key.equals("productionVersion")) return Map.of("type", "integer", "minimum", 0, "description", "生产订单版本");
            if (stock != null && key.equals("receiptImage")) return Map.of("type", "string", "description", "凭图的公共文件主键");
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
            if (kind == CooperationKind.consume && "quantity".equals(key)) label = "实耗数量，可为零";
            if (kind == CooperationKind.consume && "totalQuantity".equals(key)) label = "实耗和损耗合计";
            if (key.endsWith("Id") || key.startsWith("imageFileId")) label += "（传关联主键字符串）";
            return switch (key) {
                case "date", "dueDate" -> Map.of("type", "string", "description", label, "format", "date");
                case "lineType" -> Map.of("type", "string", "description", label,
                        "enum", kind.bom() ? List.of("OUTPUT", "BOM") : List.of("OUTPUT"));
                case "status" -> Map.of("type", "string", "description", label,
                        "enum", (stock == null ? kind.posting : stock.posting)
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
         * 补充单据模型无法表达的多来源、分票、分期和金额口径。
         * 执行流程：按已登记的方法及资源键选择业务约束 -> 未涉及的操作保留原说明。
         * @return 本操作的字段组合、来源授权及状态要求，无额外要求时返回空字符串
         */
        private String accountingNotes() {
            // 只有实际可调用的方法进入此处，不能根据说明替代业务服务的授权和状态校验。
            return switch (binding.route().key()) {
                case "POST /openapi/accounting/voucher/generate" ->
                        "传 templateId 和 templateVersion。单一来源传 sourceId 和 sourceVersion，合并时改传 1 至 100 个来源的 sources 数组。"
                        + "每项传 id 和 version，来源同日同类型且不得重复。分录合计最多 200 行。逐张核对权限、状态和版本。";
                case "GET /openapi/accounting/voucher/{id}" ->
                        "有来源查看权时按分录组返回来源单号 sourceNumbers。可更改账套的草稿在具备相应权限时返回 bookLocked，模板制证的账套固定。";
                case "POST /openapi/accounting/voucher/external", "PUT /openapi/accounting/voucher" ->
                        "外来凭证号仅导入时提交。未审核的外来草稿可以按权限更换账套，修改传 id、version、bookId 和其他实际改动。"
                        + "原账套仍保留同号占用，本单可以换回。作废凭证后释放该单占用的全部账套。";
                case "POST /openapi/accounting/template", "PUT /openapi/accounting/template" ->
                        "应付对账模板可用 adjustmentId 指定调价差额科目，传字符串 0 清除。原价和调价差额分别入账，负差额反向。";
                case "POST /openapi/finance/advance" ->
                        "销售预收另授待预收池和销售单详情，传 advanceSalesId、advanceSalesVersion 与 contractNo。续期另传 advancePoolVersion。"
                        + "各期合同号相同，金额不超过剩余额度。";
                case "GET /openapi/finance/advance/pool" ->
                        "另授 GET /openapi/sales/order/{id}。remainingAmount 是可用额度，installmentCount 是有效期数。"
                        + "后续每期重新读取 poolVersion 和合同号，不沿用上一期的额度版本。";
                case "PUT /openapi/finance/advance/invoice", "PUT /openapi/finance/receivablestatement/invoice",
                     "PUT /openapi/finance/payablestatement/reviews/invoice", "PUT /openapi/finance/prepayment/reviews/invoice",
                     "PUT /openapi/finance/payout/reviews/invoice" ->
                        "分票时只能指定一张单据，传 2 至 20 项 invoiceParts，不与单票字段混用。每项填唯一票号和正数原币金额，"
                        + "合计等于原币总额的绝对值。分票与撤销均核对票号和金额修改权。";
                case "POST /openapi/finance/settlement/sale/transferSettlement" ->
                        "传同一原单最新版本和最多 200 个待结行主键，整批核对通过后生成同一个结算号。";
                case "POST /openapi/finance/settlement/sale/reviewSettlement",
                     "POST /openapi/finance/settlement/sale/unreviewSettlement",
                     "POST /openapi/finance/settlement/sale/cancelSettlement" ->
                        "使用最新原单版本，lineIds 须包含同一个出货结算号的全部明细。";
                case "POST /openapi/finance/settlement/coop/paySettlement",
                     "POST /openapi/finance/settlement/coop/reversePayment" ->
                        "仅登记内部支付或冲销，不对外付款。登记要求每行净额为正，冲销限已登记行。";
                case "GET /openapi/finance/tradefee/sources" ->
                        "查询出口分行票传 kind=出口发票 和 itemized=true。另授 GET /openapi/stock/sale/{id}、GET /openapi/basic/currency/page 及对应查询和字段权限。"
                        + "可重复传 sourceLineIds 复核 1 至 50 个不同货品行。按行号核对返回值，缺行时重新选择。未传 itemized 时沿用普通来源。";
                case "GET /openapi/finance/tradefee/page", "GET /openapi/finance/tradefee/{id}" ->
                        "同价合票查看 invoiceLines。itemized=true 时只按 invoiceItems 核对各出库行及金额，"
                        + "任一来源或本位币无法核对时不展示整票明细与合计。详情另按授权返回附件。";
                case "POST /openapi/finance/tradefee" ->
                        "单笔沿用 sourceId 和 sourceVersion。出口合票以 sourceLineIds 替代 sourceLineId，限同出库单、同单位、同价的 2 至 50 行。"
                        + "跨单或不同单价时传 kind=出口发票 和 invoiceItems，限同客户、同本位币、同单位的 2 至 50 条不同出库行。"
                        + "各行必传 sourceId、sourceLineId、sourceVersion、currencyCode，按授权可填 declarePrice 和 remark。"
                        + "另授来源查询、GET /openapi/stock/sale/{id} 和 GET /openapi/basic/currency/page。"
                        + "不得混传表头来源、统一申报价或分摊。每行申报金额先四舍五入到分再合计。"
                        + "进口分摊另授港口及入库来源，传航次、起讫港口和 2 至 50 条 allocations。"
                        + "按各批方数分摊，不能同时提交单笔来源或附件。整批成功返回首张主键。";
                case "PUT /openapi/finance/tradefee" ->
                        "用原单 id 和 version 编辑。分行计价只提交有变动的 invoiceItems，每行传 sourceLineId 和 declarePrice 或 remark。"
                        + "修改申报价另需 finance:tradefee:refresh，不得改绑来源或切换计价方式。"
                        + "attachments 为最多 10 个文件主键的字符串数组，省略保留，空数组清空。";
                case "POST /openapi/finance/tradefee/attachments/uploads" ->
                        "上传小于 10 MiB 的 JPEG、PNG 或 WebP 图片。新建省略 documentId，修改传原单主键。"
                        + "另验新增或修改权和凭据字段，保存时将 data.id 放入 attachments，最多 10 个。";
                case "GET /openapi/finance/tradefee/attachments/files/{fileId}" ->
                        "已绑定凭据须带 documentId，并核对当前单据与凭据查看权。默认预览，download=true 下载。";
                case "GET /openapi/cost/share/{id}/allocations" ->
                        "按已结转分摊单查询有权制单，另授分摊详情、制单核算及涉及的工资来源。按同一制单和核算修订统计至归属月末，"
                        + "排除已冲销记录和独立项目。";
                case "PUT /openapi/finance/month-cost/prices" ->
                        "使用最新 version 和 stockVersion。每项传 lotId，price 与 inboundAmount 至少填一项。"
                        + "仅正入库批次可录入入库成本金额，加权单价和加权出库金额只读。";
                case "GET /openapi/finance/month-cost/page", "GET /openapi/finance/month-cost/exports" ->
                        "加权单价按同仓同款或物料同单位的期初金额和入库成本之和，除以期初数量和入库数量之和。"
                        + "资料不全时留空，不回写历史。";
                default -> "";
            };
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
                        + (cooperation.posting ? "查询 sourceLineId 需转单权，parent 为来源单 ID。" : "")
                        + (cooperation == CooperationKind.processin ? "仅 sourceLineId 可传 editingId，填当前外协入库草稿主键，parent 传加工单主键。"
                        + "须能访问原仓库、原加工单及其已选明细。可用量取加工行与关联生产行剩余额度的较小值，已扣自制入库。" : "")
                        + (cooperation == CooperationKind.process ? "查询生产来源需转单权。mpsId 与 productionLineId 的 parent 为生产单 ID。"
                        + "仅 productionLineId 可传 editingId，填当前外协加工草稿主键。原生产单和原制单如有选择须仍可见。"
                        + "可传 mpsId 限定制单配码，processId 用于按工序计算可用量。普通行取生产行与制单行较小余额，子件按制单配码独立计算。" : "")
                        + (cooperation == CooperationKind.process || cooperation == CooperationKind.processin
                        ? "使用 editingId 排除本单占用还需本单修改权、状态和数量查看权及明细编辑权。新建和复制不传。"
                        + "仅在本单可用量及双方数量可见时返回 available，无需自行加回原数量。" : "")
                        + (cooperation == CooperationKind.material ? "查询 productionId 需转单权，sourceBomId 通过物料计划带入。" : "")
                        + (cooperation.columns.contains("styleId") ? "color、size 的 parent 为款号 ID。" : "")
                        + (cooperation.columns.contains("skuId") ? RECEIPT_SKU_OPTIONS : "")
                        + (cooperation.columns.contains("binId") ? "binId 需同传 warehouseId，库位须属于入库仓。" : "")
                        + (cooperation.pick() ? "stockId 同传 warehouseId 与 materialId。" : "")
                        + (cooperation == CooperationKind.fabricissue || cooperation == CooperationKind.accessoryissue
                        ? "选 stockId 时 parent 可传有权访问且物料一致的加工用料行主键，另需转单权。" : "");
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
            rule.putAll(Map.of("name", "成品入库默认仓", "business", StockKind.selfin.name(), "warehouseId", "10005", "priority", 100));
            return rule;
        }

        /**
         * 执行流程：匹配固定操作或已展开的调拨动作 -> 提示版本、来源和授权条件 -> 其他入口沿用原说明。
         * @return 当前单个接口的跨单据限制
         */
        private String warehouseActionNotes() {
            if (path.startsWith("/openapi/stock/transfer/batch-transitions/")) {
                // 应用需同时获得本次批量操作与相应单张操作的授权。
                return "提交 1 至 50 张不重复调拨单的 id 和最新 version。另授 " + binding.route().key().replace("/batch-transitions/", "/transitions/")
                        + "。两仓都须有权，按输入顺序返回主键，任一失败整批回滚。";
            }
            if (path.startsWith("/openapi/pieces/stock/") && path.endsWith("/batches")) {
                // 批量入库使用工票版本，状态动作使用专账单据版本。
                return "每批 1 至 50 行，不得重复工票。单笔应用授权 " + binding.route().key().replace("/batches", "")
                        + " 仍须保留。按输入顺序返回主键，任一失败整批回滚。"
                        + ("POST".equals(verb) ? "同仓收货，每行带工票主键、工票版本和 boxCode。" : "每行带原单主键和最新版本。");
            }
            return switch (path) {
                case "/openapi/stock/count/scan-previews", "/openapi/stock/transfer/scan-previews" ->
                        "按仓库传 1 至 500 个条码，每码最多 160 字符。按原码顺序返回各码对应的批次列表。无权、重复或结果超过 500 行时整批拒绝。仅预览。";
                case "/openapi/stock/count/frame-previews", "/openapi/stock/transfer/frame-previews", "/openapi/stock/otherout/frame-previews" ->
                        "按仓库传 1 至 50 个原框码，每码最多 100 字符，不加框#前缀。按原码顺序返回各框批次。无权、重复或结果超过 500 行时整批拒绝。仅预览。";
                case "/openapi/stock/transfer/{id}/reverse-impact" ->
                        "必传当前 version，0 也须传。另授 GET /openapi/stock/transfer/{id} 和 GET /openapi/basic/warehouse/tree。"
                        + "按原调拨的操作范围、双仓、各行与来源复核，配货、领料通知或抵扣需要分别授予实际来源详情。"
                        + "返回本单 id、version、授权行数 lineCount、成功冲销后的 statusAfter 和后续提示 followUp。"
                        + "DEMAND_RESTORED 恢复原需求并作废。其他结果保留已审核占用，VOID_BEFORE_REOPEN 须先作废再恢复原配货，"
                        + "VOID_BEFORE_REALLOT 须先作废再重新调拨，VOID_TO_RELEASE 可作废释放。"
                        + "只读，不保证可冲销。提交时仍按原权限和版本锁定复核。";
                case "/openapi/stock/allocate/{id}/ratios" -> "仅在整单配货及来源可见时返回配货单版本、逐行版本、件数和已保存方案。"
                        + "须有 stockAllocate.ratios 查看权，另授 GET /openapi/stock/allocate/{id}。";
                case "/openapi/stock/allocate/ratios" -> "仅当前配货草稿可编辑，另授 GET /openapi/stock/allocate/{id}/ratios、"
                        + "GET /openapi/stock/allocate/{id} 和 PUT /openapi/stock/allocate。须有 stockAllocate.ratios 编辑权。"
                        + "主键用字符串，版本、箱数和每箱件数用整数。按原行逐组保存，尾包各一箱并排在末尾。"
                        + "最多 100 箱和 1000 项非零配比。clear=true 且 groups=[] 明确清空。审核或过账前须逐行配平。";
                case "/openapi/stock/allocate/ratio-dispatches" -> "单张已过账配货不能已有有效出库占用。仅传原单字符串主键和最新版本。"
                        + "另授 GET /openapi/stock/allocate/{id}/ratios、GET /openapi/stock/allocate/{id}、"
                        + "POST /openapi/stock/allocate/packages 和 POST /openapi/stock/sale。仅按已保存配比逐箱生成销售出库草稿，整批回滚。";
                case "/openapi/stock/allocate/packages" -> "指定正整数箱容，另授 POST /openapi/stock/sale。默认逐单分箱。"
                        + "combineAllocations=true 时合并 2 至 50 张同仓同客户、已过账且有余量的配货单，至多 100 箱，每箱至多 500 行。";
                case "/openapi/stock/packing/actions/combine" -> "提交 2 至 20 份同类同仓同客户的已稽查计划和最新版本，扫描全部内箱。"
                        + "另授 PUT /openapi/stock/packing/actions/post 和对应库存过账操作，返回共用外箱码。";
                case "/openapi/stock/packing/actions/uncombine" -> "传同一外箱全部原计划及最新版本，codes 仅传这一枚外箱码。"
                        + "另授 PUT /openapi/stock/packing/actions/reverse 和对应库存冲销操作。";
                case "/openapi/stock/packing/page" -> "bundleCode 按共用外箱码精确查询原计划。";
                case "/openapi/stock/sale", "/openapi/stock/sale/{id}" -> "receiptImage 为公共文件中的图片主键。仅有权详情返回临时预览，Excel 不接受图片主键。";
                case "/openapi/stock/sale/transitions/approve", "/openapi/stock/sale/transitions/forceapprove" ->
                        "已附凭图时，另需 stock:sale:proofApprove、凭图查看权和有效图片。";
                case "/openapi/stock/incoming/direct-receipts" -> "无需做板，核验客户、仓库、工序和字段权限，条码保留前导零。仅生成直接收货草稿。";
                case "/openapi/dispatch/jobs/tickets/{id}/processes" -> "id 为裁剪工票主键。另授 GET /openapi/cutting/plan/tickets、"
                        + "GET /openapi/process/operation/options、GET /openapi/business/personnel/employees/options 和 GET /openapi/mps/order/{id}。"
                        + "按派工、工票、人员、制单、原订单、款号和工序权限复核，依制单顺序列出已审核且启用的工序。"
                        + "使用 processId 派工，stepId 仅标识制单工序行。工序编码、快照工时和工价另验制单及工序字段查看权。"
                        + "空列表表示没有可选制单工序，保留原独立派工入口。";
                case "/openapi/dispatch/jobs/receipt" -> "用最新版本签收，receiptQuantity 传正整件数，须有数量修改权。省略时签收剩余全部。";
                case "/openapi/dispatch/jobs/repair" -> "用最新版本返工，repairQuantity 传正整件数，须有返工量修改权。省略时处理本轮剩余全部。";
                case "/openapi/cutting/plan/{id}/ticket-labels" -> "id 为已审核计划主键，version 为最新计划版本。"
                        + "查询参数 ticketIds 重复传入 1 至 100 个不同工票主键，按请求顺序返回。"
                        + "须有 cutting:plan:query、cutting:plan:print、mps:order:query 及原制单来源字段与记录范围。"
                        + "必需字段为 cuttingPlan 的 mpsLineId、status、tickets、ticketNo、ticketQty、ticketStatus。"
                        + "只允许待扫码和已扫码补打，跨单、过期、部分不可见或无效票整批拒绝。按原票号编码，服务端不作扫码或打印登记。"
                        + "预览和输出前分两次查询，任一批次校验失败须整体停止。";
                case "/openapi/cutting/plan/batches" -> "每批 2 至 50 个不同配码行，逐行转裁剪草稿，按提交顺序返回主键。"
                        + "另授 POST /openapi/cutting/plan 和 GET /openapi/mps/order/executions，指定排产时另授 GET /openapi/supply/Schedule/{id}。";
                default -> "";
            };
        }

        /**
         * 执行流程：识别报表与单据场景 -> 解释批次来源和库存数量含义 -> 补充操作条件。
         * @return 当前库存入口的调用说明
         */
        private String stockNotes() {
            if (stock == StockKind.otherout) {
                return "manualEditLocked=true 表示由领料通知转出，禁止改写和删除。须在其他出库单审核、过账，已过账先冲销再作废。";
            }
            if (stock == StockKind.transfer && (path.endsWith("/page") || path.endsWith("/{id}") || path.endsWith("/transitions/unapprove"))) {
                return "按单据及调出、调入仓范围查询。manualEditLocked=true 表示智能调拨，不可手工修改和反审核，已过账单须先冲销再作废。";
            }
            // 报表使用汇总行定位下钻范围，流水只接受真实批次主键。
            if (report != null) {
                // 截止时刻同时限制报表、流水和导出，不能与其他库存报表混用。
                String cutoff = report == StockReportKind.report
                        ? "指定 dateEnd 后可传 endTime（HH:mm:ss），需有过账时间查看权，包含截止秒，省略按日末。" : "";
                if (path.endsWith("/events")) return "lotId 取批次行 id，不能用汇总行 id。按过账日筛选，delta 有符号，runningBalance 为变动后实存。" + cutoff;
                if (path.endsWith("/options/warehouseId")) return "仅返回授权范围内可查看的仓库，value 用于 warehouseId。";
                String drill = "传汇总行 id 作为 groupKey 并保留原业务筛选，可查该组批次。表头按当前层级授权列筛选，导出单批次流水时不传 headerFilters 或 headerSort。";
                return switch (report) {
                    case finished -> "按成品批次查看实存、占用、可用与库龄，批次 id 可用于查流水。导出单批次流水时不传 headerFilters 或 headerSort。";
                    case summary -> "按仓库、商品、单位及 PO、颜色、尺码、规格汇总。可用等于实存减占用。" + drill;
                    case report -> "dateStart 和 dateEnd 为过账日期，含首尾。期末等于期初加入库减出库。" + cutoff + drill;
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
                    case "forceapprove" -> "限已填写原因的草稿，另验独立强审、来源和仓库权限。强审不代替过账，库存约束仍然生效。"
                            + (stock == StockKind.sale ? "入库联动创建的销售出库单不能强审。" : "仅允许手工物料调拨单。");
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
                        + (stock == StockKind.count ? "使用 barcode 另需盘点扫码权。" : "")
                        + (stock == StockKind.transfer ? "仅选 lotId 时可传 materialCode，需调拨扫码权及 scanCode 查看权。"
                        + "可填入库条码、卷码或框#框号，URL 中 # 编为 %23。不得同时传 barcode、parent 或 keyword。" : "")
                        + (stock.source() != null ? "批选 sourceLineId 时 sourceDocumentIds 可传至多 50 个逗号分隔的原单主键，另需新增权及明细、来源行和必填字段的新增填写权。" : "")
                        + (stock == StockKind.allocate || stock == StockKind.sale ? "salesLineId 的 parent 传客户主键，skuId 可限定规格，需转单权。普通 lotId 选批时 parent 可传规格主键。" : "")
                        + (stock.columns.contains("skuId") ? RECEIPT_SKU_OPTIONS : "")
                        + (stock == StockKind.factoryreject ? "lotId 的 parent 传加工厂主键，只选原厂批次，需转单权。" : "")
                        + (stock.source() != null ? "sourceLineId 需转单权，parent 传客户主键，同时传 warehouseId。keyword 可填单号或单号#行号，编辑时可传 documentId 排除本单占用。" : "")
                        + (stock.source() != null || stock == StockKind.selfin ? "排除占用仅限当前草稿，需修改权、状态和数量查看权及原仓库、原明细和来源权限。新建和复制不排除。" : "")
                        + (stock != null && stock.stocktake() ? "盘点新行或换批次时带回 eventMark，即该批次的非零流水条数字符串快照。" : "")
                        + (stock.warehouseTransfer() ? "targetBinId 的 warehouseId 取目标仓库。" : "")
                        + (stock.columns.contains("binId") ? "binId 需同传 warehouseId。" : "")
                        + (stock == StockKind.selfin ? "progressId 需转单权和来源查询权。仅修改原草稿时可用 parent 传本单 id，排除自身占用。"
                        + "dispatchId 需转单权并另授 GET /openapi/dispatch/jobs/options。" : "")
                        + (stock == StockKind.otherin ? "color、size 的 parent 为款号主键。" : "")
                        + (stock == StockKind.safety ? "color 的 parent 为款号主键。" : "");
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
                    // 普通新增和修改请求均不得带入许可。
                    head.put("cutAllowedFlag", false);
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
            if (finance == FinanceKind.advance && !output && verb.equals("POST")) {
                // 续期示例与待预收池同一销售单，单据行金额低于该销售单的剩余额度。
                head.putAll(Map.of("advanceSalesId", "10001", "advanceSalesVersion", 0,
                        "advancePoolVersion", 1, "contractNo", "HT-01"));
            }
            if (finance != null && finance.linked()) {
                line.put("sourceVersion", 2);
                if (output) {
                    line.putAll(Map.of("sourceLabel", finance.statement() ? "DEMO-001#1" : "DEMO-001", "sourceAmount", "100.50", "sourceRemaining", "0"));
                    if (finance.statement()) head.put("settled", "false");
                }
            }
            // 只示范公共文件主键，不生成可访问地址或向工作簿传图片主键。
            if (stock == StockKind.sale && headers.contains("receiptImage") && !path.endsWith("/page")) {
                head.put("receiptImage", "10018");
                if (output && path.endsWith("/{id}")) head.put("receiptImages", List.of("10018", "10019"));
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
            if (sampleKind == SampleKind.quote && !path.endsWith("/page")) {
                body.put("crafts", List.of(result
                        ? Map.of("operationName", "车缝", "quantity", "2.5", "price", "4", "lineAmount", "10")
                        : Map.of("operationName", "车缝", "quantity", "2.5", "price", "4")));
            }
            if (sampleKind == SampleKind.schedule) row.put("orderLineId", "10007");
            if (sampleKind == SampleKind.progress || sampleKind == SampleKind.capacity) row.put("workCode", "WORK-01");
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
                // 框码按文本保留前导零，单框数量对应整框合格量。
                if (path.endsWith("/frame-receipts")) values.putAll(Map.of("inboundMode", InboundMode.FRAME.getValue(), "materialBarcode", "00178"));
                input.put("values",values);
            }
            if (path.endsWith("/batches") || path.endsWith("/deliveries") || path.endsWith("/frame-receipts")) {
                return Map.of("rows", List.of(input));
            }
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
            // 本单十件，确认十五元，加已审分摊二元五角。历史列出实际状态，不返回可提交指纹。
            if (path.endsWith("/allocations") || path.endsWith("/closures")) {
                var row = new LinkedHashMap<String, Object>(Map.of("id", "10001", "number", "DEMO-MPS-01",
                        "revision", 1, "totalQuantity", "10", "baseAmount", "15", "allocated", "2.5",
                        "totalAmount", "17.5", "unitCost", "1.75", "sources", List.of(Map.of(
                        "number", "DEMO-CS-01", "date", "2026-12-28", "status", "APPROVED", "allocated", "2.50"))));
                if (path.endsWith("/closures")) {
                    row.putAll(Map.of("seq", 1, "state", "COLLECTED", "operationTime", "2026-12-28 10:00:00"));
                    var closed = new LinkedHashMap<>(row);
                    closed.putAll(Map.of("seq", 2, "state", "CLOSED", "reason", "已核对当期分摊",
                            "operationTime", "2026-12-28 10:30:00"));
                    return List.of(closed, row);
                }
                row.putAll(Map.of("version", 2, "seq", 0, "state", "PENDING", "current", false,
                        "fingerprint", "c".repeat(64)));
                return row;
            }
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
            if (result == void.class && path.equals("/openapi/srm/bid/{id}/files/{fileId}")) {
                // 图稿和凭证通过询价单授权读取，返回实际文件格式。
                var attachment = Map.of("schema", Map.of("type", "string", "format", "binary"));
                responses.put("200", Map.of("description", "询价图稿或报价凭证，按 Content-Disposition 保存",
                        "content", Map.of("application/pdf", attachment, "image/png", attachment,
                                "image/jpeg", attachment, "image/webp", attachment)));
                op.put("x-response-example", "HTTP 200 · Content-Type: application/pdf · 二进制附件");
            } else if (result == void.class && path.equals("/openapi/srm/relation/changes/{id}/attachment")) {
                // 只按申请键读取已绑定文件，不向外公开存储地址。
                var attachment = Map.of("schema", Map.of("type", "string", "format", "binary"));
                responses.put("200", Map.of("description", "有权预览的申请附件，禁止缓存",
                        "content", Map.of("application/pdf", attachment, "image/png", attachment, "image/jpeg", attachment)));
                op.put("x-response-example", "HTTP 200 · Content-Type: application/pdf · Cache-Control: private, no-store · 二进制文件");
            } else if ((evidence || path.equals("/openapi/finance/tradefee/attachments/files/{fileId}")) && result == void.class) {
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
                if (path.equals("/openapi/project/bid/{id}") || path.equals("/openapi/project/design/{id}")
                        || path.equals("/openapi/order/custom/{id}")) {
                    // 业务详情由授权后的扁平映射返回，按各自可见范围补充可选模型。
                    describeTechnicalAndProject((ObjectNode) deref(type).path("properties").path("data"));
                }
                // StockVO 以 JsonValue 扁平输出，预览结果按每个扫描码分组，盘点另有事件标识。
                if (path.startsWith("/openapi/stock/") && (path.endsWith("/scan-previews") || path.endsWith("/frame-previews"))) {
                    // 仅列出各预览场景共用的批次定位列，不把其他有权属性设为必填。
                    var fields = new LinkedHashMap<String, Object>();
                    fields.put("value", Map.of("type", "string", "description", "批次主键"));
                    fields.put("label", Map.of("type", "string", "description", "按授权拼接的批次名称"));
                    if (path.startsWith("/openapi/stock/count/")) fields.put("eventMark", Map.of("type", "string", "description", "保存盘点时回传"));
                    // 当前操作的返回模型包含两层数组，外层顺序与请求代码一一对应。
                    var resultFields = (ObjectNode) deref(type).path("properties");
                    resultFields.set("data", Json.mapper().valueToTree(Map.of("type", "array", "items",
                            Map.of("type", "array", "items", Map.of("type", "object", "properties", fields)))));
                }
                if (path.equals("/openapi/accounting/voucher/{id}") || path.equals("/openapi/accounting/template/{id}")) {
                    // VoucherVO 通过 JsonValue 按权限组装映射。补全各详情的主键、业务列与来源，保留其余可选属性。
                    var properties = ((ObjectNode) deref(type).path("properties").path("data")).putObject("properties");
                    for (String field : List.of("id", "bookId", "bookName", "sourceType", "number", "remark", "status")) {
                        properties.putObject(field).put("type", "string");
                    }
                    properties.putObject("version").put("type", "integer");
                    if (path.endsWith("/voucher/{id}")) {
                        properties.putObject("bookLocked").put("type", "boolean").put("readOnly", true);
                        // 首张来源键兼容既有调用，完整来源按分录组查询。
                        for (String field : List.of("sourceId", "sourceNumber", "templateId", "templateName", "date", "externalNo")) {
                            properties.putObject(field).put("type", "string");
                        }
                        properties.putObject("sourceNumbers").put("type", "array").put("readOnly", true)
                                .putObject("items").put("type", "string");
                        // 借方和贷方分别按十进制文本输出，科目需独立来源权。
                        var line = properties.putObject("lines").put("type", "array").putObject("items")
                                .put("type", "object").putObject("properties");
                        for (String field : List.of("id", "subjectId", "subjectName", "debit", "credit", "memo")) {
                            line.putObject(field).put("type", "string");
                        }
                    } else {
                        // 模板只在有对应科目查看权时回显科目主键和名称。
                        for (String field : List.of("name", "debitId", "debitName", "creditId", "creditName", "adjustmentId", "adjustmentName")) {
                            properties.putObject(field).put("type", "string");
                        }
                    }
                }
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
                    } else if (cooperation != null && path.endsWith("/material-receipt-trace")) {
                        // 入库入口示例标记当前单据。加工单入口只核原行，不选定某一笔入库。
                        boolean accessory = cooperation == CooperationKind.accessoryin;
                        // 已过账七件，另有待过账两件。余量按有效单占用计算。
                        var posted = Map.of("number", "DEMO-RC-01", "date", "2026-12-30", "seq", 2,
                                "warehouse", "示例一仓", "status", "POSTED", "quantity", "7", "current", cooperation != CooperationKind.material);
                        // 已审核的入库在过账前占用加工额度，不计入实际已收。
                        var pending = Map.of("number", "DEMO-RC-02", "date", "2026-12-31", "seq", 1,
                                "warehouse", "示例二仓", "status", "APPROVED", "quantity", "2", "current", false);
                        // 数量始终按单据原精度给出，示例不提供单价和金额。
                        data = Map.of("number", "DEMO-MT-01", "lines", List.of(Map.of(
                                "seq", 1, "material", accessory ? "示例辅料" : "示例面料", "spec", "示例规格",
                                "accessoryFlag", accessory, "quantity", "12", "receivedQty", "7", "pendingQty", "2",
                                "remainingQty", "3", "receipts", List.of(posted, pending))));
                    } else if (cooperation != null && path.endsWith("/buy-receipt-trace")) {
                        var totals = Map.of("postedReturn", "1", "pendingReturn", "2", "netInbound", "9",
                                "reviewed", "7", "awaiting", "0");
                        var receipt = Map.of("number", "DEMO-IN-01", "seq", 1, "status", "POSTED", "quantity", "10",
                                "financeApproved", true, "totals", totals, "returns", List.of(
                                        Map.of("number", "DEMO-RT-01", "seq", 1, "status", "POSTED", "quantity", "1"),
                                        Map.of("number", "DEMO-RT-02", "seq", 1, "status", "DRAFT", "quantity", "2")));
                        data = Map.of("number", "DEMO-BUY-01", "lines", List.of(Map.of("seq", 1, "style", "示例款号",
                                "quantity", "12", "pendingInbound", "0", "postedInbound", "10",
                                "totals", totals, "receipts", List.of(receipt))));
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
                            data = mps ? Map.of("total", 1, "list", List.of(businessDocument(true)), "reverseOrderEnabled", false)
                                    : Map.of("total", 1, "list", List.of(businessDocument(true)));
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
                        // 两笔自制入库共六件，同一报工可以分批入库，不能按报工号合并。
                        order.put("selfReceipts", List.of(
                                Map.of("id", "10032", "productionLineId", "10004", "date", "2027-01-07", "number", "DEMO-RK-02",
                                        "sequence", 1, "progressNumber", "DEMO-BG-01", "mpsNumber", "DEMO-ZD-01", "mpsSeq", 1, "quantity", "2"),
                                Map.of("id", "10031", "productionLineId", "10004", "date", "2027-01-06", "number", "DEMO-RK-01",
                                        "sequence", 1, "progressNumber", "DEMO-BG-01", "mpsNumber", "DEMO-ZD-01", "mpsSeq", 1, "quantity", "4")));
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
                    } else if (pricing && path.endsWith("/purchase-imports/preview")) {
                        data = List.of("ADD");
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
                    var row = path.contains("/fee/") ? Map.of("id", "10002", "name", "打样费", "price", "50")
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
                            warehouseRuleFields() ? "label" : "code", warehouseRuleFields() ? "成品入库默认仓" : "DEMO-001", "extensions",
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
                if (kind != null && (path.endsWith("/batches") || path.endsWith("/deliveries")
                        || path.endsWith("/frame-receipts") || batchTransition())) data = List.of("10001");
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
                // 待签与已签查询使用相同批次结构。签收写操作返回原单标识，不返回候选列表。
                if (kind != null && kind.delivery() && verb.equals("GET")
                        && (path.endsWith("/delivery-lots") || path.endsWith("/delivery-signatures"))) {
                    data = List.of(Map.of("value", "10002", "label", "示例到货批次", "batch", "A1", "remaining", "10"));
                }
                if (kind != null && path.endsWith("/inspection-sources")) {
                    data = List.of(Map.of("value", "10001", "label", "示例收货批次", "remaining", "10", "exempt", false));
                }
                // 来源键取真实查询返回的选项 value，框码只能用于搜索。
                if (kind == SupplyKind.Inbound && path.endsWith("/options/{field}")) {
                    data = List.of(Map.of("value", "10001", "label", "示例检验单 · 00178 · 整框 10", "remaining", "10"));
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
                    // 签收进度与提交流程由服务端计算，不能作为可写 values。
                    if (kind.delivery()) derived.add("signed");
                    if (kind == SupplyKind.Rate || kind.inspection()) derived.add("submitted");
                    if (kind == SupplyKind.Rate || kind == SupplyKind.Inbound) {
                        fields.put("financeChecked", Map.of("type", "boolean", "readOnly", true));
                    }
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
                // 来源回查复用新建路径，data 返回主键与来源版本。普通新建响应仍按实际 DTO 输出。
                Object successful = type;
                if (op.containsKey("x-source-lookup-example")) {
                    var decimal = Map.of("type", "string", "pattern", "^[0-9]+$");
                    var source = Map.of("type", "object", "required", List.of("id", "version"),
                            "properties", Map.of("id", decimal, "version", decimal));
                    var lookup = Map.of("type", "object", "required", List.of("ok", "code", "data"), "properties",
                            Map.of("ok", Map.of("type", "boolean"), "code", Map.of("type", "integer"), "data", source));
                    successful = Map.of("oneOf", List.of(type, lookup));
                }
                responses.put("200",Map.of("description",Boolean.TRUE.equals(op.get("deprecated"))
                        ? "原启停入口只返回业务错误，须改用收款账户变更。" : importing
                        ? "导入成功需同时满足 ok=true、code=0 和 data.status=SUCCESS。VALIDATION_FAILED 表示整批未保存，请修正后使用新请求号。"
                        : "业务成功需同时满足 ok=true、code=0。字段按实际权限返回。",
                        "content",Map.of("application/json",Map.of("schema",successful,"example",response))));
            }
            Map.of("400","REQUEST_ID_REQUIRED","401","INVALID_APP","403","ENDPOINT_DENIED",
                    "409","DUPLICATE_REQUEST","429","RATE_LIMIT").forEach((status,msg) ->
                    responses.put(status,Map.of("description",msg,"content",Map.of("application/json",
                            Map.of("example",Map.of("ok",false,"code",Integer.parseInt(status),"msg",msg))))));
            // 绑定来源的请求有额外体积限制，仅支持回查的入口返回来源未找到。
            if (OpenSourceAspect.supports(binding.handler(), binding.route().key())) {
                responses.put("413", sourceError(413, "SOURCE_TOO_LARGE"));
                if (op.containsKey("x-source-lookup-example")) responses.put("404", sourceError(404, "SOURCE_NOT_FOUND"));
            }
            op.put("responses",responses);
        }

        /**
         * 执行流程：保留来源错误状态 -> 写入网关实际返回的拒绝示例。
         * @param status HTTP 状态
         * @param message 来源拒绝原因
         * @return OpenAPI 错误响应定义
         */
        private Map<String, Object> sourceError(int status, String message) {
            return Map.of("description", message, "content", Map.of("application/json",
                    Map.of("example", Map.of("ok", false, "code", status, "msg", message))));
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
            // 用已审送货单演示分批签收，用草稿工价单演示待审核状态。
            if (kind.delivery()) row.putAll(Map.of("status", "APPROVED", "signed", "部分签收"));
            if (kind == SupplyKind.Rate) row.putAll(Map.of("submitted", "已提交", "financeChecked", false));
            if (kind == SupplyKind.Issue || kind == SupplyKind.Extra || kind == SupplyKind.Refund) {
                row.putAll(Map.of("mpsId", "10001", "mpsIdLabel", "DEMO-MPS-01"));
            }
            // 与写入示例对应，全检十件均合格，合格数和结果只出现在响应。
            if (kind.inspection()) {
                row.putAll(Map.of("accepted", "10", "result", "合格", "sourceType", InspectionSource.RECEIPT.name()));
                if (path.endsWith("/{id}")) {
                    // 理化明细的既有行键与动态列工作簿使用同一个示例主键。
                    var test = Json.mapper().createObjectNode().put("id", "10002").put("criterionId", "10001")
                            .put("criterionVersion", "0").put("testName", "缩水率").put("testUnit", "%")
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
            if (key.endsWith("Id") || Set.of("id", "data", "createBy", "checkBy", "updateBy").contains(key)) return "10001";
            if (key.endsWith("Date") || key.equals("date")) return "2026-12-25";
            if (key.endsWith("Time")) return "2026-12-25 09:00:00";
            if (key.toLowerCase(Locale.ROOT).contains("code")) return "DEMO-01";
            return switch (key) {
                case "amount","price","capacity","quantity","ratio","rate",
                        "oldPrice","newPrice","oldQuantity","newQuantity" -> "10";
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

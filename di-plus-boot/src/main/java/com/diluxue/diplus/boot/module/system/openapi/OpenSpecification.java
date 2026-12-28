package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.WarehouseUsage;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationExcelVO;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceExcelVO;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.diluxue.diplus.boot.module.business.sample.service.SampleKind;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockExcelVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportKind;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionType;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.core.util.Json;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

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
        /** 月结包含独立的结账和反结账操作，不属于库存只读报表。 */
        private final boolean month;
        /** 条码与价格共用规格定位，页面设计仅投影来源款号。 */
        private final boolean sku;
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
        private String url;

        Operation(OpenRoutes.Binding binding) {
            this.binding = binding;
            String[] key = binding.route().key().split(" ",2);
            verb = key[0];
            path = key[1];
            url = path;
            sampleKind=path.startsWith("/openapi/sample/")?SampleKind.valueOf(path.split("/")[3]):null;
            // 此处仅接收目录内已按类别展开的固定路径。
            outside = path.startsWith("/openapi/cooperation/outside/");
            warehouseRule = path.equals("/openapi/basic/warehouse-rule") || path.startsWith("/openapi/basic/warehouse-rule/");
            // 排除只读台账，其他路径均已按可操作单据白名单展开。
            cooperation = !outside && path.startsWith("/openapi/cooperation/") ? CooperationKind.valueOf(path.split("/")[3]) : null;
            // 以固定业务前缀识别财务、规格与月结，通用页面字段接口仍按页面资源解析。
            finance = path.startsWith("/openapi/finance/") ? FinanceKind.valueOf(path.split("/")[3]) : null;
            sku = path.matches("/openapi/product/(barcode|price)(/.*)?");
            month = path.startsWith("/openapi/stock/month/");
            // 不根据路径后缀猜测权限类型，单据与报表均有 page 和 exports。
            String stockKey = path.startsWith("/openapi/stock/") ? path.split("/")[3] : "";
            stock = stockKey.isEmpty() ? null : Arrays.stream(StockKind.values()).filter(k -> k.name().equals(stockKey)).findFirst().orElse(null);
            report = stockKey.isEmpty() || month || stock != null ? null : StockReportKind.valueOf(stockKey);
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
            if (cooperation != null && !path.contains("/row-fields/")) {
                // 文档明确条件转单授权，避免手工开单被错误要求来源权限。
                op.put("description", op.get("description") + "。" + cooperationNotes());
            }
            if ((stock != null || report != null) && !path.contains("/row-fields/")) {
                // 按库存业务说明字段来源、仓库范围和账本约束。
                op.put("description", op.get("description") + "。" + stockNotes());
            }
            if (finance != null && !path.contains("/row-fields/")) {
                // 财务单据分别说明可选对象、金额方向和状态要求。
                op.put("description", op.get("description") + "。" + financeNotes());
            }
            if (sku) {
                // 规格状态动作不得夹带普通编辑字段。
                op.put("description", op.get("description") + "。另验来源款号范围和规格字段权限。"
                        + (path.endsWith("/candidates") ? "仅返回可用于本入口新增的候选。"
                        : path.endsWith("/barcode") && verb.equals("POST") ? "使用候选款号的 itemVersion、款色和尺码主键，条码按文本传递。"
                        : verb.equals("GET") ? "动态字段按款号来源只读展示。"
                        : "id、version 取当前规格，itemId 取所属款号。"
                        + (path.endsWith("/barcode") ? "改码前先停用条码并撤销价格审核。"
                        : path.endsWith("/price") ? "至少填写一项非负价格。仅未审核的已有价格可修改。"
                        : "启停、审核与反审核分别调用专用接口。")));
            }
            if (path.equals("/openapi/product/item/sku/status") || path.equals("/openapi/product/item/sku/approval")) {
                // 原款号入口以主档版本定位，审批的参数值决定额外的独立操作权。
                op.put("description", op.get("description") + "。id、version 取所属款号，skuId 取规格。"
                        + (path.endsWith("/approval") ? "priceApprovedFlag 为 true 时另需 product:price:approve，为 false 时另需 product:price:revoke。"
                        : "disabledFlag 为 true 表示停用，false 表示启用。"));
            }
            if (month) {
                // 月结以仓库和月份定位，不能使用库存单据的 id 和 version。
                op.put("description", op.get("description") + "。按仓库和来源款号权限核验。"
                        + (path.endsWith("/options/warehouseId") ? "选项 value 用作 warehouseId。"
                        : "month 使用 YYYY-MM。" + (verb.equals("GET") ? "查询成品月度期初、出入库与期末。"
                        : "先查最新整仓 version。须能操作本仓并查看整仓成品，只允许已结束的自然月。"
                        + (path.endsWith("/closures") ? "按待结月份顺序结账，补结时传 catchUp=true。" : "仅反结最后已结月，不传 catchUp。"))));
            }
            if (kind != null && kind.inspection() && !path.contains("/transitions/")) {
                // 仅分档检验单支持检验员和抽检协议。
                op.put("description", op.get("description") + "。sourceId 取本类采购收货单，inspectorId 取有权选择的检验员。"
                        + "FULL 为全检，SAMPLE 为抽检。抽检时 rejected ≤ sampleQuantity ≤ quantity，不合格时须填 defect。"
                        + "accepted 和 result 为只读。");
            }
            if ((kind == SupplyKind.Inbound || kind == SupplyKind.Reject) && !path.contains("/transitions/")) {
                // 保留通用质检历史来源，新增两个分档来源均受对应记录和字段范围限制。
                op.put("description", op.get("description") + "。可选来源包括来料质检、面料检验单和辅料检验单，按来源权限和剩余额度筛选。");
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
                        : path.startsWith("/openapi/pageFields/finance") ? "。财务单据仅草稿可改，需核对记录版本和页面版本。"
                        : "。仅草稿可改，需核对记录版本和页面版本。" + (path.startsWith("/openapi/pageFields/stock")
                                ? "操作仓库必须在授权范围内。" : "关联生产来源时另需转单权限。")));
            }
            if (path.contains("/row-fields/")) {
                op.put("description",op.get("description") + "。section 指定当前详情分组，使用已保存明细的行键和版本。"
                        + ("GET".equals(verb) ? "导出当前有权查看的动态列。"
                        : "仅返回按行键分组的草稿补丁，不写库。请合并到原明细的 rowExtensions 后按原单保存。空白保留，#清空 删除值。"));
            }
            op.put("x-open-grants",List.of(route));
            op.put("parameters",parameters);
            parameters.add(Map.of("in","header","name","X-Request-Id","required",true,"description","每次调用生成新值，应用内唯一",
                    "schema",Map.of("type","string","pattern","^[A-Za-z0-9._-]{1,64}$"),"example","demo-0001"));
            parameters.add(Map.of("in","header","name","X-Act-As","required",false,"description","代办用户主键，名单外按应用执行",
                    "schema",Map.of("type","string")));
            request.put("method",verb);
            request.put("headers",Map.of("X-App-Id","<APP_ID>","X-App-Key","<APP_KEY>","X-Request-Id","<UNIQUE_REQUEST_ID>"));
            for (Parameter p : method.getParameters()) bind(p);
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
            resolved.referencedSchemas.forEach((name,s) -> models.put(name,Json.mapper().valueToTree(s)));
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
                        "properties",Map.of(name,Map.of("type","string","format","binary"))),Map.of(name,"@demo.xlsx"),true);
                return;
            }
            if (body != null && (sampleKind != null || cooperation != null || stock != null || finance != null)
                    && !path.contains("/transitions/") && !path.endsWith("/imports")) {
                // 扁平单头和明细按各自枚举声明，纠错行另走导入契约。
                payload("application/json", documentContract(false), sampleKind != null ? sampleDocument(false) : businessDocument(false), true);
                return;
            }
            JsonNode type = schema(p.getParameterizedType());
            if (body != null) {
                Object example = kind == null ? inputExample(type) : supplyBody();
                payload("application/json",kind == null ? type : supplySchema(),example,body.required());
            } else if (variable != null || param != null) {
                parameter(name,type,variable != null,variable != null || param.required() && ValueConstants.DEFAULT_NONE.equals(param.defaultValue()));
            } else {
                JsonNode dto = deref(type);
                dto.path("properties").fields().forEachRemaining(e ->
                        parameter(e.getKey(), e.getValue(),false,required(dto,e.getKey())));
            }
        }

        /** 默认仓库规则仅有档案字段，无单据状态和明细行。 */
        private boolean warehouseRuleFields() {
            return path.startsWith("/openapi/pageFields/basicWarehouseRule/");
        }

        /** 执行流程：识别外协、库存、财务与仓库规则的页面资源 -> 复用记录字段示例。 */
        private boolean documentFields() {
            // 财务的单头、明细与其他业务单据共用页面发布和记录版本契约。
            return warehouseRuleFields() || path.startsWith("/openapi/pageFields/cooperation")
                    || path.startsWith("/openapi/pageFields/stock") || path.startsWith("/openapi/pageFields/finance");
        }

        /** 同一订单 DTO 复用于采购、申购和生产，示例只填对应类型的业务字段。 */
        private Object inputExample(JsonNode type) {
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
                    return Map.of("itemId", "10006", "itemVersion", 2, "itemColorId", "10007", "itemSizeId", "10008", "barcode", "DEMO-001");
                }
                // 专用动作只接收定位参数和目标状态。
                var input = new LinkedHashMap<String, Object>(Map.of("id", "10001", "version", 1, "itemId", "10006"));
                if (path.endsWith("/status")) input.put("disabledFlag", true);
                if (path.endsWith("/barcode")) input.put("barcode", "DEMO-002");
                if (path.endsWith("/price")) input.putAll(Map.of("tagPrice", 120, "outPrice", 90, "costPrice", 60));
                return input;
            }
            if ((cooperation != null || stock != null || finance != null) && path.contains("/transitions/")) {
                // 专用动作不接收其他单据内容。
                return Map.of("id", "10001", "version", 1);
            }
            if(path.endsWith("/webhook-events")) {
                return Map.of("button","列表·独立发送","revision",5,"ids",List.of("10001","10002"));
            }
            if (path.matches("/openapi/order/[^/]+") && !verb.equals("DELETE") && deref(type).path("properties").has("lines")) {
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
                if (path.endsWith("/production-order")) {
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
                if (!verb.equals("DELETE") && !path.endsWith("/status")) {
                    row.put("payee","示例公司");
                    row.put("bankName","示例银行");
                    row.put("bankAccount","10000001");
                    row.put("accountType",2);
                    row.put("status",1);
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

        /** 整档导入复用行 DTO 时按入口选取实际列，避免携带其他单据的专用字段。 */
        private Map<String,String> importExample() {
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
                        case "accountId" -> "示例收款账户";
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
                if (stock == StockKind.selfin) row.put("binId", "DEMO-BIN-01");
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
                if (cooperation == CooperationKind.consume) row.put("lossQuantity", documentValue("lossQuantity"));
                return row;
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

        private void parameter(String name,JsonNode type,boolean pathValue,boolean required) {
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
            if (name.equals("section") && path.contains("/row-fields/")) {
                example = path.contains("/production-order/") ? "poRows"
                        : path.contains("/order/") || cooperation != null || stock != null || finance != null ? "lines"
                        : path.contains("/product/item-route/") ? "routes"
                        : path.contains("/product/item/") ? "colors" : "specs";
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
                    if (path.endsWith("/options")) query.put(name, example);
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
            if (finance != null) {
                // 关联选项按单据实际接受的关联字段生成，往来对象必须同传方向内的对象类型。
                if (pathValue && name.equals("field")) {
                    // 只有预收款可以选择收款账户。
                    var selectors = new ArrayList<>(List.of("partnerId", "currencyId", "subjectId"));
                    if (finance == FinanceKind.advance) selectors.add("accountId");
                    type = Json.mapper().valueToTree(Map.of("type", "string", "enum", selectors));
                    example = "partnerId";
                }
                if (name.equals("partnerType")) {
                    // 其他关联选项不要求对象类别，示例只演示往来对象。
                    type = Json.mapper().valueToTree(documentProperty(name));
                    example = documentValue(name);
                    if (path.endsWith("/options")) query.put(name, example);
                }
                if (name.equals("status")) type = Json.mapper().valueToTree(documentProperty(name));
            }
            if (month) {
                // 表格查询与导出均按仓库、月份定位，日期不能传完整日。
                if (name.equals("month")) example = "2026-11";
                if (name.equals("warehouseId")) example = "10005";
                if (Set.of("month", "warehouseId", "pageNum", "pageSize").contains(name)) required = true;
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
                    if (stock != StockKind.factoryreject && stock != StockKind.salereturn && stock != StockKind.sale) return;
                    example = "10003";
                    if (stock != StockKind.sale) query.put(name, example);
                }
                if (name.equals("documentId") && stock != StockKind.sale && stock != StockKind.salereturn) return;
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
                    if (name.equals("processId") && cooperation != CooperationKind.process) return;
                    if (name.equals("editingId") && cooperation != CooperationKind.processin) return;
                }
                // Query 使用带下限约束的原生 int，不传时会绑定为零。
                if (name.equals("pageNum") || name.equals("pageSize")) required = true;
            }
            if (pathValue && kind != null && name.equals("field")) {
                example = kind.inputs.stream().filter(f -> f.endsWith("Id") || f.equals("demand")).findFirst().orElse("name");
                // 分档检验仅开放收货批次及授权人员选项。
                if (kind.inspection()) type = Json.mapper().valueToTree(Map.of("type", "string", "enum", List.of("sourceId", "inspectorId")));
            }
            parameters.add(Map.of("in",pathValue ? "path" : "query","name",name,
                    "schema",type,"required",required,"example",example));
            if (pathValue) url = url.replace("{"+name+"}",example.toString());
            else if (required || name.equals("pageNum") || name.equals("pageSize")) query.put(name,example);
        }

        private void payload(String contentType,Object type,Object example,boolean required) {
            op.put("requestBody",Map.of("required",required,"content",Map.of(contentType,Map.of("schema",type,"example",example))));
            request.put("contentType",contentType);
            request.put("body",example);
        }
        /** 动态业务单据按枚举白名单细化 values，状态动作只携带定位和并发控制参数。 */
        private Map<String,Object> supplySchema() {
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
                    case "inspectionType" -> Map.of("type", "string", "enum", Arrays.stream(InspectionType.values()).map(Enum::name).toList());
                    case "sampleQuantity" -> Map.of("type", "string", "description", "抽检必填，不得超过本批覆盖量");
                    case "inspectionItems" -> Map.of("type", "string", "maxLength", 2000);
                    default -> Map.of("type", "string");
                });
                // 编辑补丁可以只带部分已授权列，合并后由服务检查必填。
                fields.put("values", kind.inspection() && verb.equals("PUT")
                        ? Map.of("type", "object", "properties", props)
                        : Map.of("type","object","properties",props,"required",kind.required));
            }
            if (kind.inspection() && !transition) {
                // 动态字段与 values 同级，修改可只提交扩展字段。
                fields.put("extensions", Map.of("type", "object", "additionalProperties",
                        Map.of("type", "array", "items", Map.of("type", "string"))));
                return Map.of("type", "object", "properties", fields,
                        "required", verb.equals("POST") ? List.of("values") : List.of("id", "version"));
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
            var headers = finance != null ? finance.headers : stock != null ? stock.headers : cooperation == null ? sampleKind.headers : cooperation.headers;
            // 子行列独立于单头，避免混入上游专属字段。
            var columns = finance != null ? finance.columns : stock != null ? stock.columns : cooperation == null ? sampleKind.columns : cooperation.columns;
            // 单据枚举登记的创建必填列，编辑仅强制 ID 与并发版本。
            var mandatory = finance != null ? finance.required : stock != null ? stock.required : cooperation == null ? sampleKind.required : cooperation.required;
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
            // 关联键和精确数值使用字符串，状态及只读计算列只出现在响应。
            headers.forEach(k->props.put(k,sampleKind != null ? str : documentProperty(k)));
            columns.forEach(k->line.put(k,sampleKind != null ? str : documentProperty(k)));
            if (!output && stock == StockKind.count) {
                // 只有盘点接受事件版本作为并发条件，绝不提供账面数或盘盈亏写入口。
                line.put("eventMark", Map.of("type","string","pattern","^[0-9]{1,19}$",
                        "description","新行或换批次时原样传入对应 lotId 候选项的 eventMark"));
            }
            if (output) {
                if (stock != null) {
                    // 实时库存仅属于候选项，单据只展示保存的商品维度和计算结果。
                    stock.derived.stream().filter(k -> !Set.of("balance", "available").contains(k))
                            .forEach(k -> line.put(k, documentProperty(k)));
                }
                // 在外业务只回显已授权的原批次，不能由客户端改写。
                if (cooperation != null && cooperation.outside()) line.put("stockId", documentProperty("stockId"));
                // 返回时标签需要关联数据可见，不能将标签设为必填字段。
                headers.stream().filter(k -> k.endsWith("Id")).forEach(k -> props.put(k.substring(0, k.length()-2) + "Name", str));
                line.keySet().stream().filter(k -> k.endsWith("Id")).toList()
                        .forEach(k -> line.put(k.substring(0, k.length()-2) + "Name", str));
                // 计算和审计信息依查看权返回。
                var summary = finance == null
                        ? List.of("number", "status", "totalQuantity", "createByName", "updateByName", "createTime", "updateTime")
                        : List.of("number", "status", "baseAmount", "balance", "createTime", "updateTime", "approveTime", "postTime", "reverseTime");
                // 财务合计区分原币和本币，不提供库存数量或人员字段。
                summary.forEach(k -> props.put(k, documentProperty(k)));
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
                if (stock == StockKind.count) lineRequired.add("eventMark");
                item.put("required", lineRequired);
                if (stock == StockKind.otherin || stock == StockKind.safety) {
                    // 有且只有一类商品主键，不能将两个来源合并为同一商品。
                    item.put("oneOf", List.of(Map.of("required", List.of("materialId")), Map.of("required", List.of("styleId"))));
                }
            }
            if (!output || !path.endsWith("/page")) {
                // 列表不包含详情明细。编辑提交时按稳定行键合并。
                var lines = new LinkedHashMap<String,Object>();
                lines.put("type","array");
                lines.put("items",item);
                lines.put("description",output ? "可见的单据明细" : "编辑时省略保留，提交时须带齐保留行的 id，新增行省略 id。");
                if ((stock != null || finance != null) && !output) {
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
            String label = finance != null ? FinanceExcelVO.TITLES.getOrDefault(key, key)
                    : stock == null ? CooperationExcelVO.TITLES.getOrDefault(key, key) : StockExcelVO.title(stock, key);
            if (finance != null && key.equals("partnerType")) {
                // 应付可以使用供应商或加工厂，应收仅限客户。
                return Map.of("type", "string", "description", label, "enum", finance.payable
                        ? List.of(FinanceKind.Partner.SUPPLIER.name(), FinanceKind.Partner.FACTORY.name())
                        : List.of(FinanceKind.Partner.CUSTOMER.name()));
            }
            if (finance != null && key.equals("status")) {
                // 财务冲销后保留独立的终态。
                return Map.of("type", "string", "description", label, "enum", Arrays.stream(FinanceKind.Status.values()).map(Enum::name).toList());
            }
            // 核销数量不包含损耗，合计包含损耗，两个概念在契约中分开。
            if (cooperation == CooperationKind.consume && "quantity".equals(key)) label = "实耗数量，可为零";
            if (cooperation == CooperationKind.consume && "totalQuantity".equals(key)) label = "实耗和损耗合计";
            if (key.endsWith("Id")) label += "（传关联主键字符串）";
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
         * 执行流程：区分状态、选项、工作簿与普通单据 -> 按往来方向补充金额及单头必填规则。
         * @return 当前财务入口的接入说明
         */
        private String financeNotes() {
            // 专用动作只能按原单状态及版本执行，不能借此修改金额。
            if (path.contains("/transitions/")) return "传最新 id、version。仅草稿可审核或作废，已审核可过账或反审核，已过账可冲销。";
            // 类型和往来对象必须配套，不允许以另一类单位的同名标签代替。
            String partners = finance.payable ? "应付对象限 SUPPLIER 或 FACTORY。" : "应收对象限 CUSTOMER。";
            if (path.endsWith("/options")) return partners + "查询 partnerId 需传 partnerType，selectedId 用于回显。只选有权引用的来源。";
            if (path.contains("/import")) return partners + "导入按 groupKey 分单，关联档案使用模板可见标签，纠错需重传全部行。";
            if (path.endsWith("/exports")) return "按列表筛选和字段权限导出可见明细，无数据时返回 JSON 提示。";
            if (path.endsWith("/history")) return "按原单可见范围查询操作摘要，不返回金额和操作者主键。";
            if (verb.equals("GET")) return partners + "金额和汇率为十进制字符串，余额按可见往来记录计算。";
            // 只有预收款限正数，异常费用的减款按负方向减少应付。
            return partners + "仅编辑草稿，修改需传原 id、version。汇率为正数。"
                    + (finance.positiveOnly()
                    ? "每行金额须为正。" : "每行金额与总金额均非零，负数表示减少。")
                    + (finance == FinanceKind.advance ? "收款账户 accountId 必填。" : "")
                    + (finance.required.contains("reason") ? "逐行填写原因 reason。" : "");
        }

        /**
         * 执行流程：判断调用场景 -> 列出对应的来源、状态或参数限制 -> 补充加工单的条件授权。
         * @return 接入方可直接查阅的约束说明
         */
        private String cooperationNotes() {
            if (path.contains("/transitions/")) {
                // 每次独立操作重新读取版本，不沿用审核前的旧版本。
                return "仅传 id 和最新 version，需有状态查看权。"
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
                        + (cooperation == CooperationKind.process ? "查询生产来源需转单权，productionLineId 的 parent 为生产单 ID，可用 processId 筛选工序。" : "")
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
                notes += "成品行填 styleId，用料行填 materialId。引用生产单时另需 cooperation:process:transfer，成品行须带 productionLineId。";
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
            // 报表使用汇总行定位下钻范围，流水只接受真实批次主键。
            if (report != null) {
                if (path.endsWith("/events")) return "lotId 取批次行 id，不能用汇总行 id。按过账日筛选，delta 有符号，runningBalance 为变动后实存。";
                if (path.endsWith("/options/warehouseId")) return "仅返回授权范围内可查看的仓库，value 用于 warehouseId。";
                String drill = "传汇总行 id 作为 groupKey 并保留原筛选条件，可查该组批次。";
                return switch (report) {
                    case finished -> "按成品批次查看实存、占用、可用与库龄，批次 id 可用于查流水。";
                    case summary -> "按仓库、商品、单位及 PO、颜色、尺码、规格汇总。可用等于实存减占用。" + drill;
                    case report -> "dateStart 和 dateEnd 为过账日期，含首尾。期末等于期初加入库减出库。" + drill;
                    case warning -> "按仓库、商品对比可用量与已生效上下限。有预警状态查看权时默认仅看异常，warningStatus 传全部可含正常项。" + drill;
                };
            }
            // 区分库存状态与账务状态，安全线没有过账动作。
            if (path.contains("/transitions/")) {
                // 配货不直接出库，避免将占用误读为库存扣减。
                if (stock == StockKind.allocate) return "传最新 id、version。配货过账确认预占，实际出库由销售单办理。冲销前先处理承接该行的销售单。";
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
                        + (stock == StockKind.factoryreject ? "lotId 的 parent 传加工厂主键，只选原厂批次。" : "")
                        + (stock.source() != null ? "sourceLineId 需转单权，parent 传客户主键，同时传 warehouseId。keyword 可填单号或单号#行号，编辑时可传 documentId 排除本单占用。" : "")
                        + (stock == StockKind.count ? "盘点新行或换批次时带回 eventMark，即该批次的非零流水条数字符串快照。" : "")
                        + (stock == StockKind.transfer ? "targetBinId 的 warehouseId 取目标仓库。" : "")
                        + (stock == StockKind.selfin ? "progressId 需转单权和来源查询权。仅修改原草稿时可用 parent 传本单 id，排除自身占用。binId 需同传 warehouseId。" : "")
                        + (stock == StockKind.otherin ? "binId 需同传 warehouseId，color、size 的 parent 为款号主键。" : "");
            }
            if (path.contains("/import")) return "同一 groupKey 的单头须一致，关联列传可见的完整标签或唯一首段编码。"
                    + (stock.source() != null ? "来源行填单号#行号，承接来源时需要转单权限。" : "")
                    + (stock == StockKind.count ? "盘点版本按导入时匹配的批次取得。" : "");
            if (path.endsWith("/exports")) return "按当前筛选及仓库范围导出有权查询的单据和明细。无可导出数据时返回 JSON 提示。";
            if (path.endsWith("/history")) return "要求单据和状态可见。返回操作名称和时间，不返回人员主键。";
            if (path.endsWith("/page")) return "按单据范围与仓库权限查询，调拨另校验目标仓库。明细使用详情接口读取。";
            if (path.endsWith("/{id}")) return "按字段及来源权限返回单头和明细。"
                    + (stock == StockKind.roll ? "传 print=true 仅用于已过账卷匹登记单的卷标数据。" : "");
            // 保存时明细按业务类型分别解释 quantity，避免混用盘点数和差异数。
            return "仅草稿可编辑。仓库另验操作范围，主键和精确数量用字符串。单头 extensions、明细 rowExtensions 按应用及字段授权。" + switch (stock) {
                case transfer -> "目标仓须与来源仓不同，lotId 取来源批次，targetBinId 取目标库位。";
                case count -> "quantity 是实盘数，可为零。新增行或换批次须原样回传对应 lotId 的 eventMark，期间有变动需重新盘点。";
                case adjust -> "填写调整原因，quantity 为有符号的非零差额。";
                case otherin -> "每行 materialId、styleId 二选一，分别表示面辅料和成品。";
                case selfin -> "progressId 选择已审核生产报工，按合格数和生产行剩余量限额。款号、PO、颜色、尺码由来源带入。";
                case otherout -> "按批次出库，草稿预占可用量。";
                case factoryreject -> "按原加工厂 factoryId 和已过账入库的成品批次 lotId 退厂，数量须为正。";
                case allocate -> "按客户与成品批次配货，保存即预占，过账后可由销售出库承接。";
                case sale -> "选择客户和成品批次，草稿预占库存，不产生收款。承接配货时传 sourceLineId，另需 stock:sale:transfer。";
                case salereturn -> "按客户和原销售行 sourceLineId 退货，继承原批次与价格，累计退货不得超过销售数量。";
                case roll -> "按面料批次逐卷登记，一行一卷，barcode 不得重复。";
                case safety -> "每行 materialId、styleId 二选一。quantity 为下限，可为零，upperQuantity 为可选上限。";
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
                case "warehouseId" -> "10005";
                case "materialId", "styleId" -> "10006";
                case "stockId", "lotId" -> "10007";
                default -> key.endsWith("Id") ? "10003" : text(key);
            };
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
            var required = finance != null ? finance.required : stock == null ? cooperation.required : stock.required;
            // 所有未在单头登记的必填项均来自明细组。
            var headers = finance != null ? finance.headers : stock == null ? cooperation.headers : stock.headers;
            for (String key : required) {
                // 使用与导入示例相同的原币、数量及日期。
                (headers.contains(key) ? head : line).put(key, documentValue(key));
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
            if (stock == StockKind.selfin && output) {
                // 与报工候选示例使用相同款色尺码，避免误认为可主动覆盖。
                line.putAll(Map.of("styleId", "10006", "po", "海外", "color", "藏青", "size", "M", "unit", "件"));
            }
            if (cooperation != null && cooperation.outside() && output) line.put("stockId", documentValue("stockId"));
            if (cooperation == CooperationKind.consume) line.put("lossQuantity", documentValue("lossQuantity"));
            if (stock == StockKind.count) {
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
            if(!result || !path.endsWith("/page"))body.put("lines",List.of(row));
            return body;
        }

        private Object supplyBody() {
            Map<String,Object> input = new LinkedHashMap<>();
            if (verb.equals("PUT") || path.contains("/transitions/")) {
                input.put("id","10001");
                input.put("version",1);
            }
            if (!path.contains("/transitions/")) {
                Map<String,String> values = new LinkedHashMap<>();
                for (String key : kind.required) values.put(key,text(key));
                input.put("values",values);
            }
            return input;
        }

        private void response(Type result) {
            Map<String,Object> responses = new LinkedHashMap<>();
            if (result == void.class) {
                responses.put("200",Map.of("description","Excel 文件流，按 Content-Disposition 保存",
                        "content",Map.of("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        Map.of("schema",Map.of("type","string","format","binary")))));
                op.put("x-response-example","HTTP 200 · Content-Disposition: attachment; filename=demo.xlsx · 二进制文件");
            } else {
                JsonNode type = schema(result);
                Object data = sample(deref(type).path("properties").path("data"),"data",0,true);
                if (cooperation != null || stock != null || finance != null) {
                    if (path.endsWith("/page") || path.endsWith("/{id}")) {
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
                            if (stock == StockKind.count) option.put("eventMark", "3");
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
                if (report != null) data = reportExample(type);
                if (month && path.endsWith("/options/warehouseId")) {
                    // 选仓示例的主键与查询和封账保持一致。
                    data = List.of(Map.of("value", "10005", "label", "DEMO-WH-01 · 示例成品仓"));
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
                    if (!path.endsWith("/barcode/candidates")) {
                        row.putAll(Map.of("id", "10001", "version", 1, "barcode", "DEMO-001", "disabledFlag", false));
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
                if(sampleKind!=null) {
                    if(path.endsWith("/page"))data=Map.of("list",List.of(sampleDocument(true)),"total",1);
                    else if(path.endsWith("/{id}"))data=sampleDocument(true);
                    else if(path.contains("/options/"))data=List.of(Map.of("id","10003","label","示例档案"));
                    else data="10001";
                }
                if(path.endsWith("/webhook-events"))data="ff3ab671-41af-4833-81c0-5a801c9c3332";
                if (path.endsWith("/row-fields/import")) {
                    data = Map.of("10002", Map.of(cooperation == null && stock == null && finance == null ? "ext_10003" : "ext_10004", List.of("A01")));
                }
                if (documentFields() && path.endsWith("/extensions")) {
                    // 避免通用递归示例在深度限制下丢失 field，导致调用方无法区分单头和明细键。
                    var fields = new ArrayList<Map<String, Object>>();
                    fields.add(Map.of("create", true, "edit", true, "field", Map.of("code", "ext_10003",
                            "name", warehouseRuleFields() ? "规则标记" : "客户标记", "kind", "TEXT",
                            "anchor", "record", "searchable", true, "active", true)));
                    // 独立规则不应出现不存在的 rows.lines 明细列。
                    if (!warehouseRuleFields()) fields.add(Map.of("create", true, "edit", true, "field", Map.of(
                            "code", "ext_10004", "name", "车间标记", "kind", "TEXT", "anchor", "rows.lines",
                            "searchable", true, "active", true)));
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
                if (kind != null && path.endsWith("/page")) data = Map.of("list",List.of(supplyRow()),"total",1);
                if (kind != null && path.endsWith("/{id}")) data = supplyRow();
                if (kind != null && kind.inspection() && (path.endsWith("/{id}") || path.endsWith("/page"))) {
                    // 分档检验使用 Map 按权限裁剪。仅当前响应展开可选业务键，派生字段不能进入输入模型。
                    var fields = new LinkedHashMap<String, Object>();
                    kind.inputs.forEach(key -> fields.put(key, Map.of("type", "string")));
                    // 来源标签、审计信息和计算结果均须视授权返回。
                    for (var key : List.of("id", "number", "status", "createTime", "updateTime", "sourceIdLabel", "inspectorIdLabel",
                            "purchaseId", "purchaseIdLabel", "unit", "spec", "color", "batch", "accepted", "result")) {
                        fields.put(key, Map.of("type", "string", "readOnly", true));
                    }
                    fields.put("version", Map.of("type", "integer"));
                    // 列表和详情保留一致的业务结构，分页另含总数。
                    var item = Map.of("type", "object", "properties", fields);
                    var responseFields = (ObjectNode) deref(type).path("properties");
                    responseFields.set("data", Json.mapper().valueToTree(path.endsWith("/{id}") ? item
                            : Map.of("type", "object", "properties", Map.of("total", Map.of("type", "integer"),
                                    "list", Map.of("type", "array", "items", item)))));
                }
                if (kind != null && path.endsWith("/inventory")) data = Map.of("list",List.of(),"total",0);
                Map<String,Object> response = new LinkedHashMap<>();
                response.put("code",0);
                response.put("ok",true);
                response.put("msg","操作成功");
                response.put("data",data);
                response.put("dataType",1);
                op.put("x-response-example",response);
                responses.put("200",Map.of("description",importing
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

        private Object supplyRow() {
            Map<String,Object> row = new LinkedHashMap<>();
            row.put("id","10001");
            row.put("version",1);
            row.put("status","DRAFT");
            for (String key : kind.required) row.put(key,text(key));
            // 与写入示例对应，全检十件均合格，合格数和结果只出现在响应。
            if (kind.inspection()) row.putAll(Map.of("accepted", "10", "result", "合格"));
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

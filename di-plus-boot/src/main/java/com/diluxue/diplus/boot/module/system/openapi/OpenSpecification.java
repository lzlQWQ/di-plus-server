package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationExcelVO;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.sample.service.SampleKind;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockExcelVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportKind;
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
            cooperation = path.startsWith("/openapi/cooperation/") ? CooperationKind.valueOf(path.split("/")[3]) : null;
            // 不根据路径后缀猜测权限类型，单据与报表均有 page 和 exports。
            String stockKey = path.startsWith("/openapi/stock/") ? path.split("/")[3] : "";
            stock = stockKey.isEmpty() ? null : Arrays.stream(StockKind.values()).filter(k -> k.name().equals(stockKey)).findFirst().orElse(null);
            report = stockKey.isEmpty() || stock != null ? null : StockReportKind.valueOf(stockKey);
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
            if (documentFields() && !verb.equals("GET")) {
                // 配置、预览与实际发送各自核权，不把动态列的允许操作理解为单据写权限。
                op.put("description", op.get("description") + (path.endsWith("/webhook-events")
                        ? "。只能发送已保存记录，按当前按钮绑定和映射字段逐项校验。"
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
            if (body != null && (sampleKind != null || cooperation != null || stock != null)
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

        /** 执行流程：识别外协和库存页面资源前缀 -> 复用同一组单头、明细示例键。 */
        private boolean documentFields() {
            return path.startsWith("/openapi/pageFields/cooperation") || path.startsWith("/openapi/pageFields/stock");
        }

        /** 同一订单 DTO 复用于采购、申购和生产，示例只填对应类型的业务字段。 */
        private Object inputExample(JsonNode type) {
            if (documentFields() && path.endsWith("/values")) {
                // 当前业务版本与页面发布版本独立校验，值以已发布并授权的字段键提交。
                return Map.of("id", "10001", "version", 1, "revision", 5, "values", Map.of("ext_10003", List.of("样例")));
            }
            if ((cooperation != null || stock != null) && path.contains("/transitions/")) {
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
            if (stock != null) {
                // Excel 纠错行与模板一样使用关联标签或唯一首段编码，不接收业务主键和盘点版本。
                var row = new LinkedHashMap<String,String>();
                row.put("groupKey", "A1");
                for (String key : stock.required) {
                    row.put(key, switch (key) {
                        case "warehouseId" -> "DEMO-WH-01";
                        case "targetWarehouseId" -> "DEMO-WH-02";
                        case "lotId" -> "示例批次标签";
                        case "customerId" -> "DEMO-CU-01";
                        default -> documentValue(key);
                    });
                }
                // 其他入库和安全库存按商品二选一，本例使用面料。
                if (!stock.lot()) row.put("materialId", "DEMO-ML-01");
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
                        : path.contains("/order/") || cooperation != null || stock != null ? "lines"
                        : path.contains("/product/item-route/") ? "routes"
                        : path.contains("/product/item/") ? "colors" : "specs";
            }
            if (pathValue && sampleKind!=null && name.equals("field")) {
                example=sampleKind.headers.stream().filter(f->f.endsWith("Id")).findFirst().orElse("employeeId");
            }
            if (stock != null || report != null) {
                // 批次与仓位只接受有权仓库。示例同时提供盘点选择所需的事件版本。
                if (pathValue && name.equals("field") && stock != null) {
                    // 限定到本单支持的上游选择器，仓库列表筛选与实际开单分别提供选项。
                    var selectors = new ArrayList<>(List.of("warehouseFilter"));
                    stock.headers.stream().filter(k -> k.endsWith("Id")).forEach(selectors::add);
                    stock.columns.stream().filter(k -> k.endsWith("Id") || Set.of("color", "size").contains(k)).forEach(selectors::add);
                    type = Json.mapper().valueToTree(Map.of("type", "string", "enum", selectors));
                    example = stock.lot() ? "lotId" : "warehouseId";
                }
                if (name.equals("warehouseId") && path.contains("/options/") && stock != null && stock.lot()) {
                    query.put(name, "10005");
                    example = "10005";
                }
                if (name.equals("parent") && stock != StockKind.otherin) return;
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
                // 仅库存批次、外协生产行选项有附加筛选参数。
                if (path.contains("/options/")) {
                    if (Set.of("warehouseId", "materialId").contains(name) && !cooperation.pick()) return;
                    if (name.equals("processId") && cooperation != CooperationKind.process) return;
                }
                // Query 使用带下限约束的原生 int，不传时会绑定为零。
                if (name.equals("pageNum") || name.equals("pageSize")) required = true;
            }
            if (pathValue && kind != null && name.equals("field")) {
                example = kind.inputs.stream().filter(f -> f.endsWith("Id") || f.equals("demand")).findFirst().orElse("name");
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
                for (String input : kind.inputs) props.put(input,Map.of("type","string"));
                fields.put("values",Map.of("type","object","properties",props,"required",kind.required));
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
            var headers = stock != null ? stock.headers : cooperation == null ? sampleKind.headers : cooperation.headers;
            // 子行列独立于单头，避免混入上游专属字段。
            var columns = stock != null ? stock.columns : cooperation == null ? sampleKind.columns : cooperation.columns;
            // 单据枚举登记的创建必填列，编辑仅强制 ID 与并发版本。
            var mandatory = stock != null ? stock.required : cooperation == null ? sampleKind.required : cooperation.required;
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
                // 返回时标签需要关联数据可见，不能将标签设为必填字段。
                headers.stream().filter(k -> k.endsWith("Id")).forEach(k -> props.put(k.substring(0, k.length()-2) + "Name", str));
                line.keySet().stream().filter(k -> k.endsWith("Id")).toList()
                        .forEach(k -> line.put(k.substring(0, k.length()-2) + "Name", str));
                // 计算和审计信息依查看权返回。
                List.of("number", "status", "totalQuantity", "createByName", "updateByName",
                        "createTime", "updateTime").forEach(k -> props.put(k, documentProperty(k)));
                if (stock == null || line.containsKey("amount")) {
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
                if (stock != null && !stock.lot()) {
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
                if (stock != null && !output) {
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
            String label = stock == null ? CooperationExcelVO.TITLES.getOrDefault(key, key) : StockExcelVO.title(stock, key);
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
                    case "post" -> cooperation == CooperationKind.settle ? "仅对已审单登记内部结算台账，不实际付款。" : "仅已审单可过账，复核仓库权限和可用数量。";
                    case "reverse" -> "仅已过账且无有效下游的单据可冲销，不得产生负库存。";
                    case "delete" -> "只可删除草稿或已作废单据。";
                    default -> "仅草稿或已审单可作废，不允许有有效下游。";
                };
            }
            if (path.contains("/options/")) {
                // 候选字段来自入口白名单，关联项还要检查可见范围。
                return "field 取本单可选关联字段。"
                        + (cooperation.posting ? "查询来源需转单权，sourceLineId 的 parent 为来源单 ID。" : "")
                        + (cooperation == CooperationKind.process ? "查询生产来源需转单权，productionLineId 的 parent 为生产单 ID，可用 processId 筛选工序。" : "")
                        + (cooperation.columns.contains("styleId") ? "color、size 的 parent 为款号 ID。" : "")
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
                    ? "来源为" + CooperationKind.valueOf(cooperation.source).title + "。传 sourceId 和每行 sourceLineId，草稿占用可转数量。"
                    : "开单日期与交期按 yyyy-MM-dd 传入。";
            if (cooperation.bom()) {
                notes += "至少一条 OUTPUT 成品行，可附 BOM 用料行。";
            }
            if (cooperation == CooperationKind.process) {
                notes += "成品行填 styleId，用料行填 materialId。引用生产单时另需 cooperation:process:transfer，成品行须带 productionLineId。";
            }
            if (cooperation.pick()) notes += "领料行还需提供对应仓库与物料的库存批次 stockId。";
            if (path.contains("/import")) return notes + "按模板填写可见的关联选项标签，同一 groupKey 重复填写一致的单头。";
            return notes + "主键、数量和金额用字符串。单头 extensions 与明细 rowExtensions 使用已授权字段键和字符串数组。";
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
                        + (stock.lot() ? "lotId 需同传 warehouseId，按仓库和来源权限筛选。" : "")
                        + (stock == StockKind.count ? "盘点新行或换批次时带回 eventMark，即该批次的非零流水条数字符串快照。" : "")
                        + (stock == StockKind.transfer ? "targetBinId 的 warehouseId 取目标仓库。" : "")
                        + (stock == StockKind.otherin ? "binId 需同传 warehouseId，color、size 的 parent 为款号主键。" : "");
            }
            if (path.contains("/import")) return "同一 groupKey 的单头须一致，关联列传可见的完整标签或唯一首段编码。"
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
                case otherout -> "按批次出库，草稿预占可用量。";
                case sale -> "选择客户和成品批次，草稿预占库存，不产生收款。";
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
                case "reason" -> "盘后复核调整";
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
         * @return 对应外协或库存入口的单头与行示例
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
                head.put("totalQuantity", documentValue("quantity"));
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
            for (String key : stock == null ? cooperation.required : stock.required) {
                ((stock == null ? cooperation.headers : stock.headers).contains(key) ? head : line).put(key, documentValue(key));
            }
            if (cooperation == CooperationKind.process) line.put("styleId", documentValue("styleId"));
            if (stock != null && !stock.lot()) line.put("materialId", documentValue("materialId"));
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
                if (cooperation != null || stock != null) {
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
                    } else if (path.contains("/options/")) {
                        if (stock != null && stock.lot()) {
                            // 候选项的技术条件与盘点创建示例一致。
                            var option = new LinkedHashMap<String,Object>();
                            option.put("value", "10007");
                            option.put("label", "示例批次标签");
                            option.put("balance", "12");
                            option.put("available", "10");
                            if (stock == StockKind.count) option.put("eventMark", "3");
                            data = List.of(option);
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
                if(sampleKind!=null) {
                    if(path.endsWith("/page"))data=Map.of("list",List.of(sampleDocument(true)),"total",1);
                    else if(path.endsWith("/{id}"))data=sampleDocument(true);
                    else if(path.contains("/options/"))data=List.of(Map.of("id","10003","label","示例档案"));
                    else data="10001";
                }
                if(path.endsWith("/webhook-events"))data="ff3ab671-41af-4833-81c0-5a801c9c3332";
                if (path.endsWith("/row-fields/import")) {
                    data = Map.of("10002", Map.of(cooperation == null && stock == null ? "ext_10003" : "ext_10004", List.of("A01")));
                }
                if (documentFields() && path.endsWith("/extensions")) {
                    // 避免通用递归示例在深度限制下丢失 field，导致调用方无法区分单头和明细键。
                    data = Map.of("revision", 5, "buttons", List.of("列表·独立发送"), "fields", List.of(
                            Map.of("create", true, "edit", true, "field", Map.of("code", "ext_10003", "name", "客户标记",
                                    "kind", "TEXT", "anchor", "record", "searchable", true, "active", true)),
                            Map.of("create", true, "edit", true, "field", Map.of("code", "ext_10004", "name", "车间标记",
                                    "kind", "TEXT", "anchor", "rows.lines", "searchable", true, "active", true))));
                }
                if (documentFields() && path.endsWith("/page")) {
                    // 预览界面的版本可以直接作为后续修改示例的并发控制值。
                    data = Map.of("total", 1, "rows", List.of(Map.of("id", "10001", "version", 1, "editable", true,
                            "code", "DEMO-001", "extensions", Map.of("ext_10003", List.of("样例")))));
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

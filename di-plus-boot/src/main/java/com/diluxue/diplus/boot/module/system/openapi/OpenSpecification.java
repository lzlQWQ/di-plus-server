package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.boot.module.business.sample.service.SampleKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.fasterxml.jackson.databind.JsonNode;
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
            if (sampleKind!=null && body!=null && !path.contains("/transitions/")) {
                payload("application/json",sampleContract(),sampleDocument(false),true);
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

        /** 同一订单 DTO 复用于采购、申购和生产，示例只填对应类型的业务字段。 */
        private Object inputExample(JsonNode type) {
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
                        : path.contains("/order/") ? "lines"
                        : path.contains("/product/item-route/") ? "routes"
                        : path.contains("/product/item/") ? "colors" : "specs";
            }
            if (pathValue && sampleKind!=null && name.equals("field")) {
                example=sampleKind.headers.stream().filter(f->f.endsWith("Id")).findFirst().orElse("employeeId");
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

        /** 样衣写入按入口白名单展开，只有新增必须提供整套必填项。 */
        private Object sampleContract() {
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
            sampleKind.headers.forEach(k->props.put(k,str));
            sampleKind.columns.forEach(k->line.put(k,str));
            line.put("rowExtensions",extra);
            props.put("extensions",extra);
            var required=new ArrayList<String>();
            if(add) {
                sampleKind.headers.stream().filter(sampleKind.required::contains).forEach(required::add);
                required.add("lines");
            } else required.addAll(List.of("id","version"));
            Map<String,Object> item=new LinkedHashMap<>(Map.of("type","object","properties",line));
            if(add)item.put("required",sampleKind.columns.stream().filter(sampleKind.required::contains).toList());
            props.put("lines",Map.of("type","array","items",item,"description","编辑时省略保留，提交时须带齐保留行的 id，新增行省略 id。"));
            return Map.of("type","object","properties",props,"required",required);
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
                if(sampleKind!=null) {
                    if(path.endsWith("/page"))data=Map.of("list",List.of(sampleDocument(true)),"total",1);
                    else if(path.endsWith("/{id}"))data=sampleDocument(true);
                    else if(path.contains("/options/"))data=List.of(Map.of("id","10003","label","示例档案"));
                    else data="10001";
                }
                if(path.endsWith("/webhook-events"))data="ff3ab671-41af-4833-81c0-5a801c9c3332";
                if (path.endsWith("/row-fields/import")) {
                    data = Map.of("10002", Map.of("ext_10003", List.of("A01")));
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

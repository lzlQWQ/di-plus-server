package com.diluxue.diplus.boot.module.system.openapi;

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

    public Map<String,Object> document(String key) {
        return new Operation(routes.binding(key)).build();
    }

    /** 各接口独立解析引用，防止不同业务中同名 DTO 相互覆盖。 */
    private static final class Operation {
        private final OpenRoutes.Binding binding;
        private final String path;
        private final String verb;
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
            return sample(type,"body",0,false);
        }

        private String alias(String name,String value,String fallback) {
            return !name.isEmpty() ? name : value.isEmpty() ? fallback : value;
        }

        private void parameter(String name,JsonNode type,boolean pathValue,boolean required) {
            Object example = sample(type,name,0,false);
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
                responses.put("200",Map.of("description","业务成功需同时满足 ok=true、code=0。字段按实际权限返回。",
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
                    if ("pageSize".equals(name)) yield 10;
                    if ("rowNumber".equals(name)) yield 2;
                    if (name.equals("id") || name.endsWith("Id")) yield "10001";
                    yield Math.max(1,node.path("minimum").asInt(1));
                }
                case "boolean" -> !name.equals("emptyFlag") && !name.equals("autoCode");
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
                case "batch" -> "LOT-01";
                case "demand" -> "<需求选项值>";
                default -> "示例";
            };
        }
    }
}

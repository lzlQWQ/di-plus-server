package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.permission.*;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import com.diluxue.diplus.boot.module.business.material.item.domain.vo.MaterialItemVO;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.lang.reflect.*;
import java.util.*;
import static com.diluxue.diplus.boot.module.system.design.PageDesignService.check;
import static com.diluxue.diplus.boot.module.system.design.PageDesignService.require;

/** 仅在业务请求内解析已裁剪的详情。只读已登记的属性，不支持脚本、SQL 或反射表达式。 */
@Component
@RequiredArgsConstructor
public class WebhookPayload {
    private final ObjectMapper json;
    private final FieldAccess access;
    private final FileService files;
    private final WebhookDao dao;

    public record Source(String path,String label,String type) {}
    public record Node(String key,String kind,String path,String value,List<Node> children) {}
    public record Selection(String section,List<String> ids) {}
    private static final Set<String> PRIVATE=Set.of("submitted","fileKey","creatorUserType","createBy","updateBy","ownerSetId","departmentId","version","deleted");
    private static final Set<String> MODES=Set.of("RAW","DISPLAY","URL","BASE64","CONST","OBJECT","ARRAY","REQUEST_ID","ACTION","TIME");
    private static final Map<String,String> LABELS=Map.ofEntries(Map.entry("id","主键"),Map.entry("code","编码"),Map.entry("name","名称"),
            Map.entry("sizeId","尺码 ID"),Map.entry("imageType","图片类型"),Map.entry("sortOrder","排序"),Map.entry("file","图片"),
            Map.entry("fileName","文件名"),Map.entry("fileUrl","文件地址"),Map.entry("imageFiles","物料图片"),
            Map.entry("imageFile","色图"),Map.entry("garmentFile","成衣图"),Map.entry("specs","规格明细"));

    /** 读取主档公开模型 -> 排除未授权字段 -> 拼入已发布动态字段。 */
    Map<String,Source> catalog(String resource,PageDesignService.Schema schema) {
        var result=new LinkedHashMap<String,Source>();
        result.put("records",new Source("records","所选主记录","ARRAY"));
        describe(resource,resource.equals("productItem")?ProductItemVO.class:MaterialItemVO.class,"","",result,0);
        for(var visible:schema.fields()){
            var f=visible.field();
            if(f.detail() && !result.containsKey(f.section())) continue;
            String path=(f.detail()?f.section()+".rowExtensions.":"extensions.")+f.code();
            result.put(path,new Source(path,f.name()+" · 动态",f.kind().name()));
        }
        return result;
    }

    /** 只遍历 DTO 声明的输出字段 -> 逐层核对权限 -> 建立明细路径。 */
    private void describe(String resource,Class<?> type,String prefix,String title,Map<String,Source> result,int depth) {
        if(depth>4)return;
        var annotation=type.getAnnotation(FieldResource.class);
        var declared=new ArrayList<java.lang.reflect.Field>();
        for(Class<?> part=type;part!=null && part!=Object.class;part=part.getSuperclass()) Collections.addAll(declared,part.getDeclaredFields());
        for(var field:declared){
            String key=field.getName();
            if(Modifier.isStatic(field.getModifiers()) || field.isSynthetic() || PRIVATE.contains(key)
                    || field.isAnnotationPresent(com.fasterxml.jackson.annotation.JsonIgnore.class)
                    || Map.class.isAssignableFrom(field.getType()))continue;
            var prop=field.getAnnotation(FieldProperty.class);
            if(annotation!=null && prop==null && !Arrays.asList(annotation.plain()).contains(key))continue;
            String label=LABELS.getOrDefault(key,key);
            if(prop!=null && prop.kind()!=FieldProperty.Kind.PLAIN){
                String scope=!prop.resource().isEmpty()?prop.resource():depth==0?resource:annotation==null?resource:annotation.value();
                String code=prop.value().isEmpty()?key:prop.value();
                if(resource.equals("materialAccessory") && scope.equals("materialItem"))scope=resource;
                if(!access.canView(scope,code))continue;
                var def=access.definition(scope,code);
                if(def!=null)label=def.fieldName();
            }
            String path=prefix+key;
            Class<?> child=field.getType();
            boolean array=Collection.class.isAssignableFrom(child);
            if(array){
                if(!(field.getGenericType() instanceof ParameterizedType params && params.getActualTypeArguments()[0] instanceof Class<?> element))continue;
                child=element;
            }
            boolean detail=child.getName().startsWith("com.diluxue.") && !child.isEnum();
            boolean image=FileVO.class.equals(child) && !path.toLowerCase(Locale.ROOT).contains("attachment");
            if(FileVO.class.equals(child)&&!image)continue;
            if(!detail || array || image)result.put(path,new Source(path,title+label,image?(array?"IMAGES":"IMAGE"):detail?"ARRAY":array?"VALUES":child.getSimpleName()));
            if(detail && !FileVO.class.equals(child))describe(resource,child,path+".",title+label+" / ",result,depth+1);
        }
    }

    /** 校验层级、键、数组归属及模式 -> 所有映射先整体通过，再读取业务数据。 */
    void validate(List<Node> nodes,Map<String,Source> sources,String prefix,int depth,int[] count){
        check(nodes!=null && !nodes.isEmpty() && depth<=6 && nodes.size()<=100,"每层需配置 1 至 100 个字段，最多嵌套 6 层");
        Set<String> keys=new HashSet<>();
        for(var node:nodes){
            check(node!=null && node.key()!=null && node.key().matches("[\\p{L}_$][\\p{L}\\p{N}_.$-]{0,63}")
                    && !Set.of("__proto__","prototype","constructor").contains(node.key()) && keys.add(node.key())
                    && node.kind()!=null && MODES.contains(node.kind()) && ++count[0]<=200,"请检查 JSON 键名、重复项或字段数量");
            String mode=node.kind();
            if("BASE64".equals(mode))require(grantedFile());
            if("OBJECT".equals(mode)){validate(node.children(),sources,prefix,depth+1,count);continue;}
            if("CONST".equals(mode)){
                check(node.value()!=null && node.value().length()<=2048,"请填写固定值，最长 2048 字符");
                continue;
            }
            if(Set.of("REQUEST_ID","TIME","ACTION").contains(mode))continue;
            check(node.path()!=null,"请选择来源字段");
            var src=sources.get(node.path());
            require(src!=null);
            String key=src.path();
            var parent=sources.values().stream().filter(s->s.type().equals("ARRAY") && key.startsWith(s.path()+"."))
                    .max(Comparator.comparingInt(s->s.path().length())).map(s->s.path()+".").orElse("");
            check(parent.equals(prefix) && (!"records".equals(key)||depth==0),"明细字段必须放入对应的数组");
            if("ARRAY".equals(mode)){
                check("ARRAY".equals(src.type()),"请指定明细数组");
                validate(node.children(),sources,key.equals("records")?"":key+".",depth+1,count);
            } else {
                boolean image=src.type().startsWith("IMAGE");
                check(!"ARRAY".equals(src.type()) && image==Set.of("URL","BASE64").contains(mode),"请为图片选择 URL 或 Base64，明细请选择数组");
            }
        }
    }

    // 款号用料可能混合面料和辅料。来源服务会将不可见的字段置空，不能把裁剪当成正常空值。
    private void collectMaterialFields(List<Node> nodes,Set<String> paths){
        for(Node n:nodes){
            if(n.path()!=null && n.path().startsWith("materials."))paths.add(n.path().substring(10));
            if(Set.of("OBJECT","ARRAY").contains(n.kind()))collectMaterialFields(n.children(),paths);
        }
    }
    private void verifyMaterial(JsonNode row,Set<String> paths){
        String resource=row.path("snapshot").path("accessory").asBoolean()?"materialAccessory":"materialItem";
        for(var path:paths){
            if(path.equals("styleColor"))require(access.canView("productItem","colors"));
            if(path.equals("styleSize"))require(access.canView("productItem","sizes"));
            if(!path.startsWith("snapshot.")&&!Set.of("specName","colorNumber").contains(path))continue;
            require(PageDesignService.allowed(resource,"query"));
            String key=path.substring(path.lastIndexOf('.')+1);
            if(path.startsWith("snapshot.specs.") && Set.of("id","name","code","remark").contains(key))key="specs";
            String code=switch(key){
                case "accessory" -> null;
                case "specs","specName" -> "specifications";
                case "colorNumber" -> "colors";
                case "purchaseUnit","processUnit" -> key+"Id";
                default -> key;
            };
            if(code!=null)require(access.canView(resource,code));
            if(key.equals("units"))require(access.canView(resource,"purchaseUnitId"));
        }
    }

    /** 全批次先通过权限 -> 仅从业务详情序列化结果取值 -> 按模板生成单个请求体。 */
    byte[] render(List<Node> nodes,List<Object> records,PageDesignService.Schema schema,Selection selected,String requestId,String action) throws Exception {
        var batch=new ArrayList<JsonNode>();
        Set<String> materialFields=new HashSet<>();
        collectMaterialFields(nodes,materialFields);
        for(Object record:records) {
            JsonNode row=json.valueToTree(record);
            if(!materialFields.isEmpty())for(var material:row.path("materials")) verifyMaterial(material,materialFields);
            batch.add(row);
        }
        if(selected!=null){
            check(batch.size()==1 && selected.ids()!=null && !selected.ids().isEmpty() && selected.ids().size()<=200
                    && selected.section()!=null && !selected.section().isBlank(),"请选择同一档案内的明细");
            var root=(ObjectNode)batch.get(0);
            check(root.path(selected.section()).isArray(),"明细不可访问");
            var ids=new HashSet<>(selected.ids());
            var rows=json.createArrayNode();
            for(var row:root.path(selected.section())) if(row.hasNonNull("id") && ids.remove(row.get("id").asText()))rows.add(row);
            check(ids.isEmpty() && rows.size()==selected.ids().size(),"所选明细已变更，请刷新后重试");
            root.set(selected.section(),rows);
        }
        boolean many=nodes.stream().anyMatch(n->"ARRAY".equals(n.kind()) && "records".equals(n.path()));
        var context=new Context(requestId,action,batch,schema,System.currentTimeMillis(),new int[2],new HashMap<>());
        JsonNode result;
        if(batch.size()==1 || many) {
            check(batch.size()==1 || nodes.stream().noneMatch(n->Set.of("RAW","DISPLAY","URL","BASE64","OBJECT").contains(n.kind()) ||
                    "ARRAY".equals(n.kind()) && !"records".equals(n.path())),"多条记录的字段请放在所选主记录数组内");
            result=build(nodes,batch.get(0),"",context);
        } else {
            var array=json.createArrayNode();
            for(var row:batch)array.add(build(nodes,row,"",context));
            result=array;
        }
        byte[] body=json.writeValueAsBytes(result);
        check(body.length<=5*1024*1024,"请求体超过 5 MB，请减少记录或改用图片 URL");
        return body;
    }

    private record Context(String requestId,String action,List<JsonNode> batch,PageDesignService.Schema schema,long time,int[] budget,Map<String,String> labels){}
    /** 按用户声明的对象与数组嵌套 -> 提取实际值、显示值或图片 -> 保留数字精度。 */
    private ObjectNode build(List<Node> nodes,JsonNode row,String prefix,Context ctx){
        ObjectNode out=json.createObjectNode();
        for(var node:nodes){
            check(++ctx.budget()[0]<=30000,"一次请求最多映射 30000 个值");
            String key=node.key();
            switch(node.kind()){
                case "OBJECT" -> out.set(key,build(node.children(),row,prefix,ctx));
                case "REQUEST_ID" -> out.put(key,ctx.requestId());
                case "TIME" -> out.put(key,ctx.time());
                case "ACTION" -> out.put(key,ctx.action());
                case "CONST" -> out.put(key,node.value());
                default -> {
                    boolean all=node.path().equals("records");
                    var value=row;
                    if(!all)for(String part:node.path().substring(prefix.length()).split("\\."))value=value.path(part);
                    if("ARRAY".equals(node.kind())){
                        if(Set.of("customers","factories").contains(node.path()))require(value.isArray());
                        var array=out.putArray(key);
                        Iterable<JsonNode> children=all?ctx.batch():value;
                        for(var child:children)array.add(build(node.children(),child,all?"":node.path()+".",ctx));
                    } else if(value.isMissingNode() || value.isNull())out.putNull(key);
                    else if(Set.of("BASE64","URL").contains(node.kind())){
                        if(value.isArray()){
                            var array=out.putArray(key);
                            for(var file:value)array.add(image(file,node.kind(),ctx));
                        }else out.put(key,image(value,node.kind(),ctx));
                    } else if("DISPLAY".equals(node.kind()))out.put(key,display(value,node.path(),row,ctx));
                    else {
                        check(value.isValueNode() || value.isArray() && java.util.stream.StreamSupport.stream(value.spliterator(),false).allMatch(JsonNode::isValueNode),"不支持整对象直传");
                        String code=node.path().substring(node.path().lastIndexOf('.')+1);
                        var field=ctx.schema().fields().stream().map(PageDesignService.Visible::field).filter(f->code.equals(f.code())).findFirst().orElse(null);
                        if(field!=null && field.kind()!=PageDesignService.Kind.MULTI)out.set(key,value.path(0).isMissingNode()?NullNode.instance:value.path(0));
                        else out.set(key,value);
                    }
                }
            }
        }
        return out;
    }

    /** 字典走已授权选项；关联显示名只使用详情已返回的名称。 */
    private String display(JsonNode value,String path,JsonNode row,Context ctx){
        String key=path.substring(path.lastIndexOf('.')+1);
        if(value.isArray()){
            var labels=new ArrayList<String>();
            for(var item:value)labels.add(display(item,path,row,ctx));
            return String.join("、",labels);
        }
        if(value.isBoolean())return key.equals("disabledFlag")?(value.asBoolean()?"停用":"启用"):(value.asBoolean()?"是":"否");
        for(var f:ctx.schema().fields())if(key.equals(f.field().code()) && f.field().choice())
            return f.options().stream().filter(o->o.id().equals(value.asText())).map(PageDesignDao.Choice::label).findFirst().orElse("已失效");
        if(key.endsWith("Id") && row.hasNonNull(key.substring(0,key.length()-2)+"Name")){
            if(path.equals("customers.customerId"))require(access.canView("customer","name"));
            return row.get(key.substring(0,key.length()-2)+"Name").asText();
        }
        String dict=switch(key){
            case "purchaseUnitId","processUnitId" -> "product_unit";
            case "yearId" -> "material_year";
            default -> com.diluxue.diplus.boot.module.business.product.item.constant.ProductItemDictionaries.DICTIONARIES.get(key);
        };
        if(dict!=null && !key.equals("theme") && value.asText().matches("[0-9]{1,19}")){
            String id=value.asText();
            return ctx.labels().computeIfAbsent(dict+":"+id,k->Optional.ofNullable(dao.dictionaryLabel(Long.valueOf(id),dict)).orElse("已失效"));
        }
        return value.asText();
    }

    /** 只取详情内已关联的图片 -> 限制累计体积与格式 -> 禁止通过任意网址下载。 */
    private String image(JsonNode file,String mode,Context ctx){
        String name=file.path("fileName").asText("");
        check(name.matches("(?i).+\\.(png|jpe?g|webp|gif|bmp)$"),"仅支持常用图片格式");
        if("URL".equals(mode)){
            String url=file.path("fileUrl").asText("");
            check(!url.isBlank(),"图片没有可用地址");
            return url;
        }
        require(grantedFile() && file.hasNonNull("fileKey"));
        int remaining=3*1024*1024-ctx.budget()[1];
        check(file.path("fileSize").asLong(Long.MAX_VALUE)<=remaining,"图片累计超过 3 MB");
        var result=files.download(file.get("fileKey").asText(),"DiPlus");
        check(Boolean.TRUE.equals(result.getOk()) && result.getData()!=null,"无法读取图片");
        byte[] bytes=result.getData().getData();
        check(bytes!=null && bytes.length<=remaining,"图片累计超过 3 MB");
        ctx.budget()[1]+=bytes.length;
        return Base64.getEncoder().encodeToString(bytes);
    }

    /** 复用附件查询权。 */
    private boolean grantedFile(){return PageDesignService.granted("support:file:query");}
}

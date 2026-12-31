package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.permission.*;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.SupplyFields;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionSource;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionType;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemTechFields;
import static com.diluxue.diplus.boot.module.system.design.PageDesignService.allowed;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceService;
import com.diluxue.diplus.boot.module.business.finished.service.FinishedInspectionService;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeKind;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeService;
import com.diluxue.diplus.boot.module.business.sales.service.SalesService;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.sample.service.SampleKind;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService;
import org.springframework.beans.factory.ObjectProvider;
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
    private final ObjectProvider<SampleService> samples;
    private final ObjectProvider<CooperationService> cooperation;
    private final ObjectProvider<StockService> stock;
    private final ObjectProvider<FinanceService> finance;
    private final ObjectProvider<SalesService> sales;
    private final ObjectProvider<MpsService> mps;
    private final ObjectProvider<NoticeService> notices;
    private final ObjectProvider<FinishedInspectionService> inspections;

    public record Source(String path,String label,String type) {}
    public record Node(String key,String kind,String path,String value,List<Node> children) {}
    public record Selection(String section,List<String> ids) {}
    private static final Set<String> MODULES=Arrays.stream(PageModule.values()).map(PageModule::name)
            .collect(java.util.stream.Collectors.toUnmodifiableSet());
    private static final Set<String> PRIVATE=Set.of("submitted","submittedFields","fileKey","creatorUserType","createBy","updateBy",
            "ownerSetId","departmentId","version","extensionVersion","deleted","checkBy","approvedBy","financeBy","uploadBy",
            "children","subItemOptions","colorOptions","materialReadonly","warningLinked","autoCode");
    private static final Set<String> MODES=Set.of("RAW","DISPLAY","URL","BASE64","CONST","OBJECT","ARRAY","REQUEST_ID","ACTION","TIME");
    private static final Map<String,String> LABELS=Map.ofEntries(Map.entry("id","主键"),Map.entry("code","编码"),Map.entry("name","名称"),
            Map.entry("sizeId","尺码 ID"),Map.entry("imageType","图片类型"),Map.entry("sortOrder","排序"),Map.entry("file","图片"),
            Map.entry("fileName","文件名"),Map.entry("fileUrl","文件地址"),Map.entry("imageFiles","物料图片"),
            Map.entry("imageFile","色图"),Map.entry("garmentFile","成衣图"),Map.entry("specs","规格明细"));

    /** 读取主档公开模型 -> 排除未授权字段 -> 拼入已发布动态字段。 */
    Map<String,Source> catalog(String resource,PageDesignService.Schema schema) {
        // 禁止独立保存扩展值的业务借用通用外发载荷。
        if (PageModule.valueOf(resource).extensionOnly()) return Map.of();
        return describeCatalog(resource,schema);
    }

    /** 仅检验项目按实际详情模型参与本地打印，不开放通知映射。 */
    Map<String,Source> printCatalog(PageModule module,PageDesignService.Schema schema) {
        if (module!=PageModule.qualityCriterion) return catalog(module.name(),schema);
        // 检验参数列表将停用标记显示为“启用 / 停用”，预览沿用列表的“状态”列名。
        var fields=describeCatalog(module.name(),schema);
        fields.computeIfPresent("disabledFlag",(key,field)->new Source(key,"状态",field.type()));
        return fields;
    }

    /** 在入口已核准的资源中，按字段查看权生成可用目录。 */
    private Map<String,Source> describeCatalog(String resource,PageDesignService.Schema schema) {
        var result=new LinkedHashMap<String,Source>();
        result.put("records",new Source("records","所选主记录","ARRAY"));
        // DTO、供应链投影和独立授权的子表共用相同的来源目录。
        PageModule module = PageModule.valueOf(resource);
        result.put("id",new Source("id","主键","Long"));
        if (module==PageModule.mpsOrder || module.notice()!=null) productionCatalog(module,result);
        else if (module.stock()!=null || module.cooperation()!=null || module.finance()!=null
                || module==PageModule.salesOrder || module==PageModule.finishedInspection || "sample_document".equals(module.table)) documentCatalog(module,result);
        else describe(resource,WebhookSources.model(module),"","",result,0);
        if (module == PageModule.supplyBom && result.containsKey("revision") && allowed("productItem","query")
                && access.canView("productItem","materials")) {
            result.put("revision",new Source("revision","版本用料","ARRAY"));
            describe(resource,SupplyFields.BomLine.class,"revision.","版本用料 / ",result,1);
        } else if (module == PageModule.supplyBom) result.remove("revision");
        WebhookSources.additional(module,access).forEach((section,type) -> {
            String label = type.getAnnotation(FieldResource.class).name();
            result.put(section,new Source(section,label,"ARRAY"));
            if (type.getEnclosingClass()==ProductItemTechFields.class)
                result.put(section+".id",new Source(section+".id",label+" / 主键","Long"));
            describe(resource,type,section+".",label+" / ",result,1);
        });
        for(var visible:schema.fields()){
            var f=visible.field();
            // PO 配码值随分码行保存，两个层级使用不同的动态字段代码。
            String group = f.detail() ? DetailColumn.group(f.section()) : "";
            if(f.detail() && !result.containsKey(group)) continue;
            String path=(f.detail()?group+".rowExtensions.":"extensions.")+f.code();
            result.put(path,new Source(path,f.name()+" · 动态",f.kind().name()));
        }
        return result;
    }

    /**
     * 按单据字段目录取名 -> 按实际详情分组 -> 复核来源、整组及逐列查看权 -> 仅对有稳定主键的行开放多选。
     * @param module 已登记的制单或领料通知资源
     * @param result 当前身份可映射的字段，排除来源余额及内部版本
     */
    private void productionCatalog(PageModule module,Map<String,Source> result) {
        // 每个字段取原权限目录的中文名，避免在设计页重复维护业务文案。
        var titles=new HashMap<String,String>();
        // 类别字段可能声明在共用父类，必须覆盖所有层。
        for (Class<?> part=WebhookSources.model(module);part!=null && part!=Object.class;part=part.getSuperclass()) {
            for (var field:part.getDeclaredFields()) {
                // 没有注册为授权字段的内部键不参与映射。
                var property=field.getAnnotation(FieldProperty.class);
                if (property!=null) titles.put(field.getName(),property.name());
            }
        }
        // 路径以服务端详情为准。相同字段可在多个分组中出现，仍需逐组校验。
        var sections=new LinkedHashMap<String,List<String>>();
        // 名称来自原详情中与关联 ID 同权的显示值。
        Map<String,String> labels;
        // 当前页面对业务字段和关联来源的组合权限。
        java.util.function.Predicate<String> authorized;
        if (module==PageModule.mpsOrder) {
            // 制单按已保存的工艺和生产资料快照映射，实时可用数不对外发送。
            authorized=mps.getObject()::authorized;
            labels=Map.of("productionId","productionNo","operationId","operationName");
            sections.put("",List.of("number","status","cutAllowedFlag","productionId","date","dueDate","totalQuantity","remark",
                    "productionRemark","packingRemark","createTime","updateTime"));
            sections.put("lines",List.of("productionLineId","itemId","itemCode","itemName","po","color","sizeName","quantity","lineRemark"));
            sections.put("steps",List.of("operationId","operationCode","workHours","price","stepRemark"));
            sections.put("materials",List.of("materialCode","materialName","specName","unitName","usageName","colorNumber",
                    "styleColor","styleSize","po","singleQty","lossRate","requiredQty"));
            sections.put("measurements",List.of("position","method","sizeCode","value","tolerance"));
            sections.put("crafts",List.of("position","instruction"));
            sections.put("routes",List.of("patternCode","patternName","craftRemark","routePrice"));
            sections.put("packs",List.of("packName","pieces","boxLength","boxWidth","boxHeight","boxWeight"));
        } else {
            // 两类通知独立鉴权。批次和转出明细不混入通知行。
            var service=notices.getObject();
            authorized=key -> service.authorized(module.notice(),key);
            labels=Map.of("sourceId","sourceIdLabel","mpsId","mpsIdLabel","warehouseId","warehouseIdLabel",
                    "materialId","materialIdLabel","demand","demandLabel","lotId","lotIdLabel","targetId","targetIdLabel");
            sections.put("",List.of("number","status","date","sourceType","sourceId","mpsId","warehouseId","dueDate",
                    "totalQuantity","remark","createByName","createTime","updateByName","updateTime"));
            sections.put("lines",List.of("demand","materialId","spec","color","unit","quantity","lineRemark"));
            sections.put("allocations",List.of("lotId","allocatedQuantity","targetId"));
        }
        for (var section:sections.entrySet()) {
            // 单头无数组前缀，其余只有具备整组权限时才注册数组。
            String group=section.getKey();
            if (!group.isEmpty() && (!titles.containsKey(group) || !authorized.test(group))) continue;
            // 配库以通知行为父级，无权查看通知明细时不能经批次反推明细。
            if (group.equals("allocations") && !authorized.test("lines")) continue;
            // 业务详情的顶层键或数组子路径。
            String prefix=group.isEmpty() ? "" : group+".";
            // 以业务分组消除制单多个同名字段的歧义。
            String title=group.isEmpty() ? "" : titles.get(group)+" / ";
            if (!group.isEmpty()) {
                result.put(group,new Source(group,titles.get(group),"ARRAY"));
                // 快照无持久行主键时只传授权数组，不得用行号伪造明细多选。
                if (group.equals("lines") || group.equals("steps"))
                    result.put(prefix+"id",new Source(prefix+"id",title+"主键","Long"));
            }
            for (String key:section.getValue()) {
                // 即使整组可见，未授权的单价和用量等仍不得进入映射。
                if (!titles.containsKey(key) || !authorized.test(key)) continue;
                // 两个位置字段、两个 PO 列分属不同来源，各自复核实际投影的附加权限。
                if (group.equals("measurements") && key.equals("position") && !access.canView("productionOrderMeasurement","position")
                        || group.equals("materials") && key.equals("po") && !access.canView("productionOrderBom","po")) continue;
                // 关联名称仅复用与该 ID 同权的受控显示字段。
                String label=title+titles.get(key);
                result.put(prefix+key,new Source(prefix+key,label,"String"));
                if (labels.containsKey(key)) {
                    // 只有相应实际值获授权才注册同权名称。
                    String path=prefix+labels.get(key);
                    result.put(path,new Source(path,label+"显示值","String"));
                }
            }
        }
    }

    /** 选择原单的授权目录 -> 核对明细整组权限 -> 按单头及明细分配字段路径，未授权的列和临时余额不参与投递。 */
    private void documentCatalog(PageModule module,Map<String,Source> result) {
        java.util.function.Predicate<String> authorized;
        java.util.function.Predicate<String> lineColumn;
        Map<String,List<String>> extraRows=Map.of();
        if (module==PageModule.finishedInspection) {
            // 缺陷图仅在原检验单呈现，内部文件主键不作为可映射文本。
            var service=inspections.getObject();
            authorized=key -> !Set.of("defectImages","prenatalImages","craftImages","resultImages",
                    "criterionId","criterionVersion","availableQty").contains(key) && service.authorized(key);
            lineColumn=Set.of("kind","label","standard","tolerance","actual","washStandard","washActual",
                    "negativeTolerance","minorDefects","majorDefects","craftPosition","bomInspected","priorBomInspected",
                    "resultStatus","qualified","note")::contains;
        } else if (module==PageModule.salesOrder) {
            // 销售价格、金额和使用额度必须同时具备明细组和各自字段权。
            authorized=sales.getObject()::authorized;
            extraRows=Map.of("costs",List.of("costMaterialId","costItem","costQuantity","costPrice","costAmount","costRemark"));
            lineColumn=Set.of("skuId","po","quantity","price","amount","used","available","lineRemark",
                    "styleApproved","styleFinanceApproved","lineClosed")::contains;
        } else if (module.finance()!=null) {
            // 每类往来单据的操作身份、头和行字段由同一目录给出。
            var kind=module.finance();
            // 延迟读取原单服务，避免与页面设计形成循环依赖。
            var service=finance.getObject();
            // 余额是实时计算值。异常费凭据仅供受权人员在原单内查看，文件主键、名称和内容均不向 Webhook 开放。
            authorized=key -> !Set.of("balance","sourceVersion").contains(key) && !key.startsWith("imageFile") && service.authorized(kind,key);
            // 科目、金额和原因均须通过明细整组权限。
            lineColumn=key -> kind.columns.contains(key) || Set.of("sourceAmount","sourceRemaining").contains(key);
        } else if (module.stock()!=null) {
            var kind=module.stock();
            var service=stock.getObject();
            // 现存和可用是选批时的实时提示，流水标记只用于盘点并发校验，均不能作为历史快照发送。
            authorized=key -> !Set.of("available","balance","eventMark").contains(key) && service.authorized(kind,key);
            lineColumn=key -> kind.columns.contains(key) || kind.derived.contains(key);
        } else if (module.cooperation()!=null) {
            var kind=module.cooperation();
            var service=cooperation.getObject();
            // 调整申请和合同在专属操作内授权，不能经外协原单的普通详情映射。
            authorized=key -> !Set.of("available","adjustmentReason","adjustmentStatus","adjustmentTime","contractText",
                    "craftName","craftPrice","installmentDate","installmentAmount","installmentNote",
                    "contractFiles","feeName","feeAmount","feeNote","installmentCurrencyId","installmentRate","installmentForeignAmount").contains(key)
                    && service.authorized(kind,key);
            // 调整只开放已批准的行键及后续授权动态值，保留以上业务原文字段的禁止映射约束。
            if (kind.bom() && service.authorized(kind,"quantity") && service.authorized(kind,"lines")
                    && service.authorized(kind,"status") && service.authorized(kind,"adjustmentStatus")) {
                for (var group : DetailColumn.sections(kind.resource).keySet()) {
                    if (!DetailColumn.adjustment(group)) continue;
                    if (!service.authorized(kind,DetailColumn.permission(group))) continue;
                    var label = DetailColumn.sections(kind.resource).get(group);
                    result.put(group,new Source(group,label,"ARRAY"));
                    result.put(group+".id",new Source(group+".id",label+" / 主键","Long"));
                }
            }
            // 退料和核销的原批次继承自领料行，仅能在明细组内映射。
            lineColumn=key -> kind.columns.contains(key) || key.equals(kind.outside() ? "stockId" : "amount");
        } else {
            SampleKind kind=SampleKind.valueOf(module.kind);
            SampleService service=samples.getObject();
            extraRows=kind.sections();
            // 逐件标签仅可在借还明细使用，评审图片必须由文件管理交付，禁止外发内部文件键。
            authorized=key -> !(kind==SampleKind.order && key.equals("pieceCode"))
                    && !key.startsWith("reviewImage") && !key.equals("photoId") && service.authorized(kind,key);
            lineColumn=key -> kind.columns.contains(key) || key.equals("lineAmount");
        }
        // 附属组只允许从快照中的同名数组取数，不把组标识和组内字段当作单头的普通文本。
        var titles=DetailColumn.sections(module.name());
        for (String group:extraRows.keySet()) {
            if (!authorized.test(group)) continue;
            String title=titles.get(group);
            result.put(group,new Source(group,title,"ARRAY"));
            result.put(group+".id",new Source(group+".id",title+" / 主键","Long"));
        }
        boolean visible=authorized.test("lines");
        // 归还流水独立授权，不能仅凭借出行或本次登记权限获得历史字段。
        if (module==PageModule.sampleLoan && visible && PageDesignService.allowed("sampleLoan","returnHistory")
                && List.of("status","sourceId","quantity","color","size","returnDate","returnQuantity").stream().allMatch(authorized)) {
            result.put("returns",new Source("returns","归还记录","ARRAY"));
            result.put("returns.id",new Source("returns.id","归还记录 / 流水主键","Long"));
            result.put("returns.lineId",new Source("returns.lineId","归还记录 / 原借出行主键","Long"));
            result.put("returns.returnDate",new Source("returns.returnDate","归还记录 / 登记时间","String"));
            result.put("returns.returnQuantity",new Source("returns.returnQuantity","归还记录 / 本次归还","String"));
        }
        if (visible) {
            result.put("lines",new Source("lines","单据明细","ARRAY"));
            result.put("lines.id",new Source("lines.id","单据明细 / 主键","Long"));
        }
        // 销售明细支持单独映射款色码与条码，关联字段由原单同时检查款号、规格及品牌权限。
        if (visible && module==PageModule.salesOrder && authorized.test("skuId")) {
            var labels=Map.of("styleCode","款号","styleName","款名","color","颜色","size","尺码",
                    "brandName","品牌","subItemCode","子款号","barcode","条码");
            for (var key:List.of("styleCode","styleName","color","size","brandName","subItemCode","barcode")) {
                if (authorized.test(key)) result.put("lines."+key,new Source("lines."+key,"单据明细 / "+labels.get(key),"String"));
            }
        }
        // 共享的出入库字段声明在父类中，也必须逐个复核。
        var declared=new ArrayList<java.lang.reflect.Field>();
        for (Class<?> part=WebhookSources.model(module);part!=null && part!=Object.class;part=part.getSuperclass()) {
            Collections.addAll(declared,part.getDeclaredFields());
        }
        for (var field:declared) {
            FieldProperty property=field.getAnnotation(FieldProperty.class);
            String key=field.getName();
            if (property==null || key.equals("lines") || extraRows.containsKey(key) || !authorized.test(key)) continue;
            boolean extra=false;
            for (var group:extraRows.entrySet()) {
                if (!group.getValue().contains(key)) continue;
                extra=true;
                if (!result.containsKey(group.getKey())) continue;
                String path=group.getKey()+"."+key;
                String label=titles.get(group.getKey())+" / "+property.name();
                result.put(path,new Source(path,label,"String"));
                if (key.endsWith("Id")) {
                    String name=path.substring(0,path.length()-2)+"Name";
                    result.put(name,new Source(name,label+"名称","String"));
                }
            }
            // 件数、行备注等属性可被多张子表共用，保留原明细中的同名列。
            if (extra && !lineColumn.test(key)) continue;
            // 工序金额和用料金额同属行金额，保留原用料映射，工序另需整组及计价输入授权。
            if (module==PageModule.sampleQuote && "lineAmount".equals(key) && result.containsKey("crafts")
                    && authorized.test("quantity") && authorized.test("price")) {
                result.put("crafts.lineAmount",new Source("crafts.lineAmount","报价工序 / 工费（元）","String"));
            }
            if (module==PageModule.sampleQuote && Set.of("schemePrice","schemeTotal").contains(key)) {
                if (result.containsKey("schemes") && authorized.test("amount") && authorized.test("currency")
                        && authorized.test("exchangeRate") && (!key.equals("schemeTotal") || authorized.test("projectQty"))) {
                    String path="schemes."+key;
                    result.put(path,new Source(path,titles.get("schemes")+" / "+property.name(),"String"));
                }
                continue;
            }
            // 历史件数只属于具体归还记录，单头没有此值。
            if (module==PageModule.sampleLoan && key.equals("returnQuantity")) continue;
            boolean child=lineColumn.test(key);
            if (child && !visible) continue;
            String path=(child?"lines.":"")+key;
            String label=(child?"单据明细 / ":"")+property.name();
            result.put(path,new Source(path,label,"String"));
            if (key.endsWith("Id") && module!=PageModule.finishedInspection) {
                String name=path.substring(0,path.length()-2)+"Name";
                if (module==PageModule.salesOrder && key.equals("skuId")) name="lines.skuLabel";
                if (module.finance()!=null && key.equals("sourceId")) name="lines.sourceLabel";
                result.put(name,new Source(name,label+"名称","String"));
            }
        }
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
            // 联系人槽位下每个属性独立授权，不能仅检查外层数组。
            if (prefix.equals("otherContacts.")) {
                String code = "otherContact" + Character.toUpperCase(key.charAt(0)) + key.substring(1);
                if (!access.canView(resource,code)) continue;
                if (access.definition(resource,code)!=null) label=access.definition(resource,code).fieldName();
            }
            if (resource.equals("materialControl") && (key.equals("accessoryFlag") && !access.canView(resource,"materialId")
                    || key.equals("categoryAccessoryFlag") && !access.canView(resource,"categoryId"))) continue;
            if (prop!=null && prop.kind()!=FieldProperty.Kind.PLAIN){
                String scope=!prop.resource().isEmpty()?prop.resource():depth==0?resource:annotation==null?resource:annotation.value();
                String code=prop.value().isEmpty()?key:prop.value();
                if(resource.equals("materialAccessory") && scope.equals("materialItem"))scope=resource;
                // 配置页不处于原业务 Controller 上下文，订单明细必须显式切到实际资源。
                if (scope.startsWith("fabricPurchase") && isOrder(resource)) {
                    scope=resource+scope.substring("fabricPurchase".length());
                }
                // 跨档案映射除字段权外，仍需来源查询权；独立行资源沿用单头操作权限。
                if (!scope.equals(resource) && MODULES.contains(scope) && !allowed(scope,"query")) continue;
                if(!access.canView(scope,code))continue;
                var def=access.definition(scope,code);
                if(def!=null)label=def.fieldName();
            }
            String path=prefix+key;
            // 部分明细自身无字段注解，按所属档案与关联来源双重复核。
            if (!nestedVisible(resource,prefix,key)) continue;
            // 多组技术资料共用行模型，但只登记各自权限目录中的字段，文件按原图片字段授权。
            if (type.getEnclosingClass()==ProductItemTechFields.class) {
                // 纸样原件及关联纸样、包装组成主键只用于业务界面，不进入通知目录。
                if ("paperFile".equals(key) || "paperId".equals(key) || "packPartId".equals(key)) continue;
                if (type == ProductItemTechFields.Customer.class && "name".equals(key)
                        && !access.canView(resource,"measurements")) continue;
                if ("approvedFlag".equals(key)) {
                    String status = prefix.substring(0,prefix.length()-1)+"ApprovedFlag";
                    result.put(status,new Source(status,title+"审核状态","Boolean"));
                    continue;
                }
                if ("styleColor".equals(key) && !access.canView(resource,"colors")
                        || "styleSize".equals(key) && !access.canView(resource,"sizes")) continue;
                if (type == ProductItemTechFields.Fill.class && "fillWeight".equals(key)
                        && (!access.canView("productItemTechFill", "fillArea")
                            || !access.canView("productItemTechFill", "fillRate"))) continue;
                if (type == ProductItemTechFields.Box.class && "volume".equals(key)
                        && (!access.canView("productItemTechBox", "boxLength")
                            || !access.canView("productItemTechBox", "boxWidth")
                            || !access.canView("productItemTechBox", "boxHeight"))) continue;
                result.put(path,new Source(path,title+prop.name(),"String"));
                if ("picture".equals(key)) result.put(path+"File",new Source(path+"File",title+"图片","IMAGE"));
                continue;
            }
            if (type.getEnclosingClass()==SupplyFields.class) {
                // 产能维护的实时占用量不是生产排产单的持久化字段。
                if (resource.equals("supplySchedule") && Set.of("occupied","available","workers","shiftHours","minutesPerPiece").contains(key)) continue;
                // 制单编号与配码行键必须通过实际来源授权，报工与验收还需上级单据的授权。
                if ((key.equals("mpsId") || key.equals("mpsLineId")) && !executionVisible(resource,key)) continue;
                // 各组有持久行键，整组与逐列分别授权。禁止把整段 JSON 当成字符串发送。
                var sections = DetailColumn.sections(resource);
                if (sections.containsKey(key)) {
                    var groupLabel = sections.get(key);
                    result.put(key,new Source(key,groupLabel,"ARRAY"));
                    result.put(key+".id",new Source(key+".id",groupLabel+" / 主键","Long"));
                    continue;
                }
                // 疵点图片走已复核的主单附件通道，不能直接外发文件键。
                if ("flawImages".equals(key) || "deliveryImages".equals(key)) continue;
                var inspectionGroup = switch (key) {
                    case "testName","testUnit","testMin","testMax","testValue","testResult",
                         "levelValues","levelAccepted","levelActual" -> "tests";
                    case "rollNo","rollQuantity","rollRejected","dyeLot","shade","deltaE","supplierUnit","rollRate",
                         "rateMode","inputUnit","supplierMeasured","inspectionLevel","colorLight","edgeDifference",
                         "endDifference","skew","handFeel" -> "rolls";
                    case "flawRollNo","flawName","flawPosition","flawPoints","flawQuantity" -> "flaws";
                    default -> null;
                };
                if (inspectionGroup != null) {
                    if (!sections.containsKey(inspectionGroup) || !access.canView(resource,inspectionGroup)) continue;
                    // 同一数组可混合数值项目和等级项目，外发结果必须同时具备两类计算依据。
                    if ("testResult".equals(key) && !List.of("testMin","testMax","testValue","levelValues","levelAccepted","levelActual")
                            .stream().allMatch(column -> access.canView(resource,column))) continue;
                    var child=inspectionGroup+"."+key;
                    result.put(child,new Source(child,sections.get(inspectionGroup)+" / "+label,"String"));
                    continue;
                }
                if (!inspectionFieldVisible(key)) continue;
                // 检验员的关联键和姓名都要求人员查看权，记录范围由供应链服务按已保存单据复核。
                if (key.equals("inspectorId") && !(PageDesignService.granted("system:user:query")
                        && access.canView("systemUser","realName"))) continue;
                // SupplyFields 布尔值只用于权限登记，详情服务输出规范化字符串。
                result.put(path,new Source(path,title+label,key.equals("scheduleLocked") ? "Boolean" : "String"));
                if ("defectImages".equals(key)) result.put("defectFiles",new Source("defectFiles","缺陷图片","IMAGES"));
                continue;
            }
            if (depth==0) label=DetailColumn.sections(resource).getOrDefault(key,label);
            Class<?> child=field.getType();
            boolean array=Collection.class.isAssignableFrom(child);
            if(array){
                if(!(field.getGenericType() instanceof ParameterizedType params && params.getActualTypeArguments()[0] instanceof Class<?> element))continue;
                child=element;
            }
            // 移除候选树自引用和不属于当前单据的明细集合。
            if (child==type || (depth==0 && isOrder(resource) && array && child.getName().contains(".order.domain.vo.")
                    && !DetailColumn.sections(resource).containsKey(key))) continue;
            boolean detail=child.getName().startsWith("com.diluxue.") && !child.isEnum();
            boolean image=FileVO.class.equals(child) && !path.toLowerCase(Locale.ROOT).contains("attachment");
            if(FileVO.class.equals(child)&&!image)continue;
            if(!detail || array || image)result.put(path,new Source(path,title+label,image?(array?"IMAGES":"IMAGE"):detail?"ARRAY":array?"VALUES":child.getSimpleName()));
            if(detail && !FileVO.class.equals(child))describe(resource,child,path+".",title+label+" / ",result,depth+1);
        }
    }

    /** 按方案实际字段授权 -> 客户另验档案权限 -> 投递时由检验单重新核对已保存版本。 */
    private boolean inspectionFieldVisible(String key) {
        return switch (key) {
            case "qualityCustomerId" -> allowed("qualityPlan","query") && access.canView("qualityPlan","customerId")
                    && allowed("customer","query") && access.canView("customer","name");
            case "qualityPlanId" -> allowed("qualityPlan","query");
            case "qualityPlanName" -> allowed("qualityPlan","query") && access.canView("qualityPlan","name");
            case "qualityDate" -> allowed("qualityPlan","query") && access.canView("qualityPlan","effectiveDate");
            case "qualityRequirement" -> allowed("qualityPlan","query") && access.canView("qualityPlan","requirement");
            case "qualityTolerance" -> allowed("qualityPlan","query") && access.canView("qualityPlan","tolerance");
            default -> true;
        };
    }

    /** 校验制单的查询和单号权限 -> 配码来源另查制单明细 -> 间接引用再核对排产或外发。 */
    private boolean executionVisible(String resource,String key) {
        // 原单输出时还会对每一条记录复核单据范围，任一不可见即拒发整批。
        if (!allowed("mpsOrder","query")) return false;
        // 与制单追溯接口共用字段授权，撤权后不再提供旧配置引用的字段。
        var service=mps.getObject();
        if (!service.authorized("number") || !service.authorized("status")) return false;
        if (key.equals("mpsId")) return true;
        if (!service.authorized("productionLineId")) return false;
        // 报工和验收继承上级配码，不能借子单读取不可见来源。
        String parent=switch (resource) {
            case "supplyProgress" -> "supplySchedule";
            case "supplyAccept" -> "supplyOutsource";
            default -> null;
        };
        return parent==null || access.canView(resource,"sourceId") && allowed(parent,"query") && access.canView(parent,key);
    }

    /** 订单共用采购输出模型，非单据资源不参与资源别名转换。 */
    private static boolean isOrder(String resource) {
        return "trade_order".equals(PageModule.valueOf(resource).table);
    }

    /** 仅登记业务服务允许返回的未单独注册投影属性。 */
    private boolean nestedVisible(String resource,String prefix,String key) {
        // 同一明细模型也用于采购和生产，仅申购已授权的来源列可以参与映射。
        if (Set.of("suggestedSupplierId","suggestedSupplierName","cuttingPlanId","cuttingPlanNo","cuttingPlanVersion").contains(key)
                && "lines.".equals(prefix) && isOrder(resource)) {
            if (!Set.of("fabricRequisition","accessoryRequisition").contains(resource) || key.equals("cuttingPlanVersion")) return false;
            return key.startsWith("cutting") ? allowed("cuttingPlan","query") && access.canView("cuttingPlan","number")
                    : allowed("partnerSupplier","query") && access.canView("partnerSupplier","name");
        }
        if (Set.of("processingLineId","processingNo").contains(key)) {
            if (!Set.of("fabricPurchase","accessoryPurchase").contains(resource) || !"lines.".equals(prefix)
                    || !access.canView(resource+"Line","itemId") || !allowed("cooperationMaterial","query")) return false;
            var service=cooperation.getObject();
            return List.of("number","lines","lineType","materialId").stream()
                    .allMatch(field -> service.authorized(PageModule.cooperationMaterial.cooperation(), field));
        }
        // 规则详情没有采购历史行。任务责任人、节点和逾期标志同原单复核关联字段。
        if ("materialPricing".equals(resource) && prefix.isEmpty() && Set.of("orderNo","orderDate","quantity").contains(key)) return false;
        if ("materialPricing".equals(resource) && prefix.isEmpty() && key.equals("parts")) {
            return access.canView(resource,"price") && access.canView(resource,"status");
        }
        if ("materialPricing".equals(resource) && "parts.".equals(prefix)) {
            // 金额依赖全部计价输入。外发工序和加工厂的键与名称遵循分项详情的来源校验。
            if (key.equals("amount")) return List.of("kind","price","quantity","materialCost","lossRate").stream()
                    .allMatch(column -> access.canView("materialPricingPart",column));
            if (Set.of("processId","processName","factoryId","factoryName").contains(key)) {
                String source=key.startsWith("process") ? "processOutsource" : "partnerFactory";
                return allowed(source,"query") && access.canView(source,"name") && access.canView(source,"code");
            }
        }
        // 仅列出具备分类和至少一种物料来源查看权的参数，实际投递按该记录所属面辅料复核。
        if ("materialPricing".equals(resource) && Set.of("categoryId","categoryName").contains(key)) {
            return allowed("materialCategory","query") && access.canView("materialCategory","name")
                    && access.canView("materialCategory","parentId") && access.canView("materialCategory","disabledFlag")
                    && (allowed("materialItem","query") && access.canView("materialItem","categoryId")
                    || allowed("materialAccessory","query") && access.canView("materialAccessory","categoryId"));
        }
        // 方案范围及其名称与业务查询使用同一档案字段授权。
        if ("qualityPlan".equals(resource)) {
            return switch (key) {
                case "customerId","customerName" -> allowed("customer","query") && access.canView("customer","name");
                case "brandId","brandName" -> allowed("productBrand","query") && access.canView("productBrand","name");
                case "categoryId","categoryName" -> allowed("productCategory","query") && access.canView("productCategory","name");
                case "materialCategoryId","materialCategoryName" -> allowed("materialCategory","query") && access.canView("materialCategory","name");
                default -> true;
            };
        }
        if ("orderTask".equals(resource)) {
            return switch (key) {
                case "mine","manageable" -> false;
                case "warehouseId","warehouseName" -> PageDesignService.granted("basic:warehouse:query")
                        && access.canView("basicWarehouse","code") && access.canView("basicWarehouse","name");
                case "assigneeId","assigneeName" -> PageDesignService.granted("system:user:query") && access.canView("systemUser","realName");
                case "milestoneId","nodeName" -> access.canView("productionOrder","milestones")
                        && access.canView("productionOrderMilestone","nodeName");
                case "overdue" -> access.canView(resource,"status") && access.canView(resource,"dueDate");
                default -> true;
            };
        }
        if ("customer".equals(resource) && "addresses.".equals(prefix)) {
            return switch (key) {
                case "id" -> true;
                case "shippingAddress" -> access.canView(resource,"shippingAddress");
                case "preferred" -> access.canView(resource,"shippingPreferred");
                default -> false;
            };
        }
        String linked = switch (resource+"/"+prefix) {
            case "processOutsource/groupItems." -> "processGroup";
            case "processOutsource/operationItems." -> "processOperation";
            case "basicLocation/customers." -> "customer";
            case "basicLocation/accessories." -> "materialAccessory";
            default -> null;
        };
        return linked==null || allowed(linked,"query") && ("id".equals(key) || access.canView(linked,key));
    }

    /** 返回具有可校验稳定行键的直接明细，避免把记录集合、内部对象或嵌套数组误列作选择入口。 */
    public List<Map<String,String>> selectable(Map<String,Source> sources) {
        return sources.values().stream()
                .filter(s -> "ARRAY".equals(s.type()) && !s.path().contains(".") && !s.path().equals("records"))
                .filter(s -> sources.containsKey(s.path()+"."+rowKey(s.path())))
                .map(s -> Map.of("value",s.path(),"label",s.label())).toList();
    }

    /** 使用原明细的主键或业务约束下唯一的归属键，禁止使用列表下标。 */
    private static String rowKey(String section) {
        return switch(section) {
            case "factories" -> "factoryId";
            case "sizeValues" -> "sizeId";
            case "otherContacts" -> "slot";
            case "revision" -> "materialId";
            default -> "id";
        };
    }

    /**
     * 旧款技术资料可能没有 id，BOM 同种物料可按不同部位重复出现。
     * 只对这两类快照生成父记录范围内的选行凭据。重读时内容或相同行数改变则旧选择失效。
     * 凭据只用于比对，既不回写业务表，也不作为实际值发给接收方。
     */
    private static List<String> selectionKeys(JsonNode root, String section) {
        var keys = new ArrayList<String>();
        var totals = new HashMap<String,Integer>();
        var unique = new HashSet<String>();
        for (var child : root.path(section)) {
            String key = child.path(rowKey(section)).asText("");
            if ("revision".equals(section) || key.isBlank() && Set.of("crafts","measurements","operations").contains(section)) {
                String parent = root.path("id").asText("");
                check(!parent.isBlank() && child.isObject(),"明细没有所属记录");
                try {
                    var digest = java.security.MessageDigest.getInstance("SHA-256");
                    String identity = parent + "/" + section + "/" + child;
                    key = "snapshot-" + HexFormat.of().formatHex(digest.digest(identity.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                } catch (java.security.NoSuchAlgorithmException unexpected) {
                    throw new IllegalStateException(unexpected);
                }
                totals.merge(key,1,Integer::sum);
            } else check(!key.isBlank() && unique.add(key),"明细没有唯一行键，无法按行发送");
            keys.add(key);
        }
        var seen = new HashMap<String,Integer>();
        keys.replaceAll(k -> totals.containsKey(k) ? k+"-"+totals.get(k)+"-"+seen.merge(k,1,Integer::sum) : k);
        return keys;
    }

    /** 核对候选数组 -> 从原详情读取行键和可见摘要 -> 键冲突时拒绝选择。 */
    public List<Map<String,String>> choices(String section,Object row,Map<String,Source> sources) {
        require(selectable(sources).stream().anyMatch(s->s.get("value").equals(section)));
        JsonNode root=json.valueToTree(row);
        JsonNode rows=root.path(section);
        if (rows.isMissingNode() || rows.isNull()) return List.of();
        check(rows.isArray(),"明细数据不可用");
        var result=new ArrayList<Map<String,String>>();
        var keys=selectionKeys(root,section).iterator();
        for (JsonNode child:rows) {
            String id=keys.next();
            var values=new LinkedHashSet<String>();
            for (String key:List.of("itemCode","po","color","sizeName","itemName","materialCode","materialName","materialIdLabel","specName",
                    "code","name","position","groupName","factoryName","customerName","brandName","operationName","sizeCode",
                    "fileName","usageName","dueDate","quantity","sizeValue","sortOrder","shippingAddress","schemeName","styleColor","styleSize")) {
                if (!sources.containsKey(section+"."+key)) continue;
                String value=child.path(key).asText("").strip();
                if (!value.isEmpty()) values.add(value.substring(0,Math.min(value.length(),60)));
                if (values.size()==5) break;
            }
            String label="第 "+(result.size()+1)+" 行";
            result.add(Map.of("id",id,"label",values.isEmpty()?label:label+" · "+String.join(" · ",values)));
        }
        return result;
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

    /** 从已校验模板递归提取业务来源 -> 跳过常量和系统生成值 -> 保留完整数组路径。 */
    static Set<String> mappedPaths(List<Node> nodes) {
        // 同一个字段的实际值和显示值只核对一次。
        Set<String> paths = new HashSet<>();
        for (var node : nodes) {
            if ("ARRAY".equals(node.kind()) || "OBJECT".equals(node.kind())) {
                paths.addAll(mappedPaths(node.children()));
            }
            if (Set.of("RAW", "DISPLAY", "URL", "BASE64", "ARRAY").contains(node.kind())
                    && !"records".equals(node.path())) paths.add(node.path());
        }
        return paths;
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
            var keys=selectionKeys(root,selected.section()).iterator();
            for(var row:root.path(selected.section())) {
                String key=keys.next();
                if (ids.remove(key)) rows.add(row);
            }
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
                        var field=extension(node.path()) ? ctx.schema().fields().stream().map(PageDesignService.Visible::field)
                                .filter(f->code.equals(f.code())).findFirst().orElse(null) : null;
                        if(field!=null && !field.multiple())out.set(key,value.path(0).isMissingNode()?NullNode.instance:value.path(0));
                        else out.set(key,value);
                    }
                }
            }
        }
        return out;
    }

    private static boolean extension(String path) {
        return path.startsWith("extensions.") || path.contains(".rowExtensions.");
    }

    /** 字典走已授权选项；关联显示名只使用详情已返回的名称。 */
    private String display(JsonNode value,String path,JsonNode row,Context ctx){
        String key=path.substring(path.lastIndexOf('.')+1);
        // 面辅料适用客户由档案服务整组校验。显示值取同一快照里的名称，原值仍保留主键数组。
        if ("customerIds".equals(path) && value.isArray() && row.path("customerNames").isArray()) {
            require(value.size()==row.path("customerNames").size());
            return display(row.path("customerNames"),"customerNames",row,ctx);
        }
        if ("sourceType".equals(path) && row.has("inspectionType")) {
            for (var source : InspectionSource.values()) if (source.equalsValue(value.asText())) return source.getDesc();
        }
        // 通知来源沿用业务枚举名称。生产单显示值仅取当前调用者可见的原单号。
        if ("sourceType".equals(path) && row.has("sourceIdLabel")) {
            for (var source:NoticeKind.Source.values()) if (source.name().equals(value.asText())) return source.title;
        }
        if ("productionId".equals(path) && row.hasNonNull("productionNo")) return row.get("productionNo").asText();
        if ("inspectionType".equals(path)) {
            for (var method : InspectionType.values()) if (method.equalsValue(value.asText())) return method.getDesc();
        }
        if(value.isArray()){
            var labels=new ArrayList<String>();
            for(var item:value)labels.add(display(item,path,row,ctx));
            return String.join("、",labels);
        }
        if(value.isBoolean())return key.equals("disabledFlag")?(value.asBoolean()?"停用":"启用"):(value.asBoolean()?"是":"否");
        for(var f:ctx.schema().fields())if(extension(path) && key.equals(f.field().code()) && f.field().choice())
            return f.options().stream().filter(o->o.id().equals(value.asText())).map(PageDesignDao.Choice::label).findFirst().orElse("已失效");
        // 严格快照内的引用名称与原键同权。
        if ("skuId".equals(key) && row.hasNonNull("skuLabel")) return row.get("skuLabel").asText();
        if ("sourceId".equals(key) && row.hasNonNull("sourceLabel")) return row.get("sourceLabel").asText();
        // 供应链服务只为已授权且范围内的引用返回对应 Label。
        if ((key.endsWith("Id") || key.equals("demand")) && row.hasNonNull(key+"Label")) return row.get(key+"Label").asText();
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

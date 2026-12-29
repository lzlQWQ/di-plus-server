package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.boot.module.system.design.WebhookPayload.Node;
import com.diluxue.diplus.boot.module.system.design.WebhookPayload.Source;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.diluxue.diplus.boot.module.system.design.PageDesignService.check;
import static com.diluxue.diplus.boot.module.system.design.PageDesignService.granted;
import static com.diluxue.diplus.boot.module.system.design.PageDesignService.require;

/**
 * 复用业务页面的真实来源与授权目录，仅在本地生成显示值，不访问通知队列或设备。
 *
 * @author Codex
 * @since 2026/12/29
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class PrintPreviewService {
    /** 明确登记的来源页，新增模块、专用打印及只读投影均不自动接入。 */
    public static final Set<PageModule> MODULES = Set.of(
            PageModule.productCategory,
            PageModule.productStyle,
            PageModule.productBrand,
            PageModule.productColor,
            PageModule.productSizeGroup,
            PageModule.productItem,
            PageModule.materialCategory,
            PageModule.materialConversion,
            PageModule.materialItem,
            PageModule.materialAccessory,
            PageModule.basicCurrency,
            PageModule.basicCountry,
            PageModule.basicCompany,
            PageModule.basicTransport,
            PageModule.basicWarehouseRule,
            PageModule.basicDeliveryAddress,
            PageModule.basicDeliveryCategory,
            PageModule.basicDeliveryCompany,
            PageModule.basicCovenant,
            PageModule.basicBankAccount,
            PageModule.productStandard,
            PageModule.fabricPurchase,
            PageModule.accessoryPurchase,
            PageModule.productionOrder,
            PageModule.fabricRequisition,
            PageModule.accessoryRequisition,
            PageModule.supplyReceipt,
            PageModule.supplyQuality,
            PageModule.supplyFabricQuality,
            PageModule.supplyAccessoryQuality,
            PageModule.supplyFabricDelivery,
            PageModule.supplyAccessoryDelivery,
            PageModule.supplyInbound,
            PageModule.supplyReject,
            PageModule.supplyReturn,
            PageModule.supplyHold,
            PageModule.supplyTransit,
            PageModule.supplyIssue,
            PageModule.supplyExtra,
            PageModule.supplyRefund,
            PageModule.supplyBom,
            PageModule.supplySubstitute,
            PageModule.supplyRate,
            PageModule.supplySchedule,
            PageModule.supplyProgress,
            PageModule.supplyOutsource,
            PageModule.supplyAccept,
            PageModule.supplySettlement,
            PageModule.supplyPayment,
            PageModule.salesOrder,
            PageModule.orderTask,
            PageModule.materialPricing,
            PageModule.qualityPlan,
            PageModule.qualityCriterion,
            PageModule.mpsOrder,
            PageModule.noticeFabric,
            PageModule.noticeAccessory,
            PageModule.sampleQuote,
            PageModule.sampleOrder,
            PageModule.sampleSchedule,
            PageModule.sampleReview,
            PageModule.sampleLoan,
            PageModule.sampleProgress,
            PageModule.sampleCapacity,
            PageModule.sampleWage,
            PageModule.cooperationBuy,
            PageModule.cooperationBuyin,
            PageModule.cooperationBuyreturn,
            PageModule.cooperationProcess,
            PageModule.cooperationFabricpick,
            PageModule.cooperationAccessorypick,
            PageModule.cooperationProcessin,
            PageModule.cooperationProcessreturn,
            PageModule.cooperationSettle,
            PageModule.cooperationMaterial,
            PageModule.cooperationFabricissue,
            PageModule.cooperationAccessoryissue,
            PageModule.cooperationFabricin,
            PageModule.cooperationAccessoryin,
            PageModule.cooperationRefund,
            PageModule.cooperationConsume,
            PageModule.stockTransfer,
            PageModule.stockAdjust,
            PageModule.stockOtherin,
            PageModule.stockOtherout,
            PageModule.stockSale,
            PageModule.stockRoll,
            PageModule.stockSafety,
            PageModule.stockSelfin,
            PageModule.stockFactoryreject,
            PageModule.stockAllocate,
            PageModule.stockSalereturn,
            PageModule.financeReceivablestatement,
            PageModule.financePayablestatement,
            PageModule.financeReceipt,
            PageModule.financePayout,
            PageModule.financePrepayment,
            PageModule.financePayableopening,
            PageModule.financePayableadjust,
            PageModule.financePayableexpense,
            PageModule.financeReceivableopening,
            PageModule.financeAdvance,
            PageModule.financeReceivableadjust,
            PageModule.materialControl,
            PageModule.financeReceivableexpense,
            PageModule.stockFrame,
            PageModule.stockConsumecount,
            PageModule.stockConsumein,
            PageModule.stockConsumeout,
            PageModule.stockConsumetransfer,
            PageModule.stockToolcount,
            PageModule.stockToolin,
            PageModule.stockToolout,
            PageModule.stockTooltransfer);

    /** 限制单次读取的聚合单据数量，明细另受投影层体积和单元格数限制。 */
    private static final int MAX_BATCH = 20;
    /** 跳过内部标识、文件和无业务展示含义的字段。 */
    private static final Set<String> HIDDEN = Set.of("id", "demand", "file", "files", "picture", "images", "defectImages",
            "attachments", "accessory", "serialVersionUID", "version", "createBy", "updateBy", "approvedBy", "checkBy");
    /** 供应链的引用显示值由原单授权后填充同名 Label，禁止回退为裸主键。 */
    private static final Set<String> REFERENCES = Set.of("warehouseId", "binId", "sourceId", "materialId", "mpsId",
            "factoryId", "productionId", "styleId", "accountId", "subjectId", "inspectorId", "reservationId");

    private final PageRecords records;
    private final WebhookService sources;
    private final WebhookPayload payload;
    private final ObjectMapper json;

    /** 跨单据的只读版式，仅承载授权后的文本，不返回主键、字段原值或模板配置。 */
    public record PrintPreviewVO(String title, List<Document> documents) {}
    /** 一张已保存的单据，单头与多个独立分组分开展示。 */
    public record Document(List<Cell> fields, List<Section> sections) {}
    /** 同一授权明细组的可见表头及顺序一致的单元格。 */
    public record Section(String title, List<String> columns, List<List<String>> rows) {}
    /** 一项非空的已授权单头显示值。 */
    public record Cell(String label, String value) {}

    /**
     * 验证入口和批量上限 -> 验证原始范围与字段 -> 按已保存主键重读 -> 仅渲染文本。
     * @param module 服务端实际匹配的来源模块
     * @param ids 选单顺序，不能重复
     * @return 已裁剪的预览，任意越界、不可读或无可见内容均整批拒绝
     * @throws Exception 渲染失败时透传原错误，不返回部分单据
     */
    @Transactional(readOnly = true)
    public PrintPreviewVO preview(PageModule module, List<Long> ids) throws Exception {
        // 只记录模块，避免把业务内容写入日志。
        log.info("打印工作台 - 生成预览, module: {}", module);
        // 独立模块的操作权不得由工作台查询、导出或相邻单据的权限代替。
        require(MODULES.contains(module) && granted(module.queryPermission()) && granted(module.prefix + "print"));
        // 对整个请求一次校验，拒绝重复选择影响数量判断。
        check(!ids.isEmpty() && ids.size() <= MAX_BATCH && ids.stream().allMatch(id -> id != null && id > 0)
                && new HashSet<>(ids).size() == ids.size(), "请选择 1 至 20 条不同的已保存记录");
        // 先对选单求交并核对原范围，避免误把本人关联查看当成批量输出权。
        // 独立维护的检验项目没有通用记录入口，逐条调用原业务详情核实可见性。
        var schema = module == PageModule.qualityCriterion ? records.schema(module) : records.printSchema(module, ids);
        // 仅使用来源字段目录，不接受浏览器提供的字段映射、内容或文件地址。
        var catalog = payload.printCatalog(module, schema);
        // 动态列及明细沿用原资源目录，显示值由统一渲染器解析。
        var mapping = layout(module, catalog);
        require(!mapping.isEmpty());
        // 实际映射路径会交还给各原单服务逐项检查仓库、来源及价格权限。
        var paths = WebhookPayload.mappedPaths(mapping);
        // 同一只读事务内保持选择顺序，所有单据重新读取成功后才开始渲染。
        var documents = ids.stream().map(id -> sources.loaded(module.name(), id, paths)).toList();
        // 只调用本地显示值转换，绝不调用通知发送、第三方文件和打印设备。
        var bytes = payload.render(mapping, documents, schema, null, "", "print");
        // 单条映射结果为对象，多条为数组，统一按请求顺序输出。
        var rendered = json.readTree(bytes);
        var output = new ArrayList<Document>();
        for (int i = 0; i < ids.size(); i++) {
            // 使用原始授权投影中存在的引用显示值，不返回无标签的主键。
            var row = rendered.isArray() ? rendered.path(i) : rendered;
            var source = module.supply() == null && module != PageModule.productItem
                    ? json.nullNode() : json.<JsonNode>valueToTree(documents.get(i));
            output.add(document(mapping, catalog, row, source));
        }
        // 来源标题由登记的页面提供，不接受客户端覆盖。
        return new PrintPreviewVO(module.title, output);
    }

    /**
     * 按目录顺序选取单头与一级业务明细 -> 递归结构只取其直接列 -> 跳过空分组。
     * @param module 固定单据类型
     * @param catalog 当前请求的可见字段目录
     * @return 只有 DISPLAY 和 ARRAY 的本地渲染映射
     */
    private List<Node> layout(PageModule module, Map<String, Source> catalog) {
        // 主记录无需额外嵌套，保持单据顺序与接口一致。
        var nodes = new ArrayList<Node>();
        for (var field : catalog.values()) {
            // 多级集合、整批保留键和单行扩展不应混入单头。
            var key = field.path();
            if (key.equals("records") || key.contains(".") && !key.startsWith("extensions.")) continue;
            if ("ARRAY".equals(field.type())) {
                // 明细按原单稳定行序投影，字段必须属于该分组。
                var children = new ArrayList<Node>();
                for (var column : catalog.values()) {
                    if (!column.path().startsWith(key + ".")) continue;
                    // 明细动态字段只按原行的 rowExtensions 输出，不展开快照和二级子表。
                    var name = column.path().substring(key.length() + 1);
                    if (name.contains(".") && !name.startsWith("rowExtensions.")) continue;
                    if (visible(column)) children.add(new Node(name, "DISPLAY", column.path(), null, null));
                }
                // 没有授权列时不暴露行数。
                if (!children.isEmpty()) nodes.add(new Node(key, "ARRAY", key, null, children));
            } else if (visible(field) || module.supply() != null && REFERENCES.contains(key)) {
                // 供应链关联键仅用于原单权限复核，最终从同一快照取标签。
                nodes.add(new Node(key, "DISPLAY", key, null, null));
            }
        }
        return nodes;
    }

    /**
     * 识别叶子字段 -> 排除内部键、图片与集合 -> 保留经过原目录授权的可读文本。
     * @param field 已按原单字段权限筛过的来源
     * @return 是否可作为普通显示列
     */
    private boolean visible(Source field) {
        // 仅检查实际字段名，避免将所属分组名误判为明细值类型。
        var key = field.path().substring(field.path().lastIndexOf('.') + 1);
        // 动态字段编码由系统分配，字典和人员多值均通过显示值投影。
        if (key.startsWith("ext_")) return true;
        // 文件、原始主键和未声明中文业务标签的技术属性一律不打印。
        return !HIDDEN.contains(key) && !key.endsWith("Id") && !key.endsWith("Ids") && !key.endsWith("By")
                && !key.endsWith("Key") && !key.endsWith("Url") && !key.endsWith("Version")
                && !field.type().startsWith("IMAGE") && !"ARRAY".equals(field.type())
                && !field.label().endsWith(" / " + key) && !field.label().equals(key);
    }

    /**
     * 按授权分组读取显示值 -> 删除整列空白的项目及空组 -> 无任何内容时拒绝空白预览。
     * @param nodes 服务端生成的显示映射
     * @param catalog 来源标签
     * @param row 已渲染的当前单据
     * @param source 当前授权快照，仅用于供应链和标准包装的关联显示名称
     * @return 一张单据的版式数据
     */
    private Document document(List<Node> nodes, Map<String, Source> catalog, JsonNode row, JsonNode source) {
        // 单头和明细使用不同的展示结构。
        var fields = new ArrayList<Cell>();
        var sections = new ArrayList<Section>();
        for (var node : nodes) {
            // 字段名永远取来源登记的标签。
            var label = catalog.get(node.path()).label();
            if ("ARRAY".equals(node.kind())) {
                // 忽略没有可读值的整列，保留数值零和布尔否。
                var lines = row.path(node.key());
                var columns = new ArrayList<Node>();
                for (var column : node.children()) {
                    for (var line : lines) {
                        if (!line.path(column.key()).asText("").isBlank()) {
                            columns.add(column);
                            break;
                        }
                    }
                }
                if (columns.isEmpty()) continue;
                // 移除明细表头中已经出现的分组前缀。
                var titles = columns.stream().map(column -> catalog.get(column.path()).label())
                        .map(title -> title.contains(" / ") ? title.substring(title.lastIndexOf(" / ") + 3) : title).toList();
                var values = new ArrayList<List<String>>();
                for (var line : lines) {
                    // 未填的格子保留空白，不把未知值展示为零。
                    values.add(columns.stream().map(column -> line.path(column.key()).asText("")).toList());
                }
                var section = new Section(label, titles, values);
                sections.add("techStandard".equals(node.path()) ? standardPack(section, source, catalog) : section);
            } else {
                // 关联主键不能直接展示，缺少授权标签时隐藏该项。
                var value = REFERENCES.contains(node.key()) ? source.path(node.key() + "Label").asText("")
                        : row.path(node.key()).asText("");
                if (!value.isBlank()) fields.add(new Cell(label, value));
            }
        }
        // 不暴露只有隐藏字段的记录。
        check(!fields.isEmpty() || !sections.isEmpty(), "所选记录没有可预览的内容");
        return new Document(fields, sections);
    }

    /**
     * 由同一快照的已授权组成行定位子款，逐行对应渲染结果。内部关联键不进入可打印内容或通知目录。
     * @param section 已按授权删除空白列的标准包装
     * @param source 款号详情及按原业务范围复核的技术资料
     * @param catalog 当前用户可见字段
     * @return 存在子包装时，在首列标明主包装或子款
     */
    private Section standardPack(Section section, JsonNode source, Map<String, Source> catalog) {
        // 仅维护主包装的普通款不要求套装组成查看权。
        var rows = source.path("techStandard");
        require(rows.size() == section.rows().size());
        if (rows.findValues("packPartId").stream().allMatch(JsonNode::isNull)) return section;
        // 只取已授权名称，禁止回退到子款主键。失效组成、串款或缺少名称均整批拒绝。
        var names = new HashMap<String, String>();
        for (var part : source.path("parts")) {
            if (!part.hasNonNull("id") || !part.hasNonNull("childItemId") || part.hasNonNull("ownerSetId")
                    && !part.path("ownerSetId").asText().equals(source.path("id").asText())) continue;
            var labels = new ArrayList<String>();
            if (catalog.containsKey("parts.childCode") && !part.path("childCode").asText("").isBlank())
                labels.add(part.path("childCode").asText());
            if (catalog.containsKey("parts.childName") && !part.path("childName").asText("").isBlank())
                labels.add(part.path("childName").asText());
            if (!labels.isEmpty()) names.put(part.path("id").asText(), String.join(" · ", labels));
        }
        // 同一映射按输入行序渲染，不借用页面排序、筛选或浏览器回传的内容。
        var titles = new ArrayList<>(section.columns());
        titles.addFirst("适用子款");
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.path(i);
            var name = row.hasNonNull("packPartId") ? names.get(row.path("packPartId").asText()) : "主包装";
            require(name != null);
            var values = new ArrayList<>(section.rows().get(i));
            values.addFirst(name);
            section.rows().set(i, values);
        }
        return new Section(section.title(), titles, section.rows());
    }
}

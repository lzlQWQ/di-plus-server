package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import static com.diluxue.diplus.boot.module.business.stock.service.StockService.check;
import static com.diluxue.diplus.boot.module.business.stock.service.StockService.require;
import static com.diluxue.diplus.boot.module.business.stock.service.StockService.granted;

/** 自制与外协模块的凭图核验和联动销售。仅由已锁住来源的事务调用，所有销售动作仍经过原单服务。 */
@Service
@RequiredArgsConstructor
public class ReceiptService {
    private final AutomationService automation;
    private final FileService files;
    private final SnowflakeIdGenerator ids;
    private final ObjectProvider<StockService> stock;
    private final ObjectProvider<StockReferences> references;

    /** 外协引用销售客户 -> 仅复用有权的客户档案显示。 */
    public boolean customerVisible() {
        return references.getObject().visible(StockKind.sale, "customerId");
    }

    /** 按销售来源权限查找客户 -> 返回裁剪后的名称。 */
    public String customer(Long id) {
        return references.getObject().label(StockKind.sale, "customerId", id);
    }

    /** 复用现有销售选项 -> 返回有权启用的客户。 */
    public List<Map<String, Object>> customers(String keyword) {
        return references.getObject().options(StockKind.sale, "customerId", keyword, null, null);
    }

    /** 获取公共文件 -> 仅接受可预览图片，历史失效时返回空以便移除。 */
    private FileVO picture(Long id) {
        if (id == null) return null;
        // 仅校验公共文件，排除敏感附件和脚本。
        return files.getFileListByIds(List.of(id)).stream().filter(file ->
                FileFolderTypeEnum.COMMON.equalsValue(file.getFolderType())
                && StringUtils.equalsAnyIgnoreCase(file.getFileType(), "jpg", "jpeg", "png", "webp"))
                .findFirst().orElse(null);
    }

    /** 比较前后键 -> 仅对新绑定图片复核上传人或文件管理员身份。 */
    public void bind(Long previous, Long current) {
        if (current == null || Objects.equals(previous, current)) return;
        // 防止通过猜测主键复用其他人的文件。
        require(granted("support:file:upload"));
        // 真实类型与归属来自文件服务。
        var file = picture(current);
        check(file != null && (granted("support:file:query") || Objects.equals(file.getCreateBy(), RequestUtil.getRequestUserId())),
                "请选择本人上传或有权使用的 JPG、PNG、WebP 图片");
    }

    /** 已授权详情才取临时地址 -> 禁止传递上传者和存储路径。 */
    public void preview(Map<String, Object> result, Long id) {
        if (!result.containsKey("receiptImage")) return;
        // 只有存在且仍有效的图片才生成临时链接。
        var file = picture(id);
        if (file != null) result.put("receiptPreview", file.getFileUrl());
    }

    /** 检查公司要求 -> 已附图同时校验凭图审核权、字段和文件有效性。 */
    public void proof(Long image, boolean allowed, String prefix) {
        check(image != null || !automation.get(ReceiptPolicies.PROOF), "请先上传入库凭图");
        if (image == null) return;
        // 基础审核权限已在原单入口检查。
        require(allowed && granted(prefix + "proofApprove"));
        check(picture(image) != null, "凭图已失效，请重新上传后审核");
    }

    /** 先去重并固定加锁顺序 -> 无重复键才交原单据按期望版本处理。 */
    public static Map<Long, Integer> versions(StockUpdateDTO.ReceiptBatch batch) {
        // 主键排序避免两批重叠单据按相反顺序加锁。
        var result = new TreeMap<Long, Integer>();
        for (var item : batch.records()) {
            check(result.put(item.id(), item.version()) == null, "不能重复选择同一张入库单");
        }
        return result;
    }

    /** 核对原版本、已过账且未执行此动作 -> 拒绝复核、重放和越级。 */
    public static void review(Integer version, Integer expected, String status, Boolean current, boolean approve) {
        check(Objects.equals(version, expected) && "POSTED".equals(status)
                && Boolean.TRUE.equals(current) != approve, "仅允许对当前版本已过账入库单执行财审或撤销，请刷新核对");
    }

    /** 自制开关启用 -> 预分配目标键和预期版本，与来源过账状态一起落库。 */
    public void prepare(StockDocument doc, boolean readable) {
        if (!automation.get(ReceiptPolicies.SELF)) return;
        // 先复核源单专用转出动作和参与组装的字段。
        require(readable && granted(StockKind.selfin.permission + "autoSale"));
        check(doc.customerId != null, "请先指定入库联动出库的客户");
        doc.receiptSaleId = ids.nextLongId();
        doc.receiptSaleVersion = plannedVersion();
    }

    /** 区分外购、外协开关 -> 只为启用的品类预分配销售主键。 */
    public void prepare(CooperationKind kind, CooperationDocument doc, boolean readable) {
        if (!automation.get(kind == CooperationKind.buyin ? ReceiptPolicies.BUY : ReceiptPolicies.PROCESS)) return;
        // 客户不可由原供应商或加工厂推定。
        require(readable && granted(kind.permission + "autoSale"));
        check(doc.customerId != null, "请先指定入库联动出库的客户");
        doc.receiptSaleId = ids.nextLongId();
        doc.receiptSaleVersion = plannedVersion();
    }

    /** 读取两层独立开关 -> 初始草稿版本为零，每次自动流转增加一次。 */
    private int plannedVersion() {
        if (!automation.get(ReceiptPolicies.APPROVE)) return 0;
        return automation.get(ReceiptPolicies.POST) ? 2 : 1;
    }

    /** 来源已过账 -> 逐件按自制行主键建销售批次，严禁照搬成本。 */
    public void generate(StockDocument doc, List<StockLine> rows) {
        if (doc.receiptSaleId == null) return;
        // 保持业务日期、仓库和客户不变。
        var draft = draft(doc.id, doc.receiptSaleId, doc.date, doc.warehouseId, doc.customerId);
        draft.setLines(rows.stream().map(row -> item(row.id, row.quantity)).toList());
        submit(draft, doc.receiptSaleVersion);
    }

    /** 外购和外协正入库过账 -> 使用实际成品批次，禁止转材料行、退货与结算。 */
    public void generate(CooperationDocument doc, List<CooperationLine> rows) {
        if (doc.receiptSaleId == null) return;
        // 仅正入库成品行与原件数参与销售。
        check(rows.stream().allMatch(row -> row.styleId != null && row.materialId == null), "只允许成品行联动销售");
        var draft = draft(doc.id, doc.receiptSaleId, doc.date, doc.warehouseId, doc.customerId);
        draft.setLines(rows.stream().map(row -> item(row.id, row.quantity)).toList());
        submit(draft, doc.receiptSaleVersion);
    }

    /** 固定目标主键和来源 -> 仅写已授权销售单头。 */
    private static StockUpdateDTO draft(Long origin, Long sale, LocalDate date, Long warehouse, Long customer) {
        // 关联字段不接受客户端传入。
        var dto = new StockUpdateDTO();
        dto.setReceiptOriginId(origin);
        dto.setReceiptSaleId(sale);
        dto.put("date", date.toString());
        dto.put("warehouseId", warehouse.toString());
        dto.put("customerId", customer.toString());
        return dto;
    }

    /** 入库行即库存批次 -> 传原始十进制件数，销售服务重新校验实存。 */
    static StockUpdateDTO.Item item(Long lot, BigDecimal quantity) {
        // 未传入价格，由销售原流程独立核价。
        var item = new StockUpdateDTO.Item();
        item.put("lotId", lot.toString());
        item.put("quantity", quantity.toPlainString());
        return item;
    }

    /** 校验应用和人员授权 -> 创建 -> 按开关逐步审核、过账。 */
    private void submit(StockUpdateDTO draft, int planned) {
        // 必须有直接开销售单及转单权限。
        RequestUtil.requireOpenRoute("POST /openapi/stock/sale");
        var service = stock.getObject();
        service.require(StockKind.sale, "transfer");
        // 预分配主键在库存单据主键约束下仅能成功一次。
        service.save(StockKind.sale, draft, true);
        if (planned > 0) transition(draft.getReceiptSaleId(), 0, "approve");
        if (planned > 1) transition(draft.getReceiptSaleId(), 1, "post");
    }

    /** 先冲销实际销售再作废 -> 已人工作废的目标不再重复动作。 */
    public void release(Long origin, Long sale, Integer expected, String prefix) {
        if (sale == null) return;
        // 以真实持久化关联为准，关闭开关后仍可逆向。
        require(granted(prefix + "autoSale"));
        var target = stock.getObject().receiptSale(origin, sale);
        if ("VOID".equals(target.status)) return;
        // 人工审核、确认、财务结算均须先在原销售单独立撤回。
        check(Objects.equals(expected, target.version), "联动出库单已人工处理，请先冲销并作废对应销售出库单");
        if ("POSTED".equals(target.status)) transition(sale, expected++, "reverse");
        transition(sale, expected, "void");
    }

    /** 每个动作单独校验应用路由 -> 复用销售服务权限、库存与审计。 */
    private void transition(Long id, int version, String action) {
        RequestUtil.requireOpenRoute("POST /openapi/stock/sale/transitions/" + action);
        stock.getObject().transition(StockKind.sale, action, new StockUpdateDTO.Transition(id, version));
    }
}

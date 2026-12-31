package com.diluxue.diplus.boot.module.business.sales.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesLineDao;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesOrderDao;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesLine;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

import static com.diluxue.diplus.boot.module.business.sales.service.SalesService.check;
import static com.diluxue.diplus.boot.module.business.sales.service.SalesService.permit;

/** 配货与独立直销共用一个销售额度。由配货承接的销售只消费配货行。 */
@Service
@RequiredArgsConstructor
public class SalesBridge {
    private final SalesService service;
    private final SalesLineDao lines;
    private final SalesOrderDao orders;

    /** 单头键只用于库存管理端的授权引用，不参与通用选项序列化。 */
    public record Option(Long id, String label, Long skuId, @JsonIgnore Long orderId) {
        /** 保留原有三项构造方式，未核验单头时禁止补猜来源。 */
        public Option(Long id, String label, Long skuId) {
            this(id, label, skuId, null);
        }
    }

    /** 由库存候选和精确导入共同使用，行号区分同一店铺同规格的多行。 */
    public List<Option> options(Long customerId,Long skuId,String keyword,Long id) {
        service.requireTransfer();
        if (customerId==null || service.clients(List.of(customerId),null,true,false,false).isEmpty()) return List.of();
        var q = service.query(false).eq(SalesOrder::getCustomerId,customerId).eq(SalesOrder::getStatus,"APPROVED");
        if (keyword!=null && !keyword.isBlank()) {
            var word = keyword.trim().split(" · ",2)[0];
            q.and(it->{
                it.like(SalesOrder::getNumber,word);
                if (service.authorized("shop")) it.or().like(SalesOrder::getShop,word);
            });
        }
        if (id!=null) {
            var row = lines.selectById(id);
            if (row==null) return List.of();
            q.eq(SalesOrder::getId,row.orderId);
        }
        // 每批最多 20,000 个额度查询键，先过滤来源及余量，再截取候选。
        String label = keyword!=null && keyword.contains(" · ") ? keyword.trim() : null;
        List<Option> matches = new ArrayList<>();
        Long cursor = null;
        do {
            var page = q.clone().lt(cursor!=null,SalesOrder::getId,cursor).orderByDesc(SalesOrder::getId).last("LIMIT 40");
            var docs = orders.selectList(page);
            if (docs.isEmpty()) break;
            for (var option : available(docs,skuId,id)) {
                if (label==null || label.equals(option.label())) matches.add(option);
                if (matches.size()>=100) return matches;
            }
            if (docs.size()<40) break;
            cursor = docs.getLast().id;
        } while (true);
        return matches;
    }

    private List<Option> available(List<SalesOrder> docs,Long skuId,Long id) {
        var rows = lines.selectList(Wrappers.lambdaQuery(SalesLine.class)
                .in(SalesLine::getOrderId,docs.stream().map(SalesOrder::getId).toList())
                .eq(skuId!=null,SalesLine::getSkuId,skuId).eq(id!=null,SalesLine::getId,id)
                .orderByDesc(SalesLine::getOrderId).orderByAsc(SalesLine::getSeq));
        var used = service.used(rows.stream().map(SalesLine::getId).toList(),null);
        var free = rows.stream().filter(row -> !Boolean.TRUE.equals(row.lineClosed))
                .filter(row->row.quantity.compareTo(used.getOrDefault(row.id,BigDecimal.ZERO))>0).toList();
        return render(docs,free,true).stream().map(Match::option).toList();
    }

    /** 已停用订单仍可在权限内原样回显，返回不可用于绕过候选重新绑定。 */
    public Map<Long,String> labels(Collection<Long> ids) {
        // 保持既有文本契约，只有库存管理端的行详情使用下方带主键的内部结果。
        return historyOptions(ids).stream().collect(Collectors.toMap(Option::id, Option::label));
    }

    /**
     * 库存历史行先核对销售单及客户、规格范围 -> 返回同一次核验的行键、主档和标签。
     * @param ids 原库存行已保存的销售行键
     * @return 无权或失效的记录不返回，不可据此执行转单
     */
    public List<Option> historyOptions(Collection<Long> ids) {
        // 只读回显沿用原销售单查看范围。
        return historyOptions(ids, true);
    }

    /** 转单与退货复核操作范围，不把人员关联的只读数据提升为可操作来源。 */
    public Map<Long,String> operationLabels(Collection<Long> ids) {
        // 转单仍使用原操作范围，且只回传标签。
        return historyOptions(ids, false).stream().collect(Collectors.toMap(Option::id, Option::label));
    }

    /** 按销售行读取已保存单价。复核销售操作范围、原规格和单价查看权，不按现行价档回刷。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public Map<Long, BigDecimal> prices(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) return Map.of();
        service.require("query");
        permit(service.authorized("price") && service.authorized("po"));
        var keys = ids.stream().distinct().sorted().toList();
        // 先按销售头固定顺序加锁，再重新检查行归属、可见性和有效价格。
        var relation = lines.selectList(Wrappers.lambdaQuery(SalesLine.class).in(SalesLine::getId, keys));
        check(relation.size() == keys.size(), "销售来源已变化，请刷新");
        var heads = relation.stream().map(SalesLine::getOrderId).distinct().sorted().toList();
        for (Long id : heads) {
            var doc = service.lockForStock(id);
            check(Set.of("APPROVED", "CLOSED").contains(doc.status), "销售来源不可用");
        }
        permit(operationLabels(keys).size() == keys.size());
        var result = lines.selectList(Wrappers.lambdaQuery(SalesLine.class).in(SalesLine::getId, keys)
                .in(SalesLine::getOrderId, heads).orderByAsc(SalesLine::getId).last("FOR SHARE"));
        check(result.size() == keys.size() && result.stream().allMatch(row -> row.price != null), "销售来源已变化，请刷新");
        return result.stream().collect(Collectors.toMap(SalesLine::getId, SalesLine::getPrice));
    }

    /** 当前操作范围内的参考价，仅按客户与真实销售行取值，不能用于自动出库落单。 */
    public record ReferencePrice(Long skuId, String po, BigDecimal price) {}

    /**
     * 校验销售字段与操作范围 -> 限定当前客户的已审或关闭单 -> 只给出有价原行。
     * @param customerId 当前出库客户
     * @param ids 已定位的直接或配货来源销售行
     * @return 行键对应的参考信息，缺权时不妨碍正常销售录入
     */
    public Map<Long, ReferencePrice> referencePrices(Long customerId, Collection<Long> ids) {
        if (customerId == null || ids == null || ids.isEmpty()
                || !List.of("price", "po", "status").stream().allMatch(service::authorized)) return Map.of();
        // 关联本人只读、未审、作废或跨客户的来源均不能作为操作参考，零价保留。
        var prices = new HashMap<Long, ReferencePrice>();
        for (var match : historyMatches(ids, false)) {
            var doc = match.head();
            var row = match.row();
            if (customerId.equals(doc.customerId) && ("APPROVED".equals(doc.status) || "CLOSED".equals(doc.status))
                    && row.price != null) {
                prices.put(row.id, new ReferencePrice(row.skuId, row.po, row.price));
            }
        }
        return prices;
    }

    /** 沿用原有对外选项，不把价格加入通用标签、导入选项或普通回显。 */
    private List<Option> historyOptions(Collection<Long> ids, boolean read) {
        return historyMatches(ids, read).stream().map(Match::option).toList();
    }

    /** 键和来源与标签来自同一次验权，避免先读标签再二次查价时串行。 */
    private record Match(Option option, SalesOrder head, SalesLine row) {}

    /** 按读取或操作范围定位单头 -> 复核客户和规格 -> 保留通过授权的真实行与单头对应关系。 */
    private List<Match> historyMatches(Collection<Long> ids, boolean read) {
        if (ids==null || ids.isEmpty() || !service.granted("sales:order:query")
                || !List.of("customerId","skuId","number").stream().allMatch(service::authorized)) return List.of();
        var rows = lines.selectList(Wrappers.lambdaQuery(SalesLine.class).in(SalesLine::getId,ids));
        if (rows.isEmpty()) return List.of();
        var docs = orders.selectList(service.query(read).in(SalesOrder::getId,rows.stream().map(SalesLine::getOrderId).distinct().toList()));
        var allowed = service.clients(docs.stream().map(SalesOrder::getCustomerId).distinct().toList(),null,false,false,false);
        var clients = allowed.stream().map(c->c.getId()).collect(Collectors.toSet());
        // 标签和单头由同一条已校验的销售行产生，不另行反查。
        return render(docs.stream().filter(d->clients.contains(d.customerId)).toList(),rows,false);
    }

    private List<Match> render(List<SalesOrder> docs,List<SalesLine> rows,boolean active) {
        if (rows.isEmpty() || docs.isEmpty()) return List.of();
        var heads = docs.stream().collect(Collectors.toMap(SalesOrder::getId,d->d));
        var products = service.products(rows.stream().map(SalesLine::getSkuId).distinct().toList(),null,active,false,false)
                .stream().collect(Collectors.toMap(ProductCustomerPriceVO::getSkuId,p->service.identity(p).get("skuLabel").toString()));
        List<Match> out = new ArrayList<>();
        for (var row : rows) {
            var head = heads.get(row.orderId);
            if (head==null || !products.containsKey(row.skuId) || row.po!=null && !service.authorized("po")) continue;
            String label = head.number + " · 第" + row.seq + "行 · " + products.get(row.skuId)
                    + (service.authorized("shop") && head.shop!=null ? " · "+head.shop : "")
                    + (row.po==null ? "" : " · PO "+row.po);
            // 单头按该行已保存的 orderId 命中，不能按单号、店铺或规格反推。
            out.add(new Match(new Option(row.id, label, row.skuId, head.id), head, row));
        }
        return out;
    }

    /** 读取关系后按单头升序加锁，再以最新行核对客户、规格和 PO，防止撤审和改量穿透。 */
    @Transactional(propagation=Propagation.MANDATORY)
    public void verify(StockKind kind, StockDocument doc,List<StockLine> rows,String action) {
        check(kind==StockKind.allocate || kind==StockKind.sale,"只能在配货或销售出库中选用销售订单");
        var linked = rows.stream().filter(row->row.salesLineId!=null).toList();
        if (linked.isEmpty()) return;
        if ("save".equals(action)) service.requireTransfer();
        else {
            service.require("query");
            permit(List.of("status","number","customerId","skuId","quantity","available","used")
                    .stream().allMatch(service::authorized));
        }
        var keys = linked.stream().map(StockLine::getSalesLineId).distinct().sorted().toList();
        var relation = lines.selectList(Wrappers.lambdaQuery(SalesLine.class).in(SalesLine::getId,keys));
        check(relation.size()==keys.size(),"销售来源不可用");
        boolean consuming = Set.of("save","approve","post","reopen").contains(action);
        var ordersToLock = relation.stream().map(SalesLine::getOrderId).distinct().sorted().toList();
        for (var orderId : ordersToLock) {
            var order = service.lockForStock(orderId);
            check(Objects.equals(doc.customerId,order.customerId),"销售订单客户不匹配");
            check("APPROVED".equals(order.status) || !consuming && "CLOSED".equals(order.status),"订单不在可配状态");
        }
        var current = lines.selectList(Wrappers.lambdaQuery(SalesLine.class).in(SalesLine::getId,keys)
                .in(SalesLine::getOrderId,ordersToLock).orderByAsc(SalesLine::getId).last("FOR SHARE"));
        check(current.size()==keys.size(),"销售来源已变化，请刷新");
        permit(current.stream().noneMatch(row->row.po!=null) || service.authorized("po"));
        var skus = current.stream().map(SalesLine::getSkuId).distinct().toList();
        permit(service.products(skus,null,consuming,true,false).size()==skus.size());
        permit(!service.clients(List.of(doc.customerId),null,consuming,true,false).isEmpty());
        validate(linked,current,service.used(keys,doc.id),consuming);
    }

    /** 按原销售行锁单领码，分批装箱按库存明细顺序领取；原订单未预发时保持库存发码流程。 */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public Map<Long, List<String>> claimCodes(StockDocument doc, List<StockLine> rows, Map<Long, Long> salesByStock, boolean claim) {
        if (salesByStock.isEmpty()) return Map.of();
        // 已预发的行才需取销售单锁。新预发要求销售行尚无库存占用。
        var keys = new HashSet<>(salesByStock.values());
        var candidates = lines.selectList(Wrappers.lambdaQuery(SalesLine.class).in(SalesLine::getId, keys))
                .stream().filter(SalesService::pending).map(SalesLine::getOrderId).distinct().sorted().toList();
        if (candidates.isEmpty()) return Map.of();
        service.codeAccess("query");
        permit(operationLabels(keys).size() == keys.size());
        // 结果按原库存行主键返回，禁止相同规格跨销售行串码。
        var result = new HashMap<Long, List<String>>();
        for (var orderId : candidates) {
            var order = service.lockForStock(orderId);
            check(Objects.equals(order.customerId, doc.customerId) && "APPROVED".equals(order.status), "销售订单已变化，请重新核对");
            var current = service.children(orderId).stream().filter(row -> keys.contains(row.id) && SalesService.pending(row))
                    .collect(Collectors.toMap(SalesLine::getId, row -> row));
            if (current.isEmpty()) continue;
            check(claim, "销售订单已预发件码，请先创建装箱计划或作废待装件码");
            service.verifySources(order, List.copyOf(current.values()), true, true);
            for (var row : rows) {
                var source = current.get(salesByStock.get(row.id));
                if (source == null) continue;
                check(Objects.equals(row.skuId, source.skuId) && !Boolean.TRUE.equals(source.lineClosed), "原销售行或规格已变化");
                result.put(row.id, take(source, row.quantity));
            }
            service.takeCodes(order, List.copyOf(current.values()));
        }
        return result;
    }

    /** 按发码顺序领取，领用不足或非整件时拒绝整张计划。 */
    static List<String> take(SalesLine source, BigDecimal quantity) {
        check(quantity.signum() > 0 && quantity.stripTrailingZeros().scale() <= 0
                && quantity.compareTo(BigDecimal.valueOf(source.pendingPieceCodes.size())) <= 0,
                "待装件码不足或出库数量不是整件，请核对原订单");
        // 保留未领取的尾段，分别复制以避免子集合引用相互影响。
        int count = quantity.intValueExact();
        var issued = List.copyOf(source.pendingPieceCodes.subList(0, count));
        source.pendingPieceCodes = List.copyOf(source.pendingPieceCodes.subList(count, source.pendingPieceCodes.size()));
        return issued;
    }

    static void validate(List<StockLine> rows,List<SalesLine> current,Map<Long,BigDecimal> used,boolean consuming) {
        var source = current.stream().collect(Collectors.toMap(SalesLine::getId,s->s));
        Map<Long,BigDecimal> grouped = new HashMap<>();
        for (var row : rows) {
            var original = source.get(row.salesLineId);
            check(row.sourceLineId==null && original!=null,"配货转销售不能重复绑定销售订单");
            check(!consuming || !Boolean.TRUE.equals(original.lineClosed), "销售订单明细已关闭，不能新增占用");
            check(original.skuId.equals(row.skuId) && (original.po==null || original.po.equals(row.po)),
                    "销售订单与库存的货品规格或 PO 不符");
            check(row.quantity!=null && row.quantity.signum()>0,"数量必须大于零");
            grouped.merge(original.id,row.quantity,BigDecimal::add);
        }
        if (consuming) grouped.forEach((id,qty)->check(qty.add(used.getOrDefault(id,BigDecimal.ZERO))
                .compareTo(source.get(id).quantity)<=0,"配货和直销合计超过销售订单行剩余额度"));
    }
}

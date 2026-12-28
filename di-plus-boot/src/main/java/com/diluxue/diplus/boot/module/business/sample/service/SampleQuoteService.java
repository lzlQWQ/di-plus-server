package com.diluxue.diplus.boot.module.business.sample.service;

import com.diluxue.diplus.boot.module.business.product.item.service.ProductSkuService;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductSkuService.QuotedPrice;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleQuoteDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

import static com.diluxue.diplus.boot.module.business.sample.service.SampleKind.quote;
import static com.diluxue.diplus.boot.module.business.sample.service.SampleService.*;

/** 批量转单共用单据和规格原有的授权及写入服务。任意一项不满足条件即整批回滚。 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SampleQuoteService {
    private final SampleService samples;
    private final ProductSkuService prices;

    /** 同一批允许分客户、色、码报价，历史报价保留。 */
    private record Variant(Long style, Long customer, Object color, Object size) {}

    /** 报价新增共用输入的引用标识只认合法正整数。 */
    private static Long reference(Map<String,String> values, String key) {
        var id=(Long)parse(Long.class,values.get(key),key);
        check(id!=null,"批量报价需要选择款号、客户和本款用料");
        return id;
    }

    /** 先按固定顺序锁定款号并核对版本和用料，再按提交顺序建立独立草稿。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public List<String> createBatch(SampleQuoteDTO.Batch request) {
        require(granted("sample:quote:batchCreate") && granted("sample:quote:add") && granted("sample:quote:query")
                && granted("product:item:query") && samples.authorized(quote,"customerId"));
        var versions=new TreeMap<Long,Integer>();
        var materials=new HashMap<Long,Set<Long>>();
        var unique=new HashSet<Variant>();
        int count=0;
        for (var entry:request.entries()) {
            var values=entry.quote().getValues();
            var style=reference(values,"styleId");
            var customer=reference(values,"customerId");
            check(unique.add(new Variant(style,customer,parse(String.class,values.get("color"),"color"),
                    parse(String.class,values.get("size"),"size"))),"同一批次内款号、客户、款色和尺码不能全部重复");
            var old=versions.putIfAbsent(style,entry.styleVersion());
            check(old==null || old.equals(entry.styleVersion()),"同款版本不一致，请重新选择");
            var lines=entry.quote().getLines();
            check(lines!=null && !lines.isEmpty(),"请为每款选择报价用料");
            count+=lines.size();
            check(count<=500,"每批最多支持 500 行报价用料");
            var ids=materials.computeIfAbsent(style,key -> new HashSet<>());
            for (var line:lines) ids.add(reference(line.getValues(),"materialId"));
        }
        versions.forEach((style,version) -> check(samples.quoteMaterials(style,version).containsAll(materials.get(style)),
                "所选用料不属于当前款号，请重新选择"));
        var ids=request.entries().stream().map(entry -> samples.save(quote,entry.quote(),true)).toList();
        log.info("报价单 - 批量生成草稿, 数量: {}",ids.size());
        return ids;
    }

    /** 锁定已审来源，禁止按日期推测价格。按款号合并写入，一款只推进一次款号版本。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public List<String> transferPrices(SampleQuoteDTO.Transfers request) {
        require(granted("sample:quote:transferPrice") && granted("sample:quote:query")
                && granted("product:item:query") && granted("product:price:query"));
        var sources=new HashMap<Long,SampleDocument>();
        request.entries().stream().map(SampleQuoteDTO.Transfer::quoteId).distinct().sorted()
                .forEach(id -> sources.put(id,samples.pricingSource(id)));
        var targets=new TreeMap<Long,List<QuotedPrice>>();
        var unique=new LinkedHashSet<Long>();
        for (var row:request.entries()) {
            check(unique.add(row.skuId()),"同一规格只能选择一次");
            var source=sources.get(row.quoteId());
            check(Objects.equals(source.version,row.quoteVersion()),"报价已变化，请刷新后重新选择");
            var amount=source.amount.stripTrailingZeros();
            check(amount.signum()>=0 && amount.scale()<=4 && amount.precision()-amount.scale()<=14,
                    "报价超出规格价格的 14 位整数或 4 位小数限制，请先调整报价");
            targets.computeIfAbsent(source.styleId,key -> new ArrayList<>()).add(new QuotedPrice(
                    row.skuId(),row.skuVersion(),source.color,source.size,amount,row.replace()));
        }
        targets.forEach(prices::applyQuotedPrices);
        log.info("报价单 - 回写规格出货价, 报价标识: {}, 规格数量: {}",sources.keySet(),unique.size());
        return unique.stream().map(Object::toString).toList();
    }
}

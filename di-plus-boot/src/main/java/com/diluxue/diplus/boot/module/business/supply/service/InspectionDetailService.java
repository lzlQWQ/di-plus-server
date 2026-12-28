package com.diluxue.diplus.boot.module.business.supply.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionType;
import com.diluxue.diplus.boot.module.business.supply.dao.InspectionDetailDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity.Flaw;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity.Roll;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.AqlVO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import static com.diluxue.diplus.boot.module.business.supply.service.SupplyService.check;
import static com.diluxue.diplus.boot.module.business.supply.service.SupplyService.imageIds;
import static com.diluxue.diplus.boot.module.business.supply.service.SupplyService.require;

/** 逐卷实测与缺陷按整组提交，跟随主单加锁、授权和提交。抽样判定独立于库存额度。 */
@Service
@RequiredArgsConstructor
class InspectionDetailService {
    private final InspectionDetailDao dao;
    private final FieldAccess fields;
    private final ObjectMapper json;

    /** 查询唯一有效档位。配置缺失、区间重叠或样本量超过批量时均不得随意降档。 */
    AqlVO rule(BigDecimal quantity, String sampling, String quality) {
        check(quantity != null && quantity.stripTrailingZeros().scale() <= 0
                && quantity.compareTo(BigDecimal.TWO) >= 0 && quantity.compareTo(BigDecimal.valueOf(99999999)) <= 0,
                "AQL 批量应为 2～99999999 的整数，超出范围请改用全检");
        check(sampling != null && Set.of("I", "II", "III").contains(sampling)
                && quality != null && Set.of("1.0", "1.5", "2.5", "4.0", "6.5", "10").contains(quality),
                "请选择抽样水平和接收质量限");
        var rules = dao.matchRule(quantity.intValueExact(), sampling, quality);
        check(rules.size() == 1, "未匹配到唯一抽样规则，请核对抽样配置");
        var rule = rules.getFirst();
        check(rule.aqlSample() <= quantity.intValueExact(), "应抽数量大于批量，请改用全检");
        check(rule.aqlSample() > 0 && rule.aqlAc() >= 0 && rule.aqlAc() + 1 == rule.aqlRe()
                && rule.aqlRe() <= rule.aqlSample(), "抽样判定参数异常，请核对抽样配置");
        return rule;
    }

    /** 保留旧检验方式和历史阈值，仅变更抽样依据后重新取配置。 */
    void configure(SupplyKind kind, SupplyRecord row, SupplyRecord previous) {
        if (kind != SupplyKind.AccessoryQuality) return;
        if (row.samplingLevel == null && row.qualityLevel == null) {
            row.aqlSample = row.aqlAc = row.aqlRe = null;
            return;
        }
        check(InspectionType.SAMPLE.equalsValue(row.inspectionType)
                && row.samplingLevel != null && row.qualityLevel != null, "抽样水平与质量限须在抽检时成对填写");
        if (previous == null || !Objects.equals(previous.samplingLevel, row.samplingLevel)
                || !Objects.equals(previous.qualityLevel, row.qualityLevel)
                || previous.quantity.compareTo(row.quantity) != 0 || row.aqlSample == null) {
            require(fields.canView(kind.resource, "samplingLevel") && fields.canView(kind.resource, "qualityLevel")
                    && fields.canView(kind.resource, "sampleQuantity"));
            var rule = rule(row.quantity, row.samplingLevel, row.qualityLevel);
            row.aqlSample = rule.aqlSample();
            row.aqlAc = rule.aqlAc();
            row.aqlRe = rule.aqlRe();
        }
        check(row.sampleQuantity != null && row.sampleQuantity.compareTo(BigDecimal.valueOf(row.aqlSample)) == 0,
                "实抽数量须与 AQL 规则的应抽数量一致");
        check(row.rejected != null && row.rejected.stripTrailingZeros().scale() <= 0, "AQL 不合格数须为整数");
    }

    /** 接收与拒收依据不合格品数量判定，不重复累计同一件上的多个缺陷。 */
    static String result(SupplyRecord row) {
        return row.rejected.compareTo(BigDecimal.valueOf(row.aqlRe)) >= 0 ? "拒收" : "接收";
    }

    private InspectionDetailEntity find(Long id) {
        return dao.selectOne(Wrappers.lambdaQuery(InspectionDetailEntity.class)
                .eq(InspectionDetailEntity::getInspectionId, id));
    }

    /** 明细仅随有权的单据详情返回，隐藏字段不作为 JSON 字符串的旁路输出。 */
    void project(SupplyKind kind, SupplyRecord row, Map<String,Object> out) {
        boolean rolls = kind == SupplyKind.FabricQuality && fields.canView(kind.resource, "rolls");
        boolean flaws = fields.canView(kind.resource, "flaws");
        if (!rolls && !flaws) return;
        var detail = find(row.id);
        if (detail == null) return;
        if (rolls) out.put("rolls", visible(kind, detail.getRolls()));
        if (flaws) out.put("flaws", visible(kind, detail.getFlaws()));
    }

    private String visible(SupplyKind kind, List<?> rows) {
        var filtered = new ArrayList<Map<String,String>>();
        for (var row : rows) {
            var safe = new LinkedHashMap<String,String>();
            json.valueToTree(row).fields().forEachRemaining(field -> {
                if (readable(kind, field.getKey()) && !field.getValue().isNull()) {
                    safe.put(field.getKey(), field.getValue().asText());
                }
            });
            filtered.add(safe);
        }
        try {
            return json.writeValueAsString(filtered);
        } catch (JsonProcessingException ex) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "无法读取检验明细");
        }
    }

    private boolean readable(SupplyKind kind, String key) {
        return (!"flawRollNo".equals(key) || kind == SupplyKind.FabricQuality)
                && fields.canView(kind.resource, key)
                && (!"flawImages".equals(key) || fields.canView(kind.resource, "defectImages"));
    }

    /** 切换来源必须显式重提原有明细，避免将无权操作的卷或缺陷沿用到其他批次。 */
    void checkTransfer(Long id, Map<String,String> values) {
        var old = find(id);
        if (old == null) return;
        check((old.getRolls().isEmpty() || values.containsKey("rolls"))
                && (old.getFlaws().isEmpty() || values.containsKey("flaws")), "切换来源请同时重填或清空原检验明细");
    }

    /** Webhook 对整组字符串的引用不可发出被裁剪的半份数据。 */
    void checkSnapshot(SupplyKind kind, Set<String> paths) {
        if (paths.contains("rolls")) {
            require(kind == SupplyKind.FabricQuality && List.of("rolls", "rollNo", "rollQuantity", "rollRejected")
                    .stream().allMatch(key -> readable(kind, key)));
        }
        if (paths.contains("flaws")) {
            require(List.of("flaws", "flawName", "flawQuantity", "flawPoints", "flawPosition", "flawImages")
                    .stream().allMatch(key -> readable(kind, key)));
            if (kind == SupplyKind.FabricQuality) require(readable(kind, "flawRollNo"));
        }
    }

    /** 替换明细要同时校验新旧非空列，避免省略无权列造成越权删除。 */
    private <T> List<T> replace(SupplyKind kind, boolean create, List<T> old, String raw, Class<T> type) {
        check(raw == null || raw.length() <= 256000, "检验明细过长");
        List<T> rows;
        try {
            rows = blank(raw) ? List.of() : json.readerForListOf(type)
                    .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .readValue(raw);
        } catch (JsonProcessingException ex) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "检验明细格式无效，请按模板提交");
        }
        check(rows != null && rows.size() <= 200 && rows.stream().noneMatch(Objects::isNull),
                "每组检验明细最多 200 行，不能包含空行");
        Set<String> keys = new HashSet<>();
        for (var group : List.of(old, rows)) {
            for (T row : group) {
                json.valueToTree(row).fields().forEachRemaining(field -> {
                    if (!field.getValue().isNull() && !field.getValue().asText().isEmpty()) keys.add(field.getKey());
                });
            }
        }
        for (String key : keys) {
            require(readable(kind, key));
            fields.requireEdit(kind.resource + (create ? "Create" : ""), key);
        }
        return rows;
    }

    /** 检验单已通过来源检查和版本检查。只替换传入的组，未提交的组仍必须符合主单新数据。 */
    void save(SupplyKind kind, SupplyRecord row, Map<String,String> values, boolean create, Supplier<String> sourceRoll) {
        boolean rolls = values.containsKey("rolls");
        boolean flaws = values.containsKey("flaws");
        if (create && !rolls && !flaws) return;
        var detail = create ? null : find(row.id);
        if (detail == null) {
            if (!rolls && !flaws) return;
            detail = new InspectionDetailEntity();
            detail.setInspectionId(row.id);
            detail.setVersion(0);
            detail.setDeleted(false);
        }
        if (rolls) detail.setRolls(replace(kind, create, detail.getRolls(), values.get("rolls"), Roll.class));
        if (flaws) detail.setFlaws(replace(kind, create, detail.getFlaws(), values.get("flaws"), Flaw.class));
        validate(row, detail, detail.getRolls().isEmpty() ? null : sourceRoll.get());
        if (!rolls && !flaws) return;
        if (detail.getId() == null && detail.getRolls().isEmpty() && detail.getFlaws().isEmpty()) return;
        int count = detail.getId() == null ? dao.insert(detail) : dao.updateById(detail);
        check(count == 1, "检验明细已变化，请刷新重试");
    }

    /** 实抽口径统一。缺陷图片须同时存在于本单经文件管理校验的图片清单中。 */
    static void validate(SupplyRecord row, InspectionDetailEntity detail, String sourceRoll) {
        var rolls = detail.getRolls();
        var flaws = detail.getFlaws();
        if (rolls.isEmpty() && flaws.isEmpty()) return;
        check(!InspectionType.EXEMPT.equalsValue(row.inspectionType), "免检单不能填写逐卷实测或缺陷");
        Set<String> numbers = new HashSet<>();
        BigDecimal measured = BigDecimal.ZERO;
        BigDecimal rejected = BigDecimal.ZERO;
        for (Roll roll : rolls) {
            check(!blank(roll.rollNo()) && roll.rollNo().length() <= 64 && numbers.add(roll.rollNo().strip()),
                    "卷号必填、不超过 64 字且不能重复");
            var qty = quantity(roll.rollQuantity(), false);
            var bad = quantity(roll.rollRejected(), true);
            check(bad.compareTo(qty) <= 0, "单卷不合格量不能超过实测量");
            measured = measured.add(qty);
            rejected = rejected.add(bad);
        }
        if (!rolls.isEmpty()) {
            check(blank(sourceRoll) || numbers.size() == 1 && numbers.contains(sourceRoll.strip()), "卷号须与来源送货单一致");
            var inspected = InspectionType.SAMPLE.equalsValue(row.inspectionType) ? row.sampleQuantity : row.quantity;
            check(measured.compareTo(inspected) == 0 && rejected.compareTo(row.rejected) == 0,
                    "逐卷实测及不合格合计须分别等于本单实检量及不合格量");
        }
        var files = imageIds(row.defectImages);
        for (Flaw flaw : flaws) {
            check(!blank(flaw.flawName()) && flaw.flawName().length() <= 64, "缺陷名称必填且不能超过 64 字");
            check(blank(flaw.flawPosition()) || flaw.flawPosition().length() <= 100, "缺陷位置不能超过 100 字");
            check(blank(flaw.flawPoints()) || flaw.flawPoints().matches("[0-4]"), "缺陷扣分仅限 0～4 的整数");
            check(numbers.isEmpty() ? blank(flaw.flawRollNo()) : !blank(flaw.flawRollNo())
                    && numbers.contains(flaw.flawRollNo().strip()), "缺陷须关联本单已登记的卷号");
            quantity(flaw.flawQuantity(), false);
            check(files.containsAll(imageIds(flaw.flawImages())), "请先将缺陷图片加入本单图片清单");
        }
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static BigDecimal quantity(String raw, boolean zero) {
        check(!blank(raw) && raw.matches("[0-9]{1,14}([.][0-9]{1,10})?"), "明细数量最多 14 位整数、10 位小数");
        BigDecimal value = new BigDecimal(raw);
        check(zero || value.signum() > 0, "实测量和缺陷数量须大于零");
        return value;
    }
}

package com.diluxue.diplus.boot.module.business.supply.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.quality.domain.entity.QualityCriterionEntity;
import com.diluxue.diplus.boot.module.business.quality.service.QualityCriterionService;
import com.diluxue.diplus.boot.module.business.quality.service.QualityPlanService;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionType;
import com.diluxue.diplus.boot.module.business.supply.dao.InspectionDetailDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity.Flaw;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity.LabTest;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity.Line;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity.Roll;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.AqlVO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.InspectionStatisticsVO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.InspectionWorkbookVO;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.annotation.Resource;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import static com.diluxue.diplus.boot.module.business.supply.service.SupplyService.check;
import static com.diluxue.diplus.boot.module.business.supply.service.SupplyService.imageIds;
import static com.diluxue.diplus.boot.module.business.supply.service.SupplyService.require;

/** 逐卷实测、缺陷与理化项目按整组提交，跟随主单加锁、授权和提交。抽样判定独立于库存额度。 */
@Service
@RequiredArgsConstructor
class InspectionDetailService {
    private final InspectionDetailDao dao;
    private final FieldAccess fields;
    private final ObjectMapper json;
    @Resource
    private PageDesignService design;
    @Resource
    private SnowflakeIdGenerator ids;
    @Resource
    private QualityCriterionService criteria;

    /** 查询唯一有效档位。配置缺失、区间重叠或样本量超过批量时均不得随意降档。 */
    AqlVO rule(BigDecimal quantity, String sampling, String quality) {
        return rule(quantity, sampling, quality, LocalDate.now());
    }

    /** 优先使用已生效的区间版本，没有覆盖时沿用原字码。 */
    AqlVO rule(BigDecimal quantity, String sampling, String quality, LocalDate date) {
        check(validBatch(quantity), "AQL 批量应为 2～99999999 的整数，超出范围请改用全检");
        check(validTier(sampling, quality), "请选择抽样水平和接收质量限");
        var rule = dao.versionRule(quantity.intValueExact(), sampling, quality, date == null ? LocalDate.now() : date);
        if (rule == null) {
            var rules = dao.matchRule(quantity.intValueExact(), sampling, quality);
            check(rules.size() == 1, "未匹配到唯一抽样规则，请核对抽样配置");
            rule = rules.getFirst();
        } else {
            require(QualityPlanService.canViewAql(fields));
        }
        check(rule != null && validThresholds(rule.aqlSample(), rule.aqlAc(), rule.aqlRe()),
                "抽样判定参数异常，请核对抽样配置");
        check(rule.aqlSample() <= quantity.intValueExact(), "应抽数量大于批量，请改用全检");
        return rule;
    }

    /** 规则和历史快照共用整数批量范围，避免截断小数。 */
    private static boolean validBatch(BigDecimal quantity) {
        return quantity != null && quantity.stripTrailingZeros().scale() <= 0
                && quantity.compareTo(BigDecimal.TWO) >= 0 && quantity.compareTo(BigDecimal.valueOf(99999999)) <= 0;
    }

    /** 同时核验一般检验水平和接收质量限。 */
    private static boolean validTier(String sampling, String quality) {
        return sampling != null && Set.of("I", "II", "III").contains(sampling)
                && quality != null && Set.of("1.0", "1.5", "2.5", "4.0", "6.5", "10").contains(quality);
    }

    /** 接收数和拒收数必须相邻，且均在样本容量内。先限定上界再相加。 */
    private static boolean validThresholds(Integer sample, Integer ac, Integer re) {
        return sample != null && ac != null && re != null && ac >= 0 && ac < sample && re == ac + 1;
    }

    /** 校验已保存的档位与实抽实测量，不按今天的规则重算旧单。 */
    private static boolean validSnapshot(SupplyRecord row) {
        return InspectionType.SAMPLE.equalsValue(row.inspectionType)
                && validTier(row.samplingLevel, row.qualityLevel) && validBatch(row.quantity)
                && validThresholds(row.aqlSample, row.aqlAc, row.aqlRe) && row.aqlSample <= row.quantity.intValueExact()
                && row.sampleQuantity != null && row.sampleQuantity.compareTo(BigDecimal.valueOf(row.aqlSample)) == 0
                && row.rejected != null && row.rejected.stripTrailingZeros().scale() <= 0
                && row.rejected.signum() >= 0 && row.rejected.compareTo(row.sampleQuantity) <= 0;
    }

    /** 旧式手工抽检没有档位。已留存任一档位字段时必须完整，缺项不能默认为接收。 */
    private static void verifySnapshot(SupplyRecord row) {
        if (row.samplingLevel != null || row.qualityLevel != null || row.aqlSample != null
                || row.aqlAc != null || row.aqlRe != null) {
            check(validSnapshot(row), "抽样档位或实抽记录不完整，请核对抽样依据与不合格数");
        }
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
                || !Objects.equals(previous.bizDate, row.bizDate)
                || !Objects.equals(previous.qualityLevel, row.qualityLevel)
                || previous.quantity.compareTo(row.quantity) != 0 || row.aqlSample == null) {
            require(fields.canView(kind.resource, "samplingLevel") && fields.canView(kind.resource, "qualityLevel")
                    && fields.canView(kind.resource, "sampleQuantity"));
            var rule = rule(row.quantity, row.samplingLevel, row.qualityLevel, row.bizDate);
            row.aqlSample = rule.aqlSample();
            row.aqlAc = rule.aqlAc();
            row.aqlRe = rule.aqlRe();
        }
        check(row.sampleQuantity != null && row.sampleQuantity.compareTo(BigDecimal.valueOf(row.aqlSample)) == 0,
                "实抽数量须与 AQL 规则的应抽数量一致");
        check(row.rejected != null && row.rejected.stripTrailingZeros().scale() <= 0, "AQL 不合格数须为整数");
        verifySnapshot(row);
    }

    /** 接收与拒收依据不合格品数量判定，不重复累计同一件上的多个缺陷。 */
    static String result(SupplyRecord row) {
        if (!validSnapshot(row)) return null;
        return row.rejected.compareTo(BigDecimal.valueOf(row.aqlAc)) <= 0 ? "接收" : "拒收";
    }

    /** 取已授权检验集合 -> 批量读取逐卷实测 -> 仅返回匹数，不携带卷号或实测数值。 */
    Map<Long, Integer> inspectedRolls(List<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        // 复用原明细类型映射，同一检验仅有一份逐卷明细。
        return dao.selectList(Wrappers.lambdaQuery(InspectionDetailEntity.class)
                        .select(InspectionDetailEntity::getInspectionId, InspectionDetailEntity::getRolls)
                        .in(InspectionDetailEntity::getInspectionId, ids))
                .stream().collect(Collectors.toMap(InspectionDetailEntity::getInspectionId, detail -> detail.getRolls().size()));
    }

    /** 只在已授权主单范围内读取，供提交与审核复用同一份卷疵明细。 */
    InspectionDetailEntity find(Long id) {
        return dao.selectOne(Wrappers.lambdaQuery(InspectionDetailEntity.class)
                .eq(InspectionDetailEntity::getInspectionId, id));
    }

    /** 明细仅随有权的单据详情返回，隐藏字段不作为 JSON 字符串的旁路输出。 */
    void project(SupplyKind kind, SupplyRecord row, Map<String,Object> out) {
        boolean rolls = kind == SupplyKind.FabricQuality && fields.canView(kind.resource, "rolls");
        boolean flaws = fields.canView(kind.resource, "flaws");
        boolean tests = readable(kind, "tests");
        if (!rolls && !flaws && !tests) return;
        var detail = find(row.id);
        if (detail == null) return;
        if (rolls) out.put("rolls", visible(kind, fill(kind, row.id, "rolls", detail.getRolls())));
        if (flaws) out.put("flaws", visible(kind, fill(kind, row.id, "flaws", detail.getFlaws())));
        if (tests) out.put("tests", visible(kind, fill(kind, row.id, "tests", detail.getTests())));
    }

    /** 工作簿只装配已授权的目标组。历史无行键数据允许在原单补录，禁止按位置导入。 */
    void fillWorkbook(SupplyKind kind, InspectionWorkbookVO book, String section) {
        require(DetailColumn.sections(kind.resource).containsKey(section) && readable(kind, section));
        var detail = find(book.getId());
        check(detail != null, "请先保存检验明细");
        switch (section) {
            case "rolls" -> book.setRolls(fill(kind, book.getId(), section, detail.getRolls()));
            case "flaws" -> book.setFlaws(fill(kind, book.getId(), section, detail.getFlaws()));
            case "tests" -> {
                // 工作簿会输出项目名称及行标识，来源撤权后禁止绕过原单读取。
                require(canReadTests(kind, detail.getTests()));
                // 沿用原组的动态列与稳定行键。
                book.setTests(fill(kind, book.getId(), section, detail.getTests()));
            }
            default -> throw new BusinessException(UserErrorCode.PARAM_ERROR, "不支持的检验明细");
        }
    }

    private <T extends Line> List<T> fill(SupplyKind kind, Long parent, String group, List<T> rows) {
        var keyed = rows.stream().filter(item -> item.getId() != null).toList();
        if (!keyed.isEmpty()) design.fillRows(kind.resource, parent, group, keyed, Line::getId);
        return rows;
    }

    /** 外发使用已授权的逐行结构，未保存稳定键的历史明细不能按行外发。 */
    void prepareSnapshot(Map<String, Object> output, Set<String> paths) {
        for (var group : List.of("rolls", "flaws", "tests")) {
            if (paths.stream().noneMatch(path -> path.equals(group) || path.startsWith(group + "."))) continue;
            try {
                var rows = json.readTree((String) output.getOrDefault(group, "[]"));
                for (var item : rows) {
                    require(item.hasNonNull("id"));
                    // 文件引用走主单已复核的附件通道，明细不外发文件主键串。
                    if (item instanceof com.fasterxml.jackson.databind.node.ObjectNode line) {
                        // 项目标识与版本只供下游保存复核，模板不对外发送这些关联凭据。
                        line.remove(List.of("flawImages", "criterionId", "criterionVersion"));
                    }
                }
                output.put(group, json.convertValue(rows, List.class));
            } catch (JsonProcessingException ex) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "检验明细无法用于外发");
            }
        }
    }

    private String visible(SupplyKind kind, List<? extends Line> rows) {
        var filtered = new ArrayList<Map<String,Object>>();
        boolean canJudge = !rows.isEmpty() && rows.getFirst() instanceof LabTest && readable(kind, "testResult");
        for (var row : rows) {
            var safe = new LinkedHashMap<String,Object>();
            // 已撤销项目来源权限时保留占位，防止旧表单把未展示的行当作可覆盖的空明细。
            if (row instanceof LabTest test && test.getCriterionId() != null && !canReadCriterion(kind)) {
                filtered.add(safe);
                continue;
            }
            json.valueToTree(row).fields().forEachRemaining(field -> {
                // 关联键与版本共用理化项目和来源授权，不能作为独立的实测字段。
                if ("id".equals(field.getKey()) || criterionKey(field.getKey())) return;
                if (readable(kind, field.getKey()) && !field.getValue().isNull()) {
                    safe.put(field.getKey(), field.getValue().asText());
                }
            });
            // 字符串明细保持行内所有普通值为字符串，版本零同样回传。
            if (row instanceof LabTest test && test.getCriterionId() != null) {
                safe.put("criterionId", test.getCriterionId().toString());
                safe.put("criterionVersion", test.getCriterionVersion().toString());
            }
            if (row.getId() != null) {
                safe.put("id", row.getId().toString());
                if (row.getRowExtensions() != null) safe.put("rowExtensions", row.getRowExtensions());
            }
            // 判定与实测和上下限同时授权，不能通过推导判定探测被隐藏的标准。
            if (canJudge && row instanceof LabTest item && (graded(item) ? levelsVisible(kind) : numericVisible(kind))) {
                safe.put("testResult", passes(item) ? "合格" : "不合格");
            }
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
                && (old.getTests().isEmpty() || values.containsKey("tests"))
                && (old.getFlaws().isEmpty() || values.containsKey("flaws")), "切换来源请同时重填或清空原检验明细");
    }

    /** Webhook 对整组字符串的引用不可发出被裁剪的半份数据。 */
    void checkSnapshot(SupplyKind kind, Set<String> paths) {
        if (paths.contains("rolls")) {
            require(kind == SupplyKind.FabricQuality && List.of("rolls", "rollNo", "rollQuantity", "rollRejected",
                    "dyeLot", "shade", "deltaE", "supplierUnit", "rollRate", "rateMode", "inputUnit", "supplierMeasured",
                    "inspectionLevel", "colorLight", "edgeDifference", "endDifference", "skew", "handFeel")
                    .stream().allMatch(key -> readable(kind, key)));
        }
        for (var group : List.of("rolls", "flaws", "tests")) {
            if (paths.stream().anyMatch(path -> path.startsWith(group + "."))) {
                require(DetailColumn.sections(kind.resource).containsKey(group) && readable(kind, group));
            }
        }
        if (paths.contains("tests")) {
            require(readable(kind, "tests") && readable(kind, "testName") && readable(kind, "testUnit")
                    && resultVisible(kind));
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
                    .without(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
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
                    if (!"id".equals(field.getKey()) && !criterionKey(field.getKey()) && !field.getValue().isNull()
                            && !field.getValue().asText().isEmpty()) keys.add(field.getKey());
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
        boolean tests = values.containsKey("tests");
        if (create && !rolls && !flaws && !tests) return;
        var detail = create ? null : find(row.id);
        if (detail == null) {
            if (!rolls && !flaws && !tests) return;
            detail = new InspectionDetailEntity();
            detail.setInspectionId(row.id);
            detail.setVersion(0);
            detail.setDeleted(false);
        }
        var originalRolls = detail.getRolls();
        var originalFlaws = detail.getFlaws();
        if (rolls) {
            require(kind == SupplyKind.FabricQuality);
            var rows = replace(kind, create, originalRolls, values.get("rolls"), Roll.class);
            detail.setRolls(mergeRolls(detail.getRolls(), rows, values.get("rolls")));
        }
        if (flaws) detail.setFlaws(replace(kind, create, detail.getFlaws(), values.get("flaws"), Flaw.class));
        var original = detail.getTests();
        if (tests) {
            // 包括移除在内的整组替换不能利用来源撤权删除被隐藏的原行。
            require(canReadTests(kind, original));
            // 先完成明细的旧、新非空列授权，再按稳定行键核对来源。
            var incoming = replace(kind, create, original, values.get("tests"), LabTest.class);
            preserveCriteria(original, incoming);
            detail.setTests(incoming);
        }
        // 在保存动态列前核验主项目和子级别，草稿更换送检来源也不能跳过。
        verifyCriteria(kind, detail.getTests());
        validate(row, detail, detail.getRolls().isEmpty() ? null : sourceRoll.get());
        if (rolls) saveRows(kind, row.id, "rolls", originalRolls, detail.getRolls(), create);
        if (flaws) saveRows(kind, row.id, "flaws", originalFlaws, detail.getFlaws(), create);
        if (tests) saveRows(kind, row.id, "tests", original, detail.getTests(), create);
        if (!rolls && !flaws && !tests) return;
        if (detail.getId() == null && detail.getRolls().isEmpty() && detail.getFlaws().isEmpty()
                && detail.getTests().isEmpty()) return;
        // 更新时使用本次事务的审计时间。
        detail.setUpdateTime(null);
        int count = detail.getId() == null ? dao.insert(detail) : dao.updateById(detail);
        check(count == 1, "检验明细已变化，请刷新重试");
    }

    /** 旧客户端的三列卷记录在同一卷号保留原缸号及色差。显式空值才清除。 */
    private List<Roll> mergeRolls(List<Roll> original, List<Roll> rows, String raw) {
        if (original.isEmpty() || rows.isEmpty()) return rows;
        var byNumber = original.stream().collect(Collectors.toMap(row -> row.getRollNo().strip(), row -> row));
        try {
            var submitted = json.readTree(raw);
            for (int i = 0; i < rows.size(); i++) {
                var row = rows.get(i);
                var prior = blank(row.getRollNo()) ? null : byNumber.get(row.getRollNo().strip());
                if (prior == null || row.getId() != null && !row.getId().equals(prior.getId())) continue;
                var values = submitted.path(i);
                if (!values.has("dyeLot")) row.setDyeLot(prior.getDyeLot());
                if (!values.has("shade")) row.setShade(prior.getShade());
                if (!values.has("deltaE")) row.setDeltaE(prior.getDeltaE());
                if (!values.has("supplierUnit")) row.setSupplierUnit(prior.getSupplierUnit());
                if (!values.has("rollRate")) row.setRollRate(prior.getRollRate());
                if (!values.has("rateMode")) row.setRateMode(prior.getRateMode());
                if (!values.has("inputUnit")) row.setInputUnit(prior.getInputUnit());
                if (!values.has("supplierMeasured")) row.setSupplierMeasured(prior.getSupplierMeasured());
                if (!values.has("inspectionLevel")) row.setInspectionLevel(prior.getInspectionLevel());
                if (!values.has("colorLight")) row.setColorLight(prior.getColorLight());
                if (!values.has("edgeDifference")) row.setEdgeDifference(prior.getEdgeDifference());
                if (!values.has("endDifference")) row.setEndDifference(prior.getEndDifference());
                if (!values.has("skew")) row.setSkew(prior.getSkew());
                if (!values.has("handFeel")) row.setHandFeel(prior.getHandFeel());
                // 仅兼容没有行键和动态字段的旧客户端。同一卷号有唯一约束，不按位置推测疵点身份。
                if (!values.has("id") && !values.has("rowExtensions")) row.setId(prior.getId());
            }
            return rows;
        } catch (JsonProcessingException ex) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "逐卷明细格式无效");
        }
    }

    /** 原键只可属于该检验单且不得重复。新行分配稳定行键，同步授权的增量并清理已删除的行值。 */
    private <T extends Line> void saveRows(SupplyKind kind, Long parent, String group, List<T> original,
                                            List<T> rows, boolean create) {
        var owned = original.stream().map(Line::getId).filter(Objects::nonNull).collect(Collectors.toSet());
        var oldKeys = rows.stream().map(Line::getId).toList();
        for (var item : rows) {
            if (item.getId() == null) item.setId(ids.nextLongId());
            else check(owned.remove(item.getId()), "检验明细不属于当前单据分组或行键重复，请刷新重试");
        }
        design.saveRows(kind.resource, parent, group, rows, oldKeys, rows.stream().map(Line::getId).toList(), create);
    }

    /** 实抽口径统一。缺陷图片须同时存在于本单经文件管理校验的图片清单中。 */
    static void validate(SupplyRecord row, InspectionDetailEntity detail, String sourceRoll) {
        var rolls = detail.getRolls();
        var flaws = detail.getFlaws();
        if (rolls.isEmpty() && flaws.isEmpty() && detail.getTests().isEmpty()) return;
        check(!InspectionType.EXEMPT.equalsValue(row.inspectionType), "免检单不能填写逐卷实测、理化项目或缺陷");
        validateTests(detail.getTests());
        Set<String> numbers = new HashSet<>();
        BigDecimal measured = BigDecimal.ZERO;
        BigDecimal rejected = BigDecimal.ZERO;
        for (Roll roll : rolls) {
            check(!blank(roll.getRollNo()) && roll.getRollNo().length() <= 64 && numbers.add(roll.getRollNo().strip()),
                    "卷号必填、不超过 64 字且不能重复");
            check((roll.getDyeLot() == null || roll.getDyeLot().length() <= 64)
                    && (roll.getShade() == null || roll.getShade().length() <= 64), "缸号和色组不能超过 64 字");
            check(!blank(roll.getDyeLot()) || blank(roll.getShade()) && blank(roll.getDeltaE()), "填写色组或色差值时须指定缸号");
            if (!blank(roll.getDeltaE())) quantity(roll.getDeltaE(), true);
            var qty = quantity(roll.getRollQuantity(), false);
            validateRoll(roll, qty);
            var bad = quantity(roll.getRollRejected(), true);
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
            check(!blank(flaw.getFlawName()) && flaw.getFlawName().length() <= 64, "缺陷名称必填且不能超过 64 字");
            check(blank(flaw.getFlawPosition()) || flaw.getFlawPosition().length() <= 100, "缺陷位置不能超过 100 字");
            check(blank(flaw.getFlawPoints()) || flaw.getFlawPoints().matches("[0-4]"), "缺陷扣分仅限 0～4 的整数");
            check(numbers.isEmpty() ? blank(flaw.getFlawRollNo()) : !blank(flaw.getFlawRollNo())
                    && numbers.contains(flaw.getFlawRollNo().strip()), "缺陷须关联本单已登记的卷号");
            quantity(flaw.getFlawQuantity(), false);
            check(files.containsAll(imageIds(flaw.getFlawImages())), "请先将缺陷图片加入本单图片清单");
        }
    }

    /** 锁定主单后按保存的明细复核，提交、审核不采信客户端补丁。 */
    void verifySaved(SupplyRecord row, Supplier<String> sourceRoll) {
        // 未登记额外理化或疵点明细的抽检单也要复核主单档位。
        if (SupplyKind.AccessoryQuality.name().equals(row.kind)) verifySnapshot(row);
        var detail = find(row.id);
        if (detail == null) return;
        // 提交与审核按锁定主单的类型复核绑定行；旧手工行不反查同名参数。
        if (detail.getTests().stream().anyMatch(test -> test.getCriterionId() != null)) {
            verifyCriteria(SupplyKind.valueOf(row.kind), detail.getTests());
        }
        // 与草稿沿用相同的实测范围和卷号校验。
        validate(row, detail, detail.getRolls().isEmpty() ? null : sourceRoll.get());
    }

    /** 判断项目引用元数据 -> 仅在单独的项目授权校验中读取。 */
    private static boolean criterionKey(String key) {
        // 保留理化明细既有授权目录，来源键和版本随项目名控制。
        return "criterionId".equals(key) || "criterionVersion".equals(key);
    }

    /** 检查检验单与项目名称 -> 复查来源操作、名称、类别、状态和级别权限。 */
    private boolean canReadCriterion(SupplyKind kind) {
        // 两类检验共用参数，但不共用明细权限。
        return readable(kind, "tests") && readable(kind, "testName") && criteria.canSelectItems();
    }

    /** 手工记录按原授权读取 -> 含引用时额外检查来源。 */
    private boolean canReadTests(SupplyKind kind, List<LabTest> rows) {
        // 不根据名称推断历史记录的来源。
        return rows.stream().noneMatch(row -> row.getCriterionId() != null) || canReadCriterion(kind);
    }

    /** 按已有行键恢复未传的关联 -> 拒绝直接改绑或升级，须移除后重新选用。 */
    private static void preserveCriteria(List<LabTest> original, List<LabTest> rows) {
        // 旧无键行不参与匹配，行的归属和重复仍由 saveRows 统一核对。
        var owned = original.stream().filter(test -> test.getId() != null)
                .collect(Collectors.toMap(Line::getId, test -> test));
        for (var row : rows) {
            // 仅已绑定的原行需要防止降级为手工项目。
            var prior = owned.get(row.getId());
            if (prior == null || prior.getCriterionId() == null) continue;
            if (row.getCriterionId() == null && row.getCriterionVersion() == null) {
                // 旧客户端提交实测值时仍按原版本复核，禁止移除来源后改写标准。
                row.setCriterionId(prior.getCriterionId());
                row.setCriterionVersion(prior.getCriterionVersion());
            }
            // 不把一项的动态列与实测历史直接转给另一版本。
            check(Objects.equals(row.getCriterionId(), prior.getCriterionId())
                    && Objects.equals(row.getCriterionVersion(), prior.getCriterionVersion()), "检验项目已变更，请移除后重新选用");
        }
    }

    /** 收集唯一引用 -> 批量锁定项目和级别 -> 核对名称、值域和合格项。手工行只参与原实测校验。 */
    private void verifyCriteria(SupplyKind kind, List<LabTest> rows) {
        // 每个来源项目在同一单中只允许选用一次。
        var versions = new TreeMap<Long, Integer>();
        for (var row : rows) {
            // 兼容无关联的手工行和旧单据。
            if (row.getCriterionId() == null && row.getCriterionVersion() == null) continue;
            // 拒绝未配对的主键和版本、非法值与重复选用。
            check(row.getCriterionId() != null && row.getCriterionId() > 0 && row.getCriterionVersion() != null
                    && row.getCriterionVersion() >= 0 && versions.putIfAbsent(row.getCriterionId(), row.getCriterionVersion()) == null,
                    "检验项目重复或缺少版本，请重新选择");
        }
        if (versions.isEmpty()) return;
        // 先锁定所有上级，避免级别在同一业务事务中被并发加入。
        require(canReadCriterion(kind));
        var names = criteria.verifyItems(versions);
        // 启用级别有独立版本，子项变化不一定带动项目版本变化。
        var domains = criteria.verifyLevels(versions.keySet());
        for (var row : rows) {
            if (row.getCriterionId() == null) continue;
            // 直接传入其他项目名不能更换或冒用已选参数。
            check(Objects.equals(row.getTestName(), names.get(row.getCriterionId())), "检验项目名称已变化，请重新选用");
            // 未配置级别的来源只适用于数值实测。
            var domain = domains.getOrDefault(row.getCriterionId(), List.of());
            if (domain.isEmpty()) {
                check(!graded(row), "所选检验项目没有启用级别，请按数值录入");
                continue;
            }
            // 值域顺序受参数顺序查看权影响，按成员精确比较，不允许新增、删除或改变合格标志。
            require(levelsVisible(kind));
            check(levels(row.getLevelValues()).equals(domain.stream().map(QualityCriterionEntity::getName).collect(Collectors.toSet()))
                    && levels(row.getLevelAccepted()).equals(domain.stream().filter(level -> Boolean.TRUE.equals(level.getAccepted()))
                    .map(QualityCriterionEntity::getName).collect(Collectors.toSet())), "检验项目级别或合格范围已变化，请重新选用");
        }
    }

    /** 换算率和方向保留送检时的实测依据。旧衣智方向 0 为供应商量乘换算率，1 为除。 */
    private static void validateRoll(Roll roll, BigDecimal qty) {
        for (String observation : new String[]{roll.getInspectionLevel(), roll.getColorLight(), roll.getEdgeDifference(),
                roll.getEndDifference(), roll.getSkew(), roll.getHandFeel()}) {
            check(observation == null || observation.length() <= 64, "逐卷等级和外观实测各限 64 字");
        }
        if (blank(roll.getSupplierUnit()) && blank(roll.getRollRate()) && blank(roll.getRateMode())
                && blank(roll.getInputUnit()) && blank(roll.getSupplierMeasured())) return;
        check(!blank(roll.getSupplierUnit()) && roll.getSupplierUnit().length() <= 20, "请填写供应商单位，最多 20 字");
        check("0".equals(roll.getRateMode()) || "1".equals(roll.getRateMode()), "请选择供应商单位换算方向");
        boolean supplier = "SUPPLIER".equals(roll.getInputUnit());
        check(supplier || "MATERIAL".equals(roll.getInputUnit()), "请选择实检录入单位");
        var rate = quantity(roll.getRollRate(), false);
        var measured = quantity(roll.getSupplierMeasured(), false);
        var input = supplier ? measured : qty;
        boolean multiply = supplier == "0".equals(roll.getRateMode());
        var expected = multiply ? input.multiply(rate).setScale(4, RoundingMode.HALF_UP)
                : input.divide(rate, 4, RoundingMode.HALF_UP);
        check(expected.compareTo(supplier ? qty : measured) == 0, "逐卷双单位实检量换算不符，请核对换算率及方向");
    }

    /** 校验项目唯一性、数值有效性和合格区间，允许负数及单侧限值。 */
    private static void validateTests(List<LabTest> items) {
        Set<String> names = new HashSet<>();
        for (LabTest item : items) {
            check(!blank(item.getTestName()) && item.getTestName().length() <= 64 && names.add(item.getTestName().strip()),
                    "理化项目必填、不超过 64 字且不能重复");
            check(item.getTestUnit() == null || item.getTestUnit().length() <= 20, "理化单位不能超过 20 字");
            if (graded(item)) {
                check(blank(item.getTestMin()) && blank(item.getTestMax()) && blank(item.getTestValue()),
                        "同一理化项目只能使用数值或级别判定");
                var levels = levels(item.getLevelValues());
                check(levels.containsAll(levels(item.getLevelAccepted())) && levels.contains(item.getLevelActual()),
                        "合格级别和实测级别必须取自本项目的级别值域");
                continue;
            }
            check(!blank(item.getTestMin()) || !blank(item.getTestMax()), "理化项目至少填写一个限值");
            measurement(item.getTestValue());
            var min = blank(item.getTestMin()) ? null : measurement(item.getTestMin());
            var max = blank(item.getTestMax()) ? null : measurement(item.getTestMax());
            check(min == null || max == null || min.compareTo(max) <= 0, "理化下限不能大于上限");
        }
    }

    private static boolean graded(LabTest item) {
        return !blank(item.getLevelValues()) || !blank(item.getLevelAccepted()) || !blank(item.getLevelActual());
    }

    /** 级别仅作精确成员判定，不按文字大小推断优先级。 */
    private static Set<String> levels(String raw) {
        check(!blank(raw) && raw.length() <= 300, "请填写级别值域和合格级别，最多 300 字");
        var result = new HashSet<String>();
        for (var level : raw.split("[,，]", -1)) {
            check(!level.isBlank() && level.strip().length() <= 32 && result.add(level.strip()) && result.size() <= 20,
                    "每项最多 20 个不重复的级别，每级 1 至 32 字");
        }
        return result;
    }

    /** 理化值保留符号，拒绝科学计数法和超出业务精度的输入。 */
    private static BigDecimal measurement(String value) {
        check(!blank(value) && value.matches("-?[0-9]{1,14}([.][0-9]{1,10})?"), "理化值最多 14 位整数、10 位小数");
        return new BigDecimal(value);
    }

    /** 实测落在闭区间内即合格，不改变检验单的不良数或库存。 */
    static boolean passes(LabTest item) {
        if (graded(item)) return levels(item.getLevelAccepted()).contains(item.getLevelActual());
        var value = measurement(item.getTestValue());
        return (blank(item.getTestMin()) || value.compareTo(measurement(item.getTestMin())) >= 0)
                && (blank(item.getTestMax()) || value.compareTo(measurement(item.getTestMax())) <= 0);
    }

    private boolean resultVisible(SupplyKind kind) {
        return numericVisible(kind) && levelsVisible(kind) && readable(kind, "testResult");
    }

    private boolean numericVisible(SupplyKind kind) {
        return readable(kind, "testMin") && readable(kind, "testMax") && readable(kind, "testValue");
    }

    private boolean levelsVisible(SupplyKind kind) {
        return readable(kind, "levelValues") && readable(kind, "levelAccepted") && readable(kind, "levelActual");
    }

    /** 仅汇总已复核范围和字段的已审单据。明细按父单批量读取，不查询无权限的组。 */
    List<InspectionStatisticsVO> statistics(SupplyKind kind, List<SupplyRecord> records) {
        if (records.isEmpty()) return List.of();
        boolean lots = kind == SupplyKind.FabricQuality && readable(kind, "rolls") && readable(kind, "dyeLot");
        boolean tests = readable(kind, "tests") && readable(kind, "testName");
        boolean results = tests && resultVisible(kind);
        Map<Long, InspectionDetailEntity> details = Map.of();
        if (lots || tests) {
            var query = Wrappers.lambdaQuery(InspectionDetailEntity.class)
                    .select(InspectionDetailEntity.class, field -> "inspection_id".equals(field.getColumn())
                            || lots && "rolls".equals(field.getColumn()) || tests && "tests".equals(field.getColumn()))
                    .in(InspectionDetailEntity::getInspectionId, records.stream().map(r -> r.id).toList());
            details = dao.selectList(query).stream().collect(Collectors.toMap(InspectionDetailEntity::getInspectionId, d -> d));
        }
        // 以单为批，不混加不同计量单位。缸号只在同单内去重。
        var days = new TreeMap<LocalDate, List<SupplyRecord>>(Comparator.reverseOrder());
        for (var row : records) days.computeIfAbsent(row.bizDate, ignored -> new ArrayList<>()).add(row);
        List<InspectionStatisticsVO> output = new ArrayList<>();
        for (var day : days.entrySet()) {
            // 隐藏受限来源涉及的当日项目统计，不误报缺失行等于零。
            boolean showTests = tests;
            int failed = 0, exempt = 0, dyeLots = 0, tested = 0, rejected = 0;
            for (var row : day.getValue()) {
                if (InspectionType.EXEMPT.equalsValue(row.inspectionType)) exempt++;
                else if (row.rejected.signum() > 0) failed++;
                var detail = details.get(row.id);
                if (detail == null) continue;
                if (lots) dyeLots += (int) detail.getRolls().stream().map(Roll::getDyeLot)
                        .filter(value -> !blank(value)).map(String::strip).distinct().count();
                if (showTests) showTests = canReadTests(kind, detail.getTests());
                if (showTests) tested += detail.getTests().size();
                if (showTests && results) rejected += (int) detail.getTests().stream().filter(item -> !passes(item)).count();
            }
            output.add(new InspectionStatisticsVO(day.getKey().toString(), day.getValue().size(), failed, exempt,
                    lots ? dyeLots : null, showTests ? tested : null, showTests && results ? rejected : null));
        }
        return output;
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

package com.diluxue.diplus.boot.module.business.cost.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cost.dao.MpsCostClosureDao;
import com.diluxue.diplus.boot.module.business.cost.domain.bo.CostClosureBO;
import com.diluxue.diplus.boot.module.business.cost.domain.dto.MpsCostClosureDTO;
import com.diluxue.diplus.boot.module.business.cost.domain.entity.MpsCostClosureEntity;
import com.diluxue.diplus.boot.module.business.cost.domain.vo.MpsCostClosureVO;
import com.diluxue.diplus.boot.module.business.cost.domain.vo.MpsCostVO;
import com.diluxue.diplus.boot.module.business.cost.share.service.CostShareService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 在原确认成本上独立采集分摊，按制单锁串行办理核算结案和解结。
 * 归集与制单结案分开处理，不覆盖已确认成本、分摊、库存、工资和凭证。
 * @author DiPlus
 * @since 2027/01/01
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MpsCostClosureService {
    /** 原单及明细的权限由各自领域复核。 */
    private static final String RESOURCE = "mpsCostClosure";
    private final MpsCostService costs;
    private final CostShareService shares;
    private final MpsCostClosureDao events;
    private final FieldAccess fields;

    /** 每次成功办理追加一个事件，持久化值与动作一一对应。 */
    public enum Action {
        /** 初次采集、重新采集。 */
        COLLECTED("aggregate"),
        /** 冻结本次采集。 */
        CLOSED("close"),
        /** 保留原结案结果并解除反向限制。 */
        REOPENED("reopen");

        /** 专用菜单权限后缀。 */
        final String permission;

        Action(String permission) {
            this.permission = permission;
        }
    }

    /** 固定失败提示，不把分摊金额、单据和工资来源带入异常。 */
    private static void check(boolean ok, String message) {
        if (!ok) throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }

    /** 归集与制单核算的入口、字段及应用权限必须同时满足。 */
    private void authorize(String action) {
        RequestUtil.verifyCurrentSession();
        RequestUtil.requireOpenRoute("GET /openapi/mps/cost/{id}");
        if (!MpsCostService.allowed("mps:cost:query") || !MpsCostService.allowed("mps:cost:allocation")
                || !MpsCostService.allowed("mps:cost:" + action) || !MpsCostService.allowed("cost:share:query")
                || !List.of("state", "allocated", "totalAmount", "unitCost", "sources").stream()
                .allMatch(key -> fields.canView(RESOURCE, key))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对核算和分摊的动作、字段及记录权限");
        }
    }

    /** 归集依据的顺序由单据主键确定，签名只用于确认实际复核的这一版。 */
    static String fingerprint(CostClosureBO result) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(result.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("无法核对归集依据", ex);
        }
    }

    /** 同一制单和确认修订的事件在联合索引内按序读取。 */
    private MpsCostClosureEntity latest(MpsCostVO basis) {
        return events.selectOne(Wrappers.lambdaQuery(MpsCostClosureEntity.class)
                .eq(MpsCostClosureEntity::getMpsId, basis.getId())
                .eq(MpsCostClosureEntity::getRevision, basis.getRevision())
                .orderByDesc(MpsCostClosureEntity::getSeq).last("LIMIT 1"));
    }

    /** 判定末次事件状态，未采集时没有事件。 */
    private static boolean state(MpsCostClosureEntity last, Action action) {
        return last != null && action.name().equals(last.getState());
    }

    /** 正向只取原确认版。已结案的预览和解结即使实际成本变化也只看冻结值。 */
    private CostClosureBO result(MpsCostVO basis, MpsCostClosureEntity last) {
        if (state(last, Action.CLOSED)) {
            verifyHistory(basis, last);
            return last.getResult();
        }
        check(Boolean.FALSE.equals(basis.getChanged()), "实际成本来源已变化，请先核对原确认及有效分摊");
        var items = shares.collectForCost(basis.getId(), basis.getRevision(), basis.getTotalQuantity(), basis.getTotalAmount());
        return new CostClosureBO(basis.getTotalQuantity(), basis.getTotalAmount(), items);
    }

    /** 冻结依据与原确认一致方可展示，原分摊和工资仍要按当前权限核验。 */
    private void verifyHistory(MpsCostVO basis, MpsCostClosureEntity row) {
        var saved = row.getResult();
        shares.verifyCostCollection(basis.getId(), basis.getRevision(), saved);
        check(row.getFingerprint().equals(fingerprint(saved)) && basis.getTotalAmount().equals(saved.baseAmount())
                && basis.getTotalQuantity().equals(saved.quantity()), "归集记录与原确认修订不符");
    }

    /** 原核算保留十进制精度，各轮取本制单分得金额相加，最终单价除一次并保留八位。 */
    static MpsCostClosureVO project(MpsCostVO basis, CostClosureBO result) {
        var quantity = new BigDecimal(result.quantity());
        check(quantity.signum() > 0, "原核算件数无效");
        var allocated = BigDecimal.ZERO;
        var sources = new ArrayList<MpsCostClosureVO.Source>();
        for (var item : result.sources()) {
            var row = new MpsCostClosureVO.Source();
            row.setNumber(item.number());
            row.setDate(item.date());
            row.setStatus(item.status());
            row.setAllocated(item.allocated());
            sources.add(row);
            allocated = allocated.add(new BigDecimal(item.allocated()));
        }
        var total = new BigDecimal(result.baseAmount()).add(allocated);
        var target = new MpsCostClosureVO();
        target.setId(basis.getId());
        target.setRevision(basis.getRevision());
        target.setNumber(basis.getNumber());
        target.setTotalQuantity(result.quantity());
        target.setBaseAmount(result.baseAmount());
        target.setAllocated(allocated.stripTrailingZeros().toPlainString());
        target.setTotalAmount(total.stripTrailingZeros().toPlainString());
        target.setUnitCost(total.divide(quantity, 8, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString());
        target.setSources(List.copyOf(sources));
        return target;
    }

    /** 只回放本次办理值，不向无权用户展示说明或时间。 */
    private void fill(MpsCostClosureVO target, MpsCostClosureEntity row) {
        target.setState(row == null ? "PENDING" : row.getState());
        target.setSeq(row == null ? 0 : row.getSeq());
        if (row == null) return;
        if (fields.canView(RESOURCE, "reason")) target.setReason(row.getReason());
        if (fields.canView(RESOURCE, "operationTime")) target.setOperationTime(row.getCreateTime());
    }

    /**
     * 预览待采集依据或当前已结案的冻结值，读操作不产生归集事件。
     * @param id 制单
     * @return 带提交所需版本的归集预览
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public MpsCostClosureVO queryAllocations(Long id) {
        authorize("allocation");
        var basis = costs.closureBasis(id, false, null);
        var last = latest(basis);
        var data = result(basis, last);
        var target = project(basis, data);
        fill(target, last);
        target.setVersion(basis.getVersion());
        target.setFingerprint(fingerprint(data));
        target.setCurrent(state(last, Action.COLLECTED) && last.getFingerprint().equals(target.getFingerprint()));
        RequestUtil.verifyCurrentSession();
        return target;
    }

    /**
     * 按确认修订及归集序号回放所有办理记录，原确认撤销后仍须能核实原始授权。
     * @param id 制单
     * @return 从最新到最早的已办理状态，不包含可提交标记
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<MpsCostClosureVO> queryHistory(Long id) {
        authorize("history");
        RequestUtil.requireOpenRoute("GET /openapi/mps/cost/{id}/history");
        // 即使没有办理记录也要先核实当前制单访问范围。
        costs.requireClosureScope(id, false);
        shares.requireCollection();
        var rows = events.selectList(Wrappers.lambdaQuery(MpsCostClosureEntity.class)
                .eq(MpsCostClosureEntity::getMpsId, id)
                .orderByDesc(MpsCostClosureEntity::getRevision, MpsCostClosureEntity::getSeq));
        var versions = new HashMap<Integer, MpsCostVO>();
        var history = new ArrayList<MpsCostClosureVO>();
        for (var event : rows) {
            var basis = versions.computeIfAbsent(event.getRevision(), revision -> costs.closureBasis(id, false, revision));
            verifyHistory(basis, event);
            var item = project(basis, event.getResult());
            fill(item, event);
            history.add(item);
        }
        RequestUtil.verifyCurrentSession();
        return List.copyOf(history);
    }

    /** 锁定制单后拒绝旧版本、跨修订、跳序及跨状态操作。 */
    static void validate(MpsCostClosureDTO input, Action action, MpsCostVO basis, MpsCostClosureEntity last) {
        check(Objects.equals(input.getId(), basis.getId()) && Objects.equals(input.getVersion(), basis.getVersion())
                && Objects.equals(input.getRevision(), basis.getRevision())
                && Objects.equals(input.getSeq(), last == null ? 0 : last.getSeq()), "制单、确认修订或归集序号已变化，请刷新");
        switch (action) {
            case COLLECTED -> check(!state(last, Action.CLOSED), "成本已结案，请先解结");
            case CLOSED -> check(state(last, Action.COLLECTED), "请先采集分摊费用");
            case REOPENED -> check(state(last, Action.CLOSED), "当前核算尚未结案");
        }
    }

    /** 采集必须有新依据或已解结，结案和解结必须命中最后一份有效依据。 */
    static void validateFingerprint(MpsCostClosureDTO input, Action action, MpsCostClosureEntity last, String digest) {
        check(digest.equals(input.getFingerprint()), "归集依据已变化，请刷新后重新核对");
        if (action == Action.COLLECTED) {
            check(!state(last, Action.COLLECTED) || !digest.equals(last.getFingerprint()), "本次依据已采集，请勿重复办理");
        } else {
            check(last != null && digest.equals(last.getFingerprint()), "分摊依据已变化，请重新采集");
        }
    }

    /**
     * 复核动作及字段 -> 持制单锁复查版本及所有来源 -> 只追加一个事件 -> 再次核对会话。
     * @param input 预览版本及结案专用说明
     * @param action 来自独立的授权入口
     */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public void change(MpsCostClosureDTO input, Action action) {
        authorize(action.permission);
        String reason = null;
        if (action == Action.CLOSED) {
            fields.requireEdit(RESOURCE, "reason");
            if (!(input instanceof MpsCostClosureDTO.Close close) || !fields.canView(RESOURCE, "reason")) {
                throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对结案说明的查看与修改权限");
            }
            check(close.getReason() != null && !close.getReason().isBlank() && close.getReason().length() <= 300,
                    "请填写不超过300字的结案说明");
            reason = close.getReason().strip();
        }
        var basis = costs.closureBasis(input.getId(), true, null);
        var last = latest(basis);
        validate(input, action, basis, last);
        var data = result(basis, last);
        var digest = fingerprint(data);
        validateFingerprint(input, action, last, digest);
        var event = new MpsCostClosureEntity();
        event.setMpsId(basis.getId());
        event.setRevision(basis.getRevision());
        event.setSeq(Math.incrementExact(input.getSeq()));
        event.setState(action.name());
        event.setReason(reason);
        event.setResult(data);
        event.setFingerprint(digest);
        RequestUtil.verifyCurrentSession();
        check(events.insert(event) == 1, "归集记录写入失败");
        RequestUtil.verifyCurrentSession();
        log.info("制单核算归集 - 动作: {}, 修订: {}, 事件序号: {}", action, event.getRevision(), event.getSeq());
    }
}

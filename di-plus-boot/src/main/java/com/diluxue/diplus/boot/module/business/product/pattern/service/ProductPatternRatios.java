package com.diluxue.diplus.boot.module.business.product.pattern.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.business.product.pattern.dao.ProductPatternDao;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.dto.ProductPatternRatioDTO;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.entity.ProductPatternEntity;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.entity.ProductPatternRatioEntity;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.vo.ProductPatternRatioVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;
import org.springframework.beans.BeanUtils;

/**
 * 本次请求已授权的版单与本款尺码。只按原行主键关联，普通编辑和 Excel 导入共用同一批校验与保存。
 * @author Codex
 * @since 2027/01/01
 */
final class ProductPatternRatios {
    /** 单项最多十二位整数和四位小数。只接受文本十进制，不能通过浮点或指数隐式舍入。 */
    private static final Pattern NUMBER = Pattern.compile("[0-9]{1,12}(?:[.][0-9]{1,4})?");
    /** 一千行求和最多多三位，导入合计不读取本次未提交的原行。 */
    private static final Pattern TOTAL = Pattern.compile("[0-9]{1,15}(?:[.][0-9]{1,4})?");
    /** 持久化范围、状态、版次与并发版本来自这一份已核原单。 */
    final ProductPatternEntity pattern;
    /** 款码查询以已核准的款号而非外部输入为准。 */
    final ProductItemEntity item;
    /** 仅含当前款未删除的款码，保留款号维护顺序。 */
    final Map<Long, ProductItemSizeEntity> sizes = new LinkedHashMap<>();
    /** 本款编码映射只用于整批导入的精确匹配。 */
    final Map<String, ProductItemSizeEntity> codes = new LinkedHashMap<>();
    /** 行序取原款码顺序，不能由导入文件或前端筛选决定。 */
    private final Map<Long, Integer> positions = new LinkedHashMap<>();
    /** 编辑时包括已清除的同键历史，只能在用户明确重新填写时恢复。 */
    private final Map<Long, ProductPatternRatioEntity> stored = new LinkedHashMap<>();

    /**
     * 执行流程：检查版单与款号 -> 建立本款行键及编码索引 -> 拒绝失联和重复的有效系数。
     * @param pattern 已核原版单
     * @param item 对应款号
     * @param rows 本款未删除尺码
     * @param ratios 仅限当前版单的系数行
     */
    ProductPatternRatios(ProductPatternEntity pattern, ProductItemEntity item,
                         List<ProductItemSizeEntity> rows, List<ProductPatternRatioEntity> ratios) {
        // 编辑、导入及工作簿都不能将同名尺码从其他款号带入。
        verify(pattern != null && "PATTERN".equals(pattern.getKind()) && item != null && item.getId() != null
                && item.getId().equals(pattern.getItemId()), "版单和款号不匹配，请重新打开");
        this.pattern = pattern;
        this.item = item;
        // 授权来源须完整，没有可用款码时允许查看空表及配置动态列。
        for (var size : rows) {
            // 历史未登记版本、同键重复和跨款行均不能靠排序消除歧义。
            verify(size.getId() != null && item.getId().equals(size.getItemId()) && size.getVersion() != null
                    && size.getDisabledFlag() != null && size.getCode() != null && size.getName() != null
                    && !Boolean.TRUE.equals(size.getDeleted()) && sizes.putIfAbsent(size.getId(), size) == null
                    && codes.putIfAbsent(size.getCode(), size) == null, "本款尺码来源异常，请核对款号");
            // 在本次完整款码集合中从一开始计位，变动不能改写其他系数的原行序。
            positions.put(size.getId(), sizes.size());
        }
        // 清除后的历史行可对应不再使用的款码，不因此限制其他尺码。
        for (var row : ratios) {
            // 排除错版、重复、无版本和无主键数据，不能丢行后继续保存。
            verify(row.getId() != null && row.getVersion() != null && row.getDeleted() != null
                    && pattern.getId().equals(row.getPatternId()) && row.getItemSizeId() != null
                    && stored.putIfAbsent(row.getItemSizeId(), row) == null, "尺码比来源异常，请核对版单");
            if (row.getDeleted()) continue;
            // 原行身份和编码须同时一致，改名不回写原来登记的名称。
            var size = sizes.get(row.getItemSizeId());
            verify(size != null && size.getCode().equals(row.getSizeCode()) && row.getCoefficient() != null
                    && row.getCoefficient().signum() >= 0, "已存系数与本款尺码不一致，请先核对");
        }
    }

    /** 业务条件失败时整批退出，调用方事务负责回滚全部写入。 */
    private static void verify(boolean ok, String reason) {
        if (!ok) throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
    }

    /** 返回四位定点值。非法值保持空结果，由导入器按原行归集错误。 */
    static BigDecimal number(String text, boolean total) {
        // 单项与最多一千项之和分别按其可容纳的整数位数核验。
        if (text == null || !(total ? TOTAL : NUMBER).matcher(text).matches()) return null;
        return new BigDecimal(text).setScale(4);
    }

    /** 执行流程：按款码顺序补齐可填项 -> 只给有效已存行加载动态列 -> 按合计权限返回十进制文本。 */
    ProductPatternRatioVO view(PageDesignService design, boolean showTotal) {
        // 零是有效值，未填写的尺码保持空白。
        var total = BigDecimal.ZERO.setScale(4);
        // 全部展示行可包含未登记的款码，不提前为其创建行键。
        var visible = new ArrayList<ProductPatternRatioVO.Row>();
        // 动态列只查已经持久化的有效行。
        var active = new ArrayList<ProductPatternRatioVO.Row>();
        for (var size : sizes.values()) {
            // 停用且无历史系数的款码不提供新建入口。
            var saved = stored.get(size.getId());
            if (saved != null && saved.getDeleted()) saved = null;
            if (size.getDisabledFlag() && saved == null) continue;
            // 只有本款尺码键可定位待编辑的目标行。
            var line = new ProductPatternRatioVO.Row();
            line.setItemSizeId(size.getId());
            line.setItemSizeVersion(size.getVersion());
            line.setSizeCode(saved == null ? size.getCode() : saved.getSizeCode());
            line.setSizeName(saved == null ? size.getName() : saved.getSizeName());
            line.setDisabled(size.getDisabledFlag());
            if (saved != null) {
                // 原名称和编码不跟随款号改名，合计不包含已清除的值。
                line.setId(saved.getId());
                line.setCoefficient(saved.getCoefficient().toPlainString());
                total = total.add(saved.getCoefficient());
                active.add(line);
            }
            visible.add(line);
        }
        // 按公司分组、当前人员和具体行键过滤扩展信息。
        design.fillRows("productPattern", pattern.getId(), "sizeRatios", active, ProductPatternRatioVO.Row::getId);
        // 主单和款号版次都参与下次写入，未授权合计不投影。
        return new ProductPatternRatioVO(pattern.getId(), pattern.getVersion(), item.getId(), item.getVersion(),
                item.getCode(), pattern.getPatternCode(), pattern.getRevision(), pattern.getApproved(), pattern.getIeApproved(),
                showTotal ? total.toPlainString() : null, List.copyOf(visible));
    }

    /** 编辑时同时保存原行、新值和动态补丁。原行可为空或已清除，删除必须有有效原行。 */
    record Change(ProductPatternRatioEntity old, ProductPatternRatioEntity value, Map<String, List<String>> fields) {
        /** 判断是否按照新增列权限填写动态值，显式恢复不能保留历史动态值。 */
        boolean created() {
            return old == null || old.getDeleted();
        }

        /** 仅修改动态列时不重复写系数原值。 */
        boolean changed() {
            return created() || value.getDeleted() || old.getCoefficient().compareTo(value.getCoefficient()) != 0;
        }
    }

    /** 全部核验完成后才可交付持久化。传入发号器便于无数据库的边界测试。 */
    List<Change> prepare(List<ProductPatternRatioDTO.Row> rows, LongSupplier nextId) {
        // 整批限制与错误重传协议一致，不接受空请求隐式删除。
        verify(rows != null && !rows.isEmpty() && rows.size() <= 1000, "请提交 1 至 1000 条尺码变更");
        // 同键设置和清除也判为重复。
        var seen = new HashSet<Long>();
        // 先形成完整变更，任何一条无效均不会写入。
        var result = new ArrayList<Change>();
        for (var input : rows) {
            // 必须指定本款主键，不能按可见序号、编码或显示名称手工提交。
            verify(input != null && input.itemSizeId() != null && seen.add(input.itemSizeId()), "款码缺失或重复");
            // 真实款码身份和原行版本始终按当前授权资料判断。
            var size = sizes.get(input.itemSizeId());
            verify(size != null && size.getVersion().equals(input.itemSizeVersion()), "款码不属于当前款号或版本已变化");
            // 原系数行由服务器按唯一组合定位，绝不从请求中接收。
            var old = stored.get(size.getId());
            // 清除需要主动声明，不受表格筛选或空列影响。
            boolean remove = Boolean.TRUE.equals(input.remove());
            // 小数运算使用原始文本，不经过浮点值。
            var number = number(input.coefficient(), false);
            if (remove) {
                // 删除已保存行时由动态列服务核验原有值是否允许清除。
                verify(old != null && !old.getDeleted() && input.coefficient() == null
                        && (input.rowExtensions() == null || input.rowExtensions().isEmpty()), "清除须指定已登记的尺码且不附改值");
            } else {
                // 停用行只能读或显式清除，不能补录新系数。
                verify(!size.getDisabledFlag(), "停用款码不能填写系数");
                verify(number != null, "请填写非负系数，整数最多十二位，小数最多四位");
            }
            // 只在副本中变动，保存失败和审计比较仍可读取原值。
            var row = new ProductPatternRatioEntity();
            if (old != null) BeanUtils.copyProperties(old, row);
            if (old == null || old.getDeleted()) {
                // 同键恢复沿用旧行主键，但重新校验当前尺码并采用当前编码和名称。
                row.setId(old == null ? nextId.getAsLong() : old.getId());
                row.setPatternId(pattern.getId());
                row.setItemSizeId(size.getId());
                row.setSizeCode(size.getCode());
                row.setSizeName(size.getName());
                row.setSortOrder(positions.get(size.getId()));
            }
            // 清除保留原系数历史，其他行只允许修改系数和授权动态值。
            if (!remove) row.setCoefficient(number);
            row.setDeleted(remove);
            result.add(new Change(old, row, input.rowExtensions()));
        }
        return List.copyOf(result);
    }

    /**
     * 执行流程：全批校验 -> 写入指定行并复核受影响行数 -> 增量保存动态列 -> 通知上层更新原版单版本。
     * @param dao 已有版单持久化入口
     * @param design 共用动态列服务
     * @param rows 同批手工或 Excel 系数变更
     * @return 有固定值或动态值实际变化时返回真
     */
    boolean apply(ProductPatternDao dao, PageDesignService design, List<ProductPatternRatioDTO.Row> rows) {
        // 无副作用地生成全部变更，重复键或最后一行错误时不会写入首行。
        var changes = prepare(rows, IdWorker::getId);
        // 固定系数与动态值一起决定是否递增版单版本。
        boolean changed = false;
        // 仅提交本次新增和编辑的行，保留未提交的兄弟行。
        var patches = new ArrayList<ProductPatternRatioVO.Row>();
        // 原键为空表示按动态列新增授权执行。
        var originalKeys = new ArrayList<Long>();
        // 现键与每份补丁严格一一对应，已有行不得换键。
        var currentKeys = new ArrayList<Long>();
        // 只把用户明确清除且原来有效的键交给动态列服务。
        var removed = new HashSet<Long>();
        for (var change : changes) {
            // 属于当前已锁版单的服务端行副本。
            var row = change.value();
            if (change.changed()) {
                // 创建与更新审计信息只取当前会话和统一业务时间。
                row.setUpdateBy(RequestUtil.getRequestUserId());
                row.setUpdateTime(DateUtil.now());
                if (change.old() == null) {
                    // 首次写入才记录创建人和创建时间。
                    row.setCreateBy(row.getUpdateBy());
                    row.setCreateTime(row.getUpdateTime());
                    verify(dao.insertRatio(row) == 1, "新增尺码比失败，请重新打开版单");
                } else {
                    // 仅限原键、原归属、原版本和原删除标志同时匹配的行。
                    verify(dao.updateRatio(row, change.old().getDeleted()) == 1, "尺码比已变化，请重新打开版单");
                }
                changed = true;
            }
            if (row.getDeleted()) {
                // 删除不能夹带动态值更新，服务端将检查原行全部动态列权限。
                removed.add(row.getId());
            } else {
                // 旧值交由设计服务按稳定行键合并，不能先用前端可见列覆盖。
                var patch = new ProductPatternRatioVO.Row();
                patch.setId(row.getId());
                patch.setRowExtensions(change.fields());
                patches.add(patch);
                originalKeys.add(change.created() ? null : row.getId());
                currentKeys.add(row.getId());
            }
        }
        // 无论固定值是否变化，都重新核验动态字段权限、必填和删除范围。
        return design.saveRowChanges("productPattern", pattern.getId(), "sizeRatios", patches,
                originalKeys, currentKeys, removed) || changed;
    }
}

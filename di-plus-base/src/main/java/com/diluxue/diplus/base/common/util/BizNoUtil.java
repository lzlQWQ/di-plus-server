package com.diluxue.diplus.base.common.util;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.constant.RedisKeyConst;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * 业务单号生成 Bean，基于 Redis 占位保证全局唯一。
 *
 * 唯一性不变量依赖以下三个前提：
 * 1. 全部业务单号生成路径必须经过本 Bean，不允许绕过 Redis 占位直接拼接单号入库；
 * 2. 所有部署实例共用同一 Redis，占位键对全部实例全局可见；
 * 3. 数据库 uk_*_no 唯一索引保留为最终兜底，占位失效时仍由数据库约束拦截。
 *
 * 占位键 TTL 固定为 60 秒的依据：单号包含 yyMMddHHmmss 精确到秒的时间片段，
 * 不同秒生成的单号绝不可能相等，因此 TTL 只需覆盖同秒冲突窗口与实例间
 * 时钟漂移余量；事务回滚残留的占位键同样无害，因为旧时间戳的单号不会再生成。
 *
 * @author lzl
 * @since 2026/09/17
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BizNoUtil {

    private final RedisService redisService;

    /** 从四位年份日期串中移除世纪位，保留 yyMMddHHmmss 编号时间片段。 */
    private static final int CENTURY_LENGTH = 2;

    /** 四位随机片段的排他上界，候选值覆盖 0000 至 9999。 */
    private static final int RANDOM_BOUND = 10_000;

    /** 随机片段固定补足四位，确保编号总长度不随随机值变化。 */
    private static final String RANDOM_FORMAT = "%04d";

    /** 用于补充同秒内编号离散度的安全随机数生成器。 */
    private static final SecureRandom RANDOM = new SecureRandom();

    /** 占位键过期时间（秒）：单号精确到秒，只需覆盖同秒冲突窗口与时钟漂移余量。 */
    private static final long RESERVE_TTL_SECONDS = 60L;

    /** 占位冲突补号轮次上限，耗尽后抛出业务异常。 */
    private static final int MAX_RESERVE_ROUNDS = 5;

    /** 每轮候选生成预算因子：候选数 = 缺口数 × 2，覆盖批内随机片段去重损耗。 */
    private static final int CANDIDATE_GENERATION_FACTOR = 2;

    /** 占位键 value 无语义，仅为占住唯一单号槽位而写入。 */
    private static final String RESERVE_VALUE = "1";

    /**
     * 生成单个业务工单编号。
     *
     * 执行流程：步骤一 -> 委托批量方法生成一个编号 -> 步骤二 -> 取结果集中唯一元素返回。
     *
     * @param orderType 业务工单类型，用于确定两位唯一前缀
     * @return 十八位业务工单编号，例如 SQ2609031513110099
     * @throws NullPointerException 业务工单类型为空时抛出
     */
    public String generateOrderNo(BizOrderTypeEnum orderType) {
        // 委托批量方法生成一个编号，保证单条与批量共用同一套占位去重逻辑。
        LinkedHashSet<String> orderNos = generateOrderNos(orderType, 1);
        // 批量结果按占位成功顺序排列，单条场景直接取首元素返回。
        return orderNos.iterator().next();
    }

    /**
     * 批量生成不重复的业务工单编号。
     *
     * 执行流程：步骤一 -> 校验业务工单类型非空且生成数量不小于一 ->
     * 步骤二 -> 进入补号循环，条件为轮次未达上限且已占位数不足目标数量 ->
     * 按缺口数乘以生成因子计算本轮候选预算 -> 生成候选并经批内集合去重，
     * 同时排除已占位成功的编号 -> 逐候选拼接 Redis 占位键 ->
     * 通过 Lua 脚本一次占位整批候选 -> 按候选顺序对位解析占位结果，
     * 成功项按序并入结果集 -> 轮次推进 -> 步骤三 -> 循环结束时校验占位数，
     * 不足则打印 error 日志并抛出业务异常；补足则返回结果集。
     *
     * @param orderType 业务工单类型，用于确定两位唯一前缀
     * @param count 需要生成的编号数量，必须大于等于 1
     * @return 按占位成功顺序排列、大小等于 count 的不重复编号集合
     * @throws NullPointerException 业务工单类型为空时抛出
     * @throws IllegalArgumentException 生成数量小于 1 时抛出
     * @throws BusinessException 补号轮次耗尽仍不足目标数量时抛出
     */
    public LinkedHashSet<String> generateOrderNos(BizOrderTypeEnum orderType, int count) {
        // 业务类型是统一编号前缀的唯一来源，空值必须在生成前快速失败。
        BizOrderTypeEnum requiredOrderType = Objects.requireNonNull(orderType, "业务工单类型不能为空");
        // 生成数量小于一没有意义，属于上游参数错误，直接快速失败。
        if (count < 1) {
            // 构造非法参数异常，向上游明确批量生成数量必须为正整数。
            throw new IllegalArgumentException("批量生成数量必须大于等于 1");
        }

        // 已占位成功的编号集合，LinkedHashSet 保持占位成功顺序且天然去重。
        LinkedHashSet<String> reservedOrderNos = new LinkedHashSet<>(count);
        // 已执行的补号轮次序号，达到上限后不再重试。
        int round = 0;
        // 补号循环：轮次未耗尽且已占位数不足目标数量时持续生成候选占位。
        while (round < MAX_RESERVE_ROUNDS && reservedOrderNos.size() < count) {
            // 当前缺口数量，决定本轮需要生成的候选规模。
            int shortage = count - reservedOrderNos.size();
            // 本轮候选预算为缺口乘以生成因子，抵消批内随机片段碰撞去重造成的损耗。
            int candidateBudget = shortage * CANDIDATE_GENERATION_FACTOR;
            // 本轮候选集合，LinkedHashSet 在批内完成随机片段去重并保持插入顺序。
            LinkedHashSet<String> candidates = new LinkedHashSet<>(candidateBudget);
            // 按候选预算逐一生成候选编号，随机片段碰撞的候选由集合自动丢弃。
            for (int i = 0; i < candidateBudget; i++) {
                // 生成一个候选编号，作为本轮占位的候选单号。
                String candidate = newCandidate(requiredOrderType);
                // 排除已在前序轮次占位成功的编号，避免重复占位浪费候选预算。
                if (reservedOrderNos.contains(candidate)) {
                    continue;
                }
                // 新候选并入本轮集合，保持插入顺序供占位结果按位对回。
                candidates.add(candidate);
            }

            // 本轮候选对应的 Redis 占位键列表，与候选顺序一一对应。
            List<String> reserveKeys = new ArrayList<>(candidates.size());
            // 逐个候选拼接占位键，保持与候选相同的顺序。
            for (String candidate : candidates) {
                // 按统一前缀常量拼接占位键，以单号本体作为 key 后缀实现全局唯一槽位。
                String reserveKey = redisService.generateRedisKey(RedisKeyConst.Support.BIZ_NO, candidate);
                // 占位键并入列表，顺序与候选集迭代顺序一致。
                reserveKeys.add(reserveKey);
            }

            // 通过 Lua 脚本一次完成整批占位：脚本在服务端原子执行并内联返回逐 key 结果。
            List<Boolean> reserveResults = redisService.setIfAbsentBatch(reserveKeys, RESERVE_VALUE, RESERVE_TTL_SECONDS);
            // 候选序号，用于与占位结果列表按位对回。
            int candidateIndex = 0;
            // 按候选顺序解析占位结果，成功项按序并入最终结果集。
            for (String candidate : candidates) {
                // 结果集已达目标数量时停止并入，保证返回集合大小严格等于 count。
                if (reservedOrderNos.size() >= count) {
                    break;
                }
                // 读取当前候选对应的占位结果，与候选顺序按位对回。
                Boolean reserved = reserveResults.get(candidateIndex);
                // 占位成功的候选并入结果集，由 LinkedHashSet 保持成功顺序并去重。
                if (Boolean.TRUE.equals(reserved)) {
                    // 占位成功的编号计入最终结果，等待缺口清零后返回。
                    reservedOrderNos.add(candidate);
                }
                // 候选序号推进，与占位结果列表保持对位。
                candidateIndex++;
            }
            // 轮次推进，用于控制补号重试上限。
            round++;
        }

        // 循环结束后仍不足目标数量，说明冲突率异常，先打印 error 日志再抛业务异常。
        if (reservedOrderNos.size() < count) {
            // 打印补号耗尽错误日志，标记业务工单类型以便定位冲突来源。
            log.error("业务单号生成 - 唯一单号生成耗尽, orderType: {}", requiredOrderType);
            // 构造业务异常，提示调用方重新发起生成。
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "生成的单号重复，请重试");
        }
        // 返回按占位成功顺序排列、大小等于目标数量的不重复编号集合。
        return reservedOrderNos;
    }

    /**
     * 生成一个候选业务工单编号：业务类型前缀 + 当前时间（yyMMddHHmmss）+ 四位随机数。
     *
     * 执行流程：步骤一 -> 生成十二位时间片段 -> 步骤二 -> 生成四位随机片段 ->
     * 步骤三 -> 按统一顺序拼接并返回候选编号。
     *
     * @param orderType 业务工单类型，用于确定两位唯一前缀
     * @return 十八位候选业务工单编号，例如 SQ2609031513110099；随机编号本身不保证唯一，
     * 唯一性由调用方的 Redis 占位与批内去重保证
     */
    private static String newCandidate(BizOrderTypeEnum orderType) {
        return format(orderType, RANDOM.nextInt(RANDOM_BOUND));
    }

    /** 执行流程：沿用正式格式并使用固定示例尾数，不占用 Redis，也不作为业务发号入口。 */
    public static String example(BizOrderTypeEnum orderType) {
        return format(orderType, 0);
    }

    /** 执行流程：按上海时区取得时间片段，再拼接固定宽度尾号。 */
    private static String format(BizOrderTypeEnum orderType, int suffix) {
        // 复用上海时区和统一日期格式，再去掉世纪位以保持十二位业务时间片段。
        String datetime = DateUtil.format(DateUtil.now(), DateFormatterEnum.YMDHMS)
                .substring(CENTURY_LENGTH);
        // 四位随机片段降低同秒碰撞概率，固定区域设置保证输出 ASCII 数字及前导零。
        String rand = String.format(Locale.ROOT, RANDOM_FORMAT, suffix);
        // 严格按枚举前缀、时间和随机数顺序生成统一业务工单候选编号。
        return orderType.getPrefix() + datetime + rand;
    }
}

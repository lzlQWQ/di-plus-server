package com.diluxue.diplus.base.common.util;

import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.constant.RedisKeyConst;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 业务工单编号生成 Bean 契约测试。
 *
 * @author lzl
 * @since 2026/09/17
 */
class BizNoUtilTest {

    /** 批量生成用例的目标数量，覆盖常规业务批量规模。 */
    private static final int BATCH_COUNT = 20;

    /** 模拟 Redis 服务，占位键拼接与批量占位结果均由测试控制。 */
    private RedisService redisService;

    /** 被测业务单号生成 Bean。 */
    private BizNoUtil bizNoUtil;

    /**
     * 初始化被测 Bean 及其 Redis 依赖 Mock。
     *
     * 执行流程：创建 Redis 服务 Mock -> 以构造函数注入方式创建被测 Bean ->
     * 桩住占位键拼接与批量占位默认成功返回。
     */
    @BeforeEach
    void setUp() {
        // 创建 Redis 服务 Mock，避免单元测试连接真实 Redis。
        redisService = mock(RedisService.class);
        // 通过构造函数注入 Mock，与生产环境注入方式保持一致。
        bizNoUtil = new BizNoUtil(redisService);
        // 桩住占位键拼接，直接透传前缀与单号，便于断言 key 结构。
        when(redisService.generateRedisKey(anyString(), anyString()))
                .thenAnswer(invocation -> invocation.<String>getArgument(0) + invocation.<String>getArgument(1));
        // 桩住批量占位，默认按入参 key 数量返回全 true，模拟无冲突场景。
        when(redisService.setIfAbsentBatch(anyList(), anyString(), anyLong()))
                .thenAnswer(invocation -> {
                    // 读取本轮占位的 key 列表，用于生成等长的全 true 结果。
                    List<String> keys = invocation.getArgument(0);
                    // 生成与 key 数量一致的全 true 结果，表示全部占位成功。
                    List<Boolean> results = new ArrayList<>(keys.size());
                    for (int i = 0; i < keys.size(); i++) {
                        // 每个 key 占位成功，对应结果位为 true。
                        results.add(Boolean.TRUE);
                    }
                    return results;
                });
    }

    /**
     * 验证所有业务工单类型均生成固定长度且使用已登记前缀的编号。
     *
     * 执行流程：遍历全部业务工单类型 -> 调用统一 Bean 生成编号 -> 校验前缀和数字主体格式。
     */
    @Test
    void shouldGenerateOrderNoForEveryOrderType() {
        // 遍历枚举全集，确保后续新增业务类型也自动纳入统一编号格式测试。
        for (BizOrderTypeEnum orderType : BizOrderTypeEnum.values()) {
            // 使用当前业务类型生成实际工单编号，作为格式断言对象。
            String orderNo = bizNoUtil.generateOrderNo(orderType);
            // 编号必须由枚举前缀和十六位数字主体组成，总长度固定为十八位。
            assertTrue(orderNo.matches(orderType.getPrefix() + "[0-9]{16}"));
        }
    }

    /**
     * 验证业务工单前缀均为两位且互不重复。
     *
     * 执行流程：收集全部枚举前缀 -> 校验每个前缀长度 -> 校验去重后的数量未减少。
     */
    @Test
    void shouldKeepTwoCharacterUniquePrefixes() {
        // 业务工单类型全集用于比对前缀去重前后的数量。
        BizOrderTypeEnum[] orderTypes = BizOrderTypeEnum.values();
        // 将全部前缀收集为集合，以检测未来新增枚举项时出现的重复值。
        Set<String> prefixes = Arrays.stream(orderTypes)
                .map(BizOrderTypeEnum::getPrefix)
                .collect(Collectors.toSet());
        // 每个业务场景前缀必须严格保持两位大写英文字母。
        assertTrue(prefixes.stream().allMatch(prefix -> prefix.matches("[A-Z]{2}")));
        // 集合大小与枚举数量一致表示不存在重复前缀。
        assertEquals(orderTypes.length, prefixes.size());
    }

    /**
     * 验证本次随机片段扩容保持现有业务前缀契约。
     *
     * 执行流程：读取各业务工单类型的前缀 -> 分别校验其与当前已登记值一致。
     */
    @Test
    void shouldKeepExistingBusinessPrefixes() {
        // 通用编号使用登记前缀，批量占位与重试断言继续覆盖。
        assertEquals("GN", BizOrderTypeEnum.GENERAL.getPrefix());
    }

    /**
     * 验证空业务类型不会生成缺少可信前缀的工单编号。
     *
     * 执行流程：传入空业务类型 -> 调用统一编号方法 -> 校验立即抛出空指针异常。
     */
    @Test
    void shouldRejectNullOrderType() {
        // 空业务类型必须在生成时间和随机片段前快速失败。
        assertThrows(NullPointerException.class, () -> bizNoUtil.generateOrderNo(null));
    }

    /**
     * 验证批量生成返回大小等于目标数量、元素唯一且顺序与占位成功顺序一致。
     *
     * 执行流程：批量生成目标数量编号 -> 捕获实际占位的 key 列表 ->
     * 按 key 后缀还原占位成功顺序 -> 校验集合大小、唯一性与顺序一致性。
     */
    @Test
    void shouldGenerateOrderedUniqueBatch() {
        // 批量生成目标数量的业务工单编号，作为批量契约断言对象。
        LinkedHashSet<String> orderNos = bizNoUtil.generateOrderNos(BizOrderTypeEnum.GENERAL, BATCH_COUNT);
        // 捕获实际参与占位的 key 列表，用于还原占位成功顺序。
        ArgumentCaptor<List<String>> keysCaptor = ArgumentCaptor.forClass(List.class);
        // 校验批量占位被调用，并捕获入参 key 列表。
        verify(redisService).setIfAbsentBatch(keysCaptor.capture(), anyString(), anyLong());
        // 读取捕获的 key 列表，按顺序剥离前缀还原为单号序列。
        List<String> capturedKeys = keysCaptor.getValue();
        // 按 key 顺序还原占位成功的单号序列作为顺序断言基准；候选预算为目标数量的两倍，
        // 结果集达目标数量后停止并入，因此只取前 BATCH_COUNT 个 key 与结果集对位。
        List<String> expectedOrder = capturedKeys.stream()
                .limit(BATCH_COUNT)
                .map(key -> key.substring(RedisKeyConst.Support.BIZ_NO.length()))
                .collect(Collectors.toList());
        // 集合大小必须等于目标数量，且元素互不相同。
        assertEquals(BATCH_COUNT, orderNos.size());
        assertEquals(BATCH_COUNT, new HashSet<>(orderNos).size());
        // 集合迭代顺序必须与占位成功顺序一致。
        assertEquals(expectedOrder, new ArrayList<>(orderNos));
    }

    /**
     * 验证首轮部分占位失败时第二轮仅补失败缺口。
     *
     * 执行流程：重新桩住批量占位为第一轮部分失败、第二轮全成功 ->
     * 批量生成目标数量编号 -> 校验总轮次为二且最终数量补足。
     */
    @Test
    void shouldRetryOnlyFailedCandidatesInSecondRound() {
        // 批量占位实际调用轮次计数，用于断言补号轮次。
        AtomicInteger reserveRound = new AtomicInteger();
        // 重新桩住批量占位：第一轮首 key 失败其余成功，第二轮全部成功。
        when(redisService.setIfAbsentBatch(anyList(), anyString(), anyLong()))
                .thenAnswer(invocation -> {
                    // 读取本轮占位的 key 列表，用于生成对应长度的结果。
                    List<String> keys = invocation.getArgument(0);
                    // 当前轮次序号，第一轮制造部分失败，第二轮全部成功。
                    int currentRound = reserveRound.incrementAndGet();
                    // 与 key 数量对应的占位结果列表，按位对回候选顺序。
                    List<Boolean> results = new ArrayList<>(keys.size());
                    for (int i = 0; i < keys.size(); i++) {
                        // 第一轮让前 目标数量+1 个 key 占位失败，确保成功数必然低于目标数量，
                        // 从而真实触发第二轮补号；第二轮全部成功。
                        results.add(currentRound != 1 || i > BATCH_COUNT);
                    }
                    return results;
                });
        // 批量生成目标数量的业务工单编号，触发两轮补号。
        LinkedHashSet<String> orderNos = bizNoUtil.generateOrderNos(BizOrderTypeEnum.GENERAL, BATCH_COUNT);
        // 最终集合数量必须补足目标数量。
        assertEquals(BATCH_COUNT, orderNos.size());
        // 总轮次必须为二，证明首轮失败项在第二轮补齐后未再触发第三轮。
        assertEquals(2, reserveRound.get());
    }

    /**
     * 验证补号轮次耗尽时抛出业务异常且恰好调用五轮。
     *
     * 执行流程：重新桩住批量占位为全部失败 -> 批量生成编号 ->
     * 校验抛出业务异常 -> 校验批量占位恰好被调用五轮。
     */
    @Test
    void shouldThrowBusinessExceptionWhenReserveRoundsExhausted() {
        // 重新桩住批量占位，任意轮次均返回与 key 数量等长的全 false 结果。
        when(redisService.setIfAbsentBatch(anyList(), anyString(), anyLong()))
                .thenAnswer(invocation -> {
                    // 读取本轮占位的 key 列表，用于生成对应长度的失败结果。
                    List<String> keys = invocation.getArgument(0);
                    // 与 key 数量对应的全 false 占位结果，模拟所有候选均占位失败。
                    List<Boolean> results = new ArrayList<>(keys.size());
                    for (int i = 0; i < keys.size(); i++) {
                        // 每个 key 占位失败，对应结果位为 false。
                        results.add(Boolean.FALSE);
                    }
                    return results;
                });
        // 批量生成编号必须因轮次耗尽抛出业务异常。
        assertThrows(BusinessException.class,
                () -> bizNoUtil.generateOrderNos(BizOrderTypeEnum.GENERAL, 1));
        // 批量占位必须恰好被调用五轮，即补号轮次上限。
        verify(redisService, times(5)).setIfAbsentBatch(anyList(), anyString(), anyLong());
    }

    /**
     * 验证批量生成数量小于一或等于零时快速失败。
     *
     * 执行流程：分别以零和负数调用批量生成 -> 校验抛出非法参数异常。
     */
    @Test
    void shouldRejectNonPositiveCount() {
        // 批量生成数量为零时必须快速失败抛出非法参数异常。
        assertThrows(IllegalArgumentException.class,
                () -> bizNoUtil.generateOrderNos(BizOrderTypeEnum.GENERAL, 0));
        // 批量生成数量为负时必须快速失败抛出非法参数异常。
        assertThrows(IllegalArgumentException.class,
                () -> bizNoUtil.generateOrderNos(BizOrderTypeEnum.GENERAL, -1));
    }

    /**
     * 验证占位键前缀使用统一常量且占位过期时间为 60 秒。
     *
     * 执行流程：批量生成编号 -> 捕获占位键拼接的前缀参数 ->
     * 校验前缀为 BIZ_NO 常量 -> 捕获批量占位的过期时间参数 -> 校验为 60 秒。
     */
    @Test
    void shouldUseBizNoPrefixAndSixtySecondsTtl() {
        // 批量生成编号，触发占位键拼接与批量占位调用。
        bizNoUtil.generateOrderNos(BizOrderTypeEnum.GENERAL, 2);
        // 捕获占位键拼接的前缀参数，用于校验统一前缀常量。
        ArgumentCaptor<String> prefixCaptor = ArgumentCaptor.forClass(String.class);
        // 校验占位键拼接被调用，并捕获其前缀参数；同一轮内会拼接多个候选的占位键。
        verify(redisService, atLeastOnce()).generateRedisKey(prefixCaptor.capture(), anyString());
        // 占位键前缀必须使用统一的业务单号占位键常量。
        assertEquals(RedisKeyConst.Support.BIZ_NO, prefixCaptor.getValue());
        // 捕获批量占位的过期时间参数，用于校验占位 TTL。
        ArgumentCaptor<Long> ttlCaptor = ArgumentCaptor.forClass(Long.class);
        // 校验批量占位被调用，并捕获其过期时间参数。
        verify(redisService).setIfAbsentBatch(anyList(), anyString(), ttlCaptor.capture());
        // 占位过期时间必须为 60 秒，覆盖同秒冲突窗口与时钟漂移余量。
        assertEquals(60L, ttlCaptor.getValue());
    }

    /** 执行流程：遍历单号登记表，确认样例只采用固定尾号，不调用 Redis。 */
    @Test
    void previewsAreReadOnly() {
        for (var type : BizOrderTypeEnum.values()) {
            assertTrue(BizNoUtil.example(type).matches(type.getPrefix() + "[0-9]{12}0000"));
            assertTrue(!type.getLabel().isBlank());
        }
        org.mockito.Mockito.verifyNoInteractions(redisService);
    }
}

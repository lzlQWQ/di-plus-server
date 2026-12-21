package com.diluxue.diplus.base.module.support.serialnumber.service.impl;

import cn.hutool.core.util.RandomUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.EnumUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.constant.RedisKeyConst;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import com.diluxue.diplus.base.module.support.serialnumber.constant.SerialNumberRuleTypeEnum;
import com.diluxue.diplus.base.module.support.serialnumber.domain.SerialNumberEntity;
import com.diluxue.diplus.base.module.support.serialnumber.domain.SerialNumberGenerateResultBO;
import com.diluxue.diplus.base.module.support.serialnumber.domain.SerialNumberInfoBO;
import com.diluxue.diplus.base.module.support.serialnumber.service.SerialNumberBaseService;
import org.springframework.data.redis.core.RedisTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 单据序列号 基于redis key-value  increase 实现
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
public class SerialNumberRedisService extends SerialNumberBaseService {

    @Resource
    private RedisTemplate redisTemplate;

    @Resource
    private RedisService redisService;

    @Override
    public void initLastGenerateData(List<SerialNumberEntity> serialNumberEntityList) {
        if (serialNumberEntityList == null) {
            return;
        }

        // 设置redis的上次值
        for (SerialNumberEntity serialNumberEntity : serialNumberEntityList) {
            if (serialNumberEntity.getLastTime() == null) {
                continue;
            }

            String redisKey = generateRedisKeyByDate(serialNumberEntity.getId(),
                    EnumUtil.getEnumByName(serialNumberEntity.getRuleType().toUpperCase(), SerialNumberRuleTypeEnum.class),
                    serialNumberEntity.getLastTime().toLocalDate());

            Object o = redisTemplate.opsForValue().get(redisKey);
            if (o == null) {
                redisTemplate.opsForValue().set(redisKey, serialNumberEntity.getLastNumber());
            }
        }
    }

    @Override
    public List<String> generateSerialNumberList(SerialNumberInfoBO serialNumberInfo, int count) {
        // 根据步长，计算 redis 增加值
        ArrayList<Integer> list = new ArrayList<>(count);
        int redisIncrease = 0;
        for (int i = 0; i < count; i++) {
            int stepIncrease = 1;
            Integer stepRandomRange = serialNumberInfo.getStepRandomRange();
            if (stepRandomRange > 1) {
                stepIncrease = RandomUtil.getSecureRandom().nextInt(1, serialNumberInfo.getStepRandomRange() + 1);
            }
            redisIncrease += stepIncrease;
            list.add(stepIncrease);
        }
        try {
            String redisKey = generateRedisKeyByDate(serialNumberInfo.getId(), serialNumberInfo.getSerialNumberRuleTypeEnum(), LocalDate.now());
            Long increaseResult = redisTemplate.opsForValue().increment(redisKey, redisIncrease);

            ArrayList<Long> numberList = new ArrayList<>(count);
            Long number = increaseResult;
            for (Integer i : list) {
                number = number - i;
                numberList.add((number + 1));
            }

            Collections.reverse(numberList);

            SerialNumberGenerateResultBO serialNumberGenerateResult = SerialNumberGenerateResultBO
                    .builder()
                    .id(serialNumberInfo.getId())
                    .lastNumber(increaseResult)
                    .lastTime(LocalDateTime.now())
                    .numberList(numberList)
                    .isReset(false)
                    .build();


            // 将生成信息保存的内存和数据库
            serialNumberDao.updateLastNumberAndTime(serialNumberInfo.getId(),
                    serialNumberGenerateResult.getLastNumber(),
                    serialNumberGenerateResult.getLastTime());

            // 把生成过程保存到数据库里
            super.saveRecord(serialNumberGenerateResult);
            return formatNumberList(serialNumberGenerateResult, serialNumberInfo);
        } catch (Throwable e) {
            log.error(e.getMessage(), e);
            throw e;
        }
    }

    /**
     * 生成带统一前缀的单据序列号 Redis key。
     * 执行流程：按规则类型格式化日期段 -> 经 RedisService.generateRedisKey 统一拼接项目名与环境前缀 -> 返回完整 key。
     * 分支含义：DAY 追加按日格式化的日期段；MONTH 追加按月格式化的日期段；YEAR 追加年份段；NONE 不追加日期段，仅使用序列号规则 ID。
     *
     * @param id 序列号规则 ID
     * @param serialNumberRuleTypeEnum 序列号重置规则类型
     * @param localDate 序列号所属日期
     * @return 带 {项目名}:{环境}: 统一前缀的完整 Redis key
     */
    private String generateRedisKeyByDate(Integer id, SerialNumberRuleTypeEnum serialNumberRuleTypeEnum, LocalDate localDate) {
        return switch (serialNumberRuleTypeEnum) {
            case DAY -> {
                // 按日格式化日期段，区分每日重置的序列号分组，再经统一入口拼接完整 key。
                String dayStr = DateUtil.format(localDate, DateFormatterEnum.YMD);
                yield redisService.generateRedisKey(RedisKeyConst.Support.SERIAL_NUMBER, id + ":" + dayStr);
            }
            case MONTH -> {
                // 按月格式化日期段，区分每月重置的序列号分组，再经统一入口拼接完整 key。
                String monthStr = DateUtil.format(localDate, DateFormatterEnum.YM);
                yield redisService.generateRedisKey(RedisKeyConst.Support.SERIAL_NUMBER, id + ":" + monthStr);
            }
            case YEAR -> {
                // 取年份作为日期段，区分每年重置的序列号分组，再经统一入口拼接完整 key。
                String yearStr = String.valueOf(localDate.getYear());
                yield redisService.generateRedisKey(RedisKeyConst.Support.SERIAL_NUMBER, id + ":" + yearStr);
            }
            // 不重置规则仅使用规则 ID 区分分组，同样经统一入口拼接完整 key。
            case NONE -> redisService.generateRedisKey(RedisKeyConst.Support.SERIAL_NUMBER, String.valueOf(id));
        };
    }
}

package com.diluxue.diplus.base.module.support.redis;

import jakarta.annotation.Resource;
import com.diluxue.diplus.base.common.domain.SystemEnvironment;
import com.diluxue.diplus.base.common.enumeration.SystemEnvironmentEnum;
import com.diluxue.diplus.base.common.util.StringUtil;
import com.diluxue.diplus.base.common.util.JsonUtil;
import com.diluxue.diplus.base.constant.RedisKeyConst;
import org.slf4j.Logger;
import org.springframework.data.redis.core.*;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * redis 一顿操作
 *
 * @author lzl
 * @date 2026-08-19
 */
@Service
public class RedisService {

    private static final Logger log = org.slf4j.LoggerFactory.getLogger(RedisService.class);

    /**
     * 批量占位 Lua 脚本：逐 key 执行 SET NX EX，返回与 KEYS 顺序对应的 1/0 结果序列。
     * 以脚本单命令完成整批占位，规避 Redisson 连接工厂管道模式执行命令但不回传结果的限制；
     * 脚本在服务端原子执行，同批重复 key 的第二条起必返回 0，兼任批内去重。
     */
    @SuppressWarnings("rawtypes")
    private static final DefaultRedisScript<List> RESERVE_SCRIPT = new DefaultRedisScript<>(
            "local results = {}\n"
                    + "for i, key in ipairs(KEYS) do\n"
                    + "    if redis.call('SET', key, ARGV[1], 'EX', ARGV[2], 'NX') then\n"
                    + "        results[i] = 1\n"
                    + "    else\n"
                    + "        results[i] = 0\n"
                    + "    end\n"
                    + "end\n"
                    + "return results",
            List.class);

    /**
     * 原子读取并删除单 key 字符串的 Lua 脚本：命中时取出原值并立即删除，未命中时返回 nil。
     * 避免先 GET 再 DEL 的并发重放竞态，并兼容不支持 GETDEL 命令的 Redis 服务端版本。
     */
    private static final DefaultRedisScript<String> GET_AND_DELETE_SCRIPT = new DefaultRedisScript<>(
            "local value = redis.call('GET', KEYS[1])\n"
                    + "if value then\n"
                    + "    redis.call('DEL', KEYS[1])\n"
                    + "end\n"
                    + "return value",
            String.class);

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Resource
    private ValueOperations<String, String> redisValueOperations;

    @Resource
    private HashOperations<String, String, Object> redisHashOperations;

    @Resource
    private ListOperations<String, Object> redisListOperations;

    @Resource
    private SetOperations<String, Object> redisSetOperations;

    @Resource
    private SystemEnvironment systemEnvironment;

    @Resource
    private JsonUtil jsonUtil;


    /**
     * 生成redis key
     * @param prefix
     * @param key
     * @return
     */
    public String generateRedisKey(String prefix, String key) {
        SystemEnvironmentEnum currentEnvironment = systemEnvironment.getCurrentEnvironment();
        return RedisKeyConst.APPLICATION_NAMESPACE + RedisKeyConst.SEPARATOR + currentEnvironment.getValue() +  RedisKeyConst.SEPARATOR + prefix + key;
    }

    /**
     * redis key 解析成真实的内容
     * @param redisKey
     * @return
     */
    public static String redisKeyParse(String redisKey) {
        if(StringUtil.isBlank(redisKey)){
            return "";
        }
        int index = redisKey.lastIndexOf(RedisKeyConst.SEPARATOR);
        if(index < 1){
            return redisKey;
        }
        return redisKey.substring(index);
    }

    public boolean getLock(String key, long expire) {
        return redisValueOperations.setIfAbsent(key, String.valueOf(System.currentTimeMillis()), expire, TimeUnit.MILLISECONDS);
    }

    public void unLock(String key) {
        redisValueOperations.getOperations().delete(key);
    }

    /**
     * 指定缓存失效时间
     *
     * @param key  键
     * @param time 时间(秒)
     * @return
     */
    public boolean expire(String key, long time) {
        return redisTemplate.expire(key, time, TimeUnit.SECONDS);
    }

    /**
     * 获取当天剩余的秒数
     *
     * @return
     */
    public static long currentDaySecond() {
        return ChronoUnit.SECONDS.between(LocalDateTime.now(), LocalDateTime.of(LocalDate.now(), LocalTime.MAX));
    }

    /**
     * 根据key 获取过期时间
     *
     * @param key 键 不能为null
     * @return 时间(秒) 返回0代表为永久有效
     */
    public long getExpire(String key) {
        return redisTemplate.getExpire(key, TimeUnit.SECONDS);
    }

    /**
     * 判断key是否存在
     *
     * @param key 键
     * @return true 存在 false不存在
     */
    public boolean hasKey(String key) {
        return redisTemplate.hasKey(key);
    }

    /**
     * 删除缓存
     *
     * @param key 可以传一个值 或多个
     */
    @SuppressWarnings("unchecked")
    public void delete(String... key) {
        if (key != null && key.length > 0) {
            if (key.length == 1) {
                redisTemplate.delete(key[0]);
            } else {
                redisTemplate.delete((Collection<String>) CollectionUtils.arrayToList(key));
            }
        }
    }

    /**
     * 删除缓存
     *
     * @param keyList
     */
    public void delete(List<String> keyList) {
        if (CollectionUtils.isEmpty(keyList)) {
            return;
        }
        redisTemplate.delete(keyList);
    }

    //============================String=============================

    /**
     * 普通缓存获取
     *
     * @param key 键
     * @return 值
     */
    public String get(String key) {
        return key == null ? null : redisValueOperations.get(key);
    }

    public <T> T getObject(String key, Class<T> clazz) {
        Object json = this.get(key);
        if (json == null) {
            return null;
        }
        T obj = jsonUtil.fromJson(json.toString(), clazz);
        return obj;
    }


    /**
     * 普通缓存放入
     */
    public void set(String key, String value) {
        redisValueOperations.set(key, value);
    }
    public void set(Object key, Object value) {
        String jsonString = jsonUtil.toJson(value);
        redisValueOperations.set(key.toString(), jsonString);
    }

    /**
     * 普通缓存放入
     */
    public void set(String key, String value, long second) {
        redisValueOperations.set(key, value, second, TimeUnit.SECONDS);
    }

    /**
     * 普通缓存放入并设置时间
     */
    public void set(Object key, Object value, long second) {
        String jsonString = jsonUtil.toJson(value);
        if (second > 0) {
            redisValueOperations.set(key.toString(), jsonString, second, TimeUnit.SECONDS);
        } else {
            set(key.toString(), jsonString);
        }
    }

    /** 读取目标账号的特殊会话索引。执行流程：读取指定散列全部成员。 @param key 独立账号键 @return 登录标识与到期时间 */
    public Map<String, Object> hashEntries(String key) {
        // 只读取本账号索引，不扫描 Redis 实例。
        return redisHashOperations.entries(key);
    }
    /** 删除一个已退出或已到期的特殊会话索引。执行流程：删除指定散列成员。 @param key 账号索引 @param field 登录标识 */
    public void hashDelete(String key, String field) {
        // 原子删除单成员，保留其他并发创建的特殊会话。
        redisHashOperations.delete(key, field);
    }
    //============================ map =============================


    public void mset(String key, String hashKey, Object value) {
        redisHashOperations.put(key, hashKey, value);
    }

    public Object mget(String key, String hashKey) {
        return redisHashOperations.get(key, hashKey);
    }

    /**
     * 批量占位写入：仅当 key 不存在时写入占位值并设置过期时间。
     *
     * 执行流程：步骤一 -> 通过 Lua 脚本在一次请求内逐 key 执行 SET NX EX 占位，
     * 脚本在服务端原子执行，同批重复 key 的第二条起必失败，天然兼任批内去重 ->
     * 步骤二 -> 将脚本返回的 1/0 序列逐元素映射为布尔占位结果，
     * 返回值与入参 keys 顺序一一对应。
     *
     * 实现约束：应用运行时的 RedisConnectionFactory 由 Redisson 提供，其管道模式
     * 会真实执行命令但不回传结果（executePipelined 恒返回空列表），因此禁止改用
     * pipeline 实现批量占位；Lua 脚本以单命令完成整批占位并内联返回逐 key 结果，
     * 与底层连接工厂实现解耦。多 key 脚本要求单机或同哈希槽部署，当前部署为单机 Redis。
     *
     * @param keys 待占位的 key 列表
     * @param value 占位值
     * @param seconds 过期时间（秒）
     * @return 与入参 keys 顺序一一对应的占位结果，true 表示占位成功
     */
    public List<Boolean> setIfAbsentBatch(List<String> keys, String value, long seconds) {
        // 通过 Lua 脚本在一次请求内完成整批 SET NX EX 占位，脚本内联返回与 keys 顺序对应的 1/0 序列。
        List<?> scriptResults = stringRedisTemplate.execute(RESERVE_SCRIPT, keys, value, String.valueOf(seconds));
        // 与入参等长的占位结果列表，逐元素与 keys 顺序对位。
        List<Boolean> reserveResults = new ArrayList<>(scriptResults.size());
        // 逐元素归一化脚本结果，1 视为占位成功，其余取值视为占位失败。
        for (Object item : scriptResults) {
            // 将脚本返回的 1/0 映射为布尔占位结果，保持与 key 的顺序对应。
            reserveResults.add(Long.valueOf(1L).equals(item));
        }
        return reserveResults;
    }

    /**
     * 原子读取并删除指定前缀与业务键对应的字符串缓存值，用于一次性票据的防重消费。
     *
     * 执行流程：步骤一 -> 校验前缀与业务键非空白，空白时直接返回 null 避免构造残缺键 ->
     * 步骤二 -> 通过 generateRedisKey 组装带统一项目与环境前缀的完整 Redis key ->
     * 步骤三 -> 执行单 key 原子 Lua 脚本同时完成 GET 与 DEL，并返回读取到的原始字符串值。
     *
     * @param prefix 在 RedisKeyConst 中登记的业务键前缀
     * @param key    不带命名空间与前缀的业务键
     * @return 命中时返回已删除键对应的原字符串值，不存在或入参为空白时返回 {@code null}
     */
    public String getAndDelete(String prefix, String key) {
        if (StringUtil.isBlank(prefix) || StringUtil.isBlank(key)) {
            return null;
        }
        // 按全系统统一命名空间与环境前缀拼接最终 Redis key
        String redisKey = generateRedisKey(prefix, key);
        // 在 Redis 服务端通过原子 Lua 脚本完成取出并删除，防止并发请求重复消费同一票据
        return stringRedisTemplate.execute(GET_AND_DELETE_SCRIPT, Collections.singletonList(redisKey));
    }

}

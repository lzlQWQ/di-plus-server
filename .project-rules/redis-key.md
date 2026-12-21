# Redis key 命名规则

## 适用场景

- 新增或修改业务 Redis key、Spring Cache 缓存 key
- 使用 `@Cacheable`/`@CachePut`/`@CacheEvict` 指定缓存名或 key
- 修改 `RedisService`、`RedisKeyConst`、`CacheKeyConst`、`AdminCacheConst`
- 防重复提交 ticket、分布式锁 key、缓存前缀配置

## 命名规则

1. 层级固定用冒号 `:` 分隔；多单词名称用短横线 `-`（kebab-case）；禁止使用下划线、驼峰等其他风格。
2. 所有本系统 key 统一带 `{项目名}:{环境}:` 前缀（如 `di-plus-boot:dev:biz-no:xxxx`）；必须经 `RedisService.generateRedisKey(prefix, key)` 生成；key 前缀常量统一维护在 `RedisKeyConst`，禁止散落硬编码裸 key。
3. Spring Cache 缓存 key 形态为 `{项目名}:{环境}:cache:{kebab缓存名}:{业务key}`，前缀由 `CustomRedisCacheManager` 基于系统环境统一拼接；缓存名常量统一维护在 `CacheKeyConst`/`AdminCacheConst`；缓存内层多段业务 key 用冒号连接（如 `{dictCode}:{dataValue}`），`@CacheEvict` 与手动 `cache.evict` 的连接符必须与 `@Cacheable` 保持一致。
4. 框架级 key（sa-token、微信 starter 等）由配置控制，保持冒号层级风格即可，不按业务 key 规则强制改造。

## 反审清单

- 新增 key 是否经 `RedisService.generateRedisKey` 生成，前缀常量是否归位到 `RedisKeyConst`。
- 缓存名是否 kebab-case 并归位到 `CacheKeyConst`/`AdminCacheConst`。
- key 层级是否全部使用冒号，多单词段是否全部使用短横线，是否存在下划线或驼峰残留。
- 缓存写入与清除两侧的 key 拼接是否一致。

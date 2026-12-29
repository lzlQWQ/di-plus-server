package com.diluxue.diplus.boot.module.system.openapi.dao;

import com.diluxue.diplus.boot.module.system.openapi.OpenSourceAspect.Source;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 开放应用的单条业务来源，所有读取与更新均限制到原应用、专用账号、执行人和资源。
 *
 * @author Codex
 * @since 2026/12/30
 */
@Mapper
public interface OpenSourceDao {

    /** 仅用于事务内校验，不向外返回请求摘要。 */
    record Binding(Long localId, long sourceVersion, byte[] sourceHash) {}

    /** 并发创建先占用外部唯一键，冲突时不改动已有绑定。 */
    void reserve(@Param("id") long id, @Param("source") Source source,
                 @Param("hash") byte[] hash, @Param("now") LocalDateTime now);

    /** 查找相同身份的绑定，写流程锁定到业务和版本共同提交。 */
    Binding find(@Param("source") Source source, @Param("lock") boolean lock);

    /** 按调用人、来源及本地主键定位同一单据的原始新增路径。 */
    String findResource(@Param("source") Source source, @Param("localId") long localId,
                        @Param("types") List<String> types);

    /** 仅允许首次填写本地主键或推进同一本地记录的版本。 */
    int complete(@Param("source") Source source, @Param("localId") long localId,
                 @Param("hash") byte[] hash, @Param("now") LocalDateTime now);
}

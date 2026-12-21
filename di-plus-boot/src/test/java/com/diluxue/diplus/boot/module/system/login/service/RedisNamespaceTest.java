package com.diluxue.diplus.boot.module.system.login.service;
import cn.dev33.satoken.dao.SaTokenDao;
import com.diluxue.diplus.base.module.support.redis.NamespacedSaTokenDao;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
/** DAO 所有操作必须使用同一命名边界。 @author Codex @since 2026/10/21 */
class RedisNamespaceTest {
    /** 执行流程：调用字符串、对象、TTL 与搜索 -> 验证前缀一致及搜索返回原键。 */
    @Test void namespacesAllStorageOperationsAndStripsSearchResults() {
        SaTokenDao raw = mock(SaTokenDao.class); NamespacedSaTokenDao dao = new NamespacedSaTokenDao(raw,"di-plus:test:");
        dao.set("Authorization:admin:token:a","1:1",10); dao.get("Authorization:admin:token:a"); dao.update("k","v"); dao.delete("k"); dao.getTimeout("k"); dao.updateTimeout("k",20); dao.setObject("o",List.of("a"),10); dao.getObject("o"); dao.getObject("o",List.class); dao.updateObject("o",List.of("b")); dao.deleteObject("o"); dao.getObjectTimeout("o"); dao.updateObjectTimeout("o",30);
        verify(raw).set("di-plus:test:Authorization:admin:token:a","1:1",10); verify(raw).get("di-plus:test:Authorization:admin:token:a"); verify(raw).update("di-plus:test:k","v"); verify(raw).delete("di-plus:test:k"); verify(raw).getTimeout("di-plus:test:k"); verify(raw).updateTimeout("di-plus:test:k",20); verify(raw).setObject("di-plus:test:o",List.of("a"),10); verify(raw).getObject("di-plus:test:o"); verify(raw).getObject("di-plus:test:o",List.class); verify(raw).updateObject("di-plus:test:o",List.of("b")); verify(raw).deleteObject("di-plus:test:o"); verify(raw).getObjectTimeout("di-plus:test:o"); verify(raw).updateObjectTimeout("di-plus:test:o",30);
        when(raw.searchData("di-plus:test:Authorization:admin:","",0,10,true)).thenReturn(List.of("di-plus:test:Authorization:admin:token:a"));
        assertEquals(List.of("Authorization:admin:token:a"),dao.searchData("Authorization:admin:","",0,10,true));
    }
}

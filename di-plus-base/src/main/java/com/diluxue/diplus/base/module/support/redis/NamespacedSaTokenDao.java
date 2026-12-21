package com.diluxue.diplus.base.module.support.redis;
import cn.dev33.satoken.dao.SaTokenDao;
import cn.dev33.satoken.dao.auto.SaTokenDaoBySessionFollowObject;
import java.util.List;
/** 在持久化边界隔离 Sa-Token；序列化及 TTL 仍交由原 DAO。 @author Codex @since 2026/10/21 */
public final class NamespacedSaTokenDao implements SaTokenDaoBySessionFollowObject {
    /** 已由框架配置的真实存储。 */
    private final SaTokenDao delegate;
    /** 当前应用与环境的完整前缀。 */
    private final String prefix;
    /** 构造隔离存储。执行流程：保存原存储及可信前缀。 @param delegate 原 DAO @param prefix 应用环境前缀 */
    public NamespacedSaTokenDao(SaTokenDao delegate, String prefix) { this.delegate=delegate; this.prefix=prefix; }
    /** 转换原生框架键。执行流程：在原键前追加唯一前缀。 @param key 原键 @return 隔离键 */
    private String key(String key) { return prefix + key; }
    /** 读取字符串。执行流程：转换键 -> 委托读取。 */
    public String get(String k) { return delegate.get(key(k)); }
    /** 保存字符串。执行流程：转换键 -> 委托原 TTL 写入。 */
    public void set(String k,String v,long t) { delegate.set(key(k),v,t); }
    /** 更新字符串。执行流程：转换键 -> 保持原 TTL 更新。 */
    public void update(String k,String v) { delegate.update(key(k),v); }
    /** 删除字符串。执行流程：转换键 -> 删除目标。 */
    public void delete(String k) { delegate.delete(key(k)); }
    /** 读取字符串 TTL。执行流程：转换键 -> 返回原 TTL 语义。 */
    public long getTimeout(String k) { return delegate.getTimeout(key(k)); }
    /** 续期字符串。执行流程：转换键 -> 使用框架单位续期。 */
    public void updateTimeout(String k,long t) { delegate.updateTimeout(key(k),t); }
    /** 读取对象。执行流程：转换键 -> 使用原序列化器读取。 */
    public Object getObject(String k) { return delegate.getObject(key(k)); }
    /** 读取指定对象。执行流程：转换键 -> 按原类型读取。 */
    public <T> T getObject(String k,Class<T> c) { return delegate.getObject(key(k),c); }
    /** 保存对象。执行流程：转换键 -> 原序列化器写入。 */
    public void setObject(String k,Object v,long t) { delegate.setObject(key(k),v,t); }
    /** 更新对象。执行流程：转换键 -> 保留 TTL 更新。 */
    public void updateObject(String k,Object v) { delegate.updateObject(key(k),v); }
    /** 删除对象。执行流程：转换键 -> 删除目标。 */
    public void deleteObject(String k) { delegate.deleteObject(key(k)); }
    /** 读取对象 TTL。执行流程：转换键 -> 返回框架 TTL。 */
    public long getObjectTimeout(String k) { return delegate.getObjectTimeout(key(k)); }
    /** 续期对象。执行流程：转换键 -> 委托续期。 */
    public void updateObjectTimeout(String k,long t) { delegate.updateObjectTimeout(key(k),t); }
    /** 搜索本命名空间。执行流程：限定原搜索前缀 -> 原 DAO 分页排序 -> 剥除隔离前缀返回框架原生键。 */
    public List<String> searchData(String p,String keyword,int start,int size,boolean asc) {
        // 原 DAO 负责排序及分页；返回原生键使框架后续删除不会重复拼接前缀。
        return delegate.searchData(key(p),keyword,start,size,asc).stream().map(k -> k.substring(prefix.length())).toList();
    }
}

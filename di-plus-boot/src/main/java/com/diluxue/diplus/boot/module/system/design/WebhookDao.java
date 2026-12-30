package com.diluxue.diplus.boot.module.system.design;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/** 系统管理的密封配置、版本校验和一次性投递队列。 */
@Mapper
public interface WebhookDao {
    record Config(Long id,String resource,String category,String name,String sealed,boolean disabled,int version) {}
    record Event(Long id,String requestId,Long hookId,int hookVersion,String resource,String button,int count,
                 String result,String envelope,String keyId,int revision,Long actor) {}
    record Summary(String requestId,String name,String category,String resource,String button,int count,String result,String time) {}
    /** 来源应用核验所需最小投影，不返回凭据、代办或个人资料。 */
    record Receiver(Long id, String appId, Long account, Integer version) {}
    /** 订阅配置按拥有的详情路由分组选项，展示名称仍由服务裁剪。 */
    record ReceiverRoute(String route, String appId, String name) {}

    /**
     * 按公开应用标识读取已启用且已签发的来源应用。
     * @param appId 订阅密封的唯一来源标识
     * @return 可用应用及版本，失效时为空
     */
    Receiver receiver(@Param("appId") String appId);

    /** @return 已启用来源应用与外部已办详情路由的授权关系，避免逐模块查询 */
    List<ReceiverRoute> receiverRoutes();
    /**
     * 仅按专用账号唯一键取仍启用的应用版本。撤权、换密钥或停用后的待发消息不可投递。
     * @param account 应用专用账号，不使用代办人员主键
     * @return 当前版本，已停用或不存在时为空
     */
    Integer applicationVersion(@Param("account") Long account);
    String dictionaryLabel(@Param("id") Long id,@Param("code") String code);
    List<Config> list(@Param("resource") String resource);
    /** 按唯一资源前缀索引读取启用的订阅，避免每个接收方单独加载配置。 */
    List<Config> subscriptions(@Param("resource") String resource);
    /** 检查回写请求是否复用了本系统发出的事件编号，按请求唯一键查找。 */
    boolean issued(@Param("requestId") String requestId);
    Config get(@Param("id") long id);
    int add(@Param("c") Config c,@Param("user") Long user);
    int update(@Param("c") Config c,@Param("user") Long user);
    int status(@Param("id") Long id,@Param("version") int version,@Param("disabled") boolean disabled,@Param("user") Long user);
    void enqueue(Event event);
    List<Long> pending(@Param("keyId") String keyId);
    int claim(@Param("id") long id);
    Event event(@Param("id") long id);
    void finish(@Param("id") long id,@Param("result") String result);
    void expire();
    List<Summary> logs(@Param("id") Long id,@Param("resource") String resource);
}

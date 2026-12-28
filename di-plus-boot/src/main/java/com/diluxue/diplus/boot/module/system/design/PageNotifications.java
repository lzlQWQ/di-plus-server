package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** 仅向运维配置的完整地址投递，不接受浏览器 URL、表达式、请求头或任意载荷。 */
@Service
@Slf4j
public class PageNotifications {
    private final PageDesignDao dao;
    private final SnowflakeIdGenerator ids;
    private final Map<String,URI> destinations = new TreeMap<>();
    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3))
            .followRedirects(HttpClient.Redirect.NEVER).build();

    public PageNotifications(PageDesignDao dao, SnowflakeIdGenerator ids, Environment environment) {
        this.dao = dao;
        this.ids = ids;
        Binder.get(environment).bind("diplus.page-hooks", Bindable.mapOf(String.class,String.class))
                .orElse(Map.of()).forEach((key,value) -> {
                    URI uri = URI.create(value);
                    if (!key.matches("[a-zA-Z0-9_-]{1,64}") || uri.getHost()==null || uri.getUserInfo()!=null
                            || uri.getFragment()!=null || !("https".equals(uri.getScheme())
                            || ("http".equals(uri.getScheme()) && "127.0.0.1".equals(uri.getHost())))) {
                        throw new IllegalArgumentException("请检查通知目标配置");
                    }
                    destinations.put(key,uri);
                });
    }

    Set<String> targets() {
        return Set.copyOf(destinations.keySet());
    }

    boolean supported(String resource,String action) {
        if (Set.of("create","update","delete","updateStatus","updateCategory","manual").contains(action)) return true;
        return "productItem".equals(resource)
                ? Set.of("generateSkus","updateSkuStatus","updatePrices","updatePriceApproval","updateMappings","updatePictures").contains(action)
                : "updateReferences".equals(action);
    }

    void enqueue(String resource,PageDesignService.Action action,List<Long> records) {
        // 兼容别名操作与新版映射通知分开授权，保存档案的权限不能直接触发外发。
        RequestUtil.requireOpenRoute(PageModule.valueOf(resource).webhookRoute(true));
        boolean configured = destinations.containsKey(action.target());
        PageDesignService.require(!records.isEmpty() && (configured || !"manual".equals(action.trigger())));
        var event = new PageDesignDao.Event(ids.nextLongId(),resource,action.trigger(),action.target(),
                String.join(",",records.stream().distinct().map(Object::toString).toList()));
        dao.enqueue(event,RequestUtil.getRequestUserId());
        if (!configured) dao.transition(event.id(),"PENDING","NOT_CONFIGURED");
    }

    /**
     * 仅处理已提交的事件，不自动重发。
     * 回收超时任务 -> 按事件号领取 -> 目标下线时标记缺失，否则投递并记录响应码。
     * 并发领取失败时跳过，响应不确定时标记 UNKNOWN，中断后结束本轮。
     */
    @Scheduled(fixedDelay = 3000, initialDelay = 8000)
    public void dispatch() {
        // 最后一个目标移除后也要回收旧事件，避免恢复配置时将积压的通知投向新地址。
        dao.expire();
        // 每轮只读一批已提交的待处理事件，多个实例可能同时看到相同记录。
        for (var event : dao.pending()) {
            // 只有成功取得发送权的实例可以执行网络请求。
            if (dao.transition(event.id(),"PENDING","SENDING")!=1) continue;
            // 记录结果码，不保存对端响应内容或地址。
            String result;
            try {
                // 以当前实例的服务端配置解析别名，空配置与单个目标缺失均不外发。
                URI uri = destinations.get(event.target());
                if (uri==null) {
                    result = "NOT_CONFIGURED";
                } else {
                    // 事件号以字符串同时放入请求头与正文，便于接收端核对和去重。
                    String key = event.id().toString();
                    // 仅包含固定元数据和字符串主键，避免发送未授权字段或丢失长整数精度。
                    String body = json.writeValueAsString(Map.of("eventId",key,"resource",event.resource(),
                            "action",event.action(),"recordIds",event.ids().split(",")));
                    // 限制单次请求等待时间，沿用禁止重定向的客户端。
                    var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5))
                            .header("Content-Type","application/json").header("X-Request-Id",key)
                            .POST(HttpRequest.BodyPublishers.ofString(body)).build();
                    // 对端拒绝时同样保留原始状态码，以免误报成功。
                    result = "HTTP_"+client.send(request,HttpResponse.BodyHandlers.discarding()).statusCode();
                }
            } catch (InterruptedException ex) {
                // 请求可能已到达接收方，恢复中断标记并保留不确定结果。
                Thread.currentThread().interrupt();
                result = "UNKNOWN";
            } catch (Exception ex) {
                // 异常消息可能含有地址参数，仅记录用于核查的事件号。
                log.warn("页面通知未取得响应，事件号 {}",event.id());
                result = "UNKNOWN";
            }
            // 条件更新不能覆盖其他实例已经回收的超时结果。
            dao.transition(event.id(),"SENDING",result);
            // 已被中断时停止领取下一条任务。
            if (Thread.currentThread().isInterrupted()) return;
        }
    }
}

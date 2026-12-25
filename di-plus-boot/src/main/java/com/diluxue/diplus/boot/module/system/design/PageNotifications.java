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
        boolean configured = destinations.containsKey(action.target());
        PageDesignService.require(!records.isEmpty() && (configured || !"manual".equals(action.trigger())));
        var event = new PageDesignDao.Event(ids.nextLongId(),resource,action.trigger(),action.target(),
                String.join(",",records.stream().distinct().map(Object::toString).toList()));
        dao.enqueue(event,RequestUtil.getRequestUserId());
        if (!configured) dao.transition(event.id(),"PENDING","NOT_CONFIGURED");
    }

    /** 仅领取一次，未收到明确响应的请求不可盲目重放。轮询只处理已提交事件。 */
    @Scheduled(fixedDelay = 3000, initialDelay = 8000)
    public void dispatch() {
        if (destinations.isEmpty()) return;
        dao.expire();
        for (var event : dao.pending()) {
            if (dao.transition(event.id(),"PENDING","SENDING")!=1) continue;
            String result;
            try {
                URI uri = destinations.get(event.target());
                if (uri==null) {
                    result = "NOT_CONFIGURED";
                } else {
                    String key = event.id().toString();
                    String body = json.writeValueAsString(Map.of("eventId",key,"resource",event.resource(),
                            "action",event.action(),"recordIds",event.ids().split(",")));
                    var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5))
                            .header("Content-Type","application/json").header("X-Request-Id",key)
                            .POST(HttpRequest.BodyPublishers.ofString(body)).build();
                    result = "HTTP_"+client.send(request,HttpResponse.BodyHandlers.discarding()).statusCode();
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                result = "UNKNOWN";
            } catch (Exception ex) {
                log.warn("页面通知未取得响应，事件号 {}",event.id());
                result = "UNKNOWN";
            }
            dao.transition(event.id(),"SENDING",result);
            if (Thread.currentThread().isInterrupted()) return;
        }
    }
}

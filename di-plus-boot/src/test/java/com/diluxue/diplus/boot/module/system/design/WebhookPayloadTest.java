package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.net.InetAddress;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.diluxue.diplus.boot.module.system.design.WebhookPayload.*;
import static com.diluxue.diplus.boot.module.system.design.WebhookService.*;

class WebhookPayloadTest {
    private final ObjectMapper json=new ObjectMapper();
    private final WebhookPayload mapper=new WebhookPayload(json,null,null,null);
    private final PageDesignService.Schema schema=new PageDesignService.Schema(1,List.of(),List.of(),null);
    private final Map<String,Source> fields=Map.of("id",new Source("id","主键","String"),
            "disabledFlag",new Source("disabledFlag","状态","Boolean"),"records",new Source("records","主记录","ARRAY"),
            "sizes",new Source("sizes","款码","ARRAY"),"sizes.name",new Source("sizes.name","尺码","String"));
    private final List<Node> template=List.of(new Node("req","REQUEST_ID",null,null,null),
            new Node("data","ARRAY","records",null,List.of(new Node("id","RAW","id",null,null),
                    new Node("状态","DISPLAY","disabledFlag",null,null),
                    new Node("明细","ARRAY","sizes",null,List.of(new Node("码","RAW","sizes.name",null,null))))));
    private final Object row=Map.of("id","999999999999999991","disabledFlag",false,
            "sizes",List.of(Map.of("id","10","name","M"),Map.of("id","20","name","L")));
    @Test void nestedArrayAndSelection() throws Exception {
        mapper.validate(template,fields,"",0,new int[1]);
        var result=json.readTree(mapper.render(template,List.of(row),schema,new Selection("sizes",List.of("20")),"unique","manual"));
        assertEquals("unique",result.get("req").asText());
        var first=result.at("/data/0");
        assertEquals("999999999999999991",first.get("id").asText());
        assertEquals("启用",first.get("状态").asText());
        assertEquals(1,first.get("明细").size());
        assertEquals("L",first.at("/明细/0/码").asText());
        assertEquals(2,json.readTree(mapper.render(template,List.of(row,row),schema,null,"uuid","manual")).get("data").size());
    }
    @Test void inheritedSpecAndUnitFields() {
        var access=mock(com.diluxue.diplus.base.common.permission.FieldAccess.class);
        when(access.canView(anyString(),anyString())).thenReturn(true);
        var sources=new WebhookPayload(json,access,null,null).catalog("materialAccessory",schema);
        assertTrue(sources.containsKey("specs.name"));
        assertTrue(sources.keySet().stream().anyMatch(k->k.startsWith("units.")));
        assertFalse(sources.keySet().stream().anyMatch(k->k.contains("submitted")));
    }
    @Test void noPartialBatch(){
        for(var ids:List.of(List.of("10","99"),List.of("20","20"),List.<String>of()))
            assertThrows(BusinessException.class,()->mapper.render(template,List.of(row),schema,new Selection("sizes",ids),"req","manual"));
        var limited=new HashMap<>(fields);
        limited.remove("sizes.name");
        assertThrows(BusinessException.class,()->mapper.validate(template,limited,"",0,new int[1]));
        assertThrows(BusinessException.class,()->mapper.validate(List.of(new Node("n","RAW","sizes.name",null,null)),fields,"",0,new int[1]));
    }
    @Test void headerSafetyAndPrivacy(){
        Map<String,String> previous=Map.of("Authorization","example");
        assertEquals(previous,mergeHeaders(List.of(new Header("Authorization","")),previous));
        for(String key:List.of("Host","x-Request-ID","X-Forwarded-For","Connection","Cookie","Content-Length","bad key"))
            assertThrows(BusinessException.class,()->mergeHeaders(List.of(new Header(key,"no")),previous));
        assertThrows(BusinessException.class,()->mergeHeaders(List.of(new Header("x","a"),new Header("X","b")),previous));
        assertThrows(BusinessException.class,()->mergeHeaders(List.of(new Header("x","a\r\n")),previous));
    }
    @Test void publicHttpsOnly() throws Exception{
        for(String address:List.of("127.0.0.1","10.1.1.1","169.254.169.254","::1","fd00::1","100.64.0.2","192.168.0.1","2001:db8::1"))
            assertFalse(WebhookTransport.external(InetAddress.getByName(address)));
        for(String url:List.of("http://localhost","https://127.0.0.1","https://[::1]","https://a@localhost","abc def"))
            assertThrows(BusinessException.class,()->WebhookTransport.validate(url));
    }
    @Test void deliveryRechecksSessionBeforePosting() throws Exception {
        var dao=mock(WebhookDao.class);
        var transport=mock(WebhookTransport.class);
        var pages=mock(PageDesignDao.class);
        var redis=mock(com.diluxue.diplus.base.module.support.redis.RedisService.class);
        var service=new WebhookService(redis,dao,transport,mapper,pages,null,null,null,null,null,null);
        when(transport.keyId()).thenReturn("local");
        when(dao.pending("local")).thenReturn(List.of(1L,3L));
        when(dao.claim(anyLong())).thenReturn(1);
        for(long id:List.of(1L,3L)){
            when(dao.event(id)).thenReturn(new WebhookDao.Event(id,"req"+id,2L,1,"productItem","btn",1,"SENDING","test","local",1,2L));
            when(transport.open("event:"+id,"test")).thenReturn(json.writeValueAsBytes(Map.of(
                    "account",5,"accountGeneration","app","actorGeneration","original","body","e30=")));
        }
        when(dao.get(2L)).thenReturn(new WebhookDao.Config(2L,"productItem","group","name","sealed",false,1));
        when(pages.current("productItem")).thenReturn(new PageDesignDao.Page("productItem",1,"{\"fields\":[],\"actions\":[]}"));
        when(transport.open("config:2","sealed")).thenReturn(json.writeValueAsBytes(new Secret("https://example.org",Map.of(),template)));
        when(redis.getOrInitLoginGeneration(2L)).thenReturn("original","revoked");
        when(redis.getOrInitLoginGeneration(5L)).thenReturn("app");
        when(transport.post(any(),any(),any(),any())).thenReturn("HTTP_204");
        service.dispatch();
        verify(dao).finish(1L,"HTTP_204");
        verify(dao).finish(3L,"CANCELLED");
        verify(transport,times(1)).post(any(),any(),any(),any());
    }
    @Test void cancelledOrClaimedRowsNeverSentTwice() throws Exception {
        var dao=mock(WebhookDao.class);
        var transport=mock(WebhookTransport.class);
        var pages=mock(PageDesignDao.class);
        var service=new WebhookService(null,dao,transport,mapper,pages,null,null,null,null,null,null);
        when(transport.keyId()).thenReturn("local");
        when(dao.pending("local")).thenReturn(List.of(1L));
        when(dao.claim(1L)).thenReturn(1,0);
        when(dao.event(1L)).thenReturn(new WebhookDao.Event(1L,"req",2L,1,"productItem","btn",1,"SENDING","test","local",1,2L));
        when(dao.get(2L)).thenReturn(new WebhookDao.Config(2L,"productItem","group","name","sealed",true,1));
        service.dispatch();
        service.dispatch();
        verify(dao).finish(1L,"CANCELLED");
        verify(transport,never()).post(any(),any(),any(),any());
    }
}

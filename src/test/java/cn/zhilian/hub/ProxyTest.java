package cn.zhilian.hub;

import cn.zhilian.hub.common.BizException;
import cn.zhilian.hub.entity.*;
import cn.zhilian.hub.repository.*;
import cn.zhilian.hub.security.*;
import cn.zhilian.hub.service.impl.*;
import cn.zhilian.hub.proxy.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProxyTest {
    private final ObjectMapper json=new ObjectMapper();

    @Test void expiredDisabledEmptyAndMissingKeyAreRejected() {
        ApiKeyRepository keys=mock(ApiKeyRepository.class);
        AccountRepository users=mock(AccountRepository.class);
        KeyServiceImpl service=new KeyServiceImpl(keys,users,null,null);
        var key=new ApiKey();
        key.userId=1L;
        when(keys.findByDigest(Secrets.digest("sk-test"))).thenReturn(Optional.of(key));
        var user=new Account();
        user.enabled=true;
        user.balance=5;
        when(users.findById(1L)).thenReturn(Optional.of(user));
        assertEquals(401,assertThrows(BizException.class,()->service.authorize(null)).status);
        String auth="Bearer sk-test";
        assertEquals(401,assertThrows(BizException.class,()->service.authorize(auth)).status);
        key.enabled=true;
        key.expiresAt=LocalDateTime.now().minusMinutes(1);
        assertEquals(401,assertThrows(BizException.class,()->service.authorize(auth)).status);
        key.expiresAt=null;
        key.spent=key.quota=10;
        assertEquals(429,assertThrows(BizException.class,()->service.authorize(auth)).status);
        key.quota=0;
        assertSame(key,service.authorize(auth));
        user.balance=0;
        assertEquals(402,assertThrows(BizException.class,()->service.authorize(auth)).status);
    }

    @Test void priorityPrecedesWeightAndNamesMatchExactly() {
        ChannelRepository repo=mock(ChannelRepository.class);
        var first=new Channel();
        first.models="gpt-4o-mini,gpt-4o";
        first.weight=1000;
        var top=new Channel();
        top.priority=1;
        top.weight=1;
        top.models="gpt-4o";
        when(repo.findByEnabledTrue()).thenReturn(List.of(first,top));
        var router=new Router(repo,null);
        assertSame(top,router.select("gpt-4o"));
        assertSame(first,router.select("gpt-4o-mini"));
        assertEquals(503,assertThrows(BizException.class,()->router.select("gpt")).status);
    }

    @Test void mockStreamReconstructsJsonAndPreservesUnicode() throws Exception {
        var request=json.createObjectNode().put("model","gpt-4o");
        request.putArray("messages").addObject().put("role","user").put("content","你好 🚀");
        MockUpstream mock=new MockUpstream(json);
        var normal=mock.complete(null,request,chunk->fail());
        List<ObjectNode> chunks=new ArrayList<>();
        var stream=mock.complete(null,request.put("stream",true),chunks::add);
        StringBuilder text=new StringBuilder();
        chunks.forEach(c->text.append(c.at("/choices/0/delta/content").asText("")));
        assertEquals("stop",chunks.get(chunks.size()-1).at("/choices/0/finish_reason").asText());
        assertEquals(normal.body().at("/choices/0/message/content").asText(),text.toString());
        assertTrue(text.toString().contains("🚀"));
        assertEquals(normal.usage(),stream.usage());
    }

    @Test void pricingRejectsOverflow() {
        AiModel model=new AiModel();
        model.inputRate=5;
        model.outputRate=15;
        assertEquals(70,new Usage(8,2,false).price(model));
        assertThrows(ArithmeticException.class,()->new Usage(Long.MAX_VALUE,0,false).price(model));
    }
}

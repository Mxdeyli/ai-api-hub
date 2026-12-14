package cn.zhilian.hub;

import cn.zhilian.hub.entity.Channel;
import cn.zhilian.hub.proxy.*;
import cn.zhilian.hub.security.Secrets;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

class RealUpstreamTest {
    @Test void forwardsBearerJsonAndSseViaLoopback() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        var json=new ObjectMapper();
        var received=new AtomicReference<String>();
        server.createContext("/v1/chat/completions",exchange->{
            try(exchange) {
                received.set(exchange.getRequestHeaders().getFirst("Authorization"));
                boolean stream=json.readTree(exchange.getRequestBody()).path("stream").asBoolean();
                String usage="{\"prompt_tokens\":17,\"completion_tokens\":8}";
                String payload=stream?
                    ": ping\r\n\r\ndata: {\"choices\":[{\"delta\":{\"content\":\"好\"}}]}\r\n\r\n"+
                    "data: {\"choices\":[],\"usage\":"+usage+"}\n\ndata: [DONE]\n\n":
                    "{\"choices\":[{\"message\":{\"content\":\"好\"}}],\"usage\":"+usage+"}";
                byte[] body=payload.getBytes(UTF_8);
                exchange.getResponseHeaders().set("Content-Type",stream?"text/event-stream":"application/json");
                exchange.sendResponseHeaders(200,body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        try {
            var vault=new Secrets("a-test-secret-with-more-than-32-chars");
            var adapter=new RealUpstream(json,vault);
            var channel=new Channel();
            channel.baseUrl="http://127.0.0.1:"+server.getAddress().getPort()+"/v1";
            channel.ciphertext=vault.encrypt("sk-upstream-example");
            var request=json.createObjectNode().put("model","gpt-4o");
            var normal=adapter.complete(channel,request,c->fail());
            assertEquals("Bearer sk-upstream-example",received.get());
            assertEquals("好",normal.body().at("/choices/0/message/content").asText());
            var chunks=new ArrayList<ObjectNode>();
            var streamed=adapter.complete(channel,request.put("stream",true),chunks::add);
            assertEquals(1,chunks.size());
            assertEquals("好",chunks.get(0).at("/choices/0/delta/content").asText());
            assertEquals(new Usage(17,8,false),streamed.usage());
            assertEquals(normal.usage(),streamed.usage());
        } finally { server.stop(0); }
    }
}

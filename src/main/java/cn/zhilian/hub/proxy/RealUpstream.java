package cn.zhilian.hub.proxy;

import cn.zhilian.hub.entity.Channel;
import cn.zhilian.hub.security.Secrets;
import cn.zhilian.hub.common.BizException;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.springframework.stereotype.Component;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import java.io.*;
import java.nio.charset.StandardCharsets;
import static cn.zhilian.hub.common.BizException.require;

@Component
public class RealUpstream implements Upstream {
    private final RestClient client;
    private final ObjectMapper json;
    private final Secrets secrets;

    public RealUpstream(ObjectMapper json,Secrets secrets) {
        this.json=json;
        this.secrets=secrets;
        var factory=new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(8000);
        factory.setReadTimeout(60000);
        client=RestClient.builder().requestFactory(factory).build();
    }
    @Override public Reply complete(Channel channel,ObjectNode request,Sink sink) {
        boolean stream=request.path("stream").asBoolean(false);
        return client.post().uri(java.net.URI.create(channel.baseUrl+"/chat/completions"))
                .headers(h->h.setBearerAuth(secrets.decrypt(channel.ciphertext)))
                .contentType(MediaType.APPLICATION_JSON)
                .accept(stream?MediaType.TEXT_EVENT_STREAM:MediaType.APPLICATION_JSON)
                .body(request).exchange((req,res)->{
                    if(!res.getStatusCode().is2xxSuccessful())
                        throw new BizException(502,"上游返回 HTTP "+res.getStatusCode().value());
                    if(stream) return readStream(res.getBody(),request,sink);
                    ObjectNode body=json.readValue(res.getBody(),ObjectNode.class);
                    require(body.path("choices").isArray() && !body.path("choices").isEmpty(),502,"上游未返回有效响应");
                    return new Reply(body,Usage.read(body.path("usage"),request,body.path("choices").toString()));
                });
    }

    // 按 SSE 事件边界拼接 data 行。先完成账务处理，再由网关发送结束标识。
    private Reply readStream(InputStream input,ObjectNode request,Sink sink) throws IOException {
        BufferedReader reader=new BufferedReader(new InputStreamReader(input,StandardCharsets.UTF_8));
        StringBuilder data=new StringBuilder(),output=new StringBuilder();
        ObjectNode last=null;
        JsonNode usage=MissingNode.getInstance();
        boolean done=false,finished=false;
        for(String line;(line=reader.readLine())!=null;) {
            if(line.startsWith("data:")) data.append(line.substring(5).stripLeading()).append('\n');
            if(!line.isEmpty() || data.isEmpty()) continue;
            String event=data.toString().trim();
            data.setLength(0);
            if(event.equals("[DONE]")) { done=true; break; }
            ObjectNode chunk=json.readValue(event,ObjectNode.class);
            require(!chunk.has("error"),502,"上游流式请求失败");
            if(chunk.hasNonNull("usage")) usage=chunk.get("usage");
            if(chunk.path("choices").isEmpty()) continue;
            last=chunk;
            for(JsonNode c:chunk.path("choices")) {
                JsonNode delta=c.path("delta");
                output.append(delta.path("content").asText("")).append(delta.path("reasoning_content").asText(""));
                if(delta.hasNonNull("tool_calls")) output.append(delta.get("tool_calls"));
                if(c.hasNonNull("finish_reason")) finished=true;
            }
            sink.send(chunk);
        }
        require(last!=null && (done || finished),502,"上游流意外中止");
        return new Reply(last,Usage.read(usage,request,output.toString()));
    }
}

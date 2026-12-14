package cn.zhilian.hub.proxy;

import cn.zhilian.hub.entity.Channel;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.locks.LockSupport;

@Component
public record MockUpstream(ObjectMapper json) implements Upstream {
    @Override public Reply complete(Channel channel,ObjectNode request,Sink sink) throws IOException {
        JsonNode messages=request.path("messages");
        String question=messages.get(messages.size()-1).path("content").asText("多模态消息");
        String model=request.path("model").asText();
        String preview=question.substring(0,question.offsetByCodePoints(0,Math.min(80,question.codePointCount(0,question.length()))));
        String answer="你好！我是 "+model+" 的本地仿真助手。\n\n你刚才发送了「"+preview+"」。\n"+
                "本次请求已通过令牌校验和渠道路由，共收到 "+messages.size()+" 条消息。"+
                "这是演示回复，未连接外部模型。你可以在调用日志中查看本次用量。";
        boolean stream=request.path("stream").asBoolean();
        ObjectNode base=json.createObjectNode().put("id","chatcmpl-"+UUID.randomUUID())
                .put("object",stream?"chat.completion.chunk":"chat.completion")
                .put("created",Instant.now().getEpochSecond()).put("model",model);
        ObjectNode choice=base.putArray("choices").addObject().put("index",0).putNull("finish_reason");
        ObjectNode message=choice.putObject(stream?"delta":"message").put("role","assistant");
        if(stream) {
            sink.send(base.deepCopy());
            message.removeAll();
            for(int cp:answer.codePoints().toArray()) {
                LockSupport.parkNanos(12500000L);
                if(Thread.currentThread().isInterrupted()) throw new IOException("interrupted");
                message.put("content",Character.toString(cp));
                sink.send(base.deepCopy());
            }
            message.removeAll();
        } else message.put("content",answer);
        choice.put("finish_reason","stop");
        if(stream) sink.send(base.deepCopy());
        return new Reply(base,Usage.read(MissingNode.getInstance(),request,answer));
    }
}

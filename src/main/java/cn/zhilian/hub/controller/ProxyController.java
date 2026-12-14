package cn.zhilian.hub.controller;

import cn.zhilian.hub.entity.*;
import cn.zhilian.hub.proxy.*;
import cn.zhilian.hub.service.*;
import cn.zhilian.hub.repository.CallLogRepository;
import cn.zhilian.hub.common.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.*;
import java.io.*;
import java.time.LocalDateTime;
import java.util.*;
import static cn.zhilian.hub.common.BizException.require;

@RestController
@RequestMapping("/v1")
public record ProxyController(KeyService keys, Router router, MockUpstream mock, RealUpstream real,
                              BillingService billing,ObjectMapper json) {
    @GetMapping("/models")
    public Object models(@RequestHeader(value="Authorization",required=false) String auth) {
        var key=keys.authorize(auth);
        var channels=router.channels().findByEnabledTrue();
        return Map.of("object","list","data",router.catalog().stream()
                .filter(m->router.available(m,channels) && (key.models.isEmpty() || Router.contains(key.models,m.code)))
                .map(m->Map.of("id",m.code,"object","model","created",0,"owned_by",m.vendor)).toList());
    }

    @PostMapping("/chat/completions")
    public void chat(@RequestHeader(value="Authorization",required=false) String auth,
                     @RequestBody ObjectNode request,HttpServletResponse response) throws IOException {
        long start=System.nanoTime();
        ApiKey key=keys.authorize(auth);
        String code=request.path("model").asText("");
        require(!code.isBlank() && code.length()<=100,400,"需要有效的 model");
        var log=new CallLog();
        log.userId=key.userId;
        log.keyId=key.id;
        log.trace=UUID.randomUUID().toString();
        log.model=code;
        response.setHeader("X-Request-Id",log.trace);
        response.setHeader("Cache-Control","no-store");
        boolean stream=request.path("stream").asBoolean(false);
        Upstream.Reply reply;
        try {
            validate(request);
            require(key.models.isEmpty() || Router.contains(key.models,code),403,"令牌未授权此模型");
            AiModel model=router.models().findByCode(code).filter(m->m.enabled && m.code.equals(code))
                    .orElseThrow(()->new BizException(404,"模型未上架"));
            Channel channel=router.select(code);
            log.channelId=channel.id;
            Upstream upstream="MOCK_DEMO".equals(channel.kind)?mock:real;
            if(stream) {
                response.setContentType("text/event-stream;charset=UTF-8");
                response.setHeader("X-Accel-Buffering","no");
            }
            reply=upstream.complete(channel,request,chunk->event(response,chunk));
            log.promptTokens=reply.usage().prompt();
            log.completionTokens=reply.usage().completion();
            log.detail=channel.kind+(reply.usage().estimated()?" · 模拟或估算用量":" · 上游实际用量");
            log.latency=elapsed(start);
            log.createdAt=LocalDateTime.now();
            billing.settle(log,model);
        } catch(Exception ex) {
            var error=ex instanceof BizException b ? b : new BizException(502,"请求处理失败，请检查上游连接或结算配置");
            log.status=error.status;
            log.detail=error.getMessage();
            log.latency=elapsed(start);
            log.createdAt=LocalDateTime.now();
            billing.failure(log);
            if(!response.isCommitted()) {
                response.reset();
                response.setHeader("X-Request-Id",log.trace);
                throw error;
            }
            event(response,GlobalExceptionHandler.openError(error.status,error.getMessage()));
            event(response,"[DONE]");
            return;
        }
        ObjectNode body=reply.body();
        if(stream) {
            if(request.path("stream_options").path("include_usage").asBoolean()) {
                ObjectNode tail=json.createObjectNode();
                for(String attr:List.of("id","object","model","created")) tail.set(attr,body.path(attr));
                tail.putArray("choices");
                addUsage(tail,reply.usage(),log);
                event(response,tail);
            }
            event(response,"[DONE]");
        } else {
            addUsage(body,reply.usage(),log);
            response.setContentType("application/json;charset=UTF-8");
            json.writeValue(response.getOutputStream(),body);
        }
    }

    private void validate(ObjectNode request) {
        JsonNode messages=request.path("messages");
        require(messages.isArray() && !messages.isEmpty(),400,"messages 不能为空");
        for(var item:messages)
            require(item.isObject() && !item.path("role").asText("").isBlank()
                    && (item.has("content") || item.has("tool_calls")),400,"消息格式无效");
        require(!request.has("stream") || request.get("stream").isBoolean(),400,"stream 必须是布尔值");
        JsonNode t=request.get("temperature");
        require(t==null || (t.isNumber() && t.asDouble()>=0 && t.asDouble()<=2),400,"temperature 范围为 0 到 2");
    }
    private long elapsed(long start) { return (System.nanoTime()-start)/1000000; }
    private void addUsage(ObjectNode body,Usage usage,CallLog log) {
        if(!body.path("usage").isObject()) body.putObject("usage");
        usage.write((ObjectNode)body.get("usage"));
        body.putObject("hub").put("cost",log.cost).put("latency_ms",log.latency)
                .put("request_id",log.trace).put("estimated",usage.estimated());
    }
    private void event(HttpServletResponse response,Object value) throws IOException {
        PrintWriter writer=response.getWriter();
        writer.write("data: "+(value instanceof String s?s:json.writeValueAsString(value))+"\n\n");
        writer.flush();
        if(writer.checkError()) throw new IOException("客户端断开");
    }
}

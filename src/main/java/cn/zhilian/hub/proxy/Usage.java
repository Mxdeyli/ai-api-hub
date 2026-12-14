package cn.zhilian.hub.proxy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import cn.zhilian.hub.entity.AiModel;
import static cn.zhilian.hub.common.BizException.require;

public record Usage(long prompt,long completion,boolean estimated) {
    public long price(AiModel model) {
        return Math.addExact(Math.multiplyExact(prompt,model.inputRate),Math.multiplyExact(completion,model.outputRate));
    }
    public static long estimate(String text) {
        return Math.max(1,(text.codePointCount(0,text.length())+2L)/3);
    }
    public static Usage read(JsonNode usage,JsonNode request,String output) {
        if(usage.path("prompt_tokens").canConvertToLong() && usage.path("completion_tokens").canConvertToLong()) {
            long p=usage.get("prompt_tokens").asLong(),c=usage.get("completion_tokens").asLong();
            require(p>=0 && c>=0 && p<=1000000000L && c<=1000000000L,502,"上游用量异常");
            if(p+c>0) return new Usage(p,c,false);
        }
        return new Usage(estimate(request.path("messages").toString()),estimate(output),true);
    }
    public void write(ObjectNode node) {
        node.put("prompt_tokens",prompt).put("completion_tokens",completion).put("total_tokens",prompt+completion);
    }
}

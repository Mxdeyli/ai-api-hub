package cn.zhilian.hub.proxy;

import cn.zhilian.hub.entity.*;
import cn.zhilian.hub.repository.*;
import cn.zhilian.hub.common.BizException;
import org.springframework.stereotype.Component;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import static cn.zhilian.hub.common.BizException.require;

@Component
public record Router(ChannelRepository channels,AiModelRepository models) {
    public static boolean contains(String csv,String code) {
        return Arrays.asList(csv.split(",")).contains(code);
    }
    public void validate(String csv) {
        if(csv.isEmpty()) return;
        Set<String> names=new HashSet<>();
        models.findAll().forEach(m->names.add(m.code));
        for(String code:csv.split(",",-1)) require(names.contains(code),400,"模型名无效");
    }
    public List<AiModel> catalog() {
        return models.findAll(org.springframework.data.domain.Sort.by("id"));
    }
    public boolean available(AiModel m,List<Channel> list) {
        return m.enabled && list.stream().anyMatch(c->c.enabled && contains(c.models,m.code));
    }
    public Channel select(String code) {
        var candidates=channels.findByEnabledTrue().stream().filter(c->contains(c.models,code)).toList();
        int top=candidates.stream().mapToInt(c->c.priority).max()
                .orElseThrow(()->new BizException(503,"暂无可用渠道"));
        long total=candidates.stream().filter(c->c.priority==top).mapToLong(c->c.weight).sum();
        long slot=ThreadLocalRandom.current().nextLong(total);
        for(Channel c:candidates) {
            if(c.priority==top && (slot-=c.weight)<0) return c;
        }
        throw new BizException(503,"渠道权重异常");
    }
}

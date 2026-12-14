package cn.zhilian.hub.proxy;

import cn.zhilian.hub.entity.Channel;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;

public interface Upstream {
    @FunctionalInterface interface Sink { void send(ObjectNode chunk) throws IOException; }
    record Reply(ObjectNode body,Usage usage) {}
    Reply complete(Channel channel,ObjectNode request,Sink sink) throws IOException;
}

package cn.zhilian.hub.repository;

import cn.zhilian.hub.entity.Channel;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface ChannelRepository extends JpaRepository<Channel, Long> {
    List<Channel> findByEnabledTrue();
}

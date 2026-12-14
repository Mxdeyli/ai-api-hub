package cn.zhilian.hub.repository;

import cn.zhilian.hub.entity.Notice;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface NoticeRepository extends JpaRepository<Notice, Long> {
    List<Notice> findByPublishedTrueOrderByUpdatedAtDesc();
}

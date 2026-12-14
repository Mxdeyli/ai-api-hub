package cn.zhilian.hub.repository;

import cn.zhilian.hub.entity.CallLog;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface CallLogRepository extends JpaRepository<CallLog, Long>, JpaSpecificationExecutor<CallLog> {
    List<CallLog> findByUserIdAndCreatedAtGreaterThanEqual(long userId,java.time.LocalDateTime start);
    long countByKeyId(long keyId);
}

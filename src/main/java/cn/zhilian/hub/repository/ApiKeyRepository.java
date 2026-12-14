package cn.zhilian.hub.repository;

import cn.zhilian.hub.entity.ApiKey;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface ApiKeyRepository extends JpaRepository<ApiKey, Long> {
    Optional<ApiKey> findByDigest(String digest);
    List<ApiKey> findByUserIdAndDeletedFalseOrderByIdDesc(long userId);
    Optional<ApiKey> findByIdAndUserIdAndDeletedFalse(long id,long userId);
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select k from ApiKey k where k.id=:id and k.userId=:uid and k.deleted=false")
    Optional<ApiKey> lockOwned(long id,long uid);

    @Modifying
    @Query("""
       update ApiKey k set k.spent=k.spent+:cost where k.id=:id and k.userId=:uid
       and k.enabled=true and k.deleted=false and (k.expiresAt is null or k.expiresAt>:now)
       and (k.quota=0 or k.quota>=k.spent+:cost)
       """)
    int consume(long id,long uid,long cost,java.time.LocalDateTime now);
}

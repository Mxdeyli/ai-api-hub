package cn.zhilian.hub.repository;

import cn.zhilian.hub.entity.Account;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface AccountRepository extends JpaRepository<Account, Long> {
    Optional<Account> findByUsername(String username);

    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_READ)
    @Query("select a from Account a where a.id=:id")
    Optional<Account> lockForLog(long id);
    @Modifying
    @Query("update Account a set a.balance=a.balance-:cost,a.spent=a.spent+:cost where a.id=:id and a.enabled=true and a.balance>=:cost")
    int debit(long id, long cost);

    @Modifying
    @Query("update Account a set a.balance=a.balance+:amount where a.id=:id and a.balance+:amount between 0 and 9000000000000000")
    int adjust(long id, long amount);

    @Modifying
    @Query("update Account a set a.enabled=:enabled,a.revision=a.revision+1 where a.id=:id")
    int toggle(long id, boolean enabled);

    @Modifying
    @Query("update Account a set a.passwordHash=:hash,a.revision=a.revision+1 where a.id=:id and a.revision=:revision")
    int change(long id, String hash, int revision);
}

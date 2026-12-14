package cn.zhilian.hub.repository;

import cn.zhilian.hub.entity.Credit;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface CreditRepository extends JpaRepository<Credit, Long> {
    List<Credit> findByUserIdOrderByIdDesc(long userId);
}

package cn.zhilian.hub.repository;

import cn.zhilian.hub.entity.Voucher;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface VoucherRepository extends JpaRepository<Voucher, Long> {
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    Optional<Voucher> findByCode(String code);
}

package cn.zhilian.hub.repository;

import cn.zhilian.hub.entity.AiModel;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface AiModelRepository extends JpaRepository<AiModel, Long> {
    Optional<AiModel> findByCode(String code);
}

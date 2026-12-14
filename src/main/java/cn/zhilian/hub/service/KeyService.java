package cn.zhilian.hub.service;

import cn.zhilian.hub.entity.ApiKey;
import cn.zhilian.hub.dto.Requests.KeyForm;

public interface KeyService {
    ApiKey authorize(String header);
    ApiKey save(long uid,Long id,KeyForm form);
    void delete(long uid,long id);
    ApiKey owned(long uid,long id);
    String reveal(long uid,long id);
}

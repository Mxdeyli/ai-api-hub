package cn.zhilian.hub.service.impl;

import cn.zhilian.hub.entity.*;
import cn.zhilian.hub.repository.*;
import cn.zhilian.hub.service.*;
import cn.zhilian.hub.proxy.*;
import cn.zhilian.hub.security.Secrets;
import cn.zhilian.hub.common.BizException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import static cn.zhilian.hub.common.BizException.require;
import cn.zhilian.hub.security.SessionGuard;
import cn.zhilian.hub.dto.Requests.KeyForm;

@Service
public class KeyServiceImpl implements KeyService {
    private final ApiKeyRepository keys;
    private final AccountRepository users;
    private final Secrets secrets;
    private final Router router;

    public KeyServiceImpl(ApiKeyRepository keys,AccountRepository users,Secrets secrets,Router router) {
        this.keys=keys;
        this.users=users;
        this.secrets=secrets;
        this.router=router;
    }

    @Override public ApiKey authorize(String header) {
        String value=SessionGuard.bearer(header);
        ApiKey key=keys.findByDigest(Secrets.digest(value)).orElseThrow(()->new BizException(401,"无效的 API 令牌"));
        require(!key.deleted && key.enabled,401,"令牌已失效");
        require(key.expiresAt==null || key.expiresAt.isAfter(LocalDateTime.now()),401,"令牌已过期");
        require(key.quota==0 || key.spent<key.quota,429,"令牌额度已用尽");
        Account user=users.findById(key.userId).orElseThrow();
        require(user.enabled,403,"账号已停用");
        require(user.balance>0,402,"用户余额不足");
        return key;
    }
    @Override public ApiKey owned(long uid,long id) {
        return keys.findByIdAndUserIdAndDeletedFalse(id,uid).orElseThrow();
    }
    @Override public String reveal(long uid,long id) {
        return secrets.decrypt(owned(uid,id).ciphertext);
    }
    @Override @Transactional
    public ApiKey save(long uid,Long id,KeyForm form) {
        router.validate(form.models());
        ApiKey key;
        if(id==null) {
            String value="sk-"+secrets.random(32);
            key=new ApiKey();
            key.userId=uid;
            key.digest=Secrets.digest(value);
            key.masked=value.substring(0,7)+"••••"+value.substring(value.length()-4);
            key.ciphertext=secrets.encrypt(value);
            key.createdAt=LocalDateTime.now();
        } else key=keys.lockOwned(id,uid).orElseThrow();
        require(form.quota()==0 || form.quota()>=key.spent,400,"上限不能低于已用额度");
        key.name=form.name().trim();
        key.enabled=form.enabled();
        key.expiresAt=form.expiresAt();
        key.quota=form.quota();
        key.models=form.models();
        return keys.save(key);
    }
    @Override @Transactional public void delete(long uid,long id) {
        ApiKey key=keys.lockOwned(id,uid).orElseThrow();
        key.deleted=true;
        key.enabled=false;
        key.ciphertext="";
    }
}

package cn.zhilian.hub.service;

import cn.zhilian.hub.entity.*;

public interface BillingService {
    void settle(CallLog log,AiModel model);
    void failure(CallLog log);
    void redeem(long uid,String code);
    void adjust(long uid,long amount,String reason);
}

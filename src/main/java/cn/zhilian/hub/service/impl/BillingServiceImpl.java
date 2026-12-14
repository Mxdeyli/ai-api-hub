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

@Service
public class BillingServiceImpl implements BillingService {
    private final AccountRepository accounts;
    private final ApiKeyRepository keys;
    private final CallLogRepository logs;
    private final VoucherRepository vouchers;
    private final CreditRepository credits;

    public BillingServiceImpl(AccountRepository accounts,ApiKeyRepository keys,CallLogRepository logs,
                              VoucherRepository vouchers,CreditRepository credits) {
        this.accounts=accounts;
        this.keys=keys;
        this.logs=logs;
        this.vouchers=vouchers;
        this.credits=credits;
    }

    @Override @Transactional
    public void settle(CallLog log,AiModel model) {
        long cost=new Usage(log.promptTokens,log.completionTokens,false).price(model);
        // 固定加锁顺序。第二条更新或写日志失败时，第一条扣款一起回滚。
        require(accounts.debit(log.userId,cost)==1,402,"余额不足或账号已停用");
        ApiKey key=keys.lockOwned(log.keyId,log.userId).orElseThrow(()->new BizException(401,"令牌已删除"));
        require(key.models.isEmpty() || Router.contains(key.models,model.code),403,"模型权限已变更");
        require(keys.consume(log.keyId,log.userId,cost,LocalDateTime.now())==1,429,"令牌额度不足或已失效");
        log.cost=cost;
        log.status=200;
        logs.save(log);
    }

    @Override @Transactional public void failure(CallLog log) {
        // MySQL 插入日志时会锁定外键行。先锁用户，避免与并发扣款的用户 → 令牌顺序相反。
        accounts.lockForLog(log.userId).orElseThrow();
        log.cost=0;
        logs.save(log);
    }

    @Override @Transactional public void redeem(long uid,String code) {
        Voucher voucher=vouchers.findByCode(code).orElseThrow(()->new BizException(400,"兑换码无效"));
        require(voucher.usedBy==null,409,"兑换码已使用");
        voucher.usedBy=uid;
        voucher.usedAt=LocalDateTime.now();
        adjust(uid,voucher.amount,"兑换码 #"+voucher.id);
    }

    @Override @Transactional public void adjust(long uid,long amount,String reason) {
        require(amount!=0 && accounts.adjust(uid,amount)==1,400,"额度变动无效或余额不足");
        Credit credit=new Credit();
        credit.amount=amount;
        credit.userId=uid;
        credit.reason=reason;
        credit.createdAt=LocalDateTime.now();
        credits.save(credit);
    }
}

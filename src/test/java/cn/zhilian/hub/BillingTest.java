package cn.zhilian.hub;

import cn.zhilian.hub.common.BizException;
import cn.zhilian.hub.entity.*;
import cn.zhilian.hub.repository.*;
import cn.zhilian.hub.service.BillingService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={
        "hub.secret=isolated-in-memory-test-credentials-only",
        "spring.datasource.url=jdbc:h2:mem:billing;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa","spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class BillingTest {
    @Autowired BillingService billing;
    @Autowired AccountRepository accounts;
    @Autowired ApiKeyRepository keys;
    @Autowired CallLogRepository logs;
    @Autowired VoucherRepository vouchers;
    private final AiModel model=new AiModel();
    private Account user;
    private ApiKey key;

    @BeforeEach void setup() {
        model.code="test";
        model.inputRate=1;
        model.outputRate=2;
        user=new Account();
        user.balance=100;
        user.enabled=true;
        user=accounts.save(user);
        key=new ApiKey();
        key.userId=user.id;
        key.models="";
        key.enabled=true;
        key=keys.save(key);
    }
    private CallLog bill() {
        CallLog log=new CallLog();
        log.keyId=key.id;
        log.userId=user.id;
        log.trace=UUID.randomUUID().toString();
        log.promptTokens=20;
        log.completionTokens=20;
        log.createdAt=LocalDateTime.now();
        return log;
    }
    @Test void secondUpdateFailureRollsBackBalanceAndLog() {
        key.quota=59;
        keys.save(key);
        assertEquals(429,assertThrows(BizException.class,()->billing.settle(bill(),model)).status);
        assertEquals(100,accounts.findById(user.id).orElseThrow().balance);
        assertEquals(0,logs.countByKeyId(key.id));
    }
    @Test void concurrentRequestsOnlyChargeOnce() throws Exception {
        ExecutorService threads=Executors.newFixedThreadPool(2);
        var start=new CyclicBarrier(2);
        Callable<Integer> call=()->{
            start.await(5,TimeUnit.SECONDS);
            try { billing.settle(bill(),model); return 1; }
            catch(BizException ex) { assertEquals(402,ex.status); return 0; }
        };
        try {
            Future<Integer> a=threads.submit(call),b=threads.submit(call);
            assertEquals(1,a.get(10,TimeUnit.SECONDS)+b.get(10,TimeUnit.SECONDS));
            Account after=accounts.findById(user.id).orElseThrow();
            assertEquals(40,after.balance);
            assertEquals(60,after.spent);
            assertEquals(60,keys.findById(key.id).orElseThrow().spent);
            assertEquals(1,logs.countByKeyId(key.id));
        } finally { threads.shutdownNow(); }
    }
    @Test void voucherCannotBeReused() {
        var v=new Voucher();
        v.code="single-use";
        v.amount=50;
        vouchers.save(v);
        billing.redeem(user.id,v.code);
        assertEquals(409,assertThrows(BizException.class,()->billing.redeem(user.id,v.code)).status);
        assertEquals(150,accounts.findById(user.id).orElseThrow().balance);
    }
}

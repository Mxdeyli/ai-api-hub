package cn.zhilian.hub.controller;

import cn.zhilian.hub.common.*;
import cn.zhilian.hub.entity.*;
import cn.zhilian.hub.repository.*;
import cn.zhilian.hub.security.Secrets;
import cn.zhilian.hub.dto.Requests.*;
import cn.zhilian.hub.proxy.*;
import cn.zhilian.hub.service.BillingService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Sort;
import java.net.URI;
import java.time.LocalDateTime;
import java.util.*;
import static cn.zhilian.hub.common.Result.ok;
import static cn.zhilian.hub.common.BizException.require;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AccountRepository users;
    private final Router router;
    private final Secrets secrets;
    private final BillingService billing;
    private final VoucherRepository vouchers;
    private final NoticeRepository notices;
    private final RealUpstream real;
    private final MockUpstream mock;
    private final ObjectMapper json;

    public AdminController(AccountRepository users,Router router,Secrets secrets,BillingService billing,
                           VoucherRepository vouchers,NoticeRepository notices,RealUpstream real,
                           MockUpstream mock,ObjectMapper json) {
        this.users=users;
        this.router=router;
        this.secrets=secrets;
        this.billing=billing;
        this.vouchers=vouchers;
        this.notices=notices;
        this.real=real;
        this.mock=mock;
        this.json=json;
    }

    @GetMapping("/users") public Result<?> users() { return ok(users.findAll(Sort.by("id"))); }

    @PutMapping("/users/{id}/status") @Transactional
    public Result<?> toggle(@RequestAttribute Account user,@PathVariable long id,@Valid @RequestBody Toggle input) {
        require(user.id!=id,400,"不能停用自己的账号");
        require(users.toggle(id,input.enabled())==1,404,"账号不存在");
        return ok(null);
    }
    @PostMapping("/users/{id}/adjust")
    public Result<?> adjust(@RequestAttribute Account user,@PathVariable long id,@Valid @RequestBody Adjustment input) {
        billing.adjust(id,input.amount(),"管理员 "+user.username+" 调整");
        return ok(null);
    }
    @GetMapping("/channels") public Result<?> channels() { return ok(router.channels().findAll()); }

    @PostMapping({"/channels","/channels/{id}"})
    public Result<?> saveChannel(@PathVariable(required=false) Long id,@Valid @RequestBody ChannelForm input) {
        router.validate(input.models());
        Channel c=id==null?new Channel():router.channels().findById(id).orElseThrow();
        String url=input.baseUrl().trim().replaceAll("/+$","");
        if(input.kind().equals("REAL_OPENAI")) {
            URI uri=URI.create(url);
            require(uri.getHost()!=null && uri.getUserInfo()==null && uri.getQuery()==null && uri.getFragment()==null
                    && ("https".equals(uri.getScheme()) || "http".equals(uri.getScheme())),400,"请输入有效的 Base URL，通常以 /v1 结尾");
            if(input.apiKey()!=null && !input.apiKey().isBlank()) {
                String key=input.apiKey().trim();
                require(key.matches("[!-~]{8,1200}"),400,"上游密钥格式无效");
                c.ciphertext=secrets.encrypt(key);
                c.masked="••••••"+key.substring(key.length()-4);
            } else require(url.equals(c.baseUrl) && !c.ciphertext.isEmpty(),400,"新增或更改地址时请填写 API Key");
        } else {
            url="";
            c.masked="";
            c.ciphertext="";
        }
        c.name=input.name();
        c.kind=input.kind();
        c.baseUrl=url;
        c.models=input.models();
        c.weight=input.weight();
        c.priority=input.priority();
        c.enabled=input.enabled();
        return ok(router.channels().save(c));
    }
    @PostMapping("/channels/{id}/test")
    public Result<?> test(@PathVariable long id) {
        Channel c=router.channels().findById(id).orElseThrow();
        var body=json.createObjectNode().put("model",c.models.split(",")[0]).put("max_tokens",8);
        body.putArray("messages").addObject().put("role","user").put("content","ping");
        long started=System.nanoTime();
        try {
            Upstream upstream=c.kind.equals("MOCK_DEMO")?mock:real;
            upstream.complete(c,body,chunk->{});
            return ok("连接正常 · "+(System.nanoTime()-started)/1000000+" ms");
        } catch(BizException e) { throw e; }
        catch(Exception e) { throw new BizException(502,"无法连接或上游响应异常"); }
    }
    @GetMapping("/vouchers") public Result<?> vouchers() {
        return ok(vouchers.findAll(Sort.by("id").descending()));
    }
    @PostMapping("/vouchers") public Result<?> generate(@Valid @RequestBody Batch batch) {
        var generated=new ArrayList<Voucher>();
        for(int i=0;i<batch.count();i++) {
            Voucher v=new Voucher();
            v.code="HUB-"+secrets.random(16);
            v.amount=batch.amount();
            v.createdAt=LocalDateTime.now();
            generated.add(v);
        }
        return ok(vouchers.saveAll(generated));
    }

    @GetMapping("/notices") public Result<?> notices() {
        return ok(notices.findAll(Sort.by("updatedAt").descending()));
    }
    @PostMapping({"/notices","/notices/{id}"})
    public Result<?> saveNotice(@PathVariable(required=false) Long id,@Valid @RequestBody Announcement input) {
        Notice notice=id==null?new Notice():notices.findById(id).orElseThrow();
        notice.title=input.title();
        notice.body=input.body();
        notice.published=input.published();
        notice.updatedAt=LocalDateTime.now();
        return ok(notices.save(notice));
    }
}

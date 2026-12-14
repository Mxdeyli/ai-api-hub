package cn.zhilian.hub.controller;

import cn.zhilian.hub.common.*;
import cn.zhilian.hub.dto.Requests.*;
import cn.zhilian.hub.entity.*;
import cn.zhilian.hub.repository.*;
import cn.zhilian.hub.proxy.Router;
import cn.zhilian.hub.security.SessionGuard;
import jakarta.validation.Valid;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.*;
import static cn.zhilian.hub.common.BizException.require;
import static cn.zhilian.hub.common.Result.ok;

@RestController
@RequestMapping("/api")
public class AccountController {
    private final AccountRepository accounts;
    private final BCryptPasswordEncoder passwords;
    private final SessionGuard guard;
    private final Router router;
    private final NoticeRepository notices;
    private final CallLogRepository logs;

    public AccountController(AccountRepository accounts,BCryptPasswordEncoder passwords,SessionGuard guard,
                             Router router,NoticeRepository notices,CallLogRepository logs) {
        this.accounts=accounts;
        this.passwords=passwords;
        this.guard=guard;
        this.router=router;
        this.notices=notices;
        this.logs=logs;
    }

    @GetMapping("/public/catalog") public Result<?> catalog() {
        var channels=router.channels().findByEnabledTrue();
        var list=router.catalog();
        for(var m:list) m.enabled=router.available(m,channels);
        return ok(Map.of("models",list,"channels",channels.size(),"calls",logs.count(),
                "notices",notices.findByPublishedTrueOrderByUpdatedAtDesc()));
    }
    @PostMapping("/public/register") public Result<?> register(@Valid @RequestBody Login input) {
        require(accounts.findByUsername(input.username()).isEmpty(),409,"该用户名已注册");
        Account user=new Account();
        user.username=input.username();
        user.passwordHash=hash(input.password());
        user.enabled=true;
        user.role="USER";
        user.balance=10000;
        user.createdAt=LocalDateTime.now();
        return session(accounts.save(user));
    }
    @PostMapping("/public/login") public Result<?> login(@Valid @RequestBody Login input) {
        Account user=accounts.findByUsername(input.username()).orElseThrow(()->new BizException(401,"用户名或密码错误"));
        require(passwords.matches(input.password(),user.passwordHash),401,"用户名或密码错误");
        require(user.enabled,403,"账号已停用");
        return session(user);
    }
    private String hash(String value) {
        require(value.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=72,400,"密码不得超过 72 字节");
        return passwords.encode(value);
    }
    private Result<?> session(Account user) { return ok(Map.of("user",user,"jwt",guard.issue(user))); }
    @GetMapping("/me") public Result<?> me(@RequestAttribute Account user) { return ok(user); }

    @Transactional @PutMapping("/password")
    public Result<?> password(@RequestAttribute Account user,@Valid @RequestBody Password input) {
        require(passwords.matches(input.oldPassword(),user.passwordHash),400,"当前密码错误");
        require(accounts.change(user.id,hash(input.password()),user.revision)==1,409,"会话已变更");
        return ok(null);
    }

    @Transactional @PostMapping("/logout") public Result<?> logout(@RequestAttribute Account user) {
        accounts.change(user.id,user.passwordHash,user.revision);
        return ok(null);
    }
}

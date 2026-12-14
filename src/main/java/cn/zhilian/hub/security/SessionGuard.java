package cn.zhilian.hub.security;

import cn.zhilian.hub.common.BizException;
import cn.zhilian.hub.entity.Account;
import cn.zhilian.hub.repository.AccountRepository;
import jakarta.servlet.http.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.Instant;
import static cn.zhilian.hub.common.BizException.require;

@Component
public class SessionGuard implements HandlerInterceptor {
    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final AccountRepository accounts;

    public SessionGuard(Secrets secrets, AccountRepository accounts) {
        var key=secrets.signingKey();
        encoder=new NimbusJwtEncoder(new ImmutableSecret<>(key));
        decoder=NimbusJwtDecoder.withSecretKey(key).build();
        this.accounts=accounts;
    }

    public String issue(Account user) {
        Instant now=Instant.now();
        var claims=JwtClaimsSet.builder().subject(user.id.toString()).issuedAt(now)
                .expiresAt(now.plusSeconds(28800)).claim("rev",user.revision).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),claims)).getTokenValue();
    }

    public static String bearer(String auth) {
        require(auth!=null && auth.regionMatches(true,0,"Bearer ",0,7) && auth.length()>7,401,"缺少 Bearer 凭据");
        return auth.substring(7).trim();
    }

    @Override
    public boolean preHandle(HttpServletRequest req,HttpServletResponse res,Object handler) {
        res.setHeader("Cache-Control","no-store");
        Jwt jwt;
        try { jwt=decoder.decode(bearer(req.getHeader("Authorization"))); }
        catch(JwtException | IllegalArgumentException e) { throw new BizException(401,"登录已失效"); }
        Account user=accounts.findById(Long.valueOf(jwt.getSubject())).orElseThrow();
        require(user.enabled && ((Number)jwt.getClaim("rev")).intValue()==user.revision,401,"账号停用或登录已失效");
        req.setAttribute("user",user);
        return true;
    }
}

package cn.zhilian.hub.config;

import cn.zhilian.hub.security.SessionGuard;
import cn.zhilian.hub.entity.Account;
import org.springframework.context.annotation.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.servlet.config.annotation.*;
import org.springframework.web.servlet.HandlerInterceptor;
import jakarta.servlet.http.*;
import static cn.zhilian.hub.common.BizException.require;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    private final SessionGuard guard;
    public WebConfig(SessionGuard guard) { this.guard=guard; }
    @Bean BCryptPasswordEncoder passwords() { return new BCryptPasswordEncoder(); }

    @Override public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(guard).addPathPatterns("/api/**")
                .excludePathPatterns("/api/public/**");
        registry.addInterceptor(new HandlerInterceptor() {
            @Override public boolean preHandle(HttpServletRequest req,HttpServletResponse res,Object handler) {
                require("ADMIN".equals(((Account) req.getAttribute("user")).role),403,"仅管理员可访问");
                return true;
            }
        }).addPathPatterns("/api/admin/**");
    }
}

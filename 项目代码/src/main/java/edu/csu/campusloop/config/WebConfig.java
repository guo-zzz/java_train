package edu.csu.campusloop.config;

import edu.csu.campusloop.common.AuthInterceptor;
import edu.csu.campusloop.common.CsrfInterceptor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(JobSettings.class)
@EnableAsync
@EnableTransactionManagement(order = 100)
public class WebConfig implements WebMvcConfigurer {
    private final AuthInterceptor auth;
    private final CsrfInterceptor csrf;

    public WebConfig(AuthInterceptor auth, CsrfInterceptor csrf) {
        this.auth = auth;
        this.csrf = csrf;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(auth).addPathPatterns("/api/**", "/", "/home", "/pages/**");
        registry.addInterceptor(csrf).addPathPatterns("/api/**");
    }

    @Bean
    BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}

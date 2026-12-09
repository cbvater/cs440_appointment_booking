package uwlax.cs440.appointmentBooking.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final ActiveUserInterceptor activeUserInterceptor;

    public WebConfig(ActiveUserInterceptor activeUserInterceptor) {
        this.activeUserInterceptor = activeUserInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(activeUserInterceptor)
                .excludePathPatterns("/login", "/logout", "/register/**", "/css/**", "/error");
    }
}

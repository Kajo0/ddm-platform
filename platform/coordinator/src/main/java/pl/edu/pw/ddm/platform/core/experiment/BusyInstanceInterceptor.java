package pl.edu.pw.ddm.platform.core.experiment;

import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Component
@AllArgsConstructor(access = AccessLevel.PACKAGE)
class BusyInstanceInterceptor implements HandlerInterceptor, WebMvcConfigurer {

    private final ExperimentRunner runner;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this)
                .addPathPatterns(
                        "/coordinator/command/execution/start/**",
                        "/coordinator/command/data/scatter/**",
                        "/coordinator/command/data/distance-function/broadcast/**",
                        "/coordinator/command/algorithm/broadcast/**");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        var variables = (Map<?, ?>) request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        if (variables != null && variables.get("instanceId") instanceof String id && runner.isBusy(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "An experiment uses this instance. Wait until it ends or stop it.");
        }
        return true;
    }

}

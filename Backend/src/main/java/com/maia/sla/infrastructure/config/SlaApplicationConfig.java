package com.maia.sla.infrastructure.config;

import com.maia.sla.application.port.in.EvaluateSlaUseCase;
import com.maia.sla.application.port.out.SlaTrackingPort;
import com.maia.sla.application.service.EvaluateSlaService;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SlaApplicationConfig {

    @Bean
    EvaluateSlaUseCase evaluateSlaUseCase(SlaTrackingPort tracking, Clock clock,
                                          @Value("${maia.sla.default-alert-threshold-pct:70}") int defaultThreshold) {
        return new EvaluateSlaService(tracking, clock, defaultThreshold);
    }
}

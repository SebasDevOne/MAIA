package com.maia.ticket.infrastructure.config;

import com.maia.ticket.application.port.in.ListMyTicketsUseCase;
import com.maia.ticket.application.port.out.MyTicketsQueryPort;
import com.maia.ticket.application.service.ListMyTicketsService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TicketQueryConfig {

    @Bean
    ListMyTicketsUseCase listMyTicketsUseCase(MyTicketsQueryPort tickets) {
        return new ListMyTicketsService(tickets);
    }
}

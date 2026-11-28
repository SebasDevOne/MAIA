package com.maia.administration.infrastructure.config;

import com.maia.administration.application.port.in.ManageCategoriesUseCase;
import com.maia.administration.application.port.in.ManageCustomerTypesUseCase;
import com.maia.administration.application.port.in.ManageCustomersUseCase;
import com.maia.administration.application.port.in.ManageSlaRulesUseCase;
import com.maia.administration.application.port.in.ManageTechnicianSkillsUseCase;
import com.maia.administration.application.port.in.ManageTechniciansUseCase;
import com.maia.administration.application.port.out.CategoryRepositoryPort;
import com.maia.administration.application.port.out.CustomerRepositoryPort;
import com.maia.administration.application.port.out.CustomerTypeRepositoryPort;
import com.maia.administration.application.port.out.SlaRuleRepositoryPort;
import com.maia.administration.application.port.out.TechnicianRepositoryPort;
import com.maia.administration.application.port.out.TechnicianSkillRepositoryPort;
import com.maia.administration.application.service.ManageCategoriesService;
import com.maia.administration.application.service.ManageCustomerTypesService;
import com.maia.administration.application.service.ManageCustomersService;
import com.maia.administration.application.service.ManageSlaRulesService;
import com.maia.administration.application.service.ManageTechnicianSkillsService;
import com.maia.administration.application.service.ManageTechniciansService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class AdministrationApplicationConfig {

    @Bean
    public ManageCategoriesUseCase manageCategoriesUseCase(
            CategoryRepositoryPort categoryRepository
    ) {
        return new ManageCategoriesService(categoryRepository);
    }

    @Bean
    public ManageSlaRulesUseCase manageSlaRulesUseCase(SlaRuleRepositoryPort rules) {
        return new ManageSlaRulesService(rules);
    }

    @Bean
    public ManageCustomerTypesUseCase manageCustomerTypesUseCase(CustomerTypeRepositoryPort types) {
        return new ManageCustomerTypesService(types);
    }

    @Bean
    public ManageCustomersUseCase manageCustomersUseCase(CustomerRepositoryPort customers,
                                                         CustomerTypeRepositoryPort types) {
        return new ManageCustomersService(customers, types);
    }

    @Bean
    public ManageTechniciansUseCase manageTechniciansUseCase(TechnicianRepositoryPort technicians,
                                                             PasswordEncoder passwordEncoder) {
        return new ManageTechniciansService(technicians, passwordEncoder::encode);
    }

    @Bean
    public ManageTechnicianSkillsUseCase manageTechnicianSkillsUseCase(TechnicianSkillRepositoryPort skills,
                                                                       TechnicianRepositoryPort technicians,
                                                                       CategoryRepositoryPort categories) {
        return new ManageTechnicianSkillsService(skills, technicians, categories);
    }
}

package com.maia.administration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.maia.agent.support.AbstractAgentIT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** HU-05/06/07/23 contra Postgres real: seguridad, validaciones y borrado logico de punta a punta. */
class AdministrationIT extends AbstractAgentIT {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper objectMapper;

    private String adminToken;
    private String customerToken;

    @BeforeEach
    void logIn() throws Exception {
        data.user("ADMIN", "admin@maia.local", "Secreta123");
        data.user("CUSTOMER", "cliente@maia.local", "Secreta123");
        adminToken = tokenFor("admin@maia.local");
        customerToken = tokenFor("cliente@maia.local");
    }

    // ---------- Seguridad ----------

    @Test
    void administrationEndpointsAreForAdminsOnly() throws Exception {
        for (String path : new String[]{"categories", "sla-rules", "customers", "customer-types", "technicians"}) {
            mvc.perform(get("/api/administration/" + path)).andExpect(status().isUnauthorized());
            mvc.perform(get("/api/administration/" + path).header("Authorization", "Bearer " + customerToken))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api/administration/" + path).header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());
        }
        // Un usuario comun tampoco puede crear ni borrar categorias
        mvc.perform(post("/api/administration/categories").header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Hackeo\",\"minSupportLevel\":1}"))
                .andExpect(status().isForbidden());
    }

    // ---------- Categorias ----------

    @Test
    void categoriesReturnClearErrorsAndUseLogicalDeletion() throws Exception {
        long id = createdId(admin(post("/api/administration/categories"),
                "{\"name\":\"Redes\",\"description\":\"VPN y WiFi\",\"minSupportLevel\":2}").andExpect(status().isCreated()));

        admin(post("/api/administration/categories"), "{\"name\":\"redes\",\"minSupportLevel\":1}")
                .andExpect(status().isConflict());
        admin(post("/api/administration/categories"), "{\"name\":\"<b>\",\"minSupportLevel\":1}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.name").exists());
        admin(post("/api/administration/categories"), "{\"name\":\"Ok\",\"minSupportLevel\":9}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.minSupportLevel").exists());
        mvc.perform(get("/api/administration/categories/9999").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        mvc.perform(delete("/api/administration/categories/" + id).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
        // HU-07: queda en la base como inactiva y ya no aparece en las listas
        assertThat(jdbc.queryForObject("SELECT category_active FROM category WHERE category_id = ?", Boolean.class, id)).isFalse();
        mvc.perform(get("/api/administration/categories").header("Authorization", "Bearer " + adminToken))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void aCategoryWithOpenTicketsCannotBeDeactivated() throws Exception {
        long category = data.category("Software", 1);
        long requester = data.requester(data.customer("ACME", "STANDARD"));
        long ticket = data.newTicket(requester, "No abre");
        jdbc.update("UPDATE ticket SET category_id = ? WHERE ticket_id = ?", category, ticket);

        mvc.perform(delete("/api/administration/categories/" + category).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());

        jdbc.update("UPDATE ticket SET status_id = (SELECT ticket_status_id FROM ticket_status WHERE ticket_status_name = 'CLOSED') WHERE ticket_id = ?", ticket);
        mvc.perform(delete("/api/administration/categories/" + category).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    // ---------- Reglas de SLA ----------

    @Test
    void slaRulesAreListedAndEditedButNeverDeleted() throws Exception {
        mvc.perform(get("/api/administration/sla-rules").header("Authorization", "Bearer " + adminToken))
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].priorityName").value("LOW"));
        long high = jdbc.queryForObject("SELECT sp.sla_policy_id FROM sla_policy sp JOIN priority p ON p.priority_id = sp.priority_id WHERE p.priority_name = 'HIGH'", Long.class);

        admin(put("/api/administration/sla-rules/" + high),
                "{\"responseMinutes\":30,\"resolutionMinutes\":300,\"alertThresholdPct\":60,\"escalationThresholdPct\":85,\"maxAutoReassignments\":3}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.resolutionMinutes").value(300));
        assertThat(jdbc.queryForObject("SELECT sla_policy_alert_threshold_pct FROM sla_policy WHERE sla_policy_id = ?", Integer.class, high)).isEqualTo(60);

        // El alerta debe ser menor al escalamiento; la resolucion no puede ser menor a la respuesta
        admin(put("/api/administration/sla-rules/" + high),
                "{\"responseMinutes\":30,\"resolutionMinutes\":300,\"alertThresholdPct\":90,\"escalationThresholdPct\":85,\"maxAutoReassignments\":3}")
                .andExpect(status().isBadRequest());
        admin(put("/api/administration/sla-rules/" + high),
                "{\"responseMinutes\":300,\"resolutionMinutes\":30,\"alertThresholdPct\":60,\"escalationThresholdPct\":85,\"maxAutoReassignments\":3}")
                .andExpect(status().isBadRequest());

        mvc.perform(delete("/api/administration/sla-rules/" + high).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());
        // Ya existe una regla por prioridad
        long highPriority = jdbc.queryForObject("SELECT priority_id FROM priority WHERE priority_name = 'HIGH'", Long.class);
        admin(post("/api/administration/sla-rules"),
                "{\"priorityId\":" + highPriority + ",\"responseMinutes\":30,\"resolutionMinutes\":300,\"alertThresholdPct\":60,\"escalationThresholdPct\":85,\"maxAutoReassignments\":3}")
                .andExpect(status().isConflict());
    }

    // ---------- Tipos de cliente y clientes (HU-23) ----------

    @Test
    void customerTypesAndCustomersFeedTheAgentFactor() throws Exception {
        long type = createdId(admin(post("/api/administration/customer-types"), "{\"name\":\"gold\",\"priorityFactor\":1.4}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("GOLD")));
        admin(post("/api/administration/customer-types"), "{\"name\":\"GOLD\",\"priorityFactor\":1.1}").andExpect(status().isConflict());
        admin(post("/api/administration/customer-types"), "{\"name\":\"X1\",\"priorityFactor\":1.9}").andExpect(status().isBadRequest());

        long customer = createdId(admin(post("/api/administration/customers"),
                "{\"name\":\"Globex\",\"taxId\":\"900123456-7\",\"customerTypeId\":" + type + "}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerTypeName").value("GOLD"))
                .andExpect(jsonPath("$.priorityFactor").value(1.4)));
        // El factor queda disponible para el calculo del agente (misma consulta que usa el agente)
        assertThat(data.decimal("SELECT ct.customer_type_priority_factor FROM customer c JOIN customer_type ct ON ct.customer_type_id = c.customer_type_id WHERE c.customer_id = ?", customer))
                .isEqualByComparingTo("1.40");

        admin(post("/api/administration/customers"), "{\"name\":\"Otro\",\"taxId\":\"900123456-7\"}").andExpect(status().isConflict());
        admin(post("/api/administration/customers"), "{\"name\":\"Otro\",\"taxId\":\"12\"}").andExpect(status().isBadRequest());
        admin(post("/api/administration/customers"), "{\"name\":\"Otro\",\"customerTypeId\":9999}").andExpect(status().isNotFound());

        // Un tipo en uso no se desactiva; el cliente si, y queda en la base
        mvc.perform(delete("/api/administration/customer-types/" + type).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/administration/customers/" + customer).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT customer_active FROM customer WHERE customer_id = ?", Boolean.class, customer)).isFalse();
        mvc.perform(get("/api/administration/customers/" + customer).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/administration/customer-types/" + type).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    // ---------- Tecnicos y especialidades ----------

    @Test
    void techniciansAndSkillsLifecycle() throws Exception {
        long category = data.category("Redes", 1);
        long tech = createdId(admin(post("/api/administration/technicians"),
                "{\"fullName\":\"Ana Pérez\",\"email\":\"Ana@Maia.local\",\"phone\":\"+57 300 123 4567\",\"password\":\"Segura123\",\"supportLevel\":2,\"maxCapacity\":4}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.email").value("ana@maia.local"))
                .andExpect(jsonPath("$.password").doesNotExist()));
        // Puede iniciar sesion y su rol es TECHNICIAN; la contrasena quedo cifrada
        assertThat(jdbc.queryForObject("SELECT r.role_name FROM user_account u JOIN role r ON r.role_id = u.role_id WHERE u.user_id = ?", String.class, tech))
                .isEqualTo("TECHNICIAN");
        assertThat(jdbc.queryForObject("SELECT user_password_hash FROM user_account WHERE user_id = ?", String.class, tech)).isNotEqualTo("Segura123");
        tokenFor("ana@maia.local", "Segura123");

        admin(post("/api/administration/technicians"),
                "{\"fullName\":\"Otra\",\"email\":\"ana@maia.local\",\"password\":\"Segura123\",\"supportLevel\":1,\"maxCapacity\":4}")
                .andExpect(status().isConflict());
        admin(post("/api/administration/technicians"),
                "{\"fullName\":\"Otra\",\"email\":\"mal\",\"password\":\"corta\",\"supportLevel\":7,\"maxCapacity\":0}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.email").exists());
        admin(put("/api/administration/technicians/" + tech),
                "{\"fullName\":\"Ana Pérez\",\"email\":\"ana@maia.local\",\"supportLevel\":3,\"maxCapacity\":6,\"available\":false}")
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT technician_support_level FROM technician WHERE user_id = ?", Integer.class, tech)).isEqualTo(3);

        // Especialidades: crear, cambiar nivel (idempotente), validar rango y dar de baja
        admin(put("/api/administration/technicians/" + tech + "/skills/" + category), "{\"skillLevel\":4}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.categoryName").value("Redes"));
        admin(put("/api/administration/technicians/" + tech + "/skills/" + category), "{\"skillLevel\":5}").andExpect(status().isOk());
        admin(put("/api/administration/technicians/" + tech + "/skills/" + category), "{\"skillLevel\":9}").andExpect(status().isBadRequest());
        admin(put("/api/administration/technicians/" + tech + "/skills/9999"), "{\"skillLevel\":3}").andExpect(status().isNotFound());
        mvc.perform(get("/api/administration/technicians/" + tech + "/skills").header("Authorization", "Bearer " + adminToken))
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].skillLevel").value(5));
        mvc.perform(delete("/api/administration/technicians/" + tech + "/skills/" + category).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT technician_skill_active FROM technician_skill WHERE technician_id = ? AND category_id = ?", Boolean.class, tech, category)).isFalse();
        admin(put("/api/administration/technicians/" + tech + "/skills/" + category), "{\"skillLevel\":2}").andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT technician_skill_active FROM technician_skill WHERE technician_id = ? AND category_id = ?", Boolean.class, tech, category)).isTrue();

        // Con un ticket asignado no se puede desactivar; al liberarlo si, y ya no puede entrar
        long ticket = data.ticketInStatus(data.requester(data.customer("ACME", "STANDARD")), "ASSIGNED");
        long assignment = data.openAssignment(tech, ticket);
        mvc.perform(delete("/api/administration/technicians/" + tech).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());
        jdbc.update("UPDATE ticket_assignment SET ticket_assignment_ended_at = now(), ticket_assignment_end_reason = 'CANCELLED' WHERE ticket_assignment_id = ?", assignment);
        mvc.perform(delete("/api/administration/technicians/" + tech).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT user_active FROM user_account WHERE user_id = ?", Boolean.class, tech)).isFalse();
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ana@maia.local\",\"password\":\"Segura123\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/administration/technicians/" + tech).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
    }

    // ---------- Utilidades ----------

    private ResultActions admin(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
                                String body) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createdId(ResultActions result) throws Exception {
        JsonNode json = objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
        return json.has("id") ? json.get("id").asLong() : json.get("userId").asLong();
    }

    private String tokenFor(String email) throws Exception {
        return tokenFor(email, "Secreta123");
    }

    private String tokenFor(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("accessToken").asText();
    }
}

package com.maia.administration.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Validaciones de formato y rangos (HU-06 y HU-23: "datos invalidos se rechazan"). */
class AdministrationDomainTest {

    // ---------- SlaRule ----------

    @Test
    void validSlaRuleIsAccepted() {
        SlaRule rule = new SlaRule(null, 1L, null, 15, 240, 70, 90, 2);
        assertThat(rule.resolutionMinutes()).isEqualTo(240);
    }

    @Test
    void slaRuleRejectsResolutionShorterThanResponse() {
        assertThatThrownBy(() -> new SlaRule(null, 1L, null, 60, 30, 70, 90, 2))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void slaRuleRejectsAlertThresholdNotBelowEscalationThreshold() {
        assertThatThrownBy(() -> new SlaRule(null, 1L, null, 15, 240, 90, 90, 2))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SlaRule(null, 1L, null, 15, 240, 95, 90, 2))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void slaRuleRejectsOutOfRangeValues() {
        assertThatThrownBy(() -> new SlaRule(null, 1L, null, 0, 240, 70, 90, 2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SlaRule(null, 1L, null, 15, 240, 0, 90, 2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SlaRule(null, 1L, null, 15, 240, 70, 101, 2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SlaRule(null, 1L, null, 15, 240, 70, 90, -1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SlaRule(null, null, null, 15, 240, 70, 90, 2)).isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- CustomerType ----------

    @Test
    void customerTypeNormalizesNameAndScale() {
        CustomerType type = new CustomerType(null, " premium ", new BigDecimal("1.2"), true);

        assertThat(type.name()).isEqualTo("PREMIUM");
        assertThat(type.priorityFactor()).isEqualByComparingTo("1.20");
        assertThat(type.priorityFactor().scale()).isEqualTo(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "1.51", "2", "1.255"})
    void customerTypeRejectsFactorOutsideTheAllowedRange(String factor) {
        assertThatThrownBy(() -> new CustomerType(null, "VIP", new BigDecimal(factor), true))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void customerTypeAcceptsTheMaximumFactor() {
        assertThat(new CustomerType(null, "VIP", new BigDecimal("1.50"), true).priorityFactor())
                .isEqualByComparingTo("1.50");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "A", "1VIP", "con espacio", "nombre-demasiado-largo-para-el-esquema-x"})
    void customerTypeRejectsInvalidNames(String name) {
        assertThatThrownBy(() -> new CustomerType(null, name, BigDecimal.ONE, true))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- Customer ----------

    @Test
    void customerTreatsBlankTaxIdAsMissing() {
        assertThat(new Customer(null, "ACME", "  ", null, null, null, true).taxId()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"12", "-123456", "900 123 456", "9001234567890123456789"})
    void customerRejectsInvalidTaxId(String taxId) {
        assertThatThrownBy(() -> new Customer(null, "ACME", taxId, null, null, null, true))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void customerAcceptsTypicalTaxIds() {
        assertThat(new Customer(null, "ACME", "900.123.456-7", null, null, null, true).taxId())
                .isEqualTo("900.123.456-7");
    }

    @Test
    void customerRequiresName() {
        assertThatThrownBy(() -> new Customer(null, " ", null, null, null, null, true))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- Technician ----------

    @Test
    void technicianNormalizesEmail() {
        Technician t = new Technician(null, "Ana María Pérez", "  ANA@Maia.Local ", "+57 300 123 4567", 2, 5, true, true);

        assertThat(t.email()).isEqualTo("ana@maia.local");
    }

    @ParameterizedTest
    @ValueSource(strings = {"sin-arroba", "a@b", "@maia.local", "a b@maia.local"})
    void technicianRejectsInvalidEmail(String email) {
        assertThatThrownBy(() -> new Technician(null, "Ana", email, null, 1, 5, true, true))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "12345", "300-ABC-1234"})
    void technicianRejectsInvalidPhone(String phone) {
        assertThatThrownBy(() -> new Technician(null, "Ana", "ana@maia.local", phone, 1, 5, true, true))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void technicianRejectsInvalidLevelsAndNames() {
        assertThatThrownBy(() -> new Technician(null, "Ana", "ana@maia.local", null, 0, 5, true, true))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Technician(null, "Ana", "ana@maia.local", null, 4, 5, true, true))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Technician(null, "Ana", "ana@maia.local", null, 1, 0, true, true))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Technician(null, "<script>", "ana@maia.local", null, 1, 5, true, true))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- TechnicianSkill ----------

    @Test
    void skillLevelMustBeBetweenOneAndFive() {
        assertThat(new TechnicianSkill(1L, 2L, "Redes", 5).skillLevel()).isEqualTo(5);
        assertThatThrownBy(() -> new TechnicianSkill(1L, 2L, "Redes", 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TechnicianSkill(1L, 2L, "Redes", 6)).isInstanceOf(IllegalArgumentException.class);
    }
}

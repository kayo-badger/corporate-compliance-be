package com.fw.finora.billing;

import com.fw.finora.exception.CustomApiException;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;
import static com.fw.finora.billing.BillingTypes.*;
import static org.assertj.core.api.Assertions.*;

class BillingCalculatorTest {
    private BillLine line(String firm, String govt, int quantity, Long category) {
        BillLine item = new BillLine();
        item.firmFee = new BigDecimal(firm); item.govtFee = new BigDecimal(govt);
        item.quantity = quantity; item.categoryId = category;
        return item;
    }
    private CompanyDiscount rule(DiscountType type, String value, Long category) {
        CompanyDiscount rule = new CompanyDiscount();
        rule.active = true; rule.type = type; rule.value = new BigDecimal(value); rule.categoryId = category;
        return rule;
    }
    @Test void discountsOnlyFirmFeesInSequenceThenTaxesTheNet() {
        var result = BillingCalculator.calculate(List.of(line("1000", "200", 2, 1L)),
                rule(DiscountType.PERCENTAGE, "10", null), DiscountType.PERCENTAGE, new BigDecimal("10"), new BigDecimal("13"));
        assertThat(result.firmSubtotal()).isEqualByComparingTo("2000");
        assertThat(result.standingDiscount()).isEqualByComparingTo("200");
        assertThat(result.extraDiscount()).isEqualByComparingTo("180");
        assertThat(result.taxAmount()).isEqualByComparingTo("210.60");
        assertThat(result.total()).isEqualByComparingTo("2230.60");
    }
    @Test void categoryDiscountDoesNotReduceOtherCategoriesOrGovernmentFees() {
        var result = BillingCalculator.calculate(List.of(line("100", "200", 1, 1L), line("500", "0", 1, 2L)),
                rule(DiscountType.PERCENTAGE, "50", 1L), DiscountType.FIXED, BigDecimal.ZERO, BigDecimal.ZERO);
        assertThat(result.standingDiscount()).isEqualByComparingTo("50");
        assertThat(result.total()).isEqualByComparingTo("750");
    }
    @Test void fixedStandingDiscountIsCappedAtEligibleFirmFees() {
        var result = BillingCalculator.calculate(List.of(line("100", "200", 1, 1L)),
                rule(DiscountType.FIXED, "1000", null), DiscountType.FIXED, BigDecimal.ZERO, new BigDecimal("13"));
        assertThat(result.total()).isEqualByComparingTo("200");
        assertThat(result.taxAmount()).isZero();
    }
    @Test void refusesAnExtraDiscountLargerThanRemainingFees() {
        assertThatThrownBy(() -> BillingCalculator.calculate(List.of(line("100", "0", 1, null)), null,
                DiscountType.FIXED, new BigDecimal("101"), BigDecimal.ZERO)).isInstanceOf(CustomApiException.class);
    }
    @Test void refusesPercentageOverOneHundred() {
        assertThatThrownBy(() -> BillingCalculator.calculate(List.of(line("100", "0", 1, null)), null,
                DiscountType.PERCENTAGE, new BigDecimal("101"), BigDecimal.ZERO)).isInstanceOf(CustomApiException.class);
    }
    @Test void roundsHalfUpAtTheCentBoundary() {
        var result = BillingCalculator.calculate(List.of(line("0.10", "0", 1, null)), null,
                DiscountType.PERCENTAGE, new BigDecimal("5"), new BigDecimal("10"));
        assertThat(result.extraDiscount()).isEqualByComparingTo("0.01");
        assertThat(result.taxAmount()).isEqualByComparingTo("0.01");
        assertThat(result.total()).isEqualByComparingTo("0.10");
    }
    @Test void pausedDiscountHasNoEffect() {
        var paused = rule(DiscountType.PERCENTAGE, "50", null); paused.active = false;
        var result = BillingCalculator.calculate(List.of(line("100", "0", 1, null)), paused,
                DiscountType.FIXED, BigDecimal.ZERO, BigDecimal.ZERO);
        assertThat(result.total()).isEqualByComparingTo("100");
    }
}

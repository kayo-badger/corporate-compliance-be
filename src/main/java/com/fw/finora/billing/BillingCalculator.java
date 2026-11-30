package com.fw.finora.billing;

import com.fw.finora.exception.CustomApiException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;
import static com.fw.finora.billing.BillingTypes.*;

/** All bill arithmetic is decimal, rounded half-up to two places at each discount/tax step. */
public final class BillingCalculator {
    private BillingCalculator() {}
    public static BigDecimal money(BigDecimal value) { return value.setScale(2, RoundingMode.HALF_UP); }

    public static Calculation calculate(List<BillLine> items, CompanyDiscount rule,
                                        DiscountType extraType, BigDecimal extraValue, BigDecimal taxRate) {
        BigDecimal firm = BigDecimal.ZERO, govt = BigDecimal.ZERO, eligible = BigDecimal.ZERO;
        for (BillLine item : items) {
            BigDecimal quantity = BigDecimal.valueOf(item.quantity);
            BigDecimal fee = item.firmFee.multiply(quantity);
            firm = firm.add(fee);
            govt = govt.add(item.govtFee.multiply(quantity));
            if (rule != null && rule.active && (rule.categoryId == null || Objects.equals(rule.categoryId, item.categoryId))) {
                eligible = eligible.add(fee);
            }
        }
        BigDecimal standing = rule == null || !rule.active ? BigDecimal.ZERO : discount(rule.type, rule.value, eligible, true);
        BigDecimal remaining = firm.subtract(standing);
        BigDecimal extra = discount(extraType, extraValue, remaining, false);
        BigDecimal taxable = remaining.subtract(extra);
        BigDecimal tax = money(taxable.multiply(taxRate).movePointLeft(2));
        BigDecimal total = money(taxable.add(tax).add(govt));
        if (firm.max(govt).max(total).compareTo(new BigDecimal("999999999999.99")) > 0)
            throw new CustomApiException("Bill amount exceeds the supported maximum");
        return new Calculation(money(firm), money(govt), money(standing), money(extra), money(taxable), tax, total);
    }

    private static BigDecimal discount(DiscountType type, BigDecimal value, BigDecimal base, boolean capFixed) {
        if (type == null || value == null || value.signum() < 0) throw new CustomApiException("Invalid discount");
        if (type == DiscountType.PERCENTAGE && value.compareTo(new BigDecimal("100")) > 0)
            throw new CustomApiException("Percentage discount cannot exceed 100%");
        BigDecimal amount = type == DiscountType.PERCENTAGE ? money(base.multiply(value).movePointLeft(2)) : money(value);
        if (amount.compareTo(base) > 0) {
            if (capFixed) return base;
            throw new CustomApiException("Extra discount cannot exceed the remaining firm fees");
        }
        return amount;
    }
}

package com.fw.finora.billing;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public final class BillingTypes {
    private BillingTypes() {}

    public enum DiscountType { PERCENTAGE, FIXED }
    public enum BillStatus { UNPAID, PARTIALLY_PAID, PAID, OVERDUE, VOID }
    public enum PaymentMethod { CASH, BANK_TRANSFER, CHEQUE, DIGITAL_WALLET, OTHER }

    public record LineRequest(
            Long serviceId,
            @NotBlank @Size(max = 250) String description,
            @NotNull @Min(1) @Max(10000) Integer quantity,
            @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal firmFee,
            @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal govtFee) {}

    public record BillRequest(
            @NotNull UUID requestKey,
            @NotNull Long companyId,
            @NotNull LocalDate issueDate,
            LocalDate dueDate,
            @NotEmpty @Size(max = 50) List<@NotNull @Valid LineRequest> items,
            @NotNull DiscountType extraDiscountType,
            @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal extraDiscountValue,
            @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal taxRate,
            @Size(max = 2000) String notes) {}

    public record PaymentRequest(
            @NotNull UUID requestKey,
            @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
            @NotNull LocalDate paidOn,
            @NotNull PaymentMethod method,
            @Size(max = 150) String reference,
            @Size(max = 1000) String notes) {}

    public record VoidRequest(@NotBlank @Size(max = 500) String reason) {}

    public record DiscountRequest(
            @NotNull Long companyId,
            @NotNull DiscountType type,
            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal value,
            Long categoryId,
            @NotNull Boolean active,
            @Size(max = 500) String notes) {}

    @Getter @Setter
    public static class BillFilter {
        @Min(0) private int offset = 0;
        @Min(1) @Max(100) private int limit = 20;
        @Size(max = 200) private String search = "";
        private Long companyId;
        private BillStatus status;
        private LocalDate fromDate;
        private LocalDate toDate;
    }

    public record CompanyOption(Long id, String name, String clientName, String pan) {}
    public record CategoryOption(Long id, String name) {}
    public record DiscountResponse(Long id, Long companyId, String companyName, DiscountType type,
                                   BigDecimal value, Long categoryId, String categoryName,
                                   boolean active, String notes) {}
    public record LineResponse(Long id, Long serviceId, String description, String categoryName,
                               int quantity, BigDecimal firmFee, BigDecimal govtFee, BigDecimal total) {}
    public record PaymentResponse(Long id, BigDecimal amount, LocalDate paidOn, PaymentMethod method,
                                  String reference, String notes, LocalDateTime recordedAt, String recordedBy) {}
    public record Calculation(BigDecimal firmSubtotal, BigDecimal govtSubtotal,
                              BigDecimal standingDiscount, BigDecimal extraDiscount,
                              BigDecimal taxableAmount, BigDecimal taxAmount, BigDecimal total) {}
    public record BillResponse(Long id, String billNumber, Long companyId, String companyName,
                               String clientName, String pan, String currency, LocalDate issueDate,
                               LocalDate dueDate, BillStatus status, List<LineResponse> items,
                               DiscountType standingDiscountType, BigDecimal standingDiscountValue,
                               String standingDiscountCategory, DiscountType extraDiscountType,
                               BigDecimal extraDiscountValue, BigDecimal taxRate,
                               Calculation amounts, BigDecimal paidAmount, BigDecimal balance,
                               String notes, String voidReason, List<PaymentResponse> payments) {}
    public record Summary(long billCount, BigDecimal billed, BigDecimal collected,
                          BigDecimal outstanding, BigDecimal discounts, long unpaidCount,
                          long overdueCount, BigDecimal overdueAmount, long activeDiscounts) {}
}

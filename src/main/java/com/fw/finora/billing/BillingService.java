package com.fw.finora.billing;

import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.response.ServiceResponse;
import com.fw.finora.entity.Company;
import com.fw.finora.entity.ServiceCategory;
import com.fw.finora.entity.service.ServiceStatus;
import com.fw.finora.exception.ConflictException;
import com.fw.finora.exception.CustomApiException;
import com.fw.finora.exception.CustomNotFoundException;
import com.fw.finora.repository.CompanyRepository;
import com.fw.finora.repository.ServiceCategoryRepository;
import com.fw.finora.repository.ServiceRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import static com.fw.finora.billing.BillingTypes.*;
import static com.fw.finora.billing.BillingCalculator.*;

@Service @RequiredArgsConstructor @Transactional
public class BillingService {
    private final CompanyBillRepository bills;
    private final CompanyDiscountRepository discounts;
    private final BillPaymentRepository payments;
    private final CompanyRepository companies;
    private final ServiceRepository services;
    private final ServiceCategoryRepository categories;
    private final EntityManager entityManager;
    @Value("${app.billing.time-zone:Asia/Kathmandu}") private String timeZone;

    private LocalDate today() { return LocalDate.now(ZoneId.of(timeZone)); }
    private String actor() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication == null ? "system" : authentication.getName();
    }

    @Transactional(readOnly = true)
    public PageResponse<BillResponse> list(BillFilter filter) {
        validateDates(filter.getFromDate(), filter.getToDate());
        return new PageResponse<>(bills.findAll(specification(filter),
                PageRequest.of(filter.getOffset(), filter.getLimit(), Sort.by("id").descending())).map(this::response));
    }

    @Transactional(readOnly = true)
    public BillResponse get(Long id) { return response(find(id)); }

    @Transactional(readOnly = true)
    public Summary summary() {
        var totals = bills.totals(today());
        return new Summary(totals.getBillCount(), totals.getBilled(), totals.getCollected(), totals.getOutstanding(),
                totals.getDiscounts(), totals.getUnpaidCount(), totals.getOverdueCount(), totals.getOverdueAmount(),
                discounts.countByActiveTrue());
    }

    @Transactional(readOnly = true)
    public Calculation preview(BillRequest request) {
        requireCompany(request.companyId(), false);
        validateBillDates(request);
        return calculate(lines(request), activeDiscount(request.companyId()), request.extraDiscountType(),
                request.extraDiscountValue(), request.taxRate());
    }

    public BillResponse create(BillRequest request) {
        String hash = fingerprint(request);
        CompanyBill previous = bills.findByRequestKey(request.requestKey()).orElse(null);
        if (previous != null) return replay(previous, hash);
        // Serializes duplicate submissions and discount changes for this company.
        Company company = requireCompany(request.companyId(), true);
        previous = bills.findByRequestKey(request.requestKey()).orElse(null);
        if (previous != null) return replay(previous, hash);
        validateBillDates(request);
        List<BillLine> items = lines(request);
        CompanyDiscount rule = activeDiscount(request.companyId());
        Calculation amounts = calculate(items, rule, request.extraDiscountType(), request.extraDiscountValue(), request.taxRate());
        if (amounts.total().signum() <= 0) throw new CustomApiException("A bill must have a positive total");
        CompanyBill bill = new CompanyBill();
        bill.billNumber = "PENDING-" + UUID.randomUUID();
        bill.requestKey = request.requestKey();
        bill.requestHash = hash;
        bill.companyId = company.getId();
        bill.companyName = company.getRegisteredName();
        bill.clientName = company.getOwner() == null ? null : company.getOwner().getFullName();
        bill.pan = company.getPan();
        bill.issueDate = request.issueDate();
        bill.dueDate = request.dueDate();
        bill.extraDiscountType = request.extraDiscountType();
        bill.extraDiscountValue = request.extraDiscountValue();
        bill.taxRate = request.taxRate();
        bill.notes = clean(request.notes());
        if (rule != null) {
            bill.standingDiscountType = rule.type;
            bill.standingDiscountValue = rule.value;
            bill.standingDiscountCategory = rule.categoryName;
        }
        bill.firmSubtotal = amounts.firmSubtotal();
        bill.govtSubtotal = amounts.govtSubtotal();
        bill.standingDiscount = amounts.standingDiscount();
        bill.extraDiscount = amounts.extraDiscount();
        bill.taxableAmount = amounts.taxableAmount();
        bill.taxAmount = amounts.taxAmount();
        bill.total = amounts.total();
        bill.setCreatedBy(actor());
        items.forEach(item -> { item.bill = bill; bill.items.add(item); });
        bills.save(bill);
        bill.billNumber = "BILL-" + bill.issueDate.getYear() + "-" + String.format("%06d", bill.id);
        return response(bills.saveAndFlush(bill));
    }

    public BillResponse recordPayment(Long id, PaymentRequest request) {
        CompanyBill bill = bills.lockById(id).orElseThrow(() -> new CustomNotFoundException("Bill not found"));
        BillPayment existing = payments.findByRequestKey(request.requestKey()).orElse(null);
        if (existing != null) {
            if (!Objects.equals(existing.bill.id, id) || existing.amount.compareTo(request.amount()) != 0
                    || !existing.paidOn.equals(request.paidOn()) || existing.method != request.method()
                    || !Objects.equals(existing.reference, clean(request.reference()))
                    || !Objects.equals(existing.notes, clean(request.notes())))
                throw new ConflictException("This payment request key has already been used");
            return response(bill);
        }
        if (bill.voided) throw new ConflictException("Cannot pay a void bill");
        if (request.paidOn().isBefore(bill.issueDate) || request.paidOn().isAfter(today()))
            throw new CustomApiException("Payment date must be between the bill date and today");
        BigDecimal balance = bill.total.subtract(bill.paidAmount);
        if (request.amount().compareTo(balance) > 0) throw new ConflictException("Payment exceeds the remaining balance");
        BillPayment payment = new BillPayment();
        payment.bill = bill;
        payment.requestKey = request.requestKey();
        payment.amount = money(request.amount());
        payment.method = request.method();
        payment.paidOn = request.paidOn();
        payment.reference = clean(request.reference());
        payment.notes = clean(request.notes());
        payment.setCreatedBy(actor());
        bill.payments.add(payment);
        bill.paidAmount = money(bill.paidAmount.add(payment.amount));
        bill.setUpdatedBy(actor());
        return response(bills.saveAndFlush(bill));
    }

    public BillResponse voidBill(Long id, VoidRequest request) {
        CompanyBill bill = bills.lockById(id).orElseThrow(() -> new CustomNotFoundException("Bill not found"));
        if (bill.paidAmount.signum() > 0) throw new ConflictException("A bill with payments cannot be voided");
        if (bill.voided) return response(bill);
        bill.voided = true;
        bill.voidReason = request.reason().trim();
        bill.setUpdatedBy(actor());
        return response(bills.saveAndFlush(bill));
    }

    @Transactional(readOnly = true)
    public PageResponse<DiscountResponse> listDiscounts(BillFilter filter) {
        Specification<CompanyDiscount> spec = (root, query, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (filter.getCompanyId() != null) conditions.add(cb.equal(root.get("companyId"), filter.getCompanyId()));
            if (filter.getSearch() != null && !filter.getSearch().isBlank())
                conditions.add(cb.like(cb.lower(root.get("companyName")), like(filter.getSearch()), '\\'));
            return cb.and(conditions.toArray(Predicate[]::new));
        };
        return new PageResponse<>(discounts.findAll(spec, PageRequest.of(filter.getOffset(), filter.getLimit(),
                Sort.by("companyName"))).map(this::discountResponse));
    }

    @Transactional(readOnly = true)
    public DiscountResponse companyDiscount(Long companyId) {
        requireCompany(companyId, false);
        return discounts.findByCompanyId(companyId).map(this::discountResponse).orElse(null);
    }

    public DiscountResponse saveDiscount(DiscountRequest request) {
        Company company = requireCompany(request.companyId(), true);
        if (request.type() == DiscountType.PERCENTAGE && request.value().compareTo(new BigDecimal("100")) > 0)
            throw new CustomApiException("Percentage discount cannot exceed 100%");
        CompanyDiscount rule = discounts.findByCompanyId(company.getId()).orElseGet(CompanyDiscount::new);
        rule.companyId = company.getId();
        rule.companyName = company.getRegisteredName();
        rule.type = request.type();
        rule.value = request.value();
        rule.active = request.active();
        rule.notes = clean(request.notes());
        rule.categoryId = request.categoryId();
        rule.categoryName = null;
        if (rule.categoryId != null) {
            ServiceCategory category = categories.findById(rule.categoryId)
                    .filter(c -> c.getDeletedAt() == null).orElseThrow(() -> new CustomApiException("Service category not found"));
            rule.categoryName = category.getName();
        }
        rule.setUpdatedBy(actor());
        if (rule.id == null) rule.setCreatedBy(actor());
        return discountResponse(discounts.saveAndFlush(rule));
    }

    @Transactional(readOnly = true)
    public List<CompanyOption> companyOptions(String search) {
        Specification<Company> spec = (root, query, cb) -> cb.and(cb.isNull(root.get("deletedAt")),
                cb.like(cb.lower(root.get("registeredName")), like(search), '\\'));
        return companies.findAll(spec, PageRequest.of(0, 30, Sort.by("registeredName"))).map(c -> new CompanyOption(
                c.getId(), c.getRegisteredName(), c.getOwner() == null ? null : c.getOwner().getFullName(), c.getPan())).getContent();
    }

    @Transactional(readOnly = true)
    public List<ServiceResponse> serviceOptions(String search) {
        Specification<com.fw.finora.entity.service.Service> spec = (root, query, cb) -> cb.and(
                cb.isNull(root.get("deletedAt")), cb.equal(root.get("status"), ServiceStatus.ACTIVE),
                cb.or(cb.isNull(root.get("currency")), cb.equal(root.get("currency"), "NPR")),
                cb.like(cb.lower(root.get("name")), like(search), '\\'));
        return services.findAll(spec, PageRequest.of(0, 30, Sort.by("name"))).map(ServiceResponse::of).getContent();
    }

    @Transactional(readOnly = true)
    public List<CategoryOption> categoryOptions() {
        Specification<ServiceCategory> spec = (root, query, cb) -> cb.isNull(root.get("deletedAt"));
        return categories.findAll(spec, Sort.by("name")).stream().map(c -> new CategoryOption(c.getId(), c.getName())).toList();
    }

    private Company requireCompany(Long id, boolean lock) {
        Company company = lock ? entityManager.find(Company.class, id, LockModeType.PESSIMISTIC_WRITE)
                : companies.findById(id).orElse(null);
        if (company == null || company.getDeletedAt() != null) throw new CustomApiException("Company not found");
        return company;
    }

    private CompanyBill find(Long id) {
        return bills.findById(id).orElseThrow(() -> new CustomNotFoundException("Bill not found"));
    }

    private CompanyDiscount activeDiscount(Long companyId) {
        return discounts.findByCompanyId(companyId).filter(d -> d.active).orElse(null);
    }

    private List<BillLine> lines(BillRequest request) {
        return request.items().stream().map(input -> {
            BillLine item = new BillLine();
            item.description = input.description().trim();
            item.serviceId = input.serviceId();
            item.quantity = input.quantity();
            item.firmFee = money(input.firmFee());
            item.govtFee = money(input.govtFee());
            if (item.serviceId != null) {
                var service = services.findById(item.serviceId).filter(s -> s.getDeletedAt() == null
                                && s.getStatus() == ServiceStatus.ACTIVE)
                        .orElseThrow(() -> new CustomApiException("Selected service is unavailable"));
                if (service.getCurrency() != null && !"NPR".equals(service.getCurrency()))
                    throw new CustomApiException("Billing currently supports NPR services only");
                if (service.getCategory() != null) {
                    item.categoryId = service.getCategory().getId();
                    item.categoryName = service.getCategory().getName();
                }
            }
            return item;
        }).toList();
    }

    private void validateBillDates(BillRequest request) {
        if (request.issueDate().isAfter(today())) throw new CustomApiException("Bill date cannot be in the future");
        validateDates(request.issueDate(), request.dueDate());
    }

    private void validateDates(LocalDate from, LocalDate to) {
        if (from != null && to != null && to.isBefore(from)) throw new CustomApiException("End date cannot be before start date");
    }

    private static String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static String like(String text) {
        return "%" + (text == null ? "" : text.trim().toLowerCase(java.util.Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")) + "%";
    }

    private String fingerprint(BillRequest request) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(request.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    private BillResponse replay(CompanyBill bill, String hash) {
        if (!bill.requestHash.equals(hash)) throw new ConflictException("This bill request key has already been used with different details");
        return response(bill);
    }

    private Specification<CompanyBill> specification(BillFilter filter) {
        LocalDate now = today();
        return (root, query, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (filter.getCompanyId() != null) conditions.add(cb.equal(root.get("companyId"), filter.getCompanyId()));
            if (filter.getFromDate() != null) conditions.add(cb.greaterThanOrEqualTo(root.get("issueDate"), filter.getFromDate()));
            if (filter.getToDate() != null) conditions.add(cb.lessThanOrEqualTo(root.get("issueDate"), filter.getToDate()));
            if (filter.getSearch() != null && !filter.getSearch().isBlank()) {
                String value = like(filter.getSearch());
                conditions.add(cb.or(cb.like(cb.lower(root.get("billNumber")), value, '\\'),
                        cb.like(cb.lower(root.get("companyName")), value, '\\'), cb.like(cb.lower(root.get("clientName")), value, '\\')));
            }
            if (filter.getStatus() != null) {
                if (filter.getStatus() == BillStatus.VOID) conditions.add(cb.isTrue(root.get("voided")));
                else {
                    conditions.add(cb.isFalse(root.get("voided")));
                    var paid = root.<BigDecimal>get("paidAmount");
                    var total = root.<BigDecimal>get("total");
                    Predicate notOverdue = cb.or(cb.isNull(root.get("dueDate")), cb.greaterThanOrEqualTo(root.get("dueDate"), now));
                    conditions.add(switch (filter.getStatus()) {
                        case PAID -> cb.greaterThanOrEqualTo(paid, total);
                        case OVERDUE -> cb.and(cb.lessThan(paid, total), cb.lessThan(root.get("dueDate"), now));
                        case UNPAID -> cb.and(cb.equal(paid, BigDecimal.ZERO), notOverdue);
                        case PARTIALLY_PAID -> cb.and(cb.greaterThan(paid, BigDecimal.ZERO), cb.lessThan(paid, total), notOverdue);
                        default -> throw new IllegalArgumentException("Unknown status");
                    });
                }
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }

    private DiscountResponse discountResponse(CompanyDiscount d) {
        return new DiscountResponse(d.id, d.companyId, d.companyName, d.type, d.value, d.categoryId, d.categoryName, d.active, d.notes);
    }

    private BillResponse response(CompanyBill bill) {
        BillStatus status = bill.voided ? BillStatus.VOID : bill.paidAmount.compareTo(bill.total) >= 0 ? BillStatus.PAID
                : bill.dueDate != null && bill.dueDate.isBefore(today()) ? BillStatus.OVERDUE
                : bill.paidAmount.signum() > 0 ? BillStatus.PARTIALLY_PAID : BillStatus.UNPAID;
        return new BillResponse(bill.id, bill.billNumber, bill.companyId, bill.companyName, bill.clientName, bill.pan,
                bill.currency, bill.issueDate, bill.dueDate, status,
                bill.items.stream().map(i -> new LineResponse(i.id, i.serviceId, i.description, i.categoryName,
                        i.quantity, i.firmFee, i.govtFee, money(i.firmFee.add(i.govtFee).multiply(BigDecimal.valueOf(i.quantity))))).toList(),
                bill.standingDiscountType, bill.standingDiscountValue, bill.standingDiscountCategory,
                bill.extraDiscountType, bill.extraDiscountValue, bill.taxRate,
                new Calculation(bill.firmSubtotal, bill.govtSubtotal, bill.standingDiscount, bill.extraDiscount,
                        bill.taxableAmount, bill.taxAmount, bill.total), bill.paidAmount,
                bill.voided ? money(BigDecimal.ZERO) : money(bill.total.subtract(bill.paidAmount)), bill.notes, bill.voidReason,
                bill.payments.stream().map(p -> new PaymentResponse(p.id, p.amount, p.paidOn, p.method,
                        p.reference, p.notes, p.getCreatedAt(), p.getCreatedBy())).toList());
    }
}

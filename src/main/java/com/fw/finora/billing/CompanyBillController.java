package com.fw.finora.billing;

import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.response.ServiceResponse;
import com.fw.finora.helper.constant.ResponseStatus;
import com.fw.finora.helper.constant.ServerResponse;
import com.fw.finora.exception.ApiError;
import com.fw.finora.exception.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import static com.fw.finora.billing.BillingTypes.*;

@RestController @RequiredArgsConstructor @Validated
@RequestMapping("/api/v1/company-bill-app")
public class CompanyBillController {
    private final BillingService service;
    private static final String READ = "hasAnyAuthority('view_company_bill','add_company_bill','update_company_bill','is_admin')";

    @GetMapping("/get") @PreAuthorize(READ)
    public ServerResponse<PageResponse<BillResponse>> list(@Valid @ModelAttribute BillFilter filter) {
        return ok(service.list(filter));
    }
    @GetMapping("/get/{id}") @PreAuthorize(READ)
    public ServerResponse<BillResponse> get(@PathVariable Long id) { return ok(service.get(id)); }
    @GetMapping("/summary") @PreAuthorize(READ)
    public ServerResponse<Summary> summary() { return ok(service.summary()); }
    @PostMapping("/preview") @PreAuthorize("hasAnyAuthority('add_company_bill','is_admin')")
    public ServerResponse<Calculation> preview(@Valid @RequestBody BillRequest request) { return ok(service.preview(request)); }
    @PostMapping("/add") @PreAuthorize("hasAnyAuthority('add_company_bill','is_admin')")
    public ServerResponse<BillResponse> create(@Valid @RequestBody BillRequest request) {
        return ServerResponse.successfulResponse(service.create(request), ResponseStatus.CREATED, "Bill created");
    }
    @PostMapping("/{id}/payments") @PreAuthorize("hasAnyAuthority('update_company_bill','is_admin')")
    public ServerResponse<BillResponse> pay(@PathVariable Long id, @Valid @RequestBody PaymentRequest request) {
        return ok(service.recordPayment(id, request));
    }
    @PostMapping("/{id}/void") @PreAuthorize("hasAnyAuthority('update_company_bill','is_admin')")
    public ServerResponse<BillResponse> voidBill(@PathVariable Long id, @Valid @RequestBody VoidRequest request) {
        return ok(service.voidBill(id, request));
    }
    @GetMapping("/options/companies") @PreAuthorize(READ + " or hasAuthority('manage_company_discount')")
    public ServerResponse<List<CompanyOption>> companies(@RequestParam(defaultValue = "") @Size(max = 200) String search) {
        return ok(service.companyOptions(search));
    }
    @GetMapping("/options/services") @PreAuthorize(READ)
    public ServerResponse<List<ServiceResponse>> services(@RequestParam(defaultValue = "") @Size(max = 200) String search) {
        return ok(service.serviceOptions(search));
    }
    @GetMapping("/options/categories") @PreAuthorize("hasAnyAuthority('manage_company_discount','is_admin')")
    public ServerResponse<List<CategoryOption>> categories() { return ok(service.categoryOptions()); }
    @GetMapping("/discounts") @PreAuthorize(READ + " or hasAuthority('manage_company_discount')")
    public ServerResponse<PageResponse<DiscountResponse>> discounts(@Valid @ModelAttribute BillFilter filter) {
        return ok(service.listDiscounts(filter));
    }
    @GetMapping("/discounts/company/{companyId}") @PreAuthorize(READ + " or hasAuthority('manage_company_discount')")
    public ServerResponse<DiscountResponse> discount(@PathVariable Long companyId) { return ok(service.companyDiscount(companyId)); }
    @PutMapping("/discounts") @PreAuthorize("hasAnyAuthority('manage_company_discount','is_admin')")
    public ServerResponse<DiscountResponse> saveDiscount(@Valid @RequestBody DiscountRequest request) {
        return ok(service.saveDiscount(request));
    }
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Object>> conflict(DataIntegrityViolationException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiResponse.fail(ApiError.of(
                ResponseStatus.CONFLICT, "The billing record conflicts with existing data. Refresh and try again.")));
    }
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Object>> invalidBody(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().body(ApiResponse.fail(ApiError.of(
                ResponseStatus.BAD_REQUEST, "Request body contains invalid JSON or field values")));
    }
    private <T> ServerResponse<T> ok(T data) {
        return ServerResponse.successfulResponse(data, ResponseStatus.SUCCESS, "Success");
    }
}

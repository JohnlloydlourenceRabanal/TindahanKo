package com.tindahanko.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

public class CustomerRequest {

    @NotBlank(message = "Customer full name is required")
    @Size(min = 2, max = 100, message = "Full name must be between 2 and 100 characters")
    private String fullName;

    @NotBlank(message = "Philippine mobile number is required")
    @Pattern(regexp = "^(09|\\+639)\\d{9}$", message = "Mobile number must be a valid Philippine number (e.g., 09171234567 or +639171234567)")
    private String mobileNumber;

    @Size(max = 200, message = "Address or note must not exceed 200 characters")
    private String addressNote;

    @NotNull(message = "Credit limit is required")
    @DecimalMin(value = "0.00", message = "Credit limit cannot be negative")
    @Digits(integer = 8, fraction = 2, message = "Credit limit must have at most 2 decimal places")
    private BigDecimal creditLimit;

    private LocalDate dueDate;

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getMobileNumber() { return mobileNumber; }
    public void setMobileNumber(String mobileNumber) { this.mobileNumber = mobileNumber; }

    public String getAddressNote() { return addressNote; }
    public void setAddressNote(String addressNote) { this.addressNote = addressNote; }

    public BigDecimal getCreditLimit() { return creditLimit; }
    public void setCreditLimit(BigDecimal creditLimit) { this.creditLimit = creditLimit; }

    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
}

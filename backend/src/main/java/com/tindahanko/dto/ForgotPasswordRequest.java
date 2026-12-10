package com.tindahanko.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ForgotPasswordRequest {

    @NotBlank(message = "Username is required for identity verification")
    @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
    private String username;

    @NotBlank(message = "Registered full name is required for identity verification")
    @Size(min = 2, max = 100, message = "Full name must be between 2 and 100 characters")
    private String fullName;

    // Optional: At least one of mobileNumber or email must be provided
    @Size(max = 20, message = "Mobile number must not exceed 20 characters")
    private String mobileNumber;

    @Email(message = "Please provide a valid email address")
    @Size(max = 100, message = "Email must not exceed 100 characters")
    private String email;

    // Optional: "email" or "mobile"
    private String method;

    public ForgotPasswordRequest() {}

    public ForgotPasswordRequest(String username, String mobileNumber, String fullName) {
        this.username = username;
        this.mobileNumber = mobileNumber;
        this.fullName = fullName;
    }

    public ForgotPasswordRequest(String username, String mobileNumber, String email, String fullName, String method) {
        this.username = username;
        this.mobileNumber = mobileNumber;
        this.email = email;
        this.fullName = fullName;
        this.method = method;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getMobileNumber() {
        return mobileNumber;
    }

    public void setMobileNumber(String mobileNumber) {
        this.mobileNumber = mobileNumber;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getMethod() {
        return method;
    }

    public void setMethod(String method) {
        this.method = method;
    }
}

package com.busnexus.controller;

import com.busnexus.common.ApiResponse;
import com.busnexus.config.TraceIdFilter;
import com.busnexus.dto.auth.LoginRequest;
import com.busnexus.dto.auth.LoginResponse;
import com.busnexus.service.AuthService;
import jakarta.validation.Valid;
import org.slf4j.MDC;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok("Login successful", authService.login(request), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout() {
        authService.logout();
        return ApiResponse.ok("Logout successful", null, MDC.get(TraceIdFilter.TRACE_ID));
    }

    @GetMapping("/me")
    public ApiResponse<LoginResponse.UserSummary> me() {
        return ApiResponse.ok("Current user", authService.me(), MDC.get(TraceIdFilter.TRACE_ID));
    }
}

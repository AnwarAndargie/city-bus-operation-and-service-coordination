package com.busnexus.controller;

import com.busnexus.common.ApiResponse;
import com.busnexus.common.PageResponse;
import com.busnexus.config.TraceIdFilter;
import com.busnexus.dto.passenger.*;
import com.busnexus.service.PassengerService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.slf4j.MDC;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/passenger")
@Validated
public class PassengerController {

    private final PassengerService passengerService;

    public PassengerController(PassengerService passengerService) {
        this.passengerService = passengerService;
    }

    @GetMapping("/search/suggestions")
    public ApiResponse<List<SearchSuggestionResponse>> suggestions(@RequestParam @NotBlank String q,
                                                                   @RequestParam(defaultValue = "10") @Min(1) @Max(20) int limit) {
        return ApiResponse.ok("Suggestions", passengerService.suggestions(q, limit), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @GetMapping("/search")
    public ApiResponse<PageResponse<SearchResultItem>> search(@RequestParam @NotBlank String q,
                                                                @RequestParam(defaultValue = "1") @Min(1) int page,
                                                                @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.ok("Search results", passengerService.search(q, page, size), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @PostMapping("/reservations")
    public ApiResponse<ReservationResponse> createReservation(@Valid @RequestBody CreateReservationRequest request) {
        return ApiResponse.ok("Reservation created", passengerService.createReservation(request), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @GetMapping("/reservations")
    public ApiResponse<PageResponse<ReservationResponse>> reservations(@RequestParam(defaultValue = "1") @Min(1) int page,
                                                                       @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.ok("Reservations", passengerService.reservations(page, size), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @GetMapping("/preferences/notifications")
    public ApiResponse<NotificationPreferenceResponse> getPreference() {
        return ApiResponse.ok("Notification preference", passengerService.getPreference(), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @PutMapping("/preferences/notifications")
    public ApiResponse<NotificationPreferenceResponse> updatePreference(@Valid @RequestBody NotificationPreferenceRequest request) {
        return ApiResponse.ok("Notification preference updated", passengerService.updatePreference(request), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @GetMapping("/messages")
    public ApiResponse<PageResponse<MessageItemResponse>> messages(@RequestParam(required = false) String status,
                                                                   @RequestParam(defaultValue = "1") @Min(1) int page,
                                                                   @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.ok("Messages", passengerService.messages(status, page, size), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @PatchMapping("/messages/{messageId}/read")
    public ApiResponse<Void> markRead(@PathVariable Long messageId) {
        passengerService.markRead(messageId);
        return ApiResponse.ok("Message marked as read", null, MDC.get(TraceIdFilter.TRACE_ID));
    }
}

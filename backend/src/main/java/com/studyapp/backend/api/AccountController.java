package com.studyapp.backend.api;

import com.studyapp.backend.security.AccountPrincipal;
import com.studyapp.backend.service.AuthenticationRateLimiter;
import com.studyapp.backend.service.AuthenticationRateLimiter.Action;
import com.studyapp.backend.service.AuthenticationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
public class AccountController {
    private final AuthenticationService authenticationService;
    private final AuthenticationRateLimiter authenticationRateLimiter;

    public AccountController(AuthenticationService authenticationService,
                             AuthenticationRateLimiter authenticationRateLimiter) {
        this.authenticationService = authenticationService;
        this.authenticationRateLimiter = authenticationRateLimiter;
    }

    @DeleteMapping("/api/account")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(@AuthenticationPrincipal AccountPrincipal principal,
                              @Valid @RequestBody DeleteAccountRequest request, HttpServletRequest httpRequest) {
        this.authenticationRateLimiter.check(Action.DELETE_ACCOUNT, httpRequest.getRemoteAddr(), principal.email());
        this.authenticationService.deleteAccount(principal, request.password(), request.receiptId());
    }

    @PostMapping("/api/account/deletion-status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletionStatus(@Valid @RequestBody DeletionStatusRequest request, HttpServletRequest httpRequest) {
        this.authenticationRateLimiter.check(Action.DELETION_STATUS, httpRequest.getRemoteAddr(), null);
        this.authenticationService.requireDeletionReceipt(request.receiptId());
    }

    public record DeletionStatusRequest(@NotNull UUID receiptId) {
    }

    public record DeleteAccountRequest(@NotBlank @Size(min = 8, max = 72) String password, UUID receiptId) {
        @Override
        public String toString() {
            return "DeleteAccountRequest[password=<redacted>]";
        }
    }
}

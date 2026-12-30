package com.studyapp.backend.service;

import com.studyapp.backend.security.AccountPrincipal;
import com.studyapp.backend.security.JwtTokenService;
import com.studyapp.backend.repository.AuthenticationRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;

@Service
public class AuthenticationService {
    private static final String VERIFY_EMAIL = "VERIFY_EMAIL";
    private static final String RESET_PASSWORD = "RESET_PASSWORD";
    private static final int MAX_CODE_ATTEMPTS = 5;
    private static final long ACTION_CODE_LIFETIME_SECONDS = 15 * 60;
    private static final long ACTION_CODE_COOLDOWN_SECONDS = 60;
    private static final long REFRESH_TOKEN_LIFETIME_SECONDS = 30L * 24 * 60 * 60;

    public static final MessageResponse REGISTRATION_RESPONSE =
            new MessageResponse("Se o endereço puder ser cadastrado, um código de verificação será enviado.");
    public static final MessageResponse VERIFICATION_RESPONSE =
            new MessageResponse("Se a conta precisar de verificação, um código será enviado.");
    public static final MessageResponse PASSWORD_RESET_RESPONSE =
            new MessageResponse("Se existir uma conta verificada, um código de recuperação será enviado.");

    private final AuthenticationRepository authenticationRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final AccountEmailSender accountEmailSender;
    private final AuthenticationRateLimiter authenticationRateLimiter;
    private final String dummyHash;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthenticationService(
            AuthenticationRepository authenticationRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService,
            AccountEmailSender accountEmailSender,
            AuthenticationRateLimiter authenticationRateLimiter) {
        this.authenticationRepository = authenticationRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.accountEmailSender = accountEmailSender;
        this.authenticationRateLimiter = authenticationRateLimiter;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public MessageResponse register(String email, String password) {
        String normalizedEmail = normalizeEmail(email);
        this.validatePassword(password);
        this.accountEmailSender.checkSendingLimit();
        String userId = UUID.randomUUID().toString();

        try {
            this.authenticationRepository.insertUser(userId, normalizedEmail, this.passwordEncoder.encode(password));
        } catch (DuplicateKeyException exception) {
            return REGISTRATION_RESPONSE;
        }

        this.issueActionCode(userId, normalizedEmail, VERIFY_EMAIL);
        return REGISTRATION_RESPONSE;
    }

    @Transactional
    public AuthenticationResponse login(String email, String password) {
        var user = this.verifyCredentialsForUpdate(email, password);
        return this.createSession(new AccountPrincipal(user.id(), user.email()));
    }

    @Transactional
    public void deleteAccount(AccountPrincipal principal, String password, UUID receiptId) {
        var user = this.verifyCredentialsForUpdate(principal.email(), password);

        if (!user.id().equals(principal.id())) {
            throw new InvalidCredentialsException();
        }

        this.authenticationRepository.deleteAccount(principal.id());

        if (receiptId != null) {
            this.authenticationRepository.saveDeletionReceipt(this.sha256(receiptId.toString()));
        }

    }

    public void requireDeletionReceipt(UUID receiptId) {

        if (!this.authenticationRepository.hasDeletionReceipt(this.sha256(receiptId.toString()))) {
            throw new ResourceNotFoundException("Confirmação de exclusão indisponível.");
        }

    }

    private AuthenticationRepository.UserAccount verifyCredentialsForUpdate(String email, String password) {

        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidCredentialsException();
        }

        AuthenticationRepository.UserAccount user = this.authenticationRepository
                .userByEmailForUpdate(normalizeEmail(email)).orElse(null);
        boolean matches = this.passwordEncoder.matches(password, user == null ? this.dummyHash : user.passwordHash());

        if (!matches || user == null) {
            throw new InvalidCredentialsException();
        }

        if (!user.emailVerified()) {
            throw new EmailNotVerifiedException();
        }

        return user;
    }

    @Transactional(noRollbackFor = InvalidActionCodeException.class)
    public AuthenticationResponse verifyEmail(String email, String code) {
        String userId = this.verifyActionCode(email, VERIFY_EMAIL, code);
        this.authenticationRepository.markEmailVerified(userId);
        this.authenticationRepository.deleteActionCodesForUserAndPurpose(userId, VERIFY_EMAIL);
        AccountPrincipal principal = new AccountPrincipal(userId, normalizeEmail(email));
        return this.createSession(principal);
    }

    @Transactional
    public MessageResponse resendVerification(String email) {
        this.accountEmailSender.checkSendingLimit();
        this.resendActionCode(email, false, VERIFY_EMAIL);
        return VERIFICATION_RESPONSE;
    }

    @Transactional
    public MessageResponse requestPasswordReset(String email) {
        this.accountEmailSender.checkSendingLimit();
        this.resendActionCode(email, true, RESET_PASSWORD);
        return PASSWORD_RESET_RESPONSE;
    }

    @Transactional(noRollbackFor = InvalidActionCodeException.class)
    public MessageResponse resetPassword(String email, String code, String newPassword) {
        this.validatePassword(newPassword);
        String userId = this.verifyActionCode(email, RESET_PASSWORD, code);
        this.authenticationRepository.updatePassword(userId, this.passwordEncoder.encode(newPassword));
        this.authenticationRepository.revokeRefreshTokensForUser(userId);
        this.authenticationRepository.deleteActionCodesForUser(userId);
        return new MessageResponse("Senha atualizada. Entre novamente com a nova senha.");
    }

    @Transactional
    public AuthenticationResponse refresh(String refreshToken) {

        if (refreshToken == null || refreshToken.isBlank()) {
            throw new InvalidRefreshTokenException();
        }

        String hash = this.sha256(refreshToken);
        AuthenticationRepository.RefreshAccount account = this.authenticationRepository.refreshAccountForUpdate(hash)
                .orElseThrow(InvalidRefreshTokenException::new);
        if (account.revoked() || !account.expiresAt().isAfter(Instant.now())
                || !account.emailVerified()) {
                throw new InvalidRefreshTokenException();
        }

        this.authenticationRateLimiter.checkRefreshAccount(account.email());
        this.authenticationRepository.revokeRefreshToken(hash);
        return this.createSession(new AccountPrincipal(account.userId(), account.email()), account.sessionId());
    }

    @Transactional
    public MessageResponse logout(String refreshToken) {

        if (refreshToken != null && !refreshToken.isBlank()) {
            this.authenticationRepository.refreshAccountForUpdate(this.sha256(refreshToken))
                    .ifPresent(account -> this.authenticationRepository.revokeSession(account.userId(), account.sessionId()));
        }

        return new MessageResponse("Você saiu da conta.");
    }

    private AuthenticationResponse createSession(AccountPrincipal principal) {
        return this.createSession(principal, UUID.randomUUID().toString());
    }

    private AuthenticationResponse createSession(AccountPrincipal principal, String sessionId) {
        String refreshToken = this.randomToken(32);
        this.authenticationRepository.insertRefreshToken(this.sha256(refreshToken), principal.id(),
                Instant.now().plusSeconds(REFRESH_TOKEN_LIFETIME_SECONDS), sessionId);
        this.authenticationRepository.deleteExpiredRefreshTokens(principal.id(), Instant.now());
        return new AuthenticationResponse(
                principal.id(), principal.email(), this.jwtTokenService.createToken(principal), refreshToken);
    }

    private void resendActionCode(String email, boolean verified, String purpose) {
        String normalizedEmail = normalizeEmail(email);
        this.authenticationRepository.actionCodeOwnerForUpdate(normalizedEmail)
                .filter(user -> user.emailVerified() == verified)
                .ifPresent(user -> this.issueActionCode(user.id(), normalizedEmail, purpose));
    }

    private void issueActionCode(String userId, String email, String purpose) {
        Instant now = Instant.now();
        this.authenticationRepository.deleteExpiredActionCodes(now);
        if (this.authenticationRepository.hasRecentlyIssuedActionCode(userId, purpose,
                now.minusSeconds(ACTION_CODE_COOLDOWN_SECONDS))) return;

        this.authenticationRepository.deleteActionCodesForUserAndPurpose(userId, purpose);
        String code = String.format(Locale.ROOT, "%06d", this.secureRandom.nextInt(1_000_000));
        this.authenticationRepository.insertActionCode(UUID.randomUUID().toString(), userId, purpose,
                this.passwordEncoder.encode(code), now.plusSeconds(ACTION_CODE_LIFETIME_SECONDS));

        if (VERIFY_EMAIL.equals(purpose)) {
            this.accountEmailSender.sendVerificationCode(email, code);
        } else {
            this.accountEmailSender.sendPasswordResetCode(email, code);
        }

    }

    private String verifyActionCode(String email, String purpose, String code) {
        var owner = this.authenticationRepository.actionCodeOwnerForUpdate(normalizeEmail(email)).orElse(null);
        var stored = owner == null ? null :
                this.authenticationRepository.actionCodeForUpdate(owner.id(), purpose).orElse(null);
        boolean usable = stored != null && stored.expiresAt().isAfter(Instant.now())
                && stored.attempts() < MAX_CODE_ATTEMPTS;
        boolean matches = this.passwordEncoder.matches(code, usable ? stored.tokenHash() : this.dummyHash);

        if (!usable) {
            throw new InvalidActionCodeException();
        }

        if (!matches) {
            // Keep the issue timestamp even after exhaustion so retries cannot bypass the resend interval.
            this.authenticationRepository.updateActionCodeAttempts(stored.id(), stored.attempts() + 1);
            throw new InvalidActionCodeException();
        }

        return owner.id();
    }

    private void validatePassword(String password) {

        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("A senha é longa demais. Use uma senha mais curta.");
        }

    }

    static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String randomToken(int byteCount) {
        byte[] bytes = new byte[byteCount];
        this.secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String sha256(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(hash);
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }

    public record AuthenticationResponse(
            String accountId, String email, String accessToken, String refreshToken) {}

    public record MessageResponse(String message) {}

    public static class InvalidCredentialsException extends RuntimeException {}

    public static class EmailNotVerifiedException extends RuntimeException {}

    public static class InvalidRefreshTokenException extends RuntimeException {}

    public static class InvalidActionCodeException extends RuntimeException {}
}

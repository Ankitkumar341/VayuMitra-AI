package in.vayumitra.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {}

    public record SignupRequest(
            @NotBlank(message = "Name is required")
            @Size(min = 2, max = 60, message = "Name must be 2 to 60 characters")
            String name,

            @NotBlank(message = "Email is required")
            @Email(message = "Invalid email format")
            String email,

            @NotBlank(message = "Password is required")
            @Size(min = 8, max = 128, message = "Password must be at least 8 characters")
            String password) {}

    public record LoginRequest(
            String idToken,
            @Email(message = "Invalid email format")
            String email,
            String password) {}

    public record ResendVerificationRequest(
            @NotBlank(message = "Email is required")
            @Email(message = "Invalid email format")
            String email) {}

    public record VerificationStatusRequest(
            @NotBlank(message = "Email is required")
            @Email(message = "Invalid email format")
            String email,
            String password) {}

    public record VerificationStatusResponse(
            String email,
            boolean emailVerified,
            String message) {}

    public record AuthResponse(
            String uid,
            String email,
            String name,
            boolean emailVerified,
            String idToken,
            String verificationLink,
            String message) {}
}

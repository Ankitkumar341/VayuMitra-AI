package in.vayumitra.auth;

public record AuthenticatedUser(
        String uid,
        String email,
        String name,
        boolean emailVerified) {}

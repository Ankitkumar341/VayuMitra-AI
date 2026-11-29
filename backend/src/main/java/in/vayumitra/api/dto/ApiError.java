package in.vayumitra.api.dto;

import java.util.Map;

public record ApiError(
        String error,
        String message,
        String timestamp,
        String path,
        Map<String, String> fieldErrors) {}

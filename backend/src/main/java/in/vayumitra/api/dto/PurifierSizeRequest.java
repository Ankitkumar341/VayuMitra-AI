package in.vayumitra.api.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record PurifierSizeRequest(
        @NotNull(message = "Room area is required")
        @DecimalMin(value = "4.0", message = "Room area must be at least 4 m2")
        @DecimalMax(value = "250.0", message = "Room area cannot exceed 250 m2")
        Double roomAreaM2,

        @DecimalMin(value = "2.2", message = "Ceiling height must be at least 2.2 m")
        @DecimalMax(value = "6.0", message = "Ceiling height cannot exceed 6.0 m")
        Double ceilingHeightM,

        @NotNull(message = "Budget tier is required")
        HouseholdProfileRequest.BudgetTier budgetTier) {}

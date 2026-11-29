package in.vayumitra.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record HouseholdProfileRequest(
        @NotBlank(message = "City is required")
        @Size(min = 2, max = 80, message = "City must be between 2 and 80 characters")
        @Pattern(regexp = "^[\\p{L}0-9\\s,.'-]+$", message = "City contains invalid characters")
        String city,

        @NotEmpty(message = "At least 1 household member is required")
        @Size(min = 1, max = 12, message = "Household must have between 1 and 12 members")
        @Valid
        List<MemberInput> members,

        @NotNull(message = "Commute mode is required")
        CommuteMode commuteMode,

        @DecimalMin(value = "0.0", message = "Daily commute km cannot be negative")
        @DecimalMax(value = "200.0", message = "Daily commute km cannot exceed 200")
        double dailyCommuteKm,

        @NotNull(message = "Cooking fuel is required")
        CookingFuel cookingFuel,

        boolean hasAirPurifier,

        @DecimalMin(value = "4.0", message = "Room area must be at least 4 m2")
        @DecimalMax(value = "250.0", message = "Room area cannot exceed 250 m2")
        Double roomAreaM2,

        @NotNull(message = "Budget tier is required")
        BudgetTier budgetTier,

        @NotNull(message = "Language is required")
        Language language) {

    public record MemberInput(
            @NotNull(message = "Member type is required")
            MemberType type,
            boolean hasAsthma) {}

    public enum MemberType {
        ADULT,
        CHILD,
        ELDERLY
    }

    public enum CommuteMode {
        PETROL_CAR,
        TWO_WHEELER,
        PUBLIC_TRANSIT,
        EV,
        WALK_CYCLE,
        WFH
    }

    public enum CookingFuel {
        LPG,
        INDUCTION,
        BIOMASS,
        PNG
    }

    public enum BudgetTier {
        LOW,
        MEDIUM,
        HIGH
    }

    public enum Language {
        EN,
        HI
    }
}

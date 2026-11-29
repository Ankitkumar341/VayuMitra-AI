package in.vayumitra.ai;

import in.vayumitra.api.dto.HouseholdProfileRequest;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class PromptSanitizer {

    private static final Pattern CONTROL_CHARS = Pattern.compile("[\\p{Cntrl}&&[^\n\t]]");
    private static final Pattern INJECTION_PHRASES = Pattern.compile(
            "(?i)(ignore\\s+(all\\s+)?previous\\s+instructions|system\\s*:|assistant\\s*:|<\\|im_start\\|>|<\\|im_end\\|>)");

    public HouseholdProfileRequest sanitize(HouseholdProfileRequest raw) {
        String cleanCity = sanitizeText(raw.city(), 80);
        return new HouseholdProfileRequest(
                cleanCity,
                raw.members(),
                raw.commuteMode(),
                raw.dailyCommuteKm(),
                raw.cookingFuel(),
                raw.hasAirPurifier(),
                raw.roomAreaM2(),
                raw.budgetTier(),
                raw.language());
    }

    public String sanitizeText(String input, int maxLength) {
        if (input == null) {
            return "";
        }
        String noControl = CONTROL_CHARS.matcher(input).replaceAll(" ");
        String noInjection = INJECTION_PHRASES.matcher(noControl).replaceAll("");
        String collapsed = noInjection.trim().replaceAll("\\s+", " ");
        return collapsed.length() > maxLength ? collapsed.substring(0, maxLength) : collapsed;
    }
}

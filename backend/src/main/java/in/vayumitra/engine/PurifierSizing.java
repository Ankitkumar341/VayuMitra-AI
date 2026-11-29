package in.vayumitra.engine;

import in.vayumitra.api.dto.HouseholdProfileRequest;
import in.vayumitra.api.dto.PurifierSizeRequest;
import in.vayumitra.api.dto.PurifierSizeResponse;
import in.vayumitra.config.VayuMitraProperties;
import org.springframework.stereotype.Service;

@Service
public class PurifierSizing {

    private final VayuMitraProperties properties;

    public PurifierSizing(VayuMitraProperties properties) {
        this.properties = properties;
    }

    public PurifierSizeResponse calculate(PurifierSizeRequest request) {
        double height = request.ceilingHeightM() != null
                ? request.ceilingHeightM()
                : properties.engine().defaultCeilingHeightM();
        double volume = Math.round(request.roomAreaM2() * height * 10.0) / 10.0;
        double targetAch = properties.engine().purifierAchTarget();
        double requiredCadr = Math.round(volume * targetAch);

        String recommendation = switch (request.budgetTier()) {
            case LOW -> String.format(
                    "Target >= %.0f m3/h CADR. Under a tight budget, prioritize sealing door gaps and running a DIY HEPA box.",
                    requiredCadr);
            case MEDIUM -> String.format(
                    "Choose a True HEPA H13 purifier rated for at least %.0f m3/h CADR (%.1f ACH) for this %.1f m3 room.",
                    requiredCadr, targetAch, volume);
            case HIGH -> String.format(
                    "Select a high-CADR HEPA H13 + activated carbon purifier (>= %.0f m3/h) with PM2.5 auto-mode.",
                    requiredCadr);
        };

        String diyOption = String.format(
                "DIY Corsi-Rosenthal / Box Fan option: pair a 400 mm box fan with a MERV-13 / HEPA filter panel (~Rs 2,500-3,500) to deliver ~%.0f m3/h in emergencies.",
                Math.min(requiredCadr, 450.0));

        return new PurifierSizeResponse(volume, requiredCadr, targetAch, recommendation, diyOption);
    }
}

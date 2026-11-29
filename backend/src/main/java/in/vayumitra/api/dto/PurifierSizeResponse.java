package in.vayumitra.api.dto;

public record PurifierSizeResponse(
        double volumeM3,
        double requiredCadrM3h,
        double targetAch,
        String recommendation,
        String diyOption) {}

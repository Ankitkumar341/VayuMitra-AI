package in.vayumitra.telemetry;

public enum Severity {
    GOOD("Good", "low"),
    MODERATE("Moderate", "moderate"),
    UNHEALTHY_SENSITIVE("Unhealthy for Sensitive Groups", "elevated"),
    UNHEALTHY("Unhealthy", "high"),
    VERY_UNHEALTHY("Very Unhealthy", "very-high"),
    SEVERE("Severe", "severe");

    private final String label;
    private final String cssToken;

    Severity(String label, String cssToken) {
        this.label = label;
        this.cssToken = cssToken;
    }

    public String getLabel() {
        return label;
    }

    public String getCssToken() {
        return cssToken;
    }

    public static Severity fromUsAqi(int usAqi) {
        if (usAqi <= 50) {
            return GOOD;
        }
        if (usAqi <= 100) {
            return MODERATE;
        }
        if (usAqi <= 150) {
            return UNHEALTHY_SENSITIVE;
        }
        if (usAqi <= 200) {
            return UNHEALTHY;
        }
        if (usAqi <= 300) {
            return VERY_UNHEALTHY;
        }
        return SEVERE;
    }
}

package in.vayumitra.telemetry;

public class CityNotFoundException extends RuntimeException {

    public CityNotFoundException(String city) {
        super("No matching city found for '" + city + "'. Please check the spelling or try a nearby city.");
    }
}

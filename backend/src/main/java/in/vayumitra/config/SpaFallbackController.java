package in.vayumitra.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SpaFallbackController {

    // Forward client-side Angular routes to index.html without intercepting /api or static files.
    @GetMapping(value = {"/{path:[^\\.]*}", "/{path:[^\\.]*}/{subpath:[^\\.]*}"})
    public String forwardSpaRoutes() {
        return "forward:/index.html";
    }
}

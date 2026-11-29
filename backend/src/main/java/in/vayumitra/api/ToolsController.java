package in.vayumitra.api;

import in.vayumitra.api.dto.PurifierSizeRequest;
import in.vayumitra.api.dto.PurifierSizeResponse;
import in.vayumitra.engine.PurifierSizing;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tools")
public class ToolsController {

    private final PurifierSizing purifierSizing;
    private final TtsService ttsService;

    public ToolsController(PurifierSizing purifierSizing, TtsService ttsService) {
        this.purifierSizing = purifierSizing;
        this.ttsService = ttsService;
    }

    @PostMapping("/purifier-size")
    public PurifierSizeResponse sizePurifier(@Valid @RequestBody PurifierSizeRequest request) {
        return purifierSizing.calculate(request);
    }

    @GetMapping(value = "/tts", produces = "audio/mpeg")
    public ResponseEntity<byte[]> synthesizeBrief(
            @RequestParam(name = "lang", defaultValue = "en") String lang,
            @RequestParam(name = "text") String text) {
        byte[] mp3 = ttsService.synthesize(lang, text);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("audio/mpeg"))
                .body(mp3);
    }
}

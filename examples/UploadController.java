// A Spring Boot controller: put it next to your application class.
import com.shrinkee.ImageResult;
import com.shrinkee.Input;
import com.shrinkee.ProcessOptions;
import com.shrinkee.ShrinkeeApiException;
import com.shrinkee.ShrinkeeClient;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class UploadController {
    private static final Logger log = LoggerFactory.getLogger(UploadController.class);
    private final ShrinkeeClient client = ShrinkeeClient.create(System.getenv("SHRINKEE_API_KEY"));

    @PostMapping("/upload")
    public ResponseEntity<byte[]> upload(@RequestParam("image") MultipartFile image) throws IOException {
        try {
            ProcessOptions options = ProcessOptions.builder().format("webp").build();
            ImageResult result = client.optimize(Input.stream(image.getInputStream(), "upload"), options);
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(result.getContentType()))
                    .body(result.getData());
        } catch (ShrinkeeApiException error) {
            log.error("{} {}: {}", error.getStatus(), error.getCode(), error.getMessage());
            boolean badImage = error.getStatus() == 413 || error.getStatus() == 422;
            return ResponseEntity.status(badImage ? error.getStatus() : 502).build();
        }
    }
}

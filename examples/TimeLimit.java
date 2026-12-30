import com.shrinkee.ImageResult;
import com.shrinkee.ShrinkeeClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

public class TimeLimit {
    public static void main(String[] args) throws Exception {
        ShrinkeeClient client = ShrinkeeClient.builder()
                .apiKey(System.getenv("SHRINKEE_API_KEY"))
                .timeout(Duration.ofSeconds(20)) // one attempt
                .build();
        ImageResult result = client.optimize(Path.of("photo.jpg"));
        Files.write(Path.of("photo.webp"), result.getData());
    }
}

import com.shrinkee.ImageResult;
import com.shrinkee.Input;
import com.shrinkee.ProcessOptions;
import com.shrinkee.ShrinkeeClient;
import java.nio.file.Path;

/** Needs a real key and spends one image: SHRINKEE_API_KEY=... java -cp target/classes scripts/Smoke.java */
public class Smoke {
    public static void main(String[] args) {
        String apiKey = System.getenv("SHRINKEE_API_KEY");
        if (apiKey == null || apiKey.isEmpty()) {
            System.err.println("Set SHRINKEE_API_KEY first.");
            System.exit(1);
        }
        ImageResult result = ShrinkeeClient.create(apiKey).optimize(
                Input.path(Path.of("fixtures", "sample-400x300.png")), ProcessOptions.builder().format("webp").build());
        System.out.printf(
                "%s %d bytes, request %s%n",
                result.getContentType(), result.getData().length, result.getRequestId().orElse("none"));
    }
}

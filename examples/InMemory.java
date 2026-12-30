import com.shrinkee.ImageResult;
import com.shrinkee.Input;
import com.shrinkee.ProcessOptions;
import com.shrinkee.ShrinkeeClient;
import java.nio.file.Files;
import java.nio.file.Path;

public class InMemory {
    public static void main(String[] args) throws Exception {
        ShrinkeeClient client = ShrinkeeClient.create(System.getenv("SHRINKEE_API_KEY"));

        byte[] data = Files.readAllBytes(Path.of("photo.jpg")); // or Input.stream(stream, "photo.jpg")
        ProcessOptions options = ProcessOptions.builder().format("webp").build();
        ImageResult result = client.optimize(Input.bytes(data), options);

        result.getData(); // byte[]
        result.getContentType(); // "image/webp"
    }
}

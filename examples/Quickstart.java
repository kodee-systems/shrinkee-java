import com.shrinkee.ImageResult;
import com.shrinkee.Input;
import com.shrinkee.ProcessOptions;
import com.shrinkee.ShrinkeeClient;
import java.nio.file.Files;
import java.nio.file.Path;

public class Quickstart {
    public static void main(String[] args) throws Exception {
        ShrinkeeClient client = ShrinkeeClient.create(System.getenv("SHRINKEE_API_KEY"));

        Path photo = Path.of("photo.jpg");
        ProcessOptions options = ProcessOptions.builder().format("webp").build();
        ImageResult result = client.optimize(Input.path(photo), options);
        Files.write(Path.of("photo.webp"), result.getData());

        System.out.printf("photo.jpg %d bytes -> photo.webp %d bytes%n", Files.size(photo), result.getData().length);
    }
}

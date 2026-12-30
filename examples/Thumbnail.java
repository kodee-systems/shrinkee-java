import com.shrinkee.ImageResult;
import com.shrinkee.Input;
import com.shrinkee.ResizeOptions;
import com.shrinkee.ShrinkeeClient;
import java.nio.file.Files;
import java.nio.file.Path;

public class Thumbnail {
    public static void main(String[] args) throws Exception {
        ShrinkeeClient client = ShrinkeeClient.create(System.getenv("SHRINKEE_API_KEY"));

        ResizeOptions options = ResizeOptions.builder().width(400).height(400).format("webp").build();
        ImageResult result = client.resize(Input.path(Path.of("photo.jpg")), options);
        Files.write(Path.of("thumb.webp"), result.getData());
    }
}

import com.shrinkee.ImageResult;
import com.shrinkee.Input;
import com.shrinkee.ProcessOptions;
import com.shrinkee.ShrinkeeClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class WebpAndAvif {
    public static void main(String[] args) throws Exception {
        ShrinkeeClient client = ShrinkeeClient.create(System.getenv("SHRINKEE_API_KEY"));

        for (String format : List.of("webp", "avif")) {
            ProcessOptions options = ProcessOptions.builder().format(format).build();
            ImageResult result = client.optimize(Input.path(Path.of("photo.jpg")), options);
            Files.write(Path.of("photo." + format), result.getData());
        }
    }
}

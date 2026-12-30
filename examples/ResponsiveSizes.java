import com.shrinkee.ImageResult;
import com.shrinkee.Input;
import com.shrinkee.ResizeOptions;
import com.shrinkee.ShrinkeeClient;
import java.nio.file.Files;
import java.nio.file.Path;

public class ResponsiveSizes {
    public static void main(String[] args) throws Exception {
        ShrinkeeClient client = ShrinkeeClient.create(System.getenv("SHRINKEE_API_KEY"));

        for (int width : new int[] {400, 800, 1600}) {
            ResizeOptions options = ResizeOptions.builder().width(width).format("webp").build();
            ImageResult result = client.resize(Input.path(Path.of("photo.jpg")), options);
            Files.write(Path.of("photo-" + width + ".webp"), result.getData());
        }
    }
}

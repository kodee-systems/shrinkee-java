import com.shrinkee.ImageResult;
import com.shrinkee.Input;
import com.shrinkee.ProcessOptions;
import com.shrinkee.ShrinkeeClient;
import java.nio.file.Files;
import java.nio.file.Path;

public class HeicToJpeg {
    public static void main(String[] args) throws Exception {
        ShrinkeeClient client = ShrinkeeClient.create(System.getenv("SHRINKEE_API_KEY"));

        ProcessOptions options = ProcessOptions.builder().format("jpeg").quality(80).build();
        ImageResult result = client.optimize(Input.path(Path.of("IMG_0042.heic")), options);
        Files.write(Path.of("IMG_0042.jpg"), result.getData());
    }
}

import com.shrinkee.ImageResult;
import com.shrinkee.Input;
import com.shrinkee.ProcessOptions;
import com.shrinkee.ShrinkeeClient;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

public class Async {
    public static void main(String[] args) throws Exception {
        ShrinkeeClient client = ShrinkeeClient.create(System.getenv("SHRINKEE_API_KEY"));

        ProcessOptions options = ProcessOptions.builder().format("webp").build();

        CompletableFuture<ImageResult> call = client.optimizeAsync(Input.path(Path.of("photo.jpg")), options);
        call.thenAccept(result -> System.out.println(result.getData().length + " bytes"));
        call.join();
    }
}

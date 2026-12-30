import com.shrinkee.Input;
import com.shrinkee.ProcessOptions;
import com.shrinkee.ShrinkeeClient;
import java.nio.file.Path;

public class OwnKey {
    public static void main(String[] args) throws Exception {
        ShrinkeeClient client = ShrinkeeClient.create(System.getenv("SHRINKEE_API_KEY"));

        ProcessOptions options = ProcessOptions.builder().format("webp").idempotencyKey("product-1042-main").build();
        client.optimize(Input.path(Path.of("photo.jpg")), options);
    }
}

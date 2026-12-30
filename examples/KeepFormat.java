import com.shrinkee.ImageResult;
import com.shrinkee.ShrinkeeClient;
import java.nio.file.Files;
import java.nio.file.Path;

public class KeepFormat {
    public static void main(String[] args) throws Exception {
        ShrinkeeClient client = ShrinkeeClient.create(System.getenv("SHRINKEE_API_KEY"));

        ImageResult result = client.optimize(Path.of("logo.png"));
        if (result.isOriginalKept()) {
            System.out.println("Already as small as it gets, not billed");
        } else {
            Files.write(Path.of("logo.png"), result.getData());
        }
    }
}

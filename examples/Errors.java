import com.shrinkee.ShrinkeeApiException;
import com.shrinkee.ShrinkeeClient;
import java.nio.file.Path;

public class Errors {
    public static void main(String[] args) throws Exception {
        ShrinkeeClient client = ShrinkeeClient.create(System.getenv("SHRINKEE_API_KEY"));

        try {
            client.optimize(Path.of("photo.jpg"));
        } catch (ShrinkeeApiException error) {
            if (error.getStatus() == 402) {
                System.err.println("API billing or a card is needed: https://shrinkee.com/dashboard/billing");
            } else {
                System.err.printf("%d %s: %s (request %s)%n",
                        error.getStatus(), error.getCode(), error.getMessage(), error.getRequestId().orElse("none"));
            }
        }
    }
}

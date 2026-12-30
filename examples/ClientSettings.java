import com.shrinkee.ShrinkeeClient;
import java.time.Duration;

public class ClientSettings {
    public static void main(String[] args) throws Exception {
        ShrinkeeClient client = ShrinkeeClient.builder()
                .apiKey(System.getenv("SHRINKEE_API_KEY"))
                .timeout(Duration.ofSeconds(60)) // one attempt
                .maxRetries(2) // extra attempts; without it processMany uses 5
                .build();
        System.out.println(client.whoami().getWorkspaceName());
    }
}

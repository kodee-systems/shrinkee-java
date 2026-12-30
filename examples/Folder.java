import com.shrinkee.ManyOptions;
import com.shrinkee.ManyResult;
import com.shrinkee.ManyStream;
import com.shrinkee.ProcessOptions;
import com.shrinkee.ShrinkeeApiException;
import com.shrinkee.ShrinkeeClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class Folder {
    public static void main(String[] args) throws Exception {
        ShrinkeeClient client = ShrinkeeClient.create(System.getenv("SHRINKEE_API_KEY"));

        List<Path> files;
        try (Stream<Path> listing = Files.list(Path.of("photos"))) {
            files = listing.filter(Files::isRegularFile).collect(Collectors.toList());
        }
        Files.createDirectories(Path.of("optimized"));

        ProcessOptions webp = ProcessOptions.builder().format("webp").quality(80).build();
        try (ManyStream results = client.processMany(files, ManyOptions.optimize(webp).concurrency(8))) {
            for (ManyResult item : results) {
                if (item.isOk()) {
                    String name = Path.of(item.getId()).getFileName().toString().replaceFirst("\\.[^.]*$", "");
                    Files.write(Path.of("optimized", name + ".webp"), item.getResult().get().getData());
                } else {
                    ShrinkeeApiException error = item.getError().get();
                    System.err.println(item.getId() + ": " + error.getCode() + " " + error.getMessage());
                }
            }
        }
    }
}

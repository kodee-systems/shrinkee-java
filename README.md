![Shrinkee](https://shrinkee.com/brand/readme-header-1280x320.png)

# Shrinkee Java SDK

[![JitPack](https://jitpack.io/v/com.shrinkee/shrinkee-java.svg)](https://jitpack.io/#com.shrinkee/shrinkee-java) [![CI](https://github.com/kodee-systems/shrinkee-java/actions/workflows/ci.yml/badge.svg)](https://github.com/kodee-systems/shrinkee-java/actions/workflows/ci.yml) [![Java 11+](https://img.shields.io/badge/Java-11%2B-E76F00)](https://dev.java) [![License: MIT](https://img.shields.io/badge/license-MIT-blue)](https://github.com/kodee-systems/shrinkee-java/blob/main/LICENSE)

Use the [Shrinkee](https://shrinkee.com) API from Java to compress, convert, and resize images. Send JPEG, PNG, WebP, AVIF, JPEG XL, HEIC, TIFF, or GIF. Get back an optimized JPEG, PNG, WebP, AVIF, or JPEG XL. Processing runs on Shrinkee's servers, so you don't have to run or scale it yourself.

- **No image libraries to install.** HEIC, AVIF, and JPEG XL work without native codecs on your machine.
- **No gain, no charge.** When the format and the dimensions stay the same and the image can't get smaller, you get the original back and it isn't billed.
- **Safe retries.** Server-busy responses and network errors are retried automatically, and the same job isn't billed twice.
- **Whole folders.** `processMany` processes up to 16 images at a time and yields each result as soon as it's ready.
- **No dependencies.** The library uses the `HttpClient` of the JDK.

Java 11 or newer. Blocking and asynchronous calls.

## Quickstart

1. Create a key at [shrinkee.com/dashboard/api](https://shrinkee.com/dashboard/api). 100 images a month free, no card. After that from 5 USD a month, 2.95 USD per 1,000 images ([Pricing](#pricing)).
2. Set the environment variable `SHRINKEE_API_KEY`: `export SHRINKEE_API_KEY="..."` on macOS and Linux, `$env:SHRINKEE_API_KEY = "..."` in PowerShell.
3. Install the package and put a `photo.jpg` in the project folder.

The package comes from [JitPack](https://jitpack.io), so add its repository too. Maven (`pom.xml`):

```xml
<properties>
  <maven.compiler.release>11</maven.compiler.release>
</properties>

<repositories>
  <repository>
    <id>jitpack.io</id>
    <url>https://jitpack.io</url>
  </repository>
</repositories>

<dependencies>
  <dependency>
    <groupId>com.shrinkee</groupId>
    <artifactId>shrinkee-java</artifactId>
    <version>1.0.1</version>
  </dependency>
</dependencies>
```

Gradle (`settings.gradle.kts`, then `build.gradle.kts`):

```kotlin
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven("https://jitpack.io") {
            content { includeGroup("com.shrinkee") }
        }
    }
}
```

```kotlin
plugins {
    application
}

application {
    mainClass = "Quickstart"
}

dependencies {
    implementation("com.shrinkee:shrinkee-java:1.0.1")
}
```

Save this as `Quickstart.java` in `src/main/java/` and run it with `mvn -q compile exec:java -Dexec.mainClass=Quickstart`:

```java
import com.shrinkee.ImageResult;
import com.shrinkee.Input;
import com.shrinkee.ProcessOptions;
import com.shrinkee.ShrinkeeClient;
import java.nio.file.Files;
import java.nio.file.Path;

public class Quickstart {
    public static void main(String[] args) throws Exception {
        ShrinkeeClient client = ShrinkeeClient.create(System.getenv("SHRINKEE_API_KEY"));

        Path photo = Path.of("photo.jpg");
        ProcessOptions options = ProcessOptions.builder().format("webp").build();
        ImageResult result = client.optimize(Input.path(photo), options);
        Files.write(Path.of("photo.webp"), result.getData());

        System.out.printf("photo.jpg %d bytes -> photo.webp %d bytes%n", Files.size(photo), result.getData().length);
    }
}
```

It writes `photo.webp` and prints both sizes. With Gradle, run it with `./gradlew run`.

## Common tasks

These snippets use the `client` from the quickstart. The classes are in `com.shrinkee`, `Files` and `Path` in `java.nio.file`. Imports are omitted for brevity. Complete programs are in [`examples/`](https://github.com/kodee-systems/shrinkee-java/tree/main/examples).

### Convert HEIC photos to JPEG

Convert iPhone photos to JPEG for wider compatibility.

```java
ProcessOptions options = ProcessOptions.builder().format("jpeg").quality(80).build();
ImageResult result = client.optimize(Input.path(Path.of("IMG_0042.heic")), options);
Files.write(Path.of("IMG_0042.jpg"), result.getData());
```

### Make WebP and AVIF

Create both formats from the same image.

```java
for (String format : List.of("webp", "avif")) {
    ProcessOptions options = ProcessOptions.builder().format(format).build();
    ImageResult result = client.optimize(Input.path(Path.of("photo.jpg")), options);
    Files.write(Path.of("photo." + format), result.getData());
}
```

### Make a thumbnail

The image fits inside the box and keeps its proportions. Nothing is cropped or enlarged.

```java
ResizeOptions options = ResizeOptions.builder().width(400).height(400).format("webp").build();
ImageResult result = client.resize(Input.path(Path.of("photo.jpg")), options);
Files.write(Path.of("thumb.webp"), result.getData());
```

### Make sizes for `srcset`

If you set only the width, the height is calculated to keep the proportions. Each size is billed as one image.

```java
for (int width : new int[] {400, 800, 1600}) {
    ResizeOptions options = ResizeOptions.builder().width(width).format("webp").build();
    ImageResult result = client.resize(Input.path(Path.of("photo.jpg")), options);
    Files.write(Path.of("photo-" + width + ".webp"), result.getData());
}
```

### Shrink without changing the format

Omit `format` to keep the format of a JPEG, PNG, WebP, AVIF, or JPEG XL. HEIC, TIFF, and GIF become JPEG.

```java
ImageResult result = client.optimize(Path.of("logo.png"));
if (result.isOriginalKept()) {
    System.out.println("Already as small as it gets, not billed");
} else {
    Files.write(Path.of("logo.png"), result.getData());
}
```

### Work with bytes instead of files

Use this when the image is already in memory, for example after an upload or a download from object storage.

```java
byte[] data = Files.readAllBytes(Path.of("photo.jpg")); // or Input.stream(stream, "photo.jpg")
ProcessOptions options = ProcessOptions.builder().format("webp").build();
ImageResult result = client.optimize(Input.bytes(data), options);

result.getData(); // byte[]
result.getContentType(); // "image/webp"
```

### Process a whole folder

A failed image doesn't stop the others. Only a 401, 402, or 403, or `DAILY_CAP_REACHED` stops the run.

```java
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
```

Files that differ only in the extension get the same output name here, so add something to the name if your folder has such pairs. The snippet needs `java.util.List`, `java.util.stream.Stream` and `java.util.stream.Collectors`.

### Optimize uploads

A handler for Spring Boot. It returns 413 or 422 when the API rejects the image and 502 for any other error, and logs the details on the server.

Add `org.springframework.boot:spring-boot-starter-web` to your project ([start.spring.io](https://start.spring.io) sets one up).

```java
@RestController
public class UploadController {
    private static final Logger log = LoggerFactory.getLogger(UploadController.class);
    private final ShrinkeeClient client = ShrinkeeClient.create(System.getenv("SHRINKEE_API_KEY"));

    @PostMapping("/upload")
    public ResponseEntity<byte[]> upload(@RequestParam("image") MultipartFile image) throws IOException {
        try {
            ProcessOptions options = ProcessOptions.builder().format("webp").build();
            ImageResult result = client.optimize(Input.stream(image.getInputStream(), "upload"), options);
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(result.getContentType()))
                    .body(result.getData());
        } catch (ShrinkeeApiException error) {
            log.error("{} {}: {}", error.getStatus(), error.getCode(), error.getMessage());
            boolean badImage = error.getStatus() == 413 || error.getStatus() == 422;
            return ResponseEntity.status(badImage ? error.getStatus() : 502).build();
        }
    }
}
```

Spring Boot accepts 1 MB per file by default. In `application.properties`, set `spring.servlet.multipart.max-file-size=50MB` and `spring.servlet.multipart.max-request-size=51MB`.

This is a minimal example. Anyone who can reach the endpoint can use up your API budget. Before you make it public, require a sign-in or add rate limiting. Each image is held in memory while it is processed, so also limit how many uploads run at once.

### Handle errors

The SDK throws API errors as `ShrinkeeApiException`.

```java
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
```

### Set a time limit or cancel

The default timeout for one attempt is 60 seconds. Use this instead of the client above.

```java
ShrinkeeClient client = ShrinkeeClient.builder()
        .apiKey(System.getenv("SHRINKEE_API_KEY"))
        .timeout(Duration.ofSeconds(20)) // one attempt
        .build();
```

Cancel the `CompletableFuture` of an asynchronous call to end it. Closing the `ManyStream` ends a `processMany` run.

### Call it without blocking

`optimizeAsync`, `processAsync`, `resizeAsync` and `whoamiAsync` return a `CompletableFuture`. A small command line program has to wait for it with `join()` before it ends.

```java
ProcessOptions options = ProcessOptions.builder().format("webp").build();

CompletableFuture<ImageResult> call = client.optimizeAsync(Input.path(Path.of("photo.jpg")), options);
call.thenAccept(result -> System.out.println(result.getData().length + " bytes"));
```

## API

### Client

To set your own values, create the client like this instead of the client above.

```java
ShrinkeeClient client = ShrinkeeClient.builder()
        .apiKey(System.getenv("SHRINKEE_API_KEY"))
        .timeout(Duration.ofSeconds(60)) // one attempt
        .maxRetries(2) // extra attempts; without it processMany uses 5
        .build();
```

### Methods

| Method | Returns | What it does |
| --- | --- | --- |
| `optimize(Input, ProcessOptions)` | `ImageResult` | Compress an image, or convert it to another format |
| `process(Input, ProcessOptions)` | `ImageResult` | The same as `optimize` |
| `resize(Input, ResizeOptions)` | `ImageResult` | Resize an image, and optionally convert it |
| `processMany(Iterable<Path>, ManyOptions)` | `ManyStream` of `ManyResult` | Process many images, one request each. Results arrive in the order they finish |
| `whoami()` | `Whoami` | Show which workspace the key belongs to. A quick way to test a key |

An `Input` is `Input.path(...)`, `Input.bytes(...)`, or `Input.stream(...)`. `optimize` and `process` also take just a `Path`, without options. Options are set on a builder.

### Options

| Option | Used by | Meaning |
| --- | --- | --- |
| `format` | all | `webp`, `avif`, `jpeg`, `png`, or `jxl`. Default: the input format; HEIC, TIFF, and GIF become JPEG |
| `quality` | all | 1 to 100, default 75. PNG is lossless and ignores it. JPEG XL is lossless at 100 |
| `maxWidth`, `maxHeight` | `optimize` | Maximum width and height in pixels. An image already within both limits isn't resized |
| `width`, `height` | `resize` | Target size in pixels. At least one is required |
| `resizeMode` | `resize` | `fit` (default) keeps the image inside the box. `cover` fills the box, so one side can be longer than requested |
| `idempotencyKey` | single calls | Your own key for this job, 8 to 128 characters. Default: a new key for each call |

`contain` and `inside` do the same as `fit`; `outside` does the same as `cover`. No mode crops the image.

### Result

| Field | Type | Meaning |
| --- | --- | --- |
| `getData()` | `byte[]` | The image |
| `getContentType()` | `String` | For example `image/webp` |
| `isOriginalKept()` | `boolean` | `true` when the original came back and was not billed |
| `getRequestId()` | `Optional<String>` | Include it when you contact support |

Each `ManyResult` has `getId()`, `isOk()`, `getResult()` and `getError()`. `getId()` is the path. To use your own ids, pass an `Iterator<ManyInput>` instead of the paths and create each item with `ManyInput.of(id, input)`.

### Errors

`ShrinkeeApiException` has `getStatus()`, `getCode()`, `getMessage()`, `getDetails()`, `getRetryAfterSeconds()`, and `getRequestId()`. The most common errors:

| Status | Code | Why | What to do |
| --- | --- | --- | --- |
| 401 | `E_AUTH_INVALID_API_KEY`, `MISSING_API_KEY` | The key is wrong, revoked, or empty | Check `SHRINKEE_API_KEY` |
| 402 | `API_FREE_LIMIT_REACHED` | The 100 free images of the month are used | [Turn on API billing](https://shrinkee.com/dashboard/api), or wait for the next month |
| 402 | `API_SUBSCRIPTION_REQUIRED` | The workspace has no API billing and no free images | [Turn it on](https://shrinkee.com/dashboard/api) |
| 403 | `API_EMAIL_NOT_CONFIRMED` | Free images wait for the e-mail address to be confirmed | [Send the mail again](https://shrinkee.com/dashboard/api) |
| 402 | `PAYMENT_METHOD_REQUIRED` | There is no card on file | [Add one](https://shrinkee.com/dashboard/billing) |
| 409 | `IDEMPOTENCY_KEY_REUSED` | You already used this key for a different file or different options | Use a new key |
| 413 | `HTTP_LIMIT_EXCEEDED` | The file or its dimensions are too large | See [Limits](#limits) |
| 422 | `HTTP_DECODE_FAILED`, `HTTP_INVALID_IMAGE` | The file isn't an image we can read | Check the file |
| 429 | `SERVER_BUSY`, `MINUTE_CAP_REACHED`, `HOURLY_CAP_REACHED` | The service is busy, or the workspace reached its limit per minute or hour | Retried for you |
| 429 | `DAILY_CAP_REACHED` | The workspace reached its daily image limit | Try again after midnight UTC |
| 503 | `TIME_LIMIT`, `HTTP_INTERNAL` | Processing took too long, or the service had a problem | Retried for you |
| 0 | `NETWORK_ERROR` | No response arrived, or the time limit was reached | Retried for you |
| — | `ABORTED_AFTER_FATAL` | `processMany` stopped before it started this file, because an earlier error affects every file | Fix that error, then process this file again |

All codes: [error reference](https://shrinkee.com/docs/errors).

## Retries and billing

- HTTP 429, HTTP 503, and network errors are retried: up to 2 more times for a single call, and up to 5 more times per file in `processMany`. If the API sends `Retry-After`, the SDK waits that long. `whoami` is never retried.
- Every call has an `Idempotency-Key`, and its retries reuse it. That's why the same job isn't billed twice.
- The API remembers an `Idempotency-Key` for 7 days. Within that time, repeating a call with the same key, file, and options counts as the same job and isn't billed again. Reusing the key with a different file or different options returns 409.
- Set your own key if your program might repeat the whole job, for example after a restart:

```java
ProcessOptions options = ProcessOptions.builder().format("webp").idempotencyKey("product-1042-main").build();
```

- You pay only when an image gets smaller, is converted, or is resized. Failed images and returned originals are free.
- `processMany` doesn't start new files after a 401, 402, or 403, or `DAILY_CAP_REACHED`. The remaining files come back with the code `ABORTED_AFTER_FATAL` and aren't billed.

## Limits

| Limit | Value |
| --- | --- |
| File | 50 MiB |
| Dimensions | 33,554,432 pixels in total (about 5800 × 5800), 16,384 pixels per side |
| Processing time | 30 seconds per image |
| `processMany` concurrency | 1 to 16, default 4 |
| Images per workspace | 10,000 per minute, 100,000 per hour, 1,000,000 per day |

iPhone photos of 12 or 24 megapixels fit. A 48-megapixel photo is too large and isn't billed. For a GIF, only the first frame is used. See all [limits](https://shrinkee.com/docs/api/limits).

## Pricing

100 images a month free, no card. After that from 5 USD a month, 2.95 USD per 1,000 images. Prices are graduated. A payment card is needed only for API billing. Details on [shrinkee.com/pricing](https://shrinkee.com/pricing).

## Help

- **Documentation:** [Java](https://shrinkee.com/docs/sdk/java), [API reference](https://shrinkee.com/docs/api), [changelog](https://github.com/kodee-systems/shrinkee-java/blob/main/CHANGELOG.md)
- **Bugs in this SDK:** [open an issue](https://github.com/kodee-systems/shrinkee-java/issues) and include the request ID. Never post your API key.
- **Account and billing:** [support@shrinkee.com](mailto:support@shrinkee.com)
- **Security problems:** follow [SECURITY.md](https://github.com/kodee-systems/shrinkee-java/blob/main/SECURITY.md). Don't report them in a public issue.
- **Contributing:** see [CONTRIBUTING.md](https://github.com/kodee-systems/shrinkee-java/blob/main/CONTRIBUTING.md)

## License

[MIT](https://github.com/kodee-systems/shrinkee-java/blob/main/LICENSE). Shrinkee is developed by [Kodee](https://www.kodeedev.com).

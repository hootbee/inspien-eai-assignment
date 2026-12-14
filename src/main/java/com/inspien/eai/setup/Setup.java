package com.inspien.eai.setup;

import com.inspien.eai.Config;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Step 0, run once: calls the recruiting API, then decrypts the connection info
 * and decodes SAMPLE_DATA. Results go to setup-output/ (git-ignored) so you can
 * copy the values into config.properties.
 *
 * Run: java -cp target/eai-assignment.jar com.inspien.eai.setup.Setup
 */
public class Setup {

    private static final String[] CONN_FIELDS = {"ORDER_TB_CONN", "SHIPMENT_TB_CONN", "FTP_CONN"};

    public static void main(String[] args) throws Exception {
        Config config = Config.load();
        String phone = config.get("applicant.phone");

        String requestBody = """
                {"NAME":"%s","PHONE_NUMBER":"%s","E_MAIL":"%s"}"""
                .formatted(config.get("applicant.name"), phone, config.get("applicant.email"));
        String basicAuth = Base64.getEncoder().encodeToString(
                (config.get("api.username") + ":" + config.get("api.password")).getBytes(StandardCharsets.UTF_8));

        HttpRequest request = HttpRequest.newBuilder(URI.create(config.get("api.url")))
                .header("Content-Type", "application/json; charset=UTF-8")
                .header("Authorization", "Basic " + basicAuth)
                .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        Path out = Files.createDirectories(Path.of("setup-output"));
        Files.writeString(out.resolve("response.json"), response.body());
        System.out.println("HTTP " + response.statusCode() + ", raw response saved to setup-output/response.json");
        if (response.statusCode() != 200) {
            System.out.println(response.body());
            return;
        }

        StringBuilder result = new StringBuilder();
        result.append("APPLICANT_KEY = ").append(field(response.body(), "APPLICANT_KEY")).append("\n\n");
        // Each *_CONN is an object whose values (URL, ID, PASSWORD, ...) are encrypted one by one.
        for (String name : CONN_FIELDS) {
            Matcher object = Pattern.compile("\"" + name + "\"\\s*:\\s*\\{([^}]*)\\}").matcher(response.body());
            if (!object.find()) {
                result.append(name).append(" = (not found, check response.json)\n\n");
                continue;
            }
            Matcher entry = Pattern.compile("\"(\\w+)\"\\s*:\\s*\"([^\"]*)\"").matcher(object.group(1));
            while (entry.find()) {
                result.append(name).append('.').append(entry.group(1)).append(" = ")
                        .append(Crypto.decrypt(entry.group(2), phone)).append('\n');
            }
            result.append('\n');
        }
        String sample = field(response.body(), "SAMPLE_DATA");
        if (sample != null) {
            String xml = new String(Base64.getDecoder().decode(sample), Charset.forName("EUC-KR"));
            Files.writeString(out.resolve("sample.xml"), xml);
            result.append("SAMPLE_DATA decoded to setup-output/sample.xml\n");
        }
        Files.writeString(out.resolve("decrypted.txt"), result);
        System.out.println(result);
    }

    /** Reads a top-level string value from the JSON response; enough here, so no JSON library. */
    static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }
}

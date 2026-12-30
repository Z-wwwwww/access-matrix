package com.platform.core.infrastructure.security;

import com.platform.core.infrastructure.config.properties.AppSecurityProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Component
public class HibpClient {

    private static final Logger log = LoggerFactory.getLogger(HibpClient.class);

    private final AppSecurityProperties.PasswordPolicy cfg;
    private final HttpClient http;

    public HibpClient(AppSecurityProperties props) {
        this.cfg = props.passwordPolicy();
        this.http = HttpClient.newBuilder()
                .connectTimeout(cfg.hibpTimeout())
                .build();
    }

    public enum Result { NOT_FOUND, BREACHED, UNAVAILABLE }

    /**
     * Has this password been seen in a breach (>=1 occurrence)? {@code UNAVAILABLE} when HIBP
     * gave no answer; whether that refuses the password is the caller's decision
     * ({@code failOpenOnHibpError}).
     */
    public Result check(String plain) {
        if (!cfg.hibpEnabled() || plain == null || plain.isEmpty()) return Result.NOT_FOUND;
        try {
            String sha1 = sha1Hex(plain).toUpperCase();
            String prefix = sha1.substring(0, 5);
            String suffix = sha1.substring(5);

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(cfg.hibpBaseUrl() + "/range/" + prefix))
                    .timeout(cfg.hibpTimeout())
                    .header("Add-Padding", "true")
                    .GET()
                    .build();

            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) {
                log.warn("HIBP returned status {}", resp.statusCode());
                return Result.UNAVAILABLE;
            }
            for (String line : resp.body().split("\r?\n")) {
                int sep = line.indexOf(':');
                if (sep < 0) continue;
                String hashSuffix = line.substring(0, sep).trim();
                if (hashSuffix.equalsIgnoreCase(suffix)) {
                    String countStr = line.substring(sep + 1).trim();
                    try {
                        return Integer.parseInt(countStr) > 0 ? Result.BREACHED : Result.NOT_FOUND;
                    } catch (NumberFormatException ignored) {
                        return Result.BREACHED;
                    }
                }
            }
            return Result.NOT_FOUND;
        } catch (Exception e) {
            // toString: a timeout or refused connection often has no message at all.
            log.warn("HIBP query failed: {}", e.toString());
            return Result.UNAVAILABLE;
        }
    }

    private static String sha1Hex(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            return HexFormat.of().formatHex(md.digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}

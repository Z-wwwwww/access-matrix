package com.platform.core.infrastructure.security;

import com.platform.core.infrastructure.config.properties.AppSecurityProperties;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/** "Leaked" and "could not ask" are different answers. */
class HibpClientTest {

    /** SHA-1 of "password": 5BAA6 + 1E4C9B93F3F0682250B6CF8331B7EE68FD8. */
    private static final String SUFFIX = "1E4C9B93F3F0682250B6CF8331B7EE68FD8";

    private HttpServer server;
    private int status = 200;
    private String body = "";

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/range/5BAA6", exchange -> {
            byte[] bytes = body.getBytes();
            exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void listedPasswordIsBreached() {
        body = "0018A45C4D1DEF81644B54AB7F969B88D65:3\r\n" + SUFFIX + ":9545824";
        assertThat(client().check("password")).isEqualTo(HibpClient.Result.BREACHED);
    }

    @Test
    void unlistedOrPaddingOnlyIsNotFound() {
        body = "0018A45C4D1DEF81644B54AB7F969B88D65:3\r\n" + SUFFIX + ":0";
        assertThat(client().check("password")).isEqualTo(HibpClient.Result.NOT_FOUND);
        body = "0018A45C4D1DEF81644B54AB7F969B88D65:3";
        assertThat(client().check("password")).isEqualTo(HibpClient.Result.NOT_FOUND);
    }

    @Test
    void errorAnswerIsUnavailable() {
        status = 503;
        assertThat(client().check("password")).isEqualTo(HibpClient.Result.UNAVAILABLE);
    }

    @Test
    void unreachableIsUnavailable() {
        HibpClient client = client();
        server.stop(0);
        assertThat(client.check("password")).isEqualTo(HibpClient.Result.UNAVAILABLE);
    }

    private HibpClient client() {
        String url = "http://" + server.getAddress().getAddress().getHostAddress() + ":" + server.getAddress().getPort();
        return new HibpClient(new AppSecurityProperties(null, null, null, null,
                new AppSecurityProperties.PasswordPolicy(8, 128, true, true, true, true,
                        true, url, Duration.ofSeconds(2), false), null));
    }
}

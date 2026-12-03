package ru.itmo.soa.spacemarine.web.consul;

import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;
import javax.servlet.annotation.WebListener;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.logging.Logger;

@WebListener
public class ConsulRegistrationListener implements ServletContextListener {

    private static final Logger LOG = Logger.getLogger(ConsulRegistrationListener.class.getName());

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    private String consulHost;
    private int consulPort;
    private String serviceId;
    private String serviceName;
    private String serviceAddress;
    private int servicePort;
    private String serviceScheme;
    private String healthCheckUrl;
    private boolean enabled;
    private volatile boolean registered = false;

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        this.enabled = Boolean.parseBoolean(resolve("consul.enabled", "CONSUL_ENABLED", "true"));
        this.consulHost = resolve("consul.host", "CONSUL_HOST", "127.0.0.1");
        this.consulPort = Integer.parseInt(resolve("consul.port", "CONSUL_PORT", "21500"));
        this.serviceId = resolve("consul.service.id", "CONSUL_SERVICE_ID", "spacemarine-service-21038");
        this.serviceName = resolve("consul.service.name", "CONSUL_SERVICE_NAME", "spacemarine-service");
        this.serviceAddress = resolve("consul.service.address", "CONSUL_SERVICE_ADDRESS", "helios");
        this.servicePort = Integer.parseInt(resolve("consul.service.port", "CONSUL_SERVICE_PORT", "21038"));
        this.serviceScheme = resolve("consul.service.scheme", "CONSUL_SERVICE_SCHEME", "https");
        this.healthCheckUrl = resolve("consul.health.url", "CONSUL_HEALTH_URL",
                "https://127.0.0.1:" + servicePort + "/api/v1/health");

        if (!enabled) {
            LOG.info("Consul registration is disabled.");
            return;
        }

        Thread registrationThread = new Thread(this::registerWithRetry, "consul-register-spacemarine");
        registrationThread.setDaemon(true);
        registrationThread.start();
    }

    private void registerWithRetry() {
        String registerUrl = String.format("http://%s:%d/v1/agent/service/register", consulHost, consulPort);
        String payload = "{"
                + "\"ID\":\"" + escape(serviceId) + "\","
                + "\"Name\":\"" + escape(serviceName) + "\","
                + "\"Address\":\"" + escape(serviceAddress) + "\","
                + "\"Port\":" + servicePort + ","
                + "\"Tags\":[\"soa-lab3\",\"wildfly\",\"jax-rs\",\"ejb\",\"https\"],"
                + "\"Meta\":{\"scheme\":\"" + escape(serviceScheme) + "\",\"apiPrefix\":\"/api/v1\"},"
                + "\"Check\":{"
                + "  \"Name\":\"SpaceMarine Service HTTPS Health Check\","
                + "  \"HTTP\":\"" + escape(healthCheckUrl) + "\","
                + "  \"Method\":\"GET\","
                + "  \"TLSSkipVerify\":true,"
                + "  \"Interval\":\"10s\","
                + "  \"Timeout\":\"5s\","
                + "  \"DeregisterCriticalServiceAfter\":\"1m\""
                + "}"
                + "}";

        try {
            Thread.sleep(2000L);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return;
        }

        int maxAttempts = 5;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(registerUrl))
                        .timeout(Duration.ofSeconds(5))
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString(payload))
                        .build();

                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() >= 200 && response.statusCode() < 300) {
                    registered = true;
                    LOG.info("Registered '" + serviceName + "' (id='" + serviceId + "') at "
                            + serviceScheme + "://" + serviceAddress + ":" + servicePort
                            + " in Consul (" + consulHost + ":" + consulPort + "), health=" + healthCheckUrl);
                    return;
                }
                LOG.warning("Attempt " + attempt + "/" + maxAttempts + ": Consul returned HTTP "
                        + response.statusCode() + ": " + response.body());
            } catch (Exception ex) {
                LOG.warning("Attempt " + attempt + "/" + maxAttempts
                        + ": failed to register in Consul at " + registerUrl + ": " + ex.getMessage());
            }

            if (attempt < maxAttempts) {
                try {
                    Thread.sleep(2000L);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
        LOG.severe("Could not register '" + serviceName + "' in Consul after " + maxAttempts + " attempts.");
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        if (!enabled || !registered) {
            return;
        }
        String deregisterUrl = String.format("http://%s:%d/v1/agent/service/deregister/%s",
                consulHost, consulPort, serviceId);
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(deregisterUrl))
                    .timeout(Duration.ofSeconds(5))
                    .PUT(HttpRequest.BodyPublishers.noBody())
                    .build();
            httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            registered = false;
            LOG.info("Deregistered '" + serviceName + "' (id='" + serviceId + "') from Consul.");
        } catch (Exception ex) {
            LOG.warning("Failed to deregister '" + serviceId + "' from Consul: " + ex.getMessage());
        }
    }

    private static String resolve(String sysProp, String envVar, String defaultValue) {
        String val = System.getProperty(sysProp);
        if (val != null && !val.trim().isEmpty()) {
            return val.trim();
        }
        val = System.getenv(envVar);
        if (val != null && !val.trim().isEmpty()) {
            return val.trim();
        }
        return defaultValue;
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}

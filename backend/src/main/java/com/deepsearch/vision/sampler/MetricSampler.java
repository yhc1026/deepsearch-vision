package com.deepsearch.vision.sampler;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.deepsearch.vision.dao.VisionDao;
import com.deepsearch.vision.model.MetricSample;
import com.deepsearch.vision.model.Run;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 已结束的 run 从 Prometheus 回填容器 CPU / 内存采样（cAdvisor 指标，5s 步长）。
 * mode=compose 按 docker compose service 标签查询；mode=k8s 按 namespace/pod 查询，pod 名前缀映射回 service。
 */
@Component
public class MetricSampler {

    private static final Logger log = LoggerFactory.getLogger(MetricSampler.class);
    private static final String SERVICE_LABEL = "container_label_com_docker_compose_service";
    private static final String SERVICES_REGEX =
            "orchestrator|network-search|database-query|vector-search|memory-agent|document-writer|summary-agent";
    private static final Pattern POD_SERVICE = Pattern.compile(
            "^(" + SERVICES_REGEX + ")-.*");

    private final VisionDao dao;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newHttpClient();
    private final String promUrl;
    private final String mode;
    private final String namespace;

    public MetricSampler(VisionDao dao, ObjectMapper mapper,
                         @Value("${vision.prometheus.url:http://localhost:9090}") String promUrl,
                         @Value("${vision.prometheus.mode:k8s}") String mode,
                         @Value("${vision.prometheus.namespace:deepsearch}") String namespace) {
        this.dao = dao;
        this.mapper = mapper;
        this.promUrl = promUrl.replaceAll("/+$", "");
        this.mode = mode;
        this.namespace = namespace;
    }

    @Scheduled(fixedDelay = 10000)
    public void sampleFinishedRuns() {
        for (Run run : dao.listRunsPendingMetricSample(10)) {
            try {
                sample(run);
                dao.markMetricsSampled(run.runId());
            } catch (Exception e) {
                log.warn("sample metrics failed run={}: {}", run.runId(), e.getMessage());
            }
        }
    }

    private void sample(Run run) throws Exception {
        if (run.startedAt() == null || run.endedAt() == null) {
            return;
        }
        long start = run.startedAt().toEpochSecond();
        long end = Math.max(run.endedAt().toEpochSecond(), start + 5);

        String keyLabel;
        String cpuQuery;
        String memQuery;
        if ("compose".equalsIgnoreCase(mode)) {
            keyLabel = SERVICE_LABEL;
            String selector = SERVICE_LABEL + "=~\"" + SERVICES_REGEX + "\"";
            cpuQuery = "sum by (" + SERVICE_LABEL + ") (rate(container_cpu_usage_seconds_total{" + selector + "}[1m]))";
            memQuery = "sum by (" + SERVICE_LABEL + ") (container_memory_working_set_bytes{" + selector + "})";
        } else {
            keyLabel = "pod";
            String selector = "namespace=\"" + namespace + "\",container!=\"\",container!=\"POD\"";
            cpuQuery = "sum by (pod) (rate(container_cpu_usage_seconds_total{" + selector + "}[1m]))";
            memQuery = "sum by (pod) (container_memory_working_set_bytes{" + selector + "})";
        }

        Map<String, Map<Long, Double>> cpu = byService(queryRange(cpuQuery, start, end, keyLabel));
        Map<String, Map<Long, Double>> mem = byService(queryRange(memQuery, start, end, keyLabel));

        Set<String> services = new HashSet<>(cpu.keySet());
        services.addAll(mem.keySet());
        List<MetricSample> samples = new ArrayList<>();
        for (String service : services) {
            Map<Long, Double> cpuPoints = cpu.getOrDefault(service, Map.of());
            Map<Long, Double> memPoints = mem.getOrDefault(service, Map.of());
            Set<Long> times = new TreeSet<>(cpuPoints.keySet());
            times.addAll(memPoints.keySet());
            for (Long ts : times) {
                Double cpuValue = cpuPoints.get(ts);
                Double memValue = memPoints.get(ts);
                OffsetDateTime time = OffsetDateTime.ofInstant(Instant.ofEpochSecond(ts), ZoneOffset.UTC);
                samples.add(new MetricSample(time, service, cpuValue,
                        memValue == null ? null : memValue.longValue(), true));
            }
        }
        if (!samples.isEmpty()) {
            dao.saveMetricSamples(run.runId(), samples);
        }
    }

    /** 把原始 key（compose service 或 pod 名）归并到 service 维度；多副本同 service 累加。 */
    private Map<String, Map<Long, Double>> byService(Map<String, Map<Long, Double>> byRaw) {
        Map<String, Map<Long, Double>> out = new HashMap<>();
        for (Map.Entry<String, Map<Long, Double>> entry : byRaw.entrySet()) {
            String service = "compose".equalsIgnoreCase(mode) ? entry.getKey() : podToService(entry.getKey());
            if (service == null) {
                continue;
            }
            Map<Long, Double> dest = out.computeIfAbsent(service, k -> new HashMap<>());
            entry.getValue().forEach((ts, value) -> dest.merge(ts, value, Double::sum));
        }
        return out;
    }

    private static String podToService(String pod) {
        Matcher matcher = POD_SERVICE.matcher(pod);
        return matcher.matches() ? matcher.group(1) : null;
    }

    private Map<String, Map<Long, Double>> queryRange(String query, long start, long end, String keyLabel)
            throws Exception {
        String url = promUrl + "/api/v1/query_range?query="
                + URLEncoder.encode(query, StandardCharsets.UTF_8)
                + "&start=" + start + "&end=" + end + "&step=5s";
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(5))
                .GET()
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IllegalStateException("prometheus status " + response.statusCode());
        }
        JsonNode root = mapper.readTree(response.body());
        Map<String, Map<Long, Double>> out = new HashMap<>();
        for (JsonNode series : root.path("data").path("result")) {
            String key = series.path("metric").path(keyLabel).asText();
            if (key.isEmpty()) {
                continue;
            }
            Map<Long, Double> points = out.computeIfAbsent(key, k -> new HashMap<>());
            for (JsonNode pair : series.path("values")) {
                long ts = (long) pair.get(0).asDouble();
                double value = Double.parseDouble(pair.get(1).asText());
                if (!Double.isNaN(value)) {
                    points.put(ts, value);
                }
            }
        }
        return out;
    }
}

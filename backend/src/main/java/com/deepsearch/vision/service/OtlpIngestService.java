package com.deepsearch.vision.service;

import java.nio.ByteBuffer;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.deepsearch.vision.dao.VisionDao;
import com.deepsearch.vision.model.LogEntry;
import com.deepsearch.vision.model.Run;
import com.deepsearch.vision.model.Thought;
import com.deepsearch.vision.model.TraceSpan;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.protobuf.ByteString;

import io.opentelemetry.proto.collector.logs.v1.ExportLogsServiceRequest;
import io.opentelemetry.proto.collector.trace.v1.ExportTraceServiceRequest;
import io.opentelemetry.proto.common.v1.AnyValue;
import io.opentelemetry.proto.common.v1.KeyValue;
import io.opentelemetry.proto.logs.v1.LogRecord;
import io.opentelemetry.proto.logs.v1.ResourceLogs;
import io.opentelemetry.proto.logs.v1.ScopeLogs;
import io.opentelemetry.proto.resource.v1.Resource;
import io.opentelemetry.proto.trace.v1.ResourceSpans;
import io.opentelemetry.proto.trace.v1.ScopeSpans;
import io.opentelemetry.proto.trace.v1.Span;
import io.opentelemetry.proto.trace.v1.Status;

/**
 * OTLP 接收：把 deepsearch 上报的 span / log record 映射到 vision 各表。
 */
@Service
public class OtlpIngestService {

    private final VisionDao dao;
    private final ObjectMapper mapper;

    public OtlpIngestService(VisionDao dao, ObjectMapper mapper) {
        this.dao = dao;
        this.mapper = mapper;
    }

    public void ingestTraces(ExportTraceServiceRequest request) {
        for (ResourceSpans resourceSpans : request.getResourceSpansList()) {
            Map<String, Object> resourceAttrs = toMap(resourceSpans.getResource().getAttributesList());
            String service = attrString(resourceAttrs, "service.name");
            String instance = blankToNull(attrString(resourceAttrs, "service.instance.id"));
            for (ScopeSpans scopeSpans : resourceSpans.getScopeSpansList()) {
                for (Span span : scopeSpans.getSpansList()) {
                    ingestSpan(service, instance, span);
                }
            }
        }
    }

    private void ingestSpan(String service, String instance, Span span) {
        UUID runId = uuidFromBytes(span.getTraceId());
        if (runId == null) {
            return;
        }
        String spanId = hex(span.getSpanId());
        String parentSpanId = span.getParentSpanId().isEmpty() ? null : hex(span.getParentSpanId());
        Map<String, Object> attrs = toMap(span.getAttributesList());
        String kind = attrString(attrs, "vision.kind");
        OffsetDateTime startedAt = toTime(span.getStartTimeUnixNano());
        OffsetDateTime endedAt = toTime(span.getEndTimeUnixNano());
        Integer durationMs = durationMs(span.getStartTimeUnixNano(), span.getEndTimeUnixNano());
        String status = attrString(attrs, "vision.status");
        if (status == null) {
            status = span.getStatus().getCode() == Status.StatusCode.STATUS_CODE_ERROR ? "error" : "ok";
        }

        switch (kind == null ? "other" : kind) {
            case "run" -> dao.upsertRun(new Run(
                    runId,
                    instance,
                    attrString(attrs, "vision.thread_id"),
                    blankToNull(attrString(attrs, "vision.user_id")),
                    attrString(attrs, "vision.query"),
                    attrString(attrs, "vision.model"),
                    status,
                    startedAt,
                    endedAt,
                    longValue(attrs, "vision.input_tokens"),
                    longValue(attrs, "vision.output_tokens"),
                    attrString(attrs, "vision.result_preview"),
                    attrString(attrs, "vision.error")));
            case "llm" -> dao.insertThought(new Thought(
                    null,
                    runId,
                    spanId,
                    parentSpanId,
                    blankToNull(attrString(attrs, "vision.phase")),
                    blankToNull(attrString(attrs, "vision.step_id")),
                    service,
                    instance,
                    blankToNull(attrString(attrs, "vision.node")),
                    blankToNull(attrString(attrs, "vision.model")),
                    jsonOrNull(attrString(attrs, "vision.input_messages")),
                    attrString(attrs, "vision.output_text"),
                    attrString(attrs, "vision.reasoning_text"),
                    jsonOrNull(attrString(attrs, "vision.tool_calls")),
                    intValue(attrs, "vision.input_tokens"),
                    intValue(attrs, "vision.output_tokens"),
                    intValue(attrs, "vision.ttft_ms"),
                    durationMs,
                    status,
                    blankToNull(attrString(attrs, "vision.error")),
                    startedAt));
            case "plan" -> dao.insertPlan(
                    runId,
                    intValue(attrs, "vision.version") == null ? 1 : intValue(attrs, "vision.version"),
                    attrString(attrs, "vision.goal"),
                    attrString(attrs, "vision.steps"),
                    blankToNull(attrString(attrs, "vision.source_span_id")));
            case "step" -> dao.upsertPlanStep(
                    runId,
                    attrString(attrs, "vision.step_id"),
                    batchIndex(attrs),
                    blankToNull(attrString(attrs, "vision.tool")),
                    blankToNull(attrString(attrs, "vision.description")),
                    status,
                    blankToNull(attrString(attrs, "vision.result_code")),
                    blankToNull(attrString(attrs, "vision.error")),
                    startedAt,
                    endedAt);
            default -> dao.insertSpan(new TraceSpan(
                    null,
                    runId,
                    spanId,
                    parentSpanId,
                    service,
                    instance,
                    span.getName(),
                    kind == null ? "other" : kind,
                    blankToNull(attrString(attrs, "vision.step_id")),
                    blankToNull(attrString(attrs, "vision.phase")),
                    startedAt,
                    endedAt,
                    durationMs,
                    status,
                    toJson(attrs)));
        }
    }

    public void ingestLogs(ExportLogsServiceRequest request) {
        List<LogEntry> rows = new ArrayList<>();
        for (ResourceLogs resourceLogs : request.getResourceLogsList()) {
            Map<String, Object> resourceAttrs = toMap(resourceLogs.getResource().getAttributesList());
            String service = attrString(resourceAttrs, "service.name");
            String instance = blankToNull(attrString(resourceAttrs, "service.instance.id"));
            for (ScopeLogs scopeLogs : resourceLogs.getScopeLogsList()) {
                String logger = scopeLogs.getScope().getName();
                for (LogRecord record : scopeLogs.getLogRecordsList()) {
                    UUID runId = uuidFromBytes(record.getTraceId());
                    String spanId = record.getSpanId().isEmpty() ? null : hex(record.getSpanId());
                    long tsNano = record.getTimeUnixNano() > 0
                            ? record.getTimeUnixNano() : record.getObservedTimeUnixNano();
                    OffsetDateTime ts = tsNano > 0 ? toTime(tsNano) : OffsetDateTime.now(ZoneOffset.UTC);
                    String level = record.getSeverityText().isBlank() ? null : record.getSeverityText();
                    Map<String, Object> attrs = toMap(record.getAttributesList());
                    rows.add(new LogEntry(
                            null, runId, spanId, ts, service, instance, level, logger,
                            anyValueToString(record.getBody()),
                            attrs.isEmpty() ? null : toJson(attrs)));
                }
            }
        }
        if (!rows.isEmpty()) {
            dao.insertLogs(rows);
        }
    }

    // ---------------- OTLP 值转换 ----------------

    private Map<String, Object> toMap(List<KeyValue> list) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (KeyValue kv : list) {
            map.put(kv.getKey(), anyValue(kv.getValue()));
        }
        return map;
    }

    private Object anyValue(AnyValue value) {
        return switch (value.getValueCase()) {
            case STRING_VALUE -> value.getStringValue();
            case BOOL_VALUE -> value.getBoolValue();
            case INT_VALUE -> value.getIntValue();
            case DOUBLE_VALUE -> value.getDoubleValue();
            case BYTES_VALUE -> value.getBytesValue().toStringUtf8();
            case ARRAY_VALUE -> value.getArrayValue().getValuesList().stream().map(this::anyValue).toList();
            case KVLIST_VALUE -> {
                Map<String, Object> map = new LinkedHashMap<>();
                for (KeyValue kv : value.getKvlistValue().getValuesList()) {
                    map.put(kv.getKey(), anyValue(kv.getValue()));
                }
                yield map;
            }
            case VALUE_NOT_SET -> null;
            default -> null;
        };
    }

    private String anyValueToString(AnyValue value) {
        if (value == null) {
            return null;
        }
        if (value.getValueCase() == AnyValue.ValueCase.STRING_VALUE) {
            return value.getStringValue();
        }
        Object converted = anyValue(value);
        if (converted == null) {
            return null;
        }
        return converted instanceof String s ? s : toJson(converted);
    }

    private String toJson(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (Exception e) {
            return null;
        }
    }

    private static String attrString(Map<String, Object> attrs, String key) {
        Object value = attrs.get(key);
        return value == null ? null : String.valueOf(value);
    }

    private static Integer intValue(Map<String, Object> attrs, String key) {
        Object value = attrs.get(key);
        return value instanceof Number n ? n.intValue() : null;
    }

    private static long longValue(Map<String, Object> attrs, String key) {
        Object value = attrs.get(key);
        return value instanceof Number n ? n.longValue() : 0L;
    }

    private static Integer batchIndex(Map<String, Object> attrs) {
        Integer value = intValue(attrs, "vision.batch_index");
        return value == null || value < 0 ? null : value;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static String jsonOrNull(String value) {
        return blankToNull(value);
    }

    private static String hex(ByteString bytes) {
        return HexFormat.of().formatHex(bytes.toByteArray());
    }

    private static UUID uuidFromBytes(ByteString bytes) {
        if (bytes.size() != 16) {
            return null;
        }
        byte[] raw = bytes.toByteArray();
        boolean allZero = true;
        for (byte b : raw) {
            if (b != 0) {
                allZero = false;
                break;
            }
        }
        if (allZero) {
            return null;
        }
        ByteBuffer buffer = ByteBuffer.wrap(raw);
        return new UUID(buffer.getLong(), buffer.getLong());
    }

    private static OffsetDateTime toTime(long unixNano) {
        if (unixNano <= 0) {
            return null;
        }
        long seconds = unixNano / 1_000_000_000L;
        long nanos = unixNano % 1_000_000_000L;
        return OffsetDateTime.ofInstant(Instant.ofEpochSecond(seconds, nanos), ZoneOffset.UTC);
    }

    private static Integer durationMs(long startNano, long endNano) {
        if (startNano <= 0 || endNano <= startNano) {
            return null;
        }
        return (int) ((endNano - startNano) / 1_000_000L);
    }
}

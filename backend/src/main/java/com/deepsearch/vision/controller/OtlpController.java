package com.deepsearch.vision.controller;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.deepsearch.vision.service.OtlpIngestService;

import io.opentelemetry.proto.collector.logs.v1.ExportLogsServiceRequest;
import io.opentelemetry.proto.collector.logs.v1.ExportLogsServiceResponse;
import io.opentelemetry.proto.collector.trace.v1.ExportTraceServiceRequest;
import io.opentelemetry.proto.collector.trace.v1.ExportTraceServiceResponse;

/**
 * OTLP/HTTP 接收端点（deepsearch 的 OTel exporter 直接推送）。
 */
@RestController
public class OtlpController {

    private static final MediaType PROTOBUF = MediaType.parseMediaType("application/x-protobuf");

    private final OtlpIngestService ingestService;

    public OtlpController(OtlpIngestService ingestService) {
        this.ingestService = ingestService;
    }

    @PostMapping(value = "/v1/traces", consumes = "application/x-protobuf")
    public ResponseEntity<byte[]> traces(@RequestBody byte[] body) throws Exception {
        ingestService.ingestTraces(ExportTraceServiceRequest.parseFrom(body));
        return protobuf(ExportTraceServiceResponse.getDefaultInstance().toByteArray());
    }

    @PostMapping(value = "/v1/logs", consumes = "application/x-protobuf")
    public ResponseEntity<byte[]> logs(@RequestBody byte[] body) throws Exception {
        ingestService.ingestLogs(ExportLogsServiceRequest.parseFrom(body));
        return protobuf(ExportLogsServiceResponse.getDefaultInstance().toByteArray());
    }

    private ResponseEntity<byte[]> protobuf(byte[] body) {
        return ResponseEntity.ok().contentType(PROTOBUF).body(body);
    }
}

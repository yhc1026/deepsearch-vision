package com.deepsearch.vision.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.deepsearch.vision.model.LogEntry;
import com.deepsearch.vision.model.Run;
import com.deepsearch.vision.model.RunDetail;

public interface VisionService {

    List<Run> listRuns(int limit);

    Optional<RunDetail> getRunDetail(UUID runId);

    List<LogEntry> listLogs(UUID runId, int limit);
}

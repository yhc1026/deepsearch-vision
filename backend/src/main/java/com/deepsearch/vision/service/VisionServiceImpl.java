package com.deepsearch.vision.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.deepsearch.vision.dao.VisionDao;
import com.deepsearch.vision.model.LogEntry;
import com.deepsearch.vision.model.Plan;
import com.deepsearch.vision.model.Run;
import com.deepsearch.vision.model.RunDetail;

@Service
public class VisionServiceImpl implements VisionService {

    private final VisionDao dao;

    public VisionServiceImpl(VisionDao dao) {
        this.dao = dao;
    }

    @Override
    public List<Run> listRuns(int limit) {
        return dao.listRuns(limit);
    }

    @Override
    public Optional<RunDetail> getRunDetail(UUID runId) {
        return dao.getRun(runId).map(run -> {
            Plan plan = dao.getLatestPlan(runId).orElse(null);
            return new RunDetail(
                    run,
                    dao.listThoughts(runId),
                    plan,
                    dao.listPlanSteps(runId),
                    dao.listSpans(runId),
                    dao.listMetricSamples(runId),
                    dao.listAnalyses(runId));
        });
    }

    @Override
    public List<LogEntry> listLogs(UUID runId, int limit) {
        return dao.listLogs(runId, limit);
    }
}

package com.codeversus.backend.service;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import com.codeversus.backend.dto.DuelSnapshot;
import com.codeversus.backend.dto.SampleRunResponse;
import com.codeversus.backend.judge.JavaJudge;
import com.codeversus.backend.judge.JavaJudge.Verdict;
import com.codeversus.backend.judge.JudgeJobs;

@Service
public class SubmissionService {
	private final DuelService duels;
	private final JudgeJobs jobs;
	private final ObjectProvider<JavaJudge> worker;
	private final Set<String> runningSamples = ConcurrentHashMap.newKeySet();

	public SubmissionService(DuelService duels, JudgeJobs jobs, ObjectProvider<JavaJudge> worker) {
		this.duels = duels;
		this.jobs = jobs;
		this.worker = worker;
	}

	// Only the caller receives the result. No submission receipt or event is created.
	public SampleRunResponse run(UUID id, String player, String source) {
		var duel = duels.forSamples(id, player, source);
		if (!runningSamples.add(player)) throw DuelService.conflict("Already running examples");
		try {
			var judge = worker.getIfAvailable();
			if (judge != null) {
				var samples = jobs.samples(duel.problemId(), duel.suiteVersion(), source);
				return SampleRunResponse.from(judge.runSamples(samples));
			}
		} catch (RuntimeException ignored) {
			// Never relay worker diagnostics.
		} finally {
			runningSamples.remove(player);
		}
		return new SampleRunResponse(Verdict.INFRASTRUCTURE_ERROR, List.of());
	}

	// No transaction or row lock is held while the worker runs.
	public DuelSnapshot submit(UUID id, String player, UUID request, String source) {
		var duel = duels.receive(id, player, request, source);
		if (duel == null) return duels.snapshot(id, player);
		Verdict verdict = Verdict.INFRASTRUCTURE_ERROR;
		try {
			var judge = worker.getIfAvailable();
			if (judge != null) {
				var job = jobs.prepare(request, duel.problemId(), duel.suiteVersion(), source);
				verdict = judge.evaluate(job);
			}
		} catch (RuntimeException ignored) {
			// Worker diagnostics could contain private streams. Only persist the safe verdict.
		}
		return duels.complete(id, player, request, verdict);
	}
}

package com.founderslab.jobs;

import com.founderslab.common.DocReader;
import com.founderslab.integration.ai.AIProvider;
import com.founderslab.research.ResearchJob;
import com.founderslab.research.ResearchJobRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ResearchWorkerTest {

    @Test
    void missingEvaluationDocFailsTheJobBeforeTheModel(@TempDir Path docs) {
        ResearchJob job = runningJob();
        AtomicBoolean called = new AtomicBoolean();

        worker(job, new DocReader(docs), called).execute(job.getId());

        assertFalse(called.get());
        assertEquals("PENDING", job.getStatus());
        assertEquals("docs/ai/EVALUATION_CRITERIA.md could not be read.", job.getError());
    }

    @Test
    void missingPipelineDocFailsTheJobBeforeTheModel(@TempDir Path docs) throws Exception {
        Path evaluation = docs.resolve("ai").resolve("EVALUATION_CRITERIA.md");
        Files.createDirectories(evaluation.getParent());
        Files.writeString(evaluation, "# Evidence Bar and Evaluation Criteria\n");
        ResearchJob job = runningJob();
        AtomicBoolean called = new AtomicBoolean();

        worker(job, new DocReader(docs), called).execute(job.getId());

        assertFalse(called.get());
        assertEquals("PENDING", job.getStatus());
        assertEquals("docs/ai/RESEARCH_PIPELINE.md could not be read.", job.getError());
    }

    private static ResearchWorker worker(ResearchJob job, DocReader docs, AtomicBoolean called) {
        ResearchJobRepository jobs = mock(ResearchJobRepository.class);
        when(jobs.findById(job.getId())).thenReturn(Optional.of(job));
        return new ResearchWorker(null, jobs, null, null, null, ai(called), null, null, null, docs);
    }

    private static AIProvider ai(AtomicBoolean called) {
        return new AIProvider() {
            @Override
            public <T> T generateStructuredResponse(String prompt, Class<T> responseType) {
                called.set(true);
                throw new AssertionError("The model was called.");
            }

            @Override
            public <T> T generateStructuredResponse(String prompt, Class<T> responseType, String model) {
                return generateStructuredResponse(prompt, responseType);
            }
        };
    }

    private static ResearchJob runningJob() {
        ResearchJob job = new ResearchJob(UUID.randomUUID(), UUID.randomUUID(), "{}", "missing-doc");
        job.setStatus("RUNNING");
        job.setAttemptCount(1);
        return job;
    }
}

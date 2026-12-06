package com.founderslab.research;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
public class IdeaController {

    private final IdeaService ideas;

    public IdeaController(IdeaService ideas) {
        this.ideas = ideas;
    }

    @PostMapping("/api/v1/ideas")
    public IdeaReading research(@RequestBody IdeaRequest request) {
        IdeaChat chat = ideas.researchAndSave(request.prompt(), request.model());
        return IdeaReading.from(chat, ideas.turns(chat.getId()), ideas);
    }

    @PostMapping("/api/v1/ideas/{id}/turns")
    public IdeaReading append(@PathVariable UUID id, @RequestBody IdeaRequest request) {
        IdeaChat chat = ideas.append(id, request.prompt(), request.model());
        return IdeaReading.from(chat, ideas.turns(chat.getId()), ideas);
    }

    @GetMapping("/api/v1/ideas")
    public IdeaChatPage list() {
        List<IdeaChatSummary> items = ideas.list().stream().map(IdeaChatSummary::from).toList();
        return new IdeaChatPage(items, items.size(), 0, items.size());
    }

    @GetMapping("/api/v1/ideas/{id}")
    public IdeaReading get(@PathVariable UUID id) {
        return IdeaReading.from(ideas.get(id), ideas.turns(id), ideas);
    }

    @DeleteMapping("/api/v1/ideas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        ideas.delete(id);
    }

    public record IdeaRequest(String prompt, String model) {
    }

    public record IdeaTurn(
            String prompt,
            Instant createdAt,
            String factualSummary,
            String supportingEvidence,
            String aiInterpretation,
            String unknowns,
            String model,
            List<IdeaGrade> grades
    ) {
        static IdeaTurn from(IdeaChatTurn turn, List<IdeaGrade> grades) {
            return new IdeaTurn(
                    turn.getPrompt(),
                    turn.getCreatedAt(),
                    turn.getFactualSummary(),
                    turn.getSupportingEvidence(),
                    turn.getAiInterpretation(),
                    turn.getUnknowns(),
                    turn.getModel(),
                    grades
            );
        }
    }

    public record IdeaReading(
            UUID id,
            String prompt,
            Instant createdAt,
            List<IdeaTurn> turns
    ) {
        static IdeaReading from(IdeaChat chat, List<IdeaChatTurn> turns, IdeaService ideas) {
            return new IdeaReading(
                    chat.getId(),
                    chat.getPrompt(),
                    chat.getCreatedAt(),
                    turns.stream()
                            .map(turn -> IdeaTurn.from(turn, ideas.grade(turn.getAiInterpretation())))
                            .toList()
            );
        }
    }

    public record IdeaChatSummary(UUID id, String prompt, Instant createdAt) {
        static IdeaChatSummary from(IdeaChat chat) {
            return new IdeaChatSummary(chat.getId(), chat.getPrompt(), chat.getCreatedAt());
        }
    }

    public record IdeaChatPage(List<IdeaChatSummary> items, int limit, int offset, int total) {
    }
}

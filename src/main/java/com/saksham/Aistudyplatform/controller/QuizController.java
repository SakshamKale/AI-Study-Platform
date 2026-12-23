package com.saksham.Aistudyplatform.controller;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import com.saksham.Aistudyplatform.dto.*;
import com.saksham.Aistudyplatform.service.QuizService;
import com.saksham.Aistudyplatform.service.QuizGenerationService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class QuizController {
    private final QuizService quizService;
    private final QuizGenerationService quizGenerationService;
    public QuizController(QuizService quizService, QuizGenerationService quizGenerationService) {
        this.quizService = quizService;
        this.quizGenerationService = quizGenerationService;
    }

    @PostMapping("/topics/{topicId}/quizzes/generate")
    @ResponseStatus(HttpStatus.CREATED)
    public QuizResponse generate(@PathVariable Long topicId) {
        return quizGenerationService.generate(topicId);
    }

    @PostMapping("/topics/{topicId}/quizzes")
    @ResponseStatus(HttpStatus.CREATED)
    public QuizResponse create(@PathVariable Long topicId, @Valid @RequestBody QuizRequest request) {
        return quizService.createQuiz(topicId, request);
    }

    @GetMapping("/topics/{topicId}/quizzes")
    public List<QuizResponse> list(@PathVariable Long topicId) { return quizService.listQuizzes(topicId); }

    @GetMapping("/quizzes/{quizId}")
    public QuizResponse get(@PathVariable Long quizId) { return quizService.getQuiz(quizId); }

    @PutMapping("/quizzes/{quizId}")
    public QuizResponse update(@PathVariable Long quizId, @Valid @RequestBody QuizRequest request) {
        return quizService.updateQuiz(quizId, request);
    }

    @DeleteMapping("/quizzes/{quizId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long quizId) { quizService.deleteQuiz(quizId); }

    @PostMapping("/quizzes/{quizId}/attempts")
    public QuizAttemptResponse submit(@PathVariable Long quizId, @Valid @RequestBody QuizAttemptRequest request) {
        return quizService.submitAttempt(quizId, request);
    }

    @GetMapping("/quizzes/{quizId}/attempts")
    public List<QuizAttemptSummary> attempts(@PathVariable Long quizId) {
        return quizService.listAttempts(quizId);
    }
}

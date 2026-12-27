package com.saksham.Aistudyplatform.service;
import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.saksham.Aistudyplatform.dto.RenameSubjectRequest;
import com.saksham.Aistudyplatform.dto.TopicRequest;
import com.saksham.Aistudyplatform.dto.TopicResponse;
import com.saksham.Aistudyplatform.entity.AppUser;
import com.saksham.Aistudyplatform.entity.Topic;
import com.saksham.Aistudyplatform.exception.SubjectAlreadyExistsException;
import com.saksham.Aistudyplatform.exception.SubjectNotFoundException;
import com.saksham.Aistudyplatform.exception.TopicNotFoundException;
import com.saksham.Aistudyplatform.repository.AppUserRepository;
import com.saksham.Aistudyplatform.repository.MoodleTopicLinkRepository;
import com.saksham.Aistudyplatform.repository.NoteRepository;
import com.saksham.Aistudyplatform.repository.TopicRepository;
@Service
public class TopicService {

    private final TopicRepository topicRepository;
    private final AppUserRepository appUserRepository;
    private final NoteRepository noteRepository;
    private final QuizService quizService;
    private final FlashcardService flashcardService;
    private final MoodleTopicLinkRepository moodleTopicLinkRepository;

    public TopicService(
            TopicRepository topicRepository,
            AppUserRepository appUserRepository,
            NoteRepository noteRepository,
            QuizService quizService,
            FlashcardService flashcardService,
            MoodleTopicLinkRepository moodleTopicLinkRepository) {
        this.topicRepository = topicRepository;
        this.appUserRepository = appUserRepository;
        this.noteRepository = noteRepository;
        this.quizService = quizService;
        this.flashcardService = flashcardService;
        this.moodleTopicLinkRepository = moodleTopicLinkRepository;
    }

    public TopicResponse createTopic(TopicRequest request) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

    String email = authentication.getName();

    AppUser user = appUserRepository.findByEmail(email)
            .orElseThrow(() -> new RuntimeException("User not found"));

    Topic topic = new Topic();
    topic.setSubject(request.getSubject());
    topic.setTopic(request.getTopic());
    topic.setImportant(Boolean.TRUE.equals(request.getImportant()));
    topic.setUser(user);

    Topic savedTopic = topicRepository.save(topic);

    return convertToResponse(savedTopic);
}

    public List<TopicResponse> getAllTopics() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

    String email = authentication.getName();

    return topicRepository.findByUserEmail(email)
            .stream()
            .map(this::convertToResponse)
            .toList();
}

    public TopicResponse getTopicById(Long id) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

    String email = authentication.getName();

    Topic topic = topicRepository.findByIdAndUserEmail(id, email)
            .orElseThrow(() -> new TopicNotFoundException(id));

    return convertToResponse(topic);
}

    public TopicResponse updateTopic(Long id, TopicRequest request) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

    String email = authentication.getName();

    Topic topic = topicRepository.findByIdAndUserEmail(id, email)
            .orElseThrow(() -> new TopicNotFoundException(id));

    topic.setSubject(request.getSubject());
    topic.setTopic(request.getTopic());
    if (request.getImportant() != null) {
        topic.setImportant(request.getImportant());
    }

    Topic updatedTopic = topicRepository.save(topic);

    return convertToResponse(updatedTopic);
}

   @Transactional
   public List<TopicResponse> renameSubject(RenameSubjectRequest request) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    String email = authentication.getName();

    String currentSubject = request.getCurrentSubject();
    String newSubject = request.getNewSubject().trim();

    List<Topic> topics = topicRepository.findByUserEmailAndSubject(email, currentSubject);
    if (topics.isEmpty()) {
        throw new SubjectNotFoundException(currentSubject);
    }

    if (currentSubject.equals(newSubject)) {
        return topics.stream().map(this::convertToResponse).toList();
    }

    if (topicRepository.existsByUserEmailAndSubject(email, newSubject)) {
        throw new SubjectAlreadyExistsException(newSubject);
    }

    for (Topic topic : topics) {
        topic.setSubject(newSubject);
    }

    return topicRepository.saveAll(topics)
            .stream()
            .map(this::convertToResponse)
            .toList();
}

   @Transactional
   public void deleteTopic(Long id) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

    String email = authentication.getName();

    Topic topic = topicRepository.findByIdAndUserEmail(id, email)
            .orElseThrow(() -> new TopicNotFoundException(id));

    for (var quiz : quizService.quizzesForTopicCleanup(id, email)) {
        quizService.deleteQuizChildren(quiz.getId(), email);
    }
    flashcardService.deleteFlashcardsForTopic(id, email);
    noteRepository.deleteByTopicIdAndUserEmail(id, email);
    moodleTopicLinkRepository.deleteByTopic_IdAndUser_Email(id, email);
    topicRepository.delete(topic);
}

    private TopicResponse convertToResponse(Topic topic) {
        return new TopicResponse(
                topic.getId(),
                topic.getSubject(),
                topic.getTopic(),
                topic.isImportant()
        );
    }
    
}

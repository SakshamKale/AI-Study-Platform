package com.saksham.Aistudyplatform.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.saksham.Aistudyplatform.dto.NoteRequest;
import com.saksham.Aistudyplatform.dto.NoteResponse;
import com.saksham.Aistudyplatform.service.NoteService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class NoteController {

    private final NoteService noteService;

    public NoteController(NoteService noteService) {
        this.noteService = noteService;
    }

    @PostMapping("/topics/{topicId}/notes")
    @ResponseStatus(HttpStatus.CREATED)
    public NoteResponse createNote(
            @PathVariable Long topicId,
            @Valid @RequestBody NoteRequest request) {
        return noteService.createNote(topicId, request);
    }

    @PostMapping("/topics/{topicId}/notes/generate")
    @ResponseStatus(HttpStatus.CREATED)
    public NoteResponse generateNote(@PathVariable Long topicId) {
        return noteService.generateNote(topicId);
    }

    @GetMapping("/topics/{topicId}/notes")
    public List<NoteResponse> getNotesByTopic(@PathVariable Long topicId) {
        return noteService.getNotesByTopic(topicId);
    }

    @GetMapping("/notes/{noteId}")
    public NoteResponse getNoteById(@PathVariable Long noteId) {
        return noteService.getNoteById(noteId);
    }

    @PutMapping("/notes/{noteId}")
    public NoteResponse updateNote(
            @PathVariable Long noteId,
            @Valid @RequestBody NoteRequest request) {
        return noteService.updateNote(noteId, request);
    }

    @DeleteMapping("/notes/{noteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteNote(@PathVariable Long noteId) {
        noteService.deleteNote(noteId);
    }
}

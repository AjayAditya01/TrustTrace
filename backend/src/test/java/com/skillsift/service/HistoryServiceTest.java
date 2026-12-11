package com.skillsift.service;

import com.skillsift.dto.WatchHistoryRequest;
import com.skillsift.exception.ApiException;
import com.skillsift.model.User;
import com.skillsift.model.WatchHistory;
import com.skillsift.repository.UserRepository;
import com.skillsift.repository.WatchHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HistoryServiceTest {

    @Mock
    private WatchHistoryRepository watchHistoryRepository;

    @Mock
    private UserRepository userRepository;

    private HistoryService historyService;
    private User user;

    @BeforeEach
    void setUp() {
        historyService = new HistoryService(watchHistoryRepository, userRepository);
        user = new User("Student", "B.Tech", "NIT", "student@test.edu", "hash");
        user.setId(1L);
    }

    @Test
    void recordWatchUpdatesExistingEntryAndPreservesCompletion() {
        WatchHistory existing = new WatchHistory(1L, "vid1", "Old Title", "t1", "c1");
        existing.setId(5L);
        existing.setCompleted(true);

        when(userRepository.findByEmail("student@test.edu")).thenReturn(Optional.of(user));
        when(watchHistoryRepository.findFirstByUserIdAndVideoIdOrderByWatchedAtDesc(1L, "vid1"))
                .thenReturn(Optional.of(existing));
        when(watchHistoryRepository.save(any(WatchHistory.class))).thenAnswer(inv -> inv.getArgument(0));

        WatchHistoryRequest req = new WatchHistoryRequest();
        req.setVideoId("vid1");
        req.setTitle("Updated Title");
        req.setThumbnailUrl("t2");
        req.setChannelTitle("c2");

        WatchHistory saved = historyService.recordWatch("student@test.edu", req);

        assertEquals(5L, saved.getId());
        assertEquals("Updated Title", saved.getTitle());
        assertTrue(saved.isCompleted());
    }

    @Test
    void deleteHistoryItemRejectsAnotherUser() {
        WatchHistory otherEntry = new WatchHistory(99L, "vid1", "Other", "t", "c");
        otherEntry.setId(50L);

        when(userRepository.findByEmail("student@test.edu")).thenReturn(Optional.of(user));
        when(watchHistoryRepository.findById(50L)).thenReturn(Optional.of(otherEntry));

        ApiException ex = assertThrows(ApiException.class,
                () -> historyService.deleteHistoryItem("student@test.edu", 50L));
        assertEquals(403, ex.getStatus());
        verify(watchHistoryRepository, never()).delete(any());
    }
}

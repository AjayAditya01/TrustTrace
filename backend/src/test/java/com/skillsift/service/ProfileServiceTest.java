package com.skillsift.service;

import com.skillsift.dto.ProfileDto;
import com.skillsift.model.LearningPreferences;
import com.skillsift.model.User;
import com.skillsift.model.VideoNotes;
import com.skillsift.repository.LearningPreferencesRepository;
import com.skillsift.repository.PlaylistRepository;
import com.skillsift.repository.UserRepository;
import com.skillsift.repository.VideoNotesRepository;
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
class ProfileServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PlaylistRepository playlistRepository;
    @Mock
    private WatchHistoryRepository watchHistoryRepository;
    @Mock
    private VideoNotesRepository videoNotesRepository;
    @Mock
    private LearningPreferencesRepository preferencesRepository;

    private ProfileService profileService;
    private User user;

    @BeforeEach
    void setUp() {
        profileService = new ProfileService(userRepository, playlistRepository, watchHistoryRepository, videoNotesRepository, preferencesRepository);
        user = new User("Alice", "B.Tech", "IIT", "alice@test.edu", "hash");
        user.setId(1L);
    }

    @Test
    void getProfileUsesEfficientCounts() {
        when(userRepository.findByEmail("alice@test.edu")).thenReturn(Optional.of(user));
        when(playlistRepository.countByUserId(1L)).thenReturn(3L);
        when(watchHistoryRepository.countByUserId(1L)).thenReturn(7L);

        ProfileDto dto = profileService.getProfile("alice@test.edu");

        assertEquals("Alice", dto.getName());
        assertEquals(3L, dto.getPlaylistCount());
        assertEquals(7L, dto.getHistoryCount());
    }

    @Test
    void saveAndDeleteVideoNote() {
        when(userRepository.findByEmail("alice@test.edu")).thenReturn(Optional.of(user));
        when(videoNotesRepository.findByUserIdAndVideoId(1L, "vid1")).thenReturn(Optional.empty());

        profileService.saveVideoNote("alice@test.edu", "vid1", "12:30 - Key insight");
        verify(videoNotesRepository).save(any(VideoNotes.class));

        profileService.deleteVideoNote("alice@test.edu", "vid1");
        verify(videoNotesRepository).deleteByUserIdAndVideoId(1L, "vid1");
    }
}

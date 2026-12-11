package com.skillsift.service;

import com.skillsift.dto.PlaylistItemRequest;
import com.skillsift.dto.PlaylistRequest;
import com.skillsift.exception.ApiException;
import com.skillsift.model.Playlist;
import com.skillsift.model.PlaylistItem;
import com.skillsift.model.User;
import com.skillsift.repository.PlaylistItemRepository;
import com.skillsift.repository.PlaylistRepository;
import com.skillsift.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlaylistServiceTest {

    @Mock
    private PlaylistRepository playlistRepository;

    @Mock
    private PlaylistItemRepository playlistItemRepository;

    @Mock
    private UserRepository userRepository;

    private PlaylistService playlistService;
    private User owner;
    private User otherUser;
    private Playlist playlist;

    @BeforeEach
    void setUp() {
        playlistService = new PlaylistService(playlistRepository, playlistItemRepository, userRepository);
        owner = new User("Owner", "B.Tech", "MIT", "owner@test.edu", "hash");
        owner.setId(1L);
        otherUser = new User("Other", "B.Tech", "VIT", "other@test.edu", "hash");
        otherUser.setId(2L);

        playlist = new Playlist(1L, "DSA Prep");
        playlist.setId(10L);
    }

    @Test
    void getUserPlaylistsBatchLoadsItems() {
        PlaylistItem item = new PlaylistItem(playlist, "vid1", "Graph Algorithms", "thumb", "Channel");
        item.setId(100L);

        when(userRepository.findByEmail("owner@test.edu")).thenReturn(Optional.of(owner));
        when(playlistRepository.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(playlist));
        when(playlistItemRepository.findByPlaylistIdInOrderByAddedAtDesc(List.of(10L))).thenReturn(List.of(item));

        List<Playlist> result = playlistService.getUserPlaylists("owner@test.edu");

        assertEquals(1, result.size());
        assertEquals(1, result.get(0).getItems().size());
        assertEquals("vid1", result.get(0).getItems().get(0).getVideoId());
    }

    @Test
    void createAndUpdatePlaylistSuccess() {
        when(userRepository.findByEmail("owner@test.edu")).thenReturn(Optional.of(owner));
        when(playlistRepository.save(any(Playlist.class))).thenAnswer(inv -> {
            Playlist p = inv.getArgument(0);
            p.setId(10L);
            return p;
        });

        PlaylistRequest createReq = new PlaylistRequest();
        createReq.setName("  Systems  ");
        Playlist created = playlistService.createPlaylist("owner@test.edu", createReq);
        assertEquals("Systems", created.getName());

        when(playlistRepository.findById(10L)).thenReturn(Optional.of(playlist));
        PlaylistRequest updateReq = new PlaylistRequest();
        updateReq.setName("  Renamed Track  ");

        Playlist updated = playlistService.updatePlaylist("owner@test.edu", 10L, updateReq);
        assertEquals("Renamed Track", updated.getName());
    }

    @Test
    void nonOwnerCannotModifyOrDeletePlaylist() {
        when(userRepository.findByEmail("other@test.edu")).thenReturn(Optional.of(otherUser));
        when(playlistRepository.findById(10L)).thenReturn(Optional.of(playlist));

        PlaylistRequest req = new PlaylistRequest();
        req.setName("Hijack");

        ApiException updateEx = assertThrows(ApiException.class,
                () -> playlistService.updatePlaylist("other@test.edu", 10L, req));
        assertEquals(403, updateEx.getStatus());

        ApiException deleteEx = assertThrows(ApiException.class,
                () -> playlistService.deletePlaylist("other@test.edu", 10L));
        assertEquals(403, deleteEx.getStatus());
        verify(playlistRepository, never()).delete(any());
    }

    @Test
    void addItemRejectsDuplicates() {
        when(userRepository.findByEmail("owner@test.edu")).thenReturn(Optional.of(owner));
        when(playlistRepository.findById(10L)).thenReturn(Optional.of(playlist));
        when(playlistItemRepository.findByPlaylistIdAndVideoId(10L, "vid1"))
                .thenReturn(Optional.of(new PlaylistItem()));

        PlaylistItemRequest req = new PlaylistItemRequest();
        req.setVideoId("vid1");
        req.setTitle("Course");

        ApiException ex = assertThrows(ApiException.class,
                () -> playlistService.addItem("owner@test.edu", 10L, req));
        assertEquals(400, ex.getStatus());
    }

    @Test
    void removeItemPreventsCrossPlaylistIdor() {
        Playlist otherPlaylist = new Playlist(2L, "Attacker Playlist");
        otherPlaylist.setId(20L);
        PlaylistItem victimItem = new PlaylistItem(playlist, "vid1", "Victim Video", "t", "c");
        victimItem.setId(999L);

        when(userRepository.findByEmail("other@test.edu")).thenReturn(Optional.of(otherUser));
        when(playlistRepository.findById(20L)).thenReturn(Optional.of(otherPlaylist));
        when(playlistItemRepository.findById(999L)).thenReturn(Optional.of(victimItem));

        ApiException ex = assertThrows(ApiException.class,
                () -> playlistService.removeItem("other@test.edu", 20L, 999L));
        assertEquals(404, ex.getStatus());
        verify(playlistItemRepository, never()).delete(any());
    }
}

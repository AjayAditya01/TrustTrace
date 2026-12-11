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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class PlaylistService {

    private final PlaylistRepository playlistRepository;
    private final PlaylistItemRepository playlistItemRepository;
    private final UserRepository userRepository;

    public PlaylistService(PlaylistRepository playlistRepository,
                           PlaylistItemRepository playlistItemRepository,
                           UserRepository userRepository) {
        this.playlistRepository = playlistRepository;
        this.playlistItemRepository = playlistItemRepository;
        this.userRepository = userRepository;
    }

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ApiException(404, "User not found"));
    }

    private Playlist getOwnedPlaylist(Long userId, Long playlistId) {
        Playlist playlist = playlistRepository.findById(playlistId)
                .orElseThrow(() -> new ApiException(404, "Playlist not found"));

        if (!playlist.getUserId().equals(userId)) {
            throw new ApiException(403, "Access denied to this playlist");
        }
        return playlist;
    }

    public List<Playlist> getUserPlaylists(String email) {
        User user = getUserByEmail(email);
        List<Playlist> playlists = playlistRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        if (playlists.isEmpty()) {
            return playlists;
        }

        List<Long> playlistIds = playlists.stream().map(Playlist::getId).toList();
        Map<Long, List<PlaylistItem>> itemsByPlaylist = playlistItemRepository
                .findByPlaylistIdInOrderByAddedAtDesc(playlistIds)
                .stream()
                .collect(Collectors.groupingBy(item -> item.getPlaylist().getId()));

        for (Playlist p : playlists) {
            p.setItems(itemsByPlaylist.getOrDefault(p.getId(), Collections.emptyList()));
        }
        return playlists;
    }

    @Transactional(readOnly = true)
    public Playlist getPlaylist(String email, Long playlistId) {
        User user = getUserByEmail(email);
        Playlist playlist = getOwnedPlaylist(user.getId(), playlistId);
        playlist.getItems().size();
        return playlist;
    }

    @Transactional
    public Playlist createPlaylist(String email, PlaylistRequest request) {
        User user = getUserByEmail(email);
        Playlist playlist = new Playlist(user.getId(), request.getName().trim());
        return playlistRepository.save(playlist);
    }

    @Transactional
    public Playlist updatePlaylist(String email, Long playlistId, PlaylistRequest request) {
        User user = getUserByEmail(email);
        Playlist playlist = getOwnedPlaylist(user.getId(), playlistId);
        playlist.setName(request.getName().trim());
        Playlist updated = playlistRepository.save(playlist);
        updated.getItems().size();
        return updated;
    }

    @Transactional
    public void deletePlaylist(String email, Long playlistId) {
        User user = getUserByEmail(email);
        Playlist playlist = getOwnedPlaylist(user.getId(), playlistId);
        playlistRepository.delete(playlist);
    }

    @Transactional
    public PlaylistItem addItem(String email, Long playlistId, PlaylistItemRequest request) {
        User user = getUserByEmail(email);
        Playlist playlist = getOwnedPlaylist(user.getId(), playlistId);

        // Avoid exact duplicate in same playlist
        if (playlistItemRepository.findByPlaylistIdAndVideoId(playlistId, request.getVideoId()).isPresent()) {
            throw new ApiException(400, "Course is already in this playlist");
        }

        PlaylistItem item = new PlaylistItem(
                playlist,
                request.getVideoId(),
                request.getTitle(),
                request.getThumbnailUrl(),
                request.getChannelTitle()
        );

        return playlistItemRepository.save(item);
    }

    @Transactional
    public void removeItem(String email, Long playlistId, Long itemId) {
        User user = getUserByEmail(email);
        getOwnedPlaylist(user.getId(), playlistId);

        PlaylistItem item = playlistItemRepository.findById(itemId)
                .orElseThrow(() -> new ApiException(404, "Item not found"));

        if (item.getPlaylist() == null || !item.getPlaylist().getId().equals(playlistId)) {
            throw new ApiException(404, "Item not found in this playlist");
        }

        playlistItemRepository.delete(item);
    }
}

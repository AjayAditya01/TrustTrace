package com.skillsift.service;

import com.skillsift.dto.WatchHistoryRequest;
import com.skillsift.exception.ApiException;
import com.skillsift.model.User;
import com.skillsift.model.WatchHistory;
import com.skillsift.repository.UserRepository;
import com.skillsift.repository.WatchHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class HistoryService {

    private final WatchHistoryRepository watchHistoryRepository;
    private final UserRepository userRepository;

    public HistoryService(WatchHistoryRepository watchHistoryRepository, UserRepository userRepository) {
        this.watchHistoryRepository = watchHistoryRepository;
        this.userRepository = userRepository;
    }

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ApiException(404, "User not found"));
    }

    public List<WatchHistory> getUserHistory(String email) {
        User user = getUserByEmail(email);
        return watchHistoryRepository.findByUserIdOrderByWatchedAtDesc(user.getId());
    }

    @Transactional
    public WatchHistory recordWatch(String email, WatchHistoryRequest request) {
        User user = getUserByEmail(email);
        Optional<WatchHistory> existing = watchHistoryRepository
                .findFirstByUserIdAndVideoIdOrderByWatchedAtDesc(user.getId(), request.getVideoId());

        if (existing.isPresent()) {
            WatchHistory entry = existing.get();
            entry.setTitle(request.getTitle());
            entry.setThumbnailUrl(request.getThumbnailUrl());
            entry.setChannelTitle(request.getChannelTitle());
            entry.setWatchedAt(LocalDateTime.now());
            return watchHistoryRepository.save(entry);
        }

        WatchHistory history = new WatchHistory(
                user.getId(),
                request.getVideoId(),
                request.getTitle(),
                request.getThumbnailUrl(),
                request.getChannelTitle()
        );
        return watchHistoryRepository.save(history);
    }

    @Transactional
    public WatchHistory setCompleted(String email, String videoId, boolean completed) {
        User user = getUserByEmail(email);
        WatchHistory entry = watchHistoryRepository
                .findFirstByUserIdAndVideoIdOrderByWatchedAtDesc(user.getId(), videoId)
                .orElseThrow(() -> new ApiException(404, "Watch history entry not found"));

        entry.setCompleted(completed);
        return watchHistoryRepository.save(entry);
    }

    @Transactional
    public void deleteHistoryItem(String email, Long id) {
        User user = getUserByEmail(email);
        WatchHistory entry = watchHistoryRepository.findById(id)
                .orElseThrow(() -> new ApiException(404, "Watch history entry not found"));

        if (!entry.getUserId().equals(user.getId())) {
            throw new ApiException(403, "Access denied to this history entry");
        }
        watchHistoryRepository.delete(entry);
    }

    @Transactional
    public void clearHistory(String email) {
        User user = getUserByEmail(email);
        watchHistoryRepository.deleteByUserId(user.getId());
    }
}

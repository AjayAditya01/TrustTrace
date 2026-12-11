package com.skillsift.service;

import com.skillsift.dto.LearningPreferencesDto;
import com.skillsift.dto.ProfileDto;
import com.skillsift.exception.ApiException;
import com.skillsift.model.LearningPreferences;
import com.skillsift.model.User;
import com.skillsift.model.VideoNotes;
import com.skillsift.repository.LearningPreferencesRepository;
import com.skillsift.repository.PlaylistRepository;
import com.skillsift.repository.UserRepository;
import com.skillsift.repository.VideoNotesRepository;
import com.skillsift.repository.WatchHistoryRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
public class ProfileService {

    private final UserRepository userRepository;
    private final PlaylistRepository playlistRepository;
    private final WatchHistoryRepository watchHistoryRepository;
    private final VideoNotesRepository videoNotesRepository;
    private final LearningPreferencesRepository preferencesRepository;

    @Autowired
    public ProfileService(UserRepository userRepository,
                          PlaylistRepository playlistRepository,
                          WatchHistoryRepository watchHistoryRepository,
                          VideoNotesRepository videoNotesRepository,
                          LearningPreferencesRepository preferencesRepository) {
        this.userRepository = userRepository;
        this.playlistRepository = playlistRepository;
        this.watchHistoryRepository = watchHistoryRepository;
        this.videoNotesRepository = videoNotesRepository;
        this.preferencesRepository = preferencesRepository;
    }

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ApiException(404, "User not found"));
    }

    public ProfileDto getProfile(String email) {
        User user = getUserByEmail(email);
        long playlistsCount = playlistRepository.countByUserId(user.getId());
        long historyCount = watchHistoryRepository.countByUserId(user.getId());

        ProfileDto dto = new ProfileDto(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getEducation(),
                user.getCollege(),
                playlistsCount,
                historyCount
        );
        dto.setPreferences(toPreferencesDto(getOrInitPreferences(user.getId())));
        return dto;
    }

    @Transactional
    public ProfileDto updateProfile(String email, ProfileDto dto) {
        User user = getUserByEmail(email);
        user.setName(dto.getName().trim());
        user.setEducation(dto.getEducation() != null ? dto.getEducation().trim() : null);
        user.setCollege(dto.getCollege() != null ? dto.getCollege().trim() : null);
        User updated = userRepository.save(user);

        if (dto.getPreferences() != null) {
            savePreferencesEntity(user.getId(), dto.getPreferences());
        }

        long playlistsCount = playlistRepository.countByUserId(user.getId());
        long historyCount = watchHistoryRepository.countByUserId(user.getId());

        ProfileDto result = new ProfileDto(
                updated.getId(),
                updated.getName(),
                updated.getEmail(),
                updated.getEducation(),
                updated.getCollege(),
                playlistsCount,
                historyCount
        );
        result.setPreferences(toPreferencesDto(getOrInitPreferences(user.getId())));
        return result;
    }

    public LearningPreferencesDto getPreferences(String email) {
        User user = getUserByEmail(email);
        return toPreferencesDto(getOrInitPreferences(user.getId()));
    }

    @Transactional
    public LearningPreferencesDto updatePreferences(String email, LearningPreferencesDto dto) {
        User user = getUserByEmail(email);
        LearningPreferences saved = savePreferencesEntity(user.getId(), dto);
        return toPreferencesDto(saved);
    }

    public LearningPreferences getOrInitPreferences(Long userId) {
        return preferencesRepository.findByUserId(userId)
                .orElseGet(() -> new LearningPreferences(userId));
    }

    private LearningPreferences savePreferencesEntity(Long userId, LearningPreferencesDto dto) {
        LearningPreferences prefs = preferencesRepository.findByUserId(userId)
                .orElse(new LearningPreferences(userId));

        prefs.setInterests(dto.getInterests() != null ? dto.getInterests().trim() : "");
        prefs.setSkills(dto.getSkills() != null ? dto.getSkills().trim() : "");
        prefs.setSkillLevel(normalizeLevel(dto.getSkillLevel()));
        prefs.setLearningGoal(dto.getLearningGoal() != null && !dto.getLearningGoal().isBlank()
                ? dto.getLearningGoal().trim()
                : "Placements & Interviews");
        prefs.setPreferredDuration(normalizeDuration(dto.getPreferredDuration()));
        int daily = dto.getDailyStudyMinutes() != null ? Math.max(15, Math.min(480, dto.getDailyStudyMinutes())) : 60;
        prefs.setDailyStudyMinutes(daily);
        prefs.setPreferredStudyDays(normalizeDays(dto.getPreferredStudyDays()));
        prefs.setUpdatedAt(LocalDateTime.now());
        return preferencesRepository.save(prefs);
    }

    private LearningPreferencesDto toPreferencesDto(LearningPreferences entity) {
        LearningPreferencesDto dto = new LearningPreferencesDto();
        dto.setInterests(entity.getInterests() != null ? entity.getInterests() : "");
        dto.setSkills(entity.getSkills() != null ? entity.getSkills() : "");
        dto.setSkillLevel(entity.getSkillLevel() != null ? entity.getSkillLevel() : "Beginner");
        dto.setLearningGoal(entity.getLearningGoal() != null ? entity.getLearningGoal() : "Placements & Interviews");
        dto.setPreferredDuration(entity.getPreferredDuration() != null ? entity.getPreferredDuration() : "any");
        dto.setDailyStudyMinutes(entity.getDailyStudyMinutes());
        dto.setPreferredStudyDays(entity.getPreferredStudyDays() != null ? entity.getPreferredStudyDays() : "MON,TUE,WED,THU,FRI");
        return dto;
    }

    private String normalizeLevel(String level) {
        if (level == null) return "Beginner";
        return switch (level.trim().toLowerCase(Locale.ROOT)) {
            case "intermediate" -> "Intermediate";
            case "advanced" -> "Advanced";
            default -> "Beginner";
        };
    }

    private String normalizeDuration(String duration) {
        if (duration == null) return "any";
        return switch (duration.trim().toLowerCase(Locale.ROOT)) {
            case "short", "medium", "long" -> duration.trim().toLowerCase(Locale.ROOT);
            default -> "any";
        };
    }

    private String normalizeDays(String days) {
        if (days == null || days.isBlank()) return "MON,TUE,WED,THU,FRI";
        List<String> valid = Arrays.stream(days.split(","))
                .map(s -> s.trim().toUpperCase(Locale.ROOT))
                .filter(s -> List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN").contains(s))
                .distinct()
                .collect(Collectors.toList());
        return valid.isEmpty() ? "MON,TUE,WED,THU,FRI" : String.join(",", valid);
    }

    public List<VideoNotes> getAllNotes(String email) {
        User user = getUserByEmail(email);
        return videoNotesRepository.findByUserIdOrderByUpdatedAtDesc(user.getId());
    }

    public String getVideoNote(String email, String videoId) {
        User user = getUserByEmail(email);
        return videoNotesRepository.findByUserIdAndVideoId(user.getId(), videoId)
                .map(VideoNotes::getNoteContent)
                .orElse("");
    }

    @Transactional
    public void saveVideoNote(String email, String videoId, String content) {
        if (videoId == null || videoId.isBlank()) {
            throw new ApiException(400, "Video ID is required");
        }
        User user = getUserByEmail(email);
        VideoNotes notes = videoNotesRepository.findByUserIdAndVideoId(user.getId(), videoId)
                .orElse(new VideoNotes(user.getId(), videoId, ""));

        notes.setNoteContent(content != null ? content : "");
        notes.setUpdatedAt(LocalDateTime.now());
        videoNotesRepository.save(notes);
    }

    @Transactional
    public void deleteVideoNote(String email, String videoId) {
        User user = getUserByEmail(email);
        videoNotesRepository.deleteByUserIdAndVideoId(user.getId(), videoId);
    }
}

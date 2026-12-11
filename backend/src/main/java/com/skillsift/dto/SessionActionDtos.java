package com.skillsift.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public class SessionActionDtos {

    public static class CompleteRequest {
        @Min(value = 1, message = "Actual minutes must be at least 1")
        @Max(value = 720, message = "Actual minutes cannot exceed 720")
        private Integer actualMinutes;

        public CompleteRequest() {}
        public Integer getActualMinutes() { return actualMinutes; }
        public void setActualMinutes(Integer actualMinutes) { this.actualMinutes = actualMinutes; }
    }

    public static class RescheduleRequest {
        @NotNull(message = "New scheduled date is required")
        private LocalDate scheduledDate;

        public RescheduleRequest() {}
        public LocalDate getScheduledDate() { return scheduledDate; }
        public void setScheduledDate(LocalDate scheduledDate) { this.scheduledDate = scheduledDate; }
    }
}

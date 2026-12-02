package com.vibesphere.api.life;

import jakarta.persistence.*;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

/** One completed day for a habit. Composite key (habit_id, day) makes a check-in idempotent. */
@Entity
@Table(name = "lb_habit_checkins")
@IdClass(LifeHabitCheckin.Key.class)
public class LifeHabitCheckin {
    @Id @Column(name = "habit_id") Long habitId;
    @Id @Column(name = "day") LocalDate day;

    protected LifeHabitCheckin() {}
    public LifeHabitCheckin(Long habitId, LocalDate day) { this.habitId = habitId; this.day = day; }

    public Long getHabitId() { return habitId; }
    public LocalDate getDay() { return day; }

    public static class Key implements Serializable {
        public Long habitId;
        public LocalDate day;
        public Key() {}
        public Key(Long habitId, LocalDate day) { this.habitId = habitId; this.day = day; }
        @Override public boolean equals(Object o) { return o instanceof Key k && Objects.equals(habitId, k.habitId) && Objects.equals(day, k.day); }
        @Override public int hashCode() { return Objects.hash(habitId, day); }
    }
}

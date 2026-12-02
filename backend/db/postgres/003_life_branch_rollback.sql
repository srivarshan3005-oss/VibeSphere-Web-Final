-- Rollback for 003. DESTROYS all Life Branch data. Back up first.
BEGIN;
DROP TABLE IF EXISTS lb_activity, lb_reflections, lb_habit_checkins, lb_habits, lb_decisions,
    lb_milestones, lb_goals, lb_branches, lb_journey_members, lb_journeys CASCADE;
COMMIT;
